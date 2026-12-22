# PLAN-346 — Same-CU type resolution in the extends lookup (#346, under #264)

Status: closes two registered residuals from the #264 register
(PLAN-319 §6, the CodeRabbit round on #343 finding 2 cited not
fixed): (1) the same-CU top-level superclass gap and (2) the
enclosing level's own simple name at a nested extends clause.
Both are safe-direction misses (the extends resolution abstains
where javac binds) — the fix must not mint any false DEFINITE
(the adapter law, AGENTS).

## 0. Spec basis (verbatim requirements of record)

From the #346 body:

- "the extends resolution's same-package consult
  (WildcardBindingUniverse.resolveSamePackageUnique) EXCLUDES the
  occurrence's own file, so `class Usage extends Base` with Base a
  top-level type in the SAME file abstains where javac binds the
  same-CU type above any import (same-CU types rank above
  single-type imports, JLS 6.4.1). Fix: include the occurrence
  file's own top-level types in the same-package match set, keeping
  the unique-match check and the real-path deduplication (an
  aliased root must not count the same file twice)."
- "`class Outer { class Usage extends Outer {} }` — javac binds the
  ENCLOSING type per JLS 6.4.1, but the lexical rung
  (lexicalScopeType) consults member types and inherited members
  only, never the enclosing level's own simple name."
- "Derive the full equivalence-class matrix from the JLS before
  writing cells... Probe javac empirically under the pinned
  17.0.21.1+2."
- "~650 LOC budget"; "shared files with #320/#347 (parallel PRs in
  flight) but disjoint methods — receipt the boundary in commit
  messages"; "Register new residuals on parent #264."

## 1. Preflight receipts (this tree at b644d85b)

- The two fixes are CONTAINED in `WildcardBindingUniverse`:
  `resolveSamePackageUnique` has exactly ONE caller
  (`fullUniverseTypeFileInner`), `lexicalScopeType` exactly ONE
  caller (same method). `WildcardBindingResolution.adjudicateRaw`,
  the Site record, the ladder wiring, and `JavacTypeParameterClause`
  are UNTOUCHED (the #347 boundary; #347 owns WBR/JTPC/2b — disjoint
  methods receipted in the commit messages).
- javac probes (pinned Temurin 17.0.21.1+2, scratch dir under the
  session temp, deleted after; every probe ran, none by inspection):
  - **P1** `Usage extends Base` + Base a SECONDARY top-level type in
    the same file (declaring `@interface Path`) + canonical import:
    javac binds `demo/Base$Path` — the same-CU superclass resolves
    and its member shadows. THE miss of residual 1.
  - **P2** same-CU top-level Base + `import other2.Base;`:
    **compile error** ("Base is already defined in this compilation
    unit", JLS 7.5.1) — the CU is error-typed; the adapter must
    ABSTAIN on the co-presence, never resolve either side.
  - **P3** same-CU top-level Base + `demo/Base.java` in another file:
    **duplicate-class error** (JLS 7.6) — ABSTAIN on co-presence.
  - **P4** `class Outer { class Usage extends Outer {} }` (Outer
    nested, declaring `@interface Path`): javac binds
    `demo/Outer$Path` — residual 2's miss.
  - **P6a** `class Base { class Outer {} } class Outer extends Base
    { class Usage extends Outer {} }`: javac binds the INHERITED
    member `demo/Base$Outer` as Usage's superclass — the inherited
    member of the spelling BEATS the enclosing level's own name
    (inner scope first within the JLS 6.4.1 same-CU/inherited tier).
  - **P6b** the nested-level variant (Top.Base.Outer / Top.Outer
    extends Top.Base): javac binds `demo/Top$Base$Outer` — same
    ordering at nested levels.
  - **P7** `class Usage extends Usage {}`: "cyclic inheritance"
    error — the occurrence level's own declaration must be EXCLUDED
    from the same-CU match set (the exclusion yields noneOf ⇒ the
    existing unresolvable-superclass abstention, fail-closed).
  - **P8** same-CU top-level Base + `import static
    other.Holder.Base;` where the import names a TYPE: **compile
    error** (the JLS 7.5.3 single-static clash, the same
    "already defined in this compilation unit" class) — the existing
    R10-9 single-static check firing BEFORE the same-CU consult is
    javac-correct; no reordering. Scope note (round-1 review,
    finding 3): the clash fires only for TYPE-kind imports.
  - **P15** same-CU top-level Base + `import static other.Holder.*;`
    (static-ON-DEMAND, Holder declaring a static nested TYPE named
    Base): **LEGAL**, javac binds the same-CU Base (`demo/Base$Path`)
    — same-CU types are never shadowed by ANY import form (JLS
    6.4.1); the same-CU rung's HIT is javac-correct with NO
    static-on-demand guard (round-1 review, finding 2, closed by
    probe — no kind question survives: both type-kind and value-kind
    on-demand holders lose to the same-CU type).
  - **P16** same-CU top-level Base + `import static other.Fields.Base;`
    naming a static FIELD: LEGAL, javac binds the same-CU Base —
    R10-9's existing abstention on this shape is the REGISTERED
    interim safe divergence (the kind gate is T-5's); this fix does
    not touch R10-9 and must not claim javac-correctness for it.
  - **P17** `class Usage extends Usage` + `import demo.Usage;`
    (self-import, legal import form): the cyclic error still fires —
    the raw-set cyclic abstention covers the shape fail-closed (main
    resolves the self-import and walks an error-typed CU).
  - **P9** `class Base {} class Outer { class Base {…} class Usage
    extends Base {} }`: javac binds the enclosing MEMBER
    `demo/Outer$Base` — the lexical rung (members) must stay ABOVE
    the same-CU top-level consult.
  - **P10** `class Top { class Outer { class Usage extends Top {}
    }}`: javac binds top-level `demo/Top` — a TOP-LEVEL enclosing
    own-name flows through the same-CU consult (the occurrence level
    `demo.Top$Outer$Usage` ≠ the match `demo.Top`, so the cyclic
    exclusion does not fire).
  - **P11** same-CU Base + `import other2.*;` (on-demand): LEGAL,
    javac binds the same-CU Base (`demo/Base$Path`) — on-demand is
    the weakest rung; the same-CU consult must not consult it.
  - **P12** NESTED enclosing named Base + `import other2.Base;`:
    LEGAL (no 7.5.1 clash with a nested type), javac binds the
    nested `demo/Top$Base` — the nested own-name hit needs NO import
    guard (inner scope beats the import).
  - **P13** `import demo.Base;` (self-import) + same-CU top-level
    Base: LEGAL, javac binds the same-CU Base — the P2 guard must
    EXEMPT imports that name the same-CU match itself
    (string-equal FQN), abstaining only on imports naming a
    DIFFERENT type.
  - **P14** NESTED enclosing named Base + `import static
    other.Holder.Base;`: LEGAL, javac binds the nested
    `demo/Top$Base` — the lexical rung firing before R10-9 is
    javac-correct for nested own-names (symmetric with the existing
    member consult, P4's discipline).
- **The load-bearing derivation (why the issue's literal phrasing
  "include the occurrence file's own top-level types in the same
  package match set" is NOT the implemented shape)**: the same-package
  consult sits BELOW the single-type-import consult in
  `fullUniverseTypeFileInner`. JLS 6.4.1 ranks same-CU types ABOVE
  single-type imports, and P2/P3/P8 prove the co-presence shapes are
  error-typed. Mere inclusion would (a) let the import consult
  resolve a DIFFERENT Base while javac binds the same-CU one (the
  wrong-superclass walk ⇒ the false-DEFINITE direction, the primary
  bug class) and (b) never abstain on the P2/P3/P8 error shapes. The
  implemented fix is a GUARDED same-CU rung between the R10-9 check
  and the single-type-import consult, plus the nested-own-name check
  inside the lexical rung.
- **Existing-cell sweep (no sanctioned edits)**: the fix changes
  extends-spelling resolution ONLY for (a) spellings matching a
  top-level type of the occurrence's own file and (b) spellings
  matching a NESTED enclosing level's own simple name — shapes on
  which the current code answers noneOf (unresolvable ⇒
  UNPROVABLE), or resolves the import/same-package competitor of an
  error-typed co-presence. Every `WildcardInheritedMemberRungTest`
  fixture was enumerated cell by cell: all extends spellings
  (`Base`, `Holder`, `Face`, `permits`, `permitsBase`, qualified
  forms) resolve through OTHER-file declarations or the (i)/lexical
  arms; cell 20's own-body control (`Usage extends Base` with Base
  NESTED inside Usage) survives because the same-CU consult filters
  `isNested` — its pinned UNPROVABLE stands; cell 21's lexical
  inherited hit fires before the new rung; cell 22's R10-9 fires
  before it (no same-CU match exists in that fixture anyway); cell
  27b's import resolution is unchanged (no same-CU match). The other
  wildcard suites (`WildcardBindingSkeletonTest`,
  `WildcardBinaryUniverseTest`, `WildcardSamePackageNamesakeTest`,
  `WildcardTypeParameterClauseTest`, the GeneratedRoute matrices,
  the e2e WILDCARD-ROUTE corpus) declare clause-less owners per the
  T-4 sweep (PLAN-319 §1) — `fullUniverseTypeFile` never fires on
  them; `JavacValuesMirrorAnswerTest`'s Top301z resolves through its
  canonical import (Base is a separate file). CONCLUSION: zero
  existing-cell flips; re-verified by the full local suite at RED
  (a flip is a finding, escalated, not an edit).
- Harness: the `WildcardInheritedMemberRungTest`
  root/write/seam/routeDiagnostics/registryCanonicals patterns are
  reused verbatim in a NEW test class (hunk-level ownership vs
  #347/#320: zero shared hunks).
- **Sibling sweep (round-2 review, finding 1 — the other lanes' same-CU
  co-presence gap, RECEIPTED not fixed)**: the same 7.5.1-class
  error-shape exists in `SpiClauseResolution.resolveHeaderSpelling`'s
  SIMPLE arm (SpiClauseResolution:139-157 — resolves imports only,
  admits a canonical import with no same-CU top-level namesake guard)
  and in the legacy `InheritedSuperclassResolution`/TextLayer12
  import-shadow consults (member-scoped only — top-level namesakes
  never shadow there by design, K147/K90). The wildcard
  ANNOTATION-name lane already has the guard
  (`TypeImportView.topLevelNamesake`, WBR:427-446); this change closes
  the EXTENDS lane; the SPI/legacy lanes keep the gap — REGISTERED on
  parent #264 under the PLAN-266 row-matrix lanes as the owning
  surface, never re-fixed here.

## 2. Design

### 2.1 `fullUniverseTypeFileInner` — the same-CU rung

Between the R10-9 single-static check and the single-type-import
consult (both existing, unchanged):

```java
TypeResolution sameCu =
    resolveSameCompilationUnitUnique(scanner, file, level, spelling);
if (sameCu.abstain() || sameCu.resolved() != null) {
  return sameCu;
}
```

(§2.1 snippet corrected by #351 item 9: the implemented call carries
`level` — the kind gate in the rung's guard tail resolves the
OCCURRENCE LEVEL's declaration, and the rung's guard order lives in
the committed `resolveSameCompilationUnitUnique`/`rungGuardsAbstain`
pair; the snippet is the pointer, the code is the record.)

### 2.2 `resolveSameCompilationUnitUnique(scanner, file, spelling)`

The occurrence file's own TOP-LEVEL declarations of the spelling
(`isNested` filter — nested declarations are never in scope by
simple name from the extends clause; the level's own members are
P6-out-of-scope, enclosing members are the lexical rung's). The
guard order (the fresh-eyes round's simplification: the GENERALIZED
CYCLIC guard upstream in §2.3 makes self-matches structurally
unreachable here — the round-1 raw-set design is superseded):

1. **empty** ⇒ noneOf (fall through to the import consult);
2. **duplicates** ⇒ ABSTAIN (illegal Java, the R11-2 count
   discipline — every match renders the same package-qualified
   FQN, so the comparisons below stay well-defined);
3. **a single-type import of the spelling naming a type OTHER than
   the match FQN** ⇒ ABSTAIN (P2 — the JLS 7.5.1 clash makes the CU
   error-typed; imports EQUAL to the match FQN are the P13
   self-import exemption, legal). A blank-package matchFqn is bare
   while every `importedTypes` entry is dotted (the
   `endsWith("." + simpleType)` filter excludes one-segment
   captures), so the exemption cannot fire there — the fail-closed
   direction holds by construction, and the javac-illegal
   one-segment `import Base;` line is invisible to the guard (the
   registered §2.5 residual). Extractor receipt — SUPERSEDED by §8
   (the CodeRabbit round-1 CR-2 fold): the guard now uses the
   identifier-aware `singleTypeImportFqns` view (`$`-names captured;
   static/on-demand/one-segment excluded — the legacy view was
   `$`-blind, a live 7.5.1-clash miss); the boundary rationale never
   applied to read-only package-static reuse (WBU already calls
   `singleStaticImportReasons`);
4. **a same-package other-CU top-level namesake** ⇒ ABSTAIN (P3 —
   the JLS 7.6 duplicate-class error; the helper's real-path
   own-file exclusion keeps an aliased declared root of the own
   file from firing, the issue's dedup requirement);
5. **a literal-`$` binary-name collision** (round-5 probe): the
   match FQN string-equal to a NESTED MEMBER declaration's rendered
   containment (`class Top { class Usage {} ... } class Top$Usage
   {}` — javac: "duplicate class") ⇒ ABSTAIN; a LOCAL declaration's
   `$`-ordinal render carries no binary-name identity (javac renames
   the local's binary form, `Top$2L` — the round-6 probe: the pair
   is LEGAL), so local and locally-enclosed declarations are
   skipped; the legal no-nested-namesake shape still HITs;
6. else **HIT**.

**NO static-on-demand guard** (P15): same-CU types are never
displaced by an import — the single forms clash error-typed
(JLS 7.5.1/7.5.3) and the on-demand forms never shadow a same-CU
type (JLS 6.4.1 with 7.5.2/7.5.4); the hit is javac-correct for
both type-kind and value-kind on-demand holders. The well-formed
single-static co-presence (P8 type-kind error / P16 value-kind
legal) is already handled by R10-9 firing BEFORE the rung.

Order in the ladder (JLS 6.4.1 + the probes): lexical rung
(P9/P6a/P6b: members, inherited members, nested own-names — inner
scopes first) → R10-9 single-static interim check (P8: the TYPE-kind
co-presence with a same-CU top-level match is error-typed anyway;
the VALUE-kind legal shape abstains as the registered T-5 interim
divergence, P16) → the same-CU rung (P1/P10/P11/P15) → single-type
imports (P13 exemption already handled inside the rung) →
same-package other-CU (unchanged, still excludes the own file — now
unreachable for shapes the same-CU rung answered, and correct as the
fallback for shapes it did not).

### 2.3 `lexicalScopeType` — the error-typed-CU guards and the nested own-name check

TWO GUARDS run FIRST, at the top of the method, on the containment
chain it already computes (the fresh-eyes round, probes A–F, pinned
17.0.21.1+2 — both close false-DEFINITE windows the round's probes
exposed; the first also closes a PRE-EXISTING member-consult defect
as the sibling sweep):

1. **The GENERALIZED CYCLIC guard**: an extends spelling equal to
   the occurrence level's OWN simple name binds the level ITSELF at
   its own extends clause (its own name is its innermost scope
   there) for EVERY nesting kind — javac answers "cyclic
   inheritance" even when a legal same-CU top-level namesake exists
   (probes E/F: `class X {} class Y { class X extends X {} }` and
   the local variant; probes D generalizes P7 beyond the top-level
   shape; probe A's member variant was a PRE-EXISTING defect of the
   `declaredMemberType` consult, closed here). ⇒ ABSTAIN.
2. **The 8.1/14.3 CLASH guard** (round-6 fold: FILE-SCOPE
   POSITIONAL, subsuming the round-5 chain-duplicate form): a
   declared type positionally inside a SAME-NAMED declared type —
   member (probes A/B/C), transitive (round-5:
   `class A { class B { class A {} } }`), interface-member,
   enum-member, or across an ANONYMOUS body (round-6: the
   containment chain does not model anonymous enclosure) — makes
   the whole CU error-typed (javac: "already defined"): every
   resolution in the file abstains (`fileDeclaresEnclosedNameClash`
   — the O(declarations²) span scan; the R7-2 memoization residual
   class). Sibling duplicates (disjoint spans) and legal
   enum-constant spellings (`enum E { E; }` — the scanner excludes
   enum constants; round-7 legal-control probe) never fire it. ⇒
   ABSTAIN.

These guards run BEFORE every consult (member, inherited,
own-name) and, through `fullUniverseTypeFileInner`'s early return
on the lexical abstention, BEFORE R10-9 and the same-CU rung —
which is why the rung's own cyclic branch (the round-1 raw-set
design) is structurally unreachable and was REMOVED (the
simplification of §2.2).

Then, inside the per-level loop (index ≥ 1), AFTER the inherited
consult's early returns (P6a/P6b: an inherited member of the
spelling beats the own name; an unestablishable inherited set
preempts it — the fail-closed ordering):

```java
if (isNested(file, enclosingType)
    && spelling.equals(enclosingType.name())) {
  return TypeResolution.hitOf(
      new ResolvedType(file, enclosingDeclared,
          enclosingType.start()));
}
```

(§2.3 snippet corrected by #351 item 9: the implemented own-name hit
uses the THREE-argument `ResolvedType` constructor — the declaration
start is the positional identity the member/inherited consults
consume; the two-argument render-only constructor
(`declarationStart -1`) is the render convenience that none of the
resolution paths use. The committed form is `ownNameResolution`,
which also carries the round-5 DUPLICATE-encloser abstention the
pre-fix snippet predates.)

- `isNested` gates the check to NESTED enclosing levels: a TOP-LEVEL
  enclosing level's own name flows through the guarded same-CU rung
  (P10), where the P2/P8/P13 import guards apply — an unguarded
  lexical hit there would resolve a 7.5.1-error shape.
- No import/same-package guard for nested levels (P12/P14: the
  nested declaration is an inner scope over any import or
  same-package top-level namesake — legal Java, the nested name
  wins; symmetric with the existing unguarded `declaredMemberType`
  consult, P4's decoy discipline).
- Local enclosing levels keep the check (their own name is in scope
  per JLS 6.3; the downstream member consults are positional, the
  same machinery `declaredMemberType` already uses for local
  levels) — the check's ONLY unshared coverage (the §3-errata
  receipts: a nested level's own name is already resolved by the
  parent-member consult; a top-level level's own name flows through
  the same-CU rung; the local shape's ladder verdict is
  marker-dominated identically — the ADAPTER-level cell 8(a) pins
  the resolution identity, which feeds T-6's rung-8 baseline).

### 2.4 Prose that rides the squash

- `fullUniverseTypeFile` javadoc: the same-CU rung, its guards
  (7.5.1/7.6/7.5.3-class error shapes abstain — TYPE-kind scoped, per
  the round-1 finding-3 fold; the P13 self-import exemption and its
  structural blank-package non-firing; the finding-7 literal-`$`
  collision receipt),
  the cyclic abstention (P7/P17), the nested own-name check and its
  P6a/P6b ordering, the static-on-demand non-guard (P15 — JLS 6.4.1
  with 7.5.2/7.5.4, per the round-2 finding-3 citation fold), the
  tier placement (JLS 6.4.1: same-CU and inherited members above
  single-type imports).
- `lexicalScopeType` javadoc (round-1 review, finding 4): the
  own-name check joins the enumerated consults (declared members →
  inherited members → the level's own simple name, nested levels
  only — P6a/P6b inner-scope-first, P12/P14 unguarded).
- `enclosingInheritedScopeType` javadoc: one line noting the
  same-universe superclass consult now carries the same-CU rung.
- `resolveSamePackageUnique` javadoc: still excludes the occurrence
  file — now as the fallback BELOW the same-CU rung (the same-CU
  rung answered every own-file shape; the exclusion keeps the two
  consults disjoint).
- The PLAN-319 §6 residual register entries this closes: "The
  enclosing level's own simple name never resolves at a nested
  extends clause" and "A same-CU top-level superclass never
  resolves" — the parent-#264 body is updated (both entries
  marked closed by #346) and the NEW residuals below are added.

### 2.5 New residuals registered on parent #264 (never re-fixed here)

- **The rung's uniqueness guards are health-independent** (the
  fresh-eyes round, finding 3): the 7.6 namesake guard (and the
  duplicate count) consults `walkedSources` with no M-2 health
  consult, so an unhealthy walk (a missing declared root) can hide
  the duplicate namesake and the rung HITS over an error-typed CU —
  the same class as the registered unhealthy-walk clear window
  (PLAN-319 §6, the T-6 rung-8 ownership); registered here per the
  weakness-disposition law.
- **The error-typed-CU guards are CHAIN- and BINARY-NAME-scoped,
  not clash-complete** (the round-5 fold's boundary): the
  generalized cyclic guard, the chain-duplicate clash guard
  (transitive), and the rung's binary-name collision guard cover
  the probe-backed families (self-name bindings; same-named chain
  levels at any depth; literal-`$` render collisions); other
  declaration-clash shapes that make a CU error-typed
  (field/method-vs-type clashes, cross-CU binary-name collisions —
  javac receipt, round-6 probe: `class Top { class Usage {} }` +
  `class Top$Usage {}` in another same-package file ⇒ "duplicate
  class: demo.Top.Usage") are not detected — the resolution can
  mint an identity over such a CU (a decline at the walk, the safe
  direction, but a definite identity for T-6's baseline);
  registered for the kind-gate tier and mirrored on parent #264.

- **The one-segment-import blindness in the same-CU rung's import
  guard** (round-3 review, finding 2; mechanism updated by the §8
  CR-2 fold): a javac-illegal one-segment `import Base;` line is
  invisible to `singleTypeImportFqns` (one-segment entries are
  excluded by construction, `dot <= 0`) — the
  rung answers the same-CU hit and the walk declines over the
  error-typed CU (P19: javac rejects the line with "'.' expected");
  the safe direction, the #329-class legacy-extractor edge; closure
  rides the T-5 kind gate's import-grammar work.
- **The enclosing-own-name preempt window**: a NESTED own-name
  shape whose enclosing level carries an implements clause or an
  unresolvable superclass keeps the inherited consult ABSTAINING
  before the own-name check — the legal shape
  `class Top { class Outer implements Flag { class Usage extends
  Outer {} } }` abstains where javac binds `Top$Outer` (safe
  direction; the own-name check cannot run before the inherited
  consult without risking the P6b wrong-binding). Closure rides the
  superinterface-enumeration residual (the T-4 AGENTS entry).
- **The same-CU rung's noneOf fall-through keeps the registered
  unhealthy-walk clear window** (PLAN-319 §6, the T-6 rung-8
  ownership): the rung's HIT is a positive walk over declarations
  (GROUP D, no health consult); its guards abstain fail-closed.
- **The local-class own-name edge**: a local enclosing level's own
  name now resolves through the lexical rung; the downstream
  declaredName rendering $-joins the local class (non-canonical,
  JLS 6.7) but is only used positionally — the same class of edge
  the existing member consult already carries; noted so a future
  canonical-name consumer (T-6) knows.

## 3. Acceptance cells (RED first, then minimal GREEN)

New test class `WildcardSameCompilationUnitExtendsTest`, on the
WIMR harness patterns (root/write/seam/registryCanonicals; the
usage()/usageWithImport() header-only helper discipline). The
seam verdict is the primary channel (the mirror-lane dominance
registration, PLAN-319 §6); compilable fixtures additionally pin
the route observable. Zero edits to existing cells.

1. `sameCuTopLevelSuperclassShadowsAtTheSeam` — P1: secondary
   top-level Base (member `@interface Path`) + `Usage extends Base`
   + canonical import pair ⇒ seam SHADOWED; RED (main: UNPROVABLE —
   the miss). Arms: (a) member-FREE same-CU Base ⇒ PROVEN stands
   (the over-marker closure; RED on main); (b) same-CU Base with
   its own `extends Grand` ⇒ UNPROVABLE (the deeper-hierarchy
   abstention composes over the hit; guard); (c) single-char
   spelling (`class B`) ⇒ SHADOWED and the `BaseX` prefix-suffix
   overlap sibling declaration does not perturb the count (the
   AGENTS boundary law, by run); (d) the P15 arm —
   `import static other.Holder.*;` (Holder declaring a static
   nested TYPE named Base) beside the member-bearing same-CU Base ⇒
   SHADOWED (no static-on-demand guard; RED on main, which cannot
   see the on-demand form and abstains; discriminates a wrong
   guard, round-1 review finding 5a); (e) the P11 arm —
   `import other2.*;` (other2/Base.java member-bearing) beside the
   member-bearing same-CU Base ⇒ SHADOWED via the same-CU Base
   (round-3 review, finding 3: a wrong guard consulting
   `onDemandImportPackages` abstains and fails the arm; RED on
   main, which never consults on-demand for the extends spelling).
2. `sameCuSuperclassWithSingleTypeImportOfTheNameAbstains` — P2:
   same-CU Base (member-free) + `import other2.Base;` ⇒ UNPROVABLE
   (error-typed CU); RED (main resolves the import ⇒ PROVEN — the
   false-DEFINITE window). Arms: the P13 self-import
   (`import demo.Base;` + member-bearing same-CU Base) ⇒ SHADOWED
   (the exemption; GREEN GUARD — main already resolves it through
   the import consult, resolveDotted matches the same declaration);
   the P8 single-static co-presence arm ⇒ UNPROVABLE (GREEN GUARD —
   pins that the same-CU rung stays BELOW R10-9; main abstains via
   R10-9 identically).
3. `sameCuSuperclassWithSamePackageNamesakeAbstains` — P3: same-CU
   Base (member-free) + `demo/Base.java` (member-free) ⇒
   UNPROVABLE; RED (main resolves the other-file Base ⇒ PROVEN).
4. `duplicateSameCuTopLevelSuperclassAbstains` — two same-CU
   top-level Bases (illegal Java; the harness scans textually past,
   the cell-20 duplicate-member precedent) + a member-free
   same-package other-file Base ⇒ UNPROVABLE; RED (main resolves
   the other-file Base ⇒ PROVEN — the abstention is discriminating,
   not pins-nothing).
5. `cyclicSelfExtendsAbstains` — P7/P17 GUARD: member-free
   `class Usage extends Usage` ⇒ UNPROVABLE (the generalized cyclic
   guard; verdict-identical on main — the guard's discrimination is
   the adapter-level channel of cell 12). Arms: (a) + `import
   other2.Usage;` ⇒ UNPROVABLE; RED (main resolves the import ⇒
   PROVEN — the 7.5.1+cyclic error-typed CU walk closed); (b) +
   `import demo.Usage;` (the legal self-import form, P17) ⇒
   UNPROVABLE (the guard fires before the import consult; main
   resolves the self-import and abstains at the deeper hierarchy —
   verdict-identical, the mechanism differs; the §3-errata
   receipt).
6. `nestedLevelResolvesSameCuTopLevelSuperclass` — `class Base
   {member Path} class Usage { class Inner extends Base {} }`,
   owner `demo.Usage$Inner` ⇒ SHADOWED; RED (main: noneOf ⇒ the
   marker).
7. [SUPERSEDED by §3-errata — implemented as
   `enclosingOwnNameMarkerRemovedAtTheSeam`]
   `enclosingOwnNameResolvesAtNestedExtends` — P4: `class Outer
   { member Path; class Usage extends Outer {} }` ⇒ SHADOWED; RED
   (main: noneOf ⇒ the marker). Arm: the P6b GUARD —
   `Top { class Base { class Outer { member Path } } class Outer
   extends Base { class Usage extends Outer {} } }` ⇒ SHADOWED
   (the inherited member `Top$Base$Outer` wins; an own-name-first
   implementation resolves `Top$Outer`, clears, and PROVENs — the
   false-DEFINITE direction fails the arm; born green on main,
   whose inherited consult already hits).
8. [SUPERSEDED by §3-errata — implemented as
   `enclosingOwnNameResolvesAtTheAdapterLevel`]
   `enclosingOwnNameNestedTwoLevelsUpResolves` —
   `Top { class Outer { member Path; class Mid { class Usage
   extends Outer {} } } }` ⇒ SHADOWED (own-name at chain index 2);
   RED (main: noneOf ⇒ the marker). Arm: the LOCAL-enclosing shape
   (round-1 review, finding 5b) — `Top { void m() { class L {
   member Path; class Usage extends L { @Path("/items") … } } } }`
   (owner `demo.Top$1L$Usage`) ⇒ SHADOWED; RED (main: noneOf ⇒ the
   marker); discriminates a wrong `!isLocalType` gate on the
   own-name check.
9. [SUPERSEDED by §3-errata — implemented as
   `nestedOwnNameBypassesTheImportGuard`, born green]
   `enclosingOwnNameBeatsSingleTypeImport` — P12: nested enclosing
   named Base (member Path) + `import other2.Base;` (member-free) ⇒
   SHADOWED; RED (main resolves the import ⇒ PROVEN — the
   false-DEFINITE window).
10. `topLevelEnclosingOwnNameViaTheSameCuRung` — P10: `Top { member
    Path; class Outer { class Usage extends Top {} } }` ⇒ SHADOWED
    (the same-CU rung, level ≠ match); RED (main: noneOf ⇒ the
    marker). Arm: the 7.5.1 error shape — the same fixture +
    `import other2.Top;` ⇒ UNPROVABLE; RED (main resolves the
    import ⇒ PROVEN).
11. `blankPackageSameCuSuperclassResolves` — the default-package
    shape (round-3 review, finding 2; inline source — the helpers
    hardcode `package demo;`): a blank-package `Base` (member
    `@interface Path`) + `class Usage extends Base` with NO import
    of the spelling ⇒ SHADOWED (the bare matchFqn hit; RED on
    main: noneOf ⇒ the marker). Arm: the javac-illegal
    one-segment `import Base;` line beside the same shape ⇒
    SHADOWED likewise — the rung cannot see the illegal import
    (the `endsWith("." + simpleType)` filter, §2.2 step 3) and the
    walk declines; javac errors on the line (P19), so the decline
    is the safe direction over an error-typed CU, RECEIPTED as the
    §2.5 one-segment-blindness residual, never a fabricated
    abstention.


12. `selfNameAndDeclarationClashShapesAbstains` — the fresh-eyes
    round's error-typed-CU guards, ADAPTER-level channel (probes
    A–F; the ladder verdicts are rung-2/marker-dominated
    identically): every shape must ABSTAIN — never a hit, never a
    noneOf. Arms: (A) member named same as its enclosing top-level
    type (the PRE-EXISTING member-consult self-hit, closed as the
    sibling sweep; main answers hit); (B) local class named same as
    the top-level type (the rung's shape; main noneOf); (C) local
    class named same as its enclosing member type (the own-name
    check's shape; main noneOf); (D) local class extends itself
    (main noneOf); (E) member X extending the same-CU top-level X —
    NO adjacent clash, ONLY the generalized cyclic guard fires
    (javac: "cyclic inheritance involving Y.X"; main answers hit);
    (F) local L extending the same-CU top-level L (main noneOf).
    (G) TRANSITIVE same-name nesting
    (`class A { class B { class A { class C extends A {} } } }` —
    round-5 probe: javac "already defined"; the own-name check would
    resolve demo.A$B$A over the error-typed CU; an adjacent-only
    guard passes the clash and fails the arm).
    (H) the literal-`$` binary-name collision (round-5 probe: a
    top-level `Top$Usage` beside a nested `Top.Usage` — javac
    "duplicate class") ⇒ the rung's collision guard abstains; the
    LEGAL control (no nested Top.Usage) still HITs (pins the
    guard's narrowness).
    (I) the ANONYMOUS-enclosed transitive clash (round-6 probe: a
    `Top` declared inside an anonymous body inside the top-level
    `Top` — javac "already defined"; the chain does not model
    anonymous enclosure — the file-scope positional guard owns the
    shape; main answered NONEOF, the pre-fix tree HIT).
    (J) the LEGAL local-`$1` collision (round-6 probe: javac renames
    the local's binary form — a top-level `Top$1L` beside a local
    `L` compiles clean) ⇒ the collision guard skips locals and
    HITs (an over-broad guard abstains and fails).
    (K) the enum-member clash kind (round-6 probe: `enum E { ; class
    E {} }` — "already defined") ⇒ the positional guard is
    kind-blind and abstains.
    (L) the LEGAL enum-constant control (round-7 probe: `enum E {
    E; }` compiles clean — the scanner excludes enum constants) ⇒
    an unrelated spelling in the same file still HITs (a future
    scanner change including enum constants would flip this arm).
    The abstain() assertions fail on main on every arm (A/C/E/G/H:
    main or the ungated tree answers HIT; B/D/F: noneOf). RECEIPT
    CORRECTION (round 5, finding 3): arm C's main answer is HIT
    (the pre-existing member consult), not noneOf.

RED/GREEN split: the RED arms are the TRUST/verdict flips vs main
(main's miss answers UNPROVABLE with the marker; main's error-shape
co-presence answers PROVEN); the GUARD arms are born-green pins of
the ordering/exclusion disciplines. The full local suite at RED
verifies the §1 sweep (a flip is escalated, never edited).

### §3 errata — the RED-run channel re-derivation (receipted)

The first RED run refuted the ladder-level channel of the
own-name family: a member of the annotation spelling on an IN-SCOPE
enclosing type answers RUNG 2 (definite SHADOWED, identical on main
and under the fix — the P4/P10 member-bearing shapes pin nothing),
and a NESTED enclosing level's own name was ALREADY resolved by
the existing parent-level member consult (`declaredMemberType` at
the parent level — a pre-existing coverage the PLAN-319 §6 register
overlooked; the own-name check shortens the walk but never changes
the identity). The local-enclosing shape (a local class's own
name) is fix 2's only unshared coverage, and its LADDER verdict is
marker-dominated identically (the walk's isLocalType collection
degrades the arm under both worlds). The cells were re-derived
onto the channels that discriminate:

- **The marker-removal channel** (cells 7 and 10): member-FREE,
  clause-less enclosing types + the canonical import pair ⇒ fixed:
  the resolution clears, the arm's PROVEN stands; main: the
  unresolvable-superclass abstention ⇒ UNPROVABLE with the marker
  (the residual's observable — the spurious marker, not a shadow).
- **The adapter-level resolution-identity channel** (cell 8, the
  PLAN-319 cell-7/8 harness precedent): direct
  `fullUniverseTypeFile` assertions pin the RESOLVED IDENTITY —
  (a) the LOCAL-enclosing own name (fix 2's only unshared
  coverage; RED on main: noneOf — the parent-member consult cannot
  match the `$1` ordinal render), (b) the nested two-levels shape
  (born green: the pre-existing parent-member coverage), (c) the
  P6b ordering (born green: inherited-before-own-name at the
  resolution level — an own-name-first check resolves `Top$Outer`
  and fails). The identity is the observable that feeds T-6's
  rung-8 PROVEN baseline.
- **The guard-boundary channel** (cell 9): the nested own-name
  resolution beside a single-type import of the same name is LEGAL
  (P12 — no 7.5.1 clash with a NESTED type) and must bypass the
  rung's import guard ⇒ PROVEN stands (born green; a guard applied
  at the resolution level rather than inside the rung abstains and
  fails).
- Cell 6's fixture declares Usage FIRST (the harness's
  `sourceFile` lookup keys on the file's first top-level type).
- The RED receipts: 11 test methods, 10 failing on main exactly as
  the re-derived labels predict (the cell-9 method born green);
  the first draft's member-bearing own-name cells passed on MAIN
  (the rung-2 domination) and were re-sited — no assertion was
  weakened, the channels moved. RECEIPT CORRECTION (the
  implementation-alignment round, finding 3): JUnit aborts a
  method at its first failed assertion, so the guard arms AFTER a
  method's primary red assertion did NOT execute at RED — only
  cell 9 and cell 5's plain arm ran green on main; the other guard
  arms' main-behavior was traced, not run, at RED (all arms pass
  under the fix, and the alignment round verified them by run).
- The GREEN fix-ups of the RED cells (the alignment round,
  finding 2): cell 8(b)/(c)'s file/owner lookup corrected to
  `demo/Top` (the fixture's outermost type — `sourceFile` keys on
  the file's first top-level type, the cell-6 note; the RED
  version's lookup would have thrown once arm (a) passed) and
  cell 11's one-segment arm re-sited from the ladder SHADOWED
  assertion to the adapter-level identity assertion (the ladder
  verdict is dominated by the entry-gate poison machinery over
  the javac-illegal line — non-discriminating for the rung).
- **The fresh-eyes round (DO-NOT-SHIP 0.82 → folded)**: finding 1
  (MAJOR — probes A–F exposed two false-DEFINITE windows: a
  same-name member/local occurrence shape HIT over javac
  error-typed CUs through the rung and the own-name check, plus a
  pre-existing member-consult self-hit; closed by the two §2.3
  guards, which supersede the round-1 raw-set cyclic design, and
  pinned by cell 12), findings 2–5 (the cell-5 discriminator
  prose, the unhealthy-walk residual registration, the §2.2
  collision sentence, the one-segment residual wording).
- **The implementation-alignment round (ALIGNED 0.90)**: the
  implementation matches the plan cell by cell and guard by
  guard; RED/GREEN verified by run on both trees; the pre-push
  blocker was the lint-baseline refresh (§5), folded below.
- **The round-5 confirmation round (DO-NOT-SHIP 0.88 → folded)**:
  finding 1 (MAJOR — the adjacent-only clash guard missed
  TRANSITIVE same-name nesting: `class A { class B { class A {} } }`
  is also "already defined"; the §2.3 "non-adjacent repeats are
  legal" claim was empirically false — replaced by the
  chain-duplicate Set guard), finding 2 (MAJOR — the removed rung
  cyclic branch's literal-`$` collision is an ERROR shape, not
  legal Java: the simplification's javadoc claim was empirically
  false — restored as the rung's binary-name collision guard,
  with the legal no-nested-namesake control pinned), finding 3
  (arm C's main-answer receipt corrected), findings 4-5 (the §2.1
  snippet's stale level parameter, the test javadoc's probe
  citations). The lint baseline re-refreshed (WMC/total 211 → 214).
- **The round-6 confirmation round (DO-NOT-SHIP 0.85 → folded)**:
  finding 1 (MAJOR — the clash rule crosses ANONYMOUS bodies: the
  chain does not model anonymous enclosure, so the chain-duplicate
  guard missed the shape and the rung minted a HIT over an
  error-typed CU where main abstained — replaced by the FILE-SCOPE
  POSITIONAL clash guard `fileDeclaresEnclosedNameClash`, which
  subsumes the chain-duplicate form and is kind- and
  enclosure-path-blind; pinned by arms I/K), finding 2 (MINOR —
  the collision guard over-abstained javac-LEGAL local-`$1`
  shapes: javac renames the local's binary form — the local skip
  added; pinned by arm J), finding 3 (the cross-CU collision javac
  receipt attached to the §2.5 residual). The lint baseline
  re-refreshed again (WMC/total 214 → 221).
- **The round-7 confirmation round: SHIP 0.90** — no actionable
  findings; the guard family verified javac-exact across the fresh
  probe matrix (lambda-body, switch-expression-body, record-member,
  annotation-member enclosure paths; the legal enum-constant and
  local-binary-rename shapes). NITs folded: the §2.5 cross-CU javac
  receipt attached, the legal enum-constant control added as cell
  12's arm (L), the O(n²) perf note (measured zero on the corpus,
  the R7-2 memoization residual class). The §3-errata also receipts
  that the round-6 plan edits were lost to a failed write and
  re-applied at round 7 (the errata row had landed alone).

## 4. Probes

The javac probes of record — P1 through P17, then P19 (there is
no P18), the fresh-eyes round's A through F, and the round-5
transitive/literal-`$` probes — all RAN under the pinned
17.0.21.1+2 (§1; P15/P16/P17 were added by the round-1 review
fold, P19 by the round-3 fold, A–F by the fresh-eyes fold, G/H by
the round-5 fold); the cell fixtures re-assert the same shapes
end-to-end through the ladder by run.
The boundary classes (single-char spelling, prefix/suffix overlap,
duplicate/first/last declaration positions, the blank-package
render) are asserted by run in cells 1c/4/11 — never by
inspection.

## 5. Gates (helios08, ~/p346; JDKs pinned 17.0.21.1+2 / 25.0.5.1+2,
## mvn 3.9.11)

`make adapter-test` (ADAPTER_TEST_PARALLELISM=8, zero failures) →
`make java-lint` (JDK_BOOTSTRAP the pinned 17; the PMD fingerprint
embeds the normalized MESSAGE text, so adding ~110 production lines
and two methods to WBU will SHIFT the pre-existing #319 WBU
class-level baseline entries (the GodClass/class-level complexity
fingerprints in config/java-lint-baseline.json) — refresh those
ALONGSIDE this change's own new entries, rationales carried over,
metric values updated, per the multiset-diff gate semantics) →
`make adapter-coverage` (85% floor; the eleven cells are
deterministic and carry the new branches). CPD expectation
(round-3 review, finding 4): the cpd baseline is empty
(minimumTokens 100); `resolveSameCompilationUnitUnique`'s scan loop
structurally mirrors `resolveSamePackageUnique`'s core — if the
gate trips, extract the shared top-level-match scan into one
WBU-internal helper (behavior identical, placement documented in
the commit message); test-side duplication is out of scope
(`includeTests: false`).

TDD: RED_346 (the §3 cells; the red/green split as labeled) →
GREEN_346 (minimal: the same-CU rung + guards, the nested
own-name check, the javadoc folds) → REFACTOR_346 under green if
PMD forces placement. ONE PR off main, squash-merged; the PR
references #346 and #264.

## 6. Risks / confidence

- The wrong-superclass walk (resolving an import's Base where javac
  binds the same-CU Base) is the false-DEFINITE direction — guarded
  by the rung's ORDER (above imports) and pinned by cell 1's arms;
  the error-shape co-presences abstain (cells 2/3/4).
- The own-name-first wrong order is the other false-DEFINITE
  direction — pinned by the cell-7 GUARD arm (P6a/P6b receipts).
- Shared-file boundary with #320/#347: disjoint methods inside WBU
  (insertions in `fullUniverseTypeFileInner`/`lexicalScopeType` +
  the new `resolveSameCompilationUnitUnique`); receipted in commit
  messages.
- Diff estimate: ~110 production lines + ~80 javadoc + ~700 test
  lines + this plan — well under the #280 spiral threshold.
- **Round-1 review (adversarial subagent, grounded in source):
  NEEDS-WORK 0.86 → all findings folded** — finding 1 (the
  self+import guard cell: the raw-set guard order + the cell-5
  arms), finding 2 (static-on-demand: closed by the P15 probe as a
  NON-guard, javac-correct hit), finding 3 (7.5.3 citation +
  type-kind scoping + the P16 value-kind receipt), finding 4
  (the lexicalScopeType/enclosingInheritedScopeType javadoc folds),
  finding 5 (the P15 and local-enclosing arms), findings 6-8
  ($-form wording, the literal-`$` collision receipt, the
  blank-package exemption disable).
- **Round-2 review (fresh full sweep): NEEDS-WORK 0.92 → folded** —
  finding 1 (the SPI-clause/legacy-lane same-CU co-presence sibling
  sites, receipted and registered on #264), findings 2-4 (the
  extractor-choice receipt, the 7.5.2/7.5.4 citation, the P2/P8
  step-3 conflation). Round-2 re-verified every round-1 fold against
  source and traced every new cell clean under both main and the
  planned implementation.
- **Round-3 review (confirmation sweep): NEEDS-WORK 0.94 → folded** —
  finding 1 (the §5 lint-baseline expectation: the #319 WBU
  class-level fingerprints shift with the class growth, refresh
  them alongside the new entries), finding 2 (the blank-package
  disable is UNREACHABLE dead code — dropped; the P19 probe
  receipts the one-segment import shape as javac-illegal and the
  `endsWith` filter receipts the exemption's structural
  non-firing; cell 11 pins the default-package render), finding 3
  (the P11 type-on-demand arm), finding 4 (the CPD note).
- **Confidence: 96%** — every load-bearing ordering and guard is
  javac-probe-backed (17 receipts) and has survived two full
  adversarial re-derivations; the remaining deduction is the
  CodeRabbit surface on the error-shape guards (the 7.5.1/7.6/7.5.3
  citations will draw probes; the receipts are inlined in the
  javadoc).

## 8. The CodeRabbit ROUND 1 on PR #349 — the resolution rows

**CR-1 (WBU:853, Minor — a block-local shadow beats the same-CU
rung). VALID, fixed.** javac receipts (pinned 17.0.21.1+2): a local
class declared in the same method before the occurrence SHADOWS the
same-CU top-level namesake at a nested extends clause (CR-1a:
`void m() { class Base {} class L { class Usage extends Base {} } }`
beside top-level `Base` — javac binds `demo.Top$1Base`); a local in a
DIFFERENT method does not (CR-1b: binds `demo.Base`). The adapter's
chain never models block-local siblings ⇒ the rung hit the WRONG
superclass (the false-DEFINITE direction). Fix: the BLOCK-LOCAL
SHADOW guard in the lexical rung's stack — abstain when ANY local
class named the spelling is declared, positionally before the
occurrence, in ANY method whose span contains the occurrence
(`SourceMetadataScanner.methods` + `methodContains` — the
RegistrationCallSiteTextualScanning:427 precedent); ABSTAIN, never
resolve (a local has no canonical name — the T-6 identity channel
abstains correctly). Cells: the CR-1a shape ⇒ abstain (RED on HEAD:
HIT); the CR-1b control ⇒ HIT (a file-wide guard over-abstains and
fails). Residuals: the sibling-closed-block local
(`void m() { { class Base {} } class L {...} }` — out of scope at L,
the guard abstains anyway — safe direction) and any local-scope
construct `methods()` does not extract (initializer blocks) are
registered on #264.

**CR-2 (WBU:1223, Minor — the import guard's legacy extractor is
`$`-blind). VALID, fixed.** javac receipt (CR-2a/CR-2b): a top-level
class named `A$B` is LEGAL Java, and `import other2b.A$B;` beside a
same-CU top-level `A$B` is the 7.5.1 clash ("A$B is already defined
in this compilation unit") — the legacy `importedTypes` pattern
(`[\w.]`, no `$`) never captured the entry, so the rung HIT over the
error-typed CU. Fix: the guard swaps to
`WildcardBindingResolution.singleTypeImportFqns` (the identifier-aware
view — `$` included; static/on-demand/one-segment excluded): the
CR-2b shape abstains, the P13 self-import exemption still holds
(string-equal FQNs), the one-segment residual STANDS (the view
excludes one-segment entries — cell 11's arm is unchanged). The
round-2 extractor receipt ("deliberately reuses the legacy view") is
SUPERSEDED: the boundary rationale never applied to read-only
package-static reuse (WBU already calls
`singleStaticImportReasons`). Cells: the CR-2b shape ⇒ UNPROVABLE at
the seam (RED on HEAD: SHADOWED via the wrong-superclass hit); the
`import demo.A$B;` self-import control ⇒ SHADOWED.

**CR-3 (test:336, Minor — the P8 arm's fixture made the assertion
order-independent). VALID, fixed.** The extra `demo/Base.java`
namesake fired the rung's 7.6 guard regardless of R10-9's ordering —
the arm could not discriminate a rung-placed-before-R10-9 regression.
Fix: the bot's diff verbatim — remove the extra file; the arm's
UNPROVABLE now hangs on R10-9 alone.

**Sibling sweeps.** The block-local shadow class applies to EVERY
consult that resolves a simple spelling from the occurrence site
(the member consult, the inherited consult, the own-name check, the
rung) — the guard's placement in the lexical rung's stack (before
every consult, abstaining the whole resolution through the early
return) covers them all; no other spelling-resolution site exists
(the SpiClauseResolution/legacy lanes are the registered §1 sibling
receipt). The `$`-blind extractor class: the rung's import guard was
the ONLY consumer of the legacy view for a guard purpose (the
import CONSULT below it keeps the legacy view — resolveDotted's
dotted-form comparison is `$`-safe by construction: a `$`-named
import never dotted-matches a real declaration's nested render —
the local-class binary-renaming receipt, round 6; PROBE: the import
consult on `import other2b.A$B;` yields the unresolvable
`other2b.A$B` dotted form ⇒ abstain — the pre-RUNG behavior for the
CR-2b shape was UNPROVABLE, so the fix's observable is the seam
SHADOWED→UNPROVABLE flip, RED on HEAD).

**Probes.** CR-1a, CR-1b, CR-2a, CR-2b — all RUN under the pinned
17.0.21.1+2 (the receipts above; the CR-2b "Lib.java file-naming"
error is incidental to the scratch fixture, the clash error is the
receipt).

**The §8 plan-review round (adversarial subagent, NEEDS-WORK 0.88
→ folded).** Finding 1 (MAJOR — the guard's scan surface must cover
CONSTRUCTORS and INITIALIZER BLOCKS, both javac-verified
wrong-superclass windows: `methods()` cannot see them — the METHOD
regex requires a return-type token, hence the separate
`extractConstructors`/initializer machinery; constructors join the
methodContains loop, the initializer-block shape is approximated
through the chain — a local chain level outside every method/ctor
scope ⇒ abstain on any non-chain local namesake before the
occurrence within the enclosing type's body, over-abstaining the
cross-block shapes as the registered residual, the safe direction —
the `initializerBlockContaining` extractor itself cannot see the
sibling-local shape, it attributes to the innermost type). Finding 2
(the superseded-receipt markers on §2.2/§2.5 and cell 11's mechanism
citation). Finding 3 (the CR-2 cells' fixture constraints: Usage is
the first top-level type — the harness keys on it; the same-CU
`A$B` is member-bearing so the HEAD trace is SHADOWED; `other2b`
deliberately absent, pinning the fall-through). Finding 4 (the
occurrence offset is `chain.get(0).start()` — nothing can be
declared between a type's start and its extends clause). Finding 5
(the CR-1b control is a SIBLING method). RECEIPT: the cell-8a
regression (the guard firing for the ENCLOSING local itself) was
caught by the suite — chain levels are excluded by start position
(a chain level named the spelling is the own-name candidate, never a
sibling shadow).

## 9. The CodeRabbit ROUND 2 on PR #349 — the resolution rows

**CR-r2a (WBU:1387, Minor — do not prove uniqueness from an
incomplete source walk). VALID, fixed.** The rung's namesake guard
proves 7.6-absence over `walkedSources`, which retains partial
results when a declared root fails — an unhealthy walk can hide the
duplicate and the HIT mints over an error-typed CU. Fix: the M-2
health gate on the rung's HIT (`declaredUniverseHealthy` — the
uniqueness-dependent hit degrades exactly like rung 3's SHADOWED,
the #318 first-consumer precedent); the import-based definite exits
are NOT touched (the PLAN-319 round-2 ruling — a clear-path consult
would flip the T-2 receipted pins). This NARROWS the §2.5 residual
(the T-6 rung-8 ownership now covers only the same-package
consult's clear path, the PLAN-319 registered window). Cell 14's
unhealthy-walk arm (RED on HEAD: SHADOWED) + the healthy control.

**CR-r2b (WBU:1401, Minor — a local class's member can match a
same-named top-level superclass's render). VALID, fixed.** A local
`L` inside `Top` renders `demo.Top$1L` — string-equal to a
top-level `class Top$1L` — so `inheritedMemberHit`'s render
equality matched the LOCAL's member as the top-level type's
inherited member (a false SHADOWED; javac binds the extends to the
top-level type — the local is out of scope there — and the
occurrence to the canonical). The render collision defeats any
render-based discriminator (the local's own render equals the
owner's), so the fix threads the RESOLVED DECLARATION'S positional
identity through `ResolvedType` (`declarationStart`): the member's
innermost enclosing declaration must BE the resolved declaration
(`isDirectMemberOf`). Sibling sweep: the same render-equality
member scans in `firstNameVerdict` (the R7-12 hiding check) and
`enclosingInheritedScopeType` gained the requirement; PMD forced
the latter's scan into `directMembersOf` (behavior identical,
placement documented). The local-resolved own-name shape (cell 8a)
keeps its legitimate members (the member's innermost enclosing
declaration IS the resolved local). Cell 14's collision arm (RED on
HEAD: SHADOWED via the render-only match).

**Gates.** Full adapter-test BUILD SUCCESS (zero flips across all
lanes); java-lint PASS after the baseline reconciliation (the
WBU class-level pair at WMC/total 264 and the
enclosingInheritedScopeType method-level successor carried with
updated rationales; six stale fingerprints removed).

## 10. The CodeRabbit ROUND 3 on PR #349 — the resolution rows

**CR-r3a (WBU:1028, Minor — check the local's BLOCK, not only its
method). VALID, fixed.** A local whose immediately enclosing block
CLOSED before the occurrence is out of scope (JLS 6.3) — the
round-1 method-scoped guard abstained the legal shape. Fix (with
CR-r3b, one redesign): the guard's scope test became the BLOCK SPAN
— the local's immediately enclosing block
(`innermostEnclosingBlock`: the innermost unclosed `{` before the
declaration, brace-matched on the comment-stripped,
literal-masked source) must still be open at the occurrence. The
methods()/extractConstructors/initializer-block machinery is
REPLACED by the block-span form (scope-kind-blind: method,
constructor, and initializer-block locals all model through their
braces).

**CR-r3b (WBU:1138, Minor — do not let an outer local preempt a
nearer member). VALID, fixed.** `void m() { class Base {} class L {
class Base {} class Usage extends Base {} } }` — javac binds L.Base
(JLS 6.4.1 inner-first); the round-1 top-of-method guard abstained
before the member lookup. Fix: the guard moved to the scope
TRANSITION — after each level's member/inherited/own-name consults
return without a hit, the transition to the NEXT level checks the
block-local band (positioned between the levels, in scope at the
occurrence) before the outer level's consults run. The placement
preserves the full javac scope order: L's members → L's inherited →
L's own name → the method-block locals (inner to Top's members) →
Top's members → ... → the imports and the same-CU rung. Cell 15
pins all three: the closed-block control (SHADOWED via the import),
the nearer-member precedence (resolves demo.Top$1L$Base), and the
local-beats-member interleaving (the transition abstains BEFORE
Top's member consult).

**Gates.** Full adapter-test BUILD SUCCESS (zero flips across all
lanes); java-lint PASS after the baseline refresh (the WBU
class-level pair at the round-3 metrics; the two stale round-2
fingerprints removed).

## 11. The CodeRabbit ROUND 4 on PR #349 — the resolution rows

**CR-r4a (WBU:1067, Minor — check the FIRST lexical transition
before consulting the enclosing type). VALID, fixed.** `void m() {
class Base {} class L extends Base {} }` — the local Base is in
scope at L's own extends clause (JLS 6.3; javac binds
`demo.Top$1Base`, the round-4a javap receipt) and INNER to Top's
members — but the transition check lived inside the loop (index ≥
1), never covering the chain[0]→chain[1] band, so the resolution
reached the same-CU rung and hit the top-level namesake (and the
enclosingInheritedScopeType recursion could borrow inherited
members from the wrong Base). Fix: the FIRST-transition check runs
BEFORE the loop's first enclosing-level consult (the guard stack —
see below), preserving the javac order (the block locals precede
the enclosing members). Cell 16's arm (a): abstain (RED on HEAD:
HIT).

**CR-r4b (WBU:579 + 1171, Minor — the deeper-hierarchy header reads
resolve by rendered name). VALID, fixed.** Both supertype checks
(`firstNameVerdict`'s and `enclosingInheritedScopeType`'s) read
`typeHeader(file, resolved.declaredName())` — which resolves the
FIRST declaration rendering to the name; a local's `$`-ordinal
render can collide with a literal-`$` top-level name and yield the
LOCAL's clause-less header, fabricating a CLEAR over a superclass
that has its own extends clause (the false-DEFINITE direction;
javac binds the top-level for the occurrence — the round-4b javap
receipt). Fix: `headerAtDeclaration` reads the header at the
resolved declaration's POSITIONAL identity
(`resolved.declarationStart()` — the round-2 threading paying off
again). Cell 16's arm (b): the seam UNPROVABLE (RED on HEAD:
PROVEN via the local's header).

**Gates.** PMD forced the guard stack (the cyclic + clash +
first-transition checks) into `guardStackAbstains` (behavior
identical, placement documented per AGENTS). Full adapter-test
BUILD SUCCESS (zero flips); java-lint PASS after the baseline
refresh (the WBU class-level pair at WMC/total 259).

## 12. The CodeRabbit ROUND 4c on PR #349 — the type-parameter resolution row

**CR-r4c (WBU:863, Minor — a TYPE PARAMETER named the superclass
spelling shadows every extends candidate). VALID, fixed.** The
block-local shadow family's type-parameter half: javac receipts
r4c-1/2/3 (own clause, enclosing method's clause, enclosing class's
clause — all "unexpected type"; the different-method control binds
the top-level). The rung 2b machinery examines the ANNOTATION
spelling only — the SUPERCLASS spelling never consulted a
type-parameter set. Fix: the TYPE-PARAMETER guard in the guard
stack (`typeParameterShadowsSuperclassSpelling`): the occurrence
level's own clause, every chain level's clause
(`JavacTypeParameterClause.typeClauseNames` — the M-1 reuse), and
the clauses of every method/constructor scope containing the
occurrence (the 2b dispatch, parse/parseNoArgument by
comment-stripped blankness). An UNPARSEABLE clause (the R22
over-decline family, `<@Mark(value = 1 < 2) T>`) abstains only when
the spelling appears as a word in the clause's PAREN-SHIELDED span
(`typeClauseSpan` — the HeaderDepths discipline; the header's own
`extends Base` never enters the span, so cell 19f's receipted
SHADOWED stands — the raw full-header word-check flipped it and
was caught by the suite at RED). REGISTERED residual: the
bound-inclusive over-abstention (`<X extends Base>` abstains though
javac binds the top-level — the fallback cannot distinguish a
declared name from a bound; safe direction). Cell 17 pins the
family: the three error shapes abstain (RED on HEAD), the
different-method control flows to the rung's hit.

## 13. The CodeRabbit ROUND 5 on PR #349 — the resolution rows

**CR-r5-1 (WBU:1455, Minor — same-file interfaces can satisfy a
superclass lookup). VALID, fixed.** An extends clause names a CLASS
from a class level and an INTERFACE from an interface level (the
r5-1/r5-2 receipts: "no interface expected here" for the
class/interface pairing; interface-extends-interface is LEGAL — the
pairing must be kind-AWARE, not interface-blind). Fix: the KIND gate
in the rung's guard tail (`compatibleSuperclassKind`: occurrence ×
match, class/class or interface/interface only; an unresolvable
occurrence level abstains; records/enums/annotations cannot legally
extend at all). Sibling sweep: the same-package consult gains the
same gate (`typeKind` by declarationStart); the IMPORT consult's
kind gap is PRE-EXISTING T-4 behavior — REGISTERED on #264, never
re-fixed here.

**CR-r5-2 (WBU:1003, Minor — check outer type parameters at their
lexical boundaries). VALID, fixed.** The round-4c guard preempts a
NEARER member (`class Top<Base> { class Near { class Base {} class
Usage extends Base {} } }` — javac binds Top$Near$Base, the r5-3
receipt; the round-4c tree abstained — a legal-shape regression).
Fix: the guard splits to the lexical boundaries — the occurrence
level's OWN clause stays in the guard stack (innermost); each
enclosing level's clause checks AFTER its member consult (the
P-co-presence order) and BEFORE its inherited consult (the
P-tparam-vs-inherited order); the band METHOD parameters check at
the transition bands (`bandShadows` = block-locals + method
params). The parameter still blocks when the member is absent (the
r5-4 receipt).

**CR-r5-3 (WBU:1180, Minor — abstain on duplicate enclosing names
before the own-name hit). VALID, fixed.** Duplicate same-named
members under the encloser's owner make the CU error-typed
("already defined", the r5-5 receipt) — the own-name hit now
carries the declaredMemberAmbiguous discipline (`ownNameResolution`
— the PMD-forced extraction; the duplicate check runs at the
encloser's parent before the hit).

**Gates.** Full adapter-test BUILD SUCCESS (zero flips across all
lanes); java-lint PASS after the baseline refresh (WBU WMC/total
298; the PMD-forced levelTypeParamsShadow / ownNameResolution /
rungGuardsAbstain extractions — behavior identical, placement
documented per AGENTS). Cell 18 pins the family: the kind gate
(both pairings), the nearer-member precedence, the
absent-member blocking, and the duplicate-encloser abstention
(RED on the pre-fix tree for arms 1/3/4/5; arm 2 born green).

## 14. The CodeRabbit ROUND 6 on PR #349 — the resolution rows

**CR-r6-1 (WBU:559, Minor — reject cyclic superclass relationships
before SHADOWED). VALID, fixed.** The same-CU pair `Usage extends
Base` + `Base extends Usage` (Base member-bearing): the walk's
member hit SHADOWED before any header read — error-typed per the
r6-1 receipt ("cyclic inheritance involving Usage"). Fix: the
CYCLIC-PAIR guard in `firstNameVerdict` BEFORE the member hit
(`cyclicPairWithOccurrence`: the resolved superclass's header
(positionally read) extends the occurrence level's simple name,
same file — the 4-before-4b order receipted by P12 presumes a
LEGAL hierarchy; a cyclic CU has none). Direct pairs only — the
deeper-cycle exposure (A→B→C→A) is REGISTERED on #264. Cell 19's
arm (1) pins it (RED on the pre-fix tree: SHADOWED).

**CR-r6-2 (WBU:1541, Minor — check binary-name collisions across
CUs). VALID, fixed (promoting the registered residual).** A
top-level `Top$Base` beside another same-package file's nested
`Top.Base` — both binary-named `demo.Top$Base` — javac: "duplicate
class" (the r6-2 receipt); the rung hit and the member consult
SHADOWED. Fix: the CROSS-CU collision guard in the rung's guard
tail (any other-file declaration rendering to the match FQN ⇒
abstain; locals skipped — javac renames their binary forms; never
legal, never over-abstains — binary names are unique per package).
Cell 19's arm (2) pins it.

**CR-r6-3 (WBU:1463, Minor — stale javadoc). VALID, fixed.** The
rung javadoc still carried the round-2 legacy-extractor receipt;
replaced with the identifier-aware singleTypeImportFqns receipt.

**CR-r6-4 (test:398, Minor — isolate cell 4's duplicate check).
VALID, fixed.** The extra `demo/Base.java` fired the 7.6 namesake
guard regardless of the same-CU duplicate count — removed; the
assertion moved to the ADAPTER level (`abstains(...)` — also
rejecting a noneOf that renders the same seam verdict) with the
seam assertion retained.

**Gates.** Full adapter-test BUILD SUCCESS (zero flips); java-lint
PASS after the baseline refresh (WBU WMC/total 309).

## 15. The CodeRabbit ROUND 7 on PR #349 — the resolution rows

**CR-r7-1 (WBU:873, Minor — validate the inherited extends target
against the occurrence's kind). VALID, fixed.** The member/inherited
consults resolved INTERFACE members for CLASS occurrences (the kind
gate covered only the rung's top-level matches). Fix: the WALK-LEVEL
kind gate in firstNameVerdict (after superResolution, before the
member hit) — occurrence kind × resolved kind via
compatibleSuperclassKind; an unresolvable occurrence abstains. Cell
20 arm (1).

**CR-r7-2 (WBU:1168, Minor — the broken-backspace regex). VALID,
fixed — a REAL bug.** Java's backslash-b STRING escape is a
BACKSPACE, never a regex word boundary — the R22-fallback word
check never matched anything (the fallback silently never
abstained). Fix: identifier-part boundaries with a letter/digit
lookbehind (the bot's spec: Base and $Base match as complete
identifiers; BaseX/FooBase/T do not — all five probes RUN). Cell 20
arm (4): `<@Mark(value = 1 < 2) Base>` now abstains.

**CR-r7-3 (WBU:1584, Minor — sealed superclass permits). VALID,
fixed.** A sealed superclass whose positional permits clause does
not list the occurrence is error-typed (the r7-2 receipt verbatim:
"class is not allowed to extend sealed class: Base (as it is not
listed in its permits clause)"; the permitted shape compiles, the
r7-3 receipt). Fix: the SEALED-PERMITS gate in firstNameVerdict
(sealedPermitsOccurrence — the positionally-read header's permits
names vs the occurrence's simple name; no permits clause ⇒ flows;
same-file only, the cross-file family registered). Cells 20 arms
(2)/(3).

**CR-r7-4 (test:222, Minor — the on-demand decoys). VALID, fixed.**
Both import decoys in cells 1(d)/(e) declared member-bearing Base —
a wrong selection still yielded SHADOWED. The decoys are
member-free (a wrong selection PROVENs and fails the assertion).

**Gates.** Full adapter-test BUILD SUCCESS (zero flips); java-lint
PASS after the baseline refresh (WBU WMC/total 320).

## 16. The CodeRabbit ROUND 8 on PR #349 — the resolution rows

**CR-r8-1 (WBU:1062, Minor — the empty-chain throw). VALID,
fixed.** An unresolvable owner (an anonymous body render) reached
`guardStackAbstains` with an empty chain and threw at
`ownClauseShadows`' `chain.get(0)`. Fix: the empty chain returns
false (falls through to the lower consults — the pre-change loop
skipped identically; the walk's unresolvable-level abstention sits
downstream). Cell 21 arm (1) pins it (assertDoesNotThrow).

**CR-r8-2 (WBU:1427, Minor — the enclosing-superclass edge's
kind/sealed gates). VALID, fixed.** An enclosing level extending an
incompatible-kind or unpermitted same-file sealed superclass made
the inherited-member lookup mint a hit over an error-typed
hierarchy. Fix: the ENCLOSING-EDGE kind and sealed-permits gates in
`enclosingInheritedScopeType` after the superclass resolution
(the same rules as the walk's occurrence edge). Cells 21 arms
(2)/(3) (the unpermitted arm RED on the pre-fix tree; the permitted
control born green).

**CR-r8-3 (WBU:1600, Minor — the cross-CU scan's quadratic
shape). VALID, fixed.** Other packages now skip the walked-file
loop entirely and the render comparison prunes before the
O(declarations) `locallyEnclosed` scan (`crossCuBinaryCollision`
— the PMD-forced extraction).

**CR-r8-4 (WBU:1639, Minor — permits-entry identity). VALID,
fixed.** A simple-name suffix match admitted a nested
`demo.Outer$Usage` under `permits Usage`. Fix: the entries resolve
by DECLARATION IDENTITY — the top-level reading (the
package-qualified render), the members of the superclass itself,
and the members of its enclosing declarations (`permitsEntryMatches`).
Cell 21 arm (4) pins the nested-unpermitted shape.

**CR-r8-5 (test:1881, Minor — cell 20's gate-order pin). VALID,
fixed.** `Base.X` gained a `Path` member — the UNPROVABLE now
discriminates a walk-level kind gate moved below the member hit.

**Gates.** Full adapter-test BUILD SUCCESS (zero flips); java-lint
PASS after the baseline refresh (WBU WMC/total 336; the
enclosingInheritedScopeType method-level entry carries the gates'
cost with the extraction attempts documented in the commit).

## 17. The CodeRabbit ROUND 9 on PR #349 — the resolution row

**CR-r9-1 (WBU:1639, Minor — the QUALIFIED permits entry). VALID,
fixed.** The permits clause permits qualified type names (JLS 8.1.6)
— `permits demo.Usage` must not double-prefix to
`demo.demo.Usage` (the prefix reading rejected a LEGAL edge).
Fix: a dotted entry compares against the full render directly,
with the member {@code $}-join also read in its dotted spelling
(`permits demo.Top.Usage`). javac receipt: the qualified shape
compiles clean under the pinned 17.0.21.1+2. Cell 21 arm (5) pins
it (the qualified-permitted hit flows; a double-prefixing compare
abstains the legal edge and fails the arm). The remaining
round-9 content was fix acknowledgments with learnings.

**Gates.** Full adapter-test BUILD SUCCESS (zero flips); java-lint
PASS after the baseline refresh (WBU WMC/total 337).

## 18. The CodeRabbit ROUND 10 on PR #349 — the resolution rows

**CR-r10-1 (baseline, MAJOR — restore the removed retained-drift
entries). VALID, fixed.** The automated refreshes dropped the
FLPATH-5124/MavenEvidenceSteps entries that resolve only as LOCAL
benign drift (the earlier rounds' own reasoning: retained entries
never fail the gate; dropping them risks a false NEW on hosts where
they still fire). Fixed: every non-WBU entry from origin/main's
baseline is restored; the refresh scripts now distinguish
superseded WBU fingerprints (removed) from retained drift
(kept). The debug probe for the modifier gate was removed
(ephemeral, not captured).

**CR-r10-2 (WBU:588, Minor — the sealed-subclass modifier). VALID,
fixed.** A permitted edge still requires the extending declaration
to carry final/sealed/non-sealed (the r10 javac receipt: "sealed,
non-sealed or final modifiers expected"). Fix: the modifier check
in sealedPermitsOccurrence (`extendingDeclarationHasSealedModifier`
— the modifiers live in the bounded PREFIX before the class keyword;
typeHeader starts AT the keyword and never sees them, the round-10
debug receipt). The cell 20/21 permitted fixtures gained `final`
(their plain-class forms were themselves illegal — the round-10
test finding).

**CR-r10-3 (WBU:593, Minor — duplicate inherited members). VALID,
fixed.** The positional check proves ownership, not uniqueness —
duplicate direct members abstain before the first-match hit (the
R11-2 discipline, as enclosingInheritedScopeType already applies).

**CR-r10-4 (test:2006, Minor — the empty-chain reach). VALID,
fixed.** The seam path can return before the guard; the direct
fullUniverseTypeFile call with the anonymous level always reaches
it (arm 1b).

**CR-r10-5 (test:2028, Minor — the enclosing fixtures differ only
in permits membership). VALID, fixed.** Both Outer variants carry
`final`; the negative case fails only on permits membership.

**Gates.** Full adapter-test BUILD SUCCESS (zero flips); java-lint
PASS (WBU WMC/total 343; the two retained-drift entries restored).

## 19. The CodeRabbit ROUND 11 on PR #349 — the resolution rows

**CR-r11-1 (WBU:1134, Minor — mask the type-level fallback
header). VALID, fixed.** The span search ran on the unmasked header
(a `)` inside an annotation string literal changed the paren depth
and emptied the span). Now masked, as the method fallback already
was.

**CR-r11-2 (WBU:1661, Minor — local subclasses of sealed types
with inferred permits). VALID, fixed.** A sealed superclass
OMITTING the permits clause infers its permitted subclasses from
same-file CANONICAL declarations only (the r11-2 javac receipt:
"local classes must not extend sealed classes") — a LOCAL extending
class abstains; a non-sealed header flows.

**CR-r11-3 (test:394, Minor — the duplicate-declaration javadoc).
VALID, fixed.** The javadoc now states what isolates the fixture
(no other-file namesake; the direct abstains() rejects first-match
and noneOf).

**CR-r11-4 (test:2105, Minor — the qualified fixture filename).
VALID, fixed.** The qualified-permits control writes
`demo/Usage.java` (the public Usage must match its filename to
serve as a compiling control).

**CR-r11-5 (WBU:1221, Minor — identifier-part boundaries on both
sides). VALID, fixed (superseding the round-7 form).** The left
boundary is now identifier-part: the spelling `Base` inside a
declared `$Base` is a DIFFERENT identifier and never matches (the
round-7 letter/digit form matched inside it and abstained a legal
imported superclass); the spelling `$Base` still matches itself.

**CR-r11-6 (WBU:1564, Minor — a method-local namesake in an
implicit-class file). VALID, fixed.** A LOCAL class is excluded
from the rung's match set — in an implicit-class file a
method-local namesake has no enclosing declaration span (isNested
false) and counted as the top-level match, abstaining a valid
imported superclass.

**CR-r11-7 (WBU:1708, Minor — duplicate permits entries). VALID,
fixed.** The permits list rejects entries resolving to the same
declaration identity (the r11-7 javac receipt: "invalid permits
clause" — `permits Usage, demo.Usage`).

**CR-r11-8 (WBU:1817, Minor — the cyclic back edge beyond the
first name). VALID, fixed.** `interface Base extends Extra, Usage`
is cyclic for `interface Usage extends Base` (the r11-8 javac
receipt) — the back edge is checked across EVERY direct name.

**Gates.** Full adapter-test BUILD SUCCESS (zero flips); java-lint
PASS after the baseline refresh (WBU WMC/total 356; the
permitsListAdmits extraction per PMD; the retained-drift entries
kept).

## 20. The CodeRabbit ROUND 12 on PR #349 — the resolution row

**CR-r12-1 (WBU:1650, Minor — the inferred-permits guard missed
the sealed modifier). VALID, fixed.** `superclassIsSealed` read the
`headerAtDeclaration` text, which starts AT the class keyword and
never sees the preceding `sealed` modifier — the permits-omitting
sealed shape fell to the non-sealed flow and accepted a local
subclass. Fix: the sealed modifier is checked in the declaration
PREFIX (`declarationPrefix` — the bounded modifier window before
the declaration start; the round-10 modifier gate now reuses the
same helper). Receipt: a probe of the bot's exact shape answered
UNPROVABLE at the fixed tree (the probe was ephemeral; the shape is
pinned as cell 21 arm (6) — a headerAtDeclaration-based check
accepts the local and fails the arm).

**Gates.** Full adapter-test BUILD SUCCESS (zero flips); java-lint
PASS after the baseline refresh (WBU WMC/total 357).

## 21. The CodeRabbit ROUND 13 on PR #349 — the resolution rows

**CR-r13-1 (WBU:1688, Minor — the modifier requirement on inferred
permits). VALID, fixed.** The inferred-permits branch accepted a
PLAIN subclass (`class Usage extends Base` beside a
permits-omitting sealed Base — the r13-a receipt: "sealed,
non-sealed or final modifiers expected"). Fix: the inferred branch
now applies `extendingDeclarationHasSealedModifier` (the same gate
as the explicit clause). Cell 21 arm (7).

**CR-r13-2 (WBU:1771, Minor — a permits entry naming an unrelated
class). VALID, fixed.** `permits Usage, Other` with `Other` not
extending Base rejects the whole list (the r13-b receipt: "invalid
permits clause"). Fix: `permitsEntryExtends` — every entry must
resolve to a declaration whose extends clause names the superclass
(fail-closed on unresolvable entries). Cell 21 arm (8).

**CR-r13-3 (WBU:1807, Minor — a locally-ENCLOSED member subclass).
VALID, fixed.** A member of a LOCAL class (`final class L { final
class Usage extends Base {} }`) has no canonical name (JLS 6.7)
and is never inferred-permitted (the r13-c receipt: "local classes
must not extend sealed classes") — `isLocalType` missed the member
shape. Fix: the locally-enclosed form (`locallyEnclosed`, the
resolveDotted exclusion). Cell 21 arm (9).

**Gates.** Full adapter-test BUILD SUCCESS (zero flips); java-lint
PASS after the baseline refresh (WBU WMC/total 366; the
permitsListAdmits method-level entry carries the entry loop's
cost).

## 22. The CodeRabbit ROUND 14 on PR #349 — the resolution row

**CR-r14-1 (WBU:1630, Minor — method-locals in other files block a
valid same-CU superclass). VALID, fixed.** The other-file namesake
scan (`samePackageTopLevelNamesakes` — the rung's 7.6 guard)
excluded only positionally nested types; a method-local class in a
compact/other file has no enclosing declaration span and counted
as a top-level namesake, abstaining a valid same-CU hit. Fix: the
scan excludes `isLocalType` declarations, as the same-file match
set already does (the round-11 discipline applied to the sibling
scan). Cell 21 arm (10).

**Gates.** Full adapter-test BUILD SUCCESS (zero flips); java-lint
PASS after the baseline refresh (WBU WMC/total 367).

## 23. The CodeRabbit ROUND 15 on PR #349 — the resolution rows

**CR-r15-1 (WBU:1899, Minor — resolve explicit permits entries
outside the current file). VALID, fixed.** Explicit permits entries
resolve against the DECLARED universe (the own file first, then the
same-package walked sources — the r15-1 receipt compiles clean);
only the inferred form stays same-file. An unresolvable entry
rejects the list (fail-closed).

**CR-r15-2 (WBU:1913, Minor — accept class implementors in a
sealed interface's permits list). VALID, fixed.** A CLASS entry's
header checks BOTH extends and implements (the r15-2 receipt: a
sealed interface's permits list admits `final class Other
implements Base`); an INTERFACE entry checks extends only. The
debug bisect also found and fixed a latent bug: `namesInClause`
reused `clauseEnd`, whose implements-before-extends malformed-order
guard rejected EVERY legal class-implements read — the clause end
is now computed directly (body brace / positional permits / header
end).

**CR-r15-3 (WBU:1922, Minor — the required modifier on every
permitted class). VALID, fixed.** Each resolved permitted CLASS
must carry final/sealed/non-sealed (the r15-3 receipt: one plain
permitted subclass rejects the whole list); the occurrence's own
modifier check remains.

**CR-r15-4 (test:2192, Minor — the inferred-permits positive
control). VALID, fixed.** Cell 21 arm (14): arm (7)'s fixture with
`final class Usage` — SHADOWED (a blanket rejection of
permits-omitting superclasses abstains and fails the arm).

**Gates.** Full adapter-test BUILD SUCCESS (zero flips); java-lint
PASS after the baseline refresh (WBU WMC/total 383; the
permitsListAdmits method entry).

## 24. The CodeRabbit ROUND 16 on PR #349 — the resolution rows

**CR-r16-1 (WBU:157, Minor — compact-file members in the cross-file
package lookup). VALID, fixed.** A compact-unit member (the implicit
class's member, `void main() { class Base {} }` in Holder.java) has
no package-level standing — `resolveSamePackageUnique` now excludes
`isLocalType` declarations alongside the nested filter (the
same-CU match set's discipline; the namesake scan got it in
round 14). Pinned by cell 22 (a release-25 context — compact units
are a Java-25+ feature; the shared harness runs release 21, so the
cell builds its own scanner).

**CR-r16-2 (WBU:1684+1974, Minor — path aliases bypass the file
identity gates). VALID, fixed.** Both `toString()` file-identity
comparisons (the sealed-permits same-file gate and the
cyclic-pair same-file gate) now use `samePhysicalFile` (the
real-path identity the walk's own dedup uses).

**CR-r16-3 (WBU:1687, Minor — a permits clause on a NON-sealed
superclass). VALID, fixed.** `class Base permits Usage` is
error-typed ("invalid permits clause", the r16-3 receipt) — the
explicit branch rejects when the superclass's declaration prefix
lacks the sealed modifier; an ordinary class without a permits
clause still flows.

**CR-r16-4 (test:1303+1447, Minor — legal member declarations in
the local-class controls). VALID, fixed.** The `@interface Path`
declarations inside LOCAL classes in cells 14/15 were illegal Java
("annotation type declaration not allowed here", the r16-4
receipt) — replaced with ordinary member classes named Path (the
collision and nearer-member controls keep their discriminating
power through the walk's member-hit observable).

**CR-r16-5 (test:2265, Minor — cell 21(10) cannot reach the
compact-file filter). VALID, fixed via cell 22** (the release-25
context with the unnamed-package Holder; the release-21 arm (10)
remains as the local-exclusion pin at release 21).

**Gates.** Full adapter-test BUILD SUCCESS (zero flips); java-lint
PASS after the baseline refresh (WBU WMC/total 385).

## 25. The round-16 CI receipt — the CPD duplication fold

The CI lint gate failed on a 101-token CPD duplication inside WBU
(the namesake scan and the same-package resolution had grown the
same loop body across rounds 14-16). Fix: the shared
`samePackageTopLevelDeclarations` scan (returning the
`DeclarationMatch` record) — both consults delegate to it; the
round-14/16 exclusion receipts (method-locals, compact-file
members) live in one place. Local CPD after a clean run: 0
duplications. Baseline refreshed (WBU WMC/total 381).

## 26. The round-17 receipt — the owner-directed split

**The spiral threshold (AGENTS.md, the #280 lesson):** the review
loop reached 17 CodeRabbit rounds with round 17 still producing 9
Minors, and the diff stands at ~5,291 insertions — both past the
hard threshold (~10 rounds / ~2k lines). Per the binding
instruction ("STOP and propose the split to the owner — do not
spend another round fixing into the spiral"), the escalation was
put to the owner.

**Owner ruling:** Option A — consolidate the follow-ups in a
SINGLE issue worked next after this PR merges. **#351** carries the
9 round-17 findings (cited not fixed — the register's discipline)
plus the pre-registered residuals that share the sealed-hierarchy
surface (the import consult's kind gap; the cross-file sealed
family; the deeper-cycle exposure). This PR merges the converged
core: the same-CU rung, the nested own-name check, the
error-typed-CU guard stack, the block-local/type-parameter shadow
guards at their lexical boundaries, and the sealed-hierarchy gates
as they stand at 27a74952 (every guard javac-probe-receipted and
pinned). All round-17 findings are safe-direction over-acceptance
on javac-rejected source plus test-shape and plan-snippet nits —
none is a false DEFINITE on valid input.

## 27. The #348 merge — the semantic reconciliation

origin/main advanced (#348, the #347 sibling: rung-2b's per-level
scope interleave) and conflicted with this branch in three places.

**The collision:** #348's `spellingNamesLevelTypeParameter` (the
CR-1 guard at the top of `fullUniverseTypeFileInner`) ABSTAINS for
every LOCAL occurrence level ("its chain cannot be proven"); this
branch's cells pin javac-correct HITs for local shapes whose
in-scope type parameters do NOT name the spelling (cell 17(4), the
different-method control — the r4c-4 receipt: javac binds the
top-level; cell 8(a), the local own-name — the CR-1a receipt; the
cell 15 closed-block control; the cell 13 sibling-method control).
**Resolution:** the blanket local abstain is NARROWED to the actual
clause check — the local level's own clause is consulted like any
level's; the method-scope parameters and the enclosing chain stay
covered by this branch's guard stack (ownClauseShadows /
bandMethodParamsShadow) and #348's per-level interleave. The
LADDER's local-class guard (PLAN-347 §2.1, #348's WBR loop) still
collects the walk-level abstention, so #348's `local-extends` seam
cell is unaffected — both PRs' cells are green on the merged tree
(the full adapter-suite receipt: BUILD SUCCESS, zero failures,
2424 default-lane tests).

**The other splices:** the per-level interleave takes #348's
refined form (their javac-probed CR3/CR4 exotics over my
round-5 check); the same-CU rung block keeps BOTH (their helper
closed as its own method, my rung + guard tail intact); the
baseline merge restores the multiset semantics (the retained-drift
ServiceLoader entries need their multiplicity, not one copy — the
round-10 lesson's multiplicity form).

## 28. The post-merge simplification — #348's machinery owns the tp scope

Owner direction (post-merge): where the two implementations overlapped,
#348's machinery stays — it requires less maintenance. Applied:
- The per-level interleave is #348's `spellingNamesLevelTypeParameter`
  (taken at the merge; my round-5 per-level form already dropped).
- My `ownClauseShadows` and `levelTypeParamsShadow` are now REMOVED —
  dead in the merged flow: #348's top-of-inner check covers the
  occurrence level's own clause (same fail-closed semantics: an
  unparsable clause abstains in both), and the per-level interleave
  covers the enclosing chain. The guard stack keeps only what
  #348 does not cover: the cyclic guard, the clash guard, and the
  first-band shadows (block-local + method-scope parameters).
- The one narrowing of #348's code (the blanket LOCAL abstain) stands
  javac-correct: their four-cell-colliding shapes are probed receipts
  (r4c-4, CR-1a); their ladder-level local guard still collects the
  walk abstention, so their local-extends cell is green — both
  designs' pins hold on the merged tree.
