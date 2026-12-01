# PLAN-109 — Advisory lookup: javac-precision variant for member-level answers in excluded roots

Issue #109. Branch `issue-109-advisory-javac-precision` from origin/main @ 34f344b.
Test floor on main: **1065** executions (`make adapter-test`).

## Recorded decision (the issue's acceptance): BUILD

The issue is decision-heavy: build a javac-precision advisory variant, or
wontfix with the textual envelope as sufficient. **Decision: build.**

Grounding (the consumer requirement the issue asks for): the issue's own
motivation names the consumer shape — "which members does the test-only
class declare, with javac-verified shapes" — and the #71 resolution records
member-precision-in-excluded-roots as its indexed follow-up candidate. The
trigger's "re-triage when the demo consumer surfaces a real need" is
satisfied by the issue author's direction to build now (this session's
binding instruction); the demo-wiring join itself stays follow-up work
(parallel issues #108 CLI surface and #110 fact-mention join own their
surfaces). RESOLUTION-109 records the decision with this grounding.

## Preflight (probe-verified on this main, 2026-11-30, JDK 27)

- **#71's advisory surface**: `AdvisoryTypeLookup` walks every declared
  root via `AdvisoryDeclaredRootWalk` (FOLLOW_LINKS, real-path dedup,
  lexical governing root, `scopeLabel` = `<scope>/<included|excluded>`
  non-strippable on every `DeclarationSite`, admission computed
  independently as membership in the default scan's file set). It answers
  at top-level declaration-site granularity only: the read layer derives
  ONE first top-level type per file, and nested queries map to the
  enclosing top level with an unverified flag.
- **The javac index is included-only and promotion-serving**:
  `JavacSourceSymbolIndex.Inputs.units()` filters through
  `AnalysisContext.includesSourceFile`; its maps
  (`typesByCanonical/Binary/File`) back DEFINITE promotion; cached per
  context in `CACHE` (WeakHashMap); `COMPILATIONS` is the test seam for
  default builds; the seam gate is
  `-Dflpath.java.symbolindex=false` (default on).
- **SPIKE 1 (duplicate FQCN in one task) — one compilation CANNOT serve
  the never-collapse contract.** Two files declaring `demo.Client` (prod
  + test) in ONE JavacTask: javac emits `compiler.err.duplicate.class`,
  the SECOND declaration's `TypeElement.asType()` is ERROR-kind and its
  enclosed members do not extract. The default index never sees this
  because `includedSourceRoots()` filters to one scope; an all-declared-
  roots build sees it BY DESIGN (the test-stub-override pattern is a
  first-class #71 use case).
- **SPIKE 2 (group partition + chained classpath) — the contract holds.**
  Partitioning units into conflict-free groups (no two files in one group
  declare the same top-level FQCN) and compiling groups in order, with
  earlier groups' generated class output on later groups' classpath:
  BOTH `demo.Client` declarations extract with full member shapes
  (`String run(int)` vs `List<String> run(int)`); a test file's reference
  to a prod-only type resolves through the chained classpath; a genuinely
  missing dependency surfaces as `memberError=true` (ERROR-kind member
  type) — labeled uncertainty, never a fabricated shape. Two mechanical
  facts pinned by the spike: `task.analyze()` does NOT write class files
  (earlier groups need `task.generate()`), and `Trees.instance(task)`
  fails AFTER `generate()` (extraction must run before generate).
- **The extraction machinery is nested-private in `JavacSourceSymbolIndex`**
  (`Extractor` + `ElementReader` + `MemberTypeShapes` + `AnnotationRenderer`,
  ~500 lines). Duplicating it for the advisory build would fork type-shape
  truth; hoisting it is a behavior-identical move with PMD precedent
  (`JavacMemberDiagnostics`, `AdvisoryDeclaredRootWalk` were both
  PMD-forced extractions).
- **`SourceFile.path`** is carried by the walk's read layer, so walked
  files map to absolute paths for governing-root derivation.
- **Cost ceiling**: the issue prices a "second compilation over all
  declared roots". The group design keeps the common case at ONE analyze
  pass over all units (plus one cheap parse-only pre-pass and, only when
  duplicate FQCNs exist, `generate()` on earlier groups and one
  compilation per extra collision multiplicity).

## Design

### 1. A separate advisory javac index; the default index is untouched

New package-private class `AdvisoryJavacIndex` (one file):

- `static Optional<AdvisoryJavacIndex> of(AnalysisContext)` — lazy,
  cached per context in its OWN `WeakHashMap` (`ADVISORY_CACHE`), keyed
  separately from the promotion-serving `CACHE`. It NEVER shares maps,
  units, or instances with the default index (the issue's hard
  constraint; preserves #68 at the structural level).
- The unit set is `AdvisoryDeclaredRootWalk`'s walked files (all
  declared roots, any scope/inclusion, FOLLOW_LINKS, real-path dedup —
  the SAME site truth #71 walks; one source of declaration-site truth,
  so labels cannot drift between the two advisory surfaces). Files the
  read layer cannot parse are not javac units (documented residual:
  they stay visible through `AdvisoryTypeLookup.unparsedDeclaredFiles()`).
- Build = SPIKE-2 design: a parse-only pre-pass collects every unit's
  declared type identities; a greedy partition assigns each unit (in
  deterministic sorted-path order) to the lowest-indexed group where
  none of its identities is already present; groups compile in order,
  each an analyze pass with extraction, earlier groups'
  `generate()`d class output chained onto the classpath, so cross-group
  references (test extends prod) resolve and missing test-only
  dependencies surface as ERROR-kind member types.
- **Partition identity key (REVIEW_109_1 finding 2, amended by
  REVIEW_109_2 findings 1 and 10)**: the collision key is the FLAT
  BINARY NAME of every NAMED type declaration in the unit — top-level
  and member-nested — computed from the parse trees as
  `<package>.<TopLevel>$<Nested...>` (`$`-joined; a top-level `A$B`
  containing `C` and a top-level `A` containing member `B$C` both
  derive `pkg.A$B$C` and therefore partition apart — the prefix/suffix
  OVERLAP cell, probed empirically before commit per the AGENTS
  boundary rule). LOCAL classes are included by simple name
  (over-approximation: a false collision costs one extra group, never
  a poisoning); ANONYMOUS classes are skipped (no name pre-analysis).
  `module-info.java`/`package-info.java` are NOT advisory units at all
  — the #71 walk excludes them (`isDescriptorSource`), recorded as a
  residual (REVIEW_109_2 finding 1: the earlier singleton-identity
  rule was dead design). The partition is an OPTIMIZATION whose
  failure mode is the VISIBLE spike-1 duplicate-class poisoning
  (errorTypes + javac error codes), never silent corruption.
- **Pre-pass failure containment (REVIEW_109_1 finding 3)**: a unit
  whose pre-pass parse throws, or yields zero declared type
  identities, is never silently dropped and never enters a resolved
  group (its unregistered identities could poison another
  declaration). It is recorded with an advisory-local
  `advisory_preparse_unresolved` diagnostic and assigned to the
  trailing UNRESOLVED-IDENTITY group, compiled last with every prior
  group's output on the classpath: collisions among unresolved-identity
  files surface there as errorTypes and javac error codes — visible,
  labeled, never a silent skip and never a poisoning of resolved
  groups.
- **Cost cap (REVIEW_109_1 finding 4)**: when the partition would
  exceed `MAX_GROUPS = 8` groups, the colliding files beyond the cap
  are moved into the trailing unresolved-identity group (compiled
  last, labeled): their duplicate declarations still post-merge-flag
  `duplicateBinaryName` (below), and any duplicate-class poisoning
  among them surfaces as errorTypes/javac error codes — the
  labeled-uncertainty direction. A `advisory_group_cap` advisory-local
  diagnostic records the degradation. N-way duplicates (generated
  corpora) therefore cost at most MAX_GROUPS compilations plus one
  labeled tail group, never N.
- **Cross-group duplicate flagging (REVIEW_109_1 finding 1)**:
  `Extractor.flagDuplicates` runs per extraction (per group), where
  the partition guarantees no collision — so the advisory index
  post-merges: after all groups extract, the merged `TypeInfo` list is
  grouped by binary name (mirroring `flagDuplicates`/`flaggedCopy`),
  and every colliding entry is flagged `duplicateBinaryName=true` with
  ONE merged advisory-local `duplicate_binary_name` diagnostic. The
  binary-name grouping is a FLAGGING LOOKUP ONLY (REVIEW_109_3
  finding 3): entries are flagged IN PLACE (`flaggedCopy` per entry,
  stable) — the grouped map is never re-flattened into the answer,
  whose order is exclusively the §3/M21 contract. The never-collapse
  contract is served by the merge, not by the shared per-group
  flagging.
- Extraction reuses the hoisted `JavacIndexExtractor` (see §2): the
  advisory index holds the SAME record shapes (`TypeInfo`/`MemberInfo`)
  plus per-group diagnostics.
- **Per-group failure policy (REVIEW_109_2 finding 4, amended by
  REVIEW_109_3 finding 2)**: one group's compilation failing (a throw,
  or an unmappable-source row attributed to the chained temp
  classpath) DEGRADES that group only — the per-group catch mirrors
  the default build's EXACT catch set, `IOException | RuntimeException`
  PLUS `StackOverflowError` (the tail group holding pre-parse-failure
  files is the most likely thrower) — an advisory-local diagnostic
  records it, the group's extraction is skipped, and previously
  extracted groups KEEP their maps (an advisory answer may be partial
  with the gap visible in `buildDiagnostics()`, mirroring the #25
  partial-index lesson). The outer catch still emits
  `index_build_error` when NOTHING extracted.
- **Temp-dir lifecycle (REVIEW_109_2 finding 5)**: ONE parent temp
  directory with per-group subdirectories, deleted in the outermost
  `finally` (a per-group `finally` would delete the classpath the
  next group needs); the FINAL group skips `generate()` (nothing
  chains after it — cheaper, and avoids overwriting an earlier
  group's duplicate-FQCN class file).
- **Sourcepath isolation (REVIEW_109_2 finding 6)**: every group
  compilation reuses the default's empty-temp-`-sourcepath` options
  construction with the chained class directory appended to
  `-classpath` — javac must never auto-load other groups' sources
  from a sourcepath (that would silently defeat the partition).
- Failure modes mirror the default build, advisory-local:
  `javac_unavailable`, `index_build_error`, `missing_source_root`
  (per missing declared root), `javac_global_error`,
  `missing_classpath`, `release_clamped`, per-file error codes, plus
  the advisory-specific `advisory_preparse_unresolved` and
  `advisory_group_cap` (REVIEW_109_2 finding 11: the classpath and
  release diagnosis are shared with the default build). NONE of it is
  ever routed to `scan.diagnostics()` (the isUnique blast radius).
  `buildFailed()` mirrors the default integrity-code contract (the
  shared `INTEGRITY_CODES` set plus the two advisory codes); a failed
  build serves empty maps fail-visibly. A context with NO declared
  roots, or zero walked units, mirrors the default `missing_source`
  contract: advisory-local diagnostic, empty maps, `buildFailed()`
  true. The seam gate OFF (`flpath.java.symbolindex=false`) is a
  clean ABSENCE (mirroring the default `of()` returning an empty
  Optional): resolve empty, `buildFailed()` false — a disabled seam is
  not an integrity failure (REVIEW_109_1 finding 6).
- New test seam `ADVISORY_COMPILATIONS` (AtomicLong, counts group
  analyze passes). The default `COMPILATIONS` seam is NOT incremented
  by the advisory path — that non-perturbation is itself pinned by
  test. The seam gate `flpath.java.symbolindex=false` disables the
  advisory index too (one javac seam, one opt-out).

### 2. Hoist the extraction machinery (behavior-identical refactor, two seams)

`Extractor` (with `ElementReader`, `MemberTypeShapes`,
`AnnotationRenderer`, unchanged) moves from nested-private in
`JavacSourceSymbolIndex` to top-level package-private
`JavacIndexExtractor`, SPLIT AT A NAMED SEAM (REVIEW_109_2 finding 3):
`extract(...)` returns the raw per-file `TypeInfo` lists and
diagnostic/error-code maps (NO duplicate flagging), while the DEFAULT
path keeps its own `finish`/assemble step (per-build `flagDuplicates`,
`flaggedCopy`, index construction) so the default index's behavior and
diagnostics are byte-identical. The compile-loop scaffolding —
`options(...)` (parameterized for the chained classpath), temp-dir
creation/deletion, `DiagnosticCollector` wiring,
`addCompilerDiagnostics`, `recordErrorCodesByFile`, and the
unmappable-source check — is folded into shared package-private
helpers so the advisory group loop does not fork ~40 lines of
`compile()` (CPD). `IndexRenderer`, the records, `IMPLICIT_SUPERTYPES`
and `JavacMemberDiagnostics` are already package-visible with external
consumers — no visibility change needed.

### 3. Public surface: `AdvisoryJavacMemberLookup` (one new public file)

- `static AdvisoryJavacMemberLookup of(AnalysisContext context)` —
  cheap holder; the advisory index builds lazily on first resolve.
- `Optional<AdvisoryMemberAnswer> resolve(String canonicalOrBinaryName)`
  — javac-precision name resolution: the advisory index's canonical and
  binary maps resolve the query NATIVELY, including NESTED types as
  their own declarations with their own members (beyond #71's
  enclosing-top-level + unverified-flag answer), and SECONDARY
  top-level types in a file (beyond the read layer's first-type-only
  envelope). The own-declaration surface is restricted to TOP_LEVEL
  and MEMBER nesting kinds (REVIEW_109_2 finding 2): LOCAL and
  ANONYMOUS declarations have no usable qualified name and are
  excluded — a query naming only those resolves empty (documented
  residual). Duplicate declarations are never collapsed: every
  declaration site is a separate `AdvisoryTypeDeclaration`.
- **Ordering contract (REVIEW_109_2 finding 7)**: the partition input
  is sorted by `path.toString()` natural String order (NOT
  `Path.compareTo`, which is segment-wise); the answer's
  `declarations` are ordered by group index, then per-file declaration
  order; `members` are in source declaration order. Deterministic,
  implementation-pinned like PLAN-71's site order.
- `boolean buildFailed()` + `List<String> buildDiagnostics()` —
  advisory-local. Sanitization is MECHANICAL, not asserted
  (REVIEW_109_2 finding 9): beyond the default's per-row path rules,
  every MESSAGE string is scrubbed — occurrences of the advisory
  build's temp-directory roots and the repository root are rewritten
  to markers (`<tmp>`, repo-relative) before the row is added, because
  javac messages about the chained classpath embed absolute temp
  paths (`bad class file: /var/folders/...`). Pinned by a test cell.
- Records (public, nested, none accepted by any fact constructor — the
  type-level non-conversion guarantee, same as #71):
  - `AdvisoryMemberAnswer(requestedName, declarations)` — the resolved
    name spellings are PER DECLARATION (REVIEW_109_2 finding 2: one
    query string can be type A's canonical name AND type B's binary
    name, so there is no one shared `typeName`; each declaration
    carries its own `canonicalName`/`binaryName` as the truth);
  - `AdvisoryTypeDeclaration(DeclarationSite site, String canonicalName,
    String binaryName, String nestingKind, String declarationKind,
    boolean errorType, boolean duplicateBinaryName,
    List<String> javacErrorCodes, List<AdvisoryMember> members)` —
    `site` REUSES `AdvisoryTypeLookup.AdvisoryTypeAnswer.DeclarationSite`
    (the non-strippable `scopeLabel` compact-constructor contract is
    inherited, not re-implemented — one label encoder, no drift);
  - `AdvisoryMember(name, kind, access, publicMember, errorType,
    parameterTypes, returnType, parameterBinaryTypes,
    returnBinaryType)` — javac-verified shapes; `errorType` carries the
    labeled-uncertainty contract (present, flagged, never fabricated,
    never silently dropped).
- Site derivation per declaration (REVIEW_109_1 finding 8: REUSE the
  walk, never re-derive): each declaration's `TypeInfo.file` is matched
  to its `AdvisoryDeclaredRootWalk.WalkedFile` by real-path identity —
  the units ARE the walked files, so the match is total by
  construction; the site's governing root, display path, and admission
  all come from the `WalkedFile` (the #71 truth, one encoder, no
  drift under symlink aliasing). `AdvisoryDeclaredRootWalk` gains ONE
  package-private identity-based accessor
  (`Optional<WalkedFile> walkedFile(Path)`) for this —
  behavior-identical, the entries are already computed inside
  `walked()`; the identity function is `realIdentity` (real path with
  the lexical fallback) so a file deleted between walk and compile
  still matches. The `javacErrorCodes` join uses the OTHER, stated key
  (REVIEW_109_2 finding 12): lexical absolute-normalized equality
  against `TypeInfo.file` — the same path javac's `errorCodesByFile`
  rows are keyed by (the unit paths handed to the task), so the two
  joins never silently diverge.

### 4. Non-contamination (the #68 structural guarantee, restated)

(i) The default index's `CACHE`, units, and maps are untouched — the
advisory build is a separate object graph reachable only through
`AdvisoryJavacMemberLookup`; (ii) the default `COMPILATIONS` seam does
not move; (iii) the default scan's facts and `diagnostics()` are
byte-identical with and without a prior advisory member resolve; (iv)
advisory answers carry required scope labels and are not accepted by
any fact constructor.

## Test matrix (new class `AdvisoryJavacMemberLookupTest`)

| # | Cell | Expected |
|---|------|----------|
| M1 | test-only class in an excluded/out-of-scope root, analysisScope=PRODUCTION (the CVE shape) | resolved with javac-verified member shapes; one site labeled from the test root, `admittedToDefaultFacts()=false` |
| M2 | type in the included production root | resolved, `production/included`, admitted; member shapes EQUAL the default index's `MemberInfo` shapes for the same type (precision consistency) |
| M3 | nested type queried by binary `demo.Outer$Inner` AND dotted `demo.Outer.Inner` | resolves as its OWN declaration with its own members (no unverified flag — javac-verified) |
| M3b | flat-name OVERLAP: one file declares top-level `demo.Outer$Inner` (a `$` in the simple name), ANOTHER declares `demo.Outer` with nested member `Inner` (both flat `demo.Outer$Inner`) | the two files partition apart (no duplicate-class poisoning); each resolves via its own spelling — the top-level one as `demo.Outer$Inner`, the nested one as `demo.Outer.Inner`/binary `demo.Outer$Inner` — both sites labeled |
| M4 | SAME FQCN declared in a production root AND a test root (duplicate, spike-2 shape: differing `run` signatures) | TWO declarations, never collapsed, both `duplicateBinaryName=true`, each site its own label, BOTH shapes present and distinct |
| M5 | duplicate-driven split × cross-group reference: the SAME FQCN in prod + test roots (forcing the group split), the test declaration referencing a prod-only type | the cross-group shape resolves through the chained classpath (`errorType=false`, exact `demo.Util` shapes); the answer carries BOTH duplicate declarations (EVIDENCE amendment: the original no-duplicate fixture put both files in ONE group, so the chained classpath was never exercised — the drop-chain mutation stayed green and exposed the cell's weakness; red-first fix) |
| M6 | member whose type is a missing test-only dependency | member present, `errorType=true`, the file's javac error code in `javacErrorCodes` — labeled, not fabricated, not dropped |
| M7 | label present and well-formed on every declaration (inherited compact contract) | implicit; pinned by M1/M2/M4 values |
| M8 | non-contamination: full `JavaAnalysisAdapter.analyze` output (facts + `diagnostics()`) identical with and without a prior advisory resolve; default `COMPILATIONS` unchanged; default index `type(<excluded type>)` stays empty | identical |
| M9 | seam opt-out (`flpath.java.symbolindex=false`): clean absence | resolve empty, `buildFailed()` false, no diagnostics — mirrors the default `of()` empty Optional |
| M9b | javac unavailable (`COMPILER` seam → null) | resolve empty, `buildFailed()` true, `javac_unavailable` in `buildDiagnostics()`, no throw |
| M10 | query miss (no such type anywhere) | empty Optional |
| M11 | caching: resolve twice on one context | `ADVISORY_COMPILATIONS` UNCHANGED by the second resolve (the first resolve's delta equals the corpus's group count) |
| M12 | a declared root directory missing | recorded in `AdvisoryTypeLookup.missingDeclaredRoots()` (shared walk); other roots still resolve |
| M13 | a file with TWO top-level types (secondary invisible to the read layer) | BOTH resolve with members — javac precision beyond the #71 envelope, same site label |
| M14 | E2E CVE-shape: production app + test-only `demo.VulnerableClient` with members; advisory member resolve + `AdvisoryTypeLookup.resolve` agreement on the site label | member answer's site label == the type answer's site label; default facts unchanged |
| M15 | symlinked aliasing declared roots (real-path dedup) | ONE declaration per physical file; site taken from the walked file (no re-derivation drift) |
| M16 | SAME FQCN in a production root AND TWO test roots (three-way duplicate) | THREE declarations, never collapsed, all `duplicateBinaryName=true`, each with its own label; the partition yields three groups (within the cap) |
| M17 | context with NO declared roots (and: declared roots, zero units) | mirrors the default `missing_source` contract: advisory-local diagnostic, empty resolve, `buildFailed()` true — never a silent clean-empty |
| M18 | `analysisScope=TEST`: production root out of scope, test root in scope | the test-root type resolves admitted=true `test/included`; the production type resolves `production/excluded`(labeled) not admitted — the mirror of M1 |
| M19 | generated-root duplicate stubs beyond `MAX_GROUPS` (e.g. 10 generated roots declaring one FQCN) | cost capped: ≤ `MAX_GROUPS`+1 compilations; the overflow declarations still present, post-merge duplicate-flagged, errorTypes/javac codes labeled where poisoned; `advisory_group_cap` diagnostic recorded |
| M20 | a unit that fails the pre-pass parse (or yields zero declared types) | `advisory_preparse_unresolved` diagnostic; the file's declarations (if javac recovers any) carry errorTypes/javac codes — never silently dropped, never poisoning a resolved group |
| M21 | ordering: duplicate declarations across groups + two declarations in one file | `declarations` ordered by group index then per-file declaration order; `members` in source order; partition input sorted by `path.toString()` natural order — deterministic, implementation-pinned |
| M22 | sanitization: a corrupt class file planted on a classpath entry the test controls — one under `java.io.tmpdir` (pins the inherited temp scrub) and one under the repository root (pins the new repo scrub) | NO absolute host path anywhere in `buildDiagnostics()` — temp roots and repo root scrubbed to markers (the chained dirs themselves are not claimed to be exercised: javac never marks its own generated classes bad) |

Pairwise: M4×M8 (duplicate × non-contamination), M3×M1 (nested ×
excluded root), M6×M4 (error member × duplicate context), M13×M1
(secondary type × excluded root), M16×M19 (N-way duplicate × cost cap),
M2×M18 (admitted type × inverted scope).

### REVIEW_109_1 amendments (adversarial plan-review round)

Findings 1–10 addressed: cross-group duplicate flagging moved to a
post-merge step (finding 1, Critical); partition key changed to flat
binary names of every declaration (finding 2); pre-pass failure
containment via the trailing unresolved-identity group +
`advisory_preparse_unresolved` (finding 3); `MAX_GROUPS` cost cap +
`advisory_group_cap` (finding 4); matrix cells M16–M20 added and M9
split (findings 5, 6); cross-group references to a duplicated FQCN
documented as a residual (finding 7); site derivation mandated to
REUSE `WalkedFile` via an identity accessor (finding 8); PMD placement
note for the hoisted extractor (finding 9, Gates); M11 reworded to an
exact-delta assertion (finding 10).

### REVIEW_109_2 amendments (adversarial plan-review round 2)

Findings 1–12 addressed: module-info/package-info are not advisory
units (the walk excludes them — the singleton-identity rule was dead
design, now a residual) and package annotations are out of the v1
surface (finding 1); resolve restricted to TOP_LEVEL/MEMBER nesting
kinds, `typeName` dropped for per-declaration spellings (finding 2);
the hoist split at a named `extract`/`finish` seam with shared
compile-loop scaffolding to avoid CPD (finding 3); per-group failure
policy — degrade the group, keep the rest (finding 4); one parent temp
dir with per-group subdirs, tail group skips `generate()` (finding 5);
empty-sourcepath isolation pinned with an EVIDENCE mutation (finding
6); full ordering contract pinned + M21 (finding 7); RED set corrected
to M1–M22 with M9/M10 green-by-stub (finding 8); mechanical message
scrubbing + M22 (finding 9); pre-pass flat-name derivation spec'd
(anonymous skipped, locals included as over-approximation) with the
`$`-overlap probe mandated (finding 10); `release_clamped` and
`missing_classpath` added to the advisory diagnostic set (finding 11);
both join keys stated — `realIdentity` for the site join, lexical
absolute-normalized for error codes (finding 12).

### REVIEW_109_3 amendments (adversarial plan-review round 3)

Findings 1–4 addressed: the `$`-overlap cell added as M3b (the mutation
check was vacuous without it — finding 1); the per-group catch set
pinned to the default's exact set INCLUDING `StackOverflowError`
(finding 2); post-merge flagging clarified as an in-place flagging
lookup that never reorders the answer (finding 3); M22's trigger
rewritten to corrupt class files on test-controlled classpath entries
under `java.io.tmpdir` and the repository root — the chained dirs are
not claimed to be exercised (finding 4). Architecture unchanged.

## TDD items

1. **RED_109** — all cells M1–M22 (including M9b) in
   `AdvisoryJavacMemberLookupTest`,
   plus a behavior-neutral compile stub `AdvisoryJavacMemberLookup`
   (`resolve` empty, `buildFailed` false, `buildDiagnostics` empty).
   The RED commit message lists the exact failing set — M1–M8, M9b,
   M11–M22 (M3b included) — and the green-by-stub set: M9 (the stub's
   empty resolve and false `buildFailed` equal the clean-absence
   expectation) and M10 (no answer exists to assert on).
2. **GREEN_109** — minimal implementation: the `JavacIndexExtractor`
   hoist (behavior-identical, under green), `AdvisoryJavacIndex`
   (partition + chained groups + separate cache), the
   `AdvisoryDeclaredRootWalk` membership accessor, the public lookup
   and records.
3. **EVIDENCE_109** — gates receipt, mutation checks (route the
   advisory build's units through `includesSourceFile` → M1 fails;
   collapse duplicate declarations → M4 fails; drop the post-merge
   duplicate flagging → M4's `duplicateBinaryName` fails; partition on
   top-level canonical names instead of flat binary names → the
   `A$B`/nested-`A.B` collision cell (M3b) fails; drop the chained
   classpath → M5 fails; drop `generate()` on earlier groups → M5
   fails; share the default `CACHE` → M8's COMPILATIONS pin fails;
   strip a site label → M7/M1 constructor fails; drop the errorType
   flag → M6 fails; drop the partition (one task) → M4 fails with the
   spike-1 duplicate-class poisoning; drop the pre-pass failure
   containment → M20 fails; raise MAX_GROUPS to unbounded → M19's cap
   assertion fails), RESOLUTION-109.md (records the BUILD decision),
   Makefile floor raise.

Zero edits to existing tests. No changes to the default index's unit
set, maps, `of()`, `includesSourceFile`, ServiceLoader surfaces, or the
CLI (#108) and fact-mention join (#110) surfaces.

## Gates (after every item)

- `make adapter-test` — floor 1065, raised from observed.
- `make java-lint` — zero findings (watch GodClass on
  `JavacSourceSymbolIndex` after the hoist — it should SHRINK; the
  hoisted `JavacIndexExtractor` may itself trip GodClass — if PMD
  forces a placement change, keep behavior identical and document the
  placement in the commit message per the AGENTS rule).
- `make evidence-validate`.

## Residuals (documented, follow-up candidates)

- `module-info.java` and `package-info.java` are not advisory units
  (the #71 walk excludes them; visible only textually). Package
  annotations (`packageAnnotationsByFile`) are therefore out of the
  v1 advisory surface.
- LOCAL and ANONYMOUS declarations are not resolvable as their own
  declarations (no usable qualified name); a query naming only those
  resolves empty. Over-partition from local-class name
  over-approximation costs at most extra groups; any residual
  under-partition surfaces as the VISIBLE duplicate-class poisoning,
  never silent corruption.
- A cross-group reference to a DUPLICATED FQCN (declared in groups 1
  and 2, referenced from group 3) binds to the earliest group's
  classpath class; the referencing member's shape is then accurate
  for that binding but carries no duplicate-state label of its own —
  documented residual (REVIEW_109_1 finding 7).
- Files the read layer cannot parse are not advisory-javac units (they
  stay textual-visible via `unparsedDeclaredFiles()`).
- No separate test classpath: test-only dependencies resolve through
  the production classpath or surface as `errorType` (labeled). A
  test-classpath input is follow-up if a consumer needs clean test-dep
  resolution.
- Member annotations and source positions are not exposed in the v1
  advisory member record (the underlying `MemberInfo` carries them;
  extending the record is additive).
- `generate()` on earlier groups writes class files to a temp dir
  (deleted in `finally`, like the default build's temp dirs); the cost
  is capped by `MAX_GROUPS`.
- Demo-consumer wiring and CLI exposure are #108/#110/parallel work.

## Confidence

**0.78.** The two load-bearing technical unknowns were spiked, not
assumed: duplicate-FQCN poisoning in one task (spike 1) and the
group-partition + chained-classpath fix (spike 2). The non-contamination
contract is structural (separate object graph, separate cache, separate
compilation counter) and mirrors the landed #71 pattern. Two adversarial
review rounds closed the post-merge duplicate flagging, flat-binary
partition key (module-info dead rule removed), pre-pass failure
containment, cost cap, per-group failure policy, temp-dir lifecycle,
sourcepath isolation, ordering, sanitization, and join-key holes before
implementation. Deductions: the flat-binary partition and
unresolved-identity tail group are designed against javac's
duplicate-class semantics but their edge cells (partial parse recovery,
local-class name over-approximation, three-way chains) are pinned by
tests derived from the design rather than observed corpora; the hoisted
extractor is a mechanical refactor but touches the promotion-serving
path (mitigated: the full suite runs green under it, and the default
path keeps its own `finish` step).
