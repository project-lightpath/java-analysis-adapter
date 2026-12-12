# RESOLUTION-238-seed — Fresh-seed dispositions for issue #238

The seed rebuild of PR #242's core (branch `issue-238-seed-dispositions`,
from origin/main 1b338df3). The full eight-item disposition record,
receipts, and the 18-round history live in the GRAFTED
`docs/plans/PLAN-238.md` + `docs/resolutions/RESOLUTION-238.md` (the
closed PR's records, byte-identical); THIS file resolves the SEED's
own TDD state. Plan: `docs/plans/PLAN-238-seed.md` (five adversarial
rounds, PLAN-SOUND at 0.91).

## Items 1-4 (FIXED, red/green by run at every step; gates after every step)

1. **Per-signature witness channel (item 1, R2)** —
   `InheritedObserverScanning.inheritedObserverSignatures` returns
   `Map<base, witnessed signature keys>`: a subclass's colliding
   declaration costs only ITS key (ArC's MethodSignatureKey dedupe);
   union-merged, no-empty-entry, C7vvH gate pre-filter, C-p1N
   child-side name pre-filter, C7vvP one-pass precompute, DAgVI
   base-eligibility ordering. `observerSignatureKey` is FLAG-AWARE
   with the \u0001 domain tag (K125); the witness rides ONLY the
   @Observes `Gate.BEAN` arm (`witnessedFor`, the QuarkusGateEvidence
   record); type-level base admission removed. Cells
   K105/K106/K106b/K116/K117/K122/K122b/K125; sanctioned micro-edits
   (:7418 message, K73/K94 javadocs).
2. **Scheduler evidence admission (item 2, R3)** —
   `schedulerAutoAddScopeTypes` joins `observerBeanEvidence` (K107);
   both promotion builders mask-chained and anonymous-skipped
   (K127b twins/K145); `scheduledTaskMethods` keeps the empty
   evidence/map pair (K17/K93b green by run).
3. **findBeans-shaped gates (item 3)** — the unified
   `isQuarkusBeanCandidateDeclared` at `proxyTargets`,
   `addTypeCandidate`, `componentOrPath` (K108–K111 incl. K109b/c);
   the file-level @Path disjunct mask-chained (K127h); the sanctioned
   K58/K60/K61 flips + K87 javadoc (amend-RED).
4. **Producer/generated position gates (item 4)** — the
   declaration-start-normalized anonymous gate at `addProducerCandidates`
   (K112/K112b) and `generatedMethods` (K114, QuarkusGeneratedGateTest,
   untagged); `segmentAfterDot` skips inline type-use annotations
   (K129). K113 (item 5) PINs the package-info `@Vetoed` residual.

**Member gate (the CR-2 family, closed with the items)** — complete
Quarkus field/method observation + uniform `memberGatewayAllows`
(K115/K118/K119 PIN/K121/K124/K124b/K127/K127f/K128/K134); the three
JavaAnalysisAdapterTest mechanics fixtures adapted (disclosed
re-placement; counts/callers/bindings unchanged).

**Mask discipline (S0, the owner-directed #246-F decision)** — the
internal C7vu5 chain in `maskAnnotationArguments`
(K130 fabrication-direction, K131/K136 lost-fact, K132 probe). This is
the design-in every new mask site rides; the KEY CONSEQUENCE is that
the old branch's external-chain order/literal bugs CANNOT exist in the
seed (mv18/mv19/mv23 are SUBSUMED — verified by run; the family's
partial-state kill is mv24, receipted at S0).

**Anonymous-'unknown' design-ins (the K144/K145 shapes)** — the
promotion builders (K145), the blanket entrypoint guard (K144), the
member gate's hoisted three-arm decline (K134). The sentinel ROOT is
#246-A scope (arm-guards are the reference scaffolding #246 will
delete); the mint-side observers-side siblings are #243-class,
recorded not silently skipped.

## Items 5-8 (residuals, as the issue requires)

- 5: K113 PIN (text seam never sees the descriptor file).
- 6/7/8: K59/K63, K68–K70, K81 guards cited; no code change.

## Mutation receipts by run (seed re-runs; superset deltas disclosed)

mv24 (internal chain reverted) ⇒ {K130,K131,K136} exact. mv3 ⇒
{K107 + 4 control halves} (by-run; old {K107} predates the cells).
K144/K120 withhold-probes RED at land point. mv1 ⇒ {K105,K106,K106b} +
{K43,K117,K122,K125 collateral}. mv2a ⇒ {K105,K106} exact. mv2b ⇒
{K37a,K37b,K42,K87,K105,K106} + {K116,K122b}. mv14 ⇒ {K116,K122b}
exact (text-only key: K116 green check — both directions held). mv15 ⇒
{K122} exact (compiling form). mv4 ⇒ {K108,K109,K58,K60,K61} exact.
mv5 ⇒ {K109b,K110} exact. mv6 ⇒ {K109c,K111} exact. File-mask drop ⇒
{K127h} exact. mv7 ⇒ {K112,K112b,K129-half} (K129 postdates). mv8 ⇒
{K114} exact. Type-use skip drop ⇒ {K129} exact. mv22 ⇒ {K134} exact.
mv20 ⇒ {K128} + K134's real half. mv13 ⇒ {K121,K124b,K127,K127f,K128}
(whole-arm drop). mv10 ⇒ {K118} + K134. mv11 ⇒ {K109c,K111,K118,K119}
+ K127h (first four match the old run-observed set). mv9 ⇒ the
eight-cell whole-gate set. mv16 ⇒ {K124} exact. K123 three-state
matrix: both-masks-off ⇒ {K123}; witness-only-off ⇒ green.

## Excluded (graft ledger §2; receipt with issue links, never fixed here)

- **#246-B**: the member-type-shadows-import family — the
  `canonicalAnnotationOccurrences` owner param/member-shadow reject,
  `memberTypeShadowsImportFor`, `ownerNestedInEnclosing`, the
  `cdiProducerAnnotation` guard (incl. the DDbGR wildcard sub-guard),
  FMS/Quartz/Configuration/Repository/TextLayer13 owner-arg machinery
  and adaptations, and cells K133/K142/K143/K147.
- **#246-C**: static/final injected-member contract (DFTIp) — the
  reference FIELD half carries the KNOWN OPEN DEFECT (INJECT_FIELD
  group(1) captures modifiers); both DFTIp hunks reverted; K146 not
  carried.
- **#246-D**: the base-side correlation-perf member index. The carried
  C7vvH/C7vvP/C-p1N child-side bounds came with the validated item-1
  state.
- **#246-E**: the remaining keyword scans (returnType,
  topLevelKeywordIndex; FMS's C-STYLE arm grammatically unreachable).
- **#243**: the four heavy lifts (C7vu-/C7vvC/C7vvL/C7vvU) and the
  mint-side unknown-sentinel siblings.

Boundary (verbatim): "Findings on pre-existing seams or on
review-loop-added code are #246/#243 scope — reply with the issue
link, never fix in-PR."

## PR #248 CodeRabbit round 1 dispositions (7 threads; receipts)

All seven verified first-hand against the code (HEAD c97c1aa3) AND
empirically probed end-to-end against compiled HEAD and compiled
merge-base classes (outside the tree). Plan of record:
`docs/plans/PLAN-248-review.md` (two adversarial review rounds,
PLAN-SOUND at 0.93).

- **T1 (member-shadow bypass on the scheduler promotion path) →
  #246-B.** The guard is absent by the ledger revert (K133/K142
  excluded); the exploitable shape requires a SINGLE-TYPE import
  (on-demand-import namesakes already abstain — canonicalImport
  consults explicit imports only, TextLayer06:59-87). The reference
  implementation of the guard (K133/K142) lives on
  issue-242-reference-material.
- **T2 (static/final @Inject fields) → #246-C.** `fieldInjectionPoints`
  has no modifier check by ledger revert; merge-base already emitted
  static-field facts for gate-passing top-level beans (probed); the
  reference field-half carries the KNOWN OPEN DEFECT (#246-C's own
  record: INJECT_FIELD group(1) captures the modifiers).
- **T3 (@Carrier(@Inject) as an injection marker) → #246** (the
  #246-E audit-rather-than-sweep family). Raw `hasInjectionAnnotation`
  over `structuralSource`, pre-existing at merge-base (probed: same
  fabrication in gate-passing files); the S5 relaxation widened the
  reachable population (probed: net-new fact `Outer3$Nested#bogus` on
  the relaxation window vs merge-base's zero). In-diff masking
  REJECTED per the recorded rationale (the seam's functions are
  ledger-reverted #246-C/E property; a lone T3 fix is the partial fix
  the AGENTS weakness-disposition rule bans, FIS:209-212).
- **T4 (@Carrier(@ApplicationScoped) as scope evidence) → #246**
  (same family). Raw `cdiBeanDeclared`→`cdiBean` (TextLayer13:146-150;
  FES:587-598), verbatim at merge-base for file-level calls; probed
  net-new on the relaxation window. In-diff masking REJECTED with
  reasons (cdiBeanDeclared is deliberately shape/veto-blind for the
  #172 base arm — masking it is scan-global blast radius).
- **T5 (non-jakarta @Path lookalike admitted by the nested arm) →
  documented residual.** Simple-name rigor BY DESIGN and BY PARITY
  with the twin file-level arm (the rigor-parity record:
  PLAN-238.md round 8, :767-769; the K81-family lookalike policy).
- **T6 (qualified anonymous allocations `new Outer<String>.Inner<I>()`
  not range-recorded) → #246-A FAMILY, NEWLY-CAPTURED.** The parser
  (`anonymousConstructorOpening`, TextLayer13:125-143) is byte-
  identical at HEAD, merge-base, AND the reference; the shape
  fabricated identically on merge-base via position-blind factOwner
  (probed, Host6); the seed's gates strictly narrowed the class.
  #246's A-F list does not yet name this sub-item — captured here.
- **T7 (K118 javadoc baseline) → FIXED IN-PR.** The javadoc named no
  baseline; now it gives both (the post-S4 RED baseline where the
  unified file gate skipped the file; merge-base where the raw
  shape-blind gate emitted all three members — the outer-decline
  half is the merge-base discriminator, mv11's partition). Comment-
  only; assertions untouched.
- **Standing-claim correction**: the §6 round-2 "no fabrication
  window in any S1-S5 intermediate" S5 clause is falsified by the
  T3/T4 probes (the round-3 correction covered only the S1/K120
  clause). Corrected in place at the claim's home and recorded here.

## Deltas vs the reference tree beyond the §2 REVERTs (named ledger)

1. Receipt-comment rewordings ("#242 round N" → seed/cell vocabulary,
   §2 rule) across every carried hunk.
2. `promotableDeclaringType` (AutoAdd) — the PMD CPD placement change
   (GREEN_238_S1; behavior identical, source-surface restructure).
3. `promotionsFor` (BoundedFrameworkModel) — the once-per-build
   promotion computation extracted (GREEN_238_S5; same reason).
4. The staged componentOrPath prose (S3 form; S5 completes it).
5. `canonicalMethodAnnotation` (AutoAdd) keeps NO declaringType param
   (#246-B revert ripple).
6. The `JavacFrameworkQualifierTable` javadoc design note is DROPPED
   (post-impl round 1: it is #246-B-family prose about guard machinery
   the seed does not carry; superseding the plan's earlier KEEP).
7. Cosmetic deltas named by the post-impl round 1: K130's assertion
   message shortened (content preserved in the javadoc); the
   FrameworkBeanScanning item-3 comment relocated inside the ternary;
   the four sanctioned-edit javadocs' `/**` opener normalized.

## Gates (final code state, all lanes)

- `make adapter-test`: 1391/1391 default + 1/1 large-archive + 320/320
  sootup (incl. JavaAnalysisAdapterTest 80/80 adapted) + e2e 86/86 —
  zero failures.
- `make java-lint`: PASS — PMD new 0, CPD new 0, pinned Temurin
  17.0.21.1.
- `make adapter-coverage`: PASS — `check@coverage-floor` met (bundle
  line covered-ratio ≥ 0.85, excluding ManualAnalysisMain) on the
  mixed-JVM union: JDK-17 phase 1391/1391 default (4 assumption-gated
  skips this run) + 1 large-archive + 320 sootup, then the JDK-25
  java25 phase 14/14 APPENDING to the same exec; both fail-closed
  guards held (`-Dmaven.main.skip` respected, target/classes digest
  identical before/after).
