# PLAN-190-native-gates — Replace the Python gate layer with native tool enforcement

Issue: #190 (re-scoped by the owner, 2026-12-08). Supersedes PR #196
(closed), which added a CI job for the Python validator suite before the
owner redirected: the Python gate layer itself is the maintenance burden
(~2.5k lines: 544 lines of gate scripts + 1,966 lines of their tests) and
hand-rolls enforcement the tools already provide natively.

## Enforcement model (why this is safe)

Branch protection (set 2026-12-08) makes all 7 lanes required checks:
- lane fails → red required check → merge blocked
- lane deleted → missing required check → merge blocked
- weakened config (e.g. a lowered floor) → the native tool passes below
  the old threshold by design; **PR review is the control for config
  weakening** — the diff is trivially reviewable

## Mapping

| Removed | Native replacement |
|---|---|
| `check_coverage_floor.py` (258 ln) + `config/coverage-floor.json` | JaCoCo `check` goal: `coverage-floor` execution in pom.xml, BUNDLE LINE COVEREDRATIO >= 0.85, excludes `ManualAnalysisMain` (#75 rationale). Invoked by `make adapter-coverage` as `check@coverage-floor` after the report step, reading the same `target/jacoco.exec` the agent wrote. |
| `check_surefire_lane.py` (117 ln) | Surefire-native: `failIfNoTests` pinned in the pom's `java25-test` execution + `failIfNoSpecifiedTests` (native default) failing a `-Dtest=` filter that matches nothing. |
| `check_trivyignore.py` (169 ln) | Delete. Trivy 0.72 honors `expired_at` **when present** (#74 probe-verified); an entry without it suppresses indefinitely, so the recipe keeps a bash count enforcing expiry PRESENCE (every `id:` entry carries `expired_at`). `statement` becomes a reviewed-by-convention field — kubernaut precedent (`.govulncheck-ignore.yaml`, tool-native reason+expiry enforcement, zero repo-owned validation code). |
| `test_validators.py` (1,966 ln) + `make validator-test` | Delete — nothing left to drill. |

**Kept:** `tools/gates/generate_license_inventory.py` — it *generates*
`THIRD-PARTY-NOTICES.md` from SBOMs (no tool-native equivalent) and feeds
the required `make license-inventory` drift gate. Its unit tests lived in
the deleted `test_validators.py`; the drift gate itself remains the CI
enforcement.

## Steps

1. pom.xml: add `jacoco-maven-plugin` 0.8.13 with the `coverage-floor`
   check execution; pin `failIfNoTests` on the `java25-test` surefire
   execution.
2. Makefile: `java25-e2e` and `adapter-coverage` recipes swap the Python
   invocations for the native ones; `supply-chain-scan` drops the triage
   validator block; `validator-test` target and `.PHONY` entry removed.
3. Delete `tools/gates/check_*.py`, `tools/gates/test_validators.py`,
   `config/coverage-floor.json`.
4. ci.yml: drop the retired `target/coverage-floor.json` artifact path.
5. AGENTS.md: gate descriptions updated (living methodology record).
6. Evidence: mandatory gates (`make adapter-test`, `make java-lint`,
   `make java25-e2e`, `make supply-chain-scan`, `make license-inventory`,
   `make adapter-coverage`) plus negative probes:
   - floor raised above actual → `check@coverage-floor` FAILS
   - `-Dtest=` filter matching nothing under `java25.skip=false` → lane FAILS

## Constraints honored

- No count-based gates (2026-12-08 policy): `failIfNoTests` is a
  visibility guard, not a count.
- java-lint Temurin 17.0.21.1 pin untouched; java25 stays a behavior lane.
- The coverage denominator is unchanged: agent reaches only the default
  and large-archive executions; ManualAnalysisMain stays excluded.

## Confidence

High (0.9): each replacement is a documented core feature of the tool
(jacoco:check rules, surefire failIfNoTests, Trivy expired_at). The one
verification risk is rule-scope parity with the retired Python checker —
closed by running the full coverage lane and comparing the measured
percentage against the 86.07% baseline, plus the negative probe.
