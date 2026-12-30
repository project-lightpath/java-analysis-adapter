# PLAN-428-REBUILD — the S2a rebuild: the re-split + the @Target binding-resolution model (PR-1)

Spec of record for PR-1; the re-split proposal for the slice. Rev 4 —
the round-3 amendment: all 7 findings fixed (the stale 79 remnant, the
decided-absent row, the per-rung ambiguity rule, the JLS 7.5.3
citation, a05's control role, the t09 verdict-name standardization,
the pairwise list); 0 HIGH for the first time — the loop is
converging. The battery holds 80 self-contained cells. The closed
loop's history lives in PR #459 and the reference tree; this plan
carries rules and requirements only.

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
- The matrix derivation is the requirement set for PR-1: **80 probe
  cells** under the pinned javac 17.0.21.1
  (`/Users/jgil/.cache/project-lightpath/jdk-17.0.21.1+2`), receipts at
  `probes/matrix/` (session-side,
  `/private/var/folders/r7/gktmmltd1zq7wqhsjjslwsm80000gn/T/opencode/s2a-review-459/probes/matrix/`).
  `run.sh` is self-contained: it authors, runs, and reports EVERY cell
  (t 27, e 12, m 14, g 17, a 10; ids g01/g16/e01/e05 never allocated);
  the pre-amendment receipts are preserved in
  `matrix-pre-amendment-backup/`. Current-implementation verdicts are
  traced against HEAD `2b3992c3`.
- Reference assets: branch `s2a-428-rework` @ `2b3992c3` — READ-only,
  never pushed. Known-good content transplants; the stacked-boolean
  design does not (§3.4).

## 1. The re-split proposal (owner ratification gate — nothing cuts before the ruling)

Four PRs, each a fresh branch off `origin/main` (the #300-#303
precedent: rebuilt fresh, never sliced from the reference tree).
Estimated against the reference diff (9,183 insertions, 15 files —
verified):

| PR | content | est. gross | deps |
|----|---------|-----------|------|
| PR-1 | The @Target binding-resolution model: parse-side scope facts (new collector class), the model class, the 80-cell truth table (§2-§7) | ~2.6k | none |
| PR-2 | Universe sealed-admission core + permits machinery + its ODSR sealed cells + the 7 Universe consumer sites + SupertypeEntry.wildcardPresent with its Universe consumers + the kind-matrix cells | ~2.6k | PR-1 merged |
| PR-3 | Suppliers supplier-lane predicate (hierarchyEdgesValid, direct-member arms, inherited gates) + the 3 Suppliers consumer sites + wildcardPresent's Suppliers consumers + the ODSR cells adjudicating Suppliers predicates | ~2k | PR-2 merged |
| PR-4 | TL12 rowEscapeDeclined + spelling/migration cells | ~2k | PR-2, PR-3 |

Per-site and per-hunk assignment (review finding 7 — the split's
contract):

- **The 10 `entryAnnotationsProven` consumer sites**: Universe :1802,
  :2658, :2922, :3864, :5018, :6145, :6576 ride PR-2 (they land with
  the sealed region); Suppliers :2079, :2125, :2157 ride PR-3.
- **`SupertypeEntry.wildcardPresent`** lands WITH its consumers — the
  flag + `extendsClauseOfFacts`/`backEdgeNames` in PR-2,
  `factsExtendsClause`/`factsImplementsNames` in PR-3 — never after
  them (no throwgap stopgap, no untested #399 behavior; issue #428's
  owner ruling maps #399 "here").
- **Cells ride the production they pin** (TDD across the split): the
  kind-matrix cells (`extendingDeclarationHasSealedModifier`) and
  `finalInterfaceSubinterfaceAbstains` ride PR-2; ODSR cells
  distribute by adjudicated predicate — Universe-predicate cells in
  PR-2's batch, Suppliers-predicate cells in PR-3's.
- **`Suppliers:94` kind-gate caller hunks**
  (`singleStaticImportKindDecisionResolving`) stay on S2b-3's books —
  issue #428's own assignment; no PR of this split claims them.
- **PR-1 lands with no production consumer** until PR-2/3 wire the
  sites — compile-clean unused, receipted per the `directMemberEdgeValid`
  precedent (issue #428's hunk contract).
- **The OWNER-VETO FLAG on the partial-ODSR carve** (issue #428 body)
  transfers to PR-2 (the PR that creates the test file): surface
  before cutting.
- PR-2..4 get their own DDs at their own time; issue #428's
  method-hunk inventory is their scoping basis, re-verified against
  the RED/GREEN commits at cut time. The reference tree's PLAN-428
  rev 3 + PLAN-428-CR1 + PLAN-459-CR2 carry transplant detail; they
  are reference, not spec.

## 2. PR-1 requirements — the matrix (spec of record)

Derived: JLS 6.4.1/6.5/6.5.5.1 name resolution (axes 1a/1b/1c) × 9.7.1
element-value grammar (axis 2) × 9.6.4.1/9.7.4 applicability (axis 3).
**80 cells; 24 disagree (22 false DEFINITEs + 2 false retains); 56
agree.** Current = the closed loop's design at `2b3992c3`. Every
verdict below is a verbatim receipt from the amended battery.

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

### 2.1b The derived-matrix extension (10 further false DEFINITEs — same holes at the rungs round 1 derived)

The closed loop's design ADMITS every one of these javac-REJECTED
shapes — PROBE-CONFIRMED, not trace-derived: a scratch census probe
(`TargetCensusProbeTest`, throwaway worktree at `2b3992c3`, pinned JDK
17.0.21.1) ran all ten fixtures through the reference harness's
`hierarchyEdgesValid` seam and returned ADMIT for every one
(10/10 passing `assertEquals(true, admitted)`; surefire BUILD
SUCCESS). The mechanism (code trace, cross-verified by two review
rounds): `qualifierIsElementType` PAI:858-870 accepts a bare
`ElementType` unconditionally; `targetBindingProven` WBU:3778-3801
decides `Target` from single-type imports alone, no same-CU-member or
inherited-member consult; `unitImportsElementTypeTypeUse`
PAI:378-391 reads imports only. The same holes as N1-N5/N11/N12 at
other rungs. The fresh model re-derives all 80 cells regardless; this
table fixes the census:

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

### 2.2 The agreeing pins (56) — the rung × name coverage matrix

Every ladder rung × every name is pinned; zero UNCOVERED. Cell lists are
the battery's own ids:

| Rung | Target | ElementType qualifier | TYPE_USE member |
|------|--------|------------------------|-----------------|
| on-demand import | t07, t08a, t08b, t09*, t16, t20 (+t17/t18 member-beats-on-demand, t19 control) | t07, t16 (real pkg), e09 (user pkg), e09b (both) | m03, m14 |
| same-package top-level | t06a, t06b, t13, t20 | e04 | m11 |
| single-type / single-static import | t03, t04, t05, t13, t14, t15 | e02, e02b | m01, m02, m06, m07 |
| same-CU top-level type | t01, t02, t21 | e03 | m10 |
| same-CU member type | t17, t18, t22 | e10 | m12 |
| in-scope field | t24 | e11 | m04, m08 |
| inherited member type | t23 | e08 | m13 |
| inherited static field | t25 | e12 | m09 |
| qualified spelling | t11, t12 | e06 (+t11) | t11 |
| decided-absent (no claimant anywhere) | t10 | e07 (= §2.1 N5) | m05 |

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

### 2.3 The collapsed families + the derived kind asymmetry (load-bearing)

- **F1 whole-argument-list well-formedness (N6-N10)**: one validator
  over the full argument tree — **at least one** element resolving to
  the real `java.lang.annotation.ElementType.TYPE_USE` constant, AND
  **every** element an enum-constant reference resolving into the real
  `java.lang.annotation.ElementType` — no `new`, no unknown element
  name, no duplicates, no nested arrays, no mixed types, no
  conditionals (g17: `true ? TYPE_USE : TYPE_USE` is rejected — not an
  enum constant syntactically). The quantifier pair is load-bearing:
  every-element alone makes `@Target({})` a vacuous PROVEN over
  javac-rejected source (g07), and at-least-one alone admits the
  ill-formed lists (g05, g06, g09-g14, g17, g18).
- **F2 the bare `ElementType` qualifier is binding-blind (N1-N5,
  e08-e10)**: the same JLS 6.4.1 ladder already built for `Target`,
  applied to `ElementType` — at every rung (inherited member e08,
  on-demand user package e09/e09b, same-CU member e10).
- **F3 in-scope declarations shadow the consulted import (N11, N12,
  t21, t22, t23, m09)**: the ladder IS JLS 6.4.1 precedence — at every
  rung (same-CU top-level t21, same-CU member t22, inherited member
  t23, inherited field m09) — so these cannot exist as special cases.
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

## 3. PR-1 design — the ONE model

### 3.1 Parse side — a NEW collector class, not PermitsAstIndex growth

`UnitFacts` gains raw scope facts — NO pre-digested booleans — and the
collection lives in a NEW class (not PAI method growth): the reference
tree's PAI re-derived GodClass baselines at nearly every batch
(WMC/ATFD 165/118 at `2b3992c3`); PR-1 budget includes the lint-baseline
re-derivations its growth forces. Facts per compilation unit:

- declared types at every nesting depth, kind-recorded (class /
  interface / @interface / enum / record) — the same-CU rung,
  including member types (N11's hole);
- field names per enclosing scope — the in-scope-variable rung (N12's
  hole);
- each `@interface`'s `@Target` annotation TREES verbatim (argument
  trees, spellings, positions), collected recursively into member
  types (transplant shape: the reference `collectAnnotationTargets`
  recursion);
- imports: main's `ImportFact` (static/on-demand/sentinel) reused
  unchanged.

**Degrade the fact, never the unit** (the reference's CR 5090501674
lesson, commit be1b042b): main's `parse()` (PAI:243-251) withholds the
WHOLE unit on a collector RuntimeException — the collector must catch
its own walk exceptions and mark the single `@Target` fact unproven,
so a g13-shaped tree degrades one fact, not the unit's entire facts.

### 3.2 The binding-resolution pass (new class; name settled at review)

ONE ordered walk per compilation unit, per resolved name (`Target`,
the `ElementType` qualifier's leading name, the `TYPE_USE` member),
weakest to strongest, per JLS 6.4.1/6.5/6.5.5.1 and the AGENTS ladder:

1. on-demand imports — `java.lang` / `java.lang.annotation` checked
   directly; walked scan-owned packages against the scan's
   name-declaration sets; unwalked = unproven; ≥2 distinct walked
   claimants across the consult = AMBIGUOUS (t08b, e09b);
2. same-package top-level types (another CU);
3. single-type and single-static imports — identical collapse
   (JLS 7.5.1/7.5.3), distinct claimants = AMBIGUOUS (t15, m06); an
   import CYCLE retains;
4. same-CU declared types and their member types at every nesting
   depth;
5. in-scope variables (fields), own and single-level inherited — beat
   single-static imports by construction (N12, m09);
6. inherited member types (cross-file, single level — the extends
   clause resolved per the AGENTS site filter; the FLPATH-5124
   residual bounds this rung).

A scan-decidable ambiguity at ANY rung maps to REJECTED-BINDING
(javac-accurate — t08b, e09b, t15, m06 are all javac-rejected
`ambiguous`); only unestablishable supply maps to UNPROVEN-BINDING.

The **kind filter** (F5) applies per name position: `Target` is a
type-position name (fields never capture it — t24/t25); the
`ElementType` qualifier's leading name and the `TYPE_USE` member are
expression-position names (in-scope/inherited fields capture them —
e11/e12, m04/m08/m09; types never do — m10-m13; the qualifier resolves
its leading name as an expression name FIRST, then falls to type
rules). A QUALIFIED spelling bypasses the ladder (decides its own
binding). Output: per name, RESOLVED(identity) / AMBIGUOUS /
UNRESOLVED, with the evidence chain (which rung decided, against which
fact).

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
  (unwalked on-demand packages — t09, the sole scan-vs-javac
  divergence cell; the degradation lane);
- `REJECTED-SHAPE(reason)` — bindings real, argument list ill-formed
  (N6-N10, g10-g14, g17, g18);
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
None of these shapes recur in PR-1; the ladder subsumes them.

### 3.5 Transplant register + the entry-side boundary

Transplanted: the memoized per-scanner index; the parse-side recursion
into member types; the 10 `entryAnnotationsProven` consumer call-site
CONTRACTS (the sites themselves ride PR-2/3 per §1); the fail-closed
retain vocabulary.

**The entry-side boundary (review finding 6)**: the reference's
`entryAnnotationsProven` also resolves WHICH `@Mark` a bare entry
spelling denotes — `sentinelOrOneSegmentImportShaped`,
`declaresTopLevelName`, `singleTypeImportFqns`,
`relativeProvenByPackage` (WBU:3594-3663). That entry-name ladder is
NOT PR-1's model: it transplants UNCHANGED with the consumer sites
(PR-2/3). PR-1's model owns only the `Target`/`ElementType`/`TYPE_USE`
resolution. The battery's `Use.java` always resolves `@Mark`
same-package — the entry-name ladder is outside PR-1's matrix by
construction, and the plan registers no cells for it.

## 4. Cells

- ONE cell per battery cell (80). Fixture = the probe's
  `Decl.java`/`Use.java` transcribed verbatim (the probe dir pins the
  mapping by construction); assertion = the probe's derived verdict,
  with the reason class asserted for every non-proven cell (t09
  asserts UNPROVEN-BINDING — the scan-side verdict — with its javac
  receipt cited in the cell).
- The 24 §2.1/§2.1b rows are the discriminating cells; the §2.2
  matrix's pins land grouped by axis family; the §2.2b grammar table's
  cells land one per row; each new-rung cell (t19-t25, e08-e12,
  m09-m14, g19, a05-a09) is a pin.
- Test class: NEW, model-level (the seam-harness scanner + the model's
  public API; no supplier-lane dependency). No edits to existing tests
  (the plan sanctions none).
- Pairwise interaction minimum (AGENTS): covered by named cells —
  import × declaration (t13, t21, t22), member × on-demand (t17, t18,
  e10), field × import (m08 static; e11 single-type), inherited ×
  import (t23,
  t25, e08, e12, m09, m13), on-demand × same-package (t20), grammar ×
  binding (g05-g14 against real bindings), grammar × quantifier (g03,
  g07 — the at-least-one/every pair).

## 5. Probes + coverage map

- Receipt rule: every row cites its probe dir's `err.txt`/`exit.txt`
  (verbatim javac under the pinned JDK). A direction claim (admit /
  retain) carries a probe receipt (r1); a barrier claim names its
  region class (r2); every binding claim carries its compile-truth
  premise — the probe's `Use.java` compiles ONLY under the claimed
  binding (r3).
- The map: §2.1's 14 rows + §2.1b's 10 rows, §2.2's rung × name
  matrix (every cell named), §2.2b's grammar table (every row named),
  §2.3's five families, §2.4's applicability set. Location and
  observed result fill at GREEN / pre-push; a row holding a probe name
  with no observed output is blank, never absent.
- g13's crash receipt (§2.4) rides its row verbatim — exit 4 is the
  observed result, never laundered to a clean rejection.

## 6. Sequence, gates, budget

0. THIS plan's adversarial review loop: fresh-context subagent, full
   review per `coderabbit-review-loop` — loop until no actionable
   findings; escalations are owner rulings.
1. Owner ratification gate: the §1 split + the PR-1 ceiling.
2. RED_01 — the 80 cells against a compile stub of the model's seam.
3. GREEN_01 — the model, minimal.
4. REFACTOR_01 — Form A: the restructuring is DONE (real commits; the
   model's own shape is the restructuring).
5. EVIDENCE_01 — gates, all exit 0: `make adapter-test` (zero
   failures), `make java-lint` (zero findings), `make
   adapter-coverage` (85% floor), `make supply-chain-scan`,
   `make license-inventory`; every probe the plan promised runs before
   the push, never dispositioned by inspection.
6. Pre-push topology (fan-out area reviews + chained synthesis over
   the cumulative diff), the OCR gate loop to recorded-0 in the
   ensemble form, preemption + fixture passes, then PR-1 opens.
   `@coderabbitai full review` after pushing; findings dispositioned
   before any merge (the owner merges).

Budget: PR-1 ceiling PROPOSED at **2,600 gross** (production
~900-1,100 incl. the collector class and the lint-baseline
re-derivations; tests ~1,550-1,750 for 80 cells + helpers). The
ceiling is re-derived at the ratification gate. RISK NOTE (explicit,
per review finding 10): 2,600 is ~30% over the AGENTS ~2k loop-risk
threshold; the overage is the truth table itself (80 cells, one per
matrix cell — the design mandate's non-negotiable), the cells are
single-defect fixtures with in-fixture control arms, and the review
surface is the ONE model, not the cell count. A sum that grows past
the owner-ruled ceiling is STOP-and-escalate, never a finding to fix
through.

## 7. Residuals (registered per PR, not waived)

PR-1's register:

- Binary `@Target` annotations (jakarta et al.) are unprovable by the
  scan-owned lookup — annotated entries carrying them retain (safe
  direction; transfers from #459's register).
- External on-demand packages withhold (t09 — contents
  unestablishable); the degradation lane (import facts not
  authoritative) withholds.
- Constant-shaped arguments from EXTERNAL types stay unproven
  (retain); scan-owned field aliases are REJECTED-BINDING (N2's
  family — the ladder decided the member/qualifier and found it
  not-real, per §3.3's boundary rule).
- The class-`p` shape, registered twice: the DECL-side twin in THIS
  register (the qualified-spelling bypass of §3.2 resolves
  package-qualified spellings that in-scope class shadowing makes
  javac reject), and the ENTRY-side instance in PR-2/3's register
  below (it rides §3.5's unchanged entry-name-ladder transplant —
  the #459 register's receipted manifestation). Routed to the
  cross-package/name-resolution policy follow-up; the FLPATH-5124
  family.
- Inherited rungs are single-level only (§2.2's residual row — the
  FLPATH-5124 family).
- g13's javac crash is the shape's receipt (§2.4) — the model's
  grammar rejection stands on JLS 9.7.1, not on the crash.
- The model is consumer-less until PR-2/3 (§1, receipted).

PR-2/PR-3's register (transfers from #459, each named at its own DD):
named-module cross-package permits; the textual-fallback lane
(escaped keywords, annotated entries on index-unowned files); the
class-prefix binary-implements over-decline; the occurrence-lane
cross-file permits skip (#451); the D19/D20 family (#431); the
entry-side class-`p` instance (§7 PR-1 bullet's twin, via §3.5's
unchanged transplant); the `cyclicPairWithOccurrence` naive split and
the implicit-class top-level body (per the hunk contracts, registered
to the S2b/java25 follow-ups).
