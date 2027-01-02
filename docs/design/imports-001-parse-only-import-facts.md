# The Parse-Only Import-Facts Lane (#417)

Status: DRAFT (derived → adversarially reviewed → posted for owner
ratification per conventions-001; the six-round plan-loop receipts
and the pinned-JDK probe battery are the derivation corpus)
Deciders: @jordigilh
References: issue #417 (commissioning), #403 (the revoked import-line
exemption), #354/#302/DD-001 (the javac-first line), DD-002 (the
fallback-lane decline contract), mirror-001 (the compiled-state
consult — the layer this lane composes with), mirror-002 (the
flag-off face), conventions-001/conventions-002, the frozen reference
tree `split-s2b @ 2232bdbe` (the specification — behaviors, fixture
shapes, assertion targets, never a cherry-pick source), the pinned
Temurin 17.0.21.1+2 scratch probe battery (raw-render receipts), the
#425 cross-slice ack (zero direct matcher calls; zero divergence
shapes in its cells), AGENTS.md's parser-selection ruling

## Changelog

- rev 1 (2027-01-01): the initial draft, DD-first (conventions-001
  rev 8). Corpus: the commissioning issue's contract, the frozen
  reference tree's behaviors, the pinned Temurin 17.0.21.1+2 probe
  battery (raw-render receipts), and the landed mirror/DD-002
  contracts this lane composes with.
- rev 2 (2027-01-01): the review round's amendment — the frozen
  view preserves BOTH dimensions (null gate and sentinel
  attribution); the boundary rule's newly-marked sentinels read as
  clean to the escape readers, closing the admit-direction flip the
  territory extension would otherwise open; the paired acceptance
  row added.

## Context

The adapter's import facts are extracted twice. The parse-only
`JavacTask.parse()` index (`PermitsAstIndex.ImportFact` — static
flag, tree-rendered qualified name, structural on-demand, error
sentinel, spans) is the PRIMARY lane at every import consumer, under
a fail-closed coverage census (every masked-source `import` token
must fall in a fact span — javac recovery-drop protection). The
TEXTUAL arms survive as two fallback kinds: a degradation lane
(parse-failed, implicitClass, or permits-containment-failed units —
the pre-javac regex matchers serve byte-identically) and a union
lane (a sentinel present, or coverage failed with the index used —
textual malformed retains union the index's folded admits).

Around this lane sit three corpus layers: the mirror's compiled-state
consult (mirror-001) declines admits wholesale on COMPILED_ERRORS and
skips the malformed-import guard family on COMPILED_CLEAN — that
skip-set is moot exactly when the parse layer's facts are complete;
DD-002 rules that blindness declines on every lane the index cannot
attribute; and the commissioning issue (#417, absorbing #403)
revokes the import-line exemption to the AGENTS parser-selection
ruling — this design's landing carries the AGENTS.md amendment that
makes the revocation textual (the exemption sentence today still
excludes import lines).

On a covered, sentinel-free unit the parse lane is already
byte-authoritative; the whole behavioral surface of this design is
the fallback classes and the sentinel lane.

## Terminology

- **Import fact** — one `ImportTree`'s parse-level truth: static
  flag, tree-rendered qualified name (empty when sentinel-marked),
  structural on-demand flag, error-sentinel flag, source span.
- **Covered facts** — the unit's fact list iff every masked-source
  `import` token falls inside some fact span; javac's recovery can
  swallow an import line whole (no tree, no sentinel), and the
  census is the one-directional backstop: a shortfall degrades,
  never mints.
- **The unreliable channel** — the unit-level predicate
  `importFactsUnreliable(file)`: the parse produced no usable trees
  (parseFailed), or coverage failed. On such a unit the fact list is
  incomplete or empty and NO emptiness read is proof.
- **Sentinel** — an import fact whose tree or span carries a parse
  error (an error-named segment, an in-span error diagnostic, or an
  empty render). The unit's facts remain COMPLETE (coverage holds)
  but one import is provably malformed.
- **Degradation lane / union lane** — the two textual fallback kinds
  this design retires (Context).
- **Emptiness-as-proof arm** — a consumer read of
  `isEmpty()`/`size()` whose ABSENCE answer admits or mints.
- **Positive-membership arm** — a consumer admit grounded on a clean
  fact's PRESENCE.
- **The escape views** — `unicodeEscapePresent` (the blanket
  detector) and `unicodeEscapeOutsideImports` (the facts-gated,
  import-territory view).
- **The frozen view** — `importFactsForEscapeView`: the pre-design
  facts input on BOTH dimensions — the null semantics (null unless
  the permits authority was used AND coverage held) and the
  pre-design error-sentinel attribution (the boundary rule's
  newly-marked sentinels read as clean) — consumed ONLY by the
  facts-gated escape view (`unicodeEscapeOutsideImports`) and the
  escape-resolution consult's facts-authoritative gate.
- **Slice-lexical derivation** — a bounded lexical read over a
  tree-delimited, sentinel-marked source span: the parse does the
  SYNTAX, the slice derives VOCABULARY.

## The design

### 1. The lane's own authority

Import facts serve from the parse unconditionally: the permits
authority record carries the parse's import facts and its
parse-failed flag at every construction site, so the import lane
never inherits the permits authority's fallback gates. implicitClass
and permits-containment-failed units keep their javac-exact import
facts (the parse runs for every unit; compact-unit imports parse
exactly on both JDK lanes); a parse-failed unit's facts are empty by
construction. The coverage census moves to the import lane and runs
for every unit it serves.

### 2. The channel and the retirement

`importFactsUnreliable(file)` (the Terminology predicate) replaces
`facts == null` as the degradation signal. The degradation and union
lanes DIE: no textual import-line matcher remains in the family
(extraction, malformed-entry, terminated/unterminated guards,
single-static probes, on-demand probes, line-anchored gate regexes,
exact-text membership checks). The ONE surviving textual site is the
coverage census itself, owner-receipted: one-directional (folded
spellings count no token), decline-only (a shortfall degrades to the
consumer declines, never mints), and the lane-stable backstop for
recovery-drops whose error positions are NOPOS on the 17-lane JVM.

### 3. The consumer contract — two guard classes

At every consumer that MINTS or ADMITS on an import-fact read, the
guarded predicate answers the arm's decline/absent direction:

- **Emptiness-as-proof / count-mint arms** guard on
  `importFactsUnreliable(file) || importSentinelPresent(file)`:
  the pre-design union lane kept those reads non-empty on
  sentinel-bearing or coverage-failed units, so the guard reproduces
  that observable decline exactly for the count-mint arms and safely
  over-declines for the membership arms (DD-002's blindness rule).
  On a reliable, sentinel-free unit the emptiness read stays proof.
- **Positive-membership arms** guard on
  `importFactsUnreliable(file)` only: a malformed sibling line does
  not exist for javac and cannot unseat a clean import; sentinel
  shapes stay per-consumer filtered exactly as the facts arms do.

The guard classes apply at the arm heads of these consumers
(revision-independent; the line-cited placements are the plan's
sweep inventory, re-derived at implementation time):

| Consumer family | Guard class | Guarded answer |
|---|---|---|
| The CDI producer import decisions (explicit/wildcard tri-state) | both | the refusal tri-state |
| The arbiter's channel consult (`unparsedImportMentions`) and its value-lane static-shadow consult | channel / membership | veto / vacuous |
| The wildcard-bound ladder entry (the entry abstention) | entry | UNPROVABLE with the derived reasons |
| The ladder's rung-head count-mints and hitOf mints | count-mint | abstain before the mint |
| The emptiness-as-proof consult arms (qualified-canonical root shadow, java.lang.String resolution, canonical ambiguity) | emptiness | the decline direction (shadow/distrust/no-note) |
| The positive-membership admits (the canonical-import admit and its every caller, the ASW value lanes) | membership | no admit |
| The gated site probes (single-static String, static forName/proxy, on-demand package membership, dependency-classpath resolution) | membership | gate disarms / fragment reported |

The malformed-import guard family is replaced by the channel
consult: the parser-limit fail-closed (`unparsedImportMentions`)
becomes the channel predicate (unreliable ∥ sentinel), relevance-
free — an irrelevant malformed line vetoes wholesale, the
mirror-COMPILED_ERRORS precedent being equally wholesale. The
consult's signature, memo key, the arbiter's conjunct order, and the
skip-set gate are preserved at EVERY consult call site (the arbiter's
wildcard admit and the producer arm alike); the consult is
scanner-free (both inputs are file-only), so null-scanner tier-2
routing computes directly and fail-closes.

### 4. The stacking contract with the mirror

The parse layer and the mirror layer stack; neither subsumes the
other. The mirror's COMPILED_ERRORS wholesale decline and its
COMPILED_CLEAN skip-set compose ON TOP of this lane: a mirror-clean
verdict proves the parse's completeness (compile subsumes parse
coverage), so the skip-set stays sound; a mirror-absent deployment
(flag-off, buildFailed, unseen file) leaves the parse layer's
channel as the sole fail-closed, exactly the DD-002 degradation
contract. The mirror's own degradation channel (mirror-001) is
unaffected: it surfaces compile errors, this lane surfaces parse
unreliability through its consumer declines, and neither rides
`diagnostics()`.

### 5. The vocabulary derivation and its placement

The abstention-reason vocabulary (`malformed_static_import:<X>`,
`malformed_single_type_import:<X>`) derives SLICE-LEXICALLY from
sentinel facts, because the tree render cannot distinguish the
shapes the vocabulary must separate (the one-segment type import and
the punctuation-corrupted import render identically as
`<name>.<error>`-shaped strings). The rules, all reads on the RAW
slice text, all emissions deduplicated:

- non-static, non-on-demand sentinels: the slice is semicolon-
  terminated, dot-free, and contains exactly one identifier token
  with no other punctuation ⇒ emit
  `malformed_single_type_import:<identifier>`;
- static, non-on-demand sentinels: (a) semicolon-terminated,
  dot-free slice with exactly one identifier after the `static`
  keyword ⇒ emit `malformed_static_import:<identifier>`; (b) the
  keyword-dot slice — `static`, optional whitespace, `.`, then a
  dot-joined identifier chain to the terminator ⇒ emit
  `malformed_static_import:<chain>` with the chain
  whitespace-stripped. The rule reads the RAW slice, so a
  fold-spelled keyword emits nothing (the folded spelling is
  invisible textually; the shape rides the sentinel abstention).
  Every other shape emits nothing.

The derivation registers INSIDE the wildcard ladder's entry
abstention (the guard fires before the ladder's first import-fact
read, so a unit whose canonical on-demand import was dropped
abstains rather than falling through NOT_WILDCARD_BOUND): the entry
registers the derived reasons and `import_region_unreliable`, then
returns UNPROVABLE. The reasons are vocabulary atop an
already-abstaining ladder — they never carry the decline alone.

### 6. The boundary rule

An import fact's span attribute treats a parse error at the span's
end position, or one past it, as in-span whenever the slice does not
end with a semicolon. The end+1 position closes the
recovery-truncation window: javac truncates a tree at a mid-body
error, parking the error one past the span end while the render
stays clean and covered (the double-dot-terminated static import
renders its intact prefix) — a shape the retiring loose terminated
matcher vetoed. A semicolon-terminated slice never fires; the
counter-shapes (a terminated import followed by same-line garbage)
are decline-direction. The end+1 attribution is INVISIBLE to the
frozen escape view (§7): its newly-marked sentinels read as clean
there, so the boundary rule never changes an escape answer.

### 7. The frozen escape view

The escape readers — `unicodeEscapeOutsideImports` (through the
import-territory computation) and the escape-resolution consult's
facts-authoritative gate — keep BOTH pre-design dimensions of their
facts input, served by `importFactsForEscapeView` and by nothing
else:

1. **The null gate** — the pre-design null semantics (null unless
   the permits authority was used AND coverage held). The extraction
   lane's decoupling (implicitClass/containment-failed units gain
   facts) therefore never widens an escape answer through the null
   path.
2. **The sentinel attribution** — the escape readers see the
   PRE-DESIGN error-sentinel flag. The end+1 boundary rule (§6)
   newly marks truncated-recovery shapes as sentinels, and the
   territory computation extends a sentinel's span to the next
   same-line terminator — an escape inside that extension would
   flip from outside-imports to inside-imports and change the
   escape answer in the ADMIT direction (the DD-002 blindness
   class). The frozen view prevents the flip at its source: a
   sentinel the pre-design rule would not mark reads as CLEAN to
   the territory computation, so every escape answer is the
   pre-design answer for every unit. (Spans are rule-independent —
   the boundary rule changes only the sentinel flag.)

The 1a/1b escape cells and the consult's degradation lanes stay
byte-identical by construction on both dimensions. Unifying the
views is decision debt (Open questions), not this design.

## Non-goals

- The mint channel stays textual-authoritative (DD-001); only the
  import-line extraction moves to the tree.
- The escape guards' INPUTS and semantics (the blanket detector, the
  territory computation, the consult's decline lanes) — consumed,
  never rewired.
- The mirror's flag faces (mirror-002's byte-identity contract) —
  this lane is unflagged and composes with both faces.
- The well-formed count-mint residual (tracker #302) — this design
  closes only its malformed arm.

## Interfaces

The import lane exposes, signature-stable:

- `importFacts(file)` — the lane's facts, served UNCONDITIONALLY
  (empty on a parse-failed unit; the parse's incomplete list on a
  coverage-failed unit, with `importFactsUnreliable` owning the
  decline). NO null class survives on this accessor; the pre-design
  null semantics lives ONLY in `importFactsForEscapeView`;
- `importFactsUnreliable(file)` (new) and `importSentinelPresent(file)`
  — the channel predicates;
- `importFactsForEscapeView(file)` (new, package-private) — the
  frozen view on BOTH dimensions (the pre-design null semantics and
  the pre-design sentinel attribution — the boundary rule's
  newly-marked sentinels read as clean to the escape readers),
  consumed by the two escape readers only;
- `importedNames()`, `onDemandImportPackages()`, `hasOnDemandImport`
  — the name/package views (facts-only; sentinel-bearing units serve
  clean facts);
- `unparsedImportMentions`, `staticImportShadowsSimpleName` (+ value
  lane), `wellFormedSingleStaticPrefixes`,
  `malformedStaticImportReasons`/`malformedSingleTypeImportReasons`,
  `singleTypeImportFqns`, `staticOnDemandSupplierReasons`,
  `importsCdiProducer`/`wildcardCdiImporter`/
  `explicitCdiProducerImport`, `singleStaticImportNamesString`, the
  forName/proxy gates, `queryPackageImported`,
  `resolvableOnDependencyClasspath`.

The `ImportFact` record does not change shape: the vocabulary
derivation reads the existing fields plus the source string; the
boundary rule changes the extraction logic only.

## Alternatives considered

- **A separate import index class** (a dedicated `ImportAstIndex`
  re-implementing the parse plumbing) — rejected: the facts
  machinery already exists; decoupling the AUTHORITY answers the
  hostage problem without minting duplicate parse plumbing.
- **A tree-derived import-region error channel** (errors before the
  first type declaration ⇒ unreliable) — rejected: the coverage
  census already catches every token-bearing recovery-drop
  lane-stably, and the region channel over-declines shapes whose
  import facts are exact (a body error riding separately per the
  parse-only discipline).
- **A unit-level escape flag on the lane** — superseded: the landed
  facts-gated escape views and the consult carry the D9 window with
  per-consumer precision; the lane adds no new escape surface.
- **Render-based vocabulary derivation** — rejected: renders collide
  across shapes the vocabulary must separate; the slice is the only
  faithful basis.
- **Keeping the union lanes** — rejected: their decline-direction
  role is preserved by the emptiness-class guard at lower cost, and
  their mint-direction role (garbage FQNs into count-mints) is the
  false-DEFINITE class the adapter must not carry.

## Requirements

Derived consequences of the design:

1. Every remaining textual import-line arm is retired; the census is
   the sole owner-receipted textual survivor.
2. Every mint/admit consumer of import facts carries its guard-class
   predicate at the arm head; the consumer table (§3) is a sweep
   obligation — a missing row while a mint consumer exists is a
   defect, and any consumer found beyond it is fixed in-slice with
   the table amended.
3. The behavioral divergences are bounded, decline-direction, and
   cell-pinned: malformed entries leave the name sets; parse-failed
   and coverage-failed units decline where the textual fallback
   served; implicitClass and containment-failed units gain
   javac-exact facts; fold-spelled/whitespace/dollar/supplementary
   spellings arm the gated sites exactly as javac proves them.
4. The preservation contract holds: the escape cells stay green
   unedited by construction of the frozen view; the union/degradation
   lane pins are sanctioned re-derivations, each receipted; a pin
   failing outside the pre-registered classes is a review-loop
   finding, never a silent edit.
5. The parse-only discipline is inviolable: the lane never calls
   `task.analyze()`; the mint channel is untouched.
6. The design's landing amends the two convention surfaces it
   touches: conventions-001's numbering ledger gains the `imports`
   area (001 — this document), and AGENTS.md's parser-selection
   exemption sentence drops its import-line carve-out (the
   commissioning issue's revocation made textual).

## Acceptance cells

Probe receipt → expected verdict, per family (the battery: the
pinned Temurin 17.0.21.1+2 scratch probe run; the channel rows
re-probe under the pinned 25-lane JDK):

| Cell family | Probe receipt | Expected verdict |
|---|---|---|
| The four import forms; whitespace/folded spellings; `$`/supplementary/deep-spaced identifiers | battery rows: exact names, zero errors | exact facts; the fold-spelled keyword yields a real tree and counts no census token |
| The gated-site spellings (forName/proxy/`.String`/package membership) | battery rows | exact facts arming the gates; the late/in-class spellings yield NO tree (narrowing, gated decline) |
| CR/CRLF; the folded-NEL legal/illegal pair; non-ASCII whitespace | battery rows | terminated-or-sentinel exactly per the boundary rule; the illegal shapes sentinel |
| Ignorables/combining marks | battery rows | names drop ignorables, retain combining marks (the post-tree normalization parity) |
| The sentinel channel per shape (raw renders) | battery rows: `Path.<error>`, `<error>.<error>`, `a.<error>`, `x.y`-clean-at-end+1 | sentinel exactly where the boundary rule says; the truncated-recovery family sentinels (static and non-static alike) |
| The degenerate shapes | battery rows | sentinel, no vocabulary emission (the slice rules) |
| Lookalikes and unit-structure shapes | battery rows + the census | no tree; the census answer per shape (covered/uncovered) |
| Body-error separation | battery row | import facts exact, error rides separately |
| Compact-unit imports | battery row (both JDK lanes) | exact facts; channel suppressed |
| The fabricated parseFailed seam | the seam cell (the permits-authority test precedent) | empty facts, `importFactsUnreliable` true, every consumer declines |
| The authority decoupling | implicitClass and containment-failed fixtures | facts served; the frozen-view readers keep their pre-design answers |
| The boundary rule vs the escape readers | a truncated-recovery import (newly a sentinel under the end+1 rule) followed by a same-line unicode escape | the escape answer is the PRE-DESIGN answer: the escape reads OUTSIDE the import territory, the blanket decline stands (the frozen view serves the pre-design sentinel attribution) |
| The consumers (one per guard row) | mixed well-formed+malformed; unreliable; reliable-but-sentinel fixtures | the guarded decline direction per the consumer table |
| The vocabulary | per-shape parity against the retired regex answers; the EOF/termination boundary; duplicate lines | identical reasons (deduplicated); EOF un-terminated emits nothing; registration inside the entry abstention, vocabulary ahead of the region reason |
| The preservation pins | the escape cells; the verdict-only sentinel pins | PASS unedited; the pre-registered re-derivation classes re-derive with receipts; the mandatory pre-implementation classification run confirms every pin's class |

## Open questions

- **View unification** — whether the frozen view may merge with the
  lane's own semantics once the escape readers' cells are
  re-derived against the unified answer (owner decision; the freeze
  is deliberately conservative).
- **The choke-point predicate** — the one-blindness-view question
  across the escape consumers (owner-escalated policy work, #444).
- **The blanket escape narrowing** — whether the arbiter's
  whole-file decline narrows to the territory view once the sibling
  declared-type scans are javac-derived (#302).

## Residuals

- The annotation-mangled-import pseudo-decl shape (no tree; census
  fires).
- The well-formed count-mint residual (tracker #302).
- A tree-derived replacement for the coverage census.
- The census's folded-token blind spot: a folded-keyword import
  counts no textual token, so a coverage shortfall that balances
  against dropped folded spellings is contrived-but-uncovered —
  decline-direction, documented at the census.
- The java25-lane compact-unit behavior re-check at the next
  java25 fixture rename.

## Budget, gates

- **Ceiling**: the commissioning issue's ~1.5k LOC (code+test,
  from-scratch mode); the slice is predominantly subtractive — the
  retirements roughly balance the additions, and the line sum is
  checked at the plan stage and before every push (a sum growing
  the PR past the budget is a stop-and-escalate, never a finding to
  fix through).
- **Gates**: `make adapter-test` (zero failures), `make java-lint`
  (zero findings, baseline re-derived — retirements must drop
  methods below PMD thresholds), `make adapter-coverage` (the 85%
  floor), `make java25-e2e`, `make supply-chain-scan`,
  `make license-inventory` — serial, frozen tree, never edited
  mid-run; the saga-detector pre-push (zero src hits outside
  one-line pointers); every probe the plan promised runs before the
  push, never dispositioned by inspection. All gates are
  owner-waivable only.
- **Stop condition**: the corroboration-scoped OCR ensemble pass at
  zero new actionable findings (zero NEW at >=2/4 corroboration,
  every HIGH probe-verified), the monotonicity guard keyed on
  findings_new, the 12-round cap with owner-arbitrated checkpoint;
  a terminated-with-residue slice still requires owner dispositions
  and a final recorded zero-undispositioned pass before the PR.
