# PLAN-184R1 — PR #184 review round 1: counter-disposition documentation reconciliation

Source: CodeRabbit full review on PR #184 (run `42218148`, profile CHILL),
one actionable MINOR finding — "Record the counter disposition in the linked
plan" (anchor `docs/resolutions/RESOLUTION-166.md:62`): update
`docs/plans/PLAN-166.md` to record that revision 5 dropped the test-count
counter requirement, reconciling the requirements at lines 64–66 and 281
with RESOLUTION-166.md; do not restore the counter in the Makefile.

Revision 2 — adversarial plan-review round 1 dispositions (6 findings, all
accepted): F1/F5 the living plan file's last in-file revision is 4 —
"revision 5" exists only in the closed monolithic branch's EVIDENCE_166
commit message (e7962a26) and in RESOLUTION-166.md's citation, so the
change now ADDS Revision 5 retroactively (provenance-cited) and Revision 6
for the #179→#185 supersession, and §0 below is corrected accordingly;
F2 the supersede pointers now cover the §1 tail arithmetic (line 182), its
revision-3 corroborating clause (line 186), and the Commits paragraph's
"EVIDENCE_166 (counter raise + gate receipts)" (line 288); F3 change item 3
also rewords RESOLUTION-166.md's Gates line (SurefireTestCounter
total=1388); F4 item 1 states explicitly that the revision-3/4 paragraphs
stay as history, superseded by Revision 6; F6 no change (acceptance
criterion stands once F2/F3 are adopted).

Revision 3 — adversarial plan-review round 2 dispositions (1 MINOR + 2
NIT, all accepted): R2-F1 item 3 said "the quoted totals (1375/1381/1388)"
but RESOLUTION-166.md quotes only the single total 1388 — corrected to
"the quoted total (1388)"; R2-F2 Revision 6's supersession enumeration now
names the Commits-paragraph EVIDENCE_166 parenthetical (line 288) so it
matches item 2's pointer set; R2-F3 acceptance criterion 1 now scopes its
"any line" claim — the four inline pointers cover the operative statements
and the header revision-history paragraphs are superseded by the Revision 6
note itself.

## 0. Triage (Engram-grounded facts, all verified on this branch)

- The finding is VALID. `docs/plans/PLAN-166.md`'s last in-file revision
  is 4; the revision-5 floor-drop disposition exists only on the closed
  pre-split branch — in its EVIDENCE_166 commit message (e7962a26) and a
  plan-file edit that died with that branch — and in
  RESOLUTION-166.md's citation "(plan revision 5)" — it never landed in
  the living plan file. Stale statements in the file:
  - §0 preflight fact (lines 64–66): "The adapter-test pin is
    `Makefile:28` (`SurefireTestCounter 1361` …) and must be raised by
    exactly the number of added scenarios."
  - §1 tail arithmetic (line 182): "27 scenarios → +27 dynamic tests →
    adapter-test pin 1361 → 1388" and its corroborating clause (line 186)
    "revision 3 re-bases the pin on main @ 8b9d783's counter 1361)".
  - §3 step 3 (line 281): "EVIDENCE: raise the Makefile counter
    1361 → 1388, run the gates …".
  - §3 Commits paragraph (line 288): "EVIDENCE_166 (counter raise + gate
    receipts)".
  All predate the sequence that made them obsolete: PR #179 (merged as
  `2d9ddc6`) removed the exact-count floor, keeping the counter
  report-only; PR #185 (merged as `35c88f3`, owner direction: minimum
  code coverage is the gate, not test count) then removed
  `SurefireTestCounter` entirely — class, test, Makefile invocation, and
  coverage-floor exclusion. `make adapter-test` on main is now just the
  surefire run; the per-lane "Tests run" lines are the count evidence.
- `docs/resolutions/RESOLUTION-166.md` (in this PR) is stale in two
  respects: its "Test-count floor" bullet says "Open PR #179 makes
  `SurefireTestCounter` report-only" (#179 has since merged and been
  superseded by #185's full removal), and its Gates section quotes
  "SurefireTestCounter total=1388 (default 1184 + large 1 + sootup 203)"
  as if the counter still prints.
- Repo convention: the living plan is amended by dated revision notes;
  original statements are superseded, not falsified. Frozen history in
  other plans/resolutions is untouched.

## 1. Change set (docs only, two files)

1. `docs/plans/PLAN-166.md` — append TWO revision notes to the header:
   - **Revision 5 (retroactive, provenance-cited)**: records the
     floor-raise drop dispositioned on the closed pre-split branch
     (EVIDENCE_166, commit e7962a26): the planned Makefile counter raise
     was dropped because open PR #179 made the counter report-only and
     the counter is a floor, so main's untouched 1361 baseline passed
     with the 27 new scenarios; no Makefile change landed. This note is
     added retroactively because the disposition was recorded only in
     the commit message, never in the plan file, while
     RESOLUTION-166.md already cites "(plan revision 5)".
   - **Revision 6**: after revision 5, #179 merged (counter report-only)
     and #185 (owner direction) removed `SurefireTestCounter` entirely;
     the §0 Makefile-pin statement, the §1 pin arithmetic, §3 step 3's
     counter raise, and the Commits paragraph's EVIDENCE_166 parenthetical
     are SUPERSEDED — the `adapter-coverage` lane is
     the sole test-adequacy regression gate, and the EVIDENCE receipts
     quote the per-lane "Tests run" lines (e2e 85/85, sootup lane 203).
     The revision-3 and revision-4 paragraphs stay as history,
     superseded by this note.
2. `docs/plans/PLAN-166.md` — append a one-line "(superseded by
   revision 6 — SurefireTestCounter no longer exists; see the revision
   header)" pointer to each stale statement: the §0 pin bullet
   (lines 64–66), the §1 tail arithmetic (line 182, covering the
   revision-3 clause at line 186), §3 step 3 (line 281), and the Commits
   paragraph's EVIDENCE_166 parenthetical (line 288).
3. `docs/resolutions/RESOLUTION-166.md` — update the "Test-count floor"
   bullet to the final state (revision 5 dropped the raise on the closed
   branch; #179 then merged report-only; #185 removed the counter
   entirely at the owner's direction), and reword the Gates line so the
   quoted total (1388) is marked as captured while the counter still
   printed, with the final branch's receipts quoting the per-lane
   "Tests run" lines.

## 2. Explicitly out of scope

- No Makefile change (the finding itself says: do not restore the
  counter).
- No edits to frozen plans/resolutions other than the two living
  documents above; the revision-3/4 paragraphs in PLAN-166.md stay as
  history.
- No test changes; this is a documentation-reconciliation change only.

## 3. TDD shape and gates

Docs-only: no red/green applies. Gates after the change (target cleaned
first): `make e2e-test` 85/85, `make adapter-test` BUILD SUCCESS zero
failures, `make java-lint` PASS. Commit: `REVIEW_184R1` (finding quote,
disposition, review-loop record, gates). Then reply inline to the
CodeRabbit comment with the action taken.

## 4. Acceptance

- A reader of PLAN-166.md cannot derive an instruction to raise a
  Makefile counter from any operative line (§0 pin, §1 arithmetic, §3
  step 3, Commits paragraph) without immediately seeing its
  supersession; the header revision-history paragraphs (revisions 2-4)
  are superseded by the Revision 6 note itself.
- RESOLUTION-166.md's counter bullet and Gates line match main's actual
  state (post-#185).
- Gates green; diff touches exactly the two documents.
