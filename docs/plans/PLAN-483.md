# PLAN-483 — a JDK-supplied simple supertype name withholds (issue #483)

Spec of record: `docs/design/binding-001-supplier-rule-family.md`
(decision step 4, "Superclass resolution"), amended by this slice.

Owner direction (this session's ruling, A-prime): fix the inherited
lane only — the issue's two shapes. The use/type-lane twins of the
same gap stay under the PR #472 split-package owner receipt
("javac binds binary user `Target` over `java.lang.annotation.*`",
revisit under FLPATH-5124): the source form (an unscanned same-package
`p.Target` beside `import java.lang.annotation.*`, probed
`useA`) and the walked-claimant form (an unscanned same-package
shadow beside a walked on-demand claimant, probed `walkA`, whose
inherited-lane instance is cr110) are recorded as residuals in the DD
amendment, not fixed here.

## The defect (probed, pinned javac 17.0.21.1; receipts 483probe/)

A simple supertype-clause name that no walked scope supplies is read
as "the JDK type supplies nothing" (a decided absence) whenever
`jdkSuppliesOnDemand` matches it — javac instead binds an unscanned
same-package type of that name first (JLS 6.4.1: same-package beats
the on-demand tier, including the implicit `java.lang`), and its
inherited member claims the spelling. False DEFINITE on valid input:

- inhA (the issue repro): `implements Runnable` + unscanned
  `p.Runnable` — javac exit 0 with the decoy, exit 1 without;
  resolver `RESOLVED real=true`.
- inhB (issue comment shape 2): `implements Retention` +
  `import java.lang.annotation.*` + unscanned `p.Retention` — same
  javac pair; resolver `RESOLVED real=true`.

## Requirements

| id | requirement |
|----|-------------|
| R1 | `superclassFactsOf`: a simple clause name resolving to NONE yields UNESTABLISHABLE unconditionally — the `jdkSuppliesOnDemand` decided-absence exemption at the simple-name tier is removed. |
| R2 | Explicit JDK spellings keep their sound decided absence: a single-type import naming a JDK type (single-type beats same-package, JLS 6.4.1) and a package-qualified `java.lang`/`java.lang.annotation` FQN both keep the JDK marker path (`noneForJdk`, `resolvedByFqn`). |
| R3 | `jdkSuppliesOnDemand` survives only as a withhold at its two remaining call sites: the qualified lead (`qualifiedSuperclass`) and the walked-claimant ambiguity (`onDemandSuperclass`). Its decided-absence role is gone; the javadoc says so. |
| R4 | The use/type lane (`TargetBindingSources.plainOnDemandSupply`'s `java.lang.annotation` arm, `samePackageClaim`'s fall-through) is untouched — owner-receipted residual class. |
| R5 | Flips sanctioned by this plan (each minted RED first): cr158, cr181, cr182, cr184, cr185 → UNPROVEN, evidence "an unestablishable superclass supply". No other pinned cell moves: cr108-cr110 (walked claimant beside a JDK competitor), cr159 (walked interface), cr164/cr165/cr170/cr179/cr180 (walked chains and claims) are resolved before the touched arm. The RED run's failure list must equal the new cells plus exactly these five. |

## Design

- GREEN is one semantic edit: in `superclassFactsOf`, drop
  `&& !jdkSuppliesOnDemand(unit, name)` so NONE always abstains, with
  a rule-stating comment (same-package membership is unprovable; no
  issue refs in src per the saga gate).
- REFACTOR (behavior-identical, probe-receipted per hunk): under R1
  the `!jdkSuppliesOnDemand` exemption in
  `onDemandSupplierWithholds`'s unwalked-package branch and the
  a-priori unwalked `java.lang`/`java.lang.annotation` arm above it
  are behavior-dead (every NONE path abstains at `superclassFactsOf`;
  a walked user file in those packages still rides the walked arm) —
  remove both, re-derive the `TargetBindingInheritedRungs` lint rows
  if metrics move, and rewrite the stale-prose sites naming the
  exemption (the `jdkSuppliesOnDemand` javadoc, the `onDemandSuperclass`
  javadoc, the inline ambiguity comment, the `SuperclassResolution`
  javadoc line about the JDK marker).
- The four probed shapes' fixtures (inhA/inhB/useA/walkA) live in
  `483probe/` outside the tree; the repo cells cr190/cr191 copy
  inhA/inhB verbatim (scanned tree only — the shadow stays unscanned
  by construction: the fixture dir holds only `Decl.java`).

## Cells (next free id cr190)

| cell | shape | expected |
|------|-------|----------|
| cr190 | `abstract class Decl implements Runnable`, on-demand real annotation import; unscanned same-package `Runnable` carries the decoy | UNPROVEN |
| cr191 | `abstract class Decl implements Retention` + `import java.lang.annotation.*`; unscanned same-package `Retention` carries the decoy | UNPROVEN |
| cr192 | field-lane pin of cr190 (spelling TYPE_USE) | UNPROVEN |
| cr193 | negative control: WALKED same-package `Runnable` declaring nothing, naming no supertype → the same-package rung resolves it; the real annotation binds | RESOLVED real |

Fixture convention (PLAN-470's): the decoy `Target` declares
`String need()`; `@Target(value = ElementType.TYPE_USE, need = "x")`
marks the decoy-bound arm. javac receipts: cr190/cr191 WITH-shadow
exit 0 / WITHOUT exit 1 (483probe); cr193 compiles only bound to the
real annotation. CONTRACT rows accompany each cell.

## Mutants (one per GREEN; each killed by a named cell)

| mutant | killed by |
|--------|-----------|
| `jdkSuppliesOnDemand` still consulted at `superclassFactsOf` (the old condition restored) | cr190, cr191, cr192 |
| withhold extends to a WALKED same-package claimant (over-withhold) | cr193, cr159 |
| annotation arm of `jdkSuppliesOnDemand` dropped (java.lang-only) | cr191 |
| explicit JDK FQN / single-type-import JDK marker abstains (over-withhold) | cr181, cr182 post-flip |

## Probes (run before the push, never by inspection)

1. RED census: exactly cr158, cr181, cr182, cr184, cr185 plus the new
   cells fail on the pre-GREEN tree; the count is verified, not asserted.
2. javac 17.0.21.1 `--release 17 -proc:none -Xlint:none` on cr190,
   cr191, cr193 fixtures with and without the shadow.
3. The REFACTOR commit's behavior-neutrality: resolver probe over
   cr158-family shapes and a walked split-package `java.lang.annotation`
   user file before/after the dead-arm removal.
4. Boundary: interface owner (`interface Decl extends Annotation`) is
   cr184/cr185 (flipped); enum/record owners follow cr155/cr156's
   sibling-clause route — one probe each that the flip reaches them
   identically (added as agreeing rows only if a divergence appears).

## Gates

- `make adapter-test` (zero failures), `make java-lint` (zero
  findings; re-derive the `TargetBindingInheritedRungs` baseline rows
  if the metric fingerprints move), `make adapter-coverage` (85%
  floor) — all in a detached scratch worktree at the exact HEAD.
- Saga gate: `saga-detector.py --diff origin/main..HEAD` exits 0.
- Commit order: PLAN_483 doc, RED_483_01 (new cells + the five flipped
  expectations), GREEN_483_01 (the one-condition fix), REFACTOR_483_01
  (dead-arm removal + prose), EVIDENCE_483_01 (gates), DD amendment
  (binding-001 rev 6).
- OCR ensemble pass at zero new actionable findings before the PR.
- Budget: ~25 production lines, ~150 test/doc lines — far under the
  ~2k PR threshold.

## Residuals (registered in the DD amendment)

- The use/type-lane source form (useA): an unscanned same-package
  `Target` beside `import java.lang.annotation.*` — the source twin
  of the PR #472 split-package receipt; FLPATH-5124.
- The walked-claimant forms (walkA and its inherited-lane instance
  cr110): an unscanned same-package shadow beats a walked on-demand
  claimant; same receipt class.
- The shape-3 qualified lead (an unscanned same-package type named
  like a package): already registered in binding-001's residuals;
  unchanged here.
- Recall cost of R1 (accepted by the owner ruling): an owner whose
  clause names a JDK top-level type (`Runnable`, `Thread`, `Exception`,
  `Annotation`, …) withholds the inherited rung — cr158, cr181, cr182,
  cr184, cr185 pin the new abstention; cr193 pins the walked bound.
