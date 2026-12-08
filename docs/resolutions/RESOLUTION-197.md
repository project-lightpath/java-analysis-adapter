# RESOLUTION-197 — slice 1 (qualifier-seam decline authority) review dispositions

Issue: project-lightpath/java-analysis-adapter#197 (umbrella), slice 1.
Commits: PLAN_197_01 (d0ba7453), REVIEW_197_plan_01 (eb6e0c35),
RED_197_01 (1473d828), GREEN_197_01 (cfd05b1e), REFACTOR_197_01
(a80da501), REVIEW_197_02 (this commit).

## Plan review round 1 (findings addressed in REVIEW_197_plan_01)

1. BLOCKER — parameter-site declines had no evidence home and no
   certainty cap. Addressed: `ParametersOutcome` aggregates any
   per-parameter decline onto the enclosing `InjectionPoint`'s
   `qualifierAbstention`, and `BoundedFrameworkModel.certainty` caps at
   UNRESOLVED for the whole point.
2. MAJOR — the unicode-escape reachability claim was unverified.
   Addressed: probe-measured per discovery layer (plan §10): bean
   class-level and constructor-parameter sites reachable; field/method
   sites discovery-blind (protective-only flips, boundary recorded).
3. MAJOR — the `JavacAbstentionEvidence` visibility-only javadoc.
   Addressed: contract amended for the fail-closed `qualifier_*` family
   (plan §3.2.1, javadoc in GREEN).
4. MINOR — pin-disposition set stated as expected-empty. Addressed
   (plan §6); the RED run confirmed zero existing-test edits.
5. INFO — parameter-site RED cell present. Addressed.

## Implementation review round 1 (this commit)

**Finding 1 (MAJOR, TDD contract) — GREEN_197_01 rewrote two RED-cell
assertions without disclosure.** Disposition: acknowledged as a
deviation; the substance is retained and documented here:

- (i) Member identity `demo.EscapedParam#<init>(1)` →
  `demo.EscapedParam#EscapedParam(1)`. The RED expectation was written
  from the injection-fact callee spelling (`#<init>`); the abstention
  identity correctly follows the INDEX member-name spelling — javac
  names a constructor after its simple type name, and the seam's
  `InjectionSite.memberName` for the constructor kind is
  `file.simpleTypeName()`. The corrected expectation matches how every
  other `javacAbstentionMember` identity renders constructors.
- (ii) The bean cell's fact-level assertion moved from a standalone
  `beanFact(...)` lookup to an injection consumer fixture
  (`demo/Consumer`). The RED channel was unobservable by construction:
  candidate evidence attaches only to injection facts that reference the
  candidate, and a declined bean with no injection pointing at it emits
  no fact at all. The consumer fixture keeps the cell business-level
  and non-vacuous.

Both edits happened inside GREEN_197_01 (cfd05b1e), before this record
existed; the red→green chain is auditable as
RED (failing on the textual re-guess) → cell correction + fix → green.

**Finding 2 (MINOR) — constructor member-identity spelling
inconsistency.** The member-level constructor abstention built
`Owner#<init>(n)` while the parameter-level arm on the same constructor
rendered `Owner#Simple(n)`. Fixed here: the member-level arm now uses
`site.memberName()` (the simple-name spelling), so one site renders one
identity key. The GREEN commit message's claim that constructor
identities "use the javac simple-name spelling" was true only for the
parameter arm at that commit; this record corrects it: as of
GREEN_197_01 the member-level constructor arm still spelled `<init>`;
as of REVIEW_197_02 both arms use the simple name. The corrected path
is currently unreachable (escape spellings in the constructor
annotations position break the discovery regex — plan §10), so the
change is identity-spelling-only, no behavioral surface.

**Finding 3 (MINOR) — producer method-decline identity misused the
`(*)` unknown-arity marker for a known arity, and the adjacent comment
misdescribed the class-level decline's identity.** Fixed here: the
method-level producer decline now renders the KNOWN arity via
`JavacFrameworkAnnotations.parameterArity(site.method().parameters())`,
and the comment states that the class-level decline keeps the TYPE
identity while the method-level decline is re-identified on the
producer method.

## Implementation review round 2 (RED_197_02 / GREEN_197_02)

**Finding 1 (MAJOR) — the candidate-side decline could fabricate a
DEFINITE at an unqualified Quarkus injection point.** The round-1
"safe by construction" argument (plan §3.3) was falsified for Quarkus:
`qualifierMatches`' empty-request arm filters candidates by
`noneMatch(explicitQualifier)`, so emptying a declined candidate's
qualifier list newly admitted it; with one selected binding row the
ladder emitted DEFINITE (reproduced red-first in
`quarkusCandidateDeclineCannotFabricateDefinite`). Fixed symmetrically
with the injection-side cap: `certainty()` returns UNRESOLVED when any
matched candidate carries `qualifierAbstention` — the candidate stays
visible, certainty abstains. Plan §3.3 amended.

Findings 2 (parameter-index granularity in the aggregated abstention
identity) and 3 (substring containment in the test's fact matcher) are
informational, deferred deliberately: no current consumer needs the
parameter index, and the fixture names make the containment matcher
unambiguous; both recorded here as follow-up candidates.

## Gates

GREEN_197_01 receipts: `make adapter-test` 0 failures; `make e2e-test`
85/85; `make java-lint` PASS (0 new findings, 1 baseline finding
resolved by the restructuring); `make adapter-coverage` business-logic
line coverage 86.9194% (floor 85.0). REVIEW_197_02's identity fixes are
spelling-only on unreachable/unpinned paths; the seam-adjacent suites
were re-run green after the fixes.
