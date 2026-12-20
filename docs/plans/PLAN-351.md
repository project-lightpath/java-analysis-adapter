# PLAN-351 — Sealed-hierarchy validation completion + the PR #349 round-17 findings (#351, under #264)

Status: working plan. Scope of record: the #351 body's 20 numbered items,
each a JLS-cited CodeRabbit round-17/18 finding with a thread receipt and a
probe plan. The predecessor PR #349 merged as squash 8112f437; this plan
builds on that tree. All 20 items are SAFE-DIRECTION gaps on javac-rejected
source (over-acceptance of error-typed CUs, over-declines, test-shape and
doc-snippet nits) — none is a false DEFINITE on valid input today, and none
may become one.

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
  (via `bandShadows`, 2 call sites), `levelInheritedVerdict` /
  `enclosingInheritedScopeType` (the two NAME-RENDER header readers item
  20 retargets), `isCompactUnit` (CompactSourceFileDetection — the shared
  compact-unit gate, already used by 4 sibling scans; item 16 wires it into
  the two remaining cross-file scans in WBU).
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
    inherit from final Holder.Base" (the member wins).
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
SWEEP: every same-CU declaration D (excluding the superclass itself and
local/locally-enclosed declarations — they are barred separately, r13-c)
whose extends clause NAMES the superclass (simple last-segment match,
dotted or plain — the superclass's own simple name and its dotted form)
must carry final/sealed/non-sealed; when the sealed superclass is an
INTERFACE the sweep also covers the implements clause (R351-1b: plain
implementors draw the same error). Name-matching over-approximates the
inferred set (an extends of a same-named IMPORTED type counts too) — the
safe direction (over-abstain), receipted as the residual. RED cell: the
R351-1 fixture at the seam — `Other` plain beside a valid final `Usage`
must flip SHADOWED→UNPROVABLE; control arms (all modifiers present) stay
SHADOWED.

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
question). RED cells: the R351-3 record and enum fixtures must stay
SHADOWED where the pre-fix tree rejects them (over-decline fix — the RED
here is the pre-fix UNPROVABLE, GREEN is SHADOWED).

**A4 (item 4) — the extends slice ends at top-level `implements`.** In
`namesInClause` the extends read caps at a positional permits clause and
the body brace today; it must ALSO cap at the top-level `implements`
keyword (a class entry `final class Other extends Base implements Flag{}`
slices "Base implements Flag" as one comma-free token and misses `Base` —
an over-decline). The implements read keeps its existing end. Boundary
probes: `implements` inside a type-parameter bound (angle depth ≥1) and
inside an annotation argument (paren-shielded) must NOT cap the slice —
the HeaderDepths discipline. RED cell: the item's fixture stays/turns
SHADOWED (pre-fix UNPROVABLE).

**A5 (item 5) — `non-sealed` without a sealed direct supertype rejects.**
At both sealed-edges (the walk edge `firstNameVerdict` and the enclosing
edge `enclosingInheritedScopeType`, after `sealedPermitsOccurrence`), the
OCCURRENCE declaration prefix carrying `non-sealed` while the RESOLVED
superclass is not sealed (its declaration prefix lacks `sealed` and its
permits clause is absent) ⇒ UNPROVABLE/abstain ("non-sealed modifier not
allowed here", R351-5). RED cell: the R351-5 fixture flips
SHADOWED→UNPROVABLE at the seam; the sealed control stays.

**A6 (item 6) — a malformed explicit permits clause never infers.**
`permitsClauseFollows` requires an identifier start after the keyword; a
boundary-clean `permits` followed by whitespace and a NON-identifier,
NON-`.` character (the `{` of `permits {`, a `;`, a `)`) is a MALFORMED
explicit clause ⇒ the gate rejects (R351-6). A `.` follower stays the
package reference (`permits.Base`), never a clause. Implementation: a new
`malformedPermitsIndex` scan beside `positionalPermitsIndex`, consulted in
`sealedPermitsOccurrence` before the inferred branch. RED cell: `sealed
class Base permits {` flips SHADOWED→UNPROVABLE; the `permits.Base`
package-reference control stays SHADOWED (P17).

**A7 (item 14) — package-relative qualified permits entries resolve by
identity.** In `permitsListAdmits`, a QUALIFIED entry's top-level reading
and member `$`-join readings must resolve against the SUPERCLASS's
package and file (the explicit clause is cross-file, r15-1): the
`packagePrefix` today comes from the OCCURRENCE's file — when the
superclass lives in another file of the same package this is equal, but
the entry readings must also include the superclass's OWN member renders
(`enclosingRenders` already builds those) and the occurrence's level
render comparison stays as the admission check. The unresolvable-entry
rejection (r13-b) rides `permitsEntryExtends` unchanged. RED cell: a
cross-file explicit permits shape (superclass and entry in a second
same-package file, qualified entry spelling) pins the admission; probe
javac for the legal baseline first (the r15-1 cross-file receipt covers
the explicit-clause legality).

**A8 (item 15) — the cyclic back-edge compares DECLARATION IDENTITIES.**
`cyclicPairWithOccurrence` today checks the occurrence's SIMPLE NAME
against the superclass's extends names — a same-file back-edge naming a
DIFFERENT type that renders the same simple name (an imported Usage, a
member Usage of a sibling holder) abstains a legal hierarchy, and the
literal-$ family (R351-15) is one render away from a wrong answer. Fix:
each back-edge name resolves through the SAME full-universe consult
(recursion-guarded, the superclass's own level as the occurrence level)
and the hit's (file, declarationStart) compares against the occurrence
level's declaration start; an abstaining/unresolvable back-edge ⇒ cyclic
UNPROVABLE (fail-closed); a resolved hit that is NOT the occurrence
declaration ⇒ not cyclic. The occurrence level's own declaration start
comes from `declarationChain`'s innermost match. RED cells: a same-file
shape whose back-edge name binds an IMPORTED same-named type stays
SHADOWED where the pre-fix tree abstains (over-decline fix), and the
R351-15 duplicate-class shape keeps abstaining (regression pin).

### B. The lexical/compact residuals (items 10-13, 16-20)

**B1 (item 10) — a final superclass is error-typed.** The kind gate
extends: the resolved superclass must not be `final` (its declaration
prefix) and its kind must not be enum/record (implicit final — an enum
superclass also draws "enum types are not extensible", R351-10). Applied
at ALL FOUR `compatibleSuperclassKind` sites (the sibling sweep): the
walk edge, the same-CU rung tail, the same-package resolution, the
enclosing edge. RED cells: final-class / record / enum superclass
fixtures flip SHADOWED→UNPROVABLE at the seam; the plain control stays.

**B2 (item 11) — switch-group block scoping.** A local class declared in
a colon-style switch group is in scope only through the remainder of THAT
group (JLS 6.3): `blockLocalShadowBetween`'s scope window for a local
declared inside a switch block caps at the NEXT `case`/`default` label at
the local's brace depth — not the switch's closing brace. Probe javac
first (25 or 17 — the shape is release-independent): a local `Base` in
`case A:` and an extends of `Base` in `case B:` binds the import, not the
local. RED cell: the case-B occurrence stays SHADOWED (import-bound)
where the pre-fix tree abstains; the same-group occurrence still abstains
(the in-scope control).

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
returns false for an implicit-class member at brace depth zero, so the
two cross-file scans in WBU that still lack the gate count a compact
unit's members as top-level namesakes: `samePackageTopLevelDeclarations`
(the rung-3/rung-7.6 namesake scan — EXCLUDE compact-unit members via
`CompactSourceFileDetection.isCompactUnit`, matching the four sibling
scans) and `crossCuBinaryCollision` (likewise). The ordinary top-level
duplicate control (the same-CU rung's matches loop) excludes compact-unit
members too — a compact unit's member is never a top-level type in ANY
same-package consult. Cell 21(10)'s compact-file local-type filter arm is
retargeted so it actually reaches the filter (the round-11 test-reach
note). Java-25 probe: `void main(){} class Base{}` in a compact
`X.java` beside `demo/Usage.java` — javac binds demo.Base across files
(the r16-1 mirror).

**B6 (item 17) — anonymous-body inherited-member shadow.** An extends
clause inside an anonymous class body (`new Holder() { class Usage
extends Base{} }`, Holder declaring a member Base, the file declaring a
top-level Base) binds Holder's INHERITED member (JLS 6.4.1) — the
declaration chain's empty-owner window falls through to the same-CU rung
and binds the top-level Base (a wrong selection). Fix (the safe form per
the issue): ABSTAIN when the occurrence level's containment passes
through an anonymous-class body — detected positionally (a `new
... ( ... ) {`-shaped region enclosing the occurrence whose body is not
any declared type's span), keeping every non-anonymous shape's javac-correct
hit. RED cell: the item's fixture flips the same-CU rung's HIT to the
abstention (adapter-level channel); the no-anonymous-body control keeps
its hit.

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

**B9 (item 20) — declaration-offset header reads in the walk.** The two
name-render header readers — `levelInheritedVerdict` (the walk entry) and
`enclosingInheritedScopeType` — read a level's header via
`SourceMetadataScanner.typeHeader(file, level)`; a local class's
`$`-ordinal render can collide with a literal-`$` top-level name and the
name-based read picks the WRONG declaration's header (clearing or
fabricating a deeper hierarchy). Fix: locate the level's declaration
POSITIONALLY (the unique declaration whose `typeContaining` renders the
level; ambiguous/missing ⇒ abstain, fail-closed) and read via
`headerAtDeclaration` — the round-4 discipline applied to the remaining
readers. RED cell: a literal-`$` collision fixture (the R351-15 family
generalized to the header read) pins the abstention where the pre-fix
tree reads the wrong header.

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
unchanged (the fixture's method body was never the observable).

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
paren-shielded `implements` in an annotation argument); A7's cross-file
qualified-entry legality baseline; B6's anonymous-body binding receipt
(javap or source-shape probe — the inherited member wins over the
top-level namesake); B5/B8's Java-25 compact-unit probes (pinned Temurin
25.0.5.1+2). Boundary-condition discipline (AGENTS): every new
index/substring arithmetic is probed for empty, single-char,
prefix/suffix-overlap, and exact-boundary lengths — most notably the A6
malformed-permits scan (`permits{`, `permits {`, `permits.`, `permits;`,
`permitsX`, keyword-at-header-end) and the A4 slice caps.

## 5. Gates

`make adapter-test` (zero failures), `make java-lint` (zero findings),
`make adapter-coverage` (85% floor) — the helios08 trio, JDKs pinned via
the bootstrap scripts. Gates after every item; the full trio before the
push.

## 6. LOC budget and the split trigger

Estimate: ~15 new/edited cells (~60 lines each ≈ 900) + production
~450 + plan ~150 ⇒ ~1.5k LOC — under the ~2k hard threshold. TRIGGER: if
the cumulative diff projects past ~1.8k lines at any item boundary, STOP
and propose the stacked split to the owner (sealed-permits matrix PR,
then the lexical/compact PR) per the #280 lesson. Never split mid-review-loop.

## 7. Risks / confidence

- A1's name-matched sweep over-approximates the inferred set — safe
  direction, receipted; the alternative (full resolution per candidate)
  risks recursion into the guard set for marginal precision.
- A8's identity resolution runs inside the cyclic guard — the in-progress
  guard set must be threaded to prevent infinite recursion on genuinely
  cyclic inputs; fail-closed on any abstaining edge.
- B6's anonymous-body detection is positional text analysis; every
  non-anonymous control shape keeps its javac-correct verdict (the
  sibling sweep is the review's focus).
- Confidence: ~85% pre-review; re-scored each adversarial round.
