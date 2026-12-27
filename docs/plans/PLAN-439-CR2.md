# PLAN-439-CR2 — the retry: the sentinel-drop class in ONE round (rule 9, owner-ruled)

The plan v2, superseding the reverted CR1 plans by design. The lessons
are structural, not incremental: the v1 round accreted five review
generations because each fix was designed per-FINDING; v2 designs
per-SHAPE-LATTICE, with every lattice cell probed BEFORE any GREEN
lands (all probes already run and receipted under the pinned Temurin
17.0.21.1 — the retry re-verifies, it does not re-derive).

## 0. The shape lattice (the design's spine)

| # | Shape | Example | Gate behavior (designed, not discovered) |
|---|---|---|---|
| 1 | multi-segment keyword | `import other.int.Path;` | single-shaped sentinel: veto/abstain (errorSentinel() && !static star && slice-dotted) |
| 2 | one-segment | `import Base;` | cell 11's REGISTERED residual — NO gate (the pin's receipt) |
| 3 | keyword-dot star | `import static.other.*;` | never vetoes (k202c's receipt); matches neither arm |
| 4 | holder-spelled star | `import static other.int.*;` | the textual arm retains → supplies (open-world residual) |
| 5 | folded (any escape) | `other.i\u0069nt.*`, `other\u002eint\u002ePath` | the foldedSentinel predicate (any escape gates, conservative): marker/veto/abstain — NEVER textual-reliant |
| 6 | zero-length slice | (probed unreachable) | excluded; receipted via the 15-shape probe set |
| 7 | EOF/missing-semi | `import p.Holder` | the slice distinguisher's fail-closed boundary rule |

PRECEDENCE RULE (r1 finding 1): row 5 SUBSUMES the row-3 exclusion
at the VETO sites (an escaped-star sentinel over-vetoes — decline-
safe, receipted; k202c's fixture is unescaped so the pin holds) and
MUST ALSO subsume the supply direction at the SUPPLIER sites (any
folded sentinel supplies — over-abstention, the safe direction; the
under-supply direction is the false-DEFINITE class and is closed by
construction). The star predicate is BOUNDARY-ROBUST: after
whitespace-strip it accepts BOTH `.*;` and the missing-semi `.*`
tail (the EOF-star shape probed). Probes added to §3: escaped-star-inside
(`p.int.\u002a;`), escape-OUTSIDE-star (`import static \u0073tatic.other.*;` —
the both-true shape: starRobust wins at the veto/marker, foldedSentinel
at the suppliers, the direct errorSentinel at the decline), missing-semi-star
(`import static p.Holder.*` EOF — at BOTH the veto sites (starRobust) and
the SUPPLIERS (unterminatedStar — the r3 residual: no escape, no
semicolon, the only shape neither arm caught; the under-supply was the
false-DEFINITE class)), — each pairwise with the veto and the supply
sites.

DESIGN RULES (from the RCA):
- Every veto/abstention predicate carries the FULL conjunct set at
  design time: errorSentinel() && shape-checks — the v1 round's
  missing-conjunct class cannot recur by construction.
- No union whose retain arm is textual covers shape 5: folded shapes
  gate through the FACTS arm's slice predicates only.
- The pins are probers: k202c (shape 3) and cell 11 (shape 2) are
  read BEFORE routing around them; they are not amended.

## 1. The fixes (one batch, the six findings + the designed-in edges)

1.1 CR#2: the ImportFact extend (start/end) + the slice distinguisher
(confirmed-correct: a6eee32a's content, re-verified).
1.2 CR#3: position coverage (collectImportTokenPositions; one-
directional; sentinel spans cover) — confirmed-correct: fff97758.
1.3 The ROOT unions (importedNames/onDemandImportPackages): facts ∪
textual on incomplete-coverage OR sentinel-present — confirmed-correct:
14ff3457, with the pin amendment receipted.
1.4 The DIRECT-ADMIT unions INCLUDING the incomplete-lane arm (the
v1 round's discovered gap, now designed-in): the facts-arm predicate
extracted per site, consulted over the covered list OR the raw index
list (uncoveredIndexImports) when coverage failed, OR'd with the
textual retain on sentinel-present. Sites: staticForName,
staticProxy, queryPackageImported (ONLY the incomplete-lane arm —
the sentinel-retain arm is DEAD, subsumed by the decline gate at
queryAnnotated; the v1 ensemble flagged its reintroduction),
ConfigurationLayer, TL05, FMS.
1.5 The shape-scoped sentinel vetoes with the FULL conjunct set:
MintArbitration's shadow veto (single-static-shaped: lattice 1+5),
the WBR single-type abstention at the adjudication + the three
Universe gates (single-type-shaped: lattice 1+5, the dot-or-folded
requirement), the suppliers' folded-on-demand retains (lattice 5),
the prefix view's folded-sentinel marker — CONJUNCT DELTA over the
v1 content (r1 finding 2): the marker fires on
`!onDemandShapedSentinel && (sliceContainsDot || foldedSentinel)`
(the v1 marker lacked the foldedSentinel disjunct — the folded-DOT
static sentinel escaped it and the canonical proved; the delta is
DESIGNED, the v1 content is not inherited wholesale).
1.6 CR#4's folded hole: the sentinel-decline at queryAnnotated (the
bot's option (a)) — confirmed-correct: 52b557de.
1.7 CR#5's boolean no-reason UNPROVABLE (the owner-gated reason
choice stands) + CR#6's unconditional prefix-view union.

## 1b. The per-site conjunct table (designed, r1 finding 5)

| Site | Predicate (full conjunct set) |
|---|---|
| MintArbitration shadow veto | staticImport && errorSentinel && !starRobust(slice) — NO dot conjunct (a one-segment STATIC sentinel vetoes; row 2 scoped per site) |
| WBR single-type abstention (adjudication + 3 Universe gates) | errorSentinel && !staticImport && !starRobust(slice) && (sliceContainsDot \|\| foldedSentinel) |
| Prefix-view marker | staticImport && errorSentinel && !starRobust(slice) && (sliceContainsDot \|\| foldedSentinel) |
| Suppliers retains (both) | errorSentinel && (foldedSentinel \|\| unterminatedStar) — the precedence rule; unterminatedStar = staticImport && the stripped slice endsWith ".*" WITHOUT a semicolon (the missing-semi star: no escape, no textual match — the under-supply residual CLOSED; the k202c keyword-dot shape ends ';' and stays excluded) \|\| (!foldedSentinel && !unterminatedStar && the textual arm's retains) |
| Root unions | incomplete-coverage \|\| anyMatch(errorSentinel) — the lane condition |
| Direct admits | factsArm(covered \|\| raw) \|\| (importSentinelPresent && textual) — the raw lane only. The !foldedSentinelPresent conjunct was REMOVED (the final ensemble's 1-run HIGH: the file-level conjunct blocked the textual retain for UNFOLDED shadows whenever any folded sentinel existed in the file; the by-construction argument stands — the regex cannot match a folded shape, the conjunct was unnecessary AND harmful). Receipt: defensive conjuncts against impossible states cause bugs; probe the by-construction argument before complying with a review demand |
| queryAnnotated decline | importSentinelPresent = anyMatch(errorSentinel) over the facts DIRECTLY (never the marker — the both-true folded star is starRobust-suppressed at the marker but still trips the decline here), AFTER the explicit-import gate |
| starRobust(slice) | whitespace-strip → endsWith(".*;") \|\| endsWith(".*") — the boundary-robust star |

## 2. The RED set (designed-in, not accreted)

The v1 cells (all re-verified: the boundary 9-cell set, the
balanced-shortfall pair, the malformed-retain cells, the k202d pair,
the four WBR cells, the universe-rung cell) PLUS the v1 round's
discovered gaps: the k202d positive controls (the pins-nothing
class), the folded-marker fixture (the chain-pinning cell asserting
the REASON, not just the verdict), the folded-on-demand retain cells,
the incomplete-lane cells (the raw-index union at the direct admits),
AND the r1-finding-10 set: the errorSentinel-conjunct regression cell
(a WELL-FORMED single-static beside an unrelated sentinel must NOT
veto — the v1 ensemble's 4/4 HIGH, never pinned), folded-dot-at-the-
kind-consult, folded-star, and missing-semi-star pairwise cells.

## 3. Probes (all run; re-verified at retry head)

The 15-shape boundary set, the folded-dot/folded-identifier probes,
the k202c/cell-11 pin probes, the dynamicSource masking fact, the
zero-length/NOPOS unreachability receipts. No probe by inspection.

## 4. Sequencing

RED (one commit, all cells) → GREEN by LATTICE FAMILY (never per
finding; r1 finding 6): (A) the ImportFact extend + the slice
predicates (starRobust, foldedSentinel) + the root unions; (B) the
single-shaped gates (the shadow veto, the single-type abstentions,
the marker — the conjunct table's rows); (C) the star/on-demand
retains + the direct admits' incomplete-lane unions — each family
with its matching RED slice, mutation-verified BEFORE its commit →
Cell→family map: a pairwise cell follows its SITE's family (B for the
veto sites, C for the supplier/direct-admit sites); the starRobust-shape
cells (escaped-star, missing-semi-star, both-true) belong to A (the
predicate family) with their site-behavior assertions landing in B/C's
runs. →
REFACTOR (the extractions: the shared importSentinelPresent gate, the
per-site facts-arm helpers, the union combines) → EVIDENCE: the three
gates at the head + saga-detector zero + the CONCURRENT ensemble exit
(ensemble-concurrent.sh — the plugin's runner; the serial marathon's
failure class is retired) → the six inline replies (requirement →
code location → probe result → pushed hash, ≥65s apart, no thread
resolution without authorization). Dispositions to
docs/resolutions/; the receipts to the methodology session for the
shared channel.

## 4b. The verification disciplines (r1 finding 4 — the RCA's
lesson 4, now standing)

Mutation-verify BEFORE every commit; never checkout-restore
uncommitted production work (stash or python-restore). Zero-length
slices: the conservative-VETO semantics (the v1 helper's contract —
a row-6 slice classifies single-shaped, never excluded). Remote
(helios08) verification for any run interrupted locally.

## 5a. Coverage map (results filled at push)

| Requirement | Location | Probe/evidence | Observed |
|---|---|---|---|
| Each lattice row 1-7 | the conjunct table's sites | the pairwise RED cells | |
| CR#1-#6 (the six findings) | §1.1-1.7 | the re-verified v1 cells + the r1-10 set | |
| The star robustness | starRobust | escaped-star, missing-semi-star, folded-star probes | |
| The conjunct completeness | every veto site | the regression cell | |
| The producers | the probe set §3 | the pinned-JDK receipts | |

## 5. Owner gates

CR#5's reason choice (stands as ruled). The pin amendments (k202c and
cell 11 are NOT amended). Any GREEN-phase misfit escalates before new
helpers. The 12-round ceiling: this retry is round 2 of the reverted
round's budget.
