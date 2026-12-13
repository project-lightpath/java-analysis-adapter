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

## 2. The Major (4904313834): investigate, then disposition

Locate the DEFINITE promotion path (exactCandidateSelection /
DynamicCertaintyPolicy) empirically. Disposition per the ArC
receipts: an UNCLAIMED override = not overridden per
MethodOverrideKey (the K164 rule set) = the injection happens =
the retained fact is ArC-correct and rides the ladder like every
direct-scan fact (the item-1 plan's named-grade decision). IF a
reachable path marks a witness-retained point DEFINITE on
non-unique evidence, that is in-PR and gets a cap (the
witness-retained points cap at the arms' gate grade). The
corpus's every observed injection fact = POSSIBLE.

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
