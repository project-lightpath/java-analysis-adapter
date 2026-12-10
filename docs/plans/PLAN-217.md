# PLAN-217 — Qualifier-seam `<error>` sentinel fabrication (fail-closed sentinel gate)

Issue: #217 (CodeRabbit follow-up on PR #209 / PLAN-209 §12, F1
enumerate-all-manifestations audit). Branch: `issue-217-error-sentinel`,
from origin/main 4a205e3b (all seams merged: #200 qualifier decline
authority, #208/#216 values seam, #215 matching-side authority).

## 1. The defect (probe-measured, scratch — never committed)

javac records an unresolved constant argument (`@Qualifier(MISSING)`) as
the sentinel String — QUOTED, so `JavacFrameworkAnnotations.renderIsUsable`
ignores it (it only declines an UNQUOTED `<error>`) — and the qualifier
seam renders the mirror's arguments into a production answer family with
NO abstention. Same wrong-value class as CodeRabbit CR-1 on PR #216,
left open on the slice-1 seam (one seam per PR).

Probe receipts (scratch test, JDK 17 in-suite javac, `flpath.java.symbolindex=true`):

| Cell | Fixture (annotation resolves, value MISSING) | Measured answer today | Abstention |
|---|---|---|---|
| P1 bean class-level | `@Component @Qualifier(MISSING) class` | `qualifiers=[Qualifier:<error>]` | none |
| P2 constructor parameter | `@Autowired C(@Qualifier(MISSING) G g)` | `parameters[0]=[Qualifier:<error>]` | none |
| P3 literal boundary | `@Component @Qualifier("<error>") class` | `qualifiers=[Qualifier:<error>]` | none |
| P4 field site, Resource arm | `@Resource(name = MISSING) field` | `parameters[0]=[Resource:<error>]` | none |
| P5 bean, Named arm | `@Named(MISSING) class` | `qualifiers=[Named:<error>]` | none |
| P6 unresolved annotation TYPE | `@Foobar("x")` (Foobar undefined) | `qualifiers=[Foobar]` (mirror dropped — javac omits error-typed mirrors here; TEXTUAL arm, documented no-mirror behavior, no sentinel rendered) | none |

A false qualifier fact is the primary bug class (AGENTS): javac has
PROVEN the value does not resolve, yet the seam renders it as the real
qualifier `<error>`, silently, with no evidence.

## 2. Why the values-seam fix does not cover the qualifier seam

PR #216 added `JavacFrameworkAnnotationValues.mirrorReadable` (element
values free of the literal substring `<error>` — QUOTED or not) and
gated every VALUES-seam render arm with it (argumentsOutcome,
pathValuesOutcome, conditionName clean arms, and `mirrorAnswer` on the
conflict arms). The QUALIFIER seam renders mirror arguments through
`JavacFrameworkQualifierFamilies.mirrorCanReplace` (renderIsUsable only)
and `JavacFrameworkQualifierTable.mirrorFamilies` — no readability gate.
Audit of every `renderedArguments` production call site (all 7):

| Renderer | Gate today |
|---|---|
| `JavacFrameworkAnnotationValues` values/pathValues/condition arms | `mirrorReadable` + `renderIsUsable` (#216) |
| `JavacFrameworkConditionValues` clean/conflict arms | `mirrorAnswer` / `mirrorReadable` (#216) |
| `JavacFrameworkQualifierFamilies.mirrorCanReplace` | `renderIsUsable` only — LEAK (P1–P5) |
| `JavacFrameworkQualifierTable.mirrorFamilies` | caller-gated only — same leak, both reach it |

## 3. Design — one whole-site fail-closed gate (the #216 template)

Add ONE gate at the head of
`JavacFrameworkQualifierFamilies.qualifiers`:

```java
// Issue #217: a sentinel-bearing mirror (<error>) must never render
// as an answer — the whole site declines, fail closed.
if (mirrors.stream().anyMatch(
        mirror -> !JavacFrameworkAnnotationValues.mirrorReadable(mirror))) {
  return Optional.empty();
}
```

- **Reuses the shared `mirrorReadable`** — the exact sentinel boundary
  the values seam pinned (substring `<error>`, quoted or not), so the
  conservative literal `"<error>"` boundary (CR-1 disposition, P3) comes
  for free and stays consistent across seams.
- **Every arm covered at once**: `qualifiers()` is the single choke point
  of every mirror-feeding path (review round 1, finding 3 — exact
  enumeration): `qualifierOutcome` (itself serving the type candidate,
  the producer class block, and the producer method block,
  `FrameworkBeanScanning.java:68, 308-312`), the constructor member-level
  block (`FrameworkInjectionScanning.java:79`), the parameter level via
  `injectionParameters` (`:263`, serving both the constructor and the
  method paths), the field site (`injectionQualifiers`, `:130`), and the
  method site (`injectionQualifiers`, `:175`); plus both internal render
  arms (occurrence-paired `mirrorCanReplace`, and the remaining-mirrors
  pure-index-correction loop). `injectionQualifiers` calls `qualifiers()`
  first, so the `Named:`/`ResourceDefault:` enrichments (which live inside
  the `.map`) can never enrich a declined result.
- **The decline is fail-closed, not a textual re-guess**: at a
  sentinel-bearing mirror javac has PROVEN the value wrong, so falling
  to the textual arm (rendering the source spelling) or re-guessing
  would re-enter the slice-1 retired decline-to-textual class. The
  `Optional.empty()` decline rides the EXISTING evidence plumbing
  unchanged: `qualifier_mirror_unattributed` + member identity
  (aggregated `[i…]` on parameter sites) + the javacQualifierAbstention
  fact attributes + the PR #215 matching-side certainty caps. No new
  evidence family, no new code string, no `scan.diagnostics()` (blast
  radius: none added — evidence rides fact attributes, as in #197/#209).
- **Flag-off byte-identical**: the gate lives inside the seam, off the
  opt-out path; P3 reviewed the opt-out golden convention (#66).

### Deliberate over-approximation (disclosed, AGENTS weakness-disposition)

The whole-site gate declines a block that carries a sentinel-valued
mirror even when that mirror's own family renders no value (the
`List.of(name)` simple-name arm). Abstention is the safe direction and
this matches the values-seam precedent (pathValues clean arm gates the
ONE mirror regardless of whether the value is consumed); the SEAM's
contract is one correlation verdict per block, so a block carrying one
unreadable annotation is not a trustworthy qualifier answer anywhere.

### Residuals (explicit, not this fix)

- Other javac sentinel spellings (`<any>`, `<none>`) are NOT gated:
  `mirrorReadable` pins the `<error>` boundary the values seam measured;
  no probe has produced those inside annotation element values. Same
  residual class and boundary as the values seam — one boundary, two
  seams, deliberately shared.
- Mirror NAME sentinels (a mirror whose simple name is `<error>`):
  probe P6 shows javac DROPS error-typed annotation mirrors from the
  mirrors list in this configuration, so the name arm renders no
  sentinel; if a compiler kept it, asciiPrefix is empty for `<…` names
  and the remaining-mirror loop would render `List.of("<error>")` —
  noted as residual, same shape on the values seam.
- P6 (unresolved annotation TYPE, textual family retained) is the
  documented no-mirror arm (`JavacFrameworkQualifierFamilies` javadoc),
  unchanged by this fix; the textual spelling is the flag-off golden.
- Flag-on with NO mirror (index miss, member-lookup decline, or
  `countsMatch == false` feeding `List.of()`): the gate no-ops and the
  textual occurrence arm answers from the SOURCE spelling — so a literal
  `@Qualifier("<error>")` with no mirror answers `Qualifier:<error>`
  textually at flag-on (review round 1, finding 4). This is the
  non-conflict-decline class the values seam also keeps (the
  pre-existing answer where no mirror exists), disclosed here; the
  sentinel GATE is about mirrors javac actually holds.
- The remaining-mirrors (pure index-correction) render arm is covered
  BY CONSTRUCTION (the head gate runs before both the occurrence walk
  and the loop) and is not separately cell-tested: reaching it needs a
  Unicode-initial-named sentinel-bearing mirror whose value ALSO lands
  in a value-rendering family (Resource/bean-name/Qualifier/Named are
  all ASCII-initial names, so the value arms there are unreachable for
  that loop); disclosed, review round 1, finding 5.

## 4. RED/GREEN protocol

### RED_217_01 — new test class `JavacQualifierSentinelTest` (no edits to existing tests)

Deriving from the seam's equivalence classes (site × family arm × sentinel vehicle), not from examples:

| # | Cell (all `flpath.java.symbolindex=true` unless stated) | RED at RED? | Why |
|---|---|---|---|
| 1 | beanSiteSentinelDeclinesFailClosed — P1: no `Qualifier:<error>` (and empty requested set), `qualifierAbstention` present, code `qualifier_mirror_unattributed` | RED | fabricated family today |
| 2 | parameterSiteSentinelDeclinesFailClosed — P2 + end-to-end fact: UNRESOLVED certainty, `javacQualifierAbstention`/`…Member` attributes, aggregated identity `owner#C(1)[0]` | RED | fabricated family today |
| 3 | constructorSiteSentinelDeclines — `@Autowired @Qualifier(MISSING)` on the constructor itself: member-level decline, member identity `owner#C(arity)` | RED | constructor-annotations arm |
| 4 | fieldSiteSentinelDeclines — P4: Resource family arm on a field site; no `Resource:<error>` | RED | Resource render arm |
| 5 | methodSiteSentinelDeclines — `@Autowired @Named(MISSING)` setter-style method: member-level decline | RED | method injectionQualifiers arm |
| 6 | literalErrorBoundaryDeclines — P3 conservative boundary on the bean site | RED | literal `<error>` fabricates today |
| 9 | producerMethodSentinelDeclinesFailClosed — `@Bean @Qualifier(MISSING)` producer method: producer requested set declines, evidence re-identified `demo.Config#greeter(0)` (the producerQualifiers arity spelling) | RED | producer method arm (review round 1, finding 1); measured RED |
| 10 | mixedCleanAndSentinelBlockDeclinesWholeSite — `@Component @Qualifier("c") @Named(MISSING)`: BOTH families absent (the clean sibling does not survive), requested set empty, evidence present | RED | today `[Qualifier:c, Named:<error>]` — the sentinel fabricates via the unreadable Named mirror AND the clean sibling survives to be re-guessed; distinct annotation TYPES, not a repeat occurrence (round 2, finding 1: javac's duplicate-annotation error drops BOTH same-type mirrors, so a `@Qualifier("c") @Qualifier(MISSING)` fixture never reaches the gate), the single-verdict contract pin (round 1, finding 2) |
| 11 | quarkusFieldSentinelDeclinesFailClosed — `@Inject @Named(MISSING)` field under QUARKUS: empty requested set, no `Named:<error>`, and no `Named:` enrichment (unreachable on the declined result), evidence present | RED | the guarded=false/cdi parameterization (round 2, finding 3); today `[Named:<error>]` |
| 7 | sentinelFlagOffKeepsTheTextualGolden — P1 flag-off: textual `Qualifier:MISSING` survives, NO abstention constructed | GREEN (disclosed) | opt-out golden (#66 convention, RESOLUTION-202 findings-2 precedent) |
| 8 | plainQualifierSiteIsUnchangedFlagOn — `@Qualifier("c")` parameter: `Qualifier:c`, no abstention | GREEN (disclosed) | no-decline control (boundary guard) |

Expected RED set (measured, 2026-12-09): cells 1–6, 9, 10, 11 fail —
9 failures, all on the fabricated/leaking families or the surviving
clean sibling — and cells 7–8 green-at-RED (disclosed guards). RED
commit holds ONLY the new test file (the plan doc is already committed,
round 2, finding 5); zero production changes.

### GREEN_217_01 — the §3 gate (production only)

The single `mirrorReadable` check in `qualifiers()`. Minimal; no helper
placement changes expected (method stays well under PMD thresholds).

### EVIDENCE_217_01 + RESOLUTION-217

Gates (all after RED and after GREEN): `make adapter-test` zero
failures, `make java-lint` zero findings; final head additionally
`make adapter-coverage` (85.0 floor) and the e2e lane receipts if the
suite reports them. RESOLUTION-217 records probe receipts, the §3
over-approximation disposition, residuals, review rounds.

## 5. Review protocol (owner instruction)

Adversarial plan-review rounds by fresh subagents (CodeRabbit style,
Engram-grounded, full-loop-until-converged) before RED; adversarial
implementation-review rounds by fresh subagents after GREEN; each round
folded into this doc + commit REVIEW_217_*; converge criterion: a round
reports no new addressable findings. Plan review round 1 (REVIEW_217_plan_01):
5 findings — F1 MAJOR producer-method cell (added, cell 9), F2 MAJOR
whole-site mixed-block pin (added, cell 10), F3 MINOR call-site
enumeration corrected (§3 — choke point itself verified), F4 MINOR
no-mirror textual-literal residual disclosed (§3), F5 MINOR
remaining-mirrors arm covered-by-construction rationale documented
(§3). Verdict after fold: matrix closed, enumerable residuals
disclosed. Confidence 0.86 → 0.88. Plan review round 2
(REVIEW_217_plan_02): F1 MAJOR — round-1 cell 10's repeat-occurrence
fixture is UNREACHABLE by the gate (javac's duplicate-annotation error
drops both same-type mirrors; the prior RED was a textual re-guess, not
a sentinel render) → reworked to distinct annotation types
(`@Qualifier("c") @Named(MISSING)`), re-measured `[Qualifier:c,
Named:<error>]`; F2 MINOR — cell 10 rationale corrected; F3 MINOR —
Quarkus parameterization pinned (cell 11: the guarded=false/cdi arm
plus the Named-enrichment unreachability); F5 INFO — RED commit content
tightened (test file only). Round 2 also statically verified cell 2's
GREEN end-to-end UNRESOLVED trace, cell 3/9 identity spellings, and
that no existing suite test pins a fabricated golden (ErrorBean/
CleanErrorBean in JavacValuesMirrorAnswerTest newly acquire
qualifierAbstention at GREEN but assert only values arms). F3 MINOR — Quarkus cell 11 may instead be recorded as a framework-agnostic disposition; it was implemented (round 2 F3 disposition choice). Round 3
(REVIEW_217_plan_03, convergence round): 9-measured-RED re-run
reproduced exactly, cell 10 gate-reachable `[Qualifier:c, Named:<error>]`,
cell 11 `[Named:<error>]`, enrichment-unreachability pin verified sound
(exact-"Named:"-equality trigger), imports/helpers all used, RED
commit content re-verified (test file only, all else committed), all
three issue acceptance criteria covered cell-by-cell. NO NEW
ADDRESSABLE FINDINGS — PLAN-SOUND. Confidence 0.88, converged after 3
plan-review rounds. INFO noted: §3 cited line numbers drift across
commits (67/307-311 vs 68/308-312); the enumeration is correct. PR opened against #217, CI +
`@coderabbitai full review` monitored, findings dispositioned before
merge request.

## 6. Confidence score

**0.86** — the leak is probe-real on five cells; the fix rides one
choke point shared by all arms; the decline/evidence/matching machinery
is landed and already pinned by JavacQualifierDeclineAuthorityTest; the
one design risk (whole-site vs per-occurrence decline) matches the
seam's existing single-verdict contract and the values-seam precedent.
Risk traded away: latent suite cells that pin today's fabricated
families as goldens would surface at RED/GREEN gates — measured at the
gates, not assumed.
