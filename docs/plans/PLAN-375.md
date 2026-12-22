# PLAN-375 — S5 — Capture rebuild: factory-product observability + partial-observation guard (#308)

Issue: project-lightpath/java-analysis-adapter#375 (parent #308), including
the body-correction comment from PR #377 (head 4a608d62): Spring 5.3.31's
`AbstractBeanFactory#getType` SKIPS a cached NullBean and predicts from the
definition, so the h89 abstention keys on the SINGLETON-CACHE sentinel (by
class name), never on a type-null signature.
Branch: `rebuild-308-s5`, cut off `origin/main` @ 36fb10b0 (S4-PR2, PR #382).
Receipt corpus: closed PR #315's tree (`split-258-capture-harness`, scratch
worktree under the opencode temp dir) — SEMANTICS and thread receipts only,
no code copied wholesale; the rules restructure onto S2's `ContainerSurface`
/ `CandidateScanner` and S3's `BindingScanner` surfaces.

## Scope (from the issue body + correction)

`FactoryProductRules.java` (NEW, S5-owned) + the partial-observation guard:

- Factory-shape classification in BOTH passes: definition-class FactoryBeans,
  `@Bean` methods returning a FactoryBean (declared-return AND
  registered-instance recognition), supplier-registered FactoryBean
  instances. All producer facts read the MERGED definition.
- The CR3 observability rule (candidates row for a factory product):
  (a) factory singleton exists, (b) singleton product semantics, (c) proven
  creation (eager `SmartFactoryBean` at a NON-LAZY definition, or an inbound
  edge), AND (d) non-creating evidence of a non-null product through
  `ContainerSurface.cachedFactoryProduct` — a cache miss, a null value, the
  `NullBean` sentinel at the REAL FQN, or an unavailable accessor abstains.
  NEVER `getBean` — an edge can be a `getBean("&name")` factory
  dereference that proves nothing about the product (the #315 `&name`
  residual, resolved by the cache read; tracker link in code).
- The binding-pass CR3 arm: a factory-shaped BOUND target passes only when
  the factory singleton exists, the product reports singleton semantics,
  and the cached product is non-null/non-NullBean (the binding edge itself
  is the inbound edge — the proven-creation leg).
- Producer NullBean (`@Bean` returning null): the abstention keys on the
  SINGLETON-CACHE sentinel (the correction); `ContainerSurface.isNullBean`'s
  type-null leg is REMOVED as the over-modeling the correction names
  (behavior-neutral for every lane fixture — the mini's `addNullBean`
  registers the real sentinel instance and keeps the declared type).
- The partial-observation guard: `definedTypeCounts` reads MERGED scope,
  excludes abstract definitions, counts concrete lazy singletons; the whole
  owner class abstains when any eligible definition is unobserved
  (definedCount > activeCount). Both count passes, the guard lookup, and
  member discovery use ONE key: S3's `BindingScanner.bindingOwnerType` BY
  IMPORT (receipt: #315 round-2 thread 4969623960) — the product type for
  producers, the source-recovered identity for ordinary beans.

Out: Rules A–D internals (S3), Rule E internals (S4), envelope/loader
round-trip (S6). The D2/F5 most-specific repository-interface refinement
stays an OPEN OWNER CALL (PLAN-373 receipt) — not acted on.

## Verified preflight facts (code-grounded)

- The three S5 stacking boundaries live at: `CandidateScanner.scanDetailed`
  (definition-FB route at the `isFactoryShaped(identityDefinition)` check;
  the `@Bean`-returning-FB route inside the producer branch;
  the supplier-registered-FB route inside the else branch) and
  `BindingScanner.emitBinding` (`isFactoryShapedBoundTarget`, private,
  S3-introduced for exactly this lift). `BindingScanner`'s class javadoc
  documents both S3-boundary residuals and MUST be updated when they close
  (stale-prose audit).
- The mini container already models the full S5 surface (S1 receipts):
  `getCachedObjectForFactoryBean` (non-creating, null on miss, NullBean
  sentinel at the real FQN), `GET_BEAN_CALLS`, `addFactoryBean` with
  `cacheProduct` = edge ∨ eager-SmartFactoryBean (so h29a's eager row has a
  populated cache with NO edge), `addLazyFactoryBean` (the eager-refresh
  arm deliberately absent), `addFactoryBeanReturningNull`,
  `addSupplierFactoryBean`, `addFactoryBeanProducer`,
  `addParentFactoryMethod` (merged factory-method inheritance),
  `addAbstractTemplate`, `addSecondLazyDefinition`, `addProxied`,
  `addNullBean` (real sentinel instance + declared type retained, the S1
  correction shape). NO new mini knobs are needed.
- `CaptureLaneSupport.Fixture` carries every registration mode the cells
  need (`factoryBean`, `factoryBeanNullProduct`, `factoryBeanProductNotCached`
  (the h29g self-edge/forced-uncached shape), `factoryBeanProducer`,
  `lazyFactoryBean`, `supplierFactoryBean`, `nullBean`, `parentFactoryMethod`,
  `secondLazyDefinition`, `abstractTemplate`, `proxied`, plus the ordinary
  modes). Additive-only if a cell needs more.
- `CandidateScanner.candidateRow` is private; S5 widens it
  private→package-private (the S3 visibility-only receipt class —
  `resolveSourceType`, `factoryMethodGenericReturnType`,
  `AMBIGUOUS_FACTORY_RETURN`, `isFactoryShaped` all walked this path) so
  `FactoryProductRules.factoryProductRow` emits through it — never a second
  row builder.
- The corpus's `provenNonNullProduct` called `getBean` (a cache read in
  real Spring); the rebuild MUST use `ContainerSurface.cachedFactoryProduct`
  instead — the S2 plan already receipted this deviation, and the mini's
  `getBean` counter makes any violation a lane-visible failure
  (`GET_BEAN_CALLS == 0` asserted on the h29d/h29g/h59 abstention paths).
- `bindingOwnerType(factory, name, runtimeType, effectiveDefinition,
  packages)` is package-private static on `BindingScanner`; the
  `ScanResult.activeBeans` rows `{name, runtimeType, productType,
  identityDefinition}` carry exactly its inputs — FactoryProductRules
  imports it, never re-implements.
- Factory products NEVER enter `activeBeans` (they `continue` before the
  `instantiated` probe) — matching the corpus: a product created by
  `getObject()` is populated by the factory, not Spring (declared
  residual, PLAN-269 flat statement); the guard's active side is therefore
  unaffected by the candidate-pass lift.
- PMD does not analyze `tools/capture` (S2-verified): the new file stays
  Java-8, default package, reflection-only.
- Cell-count discrepancy in the issue: the body's method-name list has 26
  entries (17 CR3 + 3 merged-definition + 6 guard); the header says 28 and
  the acceptance says 30. The 26-by-name list is the spec of record (the
  h94d/h94e legs fold into h94f/h94b/h94g per the body's own note);
  derived control cells added at RED are receipted in the PR body.

## Design

### `tools/capture/FactoryProductRules.java` (NEW, S5-owned)

- `static String factoryProductRow(Object factory, String name, Object
  definition, Class<?> productType, Class<?> rowIdentity, Class<?>
  repositoryMarker, Set<String> packages, Set<String> inboundEdges)` —
  the CR3 candidates-row rule, corpus-semantics with the THREE receipted
  deviations from the corpus (plan-review finding 1: the cache-read
  product evidence; merged-definition reads via the passed
  identityDefinition; and the guard's abstract-definition exclusion,
  below). Gates in order: productType
  generated/outside-packages → abstain; rowIdentity ≠ productType and
  rowIdentity generated/outside → abstain (h68); factory singleton absent
  → abstain (h29c, scope unobservable — never a synthesized negative);
  product semantics not singleton/unreadable → abstain (h29e); proven
  creation absent (not eager-SmartFactoryBean-at-a-non-lazy-definition AND
  no inbound edge) → abstain (h29d, h59); cached product null / NullBean /
  accessor unavailable → abstain (h29f, h29g). Emits through
  `CandidateScanner.candidateRow(..., active=true)` with rowIdentity as
  the row identity (h58b's declared-return join identity; the Spring-Data
  shape's product interface).
- `static boolean isEagerFactory(Object factoryInstance, Object
  mergedDefinition)` — corpus port: SmartFactoryBean instance reporting
  `isEagerInit()` true at a NON-lazy merged definition (a lazy definition
  is never pre-instantiated).
- `static boolean provenNonNullProduct(Object factory, String name)` —
  `ContainerSurface.cachedFactoryProduct`: non-null and not the NullBean
  sentinel (real FQN) → true; anything else false. NEVER getBean.
- `static boolean classifyFactoryProduced(Object factory, String bound,
  Object mergedDefinition)` — the binding-pass classification (corpus
  rounds 13/15/17 shape): `CandidateScanner.isFactoryShaped` BY IMPORT;
  else registered-singleton-instance FactoryBean (no factory method);
  else for a factory-method target, the declared return raw assignable to
  FactoryBean (via `CandidateScanner.factoryMethodGenericReturnType` BY
  IMPORT), else the registered instance. All reads on the MERGED
  definition the caller passes.
- `static boolean factoryTargetObservable(Object factory, String bound)` —
  the binding arm: factory singleton exists + singleton product semantics
  + `provenNonNullProduct` (the edge is the proven-creation leg; the
  `&name` dereference residual is resolved by the cache read).
- `static Set<String> partiallyObservedOwnerKeys(Object factory,
  Set<String> packages, List<Object[]> activeBeans)` — the guard:
  `activeTypeCounts` keyed by `BindingScanner.bindingOwnerType(...)` over
  the active rows; `definedTypeCounts` over `getBeanDefinitionNames`
  reading the MERGED definition (singleton scope required, abstract
  definitions excluded via `ContainerSurface.reflectivelyInvokeBoolean`,
  `getType(name, FALSE)` required non-null, concrete lazy singletons
  COUNTED) keyed by the SAME helper; returns the owner-type names with
  definedCount > activeCount. Counts default to 0 — a key absent from a
  map reads 0 (plan-review finding 7) — and the guard is only consulted
  for active owners (every consulted key has activeCount ≥ 1).
  `BindingScanner.scan` consults it once and skips `collectBindings` for
  those owners — one key for counting, the guard, and member discovery.
  THIRD receipted deviation (plan-review finding 1): the corpus's
  defined pass had NO abstract exclusion (corpus lines 618-642) — the
  issue's own h94f note ("the template is not counted among
  definedTypeCounts") is the spec of record, and the exclusion is
  semantically defensible (a template never instantiates, so it can
  never be an unobserved active definition), but its blast radius is
  named here: an abstract template plus an active same-class bean EMITS
  where the corpus abstained.
  FOURTH receipted deviation (pre-push area-2 review finding 1): the
  corpus keyed BOTH count passes by `resolveSourceType` (its round-24
  source key); the issue's binding contract keys them by
  `bindingOwnerType` — the PRODUCT class for producers (member
  discovery agrees: Spring injects the product's members, h32). The
  divergence is verdict-changing both ways: fail-closed in h94g (the
  corpus's config-class keying would emit 2=2), fail-open in the
  lazy-config-sibling shape — which is CORRECT under the issue's
  semantics (an unobserved Config definition cannot produce a
  Widget-member observation; its partial observation abstains the
  CONFIG class's own bindings) and pinned by the derived cell h94h,
  which the corpus keying would fail.
  Guard key behavior for factory-shaped definitions (plan-review finding
  6, deliberately corpus-conformant): a definition-class FactoryBean
  with an APP-package factory class is counted under the FACTORY class
  key; a FRAMEWORK factory class under the PRODUCT type key (the
  resolveSourceType fallback). Factory products never enter
  `activeBeans`, so a factory-shaped definition's key is permanently
  defined>active — a real-world collision (a producer returning
  interface R plus a framework FB producing R) abstains the producer's
  class. Safe direction, receipted residual.

### Integration hunks (receipt-linked, boundary lifts)

- `CandidateScanner.java` (S2-owned): the three S5-boundary `continue`s
  call `FactoryProductRules.factoryProductRow` (definition-FB route:
  rowIdentity = the observed product type; producer route: rowIdentity =
  the declared producer identity already resolved; supplier route:
  rowIdentity = the source identity). `scanDetailed` computes
  `inboundEdges` (union of `getDependenciesForBean` over all definition
  names — the corpus's proven-creation edge set) and passes it plus
  `repositoryMarker` into the routes. `candidateRow` widens
  private→package-private. Stale prose REWRITTEN (plan-review finding 5,
  complete list): the class javadoc's S5-boundary paragraph; the three
  inline "S5 boundary … S5's slice" comments at the continue sites
  (lines ~96-99, ~119-122, ~136-138); `isFactoryShaped`'s javadoc
  (names the removed BindingScanner helper).
- `BindingScanner.java` (S3-owned): `emitBinding`'s
  `isFactoryShapedBoundTarget` abstention is REPLACED by
  `FactoryProductRules.classifyFactoryProduced` + (when factory-shaped)
  `factoryTargetObservable`; the ordinary singleton/instantiated/NullBean
  checks run in the else arm only. `scan` gains the guard consult.
  `isFactoryShapedBoundTarget` is REMOVED (its logic moves into
  `classifyFactoryProduced`; the corpus's boundFactoryMethod-conditioned
  shape is the port). Stale prose REWRITTEN: the class javadoc's two
  S5-residual paragraphs (the factory-target boundary AND the
  partial-observation fail-open paragraph) and the Rule-A comment's
  "S5's richer shape classification composes later without changing
  these reads" (the "later" is over).
- `ContainerSurface.java` (S2-owned, one receipted edit): `isNullBean`
  drops the type-null leg (the PR #377 correction: getType SKIPS a cached
  NullBean and predicts from the definition — a null type reading is not
  the sentinel's signature); the class-name checks on the singleton AND
  the cached product stay. Javadoc cites the correction thread 5005042285.
- `CaptureMain.java` (S2-owned, javadoc-only): the compile-recipe javadoc
  names the SIX harness files.
- Lane javadocs (plan-review finding 5): `BootAndCandidateLaneTest`'s
  class javadoc ("Factory-shaped beans … abstain their candidates row at
  this boundary") and its HARNESS-list comment ("The five harness
  files"); `BindingRulesLaneTest`'s class javadoc ("factory-shaped BOUND
  targets abstain their binding at this boundary"); the HARNESS-list
  additions themselves in all three lanes.

### Lane (`FactoryProductLaneTest`, S5-owned; `CaptureLaneSupport` untouched)

New test class in `com.projectlightpath.analysis.java`, mirroring
`BindingRulesLaneTest`'s `@TempDir`/`capture`/`onlyBinding`/`candidateRow`
helpers and the SIX-file HARNESS list. Sanctioned HARNESS-list edit (the
PLAN-373 precedent): the S2/S3/S4 lanes' lists each gain
`tools/capture/FactoryProductRules.java` — `CandidateScanner` references
it, and the lanes' empty-classpath `compilesAlone` compile fails without
it. Behavior-neutral for every existing fixture (the lifted routes only
change verdicts for factory-shaped beans, which all three lanes abstain
today and none asserts a factory-shaped candidate row or binding —
verified at RED by the full-suite run).

`GET_BEAN_CALLS == 0` is asserted on the h29d/h29g/h59 abstention paths
and their emitting controls (the lettered-fixture receipts).

## Cells (26 by issue method name + derived controls at RED)

CR3 observability: `h29aEagerSmartFactoryBeanProductIsActive`,
`h29bSpringDataShapeWithEdgeStaysObservable`, `h29cAbsentFactoryInstanceAbstains`,
`h29dEdgelessFactoryProductAbstains`, `h29eNonSingletonFactoryProductAbstains`,
`h29fNullFactoryBeanProductAbstainsBothPasses`,
`h29gEdgeWithoutProductCreationAbstains`,
`h30FactoryShapedBindingTargetChecksProductSemantics`,
`h58FactoryBeanReturningProducerAbstains`,
`h58bFactoryBeanReturningProducerEmitsProductIdentity`,
`h59LazyEagerFactoryAbstains`, `h68VendorDeclaredFactoryProducerAbstains`,
`h70BindingPassChecksFactoryProductScope`,
`h73InstanceRecognizedFactoryAbstainsBothPasses`,
`h76PackagePrivateFactoryInvokedThroughInterface`,
`h80SupplierRegisteredFactoryAbstainsBothPasses`,
`h89NullBeanSentinelAbstains`.
Merged definitions: `h77InheritedDefaultBeanMethodGatesOnDeclaredReturn`,
`h95MergedDefinitionFactoryOwnerAbstains`,
`h95bInheritedFactoryMethodGatesBothPasses`.
Guard / owner key: `h71IdenticalObservationsCoalesce`,
`h94PartialObservationAbstains`, `h94bCompleteObservationCoalesces`,
`h94cPartialObservationCountsBySourceKey`,
`h94fAbstractTemplateNotCounted`, `h94gProducerKeysByProductClass`.

Lettered-generation receipts carried into the fixtures: h29f's
NullBean-at-the-real-FQN with a consumer dependsOn edge (factory singleton
+ edge + advertised type all pass; only the cache value distinguishes);
h29g's self-edge-uncached-product shape + `GET_BEAN_CALLS == 0`;
h29d/h59's `GET_BEAN_CALLS == 0` on the abstention paths; h58b's
declared-return identity (the row carries `demo.SingletonDemoFactory` as
candidateType); h94c's proxied-active-plus-lazy-sibling fixture; h94g's
producer+ordinary+lazy triple; h95b's child-inheriting-a-FactoryBean-
returning-method fixture in BOTH passes.

RED prediction (measured at the RED commit): the boundary abstentions make
every factory-product EMISSION cell fail (h29a, h29b, h58b, h76, and
h30's emitting leg — h70 has no emitting leg, plan-review finding 8:
the corpus h70 asserts 0 bindings), and the guard cells that assert
ABSTENTION fail fail-open (h94, h94c, h94g); the born-green controls
(h71, h94b, h94f, h95b, and the abstain-only cells that the S2/S3
boundaries already abstain) are receipted like S2's h55c / S4's
born-green set.

Derived cells (plan-review finding 4 — no corpus precedent exists; built
from the issue's lettered receipts): `h29g` (the `&name` residual shape,
mode `factoryBeanProductNotCached`), `h94f` (h94d's guard leg), `h94g`
(h94e's guard leg, the bot's static-`Config.make()` scenario).

h89's candidates leg (plan-review finding 2): the rebuilt mini's
`addNullBean` keeps the declared type, so the candidate row EMITS with
`active:false` (the honest negative, h17's precedent) while the BINDING
abstains through the singleton-cache sentinel — the corpus's
candidates-empty assertion does not port and is NOT copied.

## TDD sequencing and gates

- RED_375: `FactoryProductLaneTest` committed with
  `FactoryProductRules.java` ABSENT — every cell fails at the
  missing-harness boundary (`source must exist:`), the S2/S3 RED
  precedent; NO other tree edits (the HARNESS-list additions land in
  GREEN — plan-review finding 3: at RED they would fail all 178 existing
  lane cells identically and make the red-vs-born-green receipt
  unmeasurable). Which cells were red vs born-green is measured at
  GREEN (cells passing at the first minimal GREEN without exercising a
  new gate) and receipted in the commit message against the prediction
  above.
- GREEN_375: `FactoryProductRules.java` + the integration hunks,
  minimal, INCLUDING the four HARNESS-list additions (the S5 lane's own
  six-file list plus the three existing lanes' — behavior-neutral,
  verified zero-impact by the plan review's blast-radius pass).
- REFACTOR_375: only if needed, its own commit.
- EVIDENCE_375: `make adapter-test` (zero failures — the lane-level
  blast-radius re-runs: BootAndCandidateLaneTest 49, BindingRulesLaneTest
  44, GenericMatcherLaneTest 85, S1 smoke 1), `make java-lint` (zero
  findings). LOC measured at GREEN; the ~1.6k budget's two-PR fallback
  applies only if the overage beats the S3/S4 receipted ceilings.
- Pre-push adversarial review per the kubernaut topology (area fan-out +
  chained synthesis) over the cumulative diff, under the
  coderabbit-review-loop skill; OCR gate looped to 0 open findings with
  waivers receipted BEFORE the PR round; ONE CodeRabbit full-review round
  on the PR, incremental passes only, never re-request on a reviewed head;
  never resolve threads without owner authorization; the owner merges.
- Gates after every item (adapter-test zero failures, java-lint zero
  findings).

## Ownership contracts honored

- S5 owns `FactoryProductRules.java` and `FactoryProductLaneTest`; the
  candidate pass calls in via the S2 `CandidateScanner` seam, the binding
  pass via the S3 `emitBinding` seam — S5 owns the rules, not the loops.
- `bindingOwnerType`, `resolveSourceType`, `factoryMethodGenericReturnType`,
  `AMBIGUOUS_FACTORY_RETURN`, `isFactoryShaped`, `mergedDefinition`,
  `cachedFactoryProduct`, `isNullBean`, `reflectivelyInvokeBoolean` are
  imported, never re-implemented.
- Mini-container product-cache semantics are S1-owned and used as-is
  (add-only if a new knob is needed, receipt-linked; preflight found none).
- The preInstantiateSingletons trust assumption (an eager flag on a
  factory registered AFTER the definition snapshot) stays the receipted
  FALSE-ACTIVE residual (#287/#297 tracker links in code).

## Receipts (filled as the slice lands)

- Adversarial plan review (fresh-context subagent, 2026-12-22, ses
  ses_d6166f70fffeCBJq8cmO1Wxk4H): confidence 84, conditional GO. Nine
  findings, all folded: 1 (MAJOR — the guard's abstract exclusion is a
  THIRD deviation from the corpus, receipted above with its blast
  radius), 2 (MAJOR — h89's candidates leg specified as the
  `active:false` honest-negative row; the corpus assertion does not
  port), 3 (MINOR — HARNESS-list edits moved to GREEN so the
  red-vs-born-green split stays measurable), 4 (MINOR — h29g/h94f/h94g
  marked derived, no corpus precedent), 5 (MINOR — the stale-prose list
  completed: three inline CandidateScanner comments, the isFactoryShaped
  javadoc, BindingScanner's Rule-A comment, two lane javadocs), 6 (MINOR
  — the guard's factory-shaped key behavior documented as receipted
  safe-direction residual), 7 (MINOR — count maps default 0, guard only
  consulted for active owners), 8 (INFO — h70 has no emitting leg), 9
  (INFO — the full verified-facts audit held; guard blast radius over
  the 178 existing lane cells: ZERO verdict changes; all 26 fixture
  modes exist).
- RED (ebc9a920): `FactoryProductLaneTest` — 26 cells, observed 26 run /
  26 fail at the missing-harness boundary (`source must exist:`), the
  S2/S3 RED precedent; NO other tree edits (the HARNESS-list additions
  land in GREEN per finding 3).
- RED-vs-born-green split (measured against the pre-S5 harness code —
  the GREEN tree stashed, the lane's list trimmed to five files): 8
  discriminating red cells — h29a, h29b, h58b, h76 (candidate
  emissions the S2 boundary abstained), h30's singleton leg (the
  binding emission the S3 boundary abstained), h94, h94c, h94g (the
  fail-open guard abstentions) — EXACTLY the plan's prediction. The
  remaining 18 are born-green pins (the boundaries already abstain the
  asserted shapes); h76 additionally ERRORED in the split run because
  the stashed tree lacked the mini's `newFixtureInstance` fix (the
  error IS the registration failure the fix closes, receipted in
  GREEN).
- GREEN (e47b5be9): `FactoryProductRules.java` (328 lines) + the
  integration hunks + the additive mini fix. Lane 26/26. The mini fix:
  `newFixtureInstance` makes a fixture class's no-arg constructor
  accessible (h76's package-private factory class could not REGISTER —
  Spring's own container surface passes the same access check through
  accessible-object overrides); all five reflective-instantiation sites
  swept into the one helper (add-only, S1 ownership receipt).
- Gates on e47b5be9: `make adapter-test` exit 0 (BUILD SUCCESS; the
  lane-level blast radius: BootAndCandidateLaneTest 49/49,
  BindingRulesLaneTest 44/44, GenericMatcherLaneTest 85/85,
  FactoryProductLaneTest 26/26, S1 smoke 1/1 — zero regressions, the
  dispatcher's S3+S4 lane re-run addendum satisfied);
  `make java-lint` exit 0 (zero findings, digest-verified Temurin
  17.0.21.1).
- LOC: net code+test 1789 insertions / 119 deletions across 11 files
  (harness ~360 incl. the new file's 328, lane ~930, javadoc/stub
  edits the rest) — within the S3/S4 receipted ceiling range; ONE PR.
- Pre-push adversarial review (2026-12-22, kubernaut fan-out + the
  coderabbit-review-loop discipline; three parallel fresh-context areas,
  then the chained synthesis): findings folded —
  - Area 1 BLOCKER: the `factoryNoProduct` dispatch DROPPED the
    self-edge (addFactoryBean is called without deps), so h29g never
    constructed the `&name` shape and discriminated nothing over h29d.
    FIXED: a consumer bean supplies the edge (the mode still forces the
    cache empty); the cache-gate mutation probe re-run (h29g fails with
    the gate removed — the receipt below).
  - Area 1 MAJOR: two comments claimed "an edge proves the product was
    created" while the slice's own cache read exists because of the
    `&name` residual — both reworded to "the edge is the proven-creation
    leg; the cache read resolves the dereference residual".
  - Area 2 MAJOR: the guard's product-class producer keying is a FOURTH
    deviation from the corpus code (the corpus used resolveSourceType) —
    receipted above as issue-directed, with the derived cell h94h
    pinning the fail-open boundary (a lazy CONFIG sibling abstains the
    Config class's bindings, NOT the producer's; the corpus keying
    fails the cell).
  - Area 3 MAJOR x2: h59's lazy-flag leg is not falsifiable through the
    mini (defense-in-depth, co-enforced by the cache read — javadocs
    reworded); the lane's "every boot asserts GET_BEAN_CALLS" overclaim
    — javadoc narrowed AND the assertion added to h58/h68/h73/h80/h89/
    h95b/h94g (the factory-shaped abstention set).
  - Area 3 MINOR: TYPE_LOOKUP_INITIALIZED now pinned by h94g; the
    composition-only javadoc notes added (FactoryProductRules class
    javadoc + h29c/h29e); isFactoryShaped javadoc corrected (names
    FactoryProductRules only); the abstract-factory parenthetical
    reworded to the real leg; CaptureLaneSupport's stale nullBean
    javadoc ("getType reads null") corrected to the PR #377 shape
    (comment-only, receipted here).
  - Areas 1-3 verified clean: no getBean anywhere in tools/capture;
    contract (a)-(d) satisfied; h94/h94b/h94c verdicts corpus-identical;
    AMBIGUOUS_FACTORY_RETURN falls to the registered-instance fallback
    (corpus-identical, safe direction); all boundary probes safe; the
    mini hunk sound (all five sites, no behavior change for public
    classes); BothPasses cells assert both passes; D2/F5 untouched.
- Chained synthesis pass (2026-12-22): all nine round-1 fixes verified
  landed; four MINOR residuals + one INFO folded in the same commit —
  the third sibling site of the edge-proves-creation prose
  (factoryTargetObservable javadoc), the self-contradictory
  "fully creates the product first" clause in the CandidateScanner
  comment, the factoryBeanProductNotCached javadoc (the mode's own
  dependency array is INERT — the cell's consumer bean is the real edge
  supplier), h94h strengthened to pin BOTH legs (the Config source
  gains @Autowired configRepo so a missing Config abstention would emit
  a second row), and h30's abstaining boot gains the getBeanCalls
  assertion. Probes receipted: cache-gate removal flips h29g
  (1 failure observed); lazy-check removal leaves h59 green (the
  defense-in-depth receipt). Verdict GO conditional on the full gate
  re-run (below).
- Final gates (beefd1bf and the OCR-fix head de199864): `make
  adapter-test` exit 0 (lanes: S1 smoke 1/1, BootAndCandidate 49/49,
  BindingRules 44/44, GenericMatcher 85/85, FactoryProduct 27/27 —
  zero failures across the default, large-archive and sootup
  executions); `make java-lint` exit 0 (zero findings,
  digest-verified Temurin 17.0.21.1).
- OCR gate (pre-PR, kubernaut Tier 2 loop under the
  coderabbit-review-loop skill): round 1 = 1 LOW open finding
  (partiallyObservedOwnerKeys recomputed bindingOwnerType per active
  bean twice) — FIXED behavior-identically (the key is computed once
  into a list both loops read; lane 27/27, full gates re-run); round 2
  = 0 findings, 0 open after waivers — gate OPEN, no waivers needed.
- CodeRabbit round (PR #384): ONE Minor thread, 5021365244 — a lambda
  class can become a factory row's identity (Spring 5.3.31's
  getTypeForFactoryBean returns getObjectType() UNCHECKED; on the
  factory route the ordinary path's $$Lambda check — the S2 h33d
  receipt — is never reached, and the rowIdentity != productType guard
  is skipped when both read the same getType result). Verified valid
  against the code and the cited Spring source; fixed red-first:
  h33eLambdaFactoryProductIdentityAbstains RED (the row EMITS with the
  lambda identity, 1 failure observed) → GREEN (the lambda check on
  rowIdentity OUTSIDE the equality guard, the bot's exact shape — a
  declared identity whose runtime product is a lambda KEEPS its row,
  the h33d semantics preserved; the generated-name/package checks stay
  conditional). Sibling sweep clean: the producer route's rowIdentity
  is always source-declared (javac cannot name a lambda class); the
  supplier route's resolveSourceType fallback is covered by the same
  check; candidateRow's only other caller (the ordinary path) already
  checks; bindings emit no type identity and a lambda never enters
  activeBeans. Lane 28/28; full gates green on the fix head
  (adapter-test exit 0 — lanes 1+49+44+85+28 — java-lint exit 0).
- CodeRabbit batch (PR #384, threads 5021519815 / 5021624635 /
  5021624651; all verified valid against the code and the cited Spring
  5.3.31 sources before fixing):
  - 5021519815 (Minor, routing precedence): Spring's
    ConfigurationClassBeanDefinitionReader records the HOLDER class as a
    static producer definition's bean class, so a holder implementing
    FactoryBean took the definition-class route and emitted the PRODUCT
    identity — breaking the h58b producer join. FIXED red-first:
    h58cFactoryHolderProducerKeepsDeclaredIdentity RED (demo.Widget
    emitted, 1-vs-1 mismatch observed) → GREEN (the MERGED factory-method
    name is read BEFORE the definition-class branch; factory-method
    definitions route through producerIdentityType even when the holder
    implements FactoryBean; only factory-method-less definitions keep
    the direct product identity). Binding-pass sweep receipted: the
    binding arm's isFactoryShaped-first classification is UNCHANGED — it
    selects the check set (the singleton under the name IS the factory
    instance for a producer) and emits no type identity; the thread's
    join breakage is candidate-pass only.
  - 5021624635 (MAJOR, supertype-predicted lazy producers bypass the
    guard): an unobserved singleton producer is counted under its
    PREDICTED type (getType on an uninstantiated factory-method bean
    reads the declared return), which can be a SUPERTYPE of the runtime
    class it would produce — the guard then reads the runtime owner
    class as fully observed. FIXED red-first (h94i): each UNOBSERVED
    eligible producer's predicted type P abstains every active owner
    key K with P != K && P.isAssignableFrom(K) — the necessary condition
    (a produced K is assignable to the declared return). Member
    discovery keeps the runtime key; the lazy producer is never
    instantiated (GET_BEAN_CALLS == 0 asserted).
  - 5021624651 (Minor, null-type definitions bypass the guard): an
    eligible definition whose getType reads null (Spring's
    getTypeForFactoryMethod returns null for overloaded factory methods
    with unrelated returns) was silently skipped — the corpus had the
    same fail-open. FIXED red-first (h94j): a null predicted type on an
    unobserved eligible definition abstains ALL active owner keys (the
    product class is unobservable; AGENTS — a false DEFINITE is the
    primary bug class, and a silently skipped input is a defect). The
    enumerated-overload alternative (abstain only keys matching some
    overload's return) is CAPTURED as follow-up issue #385: it needs
    a shared factory-return resolver surface, which the ownership
    contract (never re-implement factoryMethodGenericReturnType)
    forbids adding mid-review. OWNER-DIRECTION NOTE: the abstain-all
    scope is the author's call per the thread — the conservative
    default is implemented and flagged here.
  - One additive S1 mini knob (receipt): addLazyStaticProducerBean —
    a lazy, not-instantiated static producer definition whose getType
    returns the PREDICTED type (null models the unresolved shape);
    Fixture mode lazyStaticProducer.
  - Batch TDD receipts: h58c RED (demo.Widget emitted 1-vs-1) → GREEN
    (lane 29/29; full gates green on the routing-fix head: adapter-test
    exit 0 — lanes 1+49+44+85+29 — java-lint exit 0). h94i RED (2
    bindings emitted, expected 1 — the Owner binding published from one
    observed bean) and h94j RED (2 bindings emitted, expected 0) →
    GREEN (lane 31/31: the guard counts unobserved producers' predicted
    types and abstains active keys P != K &&
    P.isAssignableFrom(K); a null predicted type on an unobserved
    eligible definition abstains ALL active keys). Guard-family,
    h29-family and h58-family sibling sweep: all prior cells green in
    the full-lane runs (h94/h94b/h94c/h94f/h94g/h94h, h29a-h29g,
    h30/h58/h58b — no verdict changes).
  - 5022218437 (Minor, the BINDING mirror of 5021519815):
    classifyFactoryProduced tested isFactoryShaped (the bean class)
    BEFORE the merged factory-method name, so a static producer whose
    HOLDER implements FactoryBean but whose product is an ORDINARY
    object took the factory arm — factoryTargetObservable read
    isSingleton null off the non-factory singleton and the binding
    abstained while the candidate pass emitted the row. FIXED
    red-first: h58dFactoryHolderOrdinaryProducerBindingEmits RED (0
    bindings, expected 1; the candidate-row control leg already green
    — the 1aa77a19 fix) → GREEN (the merged factory-method name is
    read FIRST in classifyFactoryProduced too; isFactoryShaped applies
    only to factory-method-less definitions — the exact precedence the
    candidate pass applies; both passes now classify the shape as an
    ordinary producer). Binding-arm sibling sweep: h30/h70/h73/h80/h95b
    trace unchanged (factory-method-less routes keep the bean-class
    test; factory-method routes keep the declared-return-then-instance
    arms) and all green in the full-lane run; the guard cells
    unaffected.
