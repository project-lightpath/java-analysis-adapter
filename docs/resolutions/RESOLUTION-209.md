# RESOLUTION-209 — values-seam completion review dispositions

Issue: project-lightpath/java-analysis-adapter#209 (slice 3 of the #197
umbrella). Branch openchamber/values-completion-209-jolly-nebula.
Commits: PLAN_209_01 (da1b908b), REVIEW_209_plan_01..06 (8c8217e1,
3c9e60a8, daede338, 8eb92c1c, 6a4b5ac8, 34f77991), RED_209_01
(736283b3), GREEN_209_01 (b94bb958), REVIEW_209_01 (164f343e),
REVIEW_209_02 (f6afd2b2), EVIDENCE_209_01 (this commit).

## What landed

- **Mirror-answer on provable conflicts (PLAN-202 §5-R3):** when the
  conflict mirror can provably yield the answer (value-bearing +
  usable render, + literals present for the Quarkus path kind), the
  seam answers from it through the same chain a clean site uses; the
  TRUE value (`prod`, the real condition string, `/real`) is
  recovered, the fabrication (`inner`) is dropped, no `values_*`
  abstention is constructed, and no values-side certainty cap fires.
  The slice-2 fail-close (empty + evidence + UNRESOLVED caps on both
  lanes) remains exactly for UNPROVABLE conflicts (value-less mirror —
  including the vacuous-`mirrorCovers` arms — unusable render,
  unextractable literals). The recovered nested-profile cell reaches
  DEFINITE on the TRUE value with an active binding row (the
  recovered-fact outcome); escape-spelled sites stay UNRESOLVED via
  the co-firing qualifier decline; the proxy lane stays UNRESOLVED via
  `profileSelectionUnknown`'s `rows.isEmpty()` arm (§5-R5 mechanism,
  named in the pin).
- **Route-values authority (PLAN-202 §5-R2):** provable conflicts
  mirror-answer on every route value kind (the fabricated `/inner`
  variants disappear); unprovable conflicts keep the textual re-guess
  MARKED — `Route` gains `JavacAbstentionEvidence valuesAbstention`
  and `JavacAbstentionEvidence` gains the VISIBILITY-ONLY
  `routeAttributes()` family (`javacRouteAbstention*` keys, code
  `route_values_mirror_unattributed`), merged first-present (class
  block before method block, the code's call order) into the route
  facts' evidence attributes. The route certainty ladder is untouched.
- **Riders (INFO deferrals from RESOLUTION-197/202):** the aggregated
  parameter-decline identity carries every declined parameter index
  (`owner#name(arity)[0,1]`; the member-level plain spelling is
  protective-only — discovery-escape-blindness boundary); the
  decline-authority test helpers use owner-exact ANCHORED matching
  (`callee().startsWith(owner + "#")` /
  `caller().contains(":" + owner + "#")`).

## Plan review rounds (findings folded into PLAN-209 §10a-§10f)

Seven rounds, 17 findings, convergence at round 7 (NO NEW ADDRESSABLE
FINDINGS). Highlights: the proxy-lane mechanism identified (round 1,
MAJOR — the spurious-cap contingency removed); the three empty-answer
route-drop arms enumerated with the clean-site-symmetry disposition
and RED cell 7b (round 1 MAJOR); value-bearing added to provability —
an empty render is vacuously usable, so the presence-gate arm would
have mirror-answered value-less mirrors (round 2 MAJOR); cell 7b moved
from the `${base}` family (no flag-on delta — the textual F8 guard
empties identically) to the discriminating empty-array family
(round 2 MAJOR); the rider's matcher respecified from literal equals
(round 4 MAJOR — the fact caller/callee shapes are prefixed/suffixed;
equals breaks all 12 call sites) to anchored matching; the cell-9
identity spelling corrected off the `<init>` mistake (round 5 MAJOR,
the RESOLUTION-197 deviation class); merge-order, manifestation
enumeration, green-at-RED disclosures, and execution-readiness closes
(rounds 2-6).

## Implementation review rounds

Round 1 (2 MINOR): the cell-7 textual residual was not pinned (only
non-empty) — pinned to exactly the flag-off union; a javadoc
misindentation. Commit hygiene verified (RED = tests/docs only,
GREEN = production only). Round 2 (2 MINOR): the round-1 re-indent
fold had left two spaces — completed; the seam's class-level contract
still described slice-2-only semantics — rewritten for the
provability split. Attack surfaces verified clean across both rounds:
no seam consumer outside route/bean/condition scanning, no
provability bypass, routeKey dedup value-identity safe under
per-annotation evidence variance, flag-off byte identity including the
rider's flag-state-agnostic spelling, no routeability gate-ordering
delta, no new `scan.diagnostics()` anywhere, frozen record untouched.
Round 3: NO NEW ADDRESSABLE FINDINGS (convergence).

## Recorded disclosures (INFO, no action)

- Method-block route evidence is ANNOTATION-SCOPED (computed per
  `routesForAnnotation`); PLAN-209 §3.2's "that method's routes" is
  the looser spelling — the code is the more precise reading
  (contamination is per annotation name) and the safe direction.
- The Spring class/method values questions are recomputed up to three
  times per site (pure, deterministic; the double-compute shape
  predates the slice).
- `JavacFrameworkAnnotationValues.valuesOutcome`'s method javadoc
  carries the slice-2 provenance wording without the #209 note the
  class contract received (not false — one revision behind).
- `JavacAbstentionEvidence`'s class javadoc has a near-duplicated
  opening paragraph (pre-existing, untouched here).
- Dead null-guard in `mirrorPathAnswer` (unreachable, single
  `orElseThrow` call site).

## Deliberate decisions recorded

- **The recovered-fact DEFINITE:** with an active binding row, a
  mirror-answered true profile value legitimately resolves the
  profile uncertainty (`profileSelectionUnknown` false on active
  rows) and `exactCandidateSelection` grants DEFINITE on the TRUE
  value — the umbrella's goal, not a fabrication. The slice-2 cap
  remains for unprovable conflicts only.
- **Unprovable route conflicts keep the textual union, MARKED, rather
  than failing closed:** a fail-closed empty on paths/http-methods
  drops routes with NO surviving fact to carry evidence (a silent
  skip, the defect class AGENTS forbids); a marked wrong-value fact is
  visible and route facts never carry DEFINITE. The known `/inner`
  fabrication now survives ONLY under render-unusable mirrors
  (PLAN-209 §5-R1), narrowed from all nested shapes.
- **Bean-side mirror-answer carries no provenance marker (R4):** the
  conflict disqualified the textual set, which was never part of the
  fact's evidence; the values ARE the visibility. The route side
  differs because facts are removed there.
- **PMD-forced extractions** (behavior-identical, in GREEN per the
  PLAN-202 precedent): `JavacFrameworkConditionValues` (the condition
  controller + per-name resolution) and `FrameworkRouteValues` (the
  class-level questions, evidence helpers, media/headers/params arms).

## CodeRabbit PR-review round (RED_209_02 / GREEN_209_02 / RED_209_03 / GREEN_209_03)

Four findings (CR-1 MAJOR, CR-2/3/4 MINOR), all triaged Engram-first,
consolidated in PLAN-209 §12, and reproduced red-first before fixing:

- **CR-1 (MAJOR)** — an unresolved CONSTANT renders as javac's
  `<error>` sentinel (quoted, so render usability ignores it) and the
  mirror-answer fabricated `profiles=[<error>]` (empirically observed
  at RED). Fixed in `mirrorAnswer`, then WIDENED by the follow-up
  adversarial review (F1, the AGENTS enumerate-all-manifestations
  rule): the same channel was open on the clean count==1 arms — the
  shared `mirrorReadable` gate now guards every arm that renders a
  mirror's arguments as an answer (an ordinary decline on the clean
  arms, unprovable on the conflict arms). Cross-seam residual PROBED
  and filed as issue #217 (the qualifier seam's `Qualifier:<error>`
  fabrication — pre-existing slice-1 behavior, out of scope here).
- **CR-2 (MINOR)** — the route-candidate dedup discarded a
  duplicate's abstention marker; fixed by the per-method routeKey-keyed
  merge (retained candidate keeps ID/certainty/symbols and gains the
  marker). The scope narrowing versus the old global `seen` set is
  documented (F3): the old silent drop on non-compiling source was
  itself an AGENTS silent-skip defect.
- **CR-3 (MINOR)** — the media evidence now follows the
  `overrideValues`-selected block; F2 closed the inverse edge (the
  method abstention kept unconditionally when its empty textual
  fallback under an unprovable conflict drove the class inheritance).
- **CR-4 (MINOR)** — two evidence slots (class-block, method-block)
  across the value kinds, the class slot winning when present.

The CR follow-up review (one round) verdict: the four findings valid
and fixed; F1's widening and F2 caught by the round itself; F3/F4
INFO disclosures folded (dedup-scope documentation; cells 7c/7d
strengthened to pin exact outcomes).

## Gates (superseded by the final receipts below)

GREEN_209_02 receipts: `make adapter-test` 1222 executions, zero
failures; `make java-lint` PASS; `make e2e-test` green;
`make adapter-coverage` floor met.

EVIDENCE final receipts (final HEAD 6d2a7c52, post CR-round): `make
adapter-test` 1224 + 1 + 213 executions, zero failures (the four CR
cells and the two F1/F2 cells added); `make java-lint` PASS (0
findings outside the reviewed baseline, measured under the
digest-verified Temurin 17.0.21.1); `make e2e-test` 86/86; `make
adapter-coverage` — JaCoCo `check@coverage-floor` met, bundle
line coverage 87.2451% against the 85.0 floor (no floor change
warranted). Changed-class line coverage: FrameworkRouteScanning
100.0%, FrameworkRouteValues 100.0%, JavacFrameworkAnnotationValues
91.3%, FrameworkInjectionScanning 99.4%, SourceMetadataScannerState
98.8%, BoundedFrameworkModelRouteFacts 98.3%,
JavacFrameworkConditionValues 88.9%, JavacAbstentionEvidence 88.1%
(the unexecuted lines are the NONE-guard arms of the attribute
families, the pre-existing pattern) — the ≥90% owner target met on
the route/seam core, with the two sub-90 classes carrying the
disclosed guard arms. The frozen record
`spike/results/javac-symbol-resolver-observation.json` is untouched;
its guard `JavacResolverAccuracyTest` ran green inside adapter-test.
No new `scan.diagnostics()` anywhere (scan-global blast radius: none
added); all evidence rides fact attributes.
