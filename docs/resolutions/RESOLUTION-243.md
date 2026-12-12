# RESOLUTION-243 — The four heavy lifts (C7vu-, C7vvC, C7vvL, C7vvU)

Issue: project-lightpath/java-analysis-adapter#243. Branch
`issue-243-heavy-lifts` (rebased on the #238 seed graft, PR #248,
e0f48d51). Plan: `docs/plans/PLAN-243.md` (8 revisions, adversarial
plan-review loop closed at ROUND-3-CLEAN). All ArC receipts cited
here are first-hand (arc-processor 3.40.1 source + local jar
bytecode cross-check; fetch receipts in PLAN-243 §1).

Boundary reminder (the PR-body declaration): "Findings on
pre-existing seams or on review-loop-added code outside THIS
issue's four items are #246 scope — reply with the issue link,
never fix in-PR." Known #246-scope items adjacent to this work:
the k146 static/final FIELD-half defect (certified pre-existing on
untouched c0ad0dc0-era trees by pristine baseline; NOT in the
grafted cell set), the DAgU0 mint-side `unknown`-sentinel siblings,
the seam-wide mask residue, the sentinel design, the
member-shadows-import family.

## Item 4 — C7vvU: whitespace-aware qualified annotation names

- RED_243_4 (`938d279d`): K147 — the K129 anonymous-gate shape with
  the JLS 3.5 whitespace-qualified name `@ demo . Mk147`; verified
  red by run (Tests run 1, Failures 1, exactly this cell — the
  anonymous producer fabricates `demo.AnonProd147#produce` as a
  top-level owner; K129 control green).
- GREEN_243_4: the inline type-use skipper's name scan becomes
  whitespace-aware in the segment-parser style (whitespace around
  the dot = segment separator; first and every post-dot segment
  gated on identifier start). `segmentAfterDot` untouched.
  Verified green by run: K147 (1/0), K129 (1/0), K126 (1/0).
- REFACTOR_243_4: PMD-forced helper placement — the name scan
  extracted to `qualifiedAnnotationNameEnd` (CyclomaticComplexity +
  CognitiveComplexity on the inlined form were the java-lint gate's
  only 2 new findings); behavior-identical, placement documented
  per AGENTS.
- Mutation receipt mv243_4: the fix reverted to the pre-fix body ⇒
  K147 red again (Tests run 1, Failures 1), K129 stays green — the
  cell pins its own defense.
- Boundary probes (scratch, PLAN-243 §0.3): 8/9 RED on the pre-fix
  scan → 9/9 GREEN after (bare-dot `@ . M` declines pinned as the
  verdict change; `@A.B` ≡ `@ A . B`; empty segment, single-char,
  tabs/newlines, trailing dot = -1, arguments arm unchanged);
  sames re-verified by the K147/K129 runs on the grafted tree.
- Full gates (this item, after REFACTOR_243_4): adapter-test zero
  failures across all executions (320 default-lane tests);
  java-lint zero new findings (the inlined form's 2 complexity
  findings were the refactor's cause, receipts above).

## Item 2 — C7vvC: producer-declaring nested beans

(in progress — RED next)

## Item 1 — C7vu-: inherited injection sites

(pending)

## Item 3 — C7vvL: one-side-correlated override suppression

(pending)

## Coverage lane note

`make adapter-coverage` runs once after all four items close (the
floor is a merge-blocking CI regression gate; each item's mandatory
per-item gates are adapter-test + java-lint, both run above).
