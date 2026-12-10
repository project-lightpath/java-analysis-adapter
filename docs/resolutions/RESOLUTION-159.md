# RESOLUTION-159 — Kind-gate the Quarkus bean arm + close the remaining residual set

Parts: **Part 1** (item 1, delivered as PR #169, kept verbatim below) and
**Part 2** (items 1R, 2, 3, 4, 5 — branch
`issue-159-entrypoint-residuals`, commits RED_159R2 f564d5c1 →
GREEN_159R2 58eb40dd → EVIDENCE_159R2, no REFACTOR commit: the PMD-clean
helper placement landed in GREEN and is documented in its message).
Plan: `docs/plans/PLAN-159.md` Part 2 (five adversarial review rounds,
four blockers closed, verdict loop-complete at round 5).

## Part 2 — per-item outcomes (the issue checklist)

1. **Item 1 residual (1R): FIXED.** The abstract/enum shapes were
   already declined (Part 1, K1–K4). The remaining non-static member
   class + bean-defining-annotation shape no longer emits through the
   bean arm: the unified `isQuarkusBeanCandidateDeclared` (shape ∧
   `cdiBeanDeclared`) replaces the kind-only helper in
   `isBeanDeclared`'s Quarkus branch and in the #172 promotion witness.
   K10 inverted; K56/K57 added; the e2e
   `scheduled-inner-member-bean-residual` pin flipped to
   `expectedAbsent`. ArC receipt unchanged from Part 1 (findBeans
   candidate loop: `NestingType.INNER` + non-static skipped before
   bean-annotation discovery).
2. **Item 2 (@Vetoed): FIXED.** `isArcBeanClassShape` gained the veto
   filter, completing the findBeans candidate-loop model
   (kind/abstract/local/nesting/veto). Canonical recognition of
   `jakarta.enterprise.inject.Vetoed` only (ArC 3.40.1
   `DotNames.VETOED`, javap) through the family-wide canonical seam
   (qualified spelling or single-type import). Covers the consumer
   gate, the scheduler shape arm, and the auto-add-scope evidence
   channel; the #172 BASE promotion stays veto-blind by design (the
   inherited-observer walk reads the Jandex index, not candidates —
   javap `IndexClassLookupUtils.getClassByName`, offsets 1185–1212),
   so a vetoed abstract base with a concrete subclass bean still
   promotes (K55). Residuals kept as over-approximations: package
   `package-info` veto (needs package-declaration modeling) and the
   wildcard-import veto (the single-import canonical-seam convention;
   K53 pins), plus the javax spelling is ArC-faithfully NOT a veto
   (K72).
3. **Item 3 (enum-constant-body attribution): FIXED, including two
   duplicate-ID CRASH classes.** The `AnonymousType` seam now records
   enum-constant-body ranges (JLS 8.9.1: the body is javac's anonymous
   `E$1`; the seam cannot name it, so its members abstain to
   `"unknown"` like every `new X(){…}` member). Pre-fix, constant-body
   members attributed to the ENUM and produced: the crash
   (`quarkus-proxy-demo-…-name-…` duplicate fact IDs; any enum with a
   bean-defining annotation and a constant-body override of an
   abstract method), a mis-attributed static `@Scheduled` root
   (`demo.E#m` — not a member of `E`), and mis-attributed Spring
   listener/Spring-Quarkus route families. A REVIEW round-1/2
   adversarial audit added the same position-blind fixes at the two
   SELECTION sites that do not consult `typeContaining`:
   `proxyTargets` and `routesForFile` skip methods whose start lies
   inside any anonymous range (inclusive bounds — the METHOD regex's
   `[;{}\n]` leading token makes the first method inside a body start
   exactly AT the opening brace). This closed the pre-existing
   anonymous-class manifestations as well (run() pair crashes in the
   proxy family; anonymous `@GetMapping` pair crashes in the route
   family; lone anonymous members fabricating top-level owners).
4. **Item 4 (inherited class-level listeners / composed
   meta-annotations): KEPT DECLINING (pins + honest record).**
   `coAnnotationsSatisfied` reads only the declaring type's own block;
   K68 (inherited `@Controller`), K69 (user meta-annotation), K70
   (inherited `@RabbitListener`) pin the abstentions. `@Controller`
   is not `@Inherited`, so the Spring side of K68 is faithful;
   `@RabbitListener`/`@KafkaListener` ARE `@Inherited`-meta-annotated,
   so K70's decline loses possible REAL roots — restoring them needs
   per-annotation primary-source receipts plus the #84/#94
   inheritance-following machinery; recorded with the
   loss-of-coverage side stated.
5. **Item 5 (Quarkus build-step re-probe trigger): RECORDED.** A
   paragraph in the `FrameworkEntrypointScanning` class javadoc names
   the modeled 3.40.1 build steps and requires receipt re-probing on
   a Quarkus major that changes them; made durable by this record.
   No monitoring automation — a human check on major bumps, per the
   issue's "record it properly rather than implementing".

## Part 2 — receipts

- **Artifact facts (first-hand, PLAN-159 §P2.0 FV1–FV11):** ArC
  vetoed-candidate skip (javap, bytecode 471–500,
  `SkippedReason.VETOED`); package-level veto via `package-info`
  (javap 3662–3688 — recorded residual); `DotNames.VETOED` =
  jakarta-only (javap DotNames); the inherited-observer index walk
  (javap 1185–1212); VertxProcessor raw source
  (`autoAddScope` veto-blind, `collectEventConsumers` =
  `classBeans()` only); SchedulerProcessor raw source (static
  raw-index arm veto-blind, business arm from `beanStream().classBeans()`
  post-veto);
  JLS 8.9.1 constant-body binaries (`E$1`, javac-probed: static and
  instance methods in constant bodies compile into `E$1`); six
  crash/fabrication manifestations reproduced with exact fact-ID
  strings (P10b, P25, PR1, PR1b, PR2, PR5).
- **RED_159R2** (f564d5c1): focused partition exactly
  RED {K44, K45, K46, K46b, K47, K48, K49, K50, K10r, K56, K57, K59,
  K64, K76} + ERROR {K58, K60, K61, K62b, K74, K75} + the inverted A9
  red; all pins green (incl. the re-specced K73 emission). RED-run
  amendments: K64 moved pin→red (the P14 probe row was an artifact —
  the Spring bean arm DOES emit the constant-body method today), K74
  re-spelled to identical rendered paths (distinct paths render
  distinct route ids — no crash).
- **GREEN_159R2** (58eb40dd): all 20 decline cells green; the four
  sanctioned flips (K10, A9, and the two e2e `*-residual` scenarios)
  green by design; K62b amended callee-scoped mid-GREEN (the Quarkus
  proxy arm selects every non-constructor method — the `driver`
  sibling keeps its own fact; amend-RED disclosure per the #172
  convention).
- **Mutation receipts** (temporary production mutations, focused
  run, full partitions):
  - mv1 (veto filter dropped from `isArcBeanClassShape`) ⇒ red
    EXACTLY {K44, K45, K46, K46b, K47, K48, K49, K50} — the predicted
    set including K50 through the shared witness predicate; A9 green;
    everything else green.
  - mv2 (witness predicate reverted to `cdiBeanDeclared`-only in
    `concreteSubclassBeanExists`) ⇒ red {K50, K57} (predicted) plus
    the #172 witness-shape pins {K19, K20} — the full partition: the
    reverted predicate also witnesses abstract subclasses, which K19
    declines; K73 green as specified.
  - mv3 (local/static-member-evidence filters dropped from the shape)
    ⇒ red {K10r, K56, K57} (predicted) plus the filters' own guard
    cells {E17b, E17d, E17e, E22b, E27, E38c, K13}.
  - mv4 (enum seam arm dropped) ⇒ ERROR EXACTLY {K58, K60, K61, K75},
    red {K59, K64}; K62b and K74 GREEN (their anonymous ranges come
    from the pre-existing `new X(){}` arm) — the round-4 corrected
    partition confirmed by run.
  - mv5 (`;` sentinel dropped) ⇒ red EXACTLY {K71} (the enum-nested
    member class swallowed by the over-extended scan); K66/K67's
    emission arms stay green (their post-`;` members are METHODS
    whose declarations start before their body braces) — the
    sentinel's true guard set.
  - mv8 (proxy position gate dropped, seam kept) ⇒ ERROR {K58, K60,
    K61, K62b} + the inverted A9 fails (the receipt proving the
    sanctioned inversion guards the proxy edit).
  - mv9 (route position gate dropped, seam kept) ⇒ ERROR {K74, K75},
    red {K76}.
  - K66 has no mutation receipt by design (the paren rule is
    defensive; no legal-Java input observably distinguishes it —
    review round 3 finding 3, disposition (b)).
  - mv6 (whole-green revert) = the RED commit itself (f564d5c1's
    verified partition is the receipt).
- **Gates:** `make adapter-test` PASS zero failures across the
  default, large-archive and sootup executions
  (FrameworkEntrypointFactsTest 298/298,
  JavacProxyTargetMigrationTest 22/22,
  E2eScenarioSuiteTest 86/86);
  `make java-lint` PASS, zero findings outside the reviewed baseline
  under the pinned Temurin (helper placement chosen PMD-clean at
  GREEN: `appendEnumConstantBodyRanges` + `scanEnumConstantList` +
  depth-aware `matchingOpening`); `make adapter-coverage` PASS
  (JaCoCo `check@coverage-floor`, bundle line floor 0.85 met).
- **Sanctioned test edits (four, all recorded in the plan):** K10
  inverted (1R), `JavacProxyTargetMigrationTest.anonymousOwnerDeclines`
  (A9) inverted (positive `isEmpty()` assertions in both flag states),
  and the e2e scenarios `quarkus-event-bus/consume-event-vetoed-residual`
  and `quarkus-scheduler/scheduled-inner-member-bean-residual` flipped
  `expectedFacts` → `expectedAbsent` — both fixtures carried notes
  naming this exact flip as the pin's purpose.

## Part 2 — CodeRabbit PR review (round on #226, 3 actionable + 1 nitpick — all folded)

1. **CR-1 (plan table):** the K62b pointer row had swallowed K63's row
   — fixed (CR-2's own red-flagged row lives in the RED table).
2. **CR-2 (veto spelling-shadow) — VALID, reproduced, FIXED.** An
   in-scope member type named `Vetoed` shadows the canonical
   single-type import at the declaration annotation (JLS 6.4.1;
   javac-probed for the ENCLOSING-member and SELF-member shapes:
   the annotation resolves to the member — "incompatible types:
   Vetoed cannot be converted to Annotation" — so the simple spelling
   is a lookalike that ArC never sees as the veto). The pre-fix
   canonical-import arm applied the jakarta veto and wrongly declined
   (probe-verified). Fix: `isArcVetoed` splits the QUALIFIED spelling
   (self-identifying, always a veto — K81) from the SIMPLE spelling,
   which vetoes only when not shadowed by the same single-level arms
   the extends-resolution uses (`memberTypeShadowsImport`,
   `inheritedMemberTypeShadowsImport`). The addition tripped PMD's
   GodClass on `FrameworkEntrypointScanning` (WMC 49), so the veto
   logic moved to the new `ArcVetoScanning` class (the
   `InheritedObserverScanning` split precedent). Cells K78/K79/K80
   (RED → EMIT), K81 (pin). Deeper inheritance chains remain the
   documented house residual of both guards.
3. **CR-3 (concrete vetoed bases lose inherited observers) — VALID,
   FIXED.** ArC registers an inherited observer through a concrete
   subclass bean for CONCRETE bases too (the superclass walk reads
   the Jandex index — FV3), and the base's veto only removes the base
   from candidacy; the Part-2 direct-arm veto therefore lost the
   concrete-vetoed-base inherited root. Fix: the #172 base predicate
   admits concrete VETOED bean-annotated bases (class ∧
   cdiBeanDeclared ∧ (abstract ∨ vetoed)); witness, attribution,
   non-circularity and the @Scheduled channel unchanged. Cell K82
   (RED → EMIT); the standalone shape stays declined (K45).
4. **CR-4 (K61 did not exercise the no-sentinel boundary) — VALID.**
   K61's fixture `;` is load-bearing (separator path); javadoc/row
   corrected, and the TRUE no-sentinel shape (nothing after the last
   constant body) is pinned by K84 (green today, probe-verified).

Mutation receipts: mv10 (shadow guards dropped, veto kept) ⇒ red
exactly {K78, K79, K80}; mv11 (the CR-3 arm dropped) ⇒ red exactly
{K82}. A first mv10 attempt mis-targeted (killed the veto arm,
reddened K44–K50) and was discarded; the corrected run is the
receipt. Gates after the fold: `make adapter-test` PASS (FactsTest
304/304, MigrationTest 22/22, e2e 86/86), `make java-lint` PASS
(GodClass cleared by the ArcVetoScanning split), `make
adapter-coverage` PASS. Full record: PLAN-159 P2.13.

### Unresolved-comment triage round (P2.14, on #226's threads)

Triage: the CR-1 and CR-2 threads resolved (CodeRabbit's own
analysis confirmed CR-2 — "✅ Confirmed as addressed"); the CR-3
thread's requested fix was already implemented and replied
(c6231033/68afc6a4), and the sub-clause re-triage of BOTH full
comment bodies found no remaining production defect — but four
UNPINNED boundary behaviors, three named by the comments and one the
plan-reviewer's fourth call-site closure, all added as cells
(probe-verified GREEN at HEAD, reviewer-reproduced): **K85/K86**
(CR-2's observer and instance-scheduler arms of the member-shadow
lookalike veto — previously only the consumer arm was pinned),
**K87** (CR-3's override interaction, both directions: the un-vetoed
child's own override EMITS through the direct arm; the vetoed base
DECLINES via the #172 signature-key witness exclusion — the
fixture's two proxy_dispatch side facts recorded in the javadoc),
**K88** (the evidence-channel mirror of K47: the shadow lookalike
keeps the class in the auto-add-scope evidence set, so BOTH the
consumer and the observer emit). Plan-review round 1 (P2.14.1)
caught and folded two MAJORs: a scratch probe accidentally committed
with the plan (removed by amending the unpushed plan commit — the
AGENTS hygiene lesson recorded) and the stale-mv10 hazard
(r1/r4-extended-over-K16 precedent). Mutation receipt: **mv10
RE-RUN** (shadow guards dropped, veto kept) ⇒ red exactly {K78,
K79, K80, K85, K86, K88} — the partition doubles as the three new
shadow pins' non-vacuity proof; K87 correctly unaffected. Gates:
`make adapter-test` PASS (FactsTest 308/308), `make java-lint` PASS,
`make adapter-coverage` PASS. Full record: PLAN-159 P2.14.

### CodeRabbit verification-round triage (P2.15/P2.15.1, round 13:57Z on #226)

Eight findings: five FIXED (F1–F5), three dispositioned as documented
residuals (R1 reworded, R2 extended, R3 added). All eight claims were
reproduced first-hand before any design (V1/V3/V5/V6/V7 probes, and
the plan's two adversarial rounds independently re-verified them):

- **F1 (K89):** the veto lookup now argument-masks the declaring-type
  block (`@Marker(@jakarta.enterprise.inject.Vetoed)` is a nested
  annotation VALUE, not a direct annotation — javac puts only
  `Marker` on the class; the mask preserves direct spellings, paren
  interiors only).
- **F2 (K90):** the SHARED `memberTypeShadowsImport` excludes
  method-local declarations (JLS 6.3 — a local namesake suppressed a
  REAL veto, the fabrication direction; the four callers — veto,
  extends-resolution, quartz arm-B, receiver — all closed, existing
  shadow pins member/inherited only, none local).
- **F3 (K91):** the inherited-namesake guard walks EVERY lexical
  enclosing scope (immediate enclosure first; extend-not-replace — the
  immediate prefix stays; single inheritance edge per level; the
  fail direction is root-loss, never fabrication).
- **F4 (K92):** the vetoed arm of the #172 base predicate drops the
  annotation conjunct (under the veto the base's own evidence is
  moot — registration rides the child via the index walk); the
  abstract arm is byte-identical to #172's (K95 pins the inherited
  un-annotated-abstract asymmetry with the #84/#94 family).
- **F5 (K93/K94/K93b):** `schedulerAutoAddScopeTypes` (the mirror of
  the ConsumeEvent set, reusing QUARKUS_SCHEDULED_ANNOTATIONS' map,
  INSTANCE methods only — the static raw-index branch is not bean
  evidence, FV5) is admitted as a THIRD witness evidence kind,
  witness-only (R3 keeps it out of the observer evidence channel).
  Serves both base arms (K94 = the abstract-arm interaction cell).
- **Residuals:** R1 reworded (the qualified arm matches exact
  canonical TEXT — a `@Q.jakarta...` type-prefixed spelling already
  emits; the residual is the coincident-text shape, policy-recorded);
  R2 (per-signature witness channel — the #214 residual, extended to
  the vetoed corners); R3 (a scheduler-promoted class's OWN
  `@Observes` stays declined — pre-existing at the merge base, the
  fix is one line away once the mirror exists).

TDD: RED_159R3 (32d552d1) partition verified exactly {K89–K94} red +
{K93b, K95} pins green (316 cells). Mutation receipts, EXACT by run:
mv12 (argument mask dropped) ⇒ {K89}; mv13 (local filter dropped) ⇒
{K90} (a first no-op mutation attempt — `|| false ||` still evaluated
the conjunct — was discarded and re-run correctly; the same class of
mis-targeting hit mv16's first attempt, both per the mv10 precedent
of recording corrected runs); mv14 (chain walk reduced to the
immediate enclosing) ⇒ {K91}; mv15 (F4's annotation conjunct
restored) ⇒ {K92}; mv16 (scheduler witness admission dropped) ⇒
{K93, K94}; mv17 (the mirror's instance-only filter dropped) ⇒
{K93b}. PMD forced a second split after F5 tripped GodClass
(WMC 51): `AutoAddScopeTypesScanning` now holds both promotion
builders (the ArcVetoScanning precedent; `isArcBeanClassShape` and
`QUARKUS_SCHEDULED_ANNOTATIONS` widened package-private,
behavior-identical). Gates: `make adapter-test` PASS (FactsTest
316/316, MigrationTest 22/22, E2eScenarioSuiteTest 86/86, all three
surefire executions), `make java-lint` PASS, `make adapter-coverage`
PASS. The scratch-probe-in-git violation recurs no more: the P2.15
plan commits were amended (unpushed) the SECOND time it happened
(fa12ba9d's class), with zero scratch classes tracked ever since.
Full records: PLAN-159 P2.15/P2.15.1.

### Post-implementation review (round 1, on the P2.15 implementation)

Verdict NEEDS-WORK; one MAJOR, one MINOR, one NIT — all folded:

1. **MAJOR — F2's blast radius missed the receiver arm's METHOD-BODY
   use site:** a same-method local `class JobBuilder` in the @Bean
   body IS in scope at the receiver call (JLS 6.3 — the class-level
   "locals never shadow" argument does not cover method-body sites),
   and with the F2 filter the simple arm accepted the canonical
   import and FABRICATED a `spring-quartz-job` registration javac
   would never make (the reviewer's first-hand causality run:
   reverting only the filter restored the decline). Fold: the
   positional guard `localRegistrarTypeInMethodBody` (same-method
   local namesake ⇒ the simple arm declines for that @Bean method),
   RED-proven against the pre-guard code (Z40d's cell then
   fabricated `demo.MyJob#execute` exactly as the reviewer reported)
   and green after; cell **Z40d** joins the Z40 shadow family. The
   memberTypeShadowsImport javadoc now records the two-site split:
   class-level sites take the local FILTER, the one method-body site
   takes the positional guard.
2. **MINOR — F3's ordering comment contradicted the code:** the walk
   consults the IMMEDIATE enclosure first (the pre-F3 scope), not
   outermost-first; comment + resolution line corrected (result
   order-independent; the plan's "immediate first" was the correct
   statement).
3. **NIT — stacked duplicate javadoc** on memberTypeShadowsImport
   merged into one block carrying both the original semantics and
   the F2/F2′ record.

Gates after the fold: `make adapter-test` PASS (FactsTest 317/317 —
Z40d added), `make java-lint` PASS, `make adapter-coverage` PASS.

### Post-implementation review round 2 (P2.15) — disposition

Verdict NEEDS-WORK; one MAJOR (probe-proven), one MINOR — all folded:

1. **MAJOR — the INHERITED-member namesake axis fabricated at BOTH
   quartz sites** (the same holes F2's local axis closed, on the
   inherited axis — the reviewer's javac+adapter causality runs):
   (a) the RECEIVER arm — `Config extends Base` with a member
   `JobBuilder` in the selected Base; the canonical import is
   shadowed at the @Bean call by the member inherited into the
   declaring type (javac: the call cannot compile against the
   inherited member's shape) and the adapter FABRICATED a
   spring-quartz-job fact; (b) ARM B — `Outer extends Super` with a
   member `QuartzJobBean`; the nested SubJob's extends clause binds
   to the inherited member (javac: the @Override fails), and the
   adapter fabricated. The `inheritedMemberTypeShadowsImport` helper
   existed but was wired at neither quartz site; the receiver
   method-BODY site additionally needs the declaring type's OWN
   inherited members (in scope in the body — unlike the
   extends-clause/class-annotation sites), so the IncludingSelf
   variant was added. Both sites wired; cells **Z40e** (receiver)
   and **Z40f** (arm-B, on the reviewer's exact fixture — the first
   version of the cell imported `org.quartz.QuartzJobBean`, the
   wrong package, and could not redden; corrected and the receipt
   re-run) added to the Z40 family. Mutation receipts by run, EXACT:
   **mv18** (receiver wiring dropped) ⇒ {Z40e}; **mv19** (arm-B
   wiring dropped) ⇒ {Z40f}. The superclass-outside-selected-files
   bound stays the recorded #84/#94-family residual, exactly as the
   veto/extends sites already record.
2. **MINOR — the positional guard's javadoc over-claimed JLS 6.3
   scope:** the guard declines the WHOLE @Bean method — a deliberate
   superset (a local declared after the call, or inside a nested
   block not containing the call, still suppresses; both shapes
   javac-bind to the import and hold real registrations —
   over-decline, the safe direction). Javadoc reworded and the
   per-method-breadth approximation recorded.

Gates after the fold: `make adapter-test` PASS (FactsTest 319/319 —
Z40e/Z40f added), `make java-lint` PASS, `make adapter-coverage`
PASS.

## Part 2 — residuals deliberately left (all recorded in PLAN-159 P2.6)

Package-level veto (package-info), wildcard-import veto, the `E$N`
constant-subclass model (a real constant-body static `@Scheduled`
root exists at `E$1#m` and is abstained), restoring inherited
`@RabbitListener`/`@KafkaListener` (needs `@Inherited` receipts +
#84/#94 machinery), the producer channel's position-blind candidateId
(latent fabricated-owner attribution; no crash, no fact without an
injection consumer — injectionFactId carries the injection point's
sourceOffset), the proxy/registration GATES being annotation-driven
not kind-gated (single proxy facts for enum/abstract bean-annotated
classes — separate follow-up), and item 5's re-probe trigger living
as documentation only.

---

# RESOLUTION-159 — Part 1 (item 1, delivered as PR #169)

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
