# RESOLUTION-238 — Post-#159 follow-up candidates: dispositions and bounded fixes

Issue: project-lightpath/java-analysis-adapter#238 (umbrella; all eight
items receipt-anchored in RESOLUTION-159 Part 2 + PLAN-159
P2.13–P2.15.1 — the receipts were built on, never re-litigated).
Branch: `issue-238-entrypoint-followups` from `origin/main` (c0f5cbc1).
Plan: `docs/plans/PLAN-238.md` (five adversarial plan-review rounds,
R5 verdict PLAN-SOUND; zero design defects on items 1–5 across the
full fixture, cross-suite, and e2e censuses).

## Per-item outcomes (the issue checklist)

1. **Per-signature witness channel (R2): FIXED.**
   `InheritedObserverScanning.inheritedObserverSignatures` returns
   `Map<baseType, witnessed signature keys>`; a subclass's colliding
   declaration costs only ITS key (ArC's inherited-method walk dedupes
   per `MethodSignatureKey`), so the non-overridden base `@Observes`
   methods keep their inherited roots on BOTH the abstract- and
   vetoed-base arms. The map rides ONLY the Quarkus `@Observes`
   `Gate.BEAN` arm via `witnessedFor` (the same single-sourced key
   helper); type-level base admission is removed (per-plan mv2a
   proved it would fabricate overridden base methods). Cells
   K96/K97/K97b; union-merge for same-named bases, no empty-set
   entries, `getOrDefault` fail-closed lookup.
2. **Scheduler promotions in the observer evidence channel (R3):
   FIXED.** `observerBeanEvidence` admits
   `schedulerAutoAddScopeTypes` (the one-line R3 fix, #238-sanctioned);
   the @Scheduled arm keeps `Set.of()` and gains nothing (K17
   discipline re-derived green). Cell K98; instance-only filter
   retained in the mirror (K93b).
3. **Proxy/registration gates' kind-blindness: FIXED at every audited
   site.** The weakness-disposition census found THREE
   annotation-driven `cdiBean` gates; all now use the unified
   `isQuarkusBeanCandidateDeclared` (findBeans candidate-loop model —
   Arc rejects enum/abstract/interface/vetoed/local/non-static-member
   kinds before bean-annotation discovery): `proxyTargets` (K99/K100),
   `FrameworkBeanScanning.addTypeCandidate` (K100b/K101), and
   `FrameworkInjectionScanning.componentOrPath` (K100c/K102; the
   constructor arm is `annotated`-only and unaffected; the `@Path`
   disjunct is untouched and faithful — JAX-RS annotations are
   inherited by implementing classes and interfaces cannot declare
   `@Inject` members). The abstract-class root-loss side (injection of
   an abstract bean-annotated class's members is real only through a
   concrete subclass bean) follows the #159 K16 precedent: abstention,
   the #84/#94 inheritance-following family. `cdiBeanDeclared`'s own
   callers are protected/documented and unchanged.
4. **Producer-channel candidateId position-blindness: FIXED.**
   `addProducerCandidates` skips methods whose declaration start lies
   inside any anonymous range — the EXACT gate `proxyTargets` and
   `routesForFile` carry (#159 item 3, inclusive bounds). An
   anonymous-class or enum-constant-body `@Produces` no longer
   fabricates the top-level owner through `candidateId` when an
   injection consumer materializes the fact. Cells K103/K103b (the
   constant-body corner was plan-review round 3 finding 2 — the
   range list provably covers it; round 4 proved the members are
   enumerated and `factOwner` attributes them to the file's top level
   today).
5. **Package-level veto (`package-info` `@Vetoed`): KEPT residual,
   now pinned.** The scanner excludes `package-info.java` at
   selection (`isDescriptorSource`), so the text seam never sees the
   package veto (ArC 3.40.1 `isVetoed`'s second arm, javap 3662–3688,
   FV1/FV2). K104 characterizes the over-approximation visible (the
   observer still emits); modeling it needs package-declaration
   parsing and is unbounded for this issue. The flag-on javac
   `packageAnnotations` surface is noted, not wired.
6. **The `E$N` constant-subclass model: KEPT residual** (K59/K63 pin;
   anonymous-binary naming machinery is a feature, not a follow-up —
   full honesty needs the same machinery that would un-abstract the
   `new X(){}` position gates).
7. **Spring `@Inherited` listener restoration: KEPT residual**
   (K68–K70 pin; needs per-annotation primary-source receipts plus
   the #84/#94 inheritance-following machinery — tracked family).
8. **Qualified-spelling coincident-text policy: KEPT, untouched**
   (K81 pin; policy by record — revisiting must be seam-wide or not
   at all; not at all here).

## Sanctioned test edits (the #159 four-flip precedent)

- **K58/K60/K61** (assertion flips 1 → 0, each javadoc'd as the item-3
  fabrication the FV7/FV11 crash fixes left behind: an enum is never
  an Arc bean candidate, so no `quarkus-proxy` fact survives).
- **K87 javadoc only** — the "TWO proxy_dispatch side facts" sentence
  corrected (the unified gate removes the vetoed base's side fact;
  assertions unchanged, callee-scoped).
- **Two doc-only e2e resource edits** —
  `quarkus-event-bus/observes-unscoped-decline/expected-facts.json`
  note + `PlainObservers.java` javadoc restated the R3 residual in
  prose (assertions unchanged; the fixture is @Observes-only, so the
  Q5 decline is preserved; `target/test-classes/e2e` purged before
  the lane per the AGENTS mirror rule).

## RED-partition disclosures (no production change)

- K100b/K101's first draft filtered `callee ==` bare type and passed
  vacuously — a type candidate's injection fact callee is
  `Type#<init>`; corrected to `startsWith("Type#")` and re-reddened.
- mv2b's predicted partition omitted K42 (the private-namesake pin of
  the same collision discipline); the actual by-run set is the
  receipt, disclosed in PLAN-238 §4 (the mv10 corrected-run
  precedent).

## Mutation receipts (temporary production mutations, focused serial
FactsTest runs, exact partitions by run)

- **mv1** (per-key witness reverted to the type-level collision skip)
  ⇒ red exactly {K96, K97, K97b}, 319 green.
- **mv2a** (gate witness degraded to map-entry presence) ⇒ red
  exactly {K96, K97} — the fabrication-direction door type
  granularity would reopen.
- **mv2b** (colliding declaration no longer costs its key) ⇒ red by
  run exactly {K37a, K37b, K42, K87, K96, K97}, 316 green.
- **mv3** (scheduler admission dropped) ⇒ red exactly {K98}, 322
  green.
- **mv4** (proxy gate reverted) ⇒ red exactly {K99, K100, K58, K60,
  K61}, 324 green.
- **mv5** (candidate gate reverted) ⇒ red exactly {K100b, K101}, 327
  green.
- **mv6** (injection gate reverted) ⇒ red exactly {K100c, K102}, 327
  green.
- **mv7** (producer anonymous gate dropped) ⇒ red exactly {K103,
  K103b}, 330 green.

## Gates

- `make adapter-test` PASS zero failures after EVERY item (final
  state: 332/332 FactsTest, Migration/sootup/large-archive lanes
  green across all three surefire executions; E2eScenarioSuiteTest
  86/86).
- `make java-lint` PASS zero findings outside the reviewed baseline
  after every item (pinned Temurin 17.0.21.1). One transient PMD
  finding during item 1 (`ExcessiveParameterList` on the widened
  `gateAllows`) was resolved by the behavior-identical
  `QuarkusGateEvidence` record, disclosed in GREEN_238_1 (the AGENTS
  PMD-placement rule).
- `make adapter-coverage` PASS — "All coverage checks have been met"
  (JaCoCo `check@coverage-floor`, bundle line covered-ratio **0.9300**
  (15378 covered / 1158 missed) vs the 0.85 floor, mixed-JVM union
  over the 17-pinned suite + the armed JDK-25 java25 execution).

## Residuals deliberately left

Items 5–8 above; plus the ones inherited unchanged from the #159/#172
records (generic-specialization under-match in the signature key,
multi-level inheritance, the #84/#94 family, FLPATH-5124 policy work),
and the bounded-out families the issue lists (#213, #231).

## Commit ledger

RED_238_1 f9202abc → GREEN_238_1 be8a04ac (+ receipt doc 6169b617) →
RED_238_2 f276cea5 → GREEN_238_2 7af78b65 (+ receipt doc f433be0e) →
RED_238_3 fde3217c → GREEN_238_3 af99fb43 (+ receipt doc f2072e4f) →
RED_238_4 + PIN_238_5 952469ae → GREEN_238_4 c6ce30ac (+ receipt doc
post-mv7). No REFACTOR commit: the one PMD-forced placement change
(the QuarkusGateEvidence record) landed in GREEN_238_1 and is
documented there.
