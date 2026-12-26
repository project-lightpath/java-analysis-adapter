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
staticProxy, queryPackageImported, ConfigurationLayer, TL05, FMS.
1.5 The shape-scoped sentinel vetoes with the FULL conjunct set:
MintArbitration's shadow veto (single-static-shaped: lattice 1+5),
the WBR single-type abstention at the adjudication + the three
Universe gates (single-type-shaped: lattice 1+5, the dot-or-folded
requirement), the suppliers' folded-on-demand retains (lattice 5),
the prefix view's folded-sentinel marker (lattice 1+5) —
confirmed-correct: 6e6f5f04/1ed41902/06891525/8777a37e's content,
re-verified as one design.
1.6 CR#4's folded hole: the sentinel-decline at queryAnnotated (the
bot's option (a)) — confirmed-correct: 52b557de.
1.7 CR#5's boolean no-reason UNPROVABLE (the owner-gated reason
choice stands) + CR#6's unconditional prefix-view union.

## 2. The RED set (designed-in, not accreted)

The v1 cells (all re-verified: the boundary 9-cell set, the
balanced-shortfall pair, the malformed-retain cells, the k202d pair,
the four WBR cells, the universe-rung cell) PLUS the v1 round's
discovered gaps: the k202d positive controls (the pins-nothing
class), the folded-marker fixture (the chain-pinning cell asserting
the REASON, not just the verdict), the folded-on-demand retain cells,
the incomplete-lane cells (the raw-index union at the direct admits).

## 3. Probes (all run; re-verified at retry head)

The 15-shape boundary set, the folded-dot/folded-identifier probes,
the k202c/cell-11 pin probes, the dynamicSource masking fact, the
zero-length/NOPOS unreachability receipts. No probe by inspection.

## 4. Sequencing

RED (one commit, all cells) → GREEN (one batch, the fixes above) →
REFACTOR (the extractions: the shared importSentinelPresent gate, the
per-site facts-arm helpers, the union combines) → EVIDENCE: the three
gates at the head + saga-detector zero + the CONCURRENT ensemble exit
(ensemble-concurrent.sh — the plugin's runner; the serial marathon's
failure class is retired) → the six inline replies (requirement →
code location → probe result → pushed hash, ≥65s apart, no thread
resolution without authorization). Dispositions to
docs/resolutions/; the receipts to the methodology session for the
shared channel.

## 5. Owner gates

CR#5's reason choice (stands as ruled). The pin amendments (k202c and
cell 11 are NOT amended). Any GREEN-phase misfit escalates before new
helpers. The 12-round ceiling: this retry is round 2 of the reverted
round's budget.
