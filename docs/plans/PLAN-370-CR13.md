# PLAN-370-CR13 — Six open findings: the four new threads (5021480168 /
# 5021480179 / 5021480202 / 5021480220) plus the two in-thread follow-ups
# (5018927789 on 5005645123, 5018904416 on 5009133096)

Per the standing loop: both fields restated verbatim as the spec of
record (the new threads are single-field; the follow-ups are bot
replies whose operative sentences are quoted), sibling sweeps, probes,
coverage map. Every finding is verified against the current tree
(including the CR12 k405 commits, unpushed at triage time) BEFORE
acting. Sequencing: CR12 (k405) pushes FIRST (thread 5010699464 is
waiting on a pushed hash); CR13 lands as its own batch/push so the
bot's verification pass on 5010699464 is not delayed by the heavy lift.

## R1 — 5021480202 (MintArbitrationInterfaces, enclosingMemberTypeName): outermost-first walk

**Issue (verbatim):** "`enclosingMemberTypeName` searches the holder's
`$`-chain from the outermost level inward. For nested holders with
same-named member interfaces at two levels, it can return the outer
interface, not the innermost one that JLS 6.4.1 selects. ... Walk the
chain from the innermost enclosing level outward and return the first
match."
**Verified valid.** MintArbitrationInterfaces.java:286-300 walks
`indexOf('$')` → outermost-first; JLS 6.4.1 shadowing selects the
INNERMOST enclosing declaration. The bot's example: holder
`demo.Outer$Middle$Host` implements `Markers`, both `Outer$Markers`
(no `Inject`) and `Outer$Middle$Markers` (declares `@interface
Inject`) exist → outer selected → no veto → false admit.

**Fix:** `indexOf` → `lastIndexOf` walk (the bot's diff, verified
equivalent to the InheritedMemberNames walk shape). The
`enclosingMemberTypeName` javadoc ALREADY claims "innermost-1 level
outward" (MintArbitrationInterfaces.java:279-280) — a PRE-EXISTING
stale claim this fix makes true; noted in the R1 commit message so
the bot's prose/code disagreement on the pre-fix hash is receipted.
**Sibling sweep:** (1) InheritedMemberNames.inheritedMemberTypeNames — already
innermost-first (`lastIndexOf`, verified). (2) The CR12
ownerChainSuperinterfaceMemberTypeBinds walk — innermost-first
(`lastIndexOf`), AND per-level consults are an OR of independent
veto checks, no shadowing semantics — correct as-is. (3) Wildcard-
BindingUniverse / TextLayer18 walks — out of pattern (receiver sites,
not member-shadow resolution; TextLayer18 normalizes both sides).
**Cell:** k406 — the two-level namesake shape above → DECLINE; control:
the `Outer$Host` holder with only `Outer$Markers` (no Inject) → ADMIT
(the bot's own unchanged-result case). **Probes:** RED run must mint
pre-fix (1 fact where 0 expected); depth boundary (three levels);
spelling declared at BOTH the innermost and top level (k402 already
pins top-level fallback ordering — regression guard).

## R2 — 5021480220 (k402 fixture): escaped annotation spellings

**Issue (verbatim):** "These four double-escaped spellings write
literal Unicode escapes into `Outer402.java`. The file-wide
Unicode-escape guard can then decline wildcard admission before
enclosing-interface resolution matters. The zero-count assertion still
passes if the resolver selects the wrong interface. Replace all four
`\\u0040` spellings with `@`."
**Verified valid.** FrameworkEntrypointFactsTest.java:21615-21624
writes `\\u0040` (a literal backslash-u-0040 sequence into the fixture
source); MintArbitrationImportGuards.unicodeEscapePresent declines the
whole wildcard path for such a file — the k402 zero-count can pass
through the escape guard, not through the enclosing-member resolution
it was written to pin.

**Fix:** four `\\u0040` → `@` in the k402 fixture. **Probes:** the cell
must still pass (expected 0, observed 0) for the RIGHT reason —
justified by conjunct analysis (plan-review finding 5): for the k402
shape NO other conjunct declines it — (b) is same-CU TOP-LEVEL only,
(a) `inheritedMemberTypeNames` collects members of enclosing levels
and their superclasses (not sibling nested types — `Inject` lives in
`Outer402$Markers`), (d)/(e)/(g) don't fire, and the escape guard is
the FINAL conjunct (MintArbitration.java:408-411) — so post-fix the
zero-count can only arrive through the enclosing-resolution path. As
cheapest insurance (k402's own history is vacuous passing), the probe
runs once with the resolution scratch-disabled (not committed):
expected 1 fact. **Sibling sweep (scoped to the k366-k405 range):**
every wildcard fixture in that range re-scanned for double-escaped
spellings — only k402 carries them (the deliberate escape-guard cells
at :19847/:19887/:19929 pre-date the range and stay; k400's
`\uD801\uDC00` surrogate spellings are INTENTIONAL — receipt).
**Fixture discipline:** the 5021377776 learning (raw `@` in non-escape
fixtures) becomes the standing rule; k405 already complies.

## R3 — 5018927789 (reply on 5005645123, k400 fixture): char-truncation discriminator

**Issue (verbatim):** "The code-point implementation is in place, but
k400 would also pass with a `char`-based identifier-part loop. That
loop would truncate the body at `.A`, which does not trigger the
`.Inject` veto. Please use a field and continued import named
`Inject𐐀` for the regression. A `char`-based loop would truncate that
body at `.Inject` and incorrectly veto the wildcard admission."
**Verified valid.** k400 (test 21336-21364) uses field `A\uD801\uDC00`
in `x.Inject` — a char-based truncation at the surrogate pair yields
`.A`, which the relevance matcher does not match against `Inject`; the
cell passes under both implementations (pins nothing about the
code-point loop).

**Fix:** rename the holder field to `Inject\uD801\uDC00` and the
continued import to `import static x.Inject.\nInject\uD801\uDC00;`.
Under a char-based loop the truncated body ends `.Inject` → the
import-relevance veto fires → the admit becomes a decline → the cell
FAILS; under the code-point implementation it passes. **Probes:** RED
simulation: a scratch char-based variant of
appendIdentifierCodePoints run locally (not committed) must false-veto
the new fixture — proving the cell discriminates; the committed tree
must pass. **Sibling sweep:** k384 (the other supplementary-identifier
cell) checked for the same vacuity — its shape (which pins what) is
re-verified; any sibling using a non-marker-prefixed member name gets
the same rename treatment or a receipt.

## R4 — 5018904416 (reply on 5009133096): non-static member classes via type-on-demand + prose

**Issue (verbatim):** "At Line 99 of `MintArbitrationSuppliers.java`,
the ordinary-import path uses a check that excludes non-static member
classes. For example, `public class Inject {}` inside `p.Holder` is
accessible through `import p.Holder.*;`. With `import jakarta.inject.*;`,
an `@Inject` use is ambiguous, but this check can still admit it.
k399 uses an implicitly static member annotation, so it does not cover
that case. Also, JLS §7.5.2 permits a type-on-demand import to name a
class. The import itself is not malformed. The comments at Line 84 of
`MintArbitrationSuppliers.java` and Line 21255 of
`FrameworkEntrypointFactsTest.java` should reflect that. Please cover
the non-static member case and an inaccessible-member control, while
preserving the static-import behavior and holder-owned hiding rule."

**Empirically verified by javac probe (Temurin 17.0.21.1, this
session):** (P1) `import p.Holder.*;` naming a class with `public
class Inject {}` member COMPILES — the import is legal (JLS 7.5.2
`PackageOrTypeName`); (P2) adding `import jakarta.inject.*;` makes
`@Inject` AMBIGUOUS — compile error, the decline class; (P3) a
package-private member class is NOT supplied cross-package — compile
error, the inaccessible control.

**Fix (plan-review finding 3, spec exact):** the type-on-demand-naming-
a-type arm of `competingWildcardSupplierPresent`
(MintArbitrationSuppliers.java:94-110) keeps `holderMemberTypeCanBind`'s
STRUCTURE VERBATIM — the declaring-file scan (nested/secondary
holders), the duplicate-match fail-closed (Holders:78-80), the
own-member HIDING finality (:119-121), the inherited arms (:128-135),
and `superclassUnknownToScan` (:125-127) all survive — with ONLY the
member predicate swapped: `staticImportableMemberType` →
accessibility-only (`enclosingTypeIsInterface || public ||
(samePackage && !private)`; all staticness/kind checks dropped).
The STATIC-on-demand arm (`import static p.Holder.*;`, JLS 7.5.4)
KEEPS `holderMemberTypeCanBind`/staticImportableMemberType (static-
only) — the bot's "preserve the static-import behavior" — and the
holder-owned HIDING rule survives by construction (structure
verbatim). Inherited-arm behavior for the type-on-demand arm is
unchanged by construction (arms kept); **P4 probe still runs** (javac:
`import p.Holder.*;` supplying a member type Holder inherits from its
superclass) to pin the semantics empirically. **Cells:** k407 —
`p.Holder { public class Inject {} }` + `import p.Holder.*;` +
`import jakarta.inject.*;` → DECLINE (P2's probe as a fixture);
control in the same cell: `p.Holder2 { class Inject {} }` (package-
private) via `import p.Holder2.*;` → ADMIT (P3). **Probes:** P1-P3
javac probes above (already run, receipts in this plan) + P4; RED run
of k407 pre-fix. **Prose:** the "MALFORMED import" claims at
Suppliers:83-88 and test 21252-21256 corrected (JLS 7.5.2
`PackageOrTypeName` names a type; k399's decline reason is the
AMBIGUITY class, not malformation).

## R5 — 5021480179 ($-in-name superinterface; shared declaring-file helper)

**Issue (verbatim):** "Line 213 compares `typeName` with
`containing.replace('$', '.')`. Take a top-level interface
`foreign.Markers$V1` that declares `@interface Inject`. ... After the
replace it is `foreign.Markers.V1`, so the match fails. ... Compare
both the raw rendering and the normalized rendering. ... Move it into
one shared 'declaring file of a type' helper. Then the `$` rule is
fixed once, and the three lookups cannot drift apart."

**Verified valid.** FOUR sites compare a resolved name against a
`$`-rendered containing with normalization on ONE side only or none
(plan-review finding 1 — the sweep was incomplete at three):
MintArbitrationInterfaces.java:262 (the declaring-file scan),
MintArbitrationHolders.java:77 (holderMemberTypeCanBind),
MintArbitrationHolders.java:266 (typeResolvesInScan), AND
`InheritedSuperclassResolution.selectedTypeFile`
(InheritedSuperclassResolution.java:243-260) — RAW-ONLY equality,
fed by `extendedSuperclass`, whose DOTTED resolved spelling
(`p.Outer.Parent`) never equals the `$`-rendering: the round-11
k404 fix worked around it locally for the superinterface arm and
left the extends arm carrying the identical residual (a nested
superclass's inherited member missed → no veto → false admit — the
k404 bug class, superclass flavor). Other `replace('$','.')` sites
in the tree (AdvisoryFactMentions:105, InactiveWitnessTypes:120-121,
AttestationReverseChainComposition:222, WildcardBindingUniverse:
2550/2676/3157, TextLayer18:187/202, QuartzJobRegistrationScanning:
186) normalize BOTH sides or the same value — out of pattern
(receipts above; WildcardBindingUniverse:2676/3157's `superDotted`
consumption re-verified before quoting).

**Fix (plan-review finding 2, join-aware):** one helper —
`declaringFileOfType(scanner, typeName)` returning the
(file, $-rendered containing) pair — that compares the resolved name
against (a) the RAW rendering and (b) the JOIN-NORMALIZED rendering
(`typeContainingJoins`/`ContainingName`,
SourceMetadataScannerTextLayer16:59-73 — replace only the `$`
positions that are TRUE nesting joins, never the `$`s inside simple
names). A bare raw-or-normalized pair is ambiguous: a top-level type
literally named `foreign.Outer$Markers` renders raw identically to a
nested `foreign.Outer`+member `Markers`, and both can coexist in one
package. All FOUR sites route through the helper (the extends-arm
residual dies with the fourth, decline-direction, safe per AGENTS).
**Cells:** k408 — owner implements `foreign.Markers$V1` (a TOP-LEVEL
interface whose simple name contains a literal `$`) declaring member
`@interface Inject` → DECLINE; control: the nested
`foreign.Outer$Markers` dotted spelling (k404) still resolves —
regression guard; **coexistence probe**: top-level `Outer$Markers`
beside nested `Outer.Markers` in one package — the helper must not
cross-wire them. **Probes:** RED run; boundary: `$`-in-name at the
FIRST character (`$AutoValue_Foo` shape, bot's own example),
`$`-suffix, `$`-only differences between two same-package types.

## R6 — 5021480168 (same-package secondary top-level interface; HEAVY LIFT)

**Issue (verbatim):** "`resolveReferenceType` does not match a
same-package interface declared as a secondary top-level type.
`SourceFile` records only one type per file, so the same-package arm
compares names against each file's primary type only. For this shape,
the lookup returns empty: [`Other.java` declares secondary `interface
Markers { @interface Inject {} }`; same-package `Host implements
Markers`] ... `@Inject` binds to `Markers.Inject`, which the inherited
member type shadows. The owner-side consult at
`MintArbitrationInterfaces.java:185` does not veto when the lookup is
empty. The wildcard admit therefore stands for an annotation that Java
does not bind to `jakarta.inject`. Make the same-package lookup match
top-level types declared in same-package files, not only each file's
primary type. Then an unresolved-spelling veto applies to this shape
as it does to the holder-side case."
**Prompt field (verbatim):** "Update `resolveReferenceType` so
same-package lookup matches top-level types declared in each source
file, including secondary types, rather than checking only each file's
primary type; this must let the owner-side consult detect the
`Markers` interface and apply the unresolved-spelling veto for the
shadowed annotation."

**Verified valid.** TextLayer14:64-70 — the same-package arm filters
`file.simpleTypeName().equals(referenceName)` (primary only). The
clause spelling `Markers` resolves empty; the owner-side consult
(fail-open on unresolvable) skips → false admit.

**Fix design (blast-radius constrained, plan-review finding 4):** the
bot asks to widen the SHARED `resolveReferenceType` — but that
resolver feeds every name-resolution consumer in the tree (the CR1 R2
drift rule; AGENTS "parse vs compile" caution). The tree ALREADY has
a top-level-aware same-package resolver: `samePackageTypeCandidates`
(TextLayer17:256-274, iterates typeDeclarations, excludes enclosed
types) — the (d) conjunct's own machinery. The fix lands ARBITER-
LOCAL: in `oneSuperinterfaceSpellingBinds`, when `resolveReferenceType`
returns empty for an UNQUALIFIED spelling, fall back to
`samePackageTypeCandidates(spelling, holderFile)`; a single hit
becomes the interfaceTypeName, empty stays the existing
fail-closed/fail-open behavior. **HOLDER-SIDE FLIP, receipted and
deliberate:** the plug point (the `interfaceTypeName.isEmpty()`
branch, MintArbitrationInterfaces.java:226-235) serves BOTH consults.
Today a same-package secondary that the shared resolver misses makes
the HOLDER-side consult veto fail-closed; with the fallback resolving
it, a namesake-FREE secondary holder flips that veto→admit — a
precision GAIN (the single-static import demonstrably binds nothing),
decline→admit, receipted here and in the thread reply. The ambiguity
direction per flavor: 2 hits → the fallback yields NO unique
resolution → empty result preserved → holder-side stays fail-closed
veto, owner-side stays skip (both directions safe per AGENTS). The
javac empirical probe (the bot's shape, plus a same-package SECONDARY
with no member as control) runs RED first. The shared-resolver
widening question rides the THREAD REPLY itself as an escalation
receipt (the deviation from the bot's literal "Update
resolveReferenceType" ask, defended under the CR1 R2 drift-rule
precedent; tree-wide widening is S2b/#354-scope policy, tracker
candidate under #302).

**Cells:** k409 — the bot's exact shape (secondary same-package
`Markers` with member `@interface Inject`, `Host implements Markers`,
wildcard import) → DECLINE; control: a secondary same-package
interface with NO namesake member → ADMIT. **Probes:** RED run;
same-package secondary + ANOTHER file with a primary of the same name
(`samePackageTypeCandidates` returns 2 → NO unique resolution →
holder-side stays fail-closed veto, owner-side stays skip — direction
pinned, not vibes); secondary in the REQUESTING file itself (already
covered by sameCompilationUnitTopLevelName — regression guard);
empty-package edge. **Sibling sweep:** every
resolveReferenceType same-package consumer (FragmentLayer:128/152,
FrameworkLayer00:56/131, FrameworkLayer01:63, ConfigurationLayer:52/
92, TextLayer20:38) — each receipted: unchanged behavior (they see
the same empty they saw before; the arbiter-local fallback does not
change resolveReferenceType itself).

## Stale-prose audit (the standing loop's item (d), plan-review
finding 6)

- MintArbitrationInterfaces.java:227-234 — the empty-branch comment
  ("an UNRESOLVABLE direct superinterface … fail-closed") precedes
  the R6 fallback's insertion point; must describe
  fallback-then-fail-closed after the fix.
- MintArbitrationHolders.java:63-68 and :263 ("The same $->.
  normalization as holderMemberTypeCanBind") — stale when the R5
  helper lands.
- MintArbitrationSuppliers.java:38-61 — the
  `competingWildcardSupplierPresent` javadoc's two-flavor bullet list
  omits the type-named arm R4 widens; R4's prose fix covers the
  inline comment and the test javadoc but NOT this javadoc — extend
  it.
- MintArbitrationInterfaces.java:279-280 — the `enclosingMemberTypeName`
  javadoc already claims innermost-first while the code walks
  outermost-first (pre-existing stale claim; R1 makes it true —
  receipted in the R1 commit message).

## Order of implementation

R2 (trivial fixture) → R3 (fixture rename) → R1 (one-line walk +
k406) → R4 (member-check widen + k407 + prose) → R5 (shared helper +
k408) → R6 (arbiter-local fallback + k409, escalation note). Each item
lands RED→GREEN with its own commits; full gates after the batch; one
pre-push review topology over the cumulative diff; one push; paced
replies on all six threads; then `@coderabbitai full review`.

## Coverage map

| Req | Location | Probe | Result |
|---|---|---|---|
| R1 innermost-first walk | MintArbitrationInterfaces.enclosingMemberTypeName | k406 RED→GREEN | pending |
| R1 unchanged for `Outer$Host` | same | k406 control ADMIT | pending |
| R2 raw `@` in k402 | FrameworkEntrypointFactsTest k402 | cell passes w/o escape guard | pending |
| R2 sibling fixtures scanned | grep `\\u0040` | receipts (k400 intentional) | pending |
| R3 `Inject𐐀` discriminator | k400 fixture | char-loop scratch sim false-vetoes; tree passes | pending |
| R4 non-static member supply | MintArbitrationSuppliers type-on-demand arm | k407 RED→GREEN + javac P1-P3 | done (P1-P3 run) |
| R4 inaccessible control | k407 control | ADMIT (P3 probe) | pending |
| R4 static-import + hiding preserved | static arm untouched | full suite regression | pending |
| R4 prose corrected | Suppliers:84, test:21255 | review | pending |
| R5 raw+join-normalized compare, shared helper | declaringFileOfType + FOUR call sites (incl. selectedTypeFile) | k408 RED→GREEN; k404 regression; coexistence probe | pending |
| R6 secondary same-package interface veto | oneSuperinterfaceSpellingBinds fallback | k409 RED→GREEN | pending |
| R6 ambiguity safety | samePackageTypeCandidates 2-hit shape | k409 probe | pending |
| R6 shared-resolver widening decision | receipt rides the thread reply | CR1 R2 drift-rule precedent | pending |

## Revision 2 (2026-12-22, fresh-eyes pre-push pass — supersedes two
## implementation details above; deviations were javac-receipted in the
## CR13 commit message at landing, this note makes them survive the squash)

- **R6 — implemented TREE-WIDE, not arbiter-local.** The committed fix
  widens the SHARED `resolveReferenceType` same-package arm itself
  (`SourceMetadataScannerTextLayer14`: primary-only
  `simpleTypeName` filter → every top-level declaration via
  `typeDeclarations` + `isTopLevelIn`), NOT the planned
  `oneSuperinterfaceSpellingBinds` fallback. The bot's literal ask was
  the tree-wide form; the corpus-validated "zero flips" run and the
  R6 sibling-sweep receipts in this plan therefore describe the
  tree-wide behavior (each same-package consumer —
  FragmentLayer:128/152, FrameworkLayer00:56/131, FrameworkLayer01:63,
  ConfigurationLayer:52/92, TextLayer20:38 — sees the widened arm).
  The CR1 R2 drift-rule receipt still rides the thread reply.
- **R6 follow-up (fresh-eyes finding 1, HIGH — fixed RED-first as
  k410):** the widened arm initially had NO compact-unit skip — a
  compact unit's member interface passed `isTopLevelIn` (the implicit
  class has no `TypeInfo`, so nothing contains the member) and
  resolved by simple name, a fabricated resolution fed to every
  consumer (probe-observed `Optional[Markers410]`; the arbiter's
  owner-side consult masked it downstream because the declaring-file
  identity renders `Holder$Markers410` and never matches — which is
  why k410 pins the RESOLVER seam, not the arbiter outcome). Fix:
  the CR2-4/#266 skip
  (`CompactSourceFileDetection.isCompactUnit`) in the arm — the
  house pattern's 11th site. Secondary flip receipted: the compact
  file's filename-derived implicit name no longer resolves (the
  pre-R6 arm matched `simpleTypeName`) — the P16 direction; both
  pinned by k410's controls (GREEN_k410, cb5fea9a).
- **R4 — the type-on-demand arm ends BEFORE the inherited arms.**
  The committed `memberTypeSuppliableToImport(..., requireStatic)`
  returns false for the `requireStatic=false` flavor before the
  inherited arms and unknown-superclass veto
  (MintArbitrationHolders:142-145): javac probe P4 showed JLS 7.5.2
  supplies nothing a holder merely inherits, so the plan's "inherited
  arms all survive" applies to the STATIC-on-demand flavor only.
  The declaring-file scan, duplicate-match fail-closed, and
  own-member HIDING finality survive verbatim in both flavors.
- **Stale-prose audit misses (fixed in the prose follow-up commit):**
  `MintArbitrationInterfaces` round-7 comment claimed the delegated
  resolver's same-package arm "sees only primary type names" — false
  since the R6 widening; now states the JLS 6.4.1 precedence reason
  that keeps the same-CU lookup first. The
  `DeclaringFileResolution.selectedTypeFile` duplicate-policy receipt
  (first declaring file; over/under-shadow possible on illegal input)
  lost in the extraction from `InheritedSuperclassResolution` is
  restored on the helper.
- **Fresh-eyes pass 2 (the prior session's reviewer, relayed):**
  - MAJOR 1/2 — three stale-prose sites the R6 widening made
    false, fixed in the prose follow-up batch: the k399 assertion
    message ("malformed type-on-demand import" — the decline class
    is AMBIGUITY, not malformation, JLS 7.5.2 legality);
    InheritedSuperclassResolution's same-package justification
    ("sees only each file's FIRST top-level type" — replaced with
    the JLS 6.4.1 precedence argument: the delegated resolver
    checks importedTypes FIRST and cannot encode same-CU /
    same-package precedence); MintArbitrationInterfaces' round-7
    comment (fixed in the first prose commit).
  - MINOR 3 — the "SPIKE (R6, ...)" prefix on the isTopLevelIn
    javadoc dropped ("spike" denotes frozen FLPATH-5000 records).
  - MINOR 4 — the enclosingMemberTypeName declared-only residual
    receipted in its javadoc: a member type an enclosing level
    INHERITS stays in scope at the inner level (JLS 6.3) and is not
    seen — false-ADMIT direction, the PLAN-302 multi-level
    inheritance chain residual class.
  - MINOR 5 — the R6 conjunct-(e) flip receipt: a same-package
    SECONDARY top-level holder that previously hit the
    unresolvedShadows veto (MintArbitration.java:494-496) now
    resolves, and a member-less holder ADMITS — the JLS 6.5.2
    field-form decline→admit flip, JLS-correct on pre-existing
    shapes, covered by the corpus validation (zero unexpected
    flips across the 513-cell suite).
  - NIT 6 — receipted, no change: the R4 type-on-demand loop can
    resolveReferenceType a plain package spelling (lowercase
    early-return) and scan all files for a nonexistent type —
    inert, cosmetic; the scannedPackages pre-filter is an optional
    follow-up.
- **Coverage map:** every "pending" probe above ran green at the CR13
  batch head 761bb346; adapter-test (513 cells, zero failures),
  java-lint, and adapter-coverage (85% floor, "All coverage checks
  have been met") all passed pre-k410; k410 lands with its own gate
  re-run before push.
