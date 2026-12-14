# PLAN-243-CR3 — Round-6 production queue

STATUS: REV 4 — round 3's folds (the K191 top-level pin, the M8-M14 seven-cell mutation accounting, the typos); verdict pending round 4. Prior — REV 3: closure round 2's findings folded (5: the §1.5(e) same-CU top-level conjunct regained, the §1.4(b)/§1.5 shadow predicates shared across BOTH import arms, the stale §4 bullets struck, the K188 illustrative token corrected, the control sentences added); verdict pending the third closure pass. Prior folds — REV 2: the adversarial plan-review loop's findings folded (8 findings: the §1.2 and §1.5 BLOCKERS redesigned, §1.4's class sweep closed with three manifestations, §1.3's receipts + K189 constraints named, §1.5's cast form, the §1.2 sibling sweep's observer manifestation receipted, §1.7's pin scope settled, the finding->item map enumerated); verdict pending the closure pass.

Head at triage: 1db84eba (merge of main #260). The eleven round-6
findings triaged against the CLOSED PLAN-243-CR2 contract (six-round
review + §6 amendments A-H + the R5 follow-ups) and the AGENTS
boundary rule. Scope decision rule (round-2 precedent): a finding
manifested ON the NEW admission paths (witness arm, producer-evidence
arm, the canonical gate, the twin guard — #243's four items) is
IN-PR; a pre-existing seam's interaction UNREACHABLE without the new
arms routes to #246 with the issue link.

## 1. IN-PR fixes (RED first, mutation, gates)

### 1.1 Producer-backed witness children must pass the BEAN-SHAPE
CHECK (4906532053, MAJOR — CONFIRMED REAL by inspection):
`unclaimedMethodKeys`' third evidence kind (fix 4) tests
`producerEvidenceOwners.contains(typeName)` with NO shape gate —
ArC-vetoed classes never register producers (a vetoed class's
members are not beans), yet the evidence set contains any instance
@Produces declarer (the walk filters anonymous/static/position only,
FrameworkBeanScanning:250-284), so a VETOED producer-declaring child
WITNESSES its base's @Inject members → a FALSE inherited injection
fact. The member gate's producer arm never had this hole (its
conjunct is `isArcBeanClassShape && (...contains(owner))` — the
consumers enforce shape, the set stays unfiltered by design).
FIX: the witness-evidence conjunct gains the same shape gate:
`|| (survey.producerEvidenceOwners().contains(typeName) &&
    FrameworkEntrypointScanning.isArcBeanClassShape(scanner,
        file, typeName))`
RED cell K187: abstract bean base + @Inject field; a NESTED
@Vetoed child with an instance @Produces method witnesses NOTHING
(0 base facts pre-fix emit 1 — the false fact); the un-vetoed
producer child control still witnesses (K168's pin).

### 1.2 Receiver parameters excluded from the textual initializer
key (4906532061, MAJOR — REV 2, the plan-review blocker folds):
the §2 metadata-arity and the identity-domain KEY read the textual
parameter list, which COUNTS a receiver parameter (`init(Child
this, Helper h)`) that javac/jandex exclude — the child's true
override key equals the base's (receiver-free descriptor) and ArC
SUPPRESSES the base initializer, while our textual key renders
(Child,Helper) → claim declines → retention CERTAIN → the
FALSE-DEFINITE the finding names. Only the TEXT-fallback path is
affected (the correlated domain is javac's receiver-free list —
correct by construction — which ALSO means the plan-review's
correction is binding: a SINGLE-TYPE correlating child already
suppresses pre-fix, so K188's old shape was born-green; the false
DEFINITE manifests ONLY when the child's correlation abstains).
FIX — FOUR drop sites, all at the KEY-MACHINERY layer (never the
shared SourceMetadataScanner.parameters seam), one shared helper
`receiverDropped(parameters, declaringTypeSimpleName)` in
InheritedInjectionKeys: drop a LEADING text parameter NAMED `this`
whose type matches the declaring type's simple name (JLS 8.4.1,
and 8.8.1 for constructors: the receiver parameter's name IS `this`
— a formal parameter can never be named `this`, a reserved
literal; the §5.9 round-7 fold corrects this section's former
JLS 8.10 citation — 8.10 is Record Classes):
(i) initializerMemberKey's TEXT arm (the point-side key render),
(ii) declaredInitializerKeys (the child-side key +arity),
(iii) ownerMethodOrNull's candidate-arity comparison (:363 — the
pre-fix RAW-arity compare must use the dropped list or the
single-type correlating receiver child REGRESSES from suppression
to a text sibling — the plan-review's missing site), and
(iv) memberKeysByOwner's point-side `parameters().size()` arity
(:506 — the MIRROR side: a receiver on the BASE's own initializer
inflates the base arity and skips the sibling cap).
Arity is the post-drop size, every side — the METADATA-ONLY
pre-commit (the drop is part of the textual extraction, never
comma counting).
RED cell K188 (REV 2, the binding-row analyzeVerified harness —
the plan-review's harness requirement): a canonical single-type
bean base `init(Helper188 h)`; the child file is MULTI-TYPE
(`class Side188 {}`) declaring `public void init(Child188 this,
Helper188 h)` — javac sees the receiver-free descriptor, ArC
suppresses the base initializer, but the child's correlation
abstains (multi-type) → pre-fix: base canonical identity proved +
unequal text child + arity 2≠1 skips the cap → retention CERTAIN →
DEFINITE on the binding-row harness (the FALSE DEFINITE); post-fix:
the child-side drop renders the child TEXT key receiver-free —
WAIT: post-fix the child key DROPS the receiver → the text key
`init\u0000Helper188,\u0000` (the child method is public — the
EMPTY visibility token, InheritedInjectionKeys:398-402) vs the
base CANONICAL key —
still cross-domain (text ≠ canonical) → claim declines → the
SIBLING-AGGREGATION cap must catch it: same name, post-drop arity
1==1 → ABSTENTION → the retention caps at POSSIBLE (the expected
GREEN: an extra fact at POSSIBLE, never a DEFINITE).
CONTROL cell (the regression pin; the base is NON-PRIVATE so the control's suppression genuinely rides the claim path — a private base never claims, InheritedInjectionKeys:656-658): the single-type correlating
receiver child (`init(Child188 this, Helper188 h)` in a single-type
file) suppresses the base PRE-fix AND POST-fix (the correlated
domain was already receiver-free; site (iii) keeps the locator
aligned) — 0 base facts both sides.
RESIDUALS (receipted, REV 2 wording): (a) the inner-class
`ClassName`-spelling receiver (`init(Inner Inner, Helper h)`) is
NOT dropped (a formal parameter may legally carry that name) — the
KEY-identity half is decline-safe (leg-2 abstention caps the
retention) but the ARITY half is NOT: a canonical base + an
uncorrelated `ClassName`-receiver child SKIPS the cap → a CONTRIVED
FALSE-DEFINITE residual (the plan-review's finding: never call it
decline-safe) — the residual also covers a receiver whose TYPE spelling is not the bare simple name (`com.demo.Child188 this` legally denotes the declaring class, fails the simple-name conjunct, is not dropped, and opens the same contrived arity channel) — javadoc'd at the helper, follow-up scope; (b) a
point-side BASE receiver with the inner-class spelling mirrors (a);
(c) the OBSERVER channel's textSignatureKey reads the same textual
list — the receiver-bearing observer's TEXT key carries it —
decline-direction ONLY there (a lost suppression = an extra
observer fact, the channel's documented one-side
over-approximation; no ladder interaction exists on the observer
side): a WRITTEN residual, not an in-PR fix (the class sweep's
manifestation #2); (d) CLASS PRECEDENT named per AGENTS:
`receiverParameterAbstains`
(JavacInjectionContractMigrationTest:1510-1537, CodeRabbit
4724039702) is the prior fixed INSTANCE of the receiver-arity
inflation class — the SHAPES seam abstains (its own contract
cells), and this fix does not touch it; the cells stay green.

### 1.3 The #211 UNRESOLVED cap above the #200 POSSIBLE cap
(4906532040, Minor — the K186-family sibling, now flagged on THIS
PR as "witnessed producer rows"): activeTypeMatchDeclined (the
PR-#200 POSSIBLE cap) still sits BEFORE producerSignatureMatchUnproven
(the #211 UNRESOLVED cap); a point where BOTH apply (the finding's
shape: the qualifier filter dropped a declined competitor →
activeTypeMatchDeclined=true — AND the producer-signature row rests
on a declined correlation) grades POSSIBLE, skipping UNRESOLVED.
The bot's own wording is over the WITNESSED producer rows — this
PR's arms — making it in-PR under the round-2 precedent; the
R5-disposition's #246 note (a55e9793's javadoc paragraph) is
SUPERSEDED by this explicit finding.
FIX: move producerSignatureMatchUnproven above activeTypeMatchDeclined
(the K186 dominance principle: UNRESOLVED-grade caps precede
POSSIBLE-grade caps, wholesale). Decline-safe by construction
(a POSSIBLE result becomes UNRESOLVED — the stronger abstention).
RED cell K189: the K186 fixture + a same-type competitor candidate
whose qualifiers declined (filtered by the qualifier request →
activeTypeMatchDeclined) + the producer-signature row on the
declined correlation → expected UNRESOLVED, pre-fix POSSIBLE.
Mutation: K186 and K189 both red on the reorder removal (the M7
family's mirror).


REV 2 folds (the plan-review's finding 4): the reorder is GLOBAL in certainty() — it also covers the PURE PR-#200×#211 interaction on NON-witnessed points (the exact shape routed to #246 in R5) — the commit message OWNS this blast-radius shift (the R5 #246-note paragraph is updated, not deleted: the routing is superseded by this round's explicit finding, the pure non-witnessed shape rides the same fixed ordering). Blast-radius verified CLEAN by the reviewer: no existing green pairs both caps (the qualifier-decline cells carry no D14-2 trigger; the D14-2 cells carry no qualifier decline; the goldens run flag-off with both caps inert). K189's fixture must thread TWO constraints the one-line spec hid: (i) the declined-qualifier competitor must be FILTERED OUT by the qualifier request — if it survived, the round-2 surviving-candidate cap (:540) would return UNRESOLVED and the cell would be born-green — the exact CR-1 PR-#200 shape (matches empty of the declined candidates, activeTypeMatchDeclined=true); (ii) the SURVIVING producer row must satisfy the requested qualifier while resting its signature match on the javac-disprovable textual descriptor.

### 1.4 The inherited-member shadow class — ALL THREE in-PR
manifestations (4906532044, Minor — REV 2, the plan-review
weakness-disposition fold: the class is `memberTypeShadowsImportFor`
is SAME-FILE-only, so an INHERITED member type namesake shadows the
canonical import at body-scoped sites; the AGENTS rule demands the
FULL sweep, never the one flagged site):
(a) the producer-EVIDENCE walk — FIX in
`isProducerOnMaskedAnnotationBlock` (NEVER inside the shared
`scanner.cdiProducerAnnotation` — the shared overload also serves
the candidate walk's `isProducer`, whose pre-existing overmatch is
explicitly #246 scope; widening the shared helper silently
re-scopes the pre-existing seam): when the SIMPLE spelling is the
admitting occurrence, additionally require
`!InheritedSuperclassResolution.inheritedMemberTypeShadowsImportIncludingSelf(scanner, file, "Produces", owner)` (the QuartzJobRegistration precedent's receiver-arm variant — verified at InheritedSuperclassResolution:196-203). RED cell K190: cross-file Base declaring `public @interface Produces {}` as a member + unscoped nested Factory (extends Base) with simple @Produces + the canonical import — never enters the evidence set (0 facts); the fully-qualified producer control admits.
(b) the @Inject canonical gate (REV 3, the closure review's finding 2 — the REV-2 fold NARROWED this to the wildcard leg; the fix is the SHARED form): the shadow predicates — the inherited-member guard (inheritedMemberTypeShadowsImportIncludingSelf) and the same-CU member/top-level guards — are evaluated in the gate's SHARED simple-spelling admit decision on BOTH import arms (the pre-existing SINGLE-TYPE arm AND the new wildcard leg). Rationale: an inherited member type shadows BOTH the single-type import and the on-demand import (JLS 6.4.1 — the helper's own javadoc receipts it, InheritedSuperclassResolution:128-134, the K36 receipt), so the single-type-import shape (import jakarta.inject.Inject; + a cross-file superclass member @interface Inject + plain @Inject) is the MORE COMMON false-DEFINITE vector and routes through the gate's DEFAULT arm today. K191's controls gain the single-type-import + inherited-namesake arm (0 base facts).
(c) the inherited-observer gates — observesMethodSignatureKeys AND observesMethodTextTwinKey call the same owner-scoped canonicalAnnotationOccurrences whose shadow guard is same-file only; FIX both call sites (InheritedObserverScanning, this PR's surface) with the same inheritedMemberTypeShadowsImportIncludingSelf conjunct over "Observes". RED cell K190b: an inherited member `@interface Observes {}` from a cross-file superclass + the base's simple-spelling observe — never enters the base-key/twin sets; the qualified jakarta control admits.

### 1.5 The canonical direct-@Inject gate's WILDCARD leg (4906532047, Minor Heavy — REV 2, the plan-review blocker folds: resolving the R5-routed residual with the FULL arbitration, per the bot's explicit decide request): a plain @Inject under `import jakarta.inject.*;` declines at the new arms today.
FIX — gate-LOCAL, in `directCanonicalInjectAbsent` (InheritedInjectionKeys:129-142), against CANONICAL_INJECT_ANNOTATIONS — NEVER inside the shared TextLayer12.canonicalAnnotationOccurrences (the R5 receipt: widening the shared helper is #246 scope and would shift the @Observes gates, the promotions, and the merged-#260 @Path arm — out-of-PR blast). Admit the simple `@Inject` spelling when ALL of (the clauses (b)/(e) apply to the simple-spelling admit on BOTH import arms — the shared gate decision, §1.4(b)'s REV-3 form):
(a) an on-demand import of the CANONICAL package exists — a literal-masked-source parse for `import jakarta.inject.*;` (the k143b discipline, the wildcardCdiImporter precedent TextLayer12:291-294 — a NEW jakarta.inject-specific matcher; verified: the only `jakarta.inject.*` wildcard fixture in the tree is a top-level constructor cell the gate never touches — no green relies on the wildcard decline);
(b) NO INHERITED member type named Inject from the superclass chain (JLS 6.4.1: an inherited member type SHADOWS both the single-type import and the on-demand import at body-scoped sites) — `!InheritedSuperclassResolution.inheritedMemberTypeShadowsImportIncludingSelf(...)` — this ALSO closes §1.4(b)'s manifestation;
(c) NO single-type Inject import (a single-type import BEATS the wildcard — if present, the simple spelling binds to IT);
(d) NO same-package top-level type named Inject in ANOTHER compilation unit (JLS 6.5.5: same-package beats on-demand — the `samePackageTypeName` helper, InheritedSuperclassResolution:103-125, the K38 walk), and
(e) NO in-file member type named Inject in the owner's proper-ancestor chain (the existing memberTypeShadowsImportFor guard — kept from the R5 design), AND NO same-CU TOP-LEVEL type named Inject (REV 3, the closure review's finding 1: JLS 6.4.1 — a same-CU top-level namesake beats the on-demand import CU-WIDE, and memberTypeShadowsImportFor deliberately SKIPS top-level namesakes [namesakeEnclosingOwner returns null -> continue, TextLayer12:102-143], so neither (d) nor the old (e) covered it — the repo's precedent is cdiProducerAnnotation's dedicated topLevelProduces arm [the CU-wide wildcard shadow, TextLayer12:295-309]; clause (e) regains the TOP-LEVEL conjunct, the REV-1 clause-(c) arm the REV-2 fold silently dropped).
SCANNER THREADING BUDGET (the plan-review's finding): clauses (b) and (d) need a SourceMetadataScanner; witnessPointDefensesDecline is deliberately scanner-less (the CR2-superseded note) — the fix THREADS the scanner: the witness map builder and the witnessedAdmission lookup pass the scanner they already hold; BoundedFrameworkModel's filter lambda constructs the supplier with the scanner in scope; memberGatewayAllows' supplier parameter carries it in the closure. The signature work is real and named here.
RED cell K191: a scoped abstract bean base importing `jakarta.inject.*` with plain @Inject fields, witnessed through a bean child — pre-fix the facts are LOST (empty), post-fix they admit. CONTROLS: the member-@interface-Inject shadow still declines ((e)'s pin); an inherited member Inject declines ((b)'s pin, the K190-class arm); a same-package foreign Inject declines ((d)); a same-CU TOP-LEVEL type named Inject in the multi-type base file declines ((e)'s TOP-LEVEL conjunct's pin — the round-3 review's finding: the conjunct was unpinned, a kill mutation reds nothing); the @other.Inject K179 pins stay.
RECEIPT SCOPE (the plan-review's finding): the R5 residual paragraph is REPLACED, but its @Observes HALF REMAINS (the same seam family the @Observes base-eligibility gate manifests — THAT half's resolution is #246/follow-up scope, retained verbatim in the replacement paragraph).

### 1.6 The twin guard's CHILD-side mirror (4906532066, Minor
Heavy — the bot's mirror of the accepted 4905615063 base-side
residual): when ONLY THE CHILD canonicalizes (base text — e.g. the
base's own correlation abstains in the same multi-type file while
the child correlates), the claim still cannot fire (both-sides-
canonical requirement) and the same-file text-twin guard does not
map the CHILD's canonical key back — so the base's observer emits
as an EXTRA fact where the pre-retry text-text comparison
suppressed. The base-side case remains the accepted residual;
the CHILD-side case is fixable symmetrically INSIDE the same-CU
guard (the same file/threading infrastructure — the
textSignatureKey helper serves both directions): the suppression
test additionally checks whether ANY declared canonical key's TEXT
twin equals the base's key (same file only).
RED cell K192: same-file scoped base + child where the BASE method
carries the comment-corrupted parameters (text) and the CHILD
correlates — the base observer stays suppressed. Modification: the
'absence-key-symmetry' cell — cross-file K153c stays green (the
guard's boundary pin).

### 1.7 The K155-owner-filter regression guard for the twin map
(4906532069, Minor — verification pin): the twin-map builder's
observerSignatureKey re-runs the strict retry for the base method
in a file with extra same-name overloads (the K155 shape) — if the
retry's declaration-set filter ever regressed from the owner-scoped
form, the base key would fall back to text INCONSISTENTLY... it
cannot (both the base-key pass and the twin-map pass call the SAME
deterministic observerSignatureKey on the SAME inputs — consistency
by construction). The finding's real ask is the PIN: a cell on the
K155 owner-filter shape + the twin machinery — a same-file base
with an extra same-name overload in a sibling nested type +
comment-corrupted child — asserting the suppression still holds
(the strict retry stays owner-filtered for both passes). A PIN
cell, no production change (verify in the plan review that the
determinism argument holds — if not, escalate to a fix).

### 1.8 The lambda-initializer fixtures must be legal Java
(4906532071, Minor — fixture hygiene, the K155/K186 lane class):
K180/K181's `@Inject Helper180 lambda = build((final String value)
-> value);` does not compile (build returns Object — not assignable
to the Helper field). The scanner tolerates it but the javac index
records the file error-typed — polluting the cells' abstentions.
FIXTURE FIX: keep `build` returning Object and CAST — 
`@Inject Helper180 lambda = (Helper180) build((final String value) -> value);` —
the cast sits in the initializer tail AFTER the '=', so the
'='-cap's RED arms are unchanged (the `dollar` field already uses
the cast form; the plan-review's finding: the generic-`build`
recipe does not compile — the lambda body returns String, and
`T = Helper180` rejects it). Verify K180/K181 stay green.
Apply the same cast form to K181's composed cell.

### 1.9 K168's control child gets a SEPARATE base (4906532079,
Minor — fixture tightening): Kid and Control extend the same
Base168#helper — the witness contributions merge; the control
asserts nothing a shared-base leak couldn't pass. FIXTURE FIX:
Control extends its OWN Base168b (abstract beaned, own @Inject
field) with no producer child — assert 0 facts on Base168b. The
witness arm's per-base independence is now pinned per-base.

### 1.10 K174's comma probe made real (4906532085, Minor — the
plan's arity pre-commit honored): Box174<String> carries NO
internal comma, so the cell's "one parameter, two commas" hazard
claim is vacuous. FIXTURE FIX (metadata-arity discipline — NEVER
comma counting in code): Box174 becomes <T, U>; the child's textual
override becomes `init(Box174<String, String> box)` — the text
renders "Box174<String,String>," = ONE parameter, TWO commas —
ArC sees the erasure (LBox174;)V and SUPPRESSES the base; our
metadata arity reads 1==1 → the same-name text sibling caps the
retention at POSSIBLE; a comma-counting implementation reads the
child's two commas, skips the cap, and ships the DEFINITE ArC
suppresses (the exact hazard, now actually instantiated). Base
stays the raw canonical init(Box174) (the bean candidate contrast).
Verify the cell's certainty asserts still hold.

## 2. #246-boundary dispositions (issue-link replies, no in-PR fix)

NONE this round — every finding above manifests on the new arms
(§1.1/1.2/1.4/1.5/1.6 on the witness/producer-evidence/canonical
machinery; §1.3 on the witnessed producer rows; the rest are
fixture precision on this PR's cells). The R5-routed
activeTypeMatchDeclined×producerSignature ordering moves INTO
scope via this round's explicit finding (round-2 NEC precedent).

## 3. Sequence

1. RED batch: K187-K192 (§1.1-1.6) + the K155-shape pin (§1.7) —
   verify each red by run; fixture fixes (§1.8-1.10) ride the batch.
2. GREEN per fix with mutations M8-M14, the seven-cell accounting (the round-3 review's finding: six slots for seven cells was unfulfillable): M8 kill the producer-evidence shape gate -> K187 reds; M9 kill the receiver drop -> K188 reds (the RED cell's pre-fix state IS the mutation state + the control's regression pin: site (iii)'s kill reds the control); M10 kill the cap reorder -> K186 + K189 red; M11a kill the evidence-walk inherited-member conjunct -> K190 reds; M11b kill the observer inherited-member conjunct -> K190b reds; M12 kill the wildcard leg's clauses -> K191 reds; M13 kill the twin-guard mirror -> K192 reds; M14 the §1.7 pin's own consistent-regression probe (the owner-filter kill — the cell's defense direction). Each mutation reds exactly its named cell(s), each reverted.
3. Gates: adapter-test (zero failures, all executions) + java-lint
   (zero findings); the K186-lane lesson: run the full
   adapter-coverage lane too (the --release discipline).
4. EVIDENCE append + push.
5. Inline receipts on all round-6 threads + the @coderabbitai full
   review re-request + the PR watch. Loop until the bot resolves.

## 4. Threats / verification asks for the plan review

- §4 answered in REV 2 (the review loop): §1.2's JLS 8.10 claim CONFIRMED (a formal parameter cannot be named `this`; the four-site drop list added; the inner-class residual relabeled a contrived FALSE-DEFINITE residual; the observer-channel manifestation receipted; the receiverParameterAbstains class precedent named). §1.5's arbitration CLOSED with five clauses (the two missing JLS legs added; gate-local placement fixed; the scanner threading budgeted; the @Observes half retained; the suite check CLEAN — the only wildcard fixture is a cell the gate never touches). §1.3's blast radius verified CLEAN (no existing green pairs the caps). §1.6's K153c boundary re-verified (the same-CU path check structurally prevents cross-file firing; the twin builder must NOT prefilter on @Observes — one sentence carried into the cell). §1.7 stays a PIN (determinism confirmed: same pure function, same inputs across all three passes — the cell defends the CONSISTENT-REGRESSION direction, which is what the finding actually buys). §1.8 uses the cast form (the generic recipe does not compile).
- Finding-to-item map (the count note): the round-6 pass carried TEN distinct inline findings — 4906532053->§1.1, 4906532061->§1.2, 4906532040->§1.3, 4906532044->§1.4, 4906532047->§1.5, 4906532066->§1.6, 4906532069->§1.7, 4906532071->§1.8, 4906532079->§1.9, 4906532085->§1.10 — the "eleventh" count item was the round-2 leftover (thread 4904313862, K159) whose receipt is POSTED (not a round-6 finding).

## 5. Round-7 queue (REV 2 — the plan-review round-1 folds, verdict REVISE-FIRST@88; the four MAJORS: the qualified-admit hoist shape, the kill-proof K193 strengthening, the matcher under-sweep, the K189 escape-spelling compile defect)

Head at triage: 8bf3df7d (CI every-check-green). The round-7
pass returned TWELVE findings, all Minor Quick wins; the R6
implementation-review subagent (full adversarial sweep of
d7f23419^..HEAD, verdict 32/100 with 2 MAJOR + 9 smaller in-PR
items) independently confirmed two of them and added nine more.
Scope decision rule unchanged (round-2 precedent): a finding
manifesting on THIS PR's arms is IN-PR; a pre-existing seam
UNREACHABLE without them routes to #246 with the issue link.

### 5.1 The wildcard leg must verify a SIMPLE-spelling @Inject
occurrence IN THE WINDOW (4907176332 + implrev-1, MAJOR — the
false-DEFINITE class): the leg's five clauses are all FILE-level;
nothing inspects the window, so a FOREIGN-QUALIFIED `@other.Inject`
point in a file carrying `import jakarta.inject.*;` passes every
clause and ADMITS (the single-type arm declined it precisely
because the occurrence is foreign-qualified, not because no
occurrence exists — the leg's rationalizing comment is FALSE).
Reachable through all three new arms (witness map, member gate
producer conjunct, witness lookup — all single-sourced on
witnessPointDefensesDecline).
SECOND MANIFESTATION (the weakness-disposition enumeration, plan
review finding 10): a window whose only `@Inject` token sits
inside masked annotation ARGS (`@Wrap(@Inject)`) — the file-level
clauses admit it whenever the file carries the wildcard import;
the occurrence conjunct closes this arm too (args-masked windows
carry no direct token).
FIX: add the simple-spelling occurrence conjunct to the leg —
`SourceMetadataScanner.annotationOccurrences(window, "Inject")`
must contain an occurrence whose source() carries no `.` (the
isSimpleObserves mirror) — and REPLACE the false comment.
RED cell K194: the K179 shape transplanted to the wildcard
import (foreign top-level `@interface`-bearing other.Inject +
`import jakarta.inject.*;` + plain `@other.Inject` field on a
witnessed base) — pre-fix the false inherited fact emits,
post-fix 0. CONTROL: the plain jakarta `@Inject` under the same
wildcard import still admits (K191's admit arm, re-green).
Mutation M15: kill the occurrence conjunct → K194 reds.

### 5.2 The Inject namesake declines must be SPELLING-SCOPED
(4907176330; REV 2 — the plan review's finding 1 redesign): a
QUALIFIED CANONICAL `@jakarta.inject.Inject` occurrence is immune
to every simple-name shadow (JLS 6.4.1 binds SIMPLE names only),
yet `directCanonicalInjectAbsent` returns true on
`inheritedInjectNamesake` before the single-type arm — the
qualified canonical fact is lost.
FIX (REV 2's precise shape — the hoist reading is FORBIDDEN, it
re-opens §1.4(b)'s closed cell): a NEW pre-namesake test that
admits ONLY occurrences whose source contains `.` AND whose
`annotationType` is in `CANONICAL_INJECT_ANNOTATIONS`; the
existing single-type arm stays BELOW the inherited-namesake gate,
UNCHANGED (REV 3, the plan review's closure finding 3 — the
precise rationale: the arm's SIMPLE-spelling admit is same-file-
guarded only — invisible to a cross-file inherited namesake —
which is why the arm must stay below the gate; its QUALIFIED
admit carries no guard at all and needs none — JLS 6.4.1 binds
simple names only — and must never see a namesake-hoisted window,
or Base191i's cross-file member namesake would re-admit through
it and fabricate the inherited fact, the §1.4(b) RED arm).
RECEIPT (the equivalence-class closure, plan review finding 12):
qualified-canonical × {same-file member namesake, same-CU
top-level namesake, same-package namesake, foreign single-type
import} are ALL correct admits under the pre-gate — closed by
this receipt, not by new cells (JLS 6.4.1 constrains simple
spellings only; a qualified occurrence always names its type).
RED cell K195: cross-file base extending a member-`@interface
Inject` namesake owner + `@jakarta.inject.Inject` field + witnessed
child — the fact is LOST pre-fix, admitted post-fix. CONTROLS
(REV 2): the simple-spelling arm under the same namesake stays
declined (K191i re-green); a NEW combined arm pairs the namesake
with a FOREIGN-qualified `@other.Inject` occurrence — declined
both sides (K179 has NO namesake; the original "K179 re-green"
control pinned nothing).
Mutation M16: kill the pre-namesake qualified-canonical test →
K195 reds (and only K195).

### 5.3 The OBSERVES shadow gate must be per-OCCURRENCE
(4907176356): `observesNotShadowed` declines the whole METHOD when
an inherited namesake exists and ANY simple occurrence is present —
a method carrying BOTH `@jakarta.Observes` (qualified, canonical)
and a simple `@Observes` loses the qualified fact too.
FIX: spelling-scoped form in the shared walk
(unshadowedCanonicalObservesMethods): filter the OCCURRENCE set, not
the method — a simple occurrence under a namesake is dropped, a
qualified canonical occurrence admits. The observer twin already
has the spelling-scoped shape (`isSimpleObserves`) at the method
level; this item moves the discrimination to the occurrence level
where both spellings coexist.
RED cell K196: a base method carrying both spellings under an
inherited member `@interface Observes` — pre-fix the phantom/simple
arm pollutes and the qualified fact is lost; post-fix the qualified
fact emits, the simple arm stays out. Mutation M17: kill the
per-occurrence filter → K196 reds.

### 5.4 The producer-EVIDENCE walk's shadow conjunct must be
SPELLING-SCOPED + the K190 qualified control must SEE the shadow
(4907176327 + implrev-11): (a) `FrameworkBeanScanning`'s K190
conjunct applies `inheritedMemberTypeShadowsImportIncludingSelf`
BEFORE `cdiProducerAnnotation`, so a class extending a
Produces-namesake base loses its fully-qualified
`@jakarta.enterprise.inject.Produces` producer too — the plan scoped
the R6 fix to "when the SIMPLE spelling is the admitting
occurrence". (b) K190's `Qualified` control does not extend
`ShadowBase190`, so the qualified-spelling boundary is unpinned.
FIX (a): the conjunct fires only when the block's admitting
occurrence is simple (the isSimpleObserves mirror for "Produces");
FIX (b): `Host190.Qualified` extends `ShadowBase190`.
RED cell: the qualified producer under the shadow base — LOST
pre-fix (a), admitted post-fix; K190's simple arm re-greens as the
control. Mutation M18: kill the spelling scope → the new arm reds
(simple spelling re-admits the phantom).

### 5.5 Whitespace-tolerant import matching — the FULL class
sweep (4907176335; REV 2 — the plan review's finding 3 expands
the enumeration to ALL FIVE matcher sites, per the AGENTS
full-sweep rule): `sourceWideWildcardInjectImport`'s regex
requires the compact `jakarta.inject.*` — `import jakarta .
inject . *;` is equivalent Java (JLS 7.5.2) and currently misses.
THE CLASS (all five sites, dispositioned):
(a) `sourceWideWildcardInjectImport` (InheritedInjectionKeys) —
IN-PR FIX: `jakarta\s*\.\s*inject\s*\.\s*\*`.
(b) `singleTypeInjectImportPresent` (InheritedInjectionKeys) —
IN-PR FIX: same whitespace tolerance in the qualified-prefix
family (audit by run).
(c) `importsCdiProducer` (TextLayer05) — IN-PR FIX at the
EVIDENCE WALK's own admit, per the K190 placement discipline:
the §5.8 arbitration (REV 2 below) is built walk-LOCAL with its
own whitespace-tolerant wildcard test; the shared
`importsCdiProducer` keeps serving the candidate walk unchanged
(#246 scope).
(d) `wildcardCdiImporter` (TextLayer12, shared with
`cdiProducerAnnotation`) — #246 RECEIPT: pre-existing shared
seam; the walk-local §5.8 fix covers this PR's reachable arm.
(e) `extractImportedNames` (TextLayer06 — the parser behind
`importedTypes`/`canonicalImport`) — #246 RECEIPT: a spaced
single-type import makes `canonicalImport` false and silently
declines pre-existing canonical admits (decline-safe lost facts
on a pre-existing seam; every THIS-PR arm that rides
`canonicalImport` uses the single-type import the fixtures
spell compactly).
RED cell K197: the K191 admit shape with the whitespace import —
LOST pre-fix, admitted post-fix. Mutation M19: revert the (a)
regex → K197 reds.

### 5.6 The K191 member-namesake control (4907176363 + implrev-2,
pins-nothing class): the plan-promised member-`@interface Inject`
decline arm does not exist — no member-scope `@interface Inject`
fixture is in the tree — and the cell javadoc falsely claims it.
FIX: add the decline arm (wildcard import + same-file member
`@interface Inject` in the owner's enclosing body + plain
`@Inject` → 0 facts — the clause-(e)-member pin) and CORRECT the
javadoc. Born-green PIN cell (the plan review verified the kill
discriminates: the wildcard-only file makes the single-type arm's
canonicalImport false, so the leg's direct memberTypeShadowsImportFor
call is the ONLY guard — killing it reds the arm).

### 5.7 The wildcard+single-type-import decline control (implrev-10,
pins-nothing class): no fixture combines
`import jakarta.inject.*;` with ANY single-type `Inject` import, so
killing `singleTypeInjectImportPresent` alone reds nothing.
FIX: add the decline arm (wildcard + `import other.Inject;` + plain
`@Inject` → 0 facts — the clause-(c) pin; foreign single-type
chosen so the single-type arm itself declines and the leg's clause
(c) is the only thing preventing the admit). Born-green PIN cell
(the plan review verified the kill discriminates).

### 5.8 The evidence walk's wildcard leg lacks the clause-(d)
same-package arbitration (implrev-3, the K191 clause-(d) class
transposed to Produces): `importsCdiProducer` admits on
`jakarta.enterprise.inject.*`; a same-package TOP-LEVEL
`@interface Produces` in another CU binds the simple spelling per
JLS 6.5.5, so a wildcard-imported producer child with a same-package
top-level Produces namesake enters `producerEvidenceOwners` — a
false inherited injection fact through the witness arm.
FIX (REV 2, the plan review's finding 11 — the helper named;
REV 3, the closure pass's finding 1 — the SPELLING SCOPE
added): walk-LOCAL in `FrameworkBeanScanning`, the §1.5
`samePackageTopLevelInject` PRECEDENT's boolean decline form (an
any-match → true walk over the package's other CUs — NEVER the
private Optional-returning `InheritedSuperclassResolution.samePackageTypeName`,
whose ambiguity-abstention semantics are the wrong contract here),
plus the whitespace-tolerant wildcard test (§5.5(c)); the shared
`cdiProducerAnnotation` and `importsCdiProducer` stay untouched
(#246). The conjunct fires ONLY when (i) the block's admitting
occurrence is the SIMPLE spelling (the §5.4(a) isSimpleObserves
mirror — a same-package top-level namesake is a SIMPLE-name
shadow per JLS 6.5.5 and cannot bind a qualified occurrence, so
an unscoped conjunct would lose a genuine QUALIFIED
`@jakarta.enterprise.inject.Produces` producer's evidence — the
shape that is green today through the unguarded qualified admit)
and (ii) the WILDCARD is the admitting import path (a single-type
jakarta import beats same-package per JLS 6.4.1 — that cell keeps
admitting through importsCdiProducer's structure; state it in the
javadoc). QUALIFIED-UNDER-SAME-PACKAGE closed by receipt (the
§5.2 closure-receipt pattern): a qualified canonical occurrence
is immune to every simple-name shadow. Both conjuncts (§5.4(a)'s
inherited-member and this same-package one) land in the SAME
admit in `isProducerOnMaskedAnnotationBlock` — the GREEN composes
them as one spelling-scoped simple-admit arbitration.
RED cell K198: the transposed K191(d) shape on Produces —
pre-fix the false fact, post-fix 0; the same-shape control with
NO foreign namesake stays admitted. Mutation M20: kill the
conjunct → K198 reds.

### 5.9 `$`-aware simple names in the receiver drop
(4907176338 + implrev-7; REV 2 — the plan review's finding 5
corrects the citation and completes the residual enumeration,
probe receipts attached): `simpleNameOf` splits on `.` only, so a
static-nested owner `demo.Host$Kid` yields `Host$Kid` and a legal
`Kid this` receiver is NOT dropped at sites (ii)/(iv).
CITATION FIX (rides the GREEN): receiver parameters are JLS
**8.4.1** (and 8.8.1 for constructors) — §8.10 is Record Classes;
the §1.2 text, §5.9, and the committed `receiverDropped` javadoc
all cite 8.10 and are corrected in the same change.
FIX: the simple name is the last segment after `.` OR `$`.
PROBE RECEIPTS (javac, by run — the plan review's): `Kid this`
in a static nested class COMPILES (the K199 premise); `Foo$Bar
this` in a top-level `Foo$Bar` COMPILES while `Bar this` is
REJECTED ("cannot find symbol") — so a `this`-named first
parameter is ALWAYS a genuine receiver (the name is reserved)
and the `$`-split can never FALSE-drop a formal parameter — the
key-identity half is decline-safe by construction, not by
inspection. RESIDUALS (BOTH manifestations enumerated, the
decline-safe miss class): (i) a top-level class literally named
`Foo$Bar` — its legal receiver `Foo$Bar this` does not match the
split tail `Bar` → missed drop → the contrived arity-half
false-DEFINITE residual (the §1.2 residual-(a) class);
(ii) a nested class whose simple name itself contains `$`
(`Outer.Kid$Extra` — legal receiver `Kid$Extra this` ≠ split tail
`Extra`) → missed drop, same class. Both receipted in the javadoc;
follow-up scope, never in-PR.
RED cell K199: a static nested child `Host199.Kid` declaring
`init(Kid this, Helper199 h)` against the base's canonical
`init(Helper199 h)` — the pre-fix arity collision ships the false
DEFINITE; post-fix the drop caps at POSSIBLE. Mutation M21: revert
the split → K199 reds (and only K199 — K188's owners are `$`-free,
verified by the plan review).

### 5.10 Site (iv)'s distinctive shape pinned (implrev-8): no
fixture puts a receiver on the BASE's own initializer — the exact
shape memberKeysByOwner's drop guards (the base-arity inflation
that skips the sibling cap); killing site (iv) alone reds nothing.
FIX: a control arm in the K188 family — a receiver-bearing BASE
initializer (`init(Base188b this, Helper188 h)`) whose post-drop
base arity must let the sibling cap fire (the cell asserts the cap
outcome, so killing the site-(iv) drop reds it — the plan review
verified the discrimination). Born-green PIN cell, plus the
mutation check by run.

### 5.11 The M9/site-(iii) receipt settled by run (implrev-9): the
evidence's sub-claim "site (iii)'s kill reds the control" is not
derivable from the code (the windowed declaration-identity check
abstains receiver-bearing correlations deterministically — the
locator's tolerant arity may have no observable effect on any
current shape). FIX: re-run the (iii)-only mutation on the current
tree and record the BY-RUN result either way (if it reds nothing,
correct the receipt prose to "defensive site, no current shape
discriminates" — the receipt must match the run); fold the
receiverTolerantArity javadoc fix (it consults its own tolerant
form, not receiverDropped) and drop the unused scanner parameter
if behavior-identical under the green cells.

### 5.12 Fixture compile defects — the lane-portability class
(4907176361; REV 2 — the plan review's findings 4 and 7 expand
the item to BOTH defects with the by-run discipline):
(a) K174 (the bot's Corretto 17.0.21.1 rejection): FIRST compile
the fixture with the LANE's digest-pinned Temurin 17.0.21.1 at
`--release 17` — if clean, close with the no-repro by-run receipt
(noting the vendor divergence: only the Temurin digest is trusted
for measurement, per AGENTS java-lint); if it reproduces,
root-cause and repair to a COMPILABLE generic overload that keeps
the one-parameter/two-commas hazard real. Verify the cell's
certainty asserts either way.
(b) K189's Compet189 (the plan review's probe — a NEW defect in
this queue's own neighborhood): `@Fo\u006f("x")` preprocessing-resolves
to `@Foo`, but the declared type is `Foo189` — javac exit 1
"cannot find symbol: class Foo" (the scratch probe receipt); the
K189 root's index build is poisoned and §5.15/§5.16's dump
assertions would ride a silenced/build-failed index. REPAIR:
declare `@interface Foo` in `demo/Foo.java` (the public type
matches its CU — JLS 7.6, this round's own filename lesson; the
established mechanic's shape,
JavacQualifierDeclineAuthorityTest:373-390 — probe-verified clean),
re-verify K189 red/green AND the M10 mutation on the repaired
root before building §5.15/§5.16.

### 5.13 Pair193.java declares public abstract Base193
(4907176364, the K155 filename class, third occurrence):
the public type must match its compilation unit. FIXTURE FIX:
rename the fixture file to `demo/Base193.java` (the write()
target). VERIFICATION (REV 2 — the plan review's finding 8
strengthens it): K193's green today may ride a build-failed
index (Pair193.java cannot compile), so the rename CHANGES the
carrying mechanism — verify by run that the STRICT RETRY actually
fires post-rename (the canonicalization + twin suppression
mechanism receipt), tied to §5.14's kill work. The same JLS 7.6
violation at FrameworkEntrypointFactsTest:2165 (`demo/Math.java`
declaring `public class Math2`) is PRE-EXISTING — #246 RECEIPT
with the issue link, never fixed in-PR.

### 5.14 K193 must exercise the owner-scoped bijection
(4907176368; REV 2 — the plan review's finding 2 redesigns the
discriminating shape, the K188 born-green lesson): the bot's
premise verified — killing `ownerScopedMethods` today sends the
base to TEXT, but the comment-corrupted child is ALREADY text
with a comment-blanked key EQUAL to the base's, so the text-text
suppression still fires and the cell stays green under the kill.
The original "sibling nested overload" sketch inherits the same
kill-proofness (consistent shift to equal text keys suppresses).
FIX (the discriminating shape): BOTH SIDES CLEAN, RESPELLED
CHILD PARAMETERS (child `java.lang.String` vs base `String`, the
K116 shape) in the multi-type file — OWNER-SCOPED: both sides
canonicalize and collide → suppressed (the cell's 0-assertion
holds, GREEN); UNSCOPED: the declaration-set bijection abstains,
both sides fall to DIFFERENT text keys → no suppression → 1 extra
base fact (RED). The comment-corrupted-child element is REMOVED.
SHAPE DETAILS (REV 3, the closure pass's finding 6): the file
STAYS a three-top-level-type MULTI-TYPE file (the
`multi_type_file` abstention is the strict-retry trigger — lose
it and both arms die), and `Sibling193`'s same-name `(Integer)`
overload is RETAINED (not required for the kill discrimination —
2-vs-1 also abstains — but it IS the K155 shape the cell javadoc
names). The ownerScopedMethods-kill mutation must red the cell BY RUN,
then revert. ERRATUM (round-8 §8.12(d), riding the round-8 batch's documentation
 commit — this premise was never re-REV'd after the by-run correction):
 the "2-vs-1 also abstains" clause above is DISPROVED by run
 (RESOLUTION-243-CR2's K193 shape correction): a CROSS-owner one-member
 group correlates through the unique-member path without ever consulting
 the textual sibling list, so the (Integer) overload was moved INSIDE
 Child193 to make the bijection run; the K193 cell javadoc and the
 resolution record carry the corrected mechanics, and this note aligns
 the plan text without reopening the closed round-7 contract.

### 5.15 K189 must assert the PRODUCER ROW SURVIVED (4907176369):
a lone UNRESOLVED fact proves no selection. FIXTURE FIX: the cell
adds an assertion that the surviving fact IS the producer row
(the producer-evidence descriptor + the qualifier row are present
in the fact dump), not merely any UNRESOLVED fact.

### 5.16 K189 must assert the DECLINED COMPETITOR is recorded
(4907176370; REV 2 — the plan review's finding 6 scopes the
feasible assertion): the dump's site attribute is
`javacCompetitorQualifierDeclined` = "true" — the filtered-out
competitor's IDENTITY appears nowhere in the fact (it is not in
matches()). The assertion is scoped to the BOOLEAN attribute
(the feasible form; extending `injectionSiteAttributes` with the
competitor id is a production change out of this item's scope —
receipted here as the follow-up candidate). FIXTURE FIX: assert
`javacCompetitorQualifierDeclined=true` on the surviving fact.

### 5.17 Stale R5 residual paragraph replaced (implrev-4, prose):
`directCanonicalInjectAbsent`'s javadoc still claims the plain
jakarta @Inject under an on-demand import "declines here" — FALSE
since the R6 wildcard leg; the plan required REPLACING the
paragraph while retaining its @Observes half. PROSE FIX: rewrite
(the wildcard leg admits the arbitrated shape; the @Observes
residual half stays verbatim).

### 5.18 Stale #246-routing note updated (implrev-5, prose): the
witness-cap javadoc in `BoundedFrameworkModel` still says the
#200×#211 ordering is "never re-ordered in-PR" — contradicted by
the R6 reorder five lines up (the plan required "updated, not
deleted"). PROSE FIX: point the note at the R6 supersession
receipt.

### 5.19 The sibling canonicalAnnotationOccurrences consumers —
#246 receipts (implrev-12, NO in-PR fix): the same-file-only
shadow-guard class manifests on pre-existing seams outside #243's
four items (FrameworkEntrypointScanning @Observes arms,
FrameworkInjectionScanning @Path — its inherited gap already
receipted — ArcVetoScanning, SourceMetadataScannerConfigurationLayer,
SourceMetadataScannerRepositoryLayer, AutoAddScopeTypesScanning,
TextLayer13). DISPOSITION: issue-link replies on the round-7
threads where the bot named the family; one consolidated #246
addition. cdiProducerAnnotation's candidate-walk half stays #246
by the plan's explicit placement constraint.

### 5.20 Cosmetic NITs (implrev-13): the stray string-continuation
artifacts in K191/K193 javadocs; fold with the nearest cell edit.

## 6. #246-boundary dispositions (round 7)

NONE of the twelve bot findings route out — all manifest on THIS
PR's arms or fixtures. The round's #246 LEDGER (REV 3, complete in
one place — the closure pass's finding 4): (1) the implrev-12
sweep list — the sibling canonicalAnnotationOccurrences consumers
(§5.19); (2) `wildcardCdiImporter` (§5.5(d)); (3)
`extractImportedNames` (§5.5(e)); (4) the pre-existing
`demo/Math.java` JLS 7.6 violation at
FrameworkEntrypointFactsTest:2165 (§5.13).

## 7. Round-7 sequence (REV 2 — the pin cells re-labeled born-green)

1. RED batch: K194-K199 (§5.1-5.5, 5.8, 5.9) — each red verified
   by run; the pin cells (§5.6, 5.7, 5.10) are BORN-GREEN arms
   added with their kill-mutation checks (their red exists only
   under the kills, the plan review's finding 9); the
   fixture-strength items (§5.12-5.16) verified by run on the
   repaired fixtures; prose items (§5.17-5.20) need no red-first
   cell (documentation edits ride the batch).
2. GREEN per fix with mutations M15-M21 (each red EXACTLY its named
   cell, each reverted; the pin cells' kills checked by run — the
   §5.14 ownerScopedMethods-kill red and revert is REQUIRED by run,
   and it INHERITS M14's EXEMPTION from the exactly-one discipline:
   the kill reds the redesigned K193 AND every pre-existing
   strict-retry consumer (K155's cell rides the same filter) —
   reding them all IS the proof, never a violation — the R6 M14
   record's precedent).
3. Gates: the FULL authoritative sequence — adapter-coverage first
   (the JaCoCo-orphan discipline), then adapter-test (zero
   failures), then java-lint (zero findings). Lane lessons
   enforced: every in-test compile at --release <= 17; every child
   bean file carries BOTH the canonical import AND
   @ApplicationScoped; one-case-per-root for same-package shapes;
   filenames match their public type.
4. EVIDENCE append + push.
5. Inline receipts on ALL round-6 AND round-7 threads (>=61s
   apart), ping the owner, re-request the full review when the
   window expires, re-arm the PR watch.

PLAN-REVIEW ROUND 1 RECORD (the finding-to-revision map): finding
1 -> §5.2 REV 2 (the pre-namesake qualified-canonical test, the
forbidden hoist, the new combined foreign-qualified control);
finding 2 -> §5.14 REV 2 (both-clean respelled-parameter shape,
comment-corruption removed); finding 3 -> §5.5 REV 2 (five-site
class enumeration with dispositions) + §5.8 REV 2 (walk-local
helper named); finding 4 -> §5.12 REV 2 (the Compet189
escape-spelling defect, re-verify protocol); finding 5 -> §5.9
REV 2 (JLS 8.4.1 citation, both $-residual manifestations, the
probe receipts); finding 6 -> §5.16 REV 2 (boolean-scoped
assertion, the production-extension receipt); finding 7 ->
§5.12(a) REV 2 (the pinned-Temurin no-repro disposition);
finding 8 -> §5.13 REV 2 (strict-retry mechanism receipt, the
Math.java #246 receipt); finding 9 -> §7 REV 2 (pin cells
born-green); finding 10 -> §5.1 REV 2 (the masked-args
manifestation receipt); finding 11 -> §5.8 REV 2; finding 12 ->
§5.2 REV 2 (the qualified-canonical equivalence-class closure
receipt).

PLAN-REVIEW CLOSURE-PASS RECORD (REV 3 folds, verdict REVISE-FIRST@82
— all twelve round-1 findings verified folded; one MAJOR + five
small): closure-1 -> §5.8 REV 3 (the clause-(d) conjunct
spelling-scoped to simple admitting occurrences on the
wildcard-admitting path; the qualified-immunity receipt; the
composition with §5.4(a) in one admit); closure-2 -> §7 REV 3
(the §5.14 kill inherits M14's exactly-one exemption); closure-3
-> §5.2 REV 3 (the garbled parenthetical rewritten — the SIMPLE
admit is the same-file-guarded one, the QUALIFIED admit is
guard-free by JLS 6.4.1); closure-4 -> §6 REV 3 (all four #246
receipts in one ledger); closure-5 -> §5.12(b) REV 3 (the
declaration file named: demo/Foo.java); closure-6 -> §5.14 REV 3
(the multi-type structure and the Sibling193 (Integer) overload
retained).
## 8. Round-8 queue (five findings, all Minor — trend 11→12→5; head at triage 5efb6e7f)

Round 8 reviewed the early-pushed R7 head (CI green). Triaged
against the closed REV 3 contract + the #246 boundary rule.
PENDING the adversarial plan-review loop.

### 8.1 The QUALIFIED RECEIVER must not bypass the abstention cap
(4907557151, PRIORITY + the bot's follow-up on thread 4906532061
reply 4907570775 — the SAME ROOT CAUSE, both threads receipted
with the SAME RED/GREEN pair; the R6 §1.2 residual-(a) shape now
explicitly flagged, in-PR per the round-2 NEC precedent): the
receiver drop matches the receiver's type only when it equals the
declaring type's BARE simple name, so a QUALIFIED receiver
spelling (`init(com.demo.Child188 this, Helper188 h)`) — legal
Java, the receiver's type may be qualified — is NOT dropped: the
2-vs-1 arity collision skips the sibling cap, retention grades
CERTAIN, and the FALSE DEFINITE ships (the R6-receipted contrived
residual, now the bot's PRIORITY finding).
FIX: the drop's type conjunct compares the receiver type's LAST
SEGMENT after `.` or `$` (the §5.9 split composed; whitespace
stripped) against the declaring type's simple name — a
`this`-named first parameter is ALWAYS a genuine receiver (the
name is reserved; probe-verified in the plan review), so the
last-segment match closes the QUALIFIED-DECLARING-TYPE spelling
without any formal-parameter false-drop. RESIDUAL ACCOUNTING (REV 2 — the plan review's finding 3: the
last-segment form CLOSES both §5.9 $-miss residuals): top-level
`Foo$Bar`'s legal receiver `Foo$Bar this` renders tail `Bar` ==
simpleNameOf tail, and nested `Kid$Extra`'s receiver
`Kid$Extra this` renders tail `Extra` == simpleNameOf tail — BOTH
§5.9 residuals (i)/(ii) close, so the committed javadoc receipts
(receiverDropped, simpleNameOf) are rewritten in the SAME change
(probe by run first); the non-`this` NAME-spelling (inner-class
`ClassName`) residual REMAINS documented decline-direction.
CONSTRUCTOR residual (REV 2, finding 10): an inner-class
constructor receiver `Inner(Outer Outer.this)` has NAME
`Outer.this`, never matches the `this` conjunct, and javac
excludes it — receipt (by code reading + run if reachable) that
constructor parameters never reach the four drop sites, else add
the javadoc residual (the §1.2 fix itself cites JLS 8.8.1).
RED cell K200: the qualified-receiver child
(`init(com.demo.Child188 this, Helper188 h)` in a multi-type
file, the K188 harness) — pre-fix DEFINITE (the arity collision),
post-fix the ABSTENTION-capped POSSIBLE. CONTROLS: the bare
`Child188 this` arm (K188 re-green) and the $-nested arm (K199
re-green). Mutation M22: revert the last-segment match → K200
reds. RECEIPTS: both 4906532061 and 4907557151.

### 8.2 Whitespace tolerance at the PRODUCER ADMIT
(4907557123): the §5.8 walk-local spaced-spelling matcher
controls only the shadow DECLINE; the walk's final ADMIT still
reads the compact spelling, so a spaced
`import jakarta . enterprise . inject . *;` file never admits
its genuine producer (a lost fact, decline-direction, but the
admit and the decline must read the SAME language).
FIX (REV 2, the plan review's finding 2 — the FULL conjunct set,
never a bare spaced disjunct): the walk-local spaced ADMIT
enumerates every conjunct the compact admit's arbitration carries
— the simple occurrence, no single-type Produces import, the
member shadow (memberTypeShadowsImportFor), the CU-top-level
shadow (topLevelProduces-pattern), the inherited shadow, the
same-package shadow, and the §8.3 conjunct — so a spaced-wildcard
file with a same-CU member/top-level Produces namesake admits
NOTHING (a bare "wildcard + simple + !declinedByShadow" disjunct
would bypass both same-CU shadows and re-open the K190/K143-class
false evidence). SPACED SHADOW CONTROLS ride K201 (REV 3 — the
closure pass's finding 2 closes the control hole): spaced
wildcard + member namesake → 0; spaced wildcard + same-package
top-level → 0; AND spaced wildcard + same-CU TOP-LEVEL Produces
namesake → 0 (the third conjunct's pin — K143's compact-wildcard
cell rides the SHARED helper's arm and cannot pin the walk-local
disjunct; without this control, killing the walk-local CU-top
conjunct reds nothing). Each conjunct's kill-check is verified by
run, naming its discriminating cell per conjunct at GREEN time
(member/CU-top/same-package = the three controls; wildcard+simple
= the main arm; the §8.3 conjunct = K202; the
no-single-type-import conjunct on the spaced path = a
spaced-wildcard + spaced foreign-single-type control arm — and if
its kill reds nothing, the §8.11 receipt-why discipline applies).
RED cell K201: the spaced wildcard import + a genuine
producer child — LOST pre-fix, admitted post-fix; the compact
control re-greens; the three shadow controls decline. Mutation
M23: kill the tolerance → K201 reds.

### 8.3 A single-static-import of a FOREIGN Produces must block
the wildcard admit (4907557134): JLS 6.4.1/7.5.3/7.5.4 — a
single-static-import (`import static other.Produces;`) BEATS the
on-demand import for the simple spelling, so a file carrying
BOTH `import jakarta.enterprise.inject.*;` (or the spaced form)
AND a static import of a foreign same-named annotation must NOT
admit the jakarta producer on the simple spelling.
FIX (REV 2, the plan review's findings 1/6/8): the static-import
conjunct folds into the SAME spelling-scoped simple-admit
disjunction (`!qualifiedCanonicalProduces && (inherited ||
samePackage || staticImport)`, wildcard-path-gated) — NEVER a
whole-admit conjunct (unscoped it would lose a genuine QUALIFIED
producer through the unguarded canonical disjunct, the
twice-fixed class §5.4(a)/§5.8 REV 3 closed); a single-TYPE
jakarta Produces import SHADOWS the single-static-import (JLS
6.4.1), so with one present the conjunct must not fire; the
regex ANCHORS the final identifier (`import\s+static\s+[\w.\s]*\b(Produces)\s*;`)
so it does NOT block the on-demand static imports
(`import static ...Produces.*;` — never shadows per JLS 6.4.1)
or member imports (`...Produces.MEMBER;`), and the
decline-direction overmatch (a FIELD named Produces — JLS 6.4.2,
a different namespace) is receipted in the javadoc.
FIXTURE LEGALITY (finding 6 — the Compet189/§5.12(b) class): a
single-static-import imports a MEMBER of a type (JLS 7.5.3), so
`import static other.Produces;` against a TOP-LEVEL `@interface`
in package other is ILLEGAL — both fixtures (this and §8.4)
spell the static import against a HOLDER class
(`other/Holder.java` with the nested `@interface Produces`),
compile-verified by run under --release 17.
RED cell K202: wildcard + the holder-based static foreign
Produces + simple @Produces on a producer child — pre-fix the
false evidence fact, post-fix 0; the QUALIFIED control admits
(finding 1's arm). Mutation M24: kill the conjunct → K202 reds.

### 8.4 The INJECT gate's static-import leg, spaced spelling
(4907557144 — the Inject transpose of §8.3): the wildcard leg's
clauses do not cover a single-static-import of a foreign Inject
(`import static other.Inject;` + `jakarta . inject . *`), and the
spaced wildcard spelling interacts with the clause set.
FIX: the wildcard leg gains the static-import conjunct (the same
anchored, holder-legality-aware regex form as §8.3 over "Inject");
the clause-(a) matcher is already whitespace-tolerant (§5.5(a));
the leg's simple-occurrence conjunct (§5.1) is unchanged — a
simple @Inject under a static foreign import binds the FOREIGN
one and must decline. FIXTURE: the holder-class form (§8.3's
finding-6 rule; `import static other.Holder.Inject;`).
RED cell K203: wildcard + static foreign Inject + plain @Inject
on a witnessed base — pre-fix the false inherited fact, post-fix
0; the jakarta-qualified control admits (the §5.2 pre-gate).
Mutation M25: kill the conjunct → K203 reds.

### 8.5 K196 must assert the OBSERVER ANNOTATION IDENTITY
(4907557141, fixture-strength; REV 2 — the plan review's finding
9 names the real channel): the mixed-spelling cell asserts fact
COUNT only; the emitted fact must identify WHICH annotation
carries the observer. The entrypoint attributes carry only the
metadata FAMILY id — the identity lives in the evidence SYMBOLS,
which preserve source spellings.
FIXTURE FIX (REV 3 — the closure pass's finding 1: the negative
clause is provably RED at HEAD): the K196 fact's evidence
symbols come from the SHARED symbols walk
(FrameworkEntrypointScanning:315-322), whose
canonicalAnnotationOccurrences guard is same-file ONLY — under
K196's CROSS-file namesake BOTH spellings land in the symbols at
HEAD (the simple occurrence admits via the single-type import;
the §5.3 per-occurrence filter lives only in the WITNESS
machinery). So the assertion is the POSITIVE containment only —
the fact's evidence.symbols() CONTAINS
`jakarta.enterprise.event.Observes` (born-green, discriminating
against wholesale-decline and wrong-annotation regressions) —
and the both-spellings symbols behavior is RECEIPTED as the
§5.19 seam's manifestation (the #246-receipted same-file-only
guard), never asserted as "NO bare Observes". Verified by run.

### 8.6 The qualified-@jakarta.inject.Inject-under-namesake PIN cell
(the owner's addendum; the bot's follow-up on thread 4907176330 —
the pins-nothing class AGENTS §(d) names): the receipt documents
that the qualified spelling's behavior under an inherited
simple-namesake shadow is INTENTIONAL, yet no cell goes red if
the guard's qualified arm is removed or altered — the documented
grade changes silently.
FIX (REV 2 — the plan review's finding 5: the M26 accounting and
the pin's marginal value re-specified): the pin is a sanctioned
EXTENSION of K195's fixture family (a separate one-case-per-root
arm, zero edits to existing assertions — the AGENTS zero-edits
rule honored), born-green at HEAD (green at HEAD, red only under
the kill — the §7 finding-9 relabel), asserting the fact's
GRADE at its named, by-run-documented value (REV 3 — the
closure pass's finding 4: the grade is ESTABLISHED BY RUN and
written into the cell javadoc as a NAMED value, never "whatever
the run produces" — the §5.2 receipt's documented grade for the
qualified-under-namesake admit) on the
qualified-spelling-under-namesake shape. M26 is the EXEMPTION
kill, accounted like M14 alone (REV 3: M22 is an exactly-one
kill, NOT an exemption precedent): killing the guard's qualified arm
REMOVAL-direction reds BOTH the pin's grade assertion AND
K195's count assertion — both reds are the proof, never a
violation; the pin's MARGINAL value over K195 is the ALTERATION
direction (a silent grade downgrade with the count kept — the
pin's grade assertion catches what the count cannot). Receipt it
inline on thread 4907176330 with the RED/GREEN commits.

### 8.7 The K174 follow-up — receipt-only, the thread RESOLVED by
the bot (4906532085, reply 4907571571 — read in full by run): the
bot CONFIRMS the repaired fixture: the child's generic overload
must be a COMPILABLE different-erasure shape —
`init(java.util.Map<String, String>)` — because the original
`init(Box174<String, String>)` against the raw base
`init(Box174)` is a javac NAME CLASH (both erase to
`init(LBox174;)V`), not an override; a failed index would make
the arity-cap test misleading. The bot's own learning records
the constraint. NO CODE CHANGE (the R7 GREEN already carries the
Map spelling; verify the metadata-arity assertions hold by run —
the cell stays about METADATA arity, never comma counting);
receipt the thread inline citing the resolution and the
compilability constraint, in the same push.

### 8.8 The cap-ordering interaction pinned at the TWO MORE SITES
(the bot's follow-up on thread 4906532040, reply 4907575014 — read
in full): the bot confirms the precedence is right but K189 pins
the both-apply interaction ONLY at Base189#init (an inherited
initializer); it could not verify interaction tests at (a) an
INHERITED-FIELD site and (b) a PRODUCER-ONLY NESTED FACTORY site,
and does not mark the finding addressed until they exist or are
pointed to.
FIX: two RED-verified interaction arms in the K189 family — the
full trigger set transplanted to (a) an inherited-field site and
(b) a producer-only nested factory site — each asserting UNRESOLVED
(the producer-signature cap fires before the qualifier-competitor
POSSIBLE cap) with the §5.15/§5.16 assertions (the producer row
survived + the declined competitor recorded). If either site's
shape is unreachable by construction (verify by run — a
producer-only nested factory may not ride the qualifier-request
path), receipt the unreachability explicitly instead of a
born-green cell. Mutations: the M10 kill must red all three site
arms (the accounting extends M10's cell list — same mutation,
three cells; REV 3: see §10's PINNED list — the three site cells
are K189 + the two new arms, K186 rides the shared reorder; the
list, not the count, is authoritative).

### 8.9 The K193 mutation receipt verified (the bot's follow-up on
thread 4906532069, reply 4907574533 — read in full; REV 2 — the
plan review's finding 4 corrects the record §8.9 must verify
against): the bot ACCEPTS the revised cell (respelled override +
the overload moved inside Child193 — the unique-member path no
longer bypasses the textual bijection) and references the
documented mutation run without rerunning it. THE BY-RUN RECORD
(RESOLUTION-243-CR2:563-569 — §8.9's first draft MISSTATED it):
the ownerScopedMethods kill reds K193 EXACTLY (1 failure per
474); K155 and every other cell stay GREEN — K155's decline is
MASKED by its identical-spelling text twin through the K183
same-file guard; the M14 exemption ANTICIPATED reding multiple
cells, and the by-run reality is the cleaner exactly-one (the
exemption was anticipated, NOT realized; the round-7 section
records the kill un-numbered — M26 belongs to round-8 §8.6, not
the round-7 record). DISPOSITION: verify the resolution's
wording matches these by-run facts exactly (it does — the
correction here records the pin's scope); answer inline on the
thread citing the receipt verbatim.

### 8.10 The child-side twin identity residual — the SYMMETRIC
DISPOSITION (the bot's follow-up on thread 4906532066, reply
4907579304 — read in full; disposition (a), the truthful route):
the bot accepts the K192 matching-type case but repeats its
standing identity-safeguard position — childSideTwinSuppresses
compares FILE PATH and TEXT KEYS, not parameter TYPES; an
intra-CU namesake (base's `Event` = top-level, child's `Event` =
`Child.Event`) can rebind the same spelling when the base
correlation abstains and the child correlates, so the guard can
suppress a genuine base observer.
REASONING (receipted in the reply): the twin exists BECAUSE
correlation abstains in exactly these shapes — the text twin IS
the fallback when identity cannot be proven; in the bot's own
example the CHILD correlates but the BASE does not, and no
metadata channel resolves the BASE's textual spelling
precisely when an intra-CU namesake makes it ambiguous (without
the namesake the twin is correct anyway; with it, the base's type
is unresolvable by construction). A metadata-based identity check
would abstain on the same shapes and change nothing. The residual
is decline-direction (over-suppression loses a fact, NEVER
fabricates a DEFINITE — the AGENTS primary-bug-class principle)
and is the MIRROR of the bot's own accepted base-side case
(4905615063, "I accept the intra-compilation-unit namesake case
as a documented residual for this PR", 21:07). DISPOSITION (a):
both mirror directions now carry the IDENTICAL residual receipt
in the guard's javadoc (a prose edit on childSideTwinSuppresses —
no behavior change); the boundary receipt (contrived: an intra-CU
obscuring namesake rebinding a same-spelled parameter while the
base correlation abstains; every pinned obscuring cell
cross-file); any identity-safeguard widening stays #246/follow-up
scope, cited. If the bot refuses the symmetric disposition, that
is an owner-escalation point, never a silent drop.

### 8.11 The mixed-brand window under a namesake — characterize BY
RUN, then pin or re-triage (the R7 implementation review's
finding 1, folded here per its disposition; REV 3 — the closure
pass's finding 3 makes it decision-complete): the §5.2 pre-gate
is WINDOW-level (`anyMatch` over the window's occurrences), so
two minted points sharing one declaration window
(`@jakarta.inject.Inject @other.Inject Helper x;`) gate together.
STEP 1 — CHARACTERIZE BY RUN before any disposition: which mixed
shape (qualified-jakarta co-occurrence or simple-jakarta
co-occurrence) emits the FOREIGN point's fact, through which
arm, and whether the inherited namesake is load-bearing AT ALL
(mechanically suspect: for the qualified mixed window the
pre-gate fires on the jakarta occurrence with NO namesake
involved — the foreign point's fact may be live namesake-FREE,
which would make this a NEW LIVE FALSE-FACT VECTOR, not a
contrived residual).
STEP 2 — DISPOSITION BY THE BY-RUN FACT: (a) if the shape emits
namesake-FREE through the pre-gate, RE-TRIAGE as a fix candidate
(occurrence-level gating in the pre-gate, RED cell first, its
own mutation slot); (b) if it emits only under the namesake,
PIN it beside §8.6 (the same fixture family) with the assertion
target NAMED (the foreign point's fact count/grade at its
by-run value) and a kill-check (the pre-gate's window-to-
occurrence tightening must red the pin; if no kill reds it,
receipt why and drop the pin — never a pins-nothing cell).
ESCALATION CLAUSE (the §8.10 sibling's discipline): any
FALSE-DEFINITE-direction residual left open here is an
owner-escalation point, never a silent drop. The window
granularity pre-exists in the R5 single-type arm and the R7
wildcard conjunct, and the REV 3 contract specified the
`anyMatch` form — a faithful-implementation observation, but
the round-8 fix (if step 2(a) fires) tightens it
occurrence-level.

### 8.12 The R7 implementation review's prose NITs (fold-along,
per the §5.20 convention): (a) three dangling references to the
deleted `isSimpleObserves` (InheritedInjectionKeys:201,
InheritedObserverScanning:229, FrameworkEntrypointFactsTest:17312)
reworded to "the per-occurrence simple-spelling discrimination";
(b) K193's javadoc opener indentation aligned to the file's
3-space convention; (c) the GREEN message and resolution's
"retained verbatim" corrected to "retained in substance,
reorganized" (the §5.17 @Observes half); (d) PLAN §5.14's
never-re-REV'd "2-vs-1 also abstains" premise — the resolution
and cell javadoc already carry the by-run correction (the
in-child overload placement); a one-line plan erratum note rides
this batch's documentation commit.

## 9. Round-8 boundary dispositions

All five bot findings are IN-PR (every one manifests on this PR's
receiver-drop, walk-local admit, or wildcard-leg machinery, or
its own fixture cells). The follow-up folds: §8.8 two site arms
(in-PR cells), §8.9 receipt verification (prose), §8.10 the
symmetric residual disposition (javadoc prose + the #246/follow-up
boundary citation), §8.7 receipt-only, §8.11 pin-or-receipt.
CLASS-SWEEP CLOSURE RECEIPTS (the R8 plan review's finding 11):
(a) the static-import precedence across the OTHER canonical
gates: the @Observes gates admit via single-type imports only
(no wildcard leg), and a single-TYPE import SHADOWS a
single-static-import (JLS 6.4.1) — no false-DEFINITE vector
exists there; (b) §8.10's "every pinned obscuring cell
cross-file" — the obscuring cells the boundary receipt names are
the K125 family (FrameworkEntrypointFactsTest:13706-13710, the
obscuring nested types live in the CHILD file — cross-file
relative to the base) — named in the javadoc receipt and
verified by run. The #246 ledger adds nothing new this round
beyond §8.10's boundary citation and the R7 mint-level
receiver-as-injection-point item (carried in the round-7
resolution).

## 10. Round-8 sequence

1. RED batch: K200-K203 (§8.1-8.4) + the §8.8 site arms + the
   §8.5 fixture assertion; the §8.6 pin and the §8.11 arm are
   BORN-GREEN pins (green at HEAD, red only under their kills —
   the §7 finding-9 relabel precedent); §8.9/§8.10/§8.12 are
   prose/receipt items riding the batch; §8.7 is receipt-only.
   Lane lessons stand (release<=17, import+@ApplicationScoped,
   one-case-per-root, filename/type match).
2. GREEN with mutations M22-M25 (each red EXACTLY its named
   cell, each reverted) and the two EXEMPTION kills accounted
   like M14: M26 (the §8.6 qualified-arm kill — reds the pin's
   grade assertion AND K195's count assertion; both reds are the
   proof), M10's cell list extended to the §8.8 site arms (one
   kill; the list PINNED: K186 + K189 + the inherited-field arm
   + the producer-only-factory arm IF reachable — if site (b)
   receipts unreachable, the list is K186 + K189 + the
   inherited-field arm and the unreachability is receipted — the
   conditional count settled by run, never left ambiguous).
   The §8.11 arm: characterized by run FIRST — born-green pin
   under step 2(b), RED fix cell with its own mutation slot under
   step 2(a) (the slot is §8.11's own commitment).
3. Gates: the full authoritative sequence (adapter-coverage →
   adapter-test → java-lint), heavy tickets.
4. EVIDENCE append + push (ONE push for the whole batch: the R7
   EVIDENCE commit + R8 — the owner's countdown fires ONE
   full review for all of it).
5. Inline receipts: the five round-8 threads, the §8.6 pin
   receipt on 4907176330, the follow-up answers on 4906532040,
   4906532069, 4906532066, 4906532061, 4906532085, AND the
   catch-up receipts for the round-7 threads (the twelve
   4907176xxx, >=61s apart), ping the owner, re-arm the PR
   watch.

## 11. Round-9 queue (eight findings + one resolved-thread prose correction; head at triage a76514c4, the owner's AGENTS doc commit — never amended, all round-9 commits stack on top)

Round 9 reviewed the R8-folded head (CI green). One MAJOR
(false-DEFINITE class, PRIORITY) + six Minor + one AGENTS.md
prose item + the bot's own correction on resolved thread
4907557144 (4914638912, prose-only). Scope rule unchanged: every
finding manifests on this PR's own machinery (the
annotation-occurrence seam, the walk-local producer admit, the
wildcard Inject leg, the static-import conjunct, the receiver
drop) or its own fixture cells — all IN-PR, no #246 routing this
round. The bot's per-finding "Prompt to fix issue" text is the
canonical fix spec; divergences are receipted.

### 11.1 The truncated-occurrence class — complete identifier
boundary in `annotationOccurrences` (4914576221, MAJOR,
PRIORITY — the false-DEFINITE class): TextLayer09's occurrence
regex ends at `\b`, which FIRES at the `$`/non-ASCII-word
junction, so `@Produces$Other` matches as `@Produces` (and
`@Inject$Other` as `@Inject`; the R8c unicode-tail class rides
the same seam — `@Injecté` also matched). With a CDI wildcard
import present (the bot probes the SPACED spelling through the
walk-local admit; the COMPACT path reaches the same truncated
occurrence through cdiProducerAnnotation), an otherwise
unscoped static Factory's `@Produces$Other Widget make()` enters
`producerEvidenceOwners` and its genuine `@jakarta.inject.Inject`
fields gain injection facts with NO CDI producer — the
false-DEFINITE class. On the Inject side a plain
`@Inject$Other` field mints through the brand-blind mint and
admits through the wildcard leg's simple-occurrence conjunct on
a witnessed base.
FIX (the bot's spec names the seam itself): the regex tail
`\b` becomes a COMPLETE-Java-identifier boundary —
`(?![\p{javaJavaIdentifierPart}])` — never an ASCII `\b`.
CLASS SWEEP (REV 2 — the plan-review pass corrected the
sweep's FIRST draft): TextLayer09.annotationOccurrences is
the only SHARED annotation-occurrence seam, and every consumer
the bot names flows through it — the compact producer check
(cdiProducerAnnotation → hasAnnotation/annotationOccurrences),
the canonical Inject checks (canonicalAnnotationOccurrences,
directCanonicalInjectAbsent's pre-gate + wildcard-leg conjunct),
the walk-local spaced admit (spacedWildcardProducerAdmits), the
mint (hasInjectionAnnotation → hasAnnotation), and the @Observes
occurrence streams. TWO INDEPENDENT regexes of the same
truncated-tail class exist outside the seam (the full-tree
sweep, verified by search): (a) `simpleObservesBlanked`
(InheritedObserverScanning:284, `@Observes\b` — THIS PR's §5.3
machinery) — IN-PR one-line fix with the same
complete-identifier tail; the change is class-consistency, not
behavior-observable (a `$`/Unicode-tailed lookalike is a
DIFFERENT annotation and declines either way: pre-fix it is
blanked from the window, post-fix the occurrence streams —
already tail-blocked by the seam fix — see nothing; no kill
reds any cell, so NO pin is added — the §5.11 receipt-why
discipline, receipted in the GREEN message); (b)
`bareQuerySpelling` (SourceMetadataScannerRepositoryLayer:198,
`@Query\b`, whose javadoc contract "not a lookalike name" the
`$`-tail violates, ADMIT-direction) — a PRE-EXISTING Spring
seam unreachable without this PR's arms → #246 RECEIPT +
ledger (§12), never fixed in-PR. Import regexes with
`NAME\s*;` tails are anchored at the ';' and cannot truncate;
the `\b`-anchored KEYWORD regex family (`\bstatic\b` etc.,
TextLayer15/18/19, ReflectionLayer01, TextLayer04's
keywordIndex where `extends$Foo` false-trips) is NOT
annotation-name matching — named and routed to the #246 ledger
as the keyword-boundary family note. The seam change is
DECLINE-direction (fewer occurrences match); no fixture in the
tree spells a `$`/Unicode-tailed annotation, so no green relies
on the overmatch. BOUNDARY PROBE (AGENTS): by-run probe of the
new tail on `@Produces$Other`, `@Produces(`, `@Produces x`,
`@Produces;`, `@jakarta.enterprise.inject.Produces`, and the
Unicode tail `@Producesé` BEFORE the GREEN commit (RUN:
all six shapes confirmed — truncated tails blocked, genuine
forms kept).
RED cell K204 (two arms, one cell): (a) the PRODUCER arm —
Host204 with static nested Factory, spaced wildcard
`import jakarta . enterprise . inject . * ;`, a nested
`@interface Produces$Other` (member type, so the fixture
compiles standalone under --release 17), a
`@Produces$Other Widget204 make()` method, and a genuine
`@Inject Helper204 helper` field → 0 facts for
`demo.Host204$Factory#helper` (pre-fix 1); (b) the INJECT arm —
witnessed base under `import jakarta.inject.*;` with a nested
`@interface Inject$Other` and field
`@Inject$Other Helper204 other;` + bean child → 0 facts for the
base field (pre-fix 1; the mint itself declines post-fix).
CONTROLS: the genuine simple `@Produces` under the same spaced
wildcard still admits (K201 re-green) and the plain `@Inject`
wildcard admit stays (K197/K191 re-green). Mutation M29: revert
the tail to `\b` → K204 reds (both arms).

### 11.2 A canonical single-type import must not negate the
spaced admit (4914576207): `wildcardIsAdmittingProducerImport`
returns false when ANY single-type Produces import exists —
including the CANONICAL one — so a file carrying the SPACED
wildcard AND the SPACED
`import jakarta . enterprise . inject . Produces ;` declines
BOTH arms (the compact seams miss both spellings) and loses its
genuine producer evidence (the receipted round-8 implrev-7
residual, now the bot's finding). A canonical single-type import
ADMITTING (JLS 6.4.1 — it binds the simple spelling to the same
canonical annotation) must not negate the wildcard's admission.
FIX (walk-local in FrameworkBeanScanning, the bot's spec):
extract the tolerant wildcard presence and add a tolerant
canonical-single-type Produces detector (the existing tolerant
single-type loop's composed-name form); the walk-local spaced
admit now admits on EITHER import path: (i) wildcard-only (no
single-type at all — the current five-shadow conjunct set,
unchanged) or (ii) a canonical single-type import (any
spelling), carrying the shadows that BEAT a single-type import
per JLS 6.4.1 — member, same-CU top-level, inherited — and
SKIPPING the same-package and single-static shadows (a
canonical single-type import binds the simple spelling to the
same canonical annotation, so those shadows cannot rebind it —
REV 2 CITATION CORRECTION, the plan review's finding 3: the
former "a single-type import SHADOWS the single-static-import
per JLS 6.4.1" claim is WRONG — javac rejects the combination
outright ("a type with the same simple name is already defined
by the single-type-import", probe-verified), a compile
CONFLICT, not 6.4.1 shadowing; for every LEGAL input the
operative behavior — skip the single-static veto when the
canonical single-type binds — is unchanged, and the same
correction lands in the committed comments
(FrameworkBeanScanning's §8.3 note and the K202 javadoc) with
this round's §11.9 prose pass). A FOREIGN single-type import of
any spelling still declines both paths
(foreignSingleTypeProducesImportPresent, pinned by K201x). The
compact path (cdiProducerAnnotation) is untouched. The
same-package/static conjuncts in isProducerOnMaskedAnnotationBlock
keep their wildcardIsAdmittingProducerImport gate (correct
there: they must not fire when a single-type import binds).
SHADOW ASYMMETRY stated once (the plan review's note; REV 3,
the closure pass's finding 1): the Produces path (ii) carries
the same-CU-top-level shadow while the Inject transpose below
does not — the compact-arm alignment receipt; the risk
classification is ILLEGAL-INPUT-ONLY either way (a same-CU
top-level namesake beside a single-type import of the same
simple name is a COMPILE CONFLICT — "already defined in this
compilation unit", probe-verified, the RESOLUTION-172 receipt's
own record at InheritedSuperclassResolution:276-280 — never a
legal-input fabrication; the former "is legal and DOES beat
the import" wording was a FALSE citation, the exact defect
class this round purges).
INJECT TRANSPOSE (the AGENTS class-closure rule — the same
class on the wildcard Inject leg of directCanonicalInjectAbsent):
a SPACED `import jakarta . inject . Inject ;` is missed by the
compact single-type arm (extractImportedNames, §5.5(e) #246
receipt) AND declines the wildcard leg through clause (c), so
the plain @Inject is lost either way. Walk-local in
directCanonicalInjectAbsent, BELOW the inherited-namesake gate
(the shared shadow applies to both arms): a canonical
single-type Inject import of ANY spelling (composed name in
CANONICAL_INJECT_ANNOTATIONS, tolerant matcher) with no foreign
single-type Inject import admits the simple spelling when the
window carries a simple occurrence and the member shadow is
absent — the compact single-type arm's own conjunct set
(memberTypeShadowsImportFor), aligned with its behavior; the
same-CU-top-level gap is the compact arm's own pre-existing
seam (#246 receipt, never widened here). The leg does not
require the wildcard (the single-type import alone binds —
this closes the §5.5(e) decline residual on the THIS-PR arm).
RED cells: K205 (producer arm — K202q's shape with the simple
spelling + the two spaced canonical imports → 1 fact, pre-fix
0), K205b (Inject arm, WITH wildcard — K197's shape plus the
spaced canonical single-type → 1, pre-fix 0), K205c (Inject
arm, wildcard-FREE — the spaced canonical single-type alone →
1, pre-fix 0). CONTROLS: a foreign single-type of any spelling
declines (K201x / K203v re-green); a member-namesake shadow
declines on the single-type path (K205's own control arm: the
spaced imports + a member `@interface Produces` in the
factory's enclosing body → 0); the K202s/K203s type-holder
static imports still decline (re-green). Mutation M30: kill the
single-type spaced paths (both files) → K205/K205b/K205c red.

### 11.3 An imported FIELD named Inject/Produces is not an
annotation-type shadow (4914576232): `staticImportShadowsSimpleName`
vetoes on `import static other.Constants.Inject;` even when the
imported member is an int FIELD — JLS 6.4.2: fields and types
are DIFFERENT namespaces; the import binds the field namespace
and never shadows the annotation type, so the genuine inherited
fact is lost (decline-direction, but the bot's javac probe
confirmed the annotation still resolves to the Jakarta
descriptor — the decline is WRONG, not safe).
FIX (REV 2 — the plan-review BLOCKER redesign; the first
draft's "declares NO member TYPE" lift could FALSE-LIFT on an
INHERITED member type: `import static other.Derived.Inject;`
legally imports a static member type declared in Derived's
SUPERCLASS — probe-verified compilable — and the lifted veto
would fabricate the false DEFINITE the AGENTS primary-bug-class
rule forbids): the veto is lifted ONLY when the holder is
PROVABLY type-clean — the helper gains the SCANNER (its THREE
call sites hold one: InheritedInjectionKeys' wildcard leg and
FrameworkBeanScanning's two producer conjuncts — REV 2, the
plan review's finding 4: three sites, not four), and for a
matched non-canonical static import: (1) resolve the HOLDER
(the composed name minus the final `.`-segment) against the
selected files (InheritedSuperclassResolution.selectedTypeFile,
made package-private — behavior-identical placement, documented
per AGENTS); (2) the holder type's own header carries NO
extends AND NO implements clause (implicit supertypes are
safe: Object, Enum, Record declare no Inject/Produces member
types — receipted; header extraction failure fails CLOSED to
the veto); (3) the holder declares NO member TYPE named
simpleName (typeDeclarations + typeContaining, own members —
with no extends/implements there are NO inherited members
beyond the implicit supertypes, so own-members completeness is
sufficient — the BLOCKER hole closed by construction). The
extends/implements header check uses the DEPTH-AWARE keyword
form (topLevelKeywordIndex, the extendedSuperclass precedent,
TextLayer08:206-215 — a raw keywordIndexAfter false-trips
`class H<T extends Number>` into a needless veto; over-fire is
decline-safe either way, the depth-aware form is pinned — the
closure pass's finding 4). All
three hold → the imported member is a field/method (or
unresolvable, in which case the annotation binds jakarta either
way) — the import does NOT shadow (skip the veto). ANY miss →
the veto STANDS. RECEIPTED RESIDUALS (all decline-direction
except where noted, all follow-up scope): (i) holders WITH an
extends/implements clause (even a plain field holder) keep the
veto — the ancestor chain is not walked; (ii) dotted
nested-holder spellings (`other.Holder.Nested`) never match the
$-qualified selectedTypeFile lookup — veto; (iii)
dependency-jar holders — veto; (iv) the `$`-NAME COLLISION
(closure pass finding 2): a top-level class literally named
`Outer$Local` beside a nested `Outer.Local` — both render
`other.Outer$Local` through typeContaining, and the
position-dependent findFirst may run the lift checks on the
member type while javac binds the import to the top-level
identifier — a contrived ambiguity on a shape the house's own
K147 receipt calls legal; an unlucky ordering could FALSE-LIFT
(false-DEFINITE direction, contrived) — the selectedTypeFile
cross-file duplicate receipt's positional sibling, receipted
in §12. Applied to BOTH Inject and Produces through the shared
helper. Extraction trust receipted: the member-type lookup
rides the same typeDeclarations machinery the sibling arms
trust; a member type the extractor missed would flip a veto to
an admit — the same trust the same-CU and same-package arms
already carry, receipted in the javadoc.
RED cell K206 (two arms): (a) Inject — witnessed base with
`import jakarta.inject.*;` + `import static other.Constants206.Inject;`
(other/Constants206.java declaring
`public static final int Inject = 1;`) + plain `@Inject` field →
1 fact (pre-fix 0); (b) Produces — Factory with the (spaced)
CDI wildcard + `import static other.Constants206.Produces;`
(the same holder declaring
`public static final int Produces = 1;`) + simple `@Produces`
producer + genuine `@Inject` field → 1 fact (pre-fix 0).
CONTROLS: the TYPE-holder imports still decline (K202s/K203s
re-green in the same push); the no-static-import control admits
(K197/K201 re-green); a BLOCKER-pin control — the INHERITED
member-type shape (`import static other.Derived206.Inject;`
where Derived206 extends a base declaring
`public @interface Inject {}` — probe-verified compilable)
keeps the veto → 0 facts, BOTH sides of the fix (the
false-DEFINITE the first draft would have shipped; the kill
M31 lifts the whole resolution and reds only K206's main
arms, the pin is green both sides by construction).
Mutation M31: kill the namespace
resolution (always veto) → K206 reds (both main arms).

### 11.4 The generic receiver `demo.Child200t<T> this` must drop
(4914576261, the false-DEFINITE edge): receiverDropped compares
the receiver type WITH its type arguments attached, so a legal
generic receiver never matches the declaring simple name — the
receiver stays in the child key, the 2-vs-1 arity collision
skips the sibling cap, and the base injection grades
CERTAIN/DEFINITE although ArC does not inject the overridden
base method.
FIX (the bot's suggested diff): strip generic type arguments
from the receiver type before the simple-name compare — a
fixpoint loop of `replaceAll("<[^<>]*>", "")` over the
whitespace-stripped spelling (nested type arguments erase
innermost-first). The drop sites, the `this`-name conjunct, and
the §8.1 last-segment split are unchanged. BOUNDARY PROBE
(REV 2, the plan review's finding 5 — AGENTS name-arithmetic
rule; RUN): nested type arguments
(`demo.Child200g<Map<String,List<String>>>` → Child200g),
spaced (`demo . Child200g< T >` → Child200g), empty `<>` (the
STRIP handles `demo.Child200g<>` → Child200g by run; the
`<>`-tailed receiver SHAPE itself is illegal Java, probed exit
1 — no fixture carries it), and the strip-then-split ORDER
(strip before simpleNameOf) all confirmed by run.
RED arm: the K200 cell GAINS a generic pair (Base200g /
Child200g — `public class Child200g<T> extends Base200g` with
`public void init(demo.Child200g<T> this, Helper200 helper)`),
asserting the base retention caps at POSSIBLE (pre-fix the
receiver is not dropped and the FALSE DEFINITE ships). The
bot's own javac probe receipts that the spelling is legal;
fixture compile-verified under --release 17. Mutation M32:
revert the strip → the K200g arm reds (M22's exactly-one
accounting extends: the other K200 arms stay green — their
receivers carry no type arguments).

### 11.5 The `$`-prefixed static-import matcher overmatch
(4914576275): `staticImportShadowsSimpleName`'s capture class
accepts `$` immediately before the anchored name, so
`import static other.Holder.$Produces;` (a member literally
named `$Produces` — imports WITHOUT binding the simple name)
vetoes the wildcard admit and removes genuine evidence
(K202's Factory#helper; the `$Inject` spelling rejects the real
inherited field in K203's shape).
FIX (the bot's spec: require a dot before the COMPLETE final
identifier, keeping identifier characters INCLUDING `$` in the
holder segments): the capture becomes
`((?:[\p{javaJavaIdentifierPart}\s]*\.\s*)+)` — each
repetition ends in a literal `.`, so the char before the final
identifier is ALWAYS a dot: `other.My$Holder.Produces` still
matches (the veto stands, a genuine type-member bind),
`other.Holder.$Produces` never matches (the member's name is
`$Produces`, not `Produces`), and the on-demand
(`...Inject.*;`) and member (`...Inject.MEMBER;`) forms stay
non-matching (anchored `\s*;` tail, unchanged). The composed
canonical test is unchanged (group + simpleName). BOUNDARY
PROBE by run before GREEN (RUN): the four shapes above plus the
spaced `other . Holder . Inject;` and the Unicode
`café.Holder.Inject;` confirmed; the new capture also NO
LONGER matches the THIRD receipted overmatch
(`import static p.A.XéProduces;` — the Unicode-tail shape,
probed) — REV 2 (the plan review's finding 6): the helper's
THREE receipted overmatches ((a) the field-namespace import,
(b) the `$`-tail member, (c) the Unicode tail) are ALL closed
or narrowed by this round's fixes ((a) by §11.3's namespace
resolution, (b) by this capture, (c) by this capture), so the
helper's javadoc receipts are REWRITTEN in the GREEN commit
(the stale receipts removed, the remaining residuals —
extends/implements holders, dotted nested spellings, jar
holders — restated per §11.3).
FIXTURE: positive controls in the K202 and K203 cells —
holders declaring `public @interface $Produces { }` /
`public @interface $Inject { }` and files importing
`import static other.HolderX.$Produces;` /
`...$Inject;` beside the wildcard and the simple annotation →
the fact ADMITS (1) — pre-fix 0 (the veto fired), post-fix 1
(the `$`-named member does not bind the simple name). The
existing foreign-annotation negatives stay in place.
Mutation M33: revert the capture class → the two $-controls
red. ONE helper, all THREE call sites covered (REV 2 —
InheritedInjectionKeys' wildcard leg and FrameworkBeanScanning's
two producer conjuncts; the plan review's finding 4 corrected
the count from four).

### 11.6 K200f's receiver spelling is invalid Java (4914576244,
fixture hygiene — the §5.12 lane class): the fixture declares
package `demo` but the receiver names `com.demo.Child200f` —
javac rejects `package com.demo does not exist`; the adapter
keeps scanning after the error, so a green K200 does not
establish a valid override arm.
FIXTURE FIX (sanctioned edit): the receiver becomes
`demo . Child200f this` (the bot's probe: both `demo.Child200f
this` and `demo . Child200f this` compile; the SPACED spelling
keeps the arm distinct from the compact K200t control) and the
assertion message's `com.demo.Child200f renders Child200f`
corrected to the spaced spelling. Fixture compile-verified
under --release 17.

### 11.7 K189b must skip when the advisory index is disabled
(4914576290): with `-Dflpath.java.symbolindex=false` the index
lookup returns empty, `producerSignatureMatchUnproven` returns
false, and K189b's UNRESOLVED interaction assertion cannot
hold — the cell would fail (not skip) on an opt-out JVM.
FIXTURE FIX (sanctioned edit, the line-13653 pattern):
`Assumptions.assumeTrue(JavacSourceSymbolIndex.enabled())`
BEFORE the fixture is created; the JVM property is not
touched. No production change; the cell's flag-on behavior is
unchanged (the parallel-lane K116 note's own discipline).

### 11.8 AGENTS.md: the blocking-defect route (4914576183,
prose — the owner's PR-granularity section lacks it): the
stacked-PR bullet requires a merged predecessor and the split
rule forbids moving work out of an active loop, so an agent
following the text has no stated route for a BLOCKING defect
found on an OPEN PR.
FIX (the bot's spec): one sentence added to the PR-granularity
section — blocking defects found while a PR is open are fixed
on that SAME PR before merge (fix commits in the review loop);
stacked PRs are reserved for follow-up work after the
predecessor merges. Documentation commit, no red-first cell
(AGENTS TDD rule); the file is amended FORWARD on top of the
owner's a76514c4, never rebased.

### 11.9 The K203 comment repeats the bot's corrected claim
(4914638912 on resolved 4907557144, prose-only): the K203
javadoc's divergence receipt says the bot's proposed
optional-`static` broadening of clause (c) "would decline the
on-demand static import too" — the bot's own correction: that
regex requires only whitespace and `;` after `Inject`, so it
does NOT match `import static other.Inject.*;`; the production
comment in InheritedInjectionKeys (the wildcard leg's §8.4
note) carries the same incorrect claim.
PROSE FIX (sanctioned edits, no behavior change): both
comments are reworded to the corrected record — the closed
plan's conjunct form remains the chosen shape for its
JLS-6.4.1-precise walk-local placement and its member-import
anchoring, NOT for excluding the on-demand form (which the
proposed form also excludes); the §8.4 divergence receipt's
real basis (the closed round-8 plan contract) is stated
without the disproved example. REV 2 EXTENSION (the plan
review's finding 3 rides the same prose pass): the "a
single-TYPE jakarta Produces import SHADOWS the
single-static-import (JLS 6.4.1)" claim — committed at
FrameworkBeanScanning's §8.3 note, the K202 javadoc, and
restated in §11.2 above — is corrected to the javac-verified
CONFLICT record (the combination is illegal Java, a compile
error, never 6.4.1 shadowing; the operative skip-the-veto
behavior for legal inputs is unchanged).

## 12. Round-9 boundary dispositions

All eight round-9 findings are IN-PR (each manifests on this
PR's occurrence seam, walk-local admits, wildcard leg,
static-import conjunct, receiver drop, or its own fixture
cells). #246 LEDGER ADDITIONS this round (REV 2 — the plan
review's finding 2): (1) `bareQuerySpelling`
(SourceMetadataScannerRepositoryLayer:198, `@Query\b`) — the
truncated-tail class on a PRE-EXISTING Spring seam,
admit-direction, unreachable without this PR's arms; (2) the
`\b`-anchored KEYWORD regex family (TextLayer15/18/19,
ReflectionLayer01, TextLayer04 keywordIndex) — named, never
annotation-name matching, the keyword-boundary note. Other
#246-family residuals receipted, not widened: the
jar/dotted/extends-holder namespace residual (§11.3) is the
§5.5(e)-family decline-direction seam; the §11.3 residual (iv)
`$`-name collision (contrived, false-DEFINITE direction, the
K147-legal shape) joins the ledger; the compact single-type
arm's same-CU-top-level gap (§11.2's Inject transpose) is the
compact arm's own pre-existing seam, illegal-input-only per
the closure pass's conflict record.

## 13. Round-9 sequence

1. RED batch: K204 (§11.1), K205/K205b/K205c (§11.2), K206
   (§11.3), the K200g arm (§11.4), the K202/K203 $-controls
   (§11.5) — each red verified by run; the sanctioned fixture
   edits (§11.6, §11.7) and prose items (§11.8, §11.9) ride
   the batch (§11.8 as its own documentation commit). Lane
   lessons: --release <= 17 in-test compiles, import AND
   @ApplicationScoped on every child, one-case-per-root for
   same-package shapes, filenames match public types,
   fixtures COMPILE standalone.
2. GREEN per fix with mutations M29-M33 (each red EXACTLY its
   named cells, each reverted; M32 extends M22's exactly-one
   accounting to the K200 arms), the §11.1 boundary probe and
   the §11.5 regex probe receipts (already RUN — both folded),
   the §11.1(a) `simpleObservesBlanked` one-line class-fix
   riding GREEN with its receipt-why note (no pin reds, the
   §5.11 discipline), and the §11.5 helper-javadoc receipt
   rewrite.
3. Gates: the full authoritative sequence through heavy-lift
   tickets — make adapter-coverage (JaCoCo floor), make
   adapter-test (zero failures), make java-lint (zero
   findings).
4. ONE adversarial implementation-review subagent pass (>90,
   full-tree sweep per AGENTS); fold actionable findings as
   RED/GREEN.
5. EVIDENCE_243_R9 commit + ONE push.
6. Inline receipts on the eight round-9 threads + the K203
   correction on 4907557144 (>=65s apart, presence VERIFIED
   before posting, one receipt per thread, pushed hashes only).
   The owner fires the @coderabbitai full review.

PLAN-REVIEW ROUND-9 RECORD (verdict REVISE-FIRST@84, eight
findings, all folded as REV 2; the fold probes RUN and
receipted above): finding 1 (BLOCKER, §11.3 REV 2) -> the
no-extends/no-implements + own-members-only lift design (the
inherited-member-type false-LIFT compiled and verified by run;
the pin control added to K206); finding 2 (§11.1 REV 2) -> the
class-sweep claim corrected (simpleObservesBlanked in-PR
one-line fix with the receipt-why no-pin note;
bareQuerySpelling + the keyword family to the §12 #246
ledger); finding 3 (§11.2/§11.9 REV 2) -> the single-type-vs-
single-static JLS citation corrected to the javac-verified
CONFLICT record (TYPE-vs-type probed exit 1; TYPE-vs-FIELD
probed to COEXIST — the namespace split, §11.3's own premise);
finding 4 -> the three-call-site count; finding 5 (§11.4 REV
2) -> the boundary probe RUN (nested/spaced generics, the
strip-then-split order; the empty `<>` receiver probed
ILLEGAL Java — no fixture shape); finding 6 (§11.5 REV 2) ->
the THREE receipted overmatches all closed/narrowed, the
helper javadoc receipts rewritten in GREEN; findings 7-8 ->
the asymmetry stated once (§11.2 REV 2), the holder residual
reworded (§11.3 REV 2 residuals (i)-(iii)).

CLOSURE-PASS RECORD (verdict CLOSED@92, REV 3 folds — four
one-liners, no design change): finding 1 -> §11.2 REV 3 (the
same-CU-namesake-beside-single-type-import citation corrected
to the COMPILE-CONFLICT record — probe-verified "already
defined in this compilation unit", the RESOLUTION-172
receipt's own class; the Inject transpose's skip is
illegal-input-only, never a legal-input fabrication); finding
2 -> §11.3 residual (iv) + §12 (the `$`-name collision —
top-level `Outer$Local` beside nested `Outer.Local`, both
rendering `other.Outer$Local`, findFirst position-dependent —
the selectedTypeFile cross-file receipt's positional sibling,
contrived, receipted); finding 3 -> §11.4 wording harmonized
(the STRIP handles empty `<>` by run; the receiver SHAPE is
illegal Java, probed exit 1); finding 4 -> the depth-aware
topLevelKeywordIndex header check pinned (the raw form
false-trips `class H<T extends Number>` into a needless,
decline-safe veto). All REV 2 folds independently verified by
the reviewer's own runs. PROCEED TO RED.

## 14. Round-10 queue (three Minor findings, head at triage f9abb17a; review 6335878405)

All three manifest on this PR's own machinery (the §11.3
namespace resolution, the receiver-drop parameter parser, the
K189/K189b fixture family) — all IN-PR. Each bot prompt is the
canonical fix spec.

### 14.1 Member-type ACCESSIBILITY in the static-import namespace
resolution (4917185116 — the accessibility half of the §11.3
class; K206 was the namespace half): if the holder declares a
PUBLIC FIELD and a PRIVATE member type both named Inject
(legal — different namespaces, JLS 6.4.2), a cross-package
`import static p.Holder.Inject;` imports the FIELD only (the
private type is not accessible, JLS 6.6) — the bot's standalone
Java 17 probe: @Inject still resolves to jakarta under the
wildcard; with a PUBLIC member annotation it resolves to the
holder's type. Our member-type check treats the private type as
importable and vetoes a genuine wildcard @Inject on both the
inherited and producer-backed paths (and removes producer-owner
evidence for a field named Produces).
FIX (the bot's spec + the house PRECEDENT): the member-type
bind check in holderMemberTypeCanBind gains the
isInheritedIntoPackage accessibility form
(InheritedSuperclassResolution:261-280, the K39/K40 precedent —
scanner.typeAnnotationBlock + hasModifier). COMPOSITION ORDER
(REV 2 — the plan review's finding 1, the same-file trap: the
precedent returns false for private UNCONDITIONALLY because
its K39/K40 context is always a DIFFERENT file, but a legal
same-CU self-import resolves through selectedTypeFile to the
importing file itself — copying the form verbatim would LIFT
the veto on a same-file private member javac actually binds,
the primary bug class): the SAME-FILE veto fires FIRST
(private is accessible inside its own top-level class,
fail-closed), THEN the private branch lifts (never accessible
cross-CU), then public/protected → veto (protected is the
uncertain-safe direction — a subclass CU could access), then
package-private → veto iff the importing file's package equals
the holder's, else LIFT. Unresolved holder → veto (unchanged).
The no-extends/no-implements and own-members-only conditions
are unchanged (implicit supertypes declare no Inject/Produces
member types — the inherited-accessible-type hole is closed,
probe-verified round 9).
RED cell K207 (two arms + four controls): (a) Inject —
other/Holder207 declaring `public static int Inject = 1;` and
`private @interface Inject { }` (compile-probed legal), base
with `import jakarta.inject.*;` + the static import + plain
@Inject field + bean child → 1 (pre-fix 0); (b) Produces — the
holder shape with `public static int Produces` + a private
`@interface Produces`, factory under the spaced wildcard + the
static import + simple @Produces + genuine @Inject → 1 (pre-fix
0). CONTROLS: a PUBLIC member type still vetoes (K202s/K203s
re-green); a SAME-PACKAGE package-private member type vetoes
(the holder in demo — the package conjunct's pin, 0 both
sides); a CROSS-PACKAGE package-private member type LIFTS
(REV 2 — the plan review's finding 2, the one open
four-outcome cell: holder in other with a package-private
`@interface Inject` and NO field — hmm, with no field the
import is unresolvable javac-side; the shape carries the
FIELD too (`public static int Inject` + a package-private
`@interface Inject`), so the import binds the field and the
genuine jakarta fact admits → 1, the package-equality code
path's own pin); a SAME-FILE self-import vetoes (REV 2 —
finding 1's composition pin: the base file itself declares the
holder with a private member type and self-imports it — 0 both
sides, the private branch must never see a same-file shape).
Mutation M35: kill the accessibility conjunct (treat every
member type as accessible) → K207 reds (both arms).

### 14.2 Tab-separated parameter names (4917185133 — the
false-DEFINITE edge): TextLayer19.parameters splits the type
from the name at the last ASCII SPACE only — a tab before the
name is not a separator, so `Child200g< T >\tthis` parses the
name as `>\tthis`, receiverDropped keeps the receiver, the
child key has arity 2, the sibling cap is skipped, and exact
selectors can assign DEFINITE. The same split SKIPS every
tab-separated parameter outright (`int\tx` → separator < 0 →
continue), corrupting textual arity everywhere.
FIX (the bot's spec, the shared parameters seam — the canonical
prompt names the parser itself): the separator index is
computed on a whitespace-NORMALIZED copy
(`cleaned.replaceAll("\\s", " ").lastIndexOf(' ')` —
length-preserving, so the type/name substring indexes on the
ORIGINAL stay aligned); every Java whitespace character now
separates type from name. CLASS SWEEP (three `lastIndexOf(' ')`
sites in main): (a) TextLayer19:186 — the fix site (its
modifier strip is already \\b-anchored and tab-safe); (b)
TextLayer02:83 parameterType — the SAME class (a tab parameter
mangles the extracted type, `Helper\th` → `Helperh`) reachable
through the javac-descriptor repair paths (JavacAnnotationAccess,
JavacOverloadBijection) — the SAME one-line normalization rides
the GREEN, AND (REV 2 — the plan review's finding 3) its
`replace("final ", "")` literal at :81 carries an ASCII SPACE
that never matches a tab: `final\tString\tx` would render
`finalString` even post-fix — the modifier strip becomes
whitespace-tolerant (`final\s+`) in the same change, and the
unit pin gains that arm; (c) MethodSymbol:49 — OUT of the
class: it parses SOOT SIGNATURES, machine-generated with no
whitespace — receipt only. BLAST RADIUS receipt (the shared
seam): no fixture in the tree separates a parameter's type
from its name with a tab (verified by search), so no green
relies on the mis-parse; the change only corrects
previously-skipped or mangled shapes. The M34 receipt names
every site whose behavior moves (the plan review's finding 6):
receiverDropped, declaredInitializerKeys, memberKeysByOwner,
receiverTolerantArity (InheritedInjectionKeys:1253 — the
`this`-name compare silently inherits the mis-parse pre-fix),
textSignatureKey, and the receiver-as-injection-point mint —
all consumers of the shared parameters seam.
RED cell K208: the tab-generic-receiver arm — Child200h<T>
declaring `init(demo.Child200h< T >\tthis, Helper200 helper)`
in a multi-type file against the arity-1 base → post-drop arity
1==1 caps the retention at POSSIBLE (pre-fix the receiver is
kept, the arity collision skips the cap, and the FALSE DEFINITE
ships — the bot's step-by-step). BORN-GREEN pin: a new unit cell
in JavacResolverAccuracyTest (parameterType's own test family)
asserting `parameterType("String\tx")` = "String" (pre-fix
"Stringx") and the TextLayer19 parse of `int\tx` — the direct
pins for the two parser sites. Mutation M34: revert the
normalization (both parser sites) → K208 reds and the unit pin
reds (M34's cell list: K208 + the unit cell).

### 14.3 K189's index assumption (4917185144 — the K189b
sibling, the round-9 §11.7 pattern): with
-Dflpath.java.symbolindex=false the absent advisory index
cannot record javacCompetitorQualifierDeclined, and K189's
UNRESOLVED interaction assertion cannot hold.
FIX (sanctioned edit): `Assumptions.assumeTrue(
JavacSourceSymbolIndex.enabled())` before K189's fixture is
created (the line-13653 / K189b pattern); the JVM property is
untouched; the flag-on assertions are unchanged.

## 15. Round-10 sequence

1. RED batch: K207 (§14.1), K208 + the unit pin (§14.2) — the
   run-observed reds are K207's Inject arm and K208 (each
   method's first-failing assertion); the kill-attributed arms
   (K207's Produces arm and the controls behind it, the
   born-green unit pin, the K202s/K203s re-greens) ride the
   M34/M35 kills — the round-9 receipt-why discipline, named
   per the plan review's finding 4; the §14.3 sanctioned edit
   rides the batch. The javadoc rewrites for
   staticImportShadowsSimpleName and holderMemberTypeCanBind
   (the round-9 "own member type → veto" reasoning that the
   accessibility conjunct changes) are FRONT-LOADED into the
   GREEN commit, never left to implrev (finding 5).
2. GREEN with mutations M34/M35 (each red EXACTLY its named
   cells, each reverted), boundary probes for the tab class
   (tab in type arguments, tab before name, CRLF) by run.
3. Gates: the full authoritative sequence (adapter-coverage →
   adapter-test → java-lint).
4. ONE adversarial implementation-review pass (>90); fold.
5. EVIDENCE_243_R10 + ONE push; receipts on the three threads
   (presence-checked, >=65s apart, pushed hashes only).

ROUND-10 PLAN-REVIEW RECORD (verdict REVISE-FIRST@88, six
findings, all folded as REV 2; no BLOCKER, no redesign):
finding 1 -> §14.1 REV 2 (the same-file-before-private
composition order pinned with its own control cell — the
K39/K40 precedent's unconditional-private is a DIFFERENT-file
context; a verbatim copy would false-ADMIT a same-file
self-import); finding 2 -> §14.1 REV 2 (the cross-package
package-private LIFT control — the one open four-outcome
cell); finding 3 -> §14.2 REV 2 (TextLayer02's
`replace("final ", "")` ASCII-space literal — the modifier
strip becomes `final\s+`-tolerant, the unit pin gains the arm);
finding 4 -> §15.1 REV 2 (run-observed vs kill-attributed arms
named); finding 5 -> §15.1 REV 2 (the javadoc rewrites
front-loaded into GREEN); finding 6 -> §14.2 REV 2 (the M34
receipt names every moving site, receiverTolerantArity
included). All three production designs verified sound by the
reviewer's own code reads and searches; PROCEED TO RED.
