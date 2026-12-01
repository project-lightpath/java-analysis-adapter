# PLAN-108 — Expose the #71 advisory lookup through the ManualAnalysisMain contract

Issue #108. Branch `issue-108-advisory-cli`, base origin/main @ 34f344b
(PR #107). Floor on main: `make adapter-test` = 1065 executions.

## Goal

A consumer can ask "is this class reachable from production?" from the
command line: `--advisory=<comma-joined FQCNs>` on `ManualAnalysisMain`
produces an advisory answer section in the output JSON next to the fact
set, carrying per-site scope labels and the `namedByFacts` join — and
never admits the advisory-named type to the default fact set (#68
stands; byte identity pinned).

## Decisions

- **D1 — one `--advisory` flag, comma-joined (not repeatable).**
  `options()` returns a name-keyed map; a repeated flag would silently
  overwrite the earlier value — exactly the #97 "silently dropped
  input" defect class. Comma-joined matches the issue's example and
  the adapter's evidence-attribute list conventions.
- **D2 — blank entries rejected loudly.** After splitting on commas,
  each entry is trimmed; an empty entry throws naming the raw value
  (incomplete input must be visible, never skipped).
- **D3 — the advisory section lives in the SAME output document**
  under key `advisory` (issue scope: "in the output next to the fact
  set"), appended after `limitations`, present ONLY when `--advisory`
  is given. Byte identity therefore holds at two levels, both pinned:
  (a) without the flag the document is byte-identical to the
  pre-change output (key absent — existing consumers unaffected);
  (b) with the flag, the fact-set and diagnostics subtrees
  (`providerFacts`, `frameworkFacts`, `links`, `mergePolicy`,
  `diagnostics`, `coverage`) are identical to the no-flag run — the
  E1(iv) cell extended to the CLI path.
- **D4 — section schema** (per the issue's required fields):

```json
"advisory": {
  "queries": [ {
    "requestedName": "demo.VulnerableClient",
    "resolved": true,
    "typeName": "demo.VulnerableClient",
    "nestedTypeName": "Inner",
    "nestedTypeUnverified": true,
    "sites": [ {
      "displayPath": "…", "sourceRootDeclaredPath": "…",
      "sourceRootGenerated": false,
      "scopeLabel": "test/included",
      "admittedToDefaultFacts": false } ],
    "namedByFacts": false,
    "basis": [] } ],
  "unparsedDeclaredFiles": ["…"],
  "missingDeclaredRoots": ["…"]
}
```

  `nestedTypeName`/`nestedTypeUnverified` render only when the query
  had a nested segment; `namedByFacts`/`basis` render only when
  resolved (the join needs an answer — an unresolved name makes NO
  reachability claim, abstention). `unparsedDeclaredFiles` and
  `missingDeclaredRoots` always render (incomplete scans must be
  visible; advisory-local, never `scan.diagnostics()`). Queries
  preserve CLI order, duplicates preserved — a deterministic mirror
  of the input, no silent dedup.
- **D5 — no `analysis-context.json` change.** The advisory names are
  runtime query inputs, not context provenance; the section carries
  `requestedName` per query (self-documenting). The issue's "may
  need" is answered no, documented here.
- **D6 — Makefile `manual-analysis` gains `ADVISORY` passthrough**
  (mirrors the `ATTESTATION` pattern; no companion flag required).
- **D7 — placement.** Section rendering in a new main-class
  `AdvisoryJsonSection` (static, pure: lookup + facts →
  `Map<String,Object>`); `SemanticCallFactsJsonWriter` gains an
  overload `write(facts, advisorySection, output)`; the existing
  `write(facts, output)` is untouched (zero edits to existing tests).
  `ManualAnalysisMain` parses `--advisory`, runs the scan first, then
  resolves each name through ONE `AdvisoryTypeLookup.of(context)`
  and joins against the just-produced facts.
- **D8 — stderr summary line** (`advisory queries=N resolved=M`)
  when the flag is present, mirroring the attestation summary.

## Test matrix (new class `ManualAnalysisAdvisoryTest`; no edits to
existing tests)

| Cell | Pins |
|---|---|
| C1 | `--advisory` accepted by `options()`; comma-split with trimming; a blank entry rejected naming the raw value |
| C2 | acceptance/E1-CLI: context with a test root, `demo.VulnerableClient` → resolved, site `test/included`, `admittedToDefaultFacts=false`, `namedByFacts=false`, `basis=[]` |
| C3 | byte identity: no flag → no `advisory` key and document equals the plain-writer output; with flag → fact-set/diagnostics subtrees identical (E1(iv) at the CLI path) |
| C4 | a fact names the queried type → `namedByFacts=true` with basis fact ids |
| C5 | nested query → `nestedTypeName` + `nestedTypeUnverified` rendered |
| C6 | unresolved name → `resolved=false`, `sites=[]`, no join fields |
| C7 | multiple and duplicate names preserved in CLI order |
| C8 | `unparsedDeclaredFiles`/`missingDeclaredRoots` surfaced in the section |
| C9 | `main()` end to end with a serialized context JSON (test root included) and `--advisory`: output file contains the section (the real CLI path, happy path does not `System.exit`) |

## Non-goals

Consumer orchestration/fixtures/rendering policy (VPE repo);
javac-precision advisory variant (#109); fact-mention join extensions
(#110).

## Residuals

An unresolved queried name makes no fact-mention claim (the join is
answer-shaped; a fact could reference a name declared nowhere —
documented, follow-up candidate). Free-text and JVM-descriptor
mentions remain unjoined (#71 residuals, unchanged).

## TDD

RED_108 (C1–C9 failing; a behavior-neutral compile stub for
`AdvisoryJsonSection`/writer overload if unavoidable, documented) →
GREEN_108 (minimal fix) → EVIDENCE_108 (mutation receipts: drop
`scopeLabel` from a rendered site → C2 fails; route advisory output
into the fact set → C3 fails; render the key unconditionally → C3
no-flag identity fails; drop the join → C4 fails). Gates after every
item: `make adapter-test` (floor 1065, raise), `make java-lint`,
`make evidence-validate`.

## Confidence

0.82 — the API surface (`AdvisoryTypeLookup`, writer, options
contract) is fully mapped and the acceptance cell mirrors E1; risk
sits in the serialized-context `main()` cell (C9, loader shape) and
in review-surfaced schema nits.
