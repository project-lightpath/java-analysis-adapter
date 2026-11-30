# RESOLUTION-100 — ADR-0057 conformance: one shortest chain per (symbol, entrypoint)

Issue: project-lightpath/java-analysis-adapter#100
Branch: `issue-100-chain-dedup` from `origin/main` @ `4d65de6`.
Plan: `docs/plans/PLAN-100.md` (2 adversarial review rounds; round 1:
8 findings — 0 MAJOR, 5 MINOR, 3 NIT — all addressed; round 2 verified
all eight and returned 0 design findings).

## What was built

The adapter-owned ADR-0057 presentation contract: for each attested
symbol, ONE representative chain per unique start–end combination —
shortest path, no duplicate graphs — carried additively in the JSON
alongside the full chain enumeration:

- `AttestationReverseChainEntrypoints.select` — the selection rule,
  keyed by root factId: shortest edge count (zero-hop included), tie
  prefer `allEdgesDefinite`, tie first in the deterministic `chains()`
  emission order. The representative is an enumerated chain VERBATIM —
  never synthesized, never certainty-upgraded (#83 passthrough
  doctrine). Output ordered by root factId.
- `AttestationReverseChain.entrypoints()` — a derived accessor (record
  shape unchanged, no canonical-constructor churn); deterministic
  because `chains()` is stored already-sorted.
- `AttestationReverseChainJsonWriter` — emits `entrypoints` after
  `chains`, same chain serialization, additive (ADR-0057's own
  extension rule: "the extension is additive and consumers may ignore
  it"). `schemaVersion` stays `0.1.0`.

The walk, the query ladder, and the assembly seams are untouched.

## Decisions (from PLAN-100, settled against the ADR text)

1. **Additive JSON** (not replace): the full `chains` set stays —
   consumers must be able to see that a pair's every chain contains a
   possible edge; the ADR's extension rule is additive; the demo
   reference keeps the full set in the artifact.
2. **factId keying** (not caller): distinct root facts sharing a
   caller string are distinct ends; on the real Lightwell corpus the
   two are 1:1 (preflight P1), so this matches the demo's presentation
   while staying precise (pinned by E5).
3. **Shortest-by-edges**, certainty only as the tie-break (prefer
   `allEdgesDefinite`), then emission order. Root-bounded `definite`
   is deliberately NOT a tie-break level (matches the demo reference;
   stated so it is not "fixed" later).
4. **Unterminated branches are not deduped** — diagnostics, not
   start–end graphs.

## Preflight evidence

- **P1**: the Lightwell measurement reproduced from the demo artifact
  (`adapter-demo/out/reachability.json` @ pinned refs):
  `SimpleJpaRepository#save` → matched, 24 chains, 11 unique
  (root caller, root factId) pairs; the 6 `POST /api/transfers`
  chains have edge counts [3,3,3,4,4,3] and ALL contain a possible
  edge — the honest representative carries possible edges; the
  tie-break cannot manufacture a definite-looking answer.
- **P2**: ambiguity surface enumerated (ties with certainty mixes,
  shared prefixes, zero-hop roots, distinct roots sharing a caller,
  unterminated shapes). One structural fact discovered while designing
  fixtures: a walked chain can never terminate at a root whose callee
  is the attested symbol (the walk seeds its visited set with the
  symbol — cycle guard), so "zero-hop vs walked to the same root
  factId" is unreachable; zero-hop participation is pinned by E4/E5
  instead (PLAN-100 E5 wording corrected accordingly).

## TDD record

- **RED_100 `90ca25e`**: 9 new E-cells (E1-E5, E7-E10) in
  `AttestationReverseChainQueryTest`, additive S1 assertions in
  `AttestationReverseChainSootupTest`, and the S17 golden updated
  additively (sanctioned by PLAN-100). Behavior-neutral compile stub
  (`entrypoints()` returning `List.of()`) documented in the commit
  message. 7 cells red for the right reason (fixture inventories in
  the failure output matched the plan exactly); E8/E10 green against
  the stub by design (empty-answer cells).
- **GREEN_100 `59d9959`**: minimal implementation at one new seam
  (the selector class) plus the derived accessor and the additive
  writer field. All 48 QueryTest cells + both sootup cells green; the
  hand-derived golden matched byte-for-byte on first run.
- **Refactor step**: assessed, none warranted — the change is already
  factored into its own class; walk/query/assembly untouched;
  `make java-lint` PASS (PMD/CPD zero findings) at GREEN.
- **Floor `66695f0`**: 920 → 929 (9 new cells).

## Mutation receipts (executed, each red under exactly its own mutation)

- (a) shortest flipped to longest ⇒ E1 red (`expected: <3> but was:
  <4>`).
- (b) `allEdgesDefinite` tie-break inverted (prefer possible) ⇒ E2
  red. Boundary observation: the naive mutation
  (`==` instead of `&& !`) is behavior-EQUIVALENT on the E2 fixture
  because the definite chain is also emission-first — only the true
  preference inversion is detectable; the first-wins default already
  covers the ordering dimension (pinned separately by (h)).
- (c) representative re-certaintied (synthesized with
  `allEdgesDefinite=true`) ⇒ E3 red (verbatim + no-upgrade).
- (d) keying by root caller instead of factId ⇒ E5 red (re-scoped in
  REVIEW_100_1: E5 AND E6 red — E6 pins the walked-chain arm).
- (e) zero-hop chains excluded from selection ⇒ E4 and E5 red.
- (f) `entrypoints` omitted from the JSON ⇒ E9 red (and S17).
- (g) `TreeMap` → `HashMap` (ordering dropped) ⇒ E4 red.
- (h) emission-order tie-break inverted to last-wins ⇒ E3 red.
- (i) REVIEW_100_1: selection precedence reordered (allEdgesDefinite
  before length) ⇒ E1b red.
- (j) REVIEW_100_1: tie-break deleted (length-only) ⇒ E2 red, after
  the E2 factId renaming put the possible chain emission-first.

## Gates

- `make adapter-test`: 929 executions (813 default + 1 large + 115
  sootup), 0 failures; floor raised to 929.
- `make java-lint`: PASS (no findings outside the reviewed baseline;
  the change adds no suppressions).
- `make evidence-validate`: validated 10 acceptance criteria.
- Post-merge-of-#99 rebase onto `origin/main` @ `146b94e` (the PR #99
  merge): the only conflicts were the Makefile floor lines (main's
  floor 923 from #99's ManualAnalysisMainTest + this branch's 11
  cells). Rebased head re-verified: adapter-test 934/0 (818 default +
  1 large + 115 sootup), java-lint PASS, evidence-validate PASS.

## Implementation review record

- Round 1 (independent adversarial, Engram-grounded subagent): 5
  findings (1 MAJOR, 2 MINOR, 2 NIT), all addressed red-first in
  REVIEW_100_1 — (1) MAJOR the level-1-vs-level-2 precedence
  (shortest vs allEdgesDefinite) was unpinned: E1b added (a 3-edge
  possible-containing chain beats a 4-edge all-definite chain),
  mutation-pinned by receipt (i); (2) MINOR E2 could not detect
  DELETION of the tie-break (the definite chain was also
  emission-first): E2's factIds renamed so the possible chain sorts
  first, mutation-pinned by receipt (j); (3) MINOR the plan's E6 cell
  had been folded into E5 (only the zero-hop member covered): E6
  added as the walked twin, receipt (d) re-scoped to E5 AND E6; (4)
  NIT E9 now also asserts `entrypoints` before `unterminated`; (5)
  NIT TreeMap NPE on a null root factId documented as unreachable
  (adapter-internal construction always attaches a root). Floor
  929 → 931.
- Round 2: verified complete — 0 addressable findings.

## Residuals

- The `Walk.chains()` comparator's edge-factId concatenation has no
  separator (pre-existing #83 residual; e.g. `["a","b"]` vs `["ab"]`
  alias in the comparator). It cannot make #100 selection
  non-deterministic (the final tie-break is the emission INDEX, a
  total order); recorded in PLAN-100 as a follow-up candidate.
- The demo repo's presentation-level dedup can now be simplified to
  read `entrypoints` (local-only repo; out of this PR's scope).
- The ADR's implementation-plan section (lightwell/architecture !154)
  is auth-gated; the presentation wording was taken from the issue's
  ADR-conformance comment and cross-checked against the gist review
  copy's additive-extension rule.
