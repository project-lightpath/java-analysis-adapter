# PLAN-243-CR2 — The bot's round-2 production queue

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

MULTI-WITNESS RULE: a key rides the ladder iff AT LEAST ONE
child's retention was CERTAIN (absence or proven non-claim);
abstention-only contributions cap at POSSIBLE.

THREADING: the filter evaluates the three arms ONCE into a local
envelope (point + witness-claim-state), threading the boolean
through `InjectionParameterRequest` → `CertaintyRequest` exactly
like `activeTypeMatchDeclined` (the in-function precedent) — the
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
Inline replies on the five bot threads with receipts (the two
quick-wins already posted); the Major's reply carries the
investigation result.
