# PLAN-204-thread-disposition — Close CodeRabbit round-1 threads on PR #204

PR: project-lightpath/java-analysis-adapter#204 (branch
`issue-203-license-gate-java`, head `18ad43a8`)
Method: Engram triage → this plan → adversarial plan review loop →
implement → implementation review loop → push → inline replies.

## Triage (each thread probed against the rebased head)

| # | Thread (path:anchor) | Finding | Verified state at `18ad43a8` | Action |
|---|---------------------|---------|------------------------------|--------|
| 1 | `.github/dependabot.yml:23` (Major) | Scan the module in the Trivy lane | `supply-chain-sbom` 5th `makeAggregateBom` for the module; `supply-chain-scan` scans `tools/license-inventory/target/bom-with-tests.json` with the same flags; `SCAN_INVENTORY` in the final failure check; report uploaded; asserted by `ciScansTheInventoryGateModuleInTheSupplyChainLane` (ordered anchors + 3× flag counts) | Reply with receipts; no change |
| 2 | `InventoryRenderer.java:54` | Trailing JSON tokens accepted | `FAIL_ON_TRAILING_TOKENS` on the shared mapper (line 57); red-first cell `trailingContentAfterFirstJsonDocumentFails` | Reply with receipts; no change |
| 3 | `LicenseInventoryWiringTest.java:66–67` | Scope flags checked per recipe, not per command | `checkTargetNeverWritesAndCoversBothBoms` splits on `&&` and asserts EVERY `makeAggregateBom` command carries both scope flags + its `-f` pom | Reply with receipts; no change |
| 4 | `PLAN-203.md:59–60` | Parity proof conflated with the drift check | PLAN-203 now: same-SBOM Python-vs-Java comparison, generator header the only allowed difference; drift check separate | Reply with receipts; no change |
| 5 | `test_validators.py:827` | Module tests in no maintained lane | `make license-inventory-test` target + CI step (ci.yml:178), asserted by `ciChecksDriftAndCommittedFileIsGenerated`. NOTE: `test_validators.py` itself was deleted on MAIN by #190/#199 — the thread's file anchor no longer exists; the fix's substance (a maintained lane) is independent of that file | Reply with receipts; no change |
| 6 | `test_validators.py:919–922` | Dependabot assertions not stanza-coupled | Ported post-rebase into the Java module: `dependabotCoversTheModuleInAnActiveStanza` parses ACTIVE stanzas (commented-out inventory stanza fails) — single-language policy | Reply with receipts; no change |
| 7 | `SpdxExpressions.java:138` | Mixed AND/OR chains: Python accepted, Java rejects | **FIXED in this round** (was wrongly declined): the round-1 decline rationale claimed the SPDX 2.3 ABNF permits one operator type per unparenthesized compound — FALSE. The actual ABNF (`compound-expression = ... / compound-expression "AND"/"OR" compound-expression`) recurses on both operators, and D.4.5 defines precedence (`WITH` < `AND` < `OR`) with `LGPL-2.1-only OR BSD-3-Clause AND MIT` as an explicit valid example. The single-operator restriction was a false negative about spec-valid input; the parser now accepts mixed chains (restoring 1:1 Python parity) and the test cell is inverted | Reply with the correction + fixing commit |
| 8 | `dependency-reduced-pom.xml:1` | Generated reduced POM tracked | `createDependencyReducedPom=false` (pom.xml:59); file absent from the tree; gitignored; reviewer's own `package` run did not regenerate it | Reply with receipts; no change |

## Consolidated change set

Round 1 of the adversarial review (verdict: 7/8 rows CLEAN, all rebase
probes passed) overturned the no-code-change conclusion on one point and
added two doc fixes — all folded in here:

1. **Thread 7 becomes a FIX, not a decline**: the decline's SPDX-2.3-ABNF
   justification was factually false (the ABNF recursion permits mixed
   unparenthesized chains; D.4.5 defines their precedence and gives a
   mixed chain as a valid example). Red-first: invert
   `mixedOperatorChainIsNotSpdx` → mixed chains keep the
   `(SPDX expression)` marker; GREEN: remove the single-operator
   restriction from `parseOperand` (restores 1:1 Python parity).
2. **PLAN-203 staleness**: remove the rebase-orphaned `make
   validator-test` references from its Gates section; fix the duplicate
   item numbering.
3. **RESOLUTION-203 correction**: replace the false ABNF claim in the
   round-1 disposition record with the spec-conformance fix.
4. Commit this plan (it was untracked), push, then the 8 inline replies.

Rows 1–6 and 8 remain reply-only: verified fixed at the head by the
reviewer's independent probes (module suite 45/45 re-run, shaded-jar
trailing-token probe exit 1, dependabot-stanza mutation probes,
package run did not regenerate the reduced POM).

## Risks the adversarial review should probe

- Any thread whose fix regressed in the rebase onto main's #190
  native-gates removal (esp. threads 5–6, whose original file was
  deleted upstream).
- Any claim above not backed by a probe-able artifact at `18ad43a8`.
- Whether replying inline (rather than only the summary comment)
  requires anything else for thread resolution on this repo's
  CodeRabbit configuration.
