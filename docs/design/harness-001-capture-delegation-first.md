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
  extension, and the #269 receipts, ahead of the lane's slices.

## Context

The capture harness (`tools/capture`, SpringBindingMetadataCapture and its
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
- **Non-initialization invariant** — no delegated call may initialize a lazy
  bean. The TYPE_LOOKUP_INITIALIZED-style pin guards every delegated lookup;
  an API that cannot be queried without initialization abstains.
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

The ~400-line emulation is replaced by reflective
`beanFactory.isTypeMatch(beanName, ResolvableType.forField/forMethodParameter/
forConstructorParameter(...))`, with `AutowireCapableBeanFactory.resolveDependency
(DependencyDescriptor, ...)` as the stronger variant for the framework's
actual selection. One delegated call subsumes Rules C (autowire-candidate),
D (qualifier), and E (generics). This is version-proof: Spring's own
semantics answer Spring's own questions.

### 2. Qualifier and @Value detection delegates to the resolver

The hand-rolled FQN set and one-meta-level walk are replaced by the
application's own `AutowireCandidateResolver`
(`beanFactory.getAutowireCandidateResolver()`): `isQualifier(annotationType)`
and `getSuggestedValue(descriptor)` are the framework's answers, including
custom-resolver-registered qualifier types (a declared residual today).

### 3. The CGLIB/user-class walk delegates to the framework

`sourceClass`/`isGeneratedName` are replaced by reflective
`ClassUtils.getUserClass(Class)` — the framework's own CGLIB-marker walk,
updated per version by the framework itself.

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
  `BeanManager.getBeans(Type, Qualifiers...)` / `InstanceHandle.select(
  TypeLiteral, qualifiers)` — ArC's own candidate resolution.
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

### 8. Slice shape (the XL-must-split ruling)

The lane lands as S/M slices, none above the PR ceiling: S1 the doctrine
foundation (the non-initialization pin, the vacuum-fallback abstention
channel, the flag-on/flag-off boundary-cell scaffolding); S2 the Rule E
delegation core; S3 the H36–H86 characterization re-pin plus the
known-divergence pins; S4 qualifier/@Value; S5 the CGLIB walk (#391's
Object-walk corpus cell rides here); S6 the Jackson envelope; S7 the
Spring 6/Boot 3 version-proof probe run and close-out. S4/S5/S6 are
independent after S1; S2→S3 are serial; S7 closes.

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
  `AutowireCandidateResolver`, `ClassUtils`, Jackson `ObjectMapper` (when
  present); ArC's `BeanManager`, `InstanceHandle`, `InjectionPoint`, Jandex.
- **Exposed**: the captured-evidence JSON envelope (unchanged shape — the
  S6 swap is internal), the per-capture limitation records (abstention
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
  ruling; the 7-slice shape above.

## Requirements

Derived from the design, as consequences:

1. Every delegated call is verified against the non-initialization pin;
   APIs that cannot be queried without initialization abstain.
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
the divergence pins (isTypeMatch raw-bean strictness vs the autowiring path
— the abstention direction); the non-initialization pin's positive and
negative arms; the vacuum-fallback abstention records; the qualifier
custom-resolver cell; the CGLIB `getUserClass` walk including #391's
Object-reached corpus cell; the Jackson envelope equivalence cells
(Boot-present and fallback arms); the Spring 6/Boot 3 probe receipts. Each
slice's plan enumerates its cells with the failure mode named; probe
receipts cite the pinned framework versions.
