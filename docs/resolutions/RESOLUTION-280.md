# RESOLUTION-280 — the closed-unmerged PR #280 post-mortem and the split methodology

Issue: project-lightpath/java-analysis-adapter#280 (closed unmerged).
Branch/PR: #280 (124 commits, 18 CodeRabbit rounds before the owner
closed it unmerged and drove four stacked domain PRs from sub-issues
#300-#303 under #243 — REBUILT FRESH off main, not sliced from #280's
tree: the owner ruled on 2026-12-17 that slicing the CI-green
reference tree would transplant its patched-on review-loop debt; see
rule 1 below).
Carrier note (2026-12-22): this document is the durable in-repo record
of the split methodology previously receipted only in local tooling;
AGENTS.md's "PR granularity" section points here.

## The loop shape (what happened)

A PR whose diff exceeds ~2k lines, or whose review loop passes ~10
CodeRabbit rounds, is at risk of entering a self-sustaining review
loop: every fix spawns follow-up findings against a re-read of the
entire diff, receipts accumulate on anchors that cannot move, and the
loop has no natural terminus inside the PR. When the shape appears
(rounds that never reach zero findings, a diff nobody can hold in
mind, threads re-raising receipted residuals), STOP and propose the
split to the owner rather than fixing into the spiral.

## The split methodology (the load-bearing rules, each learned the hard way)

1. Slice the CI-green reference tree into one-squashed-commit domain
   PRs; never redo reviewed work. (OWNER EXCEPTION, 2026-12-17: for
   the #243 split, sub-issues #300-#303 were REBUILT FRESH off main
   instead — the reference tree carried patched-on review-loop debt a
   sliced diff would transplant. Steps 2-7 below still apply to a
   clean-slate rebuild.)
2. Sub-issues under the parent issue, scope captured BEFORE cutting.
3. Cell/test ownership assigned by METHOD NAME, never bare K-ids.
4. Hunk-level ownership contracts for shared files.
5. Compile-dependency call-graph closure traced before cutting (a
   "3-helper" hoist was really 18 methods + a constant across 10
   files).
6. Two adversarial review rounds on the ISSUE BODIES themselves (then
   a cross-boundary pass) before cutting any branch — ~2 hours that
   preempts dozens of bot rounds.
7. Pitfall sections per sub-issue, covering the bot's re-finding
   patterns: receipted residuals need tracker-issue links; it probes
   its own examples by run; "bounded by contrivedness" never survives
   its verify step; it reads assertion messages for stale prose.
