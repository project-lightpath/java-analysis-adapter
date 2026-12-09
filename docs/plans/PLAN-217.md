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
  of all six call sites — bean class-level block, constructor
  annotations, constructor parameters (aggregated), field
  injectionQualifiers, method injectionQualifiers — plus both internal
  render arms (occurrence-paired `mirrorCanReplace`, and the
  remaining-mirrors pure-index-correction loop).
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
| 7 | sentinelFlagOffKeepsTheTextualGolden — P1 flag-off: textual `Qualifier:MISSING` survives, NO abstention constructed | GREEN (disclosed) | opt-out golden (#66 convention, RESOLUTION-202 findings-2 precedent) |
| 8 | plainQualifierSiteIsUnchangedFlagOn — `@Qualifier("c")` parameter: `Qualifier:c`, no abstention | GREEN (disclosed) | no-decline control (boundary guard) |

Expected RED set: cells 1–6 fail (measured asserts on the fabricated
families), cells 7–8 green-at-RED (disclosed guards). RED commit holds
tests + plan only, zero production changes.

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
reports no new addressable findings. PR opened against #217, CI +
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
