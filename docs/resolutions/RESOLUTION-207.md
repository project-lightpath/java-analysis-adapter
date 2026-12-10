# RESOLUTION-207 — Declared source root missing on disk: scan-global diagnostic

Issue: #207. Plan: `docs/plans/PLAN-207.md`.

## What changed

`AdapterScanDiagnostics` gains `sourceTreeMissingRootDiagnostics`: for a
SOURCE_TREE run (explicit or unset), EVERY declared root that is included
and matches the analysisScope but is NOT a directory on disk
(nonexistent, regular file, dangling symlink — `Files.isDirectory` covers
all three) emits one scan-global diagnostic:

- code: `source_tree_missing_declared_root`
- path: the root's `declaredPath`, echoed as supplied
- detail: `declared source root <dp> [SCOPE, included] is not a directory
  on disk (required=<r>); its sources are excluded from the scan`

The source walk (`SourceMetadataScannerState.files`) is unchanged: with
the skip visible the walk must still proceed with surviving roots (the
scan degrades, never empties). `required`, `generated`, scope, and
inclusion never gate the diagnostic — an included, scope-matching,
silently skipped root is an incomplete scan regardless.

## Blast radius (scan-global, per AGENTS)

Where it fires, this diagnostic blocks DEFINITE promotion for the WHOLE
scan (`ServiceLoaderDescriptorScanner.isUnique` requires an empty
`scan.diagnostics()`): every service_loader edge in that run downgrades
to POSSIBLE with `service_loader_scan_diagnostic` evidence. The reach is
the same as the #154 diagnostic (R4 pins the downgrade; R3 pins its
absence on a clean context). Non-service_loader lanes are unaffected.

### Suite audit (every cell that could see the new diagnostic)

- `AdvisoryJavacMemberLookupTest` m12 (`src/absent/java`, included
  TEST, missing on disk) and m17 (primary root absent): these never call
  `JavaAnalysisAdapter.analyze` — the advisory channel
  (`AdvisoryDeclaredRootWalk`, `missing_source_root` rows) is their only
  consumer, and `AdapterScanDiagnostics` is not consulted. Unchanged,
  green. The file's analyze cells (m8/m14) create every declared root.
- `ManualAnalysisAdvisoryTest` — NOT touched (coordination: another
  session, #205/#206). Its analyze-reaching cells create all roots; its
  missing-root contexts go only to the advisory channel. Verified on this
  branch; pending rebase check against their PR when it lands.
- `JavacSourceSymbolIndexTest` absent-root cells: index-level only.
- `SourceTreeZeroRootsDiagnosticTest` Z6: the fixture never creates
  `src/test/java`, which Z6 declares as an included TEST root — the new
  diagnostic legitimately fires there now. Z6 asserts only the ABSENCE of
  the zero-roots code, so it stays green; the firing is correct behavior.
- Full `make adapter-test` after GREEN: the first run failed on exactly one
  cell, `E2eScenarioSuiteTest` `inherited-observer-decline` — DISPOSED AS
  UNRELATED after reproduction with the #207 change reverted (stash):
  the failure persists without it. Root cause: a STALE classpath
  resource, not code — the scenario had been renamed to
  `inherited-observer-base` (its on-disk sidecar already expects the
  emitted base-attributed fact, per PLAN-172), but the old
  `target/test-classes/e2e/quarkus-event-bus/inherited-observer-decline`
  copy survived the rename and the suite loads scenarios from the
  classpath. Never reproducible on a clean CI checkout; fixed locally by
  deleting the stale directory. The rerun receipt is in the EVIDENCE
  commit. Every other cell — including every audit target above — stayed
  green: the new diagnostic changed no pre-existing expectation (the
  Z6 firing is assertion-invisible by design).

## Decisions of record

1. Fire per missing root, unconditionally, even when surviving included
   roots still contribute files — AGENTS bans any silent skip of a
   declared input; a partially missing root set is an incomplete scan.
2. Uniform detail across root kinds: the declaredPath identifies the
   root; the facts output serializes the generated flag separately.
3. Absolute declaredPath is ECHOED as supplied (not sanitized): the
   string is caller-supplied and returned to the same caller. The #33
   leak — where the ADAPTER resolved and added a disk path — is not this
   case; sanitizing would corrupt the caller's identifier. Pinned by R11.
4. A present but EMPTY directory is still out of scope (residual): a
   not-yet-populated module is a legal repository state; #154 drew the
   same line. Candidate follow-up with an owner policy decision.
5. A dangling symlink counts as missing (R12 probe): the walker silently
   continues it today, so fail-visible is the fix.
6. TOCTOU (implementation-review round 1, finding 6): the existence check
   runs in `enrich` and the walk runs later — a root that vanishes
   between the two is skipped silently with no diagnostic (the reverse
   race, a root appearing mid-run, only over-reports, the safe
   direction). Documented residual; not addressable without restructuring
   the walk to report its own skips.
7. `SourceTreeZeroRootsDiagnosticTest.z6MatchingRootAmongDeclaredRoots
   EmitsNothing` (finding 7): after #207 the Z6 context legitimately
   emits the MISSING-root diagnostic (its `src/test/java` is declared
   included TEST but never created); the cell stays green because it
   asserts absence of the zero-roots CODE specifically. The name is now
   narrower than the cell — left unedited under the zero-edit rule; any
   sanctioned rename pass should retitle it.
8. ANY symbolic link at the root path fires (round-2 HIGH, probe
   re-verified on this host: plain `Files.walk(link)` yields only the
   link entry, zero children — and `AdvisoryDeclaredRootWalk` documents
   the same no-follow semantics): the walk provably contributes zero
   files from a link root, so check and walk now agree —
   `Files.isSymbolicLink` fires FIRST (a link to an existing directory
   would otherwise pass `Files.isDirectory` and report false-clean),
   with a symlink-specific detail. Round 1's non-firing control pinned
   the defect; R13 is flipped to a fire-cell. ADJACENT RESIDUAL: files
   reachable only through NESTED symlinks inside a surviving root are
   still silently dropped by the plain walk (a per-file, not per-root,
   omission a root-level diagnostic cannot express) — candidate
   follow-up issue; giving the walk FOLLOW_LINKS was rejected here (it
   changes the walker's blast radius well beyond #207, including cycle
   guards).
9. Duplicate `declaredPath`s are buildable (no validator), and
   `SemanticCallFacts` canonicalizes diagnostics with
   sort-then-`distinct()` on (code, path, detail): two missing INCLUDED
   roots declared with the SAME declaredPath+scope+required collapse to
   ONE diagnostic. Decision of record: the channel reports unique
   missing DECLARATIONS — the detail deliberately carries no disk-path
   identity (the echo decision and the #33 leak precedent), so the
   collapse is the honest rendering; a duplicate-root build-rejection
   would be the owner's alternative if it ever matters.

## Implementation-review round 1 (post-EVIDENCE)

Findings 1-7 from the adversarial full review, all addressed:
1 (MEDIUM, R7 vacuous — the context set the mode explicitly): R7 rebuilt
   on the flagged builder and now asserts `explicitInputMode() == null`.
2 (MEDIUM, no control for a symlink to a REAL directory): R13 pins
   non-firing — kills a `NOFOLLOW_LINKS` regression (false scan-global
   fire on every legitimate symlink-rooted run).
3 (LOW, cross-kind order unpinned): R14 added — and its first pin FAILED,
   documenting an empirical fact neither the reviewer nor the plan had:
   `includedSourceRoots()` emits application-then-generated, but
   `SemanticCallFacts` canonicalizes diagnostics by (code, path, detail),
   so the CONSUMER-OBSERVABLE order is lexicographic by declaredPath.
   The cell now pins the canonical order (R8's javadoc corrected to
   match); emission order is not an observable contract.
4 (LOW, transpose scope cell): R15 pins that neither #207 nor #154 fires
   on a TEST-scope scan with a present TEST root and missing PRODUCTION
   root.
5 (LOW, wrong SOURCE_ARCHIVE rationale in plan/javadoc): corrected — the
   validator rejects caller-declared roots outright; mode gate is defense
   in depth (conclusion unchanged, justification now factual).
6 (LOW, TOCTOU): decision-of-record 6 above.
7 (LOW, Z6 name): decision-of-record 7 above.

## Implementation-review round 3 (post-REVIEW_207_2)

Fresh full review: NO new addressable behavior findings — implementation
sound. Round-3 verified with fresh probes: check/walk agreement on all
three root shapes; the fire-set enlargement broke nothing (the LOADER
rejects symlink root paths outright — `AnalysisContextLoaderLayer03
.hasNoSymlinkComponents` — so loaded production contexts cannot carry
symlink roots; no fixture declares a symlink included matching-scope
root reaching analyze; no git-stored symlinks; the macOS /var
intermediate symlink probe does not false-fire); the zero-declared-roots
SOURCE_TREE cell is unreachable (validator's required-root build
rejection). Three doc/receipt consistency items closed in this commit:
(1) the test class header re-enumerates R13-R15, states the symlink
scope, and cites the canonical sort instead of the retracted
declaration-order claim; (2) R12's javadoc rewritten to the round-2
predicate order and its assertion strengthened to pin the
symlink-shaped detail (round 3's nit); (3) the coverage receipt
re-measured on the round-2 HEAD: still 100%/100% on
`sourceTreeMissingRootDiagnostics`, floor met.

## Evidence

- RED `f3c19d57` (9 fire-cells failing for the right reason; controls
  green), plan-review round 1 findings 1–7 folded into the plan/tests.
- GREEN `02ca28a0`: minimal `AdapterScanDiagnostics` change.
- Gates on GREEN:
  - `make adapter-test`: ZERO failures — 1297 (default) + 1
    (large-archive) + 215 (sootup). The sole first-run failure
    (`inherited-observer-decline`) was a stale local-only
    `target/test-classes` resource, reproduced WITH the change reverted;
    see the audit section above.
  - `make java-lint`: PASS — 0 new PMD findings (1 baseline finding
    resolved), 0 new CPD duplications, suppression inventory 7 (all
    pre-existing, none added).
  - `make adapter-coverage`: floor met (bundle line ratio; class page
    87% instruction / `AdapterScanDiagnostics` 98% instruction) — and
    the NEW METHOD is measured in the default execution at 100% lines /
    100% branches (`sourceTreeMissingRootDiagnostics(AnalysisContext)`
    in the JaCoCo class report), closing plan-review finding 1's
    honesty gap: the R-cells, not the sootup-only cells, carry the
    coverage. Receipt re-measured on the REVIEW_207_2 HEAD (80a9c9a2,
    jacoco.exec 22:38) after the round-2 symlink branch was added:
    still 100% lines / 100% branches, floor met — the earlier GREEN
    receipt covered the pre-round-2 lines only.
- Blast-radius audit outcome: NO pre-existing test changed an expected
  count or certainty. The Z6 new firing is assertion-invisible, and the
  advisory-channel missing-root cells never consult the facts channel.
