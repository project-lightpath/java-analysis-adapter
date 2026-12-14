# RESOLUTION-262 — The registry pilot: route-lane REST identity + machine-checkable entry-surface coverage

Issue #262 (charter + the injection-markers comment
issuecomment-7682242120 + the owner's REGISTRY AMENDMENT
issuecomment-7682764177, folded mid-flight). Plan:
`docs/plans/PLAN-262.md` (PLAN_262_01..10 — the plan loop ran EIGHT
adversarial rounds: round 1 NEEDS-WORK 0.86 [two MAJOR design defects
— the lookalike MIRROR adoption channel and the unmasked gate arms];
round 2 NEEDS-WORK 0.87 [seven folds, incl. a silently no-op'd fold
regression]; round 3 NEEDS-WORK 0.88 [the amendment's registry
re-plan reviewed: the 17-row split, the arm-isolation rule, the
inert-fields ruling]; rounds 4-7 residues 0.93/0.92/0.93/0.94; round
8 READY-FOR-RED 0.95, zero addressable findings).

## What landed (the amendment's pilot, in TDD order)

**COVER_262_01** — the machine-checkable coverage declaration first:
`EntrySurfaceCoverageLedger` (a STANDALONE production class, per the
LEDGER HOME ruling) with ten entries, all five fields enforced by a
compact constructor; the COVER-SAFE consistency test (five-field
well-formedness, unique names, status/direction vocabularies, the
pinned-miss citation cross-check); the three pin-the-miss cells
(K262m1 Quarkus inherited handler, K262m2 Spring inherited handler —
`Base` itself `@RestController` so the split is not vacuous, K262m3
nested-resource miss cross-referencing the JavaAnalysisAdapterTest
inline pin); `docs/entry-surface-coverage.md` as the human rendering.

**RED_262_01** — the mandatory trust mechanism: 117 dynamic cells
generated from the 17 test-declared row specs (5 harness classes ×
rows × 9 axes; ~116 in-JVM compilation fixtures by the careful count
6+7+7+28+42+26 + 1 bespoke PIN). RED receipt: Tests run 117,
Failures 57 — EXACTLY the predicted set, per class (class 13/4, verb
42/21, method-value 7/3, media 28/10, injection 27/19), with the
dual-channel RED claims verified (the lookalike mirror adopted AND
the textual fallback extracted).

**GREEN_262_01** — `AnnotationSurfaceRegistry` (the 17 rows: Path ×3
site forms, 7 verbs, media ×4, 3 injection markers; per-row rationale;
`gate`/`coAnnotations` declared MIGRATION-SCHEMA-ONLY with the
explicit inert marker; `ceiling` PER-KIND — routes POSSIBLE, injections DEFINITE —
  machine-checked; the CodeRabbit PR-#263 fold); the
engine adapters (two in the registry — the ALWAYS-MASK presence
channel and the raw-block canonical occurrence channel with the
verbatim-semantics `*FromArguments` fallbacks — plus the MIRROR
adapter in `JavacFrameworkAnnotationValues`: the set-parameterized
`uniqueMirror`, with the boolean form delegating to the MERGED Spring
resolver so the condition lane stays byte-identical); the Quarkus
site rewiring (FRS class gate/verb gate/method values/`:344`
presence/routeSymbols; FRV class paths + both media arms; the four
injection call sites with behavior-neutral owner hoists); the
generator re-pointed at the production registry (one source of
truth); the GREEN-stage consistency-test extension (row
well-formedness + the ceiling machine-check). GREEN receipt: 123/123
green.

**REFACTOR_262_01 / REVIEW_262_01-02** — three orphaned helpers
deleted (zero callers); deliverable-accuracy folds (ledger entry 2
split — Quartz-registrar/ServiceLoader ARE covered by legacy seams,
Router DSL is not; ledger entry 9's parity clause corrected — the
residual was CLOSED by the pilot; ledger entry 11 — the Quarkus
condition/profile lane; stale line cites; receipt integrity restored).

## The three sanctioned fixture normalizations (PLAN_262_10)

Preflight gaps found at GREEN, all incidental spellings, assertions
untouched: two JavacFrameworkAnnotationMigrationTest fixtures spelled
`@POST` bare (no stub, no import — an unresolved lookalike verb);
`quarkusInjectionParametersPreserveNamedQualifier` used
`import jakarta.inject.*` (the on-demand import the canonical family
deliberately declines, matrix row 1). Sweep receipt: these three are
the only such fixtures in the suite.

## The implementation review loop

Three adversarial rounds (fresh reviewers, Engram-grounded):
round 1 NEEDS-WORK 0.90 (zero BEHAVIORAL findings — plan alignment
exact, the full-tree simple-name sweep found zero new class-(c)
sites, the parity-change walk semantics-identical, the pins-nothing
audit clean across all 117 cells); rounds 2-3 receipt-accuracy
residues; round 3 **IMPL-SOUND 0.93, zero addressable findings**.

## Residuals (the boundary ledger — never fixed in-PR)

Carried by `EntrySurfaceCoverageLedger` (11 entries) and PLAN-262 §3,
each with direction-of-failure and issue links: the on-demand-import
family decline; whitespace-qualified spellings/imports (PLAN-250
§10.3); same-package-canonical files; the cross-file inherited
namesake (FLPATH-5124, ADMIT-direction); the E-add-1 unclosed-paren
masker leak (pinned by AnnotationMarkerPolicyTest; `hasInjectionAnnotation`
retains zero production callers, kept for its pins); the VALUE-nested
extraction leak (RESIDUAL_PINNED — the generated leak-pin axis makes
it fail loudly if ever silently closed; occurrences carry no
positions, the raw-slicing redesign is follow-up work); the Quarkus
condition/profile lane (a follow-up registry-row candidate); the
un-unified FES AnnotationMechanism schema; the pinned
inherited/nested handler misses (K262m1-3); cdiBean's documented
over-approximation (PLAN-84 §3.1, PLAN-167 6c). The pre-pilot
simple-name textual-parity read of the Quarkus value arms was CLOSED
by the pilot (ledger entry 9 records the closure).

## Evidence (EVIDENCE_262 receipts)

- `make adapter-test`: zero failures — 1725 (default, 1 skipped
  pre-existing) + 1 (large-archive) + 321 (sootup), on the folded
  tree (run twice at GREEN: the two fixture-normalization rounds and
  the final post-fold tree).
- `make java-lint`: PASS — final verdict "no findings outside the
  reviewed baseline"; PMD new findings 0 on every run (the lane's
  printed FAIL rows are the gate actor's own self-test lane).
- `make adapter-coverage`: PASS — jacoco `check@coverage-floor` "All
  coverage checks have been met" on the final tree (the 17-lane +
  sootup + JDK-25 java25 executions appending to the same
  jacoco.exec; 1725+1+321+14 all green under the agents; the three
  REFACTOR deletions removed 0%-covered lines from the denominator).
- Generated matrix receipts: RED 57 failures exactly as predicted;
  GREEN 123/123; every admit/pin count reconciles (canonical 17,
  javax 16, qualified 17, header-scope 4, leak-pin 6).
- Dedication: the plan loop's eight rounds, the implementation
  review's three rounds (IMPL-SOUND 0.93), and all lane receipts are
  recorded above and in the commit messages.

## The CodeRabbit PR-#263 round (dispositions with receipts)

Five actionable comments (1 Major + 4 Minor), all dispositioned:
- **E (media placement, MINOR)**: VALID — the method-row media cells
  probed the class arm; fixed with the placement-aware fixture
  builder (`mediaUsage`).
- **C (injection ceiling, MINOR)**: VALID — injection facts reach
  DEFINITE through exactBindingSelection/exactCandidateSelection
  (BoundedFrameworkModel certainty:516-518); the rows wrongly
  declared POSSIBLE. Per-kind ceilings landed.
- **D (independent inventory, MINOR)**: VALID — the consistency test
  now asserts the ledger covers an independent required-surface
  inventory exactly (a missing entry fails); round 2 added the
  registry-row counterpart (the exact 17 kind/simpleName identities,
  so a renamed or replaced row fails too).
- **A (qualifier residual, MINOR)**: VALID — promoted PLAN §3's
  family-audit receipt to machine-checked ledger entry 12 (a
  lookalike @Resource/@Named on an admitted injection point
  fabricates default-name qualifier evidence, TL19 + JFQF).
- **B (wildcard/unresolved identity, MAJOR)**: round 1 dispositioned
  the deferral; round 2 sharpened it with a valid correction — a
  wildcard-bound annotation is NOT error-typed when the framework is
  on the classpath, so the mirror-disarmed fallback mints the route
  at the WRONG path (a fabrication regression the diff introduced).
  Folded: the route_values_wildcard_ambiguous marker
  (visibility-only, the #209 channel) attaches to all six value arms
  when a declined simple spelling may bind canonically through an
  on-demand import; the generated wildcard-ambiguity-visibility axis
  pins it (RED receipt: exactly 5 marker failures pre-fix). The
  family-wide wildcard RESOLUTION remains a follow-up charter
  candidate; ledger entry 9 now records the residual's BOTH
  directions. Round 4: the RESOLUTION was attempted in-tree and
  REVERTED on empirical evidence — the full gate run surfaced four
  pre-existing contract pins it violates (the cross-file
  inherited-member and same-package shadow pins in
  SpringDataDelegationLadderTest, the listener-lane decline pins in
  FrameworkEntrypointFactsTest); flipping them would accept
  ADMIT-direction fabrications (the charter's primary bug class).
  Receipted in PLAN-262 §3. The owner's final direction: the
  TRUST-AND-MARK fold landed (follow-up #264 filed) — the route value
  arms trust the wildcard binding when the probe's in-file shadowing
  checks pass, the marker stays on every trusted value, the admission
  gates stay strict, and the four contract pins are untouched. The
  wrong-path window is closed for every case the fragment model can
  see; the residual narrows to the cross-file shadow (#264). Round 5
  (CodeRabbit): the trust probe had missed the IN-FILE namesake
  shadows — folded with the scope-aware checks (same-CU top-level
  namesake + the #246-B member guard, header/body scoped) and the
  import × declaration interaction cells; RED receipt: exactly 5
  fabrication failures pre-fix (the /api/not-a-route shape), GREEN
  132/132, gates green, the four contract pins untouched.

## Follow-up ledger (the registry's own future)

SPI super-type rows (servlets/websockets/gRPC/MessageListener/
RouterFunction/@ApplicationPath) and the general registration
call-site rows (registry-c) are the chartered follow-up SHAPES —
rows, never new scanners, per the owner's amendment. The Quarkus
condition/profile lane and the VALUE-nested raw-slicing redesign are
row/design candidates. The Spring route arm and the FES mechanism
registries migrate opportunistically (the amendment's migration
discipline).
