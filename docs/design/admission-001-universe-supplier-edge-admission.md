# The Universe's Supplier-Edge Admission — Production-Code Core (#464)

Status: ACCEPTED (owner ratified by merging PR 478, and the
extension design in PR 481 — 2026-12-31)
Deciders: @jordigilh (the 2026-12-29 chain ruling: #462 → #470 →
#463 → #464 → #465 → #466)
References: issue #464 (the commissioning slice), issue #428 (the
parent; its comment-recorded owner rulings), issues #399, #400,
#404 (the sealed-lane defects, mapped to admission-002), issues
#429, #430, issue #448 (the slice-zero predecessor: the entry flag and the
accessor routing), PLAN-428-REBUILD (§7 residuals), admission-002
(the extension for non-compiling input), binding-001, binding-002,
conventions-001, conventions-002, DD-001 (javac-first resolution),
DD-002 (the fallback lane declines on blindness)

## Changelog

- rev 1 (2026-12-30): drafted DD-first from the primary corpus —
  owner direction in-session.
- rev 2 (2026-12-30): owner rulings — the entry gate takes the
  annotation proof as an accessor parameter; no hand-rolled text
  reads (a declaration without parsed facts retains); the input is
  production code that already compiles.
- rev 3 (2026-12-30): re-scoped to milestone 1 — owner ruling: the
  first milestone targets production code, so the per-shape
  admission machinery moved to admission-002 as the extension; this
  document keeps the premise and the single premise guard.
- rev 4 (2027-01-01): status flip DRAFT → ACCEPTED — the owner
  ratified by merging PR 478, and the extension design in PR 481
  (2026-12-31).

## Context

The adapter answers one question for a Java application deployed in
production: given the public symbols of a dependency that are paths
to CVE-impacted code, does the application have public entry points
that consume them? Its value is the accuracy of that confirmation,
stated with explicit certainty. A retained edge downgrades a fact to
POSSIBLE; it never drops the path, so a retain costs confirmation
strength, never visibility of exposure.

The wildcard-binding Universe decides, for one resolved prefix type,
whether the supertype edges the supplier lanes walk may be trusted.
The supplier lanes consume this as a boolean per edge: an edge the
Universe cannot trust must RETAIN the supplier (POSSIBLE, never
DEFINITE).

**The premise.** The analyzed input is production code that already
compiles. javac has accepted every hierarchy edge in it, so the
rules of JLS 8.1.1.2 / 9.1.1.3 (a sealed supertype admits only its
permitted subtypes; a permitted subtype carries a legal modifier for
its kind), the modifier rules per kind, and the supertype-clause
validity rules hold by construction. The Universe does not
re-adjudicate them. The shapes that would violate them — a
`final interface`, an unpermitted subtype, a wildcard, array, or
primitive supertype entry, `permits` without `sealed`, a duplicate
or cross-package permits entry — are compile errors, and the
extension (admission-002) covers them.

**The authority is javac** (DD-001; AGENTS.md parser-selection
ruling). `PermitsAstIndex` is javac's parse of each file; its
`TypeFacts` carry kind, modifiers, flags, permits entries,
supertype-clause entries, and the header parse-error count. A
declaration for which the index holds no facts (the parse threw, the
file is a compact source file, or the index and the text extraction
disagree on the file's declarations) is BLIND.

**What the premise needs checking against.** The premise can be false
in practice without the source being wrong: a file whose header uses
syntax newer than the analysis JVM's parse surfaces as parse errors
in the header window, a Java 25 compact source file is blind, and a
mis-scan can present a partial source tree. The core's guard (D2)
and the unresolved-name rule (D4) turn each of those into a
retain.

## Terminology

- **Prefix** — the resolved type whose edges are being judged.
- **Supertype** — a resolved source type named by the prefix's
  supertype clause or superclass edge.
- **Edge** — one prefix→supertype link.
- **Facts** — the `TypeFacts` the index holds for one declaration.
- **Blind declaration** — a declaration with no facts.
- **Readable declaration** — a declaration with facts and no parse
  error in its header window.
- **Admit** — a consult returns `true`.
- **Retain** — the fail-closed verdict (`false`): the supplier stays
  POSSIBLE. The safe direction; never an error.

## The design

### D1. Verdict polarity

A consult returns `true` only when its premise guard (D2) holds for
every declaration it reads. `false` means retain. A blind or
parse-erroneous declaration returns `false`; no check is skipped
into `true`. A classpath-resolved name is outside the consult and
neither admits nor retains (D4). Over non-compiling input the
consult returns `true` for any readable declaration (Residuals).

### D2. The premise guard

`declarationReadable(file, declarationStart)` — true iff the index
holds facts for the declaration AND the header window carries no
parse error. It reads only parsed facts; no text is read. It
retains in these cases:

| Case | Why it retains |
|---|---|
| the parse threw | no facts |
| a Java 25 compact source file | no facts (the index falls back to text) |
| the index and the text extraction disagree on the file's declarations | no facts (the containment guard) |
| a header the parse recovered with errors | a recovered header can read `permits`, modifiers, or clause entries wrongly |
| a file written for a newer language level than the analysis parse | surfaces as header parse errors when the newer syntax touches the header |
| a supertype name that resolves to neither a source declaration nor a classpath type, or resolves ambiguously | the premise failed (a partial scan): D4 |

### D3. The superclass-edge consult

`supplierEdgeValid(scanner, prefix, supertype)` — the
single entry the supplier lane calls for the prefix's SUPERCLASS
edge. It returns `declarationReadable(prefix) &&
declarationReadable(supertype)`. It does not check sealed status,
permits, modifiers, or kinds (the premise guarantees them).
Accessibility, `final`-superclass, and edge-kind gates stay on the
supplier side of the seam. A supertype resolved to binary (classpath)
is not judged here.

### D4. The superinterface-edge consult

`superinterfaceEdgesValid(scanner, prefix)` — for the
prefix's supertype-clause entries (the facts' kind-paired entries:
an interface prefix's `extends` list rides the implements entries,
javac's representation; a class-family prefix's `implements` list),
it returns `true` iff `declarationReadable(prefix)` and, for every
entry name: a name that resolves to a SOURCE declaration needs
`declarationReadable(target)`; a name that resolves to a classpath
type (the JDK or a dependency archive) is not judged — it neither
admits nor retains; a name that resolves to neither, or ambiguously,
retains (the premise failed: a partial scan).

The name list is read through the existing
`PermitsAstIndex.admissibleEntries` accessor, so the accessor-routing
invariant holds unchanged. That accessor keeps only extractable
entries without a wildcard; wildcard, array, primitive, and other
non-extractable entries are not judged. The premise makes them
compile errors, and a recovered entry comes with header parse errors,
which D2 retains on (Residuals).

### D5. Seams

The core introduces no visibility widening and no accessor
signature change; those belong to the extension. The two consults
and `declarationReadable` are the only new members the supplier
side may call.

## Non-goals

- Re-adjudicating javac-guaranteed hierarchy rules (sealed
  admission, modifier matrix, permits validity, supertype-clause
  validity): admission-002.
- Reading Java syntax from text: the core adds no textual reader.
- The supplier-lane predicates (`hierarchyEdgesValid`, accessibility,
  `final`/kind gates, the resolution rung): the supplier-predicate
  slice's.
- The binding model and the entry-annotation proof: consumed by the
  extension only; the core does not use it.
- Cyclic hierarchies: javac rejects them (admission-002).

## Interfaces

**Exposes** (consumed by the supplier-predicate slice):
`supplierEdgeValid`, `superinterfaceEdgesValid`,
`declarationReadable`.

**Consumes:** `PermitsAstIndex.TypeFacts` (parse-error count, entries)
and the `admissibleEntries` accessor; the Universe's existing source
declaration resolution for entry names.

**Invariants the consumers pin:**
- the accessor-routing cell: every raw `implementsEntries()` /
  `extendsEntries()` read outside the index co-occurs, in the same
  method, with a `PermitsAstIndex.anyNeverAdmitted` or
  `admissibleEntries` call, or sits on the cell's allowlist.
- scan-global diagnostics: this design adds NO diagnostics. (A
  diagnostic added here would downgrade certainty for the whole
  scan.)

## Alternatives considered

1. **The full per-shape design** (sealed admission, modifier matrix,
   per-target gates, never-admitted entries, permits admission).
   Specified in admission-002 instead: it guards non-compiling input,
   which the core does not target. It layers on the core without
   changing it: every gate there only adds retains.
2. **No guard at all** (treat every edge as valid). Rejected: the
   premise can fail without the source being wrong (newer language
   level, compact source file, partial scan), and an unreadable
   declaration would then yield a false DEFINITE. The guard costs
   one facts read per declaration.
3. **A textual fallback reader for blind declarations.** Rejected
   (owner ruling): hand-rolled reads of Java syntax are a standing
   bug surface (DD-001; AGENTS.md parser-selection ruling). A blind
   declaration retains (DD-002).
4. **Retain on every binary-only supertype name.** Rejected: for an
   adapter whose subject is dependency symbols, binary supertypes
   are the common case; retaining on them would over-decline almost
   every class.

## Requirements

1. **R1.** A blind declaration, or one whose header window has a
   parse error, retains on every consult, for the prefix and for
   every resolved, admissible source supertype. A supertype name that
   resolves to neither source nor classpath, or ambiguously, retains.
2. **R2.** The core does not re-adjudicate sealed admission,
   modifiers, permits validity, or supertype-clause validity.
3. **R3.** A binary-only supertype is neither admitted nor
   retained by the core.
4. **R4.** No consult reads Java syntax from text.
5. **R5.** The design adds no scan diagnostics; the accessor-routing
   invariant keeps holding.

## Acceptance cells

Battery: UNV = the Universe admission-guard cells (one class). Each
fixture is derived from the shape the cell's name and verdict
describe.

| Cell | Battery | Expected verdict |
|---|---|---|
| a legal sealed hierarchy: sealed supertype, permitted `final` subtype, both in readable files | UNV | admit |
| a legal sealed superinterface: sealed interface, permitted `non-sealed` interface | UNV | admit |
| a blind prefix (compact source file), superclass edge (D3) | UNV | retain |
| a blind source supertype, superclass edge (D3) | UNV | retain |
| a blind source superinterface target (D4) | UNV | retain |
| a prefix whose header has a parse error | UNV | retain |
| a source supertype whose header has a parse error | UNV | retain |
| a file whose parse threw; an index/text disagreement | UNV | retain (D2) |
| a class implementing a classpath-resolved interface (`java.io.Serializable`) | UNV | admit (classpath names are not judged) |
| an interface extending a readable source interface and a classpath interface | UNV | admit |
| an interface extending a readable source interface and a name that resolves nowhere | UNV | retain (D4) |
| an unpermitted subtype of a sealed source supertype, both files readable | UNV | admit (not adjudicated: non-compiling input, Residuals) |
| a readable prefix extending a source interface and `Gen<?>` | UNV | admit (the accessor drops the entry; non-compiling input, Residuals) |
| routing: raw `implementsEntries()`/`extendsEntries()` reads route through the accessors | NAR | passes |

A cell that does not fail without the design pins nothing.

## Open questions

None.

## Residuals

Each is a deliberate non-coverage, with its reason class.

- **Non-compiling source** — every shape listed in Context (and
  admission-002) that parses cleanly yet is javac-rejected is not
  adjudicated, including the entries `admissibleEntries` drops and
  cyclic hierarchies; a false DEFINITE is possible over such source.
  Bounded by the premise (production code compiles).
- **Classpath sealed supertypes** — sealed admission of a
  classpath-resolved supertype is not modeled; such names are never
  judged.

## Budget, gates

**Ceiling.** The review-loop stop condition of AGENTS.md applies:
past ~10 CodeRabbit rounds, or rounds that never reach zero
findings, STOP and propose a split to the owner.

**Gates** — at the implementation's own hash, each exits 0 and is
OWNER-WAIVABLE ONLY: `make adapter-test` (zero failures),
`make java-lint` (zero findings), `make adapter-coverage` (85%
line floor), `make supply-chain-scan`, `make license-inventory`.
