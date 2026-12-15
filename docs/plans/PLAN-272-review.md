# PLAN-272-review — CodeRabbit review follow-up on PR #272 (#258 part C)

Trigger: the first full CodeRabbit review landed 2026-12-14T23:52:22Z (head
`c65a5978`, 77 files). Three inline review comments and one nitpick. This
plan triages all four against the #258 record (PLAN-258 on
`issue-258-spring-binding-metadata`, closed PR #265; RESOLUTION-258; the
11-round plan-review and 4-round implementation-review history), fixes the
actionable ones, and records dispositions. No production change is
proposed: two findings are documentation-reference fixes in
RESOLUTION-258.md, four are additive `expectedAbsent` entries in existing
e2e fixtures (strengthening characterization cells that `assertMatches`
currently under-pins because it permits extra facts —
`E2eScenarioSidecar.java:277-296`).

Consolidated (coordinator-directed) from the two draft plans:
this document supersedes PLAN-258-review-followup.md; it folds in the
round-1 adversarial sweep findings (G3/G8 sibling cells, part-B boundary)
and the empirical probe receipts below.

## Triage

### CR-1 (Minor, `docs/resolutions/RESOLUTION-258.md:5`) — VALID, FIX

**Finding:** "Provide a retrievable reference for PLAN-258." The plan path
`docs/plans/PLAN-258.md` is absent at this revision and at the merge base
(`ba15647c`, this stack's branch point; verified `git ls-tree`); readers
cannot retrieve the plan or the acceptance criteria cited later.

**Triage against the record:** PLAN-258.md exists on branch
`issue-258-spring-binding-metadata` (closed PR #265, tip `785c073d`, where
commit `8b85a09a` introduced the plan) and is also carried by Part A's
branch `issue-258-capture-harness` (PR #269, introduced there in
`c221a86e`), which delivers it to `main` at the stated path when it
merges. The reference is therefore true of the final assembled state but
not of this PR's standalone tree.

**Fix (CodeRabbit's option 1, link to the retained revision):** qualify the
reference in RESOLUTION-258.md line 5 with the retained revision (branch +
PR #265 tip `785c073d`) and note that PR #269 carries the plan into `main`
at that path. Deliberately NOT duplicating the 550-line plan into this PR:
Part A already adds the identical file, and the split's deliverables stay
one-per-PR.

### CR-2 (Minor, `docs/resolutions/RESOLUTION-258.md:11,45-46`) — VALID, FIX

**Finding:** "Distinguish delivered tests from the other acceptance parts."
The "What landed" section describes the capture harness
(`tools/capture/SpringBindingMetadataCapture.java`, absent from this tree —
verified) and the "Tests cover both cases" bullet claims the H-lane (28
harness-lane cells) and "G1–G8 (11 new e2e scenarios)" — none of which are
in this checkout. This PR adds nine scenario directories; the
`spring-binding-contradictory` and `spring-binding-duplicate` directories
already exist at the merge base (delivered by Part B, PR #271 — verified
`git ls-tree ba15647c`).

**Triage against the record:** PLAN-258 D4/F11 split acceptance across the
three PRs; the resolution record describes the WHOLE #258 landing, but the
counts and checkout attribution were written for the pre-split single PR
(#265) and not updated for part C's standalone tree.

**Fix:** attribute the harness + H-lane to Part A (branch +
PR #269/#265) in both places; correct the scenario count to eleven across
the split with nine new in this PR and the two red cells from Part B at the
merge base.

### CR-3 (Minor, `spring-binding-inactive/expected-facts.json:37`) — VALID, FIX

**Finding:** "Assert that the inactive candidate has no emitted injection."
`expectedAbsent` is empty; the pinned UNRESOLVED fact proves the collapse
arm fires, but nothing rejects a spurious resolved edge to the inactive
candidate at any certainty — `assertMatches` permits extra facts
(`E2eScenarioSidecar.java:277-296`).

**Triage against the record:** the G1 cell (`spring-binding-definite`)
shows the matched-candidate edge spelling is callee
`demo.AccountRepository#<init>` from caller
`spring:injection:demo.AccountService#<init>(AccountRepository)`. A broken
`active`-flag handling (e.g. the `row.active() == Boolean.FALSE` drops in
`BoundedFrameworkModel`) would emit that edge (DEFINITE or POSSIBLE). The
cell currently pins nothing against it — exactly the pins-nothing defect
class AGENTS.md requires probing. Probe receipt (below): the inactive cell
currently emits exactly one fact — the UNRESOLVED abstention — so the pin
is green at the pinned revision and bites on regression.

**Fix:** add one `expectedAbsent` entry —
`relationshipType: dependency_injection`,
`caller: spring:injection:demo.AccountService#<init>(AccountRepository)`,
`callee: demo.AccountRepository#<init>`, certainty OMITTED (full absence
at every certainty; `ExpectedAbsent.parse` allows omission and `violates`
rejects any matching fact). The expected UNRESOLVED fact is untouched and
unaffected (its callee is the distinct `AccountRepository#<unresolved-bean>`
spelling).

### CR-4 (Nitpick, `spring-binding-qualifier-conflict/expected-facts.json:47`) — VALID, FIX

**Finding:** "Also pin exclusion of the unqualified proxy." Same
extra-fact loophole, same shape: the positive expectation
(InMemoryAccountRepository at POSSIBLE) does not detect an incorrect
additional edge to the unqualified repository proxy
(`demo.AccountRepository#<init>`) if the requested-qualifier source-side
filter (`@Qualifier("primary")` vs the unqualified proxy) ever breaks.

**Triage against the record:** RESOLUTION-258's measured-divergence bullet
already states "the G6 requested qualifier filters the SOURCE side too";
this pins that measured behavior in the fixture instead of leaving it
prose-only. The dropped row (qualifier conflict) stays checked by the
existing positive expectation. Probe receipt: the cell currently emits
exactly one fact — the qualified implementor at POSSIBLE — so the pin is
green at the pinned revision and bites on regression.

**Fix:** add the same-shape `expectedAbsent` entry (same caller, callee
`demo.AccountRepository#<init>`, certainty omitted). The entry also guards
against the row-qualifier conflict check
(`BoundedFrameworkModelMetadataMatching.resolvedQualifiersCompatible`)
being by-passed (a surviving row would claim the proxy candidate at
DEFINITE — same spelling).

### SWEEP-1 (round-1 adversarial review) — spring-binding-deselected (G3): SAME CLASS AS CR-3 — VALID, FIX

AGENTS.md weakness-disposition rule: audit every sibling site of the
flagged pattern, not just the flagged site. `spring-binding-deselected`
(G3, `selected:false`) has the identical existence-only exposure: one
UNRESOLVED abstention pinned, `expectedAbsent: []`, and its own note says
it collapses to the same all-deselected arm as G3b. Probe receipt: emits
exactly one fact (the UNRESOLVED abstention); no source-fallback edge. Fix:
the same `expectedAbsent` entry as CR-3 (same caller, callee
`demo.AccountRepository#<init>`, certainty omitted).

### SWEEP-2 (round-1 adversarial review) — spring-binding-identity-claim (G8): UNPINNED SECOND-EDGE ABSENCE — VALID, FIX

The fixture pins only the DEFINITE `demo.InMemoryAccountRepository#<init>`
fact, yet its evidence carries `candidateCount: 2`; the sibling
two-active cell shows the adapter can emit one fact per candidate. Probe
receipt (resolves the review's "probe it, don't assume"): the cell emits
EXACTLY ONE fact — the DEFINITE identity-claimed edge; no
`demo.AccountRepository#<init>` edge is emitted at any certainty. That
exclusion is precisely the fixture's "guard scope is contradictory rows
only" claim (declared residual, R9-1) — currently prose-only. Fix: pin it
with the same-shape `expectedAbsent` entry (same caller, callee
`demo.AccountRepository#<init>`, certainty omitted).

### SWEEP-3 (round-1 adversarial review) — part-B boundary: OUT OF SCOPE, DECLINE WITH RATIONALE

`spring-binding-contradictory` (Part B, PR #271's tree, pre-existing at the
merge base) emits only the X edge (`demo.AccountRepository#<init>` at
POSSIBLE); its Y-edge absence (`demo.InMemoryAccountRepository#<init>`) is
unpinned — the same class. Declined HERE: the file belongs to PR #271's
changeset ("zero edits to existing tests unless the plan sanctions one" —
this plan does not sanction it), and editing #271's cells inside #272
muddies the stack. Recorded as a follow-up candidate for the #271 session
(passed to the coordinator with this plan).
`spring-binding-duplicate` (also Part B) fully pins its single candidate —
no exposure. The remaining seven Part-C cells were sweep-verified closed
(absent/definite/unjoinable/index-mismatch/two-active pin their only
emitted facts; the emitted sets are singletons or fully pinned — probe
receipts below).

### Pre-merge checks — NO ACTION

Title check passed. Description / Linked Issues / Out of Scope checks are
skipped ("no linked issues found"): #258's GitHub linkage sits on the split
(PR #269/#271/#272) and acceptance closure spans a second repo (PLAN-258
D4/F11), so auto-closing #258 on this PR's merge would be wrong even if
linkage existed. Disposition only; no change.

## Empirical probe receipts (round-1 discovery run, scratch, uncommitted)

Method: a caller-only `expectedAbsent` entry
(`{relationshipType: dependency_injection, caller:
spring:injection:demo.AccountService#<init>(AccountRepository)}`, callee
omitted so every emitted fact for that caller violates) was scratch-added
to all eleven spring-binding sidecars; `make e2e-test` ran the full
scenario suite (97 tests, 11 expected red cells, 1:44 min); files were then
restored (`git status` clean except the plan documents). This proves both
required properties at once:
- **Bite:** every probe cell went red naming its emitted facts — the
  absence machinery is exercised and fails loudly on a matching fact.
- **Emission sets** (per scenario, the complete DI emission for the pinned
  caller): absent → `demo.AccountRepository#<init>` POSSIBLE (pinned);
  definite → `demo.AccountRepository#<init>` DEFINITE (pinned);
  deselected → UNRESOLVED abstention only (pin SWEEP-1 green);
  duplicate → `demo.AccountRepository#<init>` POSSIBLE (pinned, Part B);
  identity-claim → DEFINITE identity edge only (pin SWEEP-2 green);
  inactive → UNRESOLVED abstention only (pin CR-3 green);
  index-mismatch → `demo.AccountRepository#<init>` POSSIBLE (pinned);
  qualifier-conflict → qualified implementor POSSIBLE only (pin CR-4
  green); two-active → both edges (pinned); unjoinable →
  `demo.AccountRepository#<init>` POSSIBLE (pinned); contradictory → X edge
  only (SWEEP-3, out of scope here).
Because each pinned cell's emission is a singleton (or fully pinned), the
new `expectedAbsent` entries are provably non-vacuous at this revision:
each names a spelling the cell's arm CAN produce (its G1/G5a siblings emit
exactly that spelling) but currently does not.

### Probe scope (declared)

The discovery probe pinned the DI emission of the synthetic
`spring:injection:` caller only — the dimension the four findings target.
Two adjacent dimensions are deliberately out of scope here:
- **Provider facts:** each scenario's sources also carry an ordinary call
  (`AccountService#create → accountRepository.save`) whose provider edges
  are unpinned by these cells; that is the characterization suite's
  established scope split (binding-arm cells pin the binding arms; provider
  call edges are pinned by the PLAN-102 C-cells), not a new gap this review
  round introduces.
- **Unexpected diagnostics:** `assertMatches` asserts expected diagnostics
  exist but does not reject unexpected ones — a suite-wide property
  (observed also in the pre-existing cells), partially self-guarding
  because diagnostics are scan-global and block DEFINITE promotion, which
  would fail the definite/identity-claim cells' pinned DEFINITE facts.
  Recorded; not in scope for a fixture-strengthening round.
No other relationship type is plausibly emitted from the synthetic
`spring:injection:` caller, so the `dependency_injection`-typed absent
entries close that caller by construction.

## Implementation steps

1. Apply the six edits: four `expectedAbsent` entries (deselected,
   inactive, qualifier-conflict, identity-claim) + two RESOLUTION-258.md
   passages (CR-1 reference, CR-2 attribution/counts).
2. Gates: `make adapter-test` (zero failures) and `make java-lint` (zero
   findings) under the pinned Temurin 17.0.21.1 (heavy runs offloaded to
   helios08 where available; local otherwise — the e2e lane already ran
   locally in 1:44 min). No production file changes → no coverage-floor
   risk, but the adapter-coverage lane runs in CI on the pushed head
   regardless.
3. Commit as one review-followup commit (fixtures + resolution wording +
   this plan; no production change, so no RED/GREEN split — the RED proofs
   are the scratch probe receipts recorded here, matching the #271
   sibling's PLAN-271-review precedent where the RED step was also
   scratch-verified for characterization strengthenings).
4. Push to `issue-258-characterization-scenarios` (no force-push; verify
   remote head is still `c65a5978` first).
5. Reply inline to the four CodeRabbit comments with the dispositions and
   commit SHA; note the two sweep pins and the SWEEP-3 handoff in the
   relevant replies. Do NOT resolve threads without authorization.
6. Re-arm the PR watch; loop on CodeRabbit's re-review.

## Blast-radius statement

Zero production code changes. Zero diagnostics. The four `expectedAbsent`
additions only ever STRENGTHEN existing cells (a stronger cell can only
fail, never fabricate a DEFINITE). The RESOLUTION-258.md edits are
documentation-only. Scan-global certainty behavior is untouched.
