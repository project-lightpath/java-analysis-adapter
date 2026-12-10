# RESOLUTION-172 — Restore inherited @Observes roots

Issue: #172 (decline-side residual from #159 item 1)
Plan: `docs/plans/PLAN-172.md` (4 adversarial review rounds, 22 findings,
all dispositioned; PLAN-SOUND at round 4)
Commits: RED_172 4939805e → GREEN_172 a1b64d77 → EVIDENCE_172 (this
commit). No REFACTOR commit: the helpers were split into
`InheritedObserverScanning` from the start (PMD CognitiveComplexity and
CPD constraints folded into the plan, round-2 finding 3) and `make
java-lint` reported zero findings on the GREEN code — there was no
behavior-identical restructuring left to do.

## What changed

`FrameworkEntrypointScanning.messageListenerMethods` now passes
`autoAddScopeTypes ∪ InheritedObserverScanning.inheritedObserverBases(...)`
into the Quarkus `@Observes` scan only. `InheritedObserverScanning`
promotes a base when: it is a declared `class` (records cannot be
extended; interfaces/enums cannot be superclasses), abstract,
CDI bean-annotated (`cdiBeanDeclared`, non-local), declares a canonical
`@Observes` method of its own, and a selected type's extends-clause FIRST
name resolves to it (two-arg `resolveReferenceType`, JLS 6.4.1 order,
`memberTypeShadowsImport`-guarded) while that subclass is bean-declared
against the UN-WIDENED auto-add-scope set (non-circular, K20). The
`@Scheduled` and `@ConsumeEvent` scans keep passing `Set.of()` — the
mechanism-awareness constraint is structural, not conditional (K17).

Attribution decision (issue asked for an explicit call): BASE-declared.
The fact's callee is `demo.AbstractBase#onBaseEvent` — the method
declaration exists only there; a subclass-attributed callee would name a
member with no declaration site, which downstream edge attachment cannot
resolve. ArC's registration is (bean = ConcreteChild, method =
AbstractBase#onBaseEvent): the fact names the invoked method, the
registering bean is gate provenance the bounded fact shape does not carry
(no mechanism's gate provenance is per-fact evidenced — the auto-add-scope
promotion is not either). Certainty stays POSSIBLE through the shared
metadata-gated ladder; no registration is fabricated (the ArC
registration behavior is javap-verified first-hand, RESOLUTION-159:
`BeanDeployment.findBeans` walks the superclass chain and adds the
`@Observes` method to the observer map before the declaring-class
abstract check, arc-processor 3.40.1, offsets 1033–1057/1183–1221).

Visibility changes (behavior-identical, documented per the plan):
`cdiBeanDeclared`, `isArcBeanKindDeclaredType`, `CDI_OBSERVES_ANNOTATIONS`
widened private → package-private for the new class; the shared channel
parameter renamed `quarkusAutoAddScopeTypes` → `quarkusBeanEvidenceTypes`
(7 sites — its meaning widened from one build-step promotion to scan-local
bean evidence; every other caller passes `Set.of()`).

## Receipts

- **RED_172** (4939805e): 11 emission cells red (K16, K17 observer side,
  K20 middle, K21, K22, K23, K24, K26, K30a, K31, K33) + the e2e scenario
  `quarkus-event-bus/inherited-observer-base` red; the 9 decline pins
  green. One RED-fixture defect found and fixed during GREEN: K20's
  `MiddleBase.java` was missing the `jakarta.enterprise.event.Observes`
  import, so the fixture did not compile (an empty fact list in a scratch
  probe located it — the AGENTS boundary discipline; the scratch probe was
  ephemeral and is not committed). The corrected K20 was red pre-GREEN
  for the intended reason (no emission) and green post-GREEN.
- **GREEN_172** (a1b64d77): the 20 K-cells green; full suite green.
- **Mutation receipts** (temporary production mutations, focused 20-cell
  run, full red/green partitions):
  - m1 (union leaks into the scheduled scan) ⇒ red **K17 only** — the
    base's `tick` emitted as `quarkus-scheduled-task` through the channel.
  - m2 (base `cdiBeanDeclared` condition dropped) ⇒ red **K27 only**.
  - m3 (`memberTypeShadowsImport` guard dropped) ⇒ red **K25 only** (an
    intermediate m2+m3 run also reddened K27 — the combined mutation was
    discarded and m3 re-run clean after restoring condition 2).
  - m4 (condition 4, the subclass linkage, dropped) ⇒ red **K18, K19,
    K20 (top), K24, K25, K29, K30b, K31, K32, K34**; K27 stays green
    (condition 2 holds it — that is m2's kill); **K30a stays green**
    (it expects the emission). **Plan-vs-actual divergence, recorded**:
    PLAN-172 §5 predicted K28 in m4's red set — wrong: K28's fixture has
    no selected base at all, so there is nothing to promote and the cell
    cannot redden under m4. K28's decline is pinned by the unresolvable
    extends clause under the REAL code, which is the meaningful guard.
    K24/K25/K31/K34 redden under m4 because their namesake bases promote
    without linkage — a superset effect the plan's partition did not
    enumerate; the receipts record the actual partition.
  - m5 (same-package-first extends resolution — the JLS-violating order)
    ⇒ red **K24 only**.
  - m6 (condition 4b evaluates the growing bases set — the circular
    channel) ⇒ red **K20 only** (the TOP starts emitting through the
    middle's channel membership).
- **Gates** (after GREEN, production code identical to HEAD):
  - `make adapter-test`: 1440 tests across the default, large-archive and
    sootup executions, **zero failures** (FrameworkEntrypointFactsTest
    235/235; E2eScenarioSuiteTest 86/86). Sidecar count is **85 before
    and after** the rename (one-for-one, `git ls-tree` verified); the
    suite's RED-time count of 87 and the mid-GREEN 28-failure run
    included the stale `target/test-classes/e2e` double-count described
    below — the post-cleanup gate run is authoritative.
  - `make java-lint`: **PASS**, zero findings outside the reviewed
    baseline (pinned Temurin 17.0.21.1 via the bootstrap script).
  - `make adapter-coverage`: **PASS** — JaCoCo `check@coverage-floor`
    bundle LINE COVEREDRATIO ≥ 0.85 met at **87.24%** (13748/15758;
    RESOLUTION-159 measured 86.76% pre-#172).
- **Operational note**: stale `target/test-classes/e2e` artifacts (a git-mv
  rename is not propagated by incremental resource copying) produced a
  false 28-failure e2e run mid-GREEN; deleting `target/test-classes/e2e`
  and re-running produced the true green partition. `make adapter-test`
  is unaffected (CI builds fresh).

## Residuals (unchanged behavior, documented — PLAN-172 §6)

1. Multi-level chains (K20): ArC registers the top base's observer for
   the leaf bean too; #172 restores only the middle (single-level
   linkage). #84/#94 follow-up candidate.
2. Unselected/ambiguous superclass references (K28, K32): decline.
3. Nested bases (K29, both the `extends Outer.Base` spelling and a simple
   import of a nested type): decline (under-match only). Same-CU bases
   now resolve at ANY declaration position (the CodeRabbit-round
   same-CU arm closed the old declared-after-first residual; K30a/K30b
   both emit). Deeper enclosing chains and multi-level inherited member
   types (beyond the K36 single-level guard) remain with #84/#94.
4. Un-annotated base + annotated subclass (K27): #84/#94 family.
5. Superinterfaces / interface default `@Observes`: unchanged, ArC-faithful.
6. Non-static member-class subclass shape (K10 family): unchanged, #159.
7. `@ConsumeEvent` on an abstract base: unchanged (shape-gated).
8. `@Vetoed` on the subclass: false POSSIBLE (sibling of #159 item 2,
   tracked there). `@Vetoed` on the BASE is a non-manifestation — ArC
   registers through the subclass bean regardless; condition 2 must not
   be "fixed" for it.
9. Type-annotated superclass spellings (K34): decline (same as Quartz
   arm B).

## Post-implementation review (independent, round 1)

Verdict **IMPLEMENTATION-SOUND**; findings dispositioned:

1. MINOR — K33 (static inherited `@Observes`) is the one emission in this
   change without a first-hand ArC receipt (Quarkus #7938 shows ArC
   historically rejected static observers; Jakarta CDI 4 §10.4 allows
   them; ArC 3.40.1's superclass walk is unverified for the static
   shape). Disposition: follow-up issue #213 (javap-verify ArC 3.40.1,
   then either gate staticness in both arms — the direct arm already
   emits static `@Observes` pre-#172, so a decline fix must be
   symmetrical — or keep K33 as the consistency pin). Not fixed here.
2. MINOR — the K20 fixture correction sits inside GREEN_172 (a one-line
   test edit in a cell added by this change's own RED, disclosed in the
   commit message and here). Accepted as documented; convention note for
   future sessions: amend RED rather than patch a fixture in GREEN.
3. MINOR — the e2e count explanation in this resolution was
   self-contradictory ("one fewer … one-for-one"); corrected above with
   the verified 85/85 sidecar counts.
4. NIT — malformed-source edges (duplicate type names across selected
   files; an illegal `extends` on a record) — rejected as residuals of
   the shared text-layer seam dialect; both fail toward POSSIBLE at
   worst on non-compiling input.
5. NIT — `@Observes` on a constructor parameter would satisfy
   `declaresCanonicalObservesMethod` — rejected: pre-existing shared
   MethodInfo dialect (the direct arm behaves identically), illegal for
   real bean registration.

## CodeRabbit PR review (round on #214, 3 MINOR — all addressed in the
REVIEW_172 coderabbit commit)

1. **Same-CU declarations must bind before an imported superclass**
   (`InheritedObserverScanning.extendedSuperclass`). Valid per JLS 6.4.1
   (same-CU type > single-type import); the two-arg resolver is
   import-first. Empirical boundary receipt (scratch javac probe,
   ephemeral): importing a simple name that is ALSO declared as a
   top-level type in the same compilation unit is ILLEGAL Java —
   "AbstractBase is already defined in this compilation unit" — so the
   false-POSITIVE direction (imported base promoted while the clause
   actually binds same-CU) cannot occur in compilable input. The legal
   FALSE-NEGATIVE direction was real: a same-CU base declared after the
   file's first top-level type (old K30b) was invisible to every arm.
   Fix: a `sameCompilationUnitTypeName` arm resolves same-CU top-level
   types at ANY declaration position before the import arms (ambiguous
   duplicates — illegal Java — abstain). K30b flipped from a decline pin
   to an emission pin (JLS-correct); the same-CU part of residual 3 is
   CLOSED. Malformed-input direction handled by the same arm.
2. **K28 was vacuous** — the fixture had no selected base at all, so the
   decline was attributable to base absence, not the unresolvable extends
   clause. Valid. Fix: the fixture now includes a selected qualifying
   `base.AbstractBase` that the child does NOT extend (the qualified
   clause names an unselected `other.AbstractBase`), so the decline is
   attributable to the resolution. Cell rewritten (sanctioned: a cell
   added by this PR's own RED).
3. **Inherited member types can leave an unrelated imported base
   promoted** — a member type inherited into the subclass's enclosing
   type from that type's selected superclass also shadows single-type
   imports (JLS 6.4.1), and `memberTypeShadowsImport` only sees in-file
   declarations. Valid (legal shape, false-POSSIBLE direction). Fix:
   `inheritedMemberTypeShadowsImport` follows the enclosing type's
   superclass single level (the AGENTS site-filter precedent) and
   abstains when a member with the spelling is declared by it. K36 pins
   the decline (reddens pre-fix). Residual: deeper enclosing chains and
   multi-level inherited members stay with the #84/#94 family.

Mutation receipts (focused 21-cell run): m7 (same-CU arm bypassed) ⇒ red
**K30b only**; m8 (inherited-member-type guard dropped) ⇒ red **K36 only**.
Gates after the round: `make adapter-test` 1471 tests zero failures,
`make java-lint` PASS, `make adapter-coverage` PASS.

## CodeRabbit PR review (verification round on the fix commit, 6 MINOR —
all addressed in the second REVIEW_172 coderabbit commit)

1. **Private members must not count as inherited shadowing evidence**
   (JLS 8.2) — a private namesake member type of the superclass is not
   inherited, so it does not shadow the import and the root was wrongly
   lost. Fix: `isInheritedIntoPackage` — private members never match;
   package-private members only within the superclass's own package
   (public/protected always). K39 pins the emission.
2. **Secondary same-package declarations must be checked before the
   on-demand arm** — the delegated resolver's samePackage arm sees only
   each file's FIRST top-level type, so a namesake at a secondary
   position lost to a wildcard import (false POSSIBLE for the imported
   base). Fix: `samePackageTypeName` runs when the file has no
   single-type import of the spelling (preserving import > same-package,
   K24) and resolves a unique same-package top-level declaration at any
   position. K38 pins the decline.
3. **K18 re-described as a bounded false decline** — ArC 3.40.1
   non-strict discovery can promote a plain subclass via the inherited
   observer itself (BeanDeployment adds the concrete class without its
   own bean-defining annotation); the bounded model requires local bean
   evidence. Javadoc/message rewritten; PLAN residual 4 widened.
4. **Stale PLAN-172 K30b/residual text removed** — the same-CU residual
   is closed (both K30a and K30b emit); the plan now says so.
5. **Overridden inherited observers are not base roots** — CDI does not
   keep the inherited observer for an overriding subclass, and a
   re-declaring @Observes override is registered as the SUBCLASS's
   observer (emitted by the direct arm). Fix: a subclass declaring a
   method name-colliding with one of the base's @Observes methods is not
   a promotion witness (a bounded over-approximation: same-name
   overloads also exclude the witness — abstention). K37a (bare
   override ⇒ no root) and K37b (re-declared override ⇒ the override
   emits, the base declines) pin both directions.
6. **Only DIRECT member types of the superclass are inherited** (JLS
   8.5) — the guard's prefix test matched `Super$Holder$Base`, costing
   the root. Fix: full-name equality `superTypeName + "$" + simpleName`
   (CodeRabbit's committable suggestion, applied verbatim). K40 pins
   the emission.

Mutation receipts (focused 26-cell run): m9 (inherited-visibility filter
dropped) ⇒ red **K39 only**; m10 (same-package any-position arm dropped)
⇒ red **K38 only**; m11 (override witness exclusion dropped) ⇒ red
**K37a and K37b**; m12 (depth equality reverted to the prefix test) ⇒ red
**K40 only**.

## Disposition-plan review rounds (on PLAN-172-coderabbit-rounds.md)

Two adversarial rounds reviewed the consolidated dispositions before the
inline replies; both folded in the same commit.

**Round 1** (4 findings): BLOCKER — the inherited-member shadow guard
located the enclosing type's superclass by file-level `typeName()`
(first top-level type only), so a superclass at a SECONDARY file
position with an inherited member namesake produced a false POSSIBLE
for the imported base (the same first-position bias the same-CU and
same-package arms close elsewhere). Fixed with `selectedTypeFile`
(exact typeName at ANY declaration position, duplicates resolving to
the first declaring file toward decline); K41 pins the decline.
MAJOR — the name-only override heuristic missed two manifestations;
the static/private half was fixed (JLS 8.4.8), the partial-override
half recorded (type-granularity residual). MINOR — K30a's pin text
rewritten to the same-CU arm. NIT — same-CU javadoc citation corrected
(import + same-CU namesake is a compile error, not shadowing).

**Round 2** (4 findings): BLOCKER — the round-1 instance-non-private
filter was falsified by primary source: ArC 3.40.1's inherited-method
walk dedupes by `MethodSignatureKey` (name, parameter types, return
type — "everything else is ignored, including visibility") and skips
the base's observer on key collision, so a PRIVATE same-signature
namesake SUPPRESSES the inherited observer and the round-1 K42 emission
fabricated a registration ArC never makes. Fixed: the witness exclusion
now implements ArC's actual signature-key rule (name + parameter TYPE
texts + return type, annotations/parameter names/visibility/staticness
ignored); K42 re-pinned as a DECLINE with the ArC receipt; new K43 pins
that a same-name OVERLOAD keeps the witness and the base EMITS. New
residual: the key is TYPE-TEXT compared, approximating Jandex's erased
types — generic specialization under-matches and keeps the witness.
MAJOR — both rounds now recorded here (this section) and the plan's
Status line separates committed CodeRabbit work from the review-round
folds. MINOR — the unpinned static branch dissolved (staticness is
irrelevant to ArC's key; the legal shapes are K43's). NIT —
`selectedTypeFile`'s duplicate direction documented.

**Mutation receipts** (focused runs): m13 (selectedTypeFile reverted to
the file-level lookup) ⇒ red **K41 only**; m14 (the signature-key rule
reverted to name-only) ⇒ red **K43 only** (K42 stays declined under
both rules — names collide). Gates after the folds: `make adapter-test`
1479/1479 **zero failures** (29/29 focused K-cells, K16–K43),
`make java-lint` PASS, `make adapter-coverage` PASS.

## #159 item 1 disposition

The abstract-class/enum shapes named in the issue text are already
declined (landed in #159, pins K1–K4). The remaining item-1 shape — the
non-static member class with a bean-defining annotation emitting through
the bean arm (K10) — does NOT fall out of this change: fixing it needs
static-member-evidence filtering in `isArcBeanKindDeclaredType`, which
would also change the direct `@Observes` arm and the inherited arm's
subclass evidence. Left with #159.

## Coordination

Branch rebased onto origin/main 512a3c91 before implementation (diff over
the touched files empty). PR #198 (issue #191) adds cells to the same
test file — a rebase conflict there is expected and mechanical. The
`inherited-observer-decline` → `inherited-observer-base` e2e rename is
recorded here; frozen historical docs (PLAN-167.md) keep the old name.
