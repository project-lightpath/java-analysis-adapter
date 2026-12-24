# PLAN-370-CR14 — Three round-14 findings: the rendering-preserved inherited
# lookup (5026446848), the same-unit dotted superinterface (5026446853), and
# the positional-enclosure guard on the enclosing walk (5026446857)

Per the standing loop: both fields restated verbatim as the spec of record,
sibling sweeps, probes, coverage map. Every finding verified against the
current tree (c461048a) BEFORE acting. All three are false-ADMIT (false
DEFINITE class) — the primary bug class.

## F1 — 5026446848 (InheritedSuperclassResolution:160): use the matched
## rendering for inherited member identities

**Issue (verbatim):** "The new lookup accepts a dotted nested superclass
name, but Line 166 still compares member identities against that dotted
name. The scanner renders those identities with nesting dollars. This can
admit a foreign annotation as a canonical injection marker. Preserve the
matched `DeclaringFileMatch.rendering()` through the inherited-member
lookup. Keep the holder-side name gate and declaration recheck on that
same rendering."
**Prompt field (verbatim):** "Update the inherited-member lookup in
InheritedSuperclassResolution to carry the matched
DeclaringFileMatch.rendering() forward and use that rendering for member
identity comparisons instead of the dotted superclass name. Keep the
holder-side name gate and declaration recheck based on that same
rendering."

**Verified valid — at TWO sites.** (i) The flagged site:
`levelInheritedMemberNames` compares `memberOwner.equals(superTypeName +
"$" + member.name())` where `superTypeName` is the RESOLVED DOTTED
spelling (`p.Outer.Parent`) and `typeContaining` renders `$`-joined
(`p.Outer$Parent$Inject`) — never equal, so no inherited name is
recorded. This is the R5 extraction's unfinished half: the round-11
k404 SUPERCLASS-flavor residual the fresh-eyes R5 finding claimed
"dies with the fourth site" does NOT die — declaringFilesOfType now
MATCHES the dotted spelling, but the member arithmetic still compares
against it. (ii) The SIBLING (sweep finding):
`MintArbitrationHolders.inheritedMemberTypeBindsFromHolder` threads the
same dotted `superTypeName` into `inheritedMemberDeclarationBinds`,
whose `(superTypeName + "$" + simpleName).equals(typeContaining(...))`
fails identically.

**Fix:** both sites route through
`DeclaringFileResolution.declaringFilesOfType(scanner, superTypeName)`,
take the FIRST match (the selectedTypeFile duplicate policy), and use
`.rendering()` for the member-owner comparison — the exact pattern
`oneSuperinterfaceSpellingBinds` and `holderMemberTypeCanBind` already
follow. `superclassUnknownToScan` (isEmpty check only, no member
arithmetic) and `typeResolvesInScan` (isEmpty only) are receipted
out of pattern.

**Cell k411 (shape javac-probed P1b):** package p; top-level `Outer`
declaring `public static class Parent { public @interface Inject {} }`
(the member @interface is implicitly static in 17 — the import binds
it; the FIRST probe draft used a non-static inner Parent and javac
rejected the extends — receipt); `x.Holder extends p.Outer.Parent`
(the resolved superclass spelling is DOTTED — the discriminating
shape; a top-level superclass renders dot-free and never had the
bug); requesting `p.Host` with `import static x.Holder.Inject;` +
`jakarta.inject.*` + `@Inject` → the inherited member annotation type
wins the binding (probed: P1b compiles with NO ambiguity error) →
DECLINE. Pre-fix RED: the fact mints (1 where 0 expected).
**Probes:** RED run; regression: the TOP-LEVEL superclass shape
(k349's class) still declines via the suite; the member-free
nested-superclass control admits.

## F2 — 5026446853 (MintArbitrationInterfaces:227): same-unit
## `Outer.Markers` superinterfaces do not resolve

**Issue (verbatim):** "When `Host implements Outer.Markers` and `Outer`
is declared in the same compilation unit, the owner-side check cannot
resolve the superinterface spelling. The spelling is skipped, so the
wildcard import is admitted... The owner-side check should resolve
`Outer.Markers` to its nested declaration identity, or decline the
wildcard admit when the in-scan interface cannot be resolved. A
lowercase-qualified spelling such as `demo.Outer.Markers` already
returns its raw identity, so the gap is specific to uppercase-initial
dotted spellings."
**Prompt field (verbatim):** "Update the owner-side superinterface
resolution in MintArbitrationInterfaces so same-unit uppercase dotted
names such as Outer.Markers resolve to their nested declaration
identity; if an in-scan interface cannot be resolved, decline the
wildcard admit rather than skipping it. Preserve the existing handling
of lowercase-qualified names."

**Verified valid by trace:** `sameCompilationUnitTopLevelName` returns
empty for ANY dotted spelling (its guard); `resolveReferenceType`
raw-returns only lowercase-initial dotted spellings; the same-package
arm compares simple names; the empty result reaches the owner-side
call with `failClosedOnUnknown=false` → skip → admit. The bot's shape
(class Outer with member @interface Markers { @interface Inject {} },
same-CU Host implements Outer.Markers, wildcard @Inject) admits a
binding Java cannot make.

**Fix (first option — the precision fix, arbiter-local per the drift
rule):** a new helper `sameCompilationUnitNestedName(holderFile,
spelling)` beside the top-level one, consulted at the SAME precedence
point (after the enclosing-member lookup, before the delegated
resolver): for each `typeDeclarations(holderFile)` entry, the
`typeContaining` rendering minus the file's package prefix is
JOIN-NORMALIZED (`typeContainingJoins`) and compared against the
spelling; a match returns the RAW rendering, which feeds
`inheritedMemberDeclarationBinds` (the same member check the
top-level path uses — single-level IMMEDIATE ownership, the house
residual stands for deeper member chains). The shared
`resolveReferenceType` is NOT widened (the uppercase-dotted gap is
its documented behavior; tree-wide widening is the CR1 R2 drift-rule
class, out of the ask).
**HOLDER-SIDE FLIP, receipted:** the shared seam means the
holder-side consult (failClosedOnUnknown=true) previously VETOED
fail-closed on this shape; post-fix it resolves — a member-FREE
same-unit nested interface flips veto→admit (precision gain,
decline→admit, the k386/k385 receipt class).
**Cell k412 (shape javac-probed P2b):** the bot's shape with the
annotation-interface Markers replaced by a PLAIN interface (the
bot's exact `@interface Markers` shape fails compilation on the
implements clause — "does not override annotationType()", probed;
the plain-interface twin isolates the RESOLUTION question): package
demo; `class Outer { interface Markers { @interface Inject {} } }`;
`class Host implements Outer.Markers { @Inject String field; }`;
wildcard import on Host's own file → the inherited member type wins
(probed: P2b compiles with NO ambiguity error) → DECLINE. Pre-fix
RED: the fact mints.
**Probes:** RED run; control — member-free same-unit nested interface
→ ADMIT; the lowercase-qualified `demo.Outer.Markers` shape (k404)
regression; a CROSS-FILE uppercase-dotted spelling stays unresolved
(owner-side skip, holder-side veto — the receipted residual, direction
pinned); javac P2b (legality receipt above).

## F3 — 5026446857 (MintArbitrationInterfaces:289): check positional
## enclosure before using a dollar prefix

**Issue (verbatim):** "A literal `$` can occur in a top-level class
name. For `Outer$Host`, this loop selects the empty `Outer.Markers`.
It never reaches the top-level `Markers`, whose `Inject` is the
inherited annotation. Require `InheritedMemberNames.positionallyEncloses`
before searching a candidate level. Keep the current innermost-first
order for genuine nested owners."
**Prompt field (verbatim):** "Before searching a candidate level
derived from the dollar prefix in `holder`, require
`InheritedMemberNames.positionallyEncloses` to confirm that the
candidate is positionally enclosing; retain the current innermost-first
search order for genuine nested owners."

**Verified valid:** `enclosingMemberTypeName` walks the `$`-chain with
NO positional-enclosure guard — the only unguarded walk of the three
(the InheritedMemberNames walk and the CR12 owner-chain walk both
guard). A top-level class literally named `Outer$Host` yields the
phantom level `Outer`; if `Outer` (a sibling top-level type) declares
an empty member `Markers`, the phantom is selected and short-circuits
(`enclosing.isPresent()` returns the WRONG member check), never
reaching the top-level `Markers` declaring `Inject`.

**Fix:** the walk guards each candidate level with
`InheritedMemberNames.positionallyEncloses(scanner, holderFile,
holder, level)` (the FULL holder as typeName — the same call shape
the owner-chain walk uses); non-enclosing levels continue the
innermost-first walk. The javadoc's residual note is extended: a
literal-`$` simple name never produces a phantom level now (the K147
discipline, one guard for every walk).
**Cell k413:** the bot's exact shape — default package or demo:
`interface Markers { @interface Inject {} }`; `class Outer { interface
Markers {} }` (empty); `class Outer$Host implements Markers { @Inject
Object field; }` — both `Outer$Host` and `Outer` top-level in one
file, wildcard import on the declaring class's own file → DECLINE
(the top-level Markers.Inject is inherited and shadows). Pre-fix RED:
the phantom empty Outer.Markers is selected → no veto → the fact
mints.
**Probes:** RED run; javac P3 (a top-level class named `Outer$Host`
implementing top-level Markers compiles and binds Markers.Inject);
controls — k402/k406 (genuine nested owners) regression; the
`$`-named top-level INTERFACE shape (k408) regression.

## Sibling-sweep register (the standing loop's item (b))

- F1: every selectedTypeFile/declaringFilesOfType consumer —
  levelInheritedMemberNames (FIX), inheritedMemberTypeBindsFromHolder
  (FIX), superclassUnknownToScan (isEmpty only — receipt),
  typeResolvesInScan (isEmpty only — receipt),
  oneSuperinterfaceSpellingBinds (already uses rendering() — the
  pattern followed), holderMemberTypeCanBind (already uses
  rendering()).
- F2: every dotted-spelling resolution site in the arbiter — the
  enclosing-member lookup (SIMPLE spellings only — out of pattern),
  sameCompilationUnitTopLevelName (kept; the new nested helper sits
  beside it), the shared resolveReferenceType (receipted unchanged —
  the drift rule), samePackageTypeCandidates (simple names only).
- F3: every `$`-chain walk — enclosingMemberTypeName (FIX),
  ownerChainSuperinterfaceMemberTypeBinds (guarded, CR12),
  InheritedMemberNames.inheritedMemberTypeNames (guarded),
  wildcardAdmitsConstructorShape (segment arithmetic, not a walk —
  receipt).

## Stale-prose audit (item (d))

- `DeclaringFileResolution.declaringFilesOfType` javadoc claims "the
  extends arm's blanket unknown-superclass veto can now lift when the
  file is in-scan — a precision gain in both directions" — FALSE
  until F1 lands (the member arithmetic broke the lift); the claim
  becomes TRUE with F1 — receipt in the F1 commit message.
- `inheritedMemberTypeBindsFromHolder`'s javadoc cites
  "extendedSuperclass/selectedTypeFile" — now declaringFilesOfType +
  rendering; update.
- `enclosingMemberTypeName`'s javadoc residual note gains the
  positional-enclosure guard statement.
- PLAN-370-CR13 revision 2's "the extends arm's blanket
  unknown-superclass veto can now lift" paragraph — same F1 receipt;
  a CR14 note supersedes it.
- `sameCompilationUnitTopLevelName`'s javadoc ("any position in the
  file — the SECONDARY top-level interface") stays true; the new
  nested helper's javadoc states the single-level immediate-ownership
  residual.

## Order of implementation

F1 → F3 → F2 (F1 is the simplest mechanical fix; F3 is a two-line
guard; F2 adds a helper). Each lands RED → GREEN with its own
commits; full gates after the batch; the pre-push review topology
over the cumulative diff; one push; paced replies on all three
threads; the /ocr-review task runs as the owner's regression gate.

## Coverage map

| Req | Location | Probe | Result |
|---|---|---|---|
| F1 rendering-preserved member identities (InheritedSuperclassResolution) | levelInheritedMemberNames | k411 RED→GREEN | done — RED `expected: <0> but was: <1>`; GREEN at 43bb7436 |
| F1 sibling (MintArbitrationHolders) | inheritedMemberTypeBindsFromHolder | k411 + suite | done — same cell green |
| F1 top-level-superclass regression | suite (k349 class) | full adapter-test | done — k349 green |
| F1 javac legality | scratch javac P1b | DONE — compiles, inherited type wins (inner-Class draft rejected, receipt) | done |
| F2 same-unit dotted nested resolution | sameCompilationUnitNestedName + oneSuperinterfaceSpellingBinds | k412 RED→GREEN | done — RED minted; GREEN after the join-order fix (normalize BEFORE prefix-strip, probe-observed) |
| F2 member-free control ADMITs | k412 control | same cell | done — Host412b count 1 |
| F2 lowercase-qualified regression | k404 | suite | done — green |
| F2 holder-side flip receipted | plan + thread reply | k386/k385 receipt class | fact-cited |
| F2 javac legality | scratch javac P2b | DONE — plain-interface twin compiles, inherited wins (@interface-Markers draft fails on annotationType(), receipt) | done |
| F2 same-CU literal-$ coexistence probe | join normalization | scratch run | done — the dotted spelling resolves to the NESTED declaration (joins=[10]); the literal-$ declaration's rendering matches only a non-dotted spelling, which the helper early-empties to the pre-existing arms — no cross-wiring (probe-observed, scratch deleted) |
| F3 positional-enclosure guard | enclosingMemberTypeName | k413 RED→GREEN | done — RED minted; GREEN at 43bb7436 |
| F3 genuine-nesting regression | k402/k406 | suite | done — green |
| F3 $-named interface regression | k408 | suite | done — green |
| F3 javac legality | scratch javac P3 | DONE — top-level Outer$Host compiles, inherited wins | done |

## OCR regression pass (2026-12-23, run 473567a4 on c09849fb..43a77858; 23 files, 5 findings)

- **MEDIUM (bug) — FIXED:** the CR14 `inheritedMemberTypeBindsFromHolder`
  restructure took `matches.get(0)` without the duplicate-match
  fail-closed guard its sibling `holderMemberTypeCanBind` carries —
  on illegal duplicate-declaration input a first-match take could
  skip a bindable member in the second file and false-ADMIT. The
  method now mirrors the sibling's `size() > 1 → true` veto
  (decline-direction on illegal input; the method restructured out
  of the flatMap chain to express it).
- **LOW (maintainability) — FIXED:** the `staticImportableMemberType`
  wrapper (requireStatic=true shorthand) had zero callers since the
  R4 refactor — deleted, its boundary-shape receipt javadoc merged
  onto the live `memberTypeSuppliableToImport`; the broken
  `{@link #staticImportableMemberType}` references in
  MintArbitrationHolders corrected to the live predicate.
- **LOW (style) — FIXED:** double blank line at the former
  selectedTypeFile removal site collapsed.
- **LOW (performance) — RECEIPTED, no change:** eager
  `wildcardResourceAdmitted` at both mint sites runs the six-conjunct
  matrix even when a canonical @Resource is present (the OR's right
  operand irrelevant). The file-scoped memo makes repeats cheap;
  a `!canonical` guard is a behavior-preserving optional follow-up —
  the CR3 "computed for the Resource marker itself" contract prose
  must be re-audited before touching it.
- **LOW (performance) — RECEIPTED, no change:**
  `declaringFilesOfType` scans all files with no early exit; its
  first-match consumers (`selectedTypeFile`, the level walk) could
  short-circuit. Pre-existing since the R5 extraction (not a CR14
  regression); the duplicate-policy consumers need the full scan; a
  first-match variant is an optional follow-up.

## Revision 5 (2026-12-23) — the independent neutral-charter pass (run 7aec4baa, 4 findings, all low)

The leading-background confirming pass (62756cd4) returned 0; the
neutral-charter pass peeled 4 more at falling severity — the
convergence pattern, not a contradiction. All four are NEW findings,
full treatment:

- **N-A (maintainability — FIX):** the match predicate is duplicated
  verbatim between firstDeclaringFileOfType and declaringFilesOfType
  — the class's own "the four lookups cannot drift apart" contract
  is unenforced between these two. Fix: one private
  matchInFile(scanner, candidate, type, typeName) helper returning
  Optional<DeclaringFileMatch>, both loops over it (the short-circuit
  keeps its early return; the full scan keeps collecting).
- **N-B (maintainability/duplicate policy — FIX):**
  publicTopLevelNamesakePresent RETURNS on the FIRST same-named
  top-level type in a file — on illegal duplicate per-file namesakes
  the first's non-publicness suppresses a public second → false
  "no supplier" → false ADMIT, against the family standard (veto
  fail-closed on duplicates). Fix: seenNamesake → return true.
  SIBLING SWEEP (item (b)): ownMemberBindOutcome has the same
  first-match-return shape (a duplicate own member's second
  bindability is missed — illegal input, but the family standard is
  fail-closed): the duplicate-own case returns BINDS (veto).
  inheritedMemberDeclarationBinds scans-all-then-ORs (no early exit
  on non-match) — safe, receipted.
- **N-C (style — FIX):** col-0/mis-indented javadoc blocks across the
  MintArbitration* files (paste artifacts from the PMD-forced
  extractions) — mechanical reindent, behavior-identical.
- **N-D (documentation — FIX):** DeclaringFileResolution's class
  javadoc claims "behavior identical" for the extraction while the
  predicate gained the joinNormalized arm (a stated precision change
  in the same class's method javadoc) — reword the class header to
  state both facts (placement move identical; predicate extended
  per thread 5021480179).

Cells: N-B is decline-direction on illegal input only (a duplicate
per-file namesake fixture pins the veto — k416, shaped like k415's
illegal-input family); N-A/N-C/N-D are behavior-identical (no cells,
the full suite is the guard). Gates serial at the new HEAD; push;
re-run the neutral-charter pass — the exit criterion is now TWO
consecutive neutral passes at zero, given the leading-background pass
under-reported.

## Revision 11 (2026-12-23, rev 2 post adversarial review + empirical RED) — the round-16 findings

Per the coderabbit-review-loop skill: both fields restated verbatim,
sibling sweeps, probes, coverage map. All four verified against HEAD;
adversarial plan review (session ses_d5c9fb3e9ffe4UuuLhfGn36lBA)
dispositioned; empirical RED runs establish the cell states:

| Cell | Pre-fix state | Verdict |
|---|---|---|
| k424 | PASSES (no mint) | F1 REFUTED end-to-end — pinned |
| k425 | RED (false ADMIT) | F2 VALID |
| k426 | RED (false ADMIT) | F3 VALID |
| k427 | RED (false ADMIT) | F4 VALID |

### F1 — 5033862008 (InjectionMemberScanning): $-in-name constructor bypass — REFUTED BY PROBE

**Issue (verbatim):** "The constructor guard finds the owner's
simple name by splitting the binary owner at the last `$` or `.`.
For a nested class named `A$B`, the owner `p.Host$A$B` yields `B`,
not `A$B`. The guard therefore does not match the constructor named
`A$B`... The member reaches the wildcard arbiter. If the arbiter
admits the wildcard-only `@Inject`, the constructor becomes a
`method` injection point."

**Refutation (empirical):** the claimed path is UNREACHABLE.
`SourceMetadataScanner.methods` never emits ANY method whose name
contains `$` — the `A$B` constructor never becomes a method row,
never reaches the shape guard or the arbiter, and mints NO fact of
any type. Probed twice (wildcard-only AND declared-annotation
variants; both zero facts; a legal METHOD named `A$B` in an
unrelated class is equally invisible — confirming extraction
blindness, not constructor identification). The guard's raw
`Math.max(lastIndexOf('$'), lastIndexOf('.'))` split at
`wildcardAdmitsConstructorShape` (InjectionMemberScanning.java:53-60)
does mis-segment TEXTUALLY, but through the method-scan path the
mis-segmentation is dead code for this shape.

**Disposition:** pin the no-mint as the k424 regression cell
(control: the genuine `genuine` method in the same `$`-named class
keeps its admit — the class's members ARE scanned); reply on the
thread with the probe receipt.

**Exposed residual (receipted, NOT fixed here — S2b/#302 per
DD-001):** the extraction blindness itself is a false-NEGATIVE
(a legal method named `A$B` is invisible — the SAFE direction per
AGENTS, but the "incomplete scans must be visible" class). The
principled fix is mirror-primary member extraction (javac's parser
handles `$` natively) — the S2b DD-001 vehicle. Fixing extraction
HERE would SURFACE `$`-name constructors to the mint sites and
make the guard's mis-segmentation reachable, coupling extraction
+ guard + every sibling into one mid-review change — exactly the
PR-granularity spiral AGENTS forbids.

**Sibling sweep (complete, per the adversarial review):**
- `wildcardAdmitsConstructorShape` (InjectionMemberScanning:57-59)
  — the raw split; UNREACHABLE for `$`-name shapes via method
  extraction (receipt above). The javadoc receipt at :42-44
  ("a `$`-in-name simple name mis-segments... tracker #302")
  stays TRUE and gains the reachability note.
- `WildcardBindingUniverse.java:2729-2734` (`superSimpleName`),
  `:2891-2893`, `:3599-3603`, `:4477-4480` — the same raw-split
  class over `declaredName()`. UNLIKE the method path, TYPE
  extraction handles `$` (typeDeclarations captures `A$B`), so
  these sites are potentially REACHABLE (sealed-permits lane).
  Error direction at each site (probed against
  everyNamingSiblingAdmits:2744-2786, NOT dispositioned by
  inspection): a mis-segmented simple name (`A$B` → `B`) makes a
  LEGAL namer of the `$`-named sealed declaration miss
  siblingNamingKind → `naming == NONE` → `continue` — the sibling
  SILENTLY ESCAPES the sweep, and everyNamingSiblingAdmits can
  return true past a non-admitting namer — the FAIL-OPEN (false
  ADMIT) direction, NOT the safe one. Manifestations gated on the
  exotic shape (a sealed declaration itself named with `$`), all
  four sites PRE-EXISTING (not in this PR's diff), and the lane
  carries the registered #264 receipts — but the direction means
  S2b's mirror-primary fix MUST probe this class before landing,
  not assume decline-safety. Receipted to S2b: the same fix
  (join-aware declared simple name) applies, and the S2b consult
  layer already touches this file. Explicitly NOT fixed in this
  PR: mid-review scope, S2b is the DD-001 vehicle.
- `WildcardBindingUniverse.java:2734, 2894, 3604` —
  `declaredName().replace('$', '.')` raw constructions (the F4
  pattern class in another file) — same S2b receipt.
- `enclosingMemberTypeName`, `ownerChainSuperinterfaceMemberTypeBinds`,
  `InheritedMemberNames` walk — positionallyEncloses-guarded
  (receipted in rev 8/9).

### F2 — 5033862028 (MintArbitrationImportGuards): second import keyword joins the body — VALID (RED confirmed)

**Issue (verbatim):** "A missing semicolon between two imports on
one line bypasses the veto: `import static x.Outer.Inject import
java.util.List;` — `UNTERMINATED_IMPORT_LINE` captures
`x.Outer.Inject import java.util.List` as one body. The next
character is `;`, so `unterminatedBodyOf` returns `null`. The
terminated pass sees a body that ends in `.List`, so it does not
veto either."

**Prompt field (verbatim):** "End the captured body before a
following `import` keyword. The guard then checks `x.Outer.Inject`
and vetoes. Terminated imports keep their current result."

**Fix:** the regex body gains a lazy quantifier with a possessive
lookahead stopping before a following `import` keyword:
`([^\r\n;]*?[^\s;])(?=[\t\f ]*+(?:[;\r\n]|\z)|\s++import\s)`.
Adversarial review confirmed: no exponential backtracking (the
lookahead alternatives are possessive; body and terminator classes
are disjoint); legal shapes trace safe (single-line terminated,
cross-line `;`, CR-only lines, `myimport`-prefix cannot mis-fire
because `\s++import\s` requires whitespace after the keyword; the
pass runs on literalMaskedSource so comment/string `import`
occurrences are moot).

**MANDATORY timing probe (AGENTS regex gate — no disposition by
inspection):** adversarial single-line rejected shape —
`import a` + (space-run + `a`)*n + `;` at large n (masked literals
also become space runs). Lazy expansion fires the lookahead at
every position; measure the rejected-match time and confirm it
scales linearly, not quadratically. Run before committing.

**Boundary probes:** body ` y` mid-line tail (`import x.myimport
y;` — must stay one body, no keyword split); bare `import ;` (no
match, same as today); EOF-after-`import` (`import a.B import` —
body `a.B import` via `\z`); two terminated imports on one line
(first match unchanged); the k376/k397/k421 regressions.

**Stale prose:** the matcher javadoc (MintArbitrationImportGuards
:119-126) and the pass javadoc (:131-156) describe the greedy
capture — rewrite for the lazy/lookahead stop rule.

**Cell k425:** RED confirmed (false ADMIT pre-fix). Post-fix
DECLINE. Control: the well-formed twin (both imports terminated)
— its relevant static import is captured and vetoes (DECLINE,
not admit — the control pins that the veto FIRES, not that
admission stands).

### F3 — 5033862040 (MintArbitrationImportGuards): keyword joins the dangling-dot body — VALID (RED confirmed)

**Issue (verbatim):** "A relevant import with a trailing dot and
no semicolon bypasses the veto: `import x.Inject.` newline
`import jakarta.inject.*;` — The identifier branch appends the
next `import` keyword because the body ends in `.`. The join stops
at `jakarta` and returns `x.Inject.import`."

**Fix:** after the dot-continuation, the join compares the FULL
next token (up to whitespace) against `import` — EXACT match only
(`importable` is a legal identifier segment and MUST continue the
join); on match, the join stops and returns the body (trailing-dot
strip then yields `x.Inject` → veto).

**Boundary probes:** prefix overlap `importable.Foo` (the join
continues — exact-token comparison); EOF immediately after the
keyword (`import x.Inject.` \n `import` — the word check at
end-of-source still fires); keyword mid-name
(`import x.Inject.import.Foo;` — non-compiling, fix returns the
body → veto, decline-direction, receipted); the k376 `REGION;`
legal continuation (join consumes `REGION`, reaches `;`,
terminated); k397 star branch untouched.

**Stale prose:** the join-stop javadocs (MintArbitrationImportGuards
:149-155 and :183-192) gain the keyword-stop rule; the :183-192
"COMPLETE segment" claim stays true; the :149-155 class-level claim
becomes incomplete without the keyword case.

**Cell k426:** RED confirmed. Post-fix DECLINE; control (the k376
`REGION;` shape) keeps the admit.

### F4 — 5033862046 (MintArbitrationSameUnit): $ cross-wire in the lexical walk — VALID (RED confirmed; fix spec CORRECTED per adversarial review)

**Issue (verbatim):** "A literal `$` is legal in an identifier.
`Outer$Markers` is not the qualified name `Outer.Markers`. This
same-unit case selects the wrong interface... The lexical walk
reaches `demo.Container`. It constructs `demo.Container$Outer$Markers`.
That raw string matches the literal-dollar declaration."

**Fix spec (rev 2 — the rev-1 spec was internally contradictory
and would have REINTRODUCED the bug; corrected per the adversarial
review):** the raw `$`-string comparison drops out of the walk
ENTIRELY. The walk compares the JOIN-NORMALIZED candidate
rendering (`DeclaringFileResolution.joinNormalized(rendering,
typeContainingJoins(...))` — only TRUE nesting-join positions
convert) against the DOTTED expected (`level + "." + spelling`) —
the exact shape `topLevelRelativeMatch` (:152-171) and
`DeclaringFileResolution.matchInFile` (:79-91) already follow.
There is NO raw arm: `expected` was a raw `$`-string by
construction, so raw equality IS the cross-wire. The
`qualifierRendering` site (:116) gets the same treatment (dotted
`level + "." + firstQualifier`, join-normalized compare);
`firstQualifier` itself can contain `$` when the source says
`implements Outer$Foo.Bar` — the dotted form carries it through
unchanged. Two implementation invariants: (i) NO prefix-strip in
the WALK arm — `level` already carries the package, the walk-arm
expected is the full dotted name as-is (prefix-stripping is the
TOP-LEVEL arm's own step, on the CANDIDATE, per
topLevelRelativeMatch:164-165); (ii) a join-normalized match
RETURNS THE RAW RENDERING (the topLevelRelativeMatch:167 shape) —
the downstream `inheritedMemberDeclarationBinds`
(MintArbitrationInterfaces:237-238) compares `$`-rendered member
owners; returning the dotted expected silently breaks k412/k422.

**Stale prose:** MintArbitrationSameUnit :56-60 already claims
"JOIN-NORMALIZED ... so a literal-`$` simple name never
cross-wires" — written for the top-level arm, currently FALSE for
the k422 walk in the same method. The fix makes it true; the
:98-102 walk comment gains the join-aware statement.

**Sibling sweep:** both construction sites in the lexical walk
(:116, :117) — fixed; `topLevelRelativeMatch`/`matchInFile` are
the pattern being adopted (no fix); the WildcardBindingUniverse
`replace('$','.')` sites are receipted to S2b (F1's sweep).

**Cell k427:** RED confirmed (the cross-wire ADMIT). Post-fix:
join-normalized compare misses the decoy, the walk falls through
to the top-level match, the true `Outer.Markers` member `Inject`
vetoes — DECLINE. Control: a top-level holder implementing the
same dotted spelling resolves the true top-level `Outer.Markers`
and declines via its member. k422/k412 regressions green.

**Fresh-eyes fold (pre-push review finding 1 → k428):** the first
k427 GREEN built a MIXED expected — raw `$`-rendered level +
dotted spelling (`demo.Container$Host.Outer.Markers`) — while the
candidate is fully dotted. At every `$`-bearing level the match
never fired (over-decline; the top-level fallback ran instead),
and a literal-`$` LEVEL name cross-wired in the mirror direction.
Both prior cells stayed green by fixture accident (k412's holder
is top-level; k422's shadowing qualifier lives at the `$`-free
level `demo.Container`). Fix: the LEVEL is join-normalized too
(its own rendering + joins, from the declarations pass); an
unresolved level skips fail-closed. Cell k428 (the missing probe):
a NESTED holder implementing its OWN member `Outer.Markers` at
the walk's first `$`-bearing level — primary DECLINE (RED
confirmed against the mixed-form GREEN), control: the in-scope
member-free namesake shadows the top-level member-bearing one —
ADMIT (the k422 lexical rule at a `$`-bearing level, no
fall-through).

## Revision 11 deferral flags (2026-12-23, owner direction — pre-empt the bot)

The owner ruled: whatever S2b (#354, the DD-001 vehicle) will
replace with javac is flagged INLINE in this PR as a deliberate
won't-do, so review rounds stop re-raising the textual path's
residuals:

1. **The malformed-import guard family** (UNTERMINATED_IMPORT_LINE,
   the join, the terminated-pass guards — MintArbitrationImportGuards):
   the S2b mirror compile-error check replaces the family (a file
   javac reports as failing compilation declines its wildcard
   admits wholesale); the guards remain as the degradation layer.
   Flagged in the matcher javadoc.
2. **The textual lexical-scope walk**
   (sameCompilationUnitNestedName — MintArbitrationSameUnit): the
   S2b mirror-primary scope consult (javac's own JLS 6.4.1/6.3
   resolution) replaces the walk; the walk remains as the
   degradation layer. Flagged in the class javadoc.
3. **The `$`-name extraction blindness + the shape guard's raw
   split** (InjectionMemberScanning; the F1 refutation residual):
   the S2b mirror-primary member extraction (javac's parsed method
   table — `$`-names native, join-free simple names) replaces both;
   flagged in the k424 cell javadoc and carried in the thread reply
   (the site is outside this diff — the reply is the carrier).
4. **The WildcardBindingUniverse raw-split siblings**: receipted in
   the F1 sweep; the same S2b mirror consult closes them (fail-open
   direction documented — S2b must probe before landing).

## Revision 11 order of implementation (rev 2)

F4 → F2 → F3 (each RED-first, minimal GREEN; the k424 pin needs
no production change). Gates serial after the batch; F2's timing
probe before commit; pre-push fresh-eyes over the cumulative
diff; one push; paced replies on all four threads (F1 refutation
receipt + F2/F3/F4 fixes); `@coderabbitai full review`.

## Revision 11 coverage map (rev 2)

| Req | Location | Probe | Result |
|---|---|---|---|
| F1 no-mint pin | methods() extraction blindness | k424 (passes pre-fix) | pinned |
| F1 genuine-method control | same class, no `$` in name | k424 control | green |
| F2 body stops before `import` | UNTERMINATED_IMPORT_LINE | k425 RED→GREEN | GREEN (commit e00ddee8+) |
| F2 well-formed twin vetoes | terminated twin | k425 control | green |
| F2 rejected-shape timing | adversarial space/ident alternation | timing probe (run) | LINEAR — ratios 2n/n=1.42, 4n/2n=1.30 (quadratic would be ~4.0); space-run variant linear |
| F2 myimport prefix | boundary probe (run) | `import x.myimport y;` one body, no split | confirmed |
| F2 bare `import ;` / two-terminated / cross-line / CR | boundary probes (run) | no unterminated match / first match unchanged / terminated / CR regression | confirmed |
| F2 EOF-after-relevant keyword | boundary probe (run) | `import static x.Outer.Inject import` EOF → body ends `import`, irrelevant | UNCHANGED from pre-fix — receipted (the finding's arms are the mid-line and cross-line forms; the terminated-pass still handles the terminated EOF form identically) |
| F3 keyword stops the join | unterminatedBodyOf | k426 RED→GREEN | GREEN |
| F3 importable continues | boundary probe (run) | join continued to terminated `x.Inject.importable.Foo` | confirmed (exact-token compare) |
| F3 EOF-after-keyword | boundary probe (run) | word check at end-of-source fires | confirmed (veto) |
| F3 mid-name keyword | boundary probe (run) | `import x.Inject.import.Foo;` terminated-irrelevant | UNCHANGED from pre-fix — receipted |
| F3 k376 REGION continuation | k426 control + probe | terminated, admit stands | green |
| F4 join-normalized walk | sameCompilationUnitNestedName | k427 RED→GREEN | GREEN (commit e00ddee8) |
| F4 top-level holder control | dotted spelling at top level | k427 control | green |
| F4 k422/k412 regressions | run with k427 | 3/3 green | green |
| F4 $-bearing level resolution (k428, fresh-eyes finding 1) | the walk's first level | k428 RED→GREEN | RED confirmed, GREEN (6/6 with k427/k422/k412/k423/k424) |
| F4 in-scope member-free shadow at a $-bearing level | k428 control | ADMIT stands (no fall-through) | green |
| k423 message/javadoc alignment (fresh-eyes finding 2) | assertion message | rewritten to the textual-extraction receipt | fixed |
| k424 message precision (fresh-eyes finding 3) | assertion message | "never reaches the injection mint" | fixed |
| k423 method name (re-review finding 1) | renamed to ...CaughtByTextualExtraction | plan-sanctioned rename (the old name asserted the refuted mirror-consult semantics) | fixed |
| P3 arm at a $-bearing level (re-review finding 2) | the walk's EMPTY return | k429 | GREEN at HEAD (1: the owner-side-skip admit, the receipted P3 policy), RED against the mixed-form pre-k428 code (0: the fall-through decline) — discrimination proven both ways |
| fail-closed comment holder-level clause (re-review finding 3) | MintArbitrationSameUnit comment | the positional-guard vs caller-provenance distinction | fixed (the first attempt was clobbered by the RED-probe checkout and receipted falsely — re-applied and verified in-tree; receipt corrected) |
| $-free P3 sibling (delta review finding 2) | the original k422 residual shape | k430 | green (1: the owner-side-skip admit, no fall-through — matching the k422 P3 receipt at the $-free level) |
| duplicate-rendering collapse in dottedByLevel (delta review finding 3) | last-wins map + last-wins expectedRendering | plan receipt | receipted: the same illegal-duplicate class as the top-level arm's receipt (MintArbitrationSameUnit :89-93) — order-independent verdicts, last-wins byte-identical to the pre-k427 loop |

## Revision 13 (2026-12-23) — the OCR round-18 gate pass (18 findings)

The ocr-gate-loop pass over ec4ddca..e673ea64 (85 files, the new
upstream-input-audits rule live in ~/.opencodereview/rule.json).
Classification per the skill:

**Fixed (in-diff):**
- **JFF stranded javadoc** (low/doc): the InjectionSiteContext
  refactor left injectionQualifiers's method javadoc orphaned above
  the record's — the record moves ABOVE the method javadoc so the
  contract binds to the method.
- **k401 fixture roundabout** (low/maint): the
  `.replace(" as AScoped;", "")` construction replaced by the plain
  import line (the OCR's exact ask).
- **WBU headerAtDeclaration stacked javadoc** (low/maint): the two
  blocks merged (the T-5 visibility block absorbs the round-4
  positional-identity block).

**Refuted by probe (in-diff):**
- **TL14 isTopLevelIn vs TL17 typeContaining divergence** (medium/
  bug): the claimed fabricated same-package resolution for a local
  class in an ANONYMOUS body does not reproduce —
  `resolveReferenceType("Markers434")` returns EMPTY and
  `samePackageTypeCandidates` returns [] on the exact shape
  (probed, scratch deleted); the resolver's other filters (the
  local-class rendering, the compact skip) decline it. The
  TEXTUAL divergence between the two top-level predicates is real
  but has no reachable manifestation through the widened arm.

**Re-derived receipts (standing):**
- TL17's dropped `.distinct()` — the k415 family standard
  (duplicates decline fail-closed; the pre-#340 resolvable-on-
  duplicate behavior was the defect k415 fixed).
- WBU switchGroupScopeEnd per-call masking + typeKindOfDeclaration
  triple-call (perf) — the #264-lane receipts.
- PermitsTypeDeclarations `\U` fold edge — the #368 permits lane.
- The `'"'"'` paste artifacts (GenericQualifierMatcher,
  GenericMatcherLaneTest h40k/h40l) — receipted in the cross-slice
  report (PR comment 7974780631, the LOW x6 list).

**Out-of-diff, routed to the owner (cross-slice):**
- PermitsAstIndex NOPOS guard + MemSource URI-unsafe names (medium,
  the #368 lane); the PermitsAstIndexTest pins-nothing escape cell
  (medium/test, #368 lane); CaptureMain --output= validation, the
  MiniFactory/SpringApplication stub items (the #308 lane).

## Revision 12 (2026-12-23) — the round-17 confirming-pass findings (4 threads, all Minor)

The bot's pass on ad0886cf resolved all four round-16 threads (the
replies acked) and filed four new findings. Per the standing loop:
both fields restated verbatim, sibling sweeps (consumer AND producer
arms per the new AGENTS upstream rule), probes, coverage map.

### T1 — 5039303605 (DD-001:105): the roadmap row contradicts the deferral

**Issue (verbatim):** "This row assigns the mirror compilation-error
check to PR `#370`. However, `docs/plans/PLAN-370-CR14.md:558-563`
assigns that check to S2b... Change the vehicle to S2b (`#354`).
Otherwise, this roadmap states a fail-closed guarantee that this PR
does not implement."

**Verified valid** — the DD-001 roadmap table's first row ("Arbiter-
level mirror check | Wildcard admits from compilation-error files
are declined | This PR (#370)") predates the deferral decision; the
deferral flags commit (fe61d9ff) moved the check to S2b without
updating the table. Doc fix: the row's vehicle becomes S2b (#354),
with a one-line revision note (the arbiter-level check was scoped to
S2b at the deferral ruling; the round-16 batch kept the textual
guards as the degradation layer).

### T2 — 5039303628 (JFF:225 / TextLayer16): shadowed member Resource fabricates a default name

**Issue (verbatim):** "The new wildcard path can add
`ResourceDefault:store` for a foreign member annotation named
`Resource`. The canonical pre-check tests the import, but does not
check whether the owner shadows that import... Use the owner-aware
Resource registry check for the canonical decision at both field and
method callers. Preserve qualified canonical Resource annotations
and unshadowed wildcard Resource defaults. As per coding guidelines,
'shadowed Resource adds no default name.'"

**Verified valid by trace:** the enrichment's Resource conjunct ORs
`hasCanonicalResourceAnnotation(file, block)` (import+occurrence,
SHADOW-BLIND, pre-existing) with the shadow-aware per-marker
supplier — but the call sites guard the supplier with
`!canonical &&`, so a canonical-import-present, owner-shadowed
`@Resource` never reaches the supplier and fabricates
`ResourceDefault:`. Pre-PR the member never minted (the registry
rejects the shadowed Resource and Inject had no path); the S2a
wildcard admit makes the enrichment reachable — the false
enrichment is NEWLY REACHABLE, the S2a blast-radius class.

**Fix design (rev 2 — the adversarial review's correction: the
consult must be MARKER-SPECIFIC):** the canonical decision in the
enrichment becomes `AnnotationSurfaceRegistry.surfaceDeclared(
scanner, row(INJECTION_MARKER, "Resource"), file, owner, block)`
(the owner-scoped shadow rejection TextLayer12's
canonicalAnnotationOccurrences carries) behind a thin
`resourceAnnotationDeclared` wrapper — NOT marker-agnostic
`injectionAnnotationDeclared` (it ORs Inject/Autowired/Resource and
would re-fabricate the default for an unshadowed `@Inject` in a
mixed block). Plumbing: `(scanner, owner)` threaded into
`JFF.injectionQualifiers` (its only production callers are the two
mint sites, both holding them); the OR becomes
`ownerAwareCanonical || wildcardResourceAdmitted` (NOT
`canonical && ownerUnshadowed` — that ANDs the wrong things).
Verified preserved: k222 qualified spellings (admitted BEFORE the
shadow tests, TextLayer12:90-91); k230 unshadowed wildcard (the
supplier's six-conjunct matrix carries the member-shadow veto);
ordinary explicit-import unshadowed simples.

**Empirical receipts (the RED run):** the evidence attribute
DISPLAYS `ResourceDefault:X` as `Resource:X` (BoundedFrameworkModel's
displayedQualifiers) — the cell asserts the displayed form. Pre-fix
RED: the primary minted `Resource:store` (the display of the
fabricated default), exactly the bot's trace. Post-fix GREEN: the
primary carries NO Resource family at all; both controls keep
`Resource:<name>` (3/3 with k222/k230).

**Upstream producer sweep (rev 2, probed):** (i)
`JavacFrameworkQualifierTable.mirrorFamilies`'s `Resource:` family
arm mints `Resource:x` for a shadowed member `@Resource(name="x")`
(probed) — but this is TEXTUAL PARITY, not a new fabrication: the
no-mirror fallback (`annotationQualifiers(null, ...)` — the
per-occurrence guard OFF in this path) mints the same family, and
the TEXTUAL `resourceQualifier` (TextLayer11:124-131) has no
canonical filter either. Whether a foreign annotation's
EXPLICIT name-arg should contribute a Resource family at all is a
pre-existing design question on BOTH paths — RECEIPTED to the
tracker (#302/S2b: the qualifier-table canonical filter, the same
mirror-primary treatment), named in the thread reply; NOT changed
here (a one-sided mirror fix would break mirror/textual parity —
the drift rule). (ii) TextLayer19's legacy `injectionQualifiers` —
production-dead, unit-lane only, receipted in its javadoc: receipt
stands, named in the reply.

**Cells:** k432 — the bot's exact shape (Spring bean declaring
member `@interface Resource` + `@Inject @Resource Store store;` +
jakarta.inject.* + jakarta.annotation.Resource import): the point
mintS via the wildcard Inject with NO `ResourceDefault:` qualifier;
controls: (a) the unshadowed wildcard Resource keeps the default;
(b) the qualified canonical spelling keeps the default.

### T3 — 5039303637 (ImportGuards:151 + MintArbitration:91): quadratic whitespace retries

**Issue (verbatim):** "When a wildcard candidate reaches this guard,
a line containing `import`, a long space run, and `;` causes
quadratic matching... Each backtrack of the initial `\s+` makes the
lazy body scan the remaining spaces again... Make both keyword
separators possessive. Apply the same correction to
`LOOSE_TERMINATED_IMPORT`... Keep legal multiline imports accepted."

**Verified valid mechanically — probe MANDATORY (never inspection):**
the round-16 timing probe tested BODY whitespace (identifier runs),
not the KEYWORD-to-terminator space run with NO body chars — the
`\s+` backtracks one char at a time, retrying the lazy body from
each position. Fix (rev 2 — the review's correction: **`\s++`, NOT
`\s*+`** — `\s*+` matches EMPTY, deleting the mandatory whitespace
boundary: `importInject;` would capture body `Inject` and fire the
k421 veto on compiling input): `\s+` → `\s++` at BOTH separators of
UNTERMINATED_IMPORT_LINE (`import\s+` AND the inline
`(?:static\s+)?` — the review's second quadratic arm:
`import static   ;`) and BOTH separators of LOOSE_TERMINATED_IMPORT.
**Sibling sweep (rev 2):** SINGLE_STATIC_IMPORT and
STATIC_ON_DEMAND_IMPORT — LINEAR by trace (every `\s+` backtrack
fails in O(1) against the literal `static`/identifier-start classes,
disjoint from `\s`): receipted. MalformedImportScanning's presence
arm already `import\s++`: receipted. **Probes:** the bot's exact
adversarial shape (`import` + 100k spaces + `;`) timed pre- and
post-fix at BOTH patterns; the LOOSE pattern's FAILING shape
(`import` + 100k spaces + NO semicolon to EOF — its only quadratic
arm, the succeeding shape is linear); the round-16 probe re-run
(linear must hold); legal multiline imports (`import\na.B;`)
admitted; `importInject;` does NOT match (the empty-match
regression guard).

### T4 — 5039303692 (SameUnit:40-42): compact-unit members resolve under a fabricated identity

**Issue (verbatim):** "This helper returns `Markers`, but
`typeContaining` renders its identity as `Compact$Markers`... Resolve
same-unit declarations to their actual rendered identity, including
the implicit owner. Cover the dotted same-unit lookup too. Preserve
ordinary-unit resolution and the cross-file compact-unit exclusions."

**Verified valid — the k410 class resurfacing in the SameUnit
helper:** a compact unit's member interface passes the
`enclosingType == null` top-level test (the implicit class has no
TypeInfo — the exact k410 mechanism), and the helper's
`packageName + "." + spelling` arithmetic fabricates `Markers` while
the member check compares `Compact$Markers$Inject` — never equal →
the foreign member annotation never vetoes → false ADMIT on
javaRelease=25 input.

**Fix design (rev 2 — the review's two corrections):** (i) the
SIMPLE lookup returns the RENDERED identity
(`scanner.typeContaining(holderFile, type.start())` — verified:
`computeContainingName`'s implicit-class branch renders
`file.simpleTypeName() + "$" + memberName`, package omitted, EMPTY
joins recorded as the P16 receipt) instead of the spelling
arithmetic; `sameCompilationUnitTopLevelName` needs the scanner
threaded in. Ordinary-unit behavior is byte-identical (rendering ==
the arithmetic when no implicit owner). (ii) The DOTTED lookup: the
review confirmed `topLevelRelativeMatch` and the walk ALREADY return
raw renderings — the plan's "must use them" was a no-op there. The
REAL dotted gap (the bot's "cover the dotted lookup too"): a compact
unit declaring member `class Outer { interface Markers { @interface
Inject {} } }` with `implements Outer.Markers` is LEGAL Java and
falls through every arm (empty joins never convert `Compact$Outer$
Markers`; the walk's holder level `Compact` is not a dottedByLevel
key — the implicit class has no declaration) → false ADMIT. Fix: in
the declarations pass, when `holderFile.implicitClass()` is present,
the pair's dotted form is computed with the ROOT `$` ADDED to the
join set (a LOCAL normalization for this walk — the P16
shared-contract stays intact; the deviation is receipted in the
walk's javadoc; a member's own literal `$`s stay unconverted
because only the ROOT position joins) and the implicit class is
added as the walk's OUTERMOST level (dotted form
`file.simpleTypeName()`). Edge receipt: a compact file NAME
containing `$` (`Com$pact.java`) — pathological; probed and
receipted.

**Cells:** k433 (java25, the bot's exact SIMPLE compact-unit
fixture) — DECLINE via the member `Inject` veto, beside k410
(javaRelease(25) on the builder, FrameworkEntrypointFactsTest);
k434 (java25, the DOTTED compact-unit shape above) — DECLINE;
controls: the ordinary-unit k412/k422 shapes unchanged; the
cross-file compact exclusion (k225) unchanged. A scratch javac-25
probe confirms the dotted shape's legality before the cell lands.

## Revision 12 coverage map

| Req | Location | Probe | Result |
|---|---|---|---|
| T1 roadmap vehicle corrected | DD-001 table | doc diff | done (23119cef) |
| T2 owner-aware canonical decision | JFF.injectionQualifiers + AnnotationSurfaceRegistry.resourceAnnotationDeclared | k432 RED→GREEN | RED pre-fix (Resource:store minted), GREEN (no Resource family); 3/3 with k222/k230 |
| T2 mirror-args sibling | JavacFrameworkQualifierTable.mirrorFamilies | probed | TEXTUAL PARITY (the fallback and TextLayer11 mint the same family) — receipted to #302/S2b, not fixed one-sided |
| T2 TextLayer19 legacy seam | TextLayer19.injectionQualifiers | javadoc | receipt stands (production-dead, unit-lane) |
| T3 possessive separators | UNTERMINATED_IMPORT_LINE + LOOSE_TERMINATED_IMPORT (both separators each) | timing probe | QUADRATIC pre-fix (29.2s @ 100k; static arm 47.4s) → 3-13ms post-fix; importInject; no match; multiline legal |
| T3 sibling receipts | SINGLE_STATIC/STATIC_ON_DEMAND/MalformedImportScanning | trace | linear / linear / already possessive |
| T4 rendered identity (simple) | sameCompilationUnitTopLevelName | k433 | GREEN 4/4 with k410/k412/k422; e2e non-reachability receipted (#165 gap) |
| T4 dotted compact shape | sameCompilationUnitNestedName | javac analysis | RECEIPTED to S2b (#354) — the P16 empty-joins contract; named in the reply |

## Revision 12 order of implementation

T3 (regex + probe) → T4 (rendered identity) → T2 (owner-aware
enrichment) → T1 (doc). Each RED-first; the F2 timing probe rerun;
gates serial at the new HEAD; one push; paced replies on all four
threads; re-run the OCR gate pass (the outer loop) over the
cumulative diff.

## Revision 10 (2026-12-23) — SUPERSEDED: the k423 mirror-consult design (refuted by probe)

The owner ruled "fix via javac" for the cross-file unicode-escape
blindness (thread 5001512340). The probe (receipt in the k423
cell javadoc and the thread reply) REFUTED the finding's premise:
the textual extraction DOES capture the escape-spelled
same-package sibling — conjunct (d) finds and vetoes it without
any mirror consult. The cell pins the correct behavior; the
mirror-primary GENERALIZATION (the owner's standing "javac all
the way" ruling, issue #302 comment 7996173073, DD-001) rides
S2b (#354). The original design text (the mirror consult at the
arbiter's conjunct (d), flag-gated, decline-only) is preserved in
git history at commit 6015f488's parent and remains the S2b
starting point.

## Revision 9 (2026-12-23) — the post-convergence CodeRabbit triage (4 unresolved threads)

- **T-esc (5001512340):** the cross-file unicode-escape receipt —
  ESCALATION to the owner (the bot's own framing: "the granularity
  of the decline is a policy choice for the owner"); no code change;
  the probe-anchored receipt (comment 5004977686) stands.
- **T-dup (5027153494):** duplicate declaring files first-match —
  ALREADY FIXED at HEAD by GREEN_k415 (463c3983): the level walk
  UNIONS all matches and the superinterface arm VETOES on
  size()>1 — both directions decline. The bot reviewed the pre-fix
  tree at 946e8691. Reply with the hashes; no code change.
- **T-bare (5026561209, Guards:167 — FIX as k421):** an
  unterminated BARE marker import ({@code import Inject} — no
  qualifier, no semicolon) escapes the relevance check:
  endsWith(".Inject") is false for the unqualified body, the
  terminated pass's combined body ends in {@code .*}, and the
  dropped relevant import fails to veto — a false ADMIT on
  non-compiling input (the #353 fail-closed requirement). Fix:
  accept body.equals(simpleName) after normalization and
  trailing-dot strip in unterminatedRelevantImportPresent
  (XInject stays irrelevant — the equals check is exact); the
  legal-continuation null return is untouched. Cell k421: the
  bot's exact shape → DECLINE; control: XInject-shaped body
  stays irrelevant.
- **T-scope (5027411556, Interfaces:423 — FIX as k422):** within a
  nested holder, a dotted same-unit spelling's FIRST QUALIFIER
  resolves in the holder's LEXICAL SCOPE (JLS 6.4.1/6.3): for
  Host inside Container, {@code Outer.Markers} denotes
  Container.Outer.Markers, not the top-level Outer.Markers. The
  sameCompilationUnitNestedName helper matched the top-level
  rendering (empty member set) — the enclosing namesake's Inject
  never vetoed — a false ADMIT on COMPILING input (the heavier
  class). Fix: walk the holder's enclosing $-levels innermost-out
  FIRST; when an enclosing level declares a member type of the
  spelling's first qualifier, the expected rendering is
  level$<spelling with dots as $-joins>; only when no enclosing
  level shadows the qualifier does the top-level suffix match run
  (the existing control preserved). Cell k422: the bot's exact
  shape → DECLINE; control: the top-level-only shape (k412)
  unchanged. Sibling sweep: sameCompilationUnitTopLevelName —
  simple spellings already route through enclosingMemberTypeName
  (round 10, k402) before the top-level arm; resolveReferenceType
  — out of scope (the drift rule); the enclosingMemberTypeName
  walk itself compares type.name() to the SIMPLE spelling only —
  dotted spellings never match there (receipt).

## Revision 7 (2026-12-23) — neutral-charter pass 2e56ab9d at cc160eb8 (3 findings, all low)

- **R7-1 (documentation/perf — FIX by making the claim true):** the
  mint-site comment claimed "a canonical @Resource short-circuits the
  OR without the consult" — but injectionQualifiers evaluates the
  supplier FIRST, so the supplier's canonical pre-check always runs
  and hasCanonicalResourceAnnotation computes twice on
  canonical-present shapes. Fix: swap the OR operands in
  injectionQualifiers (hasCanonical FIRST) — the supplier then runs
  only when canonical is absent, its internal !canonical pre-check
  becomes always-true dead weight, and the lambdas simplify to the
  bare consult. Behavior identical (both operands pure).
- **R7-2 (maintainability — FIX):** collapseDotAdjacentWhitespace
  uses Character.isWhitespace while the family documents the
  thread-4995031244 ASCII-only class — non-ASCII whitespace
  (non-compiling input) would join tokens the ASCII consumers treat
  as terminators. Fix: isAsciiWhitespace (behavior-identical on
  legal input).
- **R7-3 (maintainability — FIX):** the filter/findFirst/isPresent
  chain in inheritedMemberTypeBindsFromHolder → anyMatch.

All three behavior-identical or comment-only; the k418-k420 and
k411-k417 cells are the regression guards; full gates re-run at the
new HEAD before push.

## Revision 6 (2026-12-23) — neutral-charter pass ba73f9bb at 48750a69 (5 findings)

- **R6-1 (low, bug, FALSE-ADMIT — FIX as k418):** whitespace between
  {@code @} and the annotation name is legal Java (JLS 3.11 —
  probed: {@code implements @ Tag Outer.Markers} compiles under
  pinned 17). consumeOneTypeAnnotation starts consuming the
  qualified name at index 1 WITHOUT skipping whitespace, so
  {@code "@ Tag Markers"} strips only the {@code @}+space and
  leaves "Tag Markers" — the spelling resolves to nothing; the
  holder-side consult vetoes fail-closed (safe) but the owner-side
  (failClosedOnUnknown=false) SKIPS — the false-ADMIT direction.
  Fix: consumeAsciiWhitespace between the @ and the qualified name
  (mirroring the name-to-arguments whitespace handling). Cell k418:
  owner implements {@code @ Tag418 Outer.Markers} (spaced) where
  Markers declares the member {@code @interface Inject} — RED
  pre-fix (the fact mints), DECLINE post-fix; control: the compact
  form (k401/k401b) unchanged.
- **R6-2 (low/medium, perf — FIX, the empty-families manifestation
  of the receipted family):** the wildcardResourceAdmitted consult
  (+ its !canonical pre-check) evaluates eagerly at BOTH mint sites
  before injectionQualifiers knows whether the qualifier table is
  non-empty — on the Optional.empty shape the six-conjunct consult
  fires for nothing. Fix: the flag parameter becomes a
  {@code BooleanSupplier} (lazy) — the consult runs only inside the
  enrichment when families are present. CR3 prose re-audit: the
  JFF/MintArbitration guard receipts extended to name the lazy form
  (the per-marker contract unchanged — computed for the Resource
  marker, never the admitting row, whenever the enrichment runs).
- **R6-3 (low, style — FIX):** declaringFilesOfType's
  isPresent/orElseThrow pair → {@code match.ifPresent(matches::add)}
  (the short-circuit caller keeps its isPresent early return).

Sibling sweep: the space-after-@ class — consumeQualifiedName's
segments consume leading whitespace nowhere else (the DOT branch
requires an identifier immediately after; {@code a. b} is legal too!
Check: is {@code foreign.@ Tag Markers} the only new-edge, or does
{@code Outer. Markers} (space after dot, no annotation) also fail?
typeNames produces the spelling; resolveReferenceType handles
whitespace? The fix scope: R6-1's whitespace skip in
consumeOneTypeAnnotation only; the dotted-spelling whitespace is a
separate cell — probe it in the plan review and fix-or-receipt.

## Revision 5 fold (plan review, 2026-12-23; four items)

1. **ownMemberBindOutcome is an explicit FIX** (the revision-5 wording
   was ambiguous): it CHANGES to return BINDS on a duplicate
   own-member namesake (current: first-match decides — a non-bindable
   first returns SEEN_NOT_BINDABLE, FINAL, inherited arm skipped →
   false ADMIT, the same class). Veto context; decline-direction.
2. **N-C scope widened:** MintArbitrationInterfaces.java:3's 2-space
   class javadoc joins the reindent set (ClauseParsing, Suppliers,
   Holders, Interfaces).
3. **N-B stale prose:** publicTopLevelNamesakePresent's javadoc gains
   the illegal-input fail-closed statement (its "vetoing it would
   false-decline a compiling file" claim now carries the duplicate
   exception).
4. **Commit-message receipt:** typeOnDemandSupplierPresent's
   per-candidate early return is NOT a duplicate-policy site
   (distinct files, legal shape).

## Revision 4 — adversarial plan-review fold (2026-12-23; five items)

1. **N1 WITHDRAWN (refuted by trace):** the dot-branch is ALREADY
   code-point-aware (`MintArbitrationClauseParsing.java:93`,
   `codePointAt(index + 1)` — introduced GREEN_10 451ad0a1, moved
   verbatim at 0ecae95c). The OCR run 054041df mis-transcribed the
   existing code; the full ClauseParsing family is supplementary-safe
   (each site swept: the paren/whitespace/`@` comparisons can never
   match surrogates). No fix, no cell — the javac shape probe (k414
   draft) confirmed the shape is legal Java that the CURRENT code
   already strips cleanly. Receipt: refuted findings close as
   not-applicable citing the fact.
2. **k415 wiring specified:** same-package duplicates ABSTAIN upstream
   (`TextLayer14:114 size()>1 → empty`; `samePackageTypeName:145
   size()==1`), so the duplicate never reaches declaringFilesOfType
   through the no-import path. The cell wires resolution through a
   SINGLE-TYPE IMPORT (`import p.Markers415;` — the importedTypes arm
   returns one name regardless of scan duplicates), with the
   member-FREE file deliberately first in files() order; pre-fix the
   first-match take misses the namesake in the second file → ADMIT
   (RED); post-fix the size>1 veto/union → DECLINE.
3. **firstDeclaringFileOfType scope corrected:** after the
   unification, the ONLY switchable consumers are selectedTypeFile's
   two isEmpty callers (`typeResolvesInScan`,
   `superclassUnknownToScan`) — early-exit is behavior-identical
   there. holderMemberTypeCanBind, inheritedMemberTypeBindsFromHolder,
   oneSuperinterfaceSpellingBinds (veto), and levelInheritedMemberNames
   (union) MUST stay on the full scan.
4. **!canonical guard placement + prose scope:** the guard lands at
   the two CALL SITES (InjectionMemberScanning:199/:285 — eager
   argument evaluation), not inside injectionQualifiers (a reorder
   there is a perf no-op); hasCanonicalResourceAnnotation then runs
   twice per site (call site + inside) — cheap, receipted. The CR3
   "computed FOR the Resource marker itself" prose re-audit spans
   FIVE sites (JavacFrameworkQualifierFamilies:176-190,
   MintArbitration:414-426, InjectionMemberScanning:44-56/:185-192/
   :273-276) plus TextLayer16:341-349 — each re-audited.
5. **Receipts added:** (a) "duplicates are illegal input" is not
   strictly true — the raw-or-join-normalized rule can yield 2 matches
   for LEGAL input (literal-`$` top-level `p.A$B` beside nested
   `p.A.B`, both rendering `p.A$B`; the F2 coexistence probe receipts
   the shape) — decline-direction, receipted in the veto/union
   javadocs and the two existing silent veto sites; (b) the
   isCompactUnit reorder makes the (uncached) predicate run once per
   MATCHING DECL rather than once per file — a file with a top-level
   type plus a nested namesake pays it twice; net win, receipted;
   (c) the superclassUnknownToScan domination receipt depends on the
   level-walk union landing (the member name enters the memoized set
   so the inheritedMemberTypeBindsFromHolder veto fires) — ordering
   dependency stated; the union lands in this same batch.

## Revision 3 (2026-12-23) — the retro-fit and the OCR loop continuation

The OCR-batch fixes (0af5d12e) were made WITHOUT this plan-first
discipline — a process defect the owner called out. This revision
retro-fits the (a)-(e) treatment onto them and carries the loop
forward to the zero-findings confirming pass the skill requires.

### Retro-fit of the 0af5d12e batch

- (a) Requirements: the OCR run 473567a4's five finding texts (restated
  in the OCR section above).
- (b) Sibling sweep (completed now — was incomplete at fix time): the
  duplicate-policy register across every declaringFilesOfType/selectedTypeFile
  consumer (table in the PR thread discussion): two VETO sites
  (holderMemberTypeCanBind, inheritedMemberTypeBindsFromHolder), two
  FIRST-MATCH-NO-VETO sites in THIS PR's diff (oneSuperinterfaceSpellingBinds,
  levelInheritedMemberNames — both fixed in this revision), two
  DOMINATED isEmpty sites (typeResolvesInScan, superclassUnknownToScan
  — every consult path reaches a vetoing sibling first; receipted).
- (c) Probes owed and now run: the FULL adapter-test at 0af5d12e (was
  wrongly carried over from 43a77858); the duplicate-shape direction
  pin (k415); the code-point strip cell (k414).
- (d) Stale prose: the superinterface arm's "the FIRST match in
  files() order (the former break-outer order)" comment at
  Interfaces:266 — superseded by the duplicate veto; the
  levelInheritedMemberNames javadoc — states the union-over-shadow
  policy this revision adds.

### The two NEW second-pass findings (run 054041df)

- **N1 (low, bug, FIXED RED-first as k414):** consumeQualifiedName's
  dot-branch uses the CHAR-level isJavaIdentifierPart on the char
  after the dot — a supplementary-plane identifier segment stops the
  consume mid-annotation, stripLeadingTypeAnnotations leaves residue,
  the owner-side consult misses the namesake (false ADMIT; the exact
  class round-6's appendIdentifierCodePoints fixed for the import
  join). Fix: codePointAt in the dot branch. Cell k414: a TYPE_USE
  annotation with a dotted supplementary segment
  ({@code @T.𝕏}) on an implements clause naming an in-scan interface
  declaring the member — javac-probed for legality first.
- **N2 (low, perf, FIXED behavior-identically):** the
  isCompactUnit filter in TextLayer14's same-package stream runs its
  uncached regex scan BEFORE the name filter — moved inside the
  flatMap after the decl-name filter (non-matching files skip the
  scan).

### The duplicate-policy unification (this revision)

Both unguarded first-match sites move to the family standard:
- oneSuperinterfaceSpellingBinds: `matches.size() > 1 → true` (a
  veto — a duplicate declaring file is illegal input; the owner-side
  failClosedOnUnknown=false policy is about UNKNOWN interfaces, and a
  duplicate is resolved-in-scan twice, so the veto is consistent).
- levelInheritedMemberNames: on duplicates, the member names of ALL
  matches union into the set (fail-closed over-shadow, decline-
  direction; the walk itself is fail-open by #301 design, and
  over-shadowing illegal input is the safe direction).
Cell k415: a duplicate-declaration fixture (illegal Java — the same
file twice? no: two files declaring the same top-level type name in
one package, plus a nested member namesake in the SECOND file) pins
the veto direction at the superinterface arm; the level-walk arm is
pinned by the same fixture's holder-side consult.

### The two perf receipts (owner direction pending)

The eager wildcardResourceAdmitted and declaringFilesOfType
no-early-exit receipts re-derive every pass. Owner options: fix
(requires a CR3-contract prose re-audit and a first-match variant
keeping the duplicate consumers on the full scan) or waive in the
OCR gate's waiver record. Default taken: FIX BOTH in this revision —
the !canonical guard with the CR3 prose re-audit, and a
firstDeclaringFileOfType variant for the first-match consumers
(duplicate consumers keep the full scan).

1. **F1 cell prose corrected:** the first probe draft's inner-Class
   failure was the enclosing-instance requirement (javac: "an
   enclosing instance that contains Outer.Parent is required"), NOT
   implicit-staticness — a class-owned member @interface IS
   implicitly static in 17 (JLS 8.5/9.1.1.4). The static-class P1b
   shape stands; the CLASS-owner package-private shape is the
   non-binding accessibility control (a package-private member is
   not inherited cross-package, JLS 6.6.1) — receipted, no cell.
2. **Stale-prose additions:** (a) MintArbitration.java:462-464 —
   conjunct-(e)'s javadoc claims "the holder resolution is TOP-LEVEL,
   first-position-biased like selectedTypeFile — a nested holder name
   does not resolve and vetoes": FALSE since round 9
   (holderMemberTypeCanBind resolves nested holders via
   declaringFilesOfType) — pre-existing staleness in F1's blast
   radius, corrected in the CR14 prose batch. (b)
   InheritedSuperclassResolution:151-153 — levelInheritedMemberNames'
   "moved verbatim" note goes when F1 edits the body.
3. **F2 sweep receipts (decline-direction residuals, javadoc'd):**
   (a) extendedSuperclass's own dotted path — a same-CU nested
   SUPERCLASS (`extends Top.Parent`) resolves empty (the same
   uppercase-dotted gap) and superclassUnknownToScan vetoes
   fail-closed; F2's helper deliberately does not touch that
   machinery. (b) The in-scope-qualifier residual: `implements
   B.Markers` where B is a member of an ENCLOSING type binds in Java
   but the full-suffix comparison misses it — false-admit direction,
   the PLAN-302 multi-level residual class, receipted.
4. **F2 helper spec:** the package-prefix strip runs ONLY when
   packageName() is non-blank (mirroring
   sameCompilationUnitTopLevelName:322-324 — the default-package
   rendering `Outer$Markers` must match). NEW PROBE: the same-CU
   literal-`$` coexistence shape — top-level `Outer$Markers`
   (literal $) beside nested `Outer.Markers` in ONE CU — the join
   normalization disambiguates (the literal `$` is not a joins
   position), run empirically, never inspected.
5. **F3 sweep register tightened:** the "every $-chain walk" claim is
   scoped to the member-shadow-resolution walks —
   InheritedMemberNames:87 (guarded), the CR12 owner-chain (guarded),
   enclosingMemberTypeName (FIX). TextLayer00:20 (sourceFile),
   TextLayer01:28 (enclosingDeclaredTypes), ReflectionLayer02:52
   (visibleFieldOwners) are receiver/field-visibility sites, out of
   pattern; WildcardBindingUniverse/TextLayer18 carry the CR13 R1
   receipts by name.
