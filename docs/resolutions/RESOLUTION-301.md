# RESOLUTION-301 — Observer strict correlation + witness map (243-B)

Fresh TDD build off main @ `cba4a2df` (includes merged #325/#300).
Branch `243-b-observer-fresh`. The plan loop closed at 92/100 (five
adversarial rounds, PLAN-301 §7). No code, hunks, or fixtures were
copied from the closed #280 tree; its review threads are cited as
requirement sources only.

## Delivered (design D1–D7, cells C1–C13)

| Item | Commit | Receipt |
|---|---|---|
| PLAN + 5 review rounds | `cedfa11a` | PLAN-301.md §7 (92/100, IMPLEMENT) |
| D5 inherited member-type shadow at the shared admit decision | `390ed4e2` (RED) / `ca7aab3e` (GREEN) | C8/C9/C10 red→green; C13 pin; 18-file signature ripple receipted in the commit |
| D1 strict retry (`JavacStrictMemberCorrelation`, PMD-forced extraction) | `a8cfc968` (RED) / `54317ff9` (GREEN) | C1/C2/C2b/C3; K125 stale-prose rewrite; the memo recursive-update fix (SPI stack receipt) |
| D2 comment-corrupted identity recovery (thread 4950954466, FIX arm) | `7a94979e` (RED) / `6ef543d8` (GREEN) | C4 (the new base-file fixture arm) / C4b; the \u0001-tagged render invariant |
| D4 `textSignatureKey` single-sourcing | `9218b606` (REFACTOR) | the extraction preceded the guards that consume it (round-4 fold) |
| D3 same-CU mixed-domain twin guards | `f8ed9c3a` (RED) / `a20cac7f` (GREEN) | C5/C6 red→green; C7 boundary pin; `childDeclaresKey` complexity extraction |
| D6 inactive-child observer pin (thread 4923679865 sibling, DEFAULT disposition) | `0ff60b72` (RED) / `27ffc213` (GREEN) | C11 + active/null/no-row fail-open controls; `InactiveWitnessTypes` PMD extraction; divergence receipts |
| D7 scan-local child index | `d2492dac` (REFACTOR) | verdict-identical; no unresolved-result cache (the pair-poisoning receipt) |
| C12 scan-locality pin | `1df92bad` | the no-RED rationale + the still-emits assertion |
| C2 fixture sharpening | `e76ccbba` (FIXUP) | a single-member group short-circuits before the bijection — the mutation run caught the pins-nothing shape |

## The 4950954466 bounding decision (receipted)

**FIX**, not the follow-up escape hatch: (a) the thread is routed to
this PR with a concrete fix prompt; (b) D1 makes the residual
load-bearing — deferring would leave the routed shape regressed
relative to main; (c) the fix is position-proven (file, owner, name,
kind, declaration-window), never a bare cross-file text comparison;
(d) the issue body's default-disposition rule applies and no owner
escalation exists. The re-pin is AGENTS-sanctioned: C4/C4b expect
suppression with Certainty ASSERTIONS, never prose.

## Mutation receipts (P11, all run-verified, each reverted)

| Mutation | Predicted red | Observed red |
|---|---|---|
| (a) retry trigger disabled | {C1, C2, C2b, C3} | {C1, C2, C2b, C3, **C4**} — C4's base needs the retry to canonicalize (a legitimate downstream, receipted) |
| (b) owner-scoping removed | {C2} | {C2} exactly (after the fixture sharpening) |
| (c) recovery disabled | {C4, C4b} | {C4, C4b} exactly |
| (d) base-side twin killed | {C5} | {C5} exactly |
| (e) child-side twin killed | {C6} | {C6} exactly |
| (f) same-CU gate removed | {C7} | {C7} exactly |
| (g) inherited-shadow extension reverted | {C8, C9, C10}; C13 green | exactly that |
| (h) inactive filter removed | {C11} | {C11} exactly |
| (i) divergent textSignatureKey render | {C5, C6} | **Not runnable as a uniform mutation**: the renders are single-sourced BY DESIGN — mutating the one source diverges them together. The hazard is guarded structurally: `textSignatureKey` has exactly three call sites (the fallback arm, the base-side twin input, the child-side twin input), verified by search; the (d)/(e) mutations prove the guards depend on the renders. |
| (j) veto site scope flipped to BODY | {C13} | {C13} exactly |

## Probe receipts (run, never by inspection)

- P1–P6, P10/P10b: pre-plan, PLAN-301 §1.
- **P7** spaced-qualified annotation residue: NONE — the C5 shape with
  `@ jakarta . enterprise . event . Observes` still suppresses (base=0);
  no cleaner fix needed.
- **P8** recovery boundaries: the ERROR-TYPE arms are distinct and both
  run-verified. (1) An unrelated error-typed SAME-NAME overload outside
  the override's window does not block the recovery (P22a — the window
  filter runs first; the error sibling abstains on its OWN
  `error_type_member` evidence from the standard group correlation).
  (2) The recovery's own arm — a comment-corrupted override whose SOLE
  WINDOW SURVIVOR is error-typed — keeps the ORIGINAL
  `comment_corrupted_parameters` abstention (F7's pin cell asserts the
  evidence attribute; never a fabricated canonical key, and distinct
  from the standard correlation's `error_type_member`). The
  zero/multi-survivor arms are `!= 1 → keep standard` branches,
  fail-closed by construction (no index arithmetic anywhere in the
  recovery).
- **P14** D6 matcher arithmetic: an unqualified row spelling resolves
  against the type's own file (same package) and drops the witness;
  prefix-overlap (`MyChildP14` vs `ChildP14`) and generic-argument rows
  match NOTHING (fail-open keeps the witness).
- **P15** malformed twin fail-open: the twin guards perform map lookups
  only — no substring/index arithmetic exists to probe; `baseKeyNames`'
  existing fail-open is untouched.
- **P16** same-CU path normalization: the gate fires under the macOS
  `/var → /private/var` symlink (absolute-normalized identity).

## Gates (by exit code, final tree)

- `make adapter-test` EXIT=0 — zero failures across all three lanes.
- `make java-lint` EXIT=0 — PASS (no findings outside the reviewed
  baseline; the GodClass placements documented per AGENTS:
  `JavacStrictMemberCorrelation`, `InactiveWitnessTypes`, the
  `childDeclaresKey`/`childWitnessEvidence` complexity extractions).
- `make adapter-coverage` EXIT=0 — "All coverage checks have been met"
  (the 85% line floor, the mixed-JVM union).

## Pre-push review receipts

- **Implementation-alignment review** (fresh subagent, 2026-12-17):
  confidence 91/100, READY. Every D1–D7 item, cell, TDD commit, and
  receipt verified aligned; 5 MINOR + 2 NIT findings, all folded:
  the veto site's adjacent-comment scope-word collision reworded
  (ArcVetoScanning); the D2 error-type guard's broader-than-plan scope
  receipted in the javadoc (candidates-before-window, the safe
  direction, the standard path's mirror); the D6 signature-replacement
  deviation receipted in PLAN-301 (the old form had one caller — a
  delegating overload would be dead code); PLAN-301 §7's round-5
  closure entry added (92/100); the FIXUP hash added to this table.
  The P11(i) structural disposition is queued for the PR body.
- **Fresh-eyes full-diff review** (fresh subagent, 2026-12-17):
  confidence 91/100, READY. No BLOCKER/MAJOR. Verified-sound by run
  and by code: no new regex/name-arithmetic surfaces, the build-failed
  chain structurally dead, the identity recovery cannot fabricate
  (owner-scoped direct members + window singleton + error-type
  fail-closed), the twin guards' domain logic, the memo
  concurrency fix (both re-entry sites consult strictly different
  shrinking keys), the complete 13-consumer sibling sweep, D7
  verdict-identity, and no scan-global diagnostics. 6 findings, all
  folded: (1) the duplicated abstention-code literals now share ONE
  constant each (JavacMemberCorrelation.ABSTENTION_*, minted and
  consumed through it — a rename can no longer silently disable the
  strict arms); (2) the two open equivalence-class cells closed
  (C14: the nested canonicalPathDeclared HEADER arm's chain-only
  decline — the PLAN-246 §B admit-direction residual the D5 arm
  closes; C15: the BODY arm through a real $-enclosing chain — every
  prior BODY cell used a top-level owner); (3) C11's assertion-message
  double-analyses hoisted to locals (the lane's OOM/budget history);
  (4) the recovery javadoc's survivor wording (folded with the
  implementation-review pass); (5) the layer casts receipted safe
  (single concrete subclass, commented at both sites); (6) the test
  file's trailing blank lines removed. Gates re-run green by exit
  code after the folds.

## Documented residuals (decline-direction, unpinned)

- The intra-CU namesake over-suppression on both twin guards (the
  4905615063/4906532066 disposition mirrors).
- Cross-file mixed-domain bijection abstentions keep the extra POSSIBLE
  fact (C7) — narrowed by D2 to non-comment abstentions.
- Profile-inactive children still witness in the observer channel (the
  D6 divergence receipt; the routed thread's contract is active=false
  only) — bounded follow-up scope.
- The D5 site-filter residuals (multi-level chains, implements clauses,
  superclasses outside the selected file set) — shared with the AGENTS
  site-filter precedent.
- The null-owner wrappers (TextLayer13) keep the recorded PLAN-246 §B
  wrapper residual (the inherited arm is inert there by construction).
