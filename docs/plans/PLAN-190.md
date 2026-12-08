# PLAN-190 — Run `make validator-test` in CI

Issue: #190 — the gate-script regression suite (`tools/gates/test_validators.py`)
has no CI job; the guard scripts run only as side effects of their make lanes,
so a regression in guard *logic or wiring* passes CI silently.

## Equivalence classes / derivation

The change surface is CI wiring + one wiring test class. Cells derived from the
issue scope and the existing `Java25LaneWiringTest` pattern (the established
textual-anchor style, `test_validators.py:1674+`):

1. Job presence: `validator-tests:` job key exists in `.github/workflows/ci.yml`.
2. Job invokes the target: `make validator-test` appears in the job block.
3. Job-block containment: the anchors must be pinned *inside the job block*
   (job key to next job key), not merely anywhere in the file — a comment
   elsewhere must not satisfy the pin.
4. Runner sufficiency: `ubuntu-latest` ships python3; the suite is pure
   stdlib `unittest`, no pip deps. No `setup-python` needed; no JDK needed.
5. No count-based gate (owner policy 2026-12-08): the job runs the suite
   only; no expected-test-count assertion, no count pin.
6. No measurement-role change: java-lint pin and java25 behavior-lane policy
   untouched (constraints inherited; verified by existing wiring tests).

## Steps (TDD)

1. RED_01: add `ValidatorLaneWiringTest` to `tools/gates/test_validators.py`
   pinning job presence, `make validator-test` inside the job block,
   `runs-on`/`timeout-minutes` presence, and the absence of any
   expected-test-count text in the job block. Commit failing.
2. GREEN_01: add the `validator-tests` job to `.github/workflows/ci.yml`
   (checkout with `persist-credentials: false`, `run: make validator-test`,
   short timeout). Minimal change to make RED green.
3. EVIDENCE_01: run `make validator-test` (full suite) and
   `make validator-test` only (no JDK-dependent gates involved); record
   receipts in `docs/resolutions/RESOLUTION-190.md`. `make java-lint` and
   `make adapter-test` are not touched by this change (no production Java
   code), but run validator-test as the gate per its lane.
4. Required check: recommend the owner mark `validator-tests` required on
   GitHub (branch-protection setting — outside repo contents; recorded in
   the resolution doc, not automatable in-tree).

## Constraints honored

- No test-count gates anywhere (policy 2026-12-08).
- java-lint Temurin 17.0.21.1 pin untouched; java25 lane stays behavior lane.
- TDD commit discipline RED/GREEN/EVIDENCE.
- Pyramid invariant: the new tests are wiring/behavior regressions guarding
  delivery of the security-gate suite (supply-chain triage, coverage floor —
  the FedRAMP/SOC2/OWASP ASVS-adjacent control objectives those lanes
  enforce), not coverage-padding.

## Confidence

High (0.9): mirrors the established `Java25LaneWiringTest` pattern exactly;
no production code touched; the only uncertainty is GitHub branch-protection
marking, which is an owner action.
