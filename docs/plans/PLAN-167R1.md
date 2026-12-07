# PLAN-167R1 — CodeRabbit #176 round 1 remediation (fallback pin claim)

Status: reviewed r1 (4 findings, all addressed: the `quarkus-event-consumer`
modelRule recorded as unpinned-anywhere + follow-up candidate rather than
falsely credited to E14; the limitation sentence corrected to name L1 AND
Z1 as non-Quarkus; the #175 sentence scoped to the two anchor-rich
sidecars; the degradation's provenance re-cited to RESOLUTION-167) and
r2 (zero findings, verdict PLAN-SOUND). Implementation reviewed r1
(IMPLEMENTATION-SOUND, 2 NITs folded into this commit: this status line,
and the plan's FET line citations corrected to 321/71/2631).
Scope: PR #176 (branch `issue-167-scheduler-scenarios`), 1 MINOR finding.

## Finding (verified valid)

CodeRabbit on `docs/resolutions/RESOLUTION-167.md:93-97`: the
pin-strength degradations paragraph claims the degraded fields "all stay
pinned by the corresponding FactsTest cells in the adapter lane". That is
false for two fields:

- **K5** (`FrameworkEntrypointFactsTest:4933-4952`) asserts only the
  fact COUNT for `demo.ConcreteScheduled#tick` — nothing else.
- **Q6** (`FET:516-536`) asserts certainty, caller, and `modelRule`
  (`quarkus-scheduled-task`) — not `limitation`, not
  `registrationMetadataObserved`.
- The scheduler sidecars pin neither field; the emitted value of
  `registrationMetadataObserved` is always `"false"` for these arms
  (`BoundedFrameworkModelEntrypointFacts:242-245` — `metadataId` is
  non-null for every listener/scheduled emission), so changes to it or to
  `limitation` pass both lanes unnoticed.

## Disposition (probed against PLAN-167's intent)

PLAN-167's certainty-pin constraint pins every provenance-shape field the
sidecar schema can express; the RESOLUTION-167 pin-strength degradations
paragraph (added at implementation-review r1) documented
`registrationMetadataObserved` as a degradation only because the original
sidecars omitted it. The schema CAN express it (evidence attributes are a
free-form string map). Therefore:

1. **Add the `registrationMetadataObserved: "false"` pin** to the anchor
   (first) `expectedFacts` evidence entry of every scheduler sidecar in
   this PR that has `expectedFacts` — 7 files:
   `scheduled-static-raw-index`, `schedules-repeatable-container`,
   `scheduled-instance-bean-shapes`, `scheduled-abstract-bean-pairwise`,
   `scheduled-inner-member-bean-residual`, `abstract-token-boundary`,
   `abstract-token-boundary-observer`. The anchor-entry convention
   (richer attributes on the first entry only) is the accepted-nit
   pattern from implementation review r2; the attribute is also emitted
   on UNRESOLVED facts (same `metadataId` guard), so no entry type is
   excluded.
2. **Rewrite the degradations paragraph** in RESOLUTION-167 to state the
   per-field truth:
   - `modelRule`: not sidecar-expressible. Pinned adapter-lane for two of
     the three rules: Q6 asserts `quarkus-scheduled-task` (FET:533-535) and
     Q1 asserts `cdi-observer-method` (FET:321). The consume-event rule
     `quarkus-event-consumer` is asserted NOWHERE (E14 stops at
     certainty/caller/evidence-kind/mechanism) — unpinned in both lanes;
     recorded as a second follow-up candidate (a one-line `assertEquals`
     on E14, adapter lane).
   - `limitation`: not sidecar-expressible AND asserted by no current
     adapter-lane cell for these mechanisms (K5 is count-only, Q6 stops
     at modelRule; the only non-blank-limitation assertions — L1, the
     Spring Kafka listener cell, and Z1, the Spring Quartz cell — cover
     non-Quarkus mechanisms) — unpinned anywhere; recorded as a candidate
     follow-up (a non-blank-limitation assertion on a Quarkus cell).
   - `registrationMetadataObserved`: emitted `"false"` on every
     listener/scheduled fact (certainty-independent;
     `BoundedFrameworkModelEntrypointFacts:242-245`); NOW pinned on this
     PR's scheduler anchor entries. NO event-bus sidecar (merged #175)
     pins it — only `consume-event-bean` and `observes-bean` even pin
     `annotationMetadata` on their anchors — recorded as a follow-up
     candidate (out of this PR's diff scope; the files are merged
     content).
   - exact fact cardinality: K5/E18 pin counts adapter-lane; the
     @Schedules container sidecar degrades to ≥ 1 (noted in its sidecar).
3. **No fixture or behavior change**: sidecar JSON attribute additions
   and one documentation paragraph. The added pins must be confirmed
   green by `make e2e-test` (they match the always-emitted value, so a
   first-run green is expected; a failure would mean the emission
   changed and must be adjudicated, not unpinned).

## Gates

`make e2e-test` (58/0/0 expected), `make adapter-test` (≥ the recorded
floor), `make java-lint` (PASS). Then push to `issue-167-scheduler-scenarios`,
reply inline to the CodeRabbit thread with the commit-anchored receipt,
and report to the orchestration parent.

## Review protocol

Plan reviewed by a dispatched adversarial session (loop until no
addressable findings); implementation reviewed by a second dispatched
session (loop until clean); then gates, push, inline receipt.
