# RESOLUTION-210 — matching-side authority (slice 4) review dispositions

Issue: project-lightpath/java-analysis-adapter#210 (slice 4 of the #197
umbrella). Commits: PLAN_210_01 (ff050c52), REVIEW_210_plan_01
(2df2456b), REVIEW_210_plan_02 (17831a05), REVIEW_210_plan_03
(4bd7b110), REVIEW_210_plan_04 (2d57dfa8), REVIEW_210_plan_05
(dd4b8828), RED_210_01 (4a0eb93d), GREEN_210_01 (7ef7bb71),
RED_210_02 (7fda8f6b), GREEN_210_02 (e6de0131), EVIDENCE_210_01.

## Plan review rounds (6, converged)

- **Round 1 (findings folded in REVIEW_210_plan_01):** MAJOR — the
  §3.3 associated-row arm ran unconditionally at shape-known sites,
  letting a fallback-admitted candidate become a `exactBindingSelection`
  DEFINITE at AGREEING sites; scoped to the sole-authority condition.
  MAJOR — R3's "no fail-closed alternative" was false; the
  generic-identity divergence channel got a cap + cell 8. MINOR — the
  metadata-row counting gap (§3.3a) and the seam-multiplicity note.
- **Round 2 (REVIEW_210_plan_02):** MAJOR — generics gate added to the
  sole-authority condition; MAJOR — S2c measured the full amended
  design (exactly the 2 sanctioned pins); MINOR — RED failure-set
  enumeration, R7 (divergence undetectable at shape-declined sites),
  S4 array probe scheduled, dead-guard removal scoped, cell-9 wording.
- **Round 3 (REVIEW_210_plan_03):** MAJOR — the §3.1 flip drops
  binding rows in BOTH directions; the DESELECTING-row drop fabricates
  facts against observed deselection → §3.4a (the
  `javacBindingRowTypeAmbiguous` cap, cell 10) + R4's manifestations
  enumerated. MAJOR — the 4724039692 guard removal scoped to the dead
  inequality disjunct only. MINOR — §2 carve-out, javadoc amendment,
  shared helper.
- **Round 4 (REVIEW_210_plan_04):** MAJOR — the §3.4a predicate
  tightened to NEWLY-DROPPED rows (passed the pre-flip filter and every
  other filter), S2d measured the full design including §3.4a (exactly
  the 2 pins). MINOR — cap placement before `activeTypeMatchDeclined`;
  limitation-arm placement; "no-match fact" wording.
- **Round 5 (REVIEW_210_plan_05):** HIGH — the §3.4 predicate sketch
  classified textual VACUUM sites as divergent (`equals(null)`
  negation); the predicate now requires present-and-unequal, and the
  shared helper's two consumers' OPPOSITE empty-case policies are
  explicit. LOW — the newly-ADMITTED row direction enumerated with its
  derivation.
- **Round 6:** **proceed as-is** — convergence; every citation verified.

## Implementation review rounds (2, converged)

**Round 1 (RED_210_02 / GREEN_210_02):**

- **Finding 1 (MAJOR) — the §3.4a replica was not the pre-flip
  filter.** `textualInjectionTypesMatch` computed the source side as
  pure-textual, dropping the pre-flip `.or(shape)` arm; at VACUUM sites
  the replica fell through to the loose simple-name fallback and
  classified rows that failed HEAD's filter too — fabricated
  `javacBindingRowTypeAmbiguous` evidence and a spurious UNRESOLVED cap
  (deflation-only, hence MAJOR not BLOCKER). Fixed red-first: cell 11
  (`vacuumRowTypeSpellingDoesNotFabricateAmbiguity`) reproduced the
  false positive verbatim; the replica now threads `requestedShape` and
  computes `textual.or(shape)` exactly. PMD/CPD forced the shared
  `rowTypeComparison` body (behavior-identical; placement documented in
  the GREEN message per AGENTS).
- **Finding 2 (MINOR)** — the orphaned "Named inputs" javadoc moved
  back onto `InjectionFactRequest`. **Finding 3 (MINOR)** —
  `indexContract`'s javadoc amended to the post-#210 semantics.

**Round 2: NO NEW ADDRESSABLE FINDINGS.** The reviewer verified the
round-1 fix hunk-by-hunk against the pre-flip code (including the
dead `!bothGeneric` guard removal being behavior-identical), re-ran
both affected test classes green at HEAD, and re-ran an empirical red
probe of cell 11 at the RED commit. Full-pass checks (cap ordering,
no-match path, `applyBindingSelection`, filter mirror, consumption
sites, flag-off byte-identity, no `scan.diagnostics()`, TDD/commit
contract, pin edits) all clean. Two INFO disclosures recorded here to
avoid rediscovery:

- **INFO-1:** the no-match limitation string has a `divergent()` arm
  but no `bindingRowTypeAmbiguous()` arm — sound today because
  newly-dropped implies divergent (the two type filters coincide at
  vacuum/agreeing sites), so the divergent arm always explains; the
  invariant is implicit and would need revisiting if the `erasedRaw`
  fallback semantics ever change.
- **INFO-2:** cell 8 carries no callee-negation assertion (cells 1/3
  carry that load); matches the plan's cell-8 spec.

## RED-side fixture corrections (disclosed, the RESOLUTION-197
finding-1 precedent)

- Cell 10's binding row candidateId was respelled to the producer-id
  convention `demo.Config#trueBean()` (empty producer parameters) in
  GREEN_210_01 — the original spelling failed the candidate-link
  filter at HEAD too, so the row was never in HEAD's `bindingRows` and
  the cell's premise was broken by the fixture, not the code.

## CodeRabbit PR-review round (RED_210_03 / GREEN_210_03)

**CR-1 (MAJOR) — a hidden generic competitor on a disproven candidate
raw.** Triage: valid (Engram-grounded, consolidated in PLAN-210 §12;
reproduced red-first before the fix). At a fully-qualified generic
request (textual raw agreeing with the shape — the §3.4 cap does not
apply) plus a shadow-spelled producer whose row declares the TRUE
contract, the post-flip generic tail compared the DISPROVEN textual
full identities into a definite FALSE while the shape-equal raws
suppressed the contract arm — the shadow competitor was hidden and the
clean producer carried an unopposed DEFINITE (cell 12 observed
`callee=cleanBean certainty=DEFINITE, matches=1`). Fixed red-first:
`candidateRawDisproven` (shape present, textual raw present, unequal)
guards the producer generic tail — the comparison returns null
(UNKNOWN), eligibility falls to the contract arm, and both producers
stay visible at POSSIBLE. PMD forced the `genericArgumentsCompatible`
extraction (CyclomaticComplexity 15 after the guard); behavior
-identical, placement documented in the GREEN message. The
requested-side analog stays covered by the §3.4 generic cap and R3.

The CR follow-up review round (one round) verdict: **NO NEW ADDRESSABLE
FINDINGS** — the guard's caller audit (exactly two callers, both
covered), the no-fabrication derivation (a null direct compatibility
short-circuits `typeMatchCertain`; `exactBindingSelection`'s bypass was
traced to the same selected-row evidence standard it always required),
the non-producer unreachability, the §3.4 cap walk, cell 12's
regression power, and flag-off byte-identity all verified. Two
disclosures recorded: (i) MINOR — `candidateRawDisproven` duplicated
the divergence predicate; fixed by delegation in REFACTOR_210_01 (the
CR follow-up review's optional finding); (ii) INFO — a retained
disproven-raw producer can be the sole DEFINITE subject of
`exactBindingSelection` when its sole selected active row declares the
true FQN contract — analyzed as evidence-backed (the row resolves
independently of the disproven spelling), recorded to avoid
rediscovery.

## CodeRabbit PR-review round, CR-2 (RED_210_04 / GREEN_210_04 / RED_210_05 / GREEN_210_05)

**CR-2 (MAJOR) — the candidate's SOURCE contracts stayed textual while
the requested identity became shape-primary.** Triage: valid
(JLS-verified with a javap probe before the cell: `implements Inner`
under `import static alt.Base.Inner` binds to `alt.Base$Inner` while
the textual scanner records the same-package `demo.Inner`; a
type-parameter request `T extends demo.Inner` shadowing
`import other.T` erases to the shape `demo.Inner`). The source-contract
arm accepted the incompatible candidate through the mis-resolved
contract and `exactCandidateSelection` granted DEFINITE (cell 13
observed `callee=demo.WrongBean certainty=DEFINITE`); neither §3.4/§3.4a
cap applied (non-generic request, no binding rows). Fixed red-first:
when BOTH sides are javac-proven (a non-empty candidate supertype shape
list and a present requested shape, non-generic request), the SHAPES
decide the source-contract identity; the textual ladder answers
otherwise. Two guards the development regressions forced, each pinned:
an ABSENT requested shape keeps the CodeRabbit 4724438566 decline
(`absentShapeDoesNotAdmitAnUnverifiedIdentity` — the unverified textual
identity must not match the shapes); an EMPTY supertype list is a
DECLINE, not a proof of nothing (error-tolerant indexing publishes the
empty list for unresolvable chains, and a healthy no-interface
candidate publishes it legitimately —
`errorSupertypeKeepsTextualLadder` and the JavaAnalysisAdapterTest
interface fixtures caught the first draft). Issue #61's `indexContract`
disjunct is REMOVED as exactly subsumed.

**CR-2 follow-up round verdict: findings addressed.** Finding 1 (MINOR,
stale vacuum-path/arms-order comments) — rewritten. Finding 2 (MINOR —
the unconditional `IMPLICIT_SUPERTYPES` omission inverts from
conservative to selective hiding under the veto: a candidate mixing an
omitted and a published supertype publishes an incomplete list, so its
true textual match for the omitted name is suppressed while the
empty-list candidate keeps its own) — fixed red-first (cell 14 observed
`callee=demo.Y certainty=DEFINITE` with B hidden) by skipping the shape
comparison for the implicitly-omitted names
(`JavacSourceSymbolIndex.isImplicitSupertype`), and the `supertypes()`
javadoc amended to state the veto interaction. Two INFO disclosures
recorded: (iii) the new eager `contractShapes` seam visit at every
shape-present non-generic site — map/stream work over the memoized
index, the PLAN-210 §3.1 accepted-cost class; (iv) this round's
dispositions folded here per document hygiene.

## Gates

GREEN_210_05 receipts (final HEAD): `make adapter-test` 1221 + 1 + 213
executions, zero failures; `make java-lint` PASS (0 new findings); `make
adapter-coverage` floor met; `make e2e-test` 86/86.

## Deliberate decisions recorded

- **The two pin flips (issue AC):** D8p/D10 pinned the JLS-wrong
  textual answer as a "documented residual" (their own comments said
  so). The flip reverses that decision: the textual callee was a WRONG
  canonical value flowing into a potentially-DEFINITE fact; flag-off
  goldens and every agreeing site are preserved; the lost flag-on
  match is the accepted completeness cost of the true identity (no
  bean provides the nested type).
- **The shape-primary ladder (vs. fail-closed):** slices 1/2 retired
  decline-re-guess channels by fail-closing; this slice's channel is
  an ANSWER conflict (javac HOLDS the true identity), where
  fail-closing would keep the wrong callee visible and lose the true
  match. Shape-primary retires the wrong-DEFINITE and the
  wrong-canonical value simultaneously and recovers the true facts
  (S1-P2); the unproven residual directions (generic identity,
  ambiguous rows) abstain.
- **Residuals R1-R7** (PLAN-210 §5) each carry a defect class and a
  fail-closed alternative; the umbrella AC ("javac is primary or the
  residual is documented") is satisfied seam by seam.
