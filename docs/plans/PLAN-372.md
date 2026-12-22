# PLAN-372 — S2 — Capture rebuild: headless boot + candidate pass (#308)

Issue: project-lightpath/java-analysis-adapter#372 (parent #308).
Branch: `rebuild-308-s2`, stacked on `rebuild-308-s1` (f94bf620, PR #377).
Receipt corpus: closed PR #315's tree (`split-258-capture-harness`,
worktree `../jaa-258`) — semantics and thread citations only, no code.

## Scope

S2 builds the capture harness itself on S1's machinery: the CLI + headless
boot block + atomic writer (`tools/capture/CaptureMain.java`), the shared
reflection helpers every later slice extends (`ContainerSurface.java`), and
loop-1 over bean definitions (`CandidateScanner.java`), plus the S2 lane
(`BootAndCandidateLaneTest`) targeting S1's `Fixture.harnessSource` hook.

Out (per the issue): binding discovery (S3), Rule E (S4), factory-product
observability + the partial-observation guard (S5), envelope/loader
round-trip (S6).

## Verified preflight facts

- S1 machinery (`CaptureLaneSupport`) boots the stub surface itself when
  `Fixture.harnessSource` is absent; `harnessSource` is the documented S2
  integration point and currently has ZERO callers (S1's smoke uses probe
  sources), so widening it to varargs breaks nothing.
- `compilesAlone(Path, Path, Path)` compiles ONE source under `--release 8`
  with a fresh empty classpath+sourcepath. The S2 harness is three files
  that reference each other, so a list variant is needed; the discipline
  (empty classpath, so any stub reference fails) is unchanged.
- The stub tree models: `getBeanDefinition`/`getMergedBeanDefinition` throw
  for unknown names; `getType(name, false)` is non-initializing;
  `TYPE_LOOKUP_INITIALIZED`/`GET_BEAN_CALLS` are the detected hazards;
  `CaptureControl.CONTEXT`/`INSTANCE_RUN_FAILURE` are the boot injection
  hooks; `SpringApplication` models `bindToSpringApplication` with a
  hostile SERVLET default that only the run argument overrides.
- NullBean deviation (S1, binding): the real sentinel FQN is
  `org.springframework.beans.factory.support.NullBean`. The #315 harness
  checked the WRONG FQN (`...factory.NullBean`) in `provenNonNullProduct`
  — the rebuild must use the real FQN everywhere a class-name check runs.
- Envelope: bare `{schemaVersion: "0.1.0", candidates, resolvedBindings}`;
  at this boundary `resolvedBindings` is always `[]` (S3 owns bindings).
- PMD (`config/pmd-production.xml`) does not analyze `tools/capture`
  (not compiled by Maven); the harness is Java-8 syntax, default package,
  reflection-only, compiled by the lane under `--release 8`.

## Design

### Harness (three files, default package, Java 8)

- `CaptureMain` — `public static int runCapture(String...)` + thin `main`.
  Argument parsing (fail-closed unknown `--` options, exit 2; usage on
  missing main class/output), the headless boot block, cleanup-protected
  factory lookup, close-on-every-path with suppression, atomic output
  write (short temp prefix, `ATOMIC_MOVE`, cleanup on failure), and the
  writer: `envelope`, `joinRows`, `jsonString` (quote/backslash/control
  escaping per the #315 contract).
- `ContainerSurface` — the shared reflection helpers: `invoke`, `text`,
  `tryLoad` (non-initializing `Class.forName(name, false, loader)`),
  `normalize` (`$`→`.`), `insideAppPackages` (fail-closed: dot-less
  outside; empty set matches nothing; `pkg + "."` boundary),
  `isGeneratedName` (CGLIB 5.3/6 markers + `.$Proxy`), `sourceClass`
  (walk to first non-generated ancestor; null on Object),
  `mergedDefinition` (merged-then-raw fallback), `cachedFactoryProduct`
  (hierarchy walk, non-creating), `isNullBean`, and
  `reflectivelyInvokeBoolean` (public-interface resolution).
- `CandidateScanner` — loop-1 over `getBeanDefinitionNames`: merged reads
  (singleton scope, factory-method name, `isAbstract`), source-identity
  recovery before the gate, generated-name abstention (row AND ownership),
  the declared-producer-identity gate, producer identity = declared
  factory-method return type (ambiguous overloads abstain), candidate-row
  emission (component/producer/repository kinds, dot-spelled
  `candidateType`, `declaringType` omitted when the walk reaches Object).

### Boot block contracts (receipts: #315 threads 4962696365/4962696371)

ALL modern handles (constructor, `WebApplicationType`, setter method,
instance `run(String[])`) resolve BEFORE any startup code runs; only a
LOOKUP failure takes the legacy static `run(Class, String[])`; an
`InvocationTargetException` — whatever its cause — is rethrown, never
retried. Headlessness rides the run argument on both paths. The context
is closed on every path after a successful boot; a failing close is
suppressed onto the original failure. Documented residual (tracker
link in code): a hostile `EnvironmentPostProcessor` with `addFirst` can
outrank the run argument.

### S5 stacking boundary (declared abstention)

Factory-shaped beans — a definition class assignable to `FactoryBean`, a
producer whose declared return is assignable to `FactoryBean`, or a
registered singleton instance implementing `FactoryBean` — ABSTAIN their
candidates row at this boundary. S5 replaces that abstention with the
scoped observability rule (factoryProductRow). Every other loop-1 shape
is complete at S2.

### Lane (additive on S1's machinery, receipt-linked)

- `Fixture.harnessSource(Path... sources)` (varargs; no S1 callers exist).
- `compilesAlone(List<Path>, ...)` overload; `compileAndBoot` compiles the
  harness tree FIRST under the unchanged empty-classpath discipline.
- `bootAndObserve` gains a harness-mode branch: the machinery performs the
  pre-boot setup (bean registration, `CaptureControl.CONTEXT`, counter
  resets) and then reflectively invokes `CaptureMain.runCapture` with
  `demo.Application --output=... --app-packages=...` + `extraArgs`; the
  HARNESS owns the setter/boot/close sequence in this mode. `CaptureRun`
  fills `exitCode` from `runCapture`. `skipHeadlessArg` is inert in
  harness mode (the harness always supplies its own argument). The S1
  direct-boot path and its smoke cell are untouched.
- The lane parses the output with Jackson (test classpath) and offers
  `candidateRow`/`candidateRows` lookups.
- `minimalContextDocument`-style single-pass token substitution
  (`Matcher.appendReplacement` + `quoteReplacement`, never rescanning the
  replacement) lives lane-side as the context-document integration; S6's
  loader round-trip cells reuse it.

## Cells (36 by issue method name + 3 derived from contracts)

Issue-listed (36): `h10RefreshFailureReturnsNonZeroAndWritesNoFile`,
`h10bHeadlessBootHoldsThroughEnvironmentBinding`,
`h10cStartupFailureNeverRebootsLegacy`,
`h55RelativeOutputPathWritesAtomically`, `h63MetadataLoadsNeverInitialize`,
`h72FailingFactoryLookupStillClosesContext`, all six `h11*` probes,
`h2ComponentCandidateRow`, `h3ProducerBeanRow`,
`h15NestedCandidateTypeIsDotSpelled`, `h16RepositoryGatePicksTheRepositoryInterface`,
`h16bGetTypeFallbackWithoutTheRepositoryMarker`,
`h17LazyBeanIsInactiveAndUnreferenced`, `h20PrototypeScopedBeanEmitsNoRows`,
`h21AmbiguousInterfacesWithoutTheGateAbstain`,
`h22FrameworkBeanBindingIsEmittedInert`,
`h26JdkProxiedServiceRecoversSourceIdentity`,
`h27StaticProducerIdentityIsTheProduct`,
`h28EnhancedConfigClassWalksToTheSourceConfig`,
`h33aUserNamedDoubleDollarClassEmits`, `h33bNestedProductIdentityIsDotSpelled`,
`h33cObjectWalkOmitsDeclaringType`, `h52ProducerIdentityIsTheDeclaredReturnType`,
`h53EnhancedConfigurationBeanRecoversSourceClass`,
`h54ConcreteRepositoryProducerKeepsDeclaredReturn`,
`h56PackageGateUsesTheDeclaredProducerIdentity`,
`h56bDeclaredInsideRuntimeOutsideEmits`,
`h57EnhancedRuntimeProductAbstains`,
`h93SuperclassInheritedRepositoryInterface`,
`h94dAbstractDefinitionTemplateAbstains`,
`h94eConcreteDefinitionAbstractReturnEmits`.

Stacking boundary: the S2 versions of `h17`, `h20`, `h22`, `h52`, `h53`,
`h56b` assert ONLY their candidates-row legs; their binding legs are S3's
named legs of these cells. `h94d`/`h94e` discriminate through the
candidates row only.

Derived additions (spec-derived, one contract each):
- `h10dLegacyFallbackWhenModernLookupMissing` — excluding the
  `WebApplicationType` stub makes the modern LOOKUP fail; the legacy
  static run boots exactly once and the capture succeeds (the fallback
  ordering contract; setter not called on the legacy path).
- `h55bWriterEscapesQuoteAndControlCharacters` — a bean name containing a
  quote/newline/tab round-trips through the writer's `jsonString` and
  Jackson's parser (the writer contract S6's cells also pin).
- `h55cContextDocumentSubstitutionIsSinglePass` — token-bearing and
  quote-bearing paths round-trip through the single-pass substitution
  (fold of #315's h12b/h12c legs; the loader round-trip itself stays S6).

## TDD sequencing and gates

- RED_372: the lane (39 cells) + the additive machinery, committed with
  the harness absent — every cell fails at the missing-harness boundary.
- GREEN_372: the three harness files, minimal.
- REFACTOR_372 (only if needed): behavior-identical restructuring.
- EVIDENCE_372: `make adapter-test` (zero failures), `make java-lint`
  (zero findings), floor check via `make adapter-coverage` if the lane
  changes production coverage surface (it should not — the harness lives
  outside the bundle denominator).
- Gates after every item; PMD does not lint `tools/capture` (verified
  preflight). LOC target ≤2k; the two-PR fallback applies if exceeded.
- One CodeRabbit round on the PR; findings dispositioned per AGENTS; never
  re-review the same head; the owner merges.

## Receipts (filled as the slice lands)

- RED: ae09ec1b — 39 cells, 38 failing at the missing-harness boundary
  (`source must exist: tools/capture/CaptureMain.java`); h55c (the
  lane-only substitution cell, no boot) passed immediately — a
  characterization cell under the behavior-neutral-stub precedent.
- GREEN: c6f646ab — harness landed; lane 39/39; S1 smoke green after the
  behavior-neutral `prepareBootStage` extraction.
- Adversarial sweep: 10 findings — 3-8 fixed (e2d304e2), 1-2 dismissed
  as base-drift artifacts (diff was taken against rebuild-308-s1's moved
  tip cb2f79e8; this branch's stub diff vs its base f94bf620 is empty),
  9 (LOC ≈2.02k net code+test, at the ceiling) and 10 (empty
  `--output=` edge, identical to #315) receipted.
- Gates after the review round: `make adapter-test` zero failures
  (BUILD SUCCESS), `make java-lint` exit 0 (PASS, no findings outside
  the reviewed baseline).
- h55c pins the REAL substitution helper after finding 3:
  `MavenEvidenceRequests.fillTokens` widened private→package-private
  (visibility-only, plan-sanctioned by this section).
- CodeRabbit round (PR #378, head 009daca4): 2 findings, both verified
  valid and fixed RED-first — thread 5009467010 (MAJOR, false-DEFINITE:
  an inherited protected producer missed by the leaf-only lookup fell
  back to the runtime product class and fabricated a row inside the
  gate) and thread 5009467002 (Minor: a generic-interface producer's
  bridge method marked the single producer ambiguous). RED 60289e43
  (h52c/h52d both fail as raised), GREEN 5a65843c (hierarchy walk,
  most-specific-per-signature with override shadowing; bridge/synthetic
  excluded in every loop). Gates green on 5a65843c: adapter-test zero
  failures, java-lint zero findings. Inline replies with receipts on
  both threads; resolution left to the owner. The lane is now 41 cells.
- CodeRabbit incremental pass on a5b217e7: 6 Minor findings, dispositioned
  in GREEN round 3 (ee46e1ed) — threads 5009793584 ($$Lambda identity,
  h33d), 5009793594 (type-variable return, h52e), 5009793604 (JDK-proxied
  factory bean, h28b + the additive jdkProxied machinery mode),
  5009793627 (-encoding UTF-8, javadoc + lane compile options) FIXED
  red-first (RED fa7f3851); thread 5009793615 (most-specific repository
  interface) RECEIPTED — the multi-interface abstention is the
  owner-ratified PLAN-258 D2/F5 semantics, the refinement is tracked for
  the owner under the parent #308; thread 5009793635 (Boot 1.x legacy
  signature) DISMISSED — the harness targets Boot 2.7.x (PLAN-258 D1)
  and 1.x fails closed safely. Gates green on ee46e1ed: adapter-test
  zero failures, java-lint zero findings. The lane is now 44 cells.
- CodeRabbit incremental pass on fdcf42e8: 1 Minor (thread 5010020190,
  proxy-typed factory beans with an unresolved producer declaration) +
  1 nitpick (h28b fixture hardening), both fixed in round 4 — the new
  additive MiniFactory#addInstanceFactoryProduct knob models Spring
  5.3.31's empty-class-name instance-product definition shape; the
  declaration abstains through AMBIGUOUS_FACTORY_RETURN in both raised
  cases (empty class name; outer-holder class declaring no producer
  method), non-proxy shapes keep the receipted absent semantics. RED
  c663d33c-family (h28c/h28d both red against the faithful shapes),
  GREEN e16615c6 (lane 46/46, gates green). Inline reply 5010109816.
- CodeRabbit incremental pass on dee1b9ef (round 5, executed under the
  explicitly-loaded coderabbit-review-loop skill): 3 Minor threads,
  all fixed red-first in one batch — 5010180246 (static/instance mode
  filter after ConstructorResolver; h52f; h52/h56/h33d/h52e fixture
  alignment), 5010180251 (interface defaults always join the
  disagreement comparison with class-declaration shadowing; h52g),
  5010180260 (factory-metadata holder rejection in
  factoryBeanSourceClass; h28e via the jdkProxiedStaticProduct
  machinery mode). RED 7df29642, GREEN 1b2b8959 (lane 49/49, gates
  green). Per-requirement coverage maps in the inline replies
  (5010493737/5010493949/5010494126).

