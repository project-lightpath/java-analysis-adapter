# PLAN-243-CR — The CodeRabbit-round disposition plan (PR #253's unresolved threads)

Branch `issue-243-heavy-lifts` at `bef095e0`. This plan consolidates
the triage of PR #253's review threads, records what is ALREADY
implemented (the CR fixes were CodeRabbit-driven TDD, landing AFTER
the internal five-round loop closed), and scopes the one process
debt that remains: an independent adversarial review of the
CR-delta — the code the internal loop never swept.

## 1. Thread triage (facts, from Engram + the live thread state)

| Thread | Finding | Bot's last substantive word | Tree state at bef095e0 | Verdict |
|---|---|---|---|---|
| 4902208212 (CR-1) | Generic-qualified anonymous producer | CONCEDED: "You're right: my review used an invalid Java example... The new type-member gate addresses the malformed-input case. I did not rerun the tests." | K156 landed (RED/mutation receipts; the javadoc carries both the malformed-input RED and the legal-form green probes) | ADDRESSED — thread unresolved only in GitHub bookkeeping |
| 4902208219 (CR-2) | `@Wrap(@Produces.class)` nested value | (no bot reply to the disposition) | K157 landed (RED/mutation; the candidate-walk half routed #246 with the issue link) | ADDRESSED — awaits the bot's next pass |
| 4902208228 (CR-3) | Static member through the producer branch | (no bot reply to the disposition) | K158 landed (RED/mutation; the branch-defense gating + gates; bean-owner statics stay #246) | ADDRESSED — awaits the bot's next pass |
| 4902208240 (CR-4/5, Major) | The identity domain — the bot re-opened twice | Two remaining cases: the shared-owner-package allowance (L461/465) + the same-package different-import coverage | BOTH honored: canonical-only claim rules (both branches, `samePackagePrefix` deleted), K163 redesigned to the same-package different-import shape, both-proofs mutation exact-red. The closing inline REPLY was blocked by the gh keyring token failure | IMPLEMENTED; the inline reply is the unfinished action |

## 2. The implementation state (receipts, `509510aa`..`bef095e0`)

- **TEXT NEVER PROVES IDENTITY** — `claimedByChild` requires the
  canonical `\u0001` domain tag on BOTH keys, in BOTH token branches
  (empty and package-private); the private token matches no rule;
  the same-owner-package allowance removed (the JLS 6.4.1 obscuring
  point) and `samePackagePrefix`/`packagePrefixOf` deleted.
- **K163** — same-package different-import shape: base bare
  `Helper163` binds `demo.Helper163`; the child's single-type import
  `other2.Helper163` obscures; both files multi_type_file force the
  text fallback; the un-proved claim declines — base witnessed at
  POSSIBLE (decline-safe).
- **K162** — the offset-located identity builder
  (`initializerMemberKey`/`ownerMethodOrNull` carrying
  `sourceOffset`); per-point identities.
- Mutations: K162-containment-off and K163-both-proofs-off each
  redden exactly their cell. Gates green at bef095e0: java-lint 0
  new findings, adapter-test zero failures across all executions (default-lane FactsTest 384; @Test inventory 1784), 11 identity-domain cells green.
- PROCESS RECEIPT (the checkout-wipe): the mutation scripts' `git
  checkout --` wiped an uncommitted fix and manufactured a false
  "flaky CI" detour (diagnosed via a 20/20 single-JVM debug
  harness; the stale OLD rule deterministically suppressed the
  same-package fixture). Rule adopted: every GREEN is committed
  BEFORE any mutation dance.

## 3. Remaining actions (this plan's execute list)

1. **The independent adversarial review of the CR-delta** (the
   process debt): a subagent full review of the diff
   `c1a92ace..bef095e0` (the two follow-up rounds: K162/K163 and
   the canonical-only rework) — the internal R1-R5 loop never saw
   this code; CodeRabbit drove it. Loop with fresh reviewers until
   no actionable findings and confidence >90%.
2. **The inline replies** to all four threads (4902208240 first —
   the live one; the substance-reply for the latest follow-up is
   prepared; blocked on `gh auth refresh` — retry).
3. CI on the final head (six lanes). [CORRECTED per the CR-delta
   review's F1: the `509510aa` CI red was DETERMINISTIC — that
   head carried the canonical-only code with the OLD fixture (the
   fixture landed one push later, e9995900), whose child never
   resolved through the extends machinery; the "checkout-wipe
   artifact" story described only the LOCAL detour — CI checks
   out clean trees. The receipts of 4113108f/652fb89c measured the
   working tree, not the committed tree — annotated in
   RESOLUTION-243. The cross-package extends gap: #246, issue
   link. Process rules adopted: commit-all-pieces before
   verification claims; receipts describe the committed tree.]4. Re-request `@coderabbitai full review` on the final head (the
   bot's re-review is the only resolution mechanism for the two
   silent threads).

## 4. Scope guard (verbatim)

"Findings on pre-existing seams or on review-loop-added code
outside THIS issue's four items are #246 scope — reply with the
issue link, never fix in-PR." The observed #246-adjacent items from
this arc: the cross-package single-type-import extends DETERMINISTIC
non-resolution (F1's forensics; not "lability" — F6); the candidate-walk `@Produces`-value overmatch; the
bean-owner `@Inject static` fabrication.
