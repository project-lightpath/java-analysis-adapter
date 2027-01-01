# Capture-Harness Delegation-First Design (the Spring/Quarkus harness lane)

Status: DRAFT (awaiting owner approval; DD-first per conventions-001 rev 2)
Deciders: @jordigilh
References: issues #297 (the Spring delegation doctrine, its delegation-candidate
survey and the #269 review-loop receipts), #298 (the Quarkus/ArC extension of
the doctrine), #304 (the landing vehicle), #287 (the FactoryBean product
activity gap), #389 (the assignable-raw owner-identity residual), DD-001 (the
javac-first precedent this doctrine generalizes), PR #269's ~18 review rounds
(the divergence receipts), the 7-slice breakdown ruled for #297 (XL-must-split)

## Changelog

- rev 1 (2027-01-01): initial draft — the delegation doctrine extracted from
  #297's body and comment thread (issuecomment-7772061380), #298's Quarkus
  extension, and the #269 receipts.
- rev 2 (2027-01-01): delegation calls restated against the Spring 5.3.31
  contracts — pre-call non-initialization, the confirmed-mismatch vs
  undeterminable-type split, candidate/qualifier separation from
  isTypeMatch, resolver-selection (not classification) for qualifiers,
  the wrapped getUserClass walk, `Instance.select`'s owner — and the
  slice sequence moved out to the landing vehicle (pull 500).
- rev 3 (2027-01-01): round-2 restatements — the entry point named
  (`CaptureMain`), the non-initialization invariant's pre-call
  conditions completed (local ownership via `containsLocalBean`, the
  `OBJECT_TYPE_ATTRIBUTE` condition for `isTypeMatch`), and the
  template's Open questions / Residuals / Budget, gates sections added
  (pull 500).
- rev 4 (2027-01-01): round-3 restatements — the `OBJECT_TYPE_ATTRIBUTE`
  condition scoped to FactoryBean product lookups (ordinary beans get
  the local-ownership + non-FactoryBean condition), and the
  raw/unresolvable-generic divergence abstains rather than rejects
  (autowiring's fallback match, `forFallbackMatch`) (pull 500).
- rev 5 (2027-01-01): round-4 restatements — the attribute/init ORDER
  corrected (OBJECT_TYPE_ATTRIBUTE is checked first; initialization runs
  only when it is absent), and the ordinary-bean guard gains the
  `isFactoryBean(name)` discriminator (a FactoryBean product type can
  pass the non-FactoryBean-class check; unknown identity abstains)
  (pull 500).
- rev 6 (2027-01-01): round-5 restatement — the pre-call pin extends to
  the nested factory-method chain (instance-factory-method type
  prediction resolves the factory bean via the one-arg `getType`,
  which enables initialization) (pull 500).
- rev 7 (2027-01-01): round-6 restatements — the ownership check uses
  the non-dereference name (`containsLocalBean` on a dereference name
  calls `isFactoryBean`), the attribute guard validates the VALUE (a
  `ResolvableType.NONE` value falls through to initialization), and
  CDI candidate discovery is separated from final selection
  (`BeanManager.resolve`; empty/ambiguous abstains) (pull 500).
- rev 8 (2027-01-01): round-7 restatement — the selection axis guards
  `resolveDependency`'s own instantiation step (`resolveCandidate` →
  `getBean`): the non-initializing selection path is
  `isAutowireCandidate` + the type axis unless the candidate set
  provably contains no lazy bean (pull 500).
- rev 9 (2027-01-01): pre-push-topology restatements — the
  initialization mechanism described as the AACBF override
  (non-singleton FactoryBeans early-instantiated too; the generic
  declaration reached only when the shortcuts produce no instance),
  the resolveDependency guard covers the collection arms and names
  `DependencyDescriptor.resolveCandidate`, `isFactoryBean` and
  `isAutowireCandidate` gain the local-ownership precondition (the
  parent's unchecked-TRUE arm and parent delegation), and the
  FactoryBean-of-factory-method chain link added (pull 500).
- rev 10 (2027-01-01): synthesis restatements — the resolution-tree
  call-site attribution (`resolveMultipleBeans`, `addCandidateEntry`;
  `forFallbackMatch` in `findAutowireCandidates`), the
  candidate-returning-arms quantifier, and the override's owning class
  named (pull 500).
- rev 11 (2027-01-01): synthesis round-2 restatements — the generic
  declaration named the LAST non-initializing fallback of the
  allowInit=false path (the instance-supplier and
  factory-method-declaration branches answer earlier), and the
  stream arm's instantiation placed at consumption, eagerly when the
  descriptor is ordered or the candidate is an existing singleton
  (pull 500).
- rev 12 (2027-01-01): round-8 restatements — the resolveDependency
  guard widened to the ENTIRE call graph (discovery type matching,
  @Value SpEL evaluation, nested-Optional resolution, candidate
  creation including the candidates' own dependencies), and
  CANDIDACY separated from SELECTION (the tie-break is the
  framework's; the owner is delegated or abstains, never emulated)
  (pull 500).
- rev 13 (2027-01-01): round-8b restatements — the provider arms and
  the Optional-before-lazy-proxy dispatch order stated, the SpEL
  evaluation placed before discovery, the discovery init trigger
  widened to registered singletons and ancestor scans, the
  empty-from-ambiguity path named, and the candidacy path's own
  init-allowing lookups (the singleton-holder arm and the qualifier
  fallback) made pre-conditions (pull 500).
- rev 14 (2027-01-01): synthesis restatement — the Optional arm's
  ambiguity outcome corrected: a genuine empty Optional arises only
  from the no-candidates path; ambiguity THROWS
  NoUniqueBeanDefinitionException (after eager singleton resolution);
  the ambiguity→empty path belongs to the optional Collection/Map
  arms (pull 500).
- rev 15 (2027-01-01): round-9 restatements — the existing-singleton
  FactoryBean's `getObjectType()` named as a user-code callback axis
  of the pre-call guard (an existing instance answers the type
  lookup without creation, but its callback can initialize other
  lazy beans), and the fallback-match divergence extended to the
  `Properties`-to-Map acceptance (pull 500).
- rev 16 (2027-01-01): round-9 synthesis — the three-way condition
  scoped to EXISTING FactoryBean singletons at all three sites (a
  no-singleton FactoryBean admits the delegated `getType(name,
  false)`, chain-validated), the attribute-answer named a pinned
  DIVERGENCE from the live callback (limitation record), the
  Properties acceptance gated (fallback pass + descriptor qualifier),
  and the Residuals row split attribute-present/attribute-absent
  (pull 500).
- rev 17 (2027-01-01): round-9c — the divergence pins carry each
  pin's direction (raw-bean/Properties abstain; the attribute-answer
  answers from the attribute), and the Properties qualifier gate
  scoped to Map-INTERFACE descriptors (a concrete Map class is
  non-multiple — the retry runs unqualified) (pull 500).
- rev 18 (2027-01-01): round-10 — the attribute arm over an unsafe
  existing singleton ABSTAINS on the verdict (the attribute value is
  recorded as metadata; it cannot decide a match or a mismatch — the
  framework asks the live callback and never consults the attribute
  there), the empty-Optional paths include nested collection/map
  ambiguity, the Properties acceptance restricted to raw-type-
  compatible candidates, and the unqualified concrete-Map fallback
  pinned in the acceptance cells (pull 500).

## Context

The capture harness (`tools/capture`, entry point `CaptureMain`, and its
successors) is VERIFICATION TOOLING: it boots the application's own framework
on the application's own classpath and records binding evidence the adapter
consumes as captured fixtures. It is not the adapter fact pipeline — but its
evidence feeds the adapter's assertions, so a harness that mis-models the
framework poisons the evidence upstream.

The harness historically re-implemented framework semantics by hand: ~400
lines of generic-matching emulation (argument-compatible/wildcard-accepts/
factory-return resolution), a hand-rolled qualifier FQN set, a hand-rolled
CGLIB class walk, and a hand-rolled JSON escaper. PR #269's review loop spent
~18 rounds fixing divergences between that emulation and Spring 5.3.31's
actual behavior — invariant generic matching, nested exactness, wildcard
bounds, covariant arrays, raw rejection, overload ambiguity, CGLIB-erased
signatures — and every framework major (Spring 6 / Boot 3, jakarta,
`$$SpringCGLIB$$`) re-opens the whole surface. This is the same anti-pattern
DD-001 eliminated for Java name resolution: re-implementing an authority that
is already on the classpath.

The harness already runs on the application's classpath, so the framework's
own machinery is available at runtime with ZERO compile-time dependency —
reflective delegation preserves the reflection-only contract.

## Terminology

- **Delegation-first** — for any semantic the framework owns and exposes, the
  framework's own API is the primary authority; hand-rolled emulation requires
  explicit justification in the implementing slice's plan before it is
  written.
- **Non-initialization invariant** — the pin is PRE-call, never a post-call
  check: initialization cannot be undone mid-capture. The harness uses the
  non-initializing lookup forms (Spring 5.3.31: `getType(beanName,
  allowFactoryInit=false)`, public on `ConfigurableBeanFactory`) and ABSTAINS
  BEFORE calling any API that could initialize a lazy bean; an API that
  cannot be queried without initialization abstains. Six 5.3.31 facts
  shape the pre-call conditions:
  - **Local ownership first** (`containsLocalBean(name)`, public on
    `HierarchicalBeanFactory`): with no local singleton or bean
    definition, the FRAMEWORK call itself delegates to
    `parentBeanFactory.getType(name)` — the ONE-ARG overload, which
    enables FactoryBean initialization (that is Spring's behavior, the
    hazard; it is not the harness's act). The harness therefore never
    relies on that fall-through: the ownership check itself uses the
    NON-DEREFERENCE name (the `&`-stripped transformed name):
    `containsLocalBean` on a dereference name calls `isFactoryBean`
    (verified 5.3.31), which is dereference-sensitive and can run the
    unguarded factory-method chain — the chain validation below
    therefore precedes ANY dereference-sensitive call. A non-local
    name is RE-ISSUED BY THE HARNESS to the OWNING factory with the
    non-initializing flag preserved (`getType(name, false)` on the
    owning factory's `ConfigurableBeanFactory` surface); where the
    owning factory does not expose the non-initializing form, the
    harness abstains and records a limitation.
  - **The public `isTypeMatch(name, ResolvableType)` is not made safe by
    a prior non-initializing `getType`** — and the guard is
    FactoryBean-scoped, because the hazard is specific to FactoryBean
    product resolution. In 5.3.31 `getTypeForFactoryBean` checks the
    bean definition's `FactoryBean.OBJECT_TYPE_ATTRIBUTE` FIRST and
    returns it without initialization — but only when the attribute's
    VALUE is a Spring-recognized type (a `ResolvableType` other than
    `ResolvableType.NONE`, or a `Class`; a `NONE` or unrecognized
    value falls through, verified `getTypeForFactoryBeanFromAttributes`);
    only when no recognized value is present does it attempt
    initialization — and the executed
    `AbstractAutowireCapableBeanFactory` override (inherited unchanged
    by `DefaultListableBeanFactory`) early-instantiates BOTH singleton
    and NON-singleton FactoryBeans (the
    `getSingletonFactoryBeanForTypeCheck` /
    `getNonSingletonFactoryBeanForTypeCheck` shortcut, falling back to
    the full `doGetBean(FACTORY_BEAN_PREFIX + beanName, ..., true)`
    creation; when a shortcut instance IS obtained the path returns
    via its `getObjectType()` and never consults the generic
    declaration). The callback axis: `getObjectType()` on an
    EXISTING singleton FactoryBean is arbitrary USER code. Over an
    existing singleton, BOTH `getType(name, false)` and `isTypeMatch`
    run the callback through AbstractBeanFactory's own inline
    singleton check (`getSingleton(beanName, false)` → the
    INSTANCE-based `getTypeForFactoryBean((FactoryBean)
    beanInstance)`) — BEFORE any attribute consult, and REGARDLESS of
    the `allowInit` flag (the attribute path is definition-based and
    documented "only called if there is no singleton instance
    registered already"; the AACBF shortcut runs only under
    `allowInit=true`). The user's callback can
    itself initialize any OTHER lazy bean; the pre-call condition
    therefore admits the delegated `getType(name, false)` and
    `isTypeMatch` calls over an existing FactoryBean singleton only
    where the existing instance's `getObjectType()` behavior is
    provably non-initializing — otherwise the harness records the
    definition's recognized `OBJECT_TYPE_ATTRIBUTE` value as
    METADATA without issuing the delegated lookup, and ABSTAINS on
    the type-match verdict (the framework over an existing singleton
    asks the live callback and never consults the attribute, so the
    attribute value cannot decide a match or a mismatch — a
    limitation record rides the abstention). A FactoryBean with NO existing singleton is the
    ordinary case: the delegated `getType(name, false)` is admitted
    (chain-validated — the attribute answers first, the AACBF
    shortcuts are gated off under `allowInit=false`, and the generic
    declaration answers before `NONE`, all without initialization).
    The generic
    declaration
    (`getFactoryBeanGeneric`) is the last non-initializing fallback of
    the `allowInit=false` path — after the instance-supplier branch
    (which itself answers via `getFactoryBeanGeneric`, earlier) and
    the factory-method-declaration branches
    (`getTypeForFactoryBeanFromMethod`, without initialization) — and
    the method's terminal fallback before `NONE`. A
    recognized attribute VALUE is therefore what makes `isTypeMatch`
    safe, and a `getType` result alone proves nothing. The pre-call discriminator
    is `isFactoryBean(name)` (public on `ConfigurableBeanFactory`;
    non-initializing for a LOCALLY-OWNED name — it predicts the bean
    class, and for a non-local name it delegates to the parent's own
    `isFactoryBean`, so the local-ownership condition is a
    precondition of the discriminator, and the chain validation below
    is a precondition of its prediction): where the bean IS a
    FactoryBean WITH an existing singleton,
    `isTypeMatch` is issued only where the existing instance's
    `getObjectType()` is provably non-initializing —
    otherwise the harness records the definition's recognized
    `OBJECT_TYPE_ATTRIBUTE` value as metadata without issuing the
    delegated call and ABSTAINS on the verdict (the attribute cannot
    decide a match or a mismatch; limitation record — the condition
    above); a FactoryBean with NO existing
    singleton admits the delegated `getType(name, false)`
    (chain-validated, non-initializing) and the attribute-scoped
    `isTypeMatch`; where it is an ORDINARY
    bean, the
    pre-call condition is local ownership plus a non-initializing
    `getType(name, false)` returning a non-FactoryBean class; where
    the factory identity cannot be established without initialization,
    the harness abstains. Every other case abstains and records a
    limitation.
  - **The nested factory-method chain shares the pin**: type prediction
    for a bean defined by an instance factory method resolves the
    factory bean's class through the ONE-ARG
    `getType(factoryBeanName)` (verified 5.3.31
    `getTypeForFactoryMethod`), which enables FactoryBean
    initialization — so `getType(name, false)`, `isFactoryBean(name)`,
    and `isTypeMatch` all inherit this hazard through their prediction
    paths. The FactoryBean attribute-miss path has its own nested
    link: a FactoryBean created by an instance factory method has its
    factory bean's type resolved through
    `determineTargetType(factoryBeanName, ...)` (verified 5.3.31
    `getTypeForFactoryBean` override) — the same chain class. The
    harness walks the merged definition's factory-bean
    chain and admits a lookup only when every link satisfies the
    pre-call conditions above; where any link's safety cannot be
    established, the harness abstains and records a limitation.
  - **`resolveDependency` instantiates the candidates it resolves —
    the selection call is itself an initialization
    hazard**: every arm that RETURNS a candidate instantiates it —
    eagerly in every arm, and in the stream arm too when the
    descriptor is ordered or the candidate is an existing singleton
    (`addCandidateEntry`); otherwise the stream arm's
    `resolveCandidate` fires at stream consumption — via
    `descriptor.resolveCandidate(name, type, beanFactory)` →
    `getBean` (verified 5.3.31 `DependencyDescriptor.resolveCandidate`)
    at four call sites in `doResolveDependency`'s resolution tree
    (`resolveMultipleBeans`, `addCandidateEntry`), covering BOTH the
    single-candidate arm AND the collection/array/map arm — so a LAZY
    candidate that wins the selection, or a lazy ELEMENT of a resolved
    collection, is initialized by the call itself. The provider arms —
    `ObjectFactory`/`ObjectProvider`, `javax.inject.Provider`, and the
    `@Lazy` resolution proxy — return WITHOUT instantiating (DLBF
    checks them before `doResolveDependency`); the `Optional` arm does
    NOT share that protection: `resolveDependency` dispatches on
    `Optional.class` BEFORE the lazy-proxy arm, so an `Optional<T>` at
    a `@Lazy` injection point runs the full nested resolution. The
    pre-call
    conditions above do not help because they guard type lookups, not
    the selection — and the hazard is not confined to the resolution
    step: the ENTIRE call graph is initialization-bearing, in this
    order — the suggested-value path runs FIRST, before any discovery
    (`getSuggestedValue` → `evaluateBeanDefinitionString` — the
    SpEL bean resolver calls `getBean` on referenced beans, with no
    candidate for the candidate-set guard to inspect, so no
    discovery-side guard can precede it); then
    `findAutowireCandidates` matches candidate types via the one-arg
    `getType(candidateName)` and the public `isTypeMatch` (both allow
    factory init — DISCOVERY initializes; the init is also allowed
    for a NON-eager descriptor whenever the name is a registered
    singleton — `allowEagerInit || containsSingleton(beanName)` — and
    the ancestor scan re-runs the parent's own eager scan); then an
    `Optional<T>` resolution resolves the nested dependency BEFORE
    constructing the Optional (`createOptionalDependency`); an
    EMPTY Optional arises from the no-candidates path OR from nested
    COLLECTION/MAP ambiguity (`Optional<Map<Integer, String>>` with
    two matching map beans and no tie-break winner: the nested
    descriptor is multiple, so the null-returning else branch runs →
    empty — emptiness is never proof that no candidates existed) —
    under ambiguity of a NON-multiple nested type the resolution
    THROWS
    `NoUniqueBeanDefinitionException` (the nested descriptor overrides
    `isRequired` but not `resolveNotUnique`), and it throws only AFTER
    existing-singleton candidates were eagerly resolved, so
    init-before-failure is real; the ambiguity→null→empty path exists
    for optional Collection/Map types, whether top-level or nested);
    and creating a NON-lazy
    candidate still initializes whatever that candidate's own
    dependencies are (a non-lazy prototype can require a lazy
    singleton in its constructor). The harness therefore uses
    the NON-INITIALIZING CANDIDACY path — `isAutowireCandidate(
    beanName, descriptor)` composed with the type axis, each under
    its own pre-call conditions — and calls `resolveDependency` only
    where the ENTIRE call graph (discovery, suggested-value
    evaluation, nested resolution, candidate creation including the
    candidates' own dependencies) is provably non-initializing; where
    that cannot be established, the harness abstains before the call
    and records a limitation.
  - **Candidacy is not SELECTION**: the composition establishes
    per-candidate candidacy, not the selected owner — when several
    candidates match, the framework breaks the tie inside
    `determineAutowireCandidate` (@Primary, then @Priority, then the
    dependency name; verified 5.3.31). The harness never hand-mirrors
    that tie-break (emulation, against the delegation-first rule):
    the SELECTED OWNER is delegated — under the same
    provable-non-initialization condition as `resolveDependency` —
    or abstains with a limitation. Where the tie-break's inputs
    cannot be observed without initialization, the harness records
    the candidacy evidence per candidate and abstains on the owner.
  - **`isAutowireCandidate(beanName, descriptor)` follows the same
    pin — and the same local-ownership requirement**: its internal
    type lookups are admitted only under the conditions above, else
    abstain — and two of them are INIT-ALLOWING forms that must be
    pre-conditions, not post-hoc: the singleton-without-definition
    arm builds its holder via the ONE-ARG `getType(beanName)` (which
    enables factory init), and the standard resolver's qualifier
    check falls back to `beanFactory.getType(beanName)` (same
    one-arg form) when the qualifier annotation is absent from the
    definition and factory-method metadata — so the check is
    admitted only where those branches cannot fire on a name whose
    factory init is unsafe. And for a non-local name whose parent is
    neither a
    `DefaultListableBeanFactory` nor a
    `ConfigurableListableBeanFactory`, it returns TRUE UNCHECKED
    (verified 5.3.31 — fabricating candidacy), so the candidacy check
    is admitted only for locally-owned names; non-local candidates
    abstain and record a limitation.
- **Vacuum-fallback** — where the framework API declines or is absent, the
  harness abstains (records the gap as a limitation), never fabricates; the
  textual/emulated ladder exists only as the degradation mode, mirroring
  DD-001's three-layer architecture.
- **Divergence pinning** — known divergences between the delegated API and
  the framework's injection behavior are probed, pinned as characterization
  cells, and never hidden.
- **Characterization re-pin** — an existing cell family re-asserted against
  delegated behavior (the H36–H86 family for Rule E).

## The design

### 1. Rule E generic matching delegates to the framework

The ~400-line emulation is replaced by reflective delegation, on two
Spring 5.3.31 paths used for what each actually covers:

- **The type axis** — `beanFactory.isTypeMatch(beanName,
  ResolvableType.forField/forMethodParameter/forConstructorParameter(...))`
  answers ONLY the type question. A `false` from it is AMBIGUOUS: in 5.3.31
  `AbstractBeanFactory.isTypeMatch` returns false both for a confirmed
  mismatch and for a type it cannot yet determine (`predictBeanType`
  returning null, or a non-initializing `getTypeForFactoryBean` resolving
  to null). The harness therefore determines the type non-initializing
  FIRST (`getType(beanName, allowFactoryInit=false)`, a public 5.3.31
  variant, under the non-initialization invariant's pre-call conditions —
  local ownership first, then the `isFactoryBean(name)` discriminator:
  over an EXISTING FactoryBean singleton, the condition (a provably
  non-initializing existing singleton's `getObjectType()` admits the
  delegated call; otherwise the recognized
  `OBJECT_TYPE_ATTRIBUTE` value is recorded as metadata, the verdict
  ABSTAINS, and a limitation is recorded) gates any product-type
  `isTypeMatch` or `getType(name, false)` call; a FactoryBean with NO
  existing singleton admits the delegated `getType(name, false)`
  (chain-validated, non-initializing); the ordinary-bean condition
  otherwise): where the type IS determinable, a `false` is a
  confirmed
  mismatch and rejects — EXCEPT the divergences autowiring's fallback
  match may still accept: `isTypeMatch` is stricter than autowiring,
  which retries a fallback match (`descriptor.forFallbackMatch()` in
  5.3.31 `findAutowireCandidates`) that accepts beans with
  unresolvable generics (so a raw bean Spring actually injects would
  otherwise be recorded as a false mismatch) AND, in the same
  fallback pass, accepts a bean whose type resolves exactly to
  `java.util.Properties` for a descriptor whose declared type the
  candidate satisfies at RAW type (discovery restricts candidates to
  the required raw type BEFORE the fallback — a `Properties` bean
  cannot satisfy a declared `LinkedHashMap<String, String>`, only a
  supertype it implements: `Map`, `Hashtable`, `Properties`)
  despite its formal `Map<Object, Object>` type (verified 5.3.31
  `GenericTypeAwareAutowireCandidateResolver` — "pragmatically also
  java.util.Properties to any Map"; the acceptance is gated to the
  fallback pass AND, for a Map-INTERFACE descriptor, to a qualifier —
  the retry runs only when the descriptor is non-multiple or
  `hasQualifier(descriptor)`, and a Map-interface descriptor is
  always multiple, so a qualifier is required there; a descriptor
  whose declared type is a CONCRETE Map implementation class
  (`Properties`, `Hashtable`, ...) is NOT multiple, so the fallback
  retry runs without a qualifier there); each divergence abstains and
  records a limitation unless the selection outcome can be established
  without initialization (the acceptance cells' raw-bean-strictness
  pin, extended to the Properties shape).
  Where the type is NOT determinable without
  initialization, the harness abstains and records a limitation — a
  rejection is never recorded on an undeterminable type.
- **The selection axis (candidate + qualifier + generics together)** —
  `AutowireCapableBeanFactory.resolveDependency(DependencyDescriptor, ...)`,
  the call the framework's own autowiring makes, carries the FULL
  selection. Candidacy and qualifiers are SEPARATE from `isTypeMatch`:
  a bean can match the requested type while not being an autowire
  candidate or while its qualifier differs — `isTypeMatch` takes no
  `DependencyDescriptor` and checks neither. The non-initializing
  candidate/qualifier check is
  `isAutowireCandidate(beanName, descriptor)` (public on
  `ConfigurableListableBeanFactory`), which routes through
  `getAutowireCandidateResolver().isAutowireCandidate(holder,
  descriptor)` — where Spring applies the qualifier checks; where that
  path's own type lookup could initialize a FactoryBean, the
  non-initialization invariant (above) abstains pre-call. And because
  `resolveDependency`'s ENTIRE call graph is initialization-bearing
  (the invariant's resolveDependency bullet — discovery,
  suggested-value evaluation, nested resolution, candidate creation),
  it is used only under the provable-non-initialization condition
  stated there; otherwise the `isAutowireCandidate` + type-axis
  composition — each under its own pre-call conditions, and the
  candidacy check only for locally-owned names — is the
  non-initializing CANDIDACY path: per-candidate evidence, with the
  SELECTED OWNER delegated under the same condition or abstaining
  with a limitation (the invariant's candidacy-vs-selection bullet).

Both paths are version-proof: Spring's own semantics answer Spring's
own questions.

### 2. Qualifier and @Value detection delegates to the resolver's selection

The hand-rolled FQN set and one-meta-level walk are replaced by the
application's own `AutowireCandidateResolver` — through its public
5.3.31 contract, not its classification: the interface has NO public
`isQualifier` (it is `protected` on the standard
`QualifierAnnotationAutowireCandidateResolver`), so the harness
delegates the SELECTION — `isAutowireCandidate(beanName, descriptor)`
applies the resolver's qualifier checks internally via the
descriptor — and the resolver's public `getSuggestedValue(descriptor)`
answers @Value. Custom-resolver-registered qualifier types surface
through the delegated selection's outcome; where the resolver is
opaque (its qualifier decision cannot be observed without executing
the selection), the harness abstains and records a limitation — the
qualifier set is never re-derived by hand.

### 3. The CGLIB/user-class walk wraps the framework's getUserClass

`sourceClass`/`isGeneratedName` are replaced by reflective
`ClassUtils.getUserClass(Class)` — as the base of a WRAPPED walk, not a
bare call. In 5.3.31 `getUserClass` unwraps exactly ONE superclass and
classifies by `name.contains("$$")`, so a bare call can stop early on
successive generated layers and misclassifies a legal user class named
with `$$` (returning its superclass as evidence). The harness wraps it:
loop while the class is generated (successive CGLIB layers); guard
legal `$$`-named user classes against the known generated markers
before classifying; and ABSTAIN on ambiguity rather than return an
intermediate generated class or a user class's superclass.

### 4. The JSON envelope delegates to Jackson when present

The hand-rolled `jsonString` escaper is replaced by Jackson `ObjectMapper`
when it is on the application classpath (virtually always, for a Boot app),
with the hand-rolled path retained as the fallback for non-Boot Spring apps.

### 5. Deliberately NOT delegated — the two boundaries

- **Injection-point enumeration stays ours.** Spring's `InjectionMetadata`
  cache is post-processor-internal; our enumeration is doctrine-bearing
  (declared-only, static-skip, abstention rules). The boundary is documented,
  not breached.
- **FactoryBean product activeness stays ours** (#287). No public API exists
  (`factoryBeanObjectCache` is internal); the non-instantiating observation
  is our own extension, with the absent-factory case already fixed by #269.
  Spring Data repository identity already flows through the framework's own
  `getType`.

### 6. The Quarkus/ArC harness is born delegation-first (#298)

The same doctrine applies day one — with a stronger starting position,
because CDI's key surfaces are public standard APIs:

- Typesafe resolution / generics / qualifier matching →
  `BeanManager.getBeans(Type, Annotation...)` / `Instance.select(
  TypeLiteral, qualifiers)` (on `jakarta.enterprise.inject.Instance`;
  `InstanceHandle` itself exposes only get/getBean/destroy/close —
  handles come via the returned `Instance`'s `getHandle()`/`handles()`)
  — ArC's own candidate discovery. Candidates are NOT the final
  selection: the set can contain an ordinary bean and an enabled
  alternative that CDI would select, so `BeanManager.resolve(Set<Bean<?>>)`
  applies the ambiguity/alternative rules before a selected owner is
  recorded; an empty result or an ambiguous resolution
  (`AmbiguousResolutionException`) abstains and records a limitation.
- Injection-point metadata → `jakarta.enterprise.inject.spi.InjectionPoint`
  (a PUBLIC standard API, unlike Spring's internal cache).
- Build-time vs runtime split → ArC resolves beans at build time
  (augmentation); the harness accounts for the split, uses Jandex for static
  indexing (never text parsing — the javac precedent), and boots via
  `@QuarkusTest` / dev-mode `Arc.container()` where a live container is
  required.

### 7. Ordering, owner identity, and the capture-side residuals

Delegation makes the framework's ordering the harness's ordering (#389's
definition-level type-match cache question becomes observable-by-delegation
or abstains). The assignable-raw walk carries owner identity through the
delegated call's answer. Where a delegated answer cannot distinguish a case
the harness must record, the harness abstains and marks — the
incomplete-evidence-visible rule, not silent approximation.

### 8. Slice sizing (the XL-must-split ruling)

The lane lands as S/M slices, none above the PR ceiling — the owner's
XL-must-split ruling for #297. The slice sequence and its dependency
ordering are process artifacts under conventions-001's content rules:
they live with the landing vehicle (#304) and the slice plans, not in
this document.

## Non-goals

- The adapter fact pipeline and its resolution machinery (DD-001's lane,
  binding-001/002, admission-001/002, producer-001).
- Injection-point enumeration (stays ours by design, §5).
- A public API for FactoryBean product activeness (none exists; #287 stays
  ours).
- Modifying the framework's classes or requiring a compile-time dependency
  on the framework — the reflection-only contract holds.

## Interfaces

- **Consumed**: the application's `AutowireCapableBeanFactory`,
  `AutowireCandidateResolver`, `ConfigurableListableBeanFactory`,
  `ClassUtils`, Jackson `ObjectMapper` (when present); ArC's
  `BeanManager`, `Instance`/`InstanceHandle`, `InjectionPoint`, Jandex.
- **Exposed**: the captured-evidence JSON envelope (unchanged shape — the
  Jackson swap is internal), the per-capture limitation records (abstention
  visibility), the boundary-cell scaffolding every delegated call is pinned
  against (flag-on/flag-off arms), and the version-proof probe receipts.
- **Boundary**: the harness's evidence feeds the adapter's captured
  fixtures; a harness abstention means the fixture records the limitation —
  the adapter never reads a fabricated evidence row.

## Alternatives considered

- **Keep patching the emulation per review round**: rejected — the #269
  receipts; the residual ledger grows every round and every framework major
  re-opens it.
- **Compile-time dependency on the framework**: rejected — breaks the
  reflection-only contract and pins the harness to one framework version at
  build time.
- **Delegate injection-point enumeration**: rejected — Spring's cache is
  post-processor-internal and our enumeration is doctrine-bearing.
- **Silent vacuum behavior (record nothing when the API declines)**:
  rejected — the empty-relaxation class (DD-002's probed finding);
  blindness records a limitation.
- **One XL implementation PR**: rejected — the owner's XL-must-split
  ruling; the slice sizing in §8.

## Requirements

Derived from the design, as consequences:

1. Every delegated lookup is guarded PRE-call by the non-initialization
   invariant: non-initializing lookup forms are used, and APIs that
   cannot be queried without initializing a lazy bean abstain — no
   post-call check exists to undo initialization.
2. Where the framework API declines or is absent, the harness records a
   limitation — never fabricates evidence.
3. Known divergences between delegated answers and injection behavior are
   probed and pinned as characterization cells.
4. Every flag-on/flag-off arm of the boundary scaffolding carries a cell.
5. The two non-delegated boundaries (§5) are documented in the harness
   code's boundary comments and never breached without an owner ruling.
6. The Quarkus harness adopts this doctrine at its first line — delegation
   is its day-one design constraint, not a retrofit.
7. A Spring 6 / Boot 3 (jakarta, `$$SpringCGLIB$$`) probe run demonstrates
   the version-proof property before the lane closes.
8. Each slice lands S/M-sized under the PR ceiling, plan-first, DD-grounded.

## Acceptance cells

Rule E's H36–H86 family re-pinned as characterization of delegated behavior;
the divergence pins (isTypeMatch raw-bean strictness and the
Properties-to-Map fallback acceptance — qualifier-gated for
Map-interface descriptors, and UNGATED for concrete-Map-class
descriptors (e.g. `Hashtable<String, String>`) which are
non-multiple — raw-type-compatible candidates only, a `Properties`
bean cannot satisfy a declared `LinkedHashMap<String, String>` —
vs the autowiring path — the abstention direction; the
attribute-metadata-record-and-abstention over existing FactoryBean
singletons whose callback is not provably non-initializing
— the abstention direction); the non-initialization pin's positive and
negative arms; the vacuum-fallback abstention records; the qualifier
custom-resolver cell; the CGLIB `getUserClass` walk including #391's
Object-reached corpus cell; the Jackson envelope equivalence cells
(Boot-present and fallback arms); the Spring 6/Boot 3 probe receipts. Each
slice's plan enumerates its cells with the failure mode named; probe
receipts cite the pinned framework versions.

## Open questions

None — the design's decisions are complete; only the DRAFT→ACCEPTED
status itself awaits the owner's ruling.

## Residuals

- Custom `AutowireCandidateResolver` qualifier classification is
  unobservable without executing the selection (no public contract,
  §2) — abstains with a limitation.
- Legal `$$`-named user classes are inherently ambiguous against the
  generated markers (§3) — abstains on ambiguity.
- Parent-factory chains where an owning factory does not expose the
  non-initializing `getType` form (§1, the non-initialization
  invariant) — abstains with a limitation.
- Non-local candidates whose owning parent is neither a
  `DefaultListableBeanFactory` nor a `ConfigurableListableBeanFactory`
  (the unchecked-TRUE `isAutowireCandidate` arm) — abstains with a
  limitation.
- The SELECTED OWNER where the framework's tie-break inputs
  (@Primary/@Priority/name) cannot be observed without initialization,
  or the resolveDependency call graph is not provably
  non-initializing — per-candidate candidacy evidence is recorded and
  the owner abstains with a limitation (the candidacy-vs-selection
  bullet).
- Delegated type lookups over an EXISTING application FactoryBean
  singleton whose `getObjectType()` is not provably non-initializing
  — the definition's recognized `OBJECT_TYPE_ATTRIBUTE` value is
  recorded as metadata, and the type-match verdict ABSTAINS with a
  limitation (the attribute cannot decide a match or a mismatch; the
  callback axis, §1).
- The `isTypeMatch`-vs-autowiring divergences (raw/unresolvable
  generics; the `Properties`-to-Map fallback acceptance,
  raw-type-compatible candidates) where
  the selection outcome cannot be established without initialization
  — abstains with a limitation (§1).

## Budget, gates

- Budget: each slice lands S/M-sized under the PR ceiling
  (XL-must-split, §8); measured overages follow the lane's receipted
  ~10% convention.
- Gates: the repo's mandatory trio — `make adapter-test` (zero
  failures), `make java-lint` (zero findings), `make adapter-coverage`
  (85% line floor) — which carry the capture-harness lanes (S1 smoke,
  BootAndCandidate, BindingRules, GenericMatcher, FactoryProduct,
  Assembly).
- Stop condition: zero failures, zero findings, floor met, and the
  Spring 6/Boot 3 probe receipts in hand (Requirement 7).
