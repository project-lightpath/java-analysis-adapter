# PLAN-428-REBUILD — the S2a rebuild: the re-split + the @Target binding-resolution model (#462/#463)

Spec of record for the S2a model slice; the re-split proposal for the
whole slice. Rev 13 — round 11's findings fixed: the last surviving
"inert for the expression lane" claim (the §2.2 venue bullet) carries
the verdict-layer semantics instead; the #462 body FULLY re-synced
(the rev-12 sync had reached only its banner and Size bullet — the
five stale spots closed: 89 cells, the e02-e14/m01-m16 enumeration,
22/39, the 14-cell extension list, the rung-6 claim); §2.1b's census
scope runs 1-5; §2's agreeing-cells sentence names the four
probe-confirmed agreeing cells. The battery holds 89 self-contained
cells; the census is 89 / 29 disagree (27 FD + 2 FR) / 60 agree. The
closed loop's history lives in PR #459 and the reference tree; this
plan carries rules and requirements only.

## 0. Rulings this plan executes

- PR #459 closed unmerged per the owner's re-split ruling (the #243/#280
  precedent). The round trail receipt: RED/GREEN/REFACTOR_459 CR1, CR2,
  the FD re-rule batches, LATE3, FINAL, R4 — `2b322e55~1..2b3992c3`
  (37 commits, `git rev-list --count` receipt) on `s2a-428-rework` —
  never reached zero findings on the @Target family
  because fixes closed demonstrated cells instead of the derived JLS
  matrix. The slice re-splits into smaller PRs, rebuilt FRESH off
  `origin/main`.
- Design mandate: the @Target family closes at design time as ONE
  binding-resolution model (Form A) — a single ordered pass over the
  unit's import/scope facts producing per-fact proven/unproven with the
  evidence chain; a cell per matrix cell; no stacked booleans threaded
  through methods.
- REFACTOR is a doing phase (owner ruling, per the rebuild bootstrap):
  after GREEN, the restructuring is DONE — expect real Form A commits,
  never reflexive null Form B receipts.
- Budget ceilings are owner-ruled per PR: stop-and-escalate, never fix
  past one. Never resolve CR threads, never force-push, never merge.
- The matrix derivation is the requirement set for the model slice:
  **89 probe cells** under the pinned javac 17.0.21.1
  (`/Users/jgil/.cache/project-lightpath/jdk-17.0.21.1+2`), receipts at
  `probes/matrix/` (session-side,
  `/private/var/folders/r7/gktmmltd1zq7wqhsjjslwsm80000gn/T/opencode/s2a-review-459/probes/matrix/`).
  `run.sh` is self-contained: it authors (including `libsrc/`), runs,
  and reports EVERY cell
  (t 31, e 14, m 16, g 18, a 10; ids g01/g16/e01/e05 never allocated);
  the pre-amendment receipts are preserved in
  `matrix-pre-amendment-backup/`. Current-implementation verdicts are
  traced against HEAD `2b3992c3`.
- Reference assets: branch `s2a-428-rework` @ `2b3992c3` — READ-only,
  never pushed. Known-good content transplants; the stacked-boolean
  design does not (§3.4).

## 1. The re-split (owner-ruled; sub-issues #462-#466 cut under #428)

Five PRs, each a fresh branch off `origin/main` (the #300-#303
precedent: rebuilt fresh, never sliced from the reference tree).
**RATIFIED (owner ruling, 2026-12-29): the chain; the parameterized-pin
cell shape; #462's ceiling ~1.6k; #463's ceiling ~1.1k; the collector
as a NEW class.**

| sub-issue | content | cells | est. gross | deps |
|-----------|---------|-------|-----------|------|
| #462 S2a-1a — the @Target binding-resolution pass | parse-side scope facts (NEW collector class — ruled), the two-lane ladder + kind filter + per-scanner memoized index; API resolve(name) → RESOLVED/AMBIGUOUS/UNRESOLVED/UNPROVEN + evidence chain | the 61 t/e/m cells: 22 discriminating NAMED + 39 agreeing pins as parameterized data rows | **~1.6k (ruled)** | none |
| #463 S2a-1b — the whole-argument-list validator + verdict | the F1 validator + the five-class verdict vocabulary + the entry-facing API; verdict assertions on the 61 + the g/a cells | the 28 g/a cells: 7 discriminating NAMED + 21 agreeing pins as parameterized data rows (the ruled shape applies across both slices) + verdict lines on the 61 | **~1.1k (ruled)** | #462 merged; #462b (#470) merged |
| #464 S2a-2 — Universe sealed-admission core + permits | Universe core + permits machinery + its ODSR sealed cells + the 7 Universe consumer sites + wildcardPresent with its Universe consumers + the kind-matrix cells | its own DD | est. at DD | #463 merged |
| #465 S2a-3 — the Suppliers supplier-lane predicate | hierarchyEdgesValid, direct-member arms, inherited gates + the 3 Suppliers consumer sites + wildcardPresent's Suppliers consumers + the Suppliers-predicate ODSR cells | its own DD | est. at DD | #464 merged |
| #466 S2a-4 — TL12 + spelling/migration | TL12 rowEscapeDeclined + the spelling/migration cells + the stranded-hunk cross-check | its own DD | est. at DD | #464, #465 |

Per-site and per-hunk assignment (the split's contract):

- **The 10 `entryAnnotationsProven` consumer sites**: Universe :1802,
  :2658, :2922, :3864, :5018, :6145, :6576 ride S2a-2 (#464; they land
  with the sealed region); Suppliers :2079, :2125, :2157 ride S2a-3
  (#465). All ten consume #463's verdict API.
- **`SupertypeEntry.wildcardPresent`** lands WITH its consumers — the
  flag + `extendsClauseOfFacts`/`backEdgeNames` in S2a-2,
  `factsExtendsClause`/`factsImplementsNames` in S2a-3 — never after
  them (no throwgap stopgap, no untested #399 behavior; issue #428's
  owner ruling maps #399 "here").
- **Cells ride the production they pin** (TDD across the split): the
  kind-matrix cells (`extendingDeclarationHasSealedModifier`) and
  `finalInterfaceSubinterfaceAbstains` ride S2a-2; ODSR cells
  distribute by adjudicated predicate — Universe-predicate cells in
  S2a-2's batch, Suppliers-predicate cells in S2a-3's.
- **`Suppliers:94` kind-gate caller hunks**
  (`singleStaticImportKindDecisionResolving`) stay on S2b-3's books —
  issue #428's own assignment; no PR of this split claims them.
- **#462 lands with no production consumer** until #464/#465 wire the
  sites (compile-clean unused, receipted per the `directMemberEdgeValid`
  precedent — issue #428's hunk contract); #463's API is the seam the
  consumers call.
- **The OWNER-VETO FLAG on the partial-ODSR carve** (issue #428 body)
  transfers to S2a-2 (the PR that creates the test file): surface
  before cutting.
- S2a-2/3/4 sizes are estimated at their own DDs; if an estimate
  exceeds ~2k, the split decision is surfaced to the owner BEFORE
  cutting, per AGENTS.md. Their scoping basis is issue #428's
  method-hunk inventory, re-verified against the RED/GREEN commits at
  cut time. The reference tree's PLAN-428 rev 3 + PLAN-428-CR1 +
  PLAN-459-CR2 carry transplant detail; they are reference, not spec.

## 2. The model slice's requirements — the matrix (spec of record)

Derived: JLS 6.4.1/6.5/6.5.5.1 name resolution (axes 1a/1b/1c) × 9.7.1
element-value grammar (axis 2) × 9.6.4.1/9.7.4 applicability (axis 3).
**89 cells; 29 disagree (27 false DEFINITEs + 2 false retains); 60
agree.** The DISAGREE census is fully PROBE-CONFIRMED — five
`TargetCensusProbeTest` runs at throwaway worktrees of `2b3992c3`
(pinned JDK) covered every disagree cell's fixture through the
reference harness's `hierarchyEdgesValid` seam: run 1 the 10 extension
cells (10/10 ADMIT); run 2 t26/e13 ADMIT, t27 RETAIN; run 3 g20 ADMIT;
run 4 the 14 demonstrated cells (N1-N12 ADMIT, N13/N14 RETAIN) plus
t28 ADMIT, t29 RETAIN (the @interface-only safety net), m15 RETAIN;
run 5 e14 ADMIT, m16 ADMIT. The REMAINING agreeing cells' current
side rests on the derivation trace cross-verified by eleven review
rounds (the four agreeing cells t27/t29/m15/m16 are additionally
probe-confirmed, §2.2); the javac side of every cell is
battery-receipted. Every verdict below is a verbatim receipt from
the amended battery.

### 2.1 The demonstrated disagree list (14 discriminating RED cells — probe dir + receipt)

12 false DEFINITEs over javac-rejected source, 2 safe-direction false
retains over legal Java:

| id | probe | shape | javac (pinned 17.0.21.1) | derived | closed-loop current |
|----|-------|-------|--------------------------|---------|---------------------|
| N1 | e02 | user-enum `ElementType` single-type import, bare qualifier | `incompatible types: p2.ElementType cannot be converted to java.lang.annotation.ElementType` | reject | ADMITS (false DEFINITE) |
| N2 | e02b | user-class `ElementType` with field alias | `an enum annotation value must be an enum constant` | reject | ADMITS |
| N3 | e03 | same-CU user enum `ElementType` | `incompatible types: p.ElementType …` | reject | ADMITS |
| N4 | e04 | same-package user enum `ElementType` (another CU) | `incompatible types: p.ElementType …` | reject | ADMITS |
| N5 | e07 | no `ElementType` binding at all | `cannot find symbol` — `symbol: variable ElementType` (the qualifier's leading name resolves as an expression name first) | reject | ADMITS |
| N6 | g05 | `{TYPE_USE, 0}` mixed argument list | `incompatible types: int cannot be converted to ElementType` | reject | ADMITS |
| N7 | g06 | nested array `{{TYPE_USE}}` | `annotation value not of an allowable type` | reject | ADMITS |
| N8 | g09 | `other = TYPE_USE` unknown element name | `cannot find symbol` + `annotation @Target is missing a default value for the element 'value'` | reject | ADMITS |
| N9 | g14 | `new ElementType[]{TYPE_USE}` | `'new' not allowed in an annotation` | reject | ADMITS (initializers scanned, wrapper never rejected) |
| N10 | g18 | duplicate `@Target` | `Target is not a repeatable annotation type` | reject | ADMITS (loop returns on first TYPE_USE-reading annotation) |
| N11 | t17 | nested same-CU class `Target` + on-demand `java.lang.annotation.*` | `incompatible types: Holder.Target cannot be converted to Annotation` | reject | ADMITS (`declaresAnnotationTarget` net is @interface-only; `packagesDeclaringAnyTarget` top-level-only) |
| N12 | m08 | enclosing-class static field `TYPE_USE` shadows the single-static import | `an enum annotation value must be an enum constant` (in-scope variable > single-static import, JLS 6.4.1) | reject | ADMITS (import consult never sees the unit's own scope) |
| N13 | m03 | wildcard static import `ElementType.*` | LEGAL (exit 0) | proven | retains (false retain, safe direction) |
| N14 | g15 | parenthesized `(ElementType.TYPE_USE)` | LEGAL (exit 0) | proven | retains (`ParenthesizedTree` unhandled) |

### 2.1b The derived-matrix extension (15 further false DEFINITEs — same holes at the rungs and grammars the reviews derived)

The closed loop's design ADMITS every one of these javac-REJECTED
shapes — PROBE-CONFIRMED (census runs 1-5 at throwaway worktrees of
`2b3992c3`, pinned JDK 17.0.21.1; fixtures pushed through the
reference harness's `hierarchyEdgesValid` seam). The mechanism (code
trace, cross-verified by four review rounds): `qualifierIsElementType`
PAI:858-870 accepts a bare `ElementType` unconditionally;
`targetBindingProven` WBU:3778-3801 decides `Target` from single-type
imports alone — no same-CU-member, inherited-member, or
type-parameter consult; `unitImportsElementTypeTypeUse` PAI:378-391
reads imports only; the `declaresAnnotationTarget` safety net is
@INTERFACE-only (member class/enum/record `Target`s fall through —
t17/t22/t28 — while member `@interface` `Target`s are caught — t29's
RETAIN receipt). The same holes as N1-N5/N11/N12 at other rungs. The
fresh model re-derives all 89 cells regardless; this table fixes the
census:

| probe | shape | javac (pinned 17.0.21.1) | derived | closed-loop current |
|-------|-------|--------------------------|---------|---------------------|
| t21 | same-CU top-level `Target` + single-type import of the real | `Target is already defined in this compilation unit` | reject | ADMITS |
| t22 | same-CU member `Target` + single-type import of the real | `incompatible types: Target cannot be converted to Annotation` | reject | ADMITS |
| t23 | inherited member `Target` (extends, cross-file) + real import | `annotation @Mark not applicable in this type context` | reject | ADMITS |
| e08 | inherited member `ElementType` + real import | `incompatible types: p2.Base.ElementType cannot be converted to java.lang.annotation.ElementType` | reject | ADMITS |
| e09 | on-demand USER package supplying the qualifier | `incompatible types: p2.ElementType cannot be converted to java.lang.annotation.ElementType` | reject | ADMITS |
| e09b | both on-demands (real + user) | `reference to ElementType is ambiguous` | reject | ADMITS |
| e10 | same-CU member `ElementType` + on-demand | `incompatible types: p.Holder.ElementType cannot be converted to java.lang.annotation.ElementType` | reject | ADMITS |
| e11 | in-scope field named `ElementType` | `cannot find symbol` — `variable TYPE_USE, location: variable ElementType of type Object` | reject | ADMITS |
| e12 | inherited field named `ElementType` | same as e11 | reject | ADMITS |
| m09 | inherited static field `TYPE_USE` vs single-static import | `an enum annotation value must be an enum constant` | reject | ADMITS |
| t26 | type parameter named `Target` shadows the single-type import (JLS 6.4.1/6.3) | `non-static type variable Target cannot be referenced from a static context` + use-site `not applicable in this type context` | reject | ADMITS |
| e13 | single-STATIC member-type `ElementType` import (the crossed arm, JLS 7.5.3) | `incompatible types: p2.Outer.ElementType cannot be converted to java.lang.annotation.ElementType` | reject | ADMITS |
| g20 | duplicate elements `{TYPE_USE, TYPE_USE}` | `repeated annotation target` | reject | ADMITS (the existential TYPE_USE scan never checks duplicates — probe-confirmed, third census run) |
| t28 | enclosing class's member `Target` vs single-type import (the scope-chain middle link) | `incompatible types: Target cannot be converted to Annotation` | reject | ADMITS (the imports-only decision never consults the enclosing scope — probe-confirmed, fourth census run) |
| e14 | type parameter named `ElementType` captures the qualifier's TYPE-FALLBACK (the t26 mirror) | `non-static type variable ElementType cannot be referenced from a static context` + `an enum annotation value must be an enum constant` + use-site `not applicable` | reject | ADMITS (qualifierIsElementType bare-accepts — probe-confirmed, fifth census run) |

### 2.2 The rung × name coverage matrix (61 t/e/m pins: 22 disagree, 39 agreeing)

Every ladder rung × every name is pinned, including the round-4/6
additions (the type-parameter rung, the crossed import-kind arms, the
scope-chain middle link, the field × static-on-demand pair); zero
UNCOVERED. Cell lists are the battery's own ids:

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
| type parameter (JLS 6.4.1/6.3) | t26 | e14 — NOT inert: the qualifier falls back to the type lane, where the type parameter captures (JLS 6.4.1) | m16 — inert and now PINNED (type parameters never capture expression positions) |
| qualified spelling | t11, t12 | e06 (+t11) | t11 |
| decided-absent (no claimant anywhere) | t10 | e07 (= §2.1 N5) | m05 |

- t27's, t29's, and m15's current-side classifications are
  probe-confirmed RETAIN (t27: the imports-only consult never sees the
  single-static member-type import; t29: the @interface-only safety
  net catches the member `@interface Target`; m15: the wildcard static
  never enters the exact-FQN set) — agreeing pins, unlike their
  siblings e13 and t28. m16's is probe-confirmed ADMIT (the direct
  single-static import supplies on both sides).
- The type-parameter rung's verdict-layer rule: a type parameter is
  never the real `java.lang.annotation.Target`/`ElementType`, so the
  rung never flips a PROVEN — but it DOES decide the type-fallback for
  the qualifier (e14's capture), while the TYPE_USE member's
  expression position never reaches it (m16). The earlier "inert for
  the expression lane" note was FALSE for the qualifier column —
  round 10's finding, closed by e14/m16.
- The type-parameter rung's comparisons: against imports, the JLS
  6.4.1 shadowing rule (t26 is the import-comparison receipt); against
  member types of the SAME owner, javac binds the member type —
  declared (cr29) or inherited (cr42; javap on the annotated type
  shows the member) — so the rung is the weakest claimant within its
  owner scope (§3.2 step 4). The
  AGENTS ladder omits this rung — the deliberate deviation and its
  verdict-layer semantics (never flips a PROVEN; decides the
  qualifier's type-fallback — e14; never captures the TYPE_USE member
  — m16) are recorded HERE (the DD), per the owner's venue ruling
  (2026-12-29: AGENTS.md carries rules only; decisions and their
  rationale live in DDs/ADRs — never a dumpster).
- The AGENTS ladder's block-scoped rungs (local class, lambda
  parameter, catch parameter, instanceof pattern variable) are
  structurally unreachable for this model's contract and therefore
  carry no rows: a `Mark` consumable at an entry site must be
  package-nameable, so no block scope can sit on the `@Target` fact's
  enclosing chain, and the argument expressions sit at
  type-declaration level. "Zero UNCOVERED" stands against the full
  JLS/AGENTS derivation under that premise.

Decided-absent receipts: t10 `cannot find symbol` — `symbol: class
Target`; m05 `cannot find symbol` — `symbol: variable TYPE_USE`; e07
is §2.1's N5.

- `*t09` is the one cell where the scan-side and javac-side verdicts
  diverge by design: javac (with the classpath lib) rejects, but the
  external on-demand package's contents are unestablishable from the
  source scan — the derived verdict is UNPROVEN-BINDING (retain, the
  safe direction).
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
  e08-e10, e13)**: the same JLS 6.4.1 ladder already built for
  `Target`, applied to `ElementType` — at every rung (inherited member
  e08, on-demand user package e09/e09b, same-CU member e10, the
  single-static member-type crossed arm e13).
- **F3 in-scope declarations shadow the consulted import (N11, N12,
  t21, t22, t23, t26, t28, m09)**: the ladder IS JLS 6.4.1
  precedence — at every rung (same-CU top-level t21, same-CU member
  t22, the scope-chain middle link t28, inherited member t23, type
  parameter t26, inherited field m09) — so these cannot exist as
  special cases. m15 (field vs static-on-demand) is the family's
  AGREEING receipt: run-4 probe-confirmed RETAIN — the field captures
  the expression position (derived REJECTED-BINDING, `incompatible
  types: Object cannot be converted to ElementType`) and the closed
  loop also retains (the wildcard static never enters the exact-FQN
  set).
- **F4 legal constant spellings missed (N13, N14)**: the one-pass
  binding resolution closes them as a side effect.
- **F5 the kind asymmetry (e11, e12 vs t24, t25, m10-m13 — all new
  receipts)**: the ladder needs TWO name-position rules. A field named
  `ElementType` in scope (own or inherited) CAPTURES the qualifier,
  because `ElementType.TYPE_USE` resolves its leading name as an
  expression name first (`cannot find symbol: variable TYPE_USE,
  location: variable ElementType of type Object`). But a field named
  `Target` NEVER captures the meta-annotation's type position (t24,
  t25 LEGAL — the single-type import survives), and a TYPE named
  `TYPE_USE` never captures the expression position (m10-m13 LEGAL —
  the single-static import's variable binding survives). One ladder,
  kind-filtered per name position.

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
  a plain class). The
  initializer-form `new ElementType[]{}` (g14) rejects cleanly. The
  crash is the receipt; the model still rejects the shape on grammar
  grounds (`new` never allowed in an annotation value).

## 3. The model slice's design — the ONE model

### 3.1 Parse side — a NEW collector class, not PermitsAstIndex growth

`UnitFacts` gains raw scope facts — NO pre-digested booleans — and the
collection lives in a NEW class (not PAI method growth): the reference
tree's PAI re-derived GodClass baselines at nearly every batch
(WMC/ATFD 165/118 at `2b3992c3`); #462's budget includes the
lint-baseline re-derivations its growth forces. Facts per compilation
unit:

- declared types at every nesting depth, kind-recorded (class /
  interface / @interface / enum / record) — the same-CU rung,
  including member types (N11's hole);
- field names per enclosing scope — the in-scope-variable rung (N12's
  hole);
- each `@interface`'s `@Target` annotation TREES verbatim (argument
  trees, spellings, positions), collected recursively into member
  types (transplant shape: the reference `collectAnnotationTargets`
  recursion);
- imports: main's `ImportFact` (static/on-demand/sentinel), reused
  UNCHANGED. The binding pass withholds the WHOLE unit's `@Target`
  binding (UNPROVEN) on ANY error-sentinel import: a sentinel's name
  is erased, so it could supply the spelling at any rung (cr12, cr22,
  cr23). The catch-all below covers every recovery shape without a
  sentinel.

**Degrade the scope facts, never the parse** (the reference's CR
5090501674 lesson, commit be1b042b): main's `parse()` (PAI:243-251)
withholds the WHOLE unit's parse facts on a collector RuntimeException
— the collector must catch its own walk exceptions and record a
DEGRADED scope (`TargetScopeFacts.DEGRADED`), so a g13-shaped tree
keeps the unit's parse facts (types, imports, permits). A failed
scope walk withholds the `@Target` BINDING for the unit (UNPROVEN —
no use in the unit is decidable; deliberate); it never withholds the
unit's parse facts. The same degrade fires on ANY javac ERROR
diagnostic over the unit (`PermitsAstIndex.parseUnit`): javac's
recovery reshapes the tree in ways no per-shape sentinel enumerates —
imports dropped after a stray statement or a type declaration or
behind a BOM, an erroneous package clause, any body error (cr30-cr34,
javac-checked). This is javac's own verdict, not a hand-rolled shape
list (AGENTS.md parser selection). Blast radius: a unit with any
syntax error — including syntax newer than the running JDK's source
level — withholds its `@Target` binding; the resolver has no consumer
until #464, and abstention is the safe direction. Determinism: cr4's
fixture overflows javac's parser only at the default 1 MB stack (it
turns red at 3 MB+), so the unit-level gate is pinned by the syntax-
error cells (cr30-cr34) and the degraded-holder cells (cr36-cr38),
which do not depend on stack size.

### 3.2 The binding-resolution pass (new class; named at RED_01a)

ONE pass per compilation unit, per resolved name (`Target`, the
`ElementType` qualifier's leading name, the `TYPE_USE` member) — TWO
LANES, because the receipts demand it (round-4 finding 1: a single
numbered order is not executable — the e11/e12 field-captures-import
receipts contradict a first-claim walk, and rung numbering that puts
imports above fields inverts them):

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
   step 4, owner by owner. The AGENTS ladder omits this rung; the
   deviation is deliberate and recorded in this DD (§2.2) per the
   owner's venue ruling — AGENTS.md is not amended. The rung is NOT
   inert for the expression lane: the qualifier's type-FALLBACK
   reaches it and the type parameter captures (e14); the TYPE_USE
   member never does (m16).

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
chain. Memoized per scanner (transplant: the reference `WeakHashMap`
index pattern).

### 3.4 Deletion register — NOT transplanted from the reference tree

The stacked-conjunct machinery: `AnnotationTargetFact`'s pre-digested
fields (`typeUseTargeted`, `openSimpleTarget`, `simpleTargetSpelling`,
`importedTargetFqns`), `targetBindingProven`,
`unitImportsElementTypeTypeUse`, `unitDeclaresTarget`,
`qualifierIsElementType`, `readsTypeUse`,
`onDemandTargetSupplyEstablished`, `packagesDeclaringAnyTarget`
(top-level-only), the `declaresAnnotationTarget` @interface-only net,
and `bySimple`'s disagreeing-pair map (already deleted in the
reference's own CR2 round — listed to forbid its reintroduction).
None of these shapes recur in the model slice; the ladder subsumes
them.

### 3.5 Transplant register + the entry-side boundary

Transplanted: the memoized per-scanner index; the parse-side recursion
into member types; the 10 `entryAnnotationsProven` consumer call-site
CONTRACTS (the sites themselves ride #464/#465 per §1); the fail-closed
retain vocabulary; the reference ODSR seam-harness test helpers
(~120 lines — the `root`/`write`/`scanner`/admission chain,
transplanted verbatim as #462's test harness).

**The entry-side boundary (review finding 6)**: the reference's
`entryAnnotationsProven` also resolves WHICH `@Mark` a bare entry
spelling denotes — `sentinelOrOneSegmentImportShaped`,
`declaresTopLevelName`, `singleTypeImportFqns`,
`relativeProvenByPackage` (WBU:3594-3663). That entry-name ladder is
NOT the model's: it transplants UNCHANGED with the consumer sites
(#464/#465). The model (#462/#463) owns only the
`Target`/`ElementType`/`TYPE_USE` resolution. The battery's `Use.java`
always resolves `@Mark` same-package — the entry-name ladder is
outside the model's matrix by construction, and the plan registers no
cells for it.

### 3.6 Option-selection ledger (the addition budget's per-decision rows)

- **REUSE**: main's `ImportFact` UNCHANGED (a review round added a
  `supplyUnestablishable` flag and a hand-rolled source scan; no rung
  read it, and the unit-level syntax-error degrade replaced it — both
  removed, REFACTOR_472_CR8); the reference's
  `WeakHashMap` index pattern; the entry-side `@Mark` name ladder +
  the 10 consumer call-site contracts (transplant with #464/#465);
  the CR 5090501674 degrade-the-scope-facts fix shape (binding
  withheld for the unit, parse facts kept); the
  `collectAnnotationTargets` traversal shape; the ODSR seam-harness
  test helpers (~120 lines, §3.5).
- **EXTEND main's parse walk**: `TypeFacts` already records kind and
  nesting at every depth — the collector adds field names and
  `@Target` trees on the same walk, never a second traversal.
- **ADD, mandate-receipted**: the two-lane ladder (~300 lines —
  nothing on main resolves names; the reference's machinery is the
  stacked-boolean design the mandate deletes); the validator +
  five-class vocabulary (~400 lines across #462/#463 — every class
  named by its receipts).
- **The collector's placement — RULED (owner, 2026-12-29): NEW
  class** (receipt: the reference's PAI GodClass history — WMC/ATFD
  re-derived at nearly every batch; the extend-PAI alternative's
  ~150-line saving does not justify the lint-baseline churn risk).

## 4. Cells

- ONE cell per battery cell (89). Fixture = the probe's
  `Decl.java`/`Use.java` transcribed verbatim (the probe dir pins the
  mapping by construction). **The ruled cell shape (owner,
  2026-12-29): the 29 discriminating cells are NAMED `@Test` methods
  (the repo convention — each names its failure mode); the **60**
  agreeing pins land as PARAMETERIZED data rows over transcribed
  fixtures (39 rows in #462's lane, 21 in #463's — one harness per
  slice, the census probes' own pattern) — the shape applies across
  both slices.** Assertion layers:
  #462's 61 t/e/m cells assert the per-name binding outcome
  (RESOLVED identity / AMBIGUOUS / UNRESOLVED / UNPROVEN, with the
  reason); #463's 28 g/a cells assert the final derived verdict with
  its reason class, AND #463 adds the derived-verdict assertion to
  each of the 61 existing fixtures (one verdict line per cell). t09
  asserts UNPROVEN at the binding layer (the scan-side outcome —
  §3.3 maps it to UNPROVEN-BINDING at the verdict layer) with its
  javac receipt cited in the cell.
- The 29 §2.1/§2.1b rows are the discriminating cells; the §2.2
  matrix's cells land in their slice's lane (the 15 post-amendment
  discriminating cells among them as NAMED cells; the agreeing
  remainder as data rows); the §2.2b grammar table's cells likewise;
  each post-amendment cell (t20-t29, e08-e14, m09-m16, g20) lands in
  its slice's lane.
- Test class: NEW, model-level (the seam-harness scanner + the model's
  public API; no supplier-lane dependency). No edits to existing tests
  (the plan sanctions none).
- Pairwise interaction minimum (AGENTS): covered by named cells —
  import × declaration (t13, t21, t22), member × on-demand (t17, t18,
  e10), field × import (m08 static; e11 single-type; m15
  static-on-demand), inherited × import (t23, t25, e08, e12, m09,
  m13), type parameter × import (t26), import-kind × name (t27, e13,
  t29 — the grid's arms), scope chain × import (t28), on-demand ×
  same-package (t20), grammar × binding (g05-g14 against real
  bindings), grammar × quantifier (g03, g07 — the at-least-one/every
  pair).

## 5. Probes + coverage map

- Receipt rule: every row cites its probe dir's `err.txt`/`exit.txt`
  (verbatim javac under the pinned JDK). A direction claim (admit /
  retain) carries a probe receipt (r1); a barrier claim names its
  region class (r2); every binding claim carries its compile-truth
  premise — the probe's `Use.java` compiles ONLY under the claimed
  binding (r3).
- The map: §2.1's 14 rows + §2.1b's 15 rows, §2.2's rung × name
  matrix (every cell named), §2.2b's grammar table (every row named),
  §2.3's five families, §2.4's applicability set. Location and
  observed result fill at GREEN / pre-push; a row holding a probe name
  with no observed output is blank, never absent.
- g13's crash receipt (§2.4) rides its row verbatim — exit 4 is the
  observed result, never laundered to a clean rejection.

### 5.1 The delivered map (#462's 61 t/e/m cells — locations + observed)

All 61 cells live in `TargetBindingMatrixTest` and were observed
green at the rebased HEAD `49b83230` (the cells run 61/61, zero
failures; `make adapter-test` BUILD SUCCESS across all lanes;
`make java-lint` PASS under the pinned JDK 17.0.21.1). The review
rounds then added the regression cells cr1-cr46 (cr40/cr41 ride as
extra rows on e14/t32; cr46 is a unit-level predicate cell) and the
CONTRACT table (identity and deciding-rung evidence per binding); at
879d7579 the class runs 126 tests (85 named + the 41-row agreeing
lane), the
counts below being the original 61-cell baseline:

- **The 22 named discriminating cells** (§2.1's N1-N12 +
  §2.1b's t/e/m extension rows): `n1UserEnumElementTypeImportResolvesNotReal`,
  `n2UserClassElementTypeAliasResolvesNotReal`,
  `n3SameCuUserEnumElementTypeResolvesNotReal`,
  `n4SamePackageUserEnumElementTypeResolvesNotReal`,
  `n5ElementTypeAbsentResolvesUnresolved`,
  `n11SameCuMemberTargetBeatsOnDemand`,
  `n12EnclosingFieldTypeUseShadowsStaticImport`,
  `n13WildcardStaticImportSuppliesReal`,
  `t21SameCuTopLevelTargetBeatsImport`,
  `t22SameCuMemberTargetBeatsImport`,
  `t23InheritedMemberTargetBeatsImport`,
  `t26TypeParameterTargetShadowsImport`,
  `t28EnclosingMemberTargetBeatsImport`,
  `e08InheritedMemberElementTypeBeatsImport`,
  `e09OnDemandUserPackageElementTypeNotReal`,
  `e09bBothOnDemandsElementTypeAmbiguous`,
  `e10SameCuMemberElementTypeBeatsOnDemand`,
  `e11InScopeFieldElementTypeCapturesQualifier`,
  `e12InheritedFieldElementTypeCapturesQualifier`,
  `e13SingleStaticMemberTypeElementTypeNotReal`,
  `e14TypeParameterElementTypeCapturesFallback`,
  `m09InheritedFieldTypeUseShadowsStaticImport`.
- **The 39 agreeing pins**: the `agreeingPin` parameterized lane
  (`@MethodSource("agreeingRows")`), rows t01-t20/t24/t25/t27/t29,
  e06, m01-m16 minus the named — each row's (id, spelling, outcome,
  real) tuple is its observed expectation, all green.
- **The fixtures**: `src/test/resources/target-matrix/<id>/` —
  mechanical verbatim copies of the battery's Decl/Use/aux sources
  (area 5 verified all 61 byte-identical, both directions); the
  battery's aux subdirectories (e.g. `p2/`) are FLATTENED to the
  cell root — safe because `SourceFile.packageName` is parsed from
  the declared `package` statement, not the path (the receipt for
  the layout decision).
- **The 28 g/a cells** (§2.2b + §2.4) ride #463's map; their javac
  receipts are §2's tables.
- **t09's javac receipt** (the promised citation): battery cell
  `t09/` — Decl `import p3.*;` with the classpath-only
  `p3.Target`; javac (with the lib) rejects at the use site
  (`annotation @Mark not applicable in this type context`, exit 1);
  the source scan cannot establish p3's contents → UNPROVEN, the
  sole scan-vs-javac divergence cell.

## 6. Sequence, gates, budget

0. THIS plan's adversarial review loop: fresh-context subagent, full
   review per `coderabbit-review-loop` — loop until no actionable
   findings; escalations are owner rulings.
1. **RATIFIED (owner, 2026-12-29)**: the five-PR chain, the
   parameterized-pin shape (the 29 discriminating cells named, the
   60 agreeing pins as data rows — both slices), #462's ceiling ~1.6k,
   #463's ceiling ~1.1k, the collector as a NEW class, and the
   type-parameter rung recorded in this DD (AGENTS.md unamended).
2. **One confirming review round** on this ruling-amended rev — the
   rulings changed §1/§2.2/§3.2/§3.6/§4/§6; the round verifies the
   amendment, then the loop is closed.
3. **S2a-1a (#462)**: RED_01a — the 22 named discriminating cells +
   the 39-row parameterized lane against a compile
   stub of the ladder's seam; GREEN_01a — the collector + ladder +
   index, minimal; REFACTOR_01a — Form A, the restructuring DONE;
   EVIDENCE_01a — gates; pre-push topology; the OCR gate loop to
   recorded-0 in the ensemble form; PR opens; `@coderabbitai full
   review`; findings dispositioned before any merge (the owner
   merges).
4. **S2a-1b (#463)**, after #462 AND #462b (#470 — the supplier
   rule family) merge: RED_01b — the 7 named
   discriminating cells + the 21-row parameterized lane +
   the verdict assertions against a validator stub on the real
   ladder; GREEN_01b; REFACTOR_01b; EVIDENCE_01b; topology; OCR gate;
   PR opens.
5. Gates at every EVIDENCE step, all exit 0: `make adapter-test`
   (zero failures), `make java-lint` (zero findings), `make
   adapter-coverage` (85% floor), `make supply-chain-scan`,
   `make license-inventory`; every probe the plan promised runs
   before the push, never dispositioned by inspection.
6. S2a-2/3/4 (#464-#466): their own DDs at their own time, the same
   loop shape.

Budget (RULED; stop-and-escalate on breach, never fix past one):

- **#462 ceiling ~1.75k gross** (RULED, owner 2026-12-30 — raised
  from 1.6k). The plan-stage landing estimate was 1,747 (production
  ~904 + tests 309 + fixtures 534); the plan-stage and pre-push checks
  are ENFORCED: any drift past the ruled ceiling is stop-and-escalate,
  never a fix through.
- **BREACH, escalated and ruled (owner, 2026-12-30)**: the measured
  gross is **3,675** ADDED lines at 879d7579 (production 1,663 + test
  Java 977 + fixtures 1,035; `git diff --numstat origin/main`
  insertions — 3,678 with the 3 deleted production lines), about 110%
  over the ruled ceiling — 2,198 at PR open, then the
  CodeRabbit rounds and the pre-push sweeps (cr1-cr46 cells, the
  ladder/sources fixes, the contract table). It was 3,551 added lines
  at c92ac02f (production 1,634 + test 923 + fixtures 994, the CR8
  batch production net NEGATIVE: the dead `supplyUnestablishable` scan
  removed, the unit-level syntax-error degrade added); the sweep
  round-2 batch (CR9/CR10) added +124 — the inherited-rung order and
  withhold, the single untrusted-unit predicate, and their cells.
  The estimate's production figure (~904) is superseded by the
  measured 1,663. Owner ruling: PROCEED and record the overage here
  — no further split mid-review (AGENTS: never
  split mid-loop); the supplier-machinery family is already split to
  #470 (#462b), and the supplier findings routed there are NOT fixed
  in this PR (§7 register).
- **#463 ceiling ~1.1k gross** (ruled): production ~350-450 + tests
  ~450-600 (7 named cells + the 21-row lane + the verdict lines on
  the 61) — comfortably under.
- **REFACTOR is budgeted net-zero**: REFACTOR_01a/01b are Form A
  restructuring phases — moves, extractions, renames, never growth; a
  refactor commit that grows the PR past its ceiling is itself a
  stop-and-escalate signal.

## 7. Residuals (registered per PR, not waived)

The model slice's register (#462/#463):

- Binary `@Target` annotations (jakarta et al.) are unprovable by the
  scan-owned lookup — annotated entries carrying them retain (safe
  direction; transfers from #459's register).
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
  below (it rides §3.5's unchanged entry-name-ladder transplant —
  the #459 register's receipted manifestation). Routed to the
  cross-package/name-resolution policy follow-up; the FLPATH-5124
  family.
- Inherited rungs are single-level only (§2.2's residual row — the
  FLPATH-5124 family).
- Routed to #470 (#462b, owner ruling 2026-12-30 — the supplier-
  machinery family; consumer-less here, so none is a live false
  DEFINITE): the inherited rungs apply no access check to inherited
  member types or package-private fields across packages (A4; A5 —
  the inherited rungs ignoring `parseFailed`/degraded suppliers — is
  FIXED here, cr43/cr44: the unit-level syntax-error degrade made it
  a regression, so `walkedSuperclass` withholds); an interface owner's
  `extends` entries and superinterfaces are unfollowed (A4's E5
  default: UNPROVEN); the superclass arm collapses neither repeated
  nor conflicting single-type/on-demand suppliers, ignores
  static-on-demand suppliers, and resolves no lexical superclass
  name (a member type of an enclosing class) (A4);
  `samePackageClaim` treats duplicate same-package top-level
  declarations as one claimant instead of withholding on the poisoned
  name (#470's poison-blindness item), and the superclass arm
  (`resolvedByFqn`, the on-demand skip) reads a poisoned superclass FQN
  as NO superclass while the holder arms abstain on the same poison
  (sweep round 3: `Base` declared twice across roots, javac binds the
  member of the single-root build); the type-parameter rung's
  `type-parameter` identity (real=false) is a fabricated identity when
  the member is really inherited through a supertype the model never
  follows — an `implements` clause, a multi-level chain, an interface
  owner's `extends` (javac binds the inherited member in all three;
  the same unfollowed-supertype residual §2.2 registers for the import
  arms, now enumerated for this rung); the same-package and on-demand
  claimant lanes read the scanner's TEXTUAL declaration names
  (`packageTopLevelDeclarations`, `topLevelFiles`), so a sibling file
  declaring `@interface Tar\u0067et` (JLS 3.3 — javac folds the escape)
  is invisible and the on-demand `java.lang.annotation.Target` binds
  real=true where javac binds the sibling's `p.Target`, and a
  compile-invalid reshaped sibling (`package q; package p;`) keeps the
  wrong package — the lanes consult no `untrusted` of sibling units
  (sweep round 3; the fix is to take top-level names from the javac
  facts' `types()`); the static-on-demand field supply
  ignores same-package package-private static fields (A2) and the
  type-supply twin — `accessibleStaticMemberType` is PUBLIC-only, so a
  same-package package-private or protected static member type misses
  a single-static or static-on-demand import (A2, pre-push sweep
  2026-12-30); a single-static import through a SUBTYPE holder
  (`import static p2.Sub.Target`, `Target` declared in `Sub`'s
  superclass or superinterface) finds no member in the holder's own
  declarations and falls through to the on-demand supply (A4's E5
  default applied to the static-import holder: UNPROVEN when the
  holder has an unfollowed extends clause); and
  on-demand package imports count package-private top-level types of
  another package as claimants (the scanner's `TypeInfo` carries no
  modifiers).
- Accepted, with receipts (pre-push sweep, 2026-12-30): `TargetUse`
  retains javac's annotation tree, so a unit with a `@Target`-annotated
  `@interface` holds roughly 276 KB of javac name table in the
  per-scanner facts cache — the cache policy is the consumer's (#464);
  the collector's `lastSegment`/`leadingName`/`trailingName` split the
  javac-NORMALIZED `Tree.toString()` of an identifier or member-select
  (no regex over source text), and every shape that reaches them with
  anything else is javac-rejected and resolves UNPROVEN/UNRESOLVED
  (read from the resolver; no false DEFINITE found); the qualifier
  walk's `typeWalked` applies no `untrusted`/`locallyEnclosed` filter
  (a parse failure empties `types()` and abstains; a degraded unit
  that still parses is the reachable gap), reachable only through
  qualifier shapes javac rejects (a compile error, so no valid-code
  false DEFINITE); a lone Ctrl-Z byte
  truncates a unit with no javac diagnostic — javac itself truncates
  there and a dropped suffix cannot reshape an earlier `@Target` use.
- g13's javac crash is the shape's receipt (§2.4) — the model's
  grammar rejection stands on JLS 9.7.1, not on the crash.
- The ladder (#462) is consumer-less until #464/#465 wire the sites
  (§1, receipted); the verdict API (#463) is the seam they call.

S2a-2/S2a-3's register (#464/#465; transfers from #459, each named at
its own DD): named-module cross-package permits; the textual-fallback
lane (escaped keywords, annotated entries on index-unowned files); the
class-prefix binary-implements over-decline; the occurrence-lane
cross-file permits skip (#451); the D19/D20 family (#431); the
entry-side class-`p` instance (the model register bullet's twin, via
§3.5's unchanged transplant); the `cyclicPairWithOccurrence` naive
split and the implicit-class top-level body (per the hunk contracts,
registered to the S2b/java25 follow-ups).
