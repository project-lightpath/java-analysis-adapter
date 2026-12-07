# PLAN-177-thread-2 — Disposition the round-5 thread's live documentation finding

Issue: PR #177 (#165), the single unresolved thread (the round-5
weakness-disposition audit thread). Predecessor plan:
`PLAN-177-thread-disposition.md` (3 rounds, CLEAN). This plan was
rewritten after its round-1 adversarial review falsified the original
triage.

## 0. Triage (corrected per plan-review round 1)

- **The original triage was WRONG**: CodeRabbit's 02:37 chain DID post
  a conclusion (comment `4820306473`, in-reply-to `4819538427`) — an
  explicit refusal ("The limitation remains unchanged, so I am not
  marking the original finding as addressed") **plus a live,
  un-dispositioned finding**: a documentation contradiction.
- **The finding (independently verified by the plan reviewer on
  `fef5c28`)**:
  - `docs/resolutions/RESOLUTION-165.md` line ~102 (round-1 bullet 2):
    "same-arity overload false decline: FIXED by position-based member
    correlation" — no same-line qualifier, contradicted by j17's
    pinned wholesale same-line decline.
  - `JavacLaunchProtocol.java` class javadoc (~lines 26-30): "a class
    with same-arity different-shape overloads (`void main(String[])`
    alongside `void main(int[])`) resolves each declaration to its own
    member instead of declining as ambiguous" — its own example is
    exactly the j17 shape, which DECLINES. Overstating resolution in
    javadoc is the AGENTS "false certainty in documentation" bug
    class.
- Everything else verified clean by the reviewer: j17 exists with the
  claimed shape (`j17SameAritySameLineOverloadsDeclineBoth`, fixture
  `void main(String[] a) { } void main(int[] b) { }` on one line,
  asserts empty); the five-manifestation enumeration is complete for
  the correlation stage (with a scoping note: j16's error-type
  rejection sits outside the "zero or multiple members" framing and
  could be named in the header); the single-consumer audit holds
  (exactly one `launchableMain` caller, `FrameworkMainMethodScanning:
  97`); the receipt and commit record match.

## 1. Plan

1. **Fix the two documentation statements** on the #177 branch (via
   its session, which owns the branch and the PR's receipt voice):
   - RESOLUTION-165: limit the FIXED claim to SEPARATE-LINE
     declarations; point the same-line case at the j17 accepted
     over-approximation.
   - JavacLaunchProtocol javadoc: correct the example claim —
     same-arity overloads resolve per-declaration ON SEPARATE LINES
     (j13); on ONE line they decline wholesale (j17, accepted because
     index positions are line-only).
   - Optional (plan-review round 1, finding 6): name the correlation-
     stage scoping in the enumeration header so j16's shape is
     explicitly outside it.
2. **Gates** after the doc fix (main-source javadoc is edited):
   `make adapter-test` (count per the then-current head: **1324 at
   `fef5c28`** — round 5's j17 raised it over `fdeafdc`'s 1323; an
   executor at `fdeafdc` itself would see 1323), `make java-lint`.
3. **Post one disposition reply** on thread `4819538427` citing the
   corrected lines with the commit anchor.
4. **Independent verification** (this session, after the session
   pushes): re-read both corrected statements at the new head, confirm
   they match j13/j17 behavior, confirm gates.

## 2. Risks

- An unresolved thread with a live CodeRabbit finding is NOT
  merge-neutral until dispositioned (round-1 finding 3) — this must
  land before the owner merges.
- The wording fix must not introduce a new overstatement in the other
  direction (separate-line resolution is real and pinned by j13 —
  keep that claim, scoped).

Confidence: 0.9 — a two-file wording correction with the true
behavior pinned on both sides (j13 emits, j17 declines); the risk is
wording precision, not mechanism.

## 4. Closeout (added at PR #178 review)

- **Executed and CLOSED**: the session landed the same-arity
  qualifications as `e51d827` (receipt 4820559320), and the two
  hazards this plan's round-2 review exposed (RESOLUTION-165 item 3's
  unqualified "subsumed"; the javadoc "cannot miscount" clause) were
  closed in the same follow-up change **`cc77b6c`** (receipt
  4820590654), per AGENTS one-change closure. The independent
  verification (this session, step 4) confirmed both corrected
  statements at `cc77b6c`. The final `@coderabbitai` full review on
  `cc77b6c` returned ZERO findings. PR #177 was left merge-ready;
  the thread flag's eventual resolution is the bot's own bookkeeping.

## 3. Review record

- Round 2 (fresh subagent): verdict fix-first, 2 MINOR + 1 NIT + 1
  closeout gap — (1) the fix spec missed a THIRD unqualified claim in
  the same RESOLUTION-165 bullet (item 3, "comment-corrupted parameter
  text: subsumed" — not subsumed same-line, declines per j14b);
  (2) the javadoc sentence carries a second literal falsehood
  ("cannot miscount" — the text does miscount; the true claim is
  mis-attribution prevention on separate lines); (3) optional
  cross-reference to the Residuals section instead of restating;
  (4) the final push should carry the @coderabbitai full review
  request before merge (AGENTS). Both MINORs verified LIVE at
  `e51d827` (the session's fix had landed in parallel and covered
  only the same-arity claims) and forwarded to the session with the
  precise corrections.
- Round 1 (adversarial subagent): verdict fix-first, 2 MAJOR + 1 NIT —
  (1) the triage's "no conclusion posted" claim was FALSE (comment
  4820306473 contains the explicit refusal); (2) the live finding it
  exposed (the RESOLUTION-165/javadoc contradiction) is real and
  independently verified — the "post nothing new" branch was deleted
  and this plan rewritten around the fix; (3) the enumeration's
  correlation-stage scoping noted. The reviewer also verified clean:
  j17, the five manifestations, the single-consumer audit, the
  receipt, and the commit record.
