# RESOLUTION-217 — Qualifier-seam `<error>` sentinel fabrication

Issue #217 (CodeRabbit follow-up on PR #209, PLAN-209 §12 F1
audit). Branch `issue-217-error-sentinel`, sliced from origin/main
4a205e3b. Plan: `docs/plans/PLAN-217.md` (confidence 0.88, converged
after 3 adversarial plan-review rounds).

## The defect

javac records an unresolved annotation constant (`@Qualifier(MISSING)`)
as the sentinel String — QUOTED, so `renderIsUsable` (which only
declines an UNQUOTED `<error>`) passes it — and the qualifier seam
rendered the mirror's arguments into a production qualifier family
with NO abstention (probe-measured on five arms before the fix:
`Qualifier:<error>`, `Resource:<error>`, `Named:<error>`, and the
literal-`"<error>"` boundary). A fabricated qualifier fact is the
primary bug class (AGENTS): javac PROVED the value wrong and the seam
published it as real.

## The fix (GREEN_217_01)

One gate at the head of `JavacFrameworkQualifierFamilies.qualifiers()`
— the single choke point every mirror-feeding path flows through
(`qualifierOutcome` for the type candidate, the producer class block
and the producer method block; the constructor member block; the
per-parameter sites; the field and method `injectionQualifiers` sites).
A mirror whose element values contain the `<error>` sentinel
(`JavacFrameworkAnnotationValues.mirrorReadable`, the boundary the
values seam pinned in PR #216 — substring match, quoted or not, so a
literal `"<error>"` value abstains too, the CR-1 conservative
boundary) makes the whole block decline (`Optional.empty`).

The decline fails closed through the EXISTING slice-1 machinery,
unchanged: no textual re-guess (the textual arm would re-publish the
source spelling javac has proven unresolved — the retired
decline-to-textual re-guess class #197 slice 1 removed), evidence
under `qualifier_mirror_unattributed` with member identity (aggregated
`[i…]` per declined parameter, nº-of-parameters arity on constructor
and producer-method identities), `javacQualifierAbstention*` fact
attributes, and the PR #215 matching-side certainty caps. Reusing the
code is consumer-safe: every consumer branches on
`qualifierAbstention().present()`, none on the specific code string
(audit receipt: `BoundedFrameworkModel` copies/branches on presence
only). No new `scan.diagnostics()` anywhere (scan-global blast radius:
none added). Flag-off byte-identical (the gate sits inside the flag-on
seam; the opt-out golden cell pins it).

## Wired-the-same-class audit (AGENTS enumerate-all-manifestations)

Every production renderer of mirror argument strings was audited
(post-fix state):

- Values seam (argumentsOutcome / pathValuesOutcome / conditionName
  clean arms; `mirrorAnswer` on the conflict arms): gated by
  `mirrorReadable` since PR #216. Safe.
- Condition controller clean/conflict arms (`JavacFrameworkConditionValues`): gated
  by `mirrorAnswer`/`mirrorReadable` since PR #216. Safe.
- Qualifier seam (`mirrorCanReplace` → `JavacFrameworkQualifierTable.mirrorFamilies`,
  and the remaining-mirrors pure-index-correction loop): gated at the
  choke point (this fix). Safe.
- Enrichments (`Named:` default merge, `ResourceDefault:`) live inside
  the `.map` on the succeeded `Optional` — unreachable on a declined
  result. Safe.
- Matching side consumes the decline machinery, not rendered values.

## Deliberate decisions

- **Whole-site decline** (one correlation verdict per block): a clean
  sibling annotation does not survive a sentinel-bearing mirror, and a
  sentinel-bearing mirror whose own family would render no value (the
  simple-name arm) still declines its block. Abstention is the safe
  direction and the values-seam precedent (pathValues clean arm gates
  regardless of consumption); the seam's contract is one verdict per
  block. Pinned red-first by the mixed-block cell.
- **Fail-closed, not ordinary-decline**: the values seam's sentinel
  decline on a clean arm is NON-CONFLICT grade (textual re-guess
  preserved); the qualifier seam has no non-authoritative grade since
  #197 slice 1 — `Optional.empty()` is by contract the authoritative
  fail-closed decline. Verified by plan-review rounds 1-3.

## Residuals (disclosed, accepted)

1. Other javac sentinel spellings (`<any>`, `<none>`): not gated —
   `mirrorReadable` pins the `<error>` boundary, measured as the only
   sentinel observed inside annotation element values; one boundary
   deliberately shared across the two seams.
2. Mirror NAME sentinels: probe-measured, javac DROPS error-typed
   annotation mirrors from the mirrors list, so no sentinel-named
   mirror renders; if a compiler kept one, its non-ASCII-initial
   `<…` name would render `List.of(name)` as a family in the
   remaining-mirrors loop — same residual shape on the values seam.
3. Flag-on no-mirror sites (index miss, member-lookup decline,
   `countsMatch == false`): the gate no-ops and the TEXTUAL occurrence
   arm answers from the source spelling — including a literal
   `@Qualifier("<error>")` with no mirror. The pre-existing
   answer-where-no-mirror class the values seam also keeps.
4. P6 (unresolved annotation TYPE, textual family retained): the
   documented no-mirror arm, unchanged.

## Review rounds

- Plan review: 3 rounds (round 1: producer cell + mixed pin + 3 doc
  folds; round 2: cell-10 fixture rework — javac's duplicate-annotation
  error drops BOTH same-type mirrors, so the original fixture was
  unreachable by the gate — + Quarkus cell + RED-commit content; round
  3: NO NEW ADDRESSABLE FINDINGS, PLAN-SOUND).
- Implementation review round 1: verdict IMPLEMENTATION-SOUND, no
  addressable findings. Checklist receipts: every mirror-render path
  re-traced through the choke point (production callers of
  `mirrorFamilies` are exactly the two internal arms); three NEW
  scratch probes all green at HEAD — (a) a Unicode-named
  (`@ÀTag(MISSING)`) bean-block mirror declines with evidence (this
  EMPIRICALLY confirms the remaining-mirrors arm's covered-by-
  construction claim of PLAN-217 §3), (b) an array sentinel
  (`@Tags({MISSING, "x"})`) declines (arrays are joined in the render,
  so `mirrorReadable` covers them by construction), (c) a non-value
  attribute sentinel (`@Meta(other = MISSING)`) with a clean sibling
  declines whole-site with evidence. No wrong-DEFINITE reachable
  (matching-side caps re-traced: injection-side UNRESOLVED cap,
  candidate-side symmetric cap, pre-filter capture of declined
  competitors). Commit hygiene verified (RED tests-only, GREEN
  production-only). `make java-lint` re-run by the round: PASS.
  Probe side-observation: a Unicode-named annotation in a FIELD
  annotations block breaks textual site extraction entirely (no
  injection point — a discovery-layer escape, unchanged by this fix);
  the remaining-mirrors arm's sentinel reachability is the class-level/
  member-block path, which probe (a) covers. INFO dispositions recorded
  in EVIDENCE_217_01: the redundant assertFalse-after-isEmpty bound at
  RED (kept, harmless), and the cross-seam `<any>`/`<none>` +
  mirror-name-sentinel residuals as documented residuals (one
  cross-seam follow-up issue is the vehicle if the owner wants
  tracking).
- Implementation review round 2 (convergence): verdict
  IMPLEMENTATION-SOUND — NO NEW ADDRESSABLE FINDINGS; every
  RESOLUTION-217 claim re-derived independently at HEAD (the
  quoted-sentinel-passes-renderIsUsable premise re-verified against
  the `renderIsUsable` quote-tracking code; consumer-safety receipt
  re-verified; all 11 cell comments re-checked against assertions; all
  three issue acceptance criteria confirmed met). One MINOR, a
  pre-existing suite-infrastructure class, dispositioned OUT of this
  scope: `E2eScenarioSuiteTest` resolves fixtures from the CLASSPATH
  (`target/test-classes/e2e`), and Maven's incremental resource copy
  never deletes removed scenario directories — a renamed/removed
  scenario keeps executing from a stale target copy with no diagnostic
  (the disposed GREEN transient). Recorded as a new failure class in
  AGENTS.md with this slice, and a candidate follow-up issue (a
  stale-suite-input guard comparing target/test-classes/e2e against
  src/test/resources/e2e, or a lane-level clean enforcement). INFO
  dispositions: the `JavacFrameworkQualifierFamilies` class javadoc
  left as-is (the inline gate comment carries the contract; churn
  avoidance), the redundant asserts kept (bound at RED), and no e2e
  sentinel scenario added (the cells assert end-to-end through
  `JavaAnalysisAdapter.analyze()` to facts/certainty/attributes — the
  same surface the e2e suite pins; nice-to-have follow-up only).
## Transients and dispositions

One transient at GREEN: the first `make adapter-test` failed e2e cell
`quarkus-event-bus/inherited-observer-decline` (expected-absent fact
emitted). Reproduced with the gate STASHED — a stale
`target/test-classes/e2e/quarkus-event-bus/inherited-observer-decline/`
fixture directory left by this worktree's pre-#172 state (Maven's
incremental resource copy never deletes removed scenarios; the scenario
was renamed to `inherited-observer-base` in #172). Removing the stale
target copy brought the lane to zero failures. Environment hygiene, no
code defect.

## Final gates

Recorded in EVIDENCE_217_01 (see commit message for receipts):
`make adapter-test` zero failures; `make java-lint` PASS;
`make adapter-coverage` per the merge-blocking lane.
