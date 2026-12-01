# RESOLUTION-109 — Advisory lookup: javac-precision variant for member-level answers in excluded roots

Issue #109. Branch `issue-109-advisory-javac-precision` from origin/main @ 34f344b.
Plan: `docs/plans/PLAN-109.md` (three adversarial review rounds closed pre-implementation).

## The recorded decision (the issue's acceptance): BUILD

Grounded in the consumer requirement the issue asks for: its own motivation names
the consumer shape — "which members does the test-only class declare, with
javac-verified shapes" — and the #71 resolution records member-precision-in-
excluded-roots as the indexed follow-up candidate. The trigger's "re-triage when
the demo consumer surfaces a real need" is satisfied by the issue author's
direction to build now; the demo-wiring join itself stays follow-up work (the
parallel #108 CLI surface and #110 fact-mention join own their surfaces).

## What changed

- **`AdvisoryJavacIndex`** (new, package-private): the second, separately-cached
  compilation over ALL declared roots. Own `WeakHashMap` cache, own
  `ADVISORY_COMPILATIONS` counter — never sharing maps, units, or instances with
  the default promotion-serving `JavacSourceSymbolIndex` (#68 stays structural:
  no code path, no flag, no join can promote an excluded-root type through
  either index from the other). Unit set = the #71
  `AdvisoryDeclaredRootWalk`'s walked files (one site truth; the walk gained a
  behavior-identical package-private `filesByIdentity()` accessor).
- **`AdvisoryJavacPartitioner`** (new): the parse-only pre-pass (flat binary
  names of every named declaration; anonymous skipped, locals over-approximated
  by simple name — the safe direction) and the greedy conflict-free partition
  (`MAX_GROUPS=8` cap with a visible `advisory_group_cap` degradation;
  pre-pass failures isolated into a trailing group with
  `advisory_preparse_unresolved`, with a per-unit fallback when the whole-set
  parse fails).
- **`AdvisoryJavacAssembly`** (new): post-merge duplicate flagging (in place,
  stable order — the never-collapse contract) and the lookup maps.
- **`AdvisoryJavacMemberLookup`** (new, public): `resolve` (canonical or binary
  spelling; nested types as their own declarations; TOP_LEVEL/MEMBER surface
  only), `buildFailed`, `buildDiagnostics` (sanitized: the inherited temp-dir
  rule plus a repository-root `<repo>` rewrite). Answers are
  `AdvisoryMemberAnswer`/`AdvisoryTypeDeclaration`/`AdvisoryMember` records
  reusing `AdvisoryTypeLookup`'s non-strippable `DeclarationSite`; no fact
  constructor accepts them (the type-level non-conversion guarantee).
- **`JavacSourceSymbolIndex`**: the nested `Extractor` drops `private`
  (package-visible) and gains `rawTypesByFile()` — the advisory path extracts
  RAW (no per-group flagging); the default `finish()` path is byte-identical.
  The reviewed plan's physical hoist into a top-level `JavacIndexExtractor`
  was reduced to this visibility seam — same named extract/finish boundary,
  zero churn on the promotion-serving path; the PMD-forced extractions
  (partitioner, assembly) landed as separate classes instead.
- **Makefile**: test floor 1065 → 1088 (23 new cells in
  `AdvisoryJavacMemberLookupTest`).

## The two load-bearing spikes (recorded in PLAN-109)

1. One-task compilation POISONS duplicate FQCN declarations (the second
   declaration turns ERROR-kind with no members) — the never-collapse contract
   is impossible in one task.
2. Group partition + `generate()` on earlier groups + chained classpath
   preserves BOTH declarations with full member shapes; cross-group references
   resolve; missing dependencies surface as ERROR-kind member types (labeled).

## Evidence (EVIDENCE_109)

- Gates: `make adapter-test` green at 1088 executions (floor raised);
  `make java-lint` PASS (zero findings outside the reviewed baseline; the
  GodClass/parameter-list/generic-catch/empty-catch/CPD findings from the first
  lint run were closed by the partitioner/assembly extractions, a `GroupRun`
  parameter record, inventoried `@SuppressWarnings`, a best-effort-delete
  return, and a plain-loop re-expression of the duplicate row);
  `make evidence-validate` green.
- TDD: RED_109 (21 failing cells, M9/M10 green-by-stub) → GREEN_109
  (the minimal implementation, 23/23 green, `make java-lint` failing
  with the 7 findings the new code opened) → REFACTOR_109 (under the
  same green matrix: the PMD-forced extractions — partitioner,
  assembly, the `GroupRun` parameter record, inventoried catch
  annotations, the best-effort delete, and the plain-loop duplicate
  row — behavior identical, lint PASS) → EVIDENCE_109 (this commit).
  History note: the branch was rewritten to make the triple explicit;
  the original GREEN commit had fused the refactor and mis-scoped the
  M21 test expectation into EVIDENCE — both corrected in the rewrite,
  with the final tree unchanged.
- Mutation checks (each reverted after the run):
  - advisory units routed through `includesSourceFile` → M1 FAILS;
  - partition dropped (one task) → M4 FAILS (spike-1 poisoning);
  - resolve collapsed to one declaration → M4/M16 FAIL;
  - post-merge duplicate flagging dropped → M4 FAILS;
  - partition key on top-level canonical names only → M3b FAILS;
  - chained classpath dropped → M5 FAILS (after the fixture fix below);
  - `MAX_GROUPS` unbounded → M19 FAILS;
  - member `errorType` flag dropped → M6 FAILS;
  - advisory path incrementing the default `COMPILATIONS` → M8 FAILS;
  - site label stripped to null → M1 errors in the compact constructor;
  - pre-pass failures assigned to group 0 instead of the tail → M20 FAILS.
- Vacuous mutations (documented honestly):
  - sourcepath pointed at the repository root leaves M4 green (a group's own
    units shadow the sourcepath); the empty-sourcepath rule is defensive
    determinism — it keeps the chained classpath the single cross-group
    resolution channel — not behavior-load-bearing on this matrix;
  - collapsing only the binary lookup arm leaves M4 green (the canonical map
    still carries both duplicates) — the collapse mutation was re-run against
    the answer itself.
- Matrix refinement found BY a mutation (red-first fix): the original M5
  fixture had no duplicate FQCN, so both files landed in one group and the
  drop-chain mutation stayed green — the cell was rewritten to combine the
  duplicate-driven split with the cross-group reference (PLAN-109 amended).
- A GREEN bug caught by M3b: the lookup maps were keyed by the unflagged
  originals while the declarations list holds flagged copies — records compare
  by value, so binary-spelling queries silently dropped duplicate hits. Fixed
  by keying the maps with the flagged instances.
- M21's member-order expectation was corrected during GREEN (constructors are
  members in the default index's model, named after the owner) — a fix to the
  RED cell written in this change, not an edit to a pre-existing test.

## Residuals (documented, follow-up candidates)

- A cross-group reference to a DUPLICATED FQCN binds to the earliest group's
  classpath class; the referencing member carries no duplicate-state label.
- `module-info.java`/`package-info.java` are not advisory units (the walk
  excludes them); package annotations are out of the v1 surface.
- LOCAL/ANONYMOUS declarations do not resolve as their own declarations.
- Files the read layer cannot parse are not advisory-javac units.
- No separate test classpath: test-only dependencies resolve through the
  production classpath or surface as `errorType`.
- Member annotations and source positions are not exposed in the v1 record.
- Demo-consumer wiring, CLI exposure (#108), and the fact-mention join (#110)
  are parallel/follow-up surfaces.

## Implementation-review round 1 (REVIEW_109_IMPL_1, post-GREEN)

Eight findings, all addressed (commit follows EVIDENCE_109):

1. **buildFailed() semantics incoherence (Major)**: `javac_global_error`
   rows (javac errors with no source) and `missing_classpath` reached the
   shared `INTEGRITY_CODES` check while the maps were populated, making a
   served index read as failed — and contradicting the public javadoc.
   Fixed with a SCOPED failure-code set
   ({@code javac_unavailable, index_build_error, missing_source}) and a
   per-group remap of `javac_global_error` → `advisory_group_failed`
   (degradation is not failure); the javadoc now states both directions.
   This is also the recorded plan drift: PLAN-109 §1 said
   "INTEGRITY_CODES plus the two advisory codes" — the implemented
   scoping is stricter and is the authoritative contract.
2. **Repository-root scrub bypassed on exception paths (Major)**: the
   `<repo>` rewrite wrapped only compiler rows; `IOException`/
   `RuntimeException` messages went through the temp-dir scrub only.
   Fixed: the scrub is a shared static helper applied to every
   runtime-text message (exception paths included).
3. M22 now plants a SECOND corrupt class file directly under
   `java.io.tmpdir` outside the repository, pinning the inherited
   temp scrub independently of the new `<repo>` rewrite.
4. M20 is stack-size independent: the SOE trigger is depth-dependent,
   so the cell pins the containment contract on both outcomes (the
   pathological file either fails the pre-pass visibly or parses and
   resolves; the resolved group is unaffected either way).
5. M11 pins the exact first-resolve delta (1 on the single-group
   corpus), not just "second resolve adds nothing".
6. `advisory_group_failed` rows carry attribution (group unit count +
   first file name) — no absolute paths.
7. The `ADVISORY_CACHE.computeIfAbsent` single-flight semantics
   (monitor held across the whole build) documented as intentional,
   mirroring the default index's cache pattern.
8. Failure-row messages include the exception class and never render
   a bare `null`; the lookup's benign lazy-field race documented.

## CodeRabbit full review (PR #115) — CODERABBIT_115_1

Five findings (4 inline + 1 outside-diff), all addressed red-first
(cells M23/M24 + the M12 extension were RED before the fixes):

1. **Field-erasure gap (outside diff, Minor, Functional Correctness)**:
   a type-VARIABLE field mirror is not ERROR-kind, so
   `memberHasErrorType` returned `false` while the shape renderer
   erases to the (possibly unresolved) leftmost bound (JLS 4.6) —
   `class Box<T extends missing.Thing> { T value; }` surfaced a field
   with `errorType=false` and an unresolved shape. Fixed in the SHARED
   extractor (the executable branch already checked erasure): the
   field branch now checks `types.erasure`. Safe direction for the
   default index too (more abstention, never less); the full suite
   stayed green. Cell M23 pins both directions
   (`T extends missing.Thing` flagged; `T extends Number` unflagged).
2. **Walk omissions not advisory-local (CR-B)**: `missing_source_root`
   and `advisory_unparsed_unit` rows now ride the advisory build's own
   diagnostics (AGENTS: the surface that skips an input must show the
   skip). Neither code is in `FAILURE_CODES` — labeled omissions, not
   failures. M12 extended + cell M24.
3. **Post-`generate()` diagnostics lost (CR-C)**: generation can emit
   its own errors after the pre-generation snapshot; the newly emitted
   rows (and their per-file error codes) are now recorded without
   duplicating the earlier snapshot.
4. **Scrub coverage (CR-D)**: the scrub now rewrites every configured
   classpath entry and the application-classes directory to
   `<classpath-entry>` and every declared source root to its RELATIVE
   declared spelling (longest-path-first), beyond the repository-root
   `<repo>` rule — for compiler AND exception messages. The machinery
   moved to `AdvisoryDiagnosticScrubber` (PMD GodClass boundary;
   behavior identical).
5. **Site mapping recomputed at resolve time (CR-E)**: the
   declaration→site map is captured AT BUILD TIME keyed by the
   declaration file's absolute-normalized path (the exact key
   `TypeInfo.file` carries); the lookup does a plain map get — the
   deletion-between-walk-and-resolve divergence is structurally gone.

Floor raised to 1090 (+2 cells). Gates green: adapter-test 1090,
java-lint PASS, evidence-validate green.

## CodeRabbit full review, round 2 (PR #115) — CODERABBIT_115_2

Two findings, both addressed red-first (cells M25/M26 were RED before
the fixes):

1. **Forward references across groups (inline, Minor)**: a group's
   reference to a type declared ONLY in a LATER group — a
   non-duplicated SECONDARY type trapped in a collision-displaced file
   (e.g. the test file that duplicates `demo.Client` also declares
   `class Extra`, which a production file references) — resolved as an
   errorType. Fixed with ONE bounded recompilation round: groups whose
   captured diagnostics contain javac's `compiler.err.cant.resolve*`
   family recompile with EVERY group's generated output on the
   classpath (their own units shadow their own names; duplicate
   isolation and the cross-group duplicate-binding residual are
   unchanged). Multi-hop chains that would need more than one extra
   round stay labeled errorTypes (documented residual). Every group
   now generates its class output (the skip-last optimization would
   leave the round nothing to chain against; per-group directories
   make it safe). Cell M25 pins the shape end to end.
2. **Descriptor files silently excluded (outside diff, Minor)**:
   `package-info.java`/`module-info.java` dropped by the walk's filter
   with no record. The walk now records every excluded descriptor
   (root-relative spelling, `excludedDescriptorFiles()`), and the
   advisory build surfaces `advisory_descriptor_excluded` rows —
   advisory-local, never routed to `scan.diagnostics()`. Cell M26.

The group-compile loop (chaining, recompilation round, per-group
containment) moved to `AdvisoryJavacGroupCompiler` (PMD GodClass
boundary; behavior identical). Floor raised to 1092 (+2 cells). Gates
green: adapter-test 1092, java-lint PASS, evidence-validate green.

## CodeRabbit full review, round 3 (PR #115) — CODERABBIT_115_3

Six findings, all addressed (red-first where deterministically
testable — cells M27/M28 and the M4/M17 extensions were RED first):

1. **Descriptor-exclusion dedup (Minor)**: aliasing declared roots
   walked one physical `package-info.java` twice, emitting two
   exclusion entries. The walk now dedups by real-path identity
   (first spelling, most-specific root, retained) — cell M27.
2. **Absolute declaredPath leak (Minor)**: the scrubber rendered an
   absolute declared root verbatim. Absolute declared paths now render
   as the `<external>/<fileName>` spelling
   (`AdvisoryDiagnosticScrubber.safeDeclaredSpelling`), and the
   advisory omission rows render absolute root-relative file spellings
   repository-relative (`safeFileSpelling`) — cell M28 pins the
   unparsed-row path.
3. **Ambiguous duplicate attribution (Minor)**: the
   `duplicate_binary_name` row identified declarations by basename
   only. Each entry now carries its SITE spelling (the walked file's
   display path, safely rendered; basename fallback) — M4 extended.
4. **Failed recompilation loses first-pass declarations (Minor)**: the
   recompile path replaced the group's declarations before compiling;
   a contained failure would have dropped them. The first-pass list
   and the removed per-file error codes are saved and restored on
   failure (the failure row stays visible) — not deterministically
   triggerable in a test (round-1 success + recompile failure needs
   classpath-dependent failure), structurally fixed.
5. **Failed group's output chained (Nit)**: a failed group's (empty)
   directory is no longer added to the chained classpath — references
   to its types stay labeled errorTypes (the conservative direction),
   documented in the group compiler.
6. **Omission rows skipped on empty builds (Minor)**: the
   `missing_source_root`/`advisory_unparsed_unit`/
   `advisory_descriptor_excluded` rows now ride the EMPTY build too —
   M17 extended (a consumer learns WHICH root was missing).

`compileGroups`' recompilation round extracted into
`recompileUnresolved`/`removeErrorCodes` (PMD CognitiveComplexity
boundary; behavior identical). Floor raised to 1094 (+2 cells). Gates
green: adapter-test 1094, java-lint PASS, evidence-validate green.

## CodeRabbit full review, round 4 (PR #115) — CODERABBIT_115_4

One finding, addressed red-first (the M25 extension was RED first):

- **Stale first-pass rows after a successful recompilation (Minor)**:
  the first attempt's `cannot find symbol` rows stayed in
  `buildDiagnostics` against declarations the recompilation resolved.
  Each compilation attempt now tracks exactly the rows it added
  (`GroupAttempt`), and a SUCCESSFUL recompilation removes the first
  attempt's rows for that group (the resolved state is the reported
  state); a failed recompilation keeps them (M25 extended: the
  resolved declaration carries no stale error codes and no stale
  "cannot find symbol" rows remain).

Gates green: adapter-test 1094, java-lint PASS, evidence-validate
green.

## CodeRabbit unresolved-thread triage — CODERABBIT_115_5

The four unresolved review threads, triaged against the tree:

1. **PRRT_kwDOVi-Ers695Pr7** (round-1 CR-D, scrub coverage): fixed in
   CODERABBIT_115_1 (`AdvisoryDiagnosticScrubber` covers every
   classpath entry, the application-classes directory, and every
   declared source root, longest-path-first; exception paths
   included; cell M22 extended in round 3). Resolved.
2. **PRRT_kwDOVi-Ers695PsB** (round-1 CR-E, build-time site map):
   fixed in CODERABBIT_115_1 (the declaration→site map is captured
   at build time keyed by the exact `TypeInfo.file` path; no
   filesystem identity recomputation at lookup). Resolved.
3. **PRRT_kwDOVi-Ers696cG6** (round-2, forward references): fixed in
   CODERABBIT_115_2 (the bounded recompilation round; cell M25,
   extended in round 4 for row supersession). Resolved.
4. **PRRT_kwDOVi-Ers698Bk2** (round-3, no class files for chaining):
   the premise was PROBE-VERIFIED (a group with any compile error
   writes zero class files — even for error-free units), and fixed
   with the CLEAN-UNIT SUPPLEMENT: a group that succeeded but with
   errors gets its error-free units recompiled alone into a
   supplement directory whose output is what later groups chain
   against. Supplement failures record one
   `advisory_group_output_limited` summary row (never per-file rows —
   the error-free units' errors there are an artifact of their
   errored siblings' absence) and fall back to the conservative
   labeled direction. Cell M29 (red-first); M19's cost bound updated
   to MAX_GROUPS + 2 (the errored tail's supplement). The shared
   task-construction moved to a `newTask` helper (one options shape,
   no drift).

Floor raised to 1095 (+1 cell). Gates green: adapter-test 1095,
java-lint PASS, evidence-validate green.

## CodeRabbit re-review after the history rewrite — CODERABBIT_115_6

The re-review of the restructured branch raised two new findings on
the recompilation round; both fixed red-first (cells M30/M31):

1. **PRRT_kwDOVi-Ers6-DZ5N — the all-groups guard (Minor)**: the
   round was skipped when EVERY group had unresolved references, but
   a missing dependency in one group says nothing about another
   group's forward reference — in ordinary repositories (test roots
   importing test-only libraries) the forward-reference fix silently
   stopped working. The guard is replaced with a per-group condition:
   a group recompiles when ANOTHER group produced chainable output
   (clean compilation or a supplement). Cell M30 (the M25 shape plus
   a junit import so both groups are unresolved).
2. **PRRT_kwDOVi-Ers6-DZ5U — value-based removeAll (Minor)**: the
   round-4 supersession removed first-pass rows by VALUE, which also
   deleted the retry's own value-equal rows — a persisting error
   (e.g. a missing package) lost its fresh row, leaving the
   diagnostics and the per-declaration error codes in disagreement.
   The removal is now by IDENTITY (an IdentityHashMap-backed set of
   the first attempt's exact instances). Cell M31 (a persisting
   missing-package error keeps exactly one row after a successful
   recompilation).

The supplement machinery moved to `AdvisoryJavacSupplement` (PMD
GodClass boundary; behavior identical), with `newTask` and `GroupRun`
shared package-visibly.

Floor raised to 1097 (+2 cells). Gates green: adapter-test 1097,
java-lint PASS, evidence-validate green.

## Rebase onto main after PR #111 (issue #110) landed — MERGE_109

The branches are file-disjoint except the Makefile test floor: issue
#110 raised the floor 1065 → 1080; this branch raised it 1065 → 1097.
The merged floor is the union, 1080 + 32 = **1112** (989 default +
1 large + 122 sootup). Issue #110's `AdvisoryFactMentions` join arms
do not interact with the advisory javac index surfaces. Gates green
on the merge: adapter-test 1112, java-lint PASS, evidence-validate
green.

The merge's changed test scheduling exposed a LATENT race in a
pre-existing #87 test (not this branch's code):
`ServiceLoaderProviderEligibilityTest` was neither `@Isolated` nor
`SAME_THREAD`, but its `e17IndexDisabledFallsBackToClassfileBasis`
cell writes the `flpath.java.symbolindex` seam for its duration —
with `mode.default=concurrent`, the sibling
`sourceArmResolvesPublicProviderEligible` could read the flag
mid-window, fall through to the classfile arm, and fail with
`expected: <eligible> but was: <unknown>` (observed once on CI,
JDK 17/Linux; not reproducible in 10 local runs — a
millisecond window). Fixed by applying the repository's own
seam-ownership convention (the pattern of the twelve other
seam-writing classes): `@Isolated @Execution(SAME_THREAD)` on the
class — a scheduling-safety annotation only, no expectation or
fixture change.
