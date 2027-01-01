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
| R5 | Flips sanctioned by this plan (each minted RED first; the set is mechanism-derived — every fixture whose SIMPLE clause name is JDK-supplied and reaches NONE — not evidence-string-derived; the round-1/2 adversarial reviews walked the CONTRACT table). The evidence phrase splits by the clause's position (round-2 HIGH-1: a class's `implements` entry is a SIBLING clause — `supertypeNameOf` takes only the extends clause — so it abstains through the sibling withhold): {cr62, cr178, cr182, cr184, cr185} → UNPROVEN, evidence "an unestablishable superclass supply" (first-level clause: cr62/cr182 `extends Thread`; cr178/cr184/cr185 an interface's first superinterface); {cr158, cr181, cr183, cr190, cr191, cr192} → UNPROVEN, evidence "an unfollowed supertype clause" (sibling clause; cr183's type-parameter evidence is preempted because the interleave runs the inherited rung first). No other pinned cell moves: cr74 (qualified lead), cr75/cr88 (the JDK marker via an explicit `import java.lang.Thread`), cr107-cr110 (walked claimant / :506 ambiguity), cr159/cr164/cr180 (qualified clause names bypass the simple-name arm), cr170 (`namesSupertype` only), cr140/cr141, cr186-cr189 (`$` names fail the nesting check). The RED run's failure list must equal the 8 flipped rows plus cr190/cr191/cr192 — 11 (cr193 is a pin that passes pre-GREEN: its walked claimant resolves through `samePackageSuperclass` on both trees); verified not asserted. |

## Design

- GREEN is one semantic edit: in `superclassFactsOf`, drop
  `&& !jdkSuppliesOnDemand(unit, name)` so NONE always abstains, with
  a rule-stating comment (same-package membership is unprovable; no
  issue refs in src per the saga gate).
- REFACTOR (behavior-identical, probe-receipted per hunk): under R1 the
  `!jdkSuppliesOnDemand` exemption in `onDemandSupplierWithholds`'s
  unwalked-package branch is behavior-dead — the qualified-lead consult
  mirrors it at `qualifiedSuperclass`'s JDK-supply withhold, and the
  simple-name path abstains at `superclassFactsOf` either way — remove
  it. The a-priori unwalked `java.lang`/`java.lang.annotation` arm
  above it STAYS: it is live for qualified supertypes
  (`import java.lang.annotation.*; class Decl extends p2.Empty`
  resolves the lead through the same consult — removing the arm would
  withhold the lead and flip ~20 qualified-supertype cells, cr159
  among them; round-1 review HIGH-4). Rewrite the stale-prose sites
  naming the exemption (the `jdkSuppliesOnDemand` javadoc, the
  `onDemandSuperclass` javadoc, the inline ambiguity comment, the
  `SuperclassResolution` javadoc line about the JDK marker); re-derive
  the `TargetBindingInheritedRungs` lint rows if metrics move.
- The four probed shapes' fixtures (inhA/inhB/useA/walkA) live in
  `483probe/` outside the tree; the repo cells cr190/cr191 copy
  inhA/inhB verbatim (scanned tree only — the shadow stays unscanned
  by construction: the fixture dir holds only `Decl.java`).

## Cells (next free id cr190)

| cell | shape | expected |
|------|-------|----------|
| cr190 | `abstract class Decl implements Runnable`, on-demand real annotation import; unscanned same-package `Runnable` carries the decoy. Resolver-wise a near-duplicate of post-flip cr158 (same rung, same evidence); kept because its `need = "x"` use forces the decoy arm for the javac WITH/WITHOUT receipt (round-1 review LOW-7) | UNPROVEN |
| cr191 | `abstract class Decl implements Retention` + `import java.lang.annotation.*`; unscanned same-package `Retention` carries the decoy — the `java.lang.annotation` arm of `jdkSuppliesOnDemand` | UNPROVEN |
| cr192 | field-lane pin of cr190 (spelling TYPE_USE); javac-invalid by nature per the cr161 precedent | UNPROVEN |
| cr193 | negative control: WALKED same-package `Runnable` declaring nothing, naming no supertype → the same-package rung resolves it; the real annotation binds (javac exit 0 receipted, 483probe/cr193) | RESOLVED real |

Fixture convention (PLAN-470's): the decoy `Target` declares
`String need()`; `@Target(value = ElementType.TYPE_USE, need = "x")`
marks the decoy-bound arm. javac receipts: cr190/cr191 WITH-shadow
exit 0 / WITHOUT exit 1 (483probe); cr193 compiles only bound to the
real annotation. CONTRACT rows accompany each cell.

## Mutants (one per GREEN; each killed by a named cell)

| mutant | killed by |
|--------|-----------|
| `jdkSuppliesOnDemand` still consulted at `superclassFactsOf` (the old condition restored) | cr190, cr191, cr192 |
| withhold extends to a WALKED same-package claimant (over-withhold) | cr193 alone — cr159's claimant arrives via `resolvedByFqn`, not the same-package rung (round-1 review LOW-6) |
| explicit JDK marker abstains (over-withhold on `noneForJdk`/`resolvedByFqn`) | cr75, cr88 — they resolve through the marker's fall-through; cr181/cr182 cannot kill (post-flip they withhold at the inherited rung before reaching the marker; round-1 review MED-5) |

The round-1 mutant row "annotation arm of `jdkSuppliesOnDemand`
dropped (java.lang-only)" is DROPPED (round-2 MED-3): post-GREEN no
matrix cell reaches a surviving `jdkSuppliesOnDemand` call site with
a `java.lang.annotation`-named lead/claimant (round-3 grep over all
fixtures: zero matches), so no cell can kill it. Blast of a future
deletion: over-withhold at :282 (recall cost, safe); at :506 it
changes the withhold direction (unsafe — a walked claimant named
e.g. `Retention` would resolve instead of withhold) but is
unreachable by the current matrix; pinning a javac-ambiguous :506
cell just to arm the mutant is scope growth.

## Probes (run before the push, never by inspection)

1. RED census: exactly cr62, cr158, cr178, cr181, cr182, cr183, cr184,
   cr185 plus cr190/cr191/cr192 fail on the pre-GREEN tree — 11
   (cr193 passes pre-GREEN: its walked claimant resolves on both
   trees); the count is verified, not asserted.
2. javac 17.0.21.1 `--release 17 -proc:none -Xlint:none` on cr190,
   cr191, cr193 fixtures with and without the shadow (cr190/cr191
   receipted at 483probe/inhA,inhB; cr193 at 483probe/cr193).
3. The REFACTOR commit's behavior-neutrality, scoped to the :554
   exemption removal only (the a-priori arm stays): resolver probe
   over the cr181 shape (unwalked `java.util.*` beside a JDK-supplied
   clause name — both routes produce the same UNPROVEN binding and
   evidence) and the cr182 shape (`q.*`), plus the cr159 qualified
   shape (a-priori arm live — outcome unchanged).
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
- Commit order: PLAN_483 doc, RED_483_01 (new cells + the eight flipped
  rows), GREEN_483_01 (the one-condition fix), REFACTOR_483_01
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
  `Annotation`, …) by its SIMPLE name with no walked supplier withholds
  the inherited rung — explicit single-type imports and qualified
  java.lang spellings keep their decided absence (R2), and a walked
  same-package claimant resolves (cr193). Cells cr62, cr158, cr178,
  cr181, cr182, cr183, cr184, cr185 pin the new abstention (cr178/cr183
  evidence-only); cr75/cr88 pin the explicit-import bound.
