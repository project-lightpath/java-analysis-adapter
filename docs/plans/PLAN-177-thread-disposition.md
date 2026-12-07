# PLAN-177-thread — Close out the same-line-overload thread (4819538427) on PR #177

Issue: PR #177 (#165). Scope: the single unresolved review thread. The
change under review is COMMUNICATION + VERIFICATION, not production
code — unless the probe falsifies a claim.

## 0. Triage (Engram-grounded)

- **Thread 4819538427** (round-2 MAJOR, "resolve the declaration
  before applying the ambiguity check"): fixed by `8860a2c` — position
  correlation (line-span) plus textual-arity disambiguation for
  same-line resolvable overloads; `j14SameLineOverloadsResolveByArity`
  pins `void main() { } void main(String[] args) { }` on one line
  (0 facts pre-fix, 2 after).
- **The remaining same-line shape FROM THE THREAD** (a
  comment-corrupted parameter list makes the textual arity
  uncountable): deliberately declined — pinned as contract by `j14b`
  in `c52ed57`, with the #62 `comment_corrupted_parameters`
  abstention rationale (the established per-member javac
  abstention-evidence pattern, PR #72). (A second conservative
  decline not raised in the thread — the equal-countable-arity
  same-line pair — is covered in §1 step 2.)
- **The adjacent error-type edge** (round-4 Minor, a NEW thread): an
  unresolved parameter type (`Missing`) made the pre-correlation
  filter drop the member so the textual declaration borrowed the
  no-arg sibling's shape — fixed in `fdeafdc` (error members stay
  available through correlation, rejected after selection; `j16`).
- **The gap**: this thread's last substantive reply is the 01:20 j14
  receipt. The j14b and j16 dispositions were posted on other threads
  or queued behind the GitHub rate-limit window and never landed here.
  CodeRabbit's analysis chains (00:21, 01:21) verified against the
  incomplete trail and posted no conclusion — consistent with #161's
  lesson (the bot keeps a thread open when its verification cannot
  confirm, and its persistence was RIGHT there). [Closeout correction,
  PR #178 review: a LATER chain on this same thread, at 02:37, DID
  post a conclusion — comment 4820306473, an explicit refusal plus a
  live documentation-contradiction finding. This plan's "no
  conclusion" reading was true only as of 01:21; the thread's final
  disposition is recorded in the successor plan
  `PLAN-177-thread-2-verification.md`, which SUPERSEDES this
  triage.]

## 1. Plan

1. **Probe** (empirical, at head `fdeafdc`): run the three pinning
   cells — j14 (resolvable same-line overloads ⇒ 2 facts), j14b
   (comment-corrupted same-line ⇒ decline, contract), j16 (error-type
   member ⇒ only the valid no-arg fact emits) — and record the
   outcomes as the receipt's evidence.
2. **Post the consolidated receipt** on thread 4819538427: the full
   disposition chain with commit anchors (`0b53b96` position
   correlation → `8860a2c`/j14 arity disambiguation → `c52ed57`/j14b
   contract pin with the #62 rationale → `fdeafdc`/j16 error-type
   rejection after selection), the probe results, the gates at head
   (per `fdeafdc`'s commit record: adapter-test 1323, java-lint PASS,
   java25-e2e 6/6, validator-test green — labeled as such), and the
   explicit statement of what remains a DELIBERATE decline: BOTH
   conservative-decline shapes — the uncountable-arity same-line
   shape (j14b contract, #62 rationale) AND the
   equal-countable-arity same-line pair (e.g.
   `void main(String a) { } void main(Integer b) { }` on one line),
   which passes position and arity correlation with two candidates
   and declines at the `size() != 1` fail-close. For the second
   shape, rest the justification on the ABSTENTION DOCTRINE, not on
   erasure-uniqueness: the decline is an accepted over-approximation
   (safe direction, no fabricated root), and its known manifestation
   is that a genuinely launchable `main(String[])` sharing a line
   with an equal-arity non-launchable overload (e.g.
   `void main(String[] a) { } void main(Integer b) { }` — compilable)
   also declines, though it would emit on its own line (plan-review
   round 2, finding 1: the erasure argument covers only the
   both-launchable sub-case).
3. **No production change** is in scope. If — and only if — the probe
   falsifies any pinned claim (a cell does not behave as documented),
   stop, report to the owner, and fix red-first before any receipt.

## 2. Gates

Not applicable (no code change). If the probe forces a fix, the full
gate battery applies per AGENTS.

## 3. Risks

- The probe could falsify j14b's contract claim (the decline could be
  an accident of implementation rather than the documented deliberate
  choice) — the receipt must not overstate; verify the j14b cell's
  assertion comments match the #62 rationale before citing it.
- CodeRabbit may still not resolve the thread (its cadence); the
  receipt makes the disposition complete and self-contained either
  way, and the merge decision is unaffected.

Confidence: 0.92 — every claim in the receipt is already pinned by a
committed, gate-green cell; the only new work is verification and
communication.

## 7. Closeout (added at PR #178 review)

- **Executed**: the probe ran 3/3 green at `fdeafdc` (j14, j14b, j16,
  throwaway worktree); the consolidated receipt was posted on thread
  4819538427 as comment **4820227487**; the implementation review
  (independent subagent) returned CLEAN on every checkable fact. No
  production change — the probe falsified nothing.
- **Superseded**: the thread's FINAL disposition (the 02:37 refusal +
  documentation finding and its closure) is recorded in
  `PLAN-177-thread-2-verification.md`.

## 6. Review record

- Round 3 (fresh subagent): verdict **CLEAN** — one NIT (§0's
  "fixed by 8860a2c" compresses the two-commit history; §1's receipt
  chain attributes both commits correctly, so the posted text was
  accurate), everything else verified: the cells, the commits, the
  mechanism trace (position filter → arity fallback skipped for
  arity -1 → size()!=1 fail-close → error-type rejection after
  selection), the #62 rationale, and the AGENTS hygiene.
- Round 2 (fresh subagent): 1 MINOR + 1 NIT, both addressed — (1) the
  equal-countable-arity decline's "provably safe" justification
  overreached (erasure-uniqueness covers only the both-launchable
  sub-case, not the compilable `main(String[]) + main(Integer)`
  same-line pair where a genuinely launchable main declines); the
  receipt now rests that shape on the abstention doctrine and names
  the manifestation as an accepted over-approximation; (2) §0's
  singular "remaining same-line shape" scoped to the thread. The
  reviewer verified the decline mechanism itself in code (position
  filter → arity filter → `size() != 1` return), the round-1
  amendment, the three cells, the four commits, and the #62 rationale.
- Round 1 (adversarial subagent): 1 MINOR + 1 NIT, both addressed —
  (1) the receipt's singular "what remains a DELIBERATE decline"
  erased the FOURTH same-line shape (equal-countable-arity pairs,
  declining at the `size() != 1` fail-close in JavacLaunchProtocol);
  the receipt now names both conservative-decline shapes explicitly;
  (2) the gate numbers are labeled as per-`fdeafdc`'s commit record
  rather than fresh. The reviewer verified clean: all three cells
  exist with the claimed fixtures and assertions (j14 line 1738,
  j14b line 1817, j16 line 1844), all four commits exist with the
  claimed content, the #62 `comment_corrupted_parameters` rationale
  is real and load-bearing (JavacMemberCorrelation.java:199,
  RESOLUTION-62.md), and no production change is warranted.
