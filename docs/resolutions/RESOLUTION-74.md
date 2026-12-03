# RESOLUTION-74 — CI supply-chain lane: vulnerability scanning, SBOM, Dependabot

Issue: project-lightpath/java-analysis-adapter#74
Branch/PR: `issue-74-supply-chain` (stacked on `issue-75-coverage-lane` / PR
#125 / PR #123; rebases onto main as they merge).
Plan: `docs/plans/PLAN-74.md` (adversarial plan review round 1: 1 blocker +
4 majors + 4 minors, all addressed — see the plan's dispositions section).

## What was delivered

1. **Remediation first** (the lane must be green on main, not fail on day
   one). Live Trivy 0.72.0 scan of the pre-change tree found **34 findings
   (18 HIGH / 16 MEDIUM)**:
   - `jackson-core`/`jackson-databind` **2.17.2** (DIRECT, 16 CVEs) →
     **2.23.0** in BOTH poms (root and tools/java-lint-maven-plugin — the
     gate tool carried its own vulnerable pin, which would have been a false
     green had only the root pom been bumped).
   - `guava` 33.6.0-jre (transitive via sootup, CVE-2026-102554 HIGH) →
     **33.8.0-jre** via root `dependencyManagement`; Dependabot owns the
     ratchet.
   - `plexus-utils` 3.6.0 (lint-plugin build-time, CVE-2025-67030 HIGH) →
     **3.6.1** via the tools pom's `dependencyManagement`.
2. **SBOM: CycloneDX** (`cyclonedx-maven-plugin` 2.9.1, spec 1.6) generated
   for BOTH poms per build and uploaded as CI artifacts (90-day retention).
   Justification vs SPDX: native Maven plugin, Trivy consumes CycloneDX
   directly (the scan target IS the SBOM), per-component structure feeds
   #86, OWASP-tooling alignment. The SBOM is the per-build record of the
   resolved dependency set — the answer to "where the digest-pinned lockfile
   story ends": Maven Central artifacts are version-pinned (not
   digest-locked); the SBOM records what actually resolved each build.
3. **Scanning: Trivy** (0.72.0, pinned via the action's `version:` input)
   against both SBOMs, **failing on MEDIUM/HIGH/CRITICAL** (`--exit-code 1`) against the
   WITH-TESTS SBOMs (`-DincludeTestScope=true`, supersets of the runtime
   trees) — the issue's acceptance demands that a vulnerable TEST dependency
   fails the lane; the runtime-only SBOMs feed the license inventory (#86).
   The scan definition lives ONLY in the make recipe; CI's digest-pinned
   `aquasecurity/setup-trivy@3fb12ec12f41e471780db15c232d5dd185dcb514 # v0.2.6`
   is purely the installer (trivy-action was replaced in review round 1 —
   it has no install-only mode), then CI runs `make supply-chain-scan`.
4. **Triage/allow-list path**: `.trivyignore.yaml` uses Trivy's NATIVE schema
   (`id`, `expired_at`, `statement`), passed explicitly via
   `--ignorefile .trivyignore.yaml` (the YAML ignore file is experimental and
   NOT auto-loaded — live-probed). **CORRECTED (CodeRabbit round, probe
   re-verified with a live vulnerable dependency): Trivy 0.72.0 itself
   HONORS `expired_at`** — an entry dated 2020-01-01 did not suppress its CVE
   in a controlled probe; the original plan's claim that pruning landed in
   0.73.0 was wrong (an earlier "confirming" probe was vacuous: the probed
   CVE no longer existed in the remediated tree). `check_trivyignore.py`
   therefore provides defense-in-depth — schema completeness (statement and
   expired_at present, no unknown fields) and stale-entry visibility — not
   the sole expiry enforcement. Currently zero entries — nothing is triaged.
5. **Make targets**: `supply-chain-sbom` (pinned JDK, digest-verified Maven,
   both poms) and `supply-chain-scan` (fail-closed trivy check with install
   hint → triage validation → in-recipe SBOM regeneration (freshness: no
   stale-BOM scan) → two trivy invocations (0.72.0 accepts one target each)
   with the identical flag set). Both in `.PHONY`.
6. **Dependabot** (`.github/dependabot.yml`): maven + github-actions
   ecosystems, weekly. Dependabot PRs are subject to the full gate set
   (adapter-test floor, coverage floor, Trivy). All SHA pins carry `# vX.Y.Z`
   comments so the actions updater can maintain them.

## Evidence

- Pre-remediation scan receipt: 34 findings (18 HIGH/16 MEDIUM) across
  jackson-core/databind 2.17.2 and guava 33.6.0-jre (Trivy 0.72.0, DB
  2026-12-01).
- Post-remediation `make supply-chain-scan`: **exit 0, zero findings at
  MEDIUM/HIGH/CRITICAL**; root BOM 29 components (jackson 2.23.0,
  guava 33.8.0-jre), lint-plugin BOM 11 components (jackson 2.23.0,
  plexus-utils 3.6.1).
- **Red-first proof (issue acceptance)**: scratch worktree reverting only
  `jackson.version` to 2.17.2 → the lane FAILS (`make: *** [supply-chain-scan]
  Error 1`) with 8 HIGH + 8 MEDIUM findings on the root BOM in
  `target/trivy-report.json` — exactly the issue's acceptance: a PR merging a
  vulnerable dependency fails the lane.
- Triage-validator probes: active suppression works (`--ignorefile` +
  native schema); expired entry NOT honored by 0.72.0 (Trivy itself prunes
  it — probe-verified with a live vulnerable dependency; the validator is
  defense-in-depth for schema completeness); RED_74_1 seven cells +
  fail-closed subprocess test,
  GREEN: validator-test lane 40/40.
- Compatibility gates with jackson 2.23.0: `make adapter-test` **1132**
  (floor met — no behavioral drift), `make java-lint` PASS under the pinned
  JDK, `make evidence-validate` green.

## Documented residuals

- **Trivy vulnerability DB**: a moving artifact fetched at scan time from
  `ghcr.io/aquasec/trivy-db` without signature verification; a live-DB defect
  can break the lane (a 2026 lookup panic on 0.70.0 broke an unrelated
  repo's gate). Failure mode: re-run; follow-up option: digest-pinned
  mirrored DB via `--db-repository` + `--skip-db-update`. A CI cache step was
  removed in review (a static cache key is saved once and never updated, and
  without `--skip-db-update` Trivy re-downloads anyway); the DB downloads
  per run (~40 s).
- **Trivy 0.72.0 pin**: matches the spike; re-pin deliberately (the plan's
  coordinated-pin discipline applies to TRIVY_SEVERITIES/CYCLONEDX_VERSION/
  action SHA/version input together).
- **SBOM licenses empty**: CycloneDX license population is #86's problem
  (this PR's SBOM is the component/version inventory; license attribution is
  the next issue's surface).

## Required-check note (for the maintainer)

As with `adapter-coverage` (#75): the `supply-chain` CI job is designed as a
merge-blocking required check — please add it to branch protection when
merging (admin action, outside this repo's files).
