# PLAN-243-CR3 — Round-6 production queue

STATUS: DRAFT v1 — triaged, pending the adversarial plan-review loop.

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
key (4906532061, MAJOR): the §2 metadata-arity and the
identity-domain KEY read the textual parameter list, which COUNTS a
receiver parameter (`init(Child this, Helper h)`) that javac/jandex
exclude — the child's true override key equals the base's
(receiver-free descriptor) and ArC SUPPRESSES the base initializer,
while our textual key renders (Child,Helper) → claim declines →
retention CERTAIN → the FALSE-DEFINITE the finding names. Only the
TEXT-fallback path is affected (the correlated domain is javac's
receiver-free list — correct by construction).
FIX (at the KEY-MACHINERY layer, never the shared parameters()
seam): a leading textual Parameter NAMED `this` whose type matches
the declaring type's simple name is a receiver (JLS 8.10: the
receiver name is `this` for non-inner classes — a formal parameter
can never be named `this`, a reserved literal; the inner-class
`ClassName` spelling stays a documented decline-safe residual — a
normal same-typed leading parameter can legally carry that name and
the textual layer cannot disambiguate) → drop it from the parameter
list BEFORE the key/arity in initializerMemberKey's TEXT arm and
declaredInitializerKeys. Arity comes from the post-drop list size
(the METADATA-ONLY pre-commit — the drop is part of the textual
extraction, never comma counting).
RED cell K188: single-type bean base init(Helper188 h); a bean
child (single-type, correlates) declaring `public void
init(Child188 this, Helper188 h)` — javac suppresses the base (the
finding's premise) but the pre-fix textual key retains at
CERTAIN/UI-grade; post-fix the child's key drops the receiver,
claims the base, suppresses. Control: a REAL two-parameter overload
init(Child188 c, Helper188 h) still does NOT claim (unequal
identity) and still caps NOTHING (different arity, boven).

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

### 1.4 The inherited-member shadow for producer evidence
(4906532044, Minor): the producer-EVIDENCE walk's simple @Produces
recognition consults the owner-scoped cdiProducerAnnotation whose
shadow guard is memberTypeShadowsImportFor — SAME-FILE member types
only; an INHERITED nested type named Produces (from a cross-file
superclass) shadows the canonical import per JLS 6.4.1/6.3 exactly
like the same-file case, and the repository already has the guard
arm (InheritedSuperclassResolution.inheritedMemberTypeShadowsImport
IncludingSelf — the QuartzJobRegistration precedent).
FIX: isProducerOnMaskedAnnotationBlock adds the inherited-member
check when the simple spelling is the admitting occurrence. RED
cell K190: cross-file Base declaring `public @interface Produces
{}` as a member + unscoped nested Factory (extends Base) with simple
@Produces + the canonical import — never enters the evidence set;
the parent's fully-qualified producer control admits.

### 1.5 The canonical direct-@Inject gate's WILDCARD leg
(4906532047, Minor Heavy — resolving the R5-routed residual, per
the bot's explicit decide request): a plain @Inject under
`import jakarta.inject.*;` declines at the new arms today. FIX
(the definite-admit form, resolving the arbitration risk the bot
names): admit the simple spelling when ALL of:
(a) an on-demand import of the CANONICAL package (jakarta.inject.*)
is present (the existing wildcard-import parse — cdiProducer's
wildcardCdiImporter precedent);
(b) NO single-type Import import exists (JLS: a single-type import
beats the wildcard — if present, the simple spelling binds to IT,
and the canonical-identity check at (a) alone would be wrong);
(c) NO type named Inject is declared in the file (top-level or in
the owner's proper-ancestor chain — the same-package/member shadow
wins over the wildcard per 6.4.1, the memberTypeShadowsImportFor
guard covers the owner's chain; the TOP-LEVEL declaration case gets
its own check — the E-add family's shape).
All three are cheap, decide-arbitration-closed, and the admit is
the ArC-truthful default (jakarta.inject.Inject is THE binding in
every (a)-(c)-clean file). RED cell K191: a scoped abstract bean
base importing jakarta.inject.* with plain @Inject fields, witnessed
through a bean child — pre-fix the facts are LOST (empty), post-fix
they admit. Control: the same file with a member @interface
jakarta-import-conflicting spelling still declines (the shadow
arm's pin), and the @other.Inject K179 pins stay.
The R5 javadoc residual paragraph is REPLACED by this fix's
receipt.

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
FIXTURE FIX: make the helpers generic — `static <T> T
build(java.util.function.Function<String, T> fn) { return null; }`
(read the field type from the lambda target) or cast — the
assignable form keeps the initializer tail the window-cap reads.
Verify K180/K181 stay green (the '=' cap arms unchanged).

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
   veriy each red by run; fixture fixes (§1.8-1.10) ride the batch.
2. GREEN per fix with mutations M8-M13 (each reds exactly its cell).
3. Gates: adapter-test (zero failures, all executions) + java-lint
   (zero findings); the K186-lane lesson: run the full
   adapter-coverage lane too (the --release discipline.
4. EVIDENCE append + push.
5. Inline receipts on all round-6 threads + the @coderabbitai full
   review re-request + the PR watch. Loop until the bot resolves.

## 4. Threats / verification asks for the plan review

- §1.2's name-based receiver detection: verify the JLS 8.10 claim
  (the `this` spelling IS the only legal non-inner receiver name —
  a formal parameter can never be `this`) and that the inner-class
  ClassName spelling's residual is receipted decline-safe.
- §1.5(b): verify NO existing single-type-import cell relies on the
  wildcard decline (the K250 family, K179, foreign-marker pins).
- §1.6: verify the child-side mirror does NOT widen cross-file (the
  K153c boundary must hold — K153c green is the pin).
- §1.7: verify the determinism argument (same function, same
  inputs) — if any nondeterminism exists (caching! the file-extracts
  cache? the bijection state?), escalate §1.7 to a FIX.
- §1.3: verify the reorder's blast radius (every goldens/greens
  that paired activeTypeMatchDeclined×producerSignature... they
  would have been UNRESOLVED-eligible — the stronger grade never
  breaks a EXPECTED-POSSIBLE green? It CAN — any existing cell
  asserting POSSIBLE on a point where producerSignatureMatchUnproven
  also fires would go red — search the suite in the plan review.)
- The full set: pairwise interactions with the K149-K186 family and
  the merged #260 canonical @Path policy (the gate now shares the
  canonicalAnnotationOccurrences seam with the K259a/b/c cells).
