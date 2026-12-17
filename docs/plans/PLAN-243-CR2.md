# PLAN-243-CR2 — The bot's round-2 production queue

STATUS: PLAN-CLOSED at round-5 confidence 93 (PLAN-SOUND,
CLOSE-IT — the loop's rounds 1-5 receipts in RESOLUTION-243).
Implementation phase: RED cells first (the four §2 pins +
K169-K171, then fixes 1-4 + the cap + the threading; each
mutation + gates per AGENTS).


Triage head `ad9700cf`; this plan revs with the branch HEAD (currently 0603bf0b+). Scope: the four remaining CodeRabbit round-2
production findings + the Major's investigation + the internal
round-2 pinning cells. Full triage lives in the Engram record
(tag issue-243/continuation-plan) and RESOLUTION-243 § CodeRabbit
re-review round 2. Boundary rule (verbatim): "Findings on
pre-existing seams or on review-loop-added code outside THIS
issue's four items are #246 scope — reply with the issue link,
never fix in-PR." — NOTE: each finding below is a manifestation
OF the new admission paths on this PR's surfaces (the gates/arms
this issue introduced), so the R1F1 NEC rule makes them IN-PR.

## 1. The fixes (each: RED cell → minimal fix → mutation → gates)

1. **Direct-injection requirement** (bot 4904313845): the three
   point defenses mask annotation ARGS before the modifier check
   but never require a direct `@Inject` token to survive. FIX:
   `witnessPointDefensesDecline` additionally requires, for the
   masked declaration window, `hasModifier`-style presence of a
   direct `@Inject` (an occurrence outside blanked args). Cell
   K165: `@Wrap(@Inject) Helper h;` on both a nested owner
   (producer path) and an eligible-base context (witness path) —
   both decline; the direct control admits.
2. **Field-initializer window cap** (bot 4904313851):
   `maskedDeclarationWindow` for FIELD points caps at the first
   unmasked `=` after the point offset (instance fields'
   initializer identifiers like `Defaults.$static` no longer feed
   the modifier token scan; annotations' args already masked).
   Cell K166: `@Inject Helper h = Defaults.$static;` witnesses
   (both paths); the real `static` modifier control still
   declines.
3. **Producer-walk member-shadow** (bot 4904313839): the
   producer-evidence walk applies the memberTypeShadowsImport
   discipline (K133/K90 class) to the simple `@Produces`
   occurrence — a member-scope `@interface Produces` in the
   declaring type's enclosing chain rejects it. Cell K167:
   Outer declares `@interface Produces {}` + imports the real
   one; `Factory`'s simple-`@Produces` method never enters
   producerEvidenceOwners; the fully-qualified control admits.
4. **Producer-evidence witness children** (bot 4904313855): the
   witness child-evidence set gains `producerEvidenceOwners` (the
   ArC @Dependent receipt — an unscoped producer-declaring child
   IS a bean that harvests). Cell K168: producer-backed Child
   extends abstract Base with `@Inject` field — the inherited
   fact emits; the control child — also non-promoted and non-candidate-declared — still declines.

## 2. The Major (4904313834): pre-committed disposition (rev 3 — the claim-state carrier)

THE CARRIER (the plan-review round-2's required mechanism, one
mechanism for the whole partition): the claim-state is computed
WHERE BOTH SIDES ARE VISIBLE — `unclaimedMethodKeys`/
`claimedByChild` — and carried PER-KEY through the map value:
witnessed-CERTAIN vs witnessed-BY-ABSTENTION sets, plus the
never-claimed-by-ABSENCE classification. `witnessed()` reads the
boolean off the per-key classification (never off the point's own
key — the round-2 reviewer proved that shortcut SHIPS the exact
false-DEFINITE on the canonical-base/text-child shape: a
text-identity child of a canonical base can never claim, the key
retains, the point's key reads "proved," and the retention rides
the ladder un-capped, with NO existing green cell pinning the
injection channel's one-side shape).

THE PARTITION (four legs, complete):
1. Retention resting on an un-proven claim ABSTENTION (either
   side text) → cap POSSIBLE.
2. Proven identity CLAIMED per the token rules → suppressed; no
   fact, nothing to cap.
3. Proven identity, claim RULES declined (private,
   package-scoped, wrong-visibility) → ArC not overridden →
   rides the ladder as a direct fact.
4. ABSENCE retention — the child declares no same-name key at
   all — C7vu-'s own canonical shape, ArC's most certain case →
   rides the ladder. (The rev-2 partition omitted this leg; the
   round-2 review's correction.)

SIBLING-AGGREGATION RULE (within ONE child, over the same-name
child key set — the round-3 blocker's one sentence): a CLAIM
(proven-equal, token-compatible) DOMINATES everything; otherwise
ANY same-arity text sibling that is not itself provably-unequal
CAPS at abstention — abstention dominates rules-declines and
unequals (within ONE child absence cannot coexist with siblings:
absence IS the empty sibling set). ARITY DERIVATION (the round-4
blocker, pre-committed): arity on BOTH sides comes from METADATA
only — the point's `parameters().size()` threaded alongside the
key from `memberKeysByOwner` (where it is in hand), and the
child side's `SourceMetadata.parameters(...)` count — NEVER from
key-text comma counting: a text section renders
`Map<String,String>,` (one param, two commas) and the canonical
domain carries the same hazard, so comma-derived arity
fabricates a `init(Map<String,String>)` base against a raw-typed
override `init(Map)` as "arity differs" → no cap → CERTAIN where
ArC's descriptor-level key sees both erase to `init(Map;)V` →
suppressed → the fabricated DEFINITE that passes both named pins
and every K163-family cell. THE GENERIC/RAW COMPANION PROBE CELL
(a canonical generic-typed base + a raw-typed uncorrelated child
sibling) is mandatory alongside the three other pins (the single-sibling catcher, the mixed-sibling cell, K161-unequal). PIN CELL: the
mixed-sibling shape — a canonical package-private base +
cross-package bean child declaring a proven public override PLUS
an uncorrelated text same-arity sibling — must cap (the
single-sibling catcher alone does not pin this). The no-cap
legs: the arity-refinement leg is pinned by the companion cell;
the proved-unequal leg by K161; the private-rides-with-text-
sibling leg is an ACCEPTED unpinned residual (both misreadings
decline-safe, the round-4 reviewer's own verification).

MULTI-WITNESS RULE (across children and across same-named-base
file merges — `InheritedInjectionScanning`'s union-merge carries
the per-key classification with CERTAIN-dominance): a key rides
the ladder iff AT LEAST ONE child's retention was CERTAIN;
abstention-only contributions cap at POSSIBLE. CERTAIN kinds (the absence entry is base-canonical only —
a base-TEXT key retained by absence reads leg 1 first, the cap):
absence; proven non-claim (the rules-declines); proved-non-match
(UNEQUAL canonical domains — the genuine-overload leg, the
round-3 finding 2); private-token declines (the code's private
short-circuit fires first and identity is irrelevant when
private never overrides — the round-3 finding 4 winner = RIDE).
FIELD KEYS classify CERTAIN unconditionally (wholesale
witnessing never flows the claim machinery — the cap cannot fire
on the C7vu- shape itself). States: TWO certainty states
(CERTAIN, ABSTENTION-CAPPED); the reasons group into three
TAXONOMIC families — never-claimed, proven-retention,
unproven-abstention — while the four CERTAIN kinds enumerated
above stay the operative list (the count was descriptive).

THREADING: the filter evaluates the three arms ONCE into a local
envelope (point + witness-claim-state), threading the boolean
through `InjectionParameterRequest` → `CertaintyRequest` — NOTE: the
`activeTypeMatchDeclined` precedent is SHAPE-analogous but SHORTER (it
is computed inside `injectionFactsForParameter` and never threads the
request records); the witness state originates at the FILTER and must
thread BOTH records — a longer path than its precedent. The envelope's
classified state applies ONLY to points the witness arm admitted (the
cap's arm-scope); gate-admitted points that also carry a witness entry
pass their GATE grade — the witness arm alone carries the cap. The
`InjectionPoint` record is untouched (complete-by-design).
Re-evaluating `witnessed()` downstream is behaviorally identical
but doubles the defense/correlation work — do not.

RED PINS for the cap: the base-text shape (K163-family) AND the
canonical-base/text-child cell (the shortcut-catcher the round-2
review mandates — without it the cheap implementation passes all
existing cells while shipping the false DEFINITE).

The producer arm needs NO cap (proof-by-construction: admissions
are direct observations of the owner's own declaration — the
@Dependent receipt; no identity or claim decision anywhere), so
the cap's arm-scope is the witness arm alone.

## Fixes 1–4 spec corrections (folded per the plan review)

- **Fix 1**: the guard matches an `@Inject` occurrence (qualified-prefix
  tolerant, the TextLayer09 pattern), anchored at the `@` token —
  NOT a bare `\bInject\b` word (a type named `Inject` would
  false-pass). Brand disjunction recorded: upstream mint accepts
  `Inject|Autowired|Resource`; the new defense requires `@Inject` —
  ArC-correct, no green cell pins a non-`@Inject` point through
  the new arms (the sweep argument lands in the RED commit).
- **Fix 1 × Fix 2 pairwise**: the composed shape cell
  `@Wrap(@Inject) Helper h = Defaults.$static;` added (the
  `=`-capped window still runs the direct-token probe; pinned).
- **Fix 4**: the owner-keying parity contract stated — the
  witness loop's `typeName` and the producer set's
  `ownerTypeFor(...)` keyings must be compared for the nested
  child shapes in K168 (a divergence silently no-ops,
  decline-direction; the cell must pin the parity).
- **§4 gates**: `make java-lint` ZERO FINDINGS (the AGENTS
  wording), not "zero new".
- K169 gains the child's-own-fact control (the K164 pattern).
- Line 18's parenthetical reworded: the RAW mint reads group 1
  unmasked — the nested value reaches the presence check because
  NO mask exists there; the args-mask exists only in the defense
  window (which is why the defense must add the direct-token
  requirement).

## 3. Pinning cells (internal round-2 debts)

K169 cross-package public PUBLIC suppression (the empty-token
branch's pin — the unpinned/ unreceipted rule); K170 same-package
public child → package-private base claim; K171 the proof ×
package-branch composition (a K163-shaped cell with
package-private initializers).

## 4. Gates + reply map

All fixes: adapter-test zero failures across all executions, `make java-lint` ZERO FINDINGS (the AGENTS wording).
Inline replies on ALL NINE open bot threads with receipts (round-2's five + round-3's four; the two quick-wins already carry theirs); the Major's reply carries the investigation result. NAH — see the §5 footer for the definitive list.

## 5. Round-3 additions (the bot's third pass, folded per the triage)

1. **K149's private receipt** (4904627083): the cell's
   `privateField` declares no `private` modifier — the javadoc's
   private-included receipt claim is unpinned. FIXTURE FIX in
   the cell batch: `@Inject private Helper149 privateField;`
   with the package-private control retained.
2. **Producer-evidence nesting probe** (4904627079): the
   after-outer-declaration top-level `Factory` shape (no import
   reliance) gets a mandatory pin cell on the producer arm.
3. **Witness-arm anonymous parity** (4904627078): a mandatory
   pin cell that a REAL class named `unknown`'s members admit
   at their own positions while anonymous positions decline on
   the INHERITED path too (the defenses' scope gate should
   bite; the cell proves it).
4. **Canonical marker identity** (4904627074): EXTENDS Fix 1's
   spec — the direct-token check must be canonical-identity-
   verified (the memberTypeShadowsImport / canonicalAnnotation
   Occurrences seam's discipline, the same class as Fix 3): a
   same-simple-named foreign annotation (`@demo.Inject`) never
   admits through the new arms. Cell: the foreign-spelled
   injection on both arms declines; the canonical control
   admits.

REPAIR RECEIPT (16:46 bot Major 4905119128): the e71e9c97
closing edit accidentally replaced the whole document with its
status header (a python self-assignment bug — the "one-line
overwrite" class). This revision RESTORES the full rev-5 text
from 43e40e49 (the last intact 189-line state), re-applies the
two round-5 NIT fixes and the status header as a PREPEND, and
re-appends §5. The five-round review loop's verdict (93,
CLOSE-IT) applies to the restored content — the host history
preserves the accident verbatim (git show e71e9c97) and this
receipt names it; the e71e..17d8 lineage carried the gutted
7-line (+§5) file between the two commits.

CHAPTER CLOSE (the round-6 restoration gap, re-added): the
implementation order covers EVERY pin named in this document —
§2's four pins + K169-K171 + §5's four items (the K149 private
fixture fix; the post-outer producer-nesting pin; the
witness-arm anonymous-parity pin; the canonical marker-identity
cells) — then fixes 1-4 (the §5.4 marker gate folded into fix
1) + the §2 cap + the threading, each mutation + gates. The
receipts on push go to every open thread INLINE. §5.4's
implementation notes (the round-6 verification): the canonical
gate is WINDOW-IMPLEMENTABLE — the InjectionPoint carries
file+ownerType, so canonicalAnnotationOccurrences accepts the
masked window directly, and memberTypeShadowsImport takes
point.ownerType; the only threading detail is that
InheritedInjectionKeys must accept the SourceMetadataScanner
from its three consumers (the utility is scanner-less). The
§2 "producer arm needs NO cap" sentence refers to KEY/CLAIM
identity only — §5.4's marker defense applies to both arms.

## 6. Round-4 folds (the bot's fourth pass, on the 168d47d0 merge
lineage — the #247 merge of the #246 A-F seam-debt track;
all seven threads in-scope, each with its TDD receipt)

MERGE BASELINE: the owner's merge of main (168d47d0) brought
#247's seam rework INTO this branch mid-flight. Consequences
folded throughout: (a) cell numbers K165/K166/K167 are TAKEN
by #247 cells (k165AtomCannotSpanEmptyMethodBody,
k166StringAwareFieldScanner, k167BoundedArgumentAlternation) —
the fix cells renumber to K178 (fix 1), K180 (fix 2), K181
(fix1xfix2 composed), K182 (fix 3), K179 (§5.4 marker), with
K168-K176 kept as the plan names them (all free); (b) #247
shipped the owner-scoped canonicalAnnotationOccurrences(file,
ownerTypeName, block, simpleName, canonical, headerScoped) and
the scanner-less memberTypeShadowsImportFor(file, simpleName,
ownerTypeName) — fix 1's canonical gate uses them directly
(the §5.4 shadow discipline is INSIDE the helper; the pre-merge
note about threading a scanner through InheritedInjectionKeys
is SUPERSEDED — witnessPointDefensesDecline keeps its
point-only signature); (c) the anonymous owner marker is now
NON-COLLIDABLE (#246 item A) — K175 pins the witness arm's
decline directly (a real eligible base named `unknown` stays
admitted through the witness; an anonymous-body same-name
member never mints a second fact) instead of relying on the
dead 'unknown' collision; (d) the INJECT_FIELD re-split keeps
the trailing initializer terminator, which does NOT touch the
witness window's own end scan — fix 2 is still live.

1. **4905615059 (CRITICAL, compile gate)**:
   isProducerOnMaskedAnnotationBlock's two-arg
   cdiProducerAnnotation call (written against the pre-#247
   signature) no longer compiles against #247's
   (SourceFile, String ownerTypeName, String block) overload.
   FIX: pass scanner.ownerTypeFor(file, method) — the
   owner-aware call at the candidate walk's isProducer shows
   the pattern. This one-liner ALSO delivers bot 4904313839's
   substance: the owner-scoped overload embeds
   memberTypeShadowsImportFor(file, "Produces", ownerTypeName)
   (the #246 item B discipline), so the producer-EVIDENCE walk
   now honors the member shadow — fix 3 collapses INTO this
   fix and K182 becomes its pin cell (Outer declares member
   @interface Produces; the nested Factory's simple-@Produces
   method leaves the evidence set; the fully-qualified
   Qualified control admits). RED receipt: the CI compile
   failure the bot cites (adapter, java25, ServiceLoader,
   coverage lanes all blocked — verified broken at 168d47d0,
   compile-green with the fix by run); GREEN: K182 + full
   gates.
2. **4905615057 (perf)**: the defense remasks the WHOLE FILE
   per point (maskedDeclarationWindow builds the 3-pass chain
   inline, per point, at the map builder, the gate, and the
   lookup — quadratic on field count). FIX (REFACTOR-class,
   behavior-identical, under green tests): the window reads
   SourceMetadataScannerFileExtracts.of(file)
   .declarationMaskedSource() — the per-file CACHED lazy chain
   (structuralSource -> literals -> args, the SAME order the
   window chain pins; verify structuralSource == stripComments
   (raw) before landing; K132's invariants hold); and
   memberGatewayAllows' witnessDefensesDecline becomes a
   BooleanSupplier invoked ONLY inside the producer conjunct,
   ordered AFTER the cheap producerEvidenceOwners.contains
   (owner) test — BoundedFrameworkModel never evaluates the
   defense for Spring, constructor kinds, or gate-early-arm
   point shapes.
3. **4905615058 (lambda-final in the initializer)**: within
   fix 2's family — '@Inject Helper h = build((final String s)
   -> s);' must WITNESS (K180 gains this arm: today the window
   reads through the initializer and hasModifier sees the
   lambda's final — the failure is a LOST FACT, the decline-
   unsafe direction); the '=' cap ends the field window
   before the initializer. Control '@Inject final Helper h;'
   still declines.
4. **4905615063 (observer, base-only canonicalization)**: with
   the scoped abstract Base AND its scoped Child in ONE file
   (multi_type_file), Base's onEvt(@Observes String) retries
   through the strict path to CANONICAL while the comment-
   corrupted child override stays TEXT (comment_corrupted_
   parameters never triggers the multi_type_file retry) — the
   pre-#243 text-text suppression breaks and the base gains an
   EXTRA POSSIBLE fact. GUARD: same-file text-twin suppression
   — when the base key is canonical and the child declares the
   base method's TEXT twin (identical param text in the SAME
   compilation unit ⇒ identical JLS 6.4.1 name bindings), the
   base key is suppressed. NEVER cross-file (the bot's own
   warning: a same-spelled parameter can resolve to a
   different type in another CU — the K163 hazard). K153c is
   UNAFFECTED (its child lives in a different file than its
   base — the documented residual keeps its extra fact). Cell
   K183 (RED): Base183.java with both owners; the child
   override carries @Observes + the comment; assert 0 base
   facts, 1 child fact.
5. **4905615071 (K155 fixture validity)**: Both155.java
   declares public abstract class Base155 — the filename
   mismatch pollutes the overload-collision cell with a javac
   error. FIXTURE FIX: name the fixture Base155.java, keep
   Child155 in the same file (both owners take the multi-type
   path by construction), fix the single-type wording in the
   assertion message. (Sanctioned fixture edit, the K149
   precedent.)
6. **4905615075 (K159 pins nothing at the lookup)**: the
   string-twin point is never minted (the #247 string-aware
   field scanner masks literal contents before the matcher),
   so the lookup-defense claim is unpinned — removing the
   defense would leave every K159 assertion green. FIX: keep
   the end-to-end assertion AND add a FOCUSED lookup cell
   (unit-level, same package): hand-build the literal-offset
   InjectionPoint and the witness map for the same
   owner+member, assert the lookup declines the literal-offset
   point while the real-offset point admits — the CR-6
   defense pinned at the seam it guards.
7. **4905615078 (K151 veto not load-bearing)**:
   VetoedChild151 has no bean-defining annotation, so its
   rejection survives removal of the veto check. FIXTURE FIX:
   add @ApplicationScoped so @Vetoed is the ONLY rejection
   reason (kill the veto check and the cell goes red — the
   mutation the fixture owes).

The round-4 inline receipts join the §4 reply map (thread IDs
4905615057/58/59/63/71/75/78 — plus the digest's eighth r4
thread if a distinct one appears on the PR at reply time).

§ VI+ AMENDMENTS (the plan-re-verification round-3 folds,
verdict REVISE-FIRST@90 with exactly these revisions
outstanding; the reviewer's probe receipts carried):

A. **The #250 direct-marker closure (MAJOR — fixes §1.1's
   stale RED premise)**: the mint requires
   hasInjectionAnnotation(annotations) (InjectionMemberScanning:63)
   and that helper masks annotation args internally (TextLayer13
   ":225-228, the #250 E-add-1 receipt — a nested @Carrier(@Inject)
   VALUE no longer marks a field"), so '@Wrap(@Inject) Helper h;'
   NEVER MINTS a point on this tree: K178's Wrap arms and K181's
   fix-1 half are BORN-GREEN CONTROLS (the defense's args-masked
   window check still pins them), NOT RED cells. Fix 1's RED
   commit rests on K179 ALONE: the foreign @demo.Inject still
   mints (the WRAPP brand-blind regex, TextLayer09:26 @(?:[A-Za-z_
   ][\w.]*\.)?Inject\b reads the qualified spelling) and
   fabricates through BOTH new arms today. The same closure
   §6.6 already recorded for K159's string twin — this is that
   fold, one channel over.
B. **The $static arm is born-green (the #247 hasModifier
   boundary)**: the #247 hasModifier takes the javaIdentifierPart
   boundary (TextLayer12:249-262, its own 'T$static' receipt) —
   'Defaults.$static' no longer trips the modifier probe (probe
   re-verified), so 4904313851's literal shape is a BORN-GREEN
   CONTROL on this tree and the '=' cap's LIVE RED vector is
   exactly the lambda-final arm ('final' is the only modifier
   keyword legal in an expression initializer; probe verified:
   final preceded by '(' trips today). K180's RED fixture = the
   lambda arm; the $static shape stays as the control; both
   receipts go on the 4905615058 AND 4904313851 replies (the
   original finding 4904313851 was real on the pre-#247 tree —
   its fix family is what the '=' cap implements).
C. **The text-twin guard's placement is MANDATED**: the
   comparison lives INSIDE witnessedObserverSignatureKeys
   (InheritedObserverScanning:310-364) where the child file and
   the owner-scoped declared set are both in hand — the base
   keys are per-declaration (built per outer-loop (file,type))
   and union-merge only AFTER the witness call, so threading
   the BASE'S OWNING FILE plus a canonicalKey→textTwin map
   (built beside observesMethodSignatureKeys:208, where the
   base MethodInfo is in hand) makes the guard structurally
   same-CU. Implementing at the merge/lookup level instead
   would match cross-file twins — k153c catches the over-
   suppression (asserts the base KEEPS its fact) and K183 the
   no-op, but neither is to be discovered at GREEN time.
D. **The twin is single-sourced with the TEXT key builder**:
   a child method's parameters() is extracted over the
   declaration-masked source, so comment interiors are already
   blanked before the TEXT key build (the bot's premise
   verified) — the twin must be the EXACT TEXT branch of
   observerSignatureKey (:461-468: parameters(file,
   method.parameters()) types + '\s+' strip + '\u0000' +
   returnType), extracted into ONE shared helper used by the
   fallback AND the twin. A hand-rolled twin (raw substring,
   comment left in, missing return type) silently never
   matches.
E. **The guard's obscuring-namesake residual (recorded,
   not widened)**: intra-CU, a child-scope member/local
   namesake (the K125 mechanism) can rebind an identical
   spelling while the child's correlation abstains comment-
   corrupted — the twin matches, the bindings differ, and the
   base's genuine observer is over-suppressed (LOST-FACT
   direction; contrived; unpinned; every pinned obscuring cell
   is cross-file so no green cell can break). Recorded in the
   guard's javadoc; any widening is follow-up scope.
F. **848de039 verified; K182 arrives BORN-GREEN (sanctioned
   in §6.1) and owes its mutations**: the landed call is
   (file, scanner.ownerTypeFor(file, method), maskedBlock);
   the shadow fires for K182's shape by the verified
   positional schema (Factory's declaration inside Outer's
   span). The K182 batch carries the mutation receipts: kill
   the owner argument → K182 reds; k142/k143 keep the shared-
   helper and candidate-walk halves honest.
G. **Perf byte-equivalence verified (cite in the REFACTOR
   commit)**: structuralSource = stripComments at read time,
   offset-preserving; all three masks single-sourced;
   declarationMaskedSource() (literals BEFORE args, FileEx-
   tracts:144-156) equals the window's inline chain byte-for-
   byte on the same raw string; the cache revalidates raw
   equality per hit; the anchor probe is unchanged by
   construction. The BooleanSupplier laziness is verdict-
   identical (witnessPointDefensesDecline is pure, consulted
   only at the producer conjunct); reorder AFTER
   producerEvidenceOwners.contains(owner).
H. **Fixture fixes verified sound** (K151's veto becomes the
   single rejection reason with @ApplicationScoped; K155's
   rename is text-layer inert and removes the error-typed
   abstention confound while keeping the multi-type counting;
   K159's focused lookup cell is package-reachable —
   witnessed(), InjectionPoint, and the map are same-package).
   Fix 2's interplay is clean: pointVisibilityToken unaffected
   (no visibility keyword is legal after '='), the START walk
   unaffected (initializer braces sit after the anchor),
   in-args '=' masked before the cap reads it; the '/'-cap
   only RELAXES declines on brace-free initializer shapes.
