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
whose type matches the declaring type's simple name (JLS 8.10: the
non-inner receiver's name IS `this` — a formal parameter can never
be named `this`, a reserved literal):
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

## 5. Round-7 queue (the twelve bot findings + the R6 implementation-review folds)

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
(4907176330): `directCanonicalInjectAbsent` returns true on
`inheritedInjectNamesake` BEFORE the single-type arm, so a QUALIFIED
`@jakarta.inject.Inject` occurrence — unambiguous, canonical, immune
to any simple-name shadow per JLS 6.4.1 — is over-declined under an
inherited namesake.
FIX: the namesake conjunct applies only when the window's admitting
occurrence is the SIMPLE spelling; a qualified canonical occurrence
admits first (evaluate the qualified-canonical occurrence test
before the namesake gate; the single-type arm then handles the
qualified spelling — the arm already admits qualified spellings).
Decline-direction deviation today (lost fact), but the plan-review
must verify the qualified-admit-first form does not open the
foreign-qualified vector §5.1 closes (a QUALIFIED *canonical*
occurrence admits; a foreign-qualified one still declines).
RED cell K195: cross-file base extending a member-`@interface
Inject` namesake owner + `@jakarta.inject.Inject` field + witnessed
child — the fact is LOST pre-fix, admitted post-fix. CONTROLS: the
simple-spelling arm under the same namesake stays declined (K191i
re-green); the foreign-qualified spelling under the namesake stays
declined (K179 re-green).
Mutation M16: kill the qualified-admit-first ordering → K195 reds.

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

### 5.5 Whitespace-tolerant wildcard-import matching
(4907176335): `sourceWideWildcardInjectImport`'s regex requires the
compact `jakarta.inject.*` — `import jakarta . inject . *;` is
equivalent Java (JLS 7.5.2) and currently misses.
FIX: `jakarta\s*\.\s*inject\s*\.\s*\*` in the wildcard regex; the
single-type check (clause c) already tolerates the qualified-prefix
family — audit it for the same whitespace gap and fix if present
(the same commit).
RED cell K197: the K191 admit shape with the whitespace import —
LOST pre-fix, admitted post-fix. Mutation M19: revert the regex →
K197 reds.

### 5.6 The K191 member-namesake control (4907176363 + implrev-2,
pins-nothing class): the plan-promised member-`@interface Inject`
decline arm does not exist — no member-scope `@interface Inject`
fixture is in the tree — and the cell javadoc falsely claims it.
FIX: add the decline arm (wildcard import + same-file member
`@interface Inject` in the owner's enclosing body + plain
`@Inject` → 0 facts — the clause-(e)-member pin) and CORRECT the
javadoc. Mutation check: killing the wildcard leg's direct
`memberTypeShadowsImportFor` call must red the new arm.

### 5.7 The wildcard+single-type-import decline control (implrev-10,
pins-nothing class): no fixture combines
`import jakarta.inject.*;` with ANY single-type `Inject` import, so
killing `singleTypeInjectImportPresent` alone reds nothing.
FIX: add the decline arm (wildcard + `import other.Inject;` + plain
`@Inject` → 0 facts — the clause-(c) pin; foreign single-type
chosen so the single-type arm itself declines and the leg's clause
(c) is the only thing preventing the admit). Mutation check: kill
clause (c) → the arm reds.

### 5.8 The evidence walk's wildcard leg lacks the clause-(d)
same-package arbitration (implrev-3, the K191 clause-(d) class
transposed to Produces): `importsCdiProducer` admits on
`jakarta.enterprise.inject.*`; a same-package TOP-LEVEL
`@interface Produces` in another CU binds the simple spelling per
JLS 6.5.5, so a wildcard-imported producer child with a same-package
top-level Produces namesake enters `producerEvidenceOwners` — a
false inherited injection fact through the witness arm.
FIX: at the walk's own admit (the K190 placement discipline —
never the shared `cdiProducerAnnotation`), the wildcard path gains
the samePackageTypeName conjunct. RED cell K198: the transposed
K191(d) shape on Produces — pre-fix the false fact, post-fix 0;
the same-shape control with NO foreign namesake stays admitted.
Mutation M20: kill the conjunct → K198 reds.

### 5.9 `$`-aware simple names in the receiver drop
(4907176338 + implrev-7): `simpleNameOf` splits on `.` only, so a
static-nested owner `demo.Host$Kid` yields `Host$Kid` and a legal
`Kid this` receiver (JLS 8.10 — the non-inner form, bare simple
name, `this`-named) is NOT dropped at sites (ii)/(iv).
FIX: the simple name is the last segment after `.` OR `$`
(occurrence-level: ` Kid` matches `Host$Kid`), with the top-level
`Foo$Bar` counter-case receipted (a class literally named
`Foo$Bar` whose receiver is spelled `Bar this`? — NO: the receiver
must be spelled `Foo$Bar this` for a top-level class named
`Foo$Bar`... the plan review must verify the counter-case by JLS
8.10 reading and write the receipt; if a genuine ambiguity exists,
keep the `$`-split and receipt why the ambiguity is decline-safe
on the key-identity half).
RED cell K199: a static nested child `Host199.Kid` declaring
`init(Kid this, Helper199 h)` against the base's canonical
`init(Helper199 h)` — the pre-fix arity collision ships the false
DEFINITE; post-fix the drop caps at POSSIBLE. Mutation M21: revert
the split → K199 reds.

### 5.10 Site (iv)'s distinctive shape pinned (implrev-8): no
fixture puts a receiver on the BASE's own initializer — the exact
shape memberKeysByOwner's drop guards (the base-arity inflation
that skips the sibling cap); killing site (iv) alone reds nothing.
FIX: a control arm in the K188 family — a receiver-bearing BASE
initializer (`init(Base188b this, Helper188 h)`) whose post-drop
base arity must let the sibling cap fire (the cell asserts the cap
outcome, so killing the site-(iv) drop reds it). Pin cell, plus the
mutation check.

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

### 5.12 K174 compilable under the pinned JDK 17 (4907176361, the
K186/K155 lane-portability class): the bot's Corretto 17.0.21.1
rejected the reduced generic fixture. FIXTURE FIX: root-cause the
rejection by compiling the fixture with the pinned javac
(`--release 17`) and repair the shape (a COMPILABLE generic
overload — keep the one-parameter/two-commas hazard real);
verify the cell's certainty asserts still hold.

### 5.13 Pair193.java declares public abstract Base193
(4907176364, the K155 filename class, third occurrence):
the public type must match its compilation unit. FIXTURE FIX:
rename the fixture file to `demo/Base193.java` (the write()
target); verify K193 stays green.

### 5.14 K193 must exercise the owner-scoped bijection
(4907176368): removing `ownerScopedMethods` must go RED on the
cell — today the pin cannot fail. FIXTURE FIX: strengthen the cell
so the sibling's `(Integer)` overload is reachable through the
twin machinery in the owner-scoped form (the overload sits in a
sibling NESTED type; an unscoped declaration set renders the base
key inconsistently) — verify the ownerScopedMethods-kill mutation
reds the cell by run, then revert.

### 5.15 K189 must assert the PRODUCER ROW SURVIVED (4907176369):
a lone UNRESOLVED fact proves no selection. FIXTURE FIX: the cell
adds an assertion that the surviving fact IS the producer row
(the producer-evidence descriptor + the qualifier row are present
in the fact dump), not merely any UNRESOLVED fact.

### 5.16 K189 must assert the DECLINED COMPETITOR is recorded
(4907176370): the fact dump must carry the declined-qualifier
competitor record (javacCompetitorQualifierDeclined=true with the
competitor identity), proving the qualifier filter fired rather
than the competitor never existing. FIXTURE FIX: assertion on the
dump's competitor record.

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
PR's arms or fixtures. The implrev-12 sweep list is the round's
#246 addition (§5.19).

## 7. Round-7 sequence

1. RED batch: K194-K199 (§5.1-5.5, 5.8, 5.9) + the pin/mutation
   cells (§5.6, 5.7, 5.10, 5.11) + the fixture-strength cells
   (§5.12-5.16) — each red verified by run; prose items (§5.17-5.20)
   need no red-first cell (documentation commits ride the batch).
2. GREEN per fix with mutations M15-M21 (each red EXACTLY its named
   cell, each reverted; the pin cells' kills checked by run).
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
