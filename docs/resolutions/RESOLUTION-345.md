# RESOLUTION-345 — javac AST constructor gate: build + review record

Branch `javac-ctor-gate` (off `243-c-fresh-build @ 979502f3`), commits
2950f4cb (RED) → dd6e99ca (GREEN) → 1323c155 (REFACTOR_1) → bb0c1544
(REFACTOR_2), plus the post-review documentation/prose fold, the Q5
follow-up (RED_345_2 → EVIDENCE_345_2 → the review folds through
4bbedefb), and the origin/main merge (1cfc22a3 — on the remote, all
gates green). LANDING ORDER SUPERSEDED (owner rulings 2026-12-19; see
PLAN-345's landing-order note): the gate rides S3b (#355, which closes
#345); S3a (#356, producer evidence) lands AFTER it; PR-D (#357) merges
first.

## Gates

HISTORICAL receipts (the pre-merge fold tree @ 542e862b): all three exit
0 under the pinned JDKs — adapter-test 2409+1+335 zero failures,
java-lint 0 new findings, adapter-coverage floor met with the java25
lane's 14 cells green; the builder ran all three and the reviewer
re-verified compilation + 12 filtered cells (k341–k363 family, k364) —
11 run / 0 fail and 1 run / 0 fail respectively (receipts in PLAN-345).
The FINAL gate receipt is the origin/main merge @ 1cfc22a3 (on the
remote; the first validation of the #340 work with main's #343/#348
together): adapter-test 2455+1+335 zero failures, java-lint 0 new
findings (31 baseline findings allowed, 2 resolved), adapter-coverage
floor met with the java25 lane's 14 cells green and both class-id
digest guards passing.

## Review verdict (independent adversarial reviewer, GLM 5.3 high, 2026-12-18)

**PASS — confidence 92%** that the implementation matches the spec and
introduces no false-DEFINITE. All 6 spec points verified; probes run
under BOTH pinned JDKs (17.0.21.1, 25.0.5.1) with identical behavior;
every adversarial shape (S9/S10/S16/S17/S20) lands decline/abstention —
never a false DEFINITE. Findings, all MINOR, dispositions:

1. **Falsified prose** (ConstructorAstGate residuals list: "illegal
   record-body instance field … parse tolerated") — the review probe
   showed javac reports it at PARSE under both pinned JDKs → whole-file
   fail-closed. FIXED in the post-review fold: the bullet is replaced by
   the corrected fact with the probe receipt (S9).
2. **Doc hygiene**: PLAN-345.md / RESOLUTION-345.md missing — FIXED
   (this pair, committed with the fold).
3. **Observation — per-file blast radius**: the gate is parse-sensitive
   at the lane JDK's language level; one unparseable file silently
   declines EVERY owner in it (the old regex gate worked on masked text
   regardless). Direction is fail-closed (spec item 5) and matches the
   `ownerTypeInfo` rule, but the AGENTS incomplete-scan-visibility rule
   argues for a diagnostic. **DECIDED by the owner (2026-12-18,
   successor session)**: the failure IS raised — Channel A, the
   `declinedDeclarations` visibility channel (the #246 §CR1 P10
   "incomplete scans must be visible" channel), NOT the certifying
   `diagnostics()` channel: the certifying channel only gates
   ServiceLoader edges (isUnique), so entering it would downgrade
   unrelated SL edges while leaving the producer facts — the subject
   of the concern — identical in both channels; and per the
   parse-vs-compile distinction the parse failure is per-file isolated
   (no group poisoning that justified FLPATH-5142's certifying choice).
   Implemented as one `constructor_gate_parse_error` record per broken
   file (path = displayPath) plus a global
   `constructor_gate_unavailable` record (the `selected-sources`
   token) when the compiler is missing; both visible on the facts
   output, never certification inputs. k365/k365b pin the behavior;
   probes receipt the warning-kind gate (attempted, only ERROR kinds
   at parse-with-no-options), the facts-level collapse of identical
   records, and the valid-parse/memo-hit no-record arms. Companion
   receipt: the same broken file mints compile-lane
   `javac_source_error` scan-global diagnostics which DO downgrade
   ServiceLoader-edge certainty scan-wide — that Channel-B blast
   radius is exactly what Channel A avoids for the gate's records.
4. **Observation — java25 lane coverage**: the java25-e2e fixtures
   contain no producer/ArC/record shapes, so the pinned JDK-25
   execution of the compact witness is scratch-probe-only (reviewer's +
   builder's probes, both confirming 17/25 identity). Revisit if a
   java25 fixture ever grows a record producer.
5. **Cosmetic — zero-parameter annotation block**: the slice extends to
   the body opener (`()`/`throws` trivia) where the old block ended at
   the name; immaterial (the binding chain masks first; a zero-param
   ctor arms `noArg` regardless). The javadoc claims are corrected in
   the fold.

## Post-review fold

The two prose corrections (findings 1 and 5) + PLAN-345.md +
RESOLUTION-345.md + the AGENTS.md "Parser selection" section (the owner
ruling this build codifies) land as one documentation commit — no
production code change, no cell change.

## Notes

- `git status` on the branch is clean post-fold except what the fold
  commits; scratch probes live outside git
  (`/var/folders/.../T/opencode/ctor-gate-probe/` and the reviewer's
  equivalents).
- The JDK-27 position-copy exposure is CLOSED by the start-position
  witness (never fires on pinned lanes; probed under 27.0.1 by the
  builder); JDK 27 itself remains a receipted non-lane.
- Issue #344 (nested-constructor mint) can consume
  `ConstructorAstUnits` as its parse foundation.
