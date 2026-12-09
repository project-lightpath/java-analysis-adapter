# RESOLUTION-191 — Member types of implicit classes keep flat names in classic-arm facts (ic3 residual)

Issue #191 (residual from #165 L4 / #187). Branch
`issue-191-implicit-member-names`, plan `docs/plans/PLAN-191.md`
(2 revisions: initial + r1 folding the adversarial plan review, verdict
PLAN-REWORK → all findings folded).

## What changed

1. **`SourceMetadataScannerState.SourceFile.implicitClass`** (additive
   record component): set `true` only in the compact branch of
   `SourceMetadataScannerTextLayer07.read` — the routed outcome, with
   the release gate applied there. Pre-25 and non-compact files pass
   `false`; their rendering is byte-identical.
2. **`computeTypeContaining`** (TextLayer16): for an implicit-class
   file the implicit class is the owner-chain ROOT — a member type
   renders `Nested$Helper`, nested-in-nested
   `Nested$Helper$Inner`, a local class in a member type's method
   `Nested$Helper$1L`, a local class directly in an implicit-class
   method `Nested$1L`. The textual extraction now joins to the binary
   name javac compiles and the index already pins
   (`Java25ResolverAccuracyTest` ic3, MEMBER entry `Nested$Helper`).
3. **`isLocalType`/`localTypeOrdinal`**: a null-textual-enclosing type
   in an implicit file is local iff brace depth > 0 and it is not
   inside an anonymous body (the plan-review-r1 finding-4 guard — such
   types stay unresolvable-abstain rather than resolving the literal
   `"unknown"`). The null-enclosing ordinal counts same-named
   null-enclosing locals declared earlier (javac's per-name `$1L,
   $2L` discipline, probe-verified).
4. **`FrameworkMainMethodScanning.chainTypeNames`**: ONE name for the
   innermost chain type through `typeContaining` (was a flat fold).
   Compact members resolve `Nested$Helper` — a sibling top-level
   `Helper`'s supertypes no longer shadow-decline the member's main
   (j29h). For NORMAL files, local-class chains now render with the
   ordinal, resolve in the declared-name set, and their inherited
   members are consulted — closing a latent FALSE classic-main
   emission (j29j: a local class whose supertype declares a member
   `String` shadows the parameter, JLS 6.5/8.1; the flat fold
   `Outer$L` matched nothing, so the main wrongly emitted).
5. **`factOwner`** (implicit-gated `ownerTypeFor`, ReflectionLayer00):
   bean-producer identities name the TRUE owner — `BeanCandidate`
   carries `ownerType`; the producer `candidateId`, `target()`, the
   SpringFacts/Identity caller derivations, and the SootUp repository
   type match use it. `BoundedFrameworkModelRouteFacts:55` (route
   callee) switched as well — protected-but-unreachable for implicit
   files today (the `classAnnotationBlock` gap below), so no cell can
   pin it; verified by inspection (implementation review r1 finding 1).
   Normal files: `factOwner == file.typeName()`, byte-identical
   (plan review r1 finding 1, j29i).
6. **Newly emitting (correct, documented)**: the launch-protocol arm
   and `JavacFrameworkMemberLookup` mirrors resolve compact member
   owners through the same-file index filter — `MemberLaunch$Helper#
   main` emits as `jvm-launch-protocol-entrypoint` (e2e cell; the
   binary exists and launches).

## TDD

- RED_191_01 (9b5ea9bd): 8 default-lane cells, all failing on the flat
  spelling (`Helper#main`, `Helper$Inner#main`, the j29c collapse onto
  `Nested#main`, the j29d double `Helper#main` collision, flat `L#main`,
  flat `Helper#go`, the j29h false shadow decline), plus the java25
  e2e cell (flat `Helper#main` indistinguishable from the real
  sibling's fact).
- RED_191_02 + PLAN rev r1 (d1bb0c74): plan-review findings folded;
  cells j29f2/f3/i/j/k added (j29i RED non-vacuously:
  `ids: [Nested#produce()]`).
- GREEN_191_01 (c16ac084): the fix; 13/13 default-lane cells green,
  java25 e2e green.
- Implementation review r1 (session ses_da95c75d2ffe2VeS78sTE9u20D,
  verdict REWORK — docs-and-perimeter): finding 1 folded (the promised
  route `factOwner` switch applied to `BoundedFrameworkModelRouteFacts`
  and the plan corrected — no j29i2 cell, the seam is unreachable for
  compact files); finding 2 enumerated (enum-constant-body binary
  spelling); finding 3 folded as added pins — j29l (normal-file
  local-class classic main positive control), j29m (lambda × local
  pairwise cell), and the anonymous-guard pin in
  ScannerExtractionCacheTest (deletion fails it); finding 4's
  normal-file twin path enumerated; findings 5/6 folded into the
  residual wording. 
- Implementation review r2 (session ses_da940cc6bffeBYOrpj4lTysV6y,
  verdict REWORK — one finding): the Quarkus generated-source seam
  (gated only on `file.generated()`) was a LIVE wrong-owner DEFINITE
  for compact member methods — FIXED by the `factOwner` switch in
  `BoundedFrameworkModelGeneratedFacts` (callee, caller, evidence
  symbol), RED-first via j29n (`Gen#go` DEFINITE pre-fix →
  `Gen$Helper#go` post-fix); the residual's blanket "never a
  wrong-owner fact" claim corrected to cover route/proxy only.
- Implementation review r3 (session ses_a92b20f6ffeiWHtGnxwOSlk2R,
  verdict REWORK — docs-and-residual only, no code defect; the
  round-2 fold itself verified complete and j29n re-run green):
  finding 1 folded (PLAN-191 §2.5's stale generated-source residual
  bullet removed — it contradicted the round-2 fix in the same
  section); finding 2 folded (the reactive-contract delegation
  spelling joins `ownerType`; the fragment-map type-identity keying
  enumerated as consistent-by-construction); finding 3 folded (the
  Quarkus constructor-injection seam on compact member classes
  enumerated — safe-direction absence, annotation-only gate).
- Implementation review r4 (session ses_da9187b9bffec6TNuGcK5Zc1mP,
  verdict REWORK — two one-line doc corrections, no code defect;
  rounds 1-3 folds verified against the code): the PLAN §2.5
  trailing sentence's stale "generated" removed (j29n pins that
  site), and the constructor-injection residual's "never extracted"
  corrected with the j29c self-named-shape exception (the member
  constructor IS extracted through the implicit-class anchor when the
  member is named like the implicit class, and is correctly owned via
  the typeContaining site owner).
- CodeRabbit PR #198 full review (three findings, all folded at
  REVIEW_191_05): (1) the null-enclosing local-ordinal recount in
  `localTypeOrdinal` was cubic on many same-named locals — replaced
  with one declaration-order pass, behavior-identical; (2) j29k was
  runtime-flaky — under a real-25 runtime the colliding literal
  correctly resolves DEFINITE to the top-level `Helper` (a binary-name
  literal), so the cell now branches on the runtime release and the
  residual wording distinguishes binary-name correctness from the
  site-scope-unaware SIMPLE-name resolution; (3) the
  `SourceMetadataScannerFileExtracts` reuse guard validated raw source
  only, but `typeContaining` is now implicit-class-mode-dependent —
  the routing flag joined the reuse contract (same bytes route compact
  at release 25 and normal below it).
- CodeRabbit PR #198 round 2 + plan reviews r6-r8 (sessions
  ses_da536f7d0ffeNceL6H4xNAUgLD, ses_da5291b7dffegy1o1LSVhG4Wfe,
  ses_da51ba18effeRWL2AKy8sFDP34; verdicts PLAN-REWORK ×2 then
  PLAN-SHIP): the per-request ordinal pass (even the single-pass
  REVIEW_191_05 fold) was still O(N·D²) — replaced by ONE per-file
  declaration-order table memoized in `FileExtracts`
  (`buildLocalOrdinals`, both former `localTypeOrdinal` branches are
  lookups; call-site identical, the method-level contract tightens to
  1 for non-locals — dead at both guarded call sites), pinned by the
  empirically calibrated scaling cell j29o — a large-N CORRECTNESS
  cell (N=2000, all ordinal spellings asserted, @Timeout(600) hang
  guard) after THREE wall-clock oracle designs were tried and
  rejected with receipts (absolute, lane-conditioned, in-run ratio —
  all defeated by 15× minute-scale load variance on the dev
  workstation; post-fix is near-linear uncontended: N=2400 in ~4.1 s).
  The residual consolidated into the binary-name vs source-name split
  above.
- j29k re-scoped in GREEN: the reflection-target surface stays
  UNPROVEN on the colliding simple name (clamped default-lane index
  reads the compact member as a top-level duplicate →
  `duplicate_target`) — the collision-safety contract; the originally
  drafted in-scope-resolution assertion was not the ladder's behavior
  (the index's simple-name lookup is site-scope-unaware, see
  residuals).
- No REFACTOR admitted: the implicit and normal folds differ in
  first-element ordinal semantics; unifying them needs a synthetic
  `TypeInfo`, which is less clear than the explicit branch.

## Evidence (final gates, 2026-12-08)

- `make adapter-test` (Temurin 17.0.21.1): BUILD SUCCESS, zero
  failures across default + large-archive + sootup executions.
- `make java-lint` (JDK_BOOTSTRAP at Temurin 17.0.21.1+2):
  `java lint gate: PASS (no findings outside the reviewed baseline)`
  — 0 new findings, 1 baseline finding resolved (the chainTypeNames
  fold simplification).
- `make adapter-coverage`: `business-logic line coverage: 13424/15435
  (86.9712%), floor 85.0` (baseline 86.07 → +0.9).
- `make java25-e2e` (JDK25_BOOTSTRAP at Temurin 25.0.5.1+2):
  `check_surefire_lane: OK: tests=12 failures=0 errors=0 skipped=0`
  (11 prior + the new e2e cell, which also verifies
  `Nested$Helper.class`/`MemberLaunch$Helper.class` exist and
  `java Nested$Helper` launches).
- `make validator-test`: green (104 tests, exit 0).

## Residuals (documented, deliberately unfixed)

- **Simple-name resolution is site-scope-unaware on both arms
  (consolidated, CodeRabbit PR #198 round 2)** — two distinct
  lookups must not be conflated:
  - BINARY-name lookup (reflection literals): `Class.forName` takes a
    binary name (JLS 13.1), so `Class.forName("Helper")` with a
    sibling top-level `Helper` correctly resolves and PROVES the
    top-level target on a real-25 index (the compact member is
    `Nested$Helper`; j29k's 25+ branch pins it). On the clamped
    default lane the collision reads as `duplicate_target` and stays
    unproven. No defect.
  - SOURCE-name (simple-name) resolution — the lexical ladders
    (`resolveContractType`/`AdvisoryTypeLookup`) and the index's
    simple-name class lookup (`JavacReflectionTargets.classLookup`):
    site-scope-unaware on BOTH arms — pre-fix behavior, no regression
    (a colliding simple name can resolve a sibling over an in-scope
    member when the other arm declines; the in-scope member should
    win per JLS 6.5, which is exactly what the ladders do not model).
    Fixing this needs scope-aware resolution on the ladders/index —
    work outside #191's textual-extraction scope.
- `localTypeCandidatesForOwner` (TextLayer19) requires a textual
  enclosing type, so a local class directly in an implicit-class
  method resolves through the general arms only; its fact owners are
  correctly spelled `Nested$1L`, and index correlation declines on
  `multi_type_file` either way.
- Route and PROXY seams in compact files decline through the empty
  `classAnnotationBlock` (typeDeclarationStart == 0): a member type's
  class-level `@RestController`/`@Path` is invisible to
  `classIsRouteable` and the component gate — safe-direction
  abstention, never a wrong-owner fact. The route callee's
  `factOwner` switch is therefore not cell-pinnable until that gap
  closes; `FrameworkBeanScanning.addTypeCandidate` stays on
  `file.typeName()` deliberately (the type candidate's owner IS the
  file-primary type when the gate opens). The QUARKUS GENERATED
  seam is NOT covered by this gap — it is gated only on
  `file.generated()` and was a live wrong-owner DEFINITE pre-fix;
  it is FIXED and pinned by j29n (implementation review r2 finding 1).
- **factOwner asymmetry (enumerated)**: a producer inside a NESTED
  type of a NORMAL file keeps the file-primary spelling
  (`Outer#produce` for a producer in `Outer$Inner`) — pre-#191
  behavior, deliberately unchanged to avoid normal-file identity
  churn in fact dedup and metadata matching.
- **Enum-constant bodies (enumerated, pre-existing for normal files
  too)**: a named class inside an enum-constant body
  (`enum E { A { class Inner {} } }`) renders `Nested$E$1Inner`;
  javac compiles `Nested$E$1$Inner` (probe-verified, implementation
  review r1 finding 2). Enum-constant bodies are neither
  anonymous-masked (`anonymousTypes` matches only `new` expressions)
  nor counted as an extra `$1` nesting level. Out of #191 scope (the
  old flat fold was equally wrong); a follow-up candidate.
- **Anonymous-body locals in NORMAL files (enumerated,
  pre-existing)**: a local class inside `new Runnable(){ class L {} }`
  in a normal file has a textual enclosing type, so it CLASSIFIES as
  local and `localTypeCandidates` maps it to `"unknown"`
  (implementation review r1 finding 4's twin path); downstream
  abstains (`findTypeReference("unknown")` is null), but the
  implicit-file guard's rationale applies equally — a follow-up
  candidate.
- **Quarkus constructor injection on compact member classes
  (enumerated, safe-direction)**: `constructorInfos` anchors its
  constructor regex on `file.simpleTypeName()` — the IMPLICIT class
  name for a compact file, which has no constructors — so an
  `@Inject` constructor on a member class (`class Helper { @Inject
  Helper(Dep d) {} }`) is not extracted through the member's own
  anchor. EXCEPTION (the j29c self-named shape): when the member
  class is named exactly like the implicit class, the regex DOES
  match the member's constructor through the implicit-class anchor —
  extracted, and attributed through the `typeContaining`-derived site
  owner (`Nested$Nested`), so still not wrong-owner. The Quarkus
  selection gate is annotation-only (NOT the
  component/`classAnnotationBlock` gap above), so this seam is not
  covered by that wording; the direction is safe either way (absent,
  or correctly owned). A follow-up candidate (implementation review
  r3 finding 3, wording corrected r4).
- **Fragment-target map keying (enumerated, consistent by
  construction)**: `RepositoryFragment.repositoryType` is the
  interface's TYPE identity (`file.typeName()`), while the consumer
  lookup keys `candidate.ownerType()` — identical for
  repository-interface candidates (type candidates carry
  `ownerType == file.typeName()`), and unreachable for implicit files
  today. The reactive-contract delegation spelling joins `ownerType`
  for symmetry (r3 finding 2); revisit both if the component gate
  ever opens for implicit files.
- Local classes inside ANONYMOUS bodies in implicit files stay
  unresolvable (the finding-4 guard preserves pre-fix abstention;
  pinned non-vacuously — deletion fails
  `ScannerExtractionCacheTest.implicitFileLocalClassificationExcludesAnonymousBodies`).
- The site-scope question is fully covered by the consolidated
  binary-name vs source-name residual above (CodeRabbit round 2).

## Control objectives

Classic-arm fact identity is the reachability evidence FedRAMP
(CM-2/CM-4 lineage), SOC2 (CC-8) and OWASP ASVS V14.2 consumers rely
on: a fact naming a nonexistent flat type (`Helper`) is a
wrong-owner attribution that can silently wire an uninspected type
into an entrypoint or binding chain. The textual arm now emits the
same binary identity javac compiles (`Nested$Helper`), verified
against the pinned 25 record's ic3 cell and by launching the compiled
member binary in the e2e lane. No runtime attack surface; the
production change is name-derivation only.
