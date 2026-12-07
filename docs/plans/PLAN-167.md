# PLAN-167 — E2E scenarios: Quarkus event-bus + scheduler groups (from #156, part 2 of 2)

Status: reviewed r1 (12 findings), r2 (8), r3 (5), r4 (2 minor + 1
accepted nit) — all addressed; r4 verdict: after these one-line edits
the plan is sound to implement. Round 5 is a closing confirmation.
Owner session: this worktree (`issue-167-quarkus-scenarios`), linked to issue #167.
Base: rebased on `origin/main` @ 24e143b (PR #169 merged; Makefile floor is now 1293).

## 0. Preflight record (what this plan is grounded in)

- **Engram unavailability, proven**: the session-level Code Mode catalog was
  searched for `engram`, `zvec`, `recall`, and semantic/exact-search tool
  families — zero Engram/zvec/Serena tools are registered; direct calls
  (`engram.recall`, `engram.search`, `zvec_grep.semantic/exact`,
  `serena.find_symbol`) all fail with `Unknown tool`;
  `list_mcp_resources`/`list_mcp_events` show the `engram` server configured
  but NOT connected, and no `engram`/`zvec` CLI binary exists on PATH.
  Substitution per instructions: built-in `read`/`grep`/`glob` (the dedicated
  grep tool works; shell `sed`/`grep` are blocked by the Engram-first gate).
- **Gate state**: PR #169 is merged on main (rebase landed clean; the
  anticipated Makefile floor conflict did not materialize — main's floor is
  1293, our branch had no divergent Makefile edit). `SurefireTestCounter`
  enforces a MINIMUM (`verifyLines`: total < baseline fails), so added
  scenarios can only raise the total — no floor bump needed unless tests are
  removed (none are; the lane is additive).
- **#172 state**: OPEN (Backlog, no activity as of 2026-12-05). Per the
  behavioral note on #167, the K16 decline (inherited-@Observes base does
  not emit) is encoded as a decline scenario, NOT its restoration.
- **Behavioral notes encoded** (from issue #167 comments):
  1. The Quarkus bean arm DECLINES abstract/enum + bean-defining annotation
     + instance @Scheduled/@Observes (`isArcBeanKindDeclaredType` from #159)
     — encoded as decline scenarios.
  2. K10 residual: non-static member class + @ApplicationScoped still
     EMITS — pinned as a documented over-approximation.
  3. K16 decline encoded (see above).
- **Harness read**: `E2eScenarioSuiteTest` (directory discovery under
  `/e2e/<group>/<scenario>/`, orphan check, sidecar assertions),
  `E2eFixtureSupport` (fixture copy → in-JVM javac compile at `--release 17`
  → AnalysisContext per context kind), `E2eScenarioSidecar` (allowlisted
  JSON schema; `expectedFacts` pin certainty/relationship/caller/callee/
  status/evidence kind+attributes; `expectedAbsent` = full absence or
  not-DEFINITE; sidecar must assert something).
- **Equivalence-class derivation**: scenarios are derived from the
  Quarkus-scan cells of `FrameworkEntrypointFactsTest` — Q1–Q10 (Q8's
  Quarkus leg only), E14–E24 including b/f variants, E25–E38e, K1–K16,
  and the observer nesting cells N3/N4 — not enumerated ad hoc. Out of
  #167 scope (Spring-arm cells, covered by the #159 lane and its own
  cells): E20, E26, E30, E39, E40, K7, K7b, and Q8's Spring leg; also
  out of scope because they are different mechanisms: the Quarkus
  main/runner cells (FET:717-866) and the Quartz Z-cells.
  Cell → scenario mapping is in §3.

## 1. Goal

Encode the Quarkus event-bus (@ConsumeEvent/@Observes) and scheduler
(@Scheduled) behavior as e2e scenario directories riding the #153/#157
generalized harness, pinning certainty, relationship, and evidence
provenance shape (rule, caller, evidence kind, mechanism attribute) — never
snapshots. Additive lane; `make e2e-test` green; `make adapter-test` count
not reduced.

## 2. Design decisions

### 2.1 New context kinds in `E2eFixtureSupport` (+ sidecar allowlist + runner switch)

The Quarkus entrypoint scans are gated on framework-metadata families the
existing e2e kinds do not declare. Add four kinds, each mirroring
`quarkusRestContext` exactly (QUARKUS / 3.40.1 / production scope /
`source_annotations` OBSERVED at `src/main/java`):

| kind | metadata families | serves |
|---|---|---|
| `quarkus-consume-event` | `quarkus-consume-event-annotations` | ConsumeEvent scenarios, family-separation consume-only leg |
| `quarkus-observer` | `quarkus-cdi-observer-annotations` | @Observes scenarios, family-separation observer-only leg, K16 |
| `quarkus-scheduler` | `quarkus-scheduler-annotations` | all @Scheduled scenarios |
| `quarkus-event-bus` | both listener families | union / dual-class / lookalike+cross-framework scenarios |

Wiring (3 files, additive): `E2eFixtureSupport.quarkusConsumeEventContext`
/ `quarkusObserverContext` / `quarkusSchedulerContext` /
`quarkusEventBusContext`; the four kind strings added to
`E2eScenarioSidecar.KNOWN_CONTEXT_KINDS`; four `case` arms in
`E2eScenarioSuiteTest.runScenario`'s context switch. No change to the
sidecar JSON schema itself.

### 2.2 Fixture stubs

E2e fixtures are COMPILED (javac, `--release 17`), so every canonical-FQN
annotation a fixture references must exist as a fixture-declared stub
(same precedent as `framework-entrypoint`'s `jakarta/ws/rs/POST.java`):

- `jakarta/enterprise/context/ApplicationScoped.java` (no members)
- `jakarta/enterprise/event/Observes.java` (parameter target; member
  `TransactionPhase during() default TransactionPhase.IN_PROGRESS;` — the
  real CDI signature, required by scenario 5's Q2 leg)
- `jakarta/enterprise/event/TransactionPhase.java` (enum with `IN_PROGRESS`;
  scenario 5's Q2 leg — FET:327-345 — compiles only with it)
- `jakarta/enterprise/inject/Vetoed.java` (vetoed scenario only)
- `jakarta/annotation/security/RolesAllowed.java` (K14 scenario only)
- `io/quarkus/vertx/ConsumeEvent.java` (`String value() default "";`)
- `io/quarkus/scheduler/Scheduled.java` (`String every() default "";`)
- `io/quarkus/scheduler/Schedules.java` (repeatable container,
  `Scheduled[] value();` — Q10 scenario)
- `javax/enterprise/context/ApplicationScoped.java` +
  `javax/enterprise/event/Observes.java` (javax-spelling scenario only)
- lookalike scenarios declare their own `demo.ConsumeEvent` /
  `demo.Observes` / `demo.Scheduled` / `demo.ApplicationScoped` (the Q9
  lookalike-scope stub, no members) /
  `io.awspring.cloud.sqs.annotation.SqsListener` and
  `org.springframework.scheduling.annotation.Scheduled` (the Q8
  cross-framework canonical-decline stubs) — compilable, wrong package
  or user package by design.

Stub annotations carry `@Target`/`@Retention(RUNTIME)` sufficient for
javac at the used sites (method, parameter, type as needed), and declare
the members their fixtures' arguments reference (e.g. the Spring-canonical
`@Scheduled` stub needs `long fixedRate()`, `@SqsListener` needs
`String value()`, `@RolesAllowed` needs `String[] value()`, the demo
lookalikes need `String value()`/`String every()`).

### 2.3 Scenario granularity and the non-compilable-cell exclusion

One scenario per equivalence-class cluster, with same-fixture pairwise
pins where the FactsTest cell is itself pairwise (K1's static sibling,
E17e's boundary pair, E24's same-interface default/static pair). Two
FactsTest cells are EXCLUDED from e2e by construction and stay covered in
the adapter lane: **E36 and K9** (concrete class with an `abstract`
method body — deliberately non-compilable Java feeding the source scanner
only; the e2e harness compiles fixtures, so the shape cannot ride this
lane). That exclusion — and only it — is recorded here and in the
resolution document; no sidecar note is added for it.

### 2.4 Diagnostics

No scenario in this plan expects scan diagnostics (all are entrypoint
fact emissions/absences), so the scan-global isolation rule needs no
dedicated diagnostic lane. If implementation surfaces a
diagnostic-emitting cell, it gets its own isolated scenario directory.

## 3. Scenario matrix (group → scenario → source cells → pinned behavior)

### Group `quarkus-event-bus` (new directory under `src/test/resources/e2e/`)

| # | scenario | cells | fixture shape (all `demo` pkg) | pinned |
|---|---|---|---|---|
| 1 | `consume-event-bean` | E14 | `@ApplicationScoped` top-level + `@ConsumeEvent("orders")` instance method | POSSIBLE; caller `Quarkus Vert.x event bus`; evidence kind `listener_annotation`, mechanism `ConsumeEvent` |
| 2 | `consume-event-arc-shapes` | E17c, E17f, E31, E29, E28 | static-nested, multi-level static-nested, interface-nested class, nested record, second top-level class — each with `@ConsumeEvent` | five facts, all POSSIBLE |
| 3 | `consume-event-unscoped` | E17 | plain (unscoped) class + `@ConsumeEvent` | POSSIBLE (auto-add-scope) |
| 4 | `consume-event-vetoed-residual` | #94/#159 residual | unscoped class + `@Vetoed` + `@ConsumeEvent` | STILL POSSIBLE — documented over-approximation (transformer adds scope, Arc honors veto; recorded residual, note in matrixProvenance). Code-verified, not test-verified: no `@Vetoed`/`jakarta.enterprise.inject.Vetoed` token exists anywhere in `src/main` (grep: zero matches), and the unscoped @ConsumeEvent auto-add-scope arm (E17, green) keys on the mechanism + Arc shape only — so the veto cannot change the emission. NEW empirical characterization (no FactsTest cell pins it); flagged in §7 |
| 5 | `observes-bean` | Q1, Q2, K8 (subsumed: same shape as Q1), K11, N3 | `@ApplicationScoped` class with `@Observes` (one with `during=` argument), an `@ApplicationScoped` record with `@Observes` (K11 closes the record-kind-through-Gate.BEAN cell), and a static-nested `@ApplicationScoped` class with `@Observes` (N3) | POSSIBLE; caller `CDI event dispatcher`; evidence kind `observer_parameter_annotation`, mechanism `Observes` |
| 6 | `observes-javax-spelling` | Q4 | javax-spelled `@ApplicationScoped` + `@Observes` | POSSIBLE |
| 6b | `observes-unscoped-decline` | Q5 | plain (unscoped) class + `@Observes` only — the contrast cell to scenario 8's auto-add-scope promotion | full absence (no auto-add-scope evidence without a @ConsumeEvent trigger — the adapter builds auto-add-scope bean evidence solely from `consumeEventAutoAddScopeTypes`, keyed on `io.quarkus.vertx.ConsumeEvent` (FrameworkEntrypointScanning.java:455-472); it models no @Scheduled-driven observer promotion, an unclosed residual) |
| 6c | `observes-lookalike-scope` | Q9 | `demo.ApplicationScoped` lookalike scope + canonical `@Observes` | POSSIBLE — lookalike *scope* does not block the canonical mechanism (characterized over-approximation) |
| 7 | `union-same-method` | E18 | one method, `@ConsumeEvent` + `@Observes` param, scoped class, both families | TWO facts for the same callee, both POSSIBLE |
| 8 | `dual-unscoped-class` | E38, E38d | unscoped class (and an interface-nested class) each with a `@ConsumeEvent` method AND an `@Observes` method | all four facts POSSIBLE — auto-add-scope promotes the whole class: the observer is a real root |
| 9 | `family-separation-observer-only` | E15, E38e leg 1 | dual-unscoped fixture, observer metadata only | `#onObserve` POSSIBLE, `#onConsume` UNRESOLVED. Shape merge note: E15/E15b use a @ApplicationScoped-class fixture while E38e uses the dual-unscoped shape; the UNRESOLVED outcome is orthogonal to bean evidence (family separation keys only on the metadata-family declaration), so the E38e shape subsumes E15/E15b — both legs stay pinned by the unscoped fixture |
| 10 | `family-separation-consume-only` | E15b, E38e leg 2 | dual-unscoped fixture, consume-event metadata only | `#onConsume` POSSIBLE, `#onObserve` UNRESOLVED (same subsumption note as scenario 9) |
| 11 | `consume-event-lookalikes` | E16, E19 | `demo.ConsumeEvent` lookalike; `@SqsListener` (aws stub) under Quarkus | both absent (full absence) |
| 12 | `consume-event-declined-shapes` | E23, E32, E35, E17b, E17d, E38b, E38c | interface, abstract (dual), enum (dual), local, non-static inner (dual) | all absent. Kind `quarkus-event-bus` (mirrors E38b/E38c's both-families metadata); the single-mechanism legs then rely on the metadata-independent shape gate (`FrameworkEntrypointScanning.entrypointMethods` — collection is shape-gated, metadata only sets certainty) |
| 13 | `observes-declined-shapes` | E25, K3, K4, Q3, N4 | bean-annotated interface, abstract bean, enum bean, `demo.Observes` lookalike, `@ApplicationScoped` method-local class with `@Observes` (N4) | all absent |
| 14 | `nesting-boundary-static-token` | E17e | `@SuppressWarnings("static access")` static-nested (emits) + `@SuppressWarnings("static-method")` non-static nested (absent) in ONE fixture | pairwise: emit + absence |
| 15 | `inherited-observer-decline` | K16 (#172 open) | abstract `@ApplicationScoped` base with `@Observes` + concrete `@ApplicationScoped` subclass | expectedAbsent with `relationshipType` ONLY (callee omitted — the sidecar's exact-callee matching cannot express the `endsWith` reddening; a callee-less absence entry matches any attribution, which is exactly the K16 reddening property) |

### Group `quarkus-scheduler` (new directory)

| # | scenario | cells | fixture shape | pinned |
|---|---|---|---|---|
| 16 | `scheduled-static-raw-index` | E22, E21b, K6, K12, E24 (both legs), E34, E37 | static `@Scheduled` on: plain class, `@ApplicationScoped` bean, abstract bean, enum, interface static method, inner-member class (J17 statics), local class (J17 statics). The E24 interface ALSO carries the `default` instance method, and its absence is pinned in THIS sidecar (same-fixture pairwise, per E17e precedent) | static legs all POSSIBLE; interface default-method absent |
| 16b | `schedules-repeatable-container` | Q10 | `@Schedules({@Scheduled, @Scheduled})` on one bean method | exactly ONE fact (container parity), POSSIBLE |
| 17 | `scheduled-instance-bean-shapes` | K5, K15, E33, E21, Q6 | instance `@Scheduled` on: concrete bean, record bean, interface-nested class, unscoped plain class | all POSSIBLE; caller `Quarkus scheduler` |
| 18 | `scheduled-abstract-bean-pairwise` | K1 | ONE abstract `@ApplicationScoped` class: instance `@Scheduled` + static `@Scheduled` sibling; plus abstract static-nested class pair | instance methods absent; static siblings POSSIBLE (same-class pairwise pin) |
| 19 | `scheduled-bean-arm-declines` | K2, K13, E27, E22b | enum bean instance, local bean instance (`@ApplicationScoped` local — `isLocalType` filter path), non-static inner (unscoped) instance, local class in an UNSCOPED outer with instance `@Scheduled` (E22b — the annotation-check decline path, distinct from K13 per FET:5151-5154) | all absent |
| 20 | `scheduled-inner-member-bean-residual` | K10 | non-static member class + `@ApplicationScoped` + instance `@Scheduled` | STILL POSSIBLE — tracked residual (#159 sibling), matrixProvenance note |
| 21 | `scheduled-lookalike-and-cross-framework` | Q7, Q8 (Quarkus leg) | `demo.Scheduled` lookalike on a bean; canonical Spring `org.springframework.scheduling.annotation.Scheduled` spelling on a bean under the Quarkus scan (Q8's Quarkus leg; the Spring leg is out of #167 scope — covered by the #159 lane's Spring cells) | both absent |
| 22 | `abstract-token-boundary` | K14 (scheduler half) | concrete bean, `@RolesAllowed("abstract")` + javadoc containing "abstract" + instance `@Scheduled` | `#tick` POSSIBLE. matrixProvenance notes the expected cross-family side-fact: the same fixture's `@Observes` method is collected and emitted UNRESOLVED under the scheduler kind (E15 mechanism — family unobserved); no absence entry may be added for it |
| 23 | `abstract-token-boundary-observer` | K14 (observer half; same fixture, second context) | same fixture as #22 under observer kind with an `@Observes` method | `#onEvent` POSSIBLE. matrixProvenance notes the mirror side-fact: `#tick` is emitted UNRESOLVED under the observer kind |

Notes:
- Scenario pairs sharing one fixture shape (9/10, 22/23) mirror the
  #153 paired-legs precedent (same source, different context), each its
  own scenario directory (the runner copies per directory, so fixtures
  are duplicated on disk — accepted for schema simplicity).
- Certainty pins: every `expectedFacts` entry pins `certainty` (POSSIBLE
  or UNRESOLVED per family), `caller`, and at least one evidence entry
  pinning `kind` + `attributes.mechanism` (provenance shape), matching
  the FactsTest cell's assertion strength. Scheduler scenarios pin
  evidence kind `scheduling_annotation` + mechanism `Scheduled`
  (code-verified: `BoundedFrameworkModelEntrypointFacts.java:119` emits
  `scheduling_annotation` for every Quarkus scheduled fact; the mechanism
  attribute is set by the shared evidence builder). UNRESOLVED
  family-separation facts additionally pin `status` ABSTAINED —
  `SemanticCallFacts.Fact.framework` maps UNRESOLVED → ABSTAINED
  (SemanticCallFacts.java:233), never EMITTED; EMITTED is pinned only on
  POSSIBLE facts.
- Pin-strength caveat (review r4): the sidecar schema cannot express
  `modelRule` or `limitation`, which the FactsTest cells additionally
  assert (`cdi-observer-method`, `quarkus-event-consumer`,
  `quarkus-scheduled-task`; non-blank limitation). Those two fields stay
  pinned by the adapter lane only — same degradation class as the
  cardinality caveat below.
- Cardinality caveat (review r2): the sidecar's `assertMatches` pins
  fact EXISTENCE, not count. Scenario 7's "two facts" is fully pinned
  because the two entries have distinct callers; scenario 16b's
  container-parity "exactly one fact" degrades to "≥ 1" in the sidecar —
  the cardinality itself stays pinned by Q10/E18 in the adapter lane
  (`FrameworkEntrypointFactsTest`), noted in 16b's matrixProvenance.

### 3.1 Cross-check against the issue's scope bullets

- "@ConsumeEvent on the Arc bean-class shapes (top-level, static-nested,
  interface-nested, record)" → scenarios 1, 2 (+ unscoped 3, secondary
  top-level in 2 per E28).
- "@Observes ∪ @ConsumeEvent union" → 7, 8.
- "auto-add-scope promoting the whole class (observer root on an unscoped
  consumer class)" → 8 (+3, 17's unscoped scheduled); contrast decline 6b.
- "metadata-family separation (observer-only / consume-event-only)" → 9, 10.
- "static @Scheduled on any declared type (raw-index arm)" → 16 (+16b
  container parity).
- "instance on the Arc bean-class shapes, bean arm" → 17.
- "Quarkus declines as scenarios (lookalikes, interfaces, abstract/enum/
  local/inner shapes, @Vetoed residual documentation)" → 11, 12, 13, 19,
  21 (+ @Vetoed documented as the pinned over-approximation in 4).
- "certainty pins (POSSIBLE/UNRESOLVED per metadata family with evidence
  provenance shape)" → every sidecar; explicitly UNRESOLVED legs in 9, 10.
- Behavioral note (1) abstract/enum bean-arm declines → 12, 13, 18, 19.
- Behavioral note (2) K10 residual → 20. Behavioral note (3) K16 → 15.
- Same-set completeness (review r1): Q5 → 6b, Q9 → 6c, Q10 → 16b,
  K11 → folded into 5, K8 noted as subsumed by Q1 in 5.
- Same-set completeness (review r2): Q8's Quarkus leg → 21, E22b → 19
  (annotation-check decline path, distinct from K13), E24's instance leg
  owned solely by 16 (dropped from 19's cells).
- Same-set completeness (review r3): N3 → folded into 5, N4 → folded
  into 13, E20 added to the out-of-scope list, the Observes stub's
  `during` member specified (compile fix), scenario 12's context kind
  fixed to `quarkus-event-bus` with the shape-gate rationale, stub member
  signatures specified.

## 4. TDD sequence (RED → GREEN → REFACTOR → EVIDENCE)

Delivery note (post-split): the change was first executed as one lane on
branch `issue-167-quarkus-scenarios` (PR #173) and is delivered as three
stacked PRs (#174 wiring → #175 event-bus → #176 scheduler) that
re-partition those commits without changing tree content. The RED step
below is therefore historical: it ran against the PRE-wiring revision
(receipt on #173 — 58 run, 26 errors, every failure the predicted
unknown-kind error, zero collateral). The stacked scenario PRs build on
the already-wired harness, so their sidecars do not reproduce the
unknown-kind failure; to re-run the RED against a pre-wiring revision,
check out the #173 branch's RED commit fdfded2 (parent 0be6a0c) and run
`make e2e-test`.

1. **RED_167** (fdfded2 on #173): commit the full fixture + sidecar tree
   (26 scenario directories) with NO harness support. Every new sidecar
   uses a kind not in `KNOWN_CONTEXT_KINDS` → `E2eScenarioSuiteTest`
   dynamic tests fail loudly (invalid sidecar: unknown kind). Also commit
   PLAN-167 (this file).
   Receipt: `make e2e-test` output showing the new scenarios failing.
   - Behavior-neutral stub allowed if compilation requires it: none
     expected (test resources only; no production code touched).
2. **GREEN_167**: the four context kinds wired into
   `E2eFixtureSupport` + sidecar allowlist + runner switch (minimal
   change; nothing else). Receipt: `make e2e-test` green with the new
   scenario count visible in the runner output.
   - If a sidecar's pinned behavior disagrees with the adapter's actual
     emission, that is a finding to adjudicate against the FactsTest cell
     and the primary Quarkus/Arc source — NOT a sidecar edit to match
     output silently. Divergences get recorded in the sidecar's
     matrixProvenance note (precedent: framework-models/callback-lambda).
3. **REFACTOR_167** (only if needed): any behavior-identical restructuring
   of the new support code under green tests. Separate commit.
4. **EVIDENCE_167**: run `make e2e-test`, `make adapter-test` (count must
   report ≥ 1293; expected: 1293 + 26 new dynamic tests), `make java-lint`
   (zero findings). Record receipts + the E36/K9 exclusion in
   `docs/resolutions/RESOLUTION-167.md`.

Gates after every item: `make adapter-test`, `make java-lint` (AGENTS
rule). `make e2e-test` additionally for RED/GREEN receipts.

## 5. Review protocol (owner-mandated)

1. This plan is dispatched to a NEW review session (ownWork: true,
   self-contained adversarial/CodeRabbit-style prompt). Findings
   addressed; loop with a NEW review session each round until no new
   addressable findings.
2. Implementation proceeds; then a SECOND new review session performs a
   full adversarial review of the change; loop until clean.
3. PR opened against main; pipeline + CodeRabbit monitored; every
   CodeRabbit finding gets an inline commit-anchored reply; behavioral
   claims adjudicated against primary sources first. No merge, no manual
   thread resolution, no re-review scheduling (owner's cadence).
4. Orchestration parent `ses_dbda06c5effeaqMJT8r4GJwgsE` notified at PR
   open / blocker / completion.

## 6. Risks and probes

- **Compile-cache keying**: new fixtures are new source sets → distinct
  cache keys by construction. `E2eFixtureCompileCacheTest` untouched.
- **J17 statics in inner/local classes** (E37 leg of scenario 16):
  legal under `--release 17`; probe-compiles in RED phase. If javac
  rejects a shape the FactsTest cell pins, the cell drops to a documented
  exclusion like E36/K9 (recorded, not silently dropped).
- **Dynamic-test counting**: dynamic tests appear in the sootup execution
  reports; floor is a minimum, so count only rises.
- **Non-Quarkus families leaking** (cross-framework decline in scenario
  11): the awspring stub is fixture-local and compiles; the scan runs
  under QUARKUS framework + consume-event metadata only.

## 7. Confidence score

**0.86** — the harness extension pattern is proven (four existing context
kinds to mirror), every pinned behavior is lifted from a green FactsTest
cell on the same post-#159 base or code-verified in
`BoundedFrameworkModelEntrypointFacts` (the scheduler evidence kind is
pinned from BFME:119, not deferred), and the lane is additive with a
floor-style count gate. Review r1 closed the derivation-set gaps (Q5,
Q9, Q10, K11 mapped; E15/E15b subsumption documented; K16 reddening
expressed schema-correctly as a callee-less absence entry; the Q2
TransactionPhase stub added). Remaining deductions: (a) the @Vetoed pin
(scenario 4) is a NEW empirical characterization — code-verified by the
absence of any @Vetoed handling in `src/main`, but with no green
FactsTest cell behind it; if the e2e run disagrees, the scenario is
adjudicated against the recorded residual, not silently re-pinned;
(b) e2e fixture compilation may still surface cell-level compilability
divergences requiring documented exclusions (E37 statics and the enum/
interface shapes are already probe-verified under `--release 17`);
(c) plan-level adversarial review round 2 may re-shape scenario
grouping (granularity, not coverage).
