# The Universe's Supplier-Edge Admission — Production-Code Core (#464)

Status: DRAFT (owner ratification pending on issue #464)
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
in practice without the source being wrong: a file written for a
newer language level than the analysis JVM's parse surfaces as parse
errors in the header window, a Java 25 compact source file is blind,
and a mis-scan can present a partial source tree. The core's single
guard (D2) turns each of those into a retain.

## Terminology

- **Prefix** — the resolved type whose edges are being judged.
- **Supertype** — a resolved source type named by the prefix's
  supertype clause or superclass edge.
- **Edge** — one prefix→supertype link.
- **Facts** — the `TypeFacts` the index holds for one declaration.
- **Blind declaration** — a declaration with no facts.
- **Readable declaration** — a declaration with facts and no parse
  error in its header window.
- **Retain** — the fail-closed verdict (`false`): the supplier stays
  POSSIBLE. The safe direction; never an error.

## The design

### D1. Verdict polarity

Every consult returns `true` only when both its premise guard (D2)
holds and nothing else it checks says retain. `false` means retain.
No consult returns `true` because a check was skipped: a blind or
parse-erroneous declaration returns `false`. The core adds no other
retain source and no admission source: it never makes an edge valid
that the premise did not already make valid.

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
| a file written for a newer language level than the analysis parse | surfaces as header parse errors |

### D3. The superclass-edge consult

`supplierEdgeValid(scanner, prefix, supertype, inProgress)` — the
single entry the supplier lane calls for the prefix's SUPERCLASS
edge. It returns `declarationReadable(prefix) &&
declarationReadable(supertype)`. It does not check sealed status,
permits, modifiers, or kinds (the premise guarantees them).
Accessibility, `final`-superclass, and edge-kind gates stay on the
supplier side of the seam. A supertype resolved to binary (classpath)
is not judged here.

### D4. The superinterface-edge consult

`superinterfaceEdgesValid(scanner, prefix, inProgress)` — for the
prefix's supertype-clause entries (the facts' kind-paired entries:
an interface prefix's `extends` list rides the implements entries,
javac's representation; a class-family prefix's `implements` list),
it returns `true` iff `declarationReadable(prefix)` and, for every
entry name that resolves to a SOURCE declaration,
`declarationReadable(target)`. An entry name that resolves to binary
(classpath-only) is not judged: it neither admits nor retains. The
name list is read through the existing `PermitsAstIndex.admissibleEntries`
accessor, so the accessor-routing invariant holds unchanged.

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
- A binary (classpath) sealed supertype: sealed-binary admission is
  not modeled.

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
   Deferred, not rejected: it guards non-compiling input, which
   milestone 1 does not target. It is specified in admission-002 and
   layers on the core without changing it: every gate there only
   adds retains.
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
   every resolved source supertype.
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
| a blind prefix (compact source file) | UNV | retain |
| a blind source supertype | UNV | retain |
| a prefix whose header has a parse error | UNV | retain |
| a source supertype whose header has a parse error | UNV | retain |
| a class implementing a binary-only interface | UNV | admit (binary is not judged) |
| an interface extending a readable source interface and a binary-only interface | UNV | admit |
| routing: raw `implementsEntries()`/`extendsEntries()` reads route through the accessors | NAR | passes |

A cell that does not fail without the design pins nothing.

## Open questions

1. **Milestone mapping.** The three sealed-lane defect issues in the
   References header (a wildcard supertype entry, an
   original-fixture regression, `permits` on an ordinary interface)
   and the kind-matrix cells concern shapes javac rejects, so they
   map to admission-002. The owner confirms the re-mapping and
   re-labels the issues.

## Residuals

Each is a deliberate non-coverage, with its reason class.

- **Non-compiling source** — every shape listed in Context (and
  admission-002) that parses cleanly yet is javac-rejected is not
  adjudicated; a false DEFINITE is possible over such source. Bounded
  by the premise (production code compiles).
- **Binary sealed supertypes** — sealed-binary admission is not
  modeled; binary supertypes are never judged.
- **Named-module cross-package permits** — module status is not
  modeled.
- **The occurrence-lane cross-file permits skip**, the
  **`cyclicPairWithOccurrence` naive split and implicit-class
  top-level body** — owned by the supplier-predicate slice's
  register and follow-up lanes.

## Budget, gates

**Ceiling.** The review-loop stop condition of AGENTS.md applies:
past ~10 CodeRabbit rounds, or rounds that never reach zero
findings, STOP and propose a split to the owner.

**Gates** — at the implementation's own hash, each exits 0 and is
OWNER-WAIVABLE ONLY: `make adapter-test` (zero failures),
`make java-lint` (zero findings), `make adapter-coverage` (85%
line floor), `make supply-chain-scan`, `make license-inventory`.
