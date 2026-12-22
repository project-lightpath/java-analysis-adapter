# PLAN-373 — S3 — Capture rebuild: binding pass, Rules A–D + constructor selection (#308)

Issue: project-lightpath/java-analysis-adapter#373 (parent #308).
Branch: `rebuild-308-s3`, cut off `origin/main` @ a74a7c42 (S2, PR #378).
Receipt corpus: closed PR #315's tree (`split-258-capture-harness`, worktree
`../jaa-258`) — SEMANTICS and thread receipts only, no code copied wholesale;
the rebuilt harness files are restructured onto S2's `ContainerSurface` /
`CandidateScanner` surface.

## Scope (from the issue body — the binding spec)

`BindingScanner` (loop-2): injection-point discovery (fields, setters with
JavaBeans decapitalization, constructors; static members abstain; inherited
superclass points abstain; bridge/synthetic methods excluded), Rules A–D,
the F3 ambiguous-candidate-set abstention, `chooseConstructor`,
`bindingOwnerType`, the shape guards (`isBindableShape`), and the interim
Rule E seam (`GenericQualifierMatcher.compatible`). Out: Rule E's real
matching (S4), factory-product activeness/observability + the
partial-observation guard (S5), envelope/loader round-trip (S6).

## Verified preflight facts (code-grounded)

- S2's `CandidateScanner.scan` loop already computes everything loop-2
  needs per scanned bean: merged definition, source identity, producer
  identity, template-ness, `instantiated` (containsSingleton &&
  !isNullBean). The S2 lane has ZERO cells that would change verdict when
  bindings start emitting: its `h17`/`h20` resolvedBindings==0 assertions
  are "boundary documentation legs" whose fixtures carry NO injection
  points (AccountService has no members, no deps), so they stay green.
- The mini container already models every binding-pass surface the corpus
  used: `getBeanNamesForType(Class, boolean, boolean)` (non-initializing
  honored), `getDependenciesForBean`, `containsBeanDefinition`,
  `getMergedBeanDefinition` (parent property values + inherited factory
  methods survive), `isAutowireCandidate`, `hasConstructorArgumentValues`,
  `getPropertyValues().contains`, `getInstanceSupplier`,
  `isLazyInit`, `isAbstract`. No new mini knobs are needed.
- The stub tree lacks `org.springframework.beans.factory.ObjectProvider`
  — h97c's fixture source references it, so an additive stub is required
  (interface extending the existing `ObjectFactory` stub, mirroring Spring
  5.3.31's `ObjectProvider<T> extends ObjectFactory<T>`).
- `CaptureLaneSupport.Fixture` already carries every registration mode the
  S3 cells use (bean/producer/staticProducer/notInstantiated/prototype/
  definitionLess/nonAutowireCandidate/supplierBean/configuredCtorArgBean/
  explicitPropertyBean/parentPropertyBean/proxied). `harnessSource` is
  varargs — a fourth and fifth file slot in free.
- Old corpus semantics (PR #315's `SpringBindingMetadataCapture`, loop-2):
  `collectBindings` gathers points first, then applies Rule B group-by;
  Rule A abstains the WHOLE constructor when factoryMethod != null OR the
  merged definition reports an instance supplier; constructor selection
  (`chooseConstructor`) returns the sole `@Autowired` candidate ONLY when
  public (a non-public marked candidate abstains, never substitutes), else
  the single public constructor only when it is the class's ONLY declared
  constructor; >1 `@Autowired` candidates abstain; configured constructor
  argument values (merged definition) abstain the whole constructor; the
  Rule F v2 no-arg-sibling ambiguity abstains the marked constructor when
  ANY no-arg constructor exists; the generic/raw parameter-array mismatch
  (inner-class constructors) skips; setter points abstain when an EXPLICIT
  property value (merged, JavaBeans-decapitalized name) exists;
  `emitBinding` requires `isBindableShape`, a singleton type-match∩edges
  intersection, `containsBeanDefinition`, singleton+instantiated+non-NullBean
  bound target, and `isAutowireCandidate`; rows carry the SHA-256 digest id,
  dot-spelled owner/type, `<init>` members, parameterIndex, selected/active
  true, `selectionReason`; identical rows COALESCE.
- Binding-row field spellings (loader contract, PLAN-258 D2): `id`,
  `injectionOwner`, `injectionMember`, `injectionType`, `parameterIndex`,
  `candidateId`, `selected`, `active`, `selectionReason`.

## Design

### Harness files (default package, Java 8, reflection-only)

- `BindingScanner.java` (NEW, S3-owned) — loop-2 over the ACTIVE scanned
  beans. Input: `CandidateScanner.ScanResult` (see below) so loop-2 NEVER
  re-classifies a bean (no second merge path — the #315 sweep-close class).
  For each active bean: `ownerType = bindingOwnerType(factory, name, type,
  effectiveDefinition, packages)` — the PRODUCT type for factory-method
  beans, else `CandidateScanner.resolveSourceType` BY IMPORT (widened
  private→package-private, visibility-only receipt; never a second
  implementation), falling back to the observed type on failure. Then
  `collectBindings` (Rules A–D + discovery, corpus semantics above) and
  `emitBinding` (F3 + shape guards + target checks + the interim Rule E
  seam). Rows coalesce through a `LinkedHashSet`.
- `GenericQualifierMatcher.java` (NEW, seam body owned by S4) —
  `static boolean compatible(Object factory, String bound, Object
  boundMergedDefinition, Type declaredGenericType)`. INTERIM semantics at
  this boundary: a raw/erased `Class` member reads TRUE (S3's emitting
  cells bind raw members); a `ParameterizedType` or `TypeVariable` member
  reads FALSE (abstained — compatibility cannot be established without the
  matcher; always the safe direction). S4-PR1 replaces the body and MUST
  re-run this lane (the issue's acceptance names the provider-guard cells'
  discriminating environment).
- `CandidateScanner.java` (S2-owned, ADDITIVE with receipt) — the `scan`
  loop body moves VERBATIM into `static ScanResult scanDetailed(Object
  factory, Set<String> packages)`; `scan(...)` becomes
  `scanDetailed(...).rows()`. `ScanResult` (package-private static nested
  class) carries `List<String> rows` plus `List<Object[]> activeBeans`
  (`{name, productType, identityDefinition}` — the beans that passed every
  loop-1 gate AND read instantiated non-NullBean). Behavior-identical: the
  S2 lane must stay green untouched (zero-edit rule). `resolveSourceType`
  widens private→package-private for `bindingOwnerType`'s import.
- `CaptureMain.java` (S2-owned, one hunk with receipt) — `envelope`
  gains the bindings list parameter and serializes
  `BindingScanner.scan(factory, packages, candidatesResult)` output;
  the compile recipe javadoc names all five files.

### S5 stacking boundary (declared abstention, receipted)

A factory-shaped BOUND target (definition class assignable to
`FactoryBean`, a producer whose declared return is assignable, or a
registered singleton implementing `FactoryBean`) ABSTAINS its binding at
this boundary — the product's activeness/observability rule is S5's slice,
and S2 already abstains these beans' candidates rows. No S3 cell covers
factory-shaped targets; safe direction. S5 replaces the abstention with
the scoped observability rule and re-runs this lane.

### Lane (`BindingRulesLaneTest`, S3-owned; `CaptureLaneSupport` untouched)

New test class in the same package, `@TempDir`-based, using
`CaptureLaneSupport.Fixture.harnessSource(...)` with the FIVE harness
files. Local `onlyBinding`/`bindingRows` helpers mirror the S2 lane's
candidate lookups. The S2 lane is NOT edited (zero-edit rule holds: its
resolvedBindings assertions stay green per preflight).

### Stubs (S1-owned tree, additive only)

- `org/springframework/beans/factory/ObjectProvider.java` — `public
  interface ObjectProvider<T> extends ObjectFactory<T>` (Spring 5.3.31
  shape), no members beyond the interface.

## Cells (38 issue-named + 6 binding legs = 44)

Member naming/shape: `h4FieldInjectionMemberIsFieldNameWithoutIndex`,
`h5SetterInjectionMemberIsMethodName`,
`h6AmbiguousTypeMatchAbstains`, `h7ProviderParameterAbstains`,
`h8CollectionParameterAbstains`, `h9GenericParameterTypeIsErased`,
`h14NestedOwnerIsDotSpelled`, `h31StaticMembersAbstain`,
`h96BridgeMethodsExcluded`, `h97ObjectFactoryPointsAbstain`,
`h97bJakartaProviderPointsAbstain`,
`h97cObjectProviderPointsAbstain` (NEW — the unpinned FQCN guard,
mirroring h97b's typed-provider discrimination),
`h79OptionalInjectionPointsAbstain`,
`h83ApplicationOptionalTypeStaysEligible`,
`h92LazyInjectionPointsAbstain`.
Rules C/D filters: `h13DependsOnEdgeIsNotSelectionEvidence`,
`h18InheritedSuperclassInjectionPointAbstains`,
`h19ResourceAnnotatedMemberAbstains`, `h24TwoSameTypeMembersAbstain`,
`h25DefinitionLessSingletonTargetAbstains`,
`h32LoopTwoOwnerIsTheProductNotTheConfig`,
`h34NonAutowireCandidateAbstains`, `h35QualifiedMembersAbstain`,
`h82ValueAnnotatedPointsAbstain`.
Constructor selection / Rule A: `h23FactoryProductConstructorAbstainsFieldEmits`,
`h60OptionalConstructorSkipAbstains`,
`h60bOptionalConstructorUnidentifiableAbstains`,
`h69NonPublicNoArgFallbackAbstains`,
`h74MultipleAutowiredConstructorsAbstain`,
`h74bAutowiredNonPublicConstructorAbstainsNotSubstitutes`,
`h74cUnannotatedMixedVisibilityAbstains`,
`h81SupplierCreatedConstructorAbstains`.
Configured values (merged-definition reads): `h84ConfiguredConstructorArgumentsAbstain`,
`h85ExplicitPropertyValueOverridesSetter`,
`h86ComposedValueAnnotationAbstains`,
`h87ParentPropertyValueSurvivesMerge`,
`h88JavaBeansDecapitalizationForExplicitProperty`,
`h91LowercaseSetterNameExplicitProperty`.
Binding legs of S2-owned cells (named legs, this lane):
`h17bLazyTargetBindingAbstains`, `h20bPrototypeTargetBindingAbstains`,
`h22bFrameworkBeanBindingIsEmittedInert`, `h52bProducerIdentityBindingEmits`,
`h53bEnhancedConfigBeanBindingsSurvive`, `h56bRuntimeOutsideBindingEmits`.

### Fixture notes (lettered-generation receipts preserved)

- `h96`: `Setter<T extends Repo>` (bounded T — unbounded erases to Object
  and pins nothing), member-level assertions (which member emitted).
- `h97`/`h97b`/`h97c`: typed wrapper implementation beans
  (`ObjectFactory<Repo>` / jakarta `Provider<Repo>` /
  `ObjectProvider<Repo>`) + the `other` field leg. PIN-NOTHING-AT-S3
  receipt: the abstained members are PARAMETERIZED, so the interim seam
  abstains them regardless of the FQCN guard; the cells pin the seam
  boundary itself and their discrimination is restored by S4 (whose
  acceptance MUST re-run this lane and fail if any provider FQCN guard is
  removed). The `other` legs and the typed beans keep the fixtures
  discriminating-ready.
- `h74b`/`h74c`: mixed-visibility fixtures exactly as the corpus
  (AutowiredAnnotationBeanPostProcessor / ordinary-registration shapes).
- `h87`: parent-property merge through `getMergedBeanDefinition`.
- `h88`: `URLParser`-style decapitalization probed, not assumed.

### Boundary adjustments vs the corpus (receipt-linked)

- `h9`: the corpus fixture's parameterized member + raw bean abstained
  through Rule E's raw-instantiation rule; at THIS boundary the interim
  seam abstains the parameterized member directly — same verdict, the
  cell's comment cites the seam and S4's restoration.
- No corpus cell for the partial-observation guard, factory-target
  bindings, or envelope round-trip is carried here (S5/S6).

## Ownership contracts honored

- `BindingScanner.java`, `bindingOwnerType`, `chooseConstructor`,
  `BindingRulesLaneTest` are S3's; S5 reuses `bindingOwnerType` by IMPORT.
- Rule E verification lives in `GenericQualifierMatcher` (S4-owned body,
  S3-introduced seam); `emitBinding` calls it but owns nothing inside.
- Configured constructor arguments and property values read the MERGED
  definition through `ContainerSurface.mergedDefinition` — never a second
  merge path.
- The D2/F5 most-specific repository-interface refinement (S2 CodeRabbit
  thread 5009793615) is an OPEN OWNER CALL: the multi-interface abstention
  is kept as receipted; the refinement stays tracked under parent #308.

## TDD sequencing and gates

- RED_373: `BindingRulesLaneTest` (44 cells) + the `ObjectProvider` stub,
  committed with `BindingScanner.java`/`GenericQualifierMatcher.java`
  ABSENT — every cell fails at the missing-harness boundary
  (`source must exist:`), like S2's RED.
- GREEN_373: the two new harness files + the `CaptureMain` envelope hunk +
  the `CandidateScanner.scanDetailed` extraction (one commit; the S2-hunk
  receipts are in the commit message).
- REFACTOR_373: only if needed.
- EVIDENCE_373: `make adapter-test` (zero failures), `make java-lint`
  (zero findings); PMD does not analyze `tools/capture` (S2-verified).
  Gates after every item. LOC budget ≤2k; the two-PR fallback
  (discovery+rules, then constructor selection) applies if exceeded.
- Pre-push adversarial review per kubernaut topology (area fan-out +
  chained synthesis) over the cumulative diff; ONE CodeRabbit full-review
  round on the PR; never re-review the same head; owner merges.

## Receipts (filled as the slice lands)

- (pending)
