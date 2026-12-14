# RESOLUTION-243-CR2 — the round-2/3/4 production queue, implemented

Branch issue-243-heavy-lifts (PR #253). The closed plan (PLAN-243-CR2,
six-round adversarial review at 92/93 + the round-4 §6 folds and
amendments A-H verified at 94 by the re-verification loop) was
implemented under TDD in the following receipted lineage. All cells
were red-verified by run before the RED commit; every fix's mutation
was run and reverted; both mandatory gates are green.

## Receipts

- 848de039 GREEN_243_R4_CRITICAL (4905615059, compile gate): the
  owner-scoped `cdiProducerAnnotation` owner argument — verified
  broken at the 168d47d0 merge head (the CI compile failure across
  the lanes), compile-green by run. Also delivered 4904313839's
  substance (the #246 item B member-shadow discipline embedded in
  the owner-scoped overload); K182 pins the evidence-walk half.
- b21510a6 RED_243_R4: eight cells red by run — K179 (foreign
  marker fabricated through the producer arm), K180 (lambda-final
  dropped real injections on both paths; $static born-green
  controls under the #247 javaIdentifierPart boundary), K168 (no
  producer child evidence), K171/K172/K173/K174 (the four §2 cap
  pins at ladder-DEFINITE on the new analyzeVerified binding-row
  harness — the plain harness tops out at POSSIBLE with no binding
  rows), K183 (the same-file base-only canonicalization's extra
  observer).
- d4c30845 GREEN_243_R4: fixes 1 (canonical direct-@Inject gate),
  2 ('='-capped field window), 4 (producer-evidence child kinds),
  the §2 per-key classification carrier (DeclaredMemberKey metadata
  arity, classifyRetention's four-leg partition, unionWitnessed
  CERTAIN-dominance, witnessedAdmission reading the MAP VALUE),
  the certainty threading (InjectionParameterRequest →
  CertaintyRequest, cap at POSSIBLE on the witness arm alone,
  InjectionPoint untouched), and the K183 same-file text-twin
  guard (textSignatureKey single-sourced with the TEXT fallback).
  All eight cells green in ONE run (Tests run: 8, Failures: 0).
- d10528a2 REFACTOR_243_R4_perf (4905615057): the cached
  declarationMaskedSource window + the lazy BooleanSupplier at the
  member gate's producer conjunct (byte-equivalence receipts in
  §6(G), verdict-identical by the green run).
- 9bc72927 CELLS_243_R4: the born-green pin batch (K169/K170
  both-arms claim pins, K175 anonymous parity redesigned for the
  non-collidable marker, K176 post-outer producer-nesting probe
  green, K178/K181 the #250 mint-closure controls, the focused
  K159b lookup cell) and the round-4 fixture-hygiene fixes (K149's
  actual `private` modifier, K155's Base155.java rename,
  K151's load-bearing @Vetoed via @ApplicationScoped). Every cell
  green by run.
- 6cadcf45 REFACTOR_243_R4_pmd: all four first-lint findings
  resolved behavior-identically (textTwinSuppresses helper,
  BaseClaimSurvey and PointFactsRequest records, the GodClass
  suppression receipt on InheritedObserverScanning).

## Mutations (run, red-exactly-one-cell, reverted)

M1 kill the canonical gate → K179 red. M2 kill the '=' cap → K180
red. M3 kill the producer child-evidence kind → K168 red. M4 kill
the twin guard's same-file scope → K183 red. M5 kill the witness
certainty cap → K171/K172/K173/K174 all red (the four §2 pins
hold the Major's fix independently). M6 kill the owner-scoped
argument (a non-nested owner) → K182 red. Each mutation was the
only change in the tree; the tree was restored (git status clean)
after the program.

## Gates

- `make adapter-test`: BUILD SUCCESS, zero failures (321 tests in
  the default execution; all executions green), run twice (once
  before the PMD remediation, once after) — exit 0 both times.
- `make java-lint`: exit 0, "PMD new findings: 0; resolved baseline
  findings: 2" (the first run had flagged the four new findings
  fixed in 6cadcf45; the post-fix run is the operative receipt).

## Thread reply map (inline, on push)

Round-2: 4904313834 (the Major — the §2 cap), 4904313839 (member
shadow — delivered by 848de039, pinned by K182), 4904313845
(direct-inject token — K179 + the #250 mint-closure receipts also
quoted per §6(A)), 4904313851 ($static window — K180 + the T$static
born-green receipt), 4904313855 (producer witness evidence — K168).
Round-3: 4904627074 (canonical marker identity — K179), 4904627078
(anonymous parity — K175), 4904627079 (producer nesting probe —
K176), 4904627083 (K149 private fixture — fixed), 4905119128
(the plan-gut Major — already receipted at 6fc820e0/180660c1).
Round-4: 4905615059 (the Critical — 848de039), 4905615057 (perf —
d10528a2), 4905615058 (lambda-final — K180), 4905615063 (observer
suppression — the K183 guard), 4905615071 (K155 fixture — fixed),
4905615075 (K159 focused lookup cell), 4905615078 (K151 fixture —
fixed).

## Notes

- The harness discovery during red-verification: FactsTest's plain
  analyze() carries no binding-candidate rows, so its ladder tops
  out at POSSIBLE — the four cap pins use the analyzeVerified
  binding-row variant (one ACTIVE BindingCandidateMetadata row; the
  exactCandidateSelection arm the §2 cap guards is what the row
  arms). The harness is behavior-neutral test infrastructure.
- The fixture-defect class caught by run during cell verification
  (children written with the ApplicationScoped import but without
  the annotation — the empty-facts signature) is receipted in
  9bc72927's message; it is the same import-present/marker-absent
  pins-nothing defect class AGENTS §(d) names.

## The implementation adversarial-review loop (post-EVIDENCE)

Round 1 (verdict REVISE-FIRST@93) found one verdict-changing
deviation and one pinned lacuna; both closed with their own
RED/GREEN pair (a55e9793 / a2a09797) and the loop closed round 2
at IMPLEMENTATION-SOUND 94:

- Round-1 finding 1 (MAJOR): classifyRetention's sibling loop had
  silently dropped §2's SAME-NAME scope — a cross-name same-arity
  text sibling demoted unrelated members' retentions (leg-4
  absences and leg-3 rules-declines read ABSTENTION instead of
  CERTAIN; decline-direction, unpinned). FIXED with the
  namePrefixOfKey conjunction (the baseKeyNames first-NUL rule,
  byte-identical semantics by the round-2 review's boundary
  probes) and K184's red-verified pin (init read POSSIBLE
  pre-fix, DEFINITE post-fix).
- Round-1 finding 2 (MAJOR): the partition's CERTAIN side was
  pinned by nothing — a classify-everything-ABSTENTION regression
  left the entire suite green. CLOSED by K184 (the leg-4 absence
  rides to DEFINITE) and K185 (the leg-3 rules-decline rides to
  DEFINITE); the round-2 review re-derived that all three
  mutation directions now have exactly the right red cells
  (over-cap → K184/K185; cap-removal → K171-K174; scope-removal
  → K184's init-DEFINITE).
- Round-1 finding 3 (#246-ROUTE): the @Inject canonical gate
  declines a genuine plain @Inject under `import jakarta.inject.*;`
  (the #246 item B wildcard-import seam family; the @Observes gate
  manifests it too; cdiProducerAnnotation grew its own explicit
  wildcard arm — this gate got the DOCUMENTED RESIDUAL paragraph
  instead, per the amendment-E pattern; never widened in-PR).
- Round-1 findings 4/5 (prose): the "only NESTED owners" comment
  reworded per K176's receipt (second-or-later top-level types
  reach the producer arm); K150's dropped javadoc heading restored.
- Round-1 finding 6 (NIT): observesMethodTextTwinKey's per-base
  double correlation walk ACCEPTED as receipted (pure, guarded
  downstream, one extra correlation pass per ELIGIBLE BASE with
  observed methods — not the per-POINT hot path 4905615057 was
  about; THIS bullet is the record the GREEN message pointed to).
- Round-2 findings 1/2: this section is the record (the round-2
  "recorded in RESOLUTION-243-CR2" pointer), and K184's
  "abstention" typo fixed.
- Gates after the loop's changes (fresh runs): make adapter-test
  exit 0 BUILD SUCCESS; make java-lint exit 0, "PMD new findings:
  0; resolved baseline findings: 2".

## The CodeRabbit round-5 follow-ups (post-push)

The bot's round-5 pass on the receipt batch resolved four threads
and left three follow-ups; all are closed (commits 0a7b4440 RED /
325044a9 GREEN):

- Thread 4904313834's follow-up (the ladder-ordering interaction):
  the witness-arm POSSIBLE cap sat BEFORE the #211
  producer-signature UNRESOLVED cap in certainty() — a point where
  BOTH applied (K186: a witnessed-by-abstention base point whose
  producer's signature-row selection rests on a javac-disprovable
  textual descriptor, the D14-2 mechanism) returned POSSIBLE and
  silently skipped the UNRESOLVED. K186 red-verified on the
  pre-fix tree (fact dump carried the full trigger set), the GREEN
  reorder placed the witness cap after EVERY UNRESOLVED-grade cap,
  K186 green at UNRESOLVED. The sibling interaction — the
  PRE-EXISTING PR-#200 activeTypeMatchDeclined POSSIBLE cap before
  the same UNRESOLVED caps — is the identical ordering class on a
  pre-existing seam: routed to #246 per the boundary rule, noted
  in the cap's javadoc, never re-ordered in-PR.
- Thread 4905615063's refusal (the text-twin identity safeguard):
  dispositioned as the DOCUMENTED RESIDUAL the guard's javadoc
  already carries — an intra-CU member/local namesake (the K125
  mechanism) can rebind a same-spelled parameter while the child's
  correlation abstains, and the twin then over-suppresses a
  genuine observer. Over-suppression is a LOST FACT, the
  decline-safe direction per AGENTS ("abstention is always the
  safe direction" — never a false DEFINITE); the residual's
  boundary: contrived, every pinned obscuring cell cross-file, any
  identity-safeguard widening is #246/follow-up scope. Cited in
  the thread reply.
- Thread 4904627078's qualification (K175 checks the overall
  result): the focused anonymous-position lookup cell added to
  InheritedInjectionWitnessLookupTest — a hand-built point inside
  an anonymous body against a map DELIBERATELY holding a
  marker-owner entry still declines at witnessedAdmission (the
  scope gate), pinning the defense-in-depth layer below the two
  upstream rejections that make the case unreachable e2e.

Gates after the round-5 changes: make adapter-test exit 0 BUILD
SUCCESS (all executions); make java-lint exit 0, "PMD new
findings: 0".

Also on the PR: the body gained "Resolves #243" (the Linked Issues
pre-merge check), and the full review was re-requested.


## The CodeRabbit round-6 batch (K187-K193)

The round-6 full-review pass (post-merge head 1db84eba) returned
ten in-scope findings; all were implemented TDD-first under
PLAN-243-CR3 REV 4 (the closed four-round adversarial plan-review
loop: rev 2 verdict REVISE-FIRST@93, rev 3 REVISE-FIRST@91, rev 4
closure, verdict 92+). Commit lineage: d7f23419 RED_243_R6 →
b415bac6 GREEN_243_R6 → 385c403a REFACTOR_243_R6_pmd.

RED cells (all seven verified RED by run on the pre-fix tree,
d7f23419):
- K187 (4906532053, MAJOR): a VETOED producer-declaring child
  WITNESSES its base's @Inject member (Base187v#vetoedArm = 1,
  expected 0 — the false inherited injection fact; the
  witness-evidence conjunct lacked the bean-shape gate). The
  un-vetoed control stays green (Base187c = 1).
- K188 (4906532061, MAJOR): the receiver-parameter divergence —
  Base188#init rides the ladder to DEFINITE on the binding-row
  harness (expected the post-drop ABSTENTION-capped POSSIBLE; the
  pre-fix arity 2-vs-1 collision skips the sibling cap while
  javac/jandex exclude the receiver and ArC SUPPRESSES the base
  initializer). The control base's fact also emitted pre-fix (the
  locator-arity regression the fix's site (iii) repairs).
- K189 (4906532040): certainty=POSSIBLE where UNRESOLVED is
  required — the fact dump carried the full trigger set
  (javacCompetitorQualifierDeclined=true + the producer row on the
  javac-disprovable textual descriptor
  targetDescriptor=(Ljava/lang/String;)Ldemo/Shared189;) — the #200
  activeTypeMatchDeclined POSSIBLE cap sat before the #211
  producerSignatureMatchUnproven UNRESOLVED cap.
- K190 (4906532044a): the inherited member @interface Produces
  admits the simple spelling into the producer-EVIDENCE set
  (Host190#helper = 1, expected 0); the fully-qualified control
  admits.
- K190b (4906532044c): the inherited member @interface Observes
  admits the phantom observe (Base190b#onEvt = 1, expected 0); the
  qualified jakarta control emits.
- K191 (4906532047): the wildcard-import plain @Inject is LOST
  (Base191#admit = 0, expected 1) AND the fact dump proves the
  §1.4(b) vector live — Base191i#inheritedArm (the inherited
  namesake over the SINGLE-TYPE import arm) emitted against its
  0-assertion; the (d)/(e)-top decline arms stayed green (they pin
  the post-fix state against the new wildcard leg's wrong-admit
  direction).
- K192 (4906532066): the base's comment-corrupted (text) observe
  emitted an EXTRA fact where the child-side canonical twin must
  suppress (expected 0).
- K193 (4906532069): GREEN by design — the owner-filter
  consistency PIN (the strict retry's owner-scoped filter is
  deterministic across both passes; the cell defends the
  consistent-regression direction).

Fixture-precision receipts riding the RED batch (§1.8-§1.10):
- K168's Control gained its OWN Base168b (4906532079 — the shared
  base merged witness contributions; the control now asserts 0
  facts per-base).
- K174's Box174 became <T, U> with the child's
  Box174<String, String> — one parameter, TWO commas made real
  (4906532085 — the comma-counting hazard actually instantiated;
  ArC suppresses on the erasure while metadata arity reads 1==1).
- K180/K181 took the legal cast form
  `(Helper180) build((final String value) -> value)` (4906532071 —
  the un-cast form does not compile and error-typed the file).
- Fixture-defect receipts, caught by run BEFORE any review:
  K189's Child189 was written import-without-@ApplicationScoped a
  FOURTH time (the probe's CHILD_BEAN=false exposed it — the
  four-occurrence lesson now enforced by habit); K190b's base
  originally had NO witnessing child (an abstract base's observes
  emit ONLY through the witness channel — the K105-rule analog),
  so the phantom had no reachable arm until the child was added.
  All probes deleted before the commit.

GREEN fixes (b415bac6, all seven cells green by run):
- 4906532053: the producer-evidence witness kind passes
  isArcBeanClassShape (K187: the vetoed child's false inherited
  fact gone; the un-vetoed control keeps the K168 parity).
- 4906532061: the receiver drop at FOUR sites —
  initializerMemberKey's TEXT arm, declaredInitializerKeys,
  ownerMethodOrNull's receiver-tolerant locator, and
  memberKeysByOwner's point-side arity (the shared
  receiverDropped(parameters, simpleName) helper in
  InheritedInjectionKeys; a LEADING text parameter NAMED `this`
  whose type matches the declaring type's simple name — JLS 8.10).
  K188's red arm reads the ABSTENTION-capped POSSIBLE where the
  pre-fix tree shipped the false DEFINITE.
- 4906532040: the #211 producerSignatureMatchUnproven UNRESOLVED
  cap moved above the #200 activeTypeMatchDeclined POSSIBLE cap
  (the K186 dominance principle; the witness cap stays after ALL
  UNRESOLVED caps). The reorder is GLOBAL in certainty() and its
  blast radius is owned in the GREEN commit message (the R5
  #246-routing superseded by the explicit finding; no existing
  green pairs both caps — reviewer-verified clean suite).
- 4906532044: the inherited-member shadow class closed at ALL
  THREE in-PR manifestations — the evidence walk's own admit
  (isProducerOnMaskedAnnotationBlock, K190 — the placement
  constraint honored: the shared cdiProducerAnnotation untouched,
  the candidate walk's pre-existing overmatch stays #246 scope),
  and the observer gates' shared observesNotShadowed helper at
  BOTH call sites (K190b). Per REV 3, the shadow predicates
  evaluate in the canonical gate's SHARED simple-spelling admit
  decision on BOTH import arms (K191's controls gained the
  single-type+inherited-namesake arm).
- 4906532047: the canonical gate's WILDCARD leg with the
  FIVE-clause arbitration (the jakarta.inject.* on-demand import;
  no inherited member Inject; no single-type Inject import; no
  same-package other-CU top-level Inject via the K38 walk; no
  same-CU top-level Inject via the topLevelProduces-pattern
  conjunct). Gate-LOCAL in directCanonicalInjectAbsent — never the
  shared TextLayer12.canonicalAnnotationOccurrences (the #260
  @Path blast). The scanner threaded through
  witnessPointDefensesDecline's three consumers. K191 admits; ALL
  namesake controls decline.
- 4906532066: the twin guard's CHILD-side mirror —
  ChildSignatureView's one combined pass, childSideTwinSuppresses
  same-file only (K192 suppressed; the K183/K153c cross-file
  boundaries green).

Cell receipts (the two verified rewrites, folded from the
plan-review loop):
- K188's CONTROL rewritten to the verified observation: the
  windowed declaration-identity check abstains the correlation on
  receiver-bearing declarations deterministically, so the control
  pins the drop working on the child side for every file shape —
  pre-fix DEFINITE via the arity-collision skip, post-fix
  POSSIBLE via the sibling cap — NOT "suppression both sides"
  (the plan-review's premise was an observation, not a code fact;
  the by-run evidence wins).
- K191 split into four SEPARATE fixture roots: the same-package
  foreign Inject genuinely shadows every same-package file per
  JLS 6.4.1/6.5.5 — a SHARED root made the admit arm's decline
  CORRECT (fixture pollution, verified by run); the k149
  one-case-per-root precedent applied.

Mutation program (each mutation red EXACTLY its named cell(s),
each reverted):
- M8: kill the producer-evidence shape gate → K187 reds.
- M9: kill the receiver drop → K188 reds (the RED cell's pre-fix
  state IS the mutation state) + the control's regression pin.
  ROUND-7 CORRECTION (§5.11, implrev-9 — the by-run receipt wins):
  the site-(iii)-only mutation (ownerMethodOrNull's tolerant-arity
  conjunct removed, the raw compare restored) reds NOTHING on the
  round-7 tree — the windowed declaration-identity check abstains
  receiver-bearing correlations deterministically, so the locator's
  tolerant arity is a DEFENSIVE site with no current shape
  discriminating it (the round-7 full-class probe, 474 cells, zero
  failures under the kill; same for the site-(iv)-only kill — a
  receiver on the BASE makes its own key TEXT, the retention is
  leg-2 BY-ABSTENTION, and the sibling cap's arity is never
  consulted; receipted at K188b).
- M10a: kill the cap reorder → K186 + K189 red. M10b: the
  witness-cap-after-UNRESOLVED placement → K186 red.
- M11a: kill the evidence-walk inherited-member conjunct → K190
  reds. M11b: kill the observer inherited-member conjunct →
  K190b reds.
- M12: kill the wildcard leg's clauses → K191 reds.
- M13: kill the twin-guard mirror → K192 reds.
- M14 (= K193): the owner-filter kill — EXEMPT from the
  exactly-one discipline by the plan's accounting: the kill reds
  the K193 pin AND pre-existing cells, which IS the proof (the
  pin's defense direction is consistent regression).

PMD remediation (385c403a, REFACTOR — behavior-identical under
the green cells):
- InheritedInjectionKeys extends its class-level suppression to
  PMD.CyclomaticComplexity (the four defense arms grow the total
  CC to 135: the same stateless-utility branch inventory the
  GodClass receipt documents; a gate split would thread
  scanner+window state across files).
- InheritedObserverScanning's legacy declaredSignatureKeys wrapper
  removed — the K192 rewrite left it UNCALLED (UnusedPrivateMethod;
  ChildSignatureView + declaredSignatureView are the single path).
Receipts: PMD zero findings on the fixed tree; full adapter-test
zero failures before and after (behavior-identical).

CPD remediation (5541a670, REFACTOR — the third lane finding,
surfaced by the authoritative java-lint rerun and caught BEFORE
the push): the K190b shadow gate made
observesMethodSignatureKeys and observesMethodTextTwinKey run the
IDENTICAL admit pipeline (owner pre-filter, shadow gate,
canonical-@Observes occurrence test) — a 113-token CPD
duplication inside InheritedObserverScanning. ONE shared walk
(unshadowedCanonicalObservesMethods) now feeds both passes; the
#246 item B and #238 seed S2 receipt comments moved verbatim into
the helper's javadoc; the twin builder's enabled() early exit and
the child-side ChildSignatureView pass untouched. Receipts by
run: make java-lint exit 0 — PMD new findings: 0; resolved
baseline findings: 2; CPD new duplications: 0 (was 1).

Lane note (the JaCoCo-orphan lesson, again): an ad-hoc direct
`make java-lint` invocation orphaned the 17-pinned JaCoCo sessions
(the AGENTS recompile-orphan warning — the lint recipe rebuilds
main classes without the coverage guards), and the coverage-floor
failure that followed was the ORACLE working, not a regression.
The authoritative sequence was rerun in order on the final head
(5541a670) — adapter-coverage first (floor restored), then
adapter-test (zero failures), then make java-lint (zero findings)
— the receipts below.

Gates (the authoritative sequence, by run on HEAD 5541a670):
- make adapter-coverage: exit 0 — both maven invocations green
  (the 17-pinned suite with the agent, the digest-pinned JDK 25
  java25 append), the target/classes digest guards passed, and
  the check@coverage-floor reported "All coverage checks have
  been met" (bundle line ratio >= 0.85, the mixed-JVM union).
- make adapter-test: exit 0 — Tests run: 1651, Failures: 0,
  Errors: 0, Skipped: 1 (default execution); Tests run: 1,
  Failures: 0 (large-archive); Tests run: 321, Failures: 0
  (sootup). Zero failures across all executions.
- make java-lint: exit 0 — "java lint gate: PASS (no findings
  outside the reviewed baseline)": PMD new findings: 0; resolved
  baseline findings: 2; CPD new duplications: 0; resolved
  baseline duplications: 0.

## Round 7 (PLAN-243-CR3 §5 — commits 726a5d08 RED -> 5efb6e7f GREEN,
## gates on 5efb6e7f; the twelve round-7 bot findings + the R6
## implementation-review folds, all in-PR per the scope rule)

RED batch (726a5d08; focused full-class runs, Tests run: 474,
Failures: 7 — EXACTLY the seven RED cells):
- K194 (§5.1, 4907176332 + implrev-1, the false-DEFINITE class): the
  wildcard leg's five clauses are all FILE-level; the FOREIGN-QUALIFIED
  @other.Inject point in a wildcard-importing file ADMITTED through the
  witness arm (1 false fact for demo.Base194#foreign where 0 is
  required; the plain-jakarta control admits, K191's re-green arm; the
  args-masked @Wrap(@Inject) arm closed by the same conjunct).
- K195 (§5.2, 4907176330): the QUALIFIED CANONICAL
  @jakarta.inject.Inject under a cross-file member-@interface-Inject
  namesake was LOST (0 facts where 1 required); the combined
  foreign-qualified-under-namesake arm declines both sides (born
  green); K191i re-greens.
- K196 (§5.3, 4907176356): a base method carrying BOTH spellings under
  an inherited member @interface Observes was declined WHOLESALE by the
  method-level gate (0 facts for the qualified observer where 1
  required; the simple-only in-cell control stays declined).
- K190 (§5.4, 4907176327 + implrev-11): the QUALIFIED control now
  EXTENDS ShadowBase190 — the unscoped inherited-member conjunct lost
  the genuine @jakarta.enterprise.inject.Produces producer under the
  shadow base (0 facts where 1 required; the Factory simple arm stays
  green).
- K197 (§5.5(a), 4907176335): 'import jakarta . inject . * ;' is
  equivalent Java (JLS 7.5.2) and the compact regex missed it (0
  facts where 1 required).
- K198 (§5.8, implrev-3): the same-package top-level @interface
  Produces in another CU bound the wildcard-imported producer child's
  simple spelling (JLS 6.5.5) — its @Inject member emitted the FALSE
  inherited fact through the witness arm (1 where 0 required; the
  no-namesake control stays admitted, its OWN fixture root per the
  one-case-per-root lesson).
- K199 (§5.9, 4907176338 + implrev-7): the '.'-only simpleNameOf read
  demo.Host199$Kid as 'Host199$Kid', missed the legal 'Kid this'
  receiver drop, and the arity collision shipped the FALSE DEFINITE
  ArC's receiver-free descriptor disproves (DEFINITE where the
  post-drop sibling cap's POSSIBLE is required).
- Born-green pin arms (§5.6 member-namesake, §5.7 wildcard+foreign-
  single-type, §5.10 receiver-bearing BASE — k188b as a NEW cell, the
  K188 method untouched per the edit sanction): all green by run; the
  K191 javadoc's five-decline-controls enumeration corrected; the
  string-continuation artifacts in the K192/K193 javadocs removed
  (§5.20; the plan named the class, the K192 artifact is the same NIT
  family).
- Fixture-strength repairs verified by run: K189's Compet189 escape
  spelling repaired with @interface Foo in demo/Foo.java (§5.12(b)),
  the cell green on the clean index with the §5.15 producer-row
  assertions (candidateMetadataId=makeRow, producer=true,
  targetDescriptor=(Ljava/lang/String;)Ldemo/Shared189;) and the §5.16
  boolean javacCompetitorQualifierDeclined=true + the qualifier row
  (Named:w) on the injection_point evidence; K174's §5.12(a) probe
  REPRODUCED under the pinned Temurin 17.0.21.1 at --release 17 (see
  the probe receipts); the K193 rename (§5.13) landed with the
  redesign (§5.14).

K174 probe receipts (§5.12(a), by run, the pinned Temurin 17.0.21.1):
- The round-6 fixture REPRODUCES the defect: javac exit 1, "name
  clash: init(Box174<String,String>) in Child174 and init(Box174) in
  Base174 have the same erasure, yet neither overrides the other" —
  the R6 cell NEVER compiled and rode a build-failed index (the bot's
  4907176361 confirmed, not a Corretto divergence).
- Also illegal by probe: a generic base METHOD (<T, U> void
  init(Box174<T, U>)) against the parameterized child — the same name
  clash; and any parameterized spelling on the BASE's own @Inject
  parameter abstains by design through the #210 generic-identity
  machinery (probed by run: UNRESOLVED no-match, "No active bounded
  bean candidate matches").
- The repair is the plan's COMPILABLE GENERIC OVERLOAD: the base keeps
  the RAW canonical init(Box174) (the row match intact) while the
  multi-type child declares the same-name generic OVERLOAD
  init(java.util.Map<String, String>) — one parameter, TWO commas, a
  genuinely different erasure ArC does not suppress; the child's
  multi-type abstention keeps the identity un-provable and the
  metadata-arity cap pins POSSIBLE (cell green by run on the compiling
  fixture, javac exit 0).

§5.9 probe receipts (by run, the pinned Temurin): 'Kid this' in a
static nested class COMPILES; 'Foo$Bar this' in a top-level Foo$Bar
COMPILES (file Foo$Bar.java); 'Bar this' REJECTED (cannot find symbol)
— a this-named first parameter is ALWAYS a genuine receiver, the
$-split can never false-drop a formal parameter; both $-miss residuals
(top-level Foo$Bar; a nested simple name containing '$') receipted in
receiverDropped's javadoc.

GREEN (5efb6e7f; Tests run: 474, Failures: 0 on the batch class, plus
the seam-consumer classes — JavacQualifierDeclineAuthorityTest 2+6,
JavacProducerSignatureCapTest 3, JavacInjectionContractMigrationTest
3+38, E2eScenarioSuiteTest 86 — all green):
- §5.1: the wildcard leg's WINDOW-LEVEL simple-spelling occurrence
  conjunct + the FALSE rationalizing comment replaced.
- §5.2: the PRE-NAMESAKE qualified-canonical test (source carries '.'
  AND annotationType in CANONICAL_INJECT_ANNOTATIONS); the single-type
  arm BELOW the namesake gate UNCHANGED; the qualified-canonical x
  {member, top-level, same-package, foreign-single-type} equivalence
  class closed by receipt.
- §5.3: the per-OCCURRENCE observer filter (simpleObservesBlanked, the
  equal-length space fill; observesNotShadowed/isSimpleObserves
  removed; behavior byte-identical without a namesake).
- §5.4(a): the evidence walk's shadow conjuncts SPELLING-SCOPED (fire
  only when the block carries no qualified-canonical Produces
  occurrence).
- §5.5(a)(b): the whitespace-tolerant matchers
  (sourceWideWildcardInjectImport, singleTypeInjectImportPresent;
  audited by run); the shared seams untouched (#246 receipts).
- §5.8: the same-package Produces arbitration walk-LOCAL in
  isProducerOnMaskedAnnotationBlock, composed with §5.4(a) as ONE
  spelling-scoped simple-admit arbitration; wildcardIsAdmittingProducer-
  Import (whitespace-tolerant; a single-type jakarta import beats
  same-package per JLS 6.4.1 and keeps admitting — stated in the
  javadoc); samePackageTopLevelInject PARAMETERIZED
  (samePackageTopLevelTypeNamesake) — never the private
  samePackageTypeName, never the shared cdiProducerAnnotation/
  importsCdiProducer.
- §5.9: the $-AWARE simpleNameOf (last segment after '.' OR '$') + the
  JLS 8.4.1/8.8.1 citation fixes (receiverDropped javadoc +
  PLAN-243-CR3 §1.2; §5.9's plan text was already corrected).
- §5.17: the stale R5 residual paragraph replaced, the @Observes half retained in substance, reorganized (round-8 §8.12(c): the GREEN message and this record's former "retained verbatim" wording corrected — the @Observes half's normative content carried over, the prose restructured). §5.18: the superseded #246 note points at the R6
  receipt. §5.11/§5.20: receiverTolerantArity's unused scanner
  parameter dropped, its javadoc corrected (its OWN tolerant form,
  never receiverDropped; a defensive site).

Mutation program (each applied on the GREEN tree, focused full-class
runs, each red EXACTLY its named cell, each reverted):
- M15 kill the §5.1 conjunct -> K194. M16 kill the §5.2 pre-gate ->
  K195 (and only K195). M17 restore the §5.3 method-level gate ->
  K196. M18 kill the §5.4 spelling scope -> K190's Qualified arm. M19
  revert the §5.5(a) regex -> K197. M20 kill the §5.8 conjunct ->
  K198. M21 revert the $-split -> K199 (and only K199 — K188's owners
  are $-free, verified by run). All seven: 1 failure per 474.
- §5.6 pin kill (the leg's memberTypeShadowsImportFor conjunct) ->
  K191's member arm reds. §5.7 pin kill (singleTypeInjectImportPresent
  -> false) -> K191's foreign-single arm reds.
- M10 re-verified on the REPAIRED K189 root (§5.12(b)): the cap-order
  kill (the #200 POSSIBLE cap restored above the #211 UNRESOLVED cap)
  -> K189 reds EXACTLY (1 failure per 474) — the repaired root's index
  builds clean and still discriminates the reorder.
- §5.11 site-(iii)-only mutation (ownerMethodOrNull's tolerant-arity
  conjunct removed) -> reds NOTHING by run (474/474 green): the
  windowed declaration-identity check abstains receiver-bearing
  correlations deterministically — a defensive site, no current shape
  discriminates. The M9 receipt prose above CORRECTED accordingly (the
  round-7 protocol's required edit).
- §5.10 site-(iv)-only mutation (memberKeysByOwner's point-side drop
  removed) -> reds NOTHING by run (474/474 green): a receiver on the
  BASE's own initializer makes the base's own correlation ABSTAIN at
  the windowed check, the retention is leg-2 BY-ABSTENTION, and the
  sibling cap's arity is never consulted — k188b's rationale corrected
  by run to the verified mechanism (the pin holds the observed
  POSSIBLE outcome; the K188-control by-run-evidence precedent).
- §5.14 ownerScopedMethods kill (correlatedMethodStrict's textual list
  unscoped) -> K193 reds EXACTLY (1 failure per 474) — AFTER the
  by-run correction of the cell's shape (below). K155 and every other
  cell stay green: K155's decline is MASKED by its identical-spelling
  text twin through the K183 same-file guard (receipted; the M14
  exemption anticipated reding multiple cells, the by-run reality is
  the cleaner exactly-one).

K193 shape correction (riding the GREEN batch, the R6 K191-rewrite
precedent — a verified kill-proofness defect caught by run): the
§5.14 shape as planned (the overload in a CROSS-owner sibling) is
kill-proof BY CONSTRUCTION — the index-side memberGroup is
OWNER-scoped and a one-member group correlates through the
UNIQUE-MEMBER path without ever consulting the textual sibling list
(probed by run: the planned kill reded NOTHING; the plan's "2-vs-1
also abstains" premise is disproved). The (Integer) overload moved
INSIDE Child193 (the K155 CR-7 shape): the child's two-member group
reaches the bijection, the owner filter is load-bearing, and the kill
reds exactly K193; the respelled override (java.lang.String vs the
base's String) keeps the K183 twin guard from masking the abstention
(the round-6 cell's kill-proofness). The three-top-level-type
multi-type structure and Sibling193's overload retained per the plan.

Gates (the authoritative sequence, by run through the heavy-lift
ticket on HEAD 5efb6e7f):
- make adapter-coverage: exit 0 — phase 1 (the 17-pinned suite with
  the agent): default Tests run: 1658, Failures: 0, Skipped: 4;
  large-archive Tests run: 1, Failures: 0; sootup Tests run: 321,
  Failures: 0; the java25 phase (the digest-pinned JDK 25 append,
  -Dmaven.main.skip + the before/after target/classes digest guards
  passed): Java25EndToEndTest 7/0 + Java25ResolverAccuracyTest 7/0;
  the jacoco report + check@coverage-floor reported "All coverage
  checks have been met" (bundle line ratio >= 0.85, the mixed-JVM
  union).
- make adapter-test: exit 0 — default Tests run: 1658, Failures: 0,
  Skipped: 1; large-archive Tests run: 1, Failures: 0; sootup Tests
  run: 321, Failures: 0. Zero failures across all executions.
- make java-lint: exit 0 — "java lint gate: PASS (no findings outside
  the reviewed baseline)": analysis JVM 17.0.21.1 (pinned); PMD new
  findings: 0; resolved baseline findings: 2; CPD new duplications: 0;
  resolved baseline duplications: 0. No REFACTOR needed.
- Lane observation (pre-existing, receipted): the in-test javac
  17.0.21.1 StackOverflowError diagnostic printed during the parallel
  default execution is the DELIBERATE crash-probe fixture
  (AdvisoryJavacMemberLookupTest's preParseFailureIsContainedAndVisible
  — 50,000 nested parentheses, "the SOE trigger is depth-dependent,
  the cell pins the CONTAINMENT contract"); decline-safe handling,
  zero failures, untouched by this round.

The round-7 #246 ledger (§6, all four receipts):
(1) the sibling canonicalAnnotationOccurrences consumers (§5.19:
FrameworkEntrypointScanning @Observes arms, FrameworkInjectionScanning
@Path, ArcVetoScanning, SourceMetadataScannerConfigurationLayer,
SourceMetadataScannerRepositoryLayer, AutoAddScopeTypesScanning,
TextLayer13) — the same-file-only shadow-guard class on pre-existing
seams; (2) wildcardCdiImporter (§5.5(d), shared with
cdiProducerAnnotation); (3) extractImportedNames (§5.5(e) — a spaced
single-type import makes canonicalImport false and silently declines
pre-existing canonical admits, decline-safe on a pre-existing seam);
(4) the pre-existing demo/Math.java JLS 7.6 violation at
FrameworkEntrypointFactsTest:2165 (§5.13). Plus the round-7-discovered
manifestation: the mint counting a receiver parameter as an injection
point (a bounded extra POSSIBLE fact at receiver-bearing @Inject
initializers — the SourceMetadataScanner.parameters seam the §1.2 fix
deliberately never touches; receipted at K188b).


## Round 8 (CR3 §8; commit lineage RED d4af919f -> GREEN 7b01331b
+ the implreview fold RED a050b871 -> GREEN e295318e; the five round-8
findings all Minor, trend 11->12->5; PLAN-SOUND@93 closed REV 4)

- §8.1 (4907557151 PRIORITY + 4906532061's follow-up 4907570775, ONE
  RED/GREEN pair receipting BOTH threads): receiverDropped's type
  conjunct compares the receiver type's LAST SEGMENT after '.' or '$'
  (whitespace stripped, the §5.9 split composed on BOTH sides) against
  the declaring type's simple name. K200 (ONE cell so M22 is an
  exactly-one kill; FOUR arms) red by run pre-fix — every arm shipped
  DEFINITE: the fully-qualified com.demo.Child200f this, the
  type-qualified demo.Child200t this, the $-literal top-level Foo$Bar
  and the $-bearing nested Kid$Extra. The dollar arms are the §5.9
  residuals (i)/(ii) CLOSED (4907176338's follow-up 4908091543, the
  AGENTS empirical boundary-probe rule — the probe decided PIN, not
  extend); the receiverDropped/simpleNameOf javadoc receipts rewritten
  in the same change. Remaining documented residuals: the non-`this`
  NAME spelling and the inner-class CONSTRUCTOR receiver (JLS 8.8.1
  'Outer.this' name — the #246 constructor-kind seam's reach is the
  boundary receipt). Implrev finding 4 folded: the javadoc's FOUR-sites
  carry-over corrected to THREE (ownerMethodOrNull reads
  receiverTolerantArity, the §5.11 defensive-site receipt).
- §8.2 (4907557123): the walk-local spaced admit arm
  (spacedWildcardProducerAdmits) with the FULL conjunct set (the
  whitespace-tolerant wildcard-is-admitting-path incl. the
  no-single-type conjunct, the simple occurrence, the member shadow,
  the same-CU TOP-LEVEL shadow via the extracted cuTopLevelNamesake,
  the inherited shadow, the same-package shadow, the §8.3 static
  conjunct). Divergence receipted: the bot's fix prompt asked to widen
  the SHARED importsCdiProducer; the closed plan keeps the shared seam
  #246-scoped (§5.5(c)/(d)/(e)) and fixes the walk-local reachable
  arms. The implreview fold added the ANY-SPELLING
  foreign-single-type-Produces decline conjunct (implrev finding 1,
  the MAJOR: compact wildcard + spaced `import other . Produces ;`
  fabricated producer evidence — K201x, RED a050b871 / GREEN e295318e,
  M27 reds it exactly). The SPACED canonical single-type import's
  lost-producer residual RECEIPTED decline-direction (finding 7).
- §8.3 (4907557134): the static-import conjunct in the
  spelling-scoped simple-admit disjunction, backed by the shared
  staticImportShadowsSimpleName (anchored final-identifier regex,
  canonical-excluding — the implreview fold made the canonical test
  LIVE and correct: the capture group composes the final identifier
  back, finding 2; the FIELD and $-identifier overmatches receipted,
  finding 3 — the '$' stays in the capture class deliberately,
  excluding it would fabricate).
- §8.4 (4907557144): the Inject wildcard leg's static conjunct (same
  anchored form over Inject). Divergence receipted: the bot's
  optional-'static' clause-(c) one-liner would decline the on-demand
  static import — the plan's conjunct is JLS-6.4.1-precise.
- §8.5 (4907557141): K196's positive containment assertion on the
  evidence symbols — by run the symbol renders
  '@jakarta.enterprise.event.Observes' and BOTH spellings land (the
  §5.19 same-file-only-guard seam's manifestation, receipted, never
  asserted as 'NO bare Observes'). Divergence receipted: the prompt's
  emitter-filtering + 'only' assertion adjudicated to the
  fixture-strength form.
- §8.6 (4907176330's follow-up): the born-green GRADE pin K195b
  (POSSIBLE by run on the plain-metadata harness).
- §8.7: receipt-only (the K174 Map<String,String> erasure-clash
  constraint; the R7 GREEN already carries the spelling).
- §8.8 (4906532040's follow-up 4907575014): the INHERITED-FIELD site
  arm K189b born-green by run (UNRESOLVED, the producer row + the
  qualifier row + javacCompetitorQualifierDeclined=true). SITE (b)
  UNREACHABLE by run: the producer row never joins a non-bean
  factory point's matches (the plan's own anticipated conditional) —
  receipted, NO cell; the M10 cell list is K186 + K189 + K189b.
- §8.9 (4906532069's follow-up): the resolution's §5.14 record
  verified against the by-run facts (it matches; the M14 exemption
  was ANTICIPATED, not realized).
- §8.10 (4906532066's follow-up 4907579304, disposition (a)): the
  SYMMETRIC accepted-residual javadoc on childSideTwinSuppresses —
  the twin exists BECAUSE correlation abstains; no metadata channel
  is live where the twin fires; decline-direction; the mirror of the
  bot's accepted base-side case (4905615063, 21:07); every pinned
  obscuring cell cross-file (the K125 family); identity-safeguard
  widening stays #246/follow-up scope.
- §8.11: characterized BY RUN (namesake-free mixed window): exactly
  ONE fact emits — the field's GENUINE jakarta identity at POSSIBLE;
  no distinct foreign-annotation fact is observable (the fact identity
  is field-level). The suspected namesake-free false-DEFINITE vector
  is NOT LIVE; neither step-2 branch fires; the plan's mandated kill
  cannot red a count that never changes — receipted, probe dropped,
  no escalation point.
- §8.12: the three dangling isSimpleObserves references reworded,
  K193's javadoc indent aligned, PLAN §5.14's erratum note added, the
  'retained verbatim' wording corrected.

Mutation program (each applied on the GREEN tree, focused runs, each
red EXACTLY its named cells, each reverted; verified by run):
- M22 (revert the last-segment match) -> k200 reds EXACTLY (1 failure
  per 4; K188/K188b/K199 green).
- M23 (kill the spaced admit arm) -> k201 reds (main arm); K198 green.
- M24 (kill the static-Produces conjunct) -> k202; M25 (kill the
  static-Inject conjunct) -> k203; each exactly, controls green.
- M26 (the guard's qualified-arm EXEMPTION kill, accounted like M14)
  -> k195 AND k195b BOTH red — both reds are the proof.
- M10 extension (the pre-reorder cap order restored) -> k186 + k189 +
  k189b ALL red.
- The k201 per-conjunct kills, each by run: member=201a, CU-top=201b,
  same-package=201c, no-single-type=201d (after the kill-proofness
  correction), static-Produces=M24.
- 201e (the simple-occurrence kill) reds NOTHING by run, RECEIPTED-WHY
  per the §8.2 REV 3 discipline — and the implreview pass refined the
  mechanism (finding 6): a COMPACT qualified-only window never reaches
  the spaced arm (the compact admit's QUALIFIED arm already admits
  it, import-independent); a SPACED qualified occurrence is invisible
  to the shared compact occurrence seam and its genuine producer is
  lost either way — decline-direction on both branches, the conclusion
  stands.
- M27 (kill the any-spelling foreign-single-type conjunct) -> the
  K201x mixed-spacing arm reds EXACTLY (the R8b fold's own slot).
- K201 kill-proofness correction (the R7 K193 precedent class): the
  spaced-foreign-single-type control first spelled the @Inject import
  SPACED — correctly declined by the §5.5(e) compact seam, making the
  control kill-proof for the wrong reason (the 201d kill reded
  nothing); corrected to a compact @Inject import and by run the
  control is green at GREEN and the 201d kill reds EXACTLY it.

Adversarial implementation review, THREE passes, each folded before
the next:
- Pass 1 returned REVISE-FIRST 88 (1 MAJOR + 4 MINOR + 3 NIT);
  findings 1-7 folded as the RED a050b871 -> GREEN e295318e pair
  with their own mutation slot (M27, the mixed-spacing conjunct),
  finding 8 (the EVIDENCE commit) closed by this section.
- Pass 2 verified all seven pass-1 folds CLOSED and returned
  REVISE-FIRST 80 with one blocking MINOR: the UNICODE-IDENTIFIER
  class — every walk-local import regex read ASCII \w, so a foreign
  import spelled with a Unicode identifier (legal Java, JLS 3.8 —
  `import café.Produces;`) was invisible to the decline gates while
  the compact wildcard admitted (the false-DEFINITE class, neither
  closed nor receipted, over-claimed by the fold's "any spelling"
  prose); plus two NITs (the finding-7 parenthetical's compact-only
  scope; the relocated javadoc indents). Folded as RED f488173d ->
  GREEN (amended) with FOUR RED arms — K201y (unicode foreign
  single-type Produces), K202u (unicode single-static foreign
  Produces), K203u (unicode single-static foreign Inject), K203v
  (unicode single-type foreign Inject, clause (c)) — and the four
  walk-local capture classes switched to
  javaJavaIdentifierStart/javaJavaIdentifierPart (the shared seams
  stay ASCII — the unicode blindness there joins the #246 ledger;
  canonical imports are always ASCII jakarta/javax, so no legitimate
  admit is lost — REVIEW PASS 3 CORRECTION: the former "the anchored
  \b is Unicode-aware" claim was INVERTED — Java's \b is ASCII-based
  by default and FIRES at the Unicode/non-ASCII-word junction, so the
  widened flat capture class gains a THIRD receipted overmatch: an
  identifier whose TAIL is the simple name behind a non-ASCII
  identifier character (`import static p.A.XéNAME;`, JLS 3.8) matches
  without binding the simple name and declines a genuine admit —
  decline-direction only, every consumer treats TRUE as decline, no
  false-DEFINITE vector; the GREEN_243_R8c message's same claim is
  corrected by this record). Mutation M28 (revert the four capture
  classes) reds the four arms exactly, verified by run.
- Pass 3 (REVISE-FIRST 76 — behavior verified sound by probe and by
  construction; four prose/receipt findings) folded as
  EVIDENCE_243_R8d: the inverted \b claim corrected (this section and
  the helper's javadoc), the javadoc's regex summary aligned with the
  code, the gates paragraph re-anchored to the actual final tree, and
  the fixture-corrections ledger named precisely.

The round-8 mutation ledger, complete: M22-M26 (each red exactly its
named cells), the M10 extension (k186 + k189 + k189b), M27 (K201x),
M28 (the four unicode arms), the five K201 per-conjunct kills with
the 201e receipt-why, and the by-run fixture corrections (the K201s
control's compact @Inject import — kill-proof for the wrong reason
until the 201d kill caught it; the fold patches' count-assertions
caught two byte-mismatched javadoc anchors and the corrective reruns
re-applied them — the R8b-fold2 and R8c2 scripts, receipted HERE:
each corrective rerun's run log recorded the failed count-assertion
and the re-applied patch, and the fold's narrative lives in this
section rather than in any reachable commit message).

Gates (the authoritative sequence, by run through the heavy-lift
ticket; FIRST run on e295318e, then RE-RUN on the fully folded
tree whose code is 7dff57d9 — identical results both times):
- make adapter-coverage: exit 0 — phase 1 default Tests run: 1664,
  Failures: 0; large-archive 1/0; sootup 321/0; the JDK-25 append
  14/0 with the -Dmaven.main.skip and before/after digest guards
  passed; check@coverage-floor: "All coverage checks have been met"
  (bundle >= 0.85, the mixed-JVM union).
- make adapter-test: exit 0 — default 1664/0, large-archive 1/0,
  sootup 321/0. Zero failures across all executions.
- make java-lint: exit 0 — analysis JVM 17.0.21.1 (pinned); PMD new
  findings: 0; resolved baseline findings: 2; CPD new duplications: 0;
  "java lint gate: PASS (no findings outside the reviewed baseline)".
- Lane observation (pre-existing, receipted in round 7): the SOE
  diagnostic in the logs is the DELIBERATE crash-probe fixture
  (AdvisoryJavacMemberLookupTest).

The round-8 #246 ledger: nothing new beyond §8.10's boundary citation;
the K201 divergence receipts (the shared importsCdiProducer seam),
the §8.5 emitter-filtering channel, and the §8.11 fact-identity
observation join the standing seam receipts.

## Round-9 (CodeRabbit pass 9 — eight findings + the resolved-thread
## correction; plan REV 3 closed at 92, impl review 88 folded
## receipt-only)

Head at triage: a76514c4 (the owner's AGENTS doc commit — never
amended). Commits (this round, in order): 5fcdbc0e (plan §11-§13
REV 2), 34f37d37 (AGENTS §11.8, its own doc commit), 99a8387f
(closure-pass REV 3 folds), 608e3044 (RED), 388b6a9c (GREEN),
3c2f5438 (REFACTOR — the impl-review javadoc fix), and this
EVIDENCE commit.

### The fixes (each finding's own "Prompt to fix issue" is the
canonical spec; divergences receipted inline)

- 4914576221 (MAJOR, the truncated-occurrence class): the
  TextLayer09.annotationOccurrences tail is a
  COMPLETE-Java-identifier boundary
  (`(?![\p{javaJavaIdentifierPart}])`, never an ASCII `\b` —
  `\b` FIRES at the `$`/Unicode junction): `@Produces$Other`
  and `@Inject$Other` (and the R8c Unicode-tail class) no
  longer read as their prefixes. ONE seam covers every named
  consumer (compact producer check, canonical Inject checks,
  walk-local spaced admit, mint, @Observes streams — the
  consumer enumeration verified by the impl review). K204 pins
  both arms (producer evidence + witnessed-base mint).
- 4914576207: the walk-local spaced admit admits on EITHER
  import path — wildcard-only (round-8 five-shadow set) or
  canonical-single-type (any spelling; member/CU-top/inherited
  shadows, the same-package/single-static shadows superseded by
  the binding). The INJECT transpose (the AGENTS class-closure
  rule) lands in directCanonicalInjectAbsent below the
  namesake gate, wildcard-free, with the compact single-type
  arm's own conjunct set — the §5.5(e) decline residual on the
  THIS-PR arm closes. K205/K205b/K205c pin it.
- 4914576232: staticImportShadowsSimpleName resolves the
  imported member's NAMESPACE before rejecting — the veto lifts
  ONLY when the holder resolves (selectedTypeFile, made
  package-private), its header carries NO extends AND NO
  implements (depth-aware topLevelKeywordIndex, fail-closed on
  blank), and no OWN member type named the simple name (the
  member's OWN $-qualified typeContaining name — the first
  GREEN draft compared the holder's name and red the K202s/
  K203s negative arms, caught by run and fixed BEFORE commit).
  The plan-review BLOCKER (an INHERITED member type false-LIFT,
  `import static other.Derived206.Inject;` — probe-verified
  compilable) is closed by construction; K206's pin is green
  post-fix and under M31's always-veto.
- 4914576261: receiverDropped strips generic type arguments
  (fixpoint `<[^<>]*>` erase; boundary-probed: nested/spaced
  args, strip-then-compare order; the empty `<>` receiver shape
  is illegal Java, probed exit 1). K200g pins the
  generic-receiver arm (pre-fix the FALSE DEFINITE shipped).
- 4914576275: the static-import capture requires a DOT before
  the COMPLETE final identifier
  (`((?:[\p{javaJavaIdentifierPart}\s]*\.\s*)+)`): `$`-prefixed
  members and Unicode tails never match; `My$Holder.NAME`
  binds, spaced and Unicode holders still match; the helper's
  three receipted overmatches are closed and the javadoc
  rewritten. K202d/K203d pin the positive $-controls.
- 4914576244: the K200f receiver corrected to the legal
  `demo . Child200f this` (the `com.demo` spelling was invalid
  Java — javac "package com.demo does not exist", the bot's
  probe); the arm re-greens at HEAD, verifying the drop on the
  legal spelling.
- 4914576290: K189b gains
  `Assumptions.assumeTrue(JavacSourceSymbolIndex.enabled())`
  before the fixture (the line-13653 pattern); no JVM property
  touched.
- 4914576183: AGENTS.md's PR-granularity section gains the
  blocking-defect route (same-PR fix commits before merge;
  stacked PRs only for follow-ups after the predecessor
  merges) — landed as its own documentation commit 34f37d37,
  amended FORWARD on the owner's commit.
- 4914638912 (on resolved 4907557144): the K203 javadoc and
  the InheritedInjectionKeys §8.4 note carry the bot's own
  correction (the optional-static clause-(c) broadening does
  NOT match `import static other.Inject.*;`); the false
  "single-type shadows single-static per JLS 6.4.1" citation is
  replaced everywhere by the javac-verified COMPILE-CONFLICT
  record (TYPE-vs-type probe exit 1; TYPE-vs-FIELD coexists —
  the §11.3 premise).

### Mutation ledger (each applied on the GREEN tree, focused
11-method runs, each reverted; verified by run)

- M29 (revert the seam tail to `\b`) → reds k204 EXACTLY
  (1 failure per 11; the producer arm). RECEIPT-WHY (the
  impl-review fold): the k204 Inject arm, k205's
  member-namesake and wildcard-free control arms, k205c, and
  k206's Produces arm + BLOCKER pin are SECONDARY assertions
  behind their methods' first-failing assertions in every
  reachable red state (JUnit stops at the first failure), so
  NO run can show them red individually — the RED message's
  claim that "the Inject arm's red is proven by the M29 kill"
  was FALSE (the kill reds the method at the producer arm
  first) and is corrected HERE, the R8d precedent's route (the
  resolution section is the receipt; the commit messages stay
  immutable). By construction each unobserved arm shares its
  method's seam and mutates under the same kill as the
  observed arm (the impl review verified the mechanism
  analysis); their GREEN-side execution IS by run (the focused
  GREEN run executes every assertion of every method).
- M30 (kill the canonical-single-type paths, both files) →
  reds k205 (at its wildcard-free arm) + k205b (2 per 11).
  RECEIPT: the with-wildcard K205a arm stays green under the
  kill because the WILDCARD-ONLY path admits the identical
  binding (the same canonical annotation — the implrev-7
  receipt's own equivalence); the wildcard-free arms are the
  kill's discriminating cells.
- M31 (always veto) → reds k206 EXACTLY (1 per 11; the Inject
  arm — the Produces arm and the BLOCKER pin sit behind it,
  see the M29 receipt-why).
- M32 (revert the type-arg strip) → reds k200 EXACTLY (1 per
  11; the K200g arm IS the method's last assertion, so its red
  IS run-observed; K200f/b/c/t, K188, K188b, K199 all green in
  the same run — the exactly-one accounting).
- M33 (revert the capture class) → reds k202 + k203 EXACTLY
  (2 per 11; the $-controls; the type-holder negatives green).

### The adversarial passes (the receipts)

- Plan review pass 1: REVISE-FIRST@84 — one BLOCKER (the
  §11.3 inherited-member-type false-LIFT, javac-probed) + five
  actionable folds (the class-sweep correction, the CONFLICT
  citation, the three-call-site count, the §11.4 boundary
  probe, the stale-receipt javadoc rewrite) — all folded as
  REV 2 (5fcdbc0e), every fold probe re-run.
- Plan closure pass: CLOSED@92 — four one-liners folded as
  REV 3 (99a8387f): the same-CU-beside-single-type citation
  corrected to the CONFLICT record; the §11.3 residual (iv)
  `$`-name collision receipted; the §11.4 empty-`<>` wording
  harmonized; the depth-aware header check pinned.
- Implementation review: 88, REVISE-FIRST — all six production
  changes verified sound (no false-DEFINITE vector, no
  pre-existing green regressed, every consumer of every
  changed seam checked); three folds, all receipt/doc-level:
  (1) the receipt-why notes above (this section), (2) the
  #246 ledger line below, (3) the garbled receiverDropped
  javadoc sentence — fixed as 3c2f5438. No second pass owed:
  the folds change no behavior and the reviewer's own closing
  conditions its IMPLEMENTATION-SOUND verdict on exactly these
  three folds.

### Gates (the authoritative sequence, by run on the FINAL
tree — 388b6a9c + 3c2f5438; run twice, both green: the first
run predates the doc-only 3c2f5438 and is superseded)

- make adapter-coverage: BUILD SUCCESS — default + large-archive
  + sootup executions zero failures (sootup 321/0), the JDK-25
  append 14/0 (Java25ResolverAccuracyTest 7, Java25EndToEndTest
  7) with the -Dmaven.main.skip and digest guards passed, and
  check@coverage-floor: "All coverage checks have been met"
  (bundle >= 0.85, the mixed-JVM union; the three
  orphaned-session warnings in the first run are the benign
  pre-GREEN jacoco.exec sessions ignored by the union merge).
- make adapter-test: BUILD SUCCESS — zero failures across the
  default, large-archive, and sootup executions (sootup 321/0).
- make java-lint: PASS — analysis JVM 17.0.21.1 (pinned), PMD
  new findings 0 (resolved baseline 2), CPD new duplications
  0, "java lint gate: PASS (no findings outside the reviewed
  baseline)".
- The heavy-lift queue helper DISAPPEARED mid-round (the
  OpenChamber app bundle updated and dropped
  app.asar.unpacked/.../heavy.cjs — module not found); the
  gates ran directly without the queue ticket, receipted here.

### Round-9 #246 ledger additions (the impl-review fold
included)

(1) bareQuerySpelling (SourceMetadataScannerRepositoryLayer:198,
`@Query\b`, admit-direction, pre-existing Spring seam);
(2) the annotation-STRIPPER family — the `@[A-Za-z_][\w.]*`
ASCII class that stops at `$`/Unicode in
SourceMetadataScannerTextLayer12:23 (returnType),
TextLayer02:80, TextLayer19:182, JavacTypeParameterClause:103
(garbage/decline-direction, unreachable through this PR's arms
post-fix); (3) the `\b`-anchored KEYWORD regex family
(TextLayer15/18/19, ReflectionLayer01, TextLayer04
keywordIndex). Residuals (i)-(iv) of §11.3 (extends/implements
holders, dotted nested spellings, jar holders, the `$`-name
collision) and the compact single-type arm's same-CU-top gap
(illegal-input-only, the CONFLICT record) are receipted in the
helper javadocs and PLAN-243-CR3 §12.

### Thread receipts (one per round-9 thread, pushed hashes only)

4914576221 → RED 608e3044 / GREEN 388b6a9c (K204);
4914576207 → same pair (K205/K205b/K205c);
4914576232 → same pair (K206);
4914576261 → same pair (K200g arm, M32);
4914576275 → same pair (K202d/K203d, M33);
4914576244 → RED 608e3044 (the sanctioned fixture edit);
4914576290 → RED 608e3044 (the assumption);
4914576183 → 34f37d37 (the AGENTS doc commit);
4907557144 follow-up 4914638912 → GREEN 388b6a9c (both comment
corrections).

## Round-10 (CodeRabbit review 6335878405 on the f9abb17a push —
## three Minor findings; plan REV 2, impl review 93
## IMPLEMENTATION-SOUND)

Commits (this round): ed57ca98 (plan §14-§15), ec033ca7 (plan
REV 2 folds), 58ed6e8f (RED), 286625c6 (GREEN), 72cb07fe
(REFACTOR — the impl-review javadoc fold), and this EVIDENCE
commit.

### The fixes (each bot prompt canonical)

- 4917185116 (member-type ACCESSIBILITY — the accessibility half
  of the §11.3 class; K206 was the namespace half):
  holderMemberTypeCanBind composes the isInheritedIntoPackage
  K39/K40 precedent's modifier form in the plan-review REV 2
  order — SAME-FILE veto first (fail-closed defense-in-depth:
  the in-body use-site bind is already declined by the
  member-shadow conjunct on BOTH paths; the sibling-class
  false-decline residual — holder + sibling top-level class,
  use site outside the holder body — is receipted in the
  javadoc, decline-direction, contrived), then
  private-from-another-file LIFTS (never accessible cross-CU,
  JLS 6.6.1), public/protected veto (protected uncertain-safe,
  RECEIPTED UNPINNED — the one open four-outcome cell, a
  born-green protected control is a follow-up), package-private
  veto iff the importing file's package equals the holder's.
  K207 pins the table: the Inject arm (run-observed red,
  expected 1 was 0), the Produces arm, the cross-package
  package-private LIFT control (the REV 2 fold), the same-file
  composition control (0 both sides), the same-package
  package-private control (0 both sides).
- 4917185133 (tab-separated parameters): BOTH parser arms of
  the class — TextLayer19.parameters' separator computed on a
  whitespace-normalized LENGTH-PRESERVING copy (every Java
  whitespace separates type from name; `int\tx` was SKIPPED
  outright pre-fix, `Child200h< T >\tthis` parsed the name as
  `>\tthis` and shipped the FALSE DEFINITE — K208's run-observed
  red, the bot's step-by-step reproduced), and
  TextLayer02.parameterType the same normalization plus a
  whitespace-tolerant `final\s+` strip (the plan-review REV 2
  fold: the `'final '` ASCII-space literal would have left
  `finalString` even post-fix — the unit pin's second arm).
  MethodSymbol receipted out of the class (Soot signatures,
  machine-generated). BOUNDARY PROBES by run (the §15.2
  receipt): tab inside type arguments, tab before the name,
  CRLF+tab, `final\tString\tx` — all correct on the fixed
  parsers; `replaceAll("\\s"," ")` verified length-preserving
  for every JLS whitespace char.
- 4917185144 (K189's index assumption): the cell gains
  Assumptions.assumeTrue(JavacSourceSymbolIndex.enabled())
  before its fixture (the K189b pattern); no JVM property
  touched.

### Mutation ledger (each applied on the GREEN tree, focused
13-test runs including every round-9 K-cell, each reverted;
verified by run)

- M34 (revert both parser normalizations) → reds k208 + the
  JavacResolverAccuracyTest unit pin EXACTLY (2 per 13); the
  other 11 cells green (whitespace-irrelevant shapes).
- M35 (kill the accessibility conjunct) → reds k207 EXACTLY
  (1 per 13 — the Inject arm; the Produces arm and the
  controls behind it kill-attributed, the round-9 receipt-why
  discipline).

### The M34 moving-site list (the impl-review finding 1 fold —
the FULL consumer set of the shared parameters seam, every
shift correction-direction, no pre-existing fixture uses a
tab, searched)

The K188 key family: receiverDropped, declaredInitializerKeys,
memberKeysByOwner, receiverTolerantArity, textSignatureKey,
the receiver-as-injection-point mint. Beyond it:
JavacMemberCorrelation (arity in correlation identity),
JavacOverloadBijection (arity + textual type),
JavacRepositoryContractCorrelation, QuartzJobRegistrationScanning
(parameters.size()==1), SourceMetadataScannerReflectionLayer00
(parameter NAME equality — the pre-fix `>\tthis` name now
becomes `this`), SourceMetadataScannerRepositoryLayer,
SourceMetadataScannerFrameworkLayer00 (type tokens),
BoundedFrameworkModelCandidateMetadata (per-parameter JVM
descriptors). All previously-skipped-or-mangled shapes
become correct; no green moves.

### The adversarial passes

- Plan review: REVISE-FIRST@88, six findings — the
  same-file-before-private composition order (+ its control
  cell), the cross-package package-private LIFT control,
  TextLayer02's `final ` literal, the run-observed/kill-
  attributed naming, the front-loaded javadoc rewrites, the
  M34 moving-site list — all folded as REV 2 (ec033ca7,
  commit ec033ca7); no BLOCKER, no redesign; the compile
  probes (the field+private-type holder, the tab-receiver
  shape, CRLF+tab) run before the plan review.
- Implementation review: 93 IMPLEMENTATION-SOUND — the three
  production changes verified against the contract, the
  split-site/tab-fixture/member-type-fixture sweeps closed
  with no counterexample; the folds: finding 1 (the
  moving-site list, above), finding 2 (the same-file branch's
  inverted rationale corrected + the sibling-class residual
  receipted — landed as the doc-only 72cb07fe), findings 3-5
  receipted here (protected unpinned; the plan's unit-pin
  label corrected — the unit pin was a RUN-OBSERVED red,
  `expected String was Stringx`, not born-green; the boundary
  probes receipted above). No second pass owed (no production
  finding).

### Gates (the authoritative sequence, by run on the FINAL
tree — 72cb07fe; the round-9 discipline)

- make adapter-coverage: BUILD SUCCESS — default + large-archive
  + sootup zero failures (sootup 321/0), the JDK-25 append
  14/0, and check@coverage-floor: "All coverage checks have
  been met". RECEIPT (the transient): the round's FIRST gate
  run failed the floor at ratio 0.01 — the merged exec's
  sessions matched NO current classes (every warned class
  mismatched); the immediate rerun with the identical recipe
  passed, and the final-tree run passed again, the exec size
  identical (678,368 bytes) in the passing runs — a one-off
  orphaned-exec transient, never reproduced, receipted here
  rather than root-caused (three passing runs vs one
  non-reproducible failure on an unchanged tree).
- make adapter-test: BUILD SUCCESS — zero failures across the
  default, large-archive, and sootup executions (321/0
  visible; the full default lane green in the log).
- make java-lint: PASS — analysis JVM 17.0.21.1 (pinned), PMD
  new findings 0 (resolved baseline 2), CPD new duplications
  0.
- The heavy-lift queue helper remained unavailable (the app
  bundle's module is gone); all gate runs direct, receipted
  (round-9's receipt carries the discovery).

### Round-10 #246 ledger: nothing new (the plan review and the
impl review both confirmed — all three findings manifest on
this PR's round-9-introduced machinery; the sibling-class
same-file residual and the unpinned protected cell are
decline-direction follow-ups, receipted in the javadoc).

### Thread receipts (one per round-10 thread, pushed hashes
only)

4917185116 → RED 58ed6e8f / GREEN 286625c6 (K207);
4917185133 → RED 58ed6e8f / GREEN 286625c6 (K208 + the unit
pin, M34); 4917185144 → RED 58ed6e8f (the assumption).
