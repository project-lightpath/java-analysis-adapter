# RESOLUTION-267 — Registry-c: registration call-site rows

Issue #267 (carved from #262's close-out, PR #263 — RESOLUTION-262's
follow-up ledger, entry 2: `registration-call-site-surfaces`).
Plan: `docs/plans/PLAN-267.md` (PLAN_267_01..08 — the plan loop ran
EIGHT adversarial rounds: 0.84 pre-review → NEEDS-WORK 0.82 / 0.88 /
0.78 / 0.86 / 0.88 / 0.82 / 0.88 folds → round 8 READY-FOR-RED 0.95,
zero addressable findings).

## What landed (in TDD order)

**RED_267_01 (af3ccca6)** — the trust matrix, tests only, ZERO
production edits: `RegistrationCallSiteMatrixSupport` (the four
test-declared row specs + the fixture/assertion builders); three
generated harness classes (quartz-textual 17 cells, ServiceLoader 6,
Router DSL 18 — one class per mechanism, the pilot's
@TestFactory-parallelism discipline); the e2e `router-dsl` group (2
scenarios: servlet + reactive, the new `spring-webfn` context kind
carried by the three sanctioned harness touchpoints); the ledger
entry-2 status-assertion cell. RED receipt: 9 generated-cell failures
+ 2 e2e failures, all in the predicted classes — the quartz probes
empirically narrowed the JLS 6.5 variable family to exactly two
admit-direction gaps (axis 6 same-CU top-level namesake, axis 8b
lambda parameter; catch/for-each/resource were already covered by
the composite scope walk — better than predicted), and the Router
admit cells failed on absent facts (the FALSE_SILENCE surface).

**GREEN_267_01 (4af50578)** — `RegistrationCallSiteRegistry` (the
four rows, per-channel ceilings machine-checked: entrypoint rows
POSSIBLE — the #160 ladder; the provider-lane row DEFINITE — the
javac-bound uniqueness ladder preserved, never downgraded);
`RegistrationCallSiteTextualScanning` (QuartzRegistrarSiteScanning
DELETED — behavior identical, plus the two guard folds closing the
probed fabrication windows, both over-declines in the safe
direction); the row-driven javac compile pass in the resolver (the
ServiceLoader branch byte-identical; the Router arm in a sibling
RouterSiteCollector — javac-bound member correlation, the
source-provenance decline rule, the ROUTER_BEAN_RETURN gate);
`routerFacts` minting (one fact per handler member, the quartzFacts
grouping shape, the #160 ceiling-table row for
spring-router-function-registrations); the ledger entry-2 flip to
COVERED_ROWS with the consistency-test extension (row inventory +
ceiling machine-check); `docs/entry-surface-coverage.md` re-rendered.
PLUS a fail-closed defect fix the new invocation exposed: a corrupt
.jar classpath entry crashed javac's task.analyze with an
IllegalStateException-wrapped NPE — now caught and failed closed with
the javac_source_error diagnostic (probe receipt: the isolated repro
and the AnalysisContextLoaderTest regression).

**REFACTOR_267_01 (fcb18efa)** — the behavior-identical rename
JavacServiceLoaderSiteResolver → JavacRegistrationCallSiteResolver
with the sanctioned test-file repoints (name moves only).

**REVIEW_267_01..04 (10a691af, adce4f1b, 67afdcd2, 4afcd79f)** — four
adversarial implementation-review rounds, all findings folded:
the sibling-site MAJOR (the shared top-level-namesake and
lambda-parameter guards applied to the Quarkus.run arm, pinned by two
new FrameworkEntrypointFactsTest cells — the AGENTS maskStringLiterals
lesson enforced); the SL row/constant drift machine check; the
display-path fact id; the lookalike cell's pins-nothing defect (the
round-1 fold was ineffective; the round-2 rewrite mirrors the ADMIT
shape so ONLY the owner-FQN check is load-bearing); the 7b
wrong-return gate cell; the deterministic site ordering (the fact id
contractual, not hash-order); the ISE-catch breadth receipt; the
dedup of the sameFileTopLevelNamesake twin; the comment corrections.
Final verdict **IMPL-SOUND 0.90**.

## The boundary ledger (residuals, never fixed in-PR)

- Router lambda/Builder-DSL handler bindings — false-silence, pinned
  cells + **#275**.
- Classpath-origin handler members — false-silence, pinned cell +
  **#276**.
- The textual over-decline guards (top-level namesake, lambda
  parameter) — safe-direction supersets, **#277**.
- The annotation-identity family's top-level-namesake gap (the
  sibling-sweep residue, out of the registry-c charter) — **#281**.
- The on-demand-import receiver decline (the #264 boundary), the
  inherited site-key normalization asymmetry, and the general
  receiver × method surface beyond the four rows — receipted in
  PLAN-267 §7.

## Charter boundary receipts

The retirement scope held: the Quartz arm-A/B entry gate, the
jobNameMatches dialect matching, and the quartzFacts minting
(#266's registry-b boundary) are untouched; the provider-lane
ladder (isUnique:136-151 → certainty:157, callSiteBound) is
byte-identical; RouterFunction BEAN implementations stay #266's
(the hybrid-fit call recorded in both issues' terms — ledger entry
2 and the registry javadoc).

## Evidence (EVIDENCE_267 receipts)

- `make adapter-test`: zero failures — 1782 (default) + 1
  (large-archive) + 323 (sootup), on the final tree (run after every
  RED/GREEN/REFACTOR/REVIEW item; the counts grew with the added
  cells: 1778 → 1782).
- `make java-lint`: PASS — PMD new findings 0, CPD 0, on every run;
  one new production suppression
  (PMD.AvoidCatchingGenericException on the javac Trees.getPath
  defensive catch, the AdvisoryJavac* precedent) in the inventory
  (7 → 8).
- `make adapter-coverage`: PASS — jacoco `check@coverage-floor` "All
  coverage checks have been met" (the 85% floor; the 17 + sootup +
  java25 executions appending to the shared jacoco.exec).
- RED/GREEN receipts: 9 + 2 predicted RED failures; GREEN 52/52 +
  e2e 88/88; every review-fold round re-ran the full lane set.
- The follow-up issues #275/#276/#277/#281 are filed and referenced
  from the ledger entry and PLAN-267 §7.

## Deviation receipts (implementation-review findings, resolved)

- The textual adapter took the PRE-DECLARED PMD-fallback sibling
  placement directly, without a PMD force (the plan's primary form
  put it in the registry class): behavior-identical, the decision
  documented here per the plan's own fallback clause.
- The RED commit carried the plan's REFACTOR-repoint amendment
  (GeneratedServiceLoaderMatrixTest) — a benign, unannounced doc
  edit inside a tests-only commit.
