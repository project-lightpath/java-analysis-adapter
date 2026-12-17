# PLAN-269 — CodeRabbit round-1 remediation: capture-harness observation integrity

PR: project-lightpath/java-analysis-adapter#269 (issue #258 part A)
Branch: `issue-258-capture-harness` (this plan lands on the same branch).
Input: CodeRabbit full review of 2026-12-15T04:08:44Z (run
`d55e862e-6008-48dc-8986-c5cb9e7c3e81`, head `3bf31d70`): 6 Major + 1 Minor
inline findings on `tools/capture/SpringBindingMetadataCapture.java` and 2
nitpicks on `SpringBindingMetadataCaptureTest.java`.

Revision: **v6** — incorporates adversarial plan-review rounds 1-5 (13 +
9 + 6 + 5 + 3 findings, all actionable resolved; see "Review record").

## Triage

Every finding was checked against the code and the prior review record
(PLAN-258's 11 adversarial plan rounds, RESOLUTION-258, closed PR #265).
None of the nine is pre-dispositioned there: the record settled the plan
design, the grading guard, and the H/G matrices; the runtime-semantics gaps
below were never probed (the H lane's mini container under-models the
shapes that expose them — see per-finding notes). All nine are accepted as
real; the six harness findings share one root cause — **the harness emits
rows whose identity, activeness, or attribution the observed surface does
not actually prove** — which is this repo's primary bug class (a fabricated
runtime fact downstream yields a false DEFINITE).

## Root-cause analysis and fixes

All production changes are confined to
`tools/capture/SpringBindingMetadataCapture.java` (reflection-only
harness; outside the Maven source roots, so PMD and the JaCoCo denominator
are untouched). Test changes touch
`src/test/java/.../SpringBindingMetadataCaptureTest.java` and the
`src/test/resources/capture/stubs/` mini container — the plan explicitly
sanctions these edits (AGENTS zero-edit rule).

### Shared vocabulary (used by several fixes)

- **Generated name.** A binary name is GENERATED when it contains
  `$$EnhancerBySpringCGLIB$$` or `$$SpringCGLIB$$` (Spring 5.3/6 CGLIB
  markers) or matches a JDK proxy (contains `.$Proxy`, covering
  `com.sun.proxy.$ProxyNN` and the JDK-17+ form `jdk.proxyN.$ProxyNN`,
  N ≥ 1). A user class legally named `A$$B` does NOT match the CGLIB
  markers (they require the full `$$EnhancerBySpringCGLIB$$` token) and a
  nested `Outer$Inner` never matches (single `$`s). Cells H33a/H33b pin
  both boundary probes. A generated effective identity excludes the bean
  from `activeAppBeans` as well (no row, no loop-2 ownership — uniform
  rule, round-2 finding 6). Note: `normalize()` mangles a source-named
  `A$$B` into the unjoinable `demo.A..B` — a pre-existing F4 gap; H33a
  pins the abstention boundary only, not an end-to-end join (round-2
  finding 8).
- **Factory-shaped bean.** A bean whose definition's `getBeanClassName()`
  resolves to a class assignable to
  `org.springframework.beans.factory.FactoryBean` (reflectively loaded; if
  the interface is not loadable the check is inert, preserving the
  reflection-only contract).
- **Factory instance.** `getSingleton(name)` (declared on
  `ConfigurableSingletonBeanRegistry`, inherited by
  `ConfigurableListableBeanFactory`; does NOT instantiate — returns null
  when absent). For a factory-shaped bean this is the FACTORY instance;
  `containsSingleton(name)` answers the same existence question and stays
  the non-factory path's probe.

### CR1 (Major, line 144-145) — source identity recovered AFTER the package gate

> **Historical note (CodeRabbit round-21)**: the fix text below describes
> the ROUND-1 runtime-product identity for factory rows. The CURRENT
> behavior (rounds 9-12) is: a producer row is gated on and carries its
> DECLARED factory-method return type (see the CR2 historical note); the
> runtime product class remains the member-discovery target and the
> generated-class exclusion. The non-factory recovery below is unchanged.

`getType(name)` for a JDK-proxied app service returns the proxy class
(`com.sun.proxy.$ProxyNN`), which is outside `--app-packages`, so the gate
at line 144 skips the bean before the definition-class recovery at
152-158 can restore the source class. All candidates and bindings owned
by that service are silently lost.

**Fix.** Resolve the supported identity BEFORE the gate — but the identity
depends on the row kind (CR2 composition, review finding 2):
- **Non-factory rows**: recover the definition class first
  (`resolveSourceType(type, definition, packages)`), gate on it (keeping
  the `type == null` skip). The recovered class is the identity for both
  `candidateRow` and the loop-2 owner reflection target.
- **Factory-method rows** (`getFactoryMethodName() != null`): the
  product identity is `getType(name)` — the gate is applied to the
  PRODUCT type, never to the definition-recovered config class, so
  `@Bean ObjectMapper` and JDK-proxied `@Bean` products stay outside (or
  abstain via the generated-name rule below) instead of emitting
  fabricated identity rows through a gate passed on `demo.Config`.
- A row whose effective identity is a GENERATED name abstains (no
  candidates row): the source identity is not recoverable from the
  observed surface.
Fail-closed behavior is unchanged: an empty package list still matches
nothing (`insideAppPackages` is untouched); recovery only fires for
definition classes inside the app packages. The recovery helper is shared
by both loops (loop 2 currently duplicates it). Cells **H26** (JDK-proxy
source recovery), **H32** (see CR2/loop-2), **H33b** (nested `Outer$Inner`
product of `@Bean` still emits its `.`-spelled identity).

### CR2 (Major, line 157) — factory-method rows use the configuration class as product identity

> **Historical note (CodeRabbit round-20)**: the fix below is the ROUND-1
> text and describes the intermediate runtime-product identity. The
> CURRENT behavior (rounds 9-12) is: a producer row is gated on and
> carries its DECLARED factory-method return type (PLAN-258 D2's own
> text) — `@Bean vendor.Gateway gateway()` returning `demo.StripeGateway`
> emits `candidateType=vendor.Gateway` and is excluded under
> `--app-packages=demo` (H56); the
> runtime product class remains only the member-discovery target and the
> generated-class exclusion. The declared identity is resolved through
> the user configuration class (the CGLIB walk) and the hierarchy
> (inherited/default methods, round-16).

For a `@Bean` bean (static or instance), Spring's bean definition carries
the CONFIGURATION class as `getBeanClassName()`. Lines 152-158 then
override `identityType` to the config class, so `candidateRow` emits
`candidateType = demo.Config` for `@Bean Widget widget()` and collects the
config class's interfaces — the row fails the source join at
`BoundedFrameworkModelCandidateMetadata` (51-52/54-56) and the producer
loses its metadata match.

**Fix.** In `candidateRow`, `Class<?> productType = factoryMethod != null
? type : identityType;` — used for the gate (CR1), for
`collectAppInterfaces`, and both `candidateType` assignments in the
else-branch. A factory-method row whose product type is GENERATED
abstains (shared vocabulary; covers CGLIB-enhanced products and JDK
proxies, review finding 2). **`declaringType` is now emitted for static
producers too** (review finding 9): when `factoryBeanName == null`, the
declaring type is the definition's `getBeanClassName()` resolved to a
non-generated class (that IS the configuration class for a static
factory), normalized — recovering for free the producer join the omission
systematically lost. Instance producers keep the `getType(factoryBean)`
path, now CR4-hardened. Cells **H27** (static producer: `candidateType` =
product, `declaringType` = config class, `kind = producer`), **H3**
(instance producer: the upgraded mini — real Spring's definition shape —
makes the PRE-fix harness emit `demo.Config`, so H3 is the CR2 regression
proof, the fifteenth RED cell; the "stays green" claim applies to the
POST-fix state only), **H33b** (nested product identity), **H33a** (user
class named `A$$B` as a NON-factory bean still emits its normalized
identity — the generated rule must not abstain it; the normalized
spelling `demo.A..B` is the pre-existing F4 gap this cell documents).

### CR3 (Major, line 160) — FactoryBean products conflated with their factories

`containsSingleton(name)`, `isSingleton()` on the definition, and
`getType(name)` observe three DIFFERENT things for a FactoryBean-created
bean (factory instance state, factory scope, product type). v1's blanket
abstention was WRONG (round-1 finding 1: it silently deleted Spring Data
repositories, the Lightwell demo's own `AccountRepository`, and the
acceptance shape). v2's eager-init rule was ALSO WRONG (round-2 finding
1): Spring 5.3's `preInstantiateSingletons` creates the FACTORY for every
non-lazy singleton factory definition but creates the PRODUCT eagerly
only for eager `SmartFactoryBean`s — a plain `FactoryBean`'s product is
created on demand and cached in `factoryBeanObjectCache`, invisible to
the read surface. `JpaRepositoryFactoryBean` (Spring Data, Boot 2.7)
extends `RepositoryFactoryBeanSupport`, which implements plain
`FactoryBean` — NOT `SmartFactoryBean`.

**Fix (scoped observability rule, v3).** For a factory-shaped bean:
- **Product identity**: `getType(name)` when non-null and non-generated →
  the candidates row identity (Spring Data sets the factory bean object
  type, so `getType` resolves the repository interface without
  instantiating the product); null or generated → abstain (no row).
- **Product singleton semantics**: `isSingleton()` invoked reflectively on
  the factory instance; a non-singleton product is the existing
  non-singleton declared abstention (no row).
- **Product active** (the observable sufficient condition): a recorded
  dependency edge naming this bean PROVES the product was created —
  Spring records an edge only through a real interaction (autowiring the
  product into a created bean, `@DependsOn` forcing initialization, a
  post-processor/Aware callback receiving the product), and every one of
  those interactions fully creates the product first. The harness takes
  the union of `getDependenciesForBean(x)` over all bean names
  (`getBeanDefinitionNames` — edges from definition-less singletons are
  not observable and not claimed). **Sufficiency scope:** every
  PRODUCT-dereference interaction fully creates the product first
  (autowiring the product, `@DependsOn`'s plain `getBean(dep)`,
  post-processor/Aware callbacks receiving the product). One exotic
  interaction does NOT: an explicitly registered PLAIN-NAME dependency
  that never obtained the product (a custom caller, or — per the
  round-20 correction of the round-3 wording — a `&`-factory
  dereference: `registerDependentBean` resolves aliases but does NOT
  strip `&`, so a recorded `&widget` edge does not satisfy the plain
  `widget` check and is NOT in this bucket; the residual is the caller
  who registers a plain-name dependency without obtaining the product) —
  declared residual (round-3 finding 4, round-20 corrected, see
  residuals). Therefore:
  - factory instance ABSENT (`getSingleton(name)` null) → **abstain (no
    row)** (CodeRabbit re-review follow-up): the product's scope is a
    factory-instance method (`isSingleton()`), so an absent factory
    leaves BOTH scope and creation state unobservable, and an
    `active:false` row would be a synthesized negative for a
    possibly-prototype product — the same doctrine as the non-singleton
    abstention;
  - factory instance present AND product-singleton AND (eager
    `SmartFactoryBean` (`isEagerInit()`, reflectively; absent interface ⇒
    plain ⇒ not eager) whose definition is NON-LAZY (a lazy definition is
    never eagerly pre-instantiated — round-10 probe: a lazy
    `SmartFactoryBean` reporting `isEagerInit() == true` still had its
    product created zero times after refresh) OR an inbound recorded
    edge) → `active: true`;
  - otherwise (factory present, product-singleton, not eager, NO inbound
    edge — e.g. a Spring Data repository nobody references) → **abstain
    (no row)**: the product's creation state is genuinely unobservable
    and either flag would synthesize.
- **Owner bindings**: a factory-shaped bean never enters the loop-2
  reflection walk as an injection owner. Flat statement (round-2 finding
  5): the product is created by `getObject()` outside `populateBean`, so
  `@Autowired` members of the product are NOT container-injected —
  declared residual, nothing to capture.
- **Binding target**: `emitBinding` accepts a factory-shaped target only
  through the same active-observability rule (the binding edge itself is
  the inbound edge, so a genuinely bound product passes); otherwise
  abstains the row (never fails the capture).
Non-factory beans keep the existing `containsSingleton` semantics
untouched. A bean whose effective identity is GENERATED is also excluded
from `activeAppBeans` (round-2 finding 6 — uniform rule: generated
identity ⇒ no row and no loop-2 ownership). Cells **H29a** (eager
`SmartFactoryBean` → row `active:true`), **H29b** (plain `FactoryBean`
shaped as the REAL Spring-Data flagship — framework-package factory
class, app-package repository-interface product — with an inbound edge →
row `active:true`; this is the demo-acceptance carrier, round-2 finding
4), **H29c** (factory instance absent → abstain, reworked per the
CodeRabbit re-review follow-up), **H29d**
(plain `FactoryBean`, no inbound edge → no row), **H30** (binding to a
factory product with the edge → emits; binding to a factory product
whose product is NON-singleton (factory `isSingleton()` false) →
abstains, siblings survive — the binding edge always supplies the
inbound edge, so an edge-less binding target is unconstructible; see
the H30 matrix entry).

### CR4 (Major, line 250) — `declaringType` serialized from the CGLIB-enhanced class

For an instance `@Bean` method in a full `@Configuration` class,
`getType(factoryBean)` returns `demo.Config$$EnhancerBySpringCGLIB$$abc`;
`normalize()` (`$`→`.`) leaves a generated name the consumer rejects
(`BoundedFrameworkModelCandidateMetadata:54-56`).

**Fix.** Walk `getSuperclass()` while the class's binary name matches the
CGLIB markers (shared vocabulary — the precise `$$EnhancerBySpringCGLIB$$`
token, NOT a bare `$$`, so a user class named `A$$B` is never walked,
review finding 7); serialize the first non-generated ancestor, normalized.
If the walk exits because the ancestor is `java.lang.Object` (or null) —
i.e. no non-generated source ancestor — OMIT the `declaringType` field
(abstain the field; never serialize `java.lang.Object`). Cell **H28**
(fixture compiles a class literally named
`Config$$EnhancerBySpringCGLIB$$abc extends Config` → `declaringType =
demo.Config`) and **H33c** (declaring class walks to `Object` → field
absent).

### CR5 (Minor, lines 310-320) — static `@Autowired` members processed

Spring 5.3.31 skips static `@Autowired` fields and methods; the harness's
loops do not.

**Fix.** `Modifier.isStatic(...)` guards in both loops (field at 309,
method at 317). Cell **H31** (static `@Autowired` field AND static
one-arg `@Autowired` method, both with type-match + edge present → zero
rows; instance members in the same fixture still emit).

### CR6 (Major, lines 346-348) — singleton intersection treated as proof of member injection

The F3 rule is necessary but not sufficient: the recorded edge may have
another origin. Manifestations:
1. A `@Bean` factory product: the product's constructor is USER-invoked
   by the factory method, never Spring-autowired — but `@DependsOn` (or
   the factory method's own parameters) contributes a same-type edge.
2. Two members of one owner request the same type: one edge, two
   candidate members — the singleton intersection cannot say which member
   (if any) received it.
3. (Review finding 8) A type-match singleton whose definition is
   `autowireCandidate=false` (a plain bean-definition property, readable
   reflectively exactly like `isSingleton`): Spring's resolver skips it,
   `getBeanNamesForType` still lists it, and the harness would emit
   `selected: true` for an injection that never happens.

**Fix (three abstention rules).**
- **Rule A — factory-product constructors abstain.** `collectBindings`
  receives the owner's `factoryProduced` flag; when true, the constructor
  scan emits nothing (the factory method invoked it). Field and setter
  scans stay (post-processors DO inject `@Autowired` members on `@Bean`
  products — and loop 2 now reflects the PRODUCT class per CR1, review
  finding 3). Cell **H23** (constructor param type DISTINCT from the
  field type — review finding 10 — so the field's row survives Rule B).
- **Rule B — same-type multi-member ambiguity abstains.** Gather the
  owner's injection points first, group by erased parameter type; a type
  requested by MORE THAN ONE member abstains for ALL of them. Cell
  **H24**.
- **Rule C — autowire-candidate guard.** In `emitBinding`, after
  resolving the bound bean's definition, `isAutowireCandidate()` false ⇒
  abstain the row. Added to the mini container (default true, a
  registration knob for the false case). Cell **H34**.
- **Rule D — member-qualifier abstention (round-2 finding 2; parameter
  scope per round-3 finding 3; FQN set per round-4 finding 1).** An
  injection point carrying a qualifier annotation abstains — checked on
  the `Field`, on the `Method`, AND on the chosen constructor's parameter
  *i* / the setter's parameter 0 via `getParameterAnnotations()`.
  Qualifier detection is a tryLoad'd FQN set, any present wins, absent
  classes inert (preserving the reflection-only contract):
  `org.springframework.beans.factory.annotation.Qualifier` (stub present,
  RUNTIME retention), `javax.inject.Qualifier`, `javax.inject.Named`,
  `jakarta.inject.Qualifier`, `jakarta.inject.Named` — Spring 5.3's
  `QualifierAnnotationAutowireCandidateResolver` honors the javax
  variants and `@Named` as qualifier filters, so a Spring-`@Qualifier`-
  only check leaves the round-2 counterexample reachable through them.
  The harness's rows carry no qualifier fields, so qualifier-filtered
  selection cannot be verified — abstention is the only honest
  direction, mirroring D2's qualifier doctrine. Detection traverses ONE
  meta-annotation level (round-5 finding 1): for each annotation present
  on the member/parameter, `annotation.annotationType()` itself carrying
  any tryLoad'd qualifier class (a custom `@JdbcRepo` meta-annotated with
  `@Qualifier` filters Spring's resolution exactly like a direct
  `@Qualifier`) also abstains — custom qualifier types registered on a
  custom `QualifierAnnotationAutowireCandidateResolver` with NO
  meta-annotation link remain a DECLARED RESIDUAL (undetectable through
  this surface). Cell **H35** (a
  `@Autowired(required=false) @Qualifier("jdbc") Repo` FIELD and a
  `@Named`-qualified-param SETTER leg, each with a same-type
  autowire-eligible candidate + same-type `@DependsOn` edge → no rows;
  unqualified members of another type still emit; `javax.inject` stubs
  accompany the jakarta ones).
- **Remaining residual (v6):** a single UNQUALIFIED member requesting
  type T with a same-type `@DependsOn` edge while the member was
  genuinely not injected. Rules A-D remove the factory-constructor,
  multi-member, non-candidate, and qualifier-filtered paths (including
  meta-annotated custom qualifier types); the surviving shape requires
  an eligible same-type candidate to exist and the member to still not
  receive it — plus the undetectable residual of custom qualifier types
  registered on a custom resolver with no meta-annotation link, which
  this surface cannot see. Declared residual.

### CR7 (Major, line 350) — `getBeanDefinition` throws for a definition-less singleton

`registerSingleton("externalRepo", instance)` creates a singleton with NO
bean definition; as a binding target `getBeanDefinition(bound)` THROWS
(not null), escaping `runCapture`'s per-binding handling and failing the
whole capture.

**Fix.** Guard with `containsBeanDefinition(bound)` BEFORE
`getBeanDefinition`; absent ⇒ abstain that binding, continue. **The mini
container's `getBeanDefinition` is changed to THROW for unknown names**
(review finding 5 — the current null-return makes H25 born-green): it must
model Spring's throw-not-null contract so the pre-fix harness actually
fails the cell. Cell **H25**.

### CR8 (Nitpick, test line 422) — H16 never exercises the Repository-selection gate

The H16 fixture registers an INTERFACE, so `candidateRow` takes the
interface shortcut (201-206) and the selection gate (208-227) is dead code
in every H cell (PLAN-258:331-333 assigned this selection case to H16).

**Fix (fixture rework — characterization, passes immediately).** Register
a CONCRETE `JpaAccountRepository implements AccountRepository` where
`AccountRepository extends CustomBase, Repository` (`CustomBase` a
non-Repository app-package interface). Assert `candidateType =
demo.AccountRepository`, `kind = repository`. The interface leg stays
covered by H1 and H16b. Verified by the round-1 review (its finding 12).

### CR9 (Nitpick, test line 822) — harness compiled together with the stubs

**Fix (machinery — behavior-neutral).** `compileAndBoot` compiles the
harness FIRST, alone, with `--release 8`, an EMPTY classpath AND an EMPTY
`-sourcepath` (review finding 13: javac's default sourcepath would let a
stray source satisfy a direct reference) into the scratch classes dir; a
harness that references any stub fails that compile. Stubs and fixture
sources compile afterwards (also `--release 8`, unchanged for them).

## Mini-container upgrades (test stubs — sanctioned edits)

- `MiniFactory.containsBeanDefinition(String)` (CR7).
- `MiniFactory.getBeanDefinition(String)` throws for unknown names (CR7,
  review finding 5); `getBeanDefinitionNames`-listed names are unaffected.
- `MiniFactory.addDefinitionLessSingleton(String, Class<?>, String[])` —
  types + dependencies + instantiatedSingletons, NO definition (CR7).
- `MiniFactory.addProxiedBean(String, Class<?> runtimeType, Class<?>
  definitionClass, String[])` — `getType` returns the runtime (proxy)
  type, the definition carries the source class (CR1).
- `MiniFactory.addProducerBean(String, Class<?> productType, String
  factoryBeanName, String factoryMethodName, String[] dependencies)` —
  definition `beanClassName` = the registered factory bean's class name
  (real Spring's shape; instance producers), deps recorded (review
  finding 6).
- `MiniFactory.addStaticProducerBean(String, Class<?> productType, String
  factoryMethodName, Class<?> configClass, String[] dependencies)` —
  definition `beanClassName` = `configClass.getName()`,
  `factoryBeanName` = **null** (review finding 4's disambiguation: it is
  the factory BEAN NAME that is null; the bean class name IS the config
  class — that is what makes H27 red pre-fix).
- `MiniFactory.addFactoryBean(String name, Class<?> factoryInstanceClass,
  Class<?> productType, boolean instantiated)` — definition `beanClassName`
  = factoryInstanceClass.getName(), `getType` = product type; an
  instantiated factory adds its name to `instantiatedSingletons`
  (modeling Spring's factory-cached-under-the-plain-name semantics, so
  the pre-fix `containsSingleton` leg behaves as the round-3 born-green
  analysis assumes; round-3 finding 5) and `getSingleton(String)`
  returns a NEW instance of factoryInstanceClass when `instantiated`,
  null otherwise; the fixture's class implements the stub
  `FactoryBean`/`SmartFactoryBean` with configurable
  `isSingleton()`/`isEagerInit()` (CR3). `addBean` registers plain beans
  whose `getSingleton` returns a non-null marker when instantiated.
- New behavioral stubs `org/springframework/beans/factory/FactoryBean.java`
  (`getObject`, `getObjectType`, `isSingleton`) and
  `org/springframework/beans/factory/SmartFactoryBean.java` (extends
  FactoryBean, `isEagerInit`) (CR3), plus `javax/inject/Qualifier.java`,
  `javax/inject/Named.java`, `jakarta/inject/Qualifier.java`, and
  `jakarta/inject/Named.java` (Rule D's FQN set; RUNTIME retention).
- `MiniBeanDefinition` gains `isAutowireCandidate()` (default true) and a
  registration knob (CR6 Rule C), exposed via an overloaded
  `MiniFactory.addBean(String, Class, boolean, boolean, String[],
  boolean autowireCandidate)` — the five-arg form keeps today's behavior
  and the reflective lookup (round-4 INFO 3).

## Test matrix (new cells; H1-H22 unchanged except the H16 fixture)

- **H23** factory-product constructor abstains: `@Bean` product owner
  with a `<init>(RepoA)` param (edge + type-match present) → no `<init>`
  row; the owner's `@Autowired RepoB` FIELD (distinct type, review
  finding 10) still emits.
- **H24** two same-type members (field + setter on RepoA) → zero rows for
  that type; a different-type member in the same owner still emits.
- **H25** definition-less singleton binding target → exit 0, no row for
  it, sibling rows intact (red pre-fix only because the mini now throws).
- **H26** JDK-proxy source recovery: `getType` = non-app proxy-named
  class, definition class in app packages → candidates row with the
  SOURCE class identity.
- **H27** static `@Bean` product identity: definition `beanClassName` =
  config class, `factoryBeanName` null → `candidateType` = product type,
  `declaringType` = config class, `kind = producer`.
- **H28** CGLIB-enhanced declaringType: factory bean type
  `demo.Config$$EnhancerBySpringCGLIB$$abc` → `declaringType =
  demo.Config`.
- **H29a** eager `SmartFactoryBean` product (FACTORY CLASS IN A
  FRAMEWORK PACKAGE, like H29b — an app-package factory class would
  break the passing-immediately classification, round-4 finding 2) →
  row, product identity, `active:true`. **Characterization cell**
  (round-3 finding 1: the pre-fix harness emits the identical row for
  this shape — the cell pins the v3 semantics as a regression guard, not
  a RED).
- **H29b** plain `FactoryBean` in the REAL Spring-Data shape
  (framework-package factory class implementing the stub `FactoryBean`,
  app-package repository-interface product via `getType`) with an inbound
  edge from a service → row, `active:true` — the demo-acceptance
  carrier. **Characterization cell** (same pre-fix agreement).
- **H29c** factory instance absent (FACTORY CLASS IN A FRAMEWORK
  PACKAGE, as H29b/H29a) → no row (the product's scope and creation
  state are both unobservable — an `active:false` row would be a
  synthesized negative for a possibly-prototype product). **RED** under
  the original GREEN_269 rule (which emitted `active:false`); reworked
  per the CodeRabbit re-review follow-up.
- **H29d** plain `FactoryBean` with NO inbound edge → no row (the
  unobservable abstention bucket). **RED**: pre-fix emits a row with
  `active:true`.
- **H29e** factory declaring NON-singleton product semantics
  (`isSingleton()` false on the factory instance) → no row (the
  definition itself is singleton — the factory's scope — so only the
  product check catches it). **RED**.
- **H30** binding target factory-shaped: singleton product + edge → row
  emitted (characterization leg); NON-singleton product (factory
  `isSingleton()` false) + edge → abstained, siblings survive (**RED**
  via this leg — the binding edge always supplies the inbound edge, so
  the edge-less shape is unconstructible as a binding target; the
  non-singleton product is the discriminating manifestation).
- **H31** static `@Autowired` field + static setter → zero rows; instance
  members still emit.
- **H32** loop-2 owner identity: producer whose CONFIG class carries
  `@Autowired` members and whose PRODUCT carries an `@Autowired` field →
  the product's row is attributed to the PRODUCT type; the config's own
  row appears exactly once (for the config bean itself); no duplicate
  digest ids.
- **H33a** user class named `demo.A$$B` as a plain bean → emits its
  normalized identity (generated rule must not abstain it).
  **Characterization cell** (the pre-fix harness already emits this row;
  it pins the boundary against future over-broad generated rules).
- **H33b** nested `Outer$Inner` produced by `@Bean` → `candidateType =
  demo.Outer.Inner` (not abstained by the generated-name rule). **RED**:
  pre-fix emits `demo.Config` (the definition-recovered config class).
- **H33c** declaring factory bean whose superclass chain walks to
  `java.lang.Object` → `declaringType` absent.
- **H34** type-match singleton with `autowireCandidate=false` + edge
  present → no row (Rule C); an autowire-candidate sibling of another
  type still emits.
- **H35** a `@Autowired @Qualifier` FIELD and an `@Named`-qualified-param
  setter leg, each with a same-type eligible candidate + same-type
  `@DependsOn` edge → no rows (Rule D covers members AND parameters,
  across the full qualifier FQN set); an unqualified member of another
  type still emits.
- **H16 rework** (CR8) and **split-compile machinery** (CR9) as above.

## TDD sequencing and gates

- **RED_269**: the RED cells H3 (the CR2 regression proof under the
  upgraded mini), H23, H24, H25, H26, H27, H28, H29d, H29e, H30
  (non-singleton-product leg), H31, H32, H33b, H33c, H34, H35 (sixteen,
  verified red empirically at the RED commit) + the characterization
  cells H29a/b/c, H33a, the H16 rework, and the split-compile machinery
  (all passing immediately — documented here per the behavior-neutral-
  stub precedent).
- **GREEN_269**: the harness fixes CR1-CR7, minimal.
- No REFACTOR anticipated (three small helpers: `resolveSourceType`,
  the generated-name predicate, the factory-product active resolution).
- **EVIDENCE_269**: `docs/resolutions/RESOLUTION-269.md` with gate
  receipts and the CodeRabbit thread-reply mapping.
- Gates after every item, run on helios08 (offloaded, coordinator
  directive): `make adapter-test` (zero failures), `make java-lint` (zero
  findings). RED and GREEN land as separate commits pushed together so CI
  sees the green final state.
- Inline replies to all nine CodeRabbit threads stating the action and
  the cell that pins it; threads are left for CodeRabbit to resolve.

## Declared residuals (recorded, not fixed)

1. CGLIB-enhanced factory PRODUCT with proxyTargetClass: abstained via
   the generated-name rule — no metadata rather than a wrong identity.
2. Single UNQUALIFIED member, same-type `@DependsOn` contradiction
   (CR6): Rules A-D remove the factory-constructor, multi-member,
   non-candidate, and qualifier-filtered paths (including the
   meta-annotation qualifier level) but are not proof that injection
   occurred — the surviving shape (an eligible same-type candidate
   plus a dependency edge existing while the member was genuinely not
   injected) remains possible through this surface, and custom
   qualifier types registered on a custom
   `QualifierAnnotationAutowireCandidateResolver` with no
   meta-annotation link are undetectable (the CR6 section's v6
   residual names both); documented.
3. Factory-shaped beans as INJECTION OWNERS and edge-less
   non-eager factory products: abstained/unprovable (the safe
   direction — no row is emitted). Two FALSE-ACTIVE outcomes: a
   caller that registers a PLAIN-NAME dependency without creating the
   product (round-20 correction: a recorded `&widget` edge does NOT
   match the plain `widget` check — `registerDependentBean` resolves
   aliases but does not strip `&`, so the `&`-dereference is NOT in
   this bucket), and the late-registration eager-flag case (rounds
   20-22: a non-lazy eager `SmartFactoryBean` registered after the
   eager pass reports `active:true` before its product exists — see
   the dedicated section below); in both, the row emits `active:true`
   although the product was never created. A
   surface extension for `factoryBeanObjectCache` observation stays
   open for a follow-up (#287; #297 additionally delegates the
   resolution semantics). Spring Data repositories that ARE referenced
   through product dereference stay observable via the inbound-edge
   rule (H29b — the demo acceptance carrier).

## Out of scope

- The D3 grading guard and the G matrix (untouched; no adapter-side
  grading change is sanctioned by these findings).
- Demo-repo wiring (PLAN-258 D4).

## Review record

- **Round 1** (adversarial subagent, 2026-12-15): 13 findings, 8
  actionable, confidence 42/100. All incorporated: factory-shape scoped
  observability replaces blanket abstention (Spring Data blast radius,
  its finding 1); factory-row gate moved to the product type + generated-
  name abstention (CR1×CR2 composition, its finding 2); loop-2 owner
  identity fixed to the product class + H32 (its finding 3); H27
  disambiguated (its finding 4); mini `getBeanDefinition` throws (its
  finding 5); producer deps modeled (its finding 6); CGLIB-marker
  precision + Object-walk abstention + H33a/b/c (its finding 7);
  `isAutowireCandidate` guard + Rule C/H34 (its finding 8); static
  declaringType emitted (its INFO 9); H23 distinct types (its INFO 10);
  emitBinding order specified below (its INFO 11); `-sourcepath ""` (its
  INFO 13).
- **Round 2** (adversarial subagent, 2026-12-15): 9 findings, 3
  actionable, confidence 58/100. All incorporated: CR3's eager-init rule
  was WRONG — Spring 5.3 creates plain-FactoryBean PRODUCTS on demand
  (only eager SmartFactoryBean products are eagerly created;
  `JpaRepositoryFactoryBean` is plain FactoryBean) — replaced by the
  inbound-edge observability rule with H29a-H29d (its finding 1); Rule D
  member-`@Qualifier` abstention + H35 after its reachable counterexample
  to the CR6 residual (its finding 2); `addFactoryBean` instantiated flag
  (its finding 3); H29b is the real Spring-Data shape (its INFO 4); flat
  product-owner statement (its INFO 5); generated identity excluded from
  `activeAppBeans` (its INFO 6); JDK-17 proxy spelling corrected (its
  INFO 7); H33a join-gap note (its INFO 8). Its clean-sweep verifications
  noted: CR1×CR2 gate composition, H25/H27/H33c red-ness, the normative
  emitBinding order, and `-classpath ""`/`-sourcepath ""` validity.
- **Round 3** (adversarial subagent, 2026-12-15): 6 findings, 4
  actionable, confidence 74/100. All incorporated: H29a/b/c re-classified
  as characterization cells and the RED enumeration corrected to
  fourteen named cells (its finding 1); stale v2 H30 bullet deleted (its
  finding 2); Rule D extended to constructor/setter PARAMETERS via
  `getParameterAnnotations()` and H35 gains a qualified-param setter leg
  (its finding 3); `&`-factory-dereference declared as residual with the
  sufficiency claim scoped to product-dereference interactions (its
  finding 4); `addFactoryBean` `containsSingleton`/`instantiatedSingletons`
  semantics specified (its INFO 5). Its clean sweep verified: CR3 rule
  mechanics against Spring 5.3 internals, the full H1-H22 retrace, and
  red-ness of the remaining RED cells.
- **Round 4** (adversarial subagent, 2026-12-15): 5 findings, 2
  actionable, confidence 84/100. Both incorporated: Rule D's qualifier
  detection widened to the tryLoad'd FQN set (Spring/javax/jakarta
  `@Qualifier` + `@Named` — Spring 5.3 honors the javax variants, so a
  Spring-only check left the round-2 counterexample reachable a third
  time) with matching stubs and an `@Named` leg in H35 (its finding 1);
  H29a/H29c fixtures pinned to FRAMEWORK-package factory classes so
  their passing-immediately classification holds at RED_269 (its
  finding 2); `addBean` overload for the autowire-candidate knob and the
  helper-count fix (its INFO 3/4). Its clean sweep verified the round-3
  edits' consistency, full implementability of H23-H35, the H1-H22
  regression sweep, and the CR3 Spring-mechanics claims.
- **Round 5** (adversarial subagent, 2026-12-15): 3 findings, 1
  actionable, confidence 90/100. Incorporated: Rule D's detection
  extended ONE meta-annotation level (custom `@JdbcRepo` meta-annotated
  with a qualifier filters like a direct `@Qualifier`); the residual
  reworded to name its last escape (custom resolver-registered qualifier
  types with no meta-annotation link — undetectable through this
  surface) instead of claiming full unreachability; H35 matrix wording
  aligned with the CR6 spec (its INFO 2). Its clean sweep verified the
  round-4 edits, full implementability, the H1-H22 regression sweep, and
  every Spring-semantics claim in the plan.
- **Round 6** (adversarial subagent, 2026-12-15): GO. 1 finding
  (documentation-only: the canonical residuals list re-asserted the
  over-claim the CR6 section had already eliminated — aligned).
  Confidence **93/100**. Trajectory 42 → 58 → 74 → 84 → 90 → 93.
- **emitBinding order (normative)**: isBindableShape → type-match ∩
  dependency-set singleton → `containsBeanDefinition` guard →
  `getBeanDefinition` → factory-shape active-observability (CR3) →
  singleton/active checks (for a factory-shaped target these read the
  FACTORY INSTANCE's `isSingleton()` per CR3, not the definition's) →
  `isAutowireCandidate` (CR6 Rule C) → emit.

## Residual: the late-registration eager-flag case (rounds 20-22)

A NON-LAZY eager `SmartFactoryBean` registered AFTER Spring's
`preInstantiateSingletons` definition snapshot (a refresh listener) can
have a factory instance without its product ever being created. The
eager flag alone does not establish product activity for such beans;
registration TIME (before vs after the eager pass) is unobservable
through the ConfigurableListableBeanFactory read surface. The
eager-flag path is retained for pre-refresh registrations — the
overwhelmingly common case (H29a pins the eager path; H29b the
inbound-edge path) — and the
late-registration shape is a FALSE-ACTIVE residual (round-24
distinction: the harness can emit `active:true` even when the product
was not created — not a safe abstention), tracked in **#287** (the
`factoryBeanObjectCache` product-observation follow-up); **#297**
additionally delegates the resolution semantics — the delegation
refactor would expose the cache surface and enable a non-instantiating
product observation.

## Confidence

**93/100 — GO** (round 6). Trajectory: 42 → 58 → 74 → 84 → 90 → 93 over
six adversarial rounds. Remaining risk is bounded to the declared
residuals; the review record above maps every incorporated finding.

## Round 11 (coordinator-relayed finding, 4932526480)

**Lower-bound supertype resolution.** `wildcardAccepts`' parameterized
LOWER bound still requires equal raws: a bean implementing
`Repo<Collection<User>>` is rejected for a `Repo<? super List<User>>`
member although the original Spring probe reported the binding valid
(`List<User>` is assignable to `Collection<User>`). Fix: mirror the
H62a upper-bound rule with the direction flipped — when the other
argument's raw is a STRICT supertype of the bound's raw
(`otherRaw.isAssignableFrom(lowerRaw)`, equality handled first by the
equal-raw branch — the precedence is load-bearing: equal raws falling
into the flipped branch would BFS from their own start raw and accept
everything), resolve the BOUND's instantiation of the other's raw
through the bound's own hierarchy, SEEDED with the bound's own type
arguments. **A raw/unresolvable resolution REJECTS** (plan-review
round 1, probed: a `MyList<T> implements Collection` raw on the
declared side is a Spring-side mismatch; the flipped BFS walks the
bound's — the declared — hierarchy, unlike H62a which walks the
candidate's, so null-accept there would fabricate a binding); a
resolved one compares invariantly against the other's arguments.
Cells: **H64a** (`Collection<User>` satisfies `? super List<User>` —
red pre-fix), **H64b** (`Collection<Order>` rejects — control),
**H64c** (the raw-bound mismatch — red against the first draft's
null-accept), **H64d** (`ArrayList<User>` rejects — born-green
flipped-direction negative), **H64e** (`Iterable<User>` multi-hop
positive — born-green). TDD: RED_269m (H64a verified red against the
pre-round head; H64c verified red against the first draft) →
GREEN_269m; gates on helios08 after every item.

Residual (round-1 INFO 4, conservative direction): the contrived
`? super List<? extends User>` ← `Repo<Collection<? extends User>>`
shape is over-rejected (the bean-side wildcard triggers the H51
candidate-wildcard rejection); Spring accepts it. Nested-wildcard
bounds stay over-rejected rather than fabricate.

## Round 12 (18:26Z pass — seven findings)

All seven actionable; none pre-dispositioned. Fixes:

1. **H29a edge removal** (Minor): the eager-only candidate cell drops
   its inbound edge so the eager branch alone admits the row (H29b
   keeps the edge leg, H59 the edge-less lazy case).
2. **H35 Named coverage** (Minor): the setter parameter carries
   `javax.inject.Named` again (the round-10 rework regressed it to
   Spring `@Qualifier`); distinct requested types and edges retained.
3. **H12 JSON escaping** (Minor): the context document's path
   placeholders are JSON-escaped (a quote or backslash in the temp
   path no longer breaks the document before the envelope is checked).
4. **Factory-producer row identity** (Minor/Heavy): a row for a
   `@Bean` FactoryBean producer carries the DECLARED return type (the
   FactoryBean class — the type the adapter's source producer
   candidate records) as `candidateType`, while the CR3
   product-scope/activeness semantics still gate the row. The product
   type never joins a source candidate, so emitting it dropped the
   bean's bindings. H58b's assertion moves to the declared identity —
   the join precondition. (Definition-FactoryBean rows — Spring Data —
   keep the product type: `getType` resolves the repository interface,
   which IS the source candidate's type.)
5. **Rule F v2** (Major): an optional (`@Autowired`) constructor
   alongside a public no-arg alternative is UNIDENTIFIABLE through the
   observable surface — erased type-match-plus-edge is not proof (a
   generic-mismatched raw match leaves the parameter unsatisfied while
   the edges exist). The whole constructor abstains whenever the no-arg
   alternative exists; the single-unambiguous-constructor path is
   untouched; fields and methods keep scanning. H60 unchanged;
   **H60b reworked** to an abstention cell (conservative
   over-abstention, the safe direction — their own probe showed Spring
   may have run the autowired ctor, but capture cannot identify it).
6. **Nested raw-class equality** (Minor): the declared-ParameterizedType
   / bean-Class nested branch compares the raw class for EQUALITY, not
   assignability — `Repo<OrderList>` (OrderList extends
   ArrayList<Order>) rejects under a declared `Repo<List<User>>`
   (Spring compares nested arguments invariantly), while the raw `List[]`
   component control (H61a) still matches exactly. New cell **H65**.
7. **Parameterized lower bound vs Class argument** (Major): a Class
   argument under a parameterized lower bound is checked against the
   bound's RAW (`String` rejects `? super List<User>`; `Repo<Object>`
   stays eligible) instead of carrying no constraint. New cells
   **H66/H66b**.

TDD: RED_269n (H65, H66 red pre-fix; H58b's and H60b's reworked
assertions red against the current head) → GREEN_269n; gates on
helios08 after every item; replies on all seven threads; the two
older open threads await the same pass.

### Round-12 review dispositions (qualified GO, 90/100)

The adversarial review verified all seven claims against the code and
Spring 5.3.31 (probed), the four red cells, and the 99/99 GREEN lane.
Its three actionable items are folded into GREEN_269n:

- **Item 4**: Rule F v2 over-abstains a single `@Autowired(required =
  true)` constructor beside a no-arg — the harness never reads the
  `required` attribute. **Declared residual** (the conservative
  direction; a `required`-aware refinement is a named follow-up).
  H60's javadoc rewritten to the v2 rationale (edges are never
  member-attributed).
- **Item 5**: the JSON path escaping is pinned directly by **H12b** (a
  `we"ird` directory round-trips through the context document); the
  dead `.formatted` call dropped.
- **Item 6**: the two unpinned matrix legs closed by **H67a** (the
  raw-EQUAL nested leg: `Repo<List>` under `Repo<List<User>`, accepted
  per the container-probe precedent H61a) and **H67b** (the raw-equal
  Class leg under a parameterized lower bound).
- **Item 7 (INFO)**: for @Bean-FactoryBean rows the loop-1 package gate
  runs on the DECLARED identity before routing, and `factoryProductRow`
  adds a second gate on the runtime product — a vendor product under an
  app config therefore abstains; a non-joining vendor identity drops
  harmlessly (no false fact).

## Round 13 (20:35Z pass — eight findings)

1. **Single-pass template substitution** (Minor): the H12 context
   template's token replacement runs sequentially — a serialized path
   containing a token (`@SRC@`) corrupts the document. Substitute all
   placeholders in ONE pass (Matcher.appendReplacement, which never
   rescans replacements).
2. **Headless mode without the JVM-global property** (Minor): the
   capture passes `--spring.main.web-application-type=none` as a run
   ARGUMENT instead of System.setProperty — no caller JVM state is
   touched or left behind, and concurrent boots cannot interfere.
3. **Close the context** (Minor): after a successful boot the context
   is closed on every path — after metadata collection, BEFORE
   publication (a close failure fails the capture); the boot-failure
   path has no context to close. The mini's MiniContext has no close
   method — the reflective close tolerates absence.
4. **FactoryBean-producer identity gate** (Minor): factoryProductRow
   gates the rowIdentity (the declared FactoryBean class) against the
   generated-name and package checks alongside the runtime-product
   check — a vendor-declared factory producing an app-package product
   abstains (the @Bean-FB route previously bypassed the declared gate).
   Cell **H68**.
5. **Rule F: non-public fallbacks** (Major): the ambiguity check counts
   ANY no-arg constructor (Spring's probe fell back to a PRIVATE no-arg
   beside a public @Autowired(required=false) one; the public-only
   check missed it). Cell **H69**.
6. **Join-scenario claim narrowed** (Minor): the
   spring-binding-factory-producer-join scenario pins the ADAPTER join
   for the captured producer-row shape; factory-OBJECT (dereference)
   injection capture is the round-3 declared `&`-abstention residual
   (Spring records `&name` for such injections). The scenario note and
   the residual record say so.
7. **Binding-pass factory classification** (Major): emitBinding applies
   the CR3 product checks to @Bean-FactoryBean targets — when the bound
   definition has a factory method whose declared return is
   FactoryBean-assignable, the factory instance must exist, the product
   must be singleton, and the active-observability rule must hold;
   otherwise the binding abstains. Spring Data products (definition-
   FactoryBean) keep their existing checks. Cell **H70**.
8. **Coalesce identical observations** (Minor): two bean definitions of
   the SAME class emit two identical binding rows (same owner, member,
   index, target) that the D3 guard misreads as contradictory —
   duplicate (site, target) pairs coalesce into one row. Cell **H71**.

TDD: RED_269o (H68/H69/H70/H71 red pre-fix) → GREEN_269o; gates on
helios08; replies on all eight threads.
