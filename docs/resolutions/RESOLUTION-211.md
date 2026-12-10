# RESOLUTION-211 — TextLayer core endgame (slice 5) review dispositions

Issue: project-lightpath/java-analysis-adapter#211 (slice 5 of the
#197 umbrella, the endgame). Branch
`openchamber/textlayer-endgame-211`, cut fresh from origin/main
aa0210b3 (the slice-4 merge) per the owner's stale-main correction.
Commits: PLAN_211_01 (recovered from the prior session's converged
branch) + REVIEW_211_plan_01..04 (recovered rounds),
REVIEW_211_plan_05 (§11 integration round, executed at aa0210b3),
REVIEW_211_plan_06..09, PLAN_211_02, RED_211_01, GREEN_211_01,
REFACTOR_211_01, RED_211_02, GREEN_211_02, REFACTOR_211_02,
EVIDENCE_211_01.

## What landed

1. **Classic-main javac-first shape authority** (PLAN-211 §3.1): a
   positively correlated member's canonical shape decides classic
   eligibility; the emitted `classicMain` record is UNCHANGED
   (evidence, mechanism, fact ID byte-identical — javac decides the
   GATE only). The #186 String-shadow ladder remains the authority
   for every decline/flag-off path. The flip retires the ladder's one
   surviving wrong-emission escape: a superclass OUTSIDE the selected
   file set declaring a member `String` (cell 2; flag-off keeps the
   textual emission as the documented opt-out golden).
2. **Owner-conditioned, name-level-conditioned `member_absent`
   decline** (§3.2): silent (no fact, no diagnostic — R4), protective,
   measured VACUOUS on constructible business input (§9-S5) — the
   slice-1 vacuous-decline precedent. The round-6 F1 name-level
   condition keeps the ladder when a same-named member exists outside
   the correlation group.
3. **Release-faithfulness precondition** (GREEN_211_02, the
   coverage-lane lesson): a `release_clamped` index degrades to the
   ladder, never to fact loss. Found by `make adapter-coverage` (pinned
   Temurin 17, release-25 estate, j28g); the §11.1 S2 re-run had
   covered `adapter-test` (ambient JDK 25) only — the lane-JDK
   difference was the missed variable. The advisory javac-first lookup
   filters clamped indexes on the same principle.
4. **Advisory lane javac-first NAME answers** (§3.3): the walk stays
   the sole source of site truth; a healthy advisory index answers
   the name questions (whole-spelling hit confirms a nested chain,
   top-level hit with whole-spelling miss refutes it — both directions
   on `nestedTypeUnverified`), a top-level miss keeps the textual
   verdict (per-answer fallback), and a textual-key miss with an index
   hit becomes a resolved answer (the recovery) with sites joined
   through the index's real-path walked-file identity (a join miss
   contributes no site). Flag-off byte-identical.
5. **Deletion audit** (§3.5, REFACTOR_211_01): the measured dead set
   only — `SourceMetadataScannerState.ConstructorInfo` (orphaned),
   the three `JavacFrameworkAnnotationValues` outcome-seam-stranded
   wrappers (`values`/`mediaValues`/`pathValues`), and 37 unused
   imports across three files (provenance stated per file). The
   "mostly deletion" expectation was bounded by what slices 3-4
   actually stranded; every route/bean textual re-guess fallback, the
   pre-#210 textual replicas, and the `JavacAnnotationAccess`
   fallback arms are verified LIVE residuals (§5) and stay.
6. **PMD-forced extraction** (REFACTOR_211_02, the #94 precedent):
   `JavacMainMethodAuthority` (Decision enum) — resolves the
   `FrameworkMainMethodScanning` GodClass (baseline finding resolved)
   and `mainMethods` CognitiveComplexity.

## Plan review rounds (recovered 1-4 + executed 5-9, converged)

- **Rounds 1-4** (recovered from the prior session, verbatim):
  member_absent local-class premise falsified → owner-conditioned
  protective redesign + R3a; in-file-set multi-level-shadow retire
  premise FALSIFIED (transitive BFS) → §1 re-scoped, cell 2 re-targeted
  at the out-of-file-set classpath escape; ID-stability reworded to
  surviving-facts semantics; RESOLUTION_211_01 added to §10.
- **Round 5 (§11 integration, executed):** S2 crude flip re-run on
  post-slice-3/4 main — full suite zero failures; audit rows A4-A6/R1
  verified unchanged via the real diff; A7 amended to slice-4
  shape-primary; §11.4 boundary PASS; §11.5 route channel
  visibility-only; deletion set measured.
- **Round 6:** F1 name-level absence condition; F2 varargs policy
  (probe-verified: both arms fold varargs to `java.lang.String[]`).
- **Round 7:** F1 (MAJOR) cell 4 stale vs the F1 fold + companion
  cell 4b; F2 join-miss constructibility note; RED-time probe
  receipts folded (§9-S5: no business member_absent shape — stray
  mains abstain multi_type_file, unclosed-brace mains correlate,
  generic-comma overloads correlate through the bijection).
- **Round 8:** RED-commit sequencing (the seam ships as an unwired
  never-decline stub per the AGENTS compile-stub sanction); §9-S5.
- **Round 9:** convergence (phrasing harmonizations; §3.4 ID
  stability independently verified against the code:
  `entrypointFactId` derives entirely from textual-dialect spellings
  fed by the unchanged `classicMain` builder).

## Implementation review rounds (1 + the CodeRabbit round, converged)

**Round 1: "no new addressable findings"** — both wrong-DEFINITE
directions verified clean (removed matches: every degradation path
returns LADDER, flag-off/empty-index/clamped/build-failed inert by
construction; fabricated emission: `isClassicShape` requires the exact
canonical vector, the launch arm's own guards unchanged), the
release-clamp signal verified complete (`clampedRelease` is the only
release-divergence path; `missing_classpath` is an integrity code),
advisory byte-identity on agreement fixtures verified by walkthrough,
deletions verified zero-reference, all 10 cells verified non-vacuous,
methodology verified. Four INFO observations (non-addressable,
recorded here):

1. The §3.3 "degraded index never adds abstention" property is
   enforced with explicit boundaries (CodeRabbit B-68v, restated for
   the §16 T5 tree): (i) a NON-degraded nested miss with at least one
   joined site answers with `nestedTypeUnverified=true`; (ii) a javac
   arm with no current-walk site falls back to the textual verdict;
   (iii) the degraded arm (§16 T5) retains the enclosing sites with
   the chain flag computed from the merged walked sites through
   `resolve`'s own chain check. No violating state is constructible
   (every advisory degradation code removes whole units, and the
   nested member lives in the same unit as its top-level type) — a
   documentation-level residual of the fallback property.
2. Cell 10's clamp shape executes only on the pinned-JDK-17 coverage
   lane (runtime-conditional, the j19 precedent); the ambient-JDK-25
   adapter-test lane skips it (1 skip in the EVIDENCE receipt).
3. `wholeSpellingHit` is computed even when `shape.nested() == null`
   (one redundant index lookup, harmless).
4. `declinesOnMemberAbsence` re-checks `indexCompilesAtEstateRelease`
   though `decide` already gated on it (defensive redundancy).

**CodeRabbit round (PR #220, 7 findings at 9df6b980 — consolidated in
PLAN-211 §13, all probe-verified, fixed red-first as RED_211_03 /
GREEN_211_03 with 5 new cells, all 7 threads replied inline):** the
§3.3 index branch now derives the answer from the INDEX HIT'S
STRUCTURE, never the query's spelling — MEMBER-kind binary-chain
ownership (`memberChainHits`), raw+normalized whole spellings,
enclosing-hit sites with duplicates retained, and binary-name
re-derivation for queries whose spelling-derived shape went nowhere
(CR-1 MAJOR + CR-M2/M3/M-ownership); the classic gate requires
DECLARATION IDENTITY — the launch-arm offset window on the correlated
member, so a unicode-escape comment cannot borrow a real main's shape
(CR-M6); two documentation corrections (CR-M4, CR-M5 — the A6 harm
direction and this record's umbrella-AC sentence, narrowed above).
A PMD-forced extraction followed (REFACTOR_211_03,
`javacFirstAnswer`/`reDerivedAnswer`, the #94 precedent).

## Documented deviations and dispositions

- **AdvisoryTypeLookupTest A10** (`secondaryTopLevelTypeIsInvisible`,
  the ONE existing-test edit, sanctioned in PLAN-211 §4): the walk's
  first-type-only envelope key hid a secondary top-level type; the
  §3.3 recovery resolves it (the javac-true answer — the umbrella-AC
  direction for the investigation-only advisory lane; the default
  fact set and `scan.diagnostics()` untouched). The round-7 fixture
  sweep missed this shape (escape-spelled directives checked, not
  secondary-type envelope keys). Only deviation in the 1246-test run.
- **Residuals R1-R5 + R3a** (PLAN-211 §5, amended by the owner round —
  see below): the descriptor/producer-type ladders keep textual
  on correlation declines (pinned correct behavior — the R1
  wrong-row-attribution defect class applies to the metadata-matching
  consumers); `JvmBinaryNames` rendering; the classic-arm ladder
  residuals on decline paths (the out-of-file-set superclass escape
  on correlation-decline paths — comment-corrupted, multi-type files —
  stays unprobed, the documented FLPATH-5124 policy work); local-class
  classic mains keep today's ordinal attribution (R3a, unproven
  wrongness, no flip without proof); silent declines (R4, pin not
  diagnostic — the scan-global blast-radius rule); the textual
  discovery pipeline stays (R5 — candidates, not answers; the terminal
  state recorded for the umbrella).
- **Owner round (D14-1/D14-2, landed red-first as RED_211_05 /
  GREEN_211_05):** (D14-1) the shared correlation seam now enforces
  declaration identity (the launch-arm offset window; a mismatch
  abstains `declaration_window_mismatch` — every consumer protected,
  the authority-local window removed); (D14-2) the R1 wrong-DEFINITE
  is now LANDED-CLOSED, not a follow-up: the target certainty cap
  (the #202 pattern) deflates an exact selection to UNRESOLVED when
  the producer-signature row match rested on a textual-on-decline
  descriptor (both exact arms gated; flag-off goldens unchanged) —
  the S1 empty-the-ladder remains the documented non-fix.
- **Boundary (stays, per #197 scope question 3):**
  `ServiceLoaderSourceMasker` / `ServiceLoaderCallSiteSource` are
  position correlation (FLPATH-5142), untouched.

## Gates (EVIDENCE_211_01, at HEAD 686019fa/ddff0fbd)

- `make adapter-test`: BUILD SUCCESS — 1247 default (1 skip = the
  JDK-conditional cell 10) + 1 large-archive + 213 sootup, e2e
  in-suite 86/86.
- `make java-lint`: PASS under pinned Temurin 17.0.21.1 — 0 new
  findings, 1 baseline finding RESOLVED (GodClass).
- `make adapter-coverage`: BUILD SUCCESS — 85.0 line floor met (403
  classes), zero failures under the pinned JDK 17 (cell 10 runs and
  passes there).
- `make e2e-test`: 86/86.
- No new `scan.diagnostics()` anywhere in the slice;
  `JavacResolverAccuracyTest` untouched and green; no fact ID changes
  (surviving-facts identity pinned cell 8).

## Umbrella AC re-measurement (issue #197)

- Every declaration/member/signature question in the §2 audit table
  now has javac as primary authority (A1/A2 classic gate +
  member_absent, A3 launch, A8 advisory names) or a documented
  residual with defect class and fail-closed alternative (A4-A6/A11
  → R1, A10 → R2, A12 → R5).
- The AN/AA/TU/TS cells: the classic-main wrong-emission class (cell
  2's retire) has no frozen-record cell — its business-level pin is
  the production-path re-measurement the AC asks for; TS6/TS7/TS9 map
  to R1's documented display-spelling class; TS7/TS8's lost-shape
  cells map to the bijection's fail-closed-to-textual (pinned); AN5
  was the values/matching side (slices 3-4). No wrong-canonical-value
  answers remain in production paths — with the ONE named exception
  (CodeRabbit B-69C): correlation-decline paths keep the R1
  DISPLAY-SPELLING class, where javac cannot disprove the remaining
  textual completions' VALUES (a shadowed producer parameter can
  still render non-canonically); the certainty cap changes only the
  selection certainty, never the rendered value. The R1
  wrong-DEFINITE class is CLOSED by the certainty cap as strengthened
  by §16 T6 (the construction-site signal; D14-2's original gate was
  bypassable through evidence silence — both exact arms gated,
  flag-off goldens unchanged); the display-spelling value class stays
  the documented residual.

## Owner round 2: the sixteen unresolved CodeRabbit threads (§15 + §16)

The 10 §15 threads (the 17:24Z and 18:23Z batches): triage completed
by the predecessor session and verified by its adversarial round
(REVIEW_211_plan_10) — **all ten ACCEPTED-AT-FILING and
FIXED-AND-PINNED** within this slice (GREEN_211_03/04/05 under the
D14 hardenings), each with its pinning cell and fix commit recorded
in PLAN-211 §15's disposition table; the heavy-lift 7O5c is recorded
honestly as FIXED-AS-DEFENSIVE. Inline replies carry the per-thread
receipts.

The 6 §16 threads (the 20:27Z batch): plan triage (5 review rounds,
converged "proceed as-is"), red-first implementation
(RED_211_06/GREEN_211_06), implementation review (2 rounds, round 2
**no new addressable findings**):

- **B-69j (MAJOR, T6)** — the D14-2 cap bypassed through evidence
  SILENCE: the gate read the (silenceable) abstention; a buildFailed
  index with members preserved strips the multi_type_file evidence
  while the textual rendering persists, granting a javac-disprovable
  DEFINITE (cell 27, red). Fixed with the CONSTRUCTION-SITE signal:
  JavacDescriptorOutcome.textuallyRendered, set where the textual arm
  rendered (member-absent, no-index, and render-abstain all
  instances); silencing can never rewrite a record component. The
  dead `of` factory deleted.
- **B-69Q (MINOR, T4)** — stale member hits confirm chains the
  current walk does not declare: BOTH arms (memberChainHits and the
  re-derivation memberHit) now validate every confirming hit against
  the current walk; the re-derivation arm returns empty on a stale
  hit (ownership unproven). Cells 25 (main arm) + 25b (re-derivation
  arm, the R2-F4 half added at implementation-review round 1 with
  retroactively-proven discrimination) pin both.
- **B-69a (MINOR, T5)** — the degraded branch discards the enclosing
  sites the walk's first-type key cannot reach: the branch now
  retains the merged enclosing sites with the chain flag computed
  from the merged walked sites through resolve's own
  declaresNestedChain (a textual chain confirmation still verifies —
  the flag is never unconditional). Cell 26 pins (both-Seconds
  secondary, no walk key); the non-constructible
  duplicate-omission state stays a defensive branch (R2-F1, the
  cell-7 precedent).
- **B-68g/68v/69C (MINOR, docs)** — the three "follow-up candidate"
  narratives marked SUPERSEDED in place; the degraded-index property
  restated as the post-T5 three-condition boundary; the umbrella-AC
  sentence names the ONE surviving value residual inline
  (correlation-decline display-spelling — the cap changes certainty,
  never the rendered value).
- **B-69i note (implementation review round 1, finding 1)** — the
  plan-mandated re-derivation half of cell 25 was initially dropped
  without disclosure; added with a $-named-owner fixture whose
  retroactive discrimination at the pre-guard tree is recorded in
  REVIEW_211_06.

Cell 28 (R3-F1) lands as a green-at-HEAD boundary pin, disclosed at
RED per the plan's pre-authorized fallback: the member-present /
render-abstain state is unreachable through the error-member
construction (the member LOOKUP guards decline WITH evidence), so the
state stays covered defensively by the one construction-site signal.

Final gates at HEAD bae2d4e8 (clean build): adapter-test zero
failures, java-lint PASS (0 new findings), adapter-coverage floor
met, e2e-test 86/86. (The first post-GREEN gate run's two e2e
failures were the stale target/test-classes quarkus-event-bus
orphan from the #214 rebase — disposed as build-fixture staleness,
not a code defect.)

## The §19 owner rounds (implementation review + boundary-probe receipts)

**Implementation review round 1, finding 1 (MAJOR, fixed):** the
exact-first branch listed the SPLIT OWNER's walked files as
declaration sites of the exact type — the merge is now scoped to
`nested == null` (an unsplit query's walked sites are its own); a
split query's exact sites come from the exact join alone, and cell
14 pins the single First.java site. Finding 2 (MINOR, fixed): cell
33's business filter dead disjunct ("jvm-main-entrypoint" is the
model rule, not the relationshipType) removed — the new
classicFactCount helper mirrors the two-field form. Finding 3
(MINOR, accepted-with-disclosure): cell 32's missing in-repo RED run
(a stash-ordering failure during the retro-red attempt) — the defect
is real (the old first-dot-only code probe-measured missing the true
binary key `com.demo.Secondary$Middle$Leaf`), the §19 round-2/3
reviewers' probes carry the measurement; recorded here as the
resolution-note deviation per the reviewer's disposition.

**R19-6's pre-committed boundary probes (the reviewer's receipts,
scratch-measured):** empty component ("demo..Outer$B" → `demo.$…`),
trailing dot, triple-dot, single-char segment, leading-dot — every
wrong-boundary candidate is a structural non-key, no exception; the
rightmost-backward ordering puts the least-exotic candidate first
for 3+-dot queries.

**Cell 32/33/34 receipts:** all three green at HEAD; cell 33's seam
arm (the R21-1 canonical fixture) red at the pre-fix tree; cell 34's
green-at-HEAD is the pre-authorized R20-3 fallback (the corridor
closed by binding semantics — javac binds the killed file's
cross-file usage to the SURVIVING @interface, and the killed copy's
own member is never recorded).

Final four-gate receipts at the review-fold HEAD: adapter-test zero
failures, java-lint PASS (0 new findings), adapter-coverage floor
met, e2e-test 86/86.
