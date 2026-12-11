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
   K105/K106/K106b; union-merge for same-named bases, no empty-set
   entries, `Map.get` + explicit null/empty fail-closed lookup (the
   pre-C7vvH spelling was `getOrDefault`; C-p0f corrected).
2. **Scheduler promotions in the observer evidence channel (R3):
   FIXED.** `observerBeanEvidence` admits
   `schedulerAutoAddScopeTypes` (the one-line R3 fix, #238-sanctioned);
   the @Scheduled arm keeps `Set.of()` and gains nothing (K17
   discipline re-derived green). Cell K107; instance-only filter
   retained in the mirror (K93b).
3. **Proxy/registration gates' kind-blindness: FIXED at every audited
   site.** The weakness-disposition census found THREE
   annotation-driven `cdiBean` gates; all now use the unified
   `isQuarkusBeanCandidateDeclared` (findBeans candidate-loop model —
   Arc rejects enum/abstract/interface/vetoed/local/non-static-member
   kinds before bean-annotation discovery): `proxyTargets` (K108/K109),
   `FrameworkBeanScanning.addTypeCandidate` (K109b/K110), and
   `FrameworkInjectionScanning.componentOrPath` (K109c/K111; the
   constructor arm is `annotated`-only and unaffected; the `@Path`
   disjunct is faithful — masked with the full C7vu5 chain since
   #242 round 14 (K127h: literal-blindness closed, member-kind
   blindness unchanged); the arm admits the `@Path`-annotated TYPE
   ITSELF (implementor inheritance is no part of the rationale;
   Jakarta REST 3.1 3.6 scopes annotation inheritance to METHOD
   annotations); interfaces cannot declare
   `@Inject` constructors; they CAN declare `@Inject` default
   methods (injected through the implementors that inherit them
   UN-OVERRIDDEN — Jakarta Inject; the real
   member-side surface), and they CAN syntactically declare
   `@Inject` FIELDS (implicitly public static final, JLS 9.3 — never
   an injected field under CDI 4.1 §3.6, which requires a
   NON-STATIC, NON-FINAL field of a BEAN CLASS): the member-kind-
   blind arm's textual admission of those fields is a documented
   over-approximation — C7vun/C-p0x corrections, rounds 13-14). The
   abstract-class root-loss side (injection of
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
   injection consumer materializes the fact. Cells K112/K112b (the
   constant-body corner was plan-review round 3 finding 2 — the
   range list provably covers it; round 4 proved the members are
   enumerated and `factOwner` attributes them to the file's top level
   today).
5. **Package-level veto (`package-info` `@Vetoed`): KEPT residual,
   now pinned.** The scanner excludes `package-info.java` at
   selection (`isDescriptorSource`), so the text seam never sees the
   package veto (ArC 3.40.1 `isVetoed`'s second arm, javap 3662–3688,
   FV1/FV2). K113 characterizes the over-approximation visible (the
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

- K109b/K110's first draft filtered `callee ==` bare type and passed
  vacuously — a type candidate's injection fact callee is
  `Type#<init>`; corrected to `startsWith("Type#")` and re-reddened.
- mv2b's predicted partition omitted K42 (the private-namesake pin of
  the same collision discipline); the actual by-run set is the
  receipt, disclosed in PLAN-238 §4 (the mv10 corrected-run
  precedent).

## Mutation receipts (temporary production mutations, focused serial
FactsTest runs, exact partitions by run)

- **mv1** (per-key witness reverted to the type-level collision skip)
  ⇒ red exactly {K105, K106, K106b}, 319 green.
- **mv2a** (gate witness degraded to map-entry presence) ⇒ red
  exactly {K105, K106} — the fabrication-direction door type
  granularity would reopen.
- **mv2b** (colliding declaration no longer costs its key) ⇒ red by
  run exactly {K37a, K37b, K42, K87, K105, K106}, 316 green.
- **mv3** (scheduler admission dropped) ⇒ red exactly {K107}, 322
  green.
- **mv4** (proxy gate reverted) ⇒ red exactly {K108, K109, K58, K60,
  K61}, 324 green.
- **mv5** (candidate gate reverted) ⇒ red exactly {K109b, K110}, 327
  green.
- **mv6** (injection gate reverted) ⇒ red exactly {K109c, K111}, 327
  green.
- **mv7** (producer anonymous gate dropped) ⇒ red exactly {K112,
  K112b}, 330 green.

## Gates

- `make adapter-test` PASS zero failures after EVERY item (final
  merged-tree state: 333/333 FactsTest — main's #239 K96 joins the
  denominator with the renumbered K105–K113, Migration/sootup/
  large-archive lanes green across all three surefire executions;
  E2eScenarioSuiteTest 86/86).
- `make java-lint` PASS zero findings outside the reviewed baseline
  after every item (pinned Temurin 17.0.21.1). One transient PMD
  finding during item 1 (`ExcessiveParameterList` on the widened
  `gateAllows`) was resolved by the behavior-identical
  `QuarkusGateEvidence` record, disclosed in GREEN_238_1 (the AGENTS
  PMD-placement rule).
- `make adapter-coverage` PASS — "All coverage checks have been met"
  (JaCoCo `check@coverage-floor`, bundle line covered-ratio **0.9300**
  (15385 covered / 1158 missed) vs the 0.85 floor, mixed-JVM union
  over the 17-pinned suite + the armed JDK-25 java25 execution;
  re-run on the post-round-1 merged tree, identical ratio).

## CodeRabbit PR round on #242 (3 MINOR, no blockers — folded in-branch, PLAN-238 §6b round 6)

1. **CR-1, signature-spelling (InheritedObserverScanning):** kept as
   the documented under-match residual, SUPERSEDED by rounds 9-10
   for the flag-on arm: the owner-directed canonical signature key
   flips K116 to the ArC-true partition — the respelling collides
   through the javac index's canonical types, the base DECLINES.
   K122 pins the opt-out residual (both emit, the text-key
   under-match documented for the opt-out/un-correlated set only);
   K125 pins the obscuring-child domain-split (the \u0001 tag makes
   canonical-to-text never equal).
2. **CR-2, member-level injection gate (FrameworkInjectionScanning):
   FIXED.** `memberGatewayAllows` gates each field/method
   injection member's DECLARING type with the full arm set as
   implemented: an auto-add-scope PROMOTED owner (round 12, F-8 —
   admitted before the top-level/nested split), a TOP-LEVEL owner
   (the exact file-level `componentOrPath` decision, candidacy ∨
   `@Path`, since round 7), a named NESTED owner that is an Arc bean
   candidate (the unified predicate; "unknown" abstains), or a
   SHAPE-ELIGIBLE nested `@Path` owner without a CDI bean-defining
   annotation (round 8, F-B — a Quarkus REST resource is a real
   bean; the block carries the same F1+literal masked chain as the
   file-level arm since #242 round 14, K127h closed the former
   raw-arm asymmetry); Spring unchanged. Cell K115 (RED→
   GREEN, mv9); three JavaAnalysisAdapterTest mechanics cells'
   fixtures adapted with candidate nested owners (sanctioned — the
   annotation-less shapes never inject, and the cells' mechanics
   coverage is byte-preserved).
3. **CR-3, K114's lane membership:** moved to the untagged
   `QuarkusGeneratedGateTest` per the scene-lane convention; no
   coverage loss (the default lane carries the agent).

   Receipts: K115 RED (four fabricated nested-member facts) →
   GREEN; the full-lane adapter-test run caught the
   `JavacFrameworkAnnotationMigrationTest` local-owner parity cell
   (the scanner-level placement had removed its observations), which
   drove the gate's RELOCATION to the fact level — scanner
   observations complete, `BoundedFrameworkModel.injectionFacts`
   filters field/method points through `memberGatewayAllows`
   (constructor points exempt, Spring unchanged); the migration cell
   passes with its ORIGINAL fixture. mv9 receipt by run on the FINAL
   placement (gate dropped at the filter ⇒ red exactly {K115}, 335
   green). Final-tree gates: adapter-test PASS zero failures across
   all three executions (FactsTest tree-state-relative: 336/336 at
   the round-6 fold tree, 341/341 at the round-8 tree, 344/344 at
   the round-10 tree, 348/348 at HEAD 7dd89558 — each gate receipt
   in this section identifies its tree); QuarkusGeneratedGateTest
   1/1 in the default lane), java-lint PASS zero new findings,
   adapter-coverage PASS — bundle line covered-ratio 0.9300
   (15395/1158) vs the 0.85 floor.

## Residuals deliberately left

Items 5–8 above; plus the ones inherited unchanged from the #159/#172
records (generic-specialization under-match in the signature key,
multi-level inheritance, the #84/#94 family, FLPATH-5124 policy work),
and the bounded-out families the issue lists (#213, #231).

Post-implementation round 1 additions (root-loss direction, safe):

- **Implicit/compact-file delta of the unified candidate gate**
  (finding 5): `isQuarkusBeanCandidateDeclared` requires the
  declaring type's `typeDeclaration` to exist, which an implicit
  (compact-file) class does not have — a bean-annotated compact file
  now declines at the three item-3 gates for a SHAPE reason the old
  pure annotation-text gate did not have. Root-loss only, no pin
  added (the compact-file bean shape is rare and the decline is the
  safe direction); recorded so the delta is not silent.

## Post-implementation review round 1 (folded, PLAN-238 §6b)

1. **MAJOR — branch staleness / K-cell collision:** origin/main
   advanced through #236/#239 while this branch was in flight, and
   #239 added its own K96 cell with receipt vocabulary
   (`k96DirectStaticObservesOnConcreteBeanEmits`, RESOLUTION-213).
   Rebased onto 045ace23; this branch's series renumbered
   K96–K104 → **K105–K113** everywhere (test methods/roots/javadocs,
   PLAN-238, this record, and every commit message — msg-filter
   rewrite before push). #239's K33/K96-static javadoc upgrade to
   `isAbstractObservesBeanBase` was merged into the restructured
   file during the rebase; the per-key witness channel is CONSISTENT
   with #239's receipts (findBeans has no staticness filter on
   either walk — staticness-blind is the grounded behavior, and
   `witnessedObserverSignatureKeys` consults no staticness).
2. **The generated-source channel's position-blind owner (finding
   4): FIXED.** `generatedMethods` had no anonymous-range gate while
   `BoundedFrameworkModelGeneratedFacts` builds owners from the
   file-level `factOwner` — an anonymous-body method in a generated
   file fabricated the top-level mapper as its owner. The same
   gate as proxy/route/producer now abstains those members; cell
   **K114** (`QuarkusGeneratedGateTest.k114GeneratedAnonymousMemberAbstains`,
   mv8 receipt). The Spring @Bean/registration paths were verified
   safe (owners resolve through `typeContaining`, which returns
   "unknown" inside anonymous ranges).
3. **Stale-symbol test texts (finding 3):** the K17-region assertion
   message and two cell javadocs cited the dead
   `inheritedObserverBases`/`concreteSubclassBeanExists` names —
   rewritten (sanctioned doc-only micro-edits).
4. **Two NITs folded:** the dangling one-line javadoc restored onto
   `gateAllows`; the per-method `QuarkusGateEvidence` allocation
   hoisted (scan-constant no-witness record, per-method allocation
   only when a witness fires). mv2b phrasing harmonized
   cell-granular across PLAN and this record.

## Commit ledger

Hashes below are the PRE-REBASE/PRE-REWRITE originals as first
committed — the branch was rebased onto origin/main (045ace23) and
its commit messages renumber-filtered post-round-1, so the live
hashes differ (the subject lines match one-to-one; `git log
origin/main..HEAD` shows the rewritten set):

RED_238_1 f9202abc → GREEN_238_1 be8a04ac (+ receipt doc 6169b617) →
RED_238_2 f276cea5 → GREEN_238_2 7af78b65 (+ receipt doc f433be0e) →
RED_238_3 fde3217c → GREEN_238_3 af99fb43 (+ receipt doc f2072e4f) →
RED_238_4 + PIN_238_5 952469ae → GREEN_238_4 c6ce30ac (+ receipt doc
post-mv7). No REFACTOR commit: the one PMD-forced placement change
(the QuarkusGateEvidence record) landed in GREEN_238_1 and is
documented there. Post-implementation folds: REVIEW_238 round 1
(rebase + renumber K105–K113 + K114), round 1 amendment (the
generated-seam gate re-commit, disclosed), EVIDENCE_238 final
gate receipts, post-impl round 2 fold (review-finding text
repairs — see PLAN-238 §6b), post-impl rounds 3–4 folds (final-tree
gate receipts + the amendment-incident and round logs — see
PLAN-238 §6b; the final-tree receipts commit is the LAST
EVIDENCE_238 on the post-round-2-fold tree, superseding the earlier
merged-tree entry).
