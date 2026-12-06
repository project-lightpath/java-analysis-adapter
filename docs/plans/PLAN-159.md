# PLAN-159 — Kind-gate the Quarkus bean arm (residual item 1)

Issue: project-lightpath/java-analysis-adapter#159, residual item 1 ONLY
(items 2–5 stay tracked in the issue; do not touch them).
Branch: `issue-159-bean-arm-shape` (from main @ f8d3e7d, the #161 merge).

NOTE: this file is the plan owner's authoritative version (round-1 review
repaired). An earlier unsolicited on-disk rewrite by the round-1 reviewer
session (E41–E47 variant) was discarded — it contained verification claims
the plan owner had not performed; every receipt below is first-hand.

## 0. Artifact-verified facts (preflight, all first-hand)

- **F1 — Quarkus build error, abstract class.** Quarkus 3.40.1
  `io.quarkus.scheduler.deployment.SchedulerProcessor.collectScheduledMethods`
  (raw source fetched from the `3.40.1` tag on GitHub) iterates EVERY
  `@Scheduled`/`@Schedules` annotation instance in the bean-archive index and
  throws `IllegalStateException("Non-static @Scheduled methods may not be
  declared on abstract classes and interfaces: %s() declared on %s", ...)`
  when the method is non-static and the declaring class is abstract or an
  interface. The check is in the raw-index collection step, BEFORE any bean
  resolution — it fires regardless of bean-defining annotations. A fact
  emitted for that method describes a method in an application that cannot
  deploy.
- **F2 — Arc bean-candidate exclusion (first-hand javap).**
  `io.quarkus.arc.processor.BeanDeployment.findBeans` disassembled from
  `~/.m2/repository/io/quarkus/arc/arc-processor/3.40.1/arc-processor-3.40.1.jar`
  (`javap -c -p`, bytecode offsets 189–278 in the candidate loop): a
  bean-archive class is skipped as a bean-class candidate when it is an
  interface (`Modifier.isInterface`), **abstract** (`Modifier.isAbstract`),
  an annotation (`ClassInfo.isAnnotation`), an **enum**
  (`ClassInfo.isEnum`), anonymous/local (`NestingType`), or a non-static
  inner class (`NestingType.INNER` + `!Modifier.isStatic`) — all BEFORE
  bean-defining-annotation discovery. So an abstract class or enum carrying
  `@ApplicationScoped` is never a bean class: its `@Observes` methods never
  register and its instance `@Scheduled` methods are dead even without F1.
- **F3 — @Observes on an abstract class, never an observer.** Direct
  consequence of F2 (Arc rejects abstract classes as bean classes); the
  `cdiBeanDeclared` arm promoting an abstract `@ApplicationScoped` class to
  bean status fabricates.
- **F4 — Spring side is different and stays as-is (split derivation).**
  (a) Template shape: Spring's `ScheduledAnnotationBeanPostProcessor` /
  listener post-processors select annotated methods through the bean's
  class hierarchy (`MethodIntrospector.selectMethods`), so an abstract
  `@Component` superclass's `@Scheduled` method is a real root when a
  concrete subclass bean exists — the concrete subclass is the
  scan-registered bean (`ClassPathScanningCandidateComponentProvider.
  isCandidateComponent` requires `metadata.isConcrete()`; abstract classes
  are excluded from component-scan candidates except `@Lookup`-bearing
  ones). Pinned by K7 with the subclass present in the fixture.
  (b) Abstract-`@Component`-ALONE (no subclass bean anywhere): never
  scan-registered, so the method never runs. The Spring arm keeps emitting
  this shape because the Spring branch is UNCHANGED by this issue — this is
  a PRESERVED PRE-EXISTING over-approximation, recorded as such (K7b pins
  the current behavior; it is not claimed to be a derived root). A Spring
  primary-source probe of the stereotype arm is out of scope for item 1 and
  stays recorded as a follow-up candidate.
- **F5 — the @Bean-registration arm is exempt (round 5, finding 1).** A
  `@Bean` method's resolved return type is registration evidence even for an
  interface; Spring's listener post-processors traverse interfaces (E30).
  The fix must not touch `registeredBeanTypes.contains(declaringType)`.
- **F6 — the static raw-index arm is exempt.** Static `@Scheduled` methods
  are collected from the raw index with NO declaring-type filter at all
  (E24/E34/E37): a static method is a root for ANY declared type, including
  abstract classes. The kind gate must only apply to the instance-method
  bean arm.
- **F7 — the auto-add-scope arm is already shape-gated.**
  `consumeEventAutoAddScopeTypes` requires `isArcBeanClassShape`, which
  already rejects abstract/enum/interface/local/inner — no change needed.

## 1. Current defect

`FrameworkEntrypointScanning.isBeanDeclared`, Quarkus branch:

```java
return quarkusAutoAddScopeTypes.contains(declaringType)
    || (isConcreteDeclaredType(scanner, file, declaringType)
        && cdiBeanDeclared(scanner, file, declaringType));
```

`isConcreteDeclaredType` filters only kind `interface` (`isConcreteType`).
An abstract class or an enum with a bean-defining annotation passes the kind
filter and `cdiBeanDeclared` checks only the annotation block — so an
instance `@Scheduled`/`@Observes` method on that shape emits through the
bean arm (Gate.BEAN for @Observes; the isBeanDeclared disjunct of
Gate.BEAN_OR_DECLARED_STATIC for @Scheduled instance methods — the static
disjunct returns early and is unaffected).

## 2. Fix (minimal, Quarkus branch only)

Add one private helper next to `isConcreteDeclaredType`, mirroring the kind
and abstract filters of `isArcBeanClassShape` (the declaration-shape
precedent from #94 rounds 3–5) WITHOUT the local/static-member filters
(local types are already declined by `cdiBeanDeclared`; the non-static
member class residual is #159's tracked sibling and STAYS UNFIXED here —
K10 pins that it still emits):

```java
/**
 * Declared type in Arc bean-candidate kind (see F2/F3 in PLAN-159):
 * a class or record — never an interface or enum — and not abstract.
 * Arc skips abstract classes and enums as bean-class candidates before
 * bean-defining-annotation discovery (BeanDeployment.findBeans,
 * arc-processor 3.40.1), and Quarkus SchedulerProcessor fails the build
 * for non-static @Scheduled methods on abstract classes and interfaces
 * — so the CDI bean arm must not promote those shapes. Local-type and
 * static-member-evidence filtering stay with the callers (cdiBeanDeclared
 * declines local classes; the non-static member-class shape is issue #159
 * residual, deliberately unfixed here).
 */
private static boolean isArcBeanKindDeclaredType(
    SourceMetadataScanner scanner,
    SourceMetadataScannerState.SourceFile file,
    String declaringType) {
  return scanner.typeDeclaration(file, declaringType)
      .filter(type -> "class".equals(type.kind()) || "record".equals(type.kind()))
      .filter(type -> !SourceMetadataScanner.hasModifier(
          scanner.typeAnnotationBlock(file, type.start()), "abstract"))
      .isPresent();
}
```

`isBeanDeclared` Quarkus branch becomes:

```java
return quarkusAutoAddScopeTypes.contains(declaringType)
    || (isArcBeanKindDeclaredType(scanner, file, declaringType)
        && cdiBeanDeclared(scanner, file, declaringType));
```

The Spring branch is UNCHANGED (F4/F5): `registeredBeanTypes.contains`
first, then `isConcreteDeclaredType && springComponent`.

Blast radius of the change, audited:
- Gate.BEAN (Spring listeners + Spring @Scheduled + Quarkus @Observes):
  Spring unaffected (K7/K7b pins); Quarkus @Observes gains the abstract/enum
  decline (K3/K4).
- Gate.BEAN_OR_DECLARED_STATIC (Quarkus @Scheduled): the static disjunct
  returns before `isBeanDeclared` (F6, K6/K12 pins); instance methods on
  abstract/enum bean-annotated shapes lose the bean-arm emission — the
  `isArcBeanClassShape` disjunct already declined the same shapes, so after
  the fix both disjuncts agree (decline).
- Gate.DECLARED_STATIC (@ConsumeEvent) and the auto-add-scope set: untouched
  (F7, E38-series pins).
- Records: kind `record` passes both filters — same eligibility as
  `isArcBeanClassShape` (E29/E31/E33 precedent through the shape arm;
  K11 adds the bean-arm record pin).
- A concrete class with abstract METHODS in its body does not trip the
  abstract filter: it reads the type declaration prefix, not the body (E36
  primitive; K9 pins the new call site).

## 3. Test matrix (FrameworkEntrypointFactsTest, prefix K)

RED cells (fail against unchanged production code — the residual emissions):

| Cell | Shape | Expect |
|------|-------|--------|
| K1 | Quarkus: abstract class + `@ApplicationScoped` declaring BOTH an instance `@Scheduled(every="5s")` method AND a STATIC `@Scheduled` sibling method — two fixtures in one cell, each carrying its own instance+static sibling pair: a top-level abstract class, and an ABSTRACT STATIC-NESTED member class (abstractness explicit) | no fact for either instance method (F1 build error); both static siblings still emit (F6 — same-class pairwise interaction: the fix must not let a per-class shortcut or an over-broad helper decline the static method in the same annotation block. The abstract static-nested fixture guards the implementer who keeps static-member evidence but drops the abstract filter — that shape would then emit; it declines via the abstract filter here) |
| K2 | Quarkus: enum + `@ApplicationScoped` + instance `@Scheduled` | no fact (F2 Arc exclusion) |
| K3 | Quarkus: abstract class + `@ApplicationScoped` + `@Observes` instance method | no fact (F3 Arc rejection) |
| K4 | Quarkus: enum + `@ApplicationScoped` + `@Observes` | no fact (F2) |

PIN cells (green before and after — guard the exempt/preserved shapes):

| Cell | Shape | Expect |
|------|-------|--------|
| K5 | Quarkus: concrete class + `@ApplicationScoped` + instance `@Scheduled` | emits (bean arm kept; duplicates Q6 cell-for-cell — the intent is the pin at the NEW call site through the new helper, cited deliberately) |
| K6 | Quarkus: abstract class + `@ApplicationScoped` + STATIC `@Scheduled` | emits (F6 static raw-index arm) |
| K7 | Spring: abstract `@Component` superclass with instance `@Scheduled` + a CONCRETE `@Component` subclass extending it | emits for the superclass method (F4(a) template shape — behavior PIN only: the scanner never consults the subclass, so this cell executes the same code path as K7b; the F4(a) derivation rests on the cited Spring sources alone, not on this fixture) |
| K7b | Spring: abstract `@Component` superclass with instance `@Scheduled`, NO subclass in the fixture | emits (F4(b): pin of the PRESERVED pre-existing over-approximation — component scan excludes abstract classes, so this shape has no bean; Spring arm unchanged by this issue; recorded as accepted over-approximation, NOT a derived root) |
| K8 | Quarkus: concrete class + `@ApplicationScoped` + `@Observes` | emits (@Observes bean arm kept; duplicates Q1 cell-for-cell — pin at the new call site, cited deliberately) |
| K9 | Quarkus: concrete `@ApplicationScoped` class whose body declares an abstract method, + instance `@Scheduled` | emits (E36 primitive, new call site). NOTE: the fixture is deliberately non-compilable Java (a concrete class cannot declare an abstract method) — it feeds the source scanner, not javac, per the E36 parse-only precedent |
| K10 | Quarkus: non-static member class + `@ApplicationScoped` + instance `@Scheduled` | STILL EMITS (tracked-residual pin: the helper deliberately omits `hasStaticMemberEvidence`; E27 pins only the unannotated shape. This cell reddens if the implementer copies `isArcBeanClassShape` wholesale and silently fixes #159's sibling residual — enforcing the plan's "stays tracked" commitment) |
| K11 | Quarkus: record + `@ApplicationScoped` + `@Observes` | emits (kind filter accepts `record` through the bean arm — E29/E31/E33 pin records only through the shape/auto-add-scope arms; nothing else reddens if the kind filter were narrowed to `class` only) |
| K12 | Quarkus: enum + STATIC `@Scheduled` | emits (F6 static arm, per-kind: enum is the kind this change newly discriminates on the instance side; existing static pins are interface/abstract/inner/local only) |
| K13 | Quarkus: LOCAL class (method-local declaration) + `@ApplicationScoped` + instance `@Scheduled` | no fact (pure BEHAVIOR pin: the decline is attributable to `cdiBeanDeclared`'s `isLocalType` filter at FrameworkEntrypointScanning.java:452-455 by code citation — the cell itself cannot distinguish helper-pass from helper-decline for locals, and stays green under r5 where the mutated helper declines locals itself; no existing pin exercises local + bean-defining annotation through the bean arm — E17b/E22b locals are unannotated and decline on the annotation check) |
| K14 | Quarkus: concrete `@ApplicationScoped` class + instance `@Scheduled`, where the TYPE annotation block contains the token "abstract" inside an annotation argument (e.g. `@RolesAllowed("abstract")` on the class) and inside a javadoc comment | emits (abstract-token boundary at the NEW call site: `hasModifier` masks annotation arguments and strips comments — `SourceMetadataScannerTextLayer12.java:63-66`, `maskAnnotationArguments(stripComments(...))` — so the token must not trip the filter; E17e pinned the symmetric boundary for "static", E36 the body-method direction) |
| K15 | Quarkus: record + `@ApplicationScoped` + instance `@Scheduled` | emits (record kind through Gate.BEAN_OR_DECLARED_STATIC — review round 1 post-implementation addition: K11 covered the record kind only through the @Observes Gate.BEAN arm; pairwise cell that reddens first if the scheduled-task gate diverges from the listener gate) |
| K16 | Quarkus: abstract `@ApplicationScoped` base with `@Observes` + concrete `@ApplicationScoped` subclass | no fact (CodeRabbit round 1 characterization pin: ArC 3.40.1 registers the inherited observer for the subclass bean — `findBeans` walks the superclass chain and adds the method to the observer map before the declaring-class abstract check — so the method CAN be a real root, but attribution needs inheritance following, the recorded #84/#94 inheritance-residual family; the kind gate deliberately declines — abstention is the safe direction — and the lost accidental coverage is a documented decline-side residual) |

Existing pins that already guard the other exemptions and must stay green:
E30 (@Bean-registered interface @EventListener emits — F5), E38/E38d
(auto-add-scope bean evidence — F7), **N3 (@Observes in a nested static
`@ApplicationScoped` class emits — the direct accept-side guard that the new
helper, which deliberately drops nesting/static-member checks, keeps passing
nested concrete bean-annotated classes through the modified isBeanDeclared
branch)**, E34 (static @Scheduled on abstract, unscoped — F6), E29/E31/E33
(records, shape arm), E23/E24/E25/E26 (interface declines), E27 (non-static
member class, unannotated — the tracked sibling residual), E36
(abstract-method-in-body, shape arm).

## 4. TDD protocol

1. RED_159: commit K1–K14 (15 test methods: K1–K4, K5, K6, K7, K7b, K8, K9,
   K10, K11, K12, K13, K14); run FrameworkEntrypointFactsTest — K1–K4 fail
   (facts exist today), K5–K14 pass as pins.
2. GREEN_159: minimal fix (§2); all K cells green.
3. REFACTOR if PMD forces placement changes (behavior identical, documented
   in the commit message).
4. Mutation receipts (temporarily break production, re-run K cells; each
   receipt lists the FULL expected-red and expected-green sets so isolation
   is provable):
   - r1: drop the abstract modifier filter → red K1, K3; green K2, K4,
     K5–K14. [EXTENDED over K16 after the CodeRabbit round (§7): r1 also
     reddens K16 — the abstract-filter drop restores the pre-fix
     base-attributed emission for the inherited-observer shape; verified
     by run, see RESOLUTION-159.]
   - r2: widen the kind filter to accept enums (kind filter → !interface) →
     red K2, K4; green K1, K3, K5–K14 (K12 must stay green: the static arm
     is untouched by the kind filter). K16 unaffected (the subclass's kind
     — class — already passes the class-or-record filter; the fixture
     declines via the base's abstractness).
   - r3: apply the kind gate to the SPRING branch too → red K7, K7b (proves
     the Spring preservation is deliberate, not accidental); green all
     other K cells AND E26 (@Component interface stays declined) + E30
     (@Bean-registered interface still emits — the F5-exempt registration
     arm must not over-decline).
   - r5: replace the new helper with `isArcBeanClassShape` in the Quarkus
     bean arm (over-fix shape) → red K10 ONLY (the tracked-residual pin:
     a non-static member class with `@ApplicationScoped` must still emit;
     the wholesale copy silently fixes #159's sibling residual); green
     K1–K9 (incl. K7b), K11, K12, K13, K14 (K1–K4 stay declined —
     `isArcBeanClassShape` is stricter; K13 stays green though its decline
     then comes from the mutated helper's own local filter — the cell is
     behavior-level, see §3).
   - r6: narrow the kind filter to `"class".equals(kind())` (drop `record`)
     → red K11 ONLY; green K1–K10, K12, K13, K14 (concrete classes K5/K8/K9
     unaffected, K12 via the static arm, K13 via the local filter).
   - r4 (RED-equivalent proof): revert the whole kind gate → red K1–K4.
     [EXTENDED over K16: r4 also reddens K16 — the reverted gate restores
     the accidental pre-fix emission of the inherited-observer shape;
     verified by run.]
5. Gates: `make adapter-test` (execution count 1276 → 1293 — 17 test
   methods: K1–K16 incl. K7b, with K15 and K16 the post-implementation
   review additions; zero failures; the floor raise is the
   `SurefireTestCounter 1276` argument in the Makefile adapter-test recipe,
   edited across the EVIDENCE/REVIEW commits), `make java-lint` (zero
   findings under the pinned Temurin), `make adapter-coverage` must hold
   the 85.0 line floor.

## 5. Documentation

- `docs/resolutions/RESOLUTION-159.md`: the fix, first-hand artifact
  receipts (F1 raw-source URL + quoted throw; F2 javap disassembly of
  arc-processor 3.40.1 `BeanDeployment.findBeans` with the candidate-filter
  bytecode), cell table, mutation receipts, gate numbers, and the explicitly
  NOT-changed list (Spring arm derivation F4 with the K7/K7b split, @Bean
  exemption F5, static arm F6, non-static member residual K10 — #159 items
  still tracked).
- In-issue #159 comment: item 1 delivered, items 2–5 remain tracked.

## 6. Review protocol

Adversarial review sessions (new sessions, ownWork, READ-ONLY — reviewers
must not modify the worktree) before and after implementation, per the
owner workflow; CodeRabbit on the PR, findings dispositioned with
commit-anchored receipts; do not merge.

## 7. CodeRabbit PR round 1 disposition plan (post-merge-candidate amendment)

CodeRabbit PR review returned 1 MAJOR + 1 Nitpick on HEAD 23c7867. Triage
(Engram recall + primary-source adjudication) and disposition:

- **MAJOR (comment 4814309897, FrameworkEntrypointScanning.java:420):
  "Concrete CDI beans lose observers inherited from abstract bases."**
  ADJUDICATED VALID as a fact: ArC 3.40.1 `BeanDeployment.findBeans` walks
  the superclass chain of each bean-class candidate (javap offsets
  1183–1221, `ClassInfo.superName()` → index lookup → loop) and adds an
  `@Observes` method to the observer map (offsets 1033–1048) BEFORE the
  declaring-class abstract check (1049–1057 gates only the `@Dependent`
  promotion of the declaring class). So a concrete `@ApplicationScoped`
  subclass bean inherits an observer declared on its abstract base, and the
  pre-fix adapter emitted that shape (accidentally correctly).
  DISPOSITION: **documented decline-side residual, not restored.**
  Rationale: (1) the lost shape is the corner where the abstract base
  ITSELF carries the bean-defining annotation — the common real-world
  inherited-observer shape (un-annotated base + annotated subclass) was
  NEVER covered and already sits in the recorded #84/#94 inheritance
  residual family (RESOLUTION-94: "inherited class-level listeners are not
  followed"); (2) item 1's minimal-change directive, plus a real
  gate-sharing hazard: the bean arm is shared between the @Observes and
  @Scheduled scans, and the @Scheduled side must keep declining (the
  SchedulerProcessor raw-index throw fires for ANY non-static @Scheduled
  on an abstract class, subclass or not — the whole application fails to
  build, so there is no real root to restore there); a restoration must be
  mechanism-aware. The single-level extends-clause seam is NOT new
  (AGENTS.md site-filter precedent, PR #7 item L), and the mechanism
  channel exists (`messageListenerMethods` already threads
  `autoAddScopeTypes` into exactly the @Observes scan — an
  `inheritedObserverBases` set could ride the same parameter); the
  follow-up candidate is recorded with that sketch in RESOLUTION-159;
  (3) AGENTS: abstention is the safe direction — the post-fix decline is
  never a false DEFINITE, while the pre-fix emission bundled this real
  root with the #159 fabrication. Other mechanisms audited: @ConsumeEvent
  on an abstract base lost nothing (Gate.DECLARED_STATIC →
  `isArcBeanClassShape` already declined abstract pre-fix;
  `consumeEventAutoAddScopeTypes` shape-gated), and interface
  default-method `@Observes` lost nothing (interfaces never bean
  candidates; the ArC superclass walk is `superName()` only).
  DELIVERABLES: K16 characterization pin (abstract `@ApplicationScoped`
  base + `@Observes` + concrete `@ApplicationScoped` subclass ⇒ no fact
  for `onBaseEvent` under ANY callee attribution — the assertion matches
  the method name, not the declaring type, so a subclass-attributing
  restoration also reddens it; same code path as K3, pinned like K7/K7b
  as a behavior pin, with the ArC receipt in its javadoc);
  RESOLUTION-159 residual entry with the primary-source receipt and the
  follow-up candidate; receipts r1/r4 partitions EXTENDED over K16 (see
  §4); the in-issue #159 note is DEFERRED to the PR reply (posted with the
  CodeRabbit disposition; issue #159 keeps items 2–5 tracked either way).
  Floor 1292 → 1293. Gates re-run after both: `make adapter-test` 1293/1293
  (floor raised), `make java-lint` PASS, `make adapter-coverage` holds the
  85.0 line floor (test-only addition; CI required check).
- **Nitpick (K14's `@Scheduled` assertion could pass through the
  `isArcBeanClassShape` disjunct of Gate.BEAN_OR_DECLARED_STATIC):**
  fixed — the TokenBoundary fixture gains an `@Observes` method asserted
  via observer metadata (Gate.BEAN has no shape fallback, so the assertion
  exercises `isArcBeanKindDeclaredType` directly).
- Gates re-run after both: `make adapter-test` 1293/1293 (floor raised),
  `make java-lint` PASS, `make adapter-coverage` holds the 85.0 line floor
  (test-only addition; CI required check).

## 8. Confidence

0.93 — the fix is one disjunct in one branch, the precedent
(`isArcBeanClassShape`) is in-file and pinned, both the Quarkus build error
(raw 3.40.1 source) and the Arc candidate filter (javap) are first-hand
verified, and two adversarial review rounds confirmed the production change
sound while hardening the matrix (K1 pairwise static/instance interaction,
K13 local-deferral pin, K14 abstract-token boundary pin, receipts r5/r6
proving K10/K11 non-vacuous). Residual risk: fixture mechanics for the new
cells (low — E17b/E25/E27/E38b fixtures show every shape) and PMD placement
churn (protocol step 3).
