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
  For each active bean: `ownerType = bindingOwnerType(factory, name,
  runtimeType, effectiveDefinition, packages)` — the RUNTIME
  `getType(name, FALSE)` type is the owner for factory-method beans (the
  corpus semantics: member discovery reflects the runtime product class,
  never the declared producer identity, so the h56b shape keeps the
  runtime class); otherwise `CandidateScanner.resolveSourceType` BY IMPORT
  (widened private→package-private, visibility-only receipt; never a
  second implementation), falling back to the observed type on failure.
  `instantiated` is IMPLICIT in activeBeans membership — never re-probed.
  When the `@Autowired` annotation class is absent (tryLoad null) the
  whole binding pass abstains (the corpus safety valve; keeps S2's
  factoryBean/proxied-shaped fixtures inert). Then
  `collectBindings` (Rules A–D + discovery, corpus semantics above) and
  `emitBinding` (F3 + shape guards + target checks + the interim Rule E
  seam). Rows coalesce through a `LinkedHashSet`.
- `GenericQualifierMatcher.java` (NEW, seam body owned by S4) —
  `static boolean compatible(Object factory, String bound, Object
  boundMergedDefinition, Type declaredGenericType)`. INTERIM semantics at
  this boundary: a raw/erased `Class` member reads TRUE (S3's emitting
  cells bind raw members); a `ParameterizedType` member reads FALSE
  (abstained — compatibility cannot be established without the matcher;
  always the safe direction). The BARE `TypeVariable` member abstention is
  a member-SHAPE rule pinned in `BindingScanner.emitBinding` itself
  (corpus line 2270), NOT in the seam body — S4's replacement must not be
  able to drop it. S4's Rule E body imports
  `CandidateScanner.factoryMethodGenericReturnType` and the
  `AMBIGUOUS_FACTORY_RETURN` marker (both widened private→package-private,
  same visibility-only receipt class as `resolveSourceType`) rather than
  re-implementing the factory-return resolver. S4-PR1 replaces the body and
  MUST re-run this lane (the issue's acceptance names the provider-guard
  cells' discriminating environment).
- `CandidateScanner.java` (S2-owned, ADDITIVE with receipt) — the `scan`
  loop body moves into `static ScanResult scanDetailed(Object factory,
  Set<String> packages)` (behavior-identical, plus the additive
  activeBeans record); `scan(...)` becomes `scanDetailed(...).rows()`.
  `ScanResult` (package-private static nested class) carries
  `List<String> rows` plus `List<Object[]> activeBeans` — each row
  `{name, runtimeType, productType, identityDefinition}`:
  `runtimeType` is the `getType(name, FALSE)` class (the
  `bindingOwnerType` input and the S5 count-pass key),
  `productType` the loop-1 producer/source identity (candidate identity),
  `identityDefinition` the merged-then-raw effective definition. The S2
  lane must stay green with only the sanctioned HARNESS-list edit below.
  `resolveSourceType`, `factoryMethodGenericReturnType`,
  `AMBIGUOUS_FACTORY_RETURN`, and `isFactoryShaped` widen
  private→package-private (BindingScanner's factory-shaped BOUND-target
  abstention imports `isFactoryShaped` too).
- `CandidateScanner.java` (S2-owned, ADDITIVE with receipt) — the `scan`
  loop body moves VERBATIM into `static ScanResult scanDetailed(Object
  factory, Set<String> packages)`; `scan(...)` becomes
  `scanDetailed(...).rows()`. `ScanResult` (package-private static nested
  class) carries `List<String> rows` plus `List<Object[]> activeBeans`
  (`{name, productType, identityDefinition}` — the beans that passed every
  loop-1 gate AND read instantiated non-NullBean). Behavior-identical: the
  S2 lane must stay green with only the sanctioned edit below (zero-edit
  rule exception, receipted). `resolveSourceType` widens
  private→package-private for `bindingOwnerType`'s import.
- `CaptureMain.java` (S2-owned, one hunk with receipt) — `envelope`
  gains the bindings list parameter and serializes
  `BindingScanner.scan(factory, packages, candidatesResult)` output;
  the compile recipe javadoc names all five files.
- `BootAndCandidateLaneTest.java` (S2-owned, TWO-LINE SANCTIONED EDIT,
  adversarial-review finding 1) — the `HARNESS` list gains
  `tools/capture/BindingScanner.java` and
  `tools/capture/GenericQualifierMatcher.java`: `CaptureMain` now
  references `BindingScanner`, and the lane's empty-classpath
  `compilesAlone` compile FAILS for every S2 cell without them.
  Behavior-neutral (the harness's runtime behavior at the S2 boundary is
  unchanged — bindings only emit where injection points exist, and no S2
  fixture declares any). Receipt in the GREEN commit message.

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
candidate lookups. The S2 lane's ONLY edit is the sanctioned HARNESS-list
addition above; its `h17`/`h20` resolvedBindings==0 documentation legs
stay green per preflight (empty fixtures, no injection points).

### Ordering contracts (adversarial-review findings 5-7)

- `emitBinding` checks `containsBeanDefinition(bound)` BEFORE
  `getBeanDefinition(bound)` — the mini THROWS for unknown names; a
  definition-less singleton target abstains, never fails the capture
  (h25).
- The `@Autowired`-absent safety valve (whole pass abstains when the
  annotation class is not loadable) stays.
- A factory-shaped BOUND target abstains unconditionally at this
  boundary (stricter than the corpus's provable-emission path — the safe
  direction, S5 restores); plain producers (factory method with a
  non-FactoryBean declared return) are NOT factory-shaped and keep
  emitting (h32/h52/h53/h56b/h22 legs).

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
  Gates after every item. LOC budget (adversarial-review finding 9): the
  lean estimate is harness ~700 + lane ~1500 + stub/edits ~60 ≈ 2.3k —
  likely over the ~2k HARD warning. The issue's two-PR fallback applies:
  PR-1 delivers discovery + Rules A–D + the shape guards with their
  cells; PR-2 (stacked) delivers `chooseConstructor` and the
  constructor-selection cells (h23/h60/h60b/h69/h74/h74b/h74c/h81/h84).
  The split point is decided at RED, when the measured lane size is
  known; both PRs run the full gates.
- Pre-push adversarial review per kubernaut topology (area fan-out +
  chained synthesis) over the cumulative diff; ONE CodeRabbit full-review
  round on the PR; never re-review the same head; owner merges.

## Receipts (filled as the slice lands)

- LOC measurement at GREEN: net code+test 2058 lines (lane 1265,
  BindingScanner 656, matcher 47, stub 11, S2-surface edits 79) —
  3% over the bare 2k figure, 2% over S2's receipted
  at-the-ceiling 2.02k. Decision: ONE PR (the fallback split would move
  h14/h22b — cells whose only injection point is a CONSTRUCTOR — out of
  the discovery PR, entangling the issue's cell-to-PR mapping, and double
  the review surface for a 58-line overage). The measurement is
  receipted in the PR body; the owner can order the split before merge
  (the PR re-splits cheaply: constructor selection + its 11 cells are
  cleanly separable hunks). Final head after the review rounds:
  2097 net (the pins-nothing reworks and the S5-residual javadoc added
  39 lines; synthesis-reviewed, receipted here so a diff of the receipt
  against the head matches).
- Pre-push review topology (2026-12-21): area fan-out (harness-vs-corpus
  conformance; test hygiene/pins-nothing) + chained synthesis, all
  findings closed: h82/h79 reworked with probes (see GREEN round 2),
  h6 comment, the S5 partial-observation fail-open residual now
  documented in BindingScanner's javadoc, h82's inert otherC bean
  dropped, LOC receipt refreshed. Probes: hasValue walk disabled →
  h82 1-vs-3 / h86 / h92 fail; Optional guard removed → h79-raw 0-vs-1,
  all others green (h9/h97* pin-nothing receipts confirmed empirically).
- RED: 357974a7 — 44 cells, 44/44 failing at the missing-harness boundary
  (`source must exist: tools/capture/BindingScanner.java`), the S2 RED
  precedent; plus the additive ObjectProvider stub.
- GREEN: 7085d156 — BindingScanner + the interim seam + the receipted
  S2-surface hunks. Lanes: BindingRulesLaneTest 44/44,
  BootAndCandidateLaneTest 49/49 (untouched verdicts), S1 smoke 1/1.
  h22b's candidates assertion was corrected to the corpus's widget-row
  form before the commit (a RED transcription error caught at GREEN).
  Gates on 7085d156: `make adapter-test` zero failures (BUILD SUCCESS,
  default + sootup executions), `make java-lint` PASS (no findings
  outside the reviewed baseline).
- Adversarial plan review (fresh-context subagent, 2026-12-21): 9
  findings — BLOCKER 1 (the S2 lane's three-file HARNESS compile breaks
  when CaptureMain references BindingScanner; the two-line HARNESS-list
  edit is now SANCTIONED in the Design section), MAJOR 2
  (`bindingOwnerType` must receive the RUNTIME `getType(name, FALSE)`
  type, carried in ScanResult — the declared-vs-runtime owner divergence
  would otherwise bake into S5's count-pass key), MAJOR 3 (the S4 seam
  body imports `factoryMethodGenericReturnType`/`AMBIGUOUS_FACTORY_RETURN`
  from CandidateScanner, never re-implements), MINOR 4 (the bare
  TypeVariable abstention pinned in emitBinding, not the seam body),
  INFO 5-8 (S2-lane green verified; mini/Fixture surface complete;
  factory-shaped boundary consistent with h25's ordering; h9 verdict
  matches), MINOR 9 (LOC estimate ~2.3k; two-PR fallback planned, split
  decided at RED). All folded into this revision.
