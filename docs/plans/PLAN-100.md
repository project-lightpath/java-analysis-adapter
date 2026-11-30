# PLAN-100 — ADR-0057 conformance: one shortest chain per (symbol, entrypoint)

Issue: project-lightpath/java-analysis-adapter#100
Branch: `issue-100-chain-dedup` from `origin/main` @ `4d65de6` (floor on main: 920).

## Problem

`AttestationReverseChainQuery` (issue #83) enumerates ALL root-terminated
chains. Measured on the Lightwell spring-boot-example (@8e2b6d3, adapter
@f1b69b8): `SimpleJpaRepository#save` returns 24 chains reaching 11 unique
entrypoints — 6 chains (edge counts [3,3,3,3,4,4]) end at
`POST /api/transfers` alone. ADR-0057 planned the consumer-facing answer as
one chain per unique start–end combination, shortest path, no duplicate
graphs. Issue #83 delivered the join and the walk but not that presentation
contract: this is an ADR conformance gap, not a feature request.

## Binding sources

- **ADR-0057** (gist d5c489e4d4f4ef13a1cafc20eaf225ba, fetched 2026-11-29;
  the canonical copy in lightwell/architecture !154 is auth-gated and was
  NOT reachable — the gist is the review copy of the same document). The
  ADR body fixes semantics, not serialization. Its own wording on
  extensions (Consequences/Operational): *"Artifacts without a manifest
  remain usable for package and version analysis; the extension is
  additive and consumers may ignore it."* The per-entrypoint presentation
  wording ("one chain per unique start–end combination, shortest path, no
  duplicate graphs") lives in the ADR's implementation plan, which is not
  independently fetchable; the issue-#100 ADR-conformance comment records
  it as the binding contract.
- **Issue #100** (body + the ADR-conformance comment by the owner).
- **Demo repo** `/Users/jgil/go/src/github.com/project-lightpath/adapter-demo`
  `run-demo.sh`: the working reference implementation of the selection rule
  (shortest edge count per root; ties prefer `allEdgesDefinite`; then
  first-emitted order), with the full chain set kept in the JSON artifact.
- **RESOLUTION-83.md / PLAN-83.md**: the contracts this change must not
  break — certainty passthrough (per-edge certainty carried verbatim;
  a definite-only chain and a possible-containing chain are DIFFERENT
  answers), the chain JSON shape, abstention never fabricates.

## Preflight probes (executed before this plan)

- **P1 — the Lightwell measurement reproduced from the demo artifact**
  (`adapter-demo/out/reachability.json`, produced by run-demo.sh at the
  pinned refs): `SimpleJpaRepository#save` → `matched`, 24 chains, 11
  unique `(root caller, root factId)` pairs — root factId is 1:1 with
  root caller on the real corpus. The 6 `POST /api/transfers` chains have
  edge counts [3,3,3,4,4,3] (four of length 3, two of length 4) and every
  one contains a possible edge (`allEdgesDefinite: false`, mixes
  `[d,p,d]`/`[d,p,d,d]`). The honest representative for that entrypoint
  therefore carries possible edges — the tie-break cannot manufacture a
  definite-looking answer, exactly the #83 passthrough doctrine.
- **P2 — ambiguity surface enumerated** (from the walk implementation,
  `AttestationReverseChainWalk`):
  - ties at equal edge count with different certainty mixes (P1 shows the
    all-possible case; a definite-vs-possible tie needs a synthetic cell);
  - chains sharing prefixes (the walk branches per in-edge; paths share
    the start edge by construction);
  - zero-hop chains (roots at the attested symbol itself, emitted before
    walking) — they are the shortest possible chains and must win their
    entrypoint;
  - distinct root facts at the same caller string (not present in the
    real corpus; the walk can in principle emit two roots with the same
    `caller` — e.g. a route fact and a lifecycle fact naming one node);
  - unterminated branches (not chains; diagnostics).

## Decisions

- **D1 — additive JSON.** The document keeps the full `chains` enumeration
  and adds an `entrypoints` array: the representative chain per unique
  entrypoint. Grounded in ADR-0057's own extension rule ("the extension is
  additive and consumers may ignore it") and in the demo reference (full
  set stays in the artifact). Replacing `chains` would break the #83
  certainty contract's evidence surface (consumers must be able to see
  that a pair's every chain contains a possible edge) and is not required
  by the ADR. The #83 golden changes additively: `entrypoints` arrays are
  added, nothing existing is removed or reordered — this plan sanctions
  that golden update explicitly (S17 cell).
- **D2 — entrypoint identity.** A chain's end is its root. The dedup key
  is the root's `factId` (the adapter's node identity for the entrypoint
  fact), not the root's `caller` string. On the real corpus the two are
  1:1 (P1), so this matches the demo's caller-keyed presentation while
  staying precise when two distinct root facts (e.g. a route and a
  lifecycle callback) name the same caller: those are two distinct
  entrypoint facts and each keeps its own representative — collapsing
  them by string would silently drop a distinct end. Consequence: the
  `POST /api/transfers`-style fan-in collapses to one representative
  because all 6 chains share one root factId.
- **D3 — selection rule (per (symbol, entrypoint) pair).** Over the
  chains of one query result, keyed by root factId:
  1. shortest edge count (zero-hop included);
  2. tie: prefer `allEdgesDefinite`;
  3. tie: lowest emission index — the chain's index in the deterministic
     `chains()` list (the `Walk.chains()` sort: root factId, then
     edge-factId concatenation, byte-pinned by the S17 golden).
  The representative is one of the enumerated chains VERBATIM — never
  synthesized, never certainty-upgraded. This is the demo's rule exactly,
  and the tie-break is an implementation detail settled here against the
  ADR text: "shortest path" selects on length; certainty preference on
  ties is safe under the passthrough doctrine (a definite-only chain is a
  strictly stronger answer when one exists at that length; when none
  exists the representative honestly carries its possible edges, as P1
  shows on the real corpus).
  - Root-bounded `definite` is deliberately NOT a tie-break level: a
    definite-edges chain to a possible root ties against one to a
    definite root and falls to emission order — this matches the demo
    reference rule exactly and is stated here so it is not "fixed"
    later.
  - Boundary note (AGENTS discipline): the `Walk.chains()` comparator
    concatenates edge factIds with no separator, so edge sets
    `["a","b"]` and `["ab"]` alias in that comparator — a pre-existing
    #83 residual. It cannot make selection non-deterministic here: the
    selector's final tie-break is the emission INDEX (a total order on
    the chains() list), so an alias only changes which chain is first,
    deterministically. Recorded as a follow-up candidate (separator in
    the comparator), out of scope for this issue.
- **D4 — unterminated branches are not deduped.** They are diagnostics
  (cycle / ambiguous_hop / no_entrypoint_reached / abstained_root), not
  start–end graphs; the ADR's "no duplicate graphs" is about the
  entrypoint answer. `unterminated` is emitted unchanged.
- **D5 — shortest-by-edges, not shortest-with-maximum-certainty.** The
  ADR says shortest path; certainty is carried (passthrough), not
  selected for, except the D3 tie-break. A certainty-weighted metric
  would invent a semantics the ADR does not state and would make
  "shortest" unverifiable from the JSON.
- **Consumer tolerance (verified):** the only in-repo consumer of the
  JSON is the S17 golden (checked: `AttestationManifestTest` reads
  determinism only; `ManualAnalysisMain` writes, never parses). The
  demo repo's `run-demo.sh` parses with python `json.load` and reads
  `results`/`chains`/`unterminated` by key — an added field is ignored
  by construction; the demo is presentation-level and will be simplified
  to read `entrypoints` in a follow-up there (local-only repo, not in
  this PR's scope).
- **schemaVersion stays "0.1.0":** the document gains an additive field
  under ADR-0057's "the extension is additive and consumers may ignore
  it" rule; 0.x additive growth does not bump the version. Stated so it
  is not relitigated.
- **PR #99 coordination:** open PR #99 (issue-97) touches
  `ManualAnalysisMain`; this change's files (record accessor, selector,
  JsonWriter, attestation tests, golden) are disjoint from it. Rebase
  only if #99 lands first and the Makefile floor moves.
- **D6 — adapter-owned, derived, deterministic.** `entrypoints()` is a
  pure function of `chains()` on `AttestationReverseChain` (a derived
  accessor, no stored field, no canonical-constructor churn), computed by
  a new package-private selector class so the walk/query seams and PMD
  class sizes stay untouched. Ordering of the emitted `entrypoints`
  array: by root factId (one representative per root, so the key alone
  orders).

## JSON shape (additive, derived from the ADR contract + #83 shape)

`AttestationReverseChainJsonWriter.document` adds, after `chains`:

```
"entrypoints" : [ <chain object — the same serialization as chains[i]> ]
```

One entry per unique root factId, the D3-selected representative, ordered
by root factId. `unterminated` unchanged. Manifest-level document
(`toJson(List)`) unchanged in structure; each result gains its
`entrypoints`.

## Test cells (RED_100)

All in the existing attestation test classes (the plan sanctions the
S17 golden update and additive assertions in S1; no existing assertion
is edited):

- **E1** (QueryTest): two chains to one root, edge counts 3 vs 4 →
  `entrypoints()` has 1 element, the 3-edge chain; `chains()` still 2.
- **E1b** (QueryTest, review round 1): precedence — a 3-edge chain
  with a possible edge beats a 4-edge all-definite chain to the same
  root (shortest is level 1; certainty is only the tie-break).
- **E2** (QueryTest): tie at equal edge count, one chain
  `allEdgesDefinite`, one containing a possible edge → the definite
  representative is selected. Review round 1 strengthening: the
  possible chain's factIds sort FIRST in the emission order, so the
  cell also detects deletion of the tie-break (a tie-break-less
  first-wins selector would keep the possible chain).
- **E3** (QueryTest): tie, both containing possible edges → the
  first-emitted (deterministic chains() order) representative; the
  representative's per-edge certainty is passthrough-verbatim and
  `allEdgesDefinite` is false (never upgraded).
- **E4** (QueryTest): N distinct roots → N representatives, each the
  shortest for its root; ordering by root factId. Includes ≥2 zero-hop
  roots plus walked roots: zero-hop-vs-zero-hop never collapses (each
  root keeps its own 0-edge representative).
- **E5** (QueryTest): distinct root facts sharing one caller string (one
  zero-hop at the attested symbol, one walked) → two representatives
  (D2 factId keying; caller keying would collapse them). Note: a walked
  chain terminating at the SAME root factId as a zero-hop chain is
  structurally unreachable — the walk seeds its visited set with the
  attested symbol, so the zero-hop root's node can never be revisited
  (cycle guard); zero-hop participation in selection is therefore pinned
  by E4 (zero-hop-vs-zero-hop) and E5 (zero-hop representative present
  with 0 edges), and the plan's original E5 wording is corrected here.
- **E6** (QueryTest): two WALKED chains terminating at distinct root
  facts sharing one caller string → two representatives (the walked
  twin of E5's zero-hop member; without it, a "zero-hop chains are
  exempt from keying" implementation would pass E5 while violating
  D2 on walked chains).
- **E7** (QueryTest): unterminated branches present → `entrypoints()`
  unaffected by them; `unterminated()` unchanged in count and content.
- **E8** (QueryTest): `no_match` / `ambiguous` → `entrypoints()` empty.
- **E10** (QueryTest): MATCHED with unterminated-only outcome (every
  branch dead-ends; `chains()` empty, `unterminated()` non-empty) →
  `entrypoints()` empty — the empty-input boundary of the selector,
  distinct from E8's abstention.
- **E9** (QueryTest): JSON writer emits `entrypoints` after `chains`
  and before `unterminated`, same chain serialization, one per root
  (parse the JSON, do not string-match).
- **S1 addition** (SootupTest, additive assertions only): the #41 chain
  result has `entrypoints()` of size 1, equal to `chains().get(0)`.
- **S17 golden** (SootupTest): `expected-attestation-analysis.json`
  updated additively with the derived `entrypoints` arrays (result 1:
  the zero-hop chain to GET /accounts; result 2: the single 3-edge
  chain to GET /accounts).

## Implementation (GREEN_100)

- New package-private `AttestationReverseChainEntrypoints` (or similarly
  named) holding the D3 selection: `static List<Chain> select(List<Chain>
  chains)` — group by root factId, min by (edge count,
  !allEdgesDefinite, emission index), order by root factId.
- `AttestationReverseChain.entrypoints()` derived accessor delegating to
  it (record shape unchanged).
- `AttestationReverseChainJsonWriter.document`: emit `entrypoints`.
- Nothing else: the walk, the query ladder, the assembly, and every
  existing cell stay untouched.

## EVIDENCE_100

- Mutation receipts (each red under exactly its own mutation):
  (a) shortest-edge comparison flipped to longest ⇒ E1 red;
  (b) allEdgesDefinite tie-break inverted ⇒ E2 red;
  (c) representative synthesized/re-certaintied (e.g. allEdgesDefinite
  recomputed as all-definite-or-root-possible) ⇒ E3 red;
  (d) keying by root caller instead of factId ⇒ E6 red;
  (e) zero-hop chains excluded from selection ⇒ E5 red;
  (f) `entrypoints` omitted from the JSON ⇒ E9/S17 red;
  (g) entrypoints ordering dropped (insertion order of an unordered
  map) ⇒ E4 red;
  (h) selector's emission-index tie-break replaced by walk construction
  order (selector bypassing the `chains()` sort) ⇒ E3 red (fixture
  arranged so sorted order differs from walk construction order; the
  sort itself stays untouched — it is separately byte-pinned by S17).
- Review round 1 additions:
  (i) selection precedence reordered (allEdgesDefinite checked before
  length) ⇒ E1b red;
  (j) tie-break deleted entirely (length-only comparison) ⇒ E2 red
  (after the E2 factId renaming, the possible chain is emission-first);
  (d) re-scoped: keying by root caller ⇒ E5 AND E6 red (E6 pins the
  walked-chain arm).
- Gates after every item: `make adapter-test` (floor 920 → 920 + new
  cells), `make java-lint` (zero findings; local JDK 27 caveat does not
  apply — no GodClass-prone seam is touched, but verify), `make
  evidence-validate`.

## Review plan

Adversarial plan review (Engram-grounded subagent) to 0 findings, then
implement, then an independent Engram-grounded implementation review to
0 findings, then PR #… with `@coderabbitai full review`, every finding
answered red-first, no manual thread resolution, no merge (user decides).

## Confidence

**0.86** — the ADR text is second-hand for the presentation wording (the
canonical MR is auth-gated; the gist review copy does not carry the
implementation-plan section), the demo rule and the real-corpus
measurement pin the selection semantics empirically, and the seam is
small and fully characterized by #83's resolution record. The residual
risk is D2 keying (factId vs caller) being read differently by the
owner — mitigated by E6 documenting the choice explicitly and by the
real corpus being 1:1.
