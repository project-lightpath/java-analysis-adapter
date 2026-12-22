# AGENTS.md — java-analysis-adapter

Guidance for AI agents reviewing and changing this repository. This is a
living document: when a review cycle reveals a new failure class, add it here.

## PR granularity (lesson from #243, 2026-12-14; HARD THRESHOLD added 2026-12-17 from the #280 post-mortem)
A multi-item issue split into ONE PR accumulates its TDD receipts
(RED/GREEN/REFACTOR/EVIDENCE per finding) across every review round:
#243 reached 117 commits and nine CodeRabbit rounds before merging.
The per-finding commit discipline is correct and stays — the PR SCOPE
was too big. Chunk instead:
- One PR per heavy lift (the plan's own item numbering is the split).
- A blocking defect found while a PR is open is fixed on that SAME
  PR before merge — fix commits inside the review loop are the
  route; stacked PRs are reserved for follow-up work after the
  predecessor has merged.
- Review-round follow-up batches as stacked PRs against the merged
  previous one, not as further commits on the same PR.
- The repo squash-merges, so a PR branch's commit count is reviewable
  history only — but every extra round on a big PR re-reads the whole
  diff against the bot's per-PR Fair-Usage budget.
- Never split a PR mid-review-loop: the bot's thread resolutions and
  receipts are anchored to the PR and cannot move.

**HARD WARNING (the #280 lesson, 2026-12-17): a PR whose diff exceeds
~2k lines, or whose review loop passes ~10 CodeRabbit rounds, is at
risk of entering a self-sustaining review loop — every fix spawns
follow-up findings against a re-read of the entire diff, receipts
accumulate on anchors that cannot move, and the loop has no natural
terminus inside the PR.** #280 reached 124 commits and 18 rounds
before the owner closed it unmerged and split its CI-green tree into
four stacked domain PRs driven by sub-issues (#300-#303 under #243).
The split methodology is receipted in Engram (query: "PR split
methodology") — the load-bearing rules, each learned the hard way:
- Slice the CI-green reference tree into one-squashed-commit domain
  PRs; never redo reviewed work. (OWNER EXCEPTION, 2026-12-17: for the
  #243 split, sub-issues #300-#303 are REBUILT FRESH off main instead
  — the reference tree carried patched-on review-loop debt a sliced
  diff would transplant. Steps 2-7 still apply to a clean-slate
  rebuild. Receipted in Engram, query: "PR split methodology".)
- Sub-issues under the parent issue, scope captured BEFORE cutting;
  cell/test ownership by METHOD NAME, never bare K-ids.
- Hunk-level ownership contracts for shared files; compile-dependency
  call-graph closure traced before cutting (a "3-helper" hoist was
  really 18 methods + a constant across 10 files).
- Two adversarial review rounds on the ISSUE BODIES themselves (then
  a cross-boundary pass) before cutting any branch — ~2 hours that
  preempts dozens of bot rounds.
- Pitfall sections per sub-issue (the bot's re-finding patterns:
  receipted residuals need tracker-issue links; it probes its own
  examples by run; "bounded by contrivedness" never survives its
  verify step; it reads assertion messages for stale prose).
When you notice the loop shape (rounds that never reach zero
findings, a diff nobody can hold in mind, threads re-raising
receipted residuals), STOP and propose the split to the owner —
do not spend another round fixing into the spiral.

## Standing CodeRabbit resolution loop (owner prompt of record, 2026-12-15)
The owner's standing prompt for addressing unresolved CodeRabbit threads on
any PR in this repo. The escalation-prevention additions (versus the
pre-#280 form) are the plan's mandatory sibling sweeps, empirical probes,
and the pre-push fresh-eyes pass — those three are what catch a round's
edge findings before the bot does.

> Address unresolved comments. Triage with engram using the provided
> prompt to fix the issue from coderabbit and consolidate the changes
> in a plan. The plan must, for EVERY finding: (a) restate the bot's
> requirement verbatim as the spec of record, (b) enumerate every
> sibling site of the same pattern across the ENTIRE codebase — fix or
> explicitly receipt each, never fix only the flagged site, (c) list
> the empirical probes required (boundary conditions: empty,
> single-char, prefix/suffix overlap, exact-boundary lengths;
> rejected-shape timing for any regex change — the backtracking fires
> on the failing match, not an accepted one; fixture-gate
> satisfaction for any new test — e.g. the three isCompactUnit gates),
> and (d) audit every javadoc/comment the change makes stale.
>
> Then dispatch a subagent for an adversarial/coderabbit-style review
> on the plan grounded in facts, performing a FULL review — including
> verifying the sibling-sweep list is complete and the probes are the
> right probes. Loop with full reviews each time until no actionable
> items are disclosed and confidence is >90%, then implement the plan.
>
> After implementation, dispatch another subagent to perform a full
> review of the implementation to ensure it aligns with the plan, AND
> a fresh-eyes subagent that reviews the entire cumulative PR diff as
> if it were a brand-new PR (regex complexity/backtracking,
> data-integrity edges, sibling patterns, stale prose/javadoc claims,
> test hygiene: pins-nothing fixtures, save/restore correctness, leak
> pins), grounded in facts using engram. Loop over these reviews with
> subsequent full reviews until no actionable items and confidence is
> >90%, or escalate.
>
> Before pushing, run the mandatory gates — `make adapter-test` (zero
> failures), `make java-lint` (zero findings), `make adapter-coverage`
> (85% floor met) — AND every probe the plan promised. No probe may be
> dispositioned by inspection alone; run it.
>
> Then commit and push, and reply inline to coderabbit comments with
> our actions, quoting only pushed hashes, >=65s apart. DO NOT resolve
> the comments without authorization. Loop until coderabbit has
> resolved all comments (old and new) or there is no actionable
> resolution and escalate.

## Parser selection: never hand-roll regex for Java syntax (owner ruling, 2026-12-18)
When any analysis needs to understand Java SYNTAX (declarations, signatures,
type parameters, record headers, modifiers, comments), the FIRST option is an
existing tool that parses Java — javac above all. Use `JavacTask.parse()`
(the `com.sun.source` AST access already exercised in-process by
`AdvisoryJavacGroupCompiler` and `JavacRegistrationCallSiteResolver` —
both of which parse and then call `task.analyze()`; the parse-ONLY
discipline, never `task.analyze()`, is the GATE's requirement): it
handles generics, records, `$` names,
column-zero declarations, whitespace spellings, and comments by construction.
Hand-rolled regex for Java code is the failure class that consumed PR #340's
rounds 3-5 (the `arcConstructorEligible` gate's scan spawned edge findings
every round: nested generic bounds, generic record headers, signature
whitespace — receipted in Engram, query "javac-first"). Regex for Java syntax
requires an explicit owner-receipted justification per site. Distinguish
PARSE (robust, no compile sensitivity — the right mechanism for gates and
admission decisions) from COMPILE (build-failed-chain-sensitive — why the
mint channel stays textual-authoritative with the javac index advisory).
Import-line matching (a much simpler grammar) is not covered by this ruling.

## What this codebase must not do
- The adapter's purpose is accurate call facts with explicit certainty. A
  false DEFINITE (a fabricated provider/framework fact) is the primary bug
  class. Abstention (POSSIBLE/unresolved) is always the safe direction when
  ownership or coverage cannot be proven.
- Incomplete scans must be visible. Any path that silently skips an input
  (budget, file-type check, dependency-resolution filter) is a defect: emit a
  diagnostic.
- Diagnostics are scan-global. `ServiceLoaderDescriptorScanner.isUnique`
  blocks DEFINITE promotion when `scan.diagnostics()` is non-empty, so adding
  one diagnostic downgrades certainty for the WHOLE scan, not one archive or
  entry. State this blast radius in the commit message when adding a
  diagnostic.
- Stale suite inputs must be visible too (the suite-level mirror of
  incomplete-scan visibility, found in the #217 GREEN transient):
  `E2eScenarioSuiteTest` and `E2eFixtureSupport` resolve fixtures from
  the SOURCE tree (`src/test/resources/e2e`) — fixed in #231. Before
  #231 they read the maven-copied `target/test-classes/e2e` tree, and
  Maven's incremental resource copy never deletes removed scenario
  directories, so a renamed or removed scenario silently kept
  executing from a stale target copy (observed on #224 after #214
  renamed `inherited-observer-decline`; receipt in
  RESOLUTION-230-231). No code path reads the copied tree anymore —
  the old `rm -rf target/test-classes/e2e` workaround is historical.
  Residual (documented in PLAN-230-231's weakness disposition):
  `Java25EndToEndTest`'s `/java25-e2e` fixtures still resolve from the
  copied tree, but name their fixtures directly (no discovery), so the
  phantom arm cannot fire there — re-check at the next java25-fixture
  rename.

## Review scope: derive equivalence classes from the spec
Do not enumerate test cases from examples. When a change touches name
resolution, call-site classification, or scoping, derive the matrix from the
JLS and test every cell plus pairwise interactions:
- JLS 6.5 name-resolution precedence, weakest to strongest: on-demand
  import < same-package type declared in another compilation unit <
  single-type import < same-compilation-unit type and inherited member
  types < local class < in-scope variable (parameter, local, field) <
  lambda parameter < catch parameter < instanceof pattern variable.
  JLS 6.4.1: a type-import-on-demand declaration never shadows any
  declaration, so the wildcard import is the weakest form — it does not
  sit above same-package types.
- Inherited member types (cross-file, single level) are followed at the
  site filter: the extending type's extends-clause reference is resolved
  by JLS 6.4.1 precedence (single-type import, then same package, then
  on-demand import) or, when package-qualified, directly against the
  selected files; the superclass file's top-level type or direct members
  are checked. Residual, not followed: multi-level inheritance chains,
  implements clauses and superinterfaces after the first listed extends
  name, nested-type-qualified superclass references, and superclasses
  outside the selected file set — a documented false-attribution residual
  and follow-up candidate (FLPATH-5124 policy work).
- When one review finding exposes an open cell, close the remaining cells in
  the same change rather than one finding per review round.
- Scope rules come from JLS 6.3: parameters span the method body, locals span
  declaration-to-block-end, fields span the type body, catch parameters span
  the catch block only, resources span the try block, for-each variables span
  the for statement, lambda parameters span the lambda body ONLY.

## Boundary conditions
Any substring/indexOf/length arithmetic on names or paths must be probed
empirically for: empty component, single character, prefix/suffix OVERLAP
(e.g. `META-INF/versions/module-info.class` makes the prefix and suffix share
the slash), and exact-boundary lengths. Never verify index arithmetic by
inspection — run a scratch probe before committing.

## Weakness disposition
When a review flags a weakness below full confidence, audit EVERY caller and
path through the weak code, not just the flagged instance. An "accepted
over-approximation" disposition must enumerate all manifestations of the
weakness, not just the one that was reported.

## Interaction tests
Scope features are tested pairwise at minimum: lambda x local/anonymous
class, lambda x switch, catch x nested type, import x declaration. Features
green in isolation do not prove their composition.

## TDD and gates
- TDD methodology is red -> green -> refactor: write the failing test (red),
  make it pass with the minimal change (green), then refactor under the
  green tests as its own commit. The repository records this as RED_nn /
  GREEN_nn / REFACTOR_nn / EVIDENCE_nn commits: RED commits contain the
  failing tests (plus, if unavoidable, a behavior-neutral compile stub —
  documented in the message); GREEN commits contain the minimal fix;
  REFACTOR commits contain behavior-identical restructuring under green
  tests (never mixed into GREEN or EVIDENCE); EVIDENCE commits contain
  the gates run, floor raise, and evidence receipts.
  TDD applies to production code and its tests only; documentation
  commits (plans, resolution records, evidence receipts, AGENTS.md) need
  no red-first cell and land as ordinary commits (owner direction,
  2026-12-08).
- Gates after every item, mandatory: `make adapter-test` (zero
  failures), `make java-lint` (zero findings). SurefireTestCounter was
  REMOVED entirely at the owner's direction: the intent of the former
  count gate was minimum code coverage, not test count, and the
  `adapter-coverage` lane (85% line floor) is the only regression gate
  for test adequacy (for the adapter suite — the #164 java25-e2e lane
  keeps a VISIBILITY guard, Surefire-native since #190: `failIfNoTests`
  is pinned in the pom's java25-test execution and
  `failIfNoSpecifiedTests` (native default) fails a `-Dtest=` filter
  matching nothing, so a zero-test run fails the lane; the exact
  expected-test count was deprecated lane-locally too at the owner's
  direction, 2026-12-08 — the number of tests is not a quality measure
  anywhere). `make adapter-test` is now just the surefire run —
  zero failures is the pass condition; there is no post-suite count
  check and no printed total (the per-lane "Tests run" lines Maven
  prints remain in the log). The former
  `make evidence-validate` gate was removed (#56): the FLPATH-5000 spike
  records are frozen documentation, and the one load-bearing record
  (`spike/results/javac-symbol-resolver-observation.json`) is guarded by
  `JavacResolverAccuracyTest`, which compares fresh runs against the
  committed baseline every CI run.
  `make java-lint` runs Maven — and therefore the in-process PMD analysis —
  under a digest-verified Temurin 17.0.21.1
  (`spike/scripts/bootstrap-jdk17.sh`); the validator rejects measurements from
  any other JVM, because the GodClass metric empirically diverges across JVM
  majors (#64). A pre-installed JDK can be supplied via
  `JDK_BOOTSTRAP=<java-home> make java-lint`; it is version-verified, not
  trusted. The validator's runtime check compares the normalized
  `java.version` only (a same-version foreign-vendor JVM would pass a direct
  `mvn` invocation); the Temurin vendor/build is verified by the bootstrap
  script on the `make java-lint` path, which is the authoritative gate.

- `make adapter-coverage` (#75) is the coverage lane: it runs the same suite
  as adapter-test under the pinned JDK 17 with the JaCoCo agent attached (the
  agent reaches the default, large-archive AND sootup surefire executions
  — #206 ruling 4, 2026-12-09: once every scene-building cell is tagged
  into the sootup lane, that lane is the only measurer of the SootUp
  scene pipeline, so measured == tested) and enforces the business-logic
  line floor natively via JaCoCo's `check` goal (`check@coverage-floor`
  execution in pom.xml, #190 native-gates): BUNDLE LINE COVEREDRATIO >=
  0.85, excluding `ManualAnalysisMain` (manual-analysis CLI entry point;
  #75 rationale; floor 85.0 derived from the measured 86.07% baseline).
  Since #230 the java25 execution joins the denominator: a SECOND maven
  invocation under the digest-pinned JDK 25 (both JDK digests pinned —
  #64 reproducibility) arms the java25-tests whose agent APPENDS to the
  same `target/jacoco.exec`, so the bundle ratio is a mixed-JVM union
  over unchanged class-ids. Two guards make the merge fail-closed:
  `-Dmaven.main.skip` (never recompile main classes under 25) and a
  before/after digest of `target/classes` (a recompile would change
  class-ids, orphan the 17-pinned sessions, and silently lose coverage;
  JaCoCo's union merge makes the armed ratio monotone vs the unarmed
  one). The CI
  `adapter-coverage` job is a merge-blocking required check. The former
  Python gate scripts were REMOVED at the owner's direction (#190,
  2026-12-08): hand-rolled enforcement was replaced by the tools' native
  features; `tools/gates/` now holds ONLY the awk triage-guard program
  (`trivyignore_guard.awk`, invoked by `make supply-chain-scan`) and its
  bash matrix runner (`test_trivyignore_guard.sh`,
  `make trivyignore-guard-test`) — a test harness, not a validator
  replacement. (The license-inventory generator that briefly lived here
  was in turn removed by #219's move to the MojoHaus license plugin,
  #205 native-tool direction.)
- `make supply-chain-scan` (#74) is the supply-chain lane: it generates
  CycloneDX SBOMs for BOTH poms and runs Trivy against the
  with-tests SBOMs, failing on MEDIUM/HIGH/CRITICAL. The scan definition
  lives only in the make recipe; CI's digest-pinned setup-trivy action is
  purely the installer. Triage entries in `.trivyignore.yaml` carry `id`,
  `expired_at`, and a `statement`; Trivy 0.72.0 itself honors `expired_at`
  (an expired entry stops suppressing and the scan fails if the
  vulnerability is still present). `statement` is a reviewed-by-convention
  field (#190 native-gates): the former Python validator was removed — the
  kubernaut precedent (`.govulncheck-ignore.yaml` + tool-native
  enforcement) shows the policy holds with zero repo-owned validation
  code, and the triage file is a small reviewed diff.

- `make license-inventory` (#86, native-tool direction #205) is the license
  attribution drift gate: the MojoHaus `license-maven-plugin`
  (`add-third-party`, pinned `LICENSE_PLUGIN_VERSION` in the Makefile)
  regenerates the third-party list directly from each pom's resolved
  runtime dependency tree — no repo-owned generator. The drift check
  diffs the committed `THIRD-PARTY-NOTICES.md` against a fresh
  regeneration and never writes it;
  `make license-inventory-write` updates it deliberately.
  `config/license-missing.properties` is the plugin's missing-file
  triage path: the recipe wires `-Dlicense.missingFile` and
  `-Dlicense.useMissingFile=true`, but the file itself is INTENTIONALLY
  ABSENT from the tree — every runtime dependency self-reports a license
  today, so nothing to triage exists; if a dependency ever omits
  `<licenses>`, `failOnMissing=true` fails the lane until the omission is
  triaged by deliberately creating the file. The former Python generator (and, before that,
  the reviewed Java port in the closed PR #204) was removed at the
  owner's direction: the plugin's native output lists POM-declared
  license names as-is and makes no SPDX-validity claims, which removes
  the entire marker/validation surface by design.

  `make adapter-test` is the only JUnit gate target (adapter-coverage runs the
  same suite for measurement, not as an extra gate): JUnit schedules the test methods
  in parallel (`src/test/resources/junit-platform.properties`) and the target
  derives the pool from CPU count (capped at 8, 1.5 GB heap per slot — the
  lane runs in-JVM javac compilations, and 1 GB per slot OOMs
  intermittently at four parallel slots, 512 MB per slot OOMs under
  four parallel initializations;
  `ADAPTER_TEST_PARALLELISM=N` overrides). SootUp scene tests are tagged
  `sootup` and run in their own surefire execution with a fixed 6 GB heap and
  parallelism 2 (one scene needs ~3 GB of ASM-materialized classpath;
  measured: 1–3 GB heaps OOM the lane), so a green run always reports the
  full execution count across the three report directories. Lane
  convention (#206, owner rulings 2026-12-09): a test cell that builds a
  SootUp scene — one-arg `analyze(context)`, `analyzeSourceArchive`,
  `SootUpBaseGraphProvider` direct, `SootUpInputLocationFactory.createView`
  (any direct JavaView construction), or a CLI path to them — carries
  `@Tag("sootup")`. Method-level tagging is always acceptable; class-level
  is the terse form for classes whose every cell builds a scene; mixed
  classes tag their scene cells only, leaving their cheap non-scene
  cells in the fast default lane (coverage is NOT the reason: the
  sootup execution carries the JaCoCo agent too, so class-tagged cells
  still write execution data — the boundary is the lane budget, the
  fixed 6 GB heap / parallelism 2 that cheap cells have no reason to
  pay). On a
  memory-constrained host,
  `JAVA_TOOL_OPTIONS=-Djunit.jupiter.execution.parallel.enabled=false make
  adapter-test` runs the same suite serially.
- Zero edits to existing tests unless the plan sanctions one explicitly.
- Pre-push adversarial reviews are FULL-tree sweeps, not round-
  verifications. When a review finding is fixed, the pre-push
  subagent must (a) verify the round's fixes, (b) re-hunt the fixed
  bug's CLASS across the entire codebase (every sibling site of the
  same pattern, not just the flagged site or the changeset — the
  maskStringLiterals family produced findings in four consecutive
  #242 rounds because fixes stayed site-scoped), (c) audit every
  prose claim the diff's comments make against the code, and (d)
  probe test fixtures for pins-nothing defects (a cell whose
  fixture lacks the canonical import pins nothing — K127b's first
  draft, then K123, both caught late by CodeRabbit instead of by
  us).

- If PMD forces a helper placement change, keep behavior identical and
  document the placement in the commit message.

## Before pushing
Post `@coderabbitai full review` on the pull request after pushing, and
verify the findings are dispositioned before merging. Front-load review
findings (plan -> adversarial plan review -> implement -> independent change
review) instead of paying one public review cycle per batch.

## Capture harness lanes (#308 rebuild; cross-links)
- The Spring capture harness lives in `tools/capture/` — SIX Java-8,
  default-package, reflection-only files (`CaptureMain`,
  `ContainerSurface`, `CandidateScanner`, `BindingScanner`,
  `GenericQualifierMatcher`, `FactoryProductRules`), never compiled by
  Maven: the test lanes compile them under `--release 8` into a scratch
  dir outside `target/`, so the BUNDLE-wide JaCoCo line floor (>=0.85,
  stated bundle-wide, never per-module) is unaffected. Every
  HARNESS-listing lane must carry all six (an empty-classpath compile
  fails any missing file — the mechanical enforcement); the S1 smoke
  lane boots probe sources instead and carries no HARNESS list.
- Six lanes in `make adapter-test`: S1 smoke (`CaptureLaneS1SmokeTest`,
  1), `BootAndCandidateLaneTest` (49), `BindingRulesLaneTest` (44),
  `GenericMatcherLaneTest` (85), `FactoryProductLaneTest` (32),
  `AssemblyLaneTest` (5, the integration/loader round-trip lane). A cell
  that builds a SootUp scene carries `@Tag("sootup")` (#206); the
  capture lanes do not.
- PR granularity / LOC thresholds for the harness family (receipts in
  the slice plans): S2 2.02k, S3 2.097k, S4 2.19k (two stacked PRs),
  S5 1.789k, S6 453 net code+test (against a ~1.0k budget — the only
  slice under budget; receipt in PLAN-376). The bare figure per PR is
  ~2k;
  measured overages up to ~10% were receipted in the PR body rather
  than split (the fallback split criteria: constructor-selection or
  cleanly separable rule families, never mid-review contract changes).
  Plans: `docs/plans/PLAN-371.md` … `PLAN-376.md`; resolution record and
  the consolidated residual ledger: `docs/resolutions/RESOLUTION-308.md`
  (residuals tracked in #385–#391, #287, #297, #374).
- The envelope schema is FROZEN by S2's writer (bare
  `{schemaVersion: "0.1.0", candidates, resolvedBindings}`, loader-
  primary spellings); a change is a cross-slice contract review, and the
  adapter-side `AnalysisContextLoader` must keep accepting it without
  adapter changes (`AssemblyLaneTest.h12`…`h12c` pin the seam).

## Document hygiene

- Implementation plans live in `docs/plans/PLAN-<issue>.md` and resolution
  records in `docs/resolutions/RESOLUTION-<issue>.md`. Commit them there
  from the start; the repository root is for permanent files only (README,
  AGENTS, build config).
- Documents worth keeping — plans, resolutions, evidence receipts — are
  committed under `docs/`. Ephemeral working documents (scratch probes,
  drafts, throwaway notes) are not captured in git: keep them outside the
  tree or in an ignored directory, never at the root.
