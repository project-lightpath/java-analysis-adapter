# RESOLUTION-160 — Contract-level DEFINITE ceiling for entrypoint ladders

Issue: project-lightpath/java-analysis-adapter#160 (from #94 §3,
RESOLUTION-84's ladder record). Branch: `issue-160-definite-ceiling`.
Plan: `docs/plans/PLAN-160.md` (two adversarial review rounds: r1 = 9
findings, 2 MAJOR, all folded; r2 = 4 findings, 0 MAJOR, all folded;
confidence 0.88).

## The re-evaluation trigger, checked

The issue held the re-evaluation due when #155 (javac CHA under JDK 25)
landed. #155 landed as PR #177 (commit 8b9d783e, JEP 512 entrypoint
recognition via the javac index, `javaRelease >= 25` gate) plus the
#187 baseline-record lane (PR #188). The issue's conditional — "if that
line also captures registration evidence with completeness guarantees, a
DEFINITE tier becomes honestly reachable" — is **unmet as landed**:
#155's own scope clause 1 states "Certainty ladder unchanged: POSSIBLE
bounded candidates." It delivered declaration-shape fidelity, not
registration evidence. #71 is closed; no estate demands a DEFINITE
answer for any family. **No ladder-semantics change is justified.**

## The analysis frame

House certainty semantics: DEFINITE = proven, with full coverage at
analysis time, that the framework INVOKES the method in the analyzed
deployment. Evidence classes: E1 declaration (annotation/shape,
javac-grade under the #155 seam — proves intent); E2 registration code
(the registration statement observed in source — the #158 Quartz
`registrar_call_site` seam); E3 contract attestation (a
FrameworkMetadata row OBSERVED — proves source-root coverage, nothing
about runtime); E4 runtime container state (profile/`@Conditional`
evaluation at refresh, listener-container creation, scheduler startup,
trigger wiring, event-bus activation — not representable in a bounded
source contract).

The adapter's existing DEFINITE-from-metadata precedents
(`quarkus-generated-source-root` ⇒ DEFINITE for generated_implementation
facts, unique service-loader descriptors, exact bean-selection rows)
differ in kind: the captured artifact IS the invocation binding. The
entrypoint families' evidence is a declaration of intent that E4 can
invalidate.

## Per-family disposition (issue acceptance items 1 and 2)

| Family | Max honest evidence | E4 gap that blocks DEFINITE | Disposition |
|---|---|---|---|
| spring-listener-annotations | E1+E3 | bean condition/profile evaluation; listener container creation | permanent won't-do under source-only contracts |
| spring-scheduling-annotations | E1+E3 | task registration + scheduler startup at refresh (`@EnableScheduling` is source-observable but nothing scans for it — recorded here; not modeled) | permanent won't-do under source-only contracts |
| quarkus-cdi-observer-annotations | E1+E3 | Arc container activation; event type resolution | permanent won't-do under source-only contracts |
| quarkus-consume-event-annotations | E1+E3 | registration baked at build-time augmentation, but activation (config flags, bus startup) is runtime | permanent won't-do under source-only contracts |
| quarkus-scheduler-annotations | E1+E3 | scheduler activation is runtime | permanent won't-do under source-only contracts |
| spring-quartz-job-registrations | E1+E2+E3 | registrar bean conditions; scheduler startup; trigger wiring is unobserved (the #158 model does not model Triggers) — bounded evidence can neither prove the job fires nor that it does not; an unobserved Trigger is absence of evidence, not evidence of absence | permanent won't-do under source-only contracts; the only family where a future DEFINITE contract is concretely sketchable (JC-1) |

Why even E2 cannot cross: the registrar call site proves the
registration statement exists, not that it executes (conditions) or
that the job ever fires (trigger wiring is unobserved — an unobserved
Trigger is absence of evidence, not evidence of absence; bounded
evidence can neither prove firing nor non-firing).
Promoting on E2 would emit DEFINITE reachability roots for jobs that
are in reality conditionally excluded or never triggered — the primary
bug class.

Naming note: the issue text spells the consumer family
`quarkus-consumer-event-annotations`; the code constant (and the
declarable id) is `quarkus-consume-event-annotations`
(`BoundedFrameworkModelEntrypointFacts`, issue typo).

## Owner judgment calls — defaults recorded, rulings pending

**JC-1 — runtime-capture input class.** The only honest DEFINITE for
these families is a captured runtime registration artifact (e.g. a
Spring Actuator `/beans` snapshot, a Quartz scheduler job-store
listing, a Quarkus Arc bean dump), declared as a new FrameworkMetadata
kind (e.g. `runtime_registration`). Options: (a) **default** — record
as a sketched future evidence contract, not implemented, until an
estate needs it; (b) implement the input class now (rejected for this
PR: a new contract surface — loader, provenance, trust model — beyond
#160's re-evaluation scope, demanded by no estate); (c) permanent
won't-do even for runtime captures (available if the owner rules
runtime artifacts out of adapter scope entirely).

**JC-2 — certainty-semantics re-scope.** Alternative reading: DEFINITE
= "registration proven in source" (would promote Quartz under E2+E3).
Options: (a) **default** — keep invocation semantics: consistent with
routes (POSSIBLE even with a registration family observed) and safe
for CVE reachability (a DEFINITE root must be a proven invocation);
(b) re-scope to registration-proven — makes DEFINITE mean different
things across fact families and over-claims reachability.

Both defaults stand until the owner rules in the #160 thread; an
override amends this record. **The PR does not merge before the
ruling** (or an explicit let-the-default-stand).

**Owner ruling (2026-12-09, post-merge confirmation):** JC-2(a) is
explicitly confirmed — DEFINITE keeps invocation semantics. Stated
rationale: the project's goal is as accurate as possible an assessment
of whether a public symbol is reachable; a registration-proven
re-scope would report unreachable symbols (profile-excluded or
untriggered jobs) as DEFINITE roots, which is the accuracy failure
the invocation semantics exists to prevent. JC-1(a) stands unchanged
(runtime-capture contract sketched, not implemented, until an estate
needs it).

## What changed

- **PIN_160** (`FrameworkEntrypointFactsTest`, additions only): C1 =
  the spring kitchen-sink context (listener + scheduling + quartz
  families all observed together — a context no earlier cell declares)
  and C2 = the quarkus kitchen-sink (observer + consume-event +
  scheduler; `quarkus-scheduler-annotations` never combined before).
  Both pin: every framework_entrypoint fact POSSIBLE, no
  framework_entrypoint fact DEFINITE anywhere in the analysis (scoped
  to the framework_entrypoint relationship — bean facts in the same
  context may legitimately be DEFINITE, the exact-selection
  precedent), `registrationMetadataObserved` accurate
  per family shape ("false" for annotation families, "true" for the
  observed quartz family), metadata-id attributes correct. These are
  regression pins of current behavior (the Z-decline precedent); the
  ~90 existing `assertEquals(POSSIBLE, …)` assertions would catch a
  bare flip, so the cells' value is the named, intent-labeled ceiling
  guard plus the all-families-observed context.
- **REFACTOR_160** (behavior-identical, documented per the placement
  rule): the `BoundedFrameworkModelEntrypointFacts` class javadoc —
  the declaration surface next to the family constants — now carries
  the per-family ceiling table above, so a contract author declaring
  one of the six ids sees what the attestation means and where the
  ceiling sits. Gate wording per family matches the scanning code
  (implementation-review round 1, finding 4 — commit 33dddff8):
  consume-event runs under a declaration-shape gate
  (Gate.DECLARED_STATIC, not a bean gate), quarkus @Scheduled under
  bean-or-declared-static, observers under the CDI bean gate.
- **RESOLUTION-84 amendment** (dated addendum, original ladder rows
  preserved): the ladder record now points here for the per-family
  re-evaluation.
- No production behavior change: certainty computation, attributes,
  and fact ids are untouched. The POSSIBLE-only ceiling IS the
  delivered answer to the issue's "decide" item.

## CodeRabbit PR review (1 Minor finding, addressed)

- **Do not equate an unobserved Trigger with a job that never fires**
  (thread 4852238916): the Quartz-ceiling statements originally said
  "a JobDetail without an observed Trigger never fires" — an
  over-claim in the false-negative direction (an unobserved Trigger
  is absence of evidence, not evidence of absence). Fixed at d029f730
  (a doc-only wording change — no red state exists for prose) in the
  three primary places (the §2 matrix
  row here, the seam javadoc row, this record's E2 paragraph); an
  engram triage then found the pre-fix phrasing surviving in
  PLAN-160 §2's "Why even E2" mirror, aligned in the follow-up commit
  (see PLAN-160 §6). Bounded evidence can neither prove firing nor
  non-firing; the ceiling and all dispositions are unchanged.

## Evidence (gates)

- `make adapter-test`: BUILD SUCCESS, zero failures (default 1181 +
  large-archive 1 + sootup 196; the C cells add 2 to the default
  execution, FrameworkEntrypointFactsTest 216→218; receipts in
  `docs/evidence/issue-160-gates.log`).
- `make java-lint` (pinned Temurin 17.0.21.1): "java lint gate: PASS
  (no findings outside the reviewed baseline)" — the gate's verbatim
  output (receipt in the same log).
- `make adapter-coverage`: business-logic line coverage 86.88%
  (floor 85.0 holds; receipt in the same log).
- `make validator-test` was unaffected at the original branch head
  (no gate-script change); it ceased to exist when main's #190
  native-gates removal merged into this branch (2026-12-09) — the
  gate receipts above predate that merge; the merge-head gates are in
  the same log, below.

## Confidence score

**0.88** — the disposition is derivable from code for all six families
(the runtime-gap class is named in every production limitation string;
the per-family specifics are recorded in the matrix above and the seam
javadoc, not in the limitation strings themselves); the two judgment
calls are recorded with defaults and
pending owner ruling (the 0.12 residual: JC-1/JC-2 could still be
overridden, and the kitchen-sink pins are thin-but-nonzero guard
value, per review r2).
