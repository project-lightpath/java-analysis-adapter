# PLAN-345 — ArC constructor-eligibility gate: fresh javac AST-first build

Parent #243. Filed from the PR #340 round-5 split decision (the regex gate
built in rounds 3-4 was the loop's findings attractor). Issue:
https://github.com/project-lightpath/java-analysis-adapter/issues/345

## Why fresh (the ruling chain)

- Owner ruling 2026-12-18: never hand-roll regex for Java syntax when an
  existing tool can do the job — javac first (codified in AGENTS.md
  "Parser selection"; the ruling's parse-vs-compile distinction preserves
  the textual-mint-authoritative contract — the javac index stays
  advisory for MINTS; this gate is an admission DECISION).
- Evidence class: `arcConstructorEligible`'s regex scan
  (`TextLayer13.ownerConstructorDeclarations` and friends) spawned
  same-class edge findings in PR #340 rounds 3-5 (~16 threads, 2 Major:
  nested generic bounds 4983804715, generic record header 4983804723).

## Scope

KEEP (reviewed work, never redo): the `arcConstructorEligible` seam and
its `FrameworkBeanScanning.producerEvidenceOwners` caller; the ArC 3.40.1
rules (no-arg | jakarta @Inject | single-plain; implicit no-arg for a
non-record declaring none; a record's canonical counts once); the
jakarta-only @Inject identity; the @VetoedProducer veto; k341/k343/k344/
k345/k358 cell semantics.

DELETE: the seven gate-dedicated regex helpers and the flag-holder's
regex normalization (parametersMatchComponents /
normalizeConstructorParameters).

BUILD: `ConstructorAstGate` — parse-only `JavacTask.parse()` (the in-repo
`AdvisoryJavacGroupCompiler` / `JavacRegistrationCallSiteResolver`
AST-access precedent — both parse and then `analyze()`; the GATE keeps
the parse-ONLY discipline, never `task.analyze()`), memoized per
(scanner, file) in
`ConstructorAstUnits`. Constructors are METHOD trees named `<init>` with
null return and a body (probe: javac names constructors `<init>` at
parse). Record canonical form matched by component arity + normalized
type spellings + a start-position witness for parser-synthesized compact
parameters (JDK 17/25 tree-identical; JDK 27 position-copy — probed).
Fail-closed: parse ERROR diagnostics, unresolvable owner, javac
unavailable, StackOverflowError/RuntimeException containment → decline.

## Build order (executed)

1. RED_345_1 (2950f4cb): the two Major false-DEFINITE shapes as failing
   cells — k354 `Nested354` (`<T extends Comparable<T>>` ctor + plain
   overload), k360 `Gen360<T>` (generic record header + explicit
   overload). RED run: 2 run, 2 fail, exactly the new assertions.
2. GREEN_345_1 (dd6e99ca): `ConstructorAstGate` + `ConstructorAstUnits`
   wired into the unchanged seam; regex helpers deleted; ZERO
   pre-existing cells adapted (the AST reproduced every regex-pinned
   behavior the bot had accepted).
3. REFACTOR_345_1 (1323c155): compact-form witness made JDK-robust
   (start-position equality; probed under 17.0.21.1 / 25.0.5.1 / 27.0.1).
4. REFACTOR_345_2 (bb0c1544): PMD GodClass WMC forced the parse memo
   out into `ConstructorAstUnits` (behavior-identical placement,
   receipted).

## Gates (final tree @ bb0c1544, exit codes)

- `make adapter-test` (pinned Temurin 17.0.21.1): 0 — zero failures,
  all lanes (~2400 cells).
- `make java-lint`: 0 — the run also cleared 2 baseline findings left by
  the deleted regex helpers.
- `make adapter-coverage`: 0 — 85% floor met (mixed 17+25 JaCoCo union).

## Gates — Q5 follow-up final tree @ 542e862b (exit codes, 2026-12-18)

- `make adapter-test` (pinned Temurin 17.0.21.1): 0 — zero failures,
  all lanes (2409 default + 1 large-archive + 335 sootup; the k365/
  k365b cells included). A first run under the ambient JDK-27 default
  reproduced the known WildcardBinaryUniverseTest artifact — re-run
  under the pinned 17 was clean.
- `make java-lint`: 0 — 0 new PMD findings (the lint plugin's own
  self-test FAIL line is its Fixture.java test fixture, not a repo
  finding).
- `make adapter-coverage`: 0 — "All coverage checks have been met";
  the java25 lane ran 14 tests green, both digest guards passed, the
  85% floor held on the mixed 17+25 JaCoCo union.

## Probes (run, never inspection-only)

`<init>`-naming filter (namesake method + invocation shapes excluded);
compact/explicit canonical identity under 17 and 25 (witness never fires
on pinned lanes); JDK-27 position-copy exposure (closed by the witness
short-circuit; receipted — no local 27); illegal record field (parse
ERROR → fail-closed); compact+explicit over-count; qualified-vs-simple
spelling; type-use annotation in type arguments; parse-error-anywhere;
zero-parameter annotation-block trivia (S3).

## Residuals (all over-decline, never false DEFINITE)

Qualified component spelling vs simple param spelling (the regex gate's
own R28); type-use annotations inside type arguments (only top-level
AnnotatedTypeTree unwrapped); illegal compact+explicit pair over-count.

## Landing order

SUPERSEDED by the owner's split rulings (2026-12-18 + 2026-12-19,
successor session): the gate rides S3b (#355, which closes #345);
S3a (#356, producer evidence) lands AFTER it; PR-D (#357) merges
first. Full order: PR-D → S1 (#352) → S2a (#353) → S2b (#354) → S3b
(#355) → S3a (#356); #303 (243-D) rebases on the S3a merged head. The
gate-before-producer ordering is receipted in the sub-issue bodies
(producerEvidenceOwners never exists ungated — the d2=C
false-DEFINITE-window logic). Issue #344 (nested-constructor mint) can
share the `ConstructorAstUnits` foundation.

---

# Follow-up — parse-failure visibility (owner ruling Q5, 2026-12-18)

## Decision trail (all owner decisions, receipted)

1. Review finding 3 (per-file parse blast radius) left OPEN in
   RESOLUTION-345. Presented to the owner as silent-vs-diagnostic.
2. Owner ruling: "incomplete scans should be raised — ignoring it is
   signaling the wrong output: no difference between parsed and not
   parsed."
3. Channel correction (successor, from reading the wiring): the
   certifying `diagnostics()` channel gates ONLY ServiceLoader edges
   (`ServiceLoaderDescriptorScanner.isUnique`); producer/framework
   facts never consult it — the existing framework lanes
   (`FrameworkMainMethodScanning`,
   `SourceMetadataScannerFrameworkLayer00`) deliberately route their
   visibility records AWAY from it for exactly that reason. Entering it
   would downgrade unrelated SL edges while leaving the producer facts
   (the subject of the owner's concern) identical in both channels.
   Presented; owner ruled: **Channel A — `declinedDeclarations` only**
   (the #246 §CR1 P10 "incomplete scans must be visible" channel; own
   JSON section; non-certifying).

## Scope (the silent-skip sibling sweep of the gate family)

RECORD (file-skip class — the input's parse is unavailable):

| path | class | record |
|---|---|---|
| parse reported any ERROR diagnostic | file skip | `constructor_gate_parse_error`, path = the file's `displayPath` |
| parse yielded no unit (empty iteration) | file skip | same code, same site |
| crash inside `parse()` (IOException/StackOverflow/RuntimeException) | file skip | same code, same site |
| `ToolProvider.getSystemJavaCompiler()` null | global skip | `constructor_gate_unavailable`, path token `selected-sources` (the FLPATH-5142 precedent token; identical records collapse at the facts-level `distinct()`) |

RECEIPT AS BOUNDED (owner-scoped declines on a PARSED input — not a
skipped input; same residual class the gate javadoc already documents):
`ownerClass` null (unresolvable owner), the `ownerFacts` walk-crash
containment, the textual sibling `ownerTypeInfo == null → return false`
(ArcVetoScanning, the #340 CR4 inline receipt — named here for the
AGENTS weakness-disposition completeness rule), and — cross-receipted
per the plan review's weakness-disposition audit — the three
already-documented per-member over-decline residuals
(qualified-vs-simple component spelling, type-use annotation
inside type arguments, illegal compact+explicit pair
over-count). Disposition (the owner's Channel A ruling, 2026-12-18 —
the RESOLUTION-345 finding-3 decision trail; EXPLICITLY RE-CONFIRMED
2026-12-19, the #357 round-1 escalation: the exemption of these three
owner-scoped paths is the owner's ruling): the AGENTS
incomplete-scan-visibility rule is
about skipped INPUTS; these are gate limitations on a fully parsed
input, decline-direction, never a false DEFINITE.

## Mechanics (recording mechanism specified — plan-review finding 1)

- `ConstructorAstUnits.parse` gains the scanner:
  `parse(SourceMetadataScanner scanner, SourceMetadataScannerState.SourceFile file)`
  (single production caller — `unit()`, which passes its scanner
  through). Each failure site records through a NEW package-private
  seam `noteDroppedInput(String code, String path, String detail)` on
  `SourceMetadataScannerFrameworkLayer00` (the existing
  `noteDeclinedDeclaration` is untouched — its code is hardcoded to
  `declared_declaration_declined` and its #246 P10 semantics are
  declaration-scoped; the gate's records are input-scoped). Both feed
  the same `declinedDeclarations()` list; `SemanticCallFacts` sorts +
  dedups on (code, path, detail).
- Failure-site → code mapping (the failed marker is `task==null` for
  ALL four arms, so the failure CLASS must be recorded at the site,
  not inferred later):
  - `ToolProvider.getSystemJavaCompiler()` null →
    `constructor_gate_unavailable`, path token `selected-sources`
    (identical records collapse at the facts-level `distinct()`).
  - empty parse iteration, any ERROR diagnostic, or
    IOException/StackOverflow/RuntimeException inside `parse()` →
    `constructor_gate_parse_error`, path = the file's `displayPath`
    (the stable root-relative path, `context.displayPath`).
- Recording happens on MEMO MISS only (`unit()`'s get/parse/put flow):
  one record per file per scanner; the failed-marker memoization makes
  every later gate call on the same bytes decline without re-recording.
- Ordering (verified in `JavaAnalysisAdapter.enrich`): the final
  `SemanticCallFacts` reads `sharedScanner.declinedDeclarations()` at
  construction — AFTER `boundedModel.enrich(context, graph,
  sharedScanner)` which runs the gate (chain receipted by the plan
  review: adapter → BoundedFrameworkModel.injectionFacts →
  producerEvidenceOwners → arcConstructorEligible →
  ConstructorAstGate.ownerFacts → unit; one production caller per hop;
  the private-scanner 2-arg enrich fallback is unreachable from the
  adapter for Bounded models; SOURCE_ARCHIVE re-wrap forwards the
  records).
- Detail strings are generic (no compiler message copied — the
  FLPATH-5142 residual precedent): parse_error = "javac could not parse
  this file; constructor-eligibility evidence for its owners is
  unavailable"; unavailable = "no system javac compiler;
  constructor-eligibility evidence declines for every owner".
- Blast radius: NONE on certification (Channel A ruling) — the JSON
  output gains a `declinedDeclarations` entry only when a parse fails.

## Probes (AGENTS-mandated; none dispositioned by inspection — plan-review finding 2)

1. **Two-owner dedup + cross-file distinctness (k365, by cell run):**
   broken file A carrying TWO producer owners + broken file B carrying
   one → EXACTLY TWO `constructor_gate_parse_error` records, one per
   display path (memo-miss dedup within A; distinct paths keep B
   separate — the `distinct()` key includes the path).
2. **Warning-only diagnostics do not record:** the gate is
   `getKind() == ERROR`. Scratch probe: attempt a parse whose
   diagnostics carry a non-ERROR kind and assert no record; if no
   portable warning-bearing parse shape exists (parse with NO options
   rarely warns), receipt by construction like FLPATH-5142's
   `javac_unavailable`, citing the kind check and the attempt.
3. **Unavailable collapse:** N identical `selected-sources` records
   collapse to ONE at the facts level — probe `SemanticCallFacts`'
   distinct directly (construct with two identical Diagnostic records,
   assert one). The compiler-null trigger itself is not fixtureable
   (the test JVM always has a compiler) — FLPATH-5142 precedent
   receipt.
4. **Typeless/empty file cannot reach the gate:** the textual walk
   throws `IllegalStateException("Java source has no top-level type")`
   (TextLayer07:92-94) before any gate consultation — receipt as a
   non-representable boundary.
5. **Changed-content re-parse re-records:** not representable within
   one scan (a scanner's file set is content-frozen) — receipt.
6. **Clean-parse control (k365b):** the same fixture minus the garbage
   → zero GATE-CODED records and the eligible owner admits.

## TDD (assertions code-scoped — plan-review finding 5)

- RED k365: TWO unparseable files (trailing garbage after the class
  body) — file A carrying THREE owners (TWO with two plain
  parameterized constructors AND ONE eligible-shaped owner — the
  #345 Q5 fresh-eyes fold's ImplicitNoArgBroken365: an implicit-no-arg
  producer owner that would ADMIT on a parsed file, pinning the
  fail-closed arm against a future policy that consults javac's
  recovered AST), file B carrying one owner, no bean-defining
  annotation on any owner
  (finding 6: a bean-defining annotation
  would route the injections through ordinary candidacy and the
  zero-facts assertion would pin nothing — the k345
  `demo.Outer345$TwoPlainCtors345` shapes are the model). Assert:
  (a) zero injection facts for any of the three owners (fail-closed,
  existing), (b) `facts.declinedDeclarations()` FILTERED TO CODE
  `constructor_gate_parse_error` contains EXACTLY TWO records, one per
  broken file's display path (two owners in A → one record; B distinct
  by path). Never assert on the whole list — the same broken file
  legitimately mints compile-lane `javac_source_error` scan-global
  diagnostics and possibly `declared_declaration_declined` records,
  which do not collapse with gate codes (distinct keys on code too) —
  finding 7: this coexistence is expected, not pollution.
- RED k365b (clean counterfactual, the FLPATH-5142 review-finding-2
  pattern): the same fixture WITHOUT the garbage, plus one
  eligible-owner control. Assert: the two-plain-ctor owners still
  decline (the record is not a byproduct of declining) with ZERO
  GATE-CODED records; the eligible owner admits (the fixture shape
  admits when parse works — pins-nothing guard).
- Fixture note: a parse-broken file is a representable suite shape
  (the k-cell pre-25-runtime arm already receipts "the clamped index
  cannot parse the compact Holder.java"); the advisory COMPILE lane
  abstains on it by design (build-failed-chain-sensitive — PARSE vs
  COMPILE, the AGENTS parser-selection distinction).

## Stale prose to audit

1. `ConstructorAstGate` javadoc FAIL-CLOSED paragraph — gains the
   visibility receipt (declines now visible per the owner Q5 ruling).
2. `ConstructorAstUnits` javadoc — same receipt at the memo level.
3. `SemanticCallFacts.declinedDeclarations` javadoc — currently "an
   input the bounded model dropped by contract (an anonymous-body
   generated method, an anonymous-class main)"; widened to cover
   gate parse-failure records (not contract drops).
4. `RESOLUTION-345` finding 3 — OPEN OWNER DECISION → DECIDED, with
   the ruling trail above.

## Residual (new, documented)

- **Steady-state heap footprint (fresh-eyes round 1, receipted):** the
  memo retains one full `JavacTask` + `CompilationUnitTree` + source
  string per (scanner, file) for the scanner's lifetime — every
  producer-owner file's AST held simultaneously, versus the regex
  gate's cached strings. The default lane's 8 slots x 1.5 GB host
  in-JVM javac compilations already and the full suite is green
  under it (adapter-test receipt below); the sootup lane's fixed
  6 GB heap never touches the gate. No measured regression; the
  note exists so a reviewer asking about memory finds the receipt.
- `constructor_gate_unavailable` is covered by construction and review,
  not by a fixture (the test JVM always has a compiler — the
  FLPATH-5142 `javac_unavailable` precedent).
- The walk-crash and unresolvable-owner declines stay silent (the
  bounded-disposition table above).
- **Recording is consultation-scoped, not scan-scoped** (plan-review
  finding 3): a parse-broken file with NO producer occurrence never
  consults the gate (only `isProducer && !returnType.isBlank()`
  survivors reach `arcConstructorEligible`), so its parse failure
  produces no record. The record's own detail ("evidence for its
  owners is unavailable") states the scope. Bounded: the AGENTS rule
  guards skipped inputs whose absence changes facts; a file with no
  producer occurrence loses no owner evidence.
