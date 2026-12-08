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
   type match use it. Normal files: `factOwner == file.typeName()`,
   byte-identical (plan review r1 finding 1, j29i).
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

- The index's simple-name class lookup (`JavacReflectionTargets.
  classLookup`) is site-scope-unaware: from a compact file's site,
  `Class.forName("Helper")` with a sibling top-level `Helper` resolves
  the sibling on a real-25 index (the in-scope member `Nested$Helper`
  wins per JLS 6.5 but the ladder is name-keyed). On the default
  (clamped) lane the collision reads as `duplicate_target` and stays
  unproven (j29k). Fixing this needs scope-aware index resolution —
  index-side work outside #191's textual-extraction scope.
- `localTypeCandidatesForOwner` (TextLayer19) requires a textual
  enclosing type, so a local class directly in an implicit-class
  method resolves through the general arms only; its fact owners are
  correctly spelled `Nested$1L`, and index correlation declines on
  `multi_type_file` either way.
- Route/generated/proxy seams in compact files decline through the
  empty `classAnnotationBlock` (typeDeclarationStart == 0): a member
  type's class-level `@RestController`/`@Path` is invisible to
  `classIsRouteable` and the component gate — safe-direction
  abstention, never a wrong-owner fact. The `factOwner` switch keeps
  the spelling correct should that gap close.
- Local classes inside ANONYMOUS bodies in implicit files stay
  unresolvable (the finding-4 guard preserves pre-fix abstention).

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
