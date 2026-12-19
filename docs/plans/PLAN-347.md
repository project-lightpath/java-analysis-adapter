# PLAN-347 — rung-2b precision: the per-level scope interleaving and the annotated-clause over-decline

Status: the plan of record for issue #347 (parent #264's residual
register, PLAN-319 §6). Builds on the merged T-4 (#343, b644d85b).
Branch `347-rung-2b-precision`, cut from origin/main. Independent of
#346; shared files touched in DISJOINT hunks (verified §5).

## 0. Spec basis (verbatim, from the #347 body)

- Gap 1: "JLS 6.4.1 ranks the scopes inner-first as METHOD
  type-parameter > class MEMBER types > class type-parameter >
  INHERITED members. The landed rung 2b answers the whole owner-chain
  clause BEFORE rung 2's member namesake, so `class Usage<Path> {
  public @interface Path {...} }` over-marks (javac binds the MEMBER,
  probe receipt P-co-presence). … restructure typeParameterState/
  adjudicateRaw so the method clause outranks everything (already
  correct), the owner chain INTERLEAVES with rung 2's member consult
  per level, and the class parameter outranks rung 4 (probe
  P-tparam-vs-inherited — already correct). Do NOT regress the
  method-arm precedence (P-2b-scope) or the local-class
  collect-and-continue."
- Gap 2: "extend the strip to BALANCED annotation arguments in
  `JavacTypeParameterClause.clauseNames` (fail-closed preserved:
  unbalanced args still abstain); pin `<@Mark(1 < 2) T>` parsing CLEAR
  and an unbalanced shape abstaining."
- Acceptance: "The co-presence fixture ⇒ UNMARKED SHADOWED (red on
  main's marker). `<@Mark(1 < 2) T>` ⇒ parses, PROVEN stands (a parser
  that abstains fails). Every other T-4 2b cell stays green unchanged."
- Sanctioned edits (the issue's own): the co-presence cell 11c flips
  (currently pins the marker as DELIBERATE); the cell-6 abstention arm
  (asserting UNPROVABLE for the argument-carrying shape) flips to
  PROVEN — "sanctioned edit, receipt it in the plan".

## 1. Preflight receipts (this tree at b644d85b)

- The seam (WildcardBindingResolution.adjudicateRaw) currently composes:
  entry gate → static/malformed reasons → duplicate → namesake-conflict
  → rung 2b (typeParameterState: method clause + the WHOLE owner chain)
  → rung 4 (inheritedMemberAdjudication walk) → namesakeOrArmVerdict
  (rung 2 + arm) → rung 3 → rung 5 → guard → poison wrapper. The 2b
  owner-chain-before-rung-2 order is the Gap-1 defect; the
  clauseNames strip (JTPC:270-281) is the Gap-2 defect.
- Rung 2's member consult (`memberTypeShadowsImportFor`/`…Header`,
  TextLayer12) is ENCLOSING-CHAIN-scoped in ONE call (owner + all
  ancestors, K90 local-excluded, implicit-class P11 handling) — the
  per-level interleave requires a STRICTLY level-scoped consult; the
  single-call form is kept as the post-loop fallback
  (defense-in-depth + the unresolved-chain paths, §2).
- The rung-4 walk already consults per level (levelInheritedVerdict);
  the 2b owner-chain walk already consults per level
  (classTypeParameterNames); both reuse `declarationChain`. The
  interleave unifies the three consults into ONE per-level loop.
- helios08 capacity: 40 cores / 256GB, parallel lanes fine
  (owner receipt, Engram "helios08 host capacity"); per-slot sizing
  unchanged.

## 2. Design

### 2.1 Gap 1 — the interleaved owner-chain walk (WBR `adjudicateRaw`)

New per-level loop replaces the 2b-owner-chain + rung-4 pair. Per
level i (innermost first, from `declarationChain`):

**LOCAL levels (the review round's findings 2+4 fold): a local-class
level collects the flag and skips ALL THREE consults — member, tp,
inherited — exactly as main's two walks do today. The member consult
at a local level is VACUOUS under the K90 filter (isLocalType
classifies a member of a local class as local — brace depth deeper
than the enclosing body opening — so namesakeDeclarations excludes
it; the single consult never fired for them either); tp and
inherited skip it because a local class's chain cannot be proven
(the pinned collect-and-continue; main's rung-4 walk carries the
isLocalType guard at WBU:456-461 — `levelInheritedVerdict` itself
has NO local guard, so the loop must carry it explicitly). Pinned by
§3 cell 9.**

1. **member(i)** — NEW strictly level-scoped consult
   (`SourceMetadataScannerTextLayer12.levelDeclaresMemberType`: the
   K90/implicit-class namesake declarations whose ENCLOSING owner
   equals the level's declared name — reuses namesakeDeclarations +
   namesakeEnclosingOwner verbatim). Skipped at level 0 of a
   header occurrence under rung 2's own key (`site.headerScoped()`,
   JDK-4901280 — the P-2b-scope receipt keeps tp scope-blind, the
   member consult stays header-keyed, the two keys passed
   independently per the PLAN-319 GROUP A ruling). A hit ⇒ definite
   SHADOWED, BREAK the loop (definite beats abstention; every weaker
   scope is outranked — P1/P4/P5).
2. **tp(i)** — the class type-parameter clause
   (`classTypeParameterNames`, unchanged): null ⇒ collect; contains ⇒
   return UNPROVABLE (the marker — a type parameter is not an
   annotation type, P-tp; nothing weaker is consulted: P2/P3).
3. **inherited(i)** — `WildcardBindingUniverse.levelInheritedVerdict`
   (hoisted from the walk, unchanged semantics): skipped at level 0 of
   a header occurrence under rung 4's key
   (`site.inheritedHeaderScoped()`); SHADOWED ⇒ definite SHADOWED,
   BREAK; UNPROVABLE ⇒ collect; clear ⇒ continue. **The tp-abstain
   skip (the implementation-review fold): a level whose class clause
   is UNPARSEABLE never consults that level's inherited verdict —
   main consulted it regardless, minting a definite SHADOWED the
   unparseable clause could refute (a hidden tp namesake makes the
   site error-typed, the member NOT the binding); the skip is the
   fail-closed direction and JLS-order-correct (tp(i) outranks
   inherited(i)), RECEIPTED here as a deliberate divergence from
   main's order (observable only as SHADOWED-unmarked ⇒
   UNPROVABLE-marker on a shape no cell pins).**

Loop edges: owner blank ⇒ no loop (the method arm already ran;
identical to main). chain NULL (ambiguous) ⇒ collect the flag, fall
through to the arm (identical to main: 2b ABSTAIN + rung-4 UNPROVABLE
flag). chain EMPTY (unresolved owner — the anonymous-owner window)
⇒ no levels, no flag, fall through (identical to main; the registered
residual). After the loop: `namesakeOrArmVerdict` runs UNCHANGED when
no definite was minted — the single member consult inside it stays as
the defense-in-depth fallback (for resolved chains the per-level
consults subsume it: chain levels = owner + ancestors positionally;
any SHADOWED it mints stands over the flags — duplicate consults are
verdict-identical) and remains the ONLY member sensor for the
unresolved-chain paths. The arm's PROVEN degrade by the collected
flag, rungs 3/5, the guard, and the poison wrapper are UNTOUCHED.
Definite SHADOWED from the loop skips the arm and rungs 3/5 exactly
as the rung-4 SHADOWED does today (flows to the wrapper — WIMRT cell 23).

**JLS 6.4.1 matrix, derived and probe-receipted (pinned 17.0.21.1,
scratch dir, this session):**

| cell | shape | javac binds | order proof |
|---|---|---|---|
| P1 | member(Outer) vs tp(Outer), occurrence in nested Usage | `demo.Outer$Path` (compiles) | member(i) > tp(i) |
| P2 | tp(Outer) alone, occurrence in nested Usage | ERROR (type-variable) | tp(i) > import |
| P3 | inherited(Usage) vs tp(Outer) | `demo.Base$Path` | inherited(i) > tp(i+1) |
| P4 | inherited(Usage) vs member(Outer) | `demo.Base$Path` | inherited(i) > member(i+1) |
| P5 | member(Usage) vs tp(Outer) | `demo.Outer$Usage$Path` | member(i) > tp(i+1) |
| P-co-presence (PLAN-319) | member(C) vs tp(C), occurrence in C | `C$Path` | member(i) > tp(i) |
| P-tparam-vs-inherited (PLAN-319) | tp(C) vs inherited(C) | ERROR | tp(i) > inherited(i) |
| P-2b-scope (PLAN-319) | method tp / owner tp at own header | ERROR | method clause first; owner tp header-blind |
| Pm (review round) | method tp vs member(owner) | ERROR (`Path cannot be converted to Annotation`, method clause wins) | method clause before the whole loop |
| P6b (this plan's probe list) | member(i) vs same-CU top-level namesake | member wins (JLS 6.4.1 nesting — probed at implementation, §3 cell 10) | member(i) before the arm's topLevelNamesake |
| P-mi (the implementation reviews' fold, probed twice by reviewers and first-party: javap binds `demo.Usage$Path`) | member(i) vs inherited(i) at the SAME level | `demo.Usage$Path` (the own member) | member(i) before inherited(i); verdict-unobservable at the ladder (both SHADOWED), receipted here rather than a non-discriminating cell — the cell-10 precedent |

The loop order (member(i) → tp(i) → inherited(i), levels innermost
first) satisfies every cell. javap receipts in the session log; the
RED cells pin the discriminating arms.

**The subsumption receipt (the review round's finding 5 fold):** the
per-level member consult equals the single whole-chain consult on
resolved chains because (a) rendered containing names are
prefix-monotone along the chain — `typeContaining` of a nested
declaration is the parent's rendered name + `$` + simpleName — so
every namesake declaration's enclosing owner matches EXACTLY ONE
chain level, never zero, never two; and (b) the single consult's
ambiguous fallback (ownerNestedInEnclosing:266-267) OVER-fires to the
`$`-prefix test when name-resolution is ambiguous, so the single
consult never fires strictly less than the per-level set — where they
diverge (the K147 `Repo$X`-beside-nested-`Repo.X` collision) `declarationChain`
returns NULL (both declarations render the same containing name —
the ambiguous-count guard, WBU:396-398), so the per-level consult
never runs there and the retained fallback single consult answers,
IDENTICALLY to main — the divergence is unreachable (the round-2
finding-6 correction: the per-level form never executes at that
shape; no regression either way). **The implicit-class owner (P11) trace:** for an implicit
owner, `declarationChain` returns the zero-depth member TypeInfos as
levels (their typeContaining == file.typeName()); the per-level
consult matches them through namesakeEnclosingOwner's P11 arm (also
file.typeName()) — the level set and the consult set coincide, the
same declarations the single consult sees, at the same scope strata;
pre-existing on main, unchanged. **The anonymous-owner window**
(chain EMPTY) stays on the single-consult/arm path, the registered
residual, untouched.

### 2.2 Gap 2 — the balanced-argument strip (JTPC `clauseNames`)

`clauseNames`' per-segment strip becomes a scan reusing
`annotationEnd` (JTPC:452 — it ALREADY composes the needed steps:
`skipWhitespace` after the `@` so `@ meta . Mark` anchors, the
whitespace-tolerant `qualifiedNameEnd`, and the BALANCED
`closingParen` argument list; unbalanced or malformed ⇒ −1 ⇒ NULL ⇒
abstain, fail closed preserved — the review round's finding 3 fold):
skip whitespace; while the remainder starts with `@`:
`annotationEnd(segment, index)`; −1 ⇒ NULL; advance past, skip
whitespace. The remainder feeds the UNCHANGED
`split("[\\s<]")[0]` + identifier check. Strip-to-empty (`<@Mark>`
alone) leaves "" ⇒ the identifier check fails ⇒ NULL. The scan is
structurally LINEAR (index-advancing, no backtracking) — the
rejected-shape timing receipt the old strip's possessive-quantifier
discipline (SourceMetadataScannerState:47-50) demanded; unbalanced
shapes reject on the failing match itself.

**The full consumer sweep (the review round's finding 1 fold — every
sibling site enumerated, fix-or-receipt each):** the widened strip
reaches every `clauseNames` consumer through exactly two entry
points, `clauseFromHeader` (method arm) and `typeClauseNames` (class
arm):
- `JavacTypeParameterClause.parse` → `JavacOverloadBijection
  .resolvedParameterVector:106` (abstain ⇒ the TYPE_PARAMETER
  abstention vector — the group declines correlation, fail closed to
  textual identity), `JavacTypeParameterBinding.binds:53` (abstain ⇒
  TRUE — decline), `SourceMetadataScannerFrameworkLayer00
  .repositoryMethodSignature:108` (abstain ⇒ the fully textual
  signature fallback, deterministic);
- `typeClauseNames` → `SourceMetadataScannerTextLayer14
  .enclosingTypeParameterNames:116` (null propagated) → the same
  three lanes' enclosing arms (Bijection:121, Binding:58,
  FrameworkLayer00:118);
- the fix's own two targets, named for sweep completeness (the
  round-2 finding-3 fold): the 2b METHOD arm
  (`typeParameterState` → `parseNoArgument` → `clauseFromHeader` →
  `clauseNames`) and the 2b CLASS arm (`classTypeParameterNames` →
  `typeClauseNames`) — their abstain⇒parsed widening IS the fix,
  pinned by §3 cells 6/7/8 and the ladder cells.
Every lane's abstain handling is already fail-closed, so the widening
(`<@Ann(balanced args) X>` abstain ⇒ parsed {X}) only MOVES sites
from the fail-closed fallback to the correctly-correlated path — the
javac-correct direction (javac parses the clause; the abstain was the
documented over-decline). Existing-cell receipt: the test fixtures carrying an
argument-carrying type-parameter annotation are WTPCT cell 6 (the
sanctioned flip), WIMRT cell 19f (verdict preserved — see §3's
sweep), and TWO JavaAnalysisAdapterTest fixtures (the round-3
finding-1 fold, found by the tp-clause-anchored pattern
`<\s*@\w+\s*\(` — the plan's first `@Mark\(` grep was too narrow):
`:5722` `class AnnotatedArrayGeneric<@ArrayMarker({1, 2}) T …>` and
`:5731` `class ComparisonGeneric<@ComparisonMarker(1 < 2) T …>`,
both reached through typeClauseNames →
enclosingTypeParameterNames → the Binding/Bijection/
FrameworkLayer00 enclosing arms. Traced preservation: the asserted
observables survive the widening — `T` stays declined under both
arms (main: enclosing-null ⇒ `binds` true; fix: {T} contains T ⇒
true), the asserted reflection facts (JavaAnalysisAdapterTest
:6903-6910) are positive anyMatches the widening cannot remove, no
overload groups exist in those fixtures, and the repository token
is kept either way. NO existing cell in the bijection, binding, or
repository lanes pins the abstain. The binding
lane gains a discriminating guard cell (§3 cell 11 below); the
bijection and repository lanes are receipted here — their new
behavior is reached only when the clause now parses, and the full
local suite at RED plus the 85% coverage floor gate any observable
move.

### 2.3 Prose riding the squash

WBR class javadoc (rung 2b/4 ordering rewritten to the interleaved
form); `adjudicateRaw`'s block comments WBR:242-254 ("the only new
returns that bypass the poison wrapper") and WBR:261-269 (the rung-4
ordering prose) rewritten to the loop; `namesakeOrArmVerdict`'s
javadoc WBR:375-381 ("the namesake rung runs first" — it is now the
post-loop fallback) amended; the `TypeParameterState` ENUM's
co-presence javadoc WBR:617-635 (the "deliberate
reference-faithful over-marker … registered residual" claim — the
enum's javadoc, not the method's, whose own javadoc at WBR:638-646
folds with the restructure) becomes FALSE — rewritten to the
interleaved-closed receipt; `typeParameterState`/`ownerChainState`
javadoc folds (the walk moves/reshapes);
`WildcardBindingUniverse.inheritedMemberAdjudication` (WBU:438-480,
sole caller the replaced rung-4 call) is DELETED — its local guard,
header key, and collect semantics fold into the loop verbatim, and
its javadoc row (WBU:423-437) goes with it (the round-2 finding-4
disposition); TextLayer12 javadoc for the
new helper; JTPC clauseNames javadoc (balanced arguments, the
linear-scan timing note); cell 6's flipped assertion message
(WTPCT:331 "a parser that accepts `<@Mark(1 < 2) T>` fails this
cell") inverts with the sanctioned flip. PLAN-319 §6 residual rows
that this closes are NOT edited (frozen history) — the closure is
receipted in commit messages + the parent-#264 register comment.
New residual registered on #264: NONE blocking; the pre-existing
anonymous-owner window and the top-level-namesake placement (after
all tp levels — javac-correct: every tp outranks a same-CU top-level
type, the AGENTS stratum order) are restated, not re-fixed.

## 3. Acceptance cells (RED first; TDD)

All in `WildcardTypeParameterClauseTest` (the 2b family), on the
existing harness patterns. Sanctioned edits: cells 11c and 6's
argument-carrying arm flip (the issue's own receipt); every other
existing cell stays green unchanged (re-verified by the full local
suite at RED — a flip is a finding, escalated, never edited).

1. `memberShadowsOwnClassTypeParameter` — FLIP of cell 11c (RED):
   `class Usage<Path> { public @interface Path {...} @Path h }` ⇒ the
   SEAM answers SHADOWED, reasons EMPTY (UNMARKED) — main answers
   UNPROVABLE+marker. Route asserted `/api` (mirror-dominated,
   integration check only).
2. `memberAtEnclosingLevelShadowsItsOwnTypeParameter` — RED (P1):
   `class Outer<Path> { public @interface Path {} class Usage { @Path
   h } }` ⇒ seam SHADOWED unmarked (main: tp(Outer) NAMESAKE ⇒ marker).
3. `innerMemberShadowsEnclosingTypeParameter` — RED (P5):
   `class Outer<Path> { class Usage { public @interface Path {} @Path
   h } }` ⇒ seam SHADOWED unmarked (main: marker). The P2 CONTROL
   arm: the same shape WITHOUT the inner member ⇒ UNPROVABLE marker
   (GREEN guard — javac errors; pins that member(i) precedes tp(i+1)
   but tp still wins when no member intervenes).
4. `innerInheritedShadowsEnclosingScopes` — RED (P3) + RED (P4): the
   P3 arm `class Outer<Path> { class Usage extends Base { @Path h } }`
   (Base declaring the member) ⇒ seam SHADOWED unmarked (main: tp
   (Outer) NAMESAKE ⇒ marker); the P4 arm (a member on Outer TOO) ⇒
   SHADOWED unmarked — RED on main like its sibling (main's 2b
   owner-chain NAMESAKE early-returns before rung 4 runs; the fix's
   loop consults inherited(Usage) BEFORE tp(Outer)/member(Outer),
   P3/P4 both binding `demo.Base$Path` — the round-2 relabel: this
   arm's observable is inherited(Usage) beats tp(Outer), already
   pinned by P3; it stays as the composition arm of the same cell).
5. `headerOccurrenceKeepsTheMemberOutOfScopeInTheInterleave` — GREEN
   guard: the co-presence fixture at a CLASS-HEADER site ⇒
   UNPROVABLE marker (level-0 member consult skipped under
   headerScoped; the tp NAMESAKE fires — javac-error-typed per
   JDK-4901280); body control ⇒ SHADOWED.
6. `argumentCarryingTypeParameterAnnotationParses` — RED: `<@Mark(1 <
   2) T>` + canonical import ⇒ seam PROVEN_CANONICAL (main: UNPROVABLE
   via the abstention degrade). FLIP of cell 6's abstention arm into
   this cell (sanctioned).
7. `annotatedClauseStripBoundaryFamily` — adapter-level, asserted by
   run: `@Mark(1 < 2) T` ⇒ {T}; `@Mark() T` ⇒ {T};
   `@Mark(1<2)T` (no space) ⇒ {T}; `@ meta . Mark (1 < 2) T`
   (whitespace/qualified) ⇒ {T}; `@A @B T` stacked ⇒ {T}; mid-segment
   `T extends @Mark Comparable<T>` ⇒ {T} (unchanged tail);
   UNBALANCED `@Mark(1 T` ⇒ null (fail closed preserved);
   `@Mark(` ⇒ null. Class-arm sibling pin: `typeClauseNames` over
   `class Usage<@Mark(1 < 2) T, Path>` ⇒ {T, Path}.
8. ~~`unbalancedArgumentClauseStillAbstainsAtTheLadder`~~ — REMOVED
   AT RED (the reachability receipt): NO ladder-reachable
   unbalanced-argument shape exists. The method arm never extracts a
   MethodInfo for an unclosed clause (`<@Mark(1 < 2) T String
   h(...)`, `<@Mark T String h(...)` — the extraction regex rejects
   the declarator, probed by run); the unbalanced-PAREN method shape
   (`<@Mark(1 T> String h(...)`) corrupts `declarationBoundary`'s
   back-scan — the unmatched `(` drives the paren depth negative,
   the window balloons to the file start, the clause reads as
   ABSENT, and the arm's PROVEN stands over the error-typed site
   (probed by run: PROVEN_CANONICAL on main). That is a PRE-EXISTING
   false-DEFINITE window on main — **REGISTERED on parent #264 (the
   declarationBoundary window-corruption residual)**, never pinned
   as expected behavior, never re-fixed in this PR (shared machinery
   with its own probe matrix). The strip's own fail-closed on
   unbalanced shapes is pinned at the ADAPTER level by cell 7's
   null arms — the issue's "an unbalanced shape abstaining" is
   satisfied there.
9. `localLevelNeverConsultsItsOwnScopes` — GREEN guard (the review
   round's finding-2 fold): a LOCAL class level that EXTENDS a
   member-bearing Base collects the flag and never mints its
   inherited SHADOWED (the local level's chain is unprovable — the
   loop's local guard covers inherited, not just tp) ⇒ the arm's
   PROVEN degrades ⇒ UNPROVABLE marker, identical on main and the
   fix.
10. `memberOutranksSameFileTopLevelNamesake` — RECEIPTED
    NON-DISCRIMINATING order guard (the round-2 finding-2 fold): a
    chain-level member namesake beside a same-CU TOP-LEVEL namesake
    of the same name ⇒ seam SHADOWED, empty reasons. A loop that
    skips member(i) reaches the same verdict through the retained
    fallback consult (both SHADOWED, both reason-free — the rung
    flags are local booleans, never reason-slot entries), so the
    cell pins the ORDER does not regress the top-level arm; the
    discriminating ORDER pins live in cells 1–4 (member(i) before
    tp(i)/inherited(i)). Integration guard, receipted here per the
    AGENTS pins-nothing discipline.
11. `argumentCarryingAnnotationWidensTheBindingLane` — RED (the
    review round's finding-1 guard): `JavacTypeParameterBinding
    .binds("X", …)` over a `<@Mark(1 < 2) T>` method ⇒ FALSE (main:
    TRUE via the abstain's fail-closed decline — the widened strip
    parses the clause, X is provably not a type variable); the
    matching-reference arm `binds("T")` ⇒ TRUE on both (guard).

Boundary additions to cell 7 (the review round's finding-6 fold):
the Unicode annotation name `<@Märk T>` (main abstains via
WS_QUALIFIED_NAME_ASCII; the fix parses — the widening pinned); the
UNSPACED stack `<@A@B T>` (the old regex demanded `\s+` after the
name; annotationEnd's skipWhitespace handles it — pinned); `@` alone
and the EMPTY-TAIL-after-balanced-args `<@Mark(1 < 2)>` (annotationEnd
succeeds, remainder "" ⇒ the identifier check fails ⇒ null — the
same null class through the post-argument arm, the round-2 finding-5
fold); the argument-carrying NAMESAKE `<@Mark(1 < 2) Path>` ⇒
NAMESAKE (the strip no longer conflates the annotated namesake with
the abstention — the cell-6 interaction pin).

Existing-cell sweep (why nothing else flips): cells 1–5/7–11b/11c-pinned-arms
and the rung-4 family consult per level exactly as before (the local
guard and header keys preserved verbatim); the member consult's
per-level set EQUALS the single consult's set for resolved chains
(the §2.1 subsumption receipt: prefix-monotone containing names +
the single consult's over-firing fallback), so no site that main
answered SHADOWED/PROVEN changes verdict except the two
sanctioned/flipped families. **Cell 19f (WIMRT:560-594) traced
explicitly (the review round's finding-8 fold): `class
Usage<@Mark(value = 1 < 2) T> extends Base` keeps its SHADOWED
verdict under the fix — its 2b state silently flips ABSTAIN⇒CLEAR
(the strip now parses the clause), but the rung-4 SHADOWED dominates
the verdict; the reason surface is unchanged (definite mints no
marker); RECEIPTED, not asserted.** The full local suite at RED is
the re-verification; the reviewer's own cell-by-cell trace of all
wildcard suites (rung-4, skeleton, same-package, binary) found no
cell combining a tp namesake with an inner member/inherited
namesake — no unsanctioned flip exists today.

## 4. Probes (empirical receipts)

- P1–P5 + the S-family strip shapes: RUN this session, receipts §2.1
  (javap) and the compile receipts (S4 `<@Mark(1 < 2) T, @Mark U>`
  clean; S5 unbalanced errors — the R22 compilable-fixture discipline;
  P-tp/P-co-presence/P-tparam-vs-inherited/P-2b-scope re-verified from
  PLAN-319 §4).
- The review round's independent probes: Pm (method-tp vs member ⇒
  ERROR — the method-clause-first design is javac-grounded) and the
  header co-presence shape (ERROR — the member stays out of scope at
  the own header, JDK-4901280).
- P6b (member vs same-CU top-level) probed at implementation, its
  receipt rides the §3 cell-10 commit.
- Every new boundary cell asserts by run (AGENTS: never by
  inspection).
- The fresh-eyes round's keyword receipt: `clauseNames("@A extends")`
  yields `{extends}` — the identifier check accepts Java keywords.
  PRE-EXISTING behavior (the old regex shared it), unreachable from
  compilable sources, fail-closed direction unaffected; receipted so
  a later reviewer does not misfile it as a #347 regression.

## 5. Sequencing / disjointness with #346

#346 (same-CU + enclosing-own-name extends resolution) touches
`fullUniverseTypeFile`/`lexicalScopeType` resolution hunks in WBU and
its own cells; this plan touches adjudicateRaw's composition,
typeParameterState/ownerChainState (WBR), TextLayer12 (new helper),
JTPC clauseNames, and WTPCT — disjoint method-level hunks. The ladder
restructure lands on its own branch; the rung-2/rung-2b boundary
receipt rides the commit message per AGENTS.

## 6. Gates

helios08 pattern ~/p264t4 (JDKs pinned 17.0.21.1+2 / 25.0.5.1+2, mvn
3.9.11, ADAPTER_TEST_PARALLELISM=8, parallel lanes fine per the owner
capacity receipt): `make adapter-test` (zero failures) →
`make java-lint` (refresh ONLY own shifted entries,
fingerprint = sha256 sorted-key canonical JSON) →
`make adapter-coverage` (85% floor). TDD commits RED_347 / GREEN_347
/ REFACTOR_347 / EVIDENCE_347; ONE squashed PR off main referencing
#347 and #264.

**Lint receipt (GREEN):** the restructure resolved 6 of the #319-era
baseline entries (adjudicateRaw ×3, the WBU GodClass/cyclomatic pair
from the inheritedMemberAdjudication deletion, the JTPC record
total) and shifted them — refreshed with #347 rationales; the
UnusedAssignment and the interleavedOwnerChain complexity findings
were FIXED IN CODE (the definite-assignment restructure and the
PMD-forced levelScopeState extraction — behavior identical,
documented here per AGENTS). TWO pre-existing stale baseline entries
(1cd21604e6d5, 312ccfd5947 — a ZIP-reader and a MavenEvidenceSteps
finding already absent from main's PMD report) were LEFT UNTOUCHED —
not this change's entries; surfaced to the owner at PR time.

## 8. The CodeRabbit round on PR #348 — the resolution row (the
## coderabbit-review-loop discipline; the only finding, comment
## 4985903378, WBR:832)

**CR-1 (Minor, Functional Correctness — superclass-name resolution
ignores in-scope type parameters). VALID, fixed.** The interleaving
exposed a window main's 2b-first order had masked: when a level's
extends clause names a TYPE PARAMETER in scope there (the level's
OWN clause — probe CR2 — or any ENCLOSING level's — probe CR3; both
javac-error as "unexpected type", the tp outranking the single-type
import), `fullUniverseTypeFile` still resolved the spelling through
imports/same-package, and a resolved class declaring a member of the
annotation's name minted a definite SHADOWED over the error-typed
site (main answered the 2b NAMESAKE marker — the interleave's
correct ordering made the fabrication reachable). Fix: the
resolution abstains when the spelling names an in-scope tp —
INTERLEAVED per level inside the lexical rung, matching the JLS
order at the extends clause (probed): the level's OWN clause first
(CR2 — the innermost scope), then per enclosing level member(k) >
tp(k) > inherited(k) — so an enclosing MEMBER named like the tp
still binds legally (CR4: javac binds `demo.OuterM$Tp$Path` — no
over-decline residual) while tp(k) blocks every farther consult
(the multi-level exotic: tp at an inner level beats a same-named
member at a farther level — the flat-set form would mis-bind it);
an unestablishable clause set (unparsable clause, local level,
ambiguous name match) abstains likewise — fail closed throughout,
the 2b discipline. The control (the bot's own requirement): a REAL
superclass beside an enclosing tp of a different name keeps the
SHADOWED — a blanket tp block fails the cell. Cells (WIMRT, the
rung-4 family): the enclosing-tp window (RED against the pre-fix
tree: SHADOWED; UNPROVABLE marker on main and post-fix), the own-tp
arm, and the real-superclass control.

## 7. Risks / confidence

- The interleave is the load-bearing change; its order is
  probe-backed on every derived matrix cell (P1–P5 + the three
  PLAN-319 receipts), and the per-level member consult equals the
  single consult on resolved chains (subsumption argument, §3).
- PMD may force helper placement (WBR/WBU splits) — behavior
  identical, documented in the commit message.
- Estimated diff ~800–1000 lines (production ~200, tests ~600,
  prose/plan ~150) — under the 2k spiral threshold.
- **Confidence: 93% after the round-3 fold — the convergence gate
  (round 4) returned READY with no new addressable findings** (round
  1: 8 findings folded — the four-consumer strip sweep, the
  local-level inherited guard, the annotationEnd strip step, the K90
  vacuity, the subsumption receipts, the boundary widening, the
  stale-prose list, cell 19f; round 2: READY 0.88, six plan-text
  folds — the P4-arm relabel, cell 10 receipted non-discriminating,
  the two 2b consumers named, the inheritedMemberAdjudication
  deletion disposition, the empty-tail arm, the K147 chain-null
  correction; round 3: 0.91, the two JavaAnalysisAdapterTest
  fixtures receipted with the traced preservation argument, the
  enum-javadoc attribution, qualified cell references; round 4
  re-verified every fold, re-ran the widened grep independently,
  spot-verified the fixtures, and found only this §7 staleness).
  Remaining deductions: the bijection/repository lanes' widening is
  receipted rather than cell-pinned; PMD placement risk.
