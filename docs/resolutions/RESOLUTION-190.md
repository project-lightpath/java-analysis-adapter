# RESOLUTION-190 — `make validator-test` runs in CI

Issue: #190. Branch: `issue-190-validator-ci`. Plan: `docs/plans/PLAN-190.md`.

## What changed

1. **RED_01 (`483f1cb0`)** — `ValidatorLaneWiringTest` added to
   `tools/gates/test_validators.py`: pins a `validator-tests` job in
   `.github/workflows/ci.yml` that runs `make validator-test`, with
   `runs-on` / `timeout-minutes` / `persist-credentials: false` anchors
   and a no-count-based-gate policy pin (owner policy 2026-12-08).
   Verified failing before the fix (1 failure of 105).
2. **GREEN_01 (`6ba20935`)** — the `validator-tests` CI job added to
   `.github/workflows/ci.yml`: `ubuntu-latest`, 5-minute timeout, checkout
   with `persist-credentials: false`, `run: make validator-test`. The suite
   is pure-stdlib Python — no JDK, no pip deps, no `setup-python` needed.
3. **REVIEW_01 (`40bd4ffb`)** — review round 1 hardening: the
   `make validator-test` pin binds to an extracted `run:` command (exact
   match), `run: |` block scalars rejected, job must not be conditional or
   `continue-on-error`, count-policy regex tightened to word-boundary
   forms.
4. **REVIEW_02** — review round 2 hardening: the `if:`-free pin extended
   to any indentation depth (step-level `if: false` previously failed
   open); any `run:` whose value begins on a following line is rejected
   (plain multi-line scalars like `run:\n  make validator-test\n  || true`
   previously hid their continuation from every pin); count-policy regex
   made case-insensitive; PLAN-190 step 3 wording corrected.
5. **REVIEW_03** — review round 3 hardening: plain-scalar continuations
   after a same-line `run:` value rejected (a deeper-indented `|| true`
   following line previously folded into a neutered command while every
   pin still passed); step/job-level `env:`/`shell:` overrides pinned
   absent (a PATH override plus a committed fake `make` previously
   neutered the lane silently); evidence receipt upgraded to a
   duplicate-key-strict YAML loader (GitHub rejects duplicate workflow
   keys that `yaml.safe_load` silently tolerates — the shipped file has
   none, verified strict).
6. **REVIEW_04 (`60723ecb`)** — review round 4 hardening: dash-inline step
   keys (`- if:`, `- env:`) accepted by the conditional/env pins; the
   command extraction anchored to real `run:` step lines (comments and
   `name: run:...` labels previously satisfied the pin).
7. **REVIEW_05** — review round 5 hardening: `working-directory:` and
   `defaults:` pinned absent (a step-level working-directory plus a
   committed decoy Makefile previously neutered the lane); the
   `persist-credentials: false` anchor bound to a key-line regex instead
   of a comment-satisfiable substring; resolution-doc structure fixed
   (round-1 rows 5–7 restored, REVIEW_04 changelog entry added).
8. **REVIEW_06** — review round 6 hardening: the `persist-credentials:
   false` anchor bound to the checkout step's own `with:` block — a decoy
   `with:` block on an unrelated action previously satisfied the pin
   while the checkout left the auth token in `.git/config`.
9. **REVIEW_07** — review round 7 hardening: the round-6 checkout-with
   regex was not indentation-bounded — any other key in the checkout's
   `with:` block re-armed the traversal into later steps, and a fork
   action name (`actions/checkout-evil@v1`) satisfied the anchor. The
   regex now requires `with:` immediately after the checkout `uses:`
   line, backreference-bounded deeper-indented keys, and a
   word-boundary action name.
10. **REVIEW_08** — review round 8 hardening: one-character fix — the
   checkout-with pin requires whitespace after the `persist-credentials:`
   colon (`[ \t]+`), so a no-space plain-scalar continuation of another
   `with:` key (`persist-credentials:false` folded into a `foo: bar`
   value — valid YAML, accepted by GitHub, leaving the input unset and
   the checkout persisting its token) can no longer satisfy the anchor.
11. **REVIEW_09** — review round 9 hardening: the pure-regex
   checkout-with anchor replaced with a per-checkout min-indent pin —
   a block-scalar value inside `with:` (e.g. `ssh-known-hosts: |`)
   could host a decoy `persist-credentials: false` while the real input
   regressed to `true`, and a hardened second checkout could redeem a
   token-persisting first one. Every checkout step's `with:` block now
   must carry the key at its minimum key indent (block-scalar content is
   always strictly deeper).
12. **REVIEW_10** — review round 10 hardening: the checkout-step
   detection regex tolerates YAML-quoted action refs — a quoted second
   checkout (`uses: "actions/checkout@v7"`) with
   `persist-credentials: true` previously escaped the per-checkout pin
   (quoting × multi-checkout was the unprobed pairwise cell).
13. **REVIEW_11** — review round 11 hardening: `uses:` steps must carry
   their value on the same line — an off-line `uses:` value (plain
   continuation or block scalar) parses to the same string GitHub
   receives but evaded checkout detection, letting a token-persisting
   checkout hide next to a hardened one (continuation × multi-checkout,
   the `uses:` analogue of the round-3 `run:` guard).
14. **REVIEW_12** — review round 12 hardening: the `uses:` same-line
   guard covers block-scalar indentation indicators (`|2`, `>-2`, …),
   and checkout detection is case-insensitive — GitHub action refs are
   case-insensitive, so `Actions/Checkout@v7` was a working unpinned
   checkout.

## Evidence receipts (gates, 2026-12-08)

- `make validator-test` — **OK, 105 tests, 0 failures** (was 104 before
  this change; the +1 is the new wiring test — a coverage receipt, not a
  count gate).
- `make java-lint` (JDK_BOOTSTRAP = Temurin 17.0.21.1 pinned home) —
  **PASS**: PMD new findings 0, CPD new duplications 0, baseline findings
  allowed 21, BUILD SUCCESS.
- `make adapter-test` — **PASS**: 196 tests, Failures 0, Errors 0,
  Skipped 0, BUILD SUCCESS (7:40).
- CI YAML validated with a duplicate-key-strict loader (GitHub rejects
  duplicate workflow keys that `yaml.safe_load` silently tolerates;
  none present) and the job block matches the wiring anchors.

## Adversarial review disposition (round 1)

| # | Finding | Disposition |
|---|---------|-------------|
| 1 | `make validator-test` pin satisfiable by a comment (major) | Fixed in REVIEW_01 — pin binds to extracted run commands, exact match |
| 2 | count-policy blind to `run: \|` block scalars (minor) | Fixed in REVIEW_01 — block scalars rejected outright |
| 3 | job can be made conditional / continue-on-error silently (minor) | Fixed in REVIEW_01 — both shapes pinned absent |
| 4 | count regex false positive on `2>&1` (nit) | Fixed in REVIEW_01 — word-boundary regex; command pin exact-match fails closed |
| 5 | PRE-EXISTING: `persist-credentials: false` missing on adapter-tests / service-loader-e2e / java-lint checkouts | Out of scope for #190 — recorded as a follow-up candidate for the owner (separate hygiene commit/issue) |
| 6 | PRE-EXISTING: action version drift in java25-e2e (setup-java@v4, upload-artifact@v4) | Out of scope for #190 — follow-up candidate |
| 7 | EVIDENCE_01 outstanding | This document |

## Adversarial review disposition (round 2)

| # | Finding | Disposition |
|---|---------|-------------|
| 1 | step-level `if:` escapes the 4-space-anchored conditional pin (major) | Fixed in REVIEW_02 — `^\s+if:` at any depth; probed, fails closed |
| 2 | plain multi-line run scalar hides `|| true` continuation (major) | Fixed in REVIEW_02 — any `run:` ending a line is rejected; probed, fails closed |
| 3 | RESOLUTION-190/REVIEW_01 overstated probe completeness | Fixed here: round-1 and round-2 cells recorded separately; history not rewritten |
| 4 | count regex case-sensitive (`Expected Tests: 5` slips through) (nit) | Fixed in REVIEW_02 — re.IGNORECASE |
| 5 | PLAN-190 step 3 garbled wording (nit) | Fixed in REVIEW_02 |

## Adversarial review disposition (round 3)

| # | Finding | Disposition |
|---|---------|-------------|
| 1 | plain-scalar continuation after same-line run: value (`run: make validator-test` + deeper `|| true`) fails open (major) | Fixed in REVIEW_03 — continuation lines rejected; probed at both continuation indents, fails closed |
| 2 | step-level `env:`/`shell:` un-pinned; a PATH override plus a fake `make` neuters the lane (minor; class-wide property of the textual-anchor style, also in Java25LaneWiringTest) | Fixed in REVIEW_03 for this class — `env:`/`shell:` pinned absent at any depth; the sibling-class residual recorded as a follow-up candidate (MAKE env var does not neuter; PATH override does) |
| 3 | `yaml.safe_load` receipt tolerates duplicate keys GitHub rejects (nit) | Fixed — receipt re-run with a duplicate-key-strict loader; shipped ci.yml has none |

## Adversarial review disposition (round 4)

| # | Finding | Disposition |
|---|---------|-------------|
| 1 | dash-inline step key `- if: false` escapes the `^\s+if:` pin (major) | Fixed in REVIEW_04 — `^\s*-?\s*if:`; probed, fails closed |
| 2 | command extraction `run:\s*(.+)` unanchored — satisfied by `# run:` comments and `name: run:make ...` labels (major; reopens round-1 class) | Fixed in REVIEW_04 — anchored `^\s*-?\s*run:[ \t]*(.+)$`; comment-only and name-capture probes fail closed |
| 3 | same dash-inline escape for the env:/shell: pin (minor) | Fixed in REVIEW_04 — `^\s*-?\s*(env\|shell):`; probed, fails closed |

Round-4 note: the round-3 rows above said "at any depth"; the dash-inline
key form (`- if:`, `- env:`) is a distinct layout GitHub accepts, closed
only in REVIEW_04. The comment-then-continuation shape (deeper comment
between an on-line run: value and a deeper continuation) is invalid YAML
on conformant parsers — not exploitable on GitHub, no pin needed.

## Adversarial review disposition (round 5)

| # | Finding | Disposition |
|---|---------|-------------|
| 1 | `working-directory:`/`defaults:` un-pinned — a step-level working-directory plus a committed decoy Makefile neuters the lane (minor) | Fixed in REVIEW_05 — `working-directory:`/`defaults:` pinned absent (dash-inline aware); both shapes probed, fail closed |
| 2 | `persist-credentials: false` anchor comment-satisfiable (nit) | Fixed in REVIEW_05 — anchored key-line regex `^\s*-?\s*persist-credentials:\s*false\s*$` |
| 3 | round-4 note paragraph split the round-1 table, orphaning rows 5–7 (minor, docs) | Fixed in REVIEW_05 — rows restored to the round-1 table, note moved below the round-4 table |
| 4 | REVIEW_04 missing from the changelog (nit, docs) | Fixed in REVIEW_05 — item 6 added |

## Adversarial review disposition (round 6)

| # | Finding | Disposition |
|---|---------|-------------|
| 1 | `persist-credentials: false` key in ANY step's `with:` satisfies the pin while the checkout persists its token (minor) | Fixed in REVIEW_06 — the anchor then required `uses: actions/checkout` followed by a `with:` block containing the key; the round-6 decoy probe (checkout without `with:`) failed closed. Round 7 later showed that fix itself failed open once the checkout's `with:` held any other key — closed in REVIEW_07 |

## Adversarial review disposition (round 7)

| # | Finding | Disposition |
|---|---------|-------------|
| 1 | REVIEW_06's checkout-with regex not indentation-bounded: a benign key in the checkout's `with:` re-arms traversal so a decoy step's `persist-credentials: false` matches (major); fork action name `actions/checkout-evil@v1` also satisfies the anchor (1b) | Fixed in REVIEW_07 — `with:` must immediately follow the checkout `uses:` line; keys strictly deeper than `with:` via backreference; action name word-boundary `(?:@\|[ \t])`. Probes: decoy-with-extra-key, decoy-without-with, and fork-name shapes all FAIL; real and extra-with-key shapes PASS. Two benign fail-closed residuals accepted: blank line between `uses:` and `with:`, trailing comment after `false`. Wiring-only pin, no scan-global diagnostic blast radius |

## Adversarial review disposition (round 8)

| # | Finding | Disposition |
|---|---------|-------------|
| 1 | `persist-credentials` anchor satisfiable by a no-space plain-scalar continuation of another `with:` key (`foo: bar` + deeper `persist-credentials:false` — valid YAML/GitHub, input unset, token persisted) (major) | Fixed in REVIEW_08 — `[ \t]+` after the colon; probe FAILS, real and double-space shapes PASS. Fail-closed residuals dispositioned, no pin needed: `uses:` comment adjacency breaks, decoy `with:` in another step, tab/space mixes, `False` capitalization, nested map under `with:` (GitHub schema rejects non-scalar `with:` values), quoted `"false"`, `persist-credentials_extra`, CRLF (normalized by `read_text`), `run: >` folded scalars (exact-match pin), `uses: actions/checkout @v7` (GitHub grammar rejects) |

## Adversarial review disposition (round 9)

| # | Finding | Disposition |
|---|---------|-------------|
| 1 | block-scalar value inside the checkout `with:` (e.g. `ssh-known-hosts: \|`) hosts a decoy `persist-credentials: false` while the real input is `true` (major) | Fixed in REVIEW_09 — regex replaced with a per-checkout min-indent pin; block-scalar content is strictly deeper than the key level, so a decoy line cannot satisfy the key-level requirement. Probed: decoy shape FAILS, real shapes PASS |
| 2 | a second, pinned checkout satisfies the anchor while a first checkout persists its token (minor) | Fixed in REVIEW_09 — the pin iterates over ALL checkout steps; the true-then-false sequence FAILS |
| 3 | round-8 disposition overstated coverage (nit, docs) | Fixed here — the round-8 residual list covered nested maps but not block-scalar hosts or multi-checkout shapes; rounds 8/9 cells recorded separately |

## Adversarial review disposition (round 10)

| # | Finding | Disposition |
|---|---------|-------------|
| 1 | quoted `uses:` scalar on a second checkout escapes checkout detection, so a token-persisting quoted checkout hides behind a hardened unquoted one (minor; the quoting × multi-checkout pairwise cell) | Fixed in REVIEW_10 — detection broadened to `['\"]?` with `@`/space/quote/EOL alternatives; both quoted second-checkout shapes FAIL, single quoted hardened checkout PASSES, fork-name and unquoted-decoy regressions still FAIL |

## Adversarial review disposition (round 11)

| # | Finding | Disposition |
|---|---------|-------------|
| 1 | off-line `uses:` value (plain continuation or block scalar) evades checkout detection, letting a token-persisting checkout hide next to a pinned one (major; continuation × multi-checkout — the `uses:` analogue of the round-3 `run:` guard) | Fixed in REVIEW_11 — `uses:` must carry its value on the same line; round 12 later showed the indicator class `[+-]?` missed explicit indentation indicators (`\|2`, `>-2`, …), closed in REVIEW_12 |

## Adversarial review disposition (round 12)

| # | Finding | Disposition |
|---|---------|-------------|
| 1 | block-scalar `uses:` with an explicit indentation indicator (`\|2`, `>-2`, `\-2`, `\|2-`, `\|2 # comment`) escapes the round-11 guard and checkout detection (major) | Fixed in REVIEW_12 — `[+-]?` → `[0-9+-]{0,2}`; all five indicator shapes FAIL, real shapes PASS |
| 2 | case-variant action ref `Actions/Checkout@v7` evades case-sensitive checkout detection (minor; GitHub owner/repo names are case-insensitive — the case analogue of round-10's quoting cell) | Fixed in REVIEW_12 — detection compiled with `re.IGNORECASE`; case-variant sneaky second checkout FAILS, case-variant hardened checkout PASSES |

## Owner actions (not automatable in-tree)

- Mark the `validator-tests` check **required** in branch protection
  (recommended in the issue scope: same standing as the lanes it guards).
- Optional follow-up issues for the two pre-existing findings above.

## Constraints honored

- No count-based gate anywhere; test counts appear only as evidence
  receipts above, never as pass conditions.
- java-lint Temurin 17.0.21.1 pin untouched; java25 lane stays a behavior
  lane (no PMD/lint text in the new job).
