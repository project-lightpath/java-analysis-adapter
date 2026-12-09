# PLAN-203 — Port the license-inventory gate from Python to Java

Issue: project-lightpath/java-analysis-adapter#203 (closes #162)
Branch: `issue-203-license-gate-java` (from origin/main)
Owner direction, 2026-12-08: single language — Java — for build tooling.

## What moves

`tools/gates/generate_license_inventory.py` (~430 lines) becomes a Java
module `tools/license-inventory/` (pattern: `tools/java-lint-maven-plugin/`):
self-contained shaded jar, Jackson for JSON (same 2.23.0 pin as the lint
plugin), plain `java -jar` invocation with `--annotations/--check/--write`.
Behavior is ported 1:1 — the Python and Java gates, run on the SAME
SBOMs, must produce identical output except for the generator header
line (the port is a language change, not a rendering change); the
committed file is then regenerated with the new header via
`make license-inventory-write`.

## Design

- Classes: `SpdxExpressions` (known ids/exceptions, tokenizer, recursive-
  descent parser: unit + operator chain, nesting cap 64, marker
  selection), `InventoryRenderer` (BOM/annotation loading, rendering,
  validation, digest), `LicenseInventoryGate` (CLI).
- Behavior is ported 1:1 — no divergences (the CR1 round's temporary
  single-operator-chain restriction was reversed in the
  thread-disposition round; see RESOLUTION-203).
- The #148/#162 finding fixes are part of the port (they were verified
  against the Python in PR #201, closed unmerged):
  - F2 paren-aware grammar (`MIT (OR Apache-2.0)` rejected)
  - F3 `KNOWN_SPDX_EXCEPTIONS` for the WITH slot, no digit exemption
    (`MIT OR 2` rejected)
  - F4 annotation recovery before the raise (`_licenses_with_annotation_
    fallback` semantics)
  - F1 neutral multi-entry rendering preserved (`"; "` join, no OR claim)
- Mixed-operator chains: unparenthesized `A OR B AND C` keeps the
  `(SPDX expression)` marker — the SPDX 2.3 ABNF recurses on both
  operators and D.4.5 defines precedence (WITH < AND < OR), giving
  exactly that shape as a valid example (1:1 Python parity).
- Make targets keep names and semantics: `license-inventory-boms` (SBOMs
  under the pinned JDK, unchanged), then `license-inventory` /
  `license-inventory-write` build the shaded jar once and run
  `java -jar` with the same arguments the Python took.
- Tests: the ~35 Python cells in `tools/gates/test_validators.py`
  (LicenseInventoryGeneratorTest) port to JUnit in the module, plus the
  wiring regressions (LicenseInventoryWiringTest) move there too — this
  gate's tests leave Python entirely.
- The other Python gates (coverage floor, trivyignore, surefire lane)
  were removed natively on main by #190/#199 mid-port; this port
  completes that direction (zero Python remains).

## Commits

1. Setup: AGENTS.md TDD-scope clarification (owner direction, re-landed
   from the closed #201 branch) + this plan.
2. `RED_203`: module skeleton (pom, compile-only stubs) + the ported
   JUnit cells, failing.
3. `GREEN_203`: real implementation; migration-parity proof — the Python
   and Java gates run on the SAME SBOMs and their `--write` outputs
   differ only in the generator header line (the committed file is then
   regenerated via `make license-inventory-write`); the drift check
   (`make license-inventory`) stays separate: Java rendering vs the
   committed file only.
4. Wiring: Makefile + CI + delete the Python gate and its validator
   cells.
5. CodeRabbit round 1 (`RED_203 CR1` / `GREEN_203 CR1` / wiring):
   trailing-JSON rejection, reduced-POM removal, supply-chain lane
   coverage for the module, `license-inventory-test` CI lane, per-command
   scope-flag and Dependabot-stanza wiring checks.
6. `EVIDENCE_203`: gates + `docs/resolutions/RESOLUTION-203.md`
   (supersedes RESOLUTION-162, which never merged).
7. Thread-disposition round (`PLAN-204-thread-disposition`, adversarial
   plan review + implementation review): mixed AND/OR chains restored as
   valid SPDX (the CR1 single-operator restriction was based on a false
   ABNF reading); PLAN/RESOLUTION doc corrections.

## Gates

`make license-inventory` (CI drift property: Java rendering matches the
committed file), `make license-inventory-test` (module suite),
`make supply-chain-scan`, `make adapter-test`, `make java-lint`.
(The migration-parity proof — Python vs Java on the same SBOMs, header
line excepted — is a one-time GREEN_203 receipt, separate from the
drift gate. `make validator-test` was deleted on main by #190/#199; its
license cells had already moved into the module.)

## Residuals

- The former `tools/gates/*.py` gates (coverage floor, trivyignore,
  surefire lane) were removed natively on main by #190/#199 mid-port;
  with this port the repository holds zero Python.
