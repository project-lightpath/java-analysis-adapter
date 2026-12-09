# PLAN-197 — Javac-authority extraction, slice 1: qualifier-seam decline authority

Issue: project-lightpath/java-analysis-adapter#197 (umbrella).
Parent: make `JavacSourceSymbolIndex` (#21) the primary authority for
declaration/member/annotation/type-shape questions. This plan delivers the
FIRST slice of the issue's own recommended sequencing ("qualifier families,
injection shapes, bounded-model matching, annotation access, then the
TextLayer hierarchy itself"), one seam per PR.

## 1. Scoping decision (explicit, per the issue's request)

**This PR flips only the qualifier-family seam's site-level decline
authority.** The rest of the umbrella inventory (TextLayer01/02/03,
`JavacMemberCorrelation`, `JvmBinaryNames`, injection type shapes, bounded
model matching disjuncts, `JavacAnnotationAccess`, main-method scanning,
advisory lane) is deliberately out of scope and remains for follow-up
slices, each with its own plan.

Justification:
- The issue's sequencing list names qualifier families first.
- The seam is bounded: one production class
  (`JavacFrameworkQualifierFamilies`), five call sites
  (`FrameworkInjectionScanning` x4, `FrameworkBeanScanning` x1), and one
  consumer gate (`BoundedFrameworkModel` certainty ladder) — measurable
  blast radius against the full adapter suite and e2e pins.
- The flipped behavior is the purest instance of the authority inversion
  the issue describes: today, when the seam DECLINES (an ASCII-named index
  mirror that no textual occurrence can denote — the correlation is
  untrustworthy), every caller erases the decline with a fully textual
  re-guess (`orElseGet(() -> scanner.qualifierNames(...))`). javac says
  "I cannot attribute this" and a regex answers anyway. That re-guess is
  a wrong-DEFINITE risk class (AGENTS.md: the primary bug class).

## 2. Current semantics (verified on main @ ff66e4b3)

`JavacFrameworkQualifierFamilies.qualifiers(file, block, mirrors, guarded)`:
- Walks TEXTUAL occurrences (`TEXTUAL_ANNOTATION_NAME`, the production
  capture site named in the issue) in textual order.
- Per occurrence: a denotable mirror that `mirrorCanReplace` → mirror
  families (this is where the `$`/Unicode canonical corrections come
  from); otherwise the TEXTUAL occurrence answer.
- Remaining non-ASCII-prefix mirrors (no possible textual capture) append
  as pure index corrections.
- Remaining ASCII-named mirror with no textual occurrence →
  `Optional.empty()` = DECLINE.

Callers today (the inversion this slice removes):
- `FrameworkInjectionScanning` constructor/field/method/parameter sites:
  decline → `scanner.qualifierNames(...)` / `scanner.injectionQualifiers(...)`
  (fully textual re-guess).
- `FrameworkBeanScanning.beanValues` "qualifier": decline →
  `scanner.qualifierNames(...)`.

The decline fires ONLY when mirrors were found (flag
`flpath.java.symbolindex` on, index present, member lookup succeeded) and
the mirror set does not correlate with the textual occurrence set. With the
flag off or the lookup declined, mirrors are empty and the seam walks
textually — those paths are untouched by this slice.

## 3. Design (RED targets)

### 3.1 Seam API

`JavacFrameworkQualifierFamilies` keeps `Optional<List<String>>` as the
value channel; the DECLINE stays `Optional.empty()`. Callers stop
re-guessing and instead:

- build `new JavacAbstentionEvidence("qualifier_mirror_unattributed",
  JavacAbstentionEvidence.memberIdentity(owner, member, arity), List.of())`
  (code follows the existing `mirror_*`/`annotation_member_*` family;
  member identity `owner#name(arity)`, `(*)` for unknown arity), and
- answer fail-closed: `List.of()` qualifiers.

### 3.2 Requested side (injection points) — fail closed AND cap certainty

An empty requested-qualifier list is NOT the safe representation by
itself: `BoundedFrameworkModelQualifierSupport.qualifierMatches` treats an
empty requested set as "unqualified" (Spring: all candidates pass), which
could turn a previously-declined match into a wrong DEFINITE. Therefore:

- `SourceMetadataScannerState.InjectionPoint` gains a
  `JavacAbstentionEvidence qualifierAbstention` field (normalized NONE on
  null, same pattern as `BeanCandidate.mirrorAbstention`). Three
  production construction sites + the convenience constructor.
- **Parameter-site declines aggregate onto the enclosing point** (plan
  review round 1, finding 1 — BLOCKER): the per-parameter decline at
  `injectionParameters` writes `Parameter.qualifiers`, and
  `qualifierMatches` merges `parameter.qualifiers()` into the requested
  set, so an uncapped parameter decline would relax Spring matching
  exactly like an uncapped member decline. `injectionParameters` returns
  a small `(parameters, abstention)` record; both the constructor and
  method callers attach any per-parameter decline to the point's
  `qualifierAbstention` (member identity `owner#name(arity)`).
- `BoundedFrameworkModel.certainty(...)`: a present
  `injection.qualifierAbstention()` forces
  `SemanticCallFacts.Certainty.UNRESOLVED` (first check, before
  `uncertainMetadata`), mirroring the A5 precedent ("the qualifier ladder
  must still decline the match: no bypass"). Eligibility (`matches`,
  `qualifierMatches`) is unchanged, so candidates stay visible as
  POSSIBLE/UNRESOLVED facts — no silent fact loss.
- `BoundedFrameworkModel.injectionFact` evidence attributes: the
  abstention surfaces under its own keys
  (`javacQualifierAbstention`, `javacQualifierAbstentionMember`) via a new
  `JavacAbstentionEvidence.qualifierAttributes()` — the blast-radius-safe
  visibility channel (never `scan.diagnostics()`; per AGENTS.md a
  diagnostic would downgrade the WHOLE scan).

### 3.2.1 Contract amendment (plan review round 1, finding 3)

`JavacAbstentionEvidence`'s javadoc currently documents the record as
visibility-only ("the abstaining consumer keeps its textual fallback
answer"). The GREEN commit amends that javadoc: the
`qualifier_mirror_unattributed` family is deliberately FAIL-CLOSED (issue
#197 — the decline is authoritative), while the existing
`attributes()`/`callerAttributes()`/`producerTypeAttributes()` families
stay visibility-only. The amendment is explicit so no falsified
invariant comment ships.

### 3.3 Candidate side (bean candidates) — fail closed, safe by construction

`FrameworkBeanScanning.beanValues("qualifier")` on decline: empty
qualifier list + a new `BeanCandidate.qualifierAbstention` field,
surfaced in `BoundedFrameworkModel` fact attributes next to
`mirrorAbstention`. **Amended (review round 2, finding 1):** the
original claim "can only remove matches, never fabricate one" held for
Spring's unfiltered empty-request arm only — the QUARKUS empty-request
arm filters candidates by `noneMatch(explicitQualifier)`, so emptying a
declined candidate's list NEWLY admits it to an unqualified injection
point. The certainty ladder therefore caps at UNRESOLVED for a matched
candidate carrying `qualifierAbstention` as well (GREEN_197_02):
visible, never DEFINITE. `candidateBeanNames`' default-name fallback
stays textual (documented residual R4).

### 3.4 Flag semantics

`flpath.java.symbolindex=false` (opt-out golden, #66 — the value
`JavacSourceSymbolIndex.enabled()` recognizes): no mirrors → no
correlation decline → behavior byte-identical to today. All existing
flag-off/flag-on parity cells that do not exercise the decline stay green
unchanged.

## 4. Documented residuals (NOT flipped in this slice, per issue AC
"documented with its defect class and a fail-closed abstention
alternative")

- R1 `mirrorCanReplace == false` (render-unusable mirror: `<error>`,
  unquoted nested annotation, decoded-quote collapse guard #48/85-1):
  occurrence keeps the textual answer. Pinned by
  `octalSpelledQuoteQualifierKeepsSourceDistinctness` and
  `escapedQuoteInRenderedValueKeepsMirrorParity` as CORRECTNESS guards
  (prevent distinct-spelling collapse), not defects. Defect class: textual
  value extraction on quote-bearing spellings; fail-closed alternative
  (drop the family) would lose correct facts — declined deliberately.
- R2 Enrichment triggers (`hasNamed`/`hasResource` on raw block,
  `setterDefaultName`) remain textual simple-name semantics. Defect class:
  annotation-presence heuristics; javac-first alternative needs
  mirror-driven enrichment (follow-up slice).
- R3 `JavacFrameworkQualifierTable.occurrenceCanonicalFqn` resolves the
  per-occurrence canonical guard from textual source + imports. Defect
  class: name-resolution by text; the mirror side already compares strict
  canonical equality.
- R4 Member-lookup declines (`mirror_type_absent` etc.) keep the textual
  walk (javac has no opinion; textual unchallenged). Distinguished from
  the CORRELATION decline flipped here, where the textual occurrence set
  is disproven by the mirror set.
- R5 `JavacFrameworkAnnotationValues` (profiles/conditions) shares the
  decline-then-textual pattern; out of this slice's scope (values seam,
  own follow-up) — called out so reviewers do not read this PR as
  forgetting it.

## 5. Defect oracle

The frozen record `spike/results/javac-symbol-resolver-observation.json`
(AN1–AN7/AA1–AA4/TU1–TU4/TS1–TS9, byte-stable, never edited) stays the
evidence base; `JavacResolverAccuracyTest` must stay green untouched. The
`$`/Unicode wrong-canonical defect class motivates the flip: the
correlation decline marks exactly the sites where the textual capture set
is known-incomplete, and today those are the sites that get a textual
answer anyway.

## 6. Pin disposition policy (sanctioned test edits, enumerated by the
RED run)

The §10 spike (all five re-guesses fail-closed, full suite EXIT=0) means
the EXPECTED enumerated set of existing pins exercising the
decline→textual re-guess is **empty** — the RED run's enumeration is a
checkable expectation of zero, not an open-ended license (plan review
round 1, finding 4). Any failure surfaced by the RED/GREEN runs outside
the new cells is a dispositioned deviation, documented in the commit
message. Zero edits to existing tests are planned.

## 7. Pyramid invariant / control-objective tie

Business-level behavior verified (not helper-level): the adapter's call
facts with explicit certainty are the FedRAMP/SOC2/OWASP-ASVS-relevant
control surface (accurate dependency attestation; wrong DEFINITE = the
primary bug class). RED tests pin, at the `SemanticCallFacts` /
`beanCandidates` / `injectionPoints` business level:
1. flag-on correlation decline → no textual re-guess (empty qualifiers),
   abstention evidence attributes present, certainty UNRESOLVED;
2. flag-off same fixture → textual answer byte-identical to today (the
   opt-out golden keeps the cell non-vacuous);
3. no-decline flag-on fixtures → byte-identical to today (no collateral
   authority change);
4. candidate-side decline → empty bean qualifiers + evidence, match
   abstains rather than fabricating.

UT coverage: the seam's new branches are exercised through the business
level above; coverage floor 85.0 (line) is the regression gate; no tests
added for coverage's sake alone.

## 8. Gates (after every item, per AGENTS.md)

- `make adapter-test` — zero failures.
- `make java-lint` — zero findings (PMD/CPD + GodClass under pinned
  Temurin 17.0.21.1).
- `make adapter-coverage` — 85.0 line floor.
- `make e2e-test` — e2e scenario pins green or dispositioned.
- No new `scan.diagnostics()` anywhere (blast-radius rule): the
  abstention rides the evidence-attribute channel only — stated in the
  GREEN commit message.

## 9. Commit plan

PLAN_197_01 (this document, + spike results) → adversarial plan review
round(s) → RED_197_01 (failing business-level tests + enumerated pin
dispositions) → GREEN_197_01 (minimal fix) → REFACTOR_197_01 (if needed)
→ EVIDENCE_197_01 (gate receipts) → REVIEW_197_nn implementation review
rounds to zero new addressable findings. CodeRabbit PR-review follow-up
(§12): RED_197_03 → GREEN_197_03 → REVIEW_197_04 dispositions → gates.

## 10. Planning spike (measured 2026-12-08, scratch probes, not committed)

Probe 1: all five decline re-guesses replaced with `List.of()`
(fail-closed, no evidence plumbing), full `make adapter-test` run.
**Result: EXIT=0, zero failures** — no existing cell in the corpus
exercises the correlation-decline → textual re-guess path. The flip is
behavior-preserving on the entire suite; the blast radius is exactly the
new RED cells.

Probe 2 (plan review round 1, finding 2 — empirical reachability per the
AGENTS.md boundary-conditions rule): JLS §3.3 unicode-escape-spelled
annotation names. Measured per discovery layer:

- **Bean class-level site: REACHABLE.** Source
  `@Component @Fo\u006f("x") public class E { }` — the class annotation
  block tolerates the escape spelling; javac mirrors `Foo`; the textual
  capture reads `Fo` with non-blank arguments; the prefix pairing rule
  rejects; the ASCII mirror stays unconsumed → decline; today's re-guess
  emits the WRONG canonical family `[Fo]` (probe-observed).
- **Constructor-parameter site: REACHABLE.** A BARE escape-spelled
  annotation (no arguments — argument parentheses would truncate the
  unparen-aware `([^)]*)` parameter slice):
  `@Autowired public E(@Fo\u006f Plain g) { }` — the site is discovered,
  the decline fires, and today's re-guess emits `[Fo]` on the parameter
  (probe-observed).
- **Field site: NOT reachable via this shape.** `INJECT_FIELD`'s
  annotation-name class `[A-Za-z_][\w.]*` and type class both exclude
  the backslash — the field is never discovered (probe-observed; also
  `maskAnnotationArguments` is escape-blind). The `$`-nested alternative
  (`@Family$k("y")`) is equally undiscoverable at field position (the
  existing `dollarNamedWithArgumentsAtFieldSiteIsUndiscoverable` pin).
- **Method site: NOT reachable via these shapes** (probe-observed:
  neither the escape spelling nor `$`-with-arguments survives `methods()`
  extraction).

Consequence: the field/method call-site flips are
correct-by-construction and protective (they close the wrong-DEFINITE
channel should discovery ever tolerate these shapes), but only the
constructor-parameter and bean sites are exercisable at business level —
the RED cells target exactly those two, and the unreachability of the
other two sites is recorded here as the measured boundary.

Flag-off keeps the textual `[Fo]` answer on both reachable sites
(opt-out golden, non-vacuous).

## 12. CodeRabbit PR-review round (slice 1 follow-up, PR #200)

Triage of the two unresolved CodeRabbit findings (Engram-grounded; the
competitor-hiding class reuses the CodeRabbit 4724438561 precedent in
`contractMatches` — "a competitor is never hidden and an unopposed
DEFINITE is never emitted").

**Finding CR-1 (MAJOR, BoundedFrameworkModel.java:304-305) — VALID.**
The round-2 candidate-side cap checks `request.matches()` — the
POST-qualifier-filter list. When the requested qualifier set is
non-empty, `qualifierMatches` REMOVES a declined candidate (its emptied
qualifier list satisfies no requested qualifier), so the hidden
declined competitor no longer prevents DEFINITE: the hidden competitor
deflates BOTH `matches` and `qualifiedTypeMatches`/`eligibleCandidateCount`
(the latter is also post-filter), so ANY of the three exact-selection
grants can fire an unopposed DEFINITE although the competitor's true
qualifier set is unknown and might have matched — the same
wrong-DEFINITE class the slice exists to retire, on the
competitor-uniqueness channel. The shipped RED cell grants via
`exactCandidateSelection` (its context carries a candidate-METADATA row
and an empty resolved-bindings list — not a selected binding row).

Removal-mechanism caveat (plan-review round): for Spring's `Qualifier:`
arm, `matchesRequestedQualifier` falls back to bean names, and
`candidateBeanNames` adds the decapitalized simple name of a candidate
with no explicit name qualifier — a declined bean whose default bean
name collides with the requested qualifier value SURVIVES the filter,
lands in `matches`, and the round-2 UNRESOLVED cap fires instead (safe,
different grade). RED fixtures for this cell must keep the requested
qualifier value distinct from the declined bean's default bean name
(the shipped cell uses `"c"` vs `cleanBean`/`shadowedBean`).

Fix design (CodeRabbit's suggestion — preserve pre-filter decline
evidence into certainty evaluation; the lighter touch: no new facts, no
filter-semantics change):
- `injectionFacts` captures, on the ACTIVE-filtered pre-qualifier match
  list (before `qualifierMatches` reassigns `matches`), whether any
  candidate carries `qualifierAbstention`, and passes the flag into
  `CertaintyRequest` (new field `activeTypeMatchDeclined`).
- `certainty(...)`: after the two existing UNRESOLVED caps (injection
  point declined; matched candidate declined — if the declined
  candidate SURVIVED the filter, those already fired), a present
  pre-filter decline caps the ladder at POSSIBLE — the selected match's
  own qualifier answer is clean, only competitor uniqueness is
  unproven, which is exactly what POSSIBLE expresses. No DEFINITE.
- RED cell: Spring fixture, injection requesting `@Qualifier("c")`,
  clean bean carrying `@Qualifier("c")`, plus a same-type declined bean
  (escape-spelled class annotation) and a candidate-metadata row on the
  clean bean — pre-fix DEFINITE via `exactCandidateSelection` (the
  wrong answer; the requested value stays distinct from the declined
  bean's default bean name per the caveat above), post-fix POSSIBLE
  with the clean bean still the matched callee.

Residual (accepted over-approximation, plan-review round): the
pre-filter flag caps at POSSIBLE even when binding metadata explicitly
deselects the declined competitor (uniqueness then proven by metadata)
— conservative by design per AGENTS ("abstention is the safe
direction"); and it is moot when the declined candidate survives into
`matches` (the round-2 UNRESOLVED cap fires first).

**Finding CR-2 (MINOR, PLAN-197.md:136) — VALID.** The plan's opt-out
example read `flpath.java.symbolindex=off`; the recognized opt-out
value is `false` (what `JavacSourceSymbolIndex.enabled()` parses).
Fixed in this plan amendment.

## 11. Confidence score

**0.85** — raised by the plan-review round (findings 1-5 addressed:
parameter-site aggregation and certainty cap added, reachability
re-anchored on probe-measured shapes, the `JavacAbstentionEvidence`
contract amendment made explicit, the empty pin-disposition expectation
stated). Residual risk: the corrupted parameter TYPE spelling on the
constructor-parameter cell (the textual stripper leaves `\u006f` residue)
may interact with type matching in ways the RED run will pin exactly.
