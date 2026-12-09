# PLAN-172 — Restore inherited @Observes roots (abstract bean-annotated base + concrete subclass bean)

Status: IMPLEMENTED (RED 4939805e → GREEN a1b64d77 → EVIDENCE; 4 adversarial
review rounds, 22 findings dispositioned; mutation receipts m1–m6 and gates
in RESOLUTION-172)
Issue: #172 (decline-side residual from #159 item 1, filed from PR #169 / CodeRabbit round 1)
Branch: `issue-172-inherited-observes` from `origin/main` @ dcb79f4e

## 1. Goal and non-goals

**Goal.** The Quarkus `@Observes` scan restores the root for an `@Observes`
method declared on an abstract base that itself carries a bean-defining
annotation, when a concrete subclass bean exists in the selected files. ArC
3.40.1 registers the inherited observer for the subclass bean
(`BeanDeployment.findBeans` walks the superclass chain — javap offsets
1183–1221 — and adds the `@Observes` method to the observer map at
1033–1048 BEFORE the declaring-class abstract check at 1049–1057, which only
gates the `@Dependent` promotion; first-hand receipt in RESOLUTION-159).

**Non-goals / scope boundaries.**
- The un-annotated base + annotated subclass shape stays declined — it was
  never covered pre-#159 and belongs to the #84/#94 inheritance-following
  umbrella. Pinning that boundary is in scope; restoring it is not.
- Multi-level inheritance chains, superinterfaces, superclasses outside the
  selected file set: documented residuals (§6), not fixed.
- The shared `gateAllows`/`isBeanDeclared` predicates are NOT changed: the
  `@Scheduled` scan must keep declining the same shape (a non-static
  `@Scheduled` on an abstract class is a guaranteed Quarkus build failure —
  `SchedulerProcessor.collectScheduledMethods` throws — so there is no real
  root to lose).
- #159 item 1's remaining shape (non-static member class + bean-defining
  annotation emitting through the bean arm, pinned by K10): does NOT fall
  out of this change (it needs static-member-evidence filtering in
  `isArcBeanKindDeclaredType`, which would also change the direct
  `@Observes` arm). Left with #159; stated in RESOLUTION-172. The
  abstract-class/enum shapes named in the #159 item-1 text are already
  declined (K1–K4, landed in #159).

## 2. Attribution decision (the issue asks for an explicit call)

**Base-declared attribution**: the fact's callee is
`demo.AbstractBase#onBaseEvent` (declaring type = the base), exactly what
the pre-#159 accidental emission produced and what the shared
`entrypointFact` builder renders from `FrameworkEntrypointMethod`.

Rationale:
1. The method declaration exists only on the base. A subclass-attributed
   callee (`demo.ConcreteChild#onBaseEvent`) names a member with no
   declaration site — a fabricated fact attribute that downstream edge
   attachment cannot resolve.
2. ArC-faithful: the registration is (bean = ConcreteChild, method =
   AbstractBase#onBaseEvent). The fact names the invoked method; the
   registering bean is gate provenance. The bounded fact shape carries no
   bean attribute for ANY mechanism (the auto-add-scope promotion is
   likewise not per-fact evidenced), so no new attribute is added — the
   decision and its provenance are recorded here and in RESOLUTION-172.
3. Certainty stays POSSIBLE (metadata-gated ladder; no entrypoint family
   reaches DEFINITE — PLAN-84 §2.2). No registration is fabricated: the
   subclass-bean existence is a syntactic, selected-files fact, and the ArC
   registration behavior is javap-verified.

K16 (unit) and the e2e sidecar pin the direction: callee ends with
`AbstractBase#onBaseEvent`, and a `demo.ConcreteChild#onBaseEvent` fact is
asserted absent.

## 3. Mechanism-aware design (recorded sketch, RESOLUTION-159)

New package-private class `InheritedObserverScanning` (the
QuartzJobRegistrationScanning precedent for keeping
FrameworkEntrypointScanning under PMD's GodClass threshold):

```
static Set<String> inheritedObserverBases(scanner, autoAddScopeTypes)
```

returns the declaring-type names of bases that qualify (§4). In
`FrameworkEntrypointScanning.messageListenerMethods` the Quarkus `@Observes`
call passes `autoAddScopeTypes ∪ inheritedObserverBases` through the existing
parameter channel, which is renamed `quarkusAutoAddScopeTypes` →
`quarkusBeanEvidenceTypes` (entrypointMethods / gateAllows / isBeanDeclared)
because the channel's meaning widens from one build-step promotion to
scan-local bean evidence. The rename is behavior-identical for every other
caller: `scheduledTaskMethods`, the `@ConsumeEvent` scan, and the Spring
branch all pass `Set.of()`.

The `@Scheduled` scan therefore cannot see `inheritedObserverBases` — the
mechanism-awareness constraint is structural (the set never reaches
`Gate.BEAN_OR_DECLARED_STATIC` with a non-empty channel), not a conditional.

Helper access (plan-review round 2, finding 3): `cdiBeanDeclared` and
`isArcBeanKindDeclaredType` are private in FrameworkEntrypointScanning —
they are WIDENED to package-private static for the new class to call
(behavior-identical visibility change, documented in the GREEN commit
message). Duplication is rejected: CPD runs at `minimumTokens=100`
(pom.xml) and RESOLUTION-159 receipt r2 already recorded a mis-targeted
mutation caused by duplicated filter text. PMD shape: the
CognitiveComplexity reportLevel is 20 (config/pmd-production.xml) — the
qualification predicate and the extends-clause extraction are separate
methods (the Quartz precedent, QuartzJobRegistrationScanning.java:116–159);
GodClass uses default properties and the comparable 236/259-line Quartz
classes pass.

## 4. Qualification matrix (derived, not enumerated)

A base B is promoted iff ALL hold:
1. B has a type declaration in the selected files, kind `class` (a record
   cannot be extended; interfaces/enums cannot be superclasses), with the
   `abstract` modifier.
2. `cdiBeanDeclared(B)` — B carries a CDI bean-defining annotation and is
   not local (the #172 scope boundary: the un-annotated-base shape stays
   with #84/#94).
3. B declares at least one method whose parameters carry a canonical
   `@Observes` (jakarta or javax — same canonical set as
   `CDI_OBSERVES_ANNOTATIONS`).
4. A selected type S exists with ALL of:
   a. S's extends-clause FIRST name (depth-aware `extends` index —
      type-parameter bounds precede the clause; Quartz precedent,
      implementation-review round 1 finding 2) resolves to B's typeName.
      Resolution goes through the TWO-ARG `resolveReferenceType(name,
      file)` — no site offset, the site-filter precedent — for BOTH
      simple and qualified spellings, in its documented order:
      single-type import (a dotted first segment consults `importedTypes`
      first, JLS 6.5.5), then the lowercase-first-segment qualified arm,
      then same-package, then on-demand import; ambiguous (more than one
      candidate at any step) ⇒ decline. Simple spellings are additionally
      guarded by `memberTypeShadowsImport` (a simple spelling binds to an
      enclosing member type before the import — the
      QuartzRegistrarSiteScanning precedent).
   b. S is bean-declared evaluated against the **un-widened**
      `autoAddScopeTypes` ONLY — never the `inheritedObserverBases` set
      being built (plan-review finding 1: otherwise a chain
      Leaf → Middle(abstract, @Observes) → Top(abstract, @Observes)
      would promote Top through Middle's channel membership, silently
      re-scoping beyond the sanctioned single level):
      `autoAddScopeTypes.contains(S) || (isArcBeanKindDeclaredType(S) &&
      cdiBeanDeclared(S))`. `@Vetoed` on S is not recognized by
      `cdiBean` — residual 8 below.

Nothing else changes: the fact, its evidence, and the emission path are the
shared ones. The union `autoAddScopeTypes ∪ inheritedObserverBases` is
formed ONLY at the `entrypointMethods` call site in
`messageListenerMethods` (§3); the set-computation helper itself never sees
the union.

## 5. Test plan (TDD)

### Unit (FrameworkEntrypointFactsTest; RED_172)
- **K16 (rewritten, sanctioned edit)**: the K16 shape now EMITS — callee
  `demo.AbstractBase#onBaseEvent`, certainty POSSIBLE, rule
  `cdi-observer-method`, caller `CDI event dispatcher`, evidence kind
  `observer_parameter_annotation`; and no subclass-attributed fact. The
  sanction covers the WHOLE cell: the assertions, the method rename
  (`k16InheritedObserverOnAbstractScopedBaseDeclined` → a name asserting
  the emission), and the javadoc rewrite (the decline narrative is
  inverted; the ArC receipt and attribution decision are cited).
- **K17 (CRITICAL — mechanism-awareness)**: same base also carries an
  instance `@Scheduled` method; the `QUARKUS_SCHEDULER` scan emits NO
  scheduled_task fact for it (SchedulerProcessor throws; the restoration
  must not leak across mechanisms).
- **K18**: concrete subclass without a bean-defining annotation and without
  `@ConsumeEvent` ⇒ declined (no bean registers the observer).
- **K19**: abstract bean-annotated subclass (single level) ⇒ declined.
- **K20**: multi-level chain (leaf concrete annotated extends middle
  abstract annotated extends top abstract annotated) where BOTH the middle
  and the top carry `@Observes` methods ⇒ the MIDDLE's method EMITS
  (base-attributed — the leaf is its single-level concrete subclass bean,
  exactly the sanctioned shape; ArC-faithful) and the TOP's method is
  DECLINED (its only subclass is the abstract middle, no bean at single
  level — residual 1). The dual-method fixture pins the non-circular
  evaluation of condition 4b at the same time: the middle must not become
  bean evidence for the top through the channel being built.
- **K21**: cross-package single-type import, extends clause carrying a
  generic argument (`extends AbstractBase<String>`) ⇒ emits (mechanism:
  `typeNames` strips generics — now pinned at this seam).
- **K22**: cross-package on-demand import ⇒ emits.
- **K23**: package-qualified extends clause, no import ⇒ emits.
- **K24**: single-type import beats a same-package namesake base
  (JLS 6.4.1: single-type import > same-package other-CU) ⇒ emits for the
  imported base; the same-package namesake is NOT promoted.
- **K25**: nested subclass whose enclosing type declares a member type with
  the base's simple name (shadows the import) ⇒ declined. Fixture
  constraint (plan-review finding 6): the shadowing member type is a
  plain NON-qualifying class — NOT itself an annotated abstract base — so
  the pin guards the binding rule, not a real-root loss.
- **K26**: subclass qualifies via `@ConsumeEvent` auto-add-scope — the
  SUBCLASS is unscoped (no bean-defining annotation; the auto-add-scope
  promotion is its bean evidence) while the BASE carries
  `@ApplicationScoped`; the base's `@Observes` uses the javax spelling ⇒
  emits.
- **K27**: un-annotated base + annotated concrete subclass ⇒ declined
  (#84/#94 boundary pin).
- **K28**: extends clause referencing a type outside the selected files ⇒
  declined.
- **K29**: nested base — subclass in a different file extends
  `Outer.Base` (nested-type-qualified spelling) where `Outer.Base` is the
  annotated abstract base ⇒ declined (residual 3 pin; the two-arg
  resolver has no member-type arm).
- **K30**: base and concrete annotated subclass in the SAME compilation
  unit — TWO cells, because `SourceFile.simpleTypeName` is the FIRST
  top-level type in the file and the samePackage arm of
  `resolveReferenceType` iterates the file itself:
  - K30a, base declared FIRST (`AbstractBase.java` holds
    `public abstract class AbstractBase` + `class ConcreteChild extends
    AbstractBase`): the simple spelling resolves through the samePackage
    arm to the base's typeName ⇒ EMITS — the JLS-correct outcome
    (same-CU binding is the strongest form) and ArC-faithful.
  - K30b, subclass declared FIRST: EMITS (closed by the CodeRabbit round
    on #214 — the same-CU arm resolves top-level types at ANY declaration
    position; the original plan expected a decline, which was a false
    negative).
- **K31**: same-package base wins over an on-demand-imported namesake in
  another package (JLS: on-demand is the weakest form) ⇒ emits for the
  same-package base only.
- **K32**: base simple name importable on demand from TWO packages, both
  selected ⇒ ambiguous ⇒ declined.
- **K33**: STATIC `@Observes` method on the base + qualifying subclass ⇒
  emits — the pairwise static × inherited cell. Contract: consistency with
  the direct arm (Gate.BEAN ignores staticness today, so the direct arm
  emits static `@Observes`; the inherited arm inherits that behavior
  through the same gate). ArC's treatment of static observer methods on
  the superclass walk is unverified first-hand — the pin documents the
  adapter's consistency contract, not an ArC claim.
- **K34**: type-annotated superclass spelling (`extends @Ann Base`, legal
  per JLS 9.7.4) ⇒ declined — `typeNames` strips generics but not type
  annotations, so the spelling resolves to nothing. False decline (safe
  direction), identical to the Quartz arm-B behavior on the same shape.

### e2e (quarkus-event-bus group)
Rename `inherited-observer-decline` → `inherited-observer-base` (sanctioned:
the scenario's purpose inverts); sidecar switches from expectedAbsent to
expectedFacts pinning the base-attributed POSSIBLE fact (with mechanism/
kind/annotationMetadata attributes) plus expectedAbsent for the
subclass-attributed callee. `scenarioId` and `caseId` inside the sidecar
are updated in lockstep with the directory name (the sidecar defaults its
id from the directory). The rename is noted in RESOLUTION-172; historical
docs referencing the old name (PLAN-167.md) stay frozen.

### Interaction/pairwise coverage (AGENTS)
import × declaration (K24, K25, K31), mechanism × inheritance (K17, K26),
scope × inheritance (K19, K20), boundary × resolution (K23, K28, K29,
K30, K32), generics × resolution (K21).

### Boundary probes (AGENTS: never verify index arithmetic by inspection)
Ephemeral scratch probes (not committed) before GREEN_172: extends-clause
substring extraction against (a) a comment containing `extends` inside
the header region, (b) `extends` in a type-parameter bound preceding the
clause, (c) a permits clause after the superclass, (d) an empty/simple
class header. `typeHeader` is structural source — the probes confirm.

### Commit protocol
- RED_172: the tests above (emission cells fail; decline guards pass).
- GREEN_172: `InheritedObserverScanning` + the union + parameter rename;
  minimal.
- Gates after each: `make adapter-test` (zero failures), `make java-lint`
  (zero findings).
- REFACTOR_172 only if needed (behavior-identical).
- EVIDENCE_172: mutation receipts on the new pins — (m1) pass the union into
  the scheduled scan too ⇒ red K17; (m2) drop the `cdiBeanDeclared(B)`
  requirement ⇒ red K27; (m3) drop the `memberTypeShadowsImport` guard ⇒
  red K25; (m4) drop condition 4 (the subclass linkage) entirely ⇒ red
  K18, K19, K20's TOP assertion, K28, K29, K30a and K30b, K32 (every
  abstract annotated `@Observes` base promotes regardless of any subclass
  or name resolution; K27 stays
  red-free — its un-annotated base is held by condition 2, which is m2's
  kill); (m5) resolve the extends clause without import precedence
  (same-package first) ⇒ red K24; (m6) evaluate condition 4b against the
  widened union (circular channel: the middle becomes bean evidence for
  the top) ⇒ red K20's TOP assertion. Plus gate receipts:
  `make adapter-test`, `make java-lint`, AND `make adapter-coverage`
  (merge-blocking required check; `InheritedObserverScanning` enters the
  measured denominator — floor 85.0, RESOLUTION-159 measured 86.76%).

## 6. Residuals (documented in RESOLUTION-172, not fixed)

1. Multi-level chains (K20): ArC registers BOTH the middle and top bases'
   observers for the leaf bean; #172 restores only the MIDDLE (its
   subclass linkage is single-level and sanctioned) — the TOP (2+ levels
   up, only an abstract subclass at single level) abstains. Follow-up
   candidate under #84/#94.
2. Superclass outside the selected file set (K28) and unresolvable/ambiguous
   extends references (K32): decline (incomplete-scan abstention,
   consistent with the existing seams — no diagnostic, matching the
   site-filter precedent).
3. Nested bases (K29): BOTH reachable spellings decline — the
   nested-type-qualified `extends Outer.Base` (no member-type arm in the
   two-arg `resolveReferenceType`) and a legal simple single-type import
   `import demo.Outer.Base; extends Base` (`importedTypes` returns the
   dotted `demo.Outer.Base`, which never equals the `$`-joined typeName,
   and the samePackage arm compares file-level `simpleTypeName` only).
   K29 pins the qualified spelling; the import manifestation is the same
   under-match-only dialect mismatch (no false-positive direction).
   Same-compilation-unit bases: CLOSED by the CodeRabbit round on #214 —
   the same-CU arm resolves top-level types at ANY declaration position
   (K30a and K30b both EMIT, JLS-correct); only the nested/import
   manifestations above remain. AGENTS names the nested shape explicitly
   for the site-filter seam; all remaining are false declines (safe
   direction), follow-up candidates under #84/#94.
4. Un-annotated base + annotated subclass (K27), and the plain subclass
   of an annotated base (K18 — ArC non-strict discovery can promote the
   subclass via the inherited observer itself; the bounded model has no
   local bean evidence): #84/#94 family, bounded false declines.
5. Superinterfaces / interface default `@Observes` methods: declined by the
   kind gate — ArC-faithful (interfaces are never bean candidates; the
   findBeans walk uses `superName()` only), unchanged by #172.
6. A subclass in non-static member-class shape (K10 family): inherits the
   existing bean-arm over-approximation; left with #159.
7. `@ConsumeEvent` on an abstract base: unchanged (its arm is
   Gate.DECLARED_STATIC → `isArcBeanClassShape`, which already declines
   abstract; `consumeEventAutoAddScopeTypes` is shape-gated the same way).
8. `@Vetoed` on the subclass (plan-review finding 2): `cdiBean` recognizes
   only scopes/Stereotype/Named, so a `@ApplicationScoped @Vetoed`
   subclass satisfies condition 4b and we emit a root ArC does not
   register (false POSSIBLE). Sibling manifestation of #159 item 2 (the
   `@Vetoed` unscoped `@ConsumeEvent` residual, e2e-pinned by
   `consume-event-vetoed-residual`); tracked there, not fixed here —
   bounded to the same `cdiBean` widening decision. NON-manifestation
   (plan-review round 2, finding 8): `@Vetoed` on the BASE is not a
   false-POSSIBLE — ArC registers the inherited observer for the subclass
   bean regardless of the base's veto — so condition 2 must NOT be
   "fixed" for it.

## 7. Coordination

PR #198 (issue #191) adds cells to FrameworkEntrypointFactsTest — expect a
test-file conflict at rebase; code files do not overlap. K-numbering for new
cells starts at K17 to leave room for #198's additions; if #198 lands first,
rebase renumbers. The branch is already rebased onto current origin/main
(512a3c91, 7 commits past dcb79f4e): verified safe — the diff over
FrameworkEntrypointScanning, the text layers, both Quartz classes,
BoundedFrameworkModelEntrypointFacts, and FrameworkEntrypointFactsTest is
empty (#200/#208 javac-authority slices touch other classes; #195 added
`expectedDiagnostics` to E2eScenarioSidecar, harmless to the rename).

## 8. Confidence

**0.86 post-plan-review.** Plan-review round 1 verified the parameter
channel's four consumers, the rename blast radius, base-declared
attribution fall-through, `typeNames` generic stripping, and K24/K25
fixture legality — those unknowns are closed. Deductions: e2e sidecar
attribute expectations verified against observes-bean but not run yet
(−0.05); PMD GodClass on the new file unmeasured (−0.04); PR #198 rebase
conflict is certain but mechanical (−0.03); boundary probes still to run
(−0.02). The ArC registration behavior itself is javap-verified first-hand
(receipt in RESOLUTION-159) — no deduction.
