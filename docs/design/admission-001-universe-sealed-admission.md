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
- rev 2 (2026-12-30): owner rulings — (a) the entry gate takes the
  annotation proof as an accessor parameter; (b) no hand-rolled
  text reads: a declaration without parsed facts retains; (c) the
  input is production code that already compiles, so malformed
  shapes are edge cases — D4–D12 rewritten facts-only, the textual
  readers and their residuals removed, no open questions remain.

## Context

The adapter answers one question for a Java application deployed in
production: given the public symbols of a dependency that are paths
to CVE-impacted code, does the application have public entry points
that consume them? Its value is the accuracy of that confirmation,
stated with explicit certainty. A retained edge downgrades a fact to
POSSIBLE; it never drops the path, so a retain costs confirmation
strength, never visibility of exposure.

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
doubt: a declaration without facts, an unresolvable target, an
entry javac would error-type, an unprovable annotation, a duplicate
or cross-package permits entry — each retains.

The authority is javac (DD-001; AGENTS.md parser-selection ruling).
`PermitsAstIndex` is javac's parse of each file; its
`TypeFacts` carry kind, modifiers, the sealed and non-sealed flags,
the permits entries, the supertype-clause entries, and the header
parse-error count. The design reads ONLY those facts. A declaration
for which the index holds no facts (the parse threw, the file is a
compact source file, or the index and the text extraction disagree
on the file's declarations) is BLIND. A blind declaration retains
(DD-002: decline on blindness); no text is read to decide a sealed
edge.

The analyzed input is production code that already compiles.
Malformed shapes — parse errors, wildcard/array/primitive
supertype entries, unproven annotations, duplicate or
cross-package permits entries, blind files — are edge cases. The
design handles each by retaining, never by interpreting the
malformed text.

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
- **Facts** — the `TypeFacts` the index holds for one declaration.
- **Blind declaration** — a declaration with no facts. Every
  consult over it retains.
- **Never-admitted entry** — a supertype-clause entry javac
  attribution-rejects regardless of what it names: a direct
  type-argument wildcard, an array, a primitive, or an annotation
  that cannot be proven legal at type-use position. The whole
  clause is error-typed; every consumer retains (D10).
- **Entry-annotation proof** — the binding-model verdict (binding-002)
  that a supertype-entry annotation is a provably legal TYPE_USE
  annotation. Consumed here, never re-derived.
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
returns `true` because a check was skipped: a blind declaration, a
parse error in the header window, a missing declaration, or an
unreadable fact returns `false`. The gate predicates (D9, D10)
invert the polarity where noted: `true` there means retain
(`declaresNonSealed` on a blind declaration or a header with parse
errors), and the back-edge reader returns `null` for abstain (D12).
A new gate may only add retains, never admissions. A consult that
reads a declaration's facts and finds none (blind) or finds header
parse errors retains; this holds for the prefix as well as the
supertype and target.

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
| unknown / not uniquely declared / blind | — | `false` |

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

1. A blind prefix or blind supertype retains.
2. An annotation-type (`@interface`) prefix retains. `@interface`
   with a supertype clause is javac-rejected; the guard sits at
   the consult's entry so the supplier lane cannot clear over what
   the predicate rejects.
3. Same physical file → the same-file arm (D5).
4. Cross-file arm. Retain on any parse error in the supertype's
   header window (a recovered header can parse `permits` back
   empty or drop the sealed flag — both fail-open).
   a. Supertype NOT sealed: a `permits` clause on it retains
      (`permits` without `sealed` is invalid); otherwise the
      prefix is judged by the superinterface consult (D6) with
      `sealedSuperclassPresent=false` — a sealed direct
      SUPERINTERFACE is a valid sealed direct supertype
      (JLS 8.1.1.2).
   b. Supertype sealed: the extending declaration must carry the
      D2 modifier, AND the permits admission (D7) must admit,
      AND the superinterface consult (D6) with
      `sealedSuperclassPresent=true` must admit. Both halves pass
      or the edge retains.

A cross-file sealed superclass that OMITS `permits` retains:
javac rejects it ("sealed class must have subclasses") when the
only subclass is in another file of the same package, and the
inference is a same-compilation-unit rule only.

### D5. The same-file arm (`sameFileSealedEdgeAdmits`)

- Supertype NOT sealed: a parse error in its header retains; a
  non-empty permits retains. Then, if the prefix has an implements
  list, the superinterface consult (D6,
  `sealedSuperclassPresent=false`); with no implements list, the
  non-sealed rule over an ordinary superclass: a `non-sealed`
  prefix retains, a plain prefix clears.
- Supertype sealed: the occurrence admission
  (`sealedPermitsOccurrence`) AND the superinterface consult
  (`sealedSuperclassPresent=true`) must both pass.

The superinterface consult runs for plain (modifier-less)
prefixes too: a plain class over a sealed superinterface is
javac-rejected ("sealed, non-sealed or final modifiers expected").

### D6. The superinterface admission (`sealedSuperinterfaceAdmits`)

Input: the prefix, the in-progress set, `sealedSuperclassPresent`,
and the shared resolved-identity set. Procedure:

1. The prefix's supertype names come from the clause reader (D8);
   an abstaining reader (blind prefix, parse error, never-admitted
   entry) retains.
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
2. Pre-gates → REJECT when the target is blind, its header has
   parse errors, its OWN supertype clause (kind-paired: an
   interface's rides the implements entries, a class's the extends
   entries) carries a never-admitted entry (D10), or it carries
   `permits` without being sealed.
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
(class, record, enum) always retains on an unresolved name (a
dangling implements name beside an admitting sealed one must
retain). An INTERFACE prefix retains when the name traces to a type
parameter in scope (`scopedAbstentionTracesTypeParameter`, D11) or
when any scanned source declares that simple name; otherwise (a
binary-only name the extends half already validated) it does not
retain. The interface exemption exists because an interface
prefix's implements read IS its extends list.

### D7. The permits admission (`permitsEntryAdmitsSupertype`)

The shared cross-file/same-file admission of ONE sealed supertype
against the prefix, over the supertype's parsed permits entries:

1. A blind supertype retains.
2. Same physical file AND the supertype's permits is omitted:
   the answer is the same-unit inference (`inferredPermitsAdmit`,
   the occurrence-and-sibling sweep; a plain sibling flips the
   whole unit). An explicit clause on the same file proceeds to 3.
3. No permits entries, or any entry marked malformed → retain.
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

### D8. Clause reader

`implementsNames(scanner, prefix)` — the prefix's supertype-clause
names, read from the parsed kind-paired entries: an interface
prefix's supertypes ride its extends entries (javac's
representation puts them in the implements list; the reader
follows the facts' own pairing), a class-family prefix's ride its
implements entries (the extends half owns the superclass edge).
The reader ABSTAINS (the caller retains) when the prefix is blind,
its header has parse errors (this covers an interface declaring
both clauses, which javac rejects at parse), or any kind-paired
entry is never-admitted (D10). Otherwise it returns the
extractable entries' spellings.

### D9. Declaration-kind gates

All three read the declaration's facts; a blind declaration
retains (`false` for the admission gates, `true` for
`declaresNonSealed`).

- `declaresRecordOrEnum(file, start)` — the parsed kind is
  RECORD or ENUM (implicitly final: JLS 8.9/8.10).
- `isAnnotationType(file, start)` — the parsed kind is
  ANNOTATION_TYPE (javac's `Tree.Kind` is authoritative and sees an
  escaped `\u0040interface`).
- `declaresNonSealed(file, start)` — a parse error in the header
  reads `true` (retain; a misread `false` would clear the
  non-sealed rule over rejected source); otherwise the parsed
  `non-sealed` flag.

### D10. The never-admitted-entry gate

A supertype-clause entry is never admitted when ANY of:
`wildcardPresent`, `arrayPresent`, `primitivePresent`, or its
annotations are not proven (entry-annotation proof). The whole
clause is then error-typed and the consumer retains: a consumer
never drops the entry and validates the live siblings alone (a
dropped rejector fabricates a sealed fact over rejected source).

**The gate is the accessors' contract.** `PermitsAstIndex`'s
`anyNeverAdmitted` and `admissibleEntries` take the annotation
proof as a parameter: a predicate over an entry's annotations that
the caller builds from the scanner and the entry's file. The index
stays scanner-free (the predicate is a functional argument), and
never-admitted detection stays in one place. A call site cannot
compile without supplying the proof, so no site can omit the
annotation disjunct. The raw `implementsEntries()` /
`extendsEntries()` reads keep the existing routing rule (see Interfaces):
each reader outside the index routes through an accessor in the
same method, or sits on the PRESENCE allowlist.

Entry facts grow to carry `primitivePresent` and the entry's
annotations.

The sites that read supertype entries and would otherwise clear,
each routing through the accessor with the proof:

1. the extends-clause reader of a declaration (`extendsClauseOfFacts`);
2. the occurrence's sealed-superinterface read
   (`occurrenceHasSealedSuperinterface`);
3. the sibling sweep;
4. the candidate-validation helper feeding
   `permitsEntryValidatedIdentity`;
5. the cyclic guard's back-edge reader (`backEdgeNames`; a
   never-admitted entry is the ABSTAIN, a `null` return);
6. the clause reader (D8);
7. the implements-target pre-gate (D6a step 2).

Nested wildcards (`G<L<?>>`) are legal Java and never flag; only a
DIRECT type-argument wildcard does.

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
  of the supertype's own direct extends names, over its facts.
  Blind or a parse error in the header → `null` (abstain); an
  interface supertype's extends rides its IMPLEMENTS entries
  (javac's representation); a never-admitted entry → `null`;
  otherwise the extractable entries' names. `null` is the guard's
  fail-closed polarity; the signature grows the scanner.
- `extendsClauseOfFacts` and its caller `extendsClauseOfDeclaration`
  grow `scanner` + `file` for the same gate.

### D13. Visibility seams

The supplier side consumes seven Universe members that become
package-visible, visibility-only (no body change):
`parsedFactsAt`, `typeKind`, `superclassIsSealed`,
`superclassIsFinal`, `compatibleSuperclassKind`, `isDirectMemberOf`,
`samePhysicalFile`.

## Non-goals

- Reading Java syntax from text. The design adds no textual
  reader; the Universe's existing textual fallbacks on the
  occurrence and sibling lanes are untouched.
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
`supplierEdgeValid`, `sealedSuperinterfaceAdmits`, `implementsNames`,
`declaresNonSealed`, `declaresRecordOrEnum`, `isAnnotationType`,
`scopedAbstentionTracesTypeParameter`, and the D13 widened members.
The two `PermitsAstIndex` accessors change signature (D10).

**Consumes:**
- the entry-annotation proof (binding-002's verdict surface) via
  `entryAnnotationsProven(scanner, file, annotations)`: true only
  when every annotation is proven legal at type-use position;
  false otherwise.
- the supplier side's `superclassEdgeAccessible` (D6a step 4) and
  `anySourceDeclaration` (D6's unresolvable-implements arm).
- `PermitsAstIndex.TypeFacts`, `SupertypeEntry`, `PermitsEntry`.

**Invariants the consumers pin:**
- the accessor-routing cell: every raw `implementsEntries()` /
  `extendsEntries()` read outside the index co-occurs, in the same
  method, with a `PermitsAstIndex.anyNeverAdmitted` or
  `admissibleEntries` call, or sits on the cell's allowlist (the
  PRESENCE reader, where the raw list is the point).
- scan-global diagnostics: this design adds NO diagnostics.
  (A diagnostic added here would downgrade certainty for the whole
  scan.)

## Alternatives considered

1. **Re-derive the entry-annotation proof inside the Universe.**
   Rejected: a second proof drifts from the binding model's; the
   verdict is the single decision point.
2. **Gate placement.**
   - A Universe helper wrapping the accessor plus the proof:
     rejected — the routing cell only requires an accessor call, so
     a site could call the accessor alone and skip the annotation
     disjunct silently (the enumeration-by-memory failure the cell
     exists to stop).
   - The index depending on the scanner: rejected — it couples
     parse output to scan context.
   - Computing the proof at index-build time: rejected — resolving
     an annotation needs cross-file scan context the parse lacks.
   - Chosen (D10): the accessor takes the proof as a parameter.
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
7. **A textual fallback reader for blind declarations.** Rejected
   (owner ruling): hand-rolled reads of Java syntax are a standing
   bug surface (DD-001; AGENTS.md parser-selection ruling). A blind
   declaration retains (DD-002). The cost is POSSIBLE instead of
   DEFINITE on files the index cannot serve, an edge case for
   production code.

## Requirements

1. **R1.** No consult returns `true` from a skipped, unreadable, or
   errored check. A blind declaration, a parse error in a consulted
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
5. **R5.** The never-admitted-entry gate (D10) is reached only
   through the accessors, which take the annotation proof; every
   supertype-entry reader that could otherwise clear routes through
   them.
6. **R6.** Cross-file permits-omitted retains; same-file
   permits-omitted infers through the sibling sweep.
7. **R7.** No consult reads Java syntax from text.
8. **R8.** The design adds no scan diagnostics; the accessor-routing
   invariant keeps holding.
9. **R9.** Visibility widenings (D13) change no body.

## Acceptance cells

Batteries: ODSR = `WildcardOnDemandSupplierRungTest` (the
Universe-predicate cells only); KMX = `WildcardSealedModifierKindMatrixTest`;
NAR = `NeverAdmittedEntryRoutingTest`; PIM =
`PermitsIndexSiblingMigrationTest` and
`PermitsIndexQualifiedMigrationTest`. The cell names below identify
the cells the design requires; each fixture is derived from the
shape the cell's name and verdict describe.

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
| `implementsSliceEndsBeforePermitsClause` | ODSR | admit (a class with implements then permits-bearing supertype) |
| `sealedSuperclassAdmittingWithNonAdmittingSuperinterfaceRetains` | ODSR | the superinterface half retains beside an admitting superclass (D6) |
| `unpermittedSealedSuperclassRetainsSupplier` | ODSR | retain |
| `sameFileSealedSuperinterfaceShapes` | ODSR | per-shape (D6) |
| `classTargetInImplementsListRetains` | ODSR | retain (D6a step 3) |
| an interface declaring both `extends` and `implements` (javac parse error) | ODSR | retain (D8) — cell to be authored |
| a blind prefix, and a blind supertype (compact source file) | ODSR | retain (D1, D4) — cells to be authored |
| a primitive supertype entry; an unproven-annotation entry | ODSR | retain (D10) — cells to be authored |
| routing: raw `implementsEntries()`/`extendsEntries()` reads route through the proof-taking accessors | NAR | passes; an accessor call without the proof does not compile |
| PIM `@Deprecated` entry replaced by a TYPE_USE-targeted marker | PIM | the gate retains `@Deprecated` entries; the migration cells keep their intent |

A cell that does not fail without the design pins nothing.

## Open questions

None.

## Residuals

Each is a deliberate non-coverage, with its reason class.

- **Blind declarations** — a declaration without facts (the parse
  threw, a compact source file, index/text disagreement) retains;
  DEFINITE becomes POSSIBLE (safe direction; an edge case for
  production code).
- **Named-module cross-package permits** — module status is not
  modeled; a qualified entry retains (safe direction).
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

**Ceiling.** The review-loop stop condition of AGENTS.md applies:
past ~10 CodeRabbit rounds, or rounds that never reach zero
findings, STOP and propose a split to the owner.

**Gates** — at the implementation's own hash, each exits 0 and is
OWNER-WAIVABLE ONLY: `make adapter-test` (zero failures),
`make java-lint` (zero findings), `make adapter-coverage` (85%
line floor), `make supply-chain-scan`, `make license-inventory`.
