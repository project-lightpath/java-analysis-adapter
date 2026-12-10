# PLAN-172-coderabbit-rounds — Disposition of the CodeRabbit PR review findings

Status: The 9 CodeRabbit findings are implemented (commits bd989794 and
4471f64c on PR #214, CI green). The disposition-plan review rounds 1–2
below are ADDITIONAL changes in this commit (selectedTypeFile + K41;
the signature-key witness exclusion + K42/K43; K30a and javadoc text)
— gated: 29/29 K-cells, `make java-lint` PASS. Parent plan:
`docs/plans/PLAN-172.md`. Receipts: `docs/resolutions/RESOLUTION-172.md`.

## Scope

Two CodeRabbit full reviews on PR #214 produced 9 MINOR actionable
findings: review 1 (3 findings, reviewed at da5017f7 — the GREEN/EVIDENCE
head) and the verification round (6 findings, reviewed at 0a46330a — the
first review-fix commit). Every finding was triaged against primary
sources (JLS, ArC behavior, the actual scanner code) with Engram-grounded
verification, fixed, pinned with new or rewritten K-cells, covered by
mutation receipts m7–m12, and gated (`make adapter-test` 1476/1476 zero
failures, `make java-lint` PASS after a GodClass-forced behavior-identical
split, `make adapter-coverage` PASS).

## Dispositions (review 1 — commit bd989794, rebased to 0a46330a)

| # | Finding (thread) | Triage | Disposition |
|---|---|---|---|
| 1 | Same-CU declarations must bind before an imported superclass (`extendedSuperclass`) | VALID per JLS 6.4.1 (same-CU > single-type import); the delegated two-arg resolver is import-first | Fixed: `sameCompilationUnitTypeName` resolves same-CU top-level types at ANY declaration position before the import arms. Boundary receipt: the false-POSITIVE direction (import + same-CU namesake) is ILLEGAL Java — scratch javac probe, "already defined in this compilation unit" — so only the false-NEGATIVE direction (K30b) was legal; K30b flipped from a decline pin to a JLS-correct emission pin. Same-CU residual CLOSED. Mutation m7: red K30b only |
| 2 | K28 vacuous — no selected base existed, so the decline was attributable to base absence | VALID | Fixed: the fixture now includes a selected qualifying `base.AbstractBase` the child does NOT extend; the decline is attributable to the unresolvable qualified clause (`other.AbstractBase`). Cell rewritten (a cell added by this PR's own RED — sanctioned) |
| 3 | Inherited member types can leave an unrelated imported base promoted; `memberTypeShadowsImport` sees only in-file declarations | VALID (legal shape, false-POSSIBLE direction) | Fixed: `inheritedMemberTypeShadowsImport` follows the enclosing type's selected superclass single level (the AGENTS site-filter precedent) and abstains when a matching member shadows. K36 pins the decline (reddened pre-fix). Mutation m8: red K36 only |

## Dispositions (verification round — commit 4471f64c)

| # | Finding (thread) | Triage | Disposition |
|---|---|---|---|
| 1 | Private members must not count as inherited shadowing evidence (JLS 8.2) | VALID (false-decline direction) | Fixed: `isInheritedIntoPackage` — private members never shadow; package-private members only within the superclass's own package (public/protected always). K39 pins the emission. Mutation m9: red K39 only |
| 2 | Secondary same-package declarations must be checked before the wildcard arm | VALID (false-POSSIBLE direction: the delegated samePackage arm sees only first-position types, so a secondary namesake lost to an on-demand import and the imported base was falsely promoted) | Fixed: `samePackageTypeName` resolves a unique same-package top-level declaration at any position, gated on the file having no single-type import of the spelling (preserving import > same-package, K24). K38 pins the decline. Mutation m10: red K38 only |
| 3 | K18 mislabeled: ArC non-strict discovery can promote a plain subclass via the inherited observer itself (BeanDeployment adds the concrete class without its own annotation) | VALID (wording; the bounded decline stands) | Fixed: K18's javadoc/message re-describes the cell as a bounded false decline (#84/#94 family); PLAN residual 4 widened to include the plain-subclass manifestation |
| 4 | Stale PLAN-172 text: the K30b decline claim and the same-CU residual contradicted the closed behavior | VALID (docs drift) | Fixed: PLAN-172 §5 K30b entry and §6 residual 3 updated — same-CU bases closed, both K30a and K30b emit |
| 5 | Overridden inherited observers emitted as base roots (CDI does not keep the inherited observer for an overriding subclass; a re-declaring @Observes override is the subclass's own observer) | VALID (false-POSSIBLE direction) | Fixed: a subclass declaring a method name-colliding with one of the base's @Observes methods is not a promotion witness (bounded over-approximation of override detection: same-name overloads also exclude — abstention; a re-declaring override still emits through the DIRECT arm as the subclass's own observer). K37a (bare override ⇒ no root) + K37b (re-declared override ⇒ override emits, base declines) pin both directions. Mutation m11: red K37a and K37b |
| 6 | Only DIRECT member types of the superclass are inherited (JLS 8.5); the prefix test matched `Super$Holder$Base` | VALID (false-decline direction) | Fixed: full-name equality `superTypeName + "$" + simpleName` (CodeRabbit's committable suggestion, applied verbatim). K40 pins the emission. Mutation m12: red K40 only |

## Associated change not raised by CodeRabbit

PMD GodClass fired on the grown `InheritedObserverScanning` (WMC=56)
during the round's gate run. Per AGENTS, a behavior-identical split moved
the extends-clause resolution family (`extendedSuperclass` and its five
helpers) into the new `InheritedSuperclassResolution` class (the
JvmDeclarationChains precedent); placement documented in the commit
message. All 26 K-cells green before and after the split; lint PASS.

## Adversarial review of this plan (round 1 — findings folded)

1. **BLOCKER — the inherited-member shadow guard was blind to
   superclasses at secondary file positions**: the guard located the
   enclosing type's superclass by file-level `typeName()` (first
   top-level type only), so a superclass declared at a secondary
   position (or imported-as-secondary) with an inherited member
   namesake produced a FALSE POSSIBLE for the imported base — inside
   the same first-position-bias family the round claims closed. FIXED:
   `selectedTypeFile` finds the declaring file by exact typeName at ANY
   declaration position; K41 pins the decline (reddened pre-fix).
   Mutation m13 (reverted to the file-level lookup): red K41 only.
2. **MAJOR — the override-witness heuristic had two unrecorded
   false-decline manifestations**: (a) PARTIAL overrides (the subclass
   overrides one of several @Observes methods — the non-overridden
   methods' registration is lost at type granularity) and (b)
   NON-OVERRIDING collisions (private/static same-name methods never
   override, JLS 8.4.8, yet the old name-only match excluded the
   witness). (b) FIXED: the heuristic now requires overriding shape
   (instance, non-private); K42 pins the private-namesake emission
   (reddened pre-fix; mutation m14 with the filter dropped: red K42
   only). (a) RECORDED as a residual of the bounded type-level channel
   below (a per-method channel would be needed).
3. **MINOR — K30a's pin text was stale**: it attributed the emission to
   the delegated resolver's first-position samePackage arm; the same-CU
   arm (any position, before the import arms) resolves it now. Message
   and javadoc rewritten.
4. **NIT — JLS citation precision**: import + same-CU namesake is a
   compile-time error, not "shadowing"; the
   `sameCompilationUnitTypeName` javadoc now says so (the empirical
   javac receipt already carried the substance).

## Adversarial review of this plan (round 2 — findings folded)

1. **BLOCKER — the round-1 override-filter fix was falsified by primary
   source**: ArC 3.40.1's inherited-method walk adds every subclass
   method's `MethodSignatureKey` unconditionally (no visibility, no
   static filter) and skips the base's observer on key collision —
   Jandex: "everything else is ignored, including visibility." A
   private same-signature namesake therefore SUPPRESSES the inherited
   observer; the round-1 instance-non-private filter (K42 pinned as an
   emission) fabricated a registration ArC never makes. FIXED: the
   witness exclusion now implements ArC's actual rule — signature-key
   collision (name + parameter TYPE texts + return type, annotations
   and parameter names ignored, visibility and staticness ignored);
   K42 re-pinned as a DECLINE citing the ArC receipt. New residual:
   the key is compared on parameter/return TYPE TEXT approximating
   Jandex's erased types — generic specialization (different text,
   same erasure) under-matches and keeps the witness. New cell K43: a
   same-name OVERLOAD (different signature) keeps the witness and the
   base EMITS — the exclusion is signature-precise, not name-only.
   Mutation m14 (signature-key reverted to name-only): red K43 only.
   The static half of the round-1 filter needed no separate pin: a
   static same-signature collision is illegal Java, and a static
   overload is just K43's shape.
2. **MAJOR — round-1 folds were absent from RESOLUTION-172 and the
   Status line misstated commit state** — fixed in this commit: both
   review rounds are recorded in RESOLUTION-172, and the Status line
   above now separates the committed CodeRabbit-finding work from the
   review-round folds landing in this commit.
3. **MINOR — the static branch of the round-1 filter was unpinned** —
   dissolved by finding 1: the filter no longer exists; staticness is
   irrelevant to ArC's key, and the legal shapes are covered by K43.
4. **NIT — `selectedTypeFile` now documents its duplicate-abstention
   direction** (duplicated type names across files, illegal Java,
   resolve to the first declaring file; the only effect is
   over-shadow toward decline, the safe direction).

## Residuals opened or narrowed by the rounds (documented, not fixed)

- Deeper enclosing chains and multi-level inherited member types beyond
  the single-level K36 guard (#84/#94 family).
- The override witness exclusion compares signature keys on
  parameter/return TYPE TEXT, approximating Jandex's erased types:
  generic specialization (different text, same erasure — e.g.
  `List<String>` vs `List<T>`) under-matches and keeps the witness (a
  false-POSSIBLE direction, the K21 generic-stripping dialect), and a
  PARTIAL override loses the non-overridden @Observes methods'
  registration at type granularity (fixing it needs a per-method
  bean-evidence channel — a bounded-model design change, #84/#94
  family).
- The plain-subclass bounded false decline (K18) is now explicitly
  recorded as such (#84/#94 family).

## Verification protocol for this round

1. Adversarial review of THIS disposition plan (subagent, engram-grounded)
   — loop until no actionable findings.
2. Implementation-alignment review (subagent): verify commit 4471f64c (and
   0a46330a beneath it) implements exactly the dispositions above, with an
   adversarial fabrication sweep over the two new classes — loop until no
   actionable findings.
3. Commit + push the (docs-only) outcome, then reply inline to each of the
   9 CodeRabbit threads with the concrete action taken and its commit.
