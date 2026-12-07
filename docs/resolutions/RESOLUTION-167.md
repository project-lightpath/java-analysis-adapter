# RESOLUTION-167 — Quarkus event-bus + scheduler e2e scenario groups

Issue: #167 (carved from #156, part 2 of 2; sequenced after #159/PR #169).
Branch: `issue-167-quarkus-scenarios`, rebased on main @ 24e143b.
Plan: `docs/plans/PLAN-167.md` (5 adversarial review rounds; r5 verdict
PLAN-SOUND). Review loop: r1 12 findings, r2 8, r3 5, r4 2 + 1 accepted
nit, r5 closing confirmation with zero addressable findings.

## PR split record

The change was first delivered as PR #173 (single PR, 158 files). That
PR exceeded CodeRabbit's 100-file review limit (free tier; org
subscription cancelled), and CodeRabbit coverage is required by the
owner, so the change is re-delivered as three stacked PRs with
identical tree content, split for reviewability:

1. `issue-167-harness-wiring` (base main): PLAN-167 + the four context
   kinds (count-neutral wiring).
2. `issue-167-event-bus-scenarios` (base on 1): the 17 event-bus
   scenarios (96 files).
3. `issue-167-scheduler-scenarios` (base on 2): the 9 scheduler
   scenarios + this resolution record (58 files).

The original branch `issue-167-quarkus-scenarios` remains the full-lane
record: its RED/GREEN/EVIDENCE/REVIEW commits and receipts (below)
apply verbatim to the union of the three stacked PRs — the split
re-partitions commits, not content.

## What landed

- **26 e2e scenarios** in two new groups riding the #153/#157 generalized
  harness (`E2eScenarioSuiteTest` directory discovery + orphan check +
  sidecar assertions):
  - `quarkus-event-bus` (17): ConsumeEvent on the Arc bean-class shapes
    (top-level, static-nested, multi-level, interface-nested, nested
    record, second top-level), unscoped auto-add-scope, the @Vetoed
    recorded residual (pinned as a visible over-approximation), @Observes
    bean/javax/record/static-nested (N3), Q5 unscoped-observer decline,
    Q9 lookalike-scope positive, the E18 same-method union, E38/E38d
    dual-class promotion, E15/E15b/E38e metadata-family separation
    (POSSIBLE vs UNRESOLVED/ABSTAINED per family), E16/E19 lookalike and
    cross-framework declines, the shape-gate decline matrix
    (interface/abstract/enum/inner/local, both mechanisms), the E17e
    static-token boundary pair, and the K16 inherited-@Observes decline
    (callee-less absence entry; reddens any attribution, per #172 being
    open).
  - `quarkus-scheduler` (9): static raw-index arm over every declared
    type (incl. JEP 395 statics in inner/local classes and the E24
    same-interface default/static pair), the Q10 @Schedules container,
    instance bean-arm shapes (concrete/record/interface-nested/unscoped),
    the K1 same-class pairwise pin, the K2/K13/E27/E22b decline matrix,
    the K10 tracked residual (still emits, pinned as-is), Q7/Q8-Quarkus
    lookalike + cross-framework declines, and the K14 token-boundary
    pair (scheduler + observer contexts over one fixture).
- **Four context kinds** wired additively into the harness:
  `quarkus-consume-event`, `quarkus-observer`, `quarkus-scheduler`,
  `quarkus-event-bus` (both listener families) — each mirroring
  `quarkusRestContext` with the corresponding OBSERVED
  `source_annotations` family. Three files touched; no sidecar schema
  change, no production code.
- **Certainty pins**: every `expectedFacts` entry pins certainty
  (POSSIBLE, or UNRESOLVED + status ABSTAINED on the family-separation
  legs), caller, callee, status, and evidence kind + mechanism (+ kind /
  annotationMetadata attributes on the anchor entries) — provenance
  shape, never snapshots.

## TDD record

- **RED_167** (fdfded2): fixture + sidecar tree only. All 26 new dynamic
  tests fail loudly at sidecar load (`unknown analysisContext kind`);
  the 32 pre-existing scenarios stay green (58 run, 26 errors, zero
  collateral — the focused e2e red receipt; the full `adapter-test` gate
  is not applicable at RED by construction, the same convention as
  RED_159/RED_94Q: the commit intentionally contains failing tests).
- **GREEN_167** (021b1e3): the four context kinds. `make e2e-test`:
  58 run, 0 failures, 0 errors — every pin matched the adapter's
  emission on the first run; no adjudication, no sidecar edits.
- **REFACTOR_167**: not needed — the support code mirrors an existing
  pattern verbatim; no restructuring was required under the green tests.
- **EVIDENCE_167** (eee63b1): full gates on the GREEN-state tree —
  `make adapter-test` total 1319 ≥ 1293 floor, `make java-lint` PASS —
  plus the resolution record (this file).

## Divergences and exclusions

- **E36/K9 excluded by construction**: both FactsTest cells use
  deliberately non-compilable Java (an `abstract` method in a concrete
  class) feeding the source scanner only; the e2e harness compiles
  fixtures, so the shape cannot ride this lane. Coverage stays in the
  adapter lane (`FrameworkEntrypointFactsTest`).
- **Pin-strength degradations** (per field, corrected per CodeRabbit #176
  round 1 — the former blanket "all stay pinned by the corresponding
  FactsTest cells" claim was false for two fields):
  - `modelRule`: not sidecar-expressible. Pinned adapter-lane for two of
    the three rules — Q6 asserts `quarkus-scheduled-task` and Q1 asserts
    `cdi-observer-method`. The consume-event rule
    `quarkus-event-consumer` is asserted nowhere (E14 stops at
    certainty/caller/evidence-kind/mechanism) — unpinned in both lanes;
    follow-up candidate: a one-line `assertEquals` on E14.
  - `limitation`: not sidecar-expressible AND asserted by no current
    adapter-lane cell for these mechanisms (K5 is fact-count-only, Q6
    stops at modelRule; the only non-blank-limitation assertions — L1,
    Spring Kafka, and Z1, Spring Quartz — cover non-Quarkus mechanisms).
    Unpinned anywhere; follow-up candidate: a non-blank-limitation
    assertion on a Quarkus cell.
  - `registrationMetadataObserved`: emitted `"false"` on every
    listener/scheduled fact (certainty-independent,
    `BoundedFrameworkModelEntrypointFacts:242-245`); pinned on the
    scheduler anchor evidence entries in this PR. NO event-bus sidecar
    (merged #175) pins it — only `consume-event-bean` and `observes-bean`
    even pin `annotationMetadata` on their anchors; follow-up candidate
    for those anchors.
  - exact fact cardinality: K5/E18 pin counts adapter-lane; the
    @Schedules container sidecar degrades to ≥ 1 (noted in its sidecar).
- **@Vetoed** (consume-event-vetoed-residual): NEW empirical
  characterization, not a green-cell lift — code-verified (zero `Vetoed`
  matches in `src/main`; the auto-add-scope arm keys on mechanism + Arc
  shape only) and confirmed empirically at GREEN (emits POSSIBLE, as the
  recorded residual predicts).
- **K16 decline**, not restoration: encoded per the issue's behavioral
  note because #172 was still open at start (verified on 2026-12-05).

## Evidence receipts

- Baseline `make e2e-test` (pre-change, main @ 24e143b): 32 run, green.
- RED `make e2e-test`: 58 run, 26 errors — all 26 the new unknown-kind
  failures, zero collateral failures.
- GREEN `make e2e-test`: 58 run, 0 failures, 0 errors.
- `make adapter-test`: recorded in the EVIDENCE_167 commit (count must
  be ≥ the 1293 floor; the 26 new dynamic tests raise the sootup-lane
  total — the floor is a minimum, `SurefireTestCounter.verifyLines`).
- `make java-lint`: recorded in the EVIDENCE_167 commit (zero findings).
- Fixture compile probe: all 26 scenario trees compile under
  `javac --release 17` (JEP 395 statics, enum/interface static methods,
  records, stub annotations with the members their arguments reference).

## Residuals (unchanged, tracked elsewhere)

- #172 (inherited-@Observes restoration) — the K16 decline is the pinned
  state until it lands; the callee-less absence entry reddens either
  attribution shape of a restoration.
- #159 items 2–5 (@Vetoed honored, enum-constant-body attribution,
  single-level co-annotation gates, re-probe triggers) and the K10
  non-static-member residual — pinned here as visible behavior, tracked
  there.
