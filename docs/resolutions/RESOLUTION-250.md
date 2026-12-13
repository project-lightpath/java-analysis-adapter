# RESOLUTION-250 — Annotation-value blindness and simple-name rigor: three seams fixed, one deferred

Issue #250 (carved from #246 at the owner's suggestion; probe receipts
PLAN-248-review §1 T3/T4/T6). Branch `issue-250-seam-blindness`,
feature base = the PR #248 branch tip `4315b6c6` (`issue-238-seed-dispositions`,
NOT merged). Plan: PLAN-250.md (adversarial plan-review rounds 1-5,
12 findings folded, CLOSED at 0.94).

## What landed

### E-add-1 + E-add-2 — the DIRECT-annotation policy (GREEN_250_02)

One shared policy inside each boolean helper of
`SourceMetadataScannerTextLayer13`: the name checks run over
`maskAnnotationArguments(block)` (1:1 length-preserving, paren interiors
blanked, annotation NAME tokens survive, internal
stripComments+maskStringLiterals chain). A nested
`@Carrier(@Inject)` / `@Carrier(@ApplicationScoped)` VALUE occurrence no
longer fires:

- `hasInjectionAnnotation` — all four `FrameworkInjectionScanning` call
  sites inherit (constructor explicit FIS:53, constructor annotated
  FIS:56, field FIS:258, method FIS:293 — the audited weakness-class
  set, including the constructor arms the issue text did not name but
  AGENTS' fix-the-class rule demands). The RAW blocks keep flowing to
  `JavacFrameworkQualifierFamilies.injectionQualifiers` and
  `injectionParameters` — the issue's original-block-preservation
  constraint holds by construction (the mask never leaves the helper;
  pinned end-to-end by K250f's `Named:custom` qualifier-value control).
- `cdiBean` — both `cdiBeanDeclared` arms (file-level FES:592, nested
  FES:596) and both its callers (`isQuarkusBeanCandidateDeclared`,
  the #172 base witness IOS:167) share the identical policy; NO
  semantic forking between call sites (issue constraint); the #172
  base arm's deliberate shape/veto-blindness is untouched.
- The FACT path inherits: `BoundedFrameworkModel.injectionFacts` mints
  from these observations through the bean gateway, and no separate
  fact-side marker re-scan exists — verified in plan preflight and by
  the end-to-end RED cells (facts existed before, gone after).
- Known fail-open leak (pre-existing, decline-safe direction, pinned
  by K250j's boundary control): the masker skips UNCLOSED annotation
  parens (TextLayer07:147-149), so `@Carrier(@ApplicationScoped` without
  its closing paren still admits.

### A-add — qualified anonymous allocations (GREEN_250_04)

`anonymousConstructorOpening` now walks dot-separated qualified
segments: after `qualifiedIdentifierEnd` (returns at the first `<`),
skip the optional type-argument group, then return at the constructor
`(`, continue across a `.` via `segmentAfterDot`, or fail safe.
`new Outer<String>.Inner<Integer>(){...}` — legal Java, JLS 15.9
ClassOrInterfaceType qualifier form (javac-probe receipt; the
`new Outer<String>().Inner` spelling does NOT compile) — now records
an anonymous range, so the body's members take anonymous treatment
(unknown-owner abstention, `anonymousPosition` decline) like every
other anonymous body instead of fabricating the top-level owner
(K250k: the fabricated `demo.Outer250k#produce` producer fact and its
mirror-absent abstention are gone). The java-lint lane's
cognitive-complexity threshold forced the segment walk into a private
`constructorOpeningAfterIdentifier` (+ `segmentIdentifierEnd`) —
behavior identical, placement documented in the commit message per
AGENTS; the rewrite also RESOLVED the baseline's one old TL13 finding.
Whitespace shapes (`new Outer ()`, `Outer <String>()`) preserved
(plan round-1 finding 1 — the replaced tail had its own skipWhitespace).
Fail direction unchanged: unclosed generics, EOF tails, empty and
single-character inputs, and the `.`-overlap boundary all fail to -1.

### E-add-3 — DEFERRED behind #246-B (not attempted)

The canonical `jakarta.ws.rs.Path` rigor for BOTH twins (the nested arm
FIS:237-248 and the file-level disjunct FIS:141-146) rides
`canonicalAnnotationOccurrences` (TextLayer12:49-60) — the exact seam
PR #247 item B (still open) reworks with the member-shadows-import
guard (the K133 single-type-import false-DEFINITE window). Landing
beside it would mint two consumers whose namesake-shadow semantics
#246-B immediately redefines; the owner pre-blessed the sequencing
("E-add-3 should land after #246-B, not beside it"). Both twins'
K121/K127h/K81 rigor-parity cells stay green UNCHANGED — the diff
touches neither arm. Evidence recorded in PLAN-250 §1 and the PR
description.

## Cells (all ADDITIONS; zero edits to existing tests)

- `FrameworkEntrypointFactsTest` K250a-K250j: field/method/constructor
  VALUE-marked injection declines (K250a/b/c/d — K250d the corrected
  two-constructor Spring shape), the #248 relaxation-window twins
  (K250e = T3's `Outer3$Nested#bogus`, K250h = T4's
  `Outer4$Nested#real`), the file-level cdiBean VALUE class (K250g),
  the inherited-observer base witness (K250i — class kind, non-vetoed,
  abstract per IOS:159-167), and the controls (K250f direct `@Inject` +
  RAW-block `Named:custom` qualifier value; K250j direct `@Named`
  admission, string-literal boundary, unclosed-paren leak pin).
- `FrameworkEntrypointFactsTest` K250k: the qualified-generics
  anonymous producer abstains end-to-end. K250l (impl-review round 1):
  the @Resource disjunct discriminator.
- `AnonymousConstructorOpeningTest` (new class, 24 cells): 9 controls
  that worked pre-fix (incl. K129's `java.lang.@Mark Object()` shape
  and the diamond), 6 missed-shape cells (RED), 7 fail-safe pins
  (-1 both worlds) — the AGENTS boundary rule's empirical probe
  (empty, single-char, overlap, exact-boundary, whitespace shapes) +
  plainAnonymousRangeCountControl + the three-segment A<B>.C<D>.E<F>()
  pin (impl-review round 1) — 9 controls + 6 missed-shape + 7
  fail-safe + 1 extract control + 1 three-segment pin = 24. ERRATUM
  (round-2 review): RED_250_04's commit message says "22 boundary
  cells" but the file landed with 23 @Test methods — the count
  omitted the extract-level plainAnonymousRangeCountControl; the
  disposition was always complete in the assertions themselves.
- `AnnotationMarkerPolicyTest` (new class, 3 direct cells): pins the
  masker's documented unclosed-paren fail-open leak (an e2e fixture
  cannot carry an unclosed paren through javac) and the positive
  masked policy (VALUE declines / direct-with-arguments admits).

## Gates (receipts by run)

- Focused RED run (pre-GREEN): 8 decline cells RED with fabricated
  facts identical to the PLAN-248-review §1 probes; controls green.
- `make adapter-test` (post-GREEN, full lane, 8-way parallel):
  1425 + 1 + 320 across the three executions, ZERO failures.
- `make java-lint` (pinned Temurin 17.0.21.1): PASS, 0 new PMD
  findings, 1 resolved baseline finding, 0 CPD duplications.
- `make adapter-coverage` (pinned JDK 17 + JDK 25 union): all four
  executions green (1425+1+320+14 java25), zero failures; the
  before/after target/classes digest held (no class-id taint);
  JaCoCo `check@coverage-floor`: all coverage checks met (85% floor,
  ManualAnalysisMain excluded).
- Mutation receipts: by run — reverting only the two maskings re-fails
  all eight decline cells; the RED and GREEN commits are separate and
  each RED cell was observed failing by run before its GREEN flip.
- RED-probe corrections disclosed per the mv10 corrected-run precedent
  (K250d reshaped, K250i class-level block, K250f attribute observable)
  — PLAN-250 §8 disposition log and the RED_250_02 commit message.

## Residual ledger (the raw-marker-predicate class)

Every live boolean marker predicate over raw
`hasAnnotation`/`annotationOccurrences` in src/main is enumerated in
PLAN-250 §7 (five review rounds to exhaustiveness): the two fixed
helpers; the value-masked FIS @Path arms; residual rows receipted for
adoption elsewhere, never fixed here (FrameworkRouteScanning:75/344
Path; FrameworkBeanScanning:91/186/302-303/409-410
Alternative/Primary — FALSE-DEFINITE directions disclosed;
SourceMetadataScannerFrameworkLayer00:195;
cdiProducerAnnotation's marker half; TextLayer17:27;
routeAnnotations TextLayer16:110 — route evidence fabrication;
JavacFrameworkConditionValues:94 + the FBS:178 decline→textual reguess
condition seam, both sites named); EXEMPT value consumers
(JavacFrameworkQualifierFamilies:122-123/131-132 enrichment gates —
residual, manifestation audited); the out-of-class boundary sentence
(evidence collectors addSymbols/conditionAnnotations/annotationSources,
value consumers annotationArguments/values/profileValues, the canonical
resolver family — #246-B territory incl. ArcVetoScanning's
fact-losing false-veto direction, and the dead code:
MethodInfo.hasAnnotation State:517-518, TextLayer19.injectionQualifiers
:143 — zero src/main callers, never deleted in-PR).

## Implementation-review round (disposition)

- **Round 1** (fresh adversarial subagent, full-tree sweep: caller
  re-sweeps, fact-path trace, a COMPILED scratch probe of the
  multi-segment shapes, pins-something spot-checks, prose-claim audit):
  IMPL-SOUND at 0.90 — 3 MINOR + 2 NIT, all folded in REVIEW_250_01:
  (1) K250j's unclosed-paren "pinned" claim trimmed to honest doc, the
  leak pinned by new DIRECT unit cells; (2) K250l added — the
  @Resource disjunct discriminator (a weaker one-mask-of-three
  regression would have passed every prior cell); (3) the
  three-segment qualified-generics pin (false-DEFINITE miss
  direction); (4)+(5) the evidence receipts owed — this section's
  verbatim lane lines and this file ARE that fold. The reviewer's
  verified-clean list: both-arms inheritance, no forking,
  original-block preservation by construction, fact-path inheritance,
  the residual class complete against a fresh sweep, decline-only
  concertina on every anonymous-range consumer, K134/K145 arm-guards
  intact, tests purely additive (517/0 then +208 more), docs placed,
  the E-add-3 deferral honored (only TextLayer13 touched in src/main).

## Verbatim gate receipts (EVIDENCE_250)

- `make adapter-test` (final tree): "Tests run: 1430, Failures: 0,
  Errors: 0, Skipped: 1" (default execution) + "Tests run: 1,
  Failures: 0, Errors: 0, Skipped: 0" (large-archive) + "Tests run:
  320, Failures: 0, Errors: 0, Skipped: 0" (sootup) — zero failures
  across all three executions. (Pre-fold run: 1425+1+320, same zero
  failures; the +5 is this round's cells. The adapter-coverage lane's
  default execution reported Skipped: 4 under the JaCoCo agent env —
  environment-conditional skip cells, zero failures both ways,
  disclosed.)
- `make java-lint` (pinned Temurin 17.0.21.1): "analysis JVM:
  17.0.21.1 (pinned: 17.0.21.1)", "PMD new findings: 0; resolved
  baseline findings: 1", "java lint gate: PASS (no findings outside
  the reviewed baseline)" — repeated after the round-1 fold.
- `make adapter-coverage` (pinned JDK 17 + JDK 25 union; run 2026-12-12
  on the PRE-review-fold tree — the +5 REVIEW_250_01 cells postdate
  it; direction-safe: added tests cannot lower production-line
  coverage, and CI's merge-blocking coverage lane re-runs on the final
  tree — rerun receipt appended below): default 1425/1-skip +
  large-archive 1 + sootup 320 + java25 14, zero failures; the target/classes before/after digest held (no class-id
  taint); "All coverage checks have been met" (85% line floor,
  ManualAnalysisMain excluded).
- `make adapter-coverage` RERUN (2026-12-12, the FINAL tree incl. the
  REVIEW_250_01 fold): default "Tests run: 1430, Failures: 0, Errors:
  0, Skipped: 4" (the 4 conditional skips are the same agent-env
  self-skips disclosed above) + large-archive 1 + sootup 320 + java25
  14, zero failures; digest guards held; "Analyzed bundle ... 412
  classes" / "All coverage checks have been met".
- Mutation receipts: by run — the 15 decline cells were each observed
  RED before GREEN_250_02/GREEN_250_04 and GREEN after (round-2
  review's reconciliation: 8 E-add cells K250a/b/c/d/e/g/h/i + 6 A-add
  missed-shape unit cells + K250k end-to-end = 15; the earlier '16'
  was an off-by-one receipt slip); the round-1
  discriminator additions are green-on-arrival pins against the named
  weaker-variant mutations (masking 2-of-3 disjuncts; a two-segment
  unroll), each with the regression direction stated in its javadoc.

## Interaction with open siblings

- #246-A (sentinel root): this diff records ranges its arm-guards will
  later consume; the cells assert the world AS IT IS in this tree and
  #246 owns its own rebase.
- #248 (unmerged feature base): the verification covers BOTH
  populations — merge-base-population cells (K250a/b/c/g, the
  pre-existing hole) and relaxation-window cells (K250e/h, net-new on
  #248's member-gate relaxation) in one suite, so neither review loop
  re-finds the other's half.

## CodeRabbit round 1 on PR #252 (discussion_r4901749612) — adopted, fixed in-PR

The review's single finding (Minor, Functional Correctness) was
triaged, planned (PLAN-250 section 9, adversarial plan-review rounds
1-3, PLAN-SOUND 0.93), fixed, and double-reviewed:

- ACCEPTED: the shared masker's annotation-NAME pattern
  `@[A-Za-z_][\w.]*` (TextLayer07, pre-GREEN :138) was ASCII-only
  without `$`, so a legal JLS 3.8 Unicode-named carrier
  (`@\u03a9x250m(@ApplicationScoped)`) slipped past the mask and the
  E-add-1/2 masked-marker checks still saw the nested VALUE — the
  fix's own completeness gap, in-diff for this PR.
- FIXED (GREEN_250_03): the ONE pattern widens to
  `@\p{javaJavaIdentifierStart}[\p{javaJavaIdentifierPart}.]*` — the
  JLS 3.8 identifier classes. Strict decline-safe superset, verified
  by FOUR independent empirical probes (two plan reviewers' code-point
  sweeps + adversarial differentials; the impl reviewer's differential
  + mutation probe shadowing pre-GREEN classes + surrogate-pair bonus:
  astral names gain masking too). ASCII behavior byte-identical except
  `$`/Unicode in name position; the suite's single arg-bearing
  `$`-named annotation (`@Named$k`, JFAMT:1021) is pinned by
  State:99's ASCII INJECT_FIELD arm over raw source — golden cells
  re-run green by the reviewer.
- CELLS (RED_250_03 + REVIEW_250_02): AnnotationMarkerPolicyTest +6
  (three decline cells, the directUnicodeNameIsNotAScope control, the
  unclosed-argument leak pin extended to the widened name class, and
  the closed whitespace-variant pin) and K250m e2e — all RED by run
  pre-GREEN, green post-GREEN; the literal-UTF-8-U+03A9 encoding
  requirement is documented and load-bearing (section 9.2).
- GATES: adapter-test zero failures across all three executions;
  java-lint PASS (0 new findings); CI's merge-blocking coverage lane
  runs on push. Impl-review rounds 1-2: IMPL-SOUND, every finding
  folded (the missing whitespace pin, the cite-shift audit, the
  trailing newline, the cross-rebase count reconciliation).
- The sibling ASCII-annotation-NAME regex family (occurrence scan,
  extraction arms, constructor-site regex — ~14 sites) stays
  boundary-sentenced as pre-existing seams with directions recorded in
  PLAN-250 section 9.3 — never fixed in this PR.

## CodeRabbit round 2 on PR #252 — adopted, fixed in-PR

The round-2 finding (whitespace in qualified annotation names) went
through the same full discipline:

- TRIAGED with an own javac probe (pinned Temurin 17.0.21.1): all four
  ws spellings of a qualified annotation compile (`@ demo . Carrier
  (@Scope)` etc.) and the masker's pattern stopped at the first
  whitespace — the E-add-2 blindness survived round 1's widening for
  ws-qualified carriers. In-diff.
- PLAN section 10, adversarial plan-review rounds 1-2 — round 1's
  probe caught the MAJOR: the first proposed pattern's unbounded
  dot-join group StackOverflowErrors java.util.regex at ~8k joins
  (Loop.match recursion; hostile-but-reachable input) — the landed
  pattern carries the behavior-neutral {0,64} bound with the
  fail-decline boundary pinned by cells (64/65 join edge + the 9k
  hostile no-SOE pin). Round 2's whole-corpus walk: 868 files
  (superset), zero divergences.
- LANDED as RED_250_05 (5 RED cells by run, exactly the section 10.2
  matrix incl. the bound edge) + GREEN_250_05 (the ONE pattern) —
  gates green by run (adapter-test 1560+1+320 zero failures — the
  #257 denominator shift disclosed; java-lint PASS, 0 new findings).
- IMPL-REVIEW rounds: the adversarial reviewer verified BOTH WORLDS
  through the real helpers with shadowed pre-GREEN classes (the four
  decline cells genuinely RED pre-GREEN), SOE-immunity at 32k
  joins/1M spaces, the 64/65 edge genuine, #257's merge has zero
  overlap with the 19 masker call sites, the landed pattern
  compiled into target/classes and tree-identical to the reviewed
  GREEN — IMPL-SOUND ~0.95; its one NIT (the prose said "segments"
  where the bound counts whitespace-joins) folded in REVIEW_250_03.
- The whitespace-join sibling family (import patterns
  TextLayer06:80/:91 — `import demo . Carrier;` compiles and is
  invisible to canonical import resolution, the deepest of the
  family; the occurrence scanner's target prefix; the
  constructor/method/declaration arms; the qualifier textual capture)
  stays boundary-sentenced — decline-direction, adopted by the #246
  E-family, never fixed in this PR.
