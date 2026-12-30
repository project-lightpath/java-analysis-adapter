# PLAN-428-REBUILD — the @Target binding-resolution model (#462) and the S2a split

Status: DRAFT
References: issues #428, #462, #463; docs/design/binding-001 (the
supplier rule family, #470), docs/design/binding-002 (the validator +
verdict, #463), DD-001

Requirements, design, acceptance cells, probes, gates, and residuals
for the S2a model slice, plus the split contract for the whole S2a
slice (§1). Sequencing and review history live in commit messages.

## 0. Mandate

- The @Target family is ONE binding-resolution model (Form A): a single
  ordered pass over the unit's import/scope facts producing per-name
  proven/unproven with the evidence chain; one cell per matrix cell; no
  stacked booleans threaded through methods.
- The matrix derivation is the requirement set: **89 probe cells** under
  the pinned javac 17.0.21.1 (`/Users/jgil/.cache/project-lightpath/jdk-17.0.21.1+2`).
  The probe battery's `run.sh` is self-contained: it authors (including
  `libsrc/`), runs, and reports every cell (t 31, e 14, m 16, g 18,
  a 10; ids g01/g16/e01/e05 are never allocated).

## 1. The split (sub-issues #462-#466 under #428)

Five PRs, each a fresh branch off `origin/main`.

| sub-issue | content | cells | deps |
|-----------|---------|-------|------|
| #462 S2a-1a — the @Target binding-resolution pass | parse-side scope facts (NEW collector class), the two-lane ladder + kind filter + per-scanner memoized index; API resolve(name) → RESOLVED/AMBIGUOUS/UNRESOLVED/UNPROVEN + evidence chain | the 61 t/e/m cells: 22 discriminating NAMED + 39 agreeing pins as parameterized data rows | none |
| #463 S2a-1b — the whole-argument-list validator + verdict | the F1 validator + the five-class verdict vocabulary + the entry-facing API; verdict assertions on the 61 + the g/a cells | the 28 g/a cells: 7 discriminating NAMED + 21 agreeing pins as parameterized data rows + verdict lines on the 61 | #462 merged; #462b (#470) merged |
| #464 S2a-2 — Universe sealed-admission core + permits | Universe core + permits machinery + its ODSR sealed cells + the 7 Universe consumer sites + wildcardPresent with its Universe consumers + the kind-matrix cells | its own DD | #463 merged |
| #465 S2a-3 — the Suppliers supplier-lane predicate | hierarchyEdgesValid, direct-member arms, inherited gates + the 3 Suppliers consumer sites + wildcardPresent's Suppliers consumers + the Suppliers-predicate ODSR cells | its own DD | #464 merged |
| #466 S2a-4 — TL12 + spelling/migration | TL12 rowEscapeDeclined + the spelling/migration cells + the stranded-hunk cross-check | its own DD | #464, #465 |

Per-site and per-hunk assignment (the split's contract):

- **The 10 `entryAnnotationsProven` consumer sites**: Universe :1802,
  :2658, :2922, :3864, :5018, :6145, :6576 ride S2a-2 (#464; they land
  with the sealed region); Suppliers :2079, :2125, :2157 ride S2a-3
  (#465). All ten consume #463's verdict API.
- **`SupertypeEntry.wildcardPresent`** lands WITH its consumers — the
  flag + `extendsClauseOfFacts`/`backEdgeNames` in S2a-2,
  `factsExtendsClause`/`factsImplementsNames` in S2a-3 — never after
  them (no throwgap stopgap, no untested #399 behavior).
- **Cells ride the production they pin**: the kind-matrix cells
  (`extendingDeclarationHasSealedModifier`) and
  `finalInterfaceSubinterfaceAbstains` ride S2a-2; ODSR cells
  distribute by adjudicated predicate — Universe-predicate cells in
  S2a-2's batch, Suppliers-predicate cells in S2a-3's.
- **`Suppliers:94` kind-gate caller hunks**
  (`singleStaticImportKindDecisionResolving`) stay on S2b-3's books; no
  PR of this split claims them.
- **#462 lands with no production consumer** until #464/#465 wire the
  sites (compile-clean unused, per the `directMemberEdgeValid`
  precedent); #463's API is the seam the consumers call.
- **The OWNER-VETO FLAG on the partial-ODSR carve** transfers to S2a-2
  (the PR that creates the test file): surface before cutting.
- S2a-2/3/4 sizes are estimated at their own DDs; if an estimate
  exceeds ~2k, surface the split decision to the owner BEFORE cutting,
  per AGENTS.md. Their scoping basis is issue #428's method-hunk
  inventory, re-verified at cut time.

## 2. The model slice's requirements — the matrix (spec of record)

Derived: JLS 6.4.1/6.5/6.5.5.1 name resolution (axes 1a/1b/1c) × 9.7.1
element-value grammar (axis 2) × 9.6.4.1/9.7.4 applicability (axis 3).
**89 cells; 29 discriminating (27 javac-rejected shapes a binding-blind
consult admits — false DEFINITEs — plus 2 legal shapes it refuses —
false retains); 60 agreeing pins.** Every verdict below is a verbatim
receipt from the battery.

### 2.1 The discriminating cells (14 — probe dir + receipt)

12 javac-rejected shapes the model must reject, 2 legal shapes it must
prove:

| id | probe | shape | javac (pinned 17.0.21.1) | model |
|----|-------|-------|--------------------------|-------|
| N1 | e02 | user-enum `ElementType` single-type import, bare qualifier | `incompatible types: p2.ElementType cannot be converted to java.lang.annotation.ElementType` | reject |
| N2 | e02b | user-class `ElementType` with field alias | `an enum annotation value must be an enum constant` | reject |
| N3 | e03 | same-CU user enum `ElementType` | `incompatible types: p.ElementType …` | reject |
| N4 | e04 | same-package user enum `ElementType` (another CU) | `incompatible types: p.ElementType …` | reject |
| N5 | e07 | no `ElementType` binding at all | `cannot find symbol` — `symbol: variable ElementType` (the qualifier's leading name resolves as an expression name first) | reject |
| N6 | g05 | `{TYPE_USE, 0}` mixed argument list | `incompatible types: int cannot be converted to ElementType` | reject |
| N7 | g06 | nested array `{{TYPE_USE}}` | `annotation value not of an allowable type` | reject |
| N8 | g09 | `other = TYPE_USE` unknown element name | `cannot find symbol` + `annotation @Target is missing a default value for the element 'value'` | reject |
| N9 | g14 | `new ElementType[]{TYPE_USE}` | `'new' not allowed in an annotation` | reject |
| N10 | g18 | duplicate `@Target` | `Target is not a repeatable annotation type` | reject |
| N11 | t17 | nested same-CU class `Target` + on-demand `java.lang.annotation.*` | `incompatible types: Holder.Target cannot be converted to Annotation` | reject |
| N12 | m08 | enclosing-class static field `TYPE_USE` shadows the single-static import | `an enum annotation value must be an enum constant` (in-scope variable > single-static import, JLS 6.4.1) | reject |
| N13 | m03 | wildcard static import `ElementType.*` | LEGAL (exit 0) | proven |
| N14 | g15 | parenthesized `(ElementType.TYPE_USE)` | LEGAL (exit 0) | proven |

### 2.1b The derived-matrix extension (15 further javac-rejected shapes — same holes at the other rungs and grammars)

| probe | shape | javac (pinned 17.0.21.1) | model |
|-------|-------|--------------------------|-------|
| t21 | same-CU top-level `Target` + single-type import of the real | `Target is already defined in this compilation unit` | reject |
| t22 | same-CU member `Target` + single-type import of the real | `incompatible types: Target cannot be converted to Annotation` | reject |
| t23 | inherited member `Target` (extends, cross-file) + real import | `annotation @Mark not applicable in this type context` | reject |
| e08 | inherited member `ElementType` + real import | `incompatible types: p2.Base.ElementType cannot be converted to java.lang.annotation.ElementType` | reject |
| e09 | on-demand USER package supplying the qualifier | `incompatible types: p2.ElementType cannot be converted to java.lang.annotation.ElementType` | reject |
| e09b | both on-demands (real + user) | `reference to ElementType is ambiguous` | reject |
| e10 | same-CU member `ElementType` + on-demand | `incompatible types: p.Holder.ElementType cannot be converted to java.lang.annotation.ElementType` | reject |
| e11 | in-scope field named `ElementType` | `cannot find symbol` — `variable TYPE_USE, location: variable ElementType of type Object` | reject |
| e12 | inherited field named `ElementType` | same as e11 | reject |
| m09 | inherited static field `TYPE_USE` vs single-static import | `an enum annotation value must be an enum constant` | reject |
| t26 | type parameter named `Target` shadows the single-type import (JLS 6.4.1/6.3) | `non-static type variable Target cannot be referenced from a static context` + use-site `not applicable in this type context` | reject |
| e13 | single-STATIC member-type `ElementType` import (the crossed arm, JLS 7.5.3) | `incompatible types: p2.Outer.ElementType cannot be converted to java.lang.annotation.ElementType` | reject |
| g20 | duplicate elements `{TYPE_USE, TYPE_USE}` | `repeated annotation target` | reject |
| t28 | enclosing class's member `Target` vs single-type import (the scope-chain middle link) | `incompatible types: Target cannot be converted to Annotation` | reject |
| e14 | type parameter named `ElementType` captures the qualifier's TYPE-FALLBACK (the t26 mirror) | `non-static type variable ElementType cannot be referenced from a static context` + `an enum annotation value must be an enum constant` + use-site `not applicable` | reject |

### 2.2 The rung × name coverage matrix (61 t/e/m pins: 22 discriminating, 39 agreeing)

Every ladder rung × every name is pinned, including the type-parameter
rung, the crossed import-kind arms, the scope-chain middle link, and
the field × static-on-demand pair; zero UNCOVERED. Cell lists are the
battery's own ids:

| Rung | Target | ElementType qualifier | TYPE_USE member |
|------|--------|------------------------|-----------------|
| on-demand import | t07, t08a, t08b, t09*, t16, t20 (+t17/t18 member-beats-on-demand, t19 control) | t07, t16 (real pkg), e09 (user pkg), e09b (both) | m03, m14 |
| same-package top-level | t06a, t06b, t13, t20 | e04 | m11 |
| single-type / single-static import | t03, t04, t05, t13, t14, t15, t27 (crossed: single-STATIC member type), t29 (member @interface × single-type — the kind × import-kind grid's 4th cell) | e02, e02b, e13 (crossed) | m01, m02, m06, m07 |
| same-CU top-level type | t01, t02, t21 | e03 | m10 |
| same-CU member type | t17, t18, t22, t28 (the scope-chain middle link) | e10 | m12 |
| in-scope field | t24 | e11 | m04, m08, m15 (vs static-on-demand) |
| inherited member type | t23 | e08 | m13 |
| inherited static field | t25 | e12 | m09 |
| type parameter (JLS 6.4.1/6.3) | t26 | e14 — the qualifier falls back to the type lane, where the type parameter captures (JLS 6.4.1) | m16 — inert (type parameters never capture expression positions) |
| qualified spelling | t11, t12 | e06 (+t11) | t11 |
| decided-absent (no claimant anywhere) | t10 | e07 (= §2.1 N5) | m05 |

- The type-parameter rung's verdict-layer rule: a type parameter is
  never the real `java.lang.annotation.Target`/`ElementType`, so the
  rung never flips a PROVEN — but it DOES decide the type-fallback for
  the qualifier (e14's capture), while the TYPE_USE member's expression
  position never reaches it (m16).
- The type-parameter rung's comparisons: against imports, the JLS
  6.4.1 shadowing rule (t26 is the import-comparison receipt); against
  member types of the SAME owner, javac binds the member type —
  declared (cr29) or inherited (cr42; javap on the annotated type shows
  the member) — so the rung is the weakest claimant within its owner
  scope (§3.2 step 4). The AGENTS ladder omits this rung; the deviation
  is deliberate, and its verdict-layer semantics are recorded HERE (the
  DD) — AGENTS.md carries rules only and is not amended.
- The AGENTS ladder's block-scoped rungs (local class, lambda
  parameter, catch parameter, instanceof pattern variable) are
  structurally unreachable for this model's contract and carry no rows:
  a `Mark` consumable at an entry site must be package-nameable, so no
  block scope can sit on the `@Target` fact's enclosing chain, and the
  argument expressions sit at type-declaration level. "Zero UNCOVERED"
  stands against the full JLS/AGENTS derivation under that premise.
- t27, t29 and m15 are agreeing pins.
- Decided-absent receipts: t10 `cannot find symbol` — `symbol: class
  Target`; m05 `cannot find symbol` — `symbol: variable TYPE_USE`; e07
  is §2.1's N5.
- `*t09` is the one cell where the scan-side and javac-side verdicts
  diverge by design: with the classpath-only `p3.Target`, `import p3.*;`
  makes javac reject at the use site (`annotation @Mark not applicable
  in this type context`, exit 1), but the external on-demand package's
  contents are unestablishable from the source scan — the verdict is
  UNPROVEN-BINDING (retain, the safe direction).
- Residual row (inherited rungs only): single-level extends is pinned
  (t23, e08, m09, t25, e12, m13); multi-level chains,
  implements-clause/superinterface resolution, nested-qualified
  superclass references, and superclasses outside the selected file
  set remain unpinned by design — the FLPATH-5124 family, per AGENTS.

### 2.2b The grammar-axis pins (axis 2, real bindings — every g-cell named)

| probe | shape | derived | reason class |
|-------|-------|---------|--------------|
| g02 | `{ElementType.TYPE_USE}` | proven | — |
| g03 | `{TYPE_USE, ANNOTATION_TYPE}` | proven | at-least-one TYPE_USE, all elements real |
| g04 | `ElementType.ANNOTATION_TYPE` alone | reject | value set lacks TYPE_USE |
| g05 | `{TYPE_USE, 0}` | reject | REJECTED-SHAPE (mixed types) |
| g06 | `{{TYPE_USE}}` | reject | REJECTED-SHAPE (nested array) |
| g07 | `{}` | reject | value set empty (licenses nothing) |
| g08 | `value = ElementType.TYPE_USE` | proven | assignment unwrapped, name is `value` |
| g09 | `other = TYPE_USE` | reject | REJECTED-SHAPE (unknown element name + missing default) |
| g10 | `"TYPE_USE"` | reject | REJECTED-SHAPE (not an enum-constant reference) |
| g11 | `0` | reject | REJECTED-SHAPE |
| g12 | `String.class` | reject | REJECTED-SHAPE |
| g13 | `new ElementType[0]` (dims-form) | reject | REJECTED-SHAPE (javac crash receipt, §2.4) |
| g14 | `new ElementType[]{TYPE_USE}` | reject | REJECTED-SHAPE (`new` wrapper) |
| g15 | `(ElementType.TYPE_USE)` | proven | parenthesized transparent (JLS 15.8.5) |
| g17 | `true ? TYPE_USE : TYPE_USE` | reject | REJECTED-SHAPE (conditional — not an enum constant syntactically) |
| g18 | duplicate `@Target` | reject | REJECTED-SHAPE (`Target` not repeatable) |
| g19 | `value = {TYPE_USE}` | proven | assignment + array |
| g20 | `{TYPE_USE, TYPE_USE}` duplicates | reject | REJECTED-SHAPE (`repeated annotation target`) |

### 2.3 The collapsed families + the derived kind asymmetry (load-bearing)

- **F1 whole-argument-list well-formedness (N6-N10, g20)**: one
  validator over the full argument tree — **at least one** element
  resolving to the real `java.lang.annotation.ElementType.TYPE_USE`
  constant, AND **every** element an enum-constant reference resolving
  into the real `java.lang.annotation.ElementType` — no `new`, no
  unknown element name, no duplicates (g20: `repeated annotation
  target`), no nested arrays, no mixed types, no conditionals (g17:
  `true ? TYPE_USE : TYPE_USE` is rejected — not an enum constant
  syntactically). The quantifier pair is load-bearing:
  every-element alone makes `@Target({})` a vacuous PROVEN over
  javac-rejected source (g07), and at-least-one alone admits the
  ill-formed lists (g05, g06, g09-g14, g17, g18, g20).
- **F2 the bare `ElementType` qualifier is binding-blind (N1-N5,
  e08-e10, e13)**: the same JLS 6.4.1 ladder built for `Target`,
  applied to `ElementType` — at every rung (inherited member e08,
  on-demand user package e09/e09b, same-CU member e10, the
  single-static member-type crossed arm e13).
- **F3 in-scope declarations shadow the consulted import (N11, N12,
  t21, t22, t23, t26, t28, m09)**: the ladder IS JLS 6.4.1
  precedence — at every rung (same-CU top-level t21, same-CU member
  t22, the scope-chain middle link t28, inherited member t23, type
  parameter t26, inherited field m09) — so these cannot exist as
  special cases. m15 (field vs static-on-demand) is the family's
  agreeing receipt: the field captures the expression position
  (REJECTED-BINDING, `incompatible types: Object cannot be converted
  to ElementType`).
- **F4 legal constant spellings (N13, N14)**: the one-pass binding
  resolution proves them as a side effect.
- **F5 the kind asymmetry (e11, e12 vs t24, t25, m10-m13)**: the
  ladder needs TWO name-position rules. A field named `ElementType` in
  scope (own or inherited) CAPTURES the qualifier, because
  `ElementType.TYPE_USE` resolves its leading name as an expression
  name first (`cannot find symbol: variable TYPE_USE, location:
  variable ElementType of type Object`). But a field named `Target`
  NEVER captures the meta-annotation's type position (t24, t25 LEGAL —
  the single-type import survives), and a TYPE named `TYPE_USE` never
  captures the expression position (m10-m13 LEGAL — the single-static
  import's variable binding survives). One ladder, kind-filtered per
  name position.

### 2.4 Axis-3 applicability receipts

- An UNTARGETED `@Mark` on an implements entry is javac-REJECTED (a07;
  confirmed at a type-argument position by a08; a09 is the TYPE_USE
  control) — absent `@Target` licenses declaration contexts and NO
  type contexts: the exact-TYPE_USE entry rule is precisely javac's
  rule. TYPE-only `@Mark` on the entry rejects (a06); TYPE_USE admits
  (a01).
- `@Mark Outer.Inner` applies to the whole type (a03b, 9.7.4);
  `Outer.@Mark Inner` applies to the inner (a03a).
- javac honors ONLY `java.lang.annotation.Target` as the
  meta-annotation — a user `Target` self-reporting TYPE_USE via the
  real meta still rejects the use (a04).
- Declaration-position annotations: TYPE_USE legal (a02), the
  TYPE-only control legal (a05) — outside the entry lane; no consult,
  pinned for scope honesty.
- **g13 crash receipt**: `@Target(new ElementType[0])` (dims-form)
  terminates javac 17.0.21.1 abnormally — exit 4, the
  `'new' not allowed in an annotation` error plus the
  `printing javac parameters to:` args-dump, shape-provoked
  (reproduces Decl-only, with and without `-proc:none`, qualified, on
  a plain class). The initializer-form `new ElementType[]{}` (g14)
  rejects cleanly. The model rejects the shape on grammar grounds
  (`new` never allowed in an annotation value), never on the crash.

## 3. The model slice's design — the ONE model

### 3.1 Parse side — a NEW collector class, not PermitsAstIndex growth

`UnitFacts` gains raw scope facts — NO pre-digested booleans — and the
collection lives in a NEW class (not PAI method growth): PAI's PMD
GodClass baseline is sensitive to every added method, so the growth
stays out of it. The collector adds field names and `@Target` trees on
main's existing parse walk (`TypeFacts` already records kind and
nesting at every depth) — never a second traversal. Facts per
compilation unit:

- declared types at every nesting depth, kind-recorded (class /
  interface / @interface / enum / record) — the same-CU rung,
  including member types (N11's hole);
- field names per enclosing scope — the in-scope-variable rung (N12's
  hole);
- each `@interface`'s `@Target` annotation TREES verbatim (argument
  trees, spellings, positions), collected recursively into member
  types;
- imports: main's `ImportFact` (static/on-demand/sentinel), reused
  UNCHANGED. The binding pass withholds the WHOLE unit's `@Target`
  binding (UNPROVEN) on ANY error-sentinel import: a sentinel's name
  is erased, so it could supply the spelling at any rung (cr12, cr22,
  cr23). The catch-all below covers every recovery shape without a
  sentinel.

**Degrade the scope facts, never the parse**: main's `parse()`
(PAI:243-251) withholds the WHOLE unit's parse facts on a collector
RuntimeException — the collector must catch its own walk exceptions
and record a DEGRADED scope (`TargetScopeFacts.DEGRADED`), so a
g13-shaped tree keeps the unit's parse facts (types, imports,
permits). A failed scope walk withholds the `@Target` BINDING for the
unit (UNPROVEN — no use in the unit is decidable; deliberate); it
never withholds the unit's parse facts. The same degrade fires on ANY
javac ERROR diagnostic over the unit (`PermitsAstIndex.parseUnit`):
javac's recovery reshapes the tree in ways no per-shape sentinel
enumerates — imports dropped after a stray statement or a type
declaration or behind a BOM, an erroneous package clause, any body
error (cr30-cr34, javac-checked). This is javac's own verdict, not a
hand-rolled shape list (AGENTS.md parser selection). Blast radius: a
unit with any syntax error — including syntax newer than the running
JDK's source level — withholds its `@Target` binding; the resolver
has no consumer until #464, and abstention is the safe direction. The
unit-level gate is pinned by the syntax-error cells (cr30-cr34) and
the degraded-holder cells (cr36-cr38), which do not depend on the
parser's stack size.

### 3.2 The binding-resolution pass

ONE pass per compilation unit, per resolved name (`Target`, the
`ElementType` qualifier's leading name, the `TYPE_USE` member) — TWO
LANES, because the receipts demand it: a single numbered order is not
executable (the e11/e12 field-captures-import receipts contradict a
first-claim walk, and rung numbering that puts imports above fields
inverts them).

**The type-position lane** (`Target` — fields never capture it,
t24/t25; the rung order per JLS 6.4.1/6.5/6.5.5.1 and the AGENTS
ladder, weakest to strongest):

1. on-demand imports — `java.lang` / `java.lang.annotation` checked
   directly; walked scan-owned packages against the scan's
   name-declaration sets; unwalked = unproven; ≥2 distinct walked
   claimants across the consult = AMBIGUOUS (t08b);
2. same-package top-level types (another CU);
3. single-type and single-static imports — identical collapse
   (JLS 7.5.1/7.5.3; the crossed arm t27/e13 pins the collapse across
   import kinds), distinct claimants = AMBIGUOUS (t15); an import
   CYCLE retains;
4. the PER-OWNER scope walk along the ANNOTATION'S ENCLOSING-SCOPE
   CHAIN, innermost owner outward (never every CU member type
   globally — t19 is the control: another class's member `Target` is
   out of scope and the on-demand supply admits). Each owner
   completes before the next: its DECLARED member types, then its
   INHERITED member types (cross-file, single level — the extends
   clause resolved per the AGENTS site filter; the FLPATH-5124
   residual bounds this rung; a failed or degraded superclass unit
   withholds, cr44), then its TYPE PARAMETERS. Within one owner a
   member type, declared (cr29) or inherited (cr42), beats the type
   parameter — javac binds the member and the type-variable win is
   always a compile error; an inner owner's member type beats an
   outer owner's type parameter;
5. CU top-level types — the OUTERMOST same-CU scope, claimed after
   every owner of step 4 (they ride the end of the owner chain; an
   explicit check after the walk covers the default package, cr39);
6. TYPE PARAMETERS as a rung (JLS 6.4.1: a type parameter shadows the
   same-compilation-unit type names declared outside its own class
   body, and imported names — t26 is the receipt) are walked INSIDE
   step 4, owner by owner. The AGENTS ladder omits this rung (§2.2).
   The rung is NOT inert for the expression lane: the qualifier's
   type-FALLBACK reaches it and the type parameter captures (e14);
   the TYPE_USE member never does (m16).

**The expression-position lane** (the `ElementType` qualifier's
leading name and the `TYPE_USE` member — the variable lane resolves
FIRST; types never capture these positions, m10-m13):

1. in-scope fields, own (m04, e11) then single-level inherited
   (m09, e12) — beat imports by construction (N12: `an enum
   annotation value must be an enum constant`);
2. single-static imports — identical collapse (m07), distinct
   claimants = AMBIGUOUS (m06), field aliases resolve not-real
   (m02 REJECTED-BINDING);
3. static-on-demand imports (m03 LEGAL for the real enum, m14
   REJECTED-BINDING for a user enum);
4. type rules as the FALLBACK lane — the qualifier's leading name
   resolves as an expression name first, then falls to the
   type-position lane (g02's `ElementType.TYPE_USE`: no field, so the
   import-supplied type qualifies its member); decided-absent at both
   lanes = UNRESOLVED (e07, m05).

A scan-decidable ambiguity at ANY rung of either lane maps to
REJECTED-BINDING (javac-accurate — t08b, e09b, t15, m06 are all
javac-rejected `ambiguous`); only unestablishable supply maps to
UNPROVEN-BINDING (t09, the degradation lane). A QUALIFIED spelling
bypasses both lanes (decides its own binding). Output: per name,
RESOLVED(identity) / AMBIGUOUS / UNRESOLVED (decided-absent at both
lanes — e07, m05) / UNPROVEN (unestablishable supply — t09), with the
evidence chain (which lane and rung decided, against which fact);
§3.3 maps UNPROVEN to the UNPROVEN-BINDING verdict class.

### 3.3 The whole-argument-list validator (F1) + the verdict

An `@interface`'s `@Target` fact is TYPE_USE-PROVEN iff ALL of:

- the `Target` binding RESOLVED to the real
  `java.lang.annotation.Target` (javac honors no other
  meta-annotation — a04);
- the argument list is well-formed: exactly one `@Target`; the walk
  unwraps `AssignmentTree` (the element name must be `value` — any
  other name is REJECTED-SHAPE per g09) and `ParenthesizedTree`
  (transparent, JLS 15.8.5 — g15); every element is an enum-constant
  reference resolving through the bindings into the real
  `java.lang.annotation.ElementType` — no field aliases, no `new`, no
  duplicates, no nested arrays, no mixed types, no conditionals;
- at least one element resolves to the real
  `java.lang.annotation.ElementType.TYPE_USE` constant.

An `@interface` declaring NO `@Target` fact at all adjudicates
REJECTED-BINDING (decided-absent at the FACT level — absent `@Target`
licenses declaration contexts and no type contexts; a07/a08 are the
receipts) — the five classes all describe an existing fact, and the
no-fact shape joins decided-absent rather than minting a sixth class.

Verdict vocabulary (each claims only what the model can know; the
boundary rule: a member/qualifier the ladder DECIDED and found
not-real is REJECTED-BINDING — N2/e02b/m02's field aliases live there
— while an argument-list ill against REAL bindings is
REJECTED-SHAPE):

- `PROVEN` — all three conditions hold;
- `REJECTED-BINDING(reason)` — the ladder DECIDED the binding and it
  is not the real one, including decided-absent (e07, m05, t10) and
  scan-decidable ambiguity (t15, t08b, e09b, m06);
- `UNPROVEN-BINDING(reason)` — the scan cannot establish the supply
  (the binding layer's UNPROVEN outcome: unwalked on-demand packages —
  t09, the sole scan-vs-javac divergence cell; the degradation lane);
- `REJECTED-SHAPE(reason)` — bindings real, argument list ill-formed
  (N6-N10, g10-g14, g17, g18, g20);
- `REJECTED-VALUE-SET(reason)` — well-formed list licensing no type
  context (g04, g07: no TYPE_USE element).

All non-proven verdicts RETAIN at the entry sites (fail-closed — never
a PROVEN over an illegal hierarchy); the reason rides the evidence
chain. Memoized per scanner (a `WeakHashMap`-keyed index).

### 3.4 The entry-side boundary

The model (#462/#463) owns only the `Target`/`ElementType`/`TYPE_USE`
resolution. The entry-side name ladder — which `@Mark` a bare entry
spelling denotes (`sentinelOrOneSegmentImportShaped`,
`declaresTopLevelName`, `singleTypeImportFqns`,
`relativeProvenByPackage`, WBU:3594-3663) — is NOT the model's: it
rides unchanged with the consumer sites (#464/#465). The battery's
`Use.java` always resolves `@Mark` same-package, so the entry-name
ladder is outside the model's matrix by construction and carries no
cells here.

## 4. Cells

- ONE cell per battery cell (89). Fixture = the probe's
  `Decl.java`/`Use.java` transcribed verbatim (the probe dir pins the
  mapping by construction). **Cell shape: the 29 discriminating cells
  are NAMED `@Test` methods (the repo convention — each names its
  failure mode); the 60 agreeing pins are PARAMETERIZED data rows over
  transcribed fixtures (39 rows in #462's lane, 21 in #463's — one
  harness per slice).** Assertion layers: #462's 61 t/e/m cells assert
  the per-name binding outcome (RESOLVED identity / AMBIGUOUS /
  UNRESOLVED / UNPROVEN, with the reason); #463's 28 g/a cells assert
  the final derived verdict with its reason class, AND #463 adds the
  derived-verdict assertion to each of the 61 existing fixtures (one
  verdict line per cell). t09 asserts UNPROVEN at the binding layer
  (the scan-side outcome — §3.3 maps it to UNPROVEN-BINDING at the
  verdict layer) with its javac receipt cited in the cell.
- The 29 §2.1/§2.1b rows are the discriminating cells; the §2.2
  matrix's cells land in their slice's lane (the post-amendment
  discriminating cells t20-t29, e08-e14, m09-m16, g20 among them as
  NAMED cells; the agreeing remainder as data rows); the §2.2b grammar
  table's cells likewise.
- Test class: NEW, model-level (the seam-harness scanner + the model's
  public API; no supplier-lane dependency). No edits to existing tests.
- Pairwise interaction minimum (AGENTS): covered by named cells —
  import × declaration (t13, t21, t22), member × on-demand (t17, t18,
  e10), field × import (m08 static; e11 single-type; m15
  static-on-demand), inherited × import (t23, t25, e08, e12, m09,
  m13), type parameter × import (t26), import-kind × name (t27, e13,
  t29 — the grid's arms), scope chain × import (t28), on-demand ×
  same-package (t20), grammar × binding (g05-g14 against real
  bindings), grammar × quantifier (g03, g07 — the at-least-one/every
  pair).
- Fixtures live at `src/test/resources/target-matrix/<id>/`. The
  battery's aux subdirectories (e.g. `p2/`) are FLATTENED to the cell
  root — safe because `SourceFile.packageName` is parsed from the
  declared `package` statement, not the path.

## 5. Probes

- Receipt rule: every row cites its probe dir's `err.txt`/`exit.txt`
  (verbatim javac under the pinned JDK). A direction claim (admit /
  retain) carries a probe receipt (r1); a barrier claim names its
  region class (r2); every binding claim carries its compile-truth
  premise — the probe's `Use.java` compiles ONLY under the claimed
  binding (r3).
- Coverage map: §2.1's 14 rows + §2.1b's 15 rows, §2.2's rung × name
  matrix (every cell named), §2.2b's grammar table (every row named),
  §2.3's five families, §2.4's applicability set.
- g13's crash receipt (§2.4) rides its row verbatim — exit 4 is the
  observed result, never laundered to a clean rejection.
- Every fix to the model gets a javac compile-truth probe for its
  cell before the cell is pinned.

## 6. Gates

All exit 0 at every EVIDENCE step: `make adapter-test` (zero
failures), `make java-lint` (zero findings), `make adapter-coverage`
(85% floor), `make supply-chain-scan`, `make license-inventory`; every
probe the plan promised runs before the push, never dispositioned by
inspection.

## 7. Residuals (registered per PR, not waived)

None of the model's residuals is a live false DEFINITE while the ladder
is consumer-less (#464/#465 wire the sites; the verdict API (#463) is
the seam they call).

The model slice's register (#462/#463):

- Binary `@Target` annotations (jakarta et al.) are unprovable by the
  scan-owned lookup — annotated entries carrying them retain (safe
  direction).
- External on-demand packages withhold (t09 — contents
  unestablishable); the degradation lane (import facts not
  authoritative) withholds, and the resolver itself degrades on any
  javac syntax error in the unit (§3.1).
- Constant-shaped arguments from EXTERNAL types stay unproven
  (retain); scan-owned field aliases are REJECTED-BINDING (N2's
  family — the ladder decided the member/qualifier and found it
  not-real, per §3.3's boundary rule).
- The class-`p` shape, registered twice: the DECL-side twin in THIS
  register (the qualified-spelling bypass of §3.2 resolves
  package-qualified spellings that in-scope class shadowing makes
  javac reject), and the ENTRY-side instance in S2a-2/3's register
  below (it rides §3.4's unchanged entry-name-ladder transplant).
  Routed to the cross-package/name-resolution policy follow-up; the
  FLPATH-5124 family.
- Inherited rungs are single-level only (§2.2's residual row — the
  FLPATH-5124 family).
- g13's javac crash is the shape's receipt (§2.4) — the model's
  grammar rejection stands on JLS 9.7.1, not on the crash.

Supplier machinery (#470 — docs/design/binding-001): the inherited and
on-demand supplier consults of `TargetBindingSources` carry these gaps:

- the inherited rungs apply no access check to inherited member types
  or package-private fields across packages;
- an interface owner's `extends` entries and superinterfaces are
  unfollowed (A4's E5 default: UNPROVEN);
- the superclass arm collapses neither repeated nor conflicting
  single-type/on-demand suppliers, ignores static-on-demand
  suppliers, resolves no lexical superclass name (a member type of an
  enclosing class), and reads a poisoned superclass FQN (`Base`
  declared twice across roots) as NO superclass while the holder arms
  abstain on the same poison (A4);
- `samePackageClaim` treats duplicate same-package top-level
  declarations as one claimant instead of withholding on the poisoned
  name;
- the type-parameter rung's `type-parameter` identity (real=false) is
  a fabricated identity when the member is really inherited through a
  supertype the model never follows — an `implements` clause, a
  multi-level chain, an interface owner's `extends` (javac binds the
  inherited member in all three);
- the same-package and on-demand claimant lanes read the scanner's
  TEXTUAL declaration names (`packageTopLevelDeclarations`,
  `topLevelFiles`), so a sibling file declaring `@interface
  Tar\u0067et` (JLS 3.3 — javac folds the escape) is invisible and the
  on-demand `java.lang.annotation.Target` binds real=true where javac
  binds the sibling's `p.Target`; a compile-invalid reshaped sibling
  (`package q; package p;`) keeps the wrong package. The fix is to
  take top-level names from the javac facts' `types()` and consult
  `untrusted` for sibling units;
- the static-on-demand field supply ignores same-package package-private
  static fields (A2), and its type-supply twin —
  `accessibleStaticMemberType` is PUBLIC-only — misses a same-package
  package-private or protected static member type for a single-static
  or static-on-demand import (A2);
- a single-static import through a SUBTYPE holder (`import static
  p2.Sub.Target`, `Target` declared in `Sub`'s superclass or
  superinterface) finds no member in the holder's own declarations and
  falls through to the on-demand supply (A4's E5 default applied to the
  static-import holder: UNPROVEN when the holder has an unfollowed
  extends clause);
- on-demand package imports count package-private top-level types of
  another package as claimants (the scanner's `TypeInfo` carries no
  modifiers).

Accepted limits:

- `TargetUse` retains javac's annotation tree, so a unit with a
  `@Target`-annotated `@interface` holds roughly 276 KB of javac name
  table in the per-scanner facts cache — the cache policy is the
  consumer's (#464).
- The collector's `lastSegment`/`leadingName`/`trailingName` split the
  javac-NORMALIZED `Tree.toString()` of an identifier or member-select
  (no regex over source text); every other shape that reaches them is
  javac-rejected and resolves UNPROVEN/UNRESOLVED.
- The qualifier walk's `typeWalked` applies no
  `untrusted`/`locallyEnclosed` filter (a parse failure empties
  `types()` and abstains; a degraded unit that still parses is the
  reachable gap), reachable only through qualifier shapes javac rejects
  (a compile error, so no valid-code false DEFINITE).
- A lone Ctrl-Z byte truncates a unit with no javac diagnostic — javac
  itself truncates there and a dropped suffix cannot reshape an earlier
  `@Target` use.

S2a-2/S2a-3's register (#464/#465, each named at its own DD):
named-module cross-package permits; the textual-fallback lane (escaped
keywords, annotated entries on index-unowned files); the class-prefix
binary-implements over-decline; the occurrence-lane cross-file permits
skip (#451); the D19/D20 family (#431); the entry-side class-`p`
instance (the model register bullet's twin, via §3.4's unchanged
transplant); the `cyclicPairWithOccurrence` naive split and the
implicit-class top-level body (registered to the S2b/java25
follow-ups).
