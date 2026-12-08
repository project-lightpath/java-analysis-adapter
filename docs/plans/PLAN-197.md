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

### 3.3 Candidate side (bean candidates) — fail closed, safe by construction

`FrameworkBeanScanning.beanValues("qualifier")` on decline: empty
qualifier list + a new `BeanCandidate.qualifierAbstention` field,
surfaced in `BoundedFrameworkModel` fact attributes next to
`mirrorAbstention`. Losing candidate-side qualifier facts can only remove
matches (UNRESOLVED direction), never fabricate one — the safe direction.
`candidateBeanNames`' default-name fallback stays textual (documented
residual R4).

### 3.4 Flag semantics

`flpath.java.symbolindex=off` (opt-out golden, #66): no mirrors → no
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

Existing tests that pin the decline→textual re-guess under flag-on are
edited ONLY where the pinned behavior is the inversion this issue
retires; each edit keeps the cell non-vacuous (the flag-off golden arm
stays) and documents the disposition in the test comment. Parity cells
that never exercise the decline must stay green UNTOUCHED. The RED run
enumerates the exact set; zero edits beyond that set.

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
rounds to zero new addressable findings.

## 10. Planning spike (measured 2026-12-08, scratch probe, not committed)

Probe: all five decline re-guesses replaced with `List.of()` (fail-closed,
no evidence plumbing), full `make adapter-test` run.
**Result: EXIT=0, zero failures** — no existing cell in the corpus
exercises the correlation-decline → textual re-guess path. The flip is
behavior-preserving on the entire suite; the blast radius is exactly the
new RED cells.

Reachability of the decline (the wrong-answer risk being retired): a
member mirror whose textual occurrence the `TEXTUAL_ANNOTATION_NAME`
capture cannot denote. Reachable production shape: a JLS §3.3
unicode-escape-spelled annotation name — source `@Fo\u006f("x")` (javac
reads `@Foo("x")`, mirror simple name `Foo`; the textual capture stops at
the backslash and reads `Fo` with non-blank arguments, so the prefix
pairing rule rejects it and the ASCII mirror stays unconsumed → decline).
Today the decline is erased by the textual re-guess, which answers from
the same blind capture and emits the WRONG canonical family `Fo` — the
exact wrong-canonical-value defect class the frozen record pins for
textual capture ($/non-ASCII family, AN cells). Flag-off keeps the
textual `Fo` answer (opt-out golden, non-vacuous).

## 11. Confidence score

**0.82** — raised from 0.78 by the planning spike: the flip is
zero-failure on the entire adapter suite, so the only behavior changes
are the new RED cells; the decline trigger (unicode-escape-spelled
annotation names) is a real JLS §3.3 production shape, not a synthetic
one. Residual risk: the exact rendering of the corrupted textual family
and the discovery-regex tolerance of the escape spelling are to be
confirmed empirically by the RED run.
