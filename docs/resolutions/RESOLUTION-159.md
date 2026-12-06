# RESOLUTION-159 — Kind-gate the Quarkus bean arm (residual item 1)

Issue: project-lightpath/java-analysis-adapter#159, residual item 1.
Items 2–5 remain tracked in the issue. Branch: `issue-159-bean-arm-shape`.
Plan: `docs/plans/PLAN-159.md` (three adversarial review rounds, verdict
PLAN-SOUND at round 3, all findings addressed pre-implementation).

## What landed

`FrameworkEntrypointScanning.isBeanDeclared`, Quarkus branch, now requires
the declaring type to be in Arc bean-candidate KIND before `cdiBeanDeclared`:
new private helper `isArcBeanKindDeclaredType` (kind `class` or `record` —
never `interface` or `enum` — and no `abstract` modifier in the type
declaration prefix). An abstract class or enum with a bean-defining
annotation no longer promotes its instance `@Scheduled`/`@Observes` methods
to entrypoint roots.

Deliberately NOT changed (each pinned, see receipts):
- **Spring branch** (`isConcreteDeclaredType` + `springComponent`, and the
  `registeredBeanTypes` arm): untouched. An abstract `@Component`
  superclass's method can be a real root via a concrete subclass bean
  (Spring's post-processors select methods through the class hierarchy);
  the abstract-`@Component`-alone shape keeps emitting as a preserved
  pre-existing over-approximation (component scan excludes abstract
  classes — `isCandidateComponent` requires `isConcrete()`), recorded here
  as a Spring-side follow-up candidate, not a derived root (K7/K7b).
- **@Bean-registration arm** (round-5 finding 1 exemption, E30).
- **Static `@Scheduled` raw-index arm** — emits for ANY declared type
  (K1 static siblings, K6, K12).
- **Auto-add-scope arm** — already `isArcBeanClassShape`-gated (E38 series).
- **Non-static member class + bean-defining annotation** — still emits
  (K10); #159's tracked sibling residual, unfixed here.

## Artifact receipts (first-hand)

- Quarkus 3.40.1 `io.quarkus.scheduler.deployment.SchedulerProcessor.
  collectScheduledMethods` (raw source, `3.40.1` tag on GitHub): throws
  `IllegalStateException("Non-static @Scheduled methods may not be declared
  on abstract classes and interfaces: %s() declared on %s", ...)` in the
  raw-index collection step, before bean resolution — the abstract +
  instance-`@Scheduled` shape is a guaranteed build failure.
- `io.quarkus.arc.processor.BeanDeployment.findBeans` disassembled from
  `~/.m2/repository/io/quarkus/arc/arc-processor/3.40.1/arc-processor-3.40.1.jar`
  (`javap -c -p`, candidate-loop bytecode offsets 189–278): bean-archive
  classes are skipped as bean-class candidates when interface, abstract,
  annotation, enum, anonymous, local, or non-static inner — before
  bean-defining-annotation discovery. An abstract class or enum carrying
  `@ApplicationScoped` is never a bean class.

## Test evidence

- **RED_159** (3863cf9): 15 new cells (K1–K14 incl. K7b) in
  `FrameworkEntrypointFactsTest`; focused serial run 168 tests, exactly the
  predicted 4 failures (K1–K4 — the residual emissions, each a POSSIBLE
  `framework_entrypoint` fact for an instance method on an
  abstract/enum + `@ApplicationScoped` shape). K5–K14 passed as pins.
- **GREEN_159** (fcfdd2a): the helper; focused run 168/168.
- **Mutation receipts** (temporary production mutations, focused class run,
  full red/green partitions per the plan protocol):
  - r1 (drop the abstract filter): red K1, K3; all other K cells green.
  - r2 (kind filter widened to `!interface`, accepting enums): red K2, K4;
    all others green. First attempt mis-targeted `isArcBeanClassShape`
    (identical filter text, earlier in the file) and reddened E35/E38c —
    retargeted to the new helper; the corrected run is the receipt.
  - r3 (kind gate applied to the Spring branch too): red K7, K7b; E30
    (@Bean-registered interface) and E26 (@Component interface) green. First
    attempt accidentally deleted the `registeredBeanTypes` arm (reddening
    E30/e20/eventListenerOnBeanRegisteredTypeEmits) — corrected to swap
    only the stereotype-arm helper; the corrected run is the receipt. The
    mis-targeted run incidentally confirms E30's dependence on the
    registration arm.
  - r4 (whole kind gate reverted): red K1–K4 (RED-equivalent proof).
  - r5 (helper replaced by `isArcBeanClassShape` — over-fix shape): red
    K10 ONLY (the tracked-residual pin; K1–K4 stay declined, concrete
    accepts stay green).
  - r6 (kind filter narrowed to `class` only): red K11 ONLY (record through
    the bean arm).
- **Gates**: `make adapter-test` 1293/1293, zero failures (floor raised
  1276 → 1293 — 17 new test methods; Makefile `SurefireTestCounter` arg;
  1291 after the RED/GREEN/EVIDENCE commits, 1292 after review round 1
  added K15, 1293 after the CodeRabbit round added K16). `make java-lint`
  PASS (zero findings under the pinned Temurin 17.0.21.1; no PMD-forced
  refactor). `make adapter-coverage` 86.76% business-logic line coverage
  (floor 85.0).
- **Extended receipts over K16** (CodeRabbit round; focused class run;
  K16's guarding direction is the restoration mutations): r1′ (drop the
  abstract modifier filter) → red K1, K3, **K16** — the drop restores the
  pre-fix base-attributed emission of the inherited-observer shape;
  r4′ (whole kind gate reverted) → red K1–K4, **K16**. K16's assertion
  matches the method name (`onBaseEvent`), not the declaring type, so a
  subclass-attributing restoration also reddens it.

## Incident record

The round-1 plan-review session overwrote `docs/plans/PLAN-159.md` despite
a read-only instruction, introducing verification claims the plan owner had
not performed. The rewrite was discarded; the arc-processor javap
disassembly was then performed first-hand by the plan owner and every
receipt in this record is first-hand. Subsequent review sessions ran under
a reinforced read-only instruction.

## Residuals (unchanged, tracked in #159)

Items 2–5 of the issue: `@Vetoed` on an unscoped `@ConsumeEvent` class,
enum-constant-body method attribution, single-level class-level
co-annotation gates, Quarkus build-step re-probe trigger. Plus, from this
resolution: the Spring abstract-`@Component`-alone over-approximation
(preserved, K7b) and the non-static member class + bean-defining-annotation
shape (preserved, K10) — both pre-existing, both now pinned so a future fix
is a deliberate, visible change.

NEW decline-side residual (CodeRabbit PR round 1, MAJOR, adjudicated valid
against primary source): an `@Observes` method declared on an abstract base
that itself carries a bean-defining annotation, where a concrete subclass
bean exists — ArC 3.40.1 registers the inherited observer for the subclass
bean (`BeanDeployment.findBeans` walks the superclass chain and adds the
method to the observer map before the declaring-class abstract check,
javap offsets 1033–1057/1183–1221), so the method CAN be a real root. The
kind gate declines this shape (K16 characterization pin) because
attributing it requires following inheritance — the recorded #84/#94
inheritance-residual family — and abstention is the safe direction per
AGENTS. The pre-fix emission of this shape was accidental coverage bundled
with the #159 fabrication: without a concrete subclass bean, the same
shape is never invoked at all (@Scheduled: the whole application fails to
build; @Observes: the observer is never registered, since the abstract
base is not a bean and no subclass bean exists). Restoring the
inherited-observer root is a follow-up candidate: the single-level
extends-clause seam already exists (AGENTS.md site-filter precedent, PR #7
item L), and an `inheritedObserverBases` set could ride the
`autoAddScopeTypes` parameter channel in `messageListenerMethods` without
touching the shared `gateAllows`/`isBeanDeclared` — deliberately not done
under item 1's minimal-change directive, and any restoration must keep the
`@Scheduled` side declining (the gate is shared between the @Observes and
@Scheduled bean arms). `@Scheduled` is unaffected by the residual: the
SchedulerProcessor raw-index throw fires for ANY non-static `@Scheduled`
on an abstract class, subclass or not — the whole application fails to
build, so there is no real root to lose. Other mechanisms audited
(weakness disposition): `@ConsumeEvent` on an abstract base lost nothing —
its arm is `Gate.DECLARED_STATIC` → `isArcBeanClassShape`, which already
declined abstract before this change, and `consumeEventAutoAddScopeTypes`
is shape-gated the same way; interface `default`-method `@Observes` lost
nothing — interfaces are never bean candidates (the findBeans candidate
filter) and the superclass walk uses `superName()` only, so the shape
declined pre- and post-fix.

## CodeRabbit PR review (round 1)

1 MAJOR + 1 Nitpick, both dispositioned with primary-source adjudication:
- MAJOR (inherited observers on abstract bases): adjudicated VALID (ArC
  bytecode receipt above); disposition = documented decline-side residual
  + K16 characterization pin, not restored (minimal-change directive,
  inheritance-following is the #84/#94 residual family).
- Nitpick (K14's `@Scheduled` assertion could pass through the
  `isArcBeanClassShape` disjunct of Gate.BEAN_OR_DECLARED_STATIC): fixed —
  the TokenBoundary fixture gained an `@Observes` method asserted via
  observer metadata (Gate.BEAN has no shape fallback).

## Review round 1 (post-implementation)

Verdict IMPLEMENTATION-SOUND; findings addressed in the REVIEW_159 commit:
stale `isConcreteDeclaredType` javadoc fixed (it still described
`cdiBeanDeclared` as downstream); K15 added closing the record × instance
`@Scheduled` cell through Gate.BEAN_OR_DECLARED_STATIC (K11 covered only
the @Observes arm); the `scheduledTaskMethods` comment now states the K10
over-emission explicitly; floor 1291 → 1292. Disposition of the
verbatim-filter-duplication NIT (kind+abstract filter text shared with
`isArcBeanClassShape`): kept — minimal-change constraint; the hazard
materialized once in receipt r2's mis-targeted first attempt and is
recorded here so the next editor of either site checks line context first.
