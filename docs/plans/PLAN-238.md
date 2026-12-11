# PLAN-238 — Post-#159 follow-up candidates: disposition and bounded fixes

Issue: project-lightpath/java-analysis-adapter#238 (umbrella, all eight
items receipt-anchored in RESOLUTION-159 Part 2 + PLAN-159
P2.13–P2.15.1). Branch `issue-238-entrypoint-followups` from
`origin/main` (c0f5cbc1). This plan dispositions every item; per the
issue's scope-discipline rule each item is either fixed now (bounded)
or kept as a documented fail-closed/residual and pinned. The receipts
are NOT re-litigated — every fix builds on the recorded ArC/javac
receipts (RESOLUTION-159 FV1–FV11, P2.15 V-probes).

## 0. Preflight (done, first-hand on this tree)

- Item 1 seam: `InheritedObserverScanning.concreteSubclassBeanExists`
  skips a colliding subclass wholesale (`declaresCollidingMethod` ⇒
  `continue`), so a partial override loses the base's non-overridden
  observers (R2). The witness channel into the @Observes scan is
  TYPE-granular (`Set<String> observerBeanEvidence`).
- Item 2 seam: `AutoAddScopeTypesScanning.schedulerAutoAddScopeTypes`
  exists (P2.15 F5) and is passed to the witness only;
  `messageListenerMethods` line 176 `observerBeanEvidence = new
  HashSet<>(autoAddScopeTypes)` admits ConsumeEvent promotions only.
- Item 3 seam audit (AGENTS weakness-disposition: every manifestation,
  not the flagged one): THREE Quarkus annotation-driven `cdiBean`
  bean gates without the Arc candidate shape, each fabrication-class
  for its fact family:
  (a) `SourceMetadataScannerFrameworkLayer00.proxyTargets` —
      `cdiBean(classBlock)` decides `quarkus-proxy` facts;
  (b) `FrameworkBeanScanning.addTypeCandidate` — `scanner.cdiBean
      (block)` decides type BeanCandidates (bounded-model matches);
  (c) `FrameworkInjectionScanning.componentOrPath` — `cdiBean(...)`
      decides InjectionPoint facts.
  PROTECTED (no change): `FrameworkEntrypointScanning.cdiBeanDeclared`
  — both callers are documented (the unified predicate
  `isQuarkusBeanCandidateDeclared` shape-gates it; the #172 base arm
  is deliberately blind, K55/K95).
- Item 4 seam: `FrameworkBeanScanning.addProducerCandidates` builds
  `candidateId` from `scanner.factOwner(file, method)`, which is
  file-top-level for every non-implicit file
  (`SourceMetadataScannerReflectionLayer00.factOwner`); the anonymous
  range gate used by `proxyTargets`/`routesForFile`
  (`SourceMetadataScannerTextLayer15.anonymousTypeContaining`,
  package-visible abstract-class static) is one line away.
- Item 5 spike: `SourceMetadataScannerState.isDescriptorSource` EXCLUDES
  `package-info.java` from `files()` at selection time — a text-seam
  package veto requires scanner-selection changes (and the
  visible-skip discipline around them). NOT bounded ⇒ keep residual,
  add a characterization PIN.
- Items 6/7/8: guarded today by K59/K63, K68–K70, K81; no code touch.

## 1. Dispositions

| # | Item | Disposition |
|---|------|-------------|
| 1 | Per-signature witness channel | **FIX** (R2 — redesign `inheritedObserverBases` to per-signature granularity; ArC dedupes per `MethodSignatureKey`, receipt in situ) |
| 2 | Scheduler promotions in the observer evidence channel | **FIX** (R3 — the one-line admission, now sanctioned by #238; `scheduledTaskMethods` keeps `Set.of()`, K17 discipline re-derived green) |
| 3 | Proxy/registration gates' kind-blindness | **FIX** (all three audited Quarkus gates take the unified `isQuarkusBeanCandidateDeclared` shape — the findBeans mirror) |
| 4 | Producer candidateId position-blindness | **FIX** (anonymous-range gate at `addProducerCandidates`) |
| 5 | Package-level veto (`package-info` `@Vetoed`) | **KEEP residual + pin** (scanner excludes `package-info.java`; unbounded for this issue; FV1/FV2 receipts stand) |
| 6 | `E$N` constant-subclass model | **KEEP residual** (K59/K63 pin; anonymous-binary naming machinery is a feature, not a follow-up) |
| 7 | Spring `@Inherited` listener restoration | **KEEP residual** (K68–K70 pin; needs per-annotation primary-source receipts + #84/#94 machinery — tracked family) |
| 8 | Qualified-spelling coincident-text policy | **KEEP, untouched** (K81 pin; policy by record — seam-wide or not at all; not at all here) |

Out of scope by issue: #213 (static inherited @Observes), #231 (stale
e2e fixtures), the #84/#94 multi-level family, FLPATH-5124 policy
work, `ManualAnalysisAdvisoryTest` (never touched).

## 2. Design

### 2.1 Item 1 — per-signature witness channel

`InheritedObserverScanning`:

- `inheritedObserverBases` becomes
  `inheritedObserverSignatures(scanner, consumeEventSet, schedulerSet)`
  returning `Map<String, Set<String>>` base type → the base's
  WITNESSED `@Observes` signature keys (the keys for which at least
  one single-level bean-evidence subclass exists that does NOT declare
  a colliding key). `isAbstractObservesBeanBase` is unchanged
  (CR-3/F4 semantics); `observesMethodSignatureKeys` unchanged;
  `observerSignatureKey` WIDENED package-private (single source of
  the key format — the duplication hazard RESOLUTION-159 records for
  the kind-filter text applies here with force).
- `concreteSubclassBeanExists` becomes per-key: for each bean-evidence
  subclass, EVERY base key the subclass does not itself declare is
  witnessed (a colliding declaration on the subclass costs only THAT
  key — ArC's per-key dedupe; a RE-DECLARED `@Observes` override
  registers to the subclass through the direct arm, unchanged).
  Subclass bean evidence kinds unchanged (ConsumeEvent set, scheduler
  set, unified candidate predicate; non-circularity K20: the map being
  built is never subclass evidence).
- `FrameworkEntrypointScanning.messageListenerModels` plumbing: the
  @Observes arm passes the map to `entrypointMethods` (new param;
  `ConsumeEvent`/Spring/scheduled callers pass `Map.of()`).
  `entrypointMethods` computes, per method,
  `isWitnessedInheritedObserver` via a package-private
  `InheritedObserverScanning.witnessedFor(scanner, file, method, map)`
  (the key helper stays in ONE class), and `gateAllows`'s `Gate.BEAN`
  arm becomes `isBeanDeclared(...) || inheritedObserverWitness`.
  TYPE-level admission of inherited bases into
  `observerBeanEvidence` is REMOVED (that is the fabrication door for
  overridden base methods once the witness is per-key).
- Fail-safe direction, TWO separate cases (C7vub correction — an
  absent witness and the K122 fallback are NOT the same direction):
  (a) an unresolvable/absent signature contributes NO witness — an
  absent entry makes `witnessedFor` return FALSE at the gate, so
  `Gate.BEAN` declines the inherited base outright (plain root loss;
  same `.orElse(false)` discipline as F3); (b) the K122 OPT-OUT's
  text-key fallback is the SOFTER direction and works only when a
  witness was minted as TEXT: it KEEPS a root that canonicalization
  would have declined AND RETAINS the extra over-approximated base
  fact (the K122/K122b partition) — case (b) never applies when the
  witness is absent; the two are recorded separately so the next
  reviewer does not conflate them.
- Doc updates folded into GREEN_238_1 (round 4 finding 1 — the same
  exhaustiveness discipline §2.2 applies to item 2): the
  `InheritedObserverScanning` CLASS javadoc's channel sentence
  ("The returned set rides the @Observes scan's bean-evidence channel
  ONLY", :23) and the method javadoc's declaring-type sentences
  (:40-43, "Declaring-type names of abstract or vetoed bases … [with]
  a single-level concrete subclass bean") are both structurally
  falsified by the Map redesign. The method javadoc is rewritten in
  its final form at GREEN_238_1; GREEN_238_2 afterwards owns the
  evidence-kind sentences (:44-47) exclusively (round 5 NIT 1 — no
  overlapping rewrite ranges between the two commits). Both changes
  disclosed in the respective commit messages.
- Map boundary conditions (plan-review round 1, NIT 7; round 2, NIT
  4): a base whose every key is overridden gets NO map entry — never
  an empty-set value — and the gate-side lookup is
  `map.get(declaringType)` + an explicit null/empty check (C7vvH
  skips the key computation on the absent/empty path; the pre-C7vvH
  form was `getOrDefault(declaringType, Set.of()).contains(key)`,
  same verdicts — C-p0f corrected). Same-named types in
  different files are MERGED (union of witnessed-key sets) so the
  granularity matches today's `Set<String>` channel exactly — a
  put-overwrite would silently narrow a pre-existing
  over-approximation and is banned. The map is type-name-keyed with
  no file identity (pre-existing granularity, not a regression;
  recorded for the mutation-receipt reader). Both key computation
  sites are the single widened `observerSignatureKey` (whitespace
  normalization identical by construction).

### 2.2 Item 2 — scheduler promotions in the observer evidence channel

`messageListenerMethods`: `observerBeanEvidence` additionally admits
`schedulerAutoAddScopeTypes` (the R3 one-line fix — a
SchedulerProcessor auto-add-scope-promoted class is a bean, so its OWN
`@Observes` method registers; FV5 receipt). The INSTANCE-only filter
stays in the mirror (K93b). `scheduledTaskMethods` keeps `Set.of()`:
the base's own `@Scheduled` (K17) and the witness-only boundary of the
scheduler set stay exactly as pinned — the @Scheduled arm gains NO
evidence and no behavior change; K17/K93/K93b/K94/K95 must stay green
by run. Doc updates folded into GREEN_238_2 (plan-review round 1
finding 5 + rounds 3/4 — every site whose "witness-only / R3 /
ConsumeEvent-only" hard-coding becomes false; six sites total, four
main-code + two e2e, verified exhaustive by tree sweep):
`AutoAddScopeTypesScanning.schedulerAutoAddScopeTypes` javadoc
(:59-61), `InheritedObserverScanning.inheritedObserverBases` METHOD
javadoc's evidence-kind sentences :44-47 — owned by GREEN_238_2
exclusively after GREEN_238_1's final-form rewrite of :40-43; not
the class javadoc, which item 1's fold owns —
and the F5 witness comment (:227-230), the `messageListenerMethods`
P2.15 comment (`FrameworkEntrypointScanning`:177-183), plus TWO
test-resource doc-only edits added to the §3 sanctioned list: the
`quarkus-event-bus/observes-unscoped-decline/expected-facts.json`
note and the `PlainObservers.java` fixture javadoc (both assert the
unclosed R3 residual in prose; Q5 assertions stay green — verified:
the fixture has no `@Scheduled`). Behavior-identical, disclosed in
the GREEN_238_2 commit message. Content-only resource edit: no
stale-copy hazard, but `rm -rf target/test-classes/e2e` runs before
the lane is trusted per the AGENTS mirror rule.

### 2.3 Item 3 — findBeans-shaped gates at every audited site

Each audited Quarkus bean gate becomes the unified predicate
(`isQuarkusBeanCandidateDeclared`: Arc bean-class shape ∧ CDI
bean-defining annotation — the candidate-loop model, findBeans
receipts RESOLUTION-159 Part 1/Part 2):

- `proxyTargets`: `cdiBean(classBlock)` ⇒ unified predicate on
  `file.typeName()` (proxy facts are fabrication for non-candidate
  kinds: ArC never creates the client proxy an enum/abstract class was
  annotated for). Plumbing (round 2, NIT 3): `proxyTargets` is an
  abstract-layer method whose only self-reference is untyped to the
  final scanner — the call is an explicit `(SourceMetadataScanner)
  this` downcast inside the layer; `scanner.proxyTargets(framework)`
  is invoked directly by `JavacProxyTargetMigrationTest`, so NO
  signature change is allowed, and any PMD-forced placement change is
  documented in the commit message;
- `addTypeCandidate` (Quarkus arm): `scanner.cdiBean(block)` ⇒ unified
  predicate (a BeanCandidate for a non-candidate kind fabricates a
  bounded-model match target);
- `componentOrPath` (Quarkus arm): the `cdiBean` disjunct ⇒ unified
  predicate. SCOPE (round 2, MINOR 2): this gate serves the
  field-and-method injection block only; the constructor arm is
  `annotated`-only and unaffected. The gate reuses
  `isArcBeanClassShape` whose every arm already has its own guard set
  (K1–K4, K10/K56/K57, K45/K50, E17/E38 family) — the plan adds
  abstract-shape cells (K109b/K109c) alongside the enum ones, and the
  abstract-shape root-loss nuance above is recorded for BOTH kinds;
  the `@Path` disjunct is FAITHFUL: the arm admits the
  `@Path`-annotated TYPE ITSELF as a Quarkus REST resource (its own
  annotation block, the code's own arm contract — implementor
  inheritance is no part of the admission rationale; Jakarta REST
  3.1 §3.6 scopes annotation inheritance to METHOD annotations on
  superclasses/interfaces, DAgUe correction), and
  although interfaces cannot declare `@Inject` constructors, they CAN
  declare `@Inject` default methods (the interface-resource
  pattern: injection fires through the implementors that INHERIT
  the default method UN-OVERRIDDEN — an implementor overriding it
  without `@Inject` carries no initializer, Jakarta Inject; DAgUl
  correction), so the
  kind-blind `@Path` arm's default-method admission on interface
  kinds is the REAL member-side surface; the arm also admits
  interface `@Inject` FIELDS textually
  (C7vun/C-p0x corrections, rounds 13-14: the earlier "admits
  nothing on non-class kinds" claim was too strong, and the "cannot
  declare fields" half of the round-13 revision was too strong TOO
  — interfaces CAN syntactically declare `@Inject` FIELDS (implicitly
  public static final, JLS 9.3; never an injected field under CDI
  4.1 §3.6, which requires a NON-STATIC, NON-FINAL field of a BEAN
  CLASS), so the member-kind-blind arm's textual admission of
  interface `@Inject` fields is a documented over-approximation:
  observed by the kind-blind INJECT_FIELD scanner, admitted only
  through the textual @Path/candidacy arms; recorded so the next
  reviewer does not re-litigate);

Spring arms untouched everywhere (the recorded Spring
over-approximations, K7b etc.).

Scope nuance the gate carries deliberately (plan-review round 1,
finding 4): an `@Inject` member of an ABSTRACT bean-annotated class
is real only when a concrete subclass bean exists — with none, the
member is never injected and today's fact is fabricated; with one,
the injection rides the subclass bean and attributing it to the
abstract type is the #84/#94 inheritance-following family. The
unified predicate declines BOTH, matching the #159 direct-arm policy
(K16 precedent): abstention, root-loss side recorded in
RESOLUTION-238.

### 2.4 Item 4 — producer anonymous-range gate

`addProducerCandidates` skips methods whose declaration start lies
inside any anonymous range via
`SourceMetadataScannerTextLayer15.anonymousTypeContaining(file,
declarationStart(file, method.start())) != null` — the EXACT gate
`proxyTargets`/`routesForFile` carry (#159 item 3, inclusive bounds;
the range list covers `new X(){}` bodies and enum constant bodies
both). Disposition is the same as those sites: the anonymous owner is
unnameable in the text seam, so the producer candidate and any fact it
would materialize through an injection consumer ABSTAIN (no fabricated
top-level owner). The javac-index correlation path inside
`producerCandidate` is unaffected (it runs only for non-skipped
methods).

### 2.5 Item 5 — pin only

New characterization PIN cell (green today, probe-verified at RED
time): `package-info.java` with `@Vetoed` + a scoped concrete class
with an `@Observes` method in that package ⇒ the observer still EMITS
(the recorded over-approximation; the scanner excludes the descriptor,
so the text seam never sees the veto). FV1/FV2 receipts re-referenced,
not re-run. The javac-index `packageAnnotations` surface is NOTE-only
(flag-on seam exists, `JavacSourceSymbolIndex.packageAnnotations`) —
wiring it is NOT part of this plan.

### 2.6 Items 6/7/8 — records only

No production or test change. RESOLUTION-238 restates the receipts and
the guards (K59/K63, K68–K70, K81) and the bounded-out families.

## 3. Cell matrix (K105–K113, all in FrameworkEntrypointFactsTest unless noted)

| Cell | Item | Type | Shape | Expect |
|------|------|------|-------|--------|
| K105 | 1 | RED | abstract `@ApplicationScoped` base with TWO `@Observes` methods; concrete `@ApplicationScoped` subclass bean overrides ONE | base's NON-overridden method EMITS base-attributed (inherited-channel rule); the overridden one does NOT appear as a base fact; the child's own override EMITS direct-arm (three-way partition asserted) |
| K106 | 1 | RED | vetoed base (CR-3/F4 arm) with TWO `@Observes` methods; scoped concrete child overrides ONE | same partition on the vetoed corner (both arms served by the shared per-key witness) |
| K106b | 1 | RED | TWO bean-annotated children extend the base, each overriding a DISJOINT one of the two `@Observes` methods (review round 1 finding 2 — one fully clean child would NOT redden: today's type-level witness survives it) | per-key: EACH base method emits base-attributed (each key is clean in the other child); today ALL base observers decline, so the cell reddens |
| K107 | 2 | RED | UNSCOPED concrete class with canonical instance `@Scheduled` + own `@Observes` method | BOTH emit (schedule through the shape/raw arms as today; observer through the admitted scheduler evidence — today the observer declines) |
| K108 | 3 | RED | enum with `@ApplicationScoped` + plain method (Quarkus proxy scan) | NO quarkus-proxy fact (today emits) |
| K109 | 3 | RED | abstract class with `@ApplicationScoped` + plain method | NO quarkus-proxy fact (today emits; K60's abstract-supermethod assertion is the sanctioned edit covering this shape) |
| K109b | 3 | RED | abstract `@ApplicationScoped` class + an `@Inject` field of its type in a concrete bean (round 1 finding 4) | NO bean-candidate/match fact naming the abstract type |
| K109c | 3 | RED | abstract `@ApplicationScoped` class with an `@Inject` field AND an `@Inject` setter of its own (round 1 finding 4; round 2 MINOR 2 — the injected-method corner of the changed gate; the #84/#94 root-loss side recorded in §2.3; constructor arm is `annotated`-only, unaffected) | NO injection-point fact for either member |
| K110 | 3 | RED | enum `@ApplicationScoped` + an `@Inject` field of its type in a concrete bean | NO bean-candidate/injection match fact naming the enum (today the candidate fabricates the bounded-model target) |
| K111 | 3 | RED | enum `@ApplicationScoped` with an `@Inject` field AND an `@Inject` setter of its own (round 2 MINOR 2) | NO injection-point fact for either member (today `componentOrPath` admits both) |
| K112 | 4 | RED | top-level bean with an anonymous-class `@Produces` method + an `@Inject` consumer of the produced type | NO fact attributing the producer to the top-level owner (candidateId abstains with the anonymous range) |
| K112b | 4 | RED | enum bean `E { A { @Produces method } }` + an `@Inject` consumer of the produced type (round 3 finding 2 — the constant-body corner the range list provably covers but no cell tested; if the probe shows method enumeration excludes constant-body members, the probe result is recorded in K112's javadoc instead and this cell asserts that exclusion) | NO fact attributing the constant-body producer to the enum |
| K113 | 5 | PIN | `package-info.java` `@Vetoed` + scoped concrete class with `@Observes` in the package; the fixture resolves jakarta `Vetoed` the same way K87's does (harness annotation-set pattern, no extra dependency), and the scanner's descriptor exclusion (`SourceMetadataScannerState.isDescriptorSource`) means package-info never enters `files()` — no javac diagnostic path, no scan-global diagnostic blast radius; the PIN is text-seam-only by construction | observer still EMITS (the over-approximation pinned; scanner excludes the descriptor) |

Regression guards that must stay green by run: K16–K20, K24–K43
(#172 witness/resolution), K45/K47/K50/K55 (veto/consumer), K81/K82
(veto qualified arm, concrete vetoed base), K85–K88, K89–K95 (P2.14/
P2.15 families), K17/K93/K93b/K94/K95 (scheduler family), A9
(`JavacProxyTargetMigrationTest.anonymousOwnerDeclines`), the E-series
consumer/shape cells, and the 86 e2e scenarios (e2e census, plan
review round 2: no e2e expected-facts file asserts `quarkus-proxy` at
all; every abstract/enum `@ApplicationScoped` e2e fixture asserts
`framework_entrypoint` facts only; the one Quarkus e2e
`dependency_injection` scenario rides a concrete `demo.DefaultGreeter`).

SANCTIONED EDITS (the #159 four-flip precedent, RESOLUTION-159:151–157;
plan-review round 1 finding 1 — these cells assert exactly the
fabrication item 3 removes, each javadoc'd as the single remaining fact
the FV7/FV11 crash fixes kept):

- **K58** (`FrameworkEntrypointFactsTest` ~:8603): the
  `factIdCount(facts, "quarkus-proxy-") == 1` assertion for an
  `@ApplicationScoped` enum becomes `== 0`, javadoc amended to name the
  #238 item-3 gate.
- **K60** (~:8671-8674, with the `#name` follow-on per the javadoc at
  ~:8644-8647): the ONE-proxy-fact-each assertions for
  `EnumCompound#enumTick` and the abstract supermethod become absence
  assertions, javadoc amended likewise.
- **K61** (~:8719): the enum proxy-fact assertion flips to absence,
  javadoc amended.
- **K87 javadoc only** (round 1 finding 3, no assertion change): the
  cell javadoc's "TWO proxy_dispatch side facts" sentence — TRUE only
  while the vetoed base keeps a proxy fact — is corrected to record
  that the unified gate removes the base's proxy fact while the
  callee-scoped assertions are unchanged.
- **e2e doc-only, item 2** (round 3 finding 1):
  `quarkus-event-bus/observes-unscoped-decline/expected-facts.json`
  note + `PlainObservers.java` fixture javadoc — both record the R3
  residual in prose that GREEN_238_2 closes; assertions unchanged,
  content-only resource edit.

Each edit lands in the RED_238_3 commit and is RED until GREEN_238_3
(amend-RED disclosure per the #172/#159 convention — the inverted
assertions fail on the pre-fix code, exactly as the four #159 flips
did). Outside these four: no edits to existing cells; if any other
assertion contradicts corrected behavior, the plan is defective —
re-plan, never flip silently.

K105/K106 fixtures must not collide with the K87/Cvb naming slot; each
cell uses its own `quarkus-kNN` root (house convention).

## 4. TDD sequence (RED/GREEN per item; gates after every item)

1. **RED_238_1** (K105, K106, K106b on the pre-fix code — all three
   REDDEN today; K106b's disjoint-partial-override fixture is the
   round-1 finding-2 correction, without which it would stay green).
   **GREEN_238_1** (per-signature channel),
   mutation receipts (round 2 finding 1 — mv2 split because a plain
   "restore type-level admission" is either vacuous or inexact: the
   K87 base has NO witnessed key under per-key, so it never
   re-enters via the map): mv1 (per-key witness reverted to the
   type-level collision skip) ⇒ red exactly {K105, K106, K106b}; mv2a
   (gate witness degraded to MAP-ENTRY presence, key set ignored) ⇒
   red the OVERRIDDEN-method halves of {K105, K106}; mv2b (a subclass's
   colliding declaration no longer costs its key) ⇒ red by run
   exactly {K37a, K37b, K42, K87, K105, K106} — cell-granular, harmonized
   with RESOLUTION-238 (the first draft recorded it assertion-granular; same
   run). RECEIPT DISCLOSURE: the round-2 partition prediction omitted K42
   (the private-namesake pin of the SAME collision discipline — ArC's key
   ignores visibility, so the namesake must cost the key); the mutation
   reddens it correctly and the actual exact run is the receipt, per
   the mv10 corrected-run precedent.
   Receipts by run: mv1 ⇒ red exactly {K105, K106, K106b}, 319 green;
   mv2a ⇒ red exactly {K105, K106}, 320 green; mv2b ⇒ red exactly the
   six-cell set above, 316 green.
2. **RED_238_2** (K107) / **GREEN_238_2** (scheduler evidence
   admission + the finding-5 doc updates); mv3 (admission dropped) ⇒
   red exactly {K107}, 322 green (receipt by run); K17/K93/K93b/K94/
   K95 green by run through the full-lane adapter-test PASS.
3. **RED_238_3** (K108, K109, K109b, K109c, K110, K111 + the four
   sanctioned edits, all RED on the pre-fix code — verified: 9 red
   in two focused runs after the K109b/K110 callee-shape correction:
   a type candidate's injection fact callee is `Type#<init>`, the
   first draft filtered the bare type and passed vacuously) /
   **GREEN_238_3** (three gates); receipts by run: mv4 (proxy gate
   reverted) ⇒ red exactly {K108, K109, K58, K60, K61}, 324 green;
   mv5 (candidate gate reverted) ⇒ red exactly {K109b, K110}, 327
   green; mv6 (injection gate reverted) ⇒ red exactly {K109c, K111},
   327 green; the unified predicate's own guard cells (K1–K4,
   K56/K57, E17/E38 family) green by run, all three surefire
   executions green (full adapter-test PASS, java-lint PASS).
4. **RED_238_4** (K112, K112b) / **GREEN_238_4** (anonymous gate);
   mv7 (gate dropped) ⇒ red exactly {K112, K112b}, 330 green
   (receipt by run).
5. **PIN_238_5** (K113, probe-verified green at RED time — lands with
   the RED_238_4 batch or its own commit; no production change).
6. **REFACTOR**: only if PMD forces placement changes (behavior
   identical, documented in the commit message).
7. **EVIDENCE_238** (gates run, mutation receipts, floor check:
   `make adapter-coverage` PASS at ≥0.85; RESOLUTION-238 written).

Documentation commits: PLAN-238 (this file), RESOLUTION-238 after the
review loops converge. Scratch probes live outside the tree (the
fa12ba9d lesson — zero scratch classes tracked).

Gates after EVERY item: `make adapter-test` zero failures; `make
java-lint` zero findings (pinned Temurin 17). After renaming/removing
any e2e fixture: `rm -rf target/test-classes/e2e` first (none planned).

## 5. Review protocol (owner-directed)

- Adversarial READ-ONLY plan-review subagent, grounded in Engram
  (recall + code search), CodeRabbit severity style; findings
  dispositioned in §6; loop with fresh subagents until a round finds
  nothing new and addressable. Target verdict PLAN-SOUND.
- Post-implementation: independent adversarial full-change review
  subagent(s) with the same grounding, loop until clean, THEN one more
  full round with a fresh subagent (the owner's doubled-loop
  instruction).
- Then: one PR referencing #238 (not merging), `@coderabbitai full
  review` posted after push, findings dispositioned, pipeline watched.

## 6. Plan-review disposition log (filled per round)

- **Round 1** (fresh subagent, READ-ONLY, Engram-grounded): verdict
  NEEDS-WORK — 2 MAJOR, 3 MINOR, 3 NIT; all eight folded. F1 (MAJOR:
  K58/K60/K61 assert exactly the item-3 fabrication) ⇒ §3 sanctioned
  edits + mv4/mv5/mv6 partitions extended. F2 (MAJOR: K106b's clean
  child would not redden) ⇒ fixture changed to disjoint partial
  overrides. F3 (MINOR: K87 javadoc staleness) ⇒ sanctioned
  javadoc-only edit. F4 (MINOR: item-3 matrix under-coverage) ⇒
  K109b/K109c abstract-shape cells + the §2.3 scope nuance. F5 (MINOR:
  R3 docs become false) ⇒ folded into GREEN_238_2. F6/F7/F8 (NITs:
  K113 javac note, map boundary conditions, @Path faithfulness
  record) ⇒ §3/§2.1/§2.3.
- **Round 2** (fresh subagent, READ-ONLY, Engram-grounded): verdict
  NEEDS-WORK — 1 MAJOR, 1 MINOR, 3 NIT; all five folded, and the
  reviewer traced the full K16–K95 fixture set, the quarkus-proxy
  assertion census, and the e2e lane with ZERO design defects found.
  F1 (MAJOR: mv2's partition unachievable — the K87 base has no
  witnessed key under per-key, and a collision-dropping formulation
  also reddens K37a/K37b) ⇒ mv2 split into mv2a/mv2b with exact
  partitions. F2 (MINOR: K109c/K111 never exercise the
  method-injection corner) ⇒ fixtures gain `@Inject` setters;
  constructor-arm scope noted. F3 (NIT: proxyTargets downcast
  plumbing + test-visible signature) ⇒ §2.3 named the mechanism, no
  signature change. F4 (NIT: same-name map semantics + `Map.get` NPE
  wording) ⇒ union-merge mandated, `getOrDefault` lookup. F5 (NIT:
  e2e stay-green claim was assertion without census) ⇒ census result
  recorded in §3.
- **Round 3** (fresh subagent, READ-ONLY, Engram-grounded): verdict
  NEEDS-WORK — 2 MINOR, both folded; every other audited surface
  clean (internal coherence of all mutation partitions, the cross-
  suite census beyond FactsTest/MigrationTest — 15+
  `dependency_injection` cells all concrete, e2e has zero
  `@Produces`, zero item-4 anonymous producers anywhere, no hidden
  scan-global diagnostic). F1 (MINOR: item 2's stale-doc fold named 2
  of the six falsified sites; two are test resources the zero-edit
  rule left unsanctioned) ⇒ exhaustive six-site list (four main-code
  + two e2e, verified exhaustive by tree sweep; count corrected in
  round 4), e2e note + fixture javadoc sanctioned doc-only. F2
  (MINOR: the enum-constant-body producer corner claimed covered but
  untested) ⇒ K112b added, mv7 partition extended.
- **Round 4** (fresh subagent, READ-ONLY, Engram-grounded): verdict
  NEEDS-WORK — 1 MINOR + 1 NIT, both folded; all round-3 folds
  verified against the tree (site citations re-checked, K112b
  reachability proven: `extractMethods` :26-47 is a flat regex over
  the masked source so constant-body methods are enumerated, and
  `factOwner` attributes them to the enum today; §4 gate list
  matches AGENTS exactly, supply-chain/license lanes confirmed
  non-per-PR by merged-PR convention). F1 (MINOR: item 1's own
  javadoc falsification escaped the doc-fold discipline rounds 1-3
  applied per-item) ⇒ GREEN_238_1 doc fold added for the
  `InheritedObserverScanning` class javadoc :23 + method javadoc
  :40-48. F2 (NIT: §6 site count 7 vs the actual 6) ⇒ counts
  corrected everywhere.
- **Round 5** (fresh subagent, READ-ONLY, Engram-grounded): verdict
  **PLAN-SOUND** with 2 NITs, both folded: N1 (GREEN_238_1/238_2
  javadoc rewrite ranges overlapped on the method javadoc) ⇒ §2.1
  narrowed to :23 + :40-43 with final-form-at-GREEN_238_1 wording and
  §2.2 given exclusive ownership of :44-47; N2 (§7 said "three
  rounds" against §6's four) ⇒ counts reconciled.
- **Round 6**: not run — the loop is COMPLETE at round 5 (verdict
  PLAN-SOUND; NIT folds are one-line doc corrections verified by
  read-back, not design changes). Implementation proceeds per §4.

## 6b. Post-implementation review log (owner-directed loops)

- **Post-impl round 1** (fresh subagent, full-diff, Engram-grounded):
  verdict NEEDS-WORK — 1 MAJOR, 4 MINOR, 2 NIT; all seven folded.
  F1 (MAJOR: origin/main advanced through #236/#239 while this branch
  was in flight; #239 added its OWN K96 cell with receipt vocabulary,
  colliding with this branch's) ⇒ rebased onto origin/main
  (045ace23); this branch's series RENUMBERED K96–K104 → **K105–K113**
  (K97b→K106b, K100b/c→K109b/c, K103b→K112b) across the test file
  (methods, fixture roots, javadocs — main's k96DirectStatic cell
  untouched), §3/§4 of this plan, RESOLUTION-238, and every commit
  message's receipt vocabulary (msg-filter rewrite before push).
  #239's K33/K96-static javadoc upgrade in `isAbstractObservesBeanBase`
  was merged into the restructured file during the rebase — the
  staticness-blind per-key channel is CONSISTENT with #239's receipts
  (no staticness filter on either ArC walk). F2 (dangling gateAllows
  javadoc) ⇒ one-liner moved. F3 (three stale test texts citing the
  dead `inheritedObserverBases`/`concreteSubclassBeanExists` names —
  one assertion message at FactsTest :7418, two javadocs) ⇒
  sanctioned doc-only micro-edits (added to the sanctioned list
  below). F4 (a FOURTH position-blind factOwner consumer — generated
  source facts, `generatedMethods` had no anonymous gate) ⇒ FIXED
  with the same gate + cell **K114** (JavaAnalysisAdapterTest;
  mv8 receipt); AMENDMENT INCIDENT (disclosed in the amendment
   commit, the in-code generatedMethods comment, and RESOLUTION-238's
   ledger): the finding-4 gate was lost from the fold commit by the
   post-mv8 git checkout (which restored the pre-gate INDEX version,
   since the gate had never been staged) and the full-lane SOOTUP
   execution caught it through K114 -- re-committed byte-identically
   in the round-1 amendment; the mv8 receipt stands (red exactly
   {K114} taken on the pre-loss gate; the full-lane K114 failure
   against the pre-amendment state IS the negative control
   re-proving the red side). F5 (the unified predicate declines
   bean-annotated
  implicit/compact files — a `typeDeclaration` presence requirement
  the old annotation-text gate did not have; root-loss direction) ⇒
  recorded in RESOLUTION-238's residuals. F6 (per-method
  QuarkusGateEvidence allocation) ⇒ hoisted: the no-witness record is
  scan-constant, the per-method record allocates only when a witness
  fires. F7 (mv2b phrasing granularity) ⇒ harmonized cell-granular
  everywhere.

  Post-impl round-1 sanctioned additions to §3's edit list: the three
  F3 micro-edits (message + javadocs, behavior-identical), the K96→
  K105ff renumber of this branch's own cells, and the K114 cell (new
  file section in JavaAnalysisAdapterTest, mv8-guarded).

- **Post-impl round 2** (fresh subagent, full-diff, Engram-grounded):
  verdict NEEDS-WORK — 2 MAJOR, 2 MINOR, all four folded as text-only
  repairs (no behavior change, no new cell). F1 (MAJOR: six stale
  old-number citations the renumber missed — the two
  InheritedObserverScanning javadocs' "cells K96/K97/K97b", the K98
  mentions in FrameworkEntrypointScanning/AutoAddScopeTypesScanning,
  and the two e2e resource notes) ⇒ rewritten to K105/K106/K106b and
  K107 (main's legitimate "K33/K96 pins" line in the #239 javadoc
  untouched). F2 (MAJOR: the renumber's line-addressed root swap hit
  the WRONG quarkus-k96 line — main's #239 cell got quarkus-k105 and
  our K105 kept quarkus-k96, contradicting the "main's cell
  untouched" disclosure) ⇒ roots swapped back (ours quarkus-k105,
  main's verbatim quarkus-k96); the K105/K106 fixture CLASS names
  (Pb96/Pb97 family) keep their pre-renumber spellings deliberately —
  fixture-local, non-conflicting, recorded here. F3 (MINOR: the
  msg-filter renumbered BOTH sides of the fold narrative, corrupting
  "K96–K104 → K105-K113" into "K105-K113 → K105-K113" and main's
  "K33/K96-static" into "K33/K105-static") ⇒ the fold commit's
  message repaired by a second targeted msg pass (exact-string
  repairs, no general map). F4 (MINOR: the commit ledger cited
  pre-rebase hashes without saying so; the gates section said
  332/333 pre-merge FactsTest count) ⇒ RESOLUTION-238 labels the
  ledger hashes pre-rewrite and records the merged-tree 333/333.

- **Post-impl round 3** (fresh subagent, full-diff, Engram-grounded):
  verdict NEEDS-WORK — 1 MINOR + 1 NIT, both doc-lifecycle; folded.
  F1 (MINOR: the round-2 fold closed with a dangling gate-receipt
  promise — the in-tree EVIDENCE certified the pre-round-2 state) ⇒
  a final-state EVIDENCE_238 commit added on the post-fold tree
  (adapter-test 333/333 all three executions incl. the sootup lane
  against the re-committed generated gate, java-lint zero new,
  adapter-coverage 0.9300 vs 0.85), and the round-2 message's
  trailing "full gates re-run on this state follows" replaced by a
  msg-pass pointing at it. F2 (NIT: §6b's round-1 F4 entry omitted
  the amendment incident it references elsewhere) ⇒ the incident is
  now recorded in the canonical log, including the mv8-receipt
  validity argument (the full-lane K114 failure against the
  pre-amendment state is the negative control re-proving the red
  side).

- **Post-impl round 4** (fresh subagent, CONVERGENCE round,
  full-branch sweep): verdict NEEDS-WORK — 2 MINOR, both text-only,
  both folded. F1 (a SEVENTH stale renumber cite the round-2 repair
  missed: `witnessedObserverSignatureKeys` javadoc's "K97b" →
  K106b — the third site in the same class). F2 (no round-3 entry in
  §6b, and RESOLUTION-238's ledger never named the final
  EVIDENCE commit, leaving the superseded receipts as the pointer) ⇒
  this entry, plus the RESOLUTION ledger sentence naming the
  final-tree receipts commit. Round 4's reviewer stated the branch
  merits IMPLEMENTATION-SOUND after these folds; a final convergence
  round confirms.

- **Post-impl round 5** (fresh subagent, FINAL convergence
  certification): verdict **IMPLEMENTATION-SOUND** — all R4 folds
  verified on the tree, the 21-commit history coherent, no strays,
  no scratch files. The loop closed; the branch was pushed and PR
  #242 opened.

- **CodeRabbit PR round (round 6, public)** (`@coderabbitai full
  review` on #242 — 3 MINOR, no blockers; all three
  dispositioned): CR-1 (InheritedObserverScanning: the signature key
  treats different type spellings as non-colliding) ⇒ REPRODUCED,
  disposition = the DOCUMENTED under-match residual, now PINNED as
  the K116/K117 pair: the text seam cannot distinguish a
  same-erasure respelling (String vs java.lang.String — ArC
  collides, only the child registers) from a genuine overload
  (String vs Integer — ArC does NOT collide, both registrations
  real); dropping the witness for one would lose the other's REAL
  root, so the recorded resolution keeps the ArC-overload-faithful
  direction and K116 pins the over-approximated half visible (the
  base fact stays POSSIBLE, never a fabricated DEFINITE). [SUPERSEDED BY ROUND 9 for the
   flag-on arm: the owner-sanctioned index-canonical key flips K116
   to the ArC-true partition; the residual narrows to the
   opt-out/un-correlated set, still visible via K122.] CR-2
  (FrameworkInjectionScanning: the bean gate must apply to each
  injection member's DECLARING type, not the file) ⇒ REPRODUCED
  first-hand (K115 RED: a bean file's nested abstract member class
  and nested enum fabricated four injection facts through the
  file-level gate) and FIXED: `memberDeclaringTypeAllowed` gates
  each field/method injection member — a named nested owner is
  admitted only when IT is an Arc bean candidate (the unified
  predicate on the nested type's own block), anonymous "unknown"
  owners decline, top-level members keep the file-level decision,
  Spring arms unchanged. Three JavaAnalysisAdapterTest mechanics
  cells (fact-ID distinctness, nested binding selection, name
  ambiguity) were pinning the over-approximation with
  annotation-less nested owners inside `@Path` files (never ArC
  beans) — their fixtures now make the nested owners true
  `@ApplicationScoped` candidates (sanctioned fixture adaptation;
  the cells' counts, callers, binding ids, and the ambiguity
  under test are unchanged). mv9 receipt. CR-3 (K114 rides the
  scene-tagged class without building a scene) ⇒ MOVED to the new
  untagged `QuarkusGeneratedGateTest` (the default lane carries the
  JaCoCo agent too — no coverage loss; the pre-existing class-level
  tag on JavaAnalysisAdapterTest untouched).

- **CodeRabbit follow-up round (round 7, on the CR-2 thread — the
  INVERSE shape it re-opened):** CodeRabbit accepted the K115 fold
  but flagged the opposite case (marked NOT addressed): a CANDIDATE
  nested type inside a NON-CANDIDATE outer — the file-level
  `componentOrPath` gate short-circuits the whole field/method
  observation block when the OUTER fails, so an
  `@ApplicationScoped` static nested class inside an abstract outer
  (no `@Path`) never even gets OBSERVED; the fact-level gate cannot
  restore missing observations. Design (observation completeness,
  the AGENTS silent-skip principle; eligibility stays a FACT-layer
  concept):
  (a) SCANNER: for QUARKUS, the field/method injection scans run
  for EVERY file (no file-level short-circuit) — the SPRING path
  keeps its file-level `springComponent` gate; the constructor arm
  is UNTOUCHED (it is `annotated`-only at the scanner layer and
  never consulted the file gate — see the constructor-arm record
  below);
  (b) FACT: `memberGatewayAllows` becomes uniform — for Quarkus, a
  non-owner-equals-fileType owner gates its own candidacy (exactly
  as today), and a TOP-LEVEL owner gates through
  `componentOrPath(file)` (candidacy ∨ `@Path`) instead of the
  implicit trust in the (now absent) file-level pre-gate. Today's
  behavior is preserved for every existing shape: gate-passing
  files admit top-level members and candidate nested members, and
  decline nested non-candidates (K115); gate-failing files admit
  ONLY nested candidates (the new K118 shape) and decline
  top-level members and nested non-candidates.
  CONSTRUCTOR ARM (plan-review round 8 finding 2 — the factual
  correction): the constructor arm is `annotated`-only at BOTH
  layers — the scanner collects Quarkus constructor points from
  `annotated` classes with no `componentOrPath` consult
  (FrameworkInjectionScanning:43-44), and the fact layer exempts
  the constructor KIND from memberGatewayAllows entirely
  (BoundedFrameworkModel:118-124). A non-candidate owner's
  `@Inject`-constructor fact is therefore still admitted today — a
  deliberate over-approximation LOAD-BEARING in the e2e cell
  `late-loading/cdi-injection` (demo.App has no bean annotation and
  no `@Path`, and its `#<init>(Greeter)` fact is REQUIRED there;
  the pre-existing annotated-class channel). Nothing in this round
  changes that arm; the shape is PINNED visible by K119 (below) so
  the next reviewer cannot read it as an accidental hole, and the
  sentence a future implementer might act on ("the constructor's
  gate is the file-level one by construction" — the round-7 draft's
  false claim, struck here) is corrected: any restoration of a
  file-level constructor gate would redden the cdi-injection e2e.
  Cells: **K118** (RED — the CodeRabbit shape: abstract
  `@ApplicationScoped` outer WITHOUT `@Path`, an
  `@ApplicationScoped` static nested class with `@Inject`
  field+setter of a concrete bean ⇒ the nested members'
  dependency_injection facts EMIT; plus the outer's own `@Inject`
  members DECLINE — both directions in one fixture). **K119**
  (PIN, green today — the constructor-arm over-approximation made
  visible: an abstract `@ApplicationScoped` top-level with an
  `@Inject` CONSTRUCTOR over a concrete bean ⇒ the constructor
  fact still EMITS through the annotated-only arms while the same
  class's `@Inject` field form declines). Mutation receipts (each
  recorded as run-observed-matched, not asserted a priori):
  **mv10** (scanner relaxation dropped: Quarkus restores the
  file-level short-circuit) ⇒ predicted exactly {K118};
  **mv11** (memberGatewayAllows's top-level arm reverted to
  unconditional true) ⇒ predicted exactly {K109c, K111, K118}
  (K118's outer-decline half is enforced by exactly the mutated
  arm — plan-review round 8 finding 1) — RUN-OBSERVED: red by run
  exactly {K109c, K111, K118, **K119**}: the predicted set plus
  K119, whose abstract-class `outerField` decline rides the same
  top-level arm (the same round-8 finding-1 reasoning the reviewer
  applied to K118, not re-derived for K119's own decline half when
  K119 was added; the by-run set is the receipt, disclosed per the
  mv10 corrected-run precedent). Regression guards
  by run: K115 (nested non-candidates in a passing file),
  K109c/K111, K119, the three adapted mechanics cells (candidate
  nested owners in `@Path` files), the javac-parity local-owner
  cell (observations preserved — grown for previously
  gate-failing files, parity-neutral: both flag states scan the
  same larger surface), all Spring injection cells (their file
  gate unchanged), the SIX SCANNER-LEVEL quarkus
  injectionPoints() call sites (plan-review round 8 finding 4,
  amended by the post-impl round's finding 1 — the round-7 draft
  said "five" and missed one, and the cites were off by one:
  JavacFrameworkAnnotationMigrationTest:140/:695/:1037,
  JavacQualifierSentinelTest:464, JavacSymbolIndexDefaultOnTest:248,
  JavaAnalysisAdapterTest:3697 — the :1037 site is the
  `noneMatch("value")` absence cell, green and PROVABLY IMMUNE to
  observation growth: its rationale is the INJECT_FIELD regex SHAPE
  (the site is undiscoverable in BOTH flag states, per its own
  comment), not observation gating; all six listed so a
  scanner-level redden from observation growth is attributed by
  run, not discovered ad hoc), and the e2e
  `late-loading/cdi-injection` expectation (the constructor-arm
  load-bearing cell). Gates after GREEN + receipts: make
  adapter-test (all three executions), make java-lint, make
  adapter-coverage.

- **CodeRabbit round 8 (the two new MINOR threads on HEAD dd0df6ed,
  both consequences of rounds 6-7 — triaged with Engram, both
  reproducible on inspection):**
  F-A ("Exclude nested annotation values from observer matching",
  thread 4881338403): the parameter-position observer scan matches
  `canonicalAnnotationOccurrences` against the RAW `parameters()`
  text, so a nested annotation VALUE (`@Carrier(@Observes)`, where
  `Carrier.value()` is of annotation type `Observes` — javac puts no
  direct `@Observes` on the parameter, CR's JDK-17-probe confirms,
  the F1/K89 precedent shape) counts as an observer occurrence.
  Round 6's evidence admission (K107) is what un-hides it: an
  unscoped scheduler-promoted class now clears Gate.BEAN and the
  phantom observer EMITS where the pre-#248 bean gate declined the
  whole class. FIX: the F1 mask (`maskAnnotationArguments`, paren
  interiors only — a DIRECT `@Observes(during = TransactionPhase.IN_PROGRESS)` keeps its
  name token and still matches, K89's exact discipline) applied to
  the parameter-position block in `entrypointMethods` AND to the
  witness-side occurrence scan
  (`InheritedObserverScanning.observesMethodSignatureKeys` — a
  nested value there would mint a bogus witness key for the same
  seam — WITNESS-SIDE DISPOSITION (post-impl round-8 finding 1):
  the witness-side mask is DEFENSE-IN-DEPTH by construction — a
  phantom witness key alone cannot emit a fact because the MINT-side
  mask (`entrypointMethods`) already blocks the phantom's
  `addMatchingMechanisms` occurrence at the gate-passed method, so
  a witness-side-only mask drop reddens NO cell (verified by the
  reviewer's trace); the pin cell **K123** (abstract bean base with
  a `@Carrier(@Observes)` parameter + concrete bean subclass => NO
  inherited-observer fact) holds under the two-layer guard, and the
  plan records the reasoning so the next reviewer does not read the
  witness mask as an independently-killed change. TYPE-USE RESIDUAL
  (finding 4, recorded): a paren-free `@Observes` in a parameter
  TYPE position (`List<@Observes String>`) is not masked — but that
  source is ILLEGAL with the real annotation (`@Target(PARAMETER)`),
  so it is outside the compiling-archive contract, out by record.
  The mv12/mv13 receipts (finding 3): taken in this branch's
  session (the plan's predicted partitions matched by run; the
  earlier-session /tmp path names were not carried forward — the
  commit messages at 02e82d01/646f77e9 carry the exact partitions,
  and the plan's receipt line records them by construction).
  Cell **K120** (RED: unscoped class with instance
  `@Scheduled` + `@Carrier(@Observes String)` parameter — the
  schedule EMITS, the phantom observer DECLINES; PIN half: direct
  `@Observes(during = TransactionPhase.IN_PROGRESS)` still EMITS, proving the mask keeps
  argumented direct forms). mv12 (mask dropped) ⇒ predicted red
  exactly {K120}.
  F-B ("Nested `@Path` resources lose their injection facts",
  thread 4881338425): round 7's nested-owner arm admits only
  `isQuarkusBeanCandidateDeclared` (scope/stereotype/named) — a
  `public static` nested class annotated only with `@Path` fails,
  while Quarkus REST treats `@Path` classes as beans: their
  `@Inject` members are REAL injections the pre-round-7 file gate
  kept (the file-level `@Path` disjunct admits the whole file when
  the outer passes). Round 7 regressed them. FIX (per the finding's
  scoping, NOT in the shared `isQuarkusBeanCandidateDeclared`): the
  nested arm of `memberGatewayAllows` additionally admits
  `isArcBeanClassShape(owner) ∧ hasAnnotation(the owner's own
  type-annotation block, "Path")` — the shape keeps the
  abstract/local/vetoed/non-static-member exclusions, the simple
  `hasAnnotation` matches the file-level arm's exact (non-canonical)
  rigor, referenced as an inherited F1-family residual, not
  extended. Cell **K121** (RED: `@ApplicationScoped` outer with a
  `public static` nested `@Path`-only class carrying `@Inject`
  field+setter of a concrete bean ⇒ today declined, must EMIT after
  the fix; the K115 nested non-candidate guards unchanged). mv13
  (nested `@Path` disjunct dropped) ⇒ predicted red exactly
  {K121}.
  Regression guards by run: K89 (the F1 mask precedent), K107 (the
  scheduler evidence), K115/K118/K119 (the injection member-gate
  family), K116/K117, the @Path file-level cells, the six scanner
  lane sites, e2e. Receipts run-observed-matched. Gates after
  GREEN + receipts: make adapter-test, make java-lint,
  make adapter-coverage.

- **Round 9 (owner direction on the CR-1 thread, 2026-12-11): the
  under-match residual closed for FLAG-ON runs via index-canonical
  signature keys.** The javac index has been default-armed since #66
  (`flpath.java.symbolindex=false` is the opt-out; no lane sets it —
  every lane sees the flag-on partition); the residual
  survived only because `observerSignatureKey` compares parameter/
  return TYPE TEXT and never consults the index. Design:
  `InheritedObserverScanning.observerSignatureKey` becomes
  flag-aware — when `JavacSourceSymbolIndex.enabled()` and the
  method correlates
  (`JavacMemberCorrelation.of(scanner).correlatedMethod(file,
  ownerTypeFor(file, method), method)`, the #77/#90 owner
  normalization the producer/member seams use), the key renders the
  correlated member's CANONICAL parameter types and return type;
  un-correlated members keep the text key. Single source: every key
  site (the witness map builder, `declaresSignature`, the gate-side
  `witnessedFor`) flows through the one helper, so all three stay in
  the same key domain per arm.
  Cross-domain false-collision AUDIT (plan-review round 9 finding 5):
  [SUPERSEDED BY ROUNDS 10/12: the round-10 K125 obscuring
  counterexample disproved the "ArC-correct by construction" claim
  for cross-domain collisions, and the implementation now separates
  the key domains via the \u0001 tag; the cross-domain audit holds
  only for the pre-tag text/canonical coincidence, not across the
  tagged domain boundary. The corrected record: canonical-to-text
  comparisons are NEVER equal (by the tag), same-domain comparisons
  are tag-invariant.] Original text for the historical record:
  a text key can equal a canonical key only when the raw spelling
  already IS the erased qualified name
  (`shapes.canonicalType(variable.asType())` renders the erasure,
  JavacSourceSymbolIndex:1074-1081/:900) — which implies
  same-erasure, so any collision across domains is ArC-correct by
  construction; a member that fails to correlate falls OPEN to text,
  keeping the witness (root loss of a REAL DECLINE and an extra over-approximated base fact (the K122/K122b partition shows BOTH directions: the fallback KEEPS a root canonicalization would decline AND RETAINS an extra base fact)). Arm-build
  blast radius: `JavacMemberCorrelation.of` is a trivial per-call
  2-field ctor; the index builds at most once per context (the
  CACHE at JavacSourceSymbolIndex:118-125); observer-only scans
  newly arm the javac build per context, and the #62 abstention
  channel never enters `scan.diagnostics()`
  (JavacMemberCorrelation:26-28) — no DEFINITE-promotion blast
  radius. Consequences:
  - **K116 flips (owner-sanctioned)**: the respelling shape
    (`String` vs `java.lang.String`) now collides through canonical
    erasure — the base's observer DECLINES and the child's emits,
    the ArC-true partition, under the DEFAULT (flag-on) run. The
    flip's section comment, cell javadoc, and assertion-message
    rewrites are zero-edit-rule exemptions sanctioned by this
    round-9 bullet itself (amend-RED disclosure: the section's
    round-6 narration of the over-approximation as the recorded
    resolution is rewritten to the round-9 semantics). Note (#242
    round 16, DDbGD): no separate SANCTIONED-EDIT list exists —
    earlier wording pointed at one; this bullet is the sanction.
  - **K122/K122b (new cells, plan-review round 9 finding 1):** the
    flag toggle CANNOT live in the parallel unisolated FactsTest —
    K122 (the opt-out text residual: both emit) and K122b (the
    flag-on canary: the same respelling shape with the default flag,
    base declines — child emits) land in their OWN dedicated
    `@Isolated @Execution(SAME_THREAD)` class with the
    `Jep512LaunchProtocolFlagOffTest` pattern
    (`System.setProperty` + try/finally in the cell; since the
    round-13b/C-p01 rework `@AfterEach` is a NO-OP and each cell
    restores the INCOMING value with a post-cleanup comparison),
    named `ObserverSignatureKeyFlagStateTest`. K116 itself stays in
    FactsTest asserting the flag-on partition (no toggle: the
    default run IS flag-on; since round 14/C-p1k the cell is
    ASSUMPTION-gated on `JavacSourceSymbolIndex.enabled()` so a
    JVM-wide opt-out skips it instead of failing it). The class carries
    `@TestMethodOrder(MethodOrderer.MethodName.class)` —
    `@Execution(SAME_THREAD)` alone does NOT fix method order
    (plan-review round 9b F1); the orderer plus the
    `k122OptOut…`/`k122bFlagOn…` prefix naming makes
    K122-before-K122b hold by construction ('O' sorts before 'b').
  - **K117 unchanged under both arms**: a genuine overload stays a
    genuine overload canonically; asserted green by run under both.
  - The PLAN-172 record's residual scope NARROWS from "the under-match
    residual is generic specialization (different text, same erasure
    keeps the witness)" to the opt-out/un-correlated set; RESOLUTION-
    238's CR-1 disposition reworded accordingly; the ROUND-6 CR-1
    disposition sentence carries a supersession marker superseding
    the flag-on arm of that CR-1 disposition (the K116 flip is
    owner-sanctioned; plan-review round 9 finding 3, the round-4
    F2 precedent).
  Mutation receipts (run-observed-matched): mv14 (the canonicalization
  arm dropped — the helper reverted to text-only) ⇒ predicted red
  exactly K116's new base-decline assertion (and K122b's identical
  assertion in the flag-state class); **mv15 replaced per plan-review
  round 9 finding 2, and RE-VERIFIED after the round-13 C7vvk
  rework (the round-9 claim that a K122 leak reddens {K122b} was
  FALSE with the tautological armed-assertion K122b carried — it
  set the flag to true before checking it, so no incoming leak
  could reach its behavior). The verified-by-run receipt: drop
  ONLY K122's finally-restore and run the isolated
  `ObserverSignatureKeyFlagStateTest` class ⇒ the flag stays at
  `false` and K122's OWN post-cleanup leak check reddens exactly
  {K122}
  (expected: <null>, was: <false>; K122b green — its explicit arm
  masks incoming pollution by design, which is why the leak check
  lives in K122's cell).** Regression guards by run: the
  entire #172 family (single-collision cells use identical
  spellings, so canonical/text parity holds — K82/K87/K92-K95/
  K105-K107/K116/K117), Q2 (the argumented-form observer), K120
  (the parameter-position mask — the key parser reads RAW
  parameters text, the mask is detection-only, orthogonal), the
  flag-state hygiene cells (the migration lanes' off/on golden
  pairs), e2e. Gates after GREEN: make adapter-test, make java-lint,
  make adapter-coverage.

- **CodeRabbit round 10 (four new threads on 828523c1, all Minor,
  all four dispositioned; triaged with Engram):**
  CR-A ("Correct the fallback impact", docs plan — the K122/K122b
  partition shows the text-key fallback retains an EXTRA base fact
  over-approximation, not just root loss): ⇒ the plan's round-9
  residual text corrected to state both directions — the fallback
  KEEPS a real root that canonicalization would have declined
  (root loss of the decline), AND RETAINS an extra base fact in
  the respelling shape (the over-approximation K122 pins); the
  safe direction is the decline of the FABRICATION arm only, not
  the net fact count.
  CR-B ("Correct the mv15 mutation receipt", docs plan): ⇒ the
  plan's mv15 receipt wording already amended (the actual mutation
  removed BOTH the try/finally and the AFTEREACH); corrected.
  CR-C ("Mask annotation arguments before checking for @Path",
  REAL — FrameworkInjectionScanning memberGatewayAllows): the K121
  fix checks `hasAnnotation(declaringTypeAnnotationBlock(owner),
  "Path")` on the RAW block — a `@Wrapper(@Path("/unused"))` on an
  otherwise non-bean nested class matches (the @Wrapper(@Path)
  cells' false-positive residual, now EXTENDED by K121's new
  admission surface). FIX: apply `maskAnnotationArguments` before
  `hasAnnotation`, preserving direct `@Path("/nested")` (paren
  interiors masked, name token intact — the same F1/K89/K120
  discipline). Cell **K124** (RED: an unannotated outer with a
  `@Wrapper(@Path("/unused"))`-only nested class + @Inject field
  ⇒ NO injection fact; direct `@Path` nested K121 guard stays
  green). mv16 (the mask dropped from the @Path check) ⇒ predicted
  {K124}.
  CR-D ("Keep canonical keys distinct from text keys", REAL —
  InheritedObserverScanning.observerSignatureKey): the round-9
  canonicalization makes a TEXT key `java.lang.String` equal a
  CANONICAL key `java.lang.String` even when they denote DIFFERENT
  types — a package-name-obscuring child (`static class java {
  static class lang { static class String {} } }`) forces
  multi_type_file abstention (the child's key stays text), while
  the base canonicalizes; `declaresSignature` treats them as equal
  and kills the base's witness (a REAL root lost — the wrong
  direction). FIX: canonical keys carry a domain tag the text key
  cannot produce — prefix the canonical parameter types with `\u0001`
  (a character the raw text seam cannot produce in a type
  spelling), making a canonical-to-text comparison never equal. A
  canonical-to-canonical comparison of the SAME type still equals
  (the round-9 K116 flip preserved); a text-to-text comparison of
  the same spelling still equals (the opt-out K122 preserved).
  Cell **K125** (RED: the obscuring-codebase shape — base
  canonicalizes, child abstains to text, the base's only observer
  must still EMIT; previously the text/canonical collision killed
  the witness). mv17 (the domain tag dropped) ⇒ predicted {K125}.

- **CodeRabbit ROUND 12 (the deep full-review, 10 Minor threads —
  all Quick win):** triaged with Engram, all 10 reproducible on
  inspection. 4 docs-staleness, 3 real code, 3 test hygiene:
  F-1 (docs): the round-9 cross-domain audit (PLAN-238's
  "a text/canonical coincidental collision implies same-erasure
  … ArC-correct by construction") is SUPERSEDED by round 10's
  K125 obscuring counterexample and the \u0001 domain tag. Requires a
  supersession marker pointing at the correction.
  F-2 (docs): RESOLUTION-238's CR-1 disposition (:183-185) and its
  residual list do not distinguish the flag-on partition (K116: the
  base DECLINES) from the opt-out partition (K122: BOTH emit).
  Reword + supersedes.
  F-3 (docs): the "336/336" gate receipt predates rounds 8-11 (the
  test count is now 344). Label the tree each receipt covered
  and add the current-tree gate status.
  F-4 (docs): RESOLUTION-238 still says K114 lives in
  JavaAnalysisAdapterTest — it moved to QuarkusGeneratedGateTest.
  F-5 (code, REAL): a type-use-annotated anonymous allocation
  (`new java.lang.@Mark Object()` where @Mark targets TYPE_USE,
  legal Java 17) bypasses the anonymous-range scanner —
  `qualifiedIdentifierEnd` (TextLayer08:29-38) rejects `@` after
  a dot, no range is recorded, and the producer's anonymous gate
  (K112) does not fire. Fix: include the `@` token in
  `qualifiedIdentifierEnd`'s accepted post-dot characters.
  F-6 (code, REAL): the parameter-position block in
  `entrypointMethods` masks BEFORE stripping comments — the same
  order bug K124b found on the @Path side. `/* @Example( */
  @Observes /* ) */` blanks the real `@Observes` (commented parens
  pair) and `@Carrier(/* ) */ @Observes)` LEAKS the nested value
  (the mask stops at the commented close). Fix:
  `maskAnnotationArguments(stripComments(method.parameters()))` —
  strip first, then mask.
  F-7 (code, K124b ORDER BUG CONSEQUENCE): the @Path check at
  FrameworkInjectionScanning:195-199 is still
  `stripComments(maskAnnotationArguments(...))` — the WRONG ORDER.
  Fix: `maskAnnotationArguments(stripComments(...))`. K124b's
  fixture is strengthened (block comments that distinguish orders
  per the finding).
  F-8 (code): a nested auto-scope-promoted bean (unscoped static
  nested with instance `@Scheduled` or `@ConsumeEvent` inside a
  `@Path` outer) is not admitted by `memberGatewayAllows`'s nested
  arm — neither a scope candidate nor `@Path`-enabled — but the
  promotion makes it a real bean. Fix: admit members whose
  declaring type is in `AutoAddScopeTypesScanning`'s promotion sets
  (the same evidence the observer channel already consults).
  F-9 (test): K106b's `Wb.onKeptByFirst` is declared abstract but
  `Wc2` never implements it — the class cannot compile as concrete.
  Fix: give `onKeptByFirst` a body in `Wb` (both children still
  override exactly one each).
  F-10 (test): `ObserverSignatureKeyFlagStateTest` does not set
  the flag explicitly for K122b (a JVM started with the flag false
  makes it fail alone) and does not save/restore the caller's
  incoming setting. Fix: K122b explicitly sets the flag true;
  each test saves and restores the incoming value in a
  try/finally.
  Mutation receipts: mv18 (F-6: the parameter-position order
  reverted) ⇒ predicted red exactly {K126}; mv19 (F-7: the @Path
  order reverted) ⇒ predicted red exactly {K127}; mv20 (F-8:
  the auto-scope nested admission dropped) ⇒ predicted red exactly
  {K128}. Cells: **K126** (RED: the parameter-position comment
  shape — the direct @Observes under commented parens must emit,
  the nested @Carrier(/*) */ @Observes) value must decline);
  **K127** (RED: the block-comment @Path shape — the real @Path
  must survive, per the finding's exact fixture);
  **K128** (RED: the auto-scope nested bean inside a @Path outer
  — its @Inject members must emit).

- **Round-12 plan review (adversarial, READ-ONLY, Engram-grounded):
  verdict NEEDS-WORK — 4 MAJOR + 4 MINOR + 2 NIT, all 10 folded:**
  F1 (MAJOR): K129 + mv21 added for the type-use-annotated anonymous
  allocation (the fix ships no RED cell and no receipt — AGENTS TDD
  gate). F2 (MAJOR): the qualifiedIdentifierEnd fix CORRECTED — do
  NOT blindly accept '@' in the post-dot branch (the returned end
  would land at the annotation name, not the type name); DELEGATE to
  the existing INLINE type-use skipper — corrected (C-p08, round 14):
  the delegation actually implemented is
  qualifiedIdentifierEnd -> segmentAfterDot (the PMD-extracted
  helper) -> TextLayer08's OWN
  `skipInlineTypeUseAnnotations`, NOT TextLayer11's
  `skipTypeUseAnnotations` (a SEPARATE implementation, used only by
  TextLayer13; the two diverge genuinely — the inline version scans
  bare identifier/dot chars while TextLayer11 resolves the
  annotation name via `qualifiedIdentifierEnd`, whitespace-tolerant
  after dots) — then read
  the following identifier. Blast radius: qualifiedIdentifierEnd has
  exactly two callers (TextLayer13:134 target; TextLayer11:85 — the
  broadening only affects illegal @A.@B text). F3 (MAJOR): the
  promotion-set admission is placed BEFORE the top-level/nested
  split (one arm for both positions — the top-level promoted class's
  @Inject members are the SAME ArC beans as the nested; partial
  fix = AGENTS weakness-disposition violation). F4 (MAJOR): K124b
  left untouched (its trailing comment is order-indifferent); the
  order-distinguishing shape is K127's (crossing block comment
  /* @Example( */ @Path("/nested") /* ) */). mv19 amended: red
  exactly {K127} (not {K124b, K127}). F5 (MINOR): the doc comment
  at FrameworkInjectionScanning:188-194 (which says the RIGHT order
  while the code has the WRONG nesting) is fixed alongside the code.
  F6 (MINOR): memberGatewayAllows grows a QuarkusInjectionPromotions
  record (two Set<String> fields, the QuarkusGateEvidence precedent),
  computed ONCE per model build in BoundedFrameworkModel — never per
  injection point. GREEN message records the cost (two extra
  full files×methods passes) and the unchanged name-granularity
  residual. F7 (MINOR): fixture orthogonality recorded (K126 no
  @Path/no nested bean; K127 parameters comment-free; K128's nested
  class block comment-free). F8 (confirmed): F-9 is convention-only
  (the harness never compiles fixtures; giving onKeptByFirst a body
  does not touch signature-key semantics). F9 (NIT): F-10 saves and
  restores in BOTH flag-state cells. F10 (NIT): gate receipts written
  tree-state-relative, not as another absolute number.

## Post-CodeRabbit round 13 (the deep full review on HEAD 86cdad7c, 14 Minor)

Honest convergence assessment: each CodeRabbit full review is finding
MORE findings than the last (3 → 4 → 10 → 1 → 14). This is a
convergence signal that the changeset has grown too large for
round-by-round closure — each fix introduces new seams that the next
review explores. The disposition below balances safety (every
fabrication-direction finding gets a fix) against the practical
reality that Minor over-approximation residuals are the documented
norm for this codebase.

### Quick wins (fixed in this round)

| # | Severity | Type | Finding | Disposition |
|---|----------|------|---------|-------------|
| C7vub | Minor | docs | Plan's fallback text conflates absent witness and text-key fallback | Fixed (text corrected) |
| C7vun | Minor | docs | @Path interface claim wrong (can have @Inject default methods) | Fixed (claim corrected; further superseded by round 14's C-p0x — the fields half of THIS round's own correction was too strong, see the round-14 table) |
| C7vuu | Minor | docs | RESOLUTION-238 says memberDeclaringTypeAllowed (renamed) | Fixed (name + exceptions updated) |
| C7vvb | Minor | test | K126/K126b comments outside the parameter group | Fixed (fixture corrected) |
| C7vvk | Minor | test | K122b flag restoration doesn't detect K122's leak | Fixed (reworked round-13b/C-p01: the tautological armed-assertion REMOVED; each cell restores the INCOMING value and asserts it post-cleanup, so a broken restore reddens the leaking cell itself — `@AfterEach` is a no-op, each cell's try/finally owns the restore) |

### Code fixes (fixed in this round)

| # | Severity | Type | Finding | Fix |
|---|----------|------|---------|-----|
| C7vuz | Minor | code | @Carrier(@Scheduled(...)) nested value promotes the class | maskAnnotationArguments in both promotion builders |
| C7vu5 | Minor | code | @Note("@Fake(") string literal confuses the argument masker | maskStringLiterals before the argument mask at the parameter-position block |
| C7vvH | Minor | perf | witnessedFor computes keys for methods with no witness base | Skip when the map has no entry for the declaring type |
| C7vvP | Minor | perf | O(base_keys × child_methods) signature key recomputation | Precompute the child declared-key set per type |

Code-fix receipts (the follow-up session, HEAD after ed8103b5): the
C7vuz and C7vu5 PRODUCTION code landed at ed8103b5 — ed8103b5's own
message is explicit that its cells were still pending (“No test
cells for the three fixes yet”) — and the K127b cells (Scheduled
arm + the ConsumeEvent companion, the SECOND promotion builder's
cell of the C7vuz matrix) and the K127c cell land in THIS follow-up
commit, reworked per the adversarial plan review (the first drafts
omitted the canonical import and were never RED — the review caught
it before commit, RED receipts re-verified by run pre-commit):
C7vvH landed at ed8103b5 with NO dedicated cell — a DELIBERATE
deviation from ed8103b5's promised “the C7vvH performance
assertion”: the pre-filter is behavior-identical (getOrDefault-minus-
key-compute, phi-equivalent on the absent/empty path), guarded by
the existing witness cells (K105/K106/K106b/K123/K125/K126b), and a
timing assertion would be flaky by construction; C7vvP landed in the
follow-up commit as a REFACTOR (declaresSignature per-key probe →
declaredSignatureKeys one-pass precompute, one observerSignatureKey
computation per child method per witnessed base, instead of one per
base-key × child method per base)
— same cells guard it, no new cell (behavior-identical by
construction: a key is declared by the type exactly when some method
contained in the type carries it).

### Heavy lifts (DISPOSITIONED as documented residuals)

| # | Severity | Type | Finding | Disposition |
|---|----------|------|---------|-------------|
| C7vu- | Minor | code | Abstract @ApplicationScoped Base with @Inject field + concrete Child: ArC injects the Child's inherited members | The #84/#94 inheritance-following family (same as items 6-7 of #238) — the adapter's bounded model deliberately declines following inherited members; restoring them needs the inheritance machinery the issue scoped out |
| C7vvC | Minor | code | Producer-declaring nested beans (unscoped static Factory with @Produces + @Inject inside @Path outer) | Bounded follow-up — Quarkus BeanDeployment discovers the dependent bean, but the member gate has no producer-channel evidence; adding it needs the beanCandidates pipeline in memberGatewayAllows's input |
| C7vvL | Minor | code | Base correlates, child abstains (multi_type_file from an unrelated Helper class) → text/canonical key mismatch → the override is not suppressed | The \u0001 domain-tag residual's OPPOSITE arm: the tag correctly prevents a false collision, but it also prevents a TRUE collision when only one side correlates; documented for the un-correlated set (same scope as the K122 opt-out residual) |
| C7vvU | Minor | code | `@demo . Mark` whitespace around the dot in qualified annotation names (JLS 3.5) | Java 17 permits whitespace around the dot, but the inline type-use skip doesn't skip it; needs the whitespace-aware segment parser (a TextLayer08 enhancement, bounded but not a production-fix priority since no real codebase writes `java.lang. @Mark`) |

These residuals are recorded so they are visible, not silent — the
AGENTS principle. The three heavy-lift shapes (#84/#94 family,
producer-channel, asymmetric correlation) are all KNOWN
over-approximations/under-approximations in the decline direction,
consistent with the codebase's documented model.

## Post-CodeRabbit round-13 re-review (the four re-verified findings)

CodeRabbit re-checked HEAD 239aef56 and found that the round-13
"fixed now" docs/test items were NOT in the tree — the same
uncommitted-claim failure class as round 12 (dd11445a). All four
are re-implemented HERE, in the same commit as the code (no
claim-without-tree-text remains):

| # | Re-review finding | Re-implementation |
|---|-------------------|-------------------|
| C7vub | PLAN §2.1 fallback bullet conflates absent witness and the K122 text-key fallback | Bullet split into TWO cases: (a) absent witness ⇒ `witnessedFor` false ⇒ `Gate.BEAN` declines outright (plain root loss, F3 discipline); (b) the K122 fallback applies ONLY when a text witness was minted — keeps a root canonicalization would decline AND retains the extra base fact |
| C7vun | "interfaces cannot declare @Inject members / the @Path arm admits nothing on non-class kinds" is too strong (interfaces CAN declare @Inject default methods) | All THREE passages corrected: PLAN §2.3 bullet, RESOLUTION-238 item 3, and the production comment in `FrameworkInjectionScanning.componentOrPath` — admission on interface kinds is limited to the real default-method shape (comment-only; no behavior change) |
| C7vuu | CR-2's gate description omits promoted owners and shape-eligible nested `@Path` owners | RESOLUTION-238 item 2 rewritten to the full arm set as implemented: promoted (round 12 F-8, before the split) ∨ top-level `componentOrPath` ∨ nested Arc bean candidate ∨ shape-eligible nested `@Path` (round 8 F-B, F1-masked, deliberately stronger than the raw file-level arm) |
| C7vvk | K122b's armedAssertion was tautological (set "true" then assert "true") — cannot detect a K122 leak | K122b's pre-analysis assertion REMOVED; BOTH cells now compare the post-cleanup property with the INCOMING value (null/false/true alike) after their own restore — a broken restore reddens the leaking cell itself. mv15 receipt re-verified by run (above) |

Adjacent same-commit receipts (not re-review items, carried so the
round-13 table above stays honest): the C7vvP precompute refactor,
the K127b (both promotion arms, Scheduled + ConsumeEvent) and
K127c cells, and this round's code-fix receipt paragraph.


## Post-CodeRabbit round 14 (the ten new threads on HEAD 434243a2)

Triage: 10 Minor threads — 4 REAL code bugs of ONE root cause (the
C7vu5 lesson: `maskStringLiterals` missing from the F1 chains THIS
PR introduced — the promotion builders, the nested-@Path arm, and
the K126b witness-side scan; a literal containing `( `+`@` before a
real direct annotation + a literal containing `)` after it blanks
the real token), 1 REAL perf follow-up (C7vvP's precompute still
walks every child method), 1 REAL test fragility (K116 assumes the
index the JVM may have opted out of), 1 comment-nuance, and 4
docs-accuracy items. Weakness-disposition audit of ALL
`maskAnnotationArguments` call sites: 4 of the @-literal-blind class
are THIS changeset's (AutoAddScopeTypesScanning x2,
FrameworkInjectionScanning nested-@Path arm, InheritedObserverScanning
witness-side scan) — all four are fixed here; the ~12 pre-existing
sites (TextLayer07/11/12/13/19, FrameworkLayer00, FrameworkMainMethodScanning
x2, ArcVetoScanning, CompactSourceFileDetection, SourceMetadataScannerFileExtracts,
FrameworkInjectionScanning:410) predate the PR and are recorded as
the documented codebase-wide F1-literal residual — a seam-wide
policy question (the K81 precedent: seam-wide or not at all), an
#243 follow-up candidate, not a silent skip. Census precision: the
PR added FIVE maskAnnotationArguments call sites; the fifth
(FrameworkEntrypointScanning:275) already carries maskStringLiterals
(the C7vu5 fix) and is not of the literal-blind class — recorded so
a future diff-counting review does not misread the four. The
plan-review round also found the file-level @Path disjunct
(FrameworkInjectionScanning, componentOrPath's
`hasAnnotation(file.classAnnotationBlock(), "Path")`) is a RAW
maskless occurrence lookup outside both the 4-site fix and the
12-site census — the same two-literal swallow applies to it in the
DECLINE direction (a top-level @Path file's whole injection fact set
silently voids); it gets the identical one-line interposition four
lines from the nested-@Path arm (cell K127h), not a residual.

| # | Type | Disposition |
|---|------|-------------|
| C-p0f | docs | witnessedFor uses `Map.get` + explicit null check, NOT `getOrDefault` (the pre-C7vvH wording survived in three places, and BOTH javadoc clauses are stale — the "Map.get's null return is never consulted" half is now exactly inverted): fix PLAN 2.1's fail-safe bullet, RESOLUTION-238 item 1, and the helper javadoc; the two remaining getOrDefault mentions (the round-2 F4 record and the round-13 C7vvH "getOrDefault-minus-key-compute" receipt) are HISTORICAL records and stay, said explicitly |
| C-p0x | docs | interfaces CAN syntactically declare `@Inject` fields (implicitly public static final, JLS 9.3; never an injected field under CDI 4.1 3.6 — an injected field is a NON-STATIC, NON-FINAL field of a BEAN CLASS, so an interface field fails all three criteria and is simply never injected — not a definition-error claim): the "cannot declare fields" half of the C7vun correction was itself too strong. PLAN 2.3 + RESOLUTION-238 item 3 + the componentOrPath comment record the honest residual level: interface `@Inject` fields ARE observed by the kind-blind INJECT_FIELD textual scanner and reach fact level only through the member-kind-blind top-level `@Path`/candidacy arms (K127h masked the disjunct's literals; member-kind blindness unchanged) — a bounded over-approximation; default methods are the real member-side surface |
| C-p01 | docs | the round-13 quick-wins table row (C7vvk "asserts the flag is armed") and the ~822 passage predate the rework: both now describe the @AfterEach no-op + per-cell incoming-value restore |
| C-p08 | docs | `qualifiedIdentifierEnd` delegates through the PMD-extracted `segmentAfterDot` to TextLayer08's OWN `skipInlineTypeUseAnnotations`, NOT TextLayer11's `skipTypeUseAnnotations` (a separate implementation used only by TextLayer13) — the two diverge genuinely: the inline version scans bare identifier/dot chars while TextLayer11 resolves the annotation name via `qualifiedIdentifierEnd` (Record the implemented approach + the layering constraint + the divergence; fix K129's javadoc and failure message, and TextLayer08's "the same logic" comment nuance |
| C-p1C | code | `maskStringLiterals` interposed in the ConsumeEvent promotion chain — `maskAnnotationArguments(maskStringLiterals(stripComments(...)))`; cell K127d (RED: direct `@ConsumeEvent` under `@Note("@c(")` ... `@End(")")` regains the promotion; the sibling observer's only bean evidence) |
| C-p1E | code | same interposition in the Scheduled promotion chain; cell K127e |
| C-p1G | code | same interposition in the nested-@Path arm of `memberGatewayAllows`; cell K127f (nested `@Note("@c(") @Path(P) @End(")")` resource keeps its injection fact) |
| (sibling) | code | same interposition in the K126b witness-side occurrence scan (InheritedObserverScanning) — the changeset's 4th site, not separately flagged; cell K127g (base `@Observes` parameters under the two-literal shape still mint the witness) |
| C-p1N | code | declaredSignatureKeys pre-filters by NAME: the base keys' name prefixes (before the first \u0000; both key domains start `method.name() + '\u0000'`, so key string equality IMPLIES name equality) form a set built ONCE per base inside `witnessedObserverSignatureKeys` and passed into the per-type walk; a child method whose name is not in the set is skipped before any correlation walk. Malformed-key boundary (AGENTS discipline): a base key with NO delimiter abandons the filter for that base entirely (fail-open — never substring(0, -1), never a sentinel that drops all children). Same-name overloads pass the filter and still collide per-key exactly as today; the K122 opt-out's text keys share the prefix shape |
| C-p1U | comment | observerSignatureKey's javadoc REWRITES two now-dead sentences (:314-318 claim cross-domain text/canonical matches happen and are "ArC-correct", and that un-correlated members "keep the witness, the root-loss direction, never fabrication" — with the \u0001 tag there are NO cross-domain collisions at all, and a one-side-correlated GENUINE override falls open so the base keeps an EXTRA fact, emitted at POSSIBLE — never a false DEFINITE): the honest direction pair replaces both sentences, and the \u0001 split's decline-side protection of K125's obscured overload is kept |
| C-p1k | test | K116 gates on `Assumptions.assumeTrue(JavacSourceSymbolIndex.enabled())` — with the JVM-wide opt-out the cell skips (the documented opt-out is K122's partition, and K122b stays the unconditional canonical canary); NO property toggling in the parallel FactsTest class |


## Round 16 — owner direction, restated: the four heavy lifts stay in #243

The owner has ruled: the FOUR heavy-lift findings (C7vu- inherited
injection sites, C7vvC producer-declaring nested beans, C7vvL
one-side-correlated override suppression, C7vvU whitespace around
dots in qualified annotation names) REMAIN in the follow-up issue
#243 as documented, visible residuals (decline-safe; each already
carries its in-thread disposition). EVERYTHING else is addressed in
THIS PR, and that is already the tree's state: the round-13
quick wins (C7vuz/C7vu5 production code + the K127b Scheduled and
ConsumeEvent arms, K127c) are fixed with RED-verified cells;
C7vvH/C7vvP landed (pre-filter + precompute, REFACTOR-verified);
all ten round-14 threads are fixed with cells or reworked records
(K127d/e/f/g/h, C-p1N, C-p1k, C-p0f/p0x/p01/p08/p1U); every open
thread except the four #243 findings carries a fix receipt
awaiting CodeRabbit's own resolution.


## Post-CodeRabbit round 15 (the seven new Minor threads on HEAD 088cc322)

All seven are Quick-win class by CodeRabbit's own tags — all are
addressed in THIS PR per the owner's direction (the four heavy stays
in #243). Three REAL code bugs from the same root family as round 14
(the mask/canonical discipline applied to more sites), one perf
ordering bug, one test-canonical defect, two docs corrections.

| # | Type | Finding | Disposition |
|---|------|---------|-------------|
| DAgUe | docs | "JAX-RS annotations are inherited by implementing classes (spec 3.6)" is a false rationale — 3.6 permits METHOD-annotation inheritance, not class/interface annotation inheritance | Both passages (PLAN 2.3, RESOLUTION item 3) reworded: the @Path arm admits the annotated TYPE ITSELF as a Quarkus REST resource; implementor inheritance is no part of the admission rationale |
| DAgUl | docs | "injection fires through any CDI bean implementor" is too broad — an implementor overriding the default method without @Inject kills the injection (Jakarta Inject) | ALL THREE passages corrected (PLAN 2.3, RESOLUTION item 3, AND the FrameworkInjectionScanning componentOrPath comment — the same three the round-13 C7vun round edited): injection fires through implementors that inherit the default method UN-OVERRIDDEN; the textual over-approximation stays |
| DAgUv | code | MEMBER-annotation shadowing: a class can import io.quarkus.scheduler.Scheduled AND declare its own member `@interface Scheduled` — JLS 6.4.1 makes the member shadow the single-type import, so the method's @Scheduled binds to the MEMBER, but canonicalAnnotationOccurrences checks only the import → FALSE promotion (fabrication-direction; the class's own @Observes admits) | FIX in canonicalAnnotationOccurrences (the single shared seam; both promotion builders, the observer scan, and every canonical site inherit it): when the occurrence's spelling is the SIMPLE name, reject it if the FILE declares a MEMBER type with that simple name — member-only and LOCAL-EXCLUDED (`!isLocalType`, the memberTypeShadowsImport/K90 discipline: a method-local namesake is in scope only inside its method and never shadows the header/parameter positions this seam reads, JLS 6.3), a member being a type CONTAINED by another declared type of the file. Fail-closed; fully-qualified spellings still match. RECORDED residuals: (a) file-wide over-reach — a member namesake in a SIBLING unrelated type of the file does not really shadow there but now declines real promotions (decline-safe); (b) the CROSS-FILE inherited-member shadow (the K91 shape generalized to Scheduled/Observes/ConsumeEvent) stays caught only by the veto arm's inheritedMemberTypeShadowsImport, not the shared seam. Cell K133 (RED): the member-shadow shape does not promote (the sibling observer declines); regression guards by run: K78/K79/K80/K81/K85/K86/K88/K90/K91 (the existing shadow family), Q3, the e2e lookalike scenarios. mv21: the member-shadow reject reverted ⇒ red exactly {K133} |
| DAgU0 | code | a default-package class NAMED `unknown` with an instance @Scheduled enters promotedTypes; anonymous injection fields also report owner "unknown" → the promoted branch admits ANONYMOUS members and fabricates `quarkus:injection:unknown#f(...)` facts | FIX, weakness-disposition COMPLETE (all three memberGatewayAllows arms share the collision): memberGatewayAllows gains an `anonymousPosition` boolean and declines it at the TOP of the Quarkus arm — one probe closes the promoted branch AND the top-level arm (owner "unknown" == file.typeName()) AND the nested arm (name resolution of a same-file "unknown"). The probe is DECLARATION-START-NORMALIZED exactly like the owner it protects: anonymousTypeContaining(file, declarationStart(file, injection.sourceOffset())) != null (the raw method.start() can anchor on a preceding ANONYMOUS body's closing brace and false-positive a real member). Computed by the single caller (BoundedFrameworkModel:148) per injection point; a REAL class named unknown keeps its own members admitted (identity for field offsets). Anonymous classes are never beans, so the decline is ArC-faithful. RECORDED residual: the MINT-side siblings (isBeanDeclared's quarkusBeanEvidenceTypes.contains and the witnessedFor map lookup admit an anonymous-body @Observes when a real `unknown` is promoted/witnessed) — different pipeline, #243-class, not silently skipped. Cell K134 (RED): the anonymous member declines while the real `unknown` class's own member stays admitted. Regression guards by run: K115/K118/K119/K121, the anonymous/producer cells K112/K113, e2e. mv22: the hoisted decline reverted ⇒ red exactly {K134} |
| DAgU8 | code | hasModifier masks arguments WITHOUT maskStringLiterals — `@Note("@c(") public static @End(")")` erases `static`; the nested shape checks then fail and a REAL nested bean's injection fact is lost | FIX: hasModifier runs the full chain maskAnnotationArguments(maskStringLiterals(stripComments(...))) — the single shared modifier helper, so every modifier check inherits; the swallow can only have been ERASING real modifiers (literals inside annotation parens were already blanked by the argument mask), so no existing green can flip. The former "~12 pre-existing sites" census wording updates: hasModifier (a TextLayer12 site inside that census) closes, TextLayer12's returnType and the other census sites stay the documented seam-wide residual. Cell K135 (RED): the finding's exact shape keeps the injection fact; ordinary-text control. Regression guards by run: the hasModifier feeders — AutoAddScopeTypesScanning:97's instance filter, FrameworkEntrypointScanning:468's hasStaticMemberEvidence, K93b/K107, the abstract/static shape cells K109/K115, K119. mv23: hasModifier's literal mask reverted ⇒ red exactly {K135} |
| DAgVI | perf | the witness pass builds canonical keys for EVERY observer method (correlation per method) BEFORE checking whether the owner can even be a base — 500 observers on a concrete bean = wasted correlation | FIX: isAbstractObservesBeanBase checked BEFORE observesMethodSignatureKeys in inheritedObserverSignatures (keys discarded for every non-base; eligible bases identical; concrete beans still emit through the direct scan). No cell — behavior-identical reordering under the green witness cells |
| DAgVR | test | K123's Wb123.java uses simple `@Observes` but imports nothing — the nested occurrence never canonical-matches, so the zero-fact assertion passes even with both masks removed (the cell pins nothing) | FIX: `import jakarta.enterprise.event.Observes;` added to Wb123.java; the cell then verifies by run — green with both masks in place AND red when both are removed (removing only the witness-side mask still leaves the mint-side guard effective, exactly as the cell's javadoc always claimed) |


Mutation receipts (all run-verified before the push): mv21 (the
member-shadow reject reverted) ⇒ red exactly {K133}; mv22 (the
hoisted anonymous decline reverted) ⇒ red exactly {K134}; mv23
(hasModifier's literal mask reverted) ⇒ red exactly {K135}; K123's
import fix verified both ways (green with the masks in place, RED
with BOTH the witness-side and mint-side masks removed,
witness-side-only removal still green — the cell finally pins its
defense-in-depth claim). DAgVI needs no cell: verdict-identical
reordering under the green witness cells (the C7vvH/C7vvP
precedent). Gates after GREEN + receipts: make adapter-test, make
java-lint, make adapter-coverage.


## Round 18 — the proactive class-sweep (kill the roots before round 16)

Per the owner's direction and the new AGENTS full-tree-review
instruction, the two recurring root-cause families are closed
across the WHOLE codebase in one sweep, designed and verified by
the full-tree adversarial review (every blind site's output
consumer audited — none reads literal interiors; a site-by-site
table in the review receipt).

RESCUE NOTE (the full-suite run earned its keep): the reviewer's
first design file-wide member-namesake guards, and the pinned
z23c10 cell (a JobBuilder namesake in a SIBLING top-level type is
OUT OF SCOPE at the usage — the true-binding case must ADMIT)
caught the over-reach the way the review process is supposed to.
Corrections folded before push: (a) the guard is
ENCLOSING-CHAIN SCOPED everywhere (memberTypeShadowsImportFor, the
memberTypeShadowsImport pattern — a member namesake shadows only
inside its enclosing type's body; z23c10's rule); (b) the QUARTZ
JobBuilder arm was ALREADY correctly scoped at its own receiver
site — the reviewer's "unguarded" claim was wrong; the redundant
file-wide gate is reverted; (c) the QUALIFIER TABLE needs NO
guard: the javac mirror's canonicalName cross-check already
declines any misresolved import, stronger than a textual scope
check; my redundant gate there is reverted; (d) the
canonicalAnnotationOccurrences signatures gain a NULLABLE owner:
the 10 direct callers pass their owner; the Spring stereotype
wrappers (no owner in hand) pass null and keep their pre-#242
behavior — the recorded residual, not silently skipped; (e) FMS's
Quarkus-runner gate is owner-scoped at the method's declaring
type. Mutation receipts re-verified after the rescue: mv21
(guard disabled) ⇒ red exactly {K133}; mv25 (producer gate
disabled) ⇒ {K142}; mv24 (root fix reverted) ⇒ {K130, K131,
K136}; z23c10 green throughout.

| Fix | Scope | Cells |
|-----|-------|-------|
| ROOT mask fix: `maskAnnotationArguments` becomes the full internal chain `argMask(maskStringLiterals(stripComments(source)))` — every call site inherits literal- AND comment-safety; the 9 remaining blind sites close; external chains stay (idempotent-harmless, proven by probe); NO site excluded (all consumers audited SAFE; FileExtracts:147's reversed outer order becomes harmless) | TextLayer07 maskAnnotationArguments | K130 veto-token erasure (false-DEFINITE direction — the highest-priority consumer), K131 whole-file method erasure (FileExtracts' reversed chain), K136 constructor-site erasure, K132 the idempotence/1:1-length/literal-free-byte-identity probe cell (the AGENTS never-by-inspection rule). COVERAGE TRIM RECORDED (#242 round 16, DDbGJ: the review-design cell list named K137/K138/K139/K140/K141, which were never written and K138's draft was deleted — the row claimed nonexistent cells): the un-listed per-site cells (TextLayer11 boundary overshoot, the returnType/parameter differentials, the repository-default shape) were consciously trimmed — the THREE written cells directly exercise the internal chain at three DIFFERENT consumers, every remaining site flows through the SAME single function, and the full suite is green; K138's arm is the recorded grammatically-unreachable case (next row) |
| Reachability non-issue records (verified empirically — an attempted K138 cell was RED for the WRONG reason pre-fix AND post-fix, i.e. its shape cannot legally match even masked, confirming unreachability): TextLayer13:187, FMS:361, AND FMS:182's C_STYLE_STRING_ARRAY matcher are grammatically unreachable by the forward-only swallow (keyword-first prefix; type-param section after all decl-annotations; the C-style pattern forbids any argument-bearing annotation position where literal-2 could legally sit) — recorded here; all three inherit the internal fix for uniformity | PLAN record only | none (K138's contrived draft deleted) |
| Namesake-class completion: the guard is ENCLOSING-SCOPED (memberTypeShadowsImportFor), NOT file-wide (the z23c10 rescue): `canonicalAnnotationOccurrences` gains a nullable owner param (10 direct callers pass it; the Spring wrappers pass null — the recorded pre-#242 residual); `cdiProducerAnnotation` gains the method's owner for its scoped member check + a CU-wide TOP-LEVEL guard that applies only to the on-demand import form (K142); the FMS Quarkus-runner arm is owner-scoped; the QUARTZ JobBuilder arm needs NOTHING (already scoped at its receiver site — a file-wide gate there is reverted); the qualifier table needs NOTHING (the javac mirror cross-check declines misresolutions, stronger than a textual scope check — javadoc records the design note) | TextLayer12 + FMS + FrameworkBeanScanning | K142 the Produces member-namesake decline; K133 stays red-green under the SCOPE change (the namesake cell's member is in the usage's own class); z23c10 green |
| Sentinel row (record, decline-direction): TextLayer17:187 lexicalOwnerNames drops a real class named `unknown` — safe over-abstention, same collision seen from the other side | PLAN row | none |
| Prose: TextLayer07:111 javadoc (internal chain order, idempotence contract, external-chain redundancy), ArcVetoScanning:62 stale line range, qualifier-table javadoc | docs + comments | none |
| OUT OF SCOPE: C7vu-/C7vvC/C7vvL/C7vvU and the mint-side `unknown`-sentinel siblings stay in #243 | | |


## Post-CodeRabbit round 17 (six new Minor threads on HEAD 91981f12)

Triage: 2 docs quick-wins, 3 code quick-wins (one sharing a
pre-existing Quartz twin the class-sweep missed — the
weakness-disposition class, both fixed), 1 PERF HEAVY LIFT
(CodeRabbit's own tag) dispositioned to #243 per the owner's
standing split rule.

| # | Type | Finding | Disposition |
|---|------|---------|-------------|
| DFTIN | docs | the correlation-residual summary (:1114) and the decline-safe claim (:1192) omit the extra-fact direction: base correlates, child does not → the witness ADMITS an extra base observer, not only declines | Both passages state both directions (the K122-family extra POSSIBLE fact, never false DEFINITE) |
| DFTIY | docs | the round-15 record still calls the anonymous-observer mint-side a #243-class residual — DDbGM fixed it in HEAD 91981f12 | PLAN:1217 marks the sibling FIXED; the FIS:201-205 comment states the POST-ROUND-19 tree per PLAN-REVIEW F4 (a "some arms remain" phrasing would be stale-on-landing once DFTIf lands in the same round): the mint loop fixed R16 (DDbGM), the promotion builders R19 (DFTIf), the entrypoint shape arms R19 (the F1 fold), the DFTIz base-side walk #243 — each arm a dated record, no dangling present tense |
| DFTIf | code | the PROMOTION mint: an ANONYMOUS @Scheduled method in a file whose top-level class is named `unknown` gets owner `unknown` — the shape check finds the real class, promotes it on a phantom schedule, and the real class's own observer emits with fabricated evidence | FIX at the promotion builders (weakness-disposition: BOTH): skip the promotion when the schedule's declaration position is anonymous (declaration-start-normalized, the DAgU0/DDbGM pattern). PLAN-REVIEW F1 FOLD — the sentinel class ALSO leaks through the ENTRYPOINT shape arms the promotion fix does not touch: a Quarkus anonymous @Scheduled rides Gate.BEAN_OR_DECLARED_STATIC's shape arm and an anonymous @ConsumeEvent rides the DECLARED_STATIC arm, BOTH minting the anonymous method's own fact with no promotion involved; the DDbGM guard extends from (QUARKUS, Gate.BEAN) to the anonymous-position declension across the entrypoint scan (the blanket skip: an anonymous class is never a bean or a member in any framework's bounded model); the SPRING registeredBeanTypes/springComponent channels are covered by the same skip, with the full suite the blast-radius guard. Cell K145 (matrix): the phantom promotion declines; the anonymous Quarkus SCHEDULE's own fact declines; the real `unknown`'s DECLARED schedule + promotion-backed observer still emit |
| DFTIp | code | STATIC `@Inject` fields produce injection facts — CDI never injects static (or final) fields, the very contract FIS:130-131 records; the PR's nested-owner admission widened a merge-base exposure CodeRabbit says to close EVERYWHERE | FIX in fieldInjectionPoints (PLAN-REVIEW F2 FOLD: the modifier is visible only by slicing structuralSource between the annotation group and the type group — group(1) is annotations alone) AND methodInjectionPoints (the existing hasModifier static probe): non-static, non-final field and the non-static method are the injection surface (CDI 4.1 3.6); applies to every owner, including the top-level shapes the merge base already emitted — a deliberate convergence to the recorded contract. No existing cell pins the old static behavior (grep-verified). Cell K146 (matrix): static FIELD, final FIELD, static METHOD all decline in both a nested bean and a top-level bean; the instance field and instance method in the same beans still emit |
| DFTIz | perf (HEAVY) | the correlation walk copies the same-file member list per base observer method — order-of-magnitude waste at 1,000+ observers; needs a name/kind/arity index built once per scan | DISPOSITIONED to #243 with an in-PR comment linking the thread; the C-p1N name pre-filter already bounds the CHILD side, this is the BASE side |
| DFTI5 | code | memberTypeShadowsImportFor's `ownerTypeName.startsWith(enclosing + "$")` misreads a REAL TOP-LEVEL type whose name CONTAINS `$` (e.g. `Repo$X` and `Repo` declared side by side, member `Query` inside Repo) as nested inside Repo → a valid imported @Query on Repo$X rejected, wrong repository rule selected | FIX at the CLASS (the pre-existing QuartzRegistrarSiteScanning.memberTypeShadowsImport carries the identical prefix test at :217; both twins and all six callers — Quartz receiver/registration, ArcVeto, InheritedSuperclassResolution, RepositoryLayer queryAnnotated, cdiProducerAnnotation, FMS runner — flow through the shared semantic). PLAN-REVIEW F3 SEMANTICS: the owner counts as nested only when its OWN declaration position lies inside the enclosing type's declaration span — LEFT-EDGE INCLUSIVE (enclosing.start <= owner.start < enclosing.end, so owner==enclosing self-containment keeps firing per z23c8/K133) — and the name-to-declaration resolution must be UNIQUE: a CU may legally hold a top-level `Repo$X` AND a nested member rendering to the same containing-name (TextLayer18's findFirst is order-dependent today), so ZERO or MULTIPLE matches are UNRESOLVABLE → fail closed to the prefix test. Cell K147: the `Repo$X`-named top-level type's imported @Query admits while the genuinely-nested twin still declines |


## 7. Confidence

**0.85** overall (pre-review 0.78 → 0.81 R1 → 0.84 R2 → 0.85 R3,
held through R4/R5; five rounds, zero design defects on items 1–5,
all findings documentation/matrix-completeness folds). Item 2:
~0.95. Items 3/4: ~0.87. Item 1: ~0.75 (residual risk is
implementation-slippage, not design). Items 5–8 (records/pins):
0.95.
