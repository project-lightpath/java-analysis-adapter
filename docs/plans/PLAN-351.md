# PLAN-351 — Sealed-hierarchy validation completion + the PR #349 round-17 findings (#351, under #264)

Status: working plan. Scope of record: the #351 body's 20 numbered items,
each a JLS-cited CodeRabbit round-17/18 finding with a thread receipt and a
probe plan. The predecessor PR #349 merged as squash 8112f437; this plan
builds on that tree. Most items are SAFE-DIRECTION gaps (over-acceptance
of error-typed CUs, over-declines, test-shape and doc-snippet nits), BUT
items 16 and 17 are PRE-FIX FALSE-DEFINITE PATHS (the round-1 plan review,
findings 6-7): a compact unit's depth-zero member resolves as a
same-package "top-level" superclass in the unnamed package where javac
cannot resolve it at all, and the anonymous-body extends binds the
top-level namesake where javac binds the inherited member. Fixing those
two REMOVES false DEFINITEs; the rest must not mint new ones.

## 0. Spec basis (the items of record)

Items 1-9 (round-17, the sealed-permits matrix core), 10-16 (round-18
verification pass, lexical/compact residuals), 17-20 (final-round threads).
Quoted requirement text lives in the #351 body; this plan restates each
operatively in §2 and cites the JLS basis:
- JLS 8.1.1.2 (sealed classes), 9.1.1.2 (sealed interfaces): every direct
  subclass/subinterface of a sealed type must be final, sealed, or
  non-sealed (records/enums: implicit final, JLS 8.5/8.9/8.10).
- JLS 8.1.6 / 9.1.3 (permits clauses): explicit entries must resolve to
  direct subtypes; the inferred form admits only same-file canonical
  direct subclasses, each carrying the modifier; local classes are barred.
- JLS 6.3 (scope): switch-group block scoping, block-local classes.
- JLS 6.4.1 (shadowing/precedence): the anonymous-body inherited-member
  shadow, the compact-unit member vs block-local shadow.

## 1. Preflight receipts (this tree at 8112f437)

- The sealed machinery is CONTAINED in `WildcardBindingUniverse` (WBU):
  `sealedPermitsOccurrence` (2 callers: `firstNameVerdict`,
  `enclosingInheritedScopeType`), `permitsListAdmits` (1 caller),
  `permitsEntryExtends`/`entrySupertypeNamesHeader`/`namesInClause`
  (permits-entry identity family), `compatibleSuperclassKind` (4 callers:
  the walk edge, the same-CU rung tail, the same-package resolution, the
  enclosing edge), `cyclicPairWithOccurrence` (1 caller today — the walk
  edge; item 12 adds the enclosing-edge call), `blockLocalShadowBetween`
  (1 caller, inside `bandShadows`; `bandShadows` itself has 2 callers —
  the guard stack and the per-level loop), `levelInheritedVerdict` /
  `enclosingInheritedScopeType` (the two NAME-RENDER header readers item
  20 retargets), `isCompactUnit` (CompactSourceFileDetection — the shared
  compact-unit gate, already used by 4 sibling scans: SpiClauseResolution,
  JvmDeclarationChains, FrameworkMainMethodScanning,
  InheritedSuperclassResolution; item 16 wires it into the remaining
  WBU scans), `anonymousTypes()` (SourceMetadataScannerFileExtracts —
  the existing anonymous-body range helper items A1 and B6 reuse; its
  TextLayer13:114-116 use also documents that anonymous-body-contained
  declarations are EXCLUDED from `isLocalType`).
- javac probes (pinned Temurin 17.0.21.1+2, scratch under the session
  temp, deleted after — receipts verbatim in §4):
  - **R351-1** `sealed class Base{} final class Usage extends Base{} class
    Other extends Base{}` ⇒ error on OTHER: "sealed, non-sealed or final
    modifiers expected" — the inferred permits admit only modifier-carrying
    canonical direct subclasses; validating the OCCURRENCE alone misses
    sibling plain subclasses (item 1's core).
  - **R351-2** plain `interface Other extends Base` (Base a sealed
    interface permitting Other) ⇒ "sealed or non-sealed modifiers
    expected"; the `non-sealed` and `sealed` forms compile (item 2).
  - **R351-3** `record Other() implements Base` / `enum Other implements
    Base` in a sealed interface's permits ⇒ LEGAL (implicit final; item 3);
    a record CANNOT `extends` a class ("'{' expected") — the record/enum
    entry arms must check `implements`, never `extends`, for supertypes.
  - **R351-5** `class Base{} non-sealed class Usage extends Base{}` ⇒
    "non-sealed modifier not allowed here (does not have any sealed
    supertypes)" (item 5); the sealed-superclass control compiles.
  - **R351-6** `sealed class Base permits {` ⇒ "<identifier> expected" —
    an explicit clause with no entries is malformed, never inferred
    (item 6).
  - **R351-10** `final class Base{} class Usage extends Base{}` ⇒ "cannot
    inherit from final Base"; record/enum superclasses likewise ("cannot
    inherit from final Base" + "enum types are not extensible") (item 10).
  - **R351-12** `class Top { class Outer extends Usage{} class Usage
    extends Outer{} }` ⇒ "cyclic inheritance involving Top.Outer" — the
    enclosing-edge consult must apply the cyclic-pair guard before the
    member hit (item 12).
  - **R351-15** `class Top$Usage{} class Top{ class Usage extends
    Top$Usage{} }` ⇒ "duplicate class: demo.Top.Usage" — the literal-$
    render-collision family item 15's identity-based back-edge must not
    regress.
- Java-25 probes (pinned Temurin 25.0.5.1+2) cover items 8/16/19 (compact
  units are a Java-25 feature, JEP 512); they run per-cell below.
- Follow-up probes (same discipline, run during plan review):
  - **R351-1b** the sealed-INTERFACE analog: a permits-omitting sealed
    interface errors on EVERY same-CU direct subtype — a plain
    IMPLEMENTOR (`class B implements Base{}`) draws "sealed, non-sealed
    or final modifiers expected" exactly as a plain extends-subclass
    does (R351-1i), and a plain subinterface draws the interface form
    (R351-1if). The A1 sweep therefore covers BOTH the extends and the
    implements clause when the sealed superclass is an interface.
  - **R351-11** switch-group scoping: a local `Base` in `case 1:` with
    an imported `final class Base` — the SAME-group extends compiles
    (binds the local); a `case 2:` extends fails "cannot inherit from
    final Base" (binds the import — the local is out of scope past the
    next label).
  - **R351-17** the anonymous-body shape: `new Holder(){ class Usage
    extends Base{} }` with a FINAL top-level Base and Holder declaring
    member Base COMPILES (javac binds the inherited Holder.Base); the
    same extends OUTSIDE the body fails "cannot inherit from final
    Base" — the two worlds disagree, so the pre-fix same-CU rung hit is
    a wrong selection on the anonymous-body shape.
  - **R351-16/19** (Temurin 25): a compact unit's depth-zero member
    beside `demo/Base.java` — `demo.Usage extends Base` COMPILES (the
    member has no package standing, r16-1 mirror); with no demo.Base it
    fails "cannot find symbol". The block-local shadow: `void main(){
    class Base{} class Usage extends Base{} } final class Base{}` in a
    compact unit COMPILES (the local wins); the no-local control
    (`class Usage extends Base{}` with the final member) fails "cannot
    inherit from final <Implicit>.Base" (the member wins — javac names
    the implicit class by the file's base name). The same-CU control:
    `void main(){} class Base{} class Usage extends Base{}` in ONE
    compact unit COMPILES (the member is the same-CU superclass — the
    exclusion is cross-file only; the final-member variant draws the
    "cannot inherit from final" error).
  - **R351-A4b** `final class Other extends Base implements Flag{}` in
    a sealed class's permits list COMPILES — the valid entry the
    pre-fix slice rejects.
  - **R351-A6** `permits.Base2` as a bare clause is javac-illegal
    syntax ("<identifier> expected") — the `.` follower stays the
    never-a-clause package form, and `permits{` / `permits\n{` both
    draw "<identifier> expected" (the malformed explicit clause).

## 2. Design (per item, with the acceptance cell and RED expectation)

### A. The sealed-permits matrix (items 1-6, 14, 15)

**A1 (item 1) — inferred permits validate EVERY same-CU canonical direct
subclass.** In `sealedPermitsOccurrence`'s inferred branch (permitsIndex<0,
prefix sealed, same file), the current single-occurrence check
(`extendingDeclarationHasSealedModifier` + not-locally-enclosed) becomes a
SWEEP: every same-CU declaration D (excluding the superclass itself) whose
extends clause — and, when the sealed superclass
is an INTERFACE, whose implements clause too (R351-1b: a plain
implementor draws the same error) — NAMES the superclass in a
KIND-COMPATIBLE pairing (round-3 finding 5: a `non-sealed interface
Other extends Base{}` beside a sealed CLASS Base is error-typed
("interface expected here" + "invalid permits clause", the R351-F5
receipt) — the sweep's clause reading is kind-aware: an interface
sibling must extend (Base interface), a class/record/enum sibling must
extend (Base class) or implement (Base interface); every other pairing
flips to UNPROVABLE) must carry
final/sealed/non-sealed (the interface-entry form of the modifier is
sealed/non-sealed; RECORD and ENUM siblings are EXEMPT — implicit
final, legal with no modifier, the round-4 F3 receipts P19/P20 —
mirroring the explicit-side gate of A3). LOCAL, LOCALLY-ENCLOSED, and ANONYMOUS-BODY-CONTAINED
same-CU declarations naming the superclass in their extends (implements)
clause make the CU error-typed TOO ("local classes must not extend
sealed classes", regardless of modifier — the round-2 F2 probes) — the
sweep FLIPS TO UNPROVABLE on them (never excludes them: exclusion would
leave the occurrence SHADOWED over an error-typed CU — a false
DEFINITE). Name-matching over-approximates the inferred set (an extends
of a same-named IMPORTED type counts too) — the safe direction
(over-abstain), receipted as the residual; the same exposure exists for
EXPLICIT-permits hierarchies (a local class naming itself permitted via
a render collision) — receipted on the #264 register as the explicit-form
residual. RED cell: the R351-1 fixture at the seam — `Other` plain
beside a valid final `Usage` must flip SHADOWED→UNPROVABLE; control arms
(all modifiers present) stay SHADOWED; the local-subclass arm
(`final class L { void m(){ final class Other extends Base{} } }`)
flips to UNPROVABLE (the F2 receipt).

**A2 (item 2) — subinterface entries carry the modifier.** In
`permitsEntryExtends`, an INTERFACE-kind entry must carry `sealed` or
`non-sealed` (final is illegal on interfaces; javac: "sealed or non-sealed
modifiers expected", R351-2). The class arm keeps its final|sealed|
non-sealed check (r15-3). RED cell: the R351-2 fixture flips
SHADOWED→UNPROVABLE; the sealed-subinterface control stays SHADOWED.

**A3 (item 3) — record/enum entries are valid permits entries.**
`entrySupertypeNamesHeader` checks `implements` for class, record, and
enum kinds (extends for interface); the modifier check applies to class
entries ONLY (records/enums are implicit-final; an explicit `final` or
`sealed`/`non-sealed` on them is javac-illegal but not our gate's
question). THE KIND PAIRING (round-4 F4 — the sibling sweep of A1's
kind rule to the EXPLICIT side, closing a PRE-EXISTING false-DEFINITE):
the implements read requires the resolved SUPERCLASS kind ==
interface, and the extends read requires a kind-compatible superclass
— `sealed class Base permits Other {} final class Other implements
Base{}` is javac error-typed ("interface expected here" + "invalid
permits clause", the R351-F4a receipt; the record analog R351-F4b),
yet the pre-fix adapter admits the list; the pairing gate rejects it.
RED cells: the R351-3 receipts (record/enum entries of a sealed
interface — pre-fix UNPROVABLE over-decline, post-fix SHADOWED) plus
the F4 negatives (class/record entries IMPLEMENTING a sealed CLASS —
pre-fix SHADOWED over-acceptance, post-fix UNPROVABLE).

**A4 (item 4) — the extends slice ends at top-level `implements`.** In
`namesInClause` the EXTENDS read caps at a positional permits clause and
the body brace today; it must ALSO cap at the top-level `implements`
keyword — but ONLY on the extends arm (round-1 review, finding 9: an
unconditional cap makes the implements read self-cap at
`implementsIndex <= keywordIndex` and breaks every class-implements
check, regressing cell 21(12)). The implements read keeps its existing
end. A class entry `final class Other extends Base implements Flag{}`
currently slices "Base implements Flag" as one comma-free token and
misses `Base` — an over-decline. Boundary probes: `implements` inside a
type-parameter bound (angle depth ≥1) and inside an annotation argument
(paren-shielded) must NOT cap the slice — the HeaderDepths discipline.
RED cell: the item's fixture turns SHADOWED (pre-fix UNPROVABLE).

**A5 (item 5) — `non-sealed` without a sealed direct supertype rejects.**
At both sealed-edges (the walk edge `firstNameVerdict` and the enclosing
edge `enclosingInheritedScopeType`, after `sealedPermitsOccurrence`), the
OCCURRENCE declaration prefix carrying `non-sealed` while the RESOLVED
superclass is not sealed (its declaration prefix lacks `sealed` and its
permits clause is absent) ⇒ UNPROVABLE/abstain ("non-sealed modifier not
allowed here", R351-5). The MODIFIER PARSE distinguishes `non-sealed`
from `final`/`sealed` (round-1 review, finding 10: the existing prefix
regex's `(?<![\p{L}\p{N}])` boundary lets a hyphen through, so `sealed`
matches inside `non-sealed`) — the A5 check matches `non-sealed`
specifically (alternation with the hyphen-aware boundary, probed for the
rejected-shape timing and the `nonsealed`/`non - sealed` lookalikes).
THE SIBLING SWEEP (round-3 finding 7): `superclassIsSealed` carries the
same hyphen leak — a NON-sealed superclass (`non-sealed class Base
extends SealedTop{}`) reads as sealed and misfires the inferred-branch
gate over a LEGAL hierarchy (the R351-F7b receipt: the shape compiles;
over-decline). The superclass-side sealed check gets the same
hyphen-aware boundary. THE PRESENCE-GATE SWEEP (round-4 F6): the four
modifier-PRESENCE gates (`extendingDeclarationHasSealedModifier`,
`permitsEntryExtends`' class and interface arms, and the A1 sweep's
modifier check) have the OPPOSITE exposure — in `non - sealed` and
`xnon-sealed` the `sealed` substring is preceded by `-`, which passes
the `(?<![\p{javaJavaIdentifierPart}])` lookbehind, so a javac-illegal
prefix satisfies the gate and admits an error-typed CU; the hyphen-aware
boundary applies to ALL FOUR gates (`nonsealed` alone is already
correctly blocked — the preceding `n` fails the lookbehind), and the
lookalike probe set runs against each gate, not just the A5 check. RESIDUAL (receipted): the check consults the
EXTENDS target only — the legal `non-sealed class C extends
OrdinaryBase implements SealedInterface` (non-sealed satisfied by a
sealed superINTERFACE, not the extends superclass) over-declines;
closing it needs the implements clause, which the extends-resolution
edge does not parse today. RED cell: the R351-5 fixture flips
SHADOWED→UNPROVABLE at the seam; the sealed control stays; the
R351-F7b non-sealed-superclass control keeps its SHADOWED verdict.

**A6 (item 6) — a malformed explicit permits clause never infers.**
`permitsClauseFollows` requires an identifier start after the keyword; a
boundary-clean `permits` followed by whitespace and a NON-identifier,
NON-`.` character (the `{` of `permits {`, a `;`, a `)`) is a MALFORMED
explicit clause ⇒ the gate rejects (R351-6). A `.` follower stays the
package reference (`permits.Base2` is javac-illegal clause syntax
anyway, R351-A6), and a COMMENT-separated follower
(`permits /* c */ Usage`, round-1 review finding 11) is a REAL clause —
the malformed scan strips comments (the mask discipline) before
classifying, with the empty-comment and `//`-line-comment boundary
probes. THE SIBLING (round-3 finding 6): the malformed consult ALSO
covers the NON-sealed early-return branch (`return permitsIndex < 0`
today keeps admitting `permits {` on a non-sealed class — javac:
"invalid permits clause (class must be sealed)", the R351-F6 receipt).
Implementation: a new `malformedPermitsIndex` scan beside
`positionalPermitsIndex` (inheriting its depth-aware paren/angle
discipline, round-2 F8c), consulted in `sealedPermitsOccurrence` BEFORE
BOTH the non-sealed early return and the inferred branch. THE COMMENT
ROUTING (round-4 F5): comment-stripping applies to BOTH permits scans
AND the clause slice — `positionalPermitsIndex`/`permitsClauseFollows`
still scan the raw header and return -1 at the `/` of `permits /* c */
Usage`, so a REAL comment-separated clause routes to the inferred
branch and mints a false DEFINITE over an unlisted sibling (the
R351-F5 divergence shape); `sealedPermitsOccurrence` reads ONE
comment-stripped, literal-masked header and slices
`permitsListAdmits` from the same stripped string so the entry
indices stay consistent. RED cells:
`sealed class Base permits {` flips SHADOWED→UNPROVABLE; `class Base
permits {` (non-sealed, the R351-F6 shape) flips likewise; the
`permits.Base` package-reference control stays SHADOWED (P17); the
comment-separated clause control stays SHADOWED **through the explicit
branch** — plus the divergence arm (`permits /* c */ Usage` with an
unlisted modifier-carrying sibling `final class Other extends
Base{}` — javac: "class is not allowed to extend sealed class";
pre-fix the inferred branch admits, post-fix the explicit list
rejects it as unlisted).

**A7 (item 14) — QUALIFIED MEMBER permits entries resolve by identity.**
The actual defect (round-1 review, finding 4): `permitsEntryMatches`
admits a qualified member entry via `level.replace('$','.')` — but
`permitsEntryExtends`'s member `$`-join arm is gated on
`entry.indexOf('.') < 0`, so `permits demo.Top.Usage` resolves NO
candidate ⇒ the r13-b direct-subtype rejection fires ⇒ the whole list
rejects a LEGAL hierarchy (over-decline). (The plan's earlier
packagePrefix theory was wrong: `enclosingRenders` is already built from
`resolved.file()`, and a cross-file sealed superclass never reaches
`permitsListAdmits` — the same-file early return; the cross-file family
is the pre-registered residual the #351 body carries separately.)

The round-3 probe war, resolved by MY clean receipts (round-3's
finding-1 "compiles" claim is unreproducible — three clean shapes all
reject; the round-2 "invalid permits clause" receipt was a public-class
confound, but the direction stands):
- **R351-A7a** `sealed class Base permits demo.Top.Usage{}` + top-level
  `final class Top$Usage extends Base{}` (no class Top): REJECTED in
  every probe shape — separate files/default package ("package Top does
  not exist" + "not listed"), own-file/public ("not visible"), same-file
  secondary ("not public in demo; cannot be accessed"). The dotted entry
  does NOT legally name the literal-`$` top-level.
- **R351-A7b** `permits demo.Top$Usage{}` against a member `Top.Usage`:
  "cannot find symbol" — a `$`-spelled entry never names a member.
- **R351-A7c** `permits Top.Usage{}` (PACKAGE-RELATIVE) naming a
  same-package member: COMPILES — the entry admits without the package
  prefix.

The matcher rule (both the admission side `permitsEntryMatches` and the
resolution side `permitsEntryExtends`), replacing the flat
`replace('$','.')` readings — the round-4 verified two-form rule: for
EVERY qualified entry (dot-only or `$`-carrying alike), a candidate
matches iff the entry equals the candidate's DOTTED FORM
(`dottedFormOf` — nesting joins become dots, literal `$` inside
identifiers preserved) OR that form minus its package prefix (the
package-relative spelling `Top.Usage`, the R351-A7c receipt). The
round-4 probe matrix (all seven cells, package-private fixtures):
P1 dotted+member ✓, P2 package-relative+member ✓, P3 dotted+literal-$
abstains ✓, P4 $-entry+member abstains ✓, P5 $-entry+literal-$ admits
✓ (dottedFormOf keeps the literal `$`, which matches its own spelling),
P6 top-level dotted ✓, P7 unqualified+literal-$ (the existing
unqualified arm) ✓. The level side (admission) compares the
occurrence's declared dotted form the same way (the render string
alone cannot distinguish a member join from a literal `$` — the
declaration is located by unique-render-match, ambiguous ⇒ abstain,
fail-closed). The UNQUALIFIED entry arm keeps the existing simple-name
+ enclosing-render join logic. RESIDUAL (round-4 F7): the superclass
side still flattens `superDotted = declaredName.replace('$','.')` — an
entry extending a member `Top.Usage` passes the direct-subtype check
for a literal-`$` sealed superclass; the exposure requires both
spellings in one file, which javac rejects as "duplicate class" (the
R351-15 family, already abstained by the rung's collision guard) —
receipted with that guard as the cover. RED cells: (a) `permits
demo.Top.Usage` + member `Top.Usage` — stays SHADOWED where the
pre-fix tree rejects; (b) `permits Top.Usage` package-relative member —
same flip; (c) the literal-`$` negatives both ways — entry
`demo.Top.Usage` with only a top-level `Top$Usage` ABSTAINS
(R351-A7a), entry `demo.Top$Usage` with a member `Top.Usage` ABSTAINS
(R351-A7b).

**A8 (item 15) — the cyclic back-edge compares DECLARATION IDENTITIES —
but only for name-matching back-edges.** `cyclicPairWithOccurrence`
today checks the occurrence's SIMPLE NAME against the superclass's
extends names — a same-file back-edge naming a DIFFERENT type that
renders the same simple name (an imported Usage, a member Usage of a
sibling holder) abstains a legal hierarchy, and the literal-$ family
(R351-15) is one render away from a wrong answer. Fix (round-1 review,
finding 1): only a back-edge name that MATCHES the occurrence's simple
name (or dotted/dollar render) needs identity resolution — unmatched
names cannot be the occurrence declaration and stay not-cyclic
(otherwise every `extends SomeClasspathType` back-edge abstains a legal
hierarchy — the mass-over-decline the review caught). A MATCHING
back-edge name resolves through the same full-universe consult
(recursion-guarded, the superclass's own level as the occurrence level):
a resolved hit whose (file, declarationStart) IS the occurrence's
declaration ⇒ cyclic UNPROVABLE; a resolved hit that is a DIFFERENT
declaration ⇒ not cyclic (the javac-correct continue); an abstaining or
unresolvable matching name ⇒ cyclic UNPROVABLE (fail-closed — the
identity is unestablishable, never a guessed verdict). The occurrence
level's own declaration start comes from `declarationChain`'s innermost
match. THE THREADING RECIPE (round-4 verified): `levelInheritedVerdict`
creates the `HashSet` and passes it to `firstNameVerdict` (new
parameter) → `cyclicPairWithOccurrence` (new parameter) → each matching
back-edge name resolves via the FIVE-argument
`fullUniverseTypeFile(scanner, file, resolved.declaredName(),
backEdgeName, inProgress)` — never the 4-arg wrapper, whose fresh set
cannot see the outer edge keys once PR-2's B3 adds the enclosing-edge
cyclic consult (ping-pong recursion); the name-matched-only pre-check
(no back-edge name matching the occurrence's simple name/render ⇒
false, no resolution) precedes the consult — that is the
mass-over-decline fix. RED cells: a same-file shape whose back-edge
name binds an IMPORTED same-named type stays SHADOWED where the
pre-fix tree abstains (over-decline fix — the R351-A8 receipt: the
fixture compiles), and the R351-15 duplicate-class shape keeps
abstaining (regression pin; the R351-A8c receipt: "cyclic inheritance
involving Top.Usage").

### B. The lexical/compact residuals (items 10-13, 16-20)

**B1 (item 10) — a final CLASS superclass is error-typed.** The NEW check
is the `final` modifier in the resolved superclass's declaration prefix
(the `declarationPrefix` + mask discipline) — the enum/record kinds
ALREADY fail `compatibleSuperclassKind` at all four sites today (kind
equality with class/interface), so their cells are BORN-GREEN REGRESSION
PINS, never RED flips (round-1 review, finding 5). Applied at ALL FOUR
`compatibleSuperclassKind` sites (the sibling sweep): the walk edge, the
same-CU rung tail, the same-package resolution, the enclosing edge. RED
cells: the final-class-superclass fixture flips SHADOWED→UNPROVABLE at
the seam; the plain control stays; the record/enum arms pin the existing
kind rejection (regression).

**B2 (item 11) — switch-group block scoping.** A local class declared in
a colon-style switch group is in scope only through the remainder of THAT
group (JLS 6.3): `blockLocalShadowBetween`'s scope window for a local
declared inside a switch block caps at the NEXT `case`/`default` label at
the local's brace depth — not the switch's closing brace. javac receipts
(R351-11): the same-group extends binds the LOCAL; the later-group
extends binds the imported type. Boundary probes for the new
label-scan arithmetic (round-1 review, finding 12): the arrow form
`case A -> {}` (a block-group local's scope is its braces — the
colon-rule must not fire), `default:` before and after the local, an
empty group, a label adjacent to the declaration, and `case` tokens
inside nested braces or string literals in the group (depth shielding,
literal masking). RED cell: the case-B occurrence stays SHADOWED
(import-bound) where the pre-fix tree abstains; the same-group
occurrence still abstains (the in-scope control); the arrow-form control
keeps the pre-existing block semantics.

**B3 (item 12) — the cyclic-pair guard before the enclosing member hit.**
In `enclosingInheritedScopeType`, `cyclicPairWithOccurrence(file,
enclosingDeclared, resolved)` runs BEFORE the direct-members consult (the
4-before-4b order, mirroring the walk edge). RED cell: the R351-12
fixture's inherited-member consult abstains where the pre-fix tree may
fabricate a member hit over the error-typed cycle.

**B4 (item 13) — cell 9 hygiene (issue-sanctioned edit).** Cell 9's
fixtures make `demo.Top$Outer` member-bearing (or add a resolved-identity
assertion) so a wrong selection changes the verdict. No production
change.

**B5 (item 16) — the compact-file depth-zero shape.** `isLocalType`
returns false for an implicit-class member at brace depth zero, and the
WBU scans that lack the compact gate count such members as top-level
namesakes. The shape only fires with BOTH files in the UNNAMED package
(`isCompactUnit` requires the empty package, and the scans filter by
package equality — a compact unit beside `demo/Usage.java` is never
counted, pre- or post-fix; round-1 review, finding 6): a compact
`X.java` (`void main(){} class Base{}`) beside an unnamed-package
`Usage.java` (`class Usage extends Base`) — `resolveSamePackageUnique`
HITs the compact member "Base" today, fabricating a superclass binding
javac cannot resolve at all (the i16c Java-25 receipt: "cannot find
symbol"; implicit-class members have no simple-name standing in sibling
CUs) — a PRE-FIX FALSE DEFINITE. The sweep covers EVERY WBU scan that
counts top-level declarations across files (finding 7):
`samePackageTopLevelDeclarations` (rung-3/7.6 namesake scan),
`crossCuBinaryCollision`, `resolveDotted` (a compact member's dotted
render can match an imported spelling — another false-DEFINITE arm), and
`permitsEntryExtends`'s `permitsEntrySources` walk — each EXCLUDES
compact-unit members via `CompactSourceFileDetection.isCompactUnit`,
matching the four sibling scans. The ordinary top-level duplicate
control (the same-CU rung's matches loop) is same-file — the compact
unit's own members are NOT excluded there (a same-file member CAN be the
same-CU superclass... probe: `void main(){} class Base{} class Usage
extends Base{}` — the member is the only same-CU Base; javac binds it;
NO exclusion, receipted by probe). Cell 21(10)'s compact-file
local-type-filter arm is retargeted so it actually reaches the filter
(the round-11 test-reach note). RED cell (Java-25 release context, the
cell-22 harness pattern): the UNNAMED-PACKAGE pair — the pre-fix hit
flips to noneOf/abstain; the same-CU compact control keeps its hit.

**B6 (item 17) — anonymous-body inherited-member shadow.** An extends
clause inside an anonymous class body (`new Holder() { class Usage
extends Base{} }`, Holder declaring a member Base, the file declaring a
top-level Base) binds Holder's INHERITED member (JLS 6.4.1; the R351-17
receipt: the final-top-level control compiles inside the body and fails
outside) — the declaration chain's empty-owner window falls through to
the same-CU rung and binds the top-level Base (a wrong selection — a
pre-fix false DEFINITE). Fix (the safe form per the issue): ABSTAIN when
the occurrence level's containment passes through an anonymous-class
body, detected via the EXISTING
`SourceMetadataScannerFileExtracts.anonymousTypes()` ranges (round-1
review, finding 15 — no bespoke scanner); every non-anonymous shape
keeps its javac-correct hit, and cell 21(1)'s no-throw expectation is
preserved (an abstention is UNPROVABLE-or-lower). OVER-ABSTENTION
RESIDUAL (round-2 F6, receipted): a holder declaring NO member `Base`
binds the top-level/same-CU `Base` in javac — the blanket abstain turns
that javac-correct SHADOWED into UNPROVABLE; safe direction, pinned by
a no-member-holder control cell so the residual is visible. RED cell:
the item's fixture flips the same-CU rung's HIT to the abstention
(adapter-level channel); the no-anonymous-body control keeps its hit;
the no-member-holder control pins the residual abstention.

**B7 (item 18) — cell 17 test reach (issue-sanctioned edit).** The
in-scope type-parameter fixtures in cell 17 gain a same-CU `Base`
declaration so the guard's false-SHADOWED shape is pinned against a
same-CU competitor (a wrong selection changes the verdict). No production
change.

**B8 (item 19) — compact-unit block-local shadow at the same-CU rung.**
In a compact unit (`void main(){ class Base{} class Usage extends
Base{} } class Base{}`), the block-local `Base` is IN SCOPE at the
occurrence and shadows the implicit-class member (JLS 6.4.1) — the same-CU
rung counts the depth-zero member as the top-level match and binds it.
Fix: before the rung's hit, a block-local class of the spelling whose
immediately enclosing block still contains the occurrence (the
`innermostEnclosingBlock` discipline, generalized beyond the band form)
⇒ ABSTAIN; no such local ⇒ the member hit stands. RED cell (Java-25
release context, the cell-22 harness pattern): the fixture's resolution
abstains where the pre-fix tree returns the member; the no-local control
keeps the member hit.

**B9 (item 20) — declaration-offset header and declaration reads in the
walk.** The two name-render header readers — `levelInheritedVerdict`
(the walk entry) and `enclosingInheritedScopeType` — read a level's
header via `SourceMetadataScanner.typeHeader(file, level)`; a local
class's `$`-ordinal render can collide with a literal-`$` top-level name
and the name-based read picks the WRONG declaration's header (clearing
or fabricating a deeper hierarchy). Fix: locate the level's declaration
POSITIONALLY (the unique declaration whose `typeContaining` renders the
level; ambiguous/missing ⇒ abstain, fail-closed) and read via
`headerAtDeclaration` — the round-4 discipline applied to the remaining
readers. The SIBLING SWEEP (round-1 review, finding 8) covers the three
more FIRST-RENDER-MATCH readers in the same collision class:
`declarationKind` (first match wins), `extendingDeclarationHasSealedModifier`
(break on first match — a colliding LOCAL's `final` prefix would wrongly
ADMIT a plain subclass, a false-DEFINITE exposure), and
`extendingDeclarationIsLocallyEnclosed` — each becomes unique-render-match
with the positional identity carried through, and the FAIL-CLOSED
POLARITY is per-reader (round-2 review F5): `extendingDeclarationHasSealedModifier`
and `declarationKind` fail CLOSED by returning the rejecting value
(false/""), while `extendingDeclarationIsLocallyEnclosed` — consumed
inside an ADMIT condition (`hasModifier && !locallyEnclosed`) — must
return TRUE on ambiguity (treated as enclosed ⇒ rejects), never false.
(`spellingNamesLevelTypeParameter` is already fail-closed across all
matches — verified, untouched.) The sweep ALSO covers the remaining
`typeHeader(file, name)` first-render-match CALLERS outside WBU (the
round-2 F3 census, corrected by round-3 finding 4):
`InheritedSuperclassResolution.firstSuperclassSpelling` (ISR:87-90 —
consumed by `ISR.levelInheritedMemberNames`→`extendedSuperclass` and
`InheritedObserverScanning.childIndex`, NOT by the WBU enclosing edge —
the round-2 reachability claim was wrong) and `SpiClauseResolution:74`
— each either gets the positional discipline or is explicitly
receipted with the collision exposure named on the #264 register (both
receipted: their colliding-render reachability is the register's
question, tracker-linked). The sweep ALSO covers
`extendingDeclarationIsNonSealed` (the #351 item-5 occurrence-side
probe — a NEW first-render-match reader born in PR-1, listed here so
PR-2's sweep does not miss it). RED cell: a literal-`$` collision
fixture (the R351-15 family generalized to the header read) pins the
abstention where the pre-fix tree reads the wrong header.

### D. The PR-1 review-loop findings (post-push)

**D1 (CodeRabbit round 1 on #365, Minor — the newline-boundary
defect).** Requirement of record, verbatim: "Preserve modifiers
across line breaks before checking siblings. In cell 28's valid
control, change `final class Other extends Base` to
`final\nclass Other extends Base`. The new sibling check rejects
this eligible subclass. `declarationPrefix` discards everything
through the last newline. Thus, this helper returns no `final`
token, and the inferred-permits sweep changes the result from
SHADOWED to UNPROVABLE. Extract the declaration's modifier prefix
across line breaks. Preserve the same-line control and the
comment-stripping behavior. Java whitespace does not
re[strict modifiers to one line]." javac receipt (probes18):
`sealed class Base{} public final\nclass Usage extends Base{}`
COMPILES — the adapter over-declines it. Fix: `declarationPrefix`'s
boundary set DROPS the `'\n'` candidate (the `}`/`{`/`;` structural
boundaries stay — the previous declaration's own closing brace
bounds its modifiers, so the bleed control
(`final class Foo{} class Bar{}`) reads Bar's window as the blank
inter-declaration span; probed). SIBLING SWEEP: every modifier read
consumes the one helper through `commentStrippedPrefix` (six sites:
the edge gate, both sealedPermitsOccurrence prefix reads, the
occurrence modifier and non-sealed probes, the entry modifier
gate) — one fix covers all; the occurrence-side arm
(`final\nclass Usage` with inferred permits) and the sibling arm
pin the two channels. PROBES: the line-broken modifier (compiles);
the bleed control; the annotation-line window extension
(`@Mark(sealed = 1)\nclass B` — a contextual-keyword ARG matching
the modifier regex — over-acceptance on javac-rejected source,
PRE-EXISTING with same-line annotations, receipted on #264).
Stale-prose audit: `declarationPrefix`'s javadoc gains the boundary
rationale (the newline was a round-10 bounded-window choice the
modifier gates never probed).

**D2 (CodeRabbit round 2 on #365 — six Minors).**
- **D2a (the implements-slice claim, CONFIRMED this time):** the
  round-1 refutation was a probe CONFOUND — `implements
  permits.Base2` with Base2 a CLASS draws "interface expected here"
  (the CLASS-ness, not the spelling), but with Base2 a public
  INTERFACE it COMPILES (probes19-i1): `permits` IS a legal package
  segment in an implements list. The discriminator regains the
  implements-slice exemption ([implementsIndex, the real permits
  clause or the header end)); cell 31 arm 4c becomes the LEGAL
  interface-target control (SHADOWED), and the class-target shape
  stays javac-rejected through the ENTRY KIND gate (a class entry
  implementing the sealed class — arm 1a), not the malformed scan.
- **D2b (identity-based duplicates):** `permits Top.Usage,
  demo.Top.Usage` both resolve to one declaration; javac rejects
  ("must not contain duplicates: Top.Usage", the probes19-i3
  receipt) but the string-keyed dedup admits — the entry resolution
  returns the matched DECLARATION (file, declarationStart) and the
  dedup keys on that identity (the r11 discipline extended from
  strings to declarations).
- **D2c (receipted residuals, the name-matched over-approximation
  family, extended on #264):** (i) a sibling whose extends name
  resolves to a DIFFERENT same-CU Base (`class Holder{ class Base{}
  class Other extends Base{} }` beside the sealed top-level Base) is
  name-matched by the sweep and over-rejected — the registered
  residual's same-CU lexical-resolution manifestation; (ii) an
  entry whose header `extends Base` resolves to a different same-CU
  Base (the nested Top.Base shape) passes the name-matched
  direct-subtype check; (iii) a PRIVATE member permits entry is
  admitted (`Top.Usage has private access`, the probes19-i2
  receipt) — a PRE-EXISTING accessibility gap of the whole permits
  family, not the new matcher's; (iv) the `non-sealed` sealed-
  superinterface satisfaction (round-1's registered residual,
  re-raised). All four are over-acceptance on javac-rejected source
  or safe-direction over-reject — none mints a false DEFINITE on
  valid input; each is registered on #264 with its probe.

**D3 (the six OPEN threads — the coderabbit-review-loop pass).**
Both fields triaged per finding; every use case probed under the
pinned javac 17.0.21.1+2 (probes19/21/22/24/25 — the round-1
citation of a probes23 was a receipt-hygiene defect, corrected by
re-creating those receipts as probes25-t8a/t8b).

- **D3-T1 (#4994040685, non-sealed + sealed superinterface) — FIX.**
  Requirement (Issue, verbatim core): "Check all applicable direct
  supertypes... Registering this case as deferred does not preserve
  the previous result." Prompt: "check all applicable direct
  supertypes, including direct superinterfaces, and accept the
  declaration when any is sealed; continue rejecting it when none is
  sealed. Preserve the existing SHADOWED result for Base.Path."
  Probe R351-T1 (probes21-t1, exit 0): `non-sealed class Usage
  extends Base implements I{}` + `sealed interface I permits
  Usage{}` COMPILES. Fix, with the round-2 review's three
  load-bearing details: (i) the occurrence header is the
  COMMENT-STRIPPED, literal-masked `headerAtDeclaration` read at the
  occurrence declaration's start (the siblingNamingKind discipline —
  an unstripped header lets an in-comment `implements` mis-slice);
  (ii) THREADING: `edgeKindPermitsAdmit` gains the `Set<String>
  inProgress` parameter (both callers hold one — firstNameVerdict
  and enclosingInheritedScopeType), and the implements names resolve
  via the FIVE-argument `fullUniverseTypeFile` — never the 4-arg
  wrapper; the pre-existing 4-arg extends-superclass resolution at
  firstNameVerdict is LEFT AS-IS (receipted: switching it is a
  behavior-change beyond this finding's scope, registered on #264
  as a follow-up); (iii) RATIONALE CORRECTED: an abstaining
  implements name fails CLOSED not because "javac errors
  unresolvable imports" (qualified implements names like
  `implements Top.I` are legal, resolvable javac input — the
  abstention is our T-4 qualified-spelling boundary, WBU's interim
  rule) but because the sealed-ness of that supertype is
  unestablishable — fail-closed; the over-decline is the receipted
  manifestation of the #264 qualified-implements residual. The
  sealed check on a resolved superinterface is
  `superclassIsSealed(commentStrippedPrefix(resolvedI.file(),
  resolvedI.declarationStart()))` with the kind gate (an
  `implements SomeSealedCLASS` illegal pairing must not satisfy —
  the entrySupertypeNamesHeader pairing rule applies). THE
  LOAD-BEARING SITE (the round-2 review's finding 1): for the
  probed shape (an ORDINARY extends target), the whole fix lives
  in the `extendingDeclarationIsNonSealed` disjunct at the edge
  gate — that disjunct's sealed check ALSO consults the resolved
  implements superinterfaces (kind-gated), closing the WBU:2102
  residual comment for this edge. RESIDUAL
  receipted: the superinterface's own permits list is NOT consulted
  (only its sealed modifier) — a non-sealed occurrence extending a
  sealed superinterface whose permits list excludes it is caught by
  the EXTENDS-side permits gate only for the extends target; the
  implements-side occurrence-permits check stays out of scope,
  #264.
- **D3-T2 (#4994040687, sibling lexical resolution) — FIX.**
  Requirement (Prompt): "resolve each sibling's superclass using
  lexical name resolution before applying either admission
  predicate; exclude siblings that resolve to a different
  declaration even when the superclass spelling matches. Continue
  rejecting unmodified siblings that actually extend the sealed
  declaration." Probe R351-T2 (probes21-t2, exit 0): the Holder
  shape COMPILES. Fix with the OUTCOME TAXONOMY (the round-2
  review's requirement): `everyNamingSiblingAdmits` resolves the
  sibling's matched clause name via the 5-arg fullUniverseTypeFile
  at the sibling's level (the walk entry's guard set, threaded
  through edgeKindPermitsAdmit → sealedPermitsOccurrence → the
  sweep) and maps: RESOLVED-SAME (identity equals the sealed
  declaration) ⇒ apply the admission predicate;
  RESOLVED-DIFFERENT ⇒ EXCLUDE; NONEOF (confident not-in-declared-
  universe — the classpath shape) ⇒ EXCLUDE; ABSTAIN ⇒ keep
  flipping (fail-closed). FACT-CITED ROW (probes25-t2q): the
  QUALIFIED-spelling sibling (`class Other extends demo.Base{}`
  beside the sealed demo.Base) is javac-REJECTED ("sealed,
  non-sealed or final modifiers expected") — the qualified spelling
  names the sealed declaration, and our resolver ABSTAINS on it
  (the T-4 boundary), so abstain⇒flip is javac-correct: NOT a
  residual, a pinned arm. Kind-ILLEGAL namings and local/
  anonymous-contained namers flip WITHOUT resolution (javac
  parse/kind errors and the canonical-name bar are
  resolution-independent); a local sibling whose resolution DOES
  hit the sealed declaration still flips. The Issue's
  explicit-permits hypothetical ("with explicit `permits Usage`,
  the same scan rejects Other as unlisted") is a REQUIREMENT ROW:
  post-fix, the Holder.Other sibling (resolving to Holder.Base) is
  EXCLUDED from the reverse coverage and the explicit list
  admits. The guard set threads BOTH paths: the inferred sweep
  (`inferredPermitsAdmit`) AND the explicit reverse coverage
  (`explicitPermitsCoverSiblings`) resolve through the walk entry's
  set. The D2c item-(i) residual on #264 is CLOSED by this fix.
- **D3-T3 (#4994040689, entry accessibility) — FIX.** Requirement
  (Prompt): "check whether each candidate is accessible from the
  sealed declaration's scope before accepting it... ensure an
  inaccessible private member cannot produce a SHADOWED result."
  Probe: probes19-i2 ("Top.Usage has private access"). Fix: after
  the candidate match in `permitsEntryIdentity`,
  `InheritedSuperclassResolution.isInheritedIntoPackage(scanner,
  candidateFile, memberType, sealedDeclarationFile.packageName())`
  gates the entry — the CANDIDATE's file is the superclass side and
  the SEALED DECLARATION's package the subclass side (the round-2
  review's side-naming); private ⇒ reject (identity null rejects
  the whole list, closing the anyMatch leak). Controls: the
  accessible-member arms (cells 21/29) plus a PROTECTED-member
  control arm (the round-2 review's pin). RESIDUAL receipted: a
  sealed declaration NESTED in the same enclosing class as a
  private member entry is javac-accessible but not modeled by the
  package-level consult — #264 (replaces D2c item (iii)).
- **D3-T4 (#4994040694, entry supertype resolution) — FIX.**
  Requirement (Prompt core): resolve the entry's supertype identity
  before accepting. Probe R351-T4 (probes21-t4): `permits Usage,
  Top.Other` with Top.Other extending the nested Top.Base draws
  "invalid permits clause". Fix with the THREADING RECIPE (the
  round-2 review's finding 4): the walk entry's guard set threads
  edgeKindPermitsAdmit → sealedPermitsOccurrence →
  permitsListAdmits → permitsEntryIdentity, and the candidate's
  matched clause name resolves via the 5-arg fullUniverseTypeFile
  at the candidate's level; identity SAME as the sealed declaration
  ⇒ admit, different ⇒ reject, abstaining/noneOf ⇒ reject
  (fail-closed, the r13-b precedent). The qualified-spelling entry
  (`extends demo.Base` naming the sealed declaration directly)
  abstains in the resolver ⇒ reject — over-decline, the SAME #264
  qualified-spelling residual family as T1's (iii) and T2's
  t2q fact row; receipted. The D2c item-(ii) registration on #264
  is CLOSED by this fix.
- **D3-T5 (#4994074082, `permits permits.Usage` entry) — FIX
  (reclassified; the round-1 plan review refuted my refutation).**
  My probes22-t5 "invalid permits clause" receipt was a CONFOUND: the
  fixture's Usage did NOT extend Base, so the error was the r13-b
  direct-subtype rejection, not the entry spelling. probes24-t5 (the
  corrected shape — all types in package `permits`, entry
  `permits permits.Usage`, Usage extends Base): COMPILES, exit 0;
  the keyword-position control `permits.Base2` still rejects
  (probes24-t5b: "<identifier> expected"). Fix: the type-name
  exemption EXTENDS to the permits-ENTRY slice — a boundary-clean
  `permits` token strictly AFTER the real clause keyword
  (realPermitsIndex) with a `.` follower is a qualified entry name,
  never a keyword; the GUARD (the round-2 review's finding 2): the
  entry slice EXISTS ONLY when `realPermitsIndex >= 0` — a header
  with no real clause has no entry slice, so the keyword-position
  dot follower (`permits.Base2`, positionalPermitsIndex -1) stays
  malformed (cell 31 arm 4 / probes24-t5b pin it; implemented
  literally as `index > realPermitsIndex` WITHOUT the guard, every
  token would be exempted — the exact regression). RED cell: the
  probes24-t5 shape flips UNPROVABLE→SHADOWED; boundary probes: the
  entry at the exact clause-keyword end, a qualified FIRST entry,
  and the empty-entry slice. The probes22 receipt is corrected in
  this paragraph (a false receipt is a process defect — the confound
  is named).
- **D3-T6 (#4994074085, annotation arguments in the modifier
  window) — FIX.** Requirement (Prompt): "annotation arguments are
  excluded before modifier tokens are identified; do not restore
  the newline boundary. Preserve multiline modifiers while ensuring
  the window remains isolated from preceding declarations." Probe
  R351-T6 (probes22-t6, exit 0): `@interface Mark{int sealed();}` +
  `@Mark(sealed = 1)\nclass Base{}` COMPILES (Base is NOT sealed).
  Boundary probe probes25-t6b: `@Mark(sealed = {1})` before a
  MODIFIED occurrence COMPILES — the window must keep reading the
  real modifier. Fix (merged with T7): `declarationPrefix` computes
  its boundaries over the fully masked source — stripComments →
  maskStringLiterals → maskAnnotationArguments (all offset-
  preserving; TextLayer07:129 is package-private static, preserves
  newlines inside masked args per lines 188-191, and blanks only
  the paren region of ARG-BEARING annotations per lines 179-184, so
  `@Deprecated final class` keeps its real modifier) — an
  annotation-array `}` never cuts the window and the returned window
  is the masked text (T6's arg exclusion falls out; the probes25-t6b
  shape's `final` survives). `commentStrippedPrefix` delegates to
  the one helper (the sibling sweep is complete by construction:
  all six modifier reads share it). RESIDUAL receipted: an
  annotation TYPE named `sealed` (`@sealed class X`) is
  token-locally indistinguishable — #264.

- **D3-T7 (#4994342069, annotation-array braces in the prefix window)
  — FIX.** Requirement (Prompt): "distinguish annotation-array
  closing delimiters from declaration boundaries, so it retains
  preceding modifiers such as `final`, including across line
  breaks. Preserve the plain-sibling rejection." Fix (merged with
  T6): `declarationPrefix` computes its boundaries over the fully
  masked source — stripComments → maskStringLiterals →
  maskAnnotationArguments (all offset-preserving) — so an
  annotation-array `}` never cuts the window, and the returned
  window is the masked text (T6's arg exclusion falls out). The
  class-body `}` of a preceding declaration stays a real boundary
  (the bleed control holds). RESIDUAL receipted: an annotation TYPE
  named `sealed` (`@sealed class X`) is token-locally
  indistinguishable — #264.
- **D3-T8 (#4994342075, back-edge kind validation) — FIX.**
  Requirement (Prompt): "validate the resolved target kind before
  clearing the cycle check: return UNPROVABLE when the target is a
  class, preserve SHADOWED for an interface target, and retain
  rejection when the resolved identity is the occurrence itself."
  Probe R351-T8a (probes25-t8a): the bot's shape — `interface Base
  extends Usage` with Usage an imported CLASS — javac: "interface
  expected here" AT BASE'S EXTENDS. Probe R351-T8b (probes25-t8b):
  the kind-compatible control (imported Usage an INTERFACE)
  COMPILES. (The round-1 citation of a nonexistent probes23 was a
  receipt-hygiene defect — the probes are re-created under
  probes25/t8a-t8b and the preamble's probe list corrected.) Fix:
  after the identity consult in `cyclicPairWithOccurrence` clears
  the cycle, the kind pairing between the SUPERCLASS's kind
  (typeKind(resolved) — the declaration whose extends clause fires
  the javac error) and the back-edge target's kind (typeKind(hit))
  gates, reusing `compatibleSuperclassKind` semantics: incompatible
  ⇒ cyclic-UNPROVABLE (fail-closed over the error-typed edge);
  compatible-and-different ⇒ not cyclic (the javac-correct
  continue); record/enum pairings fail closed. SIBLING SWEEP (the
  round-2 review's finding 4): the back-edge header read gains the
  comment-stripping discipline (`maskStringLiterals(stripComments(
  headerAtDeclaration(...)))` — an `/* extends Usage */` comment
  otherwise creates a phantom back-edge name whose resolution hits
  the occurrence and over-abstains legal input; the same
  round-1 finding-11 discipline `sealedPermitsOccurrence` already
  carries). THE SWEEP COVERS EVERY UNSTRIPPED `headerAtDeclaration`
  SITE (the round-3 review's finding 1): the deeper-hierarchy
  abstention reads in `firstNameVerdict` and
  `enclosingInheritedScopeType` carry the identical
  `maskStringLiterals(headerAtDeclaration(...))` +
  `topLevelKeywordIndex` shape — an `/* extends X */` comment
  creates a phantom clause there and over-abstains legal input; all
  three sites gain the stripComments discipline in this change.

**Coverage map** (location/result filled before the push):

| Req | Location | Probe/evidence | Result |
|---|---|---|---|
| T1 extends+implements sealed consult | edgeKindPermitsAdmit (the non-sealed disjunct) | R351-T1 cell arm | edgeKindPermitsAdmit b8b9d2f6; cell 32 arm 1 green (expected SHADOWED, pre-fix UNPROVABLE) |
| T1 none-sealed rejection preserved | edgeKindPermitsAdmit | cell 27 arm 1 | cell 32 arm 2 + cell 27 arm 1 green |
| T1 Base.Path SHADOWED preserved (the prompt's clause) | edgeKindPermitsAdmit | R351-T1 cell arm's SHADOWED assertion | cell 32 arm 1's SHADOWED assertion green |
| T1 comment-stripped occurrence header | edgeKindPermitsAdmit | cell 31 arm 3 (the comment-prefix discipline) | occurrenceHasSealedSuperinterface; cell 31 arm 3 green |
| T1 qualified implements abstains fail-closed | edgeKindPermitsAdmit | #264 qualified-spelling residual row | javadoc WBU:2227; #264 T-4 family |
| T2 different-declaration sibling excluded | everyNamingSiblingAdmits | R351-T2 cell arm | siblingResolvesTo b8b9d2f6; cell 33 arm 1 green |
| T2 same-declaration sibling still rejected | everyNamingSiblingAdmits | cell 28 arm 1 | cell 33 arm 3 green |
| T2 noneOf (classpath) sibling excluded | everyNamingSiblingAdmits | taxonomy row, javadoc | siblingResolvesTo javadoc taxonomy; cell 33 arm 1's control shape |
| T2 abstaining resolution flips | everyNamingSiblingAdmits | probes25-t2q cell arm (the qualified spelling) | cell 33 arm 4 green (probes25-t2q) |
| T2 explicit-permits hypothetical (Other excluded, list admits) | explicitPermitsCoverSiblings | the Issue's `permits Usage` shape cell arm | cell 33 arm 2 green |
| T3 private entry rejects | permitsEntryIdentity | probes19-i2 cell arm | cell 34 arm 1 green; probes19-i2 |
| T3 accessible-member control preserved | permitsEntryIdentity | cell 29 arms 1/2 | cells 21(12)/29 arms green |
| T3 protected-member control | permitsEntryIdentity | new arm | cell 34 arm 2 green |
| T4 nested-Base entry rejects | permitsEntryIdentity | R351-T4 cell arm | cell 34 arm 3 green; probes21-t4 |
| T4 direct-subtype control preserved | permitsEntryIdentity | cell 21/29 arms | cells 21(12)/29 arms green |
| T4 qualified-spelling entry over-decline receipted | permitsEntryIdentity | #264 qualified-spelling residual row | javadoc WBU:2774; #264 T-4 family |
| T5 `permits permits.Usage` admits | malformedPermitsIndex/inTypeNameSlice | probes24-t5 cell arm (RED) | cell 35 arm 1 green (RED receipt: expected SHADOWED, was UNPROVABLE); probes24-t5 |
| T5 keyword-position `permits.Base2` still rejects (the guard) | malformedPermitsIndex | cell 31 arm 4 + probes24-t5b | cell 31 arm 4 green; probes24-t5b |
| T5 no-real-clause header has no entry slice | inTypeNameSlice | the guard row, cell 31 arm 4 | cell 26 arm 1 green (`permits {` stays malformed) |
| T5 empty-entry-slice boundary | inTypeNameSlice | boundary probe arm | cell 26 arm 1 green (the bare-keyword-before-brace shape) |
| T5 missing-comma shape `permits Usage permits.Other` | malformedPermitsIndex/permitsListAdmits | new probe arm (javac rejects; downstream fail-closed) | cell 35 arm 2 green (fail-closed) |
| T6 annotation-arg exclusion | declarationPrefix/commentStrippedPrefix | R351-T6 cell arm | cell 36 arm 1 green; probes22-t6 |
| T6 array-arg modifier survives (T7) | declarationPrefix | probes25-t6b cell arm | cell 36 arm 2 green (RED receipt: expected SHADOWED, was UNPROVABLE); probes25-t6b |
| T6 multiline modifier preserved | declarationPrefix | cell 31 arms 6a/6b | cell 31 arms 6a/6b green |
| T6 preceding-declaration isolation | declarationPrefix | cell 31 arm 6b | cell 31 arm 6b green |
| T7 `final @SuppressWarnings({...})` window | declarationPrefix | R5a cell arm (RED) | cell 36 arm 2 green |
| T6/T7 stale-prose fix (the declarationPrefix javadoc's 'callers mask literals only AFTER' sentence) | declarationPrefix javadoc | b8b9d2f6 — the sentence removed/javadoc rewritten |
| T8 back-edge kind validation | cyclicPairWithOccurrence | R351-T8 cell arms (class reject / interface SHADOWED / occurrence reject) | cell 37 arms 1/2 green (RED receipt: expected UNPROVABLE, was SHADOWED); probes25-t8a/t8b |
| T8 the three-site comment-stripping sweep (back-edge + both deeper-hierarchy abstention reads) | cyclicPairWithOccurrence + firstNameVerdict + enclosingInheritedScopeType | b8b9d2f6 — the sentence removed/javadoc rewritten |
| T1 stale-prose fix (the edgeKindPermitsAdmit residual javadoc's 'the implements clause is not parsed at this edge today' sentence) | edgeKindPermitsAdmit javadoc | b8b9d2f6 — the sentence removed/javadoc rewritten |

**D4 (CodeRabbit round 6 on #365, #4994445953 — record/enum `extends`
headers, VERIFIED-NO-REPRODUCE + the kind-paired closure).**
Requirement of record, verbatim (the bot's Issue field): "Record and
enum headers with `extends` pass explicit-permits validation. A
`record` or `enum` cannot declare a superclass, so `extends Base` is
a compile-time error in Java. `entrySupertypeNamesHeader` still
accepts that spelling for these kinds when the sealed declaration is
a class. The modifier gate also exempts records and enums. A
malformed declaration in another file of the same package can
therefore be admitted as a permitted subclass, for example:
`record Other() extends Base {}`. The same-CU sibling check reads
only the occurrence file, so it does not reject this cross-file form.
Admitting the entry can make inherited member resolution through
`Other` succeed for a source that javac rejects." Prompt field:
"Update entrySupertypeNamesHeader to accept implements for record and
enum kinds, and accept extends only when kind is class; reject
extends for records and enums so malformed declarations cannot pass
explicit-permits validation."
- **Verification against current code (no-reproduce receipt):** cell
  40's exact fixture (cross-file `record Other() extends Base {}`
  over a sealed CLASS Base, the valid `final class Usage` supplying
  the member) ran GREEN against the PRE-FIX tree ec33f473 (the
  production fix stash-dispatched for the run) — the verdict is
  UNPROVABLE pre-fix AND post-fix, so the claimed false DEFINITE
  never materializes. The entry IS admitted at the header read
  pre-fix (the record kind fell through to the class `extends` arm),
  but the entry's edge check abstains ONE GATE DEEPER:
  `permitsEntryExtendsSealedDeclaration` → `fullUniverseTypeFile`
  with implementsContext=false (a CLASS superclass) → the rung's
  extends-specific kind gate → `compatibleSuperclassKind("record",
  "class")` is false ⇒ abstain ⇒ the entry rejects ⇒ the list
  rejects. Both arms of the bot's suggested scenario (record AND
  enum; the text scanner kinds the malformed header "record"/"enum",
  SourceMetadataScannerState.TYPE_DECLARATION group 1) fail closed.
- **Fix applied anyway (the kind-paired closure the finding
  requested):** the extends arm requires kind == class; record/enum
  kinds read `implements` over an interface superclass only — the
  gate models javac's parse rule ("'{' expected") at the RIGHT layer
  instead of relying on the rung gate to catch it. Cell 40 pins the
  fail-closed behavior across BOTH gates (a regression in either
  fails the cell): arm 1 the cross-file record-extends flip, arm 2
  the sibling enum kind, arm 3 the cross-file VALID
  record-implements control (SHADOWED preserved — R351-3r).
- **Sibling sweep:** every `entrySupertypeNamesHeader` caller is the
  one permits-entry identity seam (permitsEntryValidatedIdentity);
  the sibling KINDS (record/enum) are both in cell 40; the interface
  -superclass pairing (`record Other() extends Base` over a sealed
  INTERFACE) is pre-fix-rejected at the header read itself (the
  implements arm finds no `implements` keyword) — verified by cell
  25's shape; no other site reads a record/enum supertype clause.
- **Probes (pinned Temurin 17.0.21.1+2, probes29):**
  `record Other() extends Base {}` ⇒ "'{' expected" (the R351-3ctl
  receipt, already run for §A3); `enum Other extends Base { A }` ⇒
  "'{' expected" + cascade (R351-3ctl-e, fresh). The legal controls
  compile (R351-3r record-implements; R351-3e enum-implements).
- **Stale-prose audit:** the entrySupertypeNamesHeader javadoc gained
  the kind-paired gate with the no-reproduce receipt (the pre-fix
  fall-through named, the rung-kind-gate abstention credited, the
  "cross-file malformed entry ... rejects here instead of admitting
  the list" claim REPLACED — it implied the header gate was the sole
  preventer); cell 40's javadoc and arm messages state the
  verified-no-reproduce story and the both-gates pin.
- **Lint-baseline refresh (the same round):** the PR's added code
  drifted the WBU GodClass/CC entries past the baselined WMC/499 →
  re-derived at WMC=512 / CC=512 (highest method 14) after this
  round's code changes; the cyclicPairWithOccurrence method-level
  cognitive (21) and cyclomatic (17) findings were FIXED by
  extraction (`occurrenceBackEdgeResolvesToOccurrence`, behavior
  identical, highest method CC now 14), the namesInClause/namesInClauseTokens
  CPD duplication (146 tokens) was FIXED by delegation (the tokens
  extract is the single slicing implementation), and the dead
  `packageRelativeOf` (an UnusedPrivateMethod finding — a leftover
  of the cell-38 third-spelling iteration) was DELETED. Gate
  receipts: `make adapter-test` 335/335 green, `make java-lint` PASS
  (0 new findings), `make adapter-coverage` floor met.

| D4 coverage row | production site | cell | observed |
| --- | --- | --- | --- |
| record `extends` header rejects | entrySupertypeNamesHeader | cell 40 arm 1 (probes29 receipt R351-3ctl) | green pre- AND post-fix (the rung-kind-gate no-reproduce receipt) |
| enum `extends` header rejects (sibling kind) | entrySupertypeNamesHeader | cell 40 arm 2 (probes29 R351-3ctl-e) | green pre- AND post-fix |
| valid cross-file record-implements preserved | entrySupertypeNamesHeader | cell 40 arm 3 (R351-3r) | green (SHADOWED) |

**D5 (CodeRabbit round 7 on #365 — three Minors, all three CONFIRMED by
probe before the fix).**

- **D5-1 (#4994754618, implements-clause completeness) — FIX.**
  Requirement, verbatim (Issue): "With `non-sealed class Usage extends
  Base implements I, ClassX`, let `Base` be ordinary, `I` be sealed
  and permit `Usage`, and `ClassX` be a class. This return accepts `I`
  before checking `ClassX`. The walk can return `SHADOWED` for
  `Base.Path`. Reversing the entries correctly rejects the class.
  Every implements entry must name an interface. Validate the complete
  clause, then return whether it contains an eligible sealed
  interface. Preserve the single-interface control." Prompt: "Update
  the logic around `superclassIsSealed` so it validates every entry in
  the `implements` clause as an interface before returning whether the
  clause contains an eligible sealed interface. Do not return early
  when a sealed interface is found; preserve the single-interface
  control and reject a clause containing a class regardless of entry
  order." Probes (probes30, pinned Temurin 17.0.21.1+2):
  R351-R7-1 `implements I, ClassX` ⇒ "interface expected here" at
  ClassX; R351-R7-1b reversed `implements ClassX, I` ⇒ the same error
  at ClassX (order-independence); R351-R7-1c the single-interface
  control COMPILES. Fix: `occurrenceHasSealedSuperinterface` becomes a
  single pass validating EVERY name (abstain/null ⇒ false;
  non-interface kind ⇒ false) and returns hasSealed — never an early
  true. Sibling sweep: `implementsNamesOf` has exactly one consumer
  (this consult); the OTHER multi-name clause loops already validate
  per-name (the cell-39 clause-tail kind check; the D3-T2 sweep's
  resolution-gated flip; namesInClauseTokens is boolean any-match at
  the header layer where a kind check would be premature — the
  entry-side kind pairing is entrySupertypeNamesHeader's job). RED
  cell 41: the mixed-clause fixture flips SHADOWED→UNPROVABLE; the
  reversed-order arm pins order-independence; the single-interface
  control stays SHADOWED.
- **D5-2 (#4994754622, matched-invalid candidate is skipped) — FIX.**
  Requirement, verbatim (Issue): "Suppose `Usage.java` contains
  `sealed Base permits Usage, Other` and unrelated `class Other {}`.
  Another same-package file contains `final class Other extends
  Base {}`. Previously, the first matched `Other` failed its supertype
  check and returned `null`. Now validation returns `null`, but this
  loop continues and accepts the second declaration. The
  occurrence-file sibling sweep skips the unrelated first declaration,
  so `Base.Path` can produce `SHADOWED`. Reject an invalid matched
  declaration and establish candidate uniqueness. Duplicate top-level
  declarations must not become an accepted permits entry. A unique
  valid cross-file entry must remain eligible." Prompt: "Update the
  permits-entry candidate loop in WildcardBindingUniverse so a matched
  declaration that fails validation is rejected rather than skipped in
  favor of a later match. Establish candidate uniqueness so duplicate
  top-level declarations cannot be accepted as the permits entry,
  while preserving eligibility for a unique valid cross-file entry."
  Probe (probes30): R351-R7-2 ⇒ "duplicate class: demo.Other" +
  "invalid permits clause" — the whole compilation is error-typed, so
  the first match's rejection must stand. Fix:
  `permitsEntryIdentity`'s candidate loop counts matches: a SECOND
  render-matching candidate rejects (duplicate ⇒ javac error-typed),
  and a matched candidate that fails validation rejects the entry
  immediately (no fall-through to a later match). Uniqueness is by the
  same render the matcher uses (a second declaration rendering the
  same top-level/member join is a binary collision — never legal).
  The unique-valid-cross-file control (cell 30 arm 11) must stay
  SHADOWED. RED cell 42: the duplicate-Other fixture flips
  SHADOWED→UNPROVABLE; the unique-valid control stays SHADOWED.
- **D5-3 (#4994754626, the entry's supertype token resolution) —
  FIX.** Requirement, verbatim (Issue): "Change cell 34's `Top.Other`
  to `extends demo.Base`, while retaining the unrelated `Top.Base`.
  This qualified superclass names the sealed top-level declaration,
  not `Top.Base`. ... The header check accepts `demo.Base`. This call
  then resolves synthesized `Base` in `Top.Other`'s scope, finds
  `Top.Base`, and rejects the valid entry. The previous header/modifier
  checks accepted this input. Carry the matched clause token into this
  check and support its qualified identity resolution. Preserve
  rejection for the original unqualified `extends Base` case." Prompt:
  "Update the check in WildcardBindingUniverse that receives
  superSimpleName so it uses the matched superclass clause token and
  resolves its qualified identity, allowing cell 34's extends
  demo.Base to match the sealed top-level declaration despite the
  unrelated Top.Base. Preserve rejection of the unqualified extends
  Base case." Probes (probes30): R351-R7-3 `static final class Other
  extends demo.Base` (unrelated member Top.Base retained) COMPILES;
  R351-R7-3b the UNQUALIFIED control rejects ("no enclosing
  instance" + "invalid permits clause" — the member binding). Fix:
  the kind-paired clause keyword is extracted once
  (`supertypeClauseKeyword`) and the MATCHED clause token
  (`demo.Base`, `Base`, ...) is carried into
  `permitsEntryExtendsSealedDeclaration`; a QUALIFIED token
  (`.`-carrying) resolves by the entry matcher's own two-form render
  rule over the walked universe (dotted form or its package-relative
  form; unique match ⇒ identity, zero/two ⇒ reject, fail-closed) and
  the identity must equal the sealed declaration; an UNQUALIFIED
  token keeps today's fullUniverseTypeFile resolution (the
  Top.Base-binding rejection of cell 34 is preserved). The `$`-spelled
  and unresolvable-qualified shapes keep the registered #264 T-4
  residual family over-decline (fail-closed). RED cell 43: the
  qualified `extends demo.Base` entry flips UNPROVABLE→SHADOWED; the
  unqualified cell-34 arm keeps its UNPROVABLE verdict; a qualified
  token naming a DIFFERENT resolvable declaration (the nested
  Top.Base spelled `Top.Base`) rejects.
- **D5 stale-prose audit:** the occurrenceHasSealedSuperinterface
  javadoc gains the completeness rule; permitsEntryIdentity's
  duplicate/unresolvable-discipline comment is rewritten (the caller's
  discipline is now in the loop itself); permitsEntryExtends-
  SealedDeclaration's javadoc's "qualified-spelling over-decline is
  the registered #264 T-4 family residual" sentence is qualified to
  the UNQUALIFIED-only resolution path (the qualified token now
  resolves); entrySupertypeNamesHeader's javadoc notes the token
  carry-through.

**D5-4 (#4994754629, the back-edge tail's kind-guard abstention)
— FIX.** Requirement, verbatim (Issue): "In cell 39, remove the
`ClassX` import and declare `class ClassX {}` in the same
compilation unit. Resolving `ClassX` at interface `Base` triggers
the incompatible-kind guard at Lines 1983–1985. `backEdgeResolution`
converts that abstention to `null`, which this condition skips. The
imported interface `Usage` then clears the cycle check, allowing
`SHADOWED` for `Base.Path`. The tail is not validated: an interface
cannot extend a class. Preserve the abstention, or distinguish kind
rejection from absence before clearing the edge. The compatible
imported-interface control must remain eligible." Prompt: "Update
the tail handling in the cycle-check path identified by
`compatibleSuperclassKind`: preserve resolver abstention caused by
the incompatible-kind guard, or distinguish that rejection from a
genuinely absent tail before clearing the edge." Probes (probes30):
P8 the same-CU class tail ⇒ "interface expected here"; P8b the
compatible imported-interface control COMPILES. Fix: the tail loop
resolves through the IMPLEMENTS-CONTEXT consult (the rung's kind
gate skipped) and kind-checks the hit itself — a kind-incompatible
RESOLVED tail rejects the whole edge; the classpath shape
(abstain/noneOf) stays ignored (the registered #264 residual,
unchanged). The identity loop's backEdgeResolution keeps the
5-arg consult: a kind-incompatible MATCHING back edge abstains to
null and fails CLOSED (the safe direction, unchanged). Cell 39
gains arm 2 (the same-CU class tail, UNPROVABLE). Sibling sweep:
the cell-39 tail loop was the only consumer reading a
kind-guard abstention as absence; occurrenceBackEdgeResolvesTo-
Occurrence fails closed on null by design.

**D5-5 (#4994754631, the cell 35 positive fixture legality) — FIX
(test hygiene).** Requirement, verbatim (Issue): "This source is
written to `Base.java`, but it declares both public `Usage` and
public `Base`. The pinned javac workflow rejects public `Usage` in
that file. The `SHADOWED` assertion therefore does not represent
the claimed compiling control." Prompt: "Update the positive fixture
in WildcardSameCompilationUnitExtendsTest so Usage is not public
while Base remains public in Base.java; retain the permits
permits.Usage declaration." Fix: `public` dropped from the fixture's
Usage. No production change.

| D5-4/D5-5 coverage row | production site | cell | observed |
| --- | --- | --- | --- |
| same-CU class tail rejects the back edge | cyclicPairWithOccurrence tail loop | cell 39 arm 2 (probes30 P8) | green (UNPROVABLE; the pre-fix abstention-read-as-absence documented in the arm message) |
| imported-interface control preserved | cyclicPairWithOccurrence tail loop | cell 37 arm 2 / cell 39 arm 1 | green (SHADOWED/UNPROVABLE as pinned) |
| cell 35 fixture legality | test fixture | cell 35 arm 1 | green (SHADOWED; Usage not public) |

Gate receipts on the final round-7 tree (including D5-4/D5-5):
adapter-test zero failures (the wildcard class 44/44; cell 39's
arm 2 lives inside the existing method), java-lint
PASS (the WBU GodClass/CC entries re-derived at 549), adapter-
coverage floor met.

**D5 adversarial plan review (one round, confidence 80% pre-fix →
dispositioned):** six findings, all dispositioned in the
implementation round.
- Review finding 1 (Medium — the T2 sibling sweep has the same
  clause-completeness class) — CLOSED IN CODE (the AGENTS
  same-change rule): the new `siblingClauseKindsClean` gate applies
  the resolved-kind check to the naming sibling's OWN clause (the
  implements clause of a class/record/enum sibling, the extends
  clause of an interface sibling — the probes30 P1/P2 receipts);
  classpath-shaped (unresolvable) names are IGNORED — a fail-closed
  gate there would over-decline every `implements Serializable`
  sibling; receipted on #264 as the sibling-side classpath residual.
  Cell 44 pins both flips and the classpath ignore.
- Review finding 2 (the top-level/member render pair is LEGAL —
  JLS 6.4.1 shadowing): RECEIPTED on #264 (the member-shadow
  residual) — two render matches fail CLOSED; the probes30 P7
  receipt proves the shape compiles, and cell 42 arm 3 pins the
  UNPROVABLE (visible residual).
- Review finding 3 (the `$`-and-dot contradiction): RESOLVED by
  probes30 P5/P6 — the two-form render walk resolves the declared
  literal-`$` spelling naturally; but the EXPLICIT-permits path over
  a literal-`$` sealed declaration over-declines the LEGAL list
  (pre-existing, walk-side — the inferred-permits form admits, cell
  43 arm 4 pin); RECEIPTED on #264 (explicit-permits literal-`$`
  residual), pinned by cell 43 arm 5.
- Review finding 4 (reuse matchedClauseToken / the package-relative
  header gap): the permits-ENTRY side mints its own kind-paired
  keyword helper (`supertypeClauseKeyword`, the single source the
  entry header gate shares) because `matchedClauseToken`'s pairing
  keys on the SIBLING's kind, not the sealed super's; the
  package-relative spelling is CLOSED (the header gate's four-spelling
  set, the probes30 P4b receipt, cell 43 arm 3).
- Review finding 5 (the sealed-first-then-unresolvable order and the
  empty-clause boundary): probed (P3: "cannot find symbol") and
  pinned as cell 41 arm 4 (fails CLOSED); the empty-clause shape is
  malformed javac and the reader returns an empty list (hasSealed
  false) — unchanged.
- Review finding 6 (three javadoc sites): all updated
  (edgeKindPermitsAdmit's disjunct sentence, the
  permitsEntryValidatedIdentity caller-discipline note, the
  permitsListAdmits entry-level/candidate-level dedup distinction).

RED receipts (the pre-fix tree at 234041ae): cell 41 arm 1 (expected
UNPROVABLE, was SHADOWED), cell 42 arm 1 (expected UNPROVABLE, was
SHADOWED), cell 43 arm 1 (expected SHADOWED, was UNPROVABLE), cell
44 arm 1 (expected UNPROVABLE, was SHADOWED) — one discriminating
flip per cell, controls passing pre-fix. GREEN receipts (post-fix):
all four cells' arms green; `make adapter-test` zero failures
(WildcardSameCompilationUnitExtendsTest 44/44), `make java-lint`
PASS (the WBU GodClass/CC entries re-derived at 548 — highest
method 14, no new method-level findings, no CPD),
`make adapter-coverage` floor met.

| D5 coverage row | production site | cell | expected |
| --- | --- | --- | --- |
| implements clause with a class rejects (order-independent) | occurrenceHasSealedSuperinterface | cell 41 arms 1-2 (probes30 R351-R7-1/1b) | UNPROVABLE pre-fix SHADOWED → post-fix UNPROVABLE (RED) |
| single-interface control preserved | occurrenceHasSealedSuperinterface | cell 41 arm 3 (R351-R7-1c) | SHADOWED |
| duplicate-render matched-invalid candidate rejects | permitsEntryIdentity | cell 42 arm 1 (probes30 R351-R7-2) | RED: pre-fix SHADOWED → post-fix UNPROVABLE |
| unique valid cross-file entry preserved | permitsEntryIdentity | cell 42 arm 2 (cell-30 arm-11 shape) | SHADOWED |
| qualified supertype token resolves the sealed declaration | permitsEntryExtendsSealedDeclaration | cell 43 arm 1 (probes30 R351-R7-3) | RED receipt: expected SHADOWED, was UNPROVABLE; green |
| unqualified token's member binding preserved | permitsEntryExtendsSealedDeclaration | cell 43 arm 2 (R351-R7-3b) | UNPROVABLE |
| sibling-side clause-kind flips (class implements / interface extends tail) | siblingClauseKindsClean | cell 44 arms 1-2 (probes30 P1/P2) | RED receipts: expected UNPROVABLE, was SHADOWED; green |
| classpath-shape sibling ignored (#264 residual) | siblingClauseKindsClean | cell 44 arm 3 | green (SHADOWED — the ignore pin) |

### C. Test-shape and documentation (items 7, 8, 9)

**C1 (item 7) — cell 18(1) adapter-level reach.** The same-CU kind
rejection arm gains a direct adapter-level `abstains` assertion (the
`fullUniverseTypeFile` channel, the existing `abstains` helper) beside
the seam assertion, so a rung-gate regression is not masked by the
independent walk-level kind gate.

**C2 (item 8) — cell 22 fixture legality.** The compact-file fixture's
`public String h(String r)` inside `main` is not a legal block statement;
the fixture becomes `void main() {}` + `class Base {}` for the
implicit-class member control (Java 25). The pinned verdicts are
unchanged (the fixture's method body was never the observable). NOTE
(round-1 review, finding 13): cell 22 stays CROSS-PACKAGE
(demo/Usage.java), so it never exercises the compact gate — the item-16
RED coverage lives in the new unnamed-package cell (B5); C2 alone pins
nothing about item 16 (it remains the issue's legality/hygiene fix).

**C3 (item 9) — PLAN-346 §2.1/§2.3 stale snippets.** The design snippets
are corrected to point at the implemented signatures (the same-CU call
with `level`; the own-name example via the three-argument `ResolvedType`
constructor). Docs-only commit.

## 3. Acceptance cells (RED first)

New cells land in `WildcardSameCompilationUnitExtendsTest` (the #346
harness: `seam`/`resolvedDeclaredName`/`abstains` channels), continuing
the cell numbering at 23. Java-25 cells (B5, B8, C2) use the cell-22
release-25 harness pattern. Every cell names its line-level defect; every
bug-fix cell quotes its RED result in the commit message. Issue-sanctioned
edits to existing cells: cell 9 (B4), cell 17 (B7), cell 18(1) (C1),
cell 21(10) (B5), cell 22 (C2) — the #351 body names each.

## 4. Probe matrix (all run, none by inspection)

Pinned Temurin 17.0.21.1+2 (already run, receipts in §1): R351-1, -2, -3
(record/enum + the record-extends illegality), -5, -6, -10 (class/record/
enum), -12, -15. To run per implementation item: B2's switch-group scope
probe; A4's boundary probes (angle-depth `implements` in a bound;
paren-shielded `implements` in an annotation argument) plus the
extends-arm-only guard (finding 9); A5's modifier-parse lookalikes
(`nonsealed`, `non - sealed`, `xnon-sealed`) and the sealed-superinterface
over-decline residual probe; A6's comment-separated clause probes (block
comment, empty comment, `//` line comment) and the malformed-follower set
(`permitsX`, keyword-at-header-end, and the type-argument/
annotation-argument DEPTH boundary for the malformed follower — the
malformed scan inherits `positionalPermitsIndex`'s paren/angle
discipline, round-2 F8c); A8's RED-fixture compiles-receipt (the
imported same-named back-edge shape must compile); A1's local and
anonymous-body subclass receipts (F2); A7's javac legality baselines for
the qualified member entry, the literal-`$` negative, and the
package-relative spelling (the round-4 probe matrix: FQN member entry
compiles; package-relative member entry compiles; the literal-$ and
member cross-shapes reject — receipts R351-A7a/b/c); B2's label-scan boundary
set (arrow form, `default:` both sides, empty group, adjacent label,
nested/quoted `case`); B5's Java-25 compact-unit probes (pinned Temurin
25.0.5.1+2): the unnamed-package sibling pair, the i16c negative, the
block-local shadow pair (i19b/i19c), and the SAME-CU compact control
(`void main(){} class Base{} class Usage extends Base{}` — the member
must stay the same-CU hit, no exclusion); B6's anonymous-body binding
receipt (R351-17, already run); B9's literal-$ collision fixture shape.
Boundary-condition discipline (AGENTS): every new index/substring
arithmetic is probed for empty, single-char, prefix/suffix-overlap, and
exact-boundary lengths.

## 5. Gates

`make adapter-test` (zero failures), `make java-lint` (zero findings),
`make adapter-coverage` (85% floor) — the helios08 trio, JDKs pinned via
the bootstrap scripts. Gates after every item; the full trio before the
push.

## 6. LOC budget and the split

The round-2 review's estimate (F4): the existing harness averages ~115
lines per test; §3 implies ~15 new/edited cells (several multi-arm, and
the Java-25 cells carry the release-25 builder boilerplate) ⇒ ~1.7k-2k
test lines + ~700 production ⇒ ~2.5-3k total — PAST the ~2k HARD
THRESHOLD at plan time. Per the #351 body's own rule and the #280
lesson, the split is proposed to the OWNER at plan time rather than a
mid-flight trigger: **PR-1 (sealed-permits matrix): §2.A items 1-6, 14,
15 + §2.C test/doc reach; PR-2 (lexical/compact/walk residuals): §2.B
items 10-13, 16-20**, stacked on merged PR-1, each registered under
#351. The shared-file boundary (WBU; the test file) is hunk-level:
PR-1 touches the permits family and its readers; PR-2 the scoping/walk
readers — no method overlap. Never split mid-review-loop. LOC (the
round-3 sanity, updated for the A7 rework): cell 23 landed at 92+15
lines; the remaining ~9 cells at the observed ~90-115 lines + ~250-350
production ⇒ ~1.3-1.5k — over the nominal per-PR budget, comfortably
under the 2k hard threshold; no re-split.

## 7. Risks / confidence

- Items 16 and 17 are pre-fix FALSE-DEFINITE paths (round-1 review,
  findings 6-7): their fixes REMOVE wrong bindings; their cells must pin
  the flip in both directions (the negative and the preserved control).
- A1's name-matched sweep over-approximates the inferred set — safe
  direction, receipted; the alternative (full resolution per candidate)
  risks recursion into the guard set for marginal precision.
- A8's identity resolution runs inside the cyclic guard — the in-progress
  guard set must be threaded to prevent infinite recursion on genuinely
  cyclic inputs; fail-closed on any abstaining edge, but ONLY for
  name-matching back-edges (the mass-over-decline trap, finding 1). The
  A8 RED fixture needs its own javac compiles-receipt (the imported
  same-named back-edge shape must be LEGAL Java whose SHADOWED verdict
  is javac-correct — round-2 F8a).
- A5 over-declines the sealed-superinterface satisfaction of `non-sealed`
  — receipted residual.
- A1's local/anonymous flip (F2) needs the javac receipts it cites
  (final local subclass; final anonymous-body subclass) and the
  explicit-permits exposure is registered on #264.
- B5's exclusion set must NOT fire same-file (the same-CU compact member
  stays a legal same-CU superclass — probe-receipted), and the
  `resolveDotted`/`permitsEntryExtends` arms are part of the sweep
  (finding 7).
- B6's anonymous-body abstain over-declines the no-member-holder legal
  shape — receipted residual (F6), pinned by control cell.
- Confidence: ~70% after the round-1 revisions; re-scored each round.
