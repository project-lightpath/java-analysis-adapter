# PLAN-160 — Contract-level DEFINITE ceiling for entrypoint ladders

Issue: project-lightpath/java-analysis-adapter#160 (from #94 §3 /
RESOLUTION-84). Branch: `issue-160-definite-ceiling` (worktree session).
Methodology: preflight → this plan → adversarial plan review → TDD
implementation → implementation review loop → PR → CodeRabbit.

## 0. Preflight facts (verified this session, engram-first)

- The ladder seam is `BoundedFrameworkModelEntrypointFacts` (one file,
  `entrypointFacts` = listener + scheduled + main + quartz). Certainty is
  computed at two points only: `entrypointFact` (annotation families and
  mains: POSSIBLE iff the family metadata is OBSERVED, else UNRESOLVED)
  and `quartzFacts` (same shape, family `spring-quartz-job-registrations`,
  attribute `registrationMetadataObserved` tracked like route facts).
- The six families and their constants live in that class:
  `spring-listener-annotations`, `spring-scheduling-annotations`,
  `quarkus-cdi-observer-annotations`, `quarkus-consume-event-annotations`,
  `quarkus-scheduler-annotations`, `spring-quartz-job-registrations`.
- The contract declaration surface is `AnalysisContext.FrameworkMetadata`
  rows (id, kind `source_annotations`, status OBSERVED/NOT_CAPTURED,
  source root). The loader (`AnalysisContextLoaderLayer03`) validates the
  status enum only — family ids are free-form; the declarable set is
  defined by what the ladder reads and what the resolution records
  document (RESOLUTION-84 §"certainty ladder", RESOLUTION-158 residual).
- Route facts — the precedent with BOTH an annotation family and a
  registration family (`spring-mvc-handler-mappings` /
  `quarkus-rest-registration`) — ALSO cap at POSSIBLE, with an explicit
  comment: "Presence alone must not promote a route." No ENTRYPONT or
  ROUTE family promotes to DEFINITE from metadata presence. (Scoped
  claim — review r1 F1. The adapter DOES have DEFINITE-from-metadata
  precedents elsewhere: `quarkus-generated-source-root` OBSERVED ⇒
  DEFINITE for `generated_implementation` facts
  (`BoundedFrameworkModelGeneratedFacts.java:38-42`), unique
  service-loader descriptors (`ServiceLoaderDescriptorScanner`), and
  exact bean-selection rows (`BoundedFrameworkModel.java:294-298`).
  These differ in kind: the captured artifact IS the binding — a
  generated source root or a `META-INF/services` line is the
  registration itself, complete and closed under the contract's
  coverage claim, not a proxy for runtime invocation. The entrypoint
  families' evidence is a declaration of intent that runtime container
  state can invalidate — the E4 gap below.)
- #155 LANDED as PR #177 (commit 8b9d783e, "#165 JEP 512 entrypoint
  recognition via the javac index") plus the #187 baseline-record lane
  (PR #188) — but its own scope clause 1 states "Certainty ladder
  unchanged: POSSIBLE bounded candidates." It captures
  declaration shapes with compiler-grade fidelity; it does NOT capture
  registration evidence with completeness guarantees. #71 is closed; no
  estate currently demands a DEFINITE answer for any family.
- #158 (Quartz) is the only mechanism whose facts carry observed
  registration-code evidence (`registrar_call_site`), tracked by
  `registrationMetadataObserved`.

## 1. Analysis frame

Certainty semantics (house definition, consistent across routes, beans,
delegation): DEFINITE = the adapter can prove, with full coverage at
analysis time, that the framework INVOKES the method in the analyzed
deployment. The existing DEFINITE precedents (generated-source
bindings, unique service-loader descriptors, exact bean-selection rows)
fit this definition because their captured artifact IS the invocation
binding; the entrypoint families' evidence is not. Evidence classes:

- E1 declaration evidence: annotation/shape (javac-grade under the #155
  seam). Proves intent.
- E2 registration-code evidence: the registration statement observed in
  source (Quartz `JobBuilder.newJob(X.class)` in a canonical @Bean
  JobDetail method). Proves the registration statement exists.
- E3 contract attestation: a FrameworkMetadata row OBSERVED for the
  family. Proves coverage of a source root, nothing about runtime.
- E4 runtime container state: active-profile/`@Conditional` evaluation
  at container refresh, listener-container creation, scheduler startup,
  trigger wiring, broker/event-bus activation. NOT representable in a
  bounded source contract.

Per AGENTS: a false DEFINITE is the primary bug class; abstention is
always safe. Promotion to DEFINITE therefore requires E4-class evidence
or a proof that E4 cannot change the outcome for this deployment.

## 2. Per-family disposition (the issue's acceptance item 1 and 2)

| Family | Max honest evidence | E4 gap that blocks DEFINITE | Disposition |
|---|---|---|---|
| spring-listener-annotations | E1+E3 | bean condition/profile evaluation; listener container creation | won't-do under source-only contracts (reason below); future contract sketched §3 |
| quarkus-cdi-observer-annotations | E1+E3 | Arc container activation; event type resolution at runtime | same |
| quarkus-consume-event-annotations | E1+E3 | Vert.x event-bus registration happens at build-time augmentation, but activation (config flags, bus startup) is runtime | same, with the build-time nuance recorded |
| spring-scheduling-annotations | E1+E3 | `@EnableScheduling` is source-observable (recorded nuance) but task registration + scheduler startup are refresh-time | same |
| quarkus-scheduler-annotations | E1+E3 | scheduler activation (config, startup mode) is runtime | same |
| spring-quartz-job-registrations | E1+E2+E3 | bean conditions on the registrar; scheduler startup; AND trigger wiring is unobserved (the #158 model does not model Triggers) — bounded evidence can neither prove the job fires nor that it does not; an unobserved Trigger is absence of evidence, not evidence of absence | won't-do under source-only contracts; the only family where a future DEFINITE contract is concretely sketchable (§3) |

**The #155 premise check (why no ladder change):** the issue's
conditional — "if the #155 line also captures registration evidence with
completeness guarantees, a DEFINITE tier becomes honestly reachable" —
is FALSE as landed. #155 delivered declaration-shape fidelity (JEP 512
shapes, `javaRelease >= 25` gate, ladder explicitly unchanged). Nothing
in the landed line captures registration evidence with completeness
guarantees for any of the six families. With #71 closed and no estate
demanding DEFINITE, no ladder-semantics change is justified now.

**Why even E2 (Quartz) cannot cross under source-only contracts:** the
registrar call site proves the registration statement exists, not that
it executes (conditions) or that the job ever fires — trigger wiring
is unobserved, and bounded evidence can neither prove firing nor
non-firing (an unobserved Trigger is absence of evidence, not
evidence of absence). Promoting on E2 alone would emit DEFINITE roots
for jobs that are in reality conditionally excluded or never
triggered — the exact false-DEFINITE bug class (a
registered-but-inactive job would become a proven reachability root
for CVE triage).

## 3. The two owner judgment calls (NOT decided unilaterally)

**JC-1 — runtime-capture input class.** The only honest DEFINITE for
listeners/schedulers/quartz is a captured runtime registration artifact
(e.g. a Spring Actuator `/beans` snapshot, a Quartz scheduler job-store
listing, a Quarkus Arc bean dump at startup), declared as a new
FrameworkMetadata kind (e.g. `runtime_registration`). Options:
- (a) Record as a sketched future evidence contract, not implemented
  (recommended — matches the issue's "under what evidence" ask without
  over-claiming; keeps the input class out until an estate needs it).
- (b) Implement the input class now — rejected for this PR: it is a new
  contract surface (loader, provenance, trust model for runtime
  captures) far beyond #160's re-evaluation scope, and no estate demands
  it.
- (c) Permanent won't-do even for runtime captures — available if the
  owner rules runtime artifacts out of the adapter's scope entirely.

**JC-2 — certainty-semantics re-scope.** Alternative reading: DEFINITE =
"registration proven in source" (would promote Quartz to DEFINITE under
E2+E3). Options:
- (a) Keep invocation semantics (recommended): consistent with routes
  (which stay POSSIBLE even with a registration family observed), and
  safe for CVE reachability — a DEFINITE root must be a proven
  invocation.
- (b) Re-scope to registration-proven: makes DEFINITE mean different
  things across fact families and over-claims reachability (see §2).

Both JCs are recorded in RESOLUTION-160 with these trade-offs and left
to the owner; the PR asks for the ruling in the #160 thread.

## 4. Implementation (TDD where behavior changes; pins where it doesn't)

1. **PIN — ceiling guard cells (added to `FrameworkEntrypointFactsTest`,
   new cell letters; review r1 F5: the `analyze`/`springRoot`/`write`/
   `metadata` harness is private to that class and there is no shared
   unit harness, so new cells join the existing class rather than
   duplicate a harness — an addition, not an edit, AGENTS-compliant):**
   for each framework, a kitchen-sink context declaring ALL of that
   framework's entrypoint families OBSERVED simultaneously (spring:
   listener + scheduling + quartz; quarkus: cdi-observer +
   consume-event + scheduler), with fixtures exercising one mechanism
   per family. Assert: every emitted framework_entrypoint fact is
   POSSIBLE (never DEFINITE), attributes carry the right metadata id,
   `registrationMetadataObserved` is accurate, limitations name the
   runtime gap. Honest justification (review r1 F2 + r2 F2 — the
   existing ~90 `assertEquals(POSSIBLE, …)` assertions in the class
   WOULD catch a flip, so "nothing fails today" was over-claimed): the
   value of the new cells is (a) a named, intent-labeled ceiling guard
   that survives mechanism-cell churn and documents WHY the ceiling is
   intrinsic, and (b) the all-families-observed combined context,
   which no existing cell covers (review r2 F1: existing contexts
   declare one family or a pairwise combination — spring
   listener+scheduling, quarkus observer+consume; `quarkus-scheduler-
   annotations` is never combined with anything, quartz is never
   combined, and no context declares all of one framework's families
   simultaneously). Cell letters (r2 F4): C1 = spring kitchen-sink
   (listener + scheduling + quartz observed together), C2 = quarkus
   kitchen-sink (observer + consume-event + scheduler observed
   together). These are
   regression pins of current behavior (the Z-decline precedent).
2. **REFACTOR — ladder documentation at the seam:** the
   `BoundedFrameworkModelEntrypointFacts` class javadoc gains the
   per-family ceiling table (six families, E-classes, ceiling), so the
   declaration surface next to the constants states the contract an
   author of a FrameworkMetadata row is entering into. No behavior
   change.
3. **Docs — RESOLUTION-160 (new) and RESOLUTION-84 (amended ladder
   record):** the per-family matrix, the #155 premise check, JC-1/JC-2
   with options and trade-offs, the recommendation, and a DATED
   ADDENDUM block in RESOLUTION-84's ladder section (review r1 F7: the
   original "never" rows stay as the historical record; the addendum
   points at RESOLUTION-160's per-family re-evaluation rather than
   rewriting the table in place). RESOLUTION-160 also notes: the issue
   text spells the consumer family
   `quarkus-consumer-event-annotations` while the code constant is
   `quarkus-consume-event-annotations` (issue typo, r1 F9); and the
   `@EnableScheduling` source-observability nuance is recorded THERE
   (nothing scans for it today).
4. **Issue #160 thread and merge sequencing (review r1 F4):** JC-1(a)
   and JC-2(a) are the DEFAULTS recorded in RESOLUTION-160, marked
   "owner ruling pending in the #160 thread; an override amends this
   record." The ruling is requested when the PR opens; the PR does not
   merge before the owner rules (or explicitly lets the default
   stand).

No production behavior change: certainty computation, attributes, and
fact ids are untouched. The `Possibility`-only ceiling is the delivered
answer; the guard cells and records make it enforced and durable.

## 5. Gates

After each item: `make adapter-test` (zero failures), `make java-lint`
(zero findings); `make adapter-coverage` recorded in EVIDENCE
(merge-blocking required check; a test-only addition keeps the floor,
stated so the lane result is on the record — review r1 F8).
`make validator-test` is unaffected (no gate-script change).
Commit discipline: a single PIN_160 commit for the guard cells
(documented as pins, no RED exists by construction — review r1 F6),
the javadoc/REFACTOR and docs items as their own commits, EVIDENCE
records the gates.

## 6. CodeRabbit round 1 follow-up (thread 4852238916, this section = the consolidated plan for it)

Finding (1 Minor): do not equate an unobserved Trigger with a job that
never fires. Fixed at d029f730 in the three primary places (§2 matrix
row, RESOLUTION-160 matrix + E2 paragraph, seam javadoc row). Engram
triage after the fix found the pre-fix phrasing surviving in exactly
one mirror: this plan's own §2 "Why even E2" paragraph. Change
(doc-only): align that paragraph with the absence-of-evidence framing
— bounded evidence can neither prove firing nor non-firing; the
false-DEFINITE argument keeps its "in reality conditionally excluded
or never triggered" hypothetical (which claims no detection of
non-firing, only the risk of promoting an inactive job). The mirror
wordings vary in phrasing (jobs vs methods, "never triggered" vs
"never-activated") but not in claim; the javadoc's "never-activated
methods" hedge stands as the counterfactual form. Also record
the CodeRabbit round in RESOLUTION-160's review record and reply
inline on the thread. No code, no behavior, no test change; gates
re-run per discipline (adapter-test zero failures + java-lint PASS),
receipt appended to `docs/evidence/issue-160-gates.log`.

## 7. Confidence score

**0.88 after round-1 review** (0.82 at plan time; +0.06: the two MAJOR
over-claims and the citation/mechanics gaps are closed in the plan
text). Deductions: (a) JC-1/JC-2 are owner calls — defaults recorded,
ruling pending (0.07); (b) the kitchen-sink pin cells are thin-but-
nonzero value; a review round may still judge them redundant and fold
them (0.05).
