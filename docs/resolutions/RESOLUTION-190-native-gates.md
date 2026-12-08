# RESOLUTION-190-native-gates — Python gate layer replaced by native tool enforcement

Issue: #190 (owner re-scope, 2026-12-08). Branch: `issue-190-native-gates`.
Plan: `docs/plans/PLAN-190-native-gates.md`. Supersedes PR #196 (closed).

## What changed

Single implementation commit `NATIVE_GATES_01`:

1. **pom.xml** — `jacoco-maven-plugin` 0.8.13 with a `coverage-floor`
   `check` execution (BUNDLE LINE COVEREDRATIO >= 0.85, excluding
   `ManualAnalysisMain` per the #75 rationale); `failIfNoTests` pinned on
   the `java25-test` surefire execution.
2. **Makefile** — `adapter-coverage` invokes `check@coverage-floor` after
   the report step; `java25-e2e` and `supply-chain-scan` drop the Python
   guard invocations; `validator-test` target removed.
3. **Deleted** — `tools/gates/check_coverage_floor.py` (258 ln),
   `check_surefire_lane.py` (117 ln), `check_trivyignore.py` (169 ln),
   `test_validators.py` (1,966 ln), `config/coverage-floor.json`.
4. **Kept** — `tools/gates/generate_license_inventory.py`: it *generates*
   the license inventory from SBOMs (no tool-native equivalent) and feeds
   the required `make license-inventory` drift gate. Its unit tests lived
   in the deleted `test_validators.py`; the drift gate remains the CI
   enforcement (verified green below).
5. ci.yml — retired the `target/coverage-floor.json` artifact path;
   AGENTS.md gate descriptions updated.

## Evidence receipts (2026-12-08, pinned Temurin 17.0.21.1 unless noted)

Mandatory gates:
- `make adapter-coverage` — **PASS**: `jacoco:0.8.13:check (coverage-floor)`:
  "All coverage checks have been met." Parity with the retired checker:
  BUNDLE line ratio computed from the generated report = **86.88%**
  (baseline 86.07%, floor 85.0) — same denominator (agent on default +
  large-archive executions only), same exclusion.
- `make java25-e2e` (pinned Temurin 25) — **PASS**: 13 tests, 0 failures.
- `make adapter-test` — **PASS**: 203 tests, 0 failures.
- `make java-lint` — **PASS** (0 new findings).
- `make supply-chain-scan` — **PASS** (SBOMs + both Trivy scans, exit 0,
  without the deleted triage validator).
- `make license-inventory` — **PASS** ("THIRD-PARTY-NOTICES.md is current").

Negative probes (fail-closed verification of the native guards):
- **A — coverage floor**: floor temporarily raised to 0.99 →
  `check@coverage-floor` **FAILED (exit 1)**: "Rule violated for bundle
  flpath-java-analysis-adapter: lines covered ratio is 0.86, but expected
  minimum is 0.99". Pom restored byte-identical after the probe.
- **B — pattern matches nothing**: `mvn test -Djava25.skip=false
  -Dtest=NoSuchTestHere` → **FAILED (exit 1)**: surefire
  `failIfNoSpecifiedTests`: "No tests matching pattern were executed!"
- **C — silent lane reduction** (tag renamed so the java25 execution runs
  zero tests): `groups` temporarily set to a nonexistent tag → **FAILED
  (exit 1)**: surefire `failIfNoTests` on the `java25-test` execution:
  "No tests were executed!" — exactly the class of silent reduction the
  retired `check_surefire_lane.py` existed to catch. Pom restored after.

Operational note: the first `java25-e2e` run failed with 100 compilation
errors because it was launched concurrently with `adapter-coverage` — the
two lanes share `target/` and the coverage lane's `clean` raced the java25
compile. Not a change defect; the serial rerun is green. CI runs lanes as
separate runner jobs, so the race is local-only.

## Policy disposition (supply-chain triage)

`statement` is now a reviewed-by-convention field: Trivy 0.72 natively
honors `expired_at` (#74 probe-verified: an entry dated 2020-01-01 did not
suppress its CVE), and the triage file is a small reviewed diff — the
kubernaut precedent (`.govulncheck-ignore.yaml`, tool-native reason+expiry
enforcement, zero repo-owned validation code) shows the policy holds
without a validator. Residual accepted by the owner: an entry without a
statement is no longer machine-rejected.

## CodeRabbit round 2 disposition (per-entry expiry guard)

| # | Finding | Disposition |
|---|---------|-------------|
| (4847641217, unresolved) | the REVIEW_01 count check does not associate an expiry with its entry — an `expired_at:` inside a `statement: \|` block scalar inflates the count (CVE-2026-0002 probe) | Fixed in GREEN_02 — replaced by `tools/gates/trivyignore_guard.awk`: a strict line-grammar allowlist (per-entry expiry pairing, indent-pinned entry starts, leading-quote rejection on every key line and continuation, unquoted yyyy-mm-dd value shape, header rules, catch-all). Plan `docs/plans/PLAN-190-native-gates-round2.md` (v7) converged through 7 adversarial review rounds; matrix runner `tools/gates/test_trivyignore_guard.sh` (bash) committed as RED_02 (23 of 43 cells failing against the count check, including the exact CodeRabbit exploit) and green in GREEN_02 (43/43; 44/44 after REVIEW_03's second-header cell). Lane receipts: the empty triage file passes `make supply-chain-scan` end-to-end; CodeRabbit's exact two-entry exploit fails with "entry without expired_at" |

Plan-review loop receipts (rounds 1–7): inline-flow invisibility (blocker),
phantom decoy `- id:` entries, quoted-scalar smuggling at key indent
(critical, closed by non-empty values + leading-quote rejection),
deferred-quote openings after empty key values, CRLF/BOM normalization,
near-miss key tokens, `[]`-terminality, pre-entry catch-all, paths/purls
key-line scoping — all folded into the plan and covered by matrix cells.

## CodeRabbit review (round 1) disposition

| # | Finding | Disposition |
|---|---------|-------------|
| 1 (minor) | plan overstated the weakening guarantee — a lowered floor passes below 85% by design; review is the control | Fixed — plan wording corrected: PR review is the control for config weakening |
| 2 (major) | Trivy honors `expired_at` only when PRESENT; an entry without it suppresses indefinitely | Fixed in REVIEW_01 (bash count) — round 2 then showed the count was gameable; superseded by the GREEN_02 allowlist guard above |
| 3 (major) | `MAVEN_ARGS=-DskipTests` bypassed the java25 visibility guard (Surefire returns before evaluating failIfNoTests) | Fixed — the recipe pins `-DskipTests=false -Dmaven.test.skip=false`; probe E: under `MAVEN_ARGS=-DskipTests` the lane still ran 13 tests, exit 0 |
| 4 (major) | missing `target/jacoco.exec` silently skips report AND check (probe G: bare `check@coverage-floor` exits 0 with no data) | Fixed — the recipe requires a non-empty `target/jacoco.exec` before the report/check chain; probe F: under `MAVEN_ARGS=-DskipTests` the lane runs the full suite (203 tests) and enforces the floor; probe G demonstrates the guard fires on absent data |

## Constraint interplay note

The two `-DskipTests=false` pins convert env-var bypass attempts into
full test execution (the strongest outcome: the lane cannot be made to
skip), and the exec-presence check covers skip paths that write no data
(e.g. a future agent-configuration regression).

Branch protection (set 2026-12-08, all 7 lanes required, strict): lane
failure, lane deletion, and lane weakening are all merge-blocking. The
required-check list is the wiring guard; PR review is the trust root for
config weakening (trivially reviewable diffs).

## Constraints honored

- No count-based gates (owner policy 2026-12-08) — `failIfNoTests` is a
  visibility guard: only absence is fatal, never the number.
- java-lint Temurin 17.0.21.1 pin untouched; java25 stays a behavior lane
  (no PMD/lint text added to it).
- Coverage denominator unchanged from #75.
