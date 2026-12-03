# PLAN-74 — CI supply-chain lane: vulnerability scanning, SBOM, Dependabot

Issue: project-lightpath/java-analysis-adapter#74
Base: `issue-75-coverage-lane` @ f673021 (**stacked** on PR #125, itself stacked
on #123 — sanctioned; rebase onto main as the earlier PRs merge).
Branch: `issue-74-supply-chain`.

## Spike results (measured, Dec 2 2026, Trivy 0.72.0, DB 2026-12-01)

Live scan of the current tree: **34 findings — 18 HIGH, 16 MEDIUM**:

- `jackson-core` 2.17.2: 4 CVEs; `jackson-databind` 2.17.2: 12 CVEs (DIRECT
  dependency, version pinned in pom.xml — now known-vulnerable).
- `guava` 33.6.0-jre: 1 HIGH (CVE-2026-102554, DoS) — transitive via sootup.

CycloneDX SBOM via `cyclonedx-maven-plugin:2.9.1`: works (3.5 s, spec 1.6,
29 components; license fields empty — an issue-#86 problem, not #74's).

## Design

> NOTE (round-1 dispositions): §3's original "HIGH,CRITICAL" severity gate and
> `expire-date` field name, and §6's "trivy-action scan" job shape, are
> SUPERSEDED by the dispositions section at the end of this plan (MEDIUM also
> gated; Trivy-native `expired_at`/`statement`; setup-trivy as installer, then
> `make supply-chain-scan`).

### 1. Remediation FIRST (the lane must be green on main, not fail on day one)

- `jackson.version` 2.17.2 → **2.23.0** (current latest release; clears every
  listed CVE — fixed versions cited by Trivy are ≤ 2.22.2).
- `guava` pinned to **33.8.0-jre** via `<dependencyManagement>` (transitive
  via sootup; fixes CVE-2026-102554).
- Full gates after the bump (adapter-test floor 1132, java-lint under the
  pinned JDK, evidence-validate) prove compatibility — Jackson is used for
  report/baseline JSON in the adapter and lint plugin.

### 2. SBOM: CycloneDX (choice justified)

- `cyclonedx-maven-plugin` 2.9.1 (version pinned in pom `<pluginManagement>` /
  CLI goal with explicit version), `makeAggregateBom`, JSON + XML outputs.
- Why CycloneDX over SPDX: native first-party Maven plugin (no external
  tooling in the build), Trivy consumes CycloneDX directly (the scan target
  IS the SBOM), per-component license metadata doubles as #86's inventory
  source, and it is the OWASP-ecosystem standard the audit's ASVS V14.1
  controls assume.
- SBOM generated per CI build, uploaded as an artifact (retention 7 days);
  the committed record of the resolved dependency set closes the issue's
  "document where the digest-pinned lockfile story ends" item: Maven Central
  artifacts are version-pinned (not digest-locked); the SBOM is the
  per-build, tamper-evident record of what actually resolved.

### 3. Vulnerability scanning: Trivy, SBOM-fed, HIGH/CRITICAL fails

- `trivy sbom target/bom.json --scanners vuln --severity HIGH,CRITICAL
  --exit-code 1` — scanning the CycloneDX (not the pom) means the scan sees
  the RESOLVED tree including the dependencyManagement guava pin.
- CI job `supply-chain` uses the digest-pinned `aquasecurity/trivy-action`
  (commit-SHA pin, matching the repo's digest-verification culture), with the
  vulnerability DB cached.
- **Triage/allow-list path**: `.trivyignore.yaml` entries must carry an
  `expire-date` and a rationale comment. A new validator
  (`spike/scripts/check_trivyignore.py`, run in the validator-test lane and
  the CI job) fails the gate on entries that are expired (forcing re-triage),
  missing expire-dates, or missing rationale — the allow-list cannot silently
  rot. Triage workflow documented in AGENTS.md + RESOLUTION-74.

### 4. Local reproduction: make targets (fail-closed, no silent skips)

- `supply-chain-sbom`: pinned JDK (bootstrap-jdk17.sh pattern), cyclonedx
  goal, outputs `target/bom.json`/`bom.xml`. Works with Maven alone.
- `supply-chain-scan`: runs the Trivy scan; if `trivy` is not installed,
  FAILS CLOSED with an install hint (never silently skips a scan — AGENTS.md
  defect class) — `TRIVY_BIN` override for CI's action-installed binary or
  the digest-pinned action path.

### 5. Dependabot

- `.github/dependabot.yml`: ecosystems `maven` (root) and `github-actions`
  (root), weekly schedule, default reviewers/labels none (repo has neither).
  Dependabot PRs then flow through the same Trivy gate (a Dependabot bump
  introducing a vulnerable version fails the lane) and the adapter-test
  floor. First PR arrives within a cycle of landing.

### 6. CI job `supply-chain`

setup-java 17 + maven cache → `make supply-chain-sbom` → digest-pinned
trivy-action scan of `target/bom.json` (fail on HIGH/CRITICAL) →
`check_trivyignore.py` → upload SBOM + Trivy JSON report `if: always()`.
Timeout 15 min (SBOM 4 s, scan ~1 min).

## TDD sequence

- **RED_74_1** (`test_validators.py`, additive class): triage-file validator —
  (a) valid entry with future expire-date + rationale passes; (b) missing
  expire-date fails; (c) missing rationale fails; (d) EXPIRED entry fails
  (stale triage re-surfaces); (e) unparsable YAML fails; (f) absent file
  passes only when there is nothing to triage (file optional, validity
  mandatory).
- **GREEN_74_1**: `spike/scripts/check_trivyignore.py`.
- **RED_74_2** (wiring): Makefile `supply-chain-sbom`/`supply-chain-scan`
  recipes (pinned JDK, cyclonedx version, trivy exit-code/severity flags,
  fail-closed trivy-missing path); `ci.yml` supply-chain job; dependabot.yml
  has maven + github-actions; pom has the remediated pins.
- **GREEN_74_2**: all wiring + remediation (jackson 2.23.0, guava 33.8.0-jre)
  + dependabot config + AGENTS.md note.
- **EVIDENCE_74**: gates green post-remediation; Trivy clean at
  HIGH/CRITICAL (mediums recorded, not gated — documented decision);
  **red-first proof**: scratch branch reverting `jackson.version` to 2.17.2 →
  the lane FAILS with the CVE list (issue acceptance: a PR merging a
  vulnerable dependency fails the lane); SBOM receipt (29→N components with
  the guava pin); triage validator receipts; `docs/resolutions/RESOLUTION-74.md`.

## Decisions for adversarial review to pressure-test

- D1: Scanning the SBOM vs scanning the pom/fs — resolved-tree accuracy vs
  build order coupling (SBOM must be generated before the scan in the same
  job).
- D2: MEDIUM findings recorded but not gated — right noise/signal trade?
  (18 HIGH/16 MEDIUM today; after remediation both should be ~0.)
- D3: Digest-pinned trivy-action vs distro trivy — supply-chain of the
  scanner itself.
- D4: Remediation inside #74 — scope creep or necessity (a red lane on main
  is worse)?
- D5: dependencyManagement guava pin drift risk when sootup bumps its own
  guava requirement.

## Adversarial plan review round 1 — dispositions (all findings addressed)

1. **BLOCKER (triage path silently dead):** adopted, and live-probed on Trivy
   0.72.0. The scan now passes `--ignorefile .trivyignore.yaml` explicitly
   (the YAML ignore file is experimental and NOT auto-loaded). The triage
   file uses Trivy's NATIVE schema (`id`, `expired_at`, `statement` —
   machine-checkable rationale). Probe receipts: an active entry suppresses
   its CVE (CVE-2026-54512 gone from results); an EXPIRED entry does NOT
   suppress its CVE (CVE-2026-54513 still listed despite `expired_at:
   2020-01-01`) — Trivy 0.72.0 itself honors expired_at (probe-verified
   with a live vulnerable dependency; the earlier claim that pruning landed
   in 0.73.0 was wrong; see RESOLUTION-74.md for the corrected receipt). `check_trivyignore.py` provides defense-in-depth:
   schema completeness and stale-entry visibility. The make recipe + CI both
   carry the flag.
2. **MAJOR (lint plugin's own jackson pin, outside SBOM scope):** adopted.
   `tools/java-lint-maven-plugin/pom.xml` has its own `jackson.version`
   2.17.2. BOTH POMs are remediated, and the lane generates and scans a BOM
   for EACH POM (`trivy sbom` accepts multiple targets), so the gate tool's
   dependencies are inside the scan, not a false green.
3. **MAJOR (two scan definitions + version drift):** adopted. The CI job uses
   the digest-pinned action purely as the Trivy INSTALLER (explicit pinned
   `version:` input) and then runs `make supply-chain-scan` — severity,
   exit-code, and ignorefile flags live ONLY in the make recipe.
4. **MAJOR (action pinning / DB trust chain):** adopted. CI installs Trivy
   with the digest-pinned INSTALLER action
   `aquasecurity/setup-trivy@3fb12ec12f41e471780db15c232d5dd185dcb514 # v0.2.6`
   (peeled commit SHA; `trivy-action` has no install-only mode — it would
   run `trivy image .` — so the scan definition lives solely in the make
   recipe). Trivy version pinned via the action's `version:` input to
   0.72.0 (the spike's version). Vulnerability
   DB residual documented in RESOLUTION-74: the DB is a moving artifact from
   `ghcr.io/aquasec/trivy-db` fetched at scan time (a 2026 live-DB defect has
   broken unrelated gates); failure mode and fallback (re-run; optionally
   digest-pinned mirrored DB later) recorded.
5. **MAJOR (make wiring):** adopted. `supply-chain-scan: supply-chain-sbom`
   (prerequisite — no stale-BOM scan), both targets in `.PHONY`, and the SBOM
   target routes through digest-verified `bootstrap-maven.sh` like every
   sibling.
6. **MINOR (MEDIUM ungated):** adopted — the gate covers `MEDIUM,HIGH,CRITICAL`
   (free on a clean tree; prevents medium-severity rot).
7. **MINOR (Dependabot × SHA pins):** adopted. All SHA pins carry `# vX.Y.Z`
   comments (required for Dependabot's github-actions updater); Dependabot
   owns the guava dependencyManagement ratchet (stated as the D5 answer:
   drift fails the gates visibly, a Dependabot PR fixes it).
8. **MINOR (RED_74_2 was not red):** adopted. RED_74_2 re-scoped to
   subprocess-testable behaviors: `TRIVY_BIN=/nonexistent make
   supply-chain-scan` fails closed with the install hint; absent ignorefile
   passes the validator (validity, not existence, is the contract — the scan
   gate is the enforcement for what needs triage). Pure wiring moved to
   GREEN/EVIDENCE.
9. **NITs:** adopted — "per-build record of the resolved dependency set"
   (not "tamper-evident"), SBOM artifact retention raised to 90 days, D1
   stated as confirmed (the dependencyManagement pin IS in the SBOM —
   cyclonedx builds from the resolved tree), D4 framed as necessity.

## Confidence

**0.87** (was 0.83; blocker and majors addressed with live probes). The
ignorefile round-trip, the peeled action SHA, and the native schema are
empirically verified; remediation targets verified against Trivy fixed-version
data and Central. Residual: jackson 2.23.0 test compatibility unproven until
the gates run; the Trivy DB remains a moving external dependency (documented);
Dependabot's first PR only verifiable after landing.
