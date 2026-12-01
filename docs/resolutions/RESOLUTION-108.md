# RESOLUTION-108 — Expose the #71 advisory lookup through the ManualAnalysisMain contract

Issue #108. Branch `issue-108-advisory-cli`. Base origin/main @
34f344b (PR #107). RED b64fedc … GREEN 5af5081 … this record.

## What was built

- `--advisory=<comma-joined FQCNs>` joins the #97 known-argument
  contract (`ManualAnalysisMain.options`). One flag, comma-joined, NOT
  repeatable: `options()` is name-keyed, so a repeated flag would
  silently overwrite the earlier value — the #97 defect class.
- `ManualAnalysisMain.advisoryNames(raw)` (package-private):
  comma-split with trimming, input order and duplicates preserved; a
  blank entry (trailing comma, whitespace-only segment) is rejected
  loudly naming the raw value. Validation runs BEFORE context load,
  analyze, and any output write — a bad `--advisory` cannot leave a
  success-looking section-less artifact on disk.
- `AdvisoryJsonSection.section(lookup, names, facts)` (package-private,
  pure): one query entry per name — `requestedName`, `resolved`,
  `typeName`, `nestedTypeName`/`nestedTypeUnverified` (nested queries
  only), per-site `displayPath`/`sourceRootDeclaredPath`/
  `sourceRootGenerated`/`scopeLabel`/`admittedToDefaultFacts`,
  `namedByFacts` + `basis` (joined against the same run's facts;
  resolved queries only — an unresolved name makes NO reachability
  claim), plus `unparsedDeclaredFiles` and `missingDeclaredRoots`
  (advisory-local visibility; never `scan.diagnostics()`).
- `SemanticCallFactsJsonWriter.write(facts, advisorySection, output)`
  overload: the section is appended after `limitations`; a `null`
  section writes the unchanged pre-#108 document. The existing
  `write(facts, output)` delegates and is byte-identical.
- `ManualAnalysisMain.run(args)` extraction (behavior-identical
  RED-stage stub, documented in the RED commit): the CLI path is
  testable in-JVM; `main()` keeps the catch-and-`System.exit` shell.
  Probe-verified necessity: a `main()` cell with an unknown flag
  crashed the surefire fork.
- Makefile `manual-analysis`: `ADVISORY` passthrough reading the
  SHELL environment (`--advisory="$$ADVISORY"`), probe-verified
  `$`-verbatim: make expands `$(ADVISORY)`/`${ADVISORY}` recursively,
  so `ADVISORY='demo.Outer$Inner' make ...` mangles to
  `demo.Outernner` through any make variable reference (including
  `$$`/`$$$$` spellings — PID substitution / double expansion); the
  recipe's shell expansion passes the name intact. The target comment
  documents that make command-line assignment is unsupported for
  `$`-containing names.

## Decisions of record

- **Same-document section, not a second output file** (issue scope:
  "in the output next to the fact set"). Byte identity holds at two
  pinned levels: without the flag the document is the pre-#108 output
  (no `advisory` key); with it, the fact-set/diagnostics subtrees
  (`providerFacts`, `frameworkFacts`, `links`, `mergePolicy`,
  `diagnostics`, `coverage`) are identical, and the key order ends
  `…, limitations, advisory`.
- **No `analysis-context.json` change** (issue "may need"): the
  advisory names are runtime query inputs, not context provenance;
  the section carries `requestedName` per query.
- **Unresolved shape**: exactly `requestedName`, `resolved=false`,
  `sites=[]` — no `typeName`, no join fields (abstention; the join is
  answer-shaped). Documented residual: a fact could reference a name
  declared nowhere, and no claim is made for it.

## Real-CLI evidence (acceptance)

`make manual-analysis CONTEXT=… OUTPUT=… ADVISORY='demo.VulnerableClient'`
on a serialized context with a test root emits: found, one site
`test/included`, `admittedToDefaultFacts=false`, `namedByFacts=false`,
`basis=[]`; the no-flag run of the same context emits no `advisory`
key and its fact-set/diagnostics subtrees are identical to the
with-flag run. `ADVISORY='demo.Outer$Inner'` passes `$` verbatim and
resolves the nested segment as verified (`nestedTypeUnverified=false`,
`test/included`).

## Review lineage

- Plan: 1 adversarial round, 12 findings (2 Major, 5 Minor, 5 Nit;
  2 concerns verified unfounded with evidence — no shared mutable
  scan state in the advisory path; existing option tests unaffected).
  Both Majors dispositioned before RED: the Makefile `$` hazard
  (probe receipt in D6) and validation-before-scan/write ordering
  plus the `System.exit` test-safety note (the probe crash above
  confirmed it). Confidence 0.82 → 0.86 at close.
- Implementation: 1 adversarial round (10 findings: 3 Minor, 7 Nit;
  8 concerns verified unfounded with evidence — byte identity of the
  no-flag path by construction, run() behavior identity line-by-line
  vs the pre-change body, fact-set/diagnostics isolation, Jackson
  section serialization, advisoryNames boundary cells, parallel-lane
  safety, no scope creep into #109/#110, commit hygiene). All
  addressable findings closed red-first in a second RED/GREEN cycle
  (+3 cells, 1077 → 1080 executions) plus a refactor pass under the
  green tests:
  - F3 (Minor): a repeated option flag of ANY name is now rejected
    (`duplicate argument --name`) — the silent last-wins overwrite
    was the #97 defect class D1 itself names.
  - F2/D8 (Minor): the stderr summary reports `queries=N resolved=M`
    via `AdvisoryJsonSection.resolvedCount`.
  - F1 (Minor): the Makefile recipe builds argv positionally
    (`set --`), so `ADVISORY='demo. App'` reaches Java as ONE token
    and renders `resolved=false` instead of dying on a split argv —
    probe-verified; the same move closes the pre-existing
    ATTESTATION-with-spaces weakness (AGENTS weakness-disposition
    rule). Recipe comments silenced with `@#`.
  - F7 (Nit): `section()` fails fast on null lookup/names/facts with
    named causes (a null facts argument no longer passes silently
    when every query is unresolved).
  - F4/F5/F6/F9 (Nits): C6 inner-space query carries the full
    unresolved-shape assertions; C8 pins the exact
    missingDeclaredRoots list; dead helper removed; formatting fixed.
  - F10 (optional golden hash) declined: the delegation is provably
    identity-preserving; documented here.
- Production-readiness audit (FedRAMP / NIST SP 800-53 Rev5 +
  OWASP ASVS 4.0.3 objectives, engram-grounded): verdict
  production-ready for the PR's scope — pyramid invariant holds
  (1080 cells: 957 default lane / 1 large / 122 sootup), changed
  business-logic classes ≥94% line-covered (AdvisoryJsonSection 100%,
  AdvisoryTypeLookup 98.5%, AdvisoryDeclaredRootWalk 95.6%,
  AdvisoryFactMentions 94.3%), no false-DEFINITE risk on the advisory
  path. Its one addressable in-PR finding (F1/SA-11: the no-flag arm
  of run() untested) closed with a characterization cell
  (+1 execution, floor → 1081); defensive-dead-code and
  dispositioned-design items recorded; pre-existing Makefile/pom
  notes left to #112 and future tooling.
- Review round 2 (closure verification): every round-1 finding
  confirmed closed (F10 decline reasoning verified against the actual
  delegation); 3 new Nits — the two addressable ones fixed (the
  Makefile comment now make-escapes its own `$(ADVISORY)` examples so
  a hostile env value cannot abort make mid-comment, probe-verified
  with `ADVISORY='x$('`; the `options()` javadoc documents the
  duplicate rejection), the third (pre-existing recipe shapes:
  companion check after the build, `;` instead of `&&` between the
  build and the run tail) filed as a follow-up issue, out of #108
  scope.

## Mutation receipts (EVIDENCE_108, focused class runs, all reverted)

| Mutation | Result |
|---|---|
| M1 `scopeLabel` dropped from the rendered site | 2 failures (C2 + key-shape cell) |
| M2 `advisory` key rendered unconditionally | 1 failure (C3 no-flag identity) |
| M3 fact-mention join dropped (`namedByFacts` hardcoded false) | 1 failure (C4) |
| M4 blank advisory entries silently skipped | 1 failure (C1c) |
| M5 CLI wiring drops the section (sectionless write) | 1 error (C9) |

## Gates

- `make adapter-test`: 1081 executions (floor raised 1065 → 1077 in
  the first GREEN, → 1080 after the review round, → 1081 with the
  audit-driven no-flag run() cell; +16 cells in
  `ManualAnalysisAdvisoryTest`), zero failures.
- `make java-lint`: PASS (no placement changes forced).
- `make evidence-validate`: PASS.

## Residuals (unchanged from PLAN-108)

An unresolved queried name makes no fact-mention claim; free-text and
JVM-descriptor mentions remain unjoined (#71 residuals); demo-repo
consumer wiring is follow-up (the D6 Makefile passthrough shape is
the contract it will copy); #109/#110 variants are separate issues.
