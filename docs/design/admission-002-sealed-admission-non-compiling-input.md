# The Universe's Sealed-Hierarchy Admission — Non-Compiling-Input Extension (#464)

Status: ACCEPTED (owner ratified by merging PR 481 — 2026-12-31)
Deciders: @jordigilh
References: admission-001 (the core this extends), issue
#464, issue #428 (the parent; its comment-recorded owner rulings),
issues #399, #400, #404 (the sealed-lane defects whose cells this
extension closes), issues #429, #430, issue #448, PLAN-428-REBUILD
(§7 residuals), binding-001, binding-002, conventions-001,
conventions-002, DD-001 (javac-first resolution), DD-002 (the
fallback lane declines on blindness)

## Changelog

- rev 1 (2026-12-30): split out of admission-001 rev 2 — the full
  per-shape design (modifier matrix, per-target gates,
  never-admitted entries, permits admission), kept as the extension
  for input that does not compile or is not production-shaped;
  the fresh-eyes review's findings applied — owner direction
  in-session.
- rev 2 (2026-12-31): D2 requires exactly one legal modifier (a record or
  enum: none illegal); D3 item 4 and D6 step 4 route classpath
  supertypes through the classpath-supertype rule (class bytes of a
  JDK type from `jrt:/`); D7 step 5 checks every permits entry's
  modifier and blindness; cell fixtures isolate the cited condition —
  CodeRabbit review findings and owner ruling in-session.
- rev 3 (2026-12-31): one modifier rule — the prefix's legality is
  read through the D2 matrix alone (no `declaresRecordOrEnum`
  disjunct); D2 gains the receipt that the rule loses a correct
  DEFINITE on compiling input only on a render collision; D6 step 2 and D6a step 6 aligned; D7
  step 2 reads the matrix on siblings and retains on any unreadable
  declaration of the unit; the inference fixture states a sealed type with no
  permits clause; the record and enum cells rewritten — CodeRabbit
  review findings.
- rev 4 (2026-12-31): the `declaresRecordOrEnum` predicate, named in the
  issue's landing list, is dropped — it has no consumer: owner ruling
  in-session.
- rev 5 (2026-12-31): the D2 matrix reads `abstract` — a class
  `abstract final`, an enum or record `abstract` reads `false`; D7
  step 2 defers its sibling shapes to D2; D2 also reads a modifier
  outside the type-modifier set (D2) or conflicting access modifiers as
  `false`
  and states `abstract` orthogonality; R2, cells and Residuals follow;
  cells pair the shapes with the admit control — CodeRabbit review
  findings.
- rev 6 (2027-01-01): status flip DRAFT → ACCEPTED — the owner
  ratified by merging PR 481 (2026-12-31). ACCEPTED records the
  design's ratification; the implementation stays deferred
  (PLAN-464-EXT).

## Context

This extension covers what the core (admission-001) deliberately
does not: source that javac rejects, or legal shapes no
production code uses. It is additive: every consult here holds only when the core's
consult holds (`supplierEdgeValid` for the superclass edge,
`superinterfaceEdgesValid` for the superinterface edges,
`declarationReadable` for every declaration it reads) AND its own
checks pass, so every gate here only adds retains.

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
(DD-002: decline on blindness). The extension adds no text
read; reused bodies that carry a textual arm are reached only after
the blind retain (D4 step 1, D6 step 1, D6a step 2, D7 steps 2 and 5).

The core assumes production code that already compiles. This
extension drops that assumption and handles each malformed shape —
parse errors, wildcard/array/primitive supertype entries, unproven
annotations, duplicate or cross-package permits entries, blind
files — by retaining, never by interpreting the malformed text.

The Universe's existing sealed machinery covers the occurrence
and sibling lanes (the same-file `permits` occurrence, the
sibling sweep, the parsed modifier read). This design adds the
SUPPLIER-LANE sealed admission on top of it and makes the
modifier read per-kind.

## Terminology

- **Prefix** — the resolved type whose hierarchy is being judged
  (the extending/implementing declaration).
- **Supertype** — a resolved type named by the prefix's extends or
  implements clause.
- **Edge** — one prefix→supertype link.
- **Admission** — the verdict that an edge is legal: over a sealed
  supertype, the prefix is a permitted subtype of it and carries a
  legal modifier; over any other supertype, no sealed rule is
  violated.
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
- **Sibling** — a declaration in the sealed type's file whose
  supertype clause names and resolves to it (a direct subtype).
- **Flip** — the same-unit inference returns retain for the whole
  file.
- **Permits-omitted inference** — a same-compilation-unit sealed
  type that omits `permits` permits every direct subtype in the
  unit (JLS 8.1.6); not valid across files.
- **Directional consult** — an admission that decides ONE prefix:
  the supertype's permitted list is read only to validate the clause
  and locate the prefix, never to admit a different subtype.

## The design

### D1. Verdict polarity

Every ADMISSION predicate (D3–D7) returns `true` only when it can
PROVE the edge legal, by the checks this design specifies (the
Residuals list what it does not cover). `false` means retain. No admission predicate
returns `true` because a check was skipped: a blind declaration, a
parse error in the header window, a missing declaration, or an
unreadable fact returns `false`. The gate predicates (D9, D10)
invert the polarity where noted: `true` there means retain
(`declaresNonSealed` and `isAnnotationType` on a blind declaration,
`declaresNonSealed` also on a header with parse errors), and the back-edge reader returns `null` for abstain (D12).
A new gate may only add retains, never admissions. A consult that
reads a declaration's facts and finds none (blind) or finds header
parse errors retains; this holds for the prefix as well as the
supertype, the target, and every sibling and permits entry it reads.

### D2. The per-kind modifier matrix

`extendingDeclarationHasSealedModifier(file, declaredName)` reads
the PREFIX's (extending declaration's) sealed-hierarchy modifier per
declaration kind; the unique-declaration lookup on the declared name
returns `false` before the kind check when it fails:

| Kind | Sealed-hierarchy modifier | Read |
|---|---|---|
| class | `final`, `sealed`, `non-sealed` | explicit; a header carrying two or more of them (`final non-sealed`, `sealed final`), or `abstract` together with `final`, reads `false` |
| interface | `sealed`, `non-sealed` | explicit; `final` is not a legal interface modifier, so a header carrying `final`, or both `sealed` and `non-sealed`, reads `false` |
| record | implicit final (an explicit `final` is legal) | `true` when it carries none of `sealed`, `non-sealed`, `abstract`; otherwise `false` |
| enum | implicit final | `true` when it carries none of `final`, `sealed`, `non-sealed`, `abstract`; otherwise `false` |
| unknown / not uniquely declared | — | `false` |

Every row also applies the allow-list below.

The matrix reads the declaration's parsed modifier set (the facts'
`flags` carry `abstract` and `final`; `sealed` and `non-sealed` are
facts of their own). javac reports `abstract` with `final` on a class,
and `abstract` on an enum or record, at class enter, not at parse
(`JavacTask.parse()` reports no error for them; javac 17.0.21.1
probes), so the core's `declarationReadable` (admission-001 D2: facts
present, no header parse error) does not reject them and, against a
sealed target, the matrix is the only catch.

`abstract` is otherwise orthogonal: `abstract` with exactly one of
`sealed`/`non-sealed` on a class or interface reads `true`. A
declaration also reads `false` when its `flags` hold any of
`synchronized`, `native`, `transient`, `volatile` or `default` (every
`javax.lang.model` `Modifier` outside public/protected/private/static/
abstract/final/strictfp/sealed/non-sealed; `sealed` and `non-sealed`
are read by the rows above, never by this list), or two of
`public`/`protected`/`private`; javac rejects each at class enter on
every kind and position. These five modifiers and the access pair
are the complete allow-list check.

A blind declaration never reaches this read: the consults retain
first (D4 step 1, D6 step 1, D6a step 2, D7 steps 2 and 5), so the
reader's own textual arm is unreachable from the supplier lane.

`final` is accepted for classes and records only; `abstract` for
classes (never with `final`) and interfaces only. The reader is
shared with the occurrence and sibling lanes: `final` is not a legal
modifier for an interface or an enum.

Modifier legality is read through this matrix alone — for the
prefix at D4 step 4b, D5, D6 step 2 and D6a step 6, and for a
sibling or permits entry at D7 steps 2 and 5 — with no disjunct that
could turn a `false` into a `true`. A failed unique-declaration
lookup reads `false`, which retains wherever the modifier is
consulted (D1).

That loses a correct DEFINITE on compiling input only on a render
collision (javac 17.0.21.1 probes). The matrix result is consumed only against a sealed target.
javac rejects every local type that extends a sealed type — a local
class, record or interface ("local classes must not extend sealed
classes"), a local enum ("class is not allowed to extend sealed
class … not listed in its permits clause") — so the prefix is not
local. The lookup is keyed by the declared name (the binary-style
render), so for a non-local declaration it fails over a duplicate of
that name, which javac rejects (`duplicate class: p.R`; nested:
`record R is already defined in class A`; a nested `A.B` beside a
top-level `A$B`: `duplicate class: A.B`), or over a render
collision: a local type's `$`-ordinal render can equal a
literal-`$` top-level name (top-level `A$1B` beside a local `B` in
`A`) and still compile. The colliding non-local type can be a legal
prefix; it retains. That is the only correct DEFINITE this rule
loses on compiling input (Residuals). For a sibling or permits entry
the declaration is in hand: the same rows apply without a lookup.

`sealed` or `non-sealed` on a record is a javac parse error
(`JavacTask.parse()` reports it with no attribution), so the
header-parse-error retain (D1) catches it first and the record row's
`sealed`/`non-sealed` arm is defense in depth. `final`, `abstract`,
`sealed` or `non-sealed` on an enum, and `abstract` on a record, parse
cleanly and are rejected at class enter, so the enum row and the
record row's `abstract` arm are the sole catch.

### D3. The supplier-edge consult

`supplierEdgeValid(scanner, prefix, supertype, inProgress)` (the
four-argument form of the core's three-argument consult, which it
calls first) is the single entry the supplier lane calls for the prefix's SUPERCLASS
edge. It is valid iff ALL of:

0. the core's `supplierEdgeValid` holds;
1. no direct cyclic pair with the occurrence (`cyclicPairWithOccurrence`);
2. no qualified back-edge cycle (`qualifiedBackEdgeCycleRetains`);
3. for a SOURCE-resolved superclass: the sealed-edge admission (D4)
   admits;
4. for a CLASSPATH-resolved superclass: the classpath-supertype rule
   (D6: not sealed → skip; sealed or unreadable → retain) holds AND
   the superinterface consult (D6, `sealedSuperclassPresent=false`)
   admits, so a `non-sealed` prefix retains (an ordinary classpath
   superclass is no sealed direct supertype, D6 step 5) and a plain
   prefix over a sealed superinterface is rejected (D6a step 6).

Items 1–3 judge a SOURCE superclass; item 4 judges a classpath one.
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
   b. Supertype sealed: the extending declaration must read legal by
      the D2 matrix, AND the permits admission (D7) must admit,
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
  (`sealedPermitsOccurrence`: the prefix reads legal by D2, and D7
  steps 1–6 admit) AND the superinterface consult
  (`sealedSuperclassPresent=true`) must both pass.

The superinterface consult runs for plain (modifier-less)
prefixes too: a plain class over a sealed superinterface is
javac-rejected ("sealed, non-sealed or final modifiers expected").

### D6. The superinterface admission (`sealedSuperinterfaceAdmits`)

Input: the prefix, the in-progress set, `sealedSuperclassPresent`,
and the shared resolved-identity set. The core's
`superinterfaceEdgesValid` must hold first. Procedure:

1. The prefix's supertype names come from the clause reader (D8);
   an abstaining reader (blind prefix, parse error, never-admitted
   entry) retains.
2. Compute the prefix's `modifierLegal`: the D2 matrix reads `true`
   (its record and enum rows included); a failed unique-declaration
   lookup reads `false`. It is consumed only at D6a step 6 (a sealed
   target); a prefix with no sealed target is not retained for its
   modifier here.
3. For each name: resolve in the IMPLEMENTS context (the kind
   gate skipped — an interface target in the extends context
   abstains at the rung's kind guard, a probe-verified divergence).
   An unresolved or abstaining name: if
   `unresolvableImplementsRetains` says retain, record
   `sawUndecidable` and continue.
4. A name resolved to a SOURCE declaration is judged by the
   per-target gate (D6a). A name resolved on the classpath is judged
   by the classpath-supertype rule below: not sealed → SKIP; sealed
   or unreadable → REJECT.
5. Verdicts combine: any REJECT retains; `sawUndecidable` retains
   BEFORE any admitting sealed supertype is credited (an admitting
   supertype beside an undecidable one does not validate past it);
   any ADMIT clears; with a sealed superclass present the
   superinterface half clears (the non-sealed fallback rides the
   superclass admission and is not re-applied); otherwise the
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
   nothing). SKIP is licensed only by parsed facts that say the
   target is not sealed; a blind target never reaches this step
   (step 2 rejects it), so a keyword the parse sees (an escaped
   `\u0073ealed` included) is never read as ordinary by this
   consult.
6. Target sealed: the prefix's `modifierLegal` must hold (else
   REJECT), and the permits admission (D7) must admit (else REJECT).
   Otherwise ADMIT. The prefix must be a permitted subtype of EVERY
   resolved sealed direct supertype: a single non-admitting one
   retains.

`unresolvableImplementsRetains(name)` — one rule for every prefix
kind (class, record, enum, interface). A name that the resolution
cannot place retains when ANY of: it traces to a type parameter in
scope (`scopedAbstentionTracesTypeParameter`, D11); any scanned
source declares that simple name (the resolution failed over a name
the sources do declare); or it resolves to neither a source
declaration nor a classpath type (the existing binary probe; a
dangling name, or a partial scan).

The classpath-supertype rule applies to every supertype name that
resolves on the classpath (the JDK or a dependency archive), whether
a superclass or a superinterface. The supertype's class file is read
for its `PermittedSubclasses` attribute by an existing class-file
parser (the parser-selection ruling: no hand-rolled read). The
bytes of a JDK type come from the analysis JVM's `jrt:/` file system;
those of any other classpath type from the application-class
directory or dependency archive entry that holds it. The
supertype is:

- not sealed (no attribute) → skipped; it contributes nothing, as an
  ordinary supertype does at D6a step 5;
- sealed (attribute present) → RETAINS: admitting a prefix against a
  classpath sealed supertype's permitted set is not modeled;
- unreadable (the class file cannot be read or parsed) → RETAINS.

An admitting sealed source supertype therefore never clears a prefix
beside an unproven classpath supertype. Retaining on every
classpath-resolved name was rejected: it over-declines every type
that extends or implements a library interface such as
`java.io.Serializable`, which carries no `PermittedSubclasses`.

### D7. The permits admission (`permitsEntryAdmitsSupertype`)

The shared cross-file/same-file admission of ONE sealed supertype
against the prefix, over the supertype's parsed permits entries:

1. A blind supertype, or one whose header has parse errors,
   retains.
2. Same physical file AND the supertype's permits is omitted:
   the answer is the same-unit inference (`inferredPermitsAdmit`,
   the occurrence-and-sibling sweep). Before any sibling is
   classified, every declaration of the unit other than the
   supertype and the prefix that is not readable (core D2), or whose
   supertype clause carries a never-admitted entry (D10 item 3),
   flips the whole unit: a recovered header can drop the clause entry
   that would mark it a sibling, and a blind declaration must not
   reach a textual arm. Then a sibling whose header reads `false` by
   the D2 matrix (D2 lists the shapes) flips the whole unit; a
   declaration that does not name the sealed type is not classified.
   An explicit clause on the same file proceeds to 3.
3. No permits entries, or any entry marked malformed → retain.
4. The prefix's own identifier comes from its DECLARATION
   (`declarationInfoOf`); a missing declaration retains. A naive
   split of the declared name is never used: a literal `$` inside
   an identifier mis-splits.
5. Every permits entry must resolve (`permitsEntryIdentity`) to a
   distinct direct subtype in the sealed declaration's
   same-package universe. An unresolvable, cross-package, or
   duplicate entry invalidates the WHOLE clause (javac rejects the
   list) — never a definite over it. Each resolved entry's
   declaration must also carry a legal modifier for its kind (the D2
   matrix): a plain or otherwise illegal entry invalidates the WHOLE
   clause, as the same-unit inference does at step 2. A resolved
   entry whose declaration is blind, or whose header has parse
   errors, invalidates the WHOLE clause too; this retain precedes
   the D2 read.
6. The prefix is admitted iff the entry that matches one of its
   admissible spellings RESOLVES to the prefix's own declaration
   (a same-simple-name nested sibling matching `permits Child` is
   the top-level `Child`, never the prefix). Admissible spellings:
   simple name, dotted form, package-relative form. The
   `$`-render forms and package+simple recombinations are DROPPED.

### D8. Clause reader

`implementsNames(scanner, prefix)` — the prefix's supertype-clause
names, read from the parsed kind-paired entries: an interface
prefix's supertypes ride the facts' IMPLEMENTS entries (javac's
representation of its `extends` list), and a class-family
prefix's ride its implements entries too (its extends entry is the
superclass edge, owned elsewhere).
The reader ABSTAINS (the caller retains) when the prefix is blind,
its header has parse errors (this covers an interface declaring
both clauses, which javac rejects at parse), or any kind-paired
entry is never-admitted (D10). Otherwise it returns the
extractable entries' spellings.

### D9. Declaration-kind gates

Both read the declaration's facts. A blind declaration reads
retain: `true` for `isAnnotationType` and `declaresNonSealed`.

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

Entry facts carry `primitivePresent` and the entry's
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
7. the implements-target pre-gate (D6a step 2);
8. the core's superinterface-edge consult
   (`superinterfaceEdgesValid`), which reads entries through
   `admissibleEntries` and takes the proof.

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
side's binary-miss carve-outs share the predicate. Its cyclic and retry callers belong to the cyclic-guard slice.

### D12. Back-edge and extends readers

- `backEdgeNames(scanner, supertype)` — the cyclic guard's reader
  of the supertype's own direct extends names, over its facts.
  Blind or a parse error in the header → `null` (abstain); an
  interface supertype's extends rides its IMPLEMENTS entries
  (javac's representation); a never-admitted entry → `null`;
  otherwise the extractable entries' names. `null` is the guard's
  fail-closed polarity; the signature takes the scanner.
- `extendsClauseOfFacts` and its caller `extendsClauseOfDeclaration`
  take `scanner` + `file` for the same gate.

### D13. Visibility seams

The supplier side consumes seven Universe members that are
package-visible (visibility only; no body differs):
`parsedFactsAt`, `typeKind`, `superclassIsSealed`,
`superclassIsFinal`, `compatibleSuperclassKind`, `isDirectMemberOf`,
`samePhysicalFile`. The supplier side must not call
`superclassIsSealed` or `superclassIsFinal` on a blind declaration:
both keep a textual arm that reads a unicode-escaped keyword as
absent, so a blind declaration retains first.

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
- Admitting a prefix against a classpath sealed supertype: such a
  supertype retains (D6); its permitted set is not modeled.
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
`declaresNonSealed`, `isAnnotationType`,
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
- an existing class-file parser, for the `PermittedSubclasses`
  attribute of a classpath-resolved supertype (D6).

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
8. **OR the matrix with a record-or-enum kind read.** Rejected:
   `final enum E` would be admitted over javac-rejected source; the
   matrix alone reads the explicit modifiers (D2). The cost is the
   failed-lookup rescue the disjunct gave a record or enum prefix
   (Residuals).

## Requirements

1. **R1.** No consult returns `true` from a skipped, unreadable, or
   errored check. A blind declaration, a parse error in a consulted
   header window, a missing declaration, or an ambiguous chain
   retains (the Residual classes aside).
2. **R2.** The prefix's modifier legality is read per kind (D2)
   through the matrix alone, with no kind-only disjunct. A class
   needs exactly one of `final`/`sealed`/`non-sealed`; an interface
   exactly one of `sealed`/`non-sealed` (never `final`); a class is
   never `abstract` together with `final`; a record or enum needs
   none (an explicit `final` on a record is legal) and is admitted unless it carries an illegal explicit
   modifier (an enum or record is never `abstract`); a modifier
   outside the type-modifier set (D2), or two access modifiers,
   reads `false`. A
   failed unique-declaration lookup reads `false`.
3. **R3.** An edge to a sealed supertype admits only when the
   prefix is a permitted subtype by DECLARATION IDENTITY, with every
   permits entry valid, distinct, and legal-modified, so that any
   invalid entry invalidates the whole clause (or, same-file with
   permits omitted, the inferred set decides, R6).
4. **R4.** A prefix must be permitted by EVERY resolved sealed
   direct supertype (superclass AND superinterfaces); an undecidable
   name beside an admitting one retains.
5. **R5.** The never-admitted-entry gate (D10) is reached only
   through the accessors, which take the annotation proof; every
   supertype-entry reader that could otherwise clear routes through
   them.
6. **R6.** Cross-file permits-omitted retains; same-file
   permits-omitted infers through the sibling sweep.
7. **R7.** No NEW consult reads Java syntax from text; the
   consults retain before any reused reader can reach its textual
   arm (D4 step 1, D6 step 1, D6a step 2, D7 steps 2 and 5).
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
| `sameFilePermitsOmittedArraySiblingRetains` | ODSR | retain (D10 item 3) |
| `wildcardArgumentBackEdgeRetains` | ODSR | retain (back-edge abstain) |
| `qualifiedBackEdgeSameFileCycleRetains` | ODSR | retain |
| `undecidableSuperinterfaceBesideAdmittingRetains` | ODSR | retain (D6 step 5) |
| `implementsSliceEndsBeforePermitsClause` | ODSR | admit (a class with implements then permits-bearing supertype) |
| `sealedSuperclassAdmittingWithNonAdmittingSuperinterfaceRetains` | ODSR | the superinterface half retains beside an admitting superclass (D6) |
| `unpermittedSealedSuperclassRetainsSupplier` | ODSR | retain |
| `sameFileSealedSuperinterfaceShapes` | ODSR | per-shape (D6) |
| `classTargetInImplementsListRetains` | ODSR | retain (D6a step 3) |
| an INTERFACE whose `sealed` keyword is unicode-escaped, a `final` class implementing it from another file; no `permits` clause (a misread "not sealed" would SKIP and admit) | ODSR | retain (the parsed sealed flag drives D6a step 6; D7 step 3 rejects) |
| a CLASS whose `sealed` keyword is unicode-escaped, a `final` subclass extending it from another file; no `permits` clause | ODSR | retain (D4 step 4b; D7 step 3) |
| the interface shape in a blind file | ODSR | retain (D6a step 2) |
| the class shape in a blind file | ODSR | retain (D4 step 1) |
| an interface declaring both `extends` and `implements` (javac parse error) | ODSR | retain (D8) |
| a blind prefix, and a blind supertype (compact source file) | ODSR | retain (D1, D4) |
| a primitive supertype entry; an unproven-annotation entry | ODSR | retain (D10) |
| routing: raw `implementsEntries()`/`extendsEntries()` reads route through the proof-taking accessors | NAR | passes; an accessor call without the proof does not compile |
| a `@Deprecated` supertype entry; a TYPE_USE-targeted marker entry | PIM | the `@Deprecated` entry retains; the marker entry is proven and admits |
| `non-sealed interface D extends S, MissingBinary` (S sealed, permits D; the name resolves nowhere) | ODSR | retain (D6 step 3, `unresolvableImplementsRetains`) |
| `non-sealed interface D extends S, java.io.Serializable` (S sealed, permits D) | ODSR | admit (no `PermittedSubclasses`, D6 step 4) |
| `non-sealed interface D extends S, LibSealedI` (S sealed, permits D; `LibSealedI` a classpath sealed interface) | ODSR | retain (D6 step 4) |
| `final non-sealed class C extends SrcSealed` (cross-file, SrcSealed sealed and permits C) | ODSR | retain (D2: two modifiers) |
| `sealed non-sealed interface D extends S` (cross-file, S sealed and permits D) | KMX | retain (D2: two modifiers) |
| `non-sealed record R() implements S` (S sealed, permits R) | KMX | retain (header parse error, D1); the D2 record row's `sealed`/`non-sealed` arm is unreachable on parsed input and is not pinned (its `abstract` arm is, below) |
| `final enum E implements S` (S sealed, permits E) | KMX | retain (D2 enum row; no kind-only disjunct may rescue it) |
| `non-sealed class C extends java.lang.Object` | ODSR | retain (D3 item 4, D6 step 5 fallback) |
| `sealed class S permits A, B` across files; A `final`, B a plain class extending S; prefix A | ODSR | retain (D7 step 5, legal modifier) |
| `sealed class S permits A, B` across files; A `final` and readable, B `final` and blind; prefix A | ODSR | retain (D7 step 5, blind entry) |
| `sealed interface S` with no permits clause, `final class A implements S` and `final non-sealed class B implements S`, all in one file; prefix A | ODSR | retain (D7 step 2: B reads `false` by the D2 class row, flipping the unit) |
| the same file with `final class B implements S`; prefix A | ODSR | admit (D7 step 2 inference) |
| the same file with `abstract final class B implements S`; prefix A | ODSR | retain (D7 step 2: B reads `false` by the D2 class row; differs from the admit control only in `abstract`) |
| the same file with `abstract non-sealed class B implements S`; prefix A | ODSR | admit (D7 step 2: `abstract` is orthogonal to the D2 class row) |
| the same file with `final synchronized class B implements S`; prefix A | ODSR | retain (D7 step 2: B reads `false`, a modifier outside the class set; differs from the admit control only in `synchronized`) |
| the same file with `enum E implements S` (the legal control); prefix A | ODSR | admit (D7 step 2: an enum sibling reads `true`) |
| the same file with `final enum E implements S`; prefix A | ODSR | retain (D7 step 2: E reads `false` by the D2 enum row; differs from the control only in `final`) |
| `final class C extends SrcSealed` (cross-file, SrcSealed sealed and permits C) | ODSR | admit (prefix control) |
| `abstract final class C extends SrcSealed` (the same fixture) | ODSR | retain (D2 class row, prefix site; differs from the control only in `abstract`) |
| `final synchronized class C extends SrcSealed` (the same fixture) | ODSR | retain (D2 allow-list, prefix site) |
| `sealed class S permits A, B` across files; A `final`, B `final synchronized`; prefix A | ODSR | retain (D7 step 5, D2 allow-list) |
| `abstract enum E implements S` (S sealed, permits E) | KMX | retain (D2 enum row) |
| `abstract record R() implements S` (S sealed, permits R) | KMX | retain (D2 record row) |
| the same file with `final class B implements S extends Object {}` (a javac parse error: `'{' expected`); prefix A | ODSR | retain (D7 step 2: an unreadable declaration flips the unit) |
| the same file with `final class B implements {}` (a javac parse error, `illegal start of type`; the recovered header has no `S` entry, so B is never classified as a sibling); prefix A | ODSR | retain (D7 step 2: the unreadable-declaration check runs before any sibling is classified) |
| `class C extends LibSealedBase` (a classpath sealed superclass) | ODSR | retain (D3 item 4, D6) |
| `non-sealed interface D extends S, LibBroken` (S sealed, permits D; `LibBroken`'s class file is unreadable) | ODSR | retain (D6 step 4) |
| `class C extends SrcBase implements java.io.Serializable` | ODSR | admit (D6 step 4: no `PermittedSubclasses`) |
| a JDK sealed supertype read through `jrt:/` (e.g. `java.lang.constant.ConstantDesc`), prefix a class implementing it | ODSR | retain (D6 step 4) |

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
- **Supplier-lane duplicate-identity scope** — the supplier
  delegations mint FRESH identity sets; threading the caller's set
  would false-retain a legal `interface D extends A, B`. A
  cross-lane duplicate stays un-caught there (safe direction).
- **Classpath sealed supertypes always retain** — a prefix with a
  sealed classpath superclass or superinterface is never admitted,
  even when it is a legal permitted subtype; a correct DEFINITE
  becomes POSSIBLE (safe direction), scoped to sealed library types.
- **Classpath names in a supertype clause** — judged only for sealed
  status (D6 step 4); a repeated classpath interface, a classpath
  class in an `implements` clause, and classpath accessibility are not
  adjudicated, so a false DEFINITE is possible over such
  non-compiling source.
- **JDK version skew** — a JDK type's sealed status is read from the
  analysis JVM's runtime image; a type sealed only in a newer JDK
  than the analysis JVM reads as not sealed (fail-open, scoped to
  newer-JDK sealed types).
- **Position-dependent modifiers** — access modifiers and `static`
  on a declaration whose position javac rejects (for example
  `private` or `static` on a top-level type) are not adjudicated; a
  false DEFINITE is possible over such non-compiling source.
- **Declaration-annotation legality** — annotations are not in the
  facts' `flags`; one javac rejects on a prefix, sibling or permits
  entry (`@Override` on a class, an inapplicable target, a repeated
  non-repeatable annotation) is not adjudicated; a false DEFINITE is
  possible over such non-compiling source.
- **Modifier legality outside a sealed target** — the D2 matrix is
  consumed only against a sealed target (D4 step 4b, D6a step 6), and
  never reads the supertype's own modifiers; an illegal modifier set
  on a prefix over a non-sealed or skipped supertype, or on the sealed
  supertype itself (`final sealed interface S`), is not adjudicated; a
  false DEFINITE is possible over such non-compiling source.
- **Render-collision prefix** — a prefix whose declared name
  collides with a local type's `$`-ordinal render reads `false` at
  the D2 lookup and retains; a correct DEFINITE becomes POSSIBLE
  (safe direction).
- **Unrelated unreadable declarations** — D7 step 2 retains when any
  other declaration of the unit is not readable, even one unrelated
  to the sealed type (safe direction).
- **Pre-existing textual fallbacks** — the occurrence and sibling
  lanes (and the reused `superclassIsSealed`, `superclassIsFinal`,
  `extendingDeclarationHasSealedModifier` bodies) read a
  unicode-escaped `sealed`/`final` as absent on blind files;
  fail-open.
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
