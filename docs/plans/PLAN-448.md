# PLAN-448 — S2a-2: never-admitted entry accessors

Spec of record: issue #448 (the bounded DD — problem, inventory, refuted
alternative, two-accessor design, check-cell spec, acceptance criteria).
This plan is sequencing plus anchors only; nothing here overrides the issue.

Base tree: `s2a-428-sealed-admission` @ `a8c1b864` (GREEN_10, already
rebased onto origin/main @ `a2786c07`). The issue's inventory anchors were
re-verified against this tree; method names are the stable anchors.

## Probe receipts (re-derived under pinned 17.0.21.1+2, ExtProbe448 driver)

- P1 `class C implements int {}` — parseErrorsInHeader=0; the entry reads
  `spelling=<>, extractable=false, wildcardPresent=false,
  arrayPresent=false` (the classpath shape); javac attribution:
  "unexpected type / required: class / found: int". This is the
  PRESENCE-class counterexample: raw non-empty while every flag is clean.
- P2 `class C implements I[], J {}` — array entry `spelling=<>,
  extractable=false, wildcardPresent=false, arrayPresent=true`; javac
  "unexpected type / found: I[]".
- P3 `class C implements I<?>, J {}` — wildcard entry `extractable=true,
  wildcardPresent=true` — arrays are excluded by extractability alone;
  wildcards are NOT, which is what makes `admissibleEntries`'
  `!wildcardPresent` conjunct load-bearing.
- P4 `sealed class Top permits Child[] {}` — parse error (header errors=1).
- P5 `sealed interface I permits A<?> {}` — parse error (header errors=1).
- P6 `class Sib extends Base[] implements SI {}` — parseErrorsInHeader=0;
  extendsEntries carries the array entry (`arrayPresent=true`,
  extractable=false), implementsEntries carries SI clean; javac
  "unexpected type / required: class / found: Base[]" — the
  behavior-change (a) shape: attribution-rejected extends beside a clean
  implements.
- P8 `class C implements I<?>, J {}` (the mixed-clause order-dependency
  receipt, plan-review finding 1): the admissible list is `[J]`
  (NON-empty), so `presentButEmptyImplementsEitherLane` stays silent and
  ONLY the MARK gate (`implementsWildcardPresent`, consulted FIRST in
  `prefixClauseShapeRejects`) rejects — the gate order is load-bearing
  post-reroute, and removing the MARK gate as "redundant with
  admissibleEntries" silently clears the shape. The existing cell
  `qualifiedWildcardImplementsWithSiblingRetains` (r6a,
  `implements Good, p.G<?>`) pins this end-to-end and must stay green.

## Site inventory at this tree (grep-verified; 27 invocation lines)

MARK (12 lines / 7 functions) — routed through `anyNeverAdmitted`:
`factsExtendsClause` (WBS :1936-:1939), `extendsClauseOfFacts`
(WBU :1761/:1763), `implementsWildcardPresent` (WBS :2014),
`occurrenceHasSealedSuperinterface` pre-gate (WBU :2626),
`siblingClauseNeverAdmitted` (WBU :2863), `backEdgeNames`
(WBU :4552/:4553), `implementsTargetPreGateRejects` (WBU :6024/:6025 —
stays KIND-PAIRED per the issue's receipt).

EXCLUDE (12 lines / 7 functions) — routed through `admissibleEntries`:
`factsImplementsNames` (WBS :1988), the occurrence names filter
(WBU :2632-:2640, same method as the MARK pre-gate), `siblingClauseKindsClean`
(WBU :2916), `matchedClauseToken` (WBU :3050/:3051),
`interfaceNamingOfEntries` (WBU :3221), `classNamingOfEntries`
(WBU :3238/:3242/:3246/:3251 — extendsEntries in both kind arms),
`kindPairedEntries` (WBU :3913/:3915).

Counting (plan-review finding 6): 13 DISTINCT rerouted functions
(`occurrenceHasSealedSuperinterface` carries one MARK and one EXCLUDE
reroute in one body) + 3 PRESENCE = the issue's 16. RED at the unrouted
tree names those 13.

Per-site identity note for `factsImplementsNames` (plan-review finding 1
— the ONE reroute that adds a conjunct; the issue's "every current
filter is exactly this conjunct pair" is false at this site, where the
filter is extractable-only): a wildcard entry's clean spelling IS in the
returned list today. The reroute is behavior-identical because
`hierarchyEdgesValid` is the only caller and every `implementsList`
consumer sits behind `prefixClauseShapeRejects`'s short-circuit, where
`implementsWildcardPresent` fires FIRST (:1843-:1848) and returns FALSE
before `presentButEmptyImplementsEitherLane`, the @interface arm, and
the sealed-admission loops (:1755/:1783) can consume the list — masked
end-to-end, verified by the plan review. The masking makes the
implementsWildcardPresent-before-presentButEmpty ORDER load-bearing for
the mixed clause (P8); `qualifiedWildcardImplementsWithSiblingRetains`
pins it and must stay green.

PRESENCE (3 lines / 3 functions) — stay RAW with the polarity comment
naming the P1 counterexample: `inheritedChainSupplies` empty-member arm
(WBS :1515-:1516), `deeperHierarchyAbstains` (WBU :628-:629),
`presentButEmptyImplementsEitherLane` (WBS :1812-:1813).

Retained raw presence reads in MARK functions (the issue's NOTE; in scope
for co-occurrence, not exclusion): the `implementsClause` flag and
`!entries.isEmpty()` in `factsExtendsClause`; `ext.isEmpty()` /
`!impl.isEmpty()` in `extendsClauseOfFacts`.

List-receiver helpers whose internal `extractable && !wildcardPresent`
conjuncts become dead once every caller passes admissible lists:
`entriesName` (WBU :3268), `entriesContainSpelling` (WBU :3282),
`matchedEntrySpelling` (WBU :3939). `entriesNameSpellings` (WBU :3924)
is a pure delegate (`return matchedEntrySpelling(entries, spellings) !=
null`) with no conjuncts of its own — nothing to remove there, noted so
a later reviewer does not re-flag the omission. All the others' callers
are EXCLUDE reroutes (grep-verified: entriesName ← the two naming
functions only; entriesContainSpelling ← entriesName only;
matchedEntrySpelling ← matchedClauseToken and entriesNameSpellings ←
kindPairedEntries). The dead conjuncts are REMOVED (no dead logic before
push) and the helpers' javadoc states the input contract; the check cell
guards the routing at every `implementsEntries()`/`extendsEntries()`
invocation site.

## Stale-prose list (plan-review finding 3 — enumerated, not blanket)

- `siblingClauseNeverAdmitted` javadoc (WBU :2847-:2855): "the
  implements entries — the javac representation fact" and
  "kind-paired" both become false when the gate gains the extends lane —
  rewritten to BOTH-lanes with the classNamingOfEntries both-arms
  receipt.
- `everyNamingSiblingAdmits` inline comment (WBU :2794-:2798):
  "kind-paired clause" — same rewrite.
- `factsImplementsNames` javadoc (WBS :1976-:1980): currently claims
  never-admitted entries are dropped from the names — FALSE today (the
  filter is extractable-only), TRUE after the reroute. Keep the claim,
  now made true by `admissibleEntries`; do not "fix" it away.
- `factsExtendsClause` javadoc (WBS :1921-:1932) and its inline #399
  block; `implementsWildcardPresent` javadoc (WBS :1999-:2008);
  `extendsClauseOfFacts` inline block (WBU :1770-:1775);
  `backEdgeNames` inline block (WBU :4555-:4563);
  `implementsTargetPreGateRejects` javadoc (WBU :5999-:6014 — the
  kind-paired receipt sentence stays);
  `siblingClauseKindsClean` inline #399 comment (WBU :2918-:2919);
  the occurrence pre-gate + names-filter comments (WBU :2621-:2638);
  `matchedEntrySpelling`/`entriesName`/`entriesContainSpelling`
  javadocs (input contract).


## Sequencing (TDD)

1. RED_01 — two cells, run and observed red:
   - `NeverAdmittedEntryRoutingTest` (NEW, parse-lane JavacTask cell): the
     same-method co-occurrence rule over `src/main/java` outside
     `PermitsAstIndex.java`; explicit allowlist = the three PRESENCE
     functions keyed (file#method); fail-closed scan visibility (repo-root
     CWD guard, parse-diagnostic guard, non-empty file set including WBU
     and WBS, allowlist rows must each match an observed raw-reading
     method). Parse-ONLY (`task.parse()`, NEVER `task.analyze()` — the
     PermitsAstIndex.parseUnit discipline, not the
     JavacSourceSymbolResolver resolve shape whose analyze() would flood
     attribution errors; plan-review finding 4); the diagnostic guard
     fails only on parse-phase errors. Enforcement holes closed
     (plan-review finding 2): a raw read with NO enclosing MethodTree
     (field/instance initializer) is a VIOLATION, not out-of-scope;
     `MemberReferenceTree`s (`TypeFacts::implementsEntries`) are visited
     and treated as raw reads; an allowlist row whose method name
     resolves to MORE THAN ONE method in its file fails the cell
     (overload blindness, finding 7). The cell javadoc states its
     granularity limit: a raw read inside a lambda or anonymous-class
     method passes on the strength of an accessor call in the enclosing
     body (finding 8) — method-granularity is the receipted design.
     RED: the 13 rerouted functions read raw with no accessor.
   - `sameFilePermitsOmittedExtendsArraySiblingRetains` (NEW cell in
     `WildcardOnDemandSupplierRungTest`, beside the implements-lane twin
     `sameFilePermitsOmittedArraySiblingRetains`): sealed SI permits
     omitted + `non-sealed class C implements SI` + `non-sealed class Sib
     extends Base[] implements SI` + `class Base`. The sibling must be
     MODIFIER-CLEAN for discrimination — a plain Sib rejects via the
     modifier gate already (named in the cell javadoc). RED: the
     implements-only pre-check misses the extends array and the sweep
     admits C (gate-by-gate trace receipted by the plan review).
2. GREEN_01 — `PermitsAstIndex.anyNeverAdmitted` +
   `PermitsAstIndex.admissibleEntries`; the 13-function reroute; the
   sibling pre-check gains the extendsEntries lane (receipted behavior
   change (a)); polarity comments at the 3 PRESENCE sites; helper dead
   conjuncts removed; the stale-prose list above applied. Behavior-
   identical for everything else: full suite green, with
   `qualifiedWildcardImplementsWithSiblingRetains` the mixed-clause
   order-dependency pin.
3. REFACTOR — examined-and-cleared (Form B) or extraction (Form A) over
   the batch-grown methods; suite green between commits.
4. EVIDENCE — `make adapter-test`, `make java-lint` (baseline re-derivation
   if PermitsAstIndex's GodClass row moves), `make adapter-coverage`;
   check-cell discriminator probes (scratch raw consumer flips it;
   accessor-call removal flips it; a scratch raw read in a field
   initializer flips it; a scratch `TypeFacts::implementsEntries`
   member reference flips it — finding 2's probes run empirically).

## Sibling sweep (the (b) discipline, closed here)

Every one-list consult was audited against its full input domain:
`implementsWildcardPresent` implements-only (the extends half owns its
kind-paired gate via `factsExtendsClause`); `siblingClauseKindsClean`
implements-only (the never-admitted pre-check ahead of it now covers both
lists); `occurrenceHasSealedSuperinterface` implements-only
(kind-guarded; the occurrence's extends lane is `extendsClauseOfFacts`'s
(WBU, via `extendsClauseOfDeclaration` — plan-review finding 5's
attribution fix), NOT `factsExtendsClause`'s which reads the prefix in
`hierarchyEdgesValid` — both flows' both lanes are gated);
`implementsTargetPreGateRejects` kind-paired per the issue receipt;
`backEdgeNames`/`kindPairedEntries` kind-paired by construction. Only
`siblingClauseNeverAdmitted` gains a lane — matching the issue's
"nothing else".

## Out of scope (issue boundary)

Full semantic unification (refuted); S2b-1/-2/-3 hunks; the
textual-fallback lane's registered residuals; the D19/D20 family (#431);
renaming/deleting any #428 gate.

## Registered residuals (round-discovered, in-slice receipts)

- ARGUMENT-LEVEL illegal type shapes (probe P10): `class Sib extends
  G<int>` — parse-clean, attribution-rejected ("unexpected type /
  required: reference / found: int"), the entry extractable with
  NEITHER flag, admissible by name. The #399 sweep's detection-kind
  boundary (wildcard|array) is entry-level by spec; the
  argument-level shapes are a fail-open residual of that scoping,
  receipted at the accessor and the routing cell (follow-up candidate
  for the owner; NOT widened in this slice — the issue's spec of
  record pins the two-kind scan).
- PARAMETERIZED-QUALIFIER shapes without a first-level wildcard
  (probes P12-B/C): `G<String>.H`, `G<L<?>>.H` — javac-rejected
  ("cannot select a static class from a parameterized type"),
  parse-clean, no wildcard the scan reaches — same registered class
  as the argument-level shapes. Includes the argument-position variant
  `Wrap<p.Outer<?>.Inner>` with a STATIC Inner (probe P18b).
- THE QUALIFIER-WILDCARD OVER-REJECT (probes P16b/P16c, ensemble
  2/4-corroborated): a NON-STATIC inner class selected within its
  enclosing context (`class Outer<T> { class Inner {} class Inner2
  extends Outer<?>.Inner {} }`) is LEGAL Java yet flagged — the
  parse-level scan is blind to the target's staticness. Retain, the
  safe direction; never a false DEFINITE. Receipted at
  containsWildcard's javadoc and pinned by the premise cell.
- The WBU baseline rows' pre-existing WMC/CC label mixing (the
  811/829 entries) and the duplicated round-10 entries — #428-loop
  residue on the parent branch, carried verbatim.
