# RESOLUTION-166 — e2e scenario groups: Spring listeners, AWS eras, Quartz registrar

Issue: project-lightpath/java-analysis-adapter#166 (carved from #156 part
1 of 2; no #159 dependency). Branch:
`issue-166-spring-aws-quartz-scenarios`. Plan: `docs/plans/PLAN-166.md`
(two adversarial review rounds — 7 + 6 findings, all dispositioned
pre-implementation; confidence 0.92 at revision 4).

## What landed

27 e2e scenarios in three new top-level groups under
`src/test/resources/e2e/`, riding the #153/#157 generalized harness
(`E2eScenarioSuiteTest` + `E2eFixtureSupport` + `E2eScenarioSidecar`),
mirroring the #167 precedent:

- **spring-listeners** (9, context kind `spring-listener`): E1, E1b,
  E1c+E1d, E1e, E2+E3+E4, E5+E5b+E5c, E26, E30 (round-2 promotion — the
  emit arm of the interface × bean-evidence interaction), L8.
- **aws-eras** (5, kind `spring-listener`): E7+E39+E8 (SqsListener era
  FQNs), E9, E10+E40+E11 (Notification*Mapping era FQNs under the
  controller gate), E10b, E20.
- **quartz-registrar** (13, kind `spring-quartz` except where noted): Z1,
  Z3, Z13, Z10, Z2, Z17, Z18, Z20, Z21, Z23b, Z5+Z6, Z28 (existing
  `spring` kind — UNRESOLVED/ABSTAINED), Z26 (existing `plain` kind —
  QUARKUS boundary).

Harness extensions, test lane only, all additive:

- `E2eFixtureSupport.springListenerContext` / `springQuartzContext` —
  Spring Boot 2.7.18, production scope, exactly one observed metadata
  family each (the family that gates the respective certainty ladder),
  mirroring `quarkusSchedulerContext`.
- `KNOWN_CONTEXT_KINDS` += {spring-listener, spring-quartz} with the two
  runner-switch cases.
- `E2eScenarioSidecar.ExpectedAbsent` gained an OPTIONAL `caller` field
  (allowlist, parse, `violates()`, `toString()`, and both javadocs updated
  together): matched when present, so "no fact with caller X for callee Y"
  is pinnable where another mechanism legitimately emits for the same
  callee (the E2 suffix-overlap fabrication guard). The previous allowlist
  rejected the key, so no pre-existing sidecar is affected. The E2 absent
  entry omits `certainty` — the listener ladder never emits DEFINITE, so a
  `certainty: DEFINITE` absent entry would pass a fabricated POSSIBLE
  fact vacuously.

Assertions pin certainty, relationshipType, caller, status, and evidence
kinds/attributes — never snapshots. Every @Bean registrar fixture also
pins its `lifecycle_callback` fact (caller "Spring ApplicationContext";
UNRESOLVED/ABSTAINED under the new kinds, POSSIBLE/EMITTED under the
`spring` kind) so each fixture documents every fact it produces
(implementation-review round 1, finding 3 — pinned in all 11 affected
sidecars, four beyond the reviewer's list found by the audit extension).

## Notable dispositions

- **Z5/Z6 lookalike supertypes** (plan round 2, finding 1 — MAJOR): the
  unit cells' lookalike shapes do not compile against the canonical
  `JobBuilder.newJob(Class<? extends Job>)` bound, so the e2e fixture pins
  `demo.Job extends org.quartz.Job` and `demo.QuartzJobBean implements
  org.quartz.Job` with a concrete execute. The declines are preserved —
  the gates match the implements/extends clause spelling (Z12's
  unit-pinned direction), not the type hierarchy.
- **Test-count floor** (plan revision 5, retroactive): the planned
  Makefile counter raise was DROPPED on the pre-split branch (#179 was
  open at the time, making the counter report-only; and a floor passes
  untouched). #179 then merged, and #185 (owner direction: minimum code
  coverage, not test count) removed `SurefireTestCounter` entirely — no
  counter exists on main and the #166 branches carry no Makefile change.
  The `adapter-coverage` lane is the sole test-adequacy regression gate.
- **JDK 25 / JEP 512 shapes** stay out of scope (#155's lane, `make
  java25-e2e`).

## Gates

`make e2e-test` 85/85 (58 existing + 27 new dynamic tests, sootup lane);
`make adapter-test` zero failures across the three lanes — the
SurefireTestCounter total=1388 (default 1184 + large 1 + sootup 203)
quoted here was captured while the counter still printed (pre-#185); the
final branch's receipts quote the per-lane "Tests run" lines (sootup
lane 203) as the count evidence. `make java-lint` PASS. adapter-coverage
and PMD untouched by construction
(test lane only; the jacoco agent omits the sootup execution and PMD
analyzes production sources). No production changes; no edits to existing
tests.

## Residual

The unit matrix (`FrameworkEntrypointFactsTest`) remains the exhaustive
per-cell coverage; the uncovered E/Z/L cells and their justifications are
enumerated in PLAN-166 §1. The Quarkus event-bus/scheduler e2e territory
is #167 (merged); further #156 parts follow after #159.
