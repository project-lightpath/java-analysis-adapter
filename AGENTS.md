# AGENTS.md — java-analysis-adapter

Guidance for AI agents reviewing and changing this repository. This is a
living document: when a review cycle reveals a new failure class, add it
here. Rules only — a line belongs here only if a future session must act
on it; history and receipts go to docs/plans, docs/resolutions, or the
PR record, not this file.

## PR granularity (from the #243/#280 post-mortems; HARD THRESHOLD 2026-12-17)
A multi-item issue split into ONE PR accumulates its TDD receipts across
every review round until the loop has no natural terminus (#243: 117
commits / 9 rounds; #280: 124 commits / 18 rounds, closed unmerged).
Chunk instead:
- One PR per heavy lift (the plan's own item numbering is the split).
- A blocking defect found while a PR is open is fixed on that SAME PR
  before merge; stacked PRs are reserved for follow-up work after the
  predecessor has merged.
- Never split a PR mid-review-loop: the bot's thread resolutions and
  receipts are anchored to the PR and cannot move.
- The repo squash-merges: a PR branch's commit count is reviewable
  history only, but every extra round on a big PR re-reads the whole
  diff against the bot's per-PR Fair-Usage budget.

**HARD WARNING: a PR whose diff exceeds ~2k lines, or whose review loop
passes ~10 CodeRabbit rounds, is at risk of a self-sustaining review
loop — every fix spawns follow-up findings against a re-read of the
entire diff, and receipts accumulate on anchors that cannot move.**
When you notice the loop shape (rounds that never reach zero findings,
a diff nobody can hold in mind, threads re-raising receipted
residuals), STOP and propose the split to the owner — do not spend
another round fixing into the spiral. The split methodology (the
seven load-bearing rules) is receipted in
docs/resolutions/RESOLUTION-280.md, including the 2026-12-17 owner
exception: the #243 sub-issues (#300-#303) were REBUILT FRESH off main
rather than sliced from the debt-carrying reference tree.

## Standing CodeRabbit resolution loop (owner prompt of record, 2026-12-15)
The owner's standing prompt for addressing unresolved CodeRabbit threads on
any PR in this repo. The mandatory sibling sweeps, empirical probes, and
pre-push fresh-eyes pass are what catch a round's edge findings before
the bot does.

> Address unresolved comments. Triage the findings and consolidate the
> changes in a plan. The plan must, for EVERY finding: (a) restate the bot's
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
> pins), grounded in facts against the actual code. Loop over these reviews with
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
whitespace — receipted in docs/plans/PLAN-340-CR1.md, PR #340
rounds 3-5). Regex for Java syntax
requires an explicit owner-receipted justification per site. Distinguish
PARSE (robust, no compile sensitivity — the right mechanism for gates and
admission decisions) from COMPILE (build-failed-chain-sensitive — why the
mint channel stays textual-authoritative with the javac index advisory).
Import-line matching (a much simpler grammar) is not covered by this ruling.

## Inline comments: rules, not receipts (owner ruling, 2026-12-25)
Code comments and javadocs state the CONTRACT — the rule the code follows,
the JLS citation, the invariant, the failure direction. They never narrate
the review history: round numbers, bot thread IDs, FIX_/RED_/GREEN_ commit
labels, probe narratives, "receipted by" citations, and provenance
paragraphs all belong in docs/plans, the resolution record, or the commit
message — not inline. A comment that tells how the code came to be instead
of what it does is a finding in every review pass (the PR #397 audit
receipted ~418 such lines across 21 sites, ~62% of added src/main comment
lines). Review agents must not request or add provenance paragraphs;
probe receipts go in cell javadocs only where the test's discrimination
depends on them, one line, everything else in docs/plans.

Comment style (owner ruling, 2026-12-25 — the ADHD-reader standard): write
every comment for a reader who skims. FIRST LINE = the rule, the whole
rule ("X declines Y"; never "This method was written to..."). One idea per
comment block; one sentence per line where possible. Cut every word the
rule survives without: no preamble ("Note that", "It is worth mentioning"),
no recap of what the code just said, no closing pleasantries. If the
comment needs numbered sub-points, the method is probably too long —
flag it in review instead. A reader who reads only the first line of
every comment must still know the contract.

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
  incomplete-scan visibility): suite fixtures resolve from the SOURCE
  tree, never the maven-copied tree — the rule, the #231 receipt, and
  the java25 residual live in "TDD and gates" below.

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
- TDD is red -> green -> refactor: write the failing test (red), make it
  pass with the minimal change (green), then refactor under the green
  tests as its own commit. The repository records this as RED_nn /
  GREEN_nn / REFACTOR_nn / EVIDENCE_nn commits: RED holds the failing
  tests (plus, if unavoidable, a behavior-neutral compile stub,
  documented in the message); GREEN the minimal fix; REFACTOR
  behavior-identical restructuring (never mixed into GREEN or EVIDENCE);
  EVIDENCE the gates run, floor raise, and evidence receipts. TDD applies
  to production code and its tests only; documentation commits (plans,
  resolution records, evidence receipts, AGENTS.md) need no red-first
  cell and land as ordinary commits (owner direction, 2026-12-08).
- Gates after every item, mandatory, all must exit 0:
- `make adapter-test` — the only JUnit gate target; zero failures is the
  pass condition. There is no test-count check: the coverage floor is
  the only regression gate for test adequacy (owner direction,
  2026-12-08). The java25 lane's zero-test visibility lives in the
  coverage lane, NOT the pom: surefire's `failIfNoTests` (pinned on
  the pom's java25-test execution) does NOT fail a group-filtered
  java25 run that selects zero tests (probed in #230 E1; the pom
  comment carries the receipt) — a `-Dtest=` filter matching nothing
  still fails natively via `failIfNoSpecifiedTests`. The real
  zero-test guard is `make adapter-coverage`, whose recipe requires
  repopulated `TEST-*.xml` with executed tests in
  `target/surefire-reports-java25` before enforcing the floor;
  standalone `make java25-e2e` has no such check, so its CI job can
  pass with zero tests. The suite runs JUnit-parallel with a pool derived
  from CPU count (capped at 8, 1.5 GB heap per slot — the lane runs
  in-JVM javac compilations, which OOM at smaller per-slot heaps;
  `ADAPTER_TEST_PARALLELISM=N` overrides; on a memory-constrained host
  `JAVA_TOOL_OPTIONS=-Djunit.jupiter.execution.parallel.enabled=false`
  runs the same suite serially). A green run reports the full execution
  count across the three report directories (default, large-archive,
  sootup).
- `make java-lint` — Maven plus the in-process PMD analysis under a
  digest-verified Temurin 17.0.21.1 (the GodClass metric diverges
  across JVM majors, #64; `JDK_BOOTSTRAP=<java-home>` supplies a
  version-verified JDK instead of the bootstrap download).
- `make adapter-coverage` — the same suite under the JaCoCo agent
  (reaching the default, large-archive, AND sootup executions), both
  JDK digests pinned, enforcing BUNDLE LINE COVEREDRATIO >= 0.85
  natively via JaCoCo's `check` goal (`check@coverage-floor` in
  pom.xml), excluding `ManualAnalysisMain` (#75; floor derived from the
  measured 86.07% baseline). A merge-blocking required CI check. The
  java25 execution joins the denominator under the pinned JDK 25,
  appending to the same `target/jacoco.exec` under two fail-closed
  guards: `-Dmaven.main.skip` (never recompile main classes under 25)
  and a before/after digest of `target/classes` (a recompile changes
  class-ids, orphans the 17-pinned sessions, and silently loses
  coverage).
- SootUp scene tests carry `@Tag("sootup")` and run in their own surefire
  execution with a fixed 6 GB heap and parallelism 2 (one scene needs
  ~3 GB of ASM-materialized classpath; smaller heaps OOM the lane). A
  cell that builds a SootUp scene — one-arg `analyze(context)`,
  `analyzeSourceArchive`, `SootUpBaseGraphProvider` direct,
  `SootUpInputLocationFactory.createView` (any direct JavaView
  construction), or a CLI path to them — carries the tag. Method-level
  tagging is always acceptable; class-level is the terse form for
  classes whose every cell builds a scene; mixed classes tag their
  scene cells only, leaving cheap cells in the fast default lane (the
  boundary is the lane budget, not coverage — the sootup execution
  carries the JaCoCo agent too, so tagged cells still write execution
  data).
- `make supply-chain-scan` — generates CycloneDX SBOMs for both poms and
  runs Trivy against the with-tests SBOMs, failing on
  MEDIUM/HIGH/CRITICAL. The scan definition lives only in the make
  recipe (CI's digest-pinned setup-trivy action is purely the
  installer). Gate scripts are the tools' native features, not
  repo-owned validators: `tools/gates/` holds ONLY the awk
  triage-guard program (`trivyignore_guard.awk`, invoked by the scan)
  and its bash matrix runner (`make trivyignore-guard-test`). Triage
  entries in `.trivyignore.yaml` carry
  `id`, `expired_at`, and a reviewed `statement`; Trivy 0.72.0 honors
  `expired_at` natively (an expired entry stops suppressing and the
  scan fails if the vulnerability is still present).
- `make license-inventory` — the license attribution drift gate: diffs
  the committed `THIRD-PARTY-NOTICES.md` against a fresh MojoHaus
  `license-maven-plugin` regeneration (pinned
  `LICENSE_PLUGIN_VERSION` in the Makefile; the recipe wires
  `-Dlicense.missingFile` and `-Dlicense.useMissingFile=true`; never
  writes the list —
  `make license-inventory-write` updates it deliberately). If a runtime
  dependency ever omits `<licenses>`, `failOnMissing=true` fails the
  lane until the omission is triaged by deliberately creating
  `config/license-missing.properties` (intentionally absent today —
  every dependency self-reports a license).
- Suite fixtures resolve from the SOURCE tree (`src/test/resources/e2e`)
  — `E2eScenarioSuiteTest` and `E2eFixtureSupport` are the consumers;
  no code path reads the maven-copied tree (#231: Maven's incremental
  resource copy never deletes removed scenario directories, so a renamed
  or removed scenario silently kept executing from a stale target copy).
  Residual: `Java25EndToEndTest`'s `/java25-e2e` fixtures still resolve
  from the copied tree but name their fixtures directly (no discovery),
  so the phantom arm cannot fire there — re-check at the next
  java25-fixture rename.
- NEVER edit source files while a gate is running (FIX_05 receipt,
  2026-12-24): a mid-`adapter-coverage` edit (even comment-only —
  LineNumberTable shifts) woke the workspace language server, which
  rewrote 29 target/classes files DURING the phase-1 default-lane fork;
  the rewritten bytes orphaned the 17-pinned session for the wildcard
  family (0.83 vs the 0.85 floor, WildcardBindingUniverse at 0 covered).
  The recipe's digest guard covers only the java25 phase — phase-1
  mid-fork rewrites sail past it. Freeze the tree before the first
  gate; comments and javadocs count as edits.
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
