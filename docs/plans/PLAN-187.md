# PLAN-187 — JDK 25 javac resolver baseline record for the java25-e2e lane

Issue #187. Status: DRAFT for adversarial plan review. All preflight
facts below were verified against the tree at the branch point.

## Preflight facts (verified)

1. The #64 frozen-baseline discipline: the 17 record
   (`spike/results/javac-symbol-resolver-observation.json`, schema
   `javac-symbol-resolver-observation.v1`) is produced by the test-scope
   `JavacResolverHarnessMain` and guarded by
   `JavacResolverAccuracyTest.committedObservationMatchesAFreshRun`,
   which compares a fresh run against the committed record — same-pin
   only; the record is re-recorded when the pin advances, never compared
   across pins.
2. The java25 lane (#164/#165): `@Tag("java25")` classes run only in the
   pom `java25-test` surefire execution (`<skip>${java25.skip}</skip>`,
   default true; `-Xmx4g`, parallelism 1, reports in
   `target/surefire-reports-java25`). `make java25-e2e` bootstraps the
   digest-pinned Temurin 25.0.5.1+2, runs
   `-Dtest=Java25EndToEndTest`, then `tools/gates/check_surefire_lane.py
   --expected-tests 6` (exact count, zero skipped).
   `Java25LaneWiringTest` (in `tools/gates/test_validators.py`) pins the
   recipe anchors (including `-Dtest=Java25EndToEndTest`) and the
   @Test-count ↔ `--expected-tests` sync for `Java25EndToEndTest` alone.
3. The index surface to freeze (package-private, same-package tests):
   `JavacSourceSymbolIndex.of(context)` → `typesIn(Path)`,
   `type(name)`, `members(type, name)`, `diagnostics()`,
   `buildFailed()`. `TypeInfo` carries canonicalName, binaryName,
   nestingKind, `shape()` (declarationKind, errorType,
   duplicateBinaryName, staticType, publicType, abstractType),
   supertypes, annotations, members. `MemberInfo` carries name, kind,
   access, publicMember, staticMember, errorType, canonical/binary
   parameter and return types, annotations, parameterAnnotations, and
   `position()` = `MemberPosition(startLine, endLine, startOffset,
   endOffset)` (#165 appendix B; `MemberPosition.point` renders implicit
   constructors as a point span with `endOffset == -1`).
   `IndexDiagnostic` rows are sanitized (no absolute paths, tmpdir
   stripped) and rendered relative.
4. #165 probe receipts (RESOLUTION-165): under the pinned 25 javac,
   implicit classes are natively modeled (TOP_LEVEL type named after the
   file base, members owned by it, no `duplicate_binary_name`
   synthesis); member position spans include annotations (the element
   start is at the annotation), and the same-line overload discriminator
   relies on `startOffset`. Under 17 these differ materially (duplicate
   synthesis, no offsets) — hence a separate 25 record, never a
   cross-pin comparison.
5. Hard constraints: `make java-lint` stays on Temurin 17.0.21.1; the 25
   lane is a behavior lane, no PMD/measurement role; no adapter-test
   count reduction (the new class is tag-isolated, so the default-lane
   count is unchanged); exact-count lane guard must be bumped in the
   same change.

## Design

All new code is TEST-scope (`src/test/java/.../analysis/java/`); no
production changes. Four new units plus one record plus wiring edits:

### 1. `Java25ResolverObservationCatalog` (test scope)

A fixed, ordered catalog of cells: `record Cell(String id, Family
family, Map<String,String> sources)`. Families and cells (derived from
the issue's three scope clauses; each cell is one tiny source root):

- `IMPLICIT` (implicit-class resolution):
  - `ic1` — minimal compact file: `void main() { ... }` only.
  - `ic2` — rich compact file: main + another method + a field.
  - `ic3` — compact file with a nested member type used by main.
  - `ic4` — contrast: explicit class with classic `public static void
    main(String[])` (pins that 25 keeps ordinary TOP_LEVEL modeling).
  - `ic5` — contrast: explicit class with an instance `void main()`
    (JEP 512 protocol in a named class).
  - `ic6` — boundary: compact file with a CONTEXTUAL-KEYWORD base
    (`record.java`) — valid implicit class name (RESOLUTION-165
    REVIEW_165_01); pins the name derivation at the keyword boundary.
  - `ic7` — boundary: single-character base (`A.java`).
- `POSITION` (member position spans/offsets):
  - `ps1` — method with TWO leading annotations (start span must begin
    at the FIRST annotation).
  - `ps2` — annotated field + annotated parameter.
  - `ps3` — two methods declared on ONE line (the appendix-B
    same-line discriminator shape): distinct, ordered start offsets.
  - `ps4` — unannotated control (span starts at the modifier).
  - `ps5` — annotated main in a compact file (annotation on an
    implicit-class member).
  - `ps6` — pairwise interaction (review r1 F2): TWO annotated methods
    declared on ONE line — both spans must start at their respective
    FIRST annotations, stay source-ordered and non-overlapping; one
    annotation sits at the very first declaration position of the file
    body so off-by-one cannot hide behind leading-content slack (F7).
- `ERROR_RECOVERY` (type-less/compact units under 25):
  - `er1` — imports-only unit (no type, no main).
  - `er2a` — `;`-only unit.
  - `er2b` — garbage-token unit (review r1 F5: each error-recovery
    shape pinned independently).
  - `er3` — field-only compact file (javac rejects an implicit class
    with no main; pins the error path, not a crash).
  - `er4` — unit referencing an unresolved type via an ANNOTATED method
    (`@Ann void m(Missing x)` — review r2 R2-2: the POSITION×ERROR
    pairwise cell; the error member stays available and its span must
    still begin at the annotation).

### 2. `Java25ResolverObservationHarness` (test scope)

`Report run(Path workRoot)` — for each cell: write sources under a temp
root, build an `AnalysisContext` (release 25, PRODUCTION scope,
`dependencyClasspathRequired(false)`, a FRESH context instance per
cell — the index cache is a `WeakHashMap` keyed by `AnalysisContext`
identity with no `equals` override, so instance freshness, not id
uniqueness, is what guarantees a fresh compilation per cell; review r1
F4), `JavacSourceSymbolIndex.of(context)`, and render
a canonical JSON observation:

- schema `javac-25-resolver-observation.v1`; `javaVersion` =
  `Runtime.version().toString()`; `runtimeFeature`.
- per cell: `id`, `family`, `types` (canonicalName, binaryName,
  nestingKind, declarationKind, errorType, duplicateBinaryName,
  staticType, publicType, abstractType, supertypes, type annotations,
  members: name, kind, access, publicMember, staticMember, errorType,
  parameterTypes, returnType, parameterBinaryTypes, returnBinaryType,
  annotations, parameterAnnotations, position
  {startLine, endLine, startOffset, endOffset}), `diagnostics` (code,
  message, path, line, column — the message is STORED for human
  forensics only; the COMPARED canonical view in the accuracy test
  carries code, path, line, column ONLY, the 17 discipline
  (`JavacResolverAccuracyTest.stableSites` drops the message); review
  r1 F1).
- Deterministic ordering everywhere: cells in catalog order; types by
  (canonicalName, binaryName); members by (name, kind, startOffset,
  parameterTypes); diagnostics by (code, path, line, column, message).
  NO wall-time/heap fields (they are not comparable artifacts).
- The renderer reuses the index's already-sanitized diagnostic rows; a
  `assertNoAbsolutePaths`-style check runs over the whole tree before
  writing (mirroring `JavacResolverAccuracyTest`).

### 3. `Java25ResolverObservationMain` (test scope)

Mirrors `JavacResolverHarnessMain`: runs the harness twice, asserts
canonical equality (determinism), writes the report. HARD FAILS unless
`Runtime.version().feature() == 25` before writing anything (review r2
R2-3 — a Main invoked under another JDK must not be able to poison the
record; the same spirit as `requireLaneJdk25` applied at the record's
point of creation). This main exists
ONLY to (re-)record
`spike/results/javac-symbol-resolver-observation-25.json` under the
pinned Temurin 25.0.5.1+2 (`make java25-e2e`'s JDK), invoked manually
per the recording procedure below. It is a `main`, not a @Test, so it
never affects any lane count.

Recording procedure (documented here and in RESOLUTION-187): run
`make java25-e2e` once (or bootstrap the 25 JDK directly), then run
this main under that JDK with the test classpath; commit the emitted
record. On a 25 pin advance: re-record, never diff across pins.

### 4. `Java25ResolverAccuracyTest` (test scope, `@Tag("java25")`)

Every test starts with a `requireLaneJdk25()` guard (runtime feature ==
25, fail loudly — the Java25EndToEndTest precedent). Tests:

1. `committedObservation25MatchesAFreshRun` — run the harness in-lane,
   compare the parsed, order-canonicalized view against
   `spike/results/javac-symbol-resolver-observation-25.json`
   (record-missing fails the test; RED phase relies on this). The
   compared projection is a RULE, not a field list (review r2 R2-4):
   start from the stored record's parsed view, drop EXACTLY the
   diagnostic `message`, then RE-CANONICALIZE (re-sort diagnostics by
   code|path|line|column after the drop, so the record's
   message-inclusive sort key cannot shift compared rows), and include
   the `schema` string, `javaVersion`, and `runtimeFeature` in the
   comparison (the feature is redundant with `javaVersion` but pinned
   anyway). Raw-JSON formatting can't false-red; a 17 record
   substituted at the 25 path — or a record recorded under a different
   25 pin — fails loudly (review r1 F4). Diagnostics compare as
   code|path|line|column (F1).
2. `freshRunsAreDeterministicAndPathClean` — two fresh runs canonical-
   equal; no absolute paths anywhere in either tree; schema string
   pinned.
3. `implicitClassesAreNativelyModeled` — for `ic1`-`ic3`: exactly one
   TOP_LEVEL type per compact file named after the file base, members
   include the main, `duplicateBinaryName` false, `errorType` false,
   and NO `duplicate_binary_name` diagnostic; `ic6`/`ic7` pin the
   file-base boundary names (`record` and `A` as implicit class
   names); `ic4`/`ic5` contrast cells behave classically (non-vacuous
   presence assertions, not absence-only).
4. `memberPositionSpansIncludeAnnotations` — `ps1`/`ps2`/`ps5`:
   `startOffset` equals the source offset of the member's first
   annotation (computed from the catalog's own source text — an
   independent oracle, not the index's own arithmetic; the
   `indexOf`-class oracle arithmetic is probed empirically before
   commit per AGENTS, with ps6's first-position annotation as the
   off-by-one canary — review r1 F7); `ps3`/`ps6`: the same-line
   members have distinct, source-ordered start offsets with
   non-overlapping spans (ps6 with BOTH methods annotated); `ps4`:
   span starts at the declaration; any implicit constructor carries
   the point-span contract (`endOffset == -1`, real `startOffset`).
5. `errorRecoveryIsVisible` — split by shape (review r2 R2-1):
   `er2b`/`er3`/`er4` are guaranteed error rows (diagnostics present
   with the file's rendered path); `er1`/`er2a` are type-less VALID
   units (JLS 7.6/7.7 — javac accepts imports-only and stray
   semicolons) and pin CLEAN ACCEPTANCE: zero types, zero diagnostics,
   `buildFailed()` false, index still answers — the contrast with the
   #165 textual layer's `IllegalStateException` that makes the
   behavior worth recording. All er cells: `buildFailed()` false
   (javac compile errors are NOT index integrity failures); `er4`
   keeps the error-flagged member available AND its `startOffset`
   begins at the annotation (R2-2). Same RED-confirm-replacement
   clause as `er3` applies to `er1`/`er2a` if the RED run contradicts
   the predicted shape.

### 5. Wiring (same change)

- `Makefile` java25-e2e: `-Dtest=Java25EndToEndTest` →
  `-Dtest=Java25EndToEndTest,Java25ResolverAccuracyTest`;
  `--expected-tests 6` → `11` (6 existing + 5 new @Test — committed at
  RED, where the 5 test methods already exist, so `make validator-test`
  stays green at RED; the lane guard itself cannot run at RED because
  Maven fails first on the missing record — by design; review r1 F6).
- `tools/gates/test_validators.py` `Java25LaneWiringTest`:
  - the recipe anchor `"-Dtest=Java25EndToEndTest"` becomes the comma
    list (both classes, order pinned);
  - `test_expected_tests_matches_test_method_count` sums @Test across
    BOTH classes (loop over the two file names).
- `pom.xml`, `ci.yml`: unchanged (tag-based execution; `make
  java25-e2e` already the CI entry).

## TDD sequence

- `RED_187_01`: catalog + harness + Main + Java25ResolverAccuracyTest +
  validator/Makefile wiring edits, with NO committed 25 record. Fails:
  record missing (test 1), lane guard count mismatch. Compile-complete
  (no stubs needed — the harness is new test code).
- `GREEN_187_01`: record the baseline under the pinned 25 via the Main;
  commit `spike/results/javac-symbol-resolver-observation-25.json`;
  bump `--expected-tests` to the real count. All lane tests green.
- `REFACTOR_187_01` (only if the review demands restructuring):
  behavior-identical, gates green.
- `EVIDENCE_187_01`: gates + receipts; RESOLUTION-187.md written.

## Gates (after every item)

- `make adapter-test` (zero failures; default-lane count unchanged —
  the new class is java25-tagged and excluded).
- `make java-lint` via
  `JDK_BOOTSTRAP=/Users/jgil/.cache/project-lightpath/jdk-17.0.21.1+2/Contents/Home`
  (17 pin untouched; the 25 lane gains no PMD role).
- `make java25-e2e` under the pinned 25 (new exact count; zero-test
  guard).
- `make validator-test` (wiring regressions updated in-lockstep).

## Control-objective framing

The frozen 25 record is a configuration-drift control in the FedRAMP
CM-2/CM-4 / SOC2 CC-8 lineage and OWASP ASVS V14.2 (build pipeline
integrity): javac resolver behavior under the pinned toolchain becomes
a tamper-evident artifact whose silent drift fails CI, and the exact-
count lane guard keeps incomplete verification visible. No runtime
attack surface is added (test-scope only).

## Coverage note

No production code changes, so the adapter-coverage denominator is
unaffected; the java25 execution deliberately omits the JaCoCo agent
(#164 design). The new tests verify business-level resolver behavior
(facts the #165 correlation consumes), not coverage padding; every
assertion has an independent oracle (committed record, catalog source
text, or documented 25 probe receipts).

## Risks / open cells for the reviewer

- Diagnostic message text is JDK-version-specific; DECIDED (review r1
  F1): stored for forensics, excluded from the compared view —
  codes+coordinates+structure carry the drift signal, matching the 17
  discipline (`stableSites`).
- `er3` (field-only compact file): javac's exact rejection shape needs
  the RED run to confirm it produces error rows rather than an empty
  index; if it yields zero types AND zero diagnostics the cell is
  replaced with a stronger one before GREEN.
- Same-line members (`ps3`/`ps6`): confirmed by #165 probes for
  methods; the RED run confirms the indexed `startOffset` ordering
  oracle, and the ps6 offset-oracle arithmetic is probed empirically
  before commit (AGENTS boundary rule).
- Heap: 17 tiny cells under `-Xmx4g`, parallelism 1 — well inside the
  lane's measured envelope.

Review round 1 (session ses_dac4d18a8ffeuN9Dri7VxT6HdI): PLAN-REVISE —
F1-F3 folded, F4-F7 wording folded. Round 2 (session
ses_dac48d7eaffeLuI9QwwvuDhE6T): PLAN-REVISE — R2-1 (er1/er2a
clean-acceptance split), R2-2 (annotated er4 error member, the
POSITION×ERROR pairwise), R2-3 (Main runtime self-guard), R2-4
(projection rule wording) folded. Round 2 verdict: no third round
needed if the folds are mechanical — they are.

Confidence score: 0.92.
