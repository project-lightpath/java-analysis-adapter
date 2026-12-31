# The Universe's Sealed-Hierarchy Admission (#464)

Status: DRAFT (owner ratification pending on issue #464)
Deciders: @jordigilh (the 2026-12-29 chain ruling: #462 → #470 →
#463 → #464 → #465 → #466)
References: issue #464 (the commissioning slice), issue #428 (the
parent; its comment-recorded owner rulings), issues #399, #400,
#404 (the sealed-lane defects this slice's cells close), issues
#429 (the on-demand rung slice), #430 (the cyclic guard), issue #448 (the
slice-zero predecessor: the entry flag and the accessor routing),
PLAN-428-REBUILD (the rebuild plan; §7 residuals), binding-001
(the supplier rule family), binding-002 (the whole-argument-list
validator and the verdict), conventions-001, conventions-002,
DD-001 (javac-first resolution), DD-002 (the fallback lane declines
on blindness)

## Changelog

- rev 1 (2026-12-30): drafted DD-first from the primary corpus
  (the issue bodies and comment-recorded rulings, the rebuild plan,
  binding-001/002, the measured reference tree) — owner direction
  in-session; fresh draft, no prior text carried.

## Context

The wildcard-binding Universe decides, for one resolved prefix type,
whether its supertype hierarchy is a legal Java hierarchy: the
direct cyclic pair, the superclass edge, the superinterface edges,
and — the subject here — the SEALED part of JLS 8.1.1.2 / 9.1.1.3:
a sealed supertype admits only the subtypes it permits, and a
permitted subtype must carry a legal modifier for its kind. The
supplier lanes consume this as a single boolean per edge: an edge
the Universe cannot prove valid must RETAIN the supplier
(POSSIBLE, never DEFINITE).

The adapter's primary bug class is the false DEFINITE. A false
admission here fabricates a provider fact over source javac
rejects. The decision therefore leans on abstention at every
doubt: an unparsed header, an unresolvable target, an entry javac
would error-type, an unprovable annotation, a duplicate or
cross-package permits entry — each retains.

Two lanes read the same source. The FACTS lane reads the parsed
index (`PermitsAstIndex.TypeFacts`, javac's AST over the header
window); the TEXTUAL lane reads the comment-stripped,
literal-masked header string. The facts lane is authoritative
where the index owns the file (it sees unicode-escaped keywords
and modifiers, JLS 3.3); the textual lane is the fallback and
carries registered residuals (below).

The Universe's existing sealed machinery covers the occurrence
and sibling lanes (the same-file `permits` occurrence, the
sibling sweep, the parsed modifier read). This design adds the
SUPPLIER-LANE sealed admission on top of it and makes the
modifier read per-kind, closing the defects the supplier
battery exposed.

## Terminology

- **Prefix** — the resolved type whose hierarchy is being judged
  (the extending/implementing declaration).
- **Supertype** — a resolved type named by the prefix's extends or
  implements clause.
- **Edge** — one prefix→supertype link.
- **Admission** — the verdict that an edge is legal: the supertype
  is sealed, the prefix is a permitted subtype of it, and the
  prefix carries a legal modifier.
- **Retain** — the fail-closed verdict (`false`): the supplier
  stays POSSIBLE. The safe direction; never an error.
- **Facts lane / textual lane** — see Context.
- **Never-admitted entry** — a supertype-clause entry javac
  attribution-rejects regardless of what it names: a direct
  type-argument wildcard, an array, a primitive, or an annotation
  that cannot be proven legal at type-use position. The whole
  clause is error-typed; every consumer that would clear retains
  (D10).
- **Entry-annotation proof** — the binding-model verdict (binding-002)
  that a supertype-entry annotation is a provably legal TYPE_USE
  annotation. Consumed here, never re-derived.
- **Header threading** — building the prepared header (stripped,
  masked) once per prefix and passing it down, never rebuilt per
  consult.
- **Permits-omitted inference** — a same-compilation-unit sealed
  type that omits `permits` permits every direct subtype in the
  unit (JLS 8.1.6); not valid across files.
- **Directional consult** — an admission asked from the SUBTYPE's
  side only (the supplier lane never walks the supertype's
  permitted list outward).

## The design

### D1. Verdict polarity

Every ADMISSION predicate (D3–D7) returns `true` only when it can
PROVE the edge legal. `false` means retain. No admission predicate
returns `true` because a check was skipped; a skipped check (parse
error in a supertype or target header, missing declaration,
unreadable header) returns `false`. The gate predicates (D9, D10)
invert the polarity where noted: `true` there means retain
(`declaresNonSealed`, `textualWildcardInClauses`), and the
back-edge reader returns `null` for abstain (D12). A new gate may
only add retains, never admissions. The PREFIX header's parse-error
gate lives in the supplier-lane predicate that calls these
consults; here the parse-error gate covers the SUPERTYPE and
target headers (D4, D6a) and `declaresNonSealed` (D9).

### D2. The per-kind modifier matrix

`extendingDeclarationHasSealedModifier(file, declaredName)` reads
the PREFIX's (extending declaration's) sealed-hierarchy modifier per
declaration kind; the unique-declaration lookup on the declared name
returns `false` before the kind check when it fails:

| Kind | Legal modifier (any of) | Read |
|---|---|---|
| class | `final`, `sealed`, `non-sealed` | explicit |
| interface | `sealed`, `non-sealed` | explicit; `final` is not a legal interface modifier |
| record | implicit final | `true` |
| enum | implicit final | `true` |
| unknown / not uniquely declared | — | `false` |

`final` is accepted for classes only. The reader is shared with the
occurrence and sibling lanes, so the matrix is a main-shared
behaviour change: the prior all-kind `final` acceptance is removed.
The prefix-side modifier requirement in `sealedSuperinterfaceAdmits`
ORs the matrix with `declaresRecordOrEnum` (a declaration-start
read) because the matrix reads by declared name and returns `false`
when the unique-declaration lookup fails; the two are not
redundant.

### D3. The supplier-edge consult

`supplierEdgeValid(scanner, prefix, supertype, inProgress)` is the
single entry the supplier lane calls for the prefix's SUPERCLASS
edge. It is valid iff ALL of:

1. no direct cyclic pair with the occurrence (`cyclicPairWithOccurrence`);
2. no qualified back-edge cycle (`qualifiedBackEdgeCycleRetains`);
3. the sealed-edge admission (D4) admits.

Scope: SOURCE-resolved superclasses. A binary (classpath)
sealed superclass is out of scope (Residuals).
Accessibility, `final`-superclass, and edge-kind gates stay on the
supplier side of the seam; they are not decided here.

### D4. The sealed-edge admission (`supplierSealedEdgeAdmits`)

Decision procedure, in order:

1. An annotation-type (`@interface`) prefix retains. `@interface`
   with a supertype clause is javac-rejected; the guard sits at
   the consult's entry so the supplier lane cannot clear over what
   the facts lane rejects.
2. Same physical file → the same-file arm (D5).
3. Cross-file arm, FACTS-FIRST:
   a. Read the supertype's facts. If the index does not own the
      file, build the prepared header and retain on a malformed
      permits shape. If it owns the file, retain on any parse error
      in the header window (a recovered header can parse `permits`
      back empty or drop the sealed flag — both fail-open).
   b. Supertype NOT sealed: a `permits` clause on it retains
      (`permits` without `sealed` is invalid); otherwise the
      prefix is judged by the superinterface consult (D6) with
      `sealedSuperclassPresent=false` — a sealed direct
      SUPERINTERFACE is a valid sealed direct supertype
      (JLS 8.1.1.2).
   c. Supertype sealed: the extending declaration must carry the
      D2 modifier, AND the permits admission (D7) must admit,
      AND the superinterface consult (D6) with
      `sealedSuperclassPresent=true` must admit. Both halves pass
      or the edge retains.

A cross-file sealed superclass that OMITS `permits` retains:
javac rejects it ("sealed class must have subclasses") when the
only subclass is in another file of the same package, and the
inference is a same-compilation-unit rule only.

### D5. The same-file arm (`sameFileSealedEdgeAdmits`)

- Supertype NOT sealed: facts-first read of `permits` presence
  (a parse error in the header retains; a non-empty permits
  retains; textual fallback gates malformed THEN positional
  presence). Then, if the prefix has an implements list, the
  superinterface consult (D6, `sealedSuperclassPresent=false`);
  with no implements list, the non-sealed rule over an ordinary
  superclass: a `non-sealed` prefix retains, a plain prefix clears.
- Supertype sealed: the occurrence admission
  (`sealedPermitsOccurrence`) AND the superinterface consult
  (`sealedSuperclassPresent=true`) must both pass.

The superinterface consult runs for plain (modifier-less)
prefixes too: a plain class over a sealed superinterface is
javac-rejected ("sealed, non-sealed or final modifiers expected").

### D6. The superinterface admission (`sealedSuperinterfaceAdmits`)

Input: the prefix, its supertype-clause names (D8), the in-progress
set, `sealedSuperclassPresent`, the shared resolved-identity set,
the threaded header. Procedure:

1. A direct wildcard in the prefix's clause slice retains (the
   textual lane's counterpart of the facts lane's wildcard flag).
2. The prefix has a legal modifier iff the D2 matrix reads `true`
   OR it is a record or enum.
3. For each name: resolve in the IMPLEMENTS context (the kind
   gate skipped — an interface target in the extends context
   abstains at the rung's kind guard, a probe-verified divergence).
   An unresolved or abstaining name: if
   `unresolvableImplementsRetains` says retain, record
   `sawUndecidable` and continue.
4. A resolved name is judged by the per-target gate (D6a).
5. Verdicts combine: any REJECT retains; `sawUndecidable` retains
   BEFORE any admitting sealed supertype is credited (an admitting
   supertype beside an undecidable one does not validate past it);
   any ADMIT clears; with a sealed superclass present the
   superinterface half clears (the modifier rule rides the
   superclass admission and must not be re-applied); otherwise the
   fallback is the non-sealed rule — a `non-sealed` prefix with no
   sealed direct supertype retains.

**D6a. The per-target gate** (`implementsTargetAdmits`), a
three-valued verdict SKIP / ADMIT / REJECT, in this order:

1. Repeated supertype: the target's identity (file, declaration
   start) already in the shared identity set, or already in the
   list of resolved supertypes → REJECT ("repeated interface").
2. Pre-gates (`implementsTargetPreGateRejects`) → REJECT when the
   target's header has parse errors, the target's OWN supertype
   clause (kind-paired: an interface's rides the implements
   entries, a class's the extends entries) carries a never-admitted
   entry, or the target carries `permits` without being sealed.
3. The target must be INTERFACE kind; a class target REJECTs. An
   annotation interface IS a valid supertype (javac checks only the
   interface flag) and never rejects here.
4. Declaration-scope accessibility, the same shared consult the
   extends lane uses; inaccessible → REJECT, before SKIP/ADMIT.
5. Target not sealed → SKIP (an ordinary supertype contributes
   nothing).
6. Target sealed: the prefix must carry a modifier (else REJECT),
   and the permits admission (D7) must admit (else REJECT).
   Otherwise ADMIT. The prefix must be a permitted subtype of EVERY
   resolved sealed direct supertype: a single non-admitting one
   retains.

`unresolvableImplementsRetains(name)`: any NON-interface prefix
(class, record, enum) always retains on an unresolved name (a dangling implements name beside an
admitting sealed one must retain). An INTERFACE prefix retains when
the name traces to a type parameter in scope
(`scopedAbstentionTracesTypeParameter`, D11) or when any scanned
source declares that simple name; otherwise (a binary-only name the
extends half already validated) it does not retain. The interface
exemption exists because an interface prefix's implements read IS its
extends list.

### D7. The permits admission (`permitsEntryAdmitsSupertype`)

The shared cross-file/same-file admission of ONE sealed supertype
against the prefix:

1. Facts-owned file: skip the textual malformed gate; otherwise a
   malformed permits shape retains.
2. Same physical file AND the supertype's permits is omitted:
   the answer is the same-unit inference (`inferredPermitsAdmit`,
   the occurrence-and-sibling sweep; a plain sibling flips the
   whole unit). An explicit clause on the same file proceeds to 3.
3. No permits clause, an empty one, or a direct type-argument
   wildcard in it → retain.
4. The prefix's own identifier comes from its DECLARATION
   (`declarationInfoOf`); a missing declaration retains. A naive
   split of the declared name is never used: a literal `$` inside
   an identifier mis-splits.
5. Every permits entry must resolve (`permitsEntryIdentity`) to a
   distinct direct subtype in the sealed declaration's
   same-package universe. An unresolvable, cross-package, or
   duplicate entry invalidates the WHOLE clause (javac rejects the
   list) — never a definite over it.
6. The prefix is admitted iff the entry that matches one of its
   admissible spellings RESOLVES to the prefix's own declaration
   (a same-simple-name nested sibling matching `permits Child` is
   the top-level `Child`, never the prefix). Admissible spellings:
   simple name, dotted form, package-relative form. The
   `$`-render forms and package+simple recombinations are DROPPED.

### D8. Clause readers

- `implementsNames(prefix, preparedHeader)` — the prefix's
  supertype-clause names from the masked header. Interface prefix:
  its EXTENDS list (an interface with only an `implements` clause
  reads that slice); an interface with BOTH clauses (javac-illegal)
  reads both so the entries reach the gates that reject the shape.
  Class prefix with both clauses: the IMPLEMENTS slice only (the
  extends half owns the superclass edge). It reports the RAW list;
  the annotation-type reject lives with the caller.
- `implementsNamesFactsFirst(scanner, prefix, header)` — class
  family on a facts-owned file: the kind-paired parsed entries
  that are extractable AND whose annotations are proven
  (entry-annotation proof); an unproven-annotation entry is
  DROPPED here, and the upstream shape gates (the supertype's own
  gate in D6a step 2, and the supplier predicate's whole-edge
  gate) retain on it. This reader applies no wildcard, array, or
  primitive disjunct itself. Interface
  prefixes and unowned files fall back to the textual reader.
- `clauseNames(header, index, length)` — a slice ends at the first
  top-level `{` or at a positional `permits`; an EXTENDS slice ALSO
  ends at the top-level `implements` keyword
  (`interface I extends A implements B` must not collapse into one
  comma-free token).
- `preparedHeaderOf(prefix)` — the comment-stripped,
  literal-masked header, built once and threaded.

### D9. Declaration-kind gates

- `declaresRecordOrEnum(file, start)` — kind read at the
  declaration offset (implicitly final: JLS 8.9/8.10).
- `isAnnotationType(file, start)` — facts-first (javac's
  `Tree.Kind.ANNOTATION_TYPE` is authoritative and sees an escaped
  `\u0040interface`); textual fallback reads the `@` immediately
  before the keyword, then the nearest non-whitespace token of the
  comment-stripped prefix (`nearestPreKeywordTokenIsAt`;
  `@` and `interface` are separate tokens, JLS 9.6.1).
- `declaresNonSealed(file, start)` — facts-first: a parse error in
  the header reads `true` (retain; a misread `false` would clear the
  non-sealed rule over rejected source); otherwise the parsed
  `non-sealed` flag. Textual fallback matches the `non-sealed`
  word over the comment-stripped prefix.

### D10. The never-admitted-entry gate

A supertype-clause entry is never admitted when ANY of:
`wildcardPresent`, `arrayPresent`, `primitivePresent`, or its
annotations are not proven (entry-annotation proof). The whole
clause is then error-typed and the consumer retains: a consumer
that would CLEAR never drops the entry and validates the live
siblings alone (a dropped rejector fabricates a sealed fact over
rejected source). The one list-producing reader that does drop an
entry (site 6) is paired with the upstream gate that retains.

The gate applies at every site that reads supertype entries and
would otherwise clear (a list-producing site pairs with an
upstream gate, as noted). The seven sites in the Universe:

1. the extends-clause reader of a declaration (`extendsClauseOfFacts`);
2. the occurrence's sealed-superinterface read
   (`occurrenceHasSealedSuperinterface`);
3. the sibling sweep (`anyEntryNeverAdmitted`);
4. the candidate-validation helper (`entriesAnnotationSuspect`,
   feeding `permitsEntryValidatedIdentity`);
5. the cyclic guard's back-edge reader (`backEdgeNames`; a
   never-admitted entry is the ABSTAIN, a `null` return);
6. the facts-first implements reader (D8) — annotation disjunct
   only; the other disjuncts and the retain ride the upstream
   gates;
7. the implements-target pre-gate (D6a step 2).

Entry facts grow to carry `primitivePresent` and the entry's
annotations. Because the annotation proof needs the scanner and the
entry's file, the four-disjunct gate cannot live in the static,
scanner-free `PermitsAstIndex` accessors (whose contract is that
never-admitted detection lives there, never in per-site scans); it is a Universe-side
composition that still calls the `PermitsAstIndex` accessors in
the same method, so the routing invariant keeps holding (Open
question 3 asks the owner to rule the placement).

The textual lane's counterpart is `textualWildcardInClauses` /
`sliceContainsWildcard`: a DIRECT type-argument `?` at angle depth
1 within the clause slice (extends capped at top-level
`implements`, any slice capped at positional `permits` and the
top-level `{`; paren-shielded so an annotation argument's ternary
`?` never reads as a wildcard). Nested wildcards (`G<L<?>>`) are
legal Java and never flag. The lane has no annotation or primitive
disjunct: that is a registered residual.

### D11. The abstention tracer

`scopedAbstentionTracesTypeParameter(file, level, spelling)` —
whether an abstention traces to a TYPE-PARAMETER guard rather than
a binary-only miss. Per enclosing level, a DECLARED MEMBER hit
returns `false` (member-before-type-parameter precedence); a
method type parameter in scope at the occurrence (the transition
band) retains; a level's own or enclosing type-parameter clause
retains; an AMBIGUOUS declaration chain retains. It may only
over-retain, never falsely clear. Package-private: the supplier
side's binary-miss carve-outs share the predicate. The method is
added here (body only); its cyclic and retry callers belong to the
cyclic-guard slice.

### D12. Back-edge and extends readers

- `backEdgeNames(scanner, supertype)` — the cyclic guard's reader
  of the supertype's own direct extends names. Facts-first: parse
  errors in the header → `null` (abstain); an interface supertype's
  extends rides its IMPLEMENTS entries (javac's representation); a
  never-admitted entry → `null`; extractable entries yield names.
  Textual fallback: a direct wildcard in the extends slice →
  `null`. `null` is the guard's fail-closed polarity; the signature
  grows the scanner.
- `extendsClauseOfFacts` and its caller `extendsClauseOfDeclaration`
  grow `scanner` + `file` for the same gate.

### D13. Visibility seams

The supplier side consumes seven Universe members that become
package-visible, visibility-only (no body change):
`parsedFactsAt`, `typeKind`, `superclassIsSealed`,
`superclassIsFinal`, `compatibleSuperclassKind`, `isDirectMemberOf`,
`samePhysicalFile`. (The first five serve this design's consults;
`isDirectMemberOf` and `samePhysicalFile` are consumed by the
supplier side and the wiring slice — a cut-time check confirms each
has a consumer.)

## Non-goals

- The supplier-lane PREDICATES (`hierarchyEdgesValid`, the
  accessibility/`final`/kind gates, the resolution rung): the
  Universe consults are the seam; the predicate wiring is the
  supplier-predicate slice's.
- The binding model and the annotation-target proof itself:
  consumed (binding-001/002), not re-derived.
- A binary (classpath) sealed superclass: sealed-binary admission
  is not modeled.
- Named-module admission: a qualified cross-package permits entry
  retains (D7).
- The cyclic/retry callers of the abstention tracer (D11 adds the
  method only).
- The occurrence-lane cross-file permits skip; the
  `cyclicPairWithOccurrence` naive split and implicit-class
  top-level body (Residuals).

## Interfaces

**Exposes** (consumed by the supplier-predicate slice):
`supplierEdgeValid`, `sealedSuperinterfaceAdmits` (both the
threaded and the convenience overload), `implementsNames`,
`implementsNamesFactsFirst`, `preparedHeaderOf`,
`declaresNonSealed`, `declaresRecordOrEnum`, `isAnnotationType`,
`textualWildcardInClauses`, `sliceContainsWildcard`,
`nearestPreKeywordTokenIsAt`, `scopedAbstentionTracesTypeParameter`,
and the D13 widened members.

**Consumes** (the landing owner of each helper is Open questions
4 and 5):
- the entry-annotation proof (binding-002's verdict surface) via
  `entryAnnotationsProven(scanner, file, annotations)`; the
  gate's four-disjunct composition is D10.
- the supplier side's `superclassEdgeAccessible` (D6a step 4) and
  `anySourceDeclaration` (D6's unresolvable-implements arm).
- `PermitsAstIndex.TypeFacts`, `SupertypeEntry`, and the static
  `anyNeverAdmitted` / `admissibleEntries` accessors.

**Invariants the consumers pin:**
- the accessor-routing cell: every raw `implementsEntries()` /
  `extendsEntries()` read co-occurs, in the same method, with a
  `PermitsAstIndex.anyNeverAdmitted` or `admissibleEntries` call,
  or sits on the cell's allowlist — D10's gate must satisfy it.
- scan-global diagnostics: this design adds NO diagnostics.
  (A diagnostic added here would downgrade certainty for the whole
  scan.)

## Alternatives considered

1. **Re-derive the entry-annotation proof inside the Universe.**
   Rejected: a second proof drifts from the binding model's; the
   verdict is the single decision point.
2. **Grow the static `PermitsAstIndex` accessors with a scanner
   parameter.** Rejected as the default: the index is scanner-free
   parse output, and its contract is that never-admitted detection
   lives there; coupling it to the scanner crosses the layer. Kept
   as an owner choice (Open question 3).
3. **Keep the all-kind `final` read and add a per-kind guard only on
   the supplier lane.** Rejected: the modifier reader is shared by
   the occurrence and sibling lanes; a lane-local guard leaves the
   same false admission live on the others. The matrix is one
   shared read.
4. **Treat a permits-omitted cross-file sealed superclass as
   admitting (module-wide inference).** Rejected: refuted by a javac
   probe (pinned 17.0.21.1+2) — the inference is same-unit only.
5. **Drop a never-admitted entry and validate the siblings.**
   Rejected: a dropped rejector fabricates a sealed fact over
   javac-rejected source (D10).
6. **Match permits entries by `$`-render or package+simple
   recombination.** Rejected: a literal `$` in an identifier
   mis-splits; resolution by declaration identity replaces it (D7).
7. **Hand-rolled reads for the textual lane's syntax.** The
   textual lane exists only as the fallback for index-unowned
   files; where the index owns the file the read is javac's. The
   textual readers new here (`clauseNames`, `implementsNames`,
   `textualWildcardInClauses`, `sliceContainsWildcard`,
   `nearestPreKeywordTokenIsAt`, the permits-slice helpers, and the
   `non-sealed` word match in `declaresNonSealed`) are hand-rolled
   header scans. AGENTS.md's parser-selection ruling requires an
   owner-receipted justification per site (Open question 8).

## Requirements

1. **R1.** No consult returns `true` from a skipped, unreadable, or
   errored check. A parse error in a consulted SUPERTYPE or target
   header window, a missing declaration, or an ambiguous chain
   retains.
2. **R2.** The modifier read is per kind (D2); an interface is never
   admitted on `final`; a class is admitted on `final`/`sealed`/
   `non-sealed`; record/enum are implicitly admitted.
3. **R3.** An edge to a sealed supertype admits only when the
   prefix is a permitted subtype by DECLARATION IDENTITY, with every
   permits entry valid and distinct; the whole clause is judged.
4. **R4.** A prefix must be permitted by EVERY resolved sealed
   direct supertype (superclass AND superinterfaces); an undecidable
   name beside an admitting one retains.
5. **R5.** The never-admitted-entry gate (D10) applies at every
   supertype-entry reader that could otherwise clear, on both lanes
   where the lane can see the shape.
6. **R6.** Cross-file permits-omitted retains; same-file
   permits-omitted infers through the sibling sweep.
7. **R7.** Clause readers cap slices at `permits`, top-level `{`, and
   (for extends) top-level `implements`.
8. **R8.** The prepared header is built once per prefix and
   threaded; a consult called with a prepared header never rebuilds
   it (the convenience overload builds its own when passed none).
9. **R9.** The design adds no scan diagnostics; the
   accessor-routing invariant keeps holding.
10. **R10.** Visibility widenings (D13) change no body.

## Acceptance cells

Batteries: ODSR = `WildcardOnDemandSupplierRungTest` (the
Universe-predicate cells only); KMX = `WildcardSealedModifierKindMatrixTest`;
NAR = `NeverAdmittedEntryRoutingTest`; PIM =
`PermitsIndexSiblingMigrationTest` and
`PermitsIndexQualifiedMigrationTest`. Cell names are the reference
battery's; fixtures are re-derived at the red commit.

| Cell | Battery | Expected verdict |
|---|---|---|
| `finalInterfaceSubinterfaceAbstains` | KMX | retain (interface+`final`) |
| `finalClassSubinterfaceControlResolves` | KMX | admit (class+`final`) |
| `nonSealedInterfaceSubinterfaceControlResolves` | KMX | admit |
| `enumPrefixImplementsSealedResolves`, `recordPrefixImplementsSealedResolves` | KMX | admit (implicit final) |
| `permitsOnOrdinaryInterfaceRetains` | ODSR | retain (`permits` without `sealed`) |
| `permitsOnOrdinaryInterfaceOriginalShapeRetains` | ODSR | retain |
| `literalDollarPermittedEntryMisSplitRetains` | ODSR | retain (no naive split) |
| `dottedPermittedEntryAdmits` | ODSR | admit |
| `sameFilePermitsOmittedPlainSiblingRetains` | ODSR | retain (plain sibling flips the unit) |
| `sameFilePermitsOmittedArraySiblingRetains` | ODSR | retain |
| `wildcardArgumentBackEdgeRetains` | ODSR | retain (back-edge abstain) |
| `qualifiedBackEdgeSameFileCycleRetains` | ODSR | retain |
| `undecidableSuperinterfaceBesideAdmittingRetains` | ODSR | retain (D6 step 5) |
| `implementsSliceEndsBeforePermitsClause` | ODSR | admit (the slice ends at `permits`, D8) |
| `sealedSuperclassAdmittingWithNonAdmittingSuperinterfaceRetains` | ODSR | the superinterface half retains beside an admitting superclass (D6) |
| `unpermittedSealedSuperclassRetainsSupplier` | ODSR | retain |
| `sameFileSealedSuperinterfaceShapes` | ODSR | per-shape (D6) |
| `classTargetInImplementsListRetains` | ODSR | retain (D6a step 3) |
| `wideSeparatedAtInterfaceWalkPins` | ODSR | per D9 (`@` separate token) |
| cross-file facts-first arm: the parsed permits presence decides on a facts-owned supertype | ODSR | cell authored at the red commit |
| `interface I extends A implements B`: the extends slice stops at `implements` | ODSR | Universe-level reader cell authored at the red commit (the reference cell asserts the whole-edge predicate and belongs to the supplier-predicate slice) |
| routing: raw `implementsEntries()`/`extendsEntries()` reads co-occur with the gate | NAR | passes with the gate in place |
| PIM `@Deprecated` entry replaced by a TYPE_USE-targeted marker | PIM | the gate retains `@Deprecated` entries; the migration cells keep their intent |

A cell that does not fail on the pre-change tree pins nothing.

## Open questions

1. **Size and split.** The measured estimate (Budget) exceeds the
   ~2k loop-risk threshold on both raw and code lines. The owner
   rules the split. Candidate seams: (a) the permits/admission
   machinery (D7, D8, D9, D11) vs the consumer-site wiring (D3–D6,
   D10, D12) vs the cells; (b) one PR with the overage receipted;
   (c) another cut. The draft does NOT choose.
2. **OWNER-VETO FLAG — the partial `WildcardOnDemandSupplierRungTest`
   carve.** The reference battery is one class of 138 cells. 93 cells
   assert through the supplier-lane predicates (`hierarchyAdmits`,
   `inheritedGatesAdmit`) and belong to the supplier-predicate slice; 39 call the
   Universe consults directly; one is pure Universe; five are seam
   cells. This slice would CREATE the class with only the
   Universe-predicate cells and the supplier-predicate slice would EXTEND it. The
   owner may veto the partial class; the alternative is a
   Universe-only class under another name.
3. **Where the four-disjunct gate lives.** Compose it Universe-side
   (this draft's default) or grow the accessors? Either must keep
   the routing cell (NAR) green (it accepts only the
   `PermitsAstIndex` accessors or an allowlist row, and the
   allowlist entry for the deeper-hierarchy site is affected). The
   index's own contract says never-admitted detection lives there.
4. **The landing list is not closed under calls.** The issue lists
   the Tier-1 methods; they call helpers it does not name: the
   per-target gate and its pre-gates, `unresolvableImplementsRetains`,
   the textual wildcard pair, the same-file arm, the qualified
   back-edge cycle consult, and the permits slice helpers; plus two
   Suppliers-side helpers, `superclassEdgeAccessible` (with
   `importQualifierPathAdmits`, `sameTopLevelBody`, `topLevelBodyOf`,
   `protectedAccessThroughSubclass`) and `anySourceDeclaration`.
   The supplier-predicate slice's issue lists `anySourceDeclaration`
   as its own landing, and the parent issue assigns
   `qualifiedBackEdgeCycleRetains` to the cyclic-guard slice, while
   `supplierEdgeValid` (D3) needs it: ownership conflicts. The owner
   rules who lands each.
5. **Who owns the entry-name ladder?** `entryAnnotationsProven`,
   `bareAnnotationProven`, `sentinelOrOneSegmentImportShaped`,
   `declaresTopLevelName`, `entriesAnnotationSuspect` (about 150 raw
   lines). The issue body says it carries over unchanged; the
   binding-model chain also claims it. If the model slices own it,
   this design consumes only the verdict seam (and its size drops).
   The rebuild plan names the name ladder (`sentinelOrOneSegmentImportShaped`,
   `declaresTopLevelName` and the import helpers) as riding
   unchanged with the consumer sites; the verdict-seam members
   (`entryAnnotationsProven`, `entriesAnnotationSuspect`) are the
   part still to place.
   The seam's exact signature is a cut-time check.
6. **Edits to existing tests.** Two migration test classes swap
   `@Deprecated` for a TYPE_USE marker (~57 reference-tree lines) and one rung
   test grows; every main test pinning all-kind `final` is an
   obligation to sweep. The zero-edits rule requires the plan to
   sanction each. Sizes are reference-tree measurements.
7. **Cell seam: kind-matrix assertions.** KMX's cell asserts through
   the supplier-lane predicate at the reference. Here it must
   assert at the Universe consult (or move to the supplier-predicate
   slice). The same holds for the slice-cap cell for an extends
   list followed by `implements`, which asserts through the
   whole-edge predicate at the reference.
8. **Hand-rolled textual readers.** AGENTS.md requires an
   owner-receipted justification per site that reads Java syntax
   without the parse. The NEW textual readers (Alternative 7) are
   the fallback for index-unowned files. Rule per site, or direct
   that they be replaced by parse-owned reads.
9. **Signature ripple.** `extendsClauseOfFacts` and `backEdgeNames`
   gain `scanner`, forcing one-line caller edits in methods other
   slices own. Accept as in-scope or sequence behind them?

## Residuals

Each is a deliberate non-coverage, with its reason class.

- **Named-module cross-package permits** — module status is not
  modeled; a qualified entry retains (safe direction).
- **Textual-fallback lane** — escaped keywords, annotated and
  primitive entries on index-unowned files are invisible to the
  textual reads; the miss can only retain (safe direction).
- **Class-prefix binary implements over-decline** — a class
  prefix's binary-only implements name retains; a correct DEFINITE
  becomes POSSIBLE (safe direction).
- **Entry-side class-`p` instance** — rides the unchanged
  entry-name ladder.
- **Supplier-lane duplicate-identity scope** — the supplier
  delegations mint FRESH identity sets; threading the caller's set
  would false-retain a legal `interface D extends A, B`. A
  cross-lane duplicate stays un-caught there (safe direction).
- **Cross-clause duplicate via the non-sealed branch** — the fresh
  set there does not dedup a cross-clause duplicate.
- **Unterminated-comment prefix (FAIL-OPEN)** — `isAnnotationType`'s
  textual arm and `nearestPreKeywordTokenIsAt` read `false` when the
  prefix starts inside an unterminated comment; the facts arm owns
  every parse-recoverable file and mitigates it; pinned by a cell.
- **Textual permits ENTRY read** — `permitsEntryAdmitsSupertype`
  reads the entries textually even on facts-owned files; an escaped
  `permits` keyword is invisible, so the miss can only reject.
- **Textual interface and fallback arms of `implementsNames`** — an
  escaped `implements` keyword is invisible on index-unowned files.
- **Binary sealed superclass admission** — sealed-binary is not
  modeled (scope, D3).
- **The D19/D20 family** — carried in this slice's residual
  register.
- **The occurrence-lane cross-file permits skip**, the
  **`cyclicPairWithOccurrence` naive split and implicit-class
  top-level body** — owned by the supplier-predicate slice's
  register and follow-up lanes.
- **Abstention-tracer walk** — it does not mirror the per-level
  inherited consult; that can only over-retain.

## Budget, gates

**Size estimate** (production, reference tree, the forward-port
hunks; line counts: raw = with javadoc, code = non-blank
non-comment; estimates, re-measured at cut):

| Component | Raw | Code |
|---|---|---|
| Permits machinery (D7 + header/slice helpers) | ~250 | ~150 |
| Sealed-edge and superinterface consults (D3–D6, D11) | ~730 | ~375 |
| Suppliers-side accessibility + any-source helpers | ~200 | ~130 |
| Clause readers and kind gates (D8, D9) | ~240 | ~135 |
| Entry-name ladder | ~150 | ~100 |
| Changed existing methods (D2, D10, D12) | ~250 | ~160 |
| Entry facts growth (`PermitsAstIndex`) | ~30–50 | ~15–30 |
| **Production total** | **~1.9k** | **~1.1k** |
| Tests (39+1 Universe cells and helpers, the matrix file, test edits) | ~1.4–1.6k | ~1.2k |
| **Total** | **~3.3–3.5k** | **~2.3k** |

Both columns exceed the ~2k threshold (AGENTS.md); sibling slices
were budgeted at ~1.75k and ~1.1k. See Open question 1. The
loop-shape stop applies: past ~10 CodeRabbit rounds, or rounds that
never reach zero findings, STOP and propose the split to the owner.

**Gates** — at the slice's own hash, each exits 0 and is
OWNER-WAIVABLE ONLY: `make adapter-test` (zero failures),
`make java-lint` (zero findings), `make adapter-coverage` (85%
line floor), `make supply-chain-scan`, `make license-inventory`.
Probes the plan promises run before the push. TDD is
RED → GREEN → REFACTOR → EVIDENCE per item; the OCR gate and the
saga detector run before the push; every CodeRabbit finding is
dispositioned before merge.
