# PLAN-243-CR2 — The bot's round-2 production queue

Head `ad9700cf`. Scope: the four remaining CodeRabbit round-2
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
   fact emits; the non-producer control still declines.

## 2. The Major (4904313834): pre-committed disposition (revised per the plan review)

The ladder is ARM-BLIND (the InjectionPoint carries no witness/
producer marker; the certainty function caps qualifier/profile/
shape/metadata/producer abstentions but nothing keyed on witness
retention), so a witness-retained point structurally CAN reach
exactCandidateSelection at DEFINITE — "every observed = POSSIBLE"
is corpus-coincidence, not a property. The plan review's
correction is ACCEPTED as the pre-committed criterion:

- The **retention-on-un-proven-claim** shape (the K163/K153c
  text-identity abstention: `identityProved` false → never
  claims → the base key stays witnessed) retains a base ArC may
  in fact suppress. This is the fabrication surface, NOT the
  proven-non-claim shape the first draft centered. THE CAP:
  any witness-retained point whose retention rested on an
  un-proven claim ABSTENTION caps at POSSIBLE — pre-committed,
  non-negotiable.
- The **claimed** shape (a proven identity claimed per the token
  rules) is suppressed — no fact, nothing to cap.
- The **proven NON-claim** (the claim RULES declined a proven
  identity: private, package-scoped, wrong visibility) = ArC not
  overridden = the retention is ArC-correct and rides the ladder
  like a direct fact.
- IMPLEMENTATION: arm provenance must be threaded through the
  filter into the certainty request (the observer channel's
  `QuarkusGateEvidence` flag precedent, PLAN-243:188-190; the
  named-grade decision's "Gate-verified" qualifier requires it —
  the cap is consistent with the item-1 decision, not an
  exception). The investigation still locates exactCandidateSelection
  empirically to confirm reachability, but the cap lands
  regardless: un-proven retentions never promote past POSSIBLE.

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

All fixes: adapter-test zero failures, java-lint zero new.
Inline replies on the five bot threads with receipts (the two
quick-wins already posted); the Major's reply carries the
investigation result.
