# PLAN-363 — PR-3 of #351: the lexical/compact/walk residuals (items 8, 10-13, 16-20)

Status: working slice plan. Plan of record: PLAN-351 §2.B (B1-B9) + §2.C C2
(item 8, deferred to this PR by the §6 split — PR-1 #365 took items 1-7, 9,
14, 15). This document carries the PREFLIGHT DELTAS the merged PR-1 tree
(ec4ddca7) forces onto the §2.B design, the per-item implementation spec,
the cell plan, and the probe matrix. PLAN-351's JLS basis and probe
receipts (R351-1..-17, §1) are unchanged and not restated.

## 1. Preflight deltas (verified on ec4ddca7 by code read, not inspection)

1. **`compatibleSuperclassKind` has FIVE physical call sites, not four**
   (PR-1's D5 restructure + A8 work). The plan-of-record's four logical
   edges map onto three sites; two NEW sites live inside the cyclic-pair
   guard:
   - `rungGuardsAbstain:1983` — the same-CU rung tail (skipped in the
     D3 implements-context variant);
   - `edgeKindPermitsAdmit:2190` — serves BOTH the walk edge
     (`levelInheritedVerdict`→`firstNameVerdict:549`) and the enclosing
     edge (`enclosingInheritedScopeType:1633`);
   - `resolveSamePackageUnique:3686` — the same-package resolution;
   - `cyclicPairWithOccurrence:3525` (tail kind gate) and
     `occurrenceBackEdgeResolvesToOccurrence:3574` (back-edge identity
     gate) — PR-1 additions, INSIDE the cyclic guard.
   B1 disposition: the final-modifier companion applies at the three
   occurrence-superclass sites; the two cyclic-guard sites check a
   DIFFERENT relation (the superclass's own supertypes) whose final-ness
   is item 10 out-of-scope — RECEIPTED here, not silently skipped: a
   final OCCURRENCE-superclass is caught at `edgeKindPermitsAdmit`,
   which runs after the cyclic guard at both edges (539→549,
   B3's new call→1633), so no ordering gap mints a false DEFINITE.
2. **`declarationKind` is GONE.** PR-1's `declarationChain:418`
   (unique-render-match, NULL on ambiguous) replaced its never-null
   first-match read (comment receipt at 2186). B9's census is
   re-derived: the remaining first-render-match readers are
   `extendingDeclarationIsLocallyEnclosed:2821`,
   `extendingDeclarationHasSealedModifier:2852`,
   `extendingDeclarationIsNonSealed:2887`, the two name-render
   `typeHeader` reads (`levelInheritedVerdict:482`,
   `enclosingInheritedScopeType:1601`), and the outside-WBU callers
   `InheritedSuperclassResolution.firstSuperclassSpelling:87-90` and
   `SpiClauseResolution:74`.
3. **`samePackageTopLevelDeclarations`'s javadoc (156-157) already
   CLAIMS the compact-member exclusion** ("the round-16 receipt") that
   the code does not implement — `isLocalType` (TextLayer13:112-116)
   returns FALSE for implicit-class members at brace depth 0, so the
   scan COUNTS them. B5's fix makes the prose true; the other scans'
   javadocs carry no compact claim (confirm, don't rewrite — round-1
   review finding F8).
4. Confirmed unchanged from PLAN-351 §1: `cyclicPairWithOccurrence` has
   exactly one caller (538, walk edge — B3 adds the second);
   `blockLocalShadowBetween` one caller (1294, inside `bandShadows`);
   `isCompactUnit` is used by exactly the four sibling scans
   (SpiClauseResolution:262, JvmDeclarationChains:83,
   FrameworkMainMethodScanning:318, InheritedSuperclassResolution:129+244)
   and NOT yet in WBU; `anonymousTypes()` (FileExtracts:209) with the
   TextLayer13:113 isLocalType exclusion; `permitsEntrySources:3253`;
   `innermostEnclosingBlock:1382`; `headerAtDeclaration:1196`;
   `declarationPrefix:2785` + `superclassIsSealed:2799` (B1's mirror
   template); cell numbering ends at 44 (`namingSiblingClauseKindValidated`).
5. PR-1's B9-relevant addition `extendingDeclarationIsNonSealed:2887`
   (first-match, false-on-missing) is on-tree as the plan predicted.

## 2. Per-item implementation spec

### C2 (item 8) — cell 22 fixture legality (issue-sanctioned test edit)
Cell 22 (`compactFileMemberNeverBlocksCrossFileLookup`, test:2426): the
fixture's `public String h(String r)` inside `main` is not a legal block
statement. Fixture becomes `void main() {}` + `class Base { }` for the
implicit-class member control. verdicts unchanged. Born-green, WITH a pre-fix probe run (round-3
finding 2): re-run the retargeted fixture on the pre-fix tree,
assert `demo.Base`, and NAME the load-bearing exclusion (the retarget
moves Holder's Base from method-local — excluded by the local filters
— to a depth-0 implicit-class member — excluded only by compact
gates; which exclusion carries the assertion is non-obvious). Cell 22
stays cross-package (demo/Usage.java) — it never exercises B5's NEW
WBU compact exclusion (package-equality-filtered); the
MUTATION-PROBED load-bearing exclusion is the same-package scans'
PACKAGE-EQUALITY filter (the compact sibling is unnamed-package; a
packaged observer never sees it; probed with BOTH ISR gates disabled
— the cell still passes), and the ISR compact gates (ISR:130/245)
exist in the resolution path but are NOT load-bearing for this cell —
item-16 RED coverage lives in the new B5 cell 48. Java-25 lane
(cell-22 builder pattern). No production change.

### B1 (item 10) — final CLASS superclass is error-typed
New check `superclassIsFinal(prefix)` mirroring `superclassIsSealed`:
word-boundary `final` pattern over `commentStrippedPrefix(resolved.file(),
resolved.declarationStart())`. Applied where the RESOLVED OCCURRENCE
SUPERCLASS is admitted:
- in `edgeKindPermitsAdmit` after the kind gate (covers walk + enclosing
  edges — extends-only by reachability: the consult is reached only when
  an extends clause parsed present; an extends target that is final is
  error-typed regardless of a co-present implements clause, so no
  implements-context mirroring is needed there — round-2 Q2. ROUND-3
  FINDING 3, precise reach: `extendsClauseOf` folds implements-ONLY
  clauses into `present` (WBU:486-489), so an implements-only first
  name ALSO reaches the final check; a final target of an implements
  clause is illegal Java anyway (`no interface expected here` /
  final-interface is javac-rejected), so the abstention is the safe
  direction — RECEIPTED over-acceptance, javac-rejected source only);
- in `rungGuardsAbstain` beside the kind gate, NOT in the
  implements-context variant (mirrors the kind-gate skip; javac's
  implements-over-final-class is the registered kind-gaps family);
- in `resolveSamePackageUnique` beside the kind gate, same
  implements-context mirroring.
The cyclic-guard sites are receipted out (§1.1). STALE-PROSE AUDIT
(round-2 finding 6): the kind-gate-skip comments at WBU:1976-1979
(`rungGuardsAbstain`) and WBU:3678-3682 (`resolveSamePackageUnique`)
describe a kind-gate-only skip — the final check sharing the skip must
update both. RED cells: final-class
superclass flips SHADOWED→UNPROVABLE at the seam; plain control stays;
record/enum superclass arms pin the existing kind rejection (born-green
regression). javac receipts R351-10 (class/record/enum, already run §1).

### B2 (item 11) — switch-group block scoping (JLS 6.3)
In `blockLocalShadowBetween`'s in-scope check (1155), cap the colon-form
scope: effective close = the first `case`/`default` LABEL at the local's
brace depth (relative to `block[0]`) between the local's declaration and
`block[1]`, scanned over the comment-stripped, literal-masked source
(the established `maskStringLiterals(stripComments(...))` discipline —
the D3-T8 precedent; round-1 review finding F3: a `/* case */` comment
must not cap the scope); occurrence at or
after that label ⇒ the local is out of scope (no shadow). MASKING
DIVERGENCE (round-2 finding 3): `block[0]`/`block[1]` come from
`innermostEnclosingBlock`, which masks literals ONLY — a brace inside a
comment corrupts the block bounds PRE-EXISTINGLY; do NOT change
`innermostEnclosingBlock`'s masking in this PR (B8 and cells 8/12/13
consume it — a masking change is a full sibling sweep of its own);
receipt the divergence on #264 with the §4 probe demonstrating the
pre-existing behavior. Arrow-form
groups (`case A -> {}`): the local's innermost enclosing block IS the
arrow's braces, and no label can sit between at that depth — the cap
must not fire (control). Boundary probes per §4 (arrow form, default:
before/after, empty group, adjacent label, `case` in nested braces /
string literals / comments). javac receipts R351-11 (already run §1).
RED cell (IMPLEMENTATION AMENDMENT, probe-verified): the observable is
the ADAPTER-level resolution channel — pre-fix the band abstains (RED
receipt: "the resolution must be a HIT, never an abstention, for
level=demo.Usage$1Later spelling=Base"); post-fix the other.Base hit.
The LADDER verdict for a local-in-switch occurrence is UNPROVABLE pre
AND post (the local-class guard's blanket degrade, probe-verified with
a local-free fixture) — the plan-of-record's "stays SHADOWED"
described the javac binding, not the seam channel. Controls:
same-group (abstain), arrow-form (other.Base, unchanged), `default:`
both sides, adjacent label, depth shielding, literal and comment
masking. PRE-PUSH PROBE RECEIPT (fresh-eyes round): a local declared
DIRECTLY in a switch block before any label is javac PARSE-ILLEGAL
("case, default, or '}' expected" — probed under the pinned Temurin
17), so the unconditional depth-0 cap cannot mint a false DEFINITE on
legal source; no direct-in-block discriminator is needed.

### B3 (item 12) — cyclic-pair guard before the enclosing member hit
In `enclosingInheritedScopeType`, insert
`cyclicPairWithOccurrence(scanner, file, enclosingDeclared, resolved,
inProgress)` AFTER `resolved` is obtained (1623) and BEFORE
`edgeKindPermitsAdmit` (1633) — the 4-before-4b order mirroring the walk
edge (539→549). The `inProgress` set is already a parameter. javac
receipt R351-12. RED cell (IMPLEMENTATION AMENDMENT, probe-verified):
the enclosing consult fires for a level NESTED INSIDE the cyclic side
(demo.Top$Outer$Deep — Outer is an ENCLOSING level of the
occurrence); at level demo.Top$Outer the member consult at Top
resolves demo.Top$Usage with no cyclic involvement. Arms 3-4 (the
adapter channel) carry the RED flip and the acyclic control; arms 1-2
are the born-green SEAM pins (the walk-edge guard already abstains
the direct pair there — the seam shape alone pins nothing about item
12). The mutation run (guard stashed) reds exactly arm 3 — the
effective red-first receipt; the d3f33452 RED commit quotes the
SUPERSEDED flat shape (its quoted assertion was corrected to the
nested shape before GREEN; the commit history is immutable under the
no-force-push rule — this note is the receipt of record).

### B4 (item 13) — cell 9 fixture hygiene (issue-sanctioned test edit)
Cell 9 (`nestedOwnNameBypassesTheImportGuard`, test:703): add a
resolved-identity assertion (`resolvedDeclaredName` = `demo.Top$Outer`)
alongside the PROVEN verdict so a wrong selection (the imported
other2.Outer) changes the observable. No production change.

### B5 (item 16) — compact-file depth-zero shape (pre-fix FALSE DEFINITE)
Wire `CompactSourceFileDetection.isCompactUnit(scanner.context, candidate)`
into every WBU scan that counts top-level declarations across files:
- `samePackageTopLevelDeclarations` (rung-3/7.6 namesake scan +
  same-package resolution);
- `crossCuBinaryCollision`;
- `resolveDotted`;
- `permitsEntrySources` walk (`permitsEntryExtends`);
- `qualifiedSupertypeIdentity` (round-1 review finding F5 — the fifth
  `walkedSources` consumer, dotted-form matching with no compact
  exclusion, the same false-DEFINITE class as `resolveDotted`).
PACKAGE SCOPE (round-1 review finding F2): the "both files in the
unnamed package" claim holds only for the package-equality scans
(namesake/collision/permits); `resolveDotted` and
`qualifiedSupertypeIdentity` iterate ALL walked sources with no package
filter — a compact member's dotted render can match an imported or
qualified spelling cross-package, so their exclusion is
package-UNfiltered (any compact unit, any observer package).
Exclusion is CROSS-FILE only: a compact unit's own members stay admitted
at the same-CU rung (probe i16-sameCU: `void main(){} class Base{}
class Usage extends Base{}` compiles — the member is the only same-CU
Base). RED cell (Java-25 release context, cell-22 builder): the unnamed-package pair — compact
`X.java` (`void main(){} class Base{}`) beside unnamed-package
`Usage.java` (`class Usage extends Base`) — the pre-fix same-package HIT
flips to noneOf/abstain; the same-CU compact control keeps its hit.
Also correct cell 21(10)'s stale comment prose (test:2273-2276 — the
comment claims "a compact-file shape" for what is actually a
method-local-in-packaged-file fixture; round-3 finding 1: a fixture
retarget is UNREACHABLE — the shared harness runs release 21, the
compact gate is release-25-gated, and the packaged `demo/Usage`
observer can never see an unnamed-package compact sibling through the
package-equality filter, so the retargeted arm would duplicate cell 48
or pin nothing). Cell 48 carries the compact-filter pin; and make the
stale javadoc claim true (§1.3) — the other scans' javadocs carry no
compact claim to audit (round-1 review finding F8: confirm, don't
rewrite).

### B6 (item 17) — anonymous-body inherited-member shadow (pre-fix FALSE DEFINITE)
FIX SITE (round-1 F1 re-sited, round-2 finding 1 refined): an
anonymous-body site's owner is the `ANONYMOUS_OWNER` marker (minted
exactly when containment passes through an anonymous-class body —
TextLayer16:82-92), and `declarationChain(marker)` matches ONLY types
declared inside an anonymous body — so the walk either collects
nothing (CONTINUE, WBR:965-970) or, when the file declares a type in
ANY anonymous body, walks UNRELATED anonymous bodies' levels and can
fabricate a SHADOWED (WBR:989-993→382-383) that BYPASSES the
clauseAbstained degrade. The fix short-circuits BOTH at the top of
`interleavedOwnerChain` (WBR:956-958 region):
`if (SourceMetadataScanner.isAnonymousOwner(owner)) return new
InterleavedState(false, true, false);` — collect-abstain, skip the
walk; the bit flows through `chain.abstained()` into `clauseAbstained`
(WBR:380-381) and degrades the arm's PROVEN at WBR:393-399 (a definite
SHADOWED from the fallback member consult still stands — the RED cell
must verify it does not fire on the fixture). Round-2 verified: no
wildcard-ladder site declines on the marker today (the four existing
declines are outside the ladder); the arm at WBR:601-605 is the
ladder's only PROVEN producer; no pinned cell drives an
anonymous-body PROVEN (probe I pins abstain; cell 21(1) is
assertDoesNotThrow, unpinned). javac receipt R351-17 (re-run §4, both
arms). OVER-ABSTENTION RESIDUAL (receipted): a holder declaring NO
member Base binds the top-level/same-CU Base in javac — the blanket
abstain turns that javac-correct PROVEN into UNPROVABLE; safe
direction, pinned by a no-member-holder control cell. ADAPTER-SIDE
PROBE (§4, the #301 reachability lesson): confirm pre-fix that the
empty-chain window is reached and the arm PROVENs on the fixture (RED);
the no-anonymous-body control keeps its PROVEN. RED cell at the SEAM
channel (ladder-level verdict PROVEN_CANONICAL → UNPROVABLE), not the
rung channel — the rung abstains pre-fix on every render an
anonymous-body occurrence can have (cell 13 probe I pins
`occurrenceChain.isEmpty()`). STALE-PROSE AUDIT (round-2 finding 5):
the degrade comment at WBR:393-397 (enumerates two reasons — the B6
abstain is the third), `interleavedOwnerChain`'s javadoc (WBR:942-947,
"EMPTY chain … collects nothing"), and `declarationChain`'s javadoc
(WBU:416, "the anonymous-owner window is registered on parent #264")
all describe the window B6 changes — update each.

### B7 (item 18) — cell 17 fixture reach (issue-sanctioned test edit)
Cell 17 (`typeParameterShadowsSuperclassSpelling`): arms 1-3 gain a
same-CU top-level `class Base { public @interface Path {...} }` so the
guard's abstention is discriminated against a same-CU competitor (a
wrong selection hits demo.Base and changes the verdict). Arm 4 keeps its
existing top-level Base (already has one). No production change.

### B8 (item 19) — compact-unit block-local shadow at the same-CU rung
In the same-CU rung's path, before the hit: a LOCAL class named the
spelling whose immediately enclosing block (`innermostEnclosingBlock`)
still contains the occurrence and declared before it ⇒ ABSTAIN (the
in-scope block-local shadows the implicit-class member, JLS 6.4.1);
no such local ⇒ the member hit stands. RED cell (Java-25 release
context): `void main(){ class Base{} class Usage extends Base{} }
class Base{}` abstains where the pre-fix tree returns the member; the
no-local control (`class Usage extends Base{}` with the member) keeps
the member hit. javac receipts i19b/i19c (already run §1).

### B9 (item 20) — declaration-offset header/declaration reads
Retarget the two name-render header readers to POSITIONAL reads:
- `levelInheritedVerdict:482` and `enclosingInheritedScopeType:1601`:
  locate the level via `declarationChain` (unique render match;
  NULL/empty ⇒ abstain, fail-closed) and read
  `headerAtDeclaration(file, chain.get(0).start())`, PRESERVING the
  existing `maskStringLiterals` wrapper at the retarget (round-2
  finding 2: `headerAtDeclaration` returns a raw substring — without
  the mask, a string literal in the header fabricates a clause). The
  retarget is behavior-identical masking-wise to today's reads
  (literals masked, comments NOT stripped); the comment-stripping
  divergence from the D3-T8 sites (WBU:1647-1650) is RECEIPTED on #264
  (a `/* extends X */` comment fabricates a clause pre-existing at
  these sites — the probe demonstrates it pre-fix).
  REACHABILITY AMENDMENT (implementation, probe-verified):
  typeDeclaration's render match equals declarationChain's, and every
  caller null-checks the chain first — the two retargets are
  DEFENSE-IN-DEPTH (behavior-identical on reachable inputs); the LIVE
  exposure of the collision class is the POST-LOOP FALLBACK member
  consult (memberTypeShadowsImportFor — render-keyed, reading the
  WRONG declaration's members over the ambiguous render): the fix
  adds the AMBIGUOUS bit to InterleavedState (set only at the
  null-chain edge) and suppresses the render-keyed member lookup
  inside namesakeOrArmVerdict when set (RED
  receipt: the seam SHADOWED over the collision flipped to UNPROVABLE;
  the render-independent rungs still run). CODE RABBIT ROUND-1 FOLD
  (comment 4996330679, supersedes the round-4 "broader suppression"
  receipt): the suppression is SURGICAL — the in-file namesake rung
  and the explicit-import arm still run, so the arm's PROVEN degrades
  through clauseAbstained BEFORE the same-package rungs can mint a
  definite SHADOWED over an explicit canonical import (JLS 6.4.1
  precedence; the whole-call suppression minted one over a
  cross-file demo.Path namesake — cell 51's cross-file arm pins it,
  RED receipt: expected UNPROVABLE but was SHADOWED).
Sibling sweep over the remaining first-render-match readers, each
unique-render-match with per-reader fail-closed polarity:
- `extendingDeclarationHasSealedModifier` — ambiguous/missing ⇒ false
  (rejecting value);
- `extendingDeclarationIsNonSealed` — ambiguous ⇒ true (treated as
  non-sealed ⇒ the caller's disjunct rejects; never admit over an
  unestablishable modifier read);
- `extendingDeclarationIsLocallyEnclosed` — ambiguous ⇒ true (consumed
  inside an ADMIT condition; true rejects);
- `WildcardBindingSuppliers` typeHeader reads at 195/255/1228/1261
  (round-1 review finding F4 — the static-import prefix hierarchy kind
  resolution and the inherited-member consults; each reads by
  `declaredName()` render where the resolved `(file, declarationStart)`
  is already in hand, and each keeps its existing `maskStringLiterals`
  wrapper). PRE-PUSH FOLD: implemented as IDENTITY reads
  (headerAtDeclaration at the resolved declarationStart) — the
  render-ambiguity premise of the round-2 polarity prescription
  dissolves (no render matching at all); the residual
  declarationStart < 0 path yields "" (the empty-header semantics:
  NON_TYPE at 195/255, the empty-header clear at 1228/1261),
  unreachable for real resolved identities. The prescribed
  polarities are recorded here as the discipline for any future
  render-based re-introduction;
- outside WBU: `InheritedSuperclassResolution.firstSuperclassSpelling`
  (ISR:87-90) and `SpiClauseResolution:74` — RECEIPTED, not fixed
  (DECIDED at plan time, round-3 finding 4, per PLAN-351 round-3
  finding 4's disposition: both carry the colliding-render exposure
  named on the #264 register, tracker-linked); the mandated call-graph
  re-verification of that reachability claim runs during implementation
  (the #301 lesson: round-2's reachability claim was wrong) and a
  contradiction ESCALATES to a plan amendment, not a silent fix.
RED cell: a literal-`$` collision fixture (R351-15 family generalized to
the header read) pins the abstention where the pre-fix tree reads the
wrong header.

## 3. Acceptance cells (RED first)

New cells continue the numbering at 45 in
`WildcardSameCompilationUnitExtendsTest` (file currently ends at 44).
Java-25 cells (B5, B8; C2 edits cell 22 in place) use the cell-22
release-25 builder pattern (pinned Temurin 25.0.5.1+2 at
~/.cache/project-lightpath/jdk-25.0.5.1+2). Every cell names its
line-level defect; every bug-fix cell quotes its RED result in the
commit message. Issue-sanctioned edits to existing cells: cell 9 (B4)
and cell 17 (B7) — named by the #363 sub-issue body; cell 21(10) (B5,
comment-prose correction only — the fixture retarget the parent body
named is DROPPED as unreachable, round-3 finding 1; cell 48 carries
the compact-filter pin) and cell 22 (C2) — named by the PARENT #351
body (item 16 / item 8; item 8 rides PLAN-351 §6's split into this
PR, not the sub-issue's scope list — round-1 review finding F6).

Cell allocation (8 new cells):
- 45: B1 final-superclass (RED flip) + plain control + record/enum
  born-green regression arms;
- 46: B2 switch-group scope (RED) + same-group/arrow/default controls;
- 47: B3 enclosing-edge cyclic guard (RED);
- 48: B5 unnamed-package compact pair (RED, Java-25) + same-CU compact
  control;
- 49: B6 anonymous-body abstain (RED, seam channel) + no-anonymous-body
  control + no-member-holder residual pin;
- 50: B8 compact block-local shadow (RED, Java-25) + no-local control;
- 51: B9 literal-$ render collision (RED — the fallback-consult
  suppression flip; the adapter arm pins the ladder's null-chain
  abstention; the full suite carries the retargets' behavior-identity);
- 52: B9 sweep pins (per-reader polarity arms incl. the
  WildcardBindingSuppliers sites) as one multi-arm cell.
  REACHABILITY AMENDMENT (implementation, probe-verified): the
  per-reader polarity arms are UNREACHABLE by construction — every
  caller of the retargeted readers null-checks the chain first, so an
  ambiguous render never reaches them (a pins-nothing fixture);
  cell 51 pins the one REACHABLE closure (the fallback member
  consult), the full suite pins the retargets' behavior-identity, and
  no cell 52 is cut.

## 4. Probe matrix (all run, none by inspection)

Pinned Temurin 17.0.21.1+2 receipts already run (PLAN-351 §1): R351-10,
-11, -12, -15, -17, i16c, i19b/i19c, same-CU compact control. To run
per item:
- B2's label-scan boundary set: arrow form; `default:` before and
  after the local; empty group; label adjacent to the declaration;
  `case` tokens inside nested braces, string literals, and comments
  (depth shielding, literal masking); PLUS the block-bounds masking
  divergence probe (round-2 finding 3): a brace inside a comment
  before/after the local demonstrates the pre-existing
  `innermostEnclosingBlock` behavior (receipt, not fix);
- B9's masking-parity probes (round-2 finding 2): a `"extends"` string
  literal in a header (masked — no clause) and a `/* extends X */`
  comment (pre-existing fabrication, receipted to #264), run at the
  retarget sites;
- B1's prefix boundary probes: `final` adjacent to the declaration
  (no whitespace), `finalx`/`xfinal` lookalikes, `final` inside an
  annotation argument (mask), `final` inside a comment (strip),
  boundary-length shapes (empty prefix, single-char prefix). RUN
  RECEIPT (pre-push): the in-repo pins are cell 45 arms 5-7
  (comment-strip, annotation-arg mask, the `Final` lookalike —
  case-sensitivity); the `finalx`/`xfinal` and adjacency shapes ride
  the SAME identifier-boundary pattern as the sealed modifier (the
  R351-F7b-probed discipline; both sides' lookarounds are
  structurally identical), and the empty/single-char prefix shapes
  are covered by the declarationPrefix window construction
  (bounded by the last `}`/`{`/`;` — probed by cell 45's plain
  control) — receipted by discipline, not re-probed;
- B5's Java-25 probes on the merged tree (re-run, the tree moved):
  unnamed-package sibling pair, i16c negative, same-CU control, PLUS
  the package-unfiltered arms (round-1 review finding F11): a compact
  member's dotted render matching an imported/qualified spelling from a
  PACKAGED observer (`import X.Base;`-shape / qualified permits token)
  — the pre-fix false DEFINITE, post-fix abstain/null. RUN RECEIPT
  (PRE-PUSH PROBE CENSUS, each gate individually disabled via a
  scratch flag-gate): the SAME-PACKAGE gate is PINNED (cell 48 arm 1
  reds exactly); the crossCuBinaryCollision, permitsEntrySources,
  qualifiedSupertypeIdentity, and resolveDotted gates are
  DEFENSE-IN-DEPTH (51/51 green with each disabled — the census arms
  abstain through independent guards: the static-import prefix cannot
  resolve the implicit class at all). Receipted in cell 48's javadoc;
- B6's adapter-side reachability probe: pre-fix, the empty-chain window
  is reached and the arm PROVENs on the R351-17 fixture (the RED run);
  post-fix UNPROVABLE; controls keep their verdicts (finding F9);
- B6's anonymous-body receipt re-run (R351-17, both arms);
- B9's literal-$ collision fixture javac legality baseline;
- B8's adapter-side reachability probe: confirm the rung is reached
  with the occurrence inside main in a compact unit (the i19b javac
  receipt covers javac; the adapter channel needs its own RED run);
- C2's pre-fix probe run (round-3 finding 2): the retargeted cell-22
  fixture on the pre-fix tree asserts `demo.Base`, and the run names
  the load-bearing exclusion (the §2.C2 receipt: the same-package
  scans' PACKAGE-EQUALITY filter — the method-local filter and both
  ISR compact gates were probed NON-load-bearing).
Boundary-condition discipline (AGENTS): every new index/substring
arithmetic probed for empty, single-char, prefix/suffix-overlap, and
exact-boundary lengths.

## 5. Gates

`make adapter-test` (zero failures), `make java-lint` (zero findings),
`make adapter-coverage` (85% floor) after every item; full trio before
the push. The repo squash-merges; PR against main titled per convention;
`@coderabbitai full review` after pushing; the standing resolution loop
applies.

## 6. Residuals registered on #264 (named probes)

- B6 no-member-holder over-abstention (pinned by control cell 49 arm 3).
- B5 cross-file-only exclusion; the implements-context final-check skip
  rides the existing kind-gaps family.
- B9 outside-WBU `typeHeader` callers (ISR:87-90, SpiClauseResolution:74)
  if receipted rather than fixed.
- The cyclic-guard sites' final-ness out-of-scope receipt (§1.1).
- B9's comment-stripping divergence (a `/* extends X */` comment
  fabricates a clause at the retarget sites — pre-existing, round-2
  finding 2).
- B2's `innermostEnclosingBlock` brace-in-comment block-bounds
  divergence (pre-existing, round-2 finding 3).
(The B6 wrong-chain window is CLOSED by the walk short-circuit — no
separate residual; the no-member-holder over-abstention remains, cell
49 arm 3.)

## 7. Review rounds

- Round 1 (adversarial subagent, 2026-12-20, HEAD 3482020e): 12 findings
  (1 BLOCKER, 2 MAJOR, 6 MINOR, 3 NIT), confidence 68. All folded:
  F1 BLOCKER re-sited B6 onto the `clauseAbstained` degradation seam
  (the rung is unreachable for anonymous-body occurrences; the RED cell
  moves to the seam channel); F4 MAJOR added the four
  `WildcardBindingSuppliers` typeHeader reads to the B9 sweep; F5 MAJOR
  added `qualifiedSupertypeIdentity` to the B5 sweep; F2/F3/F6/F7/F8/
  F10/F11 prose, mask, attribution, and probe fixes. F9's adapter-side
  B6 probe added to §4. Verified clean by the round: the five
  compatibleSuperclassKind sites, both cyclic-guard site semantics, the
  B1/B3/B8 reachability claims, B9 polarities, all four cell fixtures,
  cell numbering. javac probe receipts R351-10/-11/-12/-15/-17 and
  i16c/i16-sameCU/i19b/i19c re-run on this tree (scratch, session temp)
  — all confirmed verbatim.
- Round 2 (adversarial subagent, 2026-12-20, HEAD adfad525): 6 findings
  (1 MAJOR, 3 MINOR, 2 NIT), confidence 86. All 12 round-1 folds
  verified landed correctly. Folded: finding 1 MAJOR refined B6's fix
  to the `interleavedOwnerChain` walk short-circuit (`isAnonymousOwner`
  ⇒ collect-abstain, skip the walk — closes BOTH the PROVEN degrade
  path and the wrong-chain fabricated-SHADOWED exit that bypassed it);
  finding 2 MINOR: B9 retargets preserve the `maskStringLiterals`
  wrapper (raw `headerAtDeclaration` would let a string literal
  fabricate a clause), comment-stripping divergence receipted; finding
  3 MINOR: B2's block-bounds masking divergence receipted with a probe
  (no `innermostEnclosingBlock` masking change in this PR);
  finding 4 MINOR: the four WildcardBindingSuppliers polarities fixed
  in §2.B9 (195/255 ⇒ UNKNOWN; 1228/1261 ⇒ true); findings 5/6 NIT:
  B6/B1 stale-prose audit items named. Round-2 questions 1a/1b/1c and
  Q2-Q5 all verified clean (B6's RED cell can flip; the arm at
  WBR:601-605 is the only PROVEN producer; no pinned cell drives an
  anonymous-body PROVEN). Baseline `make adapter-test` green on the
  untouched tree (2554 + 1 + 335, zero failures).
- Round 3 (adversarial subagent, 2026-12-20, HEAD c3cf25f4): PART A
  all clean (InterleavedState polarity, single caller, full-suite
  anonymous-fixture sweep, all six retarget masks, §-consistency);
  PART B verified B3's insertion order sound (no inProgress
  pre-population needed), B8's fixture mechanics traced (X$1Usage
  render, chain size 1, rung reachable), C2's compact detection safe
  (`void main() {}` satisfies hasUnenclosedMethodDeclaration). 4
  findings folded: finding 1 MAJOR — the cell-21(10) fixture retarget
  was UNREACHABLE (release-21 harness vs release-25 gate; packaged
  observer vs unnamed-package compact sibling); DROPPED in favor of
  the comment-prose correction, cell 48 carries the pin; finding 2 —
  C2 gains the pre-fix probe run naming the load-bearing exclusion,
  §2.C2 reworded (ISR gates, not B5's new WBU exclusion); finding 3 —
  B1's implements-only reach receipted; finding 4 — the ISR/
  SpiClauseResolution branch DECIDED: receipted, call-graph
  re-verification during implementation, contradiction escalates.
  Confidence 88 → READY for the RED phase after these folds.
- Round 4 (pre-push pair, 2026-12-20, HEAD 91b52077): the
  implementation-alignment review (87, FOR-REVISE — production
  faithful at every fix site; 2 MAJOR documentation-fidelity
  findings) and the fresh-eyes review (82, FOR-REVISE). All folded:
  fresh-eyes F1 REFUTED by javac probe (a local declared directly in
  a switch block before any label is PARSE-ILLEGAL — "case, default
  or '}' expected"; the unconditional cap cannot mint a false
  DEFINITE on legal source; receipt in §2.B2); fresh-eyes F3 folded
  into the PRE-PUSH PROBE CENSUS (each B5 gate individually disabled
  via a scratch flag-gate: samePackage PINNED by cell 48 arm 1;
  crossCu/permitsEntry/qualifiedToken/resolveDotted
  DEFENSE-IN-DEPTH — cell 48 arm 3's prose corrected: it abstains
  through the prefix-UNKNOWN path); fresh-eyes F2 (cell 51 javadoc
  vs its RED receipt) rewritten; impl F1 (the cell-21(10) stale
  comment) corrected; impl F2 (B3's cell amendment + the d3f33452
  superseded RED receipt) folded into §2.B3 with the no-force-push
  receipt of record; impl F3/F4/F5 plan folds (C2's load-bearing
  exclusion sentence, B9's broader suppression, the WBS identity-read
  polarity dissolution); fresh-eyes F5 (the B6 nested-containment
  render) receipted with a scanner-level assertion in cell 49 arm 4;
  the duplicate declarationChain computation hoisted (the chain
  computed once in rungGuardsAbstain and shared with the B8 check —
  the perf fold, with a fail-closed null guard documented); the WBR
  degrade comment rewrapped; blockLocalShadowBetween's javadoc names
  the B2 cap; §3's cell-51 line corrected; §4's B1/B5 run receipts
  recorded.
- Round 6 (CodeRabbit round 1 on #369, comment 4996330679, HEAD
  b449d987): 1 Minor finding — the AMBIGUOUS-bit suppression skipped
  the whole namesakeOrArmVerdict call, letting rung 3's cross-file
  same-package namesake mint a fabricated SHADOWED over an explicit
  canonical import (JLS 6.4.1 precedence; the pre-suppression tree
  answered the degraded UNPROVABLE). The round-4 "broader
  suppression, safe-direction" receipt is REFUTED by the interaction.
  Folded TDD: cell 51's cross-file namesake arm (RED receipt: expected
  UNPROVABLE but was SHADOWED), the surgical fix (the bit now skips
  ONLY the render-keyed member lookup inside namesakeOrArmVerdict;
  the namesake rung and the explicit-import arm still run, their
  PROVEN degrading through clauseAbstained before the same-package
  rungs), the InterleavedState javadoc and this plan corrected.
