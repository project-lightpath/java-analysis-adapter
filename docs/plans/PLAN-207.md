# PLAN-207 — Declared source root missing on disk: scan-global diagnostic

Issue: #207 (a declared, included, scope-matching source root whose path is
not a directory on disk silently yields an empty source scan — the
silent-skip class AGENTS.md bans). Sibling of #154 (zero *included* roots);
this issue is the "the root is included but does not exist" cell.

## Preflight (probe-verified on rebased origin/main, 2026-12-09)

- `AdapterScanDiagnostics.scanDiagnostics` (from PR #195) is the single
  emission site for adapter-level scan-global diagnostics; its only caller
  is `JavaAnalysisAdapter.enrich`, reached by BOTH analyze overloads. A new
  diagnostic added there reaches `SemanticCallFacts.diagnostics()` (facts
  output) and `Scan.withAdditionalDiagnostics` (the `isUnique`
  DEFINITE-blocking clause) with no further wiring.
- `AnalysisContext.Builder.sourceRoot(...)` roots are ALWAYS included (the
  4th boolean is `required`); only `generatedSourceRoot(...)` can declare
  an excluded root. So the fire condition is: inputMode SOURCE_TREE
  (explicit or unset — unset reads as SOURCE_TREE, #154 Z5 precedent) AND a
  root in `includedSourceRoots()` whose `Files.isDirectory(path)` is false.
- SOURCE_ARCHIVE exclusion rests on the MODE GATE, with the validator
  making caller-declared roots unreachable outright
  (implementation-review round 1, finding 5, corrected): the validator
  REJECTS any caller-built SOURCE_ARCHIVE context that declares a source
  or generated root ("inputMode SOURCE_ARCHIVE must not declare source
  roots"), and the `extractedSourceRoots` builder marker that re-permits
  them is package-private, adapter-internal
  ({@code JavaAnalysisAdapter.copyContext} is the only writer). So the
  only SOURCE_ARCHIVE roots reaching `enrich` are the extractor's freshly
  created trees; the mode gate is defense in depth. BINARY_ARCHIVE is
  rejected at build time for any source root (validator).
- Path-leak precedent (PR #33 round-3, missing_source_root): the detail
  message must name only the `declaredPath`, never the absolute path.
- `Files.isDirectory` covers BOTH defect shapes: a nonexistent path (typo,
  not-yet-generated) and a present non-directory (a regular file at the
  root path) — `SourceMetadataScannerState.files()` silently `continue`s
  both today. That walker is NOT changed: with the diagnostic emitted the
  skip is visible, and the walk must proceed with surviving roots (the
  scan is degraded, not failed).

## Decision (policy)

Fire ONE diagnostic PER included matching-scope root that contributes
nothing to the walk, unconditionally — even when sibling included roots
still contribute files. Rationale: AGENTS bans any silent skip of a
declared input; a partially missing root set is an incomplete scan even
when the scan is non-empty. `required` does NOT gate the diagnostic (a
declared optional root silently skipped is equally invisible to a
default-facts consumer); the flag rides in the detail.

Contribution predicate (round-2 review HIGH, probe-verified): a root
fires when `Files.isSymbolicLink(path)` (checked FIRST — the walk's
plain `Files.walk` never follows a link START, so a link to a real
directory provably contributes zero files while `Files.isDirectory`
alone would pass it false-clean; probe on this host: plain walk of a
symlink-to-directory yields only the link entry, zero children) OR when
`!Files.isDirectory(path)` (nonexistent, or a present non-directory
file). Residual in the same family: files reachable only through NESTED
symlinks inside a surviving root are still silently dropped — a per-file
omission a root-level diagnostic cannot express (candidate follow-up;
`FOLLOW_LINKS` was rejected as a walker blast-radius change beyond
#207).

Diagnostic shape (mirrors #154's emission exactly):

- code: `source_tree_missing_declared_root`
- path: the root's `declaredPath`
- detail: `declared source root <declaredPath> [SCOPE, included] is not a
  directory on disk (required=true|false); its sources are excluded from
  the scan`

## Blast radius (scan-GLOBAL, stated per AGENTS)

This diagnostic blocks DEFINITE promotion for EVERY service_loader edge in
the run where it fires (`isUnique` requires empty `scan.diagnostics()`).
Non-service_loader fact lanes are NOT downgraded (#154 Z4 established the
reach: only the isUnique clause is affected). Audit of existing green
cells that declare missing roots and reach `analyze`:

- `AdvisoryJavacMemberLookupTest` m12 (`src/absent/java`, included TEST)
  and m17 (primary root absent): both exercise ONLY
  `AdvisoryJavacMemberLookup`/`AdvisoryTypeLookup` — never
  `JavaAnalysisAdapter.analyze` — so `AdapterScanDiagnostics` is not
  consulted; NO count/certainty change. Not edited.
- `SourceTreeZeroRootsDiagnosticTest` Z6: `src/test/java` is declared
  included TEST but never created on disk by the fixture. After this
  change the new diagnostic legitimately fires there. Z6 asserts only the
  ABSENCE of the zero-roots code, so the cell stays green — the firing is
  correct behavior, documented here, no edit.
- `AdvisoryJavacMemberLookupTest`: the m12 (`src/absent/java`, included
  TEST) and m17 (primary root absent) cells never reach analyze (advisory
  lookup only); the file's OTHER cells that do call analyze (m8/m14,
  two-arg) create every declared root on disk via `write()`, so nothing
  fires (plan-review round-1 finding 6a, corrected statement).
- `JavacSourceSymbolIndexTest` absent-root cells: index-level only, no
  analyze. NO change.
- `ManualAnalysisAdvisoryTest` (other session, #205/#206 in flight): NOT
  touched per coordination instruction. If its cells declare missing
  included roots AND reach analyze, expectations may change on their
  branch; handled by rebase coordination, and any needed cell change goes
  in a NEW test class on our side, documented in RESOLUTION-207.
- Full-suite `make adapter-test` after GREEN is the authoritative audit:
  every failure is dispositioned deliberately in RESOLUTION-207.

## Work items

### WI-1 RED — new test classes (new files)

Dedicated classes (never ManualAnalysisAdvisoryTest). Diagnostics are
computed in `enrich` from the context alone, so the diagnostic cells run
the TWO-ARG analyze path with prebuilt graphs — no SootUp scene — which
keeps them in the DEFAULT surefire execution under the JaCoCo agent
(plan-review round-1 finding 1: the sootup execution is outside the
coverage denominator, so `@Tag("sootup")`-only coverage claims would be
false). Split:

- `SourceTreeMissingRootDiagnosticTest` (untagged, default execution,
  JaCoCo-measured): R1 missing matching-scope root (detail pin);
  R2 present-as-regular-file; R3 control all-present keeps DEFINITE;
  R4 blast radius (POSSIBLE + `service_loader_scan_diagnostic` evidence);
  R5 control out-of-scope; R6 control excluded generated; R7 unset mode;
  R8 two missing APPLICATION roots in declaration order (finding 3:
  `includedSourceRoots()` emits application-then-generated, so the pinned
  order claim is testable only within one kind); R9 required=true still
  fires; R10 INCLUDED GENERATED root missing fires (finding 4) — detail
  stays uniform across root kinds, plan decision: declaredPath identifies
  the root and `SemanticCallFactsJsonWriter` serializes the generated flag
  separately; R11 ABSOLUTE declaredPath is ECHOED as supplied (finding 5,
  decision (a): the declaredPath is caller-supplied and returned to the
  same caller — unlike the #33 leak where the adapter resolved and added a
  disk path — sanitizing would corrupt the caller's identifier);
  R12 DANGLING SYMLINK counts as missing (finding 7: `Files.isDirectory`
  follows links, so a symlink to nowhere reads non-directory — the
  empirical probe; the walker silently continues it today).
- `SourceTreeMissingRootSceneTest` (`@Tag("sootup")`, PER_CLASS): S1 the
  degrade-not-empty contract on the real graph (diagnostic fires AND the
  surviving included root still contributes facts); S2 clean control
  end-to-end on the one-arg path.

### WI-2 GREEN — `AdapterScanDiagnostics.sourceTreeMissingRootDiagnostics`

Minimal: add the private method + one line in `scanDiagnostics`, after the
#154 zero-roots method. The two diagnostics are DISJOINT by construction
(zero-roots requires `includedSourceRoots().isEmpty()`, missing-root
requires it non-empty), so order carries no semantics — stated because
the plan-review round-1 draft left the question open (finding 6b).

### WI-3 Audit + EVIDENCE

- `make adapter-test` (zero failures) — every pre-existing failure caused
  by the new diagnostic is dispositioned in RESOLUTION-207 (expected: none
  per the audit above; Z6's new firing is asserted-absent-code-only).
- `make java-lint` (zero findings; PMD GodClass budget — the new method
  adds ~15 lines to AdapterScanDiagnostics, monitor).
- Floor lane `make adapter-coverage` (85% line floor, merge-blocking): the
  new production lines run in the DEFAULT execution (untagged class,
  plan-review finding 1) and are covered cell-for-cell by WI-1; the floor
  delta is verified empirically in EVIDENCE_207 (the sootup-tagged scene
  cells add no measured coverage, by lane design).
- Adversarial review subagent loop (owner instruction): full grounded
  review with engram tools, findings addressed, repeated with fresh
  subagents until no new addressable findings.
- Commits: RED_207 / GREEN_207 / EVIDENCE_207 (+ REFACTOR if lint forces
  restructuring; docs as ordinary commits per the 2026-12-08 owner
  ruling). PR references #207, CodeRabbit full review posted after push.

## Residuals (deliberately out of scope)

- A PRESENT but EMPTY directory (zero .java files below it) still scans
  clean and silently contributes nothing. Filing as residual: unlike a
  missing root this is a legal repository state (a not-yet-populated
  module), and #154 chose the same line for scope mismatches. Candidate
  follow-up with an owner policy decision.
- Advisory-channel cardinality: `AdvisoryDeclaredRootWalk` counts missing
  roots over ALL declared roots (any scope/inclusion), and its
  `missing_source_root` rows stay advisory-only; this plan does not
  converge the two channels' enumeration rules.
- Out-of-scope and excluded missing roots stay invisible on the facts
  channel (they are not skipped inputs of THIS scan; #154's own detail
  names them when they leave the scan empty).

## Confidence

0.85 — the emission site, mode gate, builder semantics, and blast-radius
reach are probe-verified on the rebased main; the residual uncertainty is
the suite-wide audit (WI-3) and the ManualAnalysisAdvisoryTest rebase
timing on the other session's PR.
