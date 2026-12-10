# PLAN-159 — Kind-gate the Quarkus bean arm (residual item 1)

Issue: project-lightpath/java-analysis-adapter#159, residual item 1 ONLY
(items 2–5 stay tracked in the issue; do not touch them).

Branch: `issue-159-bean-arm-shape` (from main @ f8d3e7d, the #161 merge).

> **v1 STATUS: DELIVERED.** The item-1 work below shipped as PR #169
> (RED_159 3863cf9 → GREEN_159 fcfdd2a → EVIDENCE_159 6f4e69e → REVIEW
> commits; record: RESOLUTION-159.md; K1–K16). The sections from §0 to §8
> are the delivered item-1 plan, kept verbatim. **Part 2** (below) plans
> the REMAINING #159 residuals — items 1R, 2, 3, 4, 5 — on branch
> `issue-159-entrypoint-residuals` rebased onto post-#172/#214 main.
> Highest existing K-cell: K43 (#172 rounds); Part 2 continues at K44.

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

---

# PLAN-159 Part 2 — Remaining #159 residuals (items 1R, 2, 3, 4, 5)

Round 2, branch `issue-159-entrypoint-residuals` (rebased onto post-#172
main; HEAD 4a205e3b, the #214 merge). Scope ruling, verified against
RESOLUTION-159/RESOLUTION-172 and the merged K1–K43 cells before any
design:

- **Item 1 residual (1R)** = the non-static member class + bean-defining
  annotation shape that still emits through the bean arm (K10 pins the
  emission; RESOLUTION-172 §"item 1 disposition" left it with #159 and
  names the seam: static-member-evidence filtering in
  `isArcBeanKindDeclaredType`). The abstract/enum shapes of the issue text
  are already declined (K1–K4, PR #169) — NOT redone here. Follow-up
  #213 (static inherited @Observes) is a separate issue, not pulled in.
- **Item 2** = `@Vetoed` vs. the auto-add-scope model (fix).
- **Item 3** = enum-constant-body method attribution (fix; a scratch probe
  found it is not just mis-attribution — a constant-body override of the
  enum's abstract method under a bean-defining annotation CRASHES the
  adapter with duplicate fact IDs).
- **Item 4** = single-level class-level co-annotation gates (KEEP
  DECLINING; pins + documentation — restoring inheritance following
  needs per-annotation `@Inherited` verification and hierarchy machinery
  from the #84/#94 out-of-scope family; composed user meta-annotations
  stay declined by the canonical seam).
- **Item 5** = Quarkus build-step re-probe trigger (DOCUMENTATION only).

All probe observations below are first-hand scratch-probe runs (ephemeral
class `Scratch159ProbeTest`, deleted before the RED commit; 24 probe cells
run under the repo Maven test lane).

## P2.0 Artifact-verified facts (preflight, all first-hand)

- **FV1 — ArC vetoed candidate skip.** arc-processor 3.40.1
  `BeanDeployment.findBeans`, javap (`~/.m2/.../arc-processor-3.40.1.jar`,
  bytecode 471–500 in the candidate loop): a class for which
  `isVetoed(ClassInfo)` is true is added to `SkippedClass` with
  `SkippedReason.VETOED` — never a bean candidate. `isVetoed`
  (javap 3662–3688): `@Vetoed` on the class, OR a
  `<package>.package-info` class annotated `@Vetoed` (package-level veto).
  `DotNames.VETOED` = `jakarta.enterprise.inject.Vetoed` only (javap
  DotNames: `ldc class jakarta/enterprise/inject/Vetoed`) — a javax
  spelling is NOT vetoed in ArC 3.40.1, so the adapter gate recognizes the
  jakarta canonical spelling only. This runs INSIDE the same candidate
  loop as the kind/abstract/local/nesting filters of F2
  (RESOLUTION-159) — veto completes the candidate model of
  `isArcBeanClassShape`.
- **FV2 — package-level veto needs package-info modeling.** The
  `package-info` arm of `isVetoed` cannot be modeled without
  package-declaration parsing (out-of-scope machinery for this bounded
  change); recorded as a documented over-approximation residual (the
  shape keeps emitting — same fail direction as today).
- **FV3 — inherited observers are veto-exempt at the INDEX level.**
  `findBeans`' superclass walk reads `IndexClassLookupUtils.getClassByName`
  (javap offsets 1185–1212: `superName()` → `getClassByName`) — the Jandex
  index, NOT bean candidates. So an abstract `@Vetoed` base with a
  concrete `@ApplicationScoped` subclass bean still gets its `@Observes`
  method registered (RESOLUTION-172 residual 8's non-manifestation claim
  is first-hand verified). Consequence: the veto filter must NOT be added
  to `cdiBeanDeclared` (the #172 base-promotion condition 2 uses it) — it
  is added at the DIRECT bean-candidate sites only, and the #172 base
  keeps promoting (cell K55).
- **FV4 — VertxProcessor is veto-blind but downstream is not.** Raw
  source 3.40.1 `io.quarkus.vertx.deployment.VertxProcessor`:
  `autoAddScope()` produces `AutoAddScopeBuildItem` with no veto check,
  BUT `collectEventConsumers` iterates
  `beanRegistrationPhase.getContext().beans().classBeans()` — the
  post-veto bean stream. A vetoed class's `@ConsumeEvent` consumer is
  never registered (item 2's exact claim, primary-source verified).
- **FV5 — SchedulerProcessor: static arm veto-blind, business arm
  post-veto.** Raw source 3.40.1
  `SchedulerProcessor.collectScheduledMethods`: STATIC `@Scheduled`
  methods are collected from the raw `BeanArchiveIndexBuildItem` index
  with NO declaring-type filter beyond the abstract/interface build-error
  rule (a static method on a vetoed class IS scheduled — keep emitting,
  cell K51); non-static business methods come from
  `beanDiscovery.beanStream().classBeans()` (vetoed classes are excluded
  BEFORE the stream exists) — instance methods on a vetoed class are
  never scheduled, whether scoped (bean arm) or unscoped
  (auto-add-scope arm; `autoAddScope()` itself has no veto check — ArC
  consumes the build item inside bean deployment where FV1's skip
  applies; the added `@Singleton` is moot).
- **FV6 — enum constant bodies are anonymous classes (JLS 8.9.1).**
  javac compiles each constant body with methods into an anonymous nested
  class (`E$1`); the members belong to that class, not the enum. The
  adapter's text seam has no `E$N` model, so the honest bounded model is
  ABSTENTION: constant-body members never attribute to the enum. This
  matches the existing anonymous-class seam exactly
  (`computeTypeContaining` returns `"unknown"` when
  `anonymousTypeContaining` hits — the `new X() {...}` precedent), so
  the fix extends `AnonymousType` extraction with enum-constant-body
  ranges and every consumer inherits the behavior; no per-family edits.
- **FV7 — the crash.** Scratch probe: `enum E { FOO { @Override public
  void name() {} }; public abstract void name(); }` with
  `@ApplicationScoped` on the enum makes `JavaAnalysisAdapter.analyze`
  throw `IllegalArgumentException: fact IDs must be unique within a
  relationship set: quarkus-proxy-demo-...-name...` — the constant-body
  override AND the enum's own abstract declaration both attribute to
  `E#name` and the proxy/identity family (`BoundedFrameworkModelIdentity`,
  `framework.id() + "-proxy-"`) emits two facts with one ID. Minimal
  shape needs no `@Scheduled`/`@Observes` — only a bean-defining
  annotation on the enum plus a constant-body override of an abstract
  method. Legal Java; the adapter crashes on it. FV6's seam fixes the
  root cause (the override attributes to `"unknown"`, the abstract
  declaration keeps its single fact).
- **FV8 — constant-body static `@Scheduled` mis-attribution.** Scratch
  probe: unscoped `enum E { FOO { @Scheduled public static void m(){} }; }`
  emits `quarkus-scheduled-task` for `demo.E#m` today — a callee that is
  not a member of `E` (the real root, if any, is `E$1#m`). Under FV6 the
  attributed type becomes `"unknown"` and all gates decline (even the
  static raw-index arm requires a declared type). Abstention, documented;
  restoring would need the `E$N` model (follow-up candidate).
- **FV9 — item 4 declines are structural.** Scratch probes: inherited
  class-level `@Controller` (+ subclass `@MessageMapping`), user
  meta-annotation `@MyController` (meta-annotated with the canonical
  `@Controller`) + `@MessageMapping`, and inherited class-level
  `@RabbitListener` (+ subclass `@RabbitHandler`) all produce ZERO facts
  today: `coAnnotationsSatisfied` reads only the declaring type's own
  annotation block. Spring registers neither the inherited
  non-`@Inherited` `@Controller` stereotype nor (for the composition
  shape) anything the bounded model can prove; the `@RabbitListener`/
  `@KafkaListener` side is `@Inherited`-meta-annotated in Spring, so a
  REAL root may exist there — restoring it needs per-annotation
  `@Inherited` receipts plus the #84/#94 inheritance-following
  machinery. Decision: KEEP DECLINING (safe abstention), pin all three
  shapes, document both directions honestly (loss-of-coverage side
  included).
- **FV10 — the canonical seam is single-import-driven family-wide.**
  `importedTypes` resolves EXPLICIT imports only (TextLayer06:58–72;
  `extractOnDemandImportPackages` exists but is not consulted by
  `canonicalAnnotationOccurrences`). A `@Vetoed` spelled via
  `import jakarta.enterprise.inject.*;` is therefore NOT canonical under
  the family convention (the same residual shape as a wildcard-imported
  `@ConsumeEvent`/`@Scheduled`): the veto gate deliberately follows the
  convention and the wildcard-import-veto shape stays emitting
  (documented over-approximation, cell K53 pins it).
- **FV11 — the proxy and route families are position-blind; the
  duplicate-ID crash has SIX manifestations (plan review round 1
  BLOCKER + round 2 BLOCKER — all reproduced first-hand by the plan
  owner).** `SourceMetadataScannerFrameworkLayer00.proxyTargets`
  (lines 175–204) enumerates raw `methods(file)` for any file whose class
  block passes `cdiBean` and attributes every selected method to
  `file.typeName()`; `BoundedFrameworkModelIdentity.proxyFactId`
  (132–145) has no `method.start()`. The ROUTE family is the same:
  `routeFactId` (Identity:32–48) has no position, `routesForFile`
  (FrameworkRouteScanning:116–121) keeps a method iff
  `innermostType(...) == topLevelType` — `innermostType`
  (TextLayer11:69–74) is TypeInfo-based only, so anonymous-class and
  constant-body methods pass — and `factOwner`
  (SourceMetadataScannerReflectionLayer00:171–173) is `file.typeName()`
  position-blind (used for the route callee, BoundedFrameworkModelRouteFacts:56).
  First-hand scratch probes: (P25) `@ApplicationScoped` class with
  `public void run()` + anonymous `Runnable` `run()` CRASHES
  (`quarkus-proxy-demo-anonpair-run`); (P26) a lone anonymous `run()`
  gets a proxy fact attributed to the top-level class; (K58's shape,
  P10b) the enum constant-body override crashes the proxy family;
  (PR1/PR1b) Spring `@RestController` with an outer `@GetMapping m()`
  plus an anonymous-class `@GetMapping m()` CRASHES
  (`spring-boot-route-demo-ctrl-m-get`, with the SAME id whether the
  paths differ or not); (PR5) a lone anonymous `@GetMapping anonOnly()`
  emits a FABRICATED route fact `callee=demo.C#anonOnly` attributed to
  the top-level class; (PR2) a Quarkus `@Path` enum with two
  constant bodies each `@GET m()` CRASHES
  (`quarkus-route-demo-eres-m-get-e`). Both selection sites need the
  position gate (P2.2e); every remaining fact-id digest carries a
  position (`entrypointFactId`, `lifecycleFactId:279`,
  `generatedFactId:183`, `injectionFactId:72`
  — round 2 verified) except the LATENT producer channel (P2.6
  residual).

## P2.1 Probe behavior map (all first-hand, current code)

| Probe | Shape | Today |
|-------|-------|-------|
| P1 | unscoped `@Vetoed` top-level + `@ConsumeEvent` | EMITS consumer |
| P2 | `@Vetoed @ApplicationScoped` + `@Observes` | EMITS observer |
| P3 | `@Vetoed @ApplicationScoped` + instance `@Scheduled` | EMITS |
| P3b | unscoped `@Vetoed` + instance `@Scheduled` | EMITS (shape arm) |
| P4 | `@Vetoed` + STATIC `@Scheduled` | EMITS (keep, FV5) |
| P5/P8 | unscoped `@Vetoed` + `@ConsumeEvent` + `@Observes`, both metadata | consumer EMITS; observer EMITS through the auto-add-scope evidence channel |
| P6 | same-package lookalike `@interface Vetoed` + `@ConsumeEvent` | EMITS (keep) |
| P7 | `@Vetoed` via wildcard import + `@ConsumeEvent` | EMITS (keep, FV10) |
| P20 | `@Vetoed` static member class + `@ConsumeEvent` | EMITS |
| P21 | `@Vetoed` token in comment/annotation argument + `@ConsumeEvent` | EMITS (keep) |
| P17 | `@Vetoed @ApplicationScoped` concrete subclass of abstract `@Observes` bean base | base EMITS (witness bug) |
| P18 | `@Vetoed @ApplicationScoped` abstract `@Observes` base + concrete subclass bean | base EMITS (keep, FV3) |
| P19 | plain #172 control | base EMITS |
| P9 | non-static member + `@ApplicationScoped` + `@Observes` | EMITS (1R) |
| K10 | non-static member + `@ApplicationScoped` + instance `@Scheduled` | EMITS (1R, existing pin) |
| P10/P10b | enum + `@ApplicationScoped` + constant-body override of abstract method | CRASH (FV7) |
| P11 | unscoped enum + constant-body STATIC `@Scheduled` | EMITS mis-attributed (FV8) |
| P12 | enum + `@ApplicationScoped` + constant-body `@Observes` | no fact |
| P13 | unscoped enum + constant-body `@ConsumeEvent` | no fact |
| P14 | Spring `@Component` enum + constant-body `@EventListener` | RED-RUN CORRECTION: EMITS `demo.Named#onEvent` (`spring-message-listener`) — the original "no fact" probe reading was an artifact (superseded by the RED run of the K64 cell) |
| P24 | constant body with nested anonymous + local class; enum-own sibling STATIC `@Scheduled` | enum-own sibling EMITS; no crash |
| P15/P16/P22 | inherited `@Controller`; user meta-annotation; inherited `@RabbitListener` | no facts (FV9) |
| P25 | `@ApplicationScoped` class: `public void run()` + anonymous `Runnable` `run()` pair | CRASH (latently pre-existing; FV11) |
| P26 | `@ApplicationScoped` class: lone anonymous `run()`, no outer collision | no crash; proxy fact emitted attributed to the TOP-LEVEL class (fabricated owner; FV11) |
| PR1/PR1b | Spring `@RestController`: outer `@GetMapping m()` + anonymous-class `@GetMapping m()` pair (distinct or absent paths) | CRASH `spring-boot-route-demo-ctrl-m-get` (route family; FV11) |
| PR2 | Quarkus `@Path` enum: two constant bodies each `@GET m()` | CRASH `quarkus-route-demo-eres-m-get-e` (route family; FV11) |
| PR5 | Spring `@RestController`: lone anonymous `@GetMapping anonOnly()` | fabricates a route fact, `callee=demo.C#anonOnly` (FV11) |

## P2.2 Fix design

### 2a. Veto completes the Arc candidate shape (item 2, FV1/FV4/FV5)

`FrameworkEntrypointScanning`:

- New canonical set `VETOED_CANONICAL_NAMES =
  Set.of("jakarta.enterprise.inject.Vetoed")` (ArC 3.40.1 recognizes the
  jakarta spelling only — FV1 javap).
- New helper `isArcVetoed(scanner, file, declaringType)`: canonical
  `@Vetoed` occurrence on the declaring type's annotation block (the
  same `declaringTypeAnnotationBlock` channel `cdiBeanDeclared` uses;
  canonical via `canonicalAnnotationOccurrences` — FV10 convention:
  qualified spelling or single-type import only).
- `isArcBeanClassShape` gains the veto filter. Its javadoc becomes the
  complete `findBeans` candidate-loop model: kind class/record,
  non-abstract, non-local, nesting/static evidence, and not vetoed.
  This covers all three call sites, each ArC-faithful: the
  `@ConsumeEvent` `Gate.DECLARED_STATIC` arm (auto-add-scope shape
  model; FV4), the `@Scheduled` `Gate.BEAN_OR_DECLARED_STATIC` shape
  disjunct (FV5, INSTANCE methods only — the static disjunct returns
  before any shape predicate, keeping FV5's static arm), and
  `consumeEventAutoAddScopeTypes` (the evidence channel closes for
  vetoed classes — the @Observes-on-vetoed-@ConsumeEvent-class shape
  declines).

### 2b. Bean-candidate predicate unification (item 1R + veto wiring)

The K10 non-static-member residual (1R) and the veto fix share one
predicate. New package-private helper in `FrameworkEntrypointScanning`:

```java
static boolean isQuarkusBeanCandidateDeclared(
    SourceMetadataScanner scanner,
    SourceMetadataScannerState.SourceFile file,
    String declaringType) {
  return isArcBeanClassShape(scanner, file, declaringType)
      && cdiBeanDeclared(scanner, file, declaringType);
}
```

- `isBeanDeclared` Quarkus branch second disjunct becomes
  `isQuarkusBeanCandidateDeclared(...)`. The static-member-evidence and
  non-local filters now apply to the `@Observes`/`@Scheduled` bean arms:
  a non-static member class is never an Arc bean candidate
  (RESOLUTION-159 F2 candidate-filter receipt, `NestingType.INNER` +
  `!static` skip) so the emission was a fabrication — K10 flips to a
  decline cell, K56 (the `@Observes` form) reddens.
- `InheritedObserverScanning.concreteSubclassBeanExists` second disjunct
  becomes `isQuarkusBeanCandidateDeclared(...)`: a non-static-member
  subclass (K57) or vetoed subclass (K50) is no promotion witness — both
  ArC-faithful; a plain concrete bean subclass still witnesses (existing
  #172 cells guard).
- `isArcBeanKindDeclaredType` is DELETED (both its call sites now share
  the candidate predicate; its javadoc narrative moves to
  `isArcBeanClassShape`/`isQuarkusBeanCandidateDeclared`).
- `cdiBeanDeclared` stays veto-blind DELIBERATELY (FV3): the #172
  base-promotion condition must keep promoting vetoed bases. The veto
  only filters bean-candidate sites (direct arms, witness arm) and the
  shape/auto-add-scope sites (2a) — never base promotion.
- Spring branch untouched (veto is CDI-only; `registeredBeanTypes` and
  the stereotype arm keep their semantics).

### 2c. Enum-constant-body ranges at the anonymous seam (item 3, FV6–FV8)

`SourceMetadataScannerTextLayer15.extractAnonymousTypes(source)` gains a
second arm, enum-constant bodies:

```java
for (TypeInfo type : extractTypeDeclarations(source)) {  // reuse TextLayer08, same string
  if (!"enum".equals(type.kind())) continue;
  int bodyOpening = matchingOpening(source, type.end());  // '}' at end() → its '{'
  int depth = 0, paren = 0, i = bodyOpening + 1;
  while (i < type.end()) {
    char c = source.charAt(i++);
    if (c == '(') paren++;
    else if (c == ')') paren = Math.max(0, paren - 1);
    else if (c == '{' && paren == 0 && depth == 0) {      // constant body opens
      int closing = matchingDelimiter(source, i - 1, '{', '}');
      if (closing < 0) break;
      ranges.add(new AnonymousType(i - 1, closing));
      i = closing + 1;                                    // jump the interior
    } else if (c == '{') depth++;
    else if (c == '}') depth--;
    else if (c == ';' && paren == 0 && depth == 0) break; // end of the constant list
  }
}
```

Notes on the hazards, all fail-safe (a wrong range can only add
`"unknown"` attribution = decline, never fabricate):

- Comments are STRIPPED before every extract
  (`structuralSource = stripComments(raw)`, offset-preserving; the seam
  input is `literalMaskedSource = maskStringLiterals(structuralSource)`)
  — comment braces cannot mis-balance the scan (plan review round 1,
  finding 2; the plan previously claimed the seam was comment-blind —
  wrong). String/char literals are masked. The remaining hazard family
  is malformed non-compiling input (stray code braces), which
  over-detects → decline (safe) or under-detects → emission preserved
  (safe).
- `@Anno({1,2})` array initializers sit inside parens (paren>0): skipped
  by the paren rule (K66 pins the annotated-constant boundary; the rule
  is DEFENSIVE — the jump-via-`matchingDelimiter` algorithm balances
  arg braces either way, so no mutation can observably redden a cell
  through it — documented, not mutation-guarded — plan review round 1,
  finding 3).
- Nested types after the `;` sentinel are never scanned (the region
  breaks at depth-0 `;`) — K71 pins an enum-nested member class still
  emitting.
- Constant-body interiors are jumped (their nested anonymous/local types
  inherit `"unknown"` attribution via the recorded range — honest per
  FV6: the real binaries are `E$1`, `E$1$1`, unnameable in the seam).
- `matchingOpening` is a DEPTH-AWARE reverse brace scan from
  `type.end()` (plan review round 3, NIT 6 — pinning the spec so no
  implementer hand-rolls a naive backwards `indexOf('{')`): the
  constant bodies between the body's `{` and `}` contain balanced
  brace pairs, so the scan counts `}` as depth+1 and returns at the
  first `{` that closes to depth 0. `TypeInfo.end()` is the body's
  closing brace by construction (TextLayer08:
  `result.add(new TypeInfo(name, kind, matcher.start(), closing))`,
  where `closing = matchingDelimiter(...)` returns the close index);
  the literal-masked, comment-stripped source has balanced code
  braces; malformed input (unbalanced braces) drives the scan to -1
  and the enum arm records nothing — decline-safe.
- NIT 4 (round 3, accepted duplication): the P2.2c arm calls
  `extractTypeDeclarations(source)` inside the static
  `extractAnonymousTypes(String)` compute even though
  `FileExtracts.typeDeclarations` memoizes the same list from the
  same string — one redundant O(n) regex pass per FIRST extraction of
  a file, correct by construction (same input string, provably
  identical offsets). Accepted and recorded; threading the memoized
  list would change the static helper's signature shared by tests for
  no measurable gain.
- NIT 5 (round 3, record correction): the file-primary
  `classAnnotationBlock` is `structuralSource[0, typeDeclarationStart)`
  — it NECESSARILY contains the primary type's own annotations (that
  is how `cdiBean(classBlock)` works). The safe fact is narrower: a
  compilation-unit header's package/import lines cannot contribute a
  canonical `@`-token occurrence because package-level annotations
  are legal only in `package-info.java` (exactly FV2's out-of-scope
  arm), so neither `isArcVetoed` nor the existing `cdiBean` can
  mis-read the header. Recorded so a future reader does not "fix" the
  block boundary.

`computeTypeContaining` needs NO change: its anonymous short-circuit
already maps anything inside a recorded range to `"unknown"`. Every
consumption path rooted in `typeContaining` inherits the behavior
(entrypoints, routes, reflection attribution) — but FV11 shows the
proxy/identity family is NOT `typeContaining`-rooted, so one per-site
edit is required (P2.2e); the "no per-family edits" claim of the first
draft was wrong and is withdrawn.

### 2e. Position abstention for anonymous-range methods at BOTH
selection sites (FV11, plan review rounds 1–2)

Two selection sites are position-blind with position-blind fact ids:

1. `proxyTargets` (SourceMetadataScannerFrameworkLayer00:175) selects
   from raw `methods(file)` and attributes at `file.typeName()` level.
2. `routesForFile` (FrameworkRouteScanning:116–121) selects methods by
   TypeInfo containment only (anonymous-class and constant-body
   methods pass) and renders the callee through the position-blind
   `factOwner`.

Both get the SAME position gate, reusing the existing helper with its
INCLUSIVE bounds — do NOT hand-roll new containment arithmetic:

```java
SourceMetadataScannerTextLayer15.anonymousTypeContaining(
    file, SourceMetadataScanner.declarationStart(file, method.start())) != null
```

The bounds are load-bearing (plan review round 2, finding 2): the
METHOD regex's leading token is `[;{}\n]`, so a method that is the
FIRST declaration inside an anonymous body — the common
`new Runnable(){ public void run(){} }` shape — matches at an offset
equal to the range's opening `{`; `anonymousTypeContaining` uses
inclusive bounds (`range.start() <= index && range.end() >= index`,
TextLayer15:120–131) and therefore catches it. A strictly-inside
predicate would let the boundary case through and K62b would still
crash. (Offset consistency between the coordinates is verified:
stripComments, maskStringLiterals, and maskAnnotationArguments are all
offset-preserving — round 2, verified sound.)

Honest abstention per FV6/FV11: the binary owner of such a method is an
anonymous class (`Outer$1`/`E$1`) unnameable in the text seam; the
current attribution fabricates a top-level owner (P26, PR5) and, on a
signature/path collision with an outer method, crashes the adapter
outright (P25, P10b, PR1, PR2). All five manifestations close with
these two edits, which ride the SAME range list extended by P2.2c
(constant bodies). Spring-side effects are the same abstention
direction (`@Transactional`-style proxy methods and `@GetMapping`-style
routes declared inside anonymous classes no longer attribute to the
class).

### 2d. Javadoc re-probe trigger (item 5)

One paragraph in the `FrameworkEntrypointScanning` class javadoc (and a
mirror section in RESOLUTION-159): the auto-add-scope arms model the
Quarkus 3.40.1 build steps (`VertxProcessor.autoAddScope`,
`SchedulerProcessor.autoAddScope`, `collectScheduledMethods`,
`BeanDeployment.findBeans`); all receipts pinned to 3.40.1; a Quarkus
major that changes those steps requires re-probing the receipts before
trusting the model. No code, no test — a documentation/monitoring note,
as the issue asks ("record it properly rather than implementing").

## P2.3 Cell matrix (FrameworkEntrypointFactsTest, K44+)

RED cells (fail/crash today — the fabricated emissions and the FV7
crash):

| Cell | Shape | Expect after fix |
|------|-------|------------------|
| K44 | unscoped top-level `@Vetoed` + canonical `@ConsumeEvent` | no consumer fact [P1] |
| K45 | `@Vetoed @ApplicationScoped` + `@Observes` | no fact [P2] |
| K46 | `@Vetoed @ApplicationScoped` + instance `@Scheduled` | no fact [P3] |
| K46b | unscoped `@Vetoed` + instance `@Scheduled` (auto-add-scope arm) | no fact [P3b] |
| K47 | unscoped `@Vetoed` + `@ConsumeEvent` + `@Observes`, both metadata | no fact for `onEvent`; no fact for `onObs` (evidence channel closed; family separation unchanged) [P5/P8] |
| K48 | `@Vetoed` static member class + `@ConsumeEvent` | no fact [P20] |
| K49 | `@Vetoed` record + unscoped `@ConsumeEvent` | no fact (record kind passes shape; veto drops) |
| K50 | `@Vetoed @ApplicationScoped` concrete subclass of abstract `@ApplicationScoped` `@Observes` base | no fact (witness closed) [P17] |
| K10r | K10 REWRITTEN (sanctioned): non-static member + `@ApplicationScoped` + instance `@Scheduled` | no fact (the 1R fix inverts the pin) |
| K56 | non-static member + `@ApplicationScoped` + `@Observes` | no fact [P9] |
| K57 | non-static member `@ApplicationScoped` subclass of abstract `@Observes` bean base | no fact (witness shape/nesting) |
| K58 | enum + `@ApplicationScoped` + abstract `name()` + constant-body `@Override name()` | analyze() COMPLETES (no duplicate-ID crash); exactly ONE `quarkus-proxy-` fact remains (the enum's own abstract method); no constant-body entrypoint fact [P10b, FV7/FV11] |
| K59 | unscoped enum + constant-body STATIC `@Scheduled` | no fact [P11/FV8] |
| K60 | enum + `@ApplicationScoped` + enum-own abstract `name()` + constant-body `@Override name()` + enum-own instance `@Scheduled enumTick()` + constant-body instance `@Scheduled constTick()` | analyze() COMPLETES; callee-scoped proxy assertions: exactly ONE `quarkus-proxy-` fact for `E#enumTick`, exactly ONE for `E#name`, ZERO for any constant-body callee (the v1 kind gate declines both scheduled sides per K2; review round 2 finding 3 + round 3 finding 2: the Quarkus proxy arm selects EVERY non-constructor method of the cdiBean file, so a bare count would be TWO — the assertions are callee-scoped); no entrypoint fact for the enum-own or body methods [P10] |
| K61 | enum + `@ApplicationScoped` + enum-own abstract `name()` + TWO constant bodies, no trailing `;`, each `@Override name()` | no crash (the duplicate-ID crash REQUIRES the bean-defining annotation for `proxyTargets`' `cdiBean` gate — spelled, review round 3 finding 3); zero constant-body facts; exactly ONE `quarkus-proxy-` fact for `E#name` |
| K62b | `@ApplicationScoped` class with `public void run()` + anonymous `new Runnable(){ public void run(){} }` pair | analyze() COMPLETES; exactly ONE `quarkus-proxy-` fact (the outer method); the PRE-EXISTING anonymous manifestation closed by P2.2e [P25, FV11] |
| K74 | Spring `@RestController` (canonical single-type imports) with outer `@GetMapping("x") m()` + anonymous-class `@GetMapping("x") m()` pair at the SAME rendered path | analyze() COMPLETES; exactly ONE route fact for `demo.Ctrl#m` (the anonymous method abstains). RED-RUN AMENDMENT: the original a/b distinct-path spelling renders DISTINCT ids — no crash, 2 facts — the collision needs identical rendered paths (PR1b); [PR1/PR1b, FV11] |
| K75 | Quarkus `@Path("e")` enum, two constant bodies each `@GET public String m()` | analyze() COMPLETES; ZERO route facts (both constant-body methods abstained) [PR2, FV11] |
| K76 | Spring `@RestController`, lone anonymous `@GetMapping anonOnly()` method | ZERO route facts (the fabricated top-level-owner route closes) [PR5, FV11] |
| K78 | member `@interface Vetoed` in the ENCLOSING type shadows the canonical import; `@Consumer` + `@ConsumeEvent` | EMITS (the shadowed simple spelling is a lookalike — JLS 6.4.1, javac-probed; CodeRabbit CR-2, RED pre-fix) |
| K79 | the SELF-member shape: member `@interface Vetoed` inside the consuming class | EMITS (javac-probed: the self-member shadows at the class's own declaration annotation; CodeRabbit CR-2, RED pre-fix) |
| K80 | the INHERITED-member shape: enclosing type extends a selected superclass declaring a visible member `@interface Vetoed` | EMITS (the single-level inherited-member shadow, CR-2's third arm; RED pre-fix) |
| K81 | the QUALIFIED spelling `@jakarta.enterprise.inject.Vetoed` WITH the member lookalike in scope | declines (qualified is shadow-proof — PIN) |

PIN cells (green before and after — guard exemptions and boundaries):

| Cell | Shape | Expect (unchanged) |
|------|-------|--------------------|
| K51 | `@Vetoed` + STATIC `@Scheduled` | EMITS (FV5 static raw-index arm) [P4] |
| K52 | same-package lookalike `@interface Vetoed` + `@ConsumeEvent` | EMITS (canonical seam) [P6] |
| K53 | `@Vetoed` via `import jakarta.enterprise.inject.*` + `@ConsumeEvent` | EMITS (FV10 family convention; documented over-approximation) [P7] |
| K54 | unscoped class + canonical `@ConsumeEvent`; the token `Vetoed` appears ONLY inside an annotation ARGUMENT on the class's own type block (e.g. `@RolesAllowed("Vetoed")`) — comments are stripped before extraction so their half is moot, and a method-block `@SuppressWarnings("Vetoed")` sits outside the type block entirely | consumer fact STILL EMITS (the veto check reads the declaring-type block with annotation arguments masked; the pin exercises exactly the surface it claims — round 4, finding 9) [P21] |
| K55 | `@Vetoed @ApplicationScoped` abstract `@Observes` base + concrete `@ApplicationScoped` subclass | base method EMITS (FV3 index walk; the #172 residual-8 non-manifestation) [P18] |
| K62 | enum + `@ApplicationScoped` + constant-body `@Observes` | no fact (enum kind gate; seam non-interference) [P12] |
| K63 | unscoped enum + constant-body `@ConsumeEvent` | no fact [P13] |
| K64 | Spring `@Component` enum + constant-body `@EventListener` | NO fact after the seam. RED-RUN AMENDMENT (supersedes the P14 probe row): the Spring bean arm EMITS the constant-body method today, attributed `demo.Named#onEvent` (`spring-message-listener`, POSSIBLE) — the earlier "no fact" probe reading was an artifact; the emission is precisely the item-3 mis-attribution on the SPRING side, so the cell is RED, not a pin [verified in the RED run] |
| K65 | constant body with nested anonymous + local class; enum-own sibling STATIC `@Scheduled` | sibling EMITS; no crash [P24] |
| K66 | `@Anno({1, 2})` annotated constant with a body carrying `@Scheduled`; enum-own STATIC `@Scheduled` after `;` | body declines; enum-own EMITS (annotated-constant boundary; arg braces cannot corrupt the jump-balanced scan) |
| K67 | constant with arguments `FOO(1) { … }` (body carries `@Scheduled`); enum-own STATIC `@Scheduled` after `;` | body declines; enum-own EMITS |
| K68 | inherited class-level `@Controller`/`@RestController` + subclass `@MessageMapping` | no fact (FV9 abstention pin) [P15] |
| K69 | user meta-annotation `@MyController` + `@MessageMapping` | no fact (FV9) [P16] |
| K70 | inherited class-level `@RabbitListener` + subclass `@RabbitHandler` | no fact (FV9) [P22] |
| K71 | enum-nested EXPLICITLY-`static` member class (`public static class Inner`, after `;`) + `@ApplicationScoped` + `@Observes` | EMITS (guards the `;` sentinel and nested-in-enum attribution; a BARE member class of an enum is an inner class — javac-probed `E$Inner(E)` — and must keep declining via `hasStaticMemberEvidence`, so the cell spells `static` explicitly; review round 1, finding 5) |
| K72 | `import javax.enterprise.inject.Vetoed` + `@Vetoed` + canonical `@ConsumeEvent` | EMITS (jakarta-only canonical set, ArC 3.40.1 vetoless for javax — FV1; review round 1, finding 4a) |
| K73 | TOP-LEVEL abstract `@ApplicationScoped` base with `@Observes` + concrete STATIC-NESTED (`public static class Sub extends Base` inside an outer class) `@ApplicationScoped` subclass | base observer EMITS via `inheritedObserverBases` membership — the evidence-set disjunct deliberately BYPASSES the new candidate predicate (ArC registers through the subclass bean; the base's own non-candidate shape is irrelevant) — guards a future over-fix shape-gating the base arm (review round 1 finding 4b; RE-SPELLED round 4 BLOCKER: the original nested-BASE spelling is unresolvable today — `memberTypeShadowsImport` abstains on an in-scope member namesake, no extends spelling binds to `Outer$Base` — a NAME-RESOLUTION residual, not a #159 one, recorded here honestly; the witness holds in the re-spelled shape pre- and post-fix through the static-nested subclass, N3 precedent) |
| K82 | CONCRETE vetoed `@ApplicationScoped` base with `@Observes` + concrete `@ApplicationScoped` subclass | base observer EMITS — the BASE promotion extended to concrete-vetoed bases (ArC's index walk registers the inherited observer for concrete bases too; the veto only removes the base from candidacy — CodeRabbit CR-3, RED pre-fix; the standalone shape stays declined via K45) |
| K84 | TRUE no-sentinel shape: two constant bodies, NOTHING after the last one (no `;`, no enum-owned members) | completes; ZERO constant-body proxy facts (the terminal loop boundary; CodeRabbit CR-4 PIN — K61 keeps the separator-path coverage; probe-verified green post-GREEN) |

Existing cells that must stay green (regression set): K1–K9, K11–K16,
K17–K43 (#172 — especially the K18/K19/K31 witness cells, the K38/K41
resolution guards, K42/K43), N3 (static-nested `@Observes`), the
E14/E16/E38 series (unvetoed `@ConsumeEvent`/auto-add-scope), E23–E26,
E27, E29–E33, E36, the Q/L series, and the PROXY-family tests in
`JavaAnalysisAdapterTest` and `JavacProxyTargetMigrationTest` —
EXCEPT A9, the one sanctioned inversion below (P2.2e abstains
anonymous-range methods; any OTHER collateral reddening there is a
defect in the fix, not the suite).

Sanctioned edits to existing tests — TWO, both recorded here and in the
commit messages:
1. **K10 rewritten** as the 1R decline cell (the "STILL EMITS" pin is
   inverted by this issue's own fix).
2. **`JavacProxyTargetMigrationTest.anonymousOwnerDeclines` (A9,
   lines 254–282) inverted** (plan review round 3, BLOCKER; mechanics
   re-specified round 4, finding 5): the
   cell is POSITIVELY PINNED on the exact fabrication P2.2e removes —
   a `@Component` class whose field initializer declares
   `new Object() { @Transactional public void run() {} }`; today it
   asserts the anonymous `run` IS a scanned proxy target (non-vacuity
   `orElseThrow`) and the flag-off golden shows the fabricated
   `demo.Own#run` proxy fact exists. Inverted pin, spelled to the
   file's actual helpers: the scanned-target assertion becomes the A10
   count pattern already in-file (stream-filter + `assertEquals(0,
   ...)` — `target(...)` returns via `findFirst().orElseThrow()` and
   cannot express emptiness), and the golden halves are replaced by
   explicit `proxies(off, "demo.Own#run")`/`proxies(on, ...)`
   `isEmpty()` assertions in BOTH flag states (`goldenOff` asserts
   existence and is unusable post-inversion; the positive `isEmpty()`
   assertions are NON-vacuous — they redden under any regression).
   Verified by the reviewers to be the ONLY anonymous fixture
   positively pinning a
   proxy target (A10/A11/A13/A15/A16 are nested named/local classes;
   the other anonymous fixtures are reflection/extraction harnesses;
   A9's `Own` has no other `@Transactional` method to alloy).
   The mv8 partition EXTENDS: under mv8 (gate reverted), the inverted
   A9 fails again — the receipt proving the inversion guards the
   proxy edit. No other existing cell is edited.

Beyond the two edits, the standing constraint: the
veto/nesting/constant-body filters may only redden the cells they were
derived to close plus the sanctioned inversions; any other
reddening at GREEN is a defect in the fix, not the suite.

GREEN-RUN AMENDMENT (sanctioned edits 3 and 4 — the e2e `*-residual`
scenario pins, flipped after the first full-gate run exposed them;
both fixtures/expected-facts carry a FLIPPED note): **`quarkus-event-bus/
consume-event-vetoed-residual`** and **`quarkus-scheduler/
scheduled-inner-member-bean-residual`** pin, with in-code notes naming
exactly the moment a fix should flip them, the two over-approximations
this change closes (item 2's veto consumer, item 1R's non-static-member
scheduled method). Their `expectedFacts` become `expectedAbsent`
counterparts (the suite's decline form). These are the K44/K10 story at
end-to-end granularity — the same sanctioned class of inversion,
recorded in the GREEN commit message and RESOLUTION-159.

## P2.4 TDD protocol

1. **RED_159R2**: all Part-2 cells (K44–K76 above, K10 rewritten);
   delete the scratch probe class; focused run — the RED set is
   {K44, K45, K46, K46b, K47, K48, K49, K50, K10r, K56, K57, K59, K64,
   K76} red (K64 moved from pin to red in the RED-run amendment — the
   Spring bean arm emits the constant-body method today; the P14
   probe row was an artifact) + {K58, K60, K61, K62b, K74, K75} ERROR
   (the FV7/FV11 duplicate-ID crashes; K74 spelled at identical
   rendered paths). All pins green. Full-suite
   gate note: `make adapter-test` CANNOT be green at RED (the six
   crash cells error on unchanged production code). The RED commit
   carries them anyway (zero-edit discipline: no `@Disabled`); the
   plan owner verifies and records the focused partition, and the FULL
   zero-failure gate becomes binding from GREEN onward.
2. **GREEN_159R2**: minimal fix (P2.2a/2b/2c/2e); focused K44–K76 run
   green; full `make adapter-test` zero failures (any collateral
   reddening in unrelated cells = defect in the fix, investigate before
   proceeding); `make java-lint` zero findings. The two sanctioned
   inversions (K10r, A9) flip green in this run by design.
3. **REFACTOR_159R2** only if PMD forces helper placement changes
   (behavior identical, documented in the commit message).
4. **EVIDENCE_159R2**: mutation receipts (temporary production
   mutations, focused Part-2 run, full red/green partitions recorded):
   - mv1 (veto filter dropped from `isArcBeanClassShape`) ⇒ red every
     veto DECLINE cell: K44, K45, K46, K46b, K47, K48, K49, K50; green
     the pins K51–K55, K72 and everything else. Partition recorded by
     run.
   - mv2 (shared candidate predicate reverted to `cdiBeanDeclared`-only
     in `concreteSubclassBeanExists`) ⇒ red K50, K57; green the rest
     (witness-specific; K73 must stay green — the base arm is untouched).
   - mv3 (static-member-evidence filter dropped from the shared
     candidate predicate's shape arm — kind+abstract-only shape) ⇒ red
     K10r, K56, K57; green everything else.
   - mv4 (enum-constant-body arm dropped from `extractAnonymousTypes`) ⇒
     ERROR K58, K60, K61, K75 (the crashes whose colliding ranges come
     from the enum arm; round 4, MAJOR: K62b and K74 stay GREEN —
     their anonymous `new X(){}` ranges come from the pre-existing
     arm, which mv4 does not touch); red K59 and K64 (the enum-arm
     mis-attributions, K64 via the Spring bean arm); green all pins
     (the partition documents it).
   - mv5 (`;`-sentinel break dropped in the constant-list scan) ⇒ red
     K71 and the K66/K67 enum-own-static emission arms (over-extended
     scan swallows nested members; K73 contains no enum and cannot be
     affected — round 4, finding 6); partition recorded by run.
   - mv8 (P2.2e position gate dropped from `proxyTargets`, seam kept) ⇒
     ERROR K58, K60, K61, K62b (the duplicate-ID crashes are
     proxy-family-side); the INVERTED A9 fails again (the anonymous
     `run` re-enters the scanned target set — the receipt proving the
     sanctioned inversion guards the proxy edit, review round 3);
     green everything else — proves the proxy crash cells depend on
     the proxy edit, not only the seam (review round 1 BLOCKER
     receipt).
   - mv9 (P2.2e position gate dropped from `routesForFile`, seam kept)
     ⇒ ERROR K74, K75; red K76; green everything else — the route-side
     mirror of mv8 (review round 2 BLOCKER receipt).
   - K66 has NO mutation receipt: the paren rule is defensive and no
     legal-Java input observably distinguishes it (review round 1,
     finding 3, disposition (b)) — documented here rather than
     mutation-guarded.
   - mv6 (whole GREEN reverted) ⇒ the RED set again
     (RED-equivalence proof).
5. Gates: `make adapter-test` zero failures; `make java-lint` zero
   findings; `make adapter-coverage` holds the 85.0 floor (native JaCoCo
   `check@coverage-floor`; the production changes are in three files,
   all inside the measured denominator).

## P2.5 Review protocol (owner instruction)

Adversarial pre-implementation plan review (subagent, READ-ONLY,
Engram-grounded) → findings dispositioned here → implement →
post-implementation adversarial review subagent (full, READ-ONLY) → loop
with NEW subagents until no new addressable findings → one PR
(referencing #159, itemizing per-item outcomes) → `@coderabbitai full
review` → disposition → monitor pipeline. Not merging.

## P2.6 Residuals this change deliberately leaves (all documented)

1. Package-level veto (`package-info` `@Vetoed`, FV2) — needs
   package-declaration modeling; the shape keeps emitting
   (over-approximation).
2. Wildcard-import veto (FV10, K53) — family convention,
   over-approximation.
3. The `E$N` constant-subclass model (FV8): a constant-body STATIC
   `@Scheduled` method may be scheduled as `E$1#m` in a real Quarkus
   build; the adapter abstains because `E$1` is unnameable in the text
   seam.
4. Restoring inherited `@RabbitListener`/`@KafkaListener` (FV9):
   `@Inherited`-meta-annotated in Spring, so a real root may exist;
   needs per-annotation primary-source receipts + #84/#94 machinery.
5. The proxy/identity and route families' duplicate-ID manifestations
   are CLOSED by P2.2e (FV11); what remains is their bean/registration
   GATES being annotation-driven, NOT kind-gated: an enum or abstract
   class with `@ApplicationScoped` still gets single proxy facts for
   its own declared methods. OUT OF the entrypoint-gate scope of #159;
   recorded for a separate follow-up.
6. **Producer channel (round 2, finding 4 — LATENT, recorded not
   fixed):** `producerCandidate` (FrameworkBeanScanning:206–222) builds
   `candidateId = factOwner#name(params)` with position-blind
   `factOwner`; an anonymous-class `@Produces` method attributes to the
   top-level class when an injection consumer materializes the fact
   (probes PR6/PR7: no crash and no standalone fact without a
   consumer — `injectionFactId` carries the injection point's
   `sourceOffset`, so no duplicate-ID manifestation was found). A
   fabricated-owner provider attribution is possible the same way P26
   fabricated a proxy owner; closing it is the same one-line gate if a
   follow-up wants it, deliberately not widened into this change
   (bound: no crash, no fact without a consumer; the #159 scope is
   entrypoint gates). Same one-line note for generated-family owner
   attribution (`generatedFactId` has method.start() — no crash;
   `factOwner` at BoundedFrameworkModelGeneratedFacts:51 could
   fabricate an owner for an anonymous method in generated code,
   theoretical — generated tools don't emit anonymous classes) and the
   constant-body `main`-arm edge (exotic; the main scan's classic
   shape gate is unaffected by constant-body ranges only because main
   methods inside constant bodies attribute to "unknown" and decline
   like every other mechanism).
7. Item 5 is documentation only (P2.2d); no monitoring automation — the
   re-probe stays a human check on Quarkus major bumps, recorded in
   RESOLUTION-159.

## P2.8 Plan review round 1 (adversarial, READ-ONLY subagent) — disposition

Verdict PLAN-NEEDS-WORK; five findings, all dispositioned:

1. **BLOCKER — FV6's "no per-family edits" was false for the proxy
   family.** Verified by this owner against source AND reproduced
   first-hand (new probes P25/P26; FV11): `proxyTargets` attributes
   position-blind at `file.typeName()`, `proxyFactId` has no
   `method.start()`, and the crash has a PRE-EXISTING anonymous-class
   manifestation. Fix: P2.2e added (proxy-family abstention), K58
   expectation re-derived, K62b added, FV11 recorded, mv8 receipt
   added. The "no per-family edits" claim withdrawn.
2. **MINOR — comment-blind seam claim was wrong.** Comments are
   stripped offset-preserving before extraction
   (`structuralSource = stripComments(raw)`). Hazard paragraph
   corrected; comment-hazard cells not added; K54 semantics unaffected
   (verified by the P21 probe emission).
3. **MINOR — K66 was vacuously guarded.** The paren rule is defensive
   (jump-balanced scan cannot observably distinguish); K66 kept as an
   annotated-constant boundary pin WITHOUT the paren claim; no mutation
   receipt, documented (option (b)).
4a. **MINOR — javax @Vetoed pin missing.** K72 added (EMITS,
   ArC-faithful: 3.40.1 vetoes the jakarta spelling only).
4b. **MINOR — 1R × #172 interplay pin missing.** K73 added (base
   observer EMITS through evidence-set membership, bypassing the
   candidate predicate by design — guards a future over-fix).
5. **NIT — K71 must spell `static class`.** javac-probed by the
   reviewer: a bare member class of an enum is an inner class
   (`E$Inner(E)`), correctly declined by `hasStaticMemberEvidence`;
   K71's cell description now spells the explicit `static`.

Verified sound by the reviewer (recorded, no change): veto placement
complete for all three `isArcBeanClassShape` sites and both
`isArcBeanKindDeclaredType` sites; no over-decline path for a real root
found; K10r/K56/K57 derivations; the RED-gate handling; the
constant-list algorithm on the comment-stripped source for all
probed boundary shapes.

## P2.9 Plan review round 2 (adversarial, READ-ONLY subagent) — disposition

Verdict PLAN-NEEDS-WORK; five findings, all dispositioned:

1. **BLOCKER — the route family has the same position-blind
   duplicate-ID crash class, and the round-1 text claimed "closed."**
   ALL receipts reproduced FIRST-HAND by this owner before folding
   (wildcard-import masking found and corrected on the way: the first
   probe attempt used `import org.springframework.web.bind.annotation.*`
   — non-canonical under the family seam — and fabricated nothing;
   canonical single-type imports reproduce the reviewer's outputs
   exactly): PR1/PR1b Spring anonymous route pair CRASH
   (`spring-boot-route-demo-ctrl-m-get`, same id for distinct and
   absent paths), PR2 Quarkus enum constant-body route pair CRASH
   (`quarkus-route-demo-eres-m-get-e`), PR5 lone anonymous route
   FABRICATES `callee=demo.C#anonOnly`. Disposition: IN-SCOPE fix —
   P2.2e generalized to BOTH selection sites (proxyTargets +
   routesForFile), K74/K75/K76 added, mv9 added, FV11 rewritten, all
   residuals reworded (the "closed" claims were false for routes and
   are true only after this fold).
2. **MINOR — P2.2e containment boundary unpinned.** The METHOD regex
   leading token is `[;{}\n]`, so the first method inside an anonymous
   body starts exactly AT the range's opening brace; the gate is
   specified as `anonymousTypeContaining(...) != null` (inclusive,
   reused helper — no new arithmetic), with the boundary recorded in
   the cell javadoc.
3. **MINOR — K60's "enum-own emits exactly one" was the WRONG family.**
   The v1 kind gate declines the enum-own scheduled side (K2); the
   surviving fact is the PROXY family's. K60 reworded accordingly.
4. **MINOR — producer channel position-blindness recorded as a
   residual (P2.6 item 6):** latent fabricated-owner attribution, no
   crash, no fact without an injection consumer (`injectionFactId`
   carries sourceOffset — probed by the reviewer, PR6/PR7).
5. **NIT — generated-family and constant-body main edges recorded**
   (P2.6 item 6): `generatedFactId` has method.start() — no crash; the
   constant-body main edge attributes to "unknown" and declines like
   every other mechanism.

Also verified sound by round 2 (recorded): offset consistency of all
masked sources (stripComments/maskStringLiterals/maskAnnotationArguments
all offset-preserving); the round-1 corrections; the P2.2c algorithm
against the actual TypeInfo extraction (TYPE_DECLARATION regex, kind
"enum", matchingDelimiter close-index semantics, matchingOpening
well-defined); the veto design's block-selection (declaring-type block
vs file-primary block, no wrong-block hazard); K47's expectation as
written (UNRESOLVED is a certainty on a scanned method, not a separate
emission); no test-tree collisions beyond the sanctioned K10 rewrite.

## P2.10 Plan review round 3 (adversarial, READ-ONLY subagent) — disposition

Verdict PLAN-NEEDS-WORK; one BLOCKER, two MINORs, three NITs — all
dispositioned:

1. **BLOCKER — `JavacProxyTargetMigrationTest.anonymousOwnerDeclines`
   (A9) is positively pinned on the fabricated anonymous proxy
   target.** The cell asserts the anonymous `@Transactional run()`
   inside `new Object(){...}` IS a scanned proxy target (non-vacuity
   `orElseThrow`) and that the `demo.Own#run` proxy fact EXISTS in the
   flag-off golden. P2.2e removes exactly this fabrication, so the
   cell MUST be inverted — added as the second sanctioned edit (see
   P2.3), the regression set now names the file explicitly, and the
   mv8 partition extends to A9. The reviewer verified A9 is the only
   such pin in the tree (A10/A11/A13/A15/A16 are nested named/local
   classes; other anonymous fixtures are reflection/extraction
   harnesses).
2. **MINOR — K60's proxy count is callee-scoped:** the Quarkus proxy
   arm selects EVERY non-constructor method of the cdiBean file, so a
   bare "exactly one" is TWO facts once the fixture spells the
   overriden supermethod. K60 rewritten with per-callee assertions
   (one for the enum-own scheduled method, one for the abstract
   supermethod, zero for constant-body callees).
3. **MINOR — K61's fixture must spell `@ApplicationScoped`:** without
   a bean-defining annotation the `cdiBean` gate skips the file in
   `proxyTargets` and nothing crashes; the RED status was
   underivable. Fixed in the cell text.
4. **NIT — extraction duplication** in the P2.2c arm accepted and
   recorded (one redundant O(n) regex pass per first file
   extraction).
5. **NIT — the round-2 "classAnnotationBlock carries no @ tokens"
   claim imprecise;** corrected to the narrower safe fact (header
   package/import lines cannot contribute canonical @-occurrences;
   package-level annotations are package-info-only — FV2's arm).
6. **NIT — `matchingOpening` spec pinned** as a depth-aware reverse
   brace scan with the malformed-input direction.

Verified sound by round 3 (recorded): the route gate covers the ONLY
`methods(file)` iteration and every routeVariant path; the proxy gate
covers both frameworks and both arms before any fact materializes,
with exactly one production consumer; the enum seam on
`;`-sentinels/empty constants/no-`;` shapes records nothing and never
swallows post-`;` members; unsorted range appends are safe
(innermost-by-start selection, order/duplicate-independent); no
memoization recursion; the veto block backscan stops at
`{`/`;`/`}` for nested types and the shape chain short-circuits on
missing declarations before any veto predicate; `declarationStart`
only moves forward, so the inclusive gate boundary holds; K74/K75/K76
red-derivability and the mv4/mv8/mv9 partition consistency; the probe
class is self-contained for deletion.

## P2.11 Plan review round 4 (adversarial, READ-ONLY subagent) — disposition

Verdict PLAN-NEEDS-WORK; one BLOCKER, two MAJORs, three MINORs, three
NITs — all dispositioned; the reviewer's bottom line: implementation-
ready after this fold.

1. **BLOCKER — K73 as specced was not implementable and RED today, not
   a pin.** Verified: `memberTypeShadowsImport` abstains on an
   in-scope member namesake with no import-existence condition, so no
   extends spelling binds a subclass to a NESTED base
   (`Outer$Base`); every alternative spelling fails the name-equality
   (`demo.Outer.Base` ≠ `demo.Outer$Base`). Re-specced as a TOP-LEVEL
   abstract base + static-nested subclass (witness holds pre- and
   post-fix, N3 precedent); the nested-base non-resolution recorded
   honestly as a NAME-RESOLUTION residual, not a #159 one.
2. **MAJOR — stale duplicate "Sanctioned edits" paragraph** (round-2
   leftover, contradicted the A9 inversion and would steer an
   implementer past it) — deleted.
3. **MAJOR — mv4's partition misclassified K62b** (its anonymous range
   comes from the pre-existing `new X(){}` arm, so it stays GREEN
   under mv4 alongside K74) — corrected; the round-3 "partition
   consistency" verified-claim in P2.10 is restated over the
   corrected partitions.
4. **MINOR — GREEN focused-range stale** (K44–K71 → K44–K76).
5. **MINOR — A9 inversion mechanics re-specified to the file's actual
   helpers** (`target(...)` returns via `orElseThrow()`; the
   scanned-target assertion becomes the A10 count pattern;
   `goldenOff`/`goldenOn` replaced by explicit `proxies(...)` /
   `isEmpty()` assertions in both flag states; the "vacuously green"
   framing dropped — positive emptiness assertions are non-vacuous).
6. **MINOR — mv5's "possibly K73" removed** (K73 contains no enum).
7. **NIT — FV11 header count corrected** (four → six manifestations).
8. **NIT — section order**: the Confidence section (P2.7) now sits
   after the review dispositions; renumbered here — the Confidence
   text remains titled P2.7 and the dispositions P2.8–P2.11; order
   within the file is cosmetic and left as-is after this fold.
9. **NIT — K54 re-specced** so the pin exercises the surface it
   claims: the token lives inside an annotation argument on the
   CLASS's own type block (comments are stripped — their half moot;
   a method-block token sits outside the type block entirely).

Verified sound by round 4 (recorded): the vetoed-enum × static
`@Scheduled` triple needs no new cell (the static disjunct consults
only `typeDeclaration(...).isPresent()` before any shape predicate,
and K51 + K12 jointly pin the arm); the RED partition's 19 rows check
out against P2.1 or by first-hand derivation — K49/K57/K61 carry no
P2.1 probe row and were closed by ROUND 5's own empirical harness
(K49 record+veto EMITS today; K57 non-static-member subclass base
EMITS today; K61 no-`;` enum pair CRASHES today), K10r rests on the
existing K10 pin; every RED cell is reddened by ≥1
mutation; A10 (local class) survives P2.2e (locals are not anonymous
ranges); the procedural encoding (commit naming, gates, one PR, review
loop, not merging) matches AGENTS; K60/K61/matchingOpening/
classAnnotationBlock/extraction-duplication records all present as
claimed.

## P2.12 Plan review round 5 (adversarial, READ-ONLY subagent) — disposition

Verdict PLAN-NEEDS-WORK, design/matrix/partitions verified SOUND with
fresh empirical receipts; 1 MINOR + 3 NITs, all documentation
precision, all folded here — per the reviewer, the loop is COMPLETE
after this fold (no code, cell, or partition change needed).

1. **MINOR — P2.11 severity header summed wrong** (the fold's own
   text listed nine dispositions but said "four MINORs") — corrected
   to three MINORs.
2. **NIT — the "Sanctioned edits — TWO" list numbered a constraint as
   item 3** — un-numbered to a follow-on paragraph.
3. **NIT — "probe-for-probe" overstated three RED rows** — rephrased:
   K49/K57/K61 have no P2.1 probe row; they were closed by round 5's
   OWN first-hand harness (K49 record+`@Vetoed`+`@ConsumeEvent` EMITS
   today; K57 non-static-member subclass base EMITS today; K61's
   no-`;` enum pair CRASHES with `quarkus-proxy-demo-enumtwo-name`),
   K10r rests on the existing K10 pin.
4. **NIT — numbering gaps noted**: mv7 does not exist (the draft
   receipt was dropped while the round-1 fold was settling; later
   references to mv8/mv9 are stable, so the sequence intentionally
   jumps mv6→mv8); P2.1 likewise has no P23 row (skipped by drafting
   error — no receipt exists behind that number).

Round 5 also re-verified end-to-end (recorded): the P2.3↔P2.4↔mutation
partitions match exactly; every RED cell reddened by ≥1 mutation
(K74 by mv9 only, K75 by mv4+mv9, K62b by mv8 only — the round-4 mv4
correction is load-bearing); every probe row has a matching fixture in
the scratch class (intact for pre-RED deletion); current production
code matches every "today" claim; the re-specced K73 EMITS today
(the nested-extends resolution + witness machinery works as spelled);
K48/P20's nested type-annotation-block channel is demonstrably
reached today.

**Loop status: COMPLETE.** Five adversarial rounds, four blockers
closed, zero open findings. Implementation proceeded per P2.4.

## P2.14 Unresolved-comment triage round (CodeRabbit thread audit on #226)

TRIAGE (first-hand, GraphQL thread state at the round's start):
CR-1 and CR-2 threads are resolved (CodeRabbit's own analysis confirmed
CR-2 — "✅ Confirmed as addressed"). The UNRESOLVED thread is CR-3
(4871117731, concrete vetoed bases) — but its requested fix is
already implemented and replied (RED c6231033 → GREEN 68afc6a4:
base predicate admits concrete-vetoed bases with witness; K82, mv11;
standalone stays declined per K45; the scheduled path untouched).
Re-triaging BOTH full comment bodies sub-clause by sub-clause against
HEAD found NO remaining production defect — every clause is
satisfied — but THREE UNPINNED boundary behaviors that the comments
name explicitly and nothing guards:

1. CR-2 says "The same check also removes its consumer and
   instance-scheduler facts." The shadow guard (ArcVetoScanning)
   lives in the shared isArcBeanClassShape, so the OBSERVER and
   INSTANCE-SCHEDULER arms inherit it — but only the CONSUMER arm is
   pinned (K78/K79/K80). **K85** (PIN): the member-shadow lookalike
   veto on a nested `@ApplicationScoped` + `@Observes` observer ⇒
   EMITS (probe T1: it does, at HEAD). **K86** (PIN): the
   member-shadow lookalike veto on a nested `@ApplicationScoped` +
   instance `@Scheduled` worker ⇒ EMITS (probe T2).
2. CR-3's own fixture wording ("a Child that does not override it")
   implies the override interaction: a concrete vetoed base + a
   subclass DECLARING a colliding override. The #172 signature-key
   rule excludes the witness (K37a/K37b territory) and the direct arm
   emits the override. **K87** (PIN both directions): the
   `@ApplicationScoped` child's own `@Observes` override EMITS
   (direct arm — the child is a bean) and the VETOED BASE's
   `onBaseEvent` DECLINES (the witness is excluded, and the base's
   direct arm is veto-gated) — probe T3 confirms exactly this
   partition at HEAD.

All three are green at HEAD by probe (T1/T2/T3, first-hand); they are
PINS, not fixes — no production change. The plan's deliverables:
the three cells, this triage record in RESOLUTION-159, the thread
actions (inline replies with the receipts, and RESOLVING the CR-3
thread after the round), and no other change. Prior-round review
loops (P2.8–P2.13) remain the record for the fixes themselves.

## P2.14 review protocol

Plan-review subagent (READ-ONLY, Engram-grounded) → disposition →
implement (cells only) → post-implementation subagent (adversarial,
fact-grounded with Engram, verifying plan alignment AND probing the
result) → loop with NEW subagents until no actionable findings →
commit (REVIEW_159R2 unresolved-comments round) → push → inline
replies on the CodeRabbit threads + resolve the CR-3 thread.

## P2.14.1 Plan review round 1 (adversarial, READ-ONLY subagent) — disposition

Verdict PLAN-NEEDS-WORK; two MAJORs, three MINORs, two NITs — all
folded. The reviewer independently reproduced T1/T2/T3 and confirmed
every code claim of clause (1).

1. **MAJOR — the scratch probe was committed at fa12ba9d** (AGENTS
   document hygiene violation; the reviewer's `git log -1 -- file`
   receipt). Fold: the plan commit was AMENDED (unpushed) to drop the
   file, and the RED step below now carries the explicit
   probe-deletion line the earlier rounds had.
2. **MAJOR — mv10's recorded partition becomes false when K85/K86
   land.** The round extends the receipt rather than leaving it stale
   (the r1/r4-extended-over-K16 precedent). RECORDED BY RUN (the
   formal re-run landed with the cells): mv10 re-run ⇒ red EXACTLY
   {K78, K79, K80, K85, K86, K88} — the reviewer's own mutated-class
   run had shown K85/K86 redden under the shadow-guard drop, and the
   K88 evidence-channel mirror (folded from finding 5, added after
   the reviewer's run) reddens the same way: its observer half rides
   the guard-kept auto-add-scope evidence set. The partition doubles
   as the K85/K86/K88 non-vacuity proof; K87 correctly stays green
   (witness/collision territory, not shadow).
3. **MINOR — K87 spelled to the file's helpers:** callee-scoped
   assertion via `entrypoints(...)` (which filters
   `relationshipType == framework_entrypoint`): exactly 1 for
   `demo.CvbChild#onBaseEvent`, exactly 0 for `demo.Cvb#onBaseEvent`;
   the fixture's 2 `proxy_dispatch` side facts (base AND child
   observers — the annotation-driven proxy family, P2.6 item 5
   residual) are recorded in the cell javadoc, so no bare
   `frameworkFacts().size()` assertion (a bare count would see 3).
4. **MINOR — K87 non-vacuity recorded:** the base-decline half
   reddens under the `declaresCollidingMethod` guard drop (the
   #214 K37a/K37b receipt family — that mutation has cells there;
   no separate receipt here), and the override-emit half guards the
   plausible over-fix of veto poisoning the UN-vetoed child's own
   override.
5. **MINOR — the evidence-channel shadow shape (a fourth
   `isArcBeanClassShape`/`isArcVetoed` call site: the
   K47-auto-add-scope shape with the shadow lookalike instead of the
   real veto) — PINNED rather than ruled out:** **K88** (PIN) the
   member-shadow lookalike veto + `@ConsumeEvent` + `@Observes` on
   the same unscoped class ⇒ BOTH facts EMIT (the shadow guard keeps
   the class in the auto-add-scope evidence set exactly as the real
   veto keeps it out — K47's mirror under the shadow).
6. **NIT — K85/K86 pin only the ENCLOSING-member shadow spelling**
   (the self- and inherited-member variants live on the consumer arm,
   K79/K80; the guard is shared) — recorded in the cell javadocs.
7. **NIT — the PR thread states are GraphQL receipts** the reviewer
   could not independently check from the tree; recorded as such.

## P2.14.2 Implementation steps (cells only; no production change)

1. **RED-assertion step** (this round's cells are pins, so there is
   no failing-RED partition — the cells are verified GREEN at HEAD
   before commit, after **deleting the scratch probe class** — the
   fa12ba9d lesson): add K85, K86, K87, K88 to
   `FrameworkEntrypointFactsTest`.
2. **EVIDENCE**: mv10 re-run receipt over the extended set (red
   exactly {K78, K79, K80, K85, K86, K88} — recorded by run; see
   P2.14.1 item 2); gates
   (`make adapter-test`, `make java-lint`, `make adapter-coverage`);
   the receipts land in RESOLUTION-159 Part 2.

## P2.15 CodeRabbit verification-round triage (8 new threads on #226) — plan

TRIAGE (first-hand probes V1/V3/V5/V6/V7 against HEAD = ce0ad642,
all reproducing CodeRabbit's claims exactly; the probe class is
deleted with this documentation commit — the fa12ba9d lesson):

| # | Finding | Adjudication |
|---|---------|--------------|
| V1-3718 | `@Vetoed` nested inside another annotation's ARGUMENT (`@Marker(@jakarta.enterprise.inject.Vetoed)`) is matched by the qualified arm — the class is NOT vetoed (javac: the class carries only `Marker` as a direct annotation) yet the adapter declines. Probe V1: NO facts today ⇒ **VALID, root loss — FIX F1.** |
| V2-3729 | A qualified spelling whose first segment names an in-scope TYPE (`Q.jakarta.enterprise.inject.Vetoed` member chain) binds to the member (javac-probed); the qualified arm returns unconditionally. **RESIDUAL R1** (see below). |
| V3-3743 | A METHOD-LOCAL `class Vetoed` namesake (JLS 6.3: never in scope at a sibling nested declaration) trips `memberTypeShadowsImport`, suppressing a REAL imported veto — the consumer wrongly EMITS (probe V3: fact today). **VALID, FABRICATION direction — FIX F2** (the SHARED helper: the same local-false-shadow exists in the quartz receiver and extends-resolution arms). |
| V5-3756 | An inherited namesake via an OUTER lexical scope (Grand extends Super with a public `@interface Vetoed`; Grand ⊃ Outer ⊃ Consumer) — javac binds to `Super$Vetoed`; the guard checks only the IMMEDIATE enclosing type's superclass (probe V5: NO facts today). **VALID, root loss — FIX F3.** |
| V6-3767 | An UNSCOPED vetoed base with `@ConsumeEvent` + `@Observes` plus a scoped direct child: the base predicate requires `cdiBeanDeclared`, so the inherited observer is lost (probe V6: NO facts) — ArC registers it through the child; the base's own annotations are moot under the veto. **VALID, root loss — FIX F4** (vetoed arm drops the annotation conjunct; the abstract arm stays exactly #172's). |
| V7-3779 | A partial override (child overrides ONE of the base's two `@Observes` methods) loses the NON-overridden observer too — the type-granularity witness channel. **RESIDUAL R2** (see below). |
| V8-3789 | A scheduler-promoted child (unscoped, instance `@Scheduled` — the adapter even EMITS its schedule) is not admitted as an observer witness (probe V7: `C7#job` emits, `B7#onBaseEvent` declines). Pre-existing #172 witness boundary, now ArC-visibly wrong through the CR-3 corners. **VALID — FIX F5** (scheduler auto-add-scope witness; the raw-index STATIC branch is NOT bean evidence, per the finding's own constraint and FV5). |

### F1 — direct-annotation-only veto occurrences (3718)

`ArcVetoScanning.isArcVetoed` masks annotation ARGUMENTS in the
declaring-type block before `canonicalAnnotationOccurrences`
(`SourceMetadataScanner.maskAnnotationArguments`, the same masker
the typeDeclaration prefix check uses): a nested annotation value
(`@Marker(@jakarta.enterprise.inject.Vetoed)`) can no longer match
the qualified arm. The block's non-argument positions are untouched,
so K47/K81/K54 semantics are preserved. Cell **K89** (RED — the
V1 shape ⇒ the consumer EMITS; today it declines).

### F2 — local declarations never shadow (3743, the SHARED helper)

`QuartzRegistrarSiteScanning.memberTypeShadowsImport` filters
candidate namesake declarations through `!scanner.isLocalType(file,
type)`: a method-local class is in scope only within its method
(JLS 6.3), so it never shadows an import at a sibling declaration.
Fixes the veto arm AND the same latent false-shadow in the quartz
receiver and extends-resolution arms (the helper's existing callers
— the AGENTS weakness-disposition rule; their pins must stay green
since no pin relied on a local namesake shadowing). Cell **K90**
(RED — the V3 shape with the REAL imported veto ⇒ DECLINES; today it
emits).

### F3 — inherited namesakes through EVERY lexical enclosing scope (3756)

`InheritedSuperclassResolution.inheritedMemberTypeShadowsImport`
walks the FULL lexical enclosing chain (each `$`-segment prefix of
`typeName`): for each enclosing type, its single-level superclass
(`extendedSuperclass`) is consulted for a suitably accessible
namesake member — the AGENTS single-level site-filter precedent,
applied per LEXICAL level (not a multi-level superclass walk, which
stays the documented residual). Cell **K91** (RED — the V5 shape ⇒
the consumer EMITS; today it declines).

### F4 — the vetoed arm of the base predicate drops the annotation conjunct (3767)

`isAbstractObservesBeanBase`: `(class ∧ abstract ∧ cdiBeanDeclared)
∨ (class ∧ vetoed)` — under the veto the base's own bean evidence is
moot (ArC registers the inherited observer through the CHILD bean by
the index walk; the base is never a candidate regardless of its
annotations), so the vetoed arm keeps the kind filter and the veto
check but no longer requires a scope annotation. The ABSTRACT arm is
byte-identical to #172's (no behavior change there). The
`@ConsumeEvent`-side of the V6 base stays DECLINED (a consumer is
never inherited — registered only for bean classes, and the vetoed
base is not a bean; consistent with K47/CR-3's "standalone vetoed
classes decline"). Cell **K92** (RED — the V6 shape ⇒ `onObs` EMITS
through the child, `onEvent` DECLINES).

### F5 — scheduler auto-add-scope children as observer witnesses (3789)

A third local-evidence kind for the WITNESS only (never in the
observer evidence channel — non-circular, the K20 discipline):
`FrameworkEntrypointScanning` computes `schedulerAutoAddScopeTypes`
(the exact mirror of `consumeEventAutoAddScopeTypes`: a CANONICAL
INSTANCE `@Scheduled` method on an `isArcBeanClassShape` type — the
SchedulerProcessor auto-add-scope build step, FV5) and passes it to
`InheritedObserverScanning.inheritedObserverBases →
concreteSubclassBeanExists`, whose witness disjunct admits a
scheduler-promoted subclass. The raw-index STATIC branch is
deliberately NOT bean evidence (the finding's own constraint; an
unscoped class with only a STATIC `@Scheduled` is a declared-static
root, not a bean — ArC schedules the static method but the class
never becomes a candidate). Cells **K93** (RED — the V7 shape ⇒
both `C7#job` and `B7#onBaseEvent` EMIT) and **K93b** (PIN — the
static-only child is NOT a witness: `B#observer` declines while the
child's static schedule emits).

### Residual dispositions (documented, not fixed)

- **R1 (V2-3729):** a qualified annotation spelling whose FIRST
  SEGMENT names an in-scope type (a member chain spelling
  `Q.jakarta.enterprise.inject.Vetoed`) binds to the member
  (javac-probed by CodeRabbit), while the adapter's qualified arm is
  unconditional. NOT fixed: the text seam's established
  first-segment convention ("a dotted spelling with a lowercase
  first segment is package-stable" — `resolveReferenceType`, the
  contract repository arms, the main-arm String rule) assumes the
  same thing everywhere; special-casing the veto would diverge from
  the family convention for an ultra-exotic shape. Recorded as a
  family-wide residual with this round's javac receipt; if the
  convention is ever revisited it must be revisited for ALL arms.
- **R2 (V7-3779):** the type-granularity witness channel: a child
  overriding ONE of several base `@Observes` methods excludes the
  witness for ALL of them, so the non-overridden observers lose
  their inherited roots. This is the #214-recorded per-signature
  residual (RESOLUTION-172 round on #214, finding 5: "a PARTIAL
  override loses the non-overridden methods' registration at type
  granularity — a bounded residual of the type-level channel"),
  now visible through the CR-3 corners (pre-change the direct arm
  emitted the base's observers regardless). A per-signature channel
  redesign closes this for BOTH the abstract- and vetoed-base
  families and stays a follow-up; extended note in RESOLUTION-159.

### Cell matrix (K89–K95)

| Cell | Shape | Expect |
|------|-------|--------|
| K89 | RED: `@Marker(@jakarta.enterprise.inject.Vetoed)` on the consumer class (the veto only as a nested annotation VALUE) | consumer EMITS (the veto must match only DIRECT annotations) |
| K90 | RED: a method-LOCAL `class Vetoed` namesake in the enclosing class + the REAL imported veto on a nested consumer | consumer DECLINES (locals never shadow at sibling declarations — today it wrongly emits) |
| K91 | RED: the V5 outer-scope inherited namesake (Grand extends Super@Vetoed ⊃ Outer ⊃ Consumer) | consumer EMITS (today it declines) |
| K92 | RED: UNSCOPED vetoed base with `@ConsumeEvent` + `@Observes` + scoped direct child (overrides neither) | `onObs` EMITS through the child bean; `onEvent` DECLINES (consumers are never inherited) |
| K93 | RED: concrete vetoed `@ApplicationScoped` base with `@Observes` + an UNSCOPED child with an instance `@Scheduled` | BOTH `C7#job` (the schedule) and `B7#onBaseEvent` (the inherited observer) EMIT |
| K93b | PIN: the same base with an UNSCOPED child whose only `@Scheduled` is STATIC | the child's static schedule EMITS (FV5); the base observer DECLINES (a static-schedule child is not bean evidence) |
| K94 | RED (plan-review round 1 finding 3 — the F5 × abstract-arm interaction): ABSTRACT `@ApplicationScoped` base with `@Observes` + an UNSCOPED instance-`@Scheduled` child | base observer EMITS — F5's witness serves BOTH base arms (the shared `concreteSubclassBeanExists`); a wiring defect admitting the scheduler set into only the vetoed path would leave this red |
| K95 | PIN (finding 4 — the F4 asymmetry boundary): UNSCOPED ABSTRACT base with `@Observes` + scoped direct child | base observer STAYS DECLINED — the #172 un-annotated-base boundary. The asymmetry inside one predicate is inherited from #172's accident-restoration line and recorded here plainly: ArC's index walk registers an annotationless abstract base's observer equally, and restoring that corner belongs to the #84/#94 un-annotated-base family, NOT to the vetoed corner F4 opened |

Regression guards: K47/K78–K82/K85–K88 stay green under F1–F5;
K16/K18–K20/K24–K43 (#172 witness and resolution cells — F3/F5
touch the shadow guard and the witness they pin), the quartz/extends
arms' existing pins under the shared-helper change F2 (round-1
verified: every existing shadow pin uses member or inherited
namesakes, never local — the mv13 extras set is expected-EMPTY).
K54's premise is STRENGTHENED by F1 (its token is a string literal,
invariant under the argument mask).

Mutation receipts (EXACT partitions, per the P2.13 discipline): mv12
(F1's argument mask dropped from the isArcVetoed occurrence scan) ⇒
red exactly {K89}; mv13 (F2's local filter dropped) ⇒ red exactly
{K90} (round-1 verified: the test tree has no other local namesake of
Vetoed/JobBuilder/QuartzJobBean or any extends spelling); mv14 (F3's
chain walk reduced back to the single immediate enclosing) ⇒ red
exactly {K91}; mv15 (F4's annotation-drop reverted) ⇒ red exactly
{K92}; mv16 (F5's witness admission dropped) ⇒ red exactly {K93,
K94}; mv17 (the F5 mirror's instance-only filter dropped — the
round-1 finding-6 addition: the filter is NEW F5 code where FV5's
existing arm does not apply) ⇒ red exactly {K93b}. Gates after
GREEN: `make adapter-test`, `make java-lint`, `make adapter-coverage`.

### Implementation notes pinned by round 1 (findings 6–8)

- F3 EXTENDS the walk, not replaces it: the immediate enclosing
  prefix (the current `lastIndexOf('$')` segment) stays FIRST, so
  K80 holds by construction; an unresolvable prefix contributes NO
  shadow (`.orElse(false)` discipline) ⇒ the veto applies ⇒ the
  fail direction is root-loss, never fabrication — the safe
  direction per AGENTS.
- F5's mirror REUSES the mechanism map
  (`QUARKUS_SCHEDULED_ANNOTATIONS.get("Scheduled").canonicalNames()`)
  rather than re-spelling the literal — a second literal cannot
  drift (finding 8; the ConsumeEvent builder's own literal-spelling
  is an inherited pre-existing pattern, not extended).
- F1's mask preserves annotation name tokens (masks only paren
  interiors — TextLayer07:110–135), so a DIRECT
  `@jakarta.enterprise.inject.Vetoed` survives; jakarta `Vetoed` has
  no members, so an argumented lookalike `@Vetoed(...)` cannot be a
  real veto.

### Residual dispositions, amended by round 1 (findings 5 and 2)

- **R1 REWORDED (finding 5):** the qualified arm matches by EXACT
  canonical text (`VETOED_CANONICAL_NAMES.contains(annotationType(...))`),
  so a member-chain spelling `@Q.jakarta.enterprise.inject.Vetoed`
  already EMITS (round-1 probe: the contains check fails on the
  type-prefixed text). The residual is narrower than first written:
  it exists only when the full spelling TEXT EQUALS the canonical
  name while an in-scope member chain binds it otherwise (first
  segment `jakarta` naming a type — CodeRabbit's javac receipt).
  The "family convention" argument is a POLICY argument, not a
  shared-mechanism constraint: the veto arm never flows through
  `resolveReferenceType`'s lowercase-first-segment rule (TextLayer14:67,
  round-1 verified); the recorded policy is to keep the exact-text
  convention for this ultra-exotic shape and revisit it seam-wide if
  at all.
- **R3 (finding 2 — the F5 own-`@Observes` manifestation, NEW
  residual):** a scheduler-promoted class's OWN `@Observes` methods
  stay declined: the observer evidence channel admits only the
  ConsumeEvent promotions (the #94-modeled build step; K47/E18) and
  is deliberately NOT extended to the F5 mirror, keeping F5
  bounded to the witness. Pre-existing at the merge base (an
  unscoped class with instance `@Scheduled` + `@Observes` declined
  before this PR too); ArC-true emission would require admitting
  `schedulerAutoAddScopeTypes` into `observerBeanEvidence` — now one
  line away with the mirror built, recorded as the follow-up.
- **R2** unchanged (the #214 per-signature witness-channel residual,
  round-1 verified against RESOLUTION-172:255–258 and the
  merge-base grep: no veto check existed anywhere in
  FrameworkEntrypointScanning at 4a205e3b).

## P2.15.1 Plan review round 1 (adversarial, READ-ONLY subagent) — disposition

Verdict PLAN-NEEDS-WORK — all five probe reproductions and the five
fix designs confirmed sound; findings folded:

1. **BLOCKER — the scratch probe was committed AGAIN with the plan
   commit** (the fa12ba9d violation class, second occurrence — the
   `git rm`/`git add -A` ordering trap). Fold: file deleted, the
   UNPUSHED plan commit amended (now plan-only; `git ls-files` shows
   zero scratch classes).
2. **MAJOR — F5's own-@Observes manifestation dispositioned as
   residual R3** (pre-existing at the merge base; the evidence
   channel stays ConsumeEvent-only to keep F5 bounded; the follow-up
   is one line away once the mirror exists).
3. **MAJOR — the F5 × abstract-arm interaction cell added (K94, RED)**
   — the shared witness serves both base arms; a one-sided wiring
   defect now reddens.
4. **MINOR — the F4 asymmetry dispositioned + pinned (K95):** the
   un-annotated-abstract corner stays declined (the #172 boundary)
   while the vetoed corner opens; ArC treats both alike via the
   index walk — restored plainly in the cell javadoc and R2/#84/#94
   family record.
5. **MINOR — R1 reworded** per the round-1 probes (exact-text match;
   type-prefixed spellings already emit; the convention claim
   restated as policy).
6. **MINOR — mutation partitions made EXACT (mv12–mv17)** with the
   mv13 extras set verified expected-empty, and K93b given its own
   cheap receipt mv17 (the instance-only filter is new F5 code).
7. **NIT — F3 extend-not-replace semantics + fail direction pinned**
   in the implementation notes.
8. **NIT — F5's mirror reuses QUARKUS_SCHEDULED_ANNOTATIONS' map**
   (no literal re-spelling).

## P2.13 CodeRabbit PR review round 1 (on #226) — disposition

3 actionable findings + 1 nitpick, all adjudicated with first-hand
probes before folding (RED c6231033 → GREEN + docs, this round):

1. **CR-1 (plan table): the K62b pointer row swallowed K63's row.**
   Valid — the row glued two cells into a malformed single line
   during the round-5 folds. Fixed: the pointer row removed (K62b's
   real row lives in the RED table), K63 on its own row.
2. **CR-2 (veto spelling-shadow): VALID and REPRODUCED.** A member
   type namesake shadowing the canonical single-type import made the
   simple `@Vetoed` spelling resolve to the LOOKALIKE (javac-probed
   for the enclosing-member AND self-member shapes: "incompatible
   types: Vetoed cannot be converted to Annotation"; the annotation's
   binary type is the member), while the adapter's canonical-import
   arm applied the jakarta veto and wrongly DECLINED (probe-verified
   against the then-current tree). Fix: `isArcVetoed` (moved to the
   new `ArcVetoScanning` class after the addition tripped PMD's
   GodClass on `FrameworkEntrypointScanning` — WMC 49 — the
   `InheritedObserverScanning` split precedent) distinguishes the
   QUALIFIED spelling (self-identifying, always applies, K81) from
   the SIMPLE spelling, which applies only when NOT shadowed — the
   same single-level arms the extends-resolution uses
   (`memberTypeShadowsImport`, `inheritedMemberTypeShadowsImport`,
   widened behavior-identically). Cells K78/K79/K80 (enclosing,
   self, inherited shapes — all RED pre-fix, EMIT post-fix), K81
   (shadow-proof qualified pin). Residual: deeper inheritance chains
   (the documented house residual of both guards).
3. **CR-3 (concrete vetoed bases lose inherited observers): VALID.**
   The direct arm's veto (K45-direction) also removed the CONCRETE
   vetoed base's observer from the #172 inherited channel, but ArC
   registers the inherited observer through the subclass bean for
   concrete bases too — the superclass walk reads the Jandex index
   (FV3 receipt), and the base's veto only removes the base from
   candidacy. Fix: the base predicate admits CONCRETE VETOED
   bean-annotated bases (`isAbstractObservesBeanBase` = class ∧
   cdiBeanDeclared ∧ (abstract ∨ vetoed)); the witness, attribution,
   non-circularity, and @Scheduled channel are unchanged (#172
   structure). Cell K82 (RED pre-fix, EMITS post-fix); the standalone
   shape stays declined (K45 existing pin).
4. **CR-4 (K61 does not exercise the no-sentinel boundary): VALID.**
   K61's fixture's `;` before the abstract member is load-bearing —
   the cell exercises the SEPARATOR path, not termination at the
   enum's closing brace. K61's javadoc and plan row corrected; the
   TRUE no-sentinel shape (nothing after the last constant body) is
   pinned by K84, probe-verified green on the current tree.

Mutation receipts (focused runs): **mv10** (both shadow guards
dropped, veto kept) ⇒ red EXACTLY {K78, K79, K80}; **mv11** (the CR-3
vetoed-concrete arm dropped from the base predicate) ⇒ red EXACTLY
{K82}. A first mv10 attempt mis-targeted the mutation (returned
`false` for the whole simple arm, killing the veto — reddened
K44–K50) and was discarded; the corrected run is the receipt.

Gates after the fold: `make adapter-test` PASS zero failures
(FactsTest 304/304, JavacProxyTargetMigrationTest 22/22,
E2eScenarioSuiteTest 86/86),
`make java-lint` PASS (GodClass cleared by the ArcVetoScanning
split), `make adapter-coverage` PASS.

**RED-run amendments (recorded by the plan owner during RED_159R2,
supersedes the affected rows above):**
1. K64 moved PIN → RED: the Spring bean arm EMITS the constant-body
   method today (`demo.Named#onEvent`, `spring-message-listener`) —
   the P14 probe row was an artifact (superseded). The cell is the
   item-3 mis-attribution on the Spring side; the seam abstains it
   post-fix. Added to the mv4 red partition.
2. K74 re-spelled at identical rendered paths: the a/b distinct-path
   spelling renders DISTINCT route ids — 2 facts, NO crash (verified
   in the RED run); the duplicate-ID collision needs identical
   rendered paths (the PR1b shape). RED partition unchanged (K74
   ERROR).

## P2.7 Confidence (post-round-4)

0.89 — every decline restored or kept is backed by a first-hand artifact
receipt (FV1–FV5, FV11 javap/raw-source/probe; FV6 JLS + the in-file
anonymous-seam precedent), all SIX crash manifestations (P10b, P25,
PR1, PR1b, PR2 constant-body/anonymous, proxy/route families)
reproduce first-hand and the two-site position gate is grounded in
verified source structure, and the full before/after behavior map
(P2.1, 30+ probe cells) was run first-hand. Four adversarial rounds
closed four blockers (proxy-family reach, route-family reach, the A9
positive pin, and the unimplementable K73 fixture — plus the stale
sanctioned-edits paragraph and the mv4 misclassification) and the
matrix is now spelled to the actual test helpers. Round 4 assessed
the plan implementation-ready after this fold. Residual risk: fixture
mechanics for the enum-boundary cells (K66/K67), the position-gate
blast radius in the existing proxy/route tests (guarded at GREEN,
regression set names JavacProxyTargetMigrationTest), and the RED-run
semantics of the six crash cells (the focused partition is
predictable; the full-suite gate cannot be green at RED — P2.4 step 1
records it).
