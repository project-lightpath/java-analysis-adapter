# RESOLUTION-243 — The four heavy lifts (C7vu-, C7vvC, C7vvL, C7vvU)

Issue: project-lightpath/java-analysis-adapter#243. Branch
`issue-243-heavy-lifts` (rebased on the #238 seed graft, PR #248,
e0f48d51). Plan: `docs/plans/PLAN-243.md` (8 revisions, adversarial
plan-review loop closed at ROUND-3-CLEAN). All ArC receipts cited
here are first-hand (arc-processor 3.40.1 source + local jar
bytecode cross-check; fetch receipts in PLAN-243 §1).

Boundary reminder (the PR-body declaration): "Findings on
pre-existing seams or on review-loop-added code outside THIS
issue's four items are #246 scope — reply with the issue link,
never fix in-PR." Known #246-scope items adjacent to this work:
the k146 static/final FIELD-half defect (certified pre-existing on
untouched c0ad0dc0-era trees by pristine baseline; NOT in the
grafted cell set), the DAgU0 mint-side `unknown`-sentinel siblings,
the seam-wide mask residue, the sentinel design, the
member-shadows-import family.

## Item 4 — C7vvU: whitespace-aware qualified annotation names

- RED_243_4 (`938d279d`): K147 — the K129 anonymous-gate shape with
  the JLS 3.5 whitespace-qualified name `@ demo . Mk147`; verified
  red by run (Tests run 1, Failures 1, exactly this cell — the
  anonymous producer fabricates `demo.AnonProd147#produce` as a
  top-level owner; K129 control green).
- GREEN_243_4: the inline type-use skipper's name scan becomes
  whitespace-aware in the segment-parser style (whitespace around
  the dot = segment separator; first and every post-dot segment
  gated on identifier start). `segmentAfterDot` untouched.
  Verified green by run: K147 (1/0), K129 (1/0), K126 (1/0).
- REFACTOR_243_4: PMD-forced helper placement — the name scan
  extracted to `qualifiedAnnotationNameEnd` (CyclomaticComplexity +
  CognitiveComplexity on the inlined form were the java-lint gate's
  only 2 new findings); behavior-identical, placement documented
  per AGENTS.
- Mutation receipt mv243_4: the fix reverted to the pre-fix body ⇒
  K147 red again (Tests run 1, Failures 1), K129 stays green — the
  cell pins its own defense.
- Boundary probes (scratch, PLAN-243 §0.3): 8/9 RED on the pre-fix
  scan → 9/9 GREEN after (bare-dot `@ . M` declines pinned as the
  verdict change; `@A.B` ≡ `@ A . B`; empty segment, single-char,
  tabs/newlines, trailing dot = -1, arguments arm unchanged);
  sames re-verified by the K147/K129 runs on the grafted tree.
- Full gates (this item, after REFACTOR_243_4): adapter-test zero
  failures across all executions (320 default-lane tests);
  java-lint zero new findings (the inlined form's 2 complexity
  findings were the refactor's cause, receipts above).

## Item 2 — C7vvC: producer-declaring nested beans

- RED_243_2 (`b54e2976`): K148 — the unscoped static Factory with
  `@Produces` + `@Inject` inside a `@Path` outer; verified red by
  run (Noise: the first draft let Helper148 double as produced and
  injected type, materializing a candidate-pair — the fixture now
  separates Widget148 (produced) from Helper148 (injected), which
  is also the honest cell: the gate question must not ride the
  dual-candidate resolution rule).
- GREEN_243_2: the producer-evidence arm — `memberGatewayAllows`
  admits a shape-eligible NESTED owner in the new
  `FrameworkBeanScanning.producerEvidenceOwners` set (ONE pass per
  model build; INSTANCE `@Produces` only; the K112 anonymous gate
  inherited by construction; keyed on the position-resolved
  `ownerTypeFor` owner — never candidateId/`factOwner`, which names
  the file-top-level). Verified green by run: K148, K148b, K121,
  K112 (each 1 test, 0 failures).
- Controls (K148b): the non-producer sibling Nop declines (evidence
  never crosses owners); a STATIC producer never enters the set
  (instance-method requirement).
- Residuals (documented, decline-safe): the TOP-LEVEL
  producer-declaring half stays declined (this issue's scope is the
  nested shape; the top-level arm returns first); ArC strict-mode
  declines the whole shape (the adapter models the default mode).
- Mutation receipt mv243_2: producer arm disabled ⇒ K148 red again
  (1/1), K148b/K121 stay green.
- Full gates (this item): java-lint zero new findings; adapter-test
  — first run collapsed with 987 fast `NoClassDefFoundError`s on
  `JavacSourceSymbolIndex$ErrorCodeRow` (a class present in
  source) — diagnosed as STALE `target/classes` after a long
  mixed filtered-run sequence inside one ticket, plus a leaked
  `JAVA_TOOL_OPTIONS=-Xmx3g` from the script's single-cell runs;
  CLEAN rerun (`rm -rf target/classes target/test-classes`, no
  leaked env): zero failures, all executions (the era's
  gate-log "Tests run: 320" line was the sootup execution's
  count, not the suite — the zero-failure claim is the receipt),
  BUILD SUCCESS. Lesson (recorded): full-gate scripts clean target
  classes and never export JAVA_TOOL_OPTIONS across make calls.

## Item 1 — C7vu-: inherited injection sites

- RED_243_1 (`2f0e1f8e`): K149 (fields, private included) + K150
  (initializers with the seenMethods dedup) — verified red by run
  (both 1 test 1 failure; K105 observer-witness control green).
- GREEN_243_1: `InheritedInjectionScanning` — the inherited-
  injection witness channel mirroring the observer channel: base
  eligibility (class ∧ vetoed ∨ abstract ∧ bean-annotated — the
  observer predicate mirrored); bean-evidence single-level children
  (merged promotions ∪ the unified candidate predicate; K57/K50
  discipline pinned by K151; K20 non-circularity); FIELDS witnessed
  wholesale (private included — the ArC no-visibility-check
  receipt); INITIALIZERS per-key with text keys name+parameters
  (the RETURN slot absent BY DESIGN — the point carries no return
  type; the over-match residual recorded); the child's declared-key
  set over ALL its methods, annotates or not (the un-annotated
  override suppresses — K150's receipt shape; nothing replaces it).
- The static/final defense (K152): witness-LOCAL declaration-window
  probe — the F1-masked source from the point's declaration start
  (field matches begin at the `@`; METHOD matches at a leading
  bracket token, hence the declarationStart normalization for
  methods) up to the first `{`/`;`, matched through the shared
  word-boundary hasModifier. NEVER the #246 item C INJECT_FIELD
  regex fix (reply-with-issue-link scope): a static or final base
  field declines at the witness even though the seam-wide upstream
  exclusion defect still fabricates the point itself for bean
  owners (the K151-era observation; the defect stays #246's).
  First draft's backward-prefix probe was a silent NO-OP (the
  window lies AFTER the point's offset) — caught by K152's first
  draft failing with the modifiers missing from its own fixture;
  production cage: the declaration-window probe.
- Controls/regressions: K151 (no child / abstract child / vetoed
  child — all decline), K152 (static + final fields decline, the
  same base's instance field and FINAL initializer witness),
  K105, K148 green by run after every change.
- Mutation mv243_1: witness lookup emptied ⇒ red exactly {K149,
  K150, K152-positive-arms} (K152 is a MIXED cell — its negative
  assertions pass trivially under arm-disable; the POSITIVE arms
  break: recorded as the corrected receipt expectation), K151
  pure-decline stays green.
- REFACTOR_243_1 (`PMD CognitiveComplexity ×2`): memberKeysByOwner +
  unclaimedMethodKeys extracted; behavior-identical, placement
  documented.
- Full gates (this item, after REFACTOR): java-lint zero new
  findings; adapter-test zero failures across all executions zero failures on the clean tree.

## Item 3 — C7vvL: one-side-correlated override suppression

- RED_243_3 (`b7406e52`): K153 — verified red by run (the base keeps
  the extra fact; K125 tag-cell control green).
- GREEN_243_3: the scoped STRICT correlation retry —
  `JavacMemberCorrelation.correlatedMethodStrict` tolerates ONLY
  the `multi_type_file` abstention (the strict request threads
  `correlated` → `correlatedWithIndex`; comment-corrupted,
  error-typed, member-absent, the bijection and the `windowed`
  offset identity all unchanged; the `withSilencedEvidence`
  build-failed conversion keeps the trigger from ever firing on a
  failed index); `observerSignatureKey` retries through it only on
  a standard-path `multi_type_file` abstention, and a retry that
  also abstains falls to the TEXT key (the `\u0001` tag stays as
  fallback defense). The javadoc's C-p1U mixed-domain paragraph is
  corrected: the narrowed post-#243 one-side residual covers only
  the other abstention causes.
- Controls: K153b (a same-name same-arity member in the child
  file's OTHER top-level type never disturbs the retry — the group
  is same-file owner-scoped; the observable pinned); K153c
  (comment-corrupted parameters keep the child on the TEXT key —
  the guard fires before the retry, the base KEEPS the extra fact
  at POSSIBLE: the narrowed residual, never a false DEFINITE).
- Mutation mv243_3: retry trigger disabled ⇒ red exactly {K153,
  K153b}; K153c and K125 stay green — the cells pin their own
  defense.
- Spike receipts (PLAN-243 §0.3): the design was validated on the
  PR-242 reference tree first — global removal and scoped retry
  both fixed the shape with K125 green and the 370-test sweep flip
  clean.
- Full gates (this item): java-lint zero new findings; adapter-test
  zero failures across all executions on the clean tree (the
  "320" line in the gate log was the sootup execution's count).

## All four items — status

| Item | Finding | TDD chain | Gates |
|------|---------|-----------|-------|
| 4 | C7vvU whitespace-qualified annotation names | RED 938d279d → GREEN b703c99b → mv243_4 → REFACTOR 19409af8 | adapter-test zero failures across all executions, java-lint clean |
| 2 | C7vvC producer-declaring nested beans | RED b54e2976 → GREEN e2a8c001 → mv243_2 | adapter-test zero failures across all executions (clean rerun), java-lint clean |
| 1 | C7vu- inherited injection sites | RED 2f0e1f8e → GREEN c0354f6c → mv243_1 (mixed-cell receipt corrected) → REFACTOR e4d93bca | adapter-test zero failures across all executions, java-lint clean |
| 3 | C7vvL one-side-correlated override suppression | RED b7406e52 → GREEN (scoped STRICT retry) → mv243_3 | adapter-test zero failures across all executions, java-lint clean |

Note: the k146 static/final FIELD defect is a red herring for THIS
branch — the grafted cell set runs K105–K145; the defect stays #246
scope (certified pristine baseline on the pre-graft trees, PLAN-243
§0.3; the item-1 witness-local declaration-window defense keeps the
new arm from fabricating through it).

Post-implementation adversarial review loop:

ROUND 1 (verdict: IMPLEMENTATION-UNSOUND → fixed in-PR):
- BLOCKER (finding 1): JLS 8.3 modifiers BEFORE the annotation
  (`static @Inject Helper f;`) escape the window defense — the
  INJECT_FIELD match anchors at the `@`, so the forward window
  never reads the leading modifier; K152's new
  `staticBeforeAnnotations` shape FABRICATED (verified red by run:
  expected 0, was 1 — commit 68346b2e).
- MAJOR (finding 2): a `;`-anchored METHOD point yields an EMPTY
  window on the suffix scan — fail-open, not the claimed
  fail-closed (the reviewer's unreconciled caveat about an upstream
  method-static decline: none exists — methodInjectionPoints mints
  static @Inject methods; the witness-local probe was the only
  guard). Pinned by K152's `staticInit` (`@Inject static` after a
  field's `;`).
- Both fixed (ONE commit): the window now walks the F1-MASKED
  whole-file source (length-preserving, offset-aligned — the
  typeAnnotationBlock precedent) BACKWARD to the previous `;{}`
  boundary (reading past the anchor: modifiers before annotations
  are in-window) and forward to the first terminator strictly after
  the offset; malformed/empty windows decline (fail-closed),
  never fail-open. EVIDENCE-HONESTY CORRECTION (round-2 finding 2):
  the shipped K152's `staticInit` follows finalInit's `}` BODY
  brace, so R1 finding-2's `;`-anchored-static shape was pinned by
  no cell — the RED receipt recorded "both shapes" but JUnit
  aborted at the first failing assert, so staticInit's assert was
  never evaluated red (the pre-fix declarationStart window caught
  it coincidentally). The round-2 pin: `staticInitAfterSemi` is
  declared DIRECTLY after the `;`-ending field — the true shape;
  its red-strength is proven by the defense-hard-off mutation
  (below), since the pre-fix tree cannot be re-run.
  RERUN SUBTLETY (found by the first green run,
  folded into the same commit): when the point's offset sits ON a
  real boundary char (a METHOD match anchored at the previous
  member's `;`), the backward walk must NOT extend behind the
  anchor — the text behind it is the PREVIOUS member's header, and
  the first run declined `finalInit` by reading
  `staticBeforeAnnotations`' `static`. The anchor-bounded start is
  the production rule.

ROUND 2 (verdict: findings 1-2 remain → fixed in-PR):
- BLOCKER (finding 1): a POINT MINTED INSIDE A STRING LITERAL —
  INJECT_FIELD runs over comments-only-masked
  `structuralSource`, so a literal-spelled `@Inject Helper fake;`
  (or a text block) PHANTOM-matches into the pre-filter point list
  the witness consumes. The pre-existing gate declined such points
  for eligible bases; the NEW third arm admitted them (the
  static/final window defense checks only modifiers). Verified red
  by run: `quarkus:injection:demo.Base149#fake(Helper149)`
  FABRICATED (expected 2, was 3 — commit 3b5c9101). NEC CLASS: the
  new arm enables a pre-existing regex seam's phantom — same rule
  as R1 finding 1, in-PR. FIX: the masked-vs-raw ANCHOR probe — a
  REAL declaration's anchor char is structural code, identical
  before and after the F1 chain; a literal/comment interior char
  is blanked. Any masked-away anchor declines the witness
  (fail-closed). K149's phantom assertion pins it green.
- MAJOR (finding 2): the evidence-honesty defect above — the true
  `;`-anchored shape now pinned by `staticInitAfterSemi`, the
  three false prose sites corrected (the assertion message, this
  record, and the RED/GREEN commit claims annotated as history).
- NIT 3: the `'{'/'/'` inline-comment typo — fixed to a brace.
- NIT 4: the dead `end <= point.sourceOffset()` clause — noted,
  left (harmless; the fail-closed claim holds for every reachable
  input, verified by the round-2 reviewer).
- #246 routing (issue-link only): the ROOT regex defect —
  INJECT_FIELD (and METHOD) minting phantom points over
  non-literal-masked `structuralSource` — also fabricates through
  the CANDIDATE arms for bean owners today (the string-phantom
  fabrication class predates this PR there); the witness-side
  masked-anchor probe closes this arm's exposure only. Listed for
  #246 with the KO-fix precedent (a seam-wide literal-mask fix #
  246's scope).
- Verified-clean sections (round 2's fresh-eyes sweep): the R1
  window mechanics across the seven probe classes (anchor-on-`{`,
  static-before-annotation methods, comment-masked `static`,
  annotation-args, array initializers, first-member, worst-case
  back-reach); witness-map semantics; the @Path-child residual
  presence; producerEvidenceOwners; correlatedMethodStrict scoping
  (with the withSilencedEvidence blocking proof);
  qualifiedAnnotationNameEnd's full probe matrix; the
  K147/K148/K148b/K149/K150/K151/K153 fixture pins-strength.

ROUND 3 (verdict: findings 1-3 remain → fixed in-PR):
- BLOCKER (finding 1): the LOCAL-VARIABLE phantom — a legal
  `@Inject Helper local;` declaration inside a method body of an
  eligible base matches INJECT_FIELD, passes the anchor probe
  (real code), has no static modifier, and rode the wholesale
  field witness: `quarkus:injection:demo.Base149#local149`
  FABRICATED (verified red by run: expected 2, was 3 — commit
  da58d81d). NOT the #246-routed literal-mint root (a different
  defect class — missing scope discipline); the new arm creates
  the eligible-base manifestation, in-PR by the R1F1/R2F1 rule.
  FIX: the type-member SCOPE GATE in memberKeysByOwner — field
  points must sit at their innermost owning type's body brace
  depth (`isTypeMemberScope`, the TextLayer13 precedent); method
  points are exempt (the methods() declaration extraction cannot
  mint a local). [CORRECTED BY ROUND 4: the exemption was
  under-broad — methods() has NO scope filter and can mint an
  unextracted-sibling or anonymous-body method; the gate now
  covers BOTH kinds, see ROUND 4.]
- MINOR (finding 2): the text-block phantom arm pinned by no cell
  — added the K149 `fake2` sibling (rides
  `LiteralMasker.consumeTextBlock`, a different method from the
  string path; declined today, reddens if that method ever
  regresses).
- NIT (finding 3): the anchor probe's malformed-source false
  decline (an unterminated literal swallows a later real
  declaration → the real anchor is masked → lost fact) —
  documented in memberStaticOrFinal's inline comment (fail-closed
  direction); the "cheapest complete probe" over-claim corrected.
- Verified-clean (round 3): the text-block probe path (verified
  HOLDS: structuralSource's CommentMasker passes text-block
  content verbatim — the phantom MINTS — but
  `LiteralMasker.consumeTextBlock` blanks interiors so the probe
  DECLINES); comment/char-literal impossibility at the mint; the
  missing brace-depth discipline confirmation; K149's
  phantom-detection path (via the witness arm, no accidental
  filter); K152's staticInitAfterSemi anchoring trace; the member
  gateway/producer/observer/parser seams re-swept clean; the \n
  -anchor window's safe back-walk through blanked regions.

ROUND 4 (verdict: finding 1 remains → fixed in-PR):
- BLOCKER (finding 1): the METHOD-KIND phantom via the
  containing-empty owner fallback — an UNCLOSED sibling type in
  the base's file is dropped by extractTypeDeclarations (no
  matching close) but methods() (NO scope filter) still mints its
  @Inject method, and `computeTypeContaining`'s containing-empty
  fallback renders the owner as `file.typeName()` — the eligible
  BASE's name. The round-3 method exemption passed it; the third
  arm admitted it:
  `quarkus:injection:demo.Base154#init(Helper154)` FABRICATED
  (verified red by run: expected 1, was 2, commit 90f84ff4; the
  real base field still witnesses — K154 pins both halves).
  FIX: the scope gate now covers BOTH kinds; the METHOD gate
  index skips one anchor char when the offset sits on a real
  boundary (the round-4 fix-direction note: the METHOD match
  anchors AT the type body's `{` for first-in-body methods, and
  a naive offset gate would false-decline them by the
  outer-of-body depth at the anchor).
- MINOR (finding 2): anonymous-body METHOD points and named
  types declared inside anonymous bodies key the witness map
  under the `"unknown"` sentinel — the method half closed by the
  extended gate (declines by depth, mirroring the fact layer's
  anonymousPosition arm); the SENTINEL half (a named-inside-anon
  @Vetoed type + a bean child `extends unknown`) requires the
  #246-routed sentinel class → reply-with-issue-link there.
- NIT (finding 3): the round-3 prose over-claims corrected in
  place (memberKeysByOwner's comment rewritten; the §ROUND 3 FIX
  line annotated).
- NIT (finding 4): the gate passes the RAW source where the
  precedent callers pass the literal-masked source — traced
  harmless (typeBodyOpening's header walk; annotation-arg braces
  parenthesized; the depth index is masked independently; any
  divergence decline-direction) and documented inline.
- Verified-clean (round 4): the R3 repro trace through the gate;
  the field-half boundary matrix (nested types witnessed, anon
  fields doubly declined, local-class fields dead-end at
  cdiBeanDeclared's local decline, lambda/initializer-block
  locals declined by depth, enum-constant bodies declined);
  the three defenses conjunctive-independent (K149's fake shape
  proves the coverage split); K149's pins-strength final pass
  (the size assertion is a TRUE net over all injection facts);
  item-2/3/4 fresh re-read clean.
- MINOR 3: the stale class javadoc (the superseded backward-prefix
  no-op description) updated to the masked declaration window.
- MINOR 4: the @Path-child evidence omission is now a DOCUMENTED
  residual on the child-evidence enumeration (decline-direction, a
  lost fact — mirroring the observer channel's own enumeration, the
  stated mirror invariant).
- NIT 5: qualifiedAnnotationNameEnd's whitespace-consumption
  javadoc corrected (trailing whitespace IS consumed on the no-dot
  exit; caller re-skip idempotent).
- #246 listings (issue-link only, per the boundary rule): the
  constructor-kind bypass for eligible bases (ArC never treats
  INHERITED constructors as injection points — a PRE-EXISTING
  seed-arm question); the item-4 sibling scanners with the same
  JLS 3.5 whitespace class (TextLayer06.typeParameterAnnotationEnd,
  JavacAnnotationAccess.maximalAsciiNameEnd/repairTriggered — both
  decline-direction); k146/item-C seam, sentinel siblings, mask
  residue, member-shadows-import, multi-level inheritance.
- Verified-sound sections (items 2, 3, 4 and the witness plumbing,
  the mask-discipline audit, the TDD receipt honesty audit, the
  fixture pins-nothing audit) — carried into RESOLUTION-243 as the
  round-1 record; standing-pin sweep corroborated (the only
  multi-type-file @Observes fixtures are the new K153 family).

Receipts for round 1's fix: see the commit pair 68346b2e (RED) +
the GREEN fix commit; gates re-run below.

## Coverage lane note

`make adapter-coverage` runs once after all four items close (the
floor is a merge-blocking CI regression gate; each item's mandatory
per-item gates are adapter-test + java-lint, both run above).

ROUND 5 (verdict: ROUND-5-CLEAN — the loop closes):
- All four R4 fix traces verified (the K154 repro declines at the
  null-owner guard; first-in-body methods pass by the identical
  depth expressions; fields never hit the skip; '\n'-anchored
  methods pass at member depth); fresh-eyes sweep clean — no fifth
  fabrication vector; the three defenses compose
  conjunctively-independently (K154's both-halves pin + K149's
  fake-shape pin prove the coverage split).
- MINOR (finding 1, folded pre-push): the gate's RAW-source pass
  could wipe a whole type's inherited facts when a header comment
  contains a '{' (the raw typeBodyOpening walk stops at the
  commented brace; uniformly decline-direction, never fabricated,
  flips no pin) — the gate now passes `literalMaskedSource()`
  exactly as the precedent callers do (comment-stripped structural
  base + literal-blanked), and the under-claiming prose clause is
  corrected.
- NIT (finding 2, deferred): memberStaticOrFinal's per-point full
  file masking is O(points × filesize) — a memo would follow the
  FileExtracts precedent on the next touch; lanes green in budget.
- #246 restated: the sentinel half stays correctly routed (a
  named-inside-anon member legitimately passes the scope gate and
  keys 'unknown'; the full fabrication needs the #246 sentinel
  class).
- Cost-effectiveness judgment honored: only MINOR/NIT remained;
  no behavioral finding. THE ADVERSARIAL LOOP IS CLOSED after five
  rounds: R1 JLS-8.3 modifiers, R2 string-literal phantom,
  R3 local-variable phantom, R4 unclosed-sibling method phantom —
  four fabricators caught, red-verified, fixed, mutation-proven.

## CodeRabbit review round 1 (the external review on PR #253)

Verdict: 7 actionable comments (1 Major + 6 Minor). ALL SEVEN
dispositioned in-PR under the five-round NEC rule — every one is a
new-surface manifestation (the producer channel, the witness key
domain, the strict retry), none a pre-existing seam outside the
four items.

| # | Finding | Disposition (RED cell → fix) |
|---|---|---|
| CR-7 Major | The strict retry's bijection owner-blindness — a REGRESSION: a one-file base+child with a child overload abstains, keeps the text key, RETAINS the extra inherited observer | K155 (red by run) → the strict path's textual declarations owner-filtered (`ownerScopedMethods`); the standard path untouched |
| CR-1 | Generic-qualified anonymous allocation producers (`new G<String>.I<Integer>() …`) miss the anon range and record `Factory` as evidence owner | K156 (red by run — the reviewer's literal spelling is NOT legal Java; probed under the K154 malformed-input doctrine, both receipts in the javadoc; the LEGAL `expr.new` spelling tests green) → the producer walk's type-member position gate |
| CR-2 | `@Wrap(@Produces.class)` — a nested annotation VALUE counts as producer evidence | K157 (red by run) → the evidence check runs on the F1-masked annotation block (the candidate-walk overmatch half is the #246 seam — issue link) |
| CR-3 | The producer branch admits `@Inject static` members (the branch bypassed the defenses) | K158 (red by run) → the branch carries `witnessPointDefensesDecline` (the other arms' pre-existing behavior untouched; the bean-owner static fabrication stays #246) |
| CR-4 | Private base initializers wrongly suppressed by private child namesakes (ArC's MethodOverrideKey: private never overridden) | K160 (red by run) → the VISIBILITY token in the initializer key domain |
| CR-5 | Initializer keys compare SOURCE SPELLINGS, not identities — respellings fail to suppress AND same-simple-name different-package overloads wrongly suppress | K161 (red by run, both directions) → the canonical-correlated parameter domain (the K125 `\u0001` tag: suppression requires BOTH sides correlated; text fallback = the documented narrowed POSSIBLE residual) |
| CR-6 | A literal-twin sharing the real member's NAME mints through the witness LOOKUP | K159 (red by run) → the defenses re-run at `witnessed()` (single-sourced `witnessPointDefensesDecline` across the builder, the producer branch, and the lookup) |

Mutations (CR batches): mv-CR1 (5): each fix's hard-off reddens
exactly its cell (M1–M5 all red). mv-CR2(2): the canonical-domain
hard-off reddens K161 (load-bearing); the REMOVED private
short-circuit's hard-off did NOT redden K160 — the receipt HONESTY:
the token system itself defends private (no claim rule matches the
"private" token; the short-circuit was defense-in-depth), recorded
in the REFACTOR commit and the claimedByChild javadoc.

Gates after the CR round: java-lint clean (after the PMD-forced
`claimedByChild` extraction), adapter-test zero failures across all executions clean, all 21
item cells green by individual runs.

PMD/CPD saga (the round's final gates): the identity-domain rework
twice tripped the lint. (1) GodClass on InheritedInjectionScanning
→ the machinery extracted into InheritedInjectionKeys; the SECOND
GodClass fired on the Utility itself (WMC=78/TCC=0% — the
stateless-utility artifact) → class-level
`@SuppressWarnings("PMD.GodClass")` with the full receipt in the
javadoc (the JavacSourceSymbolIndex suppression precedent;
splitting would fragment one cohesive key-domain contract shared
by three consumers). (2) a 102-token CPD match between
`declaredInitializerKeys` and the observer channel's
`declaredSignatureKeys` walk → dissolved by re-streaming the walk
into the pipeline form (semantics identical; fail-open null
prefilter; the observer channel untouched — boundary rule).
Final: java-lint 0 new findings (and 2 baselined findings
RESOLVED by the rework); adapter-test zero failures across all executions; the CI lane's
`adapter-coverage` re-verifies on the push.

### The adversarial CR-delta review (the process-debt round)

The independent review of `c1a92ace..bef095e0` (the CodeRabbit-
driven delta the internal R1–R5 loop never swept) returned two
blockers, both accepted:

**F1 (BLOCKER — evidence chain, receipts corrected):** the "CI red
= the checkout-wipe artifact, NOT a flake" diagnosis was wrong.
Forensics (the reviewer's, verified against the push reflog): CI
checks out CLEAN trees, so no checkout-wipe state ever reached it;
the K163 CI red at head `509510aa` was DETERMINISTIC — that head
carried the canonical-only Keys code but still the OLD K163
fixture (the fixture change was committed one push later, in
`e9995900`), and the old fixture's child (`demo/Child163 extends
Base163`, bare, base in `other2`, no import) never resolved through
the single-level extends machinery → the witness never engaged →
assertion deterministically red at every pushed head
`fc394e94`..`509510aa`. The earlier receipts claiming "8 cells
green by run" (4113108f) and "gates green" (652fb89c) were measured
on the WORKING TREE (with the redesigned fixture present but
uncommitted), not on the committed tree — annotated here as
historical-and-misdescribed. Two process rules adopted: (1) every
GREEN commits all pieces BEFORE verification claims (rule adopted
in CR_R4, held through this round: the fix commit landed before
its mutation); (2) receipts describe the COMMITTED tree. The
extends-RESOLUTION gap observed in the old fixture (the
BARE-NO-IMPORT and PACKAGE-QUALIFIED shapes) is real and pre-existing — routed to **#246**
(issue link, reply-with-link only; never fixed in-PR). RESIDUAL
OWNERSHIP: the fc394e94 RED receipt's mechanism clause ("wrongly
suppresses") described the fixture of its era imprecisely; the
final K163 mutation receipt (both-proofs-off ⇒ red on the FINAL
fixture) is the load-bearing RED for the canonical-only rules.

**F2 (MAJOR — code, fixed as K164):** deleting `samePackagePrefix`
from the PACKAGE-PRIVATE claim branch contradicted the ArC
MethodOverrideKey receipt ("package-private package-scoped",
PLAN-243 §1 item 1): a cross-package PUBLIC override with a
canonical-identical signature suppressed a package-private base
initializer — a real lost fact. The faithful rule restored:
identity-proved both ∧ (baseToken ≠ package ∨ same-package). Cell
K164 (the reviewer's shadow: base packa/Base164 package-private,
child packb/Child164 public, cross-package import; single-type
files so both correlate canonically). Receipts: 14 cells green by
run; the package-scoping mutation (conjunct removed ⇒ the pre-fix
behavior) reddens exactly K164 — the honest RED receipt.

**F3 (MINOR — code, fixed):** `identityProved` was a containment
check (`indexOf('\u0001') >= 0`); Java comments can legally carry
`\u0001` and the text domain stores raw parameter text (the K153c
corruption channel), so two identically-corrupted text identities
would pass as proved. Now POSITIONAL: the tag must be the char
immediately after the first NUL (the canonical form
`name\u0000\u0001domain`).

**F4 (MINOR — prose, fixed):** the stale javadocs (the class-level
"same-package-claimable" wording that the rework had falsified —
now true again WITH the F2 restore and restated with the proof
requirement; `ownerMethodOrNull`'s "cannot be distinguished"
contradiction — now the offset-disambiguation claim); the K163
cell renamed to `k163EqualSpellingDifferentImportTextAbstentionKeeps`.

**F5 (MINOR — notation):** "adapter-test zero failures across all executions" was the sootup
execution's count, read as the suite by the tails of the gate
logs; the accurate statement is "zero failures across all
executions (default-lane FactsTest 384 tests; @Test inventory
1784)" — the zero-failure claim itself verified by the reviewer.

**F6 (NIT):** "nondeterminism" for the extends gap corrected to
DETERMINISTIC non-resolution.

The reviewer verified clean: canonical-only rule structure, K162
offset containment (disjoint METHOD-regex windows), the K150/K160/
K161 blast radius, the opt-out residual documentation, the K163
final fixture's JLS 6.4.1 binding story, and the caller-string
overload filters.

Gates after this round: 14 cells green by run, MPS mutation
exact-red, java-lint 0 new, adapter-test zero failures across all
executions.

### Internal review round 2 (verdict: ROUND-2-CLEAN at 88)

All round-1 fixes verified against the committed tree. Remaining
evidence debts, all non-blocking by the reviewer's own reading:

1. The EMPTY-TOKEN (public/protected) CROSS-PACKAGE claim branch
   stands on JLS 8.4.6.1 general override semantics — no recorded
   ArC receipt (the receipts cover private-never and
   package-scoped only) and no pinning cell: a cross-package
   public-suppression cell is owed at the next cell-add window.
2. Matrix gaps: the same-package PUBLIC → package-private claim
   (the childToken-isEmpty disjunct) unpinned; the proof ×
   package-branch composition unpinned — a K163-shaped cell with
   package-private initializers closes the second.
3. The F5/F6 corrections did not sweep their own class: three
   "320/320" instances and one present-tense "nondeterminism"
   remain in THIS document (annotated in the CR round-2 record).
4. The #246 gap-name corrected: the unresolvable shapes are the
   BARE-NO-IMPORT extends and the PACKAGE-QUALIFIED extends;
   single-type-import extends RESOLVES (K164 depends on it).
5. Commit attribution: the K163 fixture change is `08d7f99b`
   (`e9995900` was an empty placeholder heading that push).

### CodeRabbit re-review round 2 (on 114e6af9; CI 6/6 green)

Seven new findings (1 Major + 6 Minor) — the fourth adversarial
round on these surfaces (the internal loop's NEC rule extends):
the Major (certainty ladder / witness-retained points and
exactCandidateSelection) is under investigation with partially
refutable premises (the ArC OverrideKey receipts: an unclaimed
override = not overridden = the injection happens; the corpus
observes every injection fact at POSSIBLE — the DEFINITE
promotion path must be located empirically first). The six
Minors triage as: two fixture-quality quick-wins (K157's
`@Produces.class` spelling; K159's unterminated `String doc` +
an evidence-line assertion to distinguish the surviving real
fact); three production fixes in the defense/channel family
(the `@Wrap(@Inject)` nested-value admission — the direct
injection token must survive the args-mask; the `$static`
initializer-identifier false decline — the field window must
cap at the initializer `=`; the member-scope `@interface
Produces` shadow on the producer-walk — the memberTypeShadows
Import discipline, the K133/K90 class); one decline-direction
consistency gap (producer-backed children as WITNESS evidence).
All disposition records and receipts continue below.

### CodeRabbit's K161 follow-up round (the re-review)

The bot's re-review of the identity domain found_TWO remaining
cases (it explicitly declined to mark K161 addressed):

- **K162 — same-name same-arity overload miscorrelation**
  (RED-verified on the pre-fix tree after two fixture iterations:
  the first attempt used DISTINCT method names, which missed the
  name+arity ambiguity entirely — honest receipt): the point-locator
  ({@code ownerMethodOrNull}) matched first-on-name+arity, so BOTH
  work(Alpha) and work(Beta) points canonicalized against the FIRST
  overload's identity — the overridden overload's point borrowed
  the surviving key and fabricated a suppressed fact. FIX:
  {@code initializerMemberKey} carries the point's
  {@code sourceOffset} and the locator requires
  {@code candidate.start() <= sourceOffset < candidate.end()} —
  the point's own extraction anchor — so identities are built
  per-point. Mutation M1 (containment removed) reddens exactly
  K162.
- **K163 — the equal-spelling text fallback** (through the
  SECOND follow-up round): both claim branches now demand a PROVEN
  identity — TEXT NEVER PROVES IDENTITY. The first fix kept a
  shared-owner-package allowance in the empty-token rule; the bot's
  re-review correctly noted that two files in ONE package can
  import different types under one simple spelling (JLS 6.4.1 lets
  a single-type import obscure the same-package name), so
  `samePackagePrefix` proves nothing — the allowance is REMOVED
  (both the empty-token and the package-private branches), and
  `samePackagePrefix`/`packagePrefixOf` are deleted outright. The
  fixture is the same-package different-import shape (the base's
  bare `Helper163` binds `demo.Helper163`; the child's
  single-type import `other2.Helper163` obscures the name), both
  files multi_type so both correlations abstain: the un-proved
  claim declines and the base stays witnessed at POSSIBLE. The
  mutation (BOTH proof requirements removed) reddens exactly K163
  — the RED receipt for the final shape.
- **The checkout-wipe receipt** (process lesson, honestly
  recorded): the mutation scripts restore mutated files with
  `git checkout --`, which wiped the then-uncommitted canonical-
  only rewrite and sent the diagnostic detour chasing a "flake"
  that was really the OLD claim rule (its samePackage allowance
  deterministically suppressed the same-package fixture) running
  from stale classes — the debug-harness run (20/20 red in one
  JVM) measured the stale state. Fix rule going forward: every
  GREEN is committed BEFORE any mutation dance (509510aa..).

Gates after the follow-up rounds: all 11 identity-domain cells
green by run, both mutations exact-red, java-lint 0 new findings,
adapter-test zero failures across all executions. The retired cross-package single-type-import
extends resolution lability remains the observed #246-adjacent gap — the DETERMINISTIC non-resolution of the bare-no-import and package-qualified extends shapes (reply-with-link).

## Post-loop receipts (updated)

- `make adapter-coverage` (the mixed-JVM 17+25 bundle, the 85% line
  floor): PASSED — jacoco `check@coverage-floor`: "All coverage
  checks have been met" (run on the closed-loop tree with the R5
  fold, 2026-12-12, parallelism 4).
- Final gate pass on the closed tree: java-lint zero findings;
  adapter-test zero failures across all executions zero failures (all executions); all 13 item
  cells green by individual runs.
