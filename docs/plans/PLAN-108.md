# PLAN-108 — Expose the #71 advisory lookup through the ManualAnalysisMain contract

Issue #108. Branch `issue-108-advisory-cli`, base origin/main @ 34f344b
(PR #107). Floor on main: `make adapter-test` = 1065 executions.

## Goal

A consumer can ask the advisory question from the command line:
`--advisory=<comma-joined FQCNs>` on `ManualAnalysisMain` produces an
advisory answer section in the output JSON next to the fact set,
carrying per-site scope labels and the `namedByFacts` fact-mention
join — and never admits the advisory-named type to the default fact
set (#68 stands; byte identity pinned). `namedByFacts` reports
whether the recorded fact set NAMES the resolved class (caller/callee
owners, evidence symbols and attribute values); a `false` result
means no captured fact references the type — it depends on what the
fact set records and is NOT proof that the class is unreachable from
production (e.g. a production call dispatched through an interface
whose facts name only the interface). NAMED over-approximates
reachability, per #71.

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
  reachability claim, abstention). An UNRESOLVED query renders
  exactly `requestedName`, `resolved=false`, `sites=[]` — no
  `typeName`, no nested fields, no join fields (the issue's field
  list describes the found-answer shape; nothing can be fabricated
  for a miss). `unparsedDeclaredFiles` and
  `missingDeclaredRoots` always render (incomplete scans must be
  visible; advisory-local, never `scan.diagnostics()`). Queries
  preserve CLI order, duplicates preserved — a deterministic mirror
  of the input, no silent dedup.
- **D5 — no `analysis-context.json` change.** The advisory names are
  runtime query inputs, not context provenance; the section carries
  `requestedName` per query (self-documenting). The issue's "may
  need" is answered no, documented here.
- **D6 — Makefile `manual-analysis` gains an `ADVISORY` passthrough**
  (mirrors the `ATTESTATION` pattern; no companion flag required).
  **Probe-verified `$` disposition** (scratch probe, 2026-11-30): make
  expands `$(ADVISORY)` — and even `${ADVISORY}` — recursively, so a
  `demo.Outer$Inner` value is mangled (`$I` → empty) through ANY make
  variable reference, including command-line and imported-env forms
  (`make ADVISORY='demo.Outer$Inner'` → `demo.Outernner`; `$$` and
  `$$$$` spellings fail differently: PID substitution / re-expansion).
  The recipe therefore reads the value from the SHELL environment
  only — `--advisory="$$ADVISORY"` guarded by a `[ -n "$$ADVISORY" ]` —
  which passes `$` verbatim (`ADVISORY='demo.Outer$Inner' make
  manual-analysis` → `demo.Outer$Inner`, probe-verified). The target's
  comment documents that a make command-line assignment is not the
  supported form for `$`-containing names. This shape is the contract
  the demo repo will copy.
- **D7 — placement and sequencing.** Section rendering in a new
  main-class `AdvisoryJsonSection` (static, pure: lookup + facts →
  `Map<String,Object>`); `SemanticCallFactsJsonWriter` gains an
  overload `write(facts, advisorySection, output)` that handles the
  `"-"` stdout special case identically; the existing
  `write(facts, output)` is untouched (zero edits to existing tests).
  Name parsing lives in a package-private seam
  `ManualAnalysisMain.advisoryNames(String raw)` (comma-split, trim,
  blank-entry reject) — `options()` stays generic. Execution order in
  `main()`: `options()` → `advisoryNames()` validation (BEFORE context
  load and analyze — a bad `--advisory=a,,b` must fail before any
  scan runs or any output file is written) → load → analyze →
  lookup/section render → ONE `write(facts, section, output)` →
  attestation block unchanged. Rejection cells stay at the
  `advisoryNames()` unit level only: `main()` calls `System.exit(1)`
  on failure (ManualAnalysisMain.java:42), which would kill the
  parallel JUnit JVM — `main()` cells are happy-path only, deliberate.
- **D8 — stderr summary line** (`advisory queries=N resolved=M`)
  when the flag is present, mirroring the attestation summary.

## Test matrix (new class `ManualAnalysisAdvisoryTest`; no edits to
existing tests)

| Cell | Pins |
|---|---|
| C1 | `advisoryNames()`: comma-split with trimming; a blank entry rejected naming the raw value; `--advisory` accepted by `options()` |
| C2 | acceptance/E1-CLI: context with a test root, `demo.VulnerableClient` → resolved, site `test/included`, `admittedToDefaultFacts=false`, `namedByFacts=false`, `basis=[]` |
| C3 | byte identity: no flag → no `advisory` key and document equals the plain-writer output byte-for-byte; with flag → fact-set/diagnostics subtrees identical (E1(iv) at the CLI path) AND the top-level key order ends `…, limitations, advisory` |
| C4 | a fact names the queried type → `namedByFacts=true` with basis fact ids |
| C5 | nested query → `nestedTypeName` + `nestedTypeUnverified` rendered |
| C6 | unresolved name → `resolved=false`, `sites=[]`, no `typeName`, no join fields |
| C7 | multiple and duplicate names preserved in CLI order |
| C8 | `unparsedDeclaredFiles`/`missingDeclaredRoots` surfaced in the section |
| C9 | `main()` end to end, happy path only: serialized context in the `SerializedDependencyCoordinateHandoffTest` shape extended with a test-scope source root containing `demo.VulnerableClient`, `--advisory` → output file contains the section (real CLI path; one of the heavier lane cells — in-JVM compile + SootUp — accepted) |

Boundary cells (AGENTS.md discipline, probed empirically before
commit): `--advisory=` empty value (rejected by `options()`'s generic
empty-value check); a value containing `=` (`options()` splits at the
FIRST `=`, so `demo.A=B` survives intact — pinned); an inner-space
name (`demo. App` → rendered as `resolved=false`, never dropped); a
trailing comma (blank entry → loud reject); a whitespace-only entry
(loud reject).

## Non-goals

Consumer orchestration/fixtures/rendering policy (VPE repo);
javac-precision advisory variant (#109); fact-mention join extensions
(#110). Demo-repo wiring is follow-up; the D6 Makefile passthrough
shape (env-var read, `$`-verbatim) is the contract the demo will
copy.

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
item: `make adapter-test` (floor 1065, raise; C1–C9 are cells —
expect ≥9, realistically 11–13 new executions; the GREEN receipt
reports the exact number), `make java-lint`, `make
evidence-validate`. PMD/CPD may force behavior-identical placement
moves in the new code (RESOLUTION-71 precedent: two documented
extractions); pre-authorized here, documented in the commit message
per AGENTS.md.

## Confidence

0.86 — the API surface (`AdvisoryTypeLookup`, writer, options
contract) is fully mapped and the acceptance cell mirrors E1; the two
Major review findings (Makefile `$` mangling, validation ordering)
are dispositioned with a probe receipt and a fixed sequence; residual
risk sits in the serialized-context `main()` cell (C9, loader shape)
and in implementation-round schema nits.
