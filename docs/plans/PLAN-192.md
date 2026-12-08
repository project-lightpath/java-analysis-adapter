# PLAN-192 — 25-record diagnostic message drift signal (message-exclusion residual)

Issue #192. Branch `issue-192-message-drift-signal`. Residual from
#187 (RESOLUTION-187.md, "Residuals"): the compared view drops the
diagnostic `message`, so a pin-advance re-record shows structural drift
in the PR diff but message churn (error wording, code hints) passes
silently.

## Preflight (done, scratch — not committed)

Mutated both `"reached end of file while parsing"` messages in
er2b of `spike/results/javac-symbol-resolver-observation-25.json`
(appendage ` (MUTATED PROBE)`), ran `Java25ResolverAccuracyTest` under
the pinned Temurin 25.0.5.1+2: **5/5 green** — `committedObservation25
MatchesAFreshRun` cannot see message text. Record restored
(`git checkout`). The invisibility is confirmed, not assumed.

## Design decision: (a) message digest per cell

- (a) **Chosen.** A SHA-256 over the cell's sorted diagnostic message
  list, stored as an additive per-cell `messageDigest` field in the
  record, excluded from `comparedView`, printed by
  `Java25ResolverObservationMain` at record time. Zero routine-cost
  (routine comparisons still compare code|path|line|column only), full
  visibility at the only moment it matters (the re-record PR diff and
  the Main's stdout).
- (b) Opt-in message comparison flag — rejected: a flag is a procedure
  that must be remembered; a stored digest is a fact that is diffed by
  the PR review itself. The issue's own failure mode was "nobody
  looks"; a flag does not fix that.
- (c) Checklist item — rejected: weakest; the #187 residual existed
  precisely because nothing surfaced it.

### Digest contract (operator-facing signal purity)

The digest covers ONLY the message multiset — rows sorted by message
text (review r1 F1: sorting by the structural key made the digest a
function of keys × messages, so structural-only reordering fired a
false churn alarm), each message prefixed with its UTF-16 code-unit
count (so `"ab","c"` ≠ `"a","bc"`), SHA-256, lowercase hex. Structural-only drift (code/path/line/column change, same text)
leaves the digest unchanged: a digest change in a re-record diff always
means message churn, never a conflation with the structural signal that
`comparedView` already reddens. Empty diagnostics digest to the
SHA-256 of the empty input, so a cell gaining its first diagnostic row
is visible too.

### Where it lives

- `Java25ResolverObservationHarness.messageDigest(JsonNode cell)` —
  the pure function (default-lane testable, no JDK 25 needed).
- `observe()` emits `messageDigest` per cell (additive; the committed
  record gains it via a deliberate recording run under the pinned 25 —
  issue scope note 3 — done in this change, not deferred).
- `comparedView` is UNCHANGED and never reads the field (pinned by
  test: mutating message text and digest leaves the compared view
  byte-identical — the routine-stability contract of #187 r1 F1).
- `Java25ResolverObservationMain`: after the existing comparedView
  determinism check, requires run-1/run-2 message digests to match per
  cell (a non-deterministic message would make the stored digest
  arbitrary — refuse to record, same spirit as the existing guard),
  then prints `message digest <id> <hex>` per cell. The operator
  advancing the pin sees, in stdout and in the record diff, exactly
  which cells' message text churned.

## Control objectives (why this is worth doing)

The record is the frozen oracle for javac 25 symbol resolution — the
engine behind every DEFINITE/POSSIBLE call fact the adapter emits.
Silent oracle drift is a change-management and verification gap this
change makes visible at the developer/PR level; it supports (it does
not by itself implement) these control objectives:
- **SOC2 CC7 / CC8-adjacent** (change detection, configuration
  monitoring): the digest turns an invisible configuration-oracle
  change into a reviewable signal at the only control point (the
  pin-advance PR).
- **FedRAMP CM-3/CM-4-adjacent** (controlled changes to the baseline):
  the re-record PR now carries an explicit, diffable attestation of
  message churn, not just structural churn.
- **OWASP ASVS V14.2-adjacent** (verification of security-relevant
  tooling behavior): the resolver's error-recovery diagnostics feed
  integrity reasoning; their silent mutation is a toolchain-behavior
  change that must be visible to a reviewer.

## Test pyramid

- **Unit (default lane, no JDK 25)** —
  `Java25ResolverObservationMessageDigestTest`: digest stability,
  message-churn sensitivity, structural-immunity (signal purity,
  including the r1 F1 swapped-keys reorder probe), row-order
  canonicalization, adjacent-message boundary (length-prefix probe),
  compared-view blindness to message+digest (the #187 contract
  pinned), report content/order, and the determinism guard (accept
  equal; refuse + name diverging, second-run-only, and duplicate-id
  cells — bidirectional and malformed-input-hardened per r1 F2/r2 F2).
  These test the business contract on synthetic trees — fast, and
  they carry the digest/guard/report logic. Two residual branches are
  accepted uncovered (test-scope code, outside the adapter-coverage
  denominator): `sha256Hex`'s `NoSuchAlgorithmException` path
  (SHA-256 is mandated for every JRE) and the empty-cells paths of
  report/guard (trivial four-line loops, unreachable from the
  recording procedure over the 18-cell catalog).
- **Lane (java25, behavior only)** — one addition to
  `Java25ResolverAccuracyTest`: every observed cell carries a
  `messageDigest` faithful to `messageDigest(cell)` (64-char hex).
  No new measurement role, no count change policy violated (visibility
  guard only).
- No production code touched; same frozen-baseline discipline
  (same-pin compare, re-record on pin advance, never cross-pin diff).

## TDD sequence

1. RED_192_01 — the default-lane unit tests + the lane test, with a
   behavior-neutral compile stub (`messageDigest` → `"stub"`,
   report → empty, guard → no-op). Failing tests: churn sensitivity,
   adjacent-message boundary, report, determinism guard, lane
   faithfulness.
2. GREEN_192_01 — minimal implementation: digest, emit, report, guard,
   Main wiring.
3. GREEN_192_02 — deliberate re-record under the pinned 25 via the
   Main (adds `messageDigest` to the committed record; comparedView
   comparison unaffected — same-pin, additive-only).
4. RED_192_03 / GREEN_192_03 — adversarial review round 1 folds
   (message-only canonical order for signal purity; bidirectional
   message guard; committed-record self-consistency lane test; javadoc
   and control-framing accuracy). The re-record did NOT need redoing:
   all 18 committed digests recompute byte-identically under the fixed
   algorithm (independent Python cross-check, r1 and r2 both
   reproduced it).
5. RED_192_04 / GREEN_192_04 — review round 2 fold: duplicate cell
   ids within one run refuse (malformed-observation hardening).
6. EVIDENCE_192_01 — gates (adapter-test, java-lint under the pinned
   17, adapter-coverage floor, java25-e2e, validator-test) + receipts;
   RESOLUTION-192.md.

## Confidence

**0.82.** The design is additive with a pinned exclusion contract and
a preflight-proven failure mode; the main residual risk is the message
determinism guard refusing an otherwise-recordable run if any javac
message embeds run-varying text (paths are already path-clean by the
existing `assertNoAbsolutePaths` walk; #187's record shows deterministic
messages under the pin). If the guard fires during GREEN_192_02, the
guard is the finding — it will be surfaced, not silenced.
