# PLAN-321 — T-6: qualified-name resolution — the head qualification and the `$`-form discipline

Issue #321 (part of parent #264, the from-scratch decomposition
`SPLIT-264-v2`). Branch `t6-qualified-name-resolution`, cut from
main at the T-5 squash-merge 5609d535. One PR, one squashed commit
off main-after-predecessor; the owner merges.

## 0. Spec basis (verbatim requirements of record)

From the #321 body (the charter):

> **Goal**: JLS 6.5.2 for dotted spellings — the first segment
> resolves as a type in scope (standard precedence, then the
> same-package ambiguity abstention, then the TYPE-IMPORT-ON-DEMAND
> candidates with the accessibility gate, the WHOLE dotted package
> captured (the round-21 fold-1 regex discipline — this body owns
> the on-demand package extraction), and a declared-binary head
> ABSTAINING as present-but-unenumerable); the tail walks DIRECT
> member types; the dotted form is STRUCTURAL (the package
> verbatim, only nesting joins convert; a literal `$` in one
> identifier never converts; the `$`-form is the internal binary
> name — a source `Outer$Base` never names the nested `Outer.Base`,
> the P18 receipt); duplicate full spellings and duplicate
> on-demand prefixes abstain BEFORE any binary consult (R19-1,
> R21-5); the supplier consults consume T-2's tri-state (R10-7 —
> UNREADABLE probes abstain, never prove).

> **Acceptance cells**: the imported-qualifier pair; the literal-`$`
> family (package `a$b`, type `Outer$Base`, the dotted/spelled
> guards, the R20-2 reverse-collision pair); the on-demand head
> family (multi-segment, package-private, binary, ambiguous); the
> duplicate-prefix and duplicate-full-spelling abstentions; the
> PROVEN BASELINE (no competitor anywhere ⇒ the wildcard trusted —
> the ladder's first fully-definite exit, landed here because it
> needs every rung).

> **Pitfalls**: the source-spelling match is the DOTTED FORM ONLY —
> internal binary-name lookups never route through it.

> **Spec basis**: JLS 6.4.1 precedence (on-demand < same-package <
> single-type import < same-CU/inherited < local < in-scope var <
> lambda < catch < pattern; a type-import-on-demand never shadows);
> JLS 6.5.2 (a type head beats a package reading); JLS 6.3 scoping;
> JLS 6.6.1/7.5.x accessibility; the adapter law — a false DEFINITE
> is the primary bug class, abstention is the safe direction,
> incomplete scans are visible.

From the #264 residual register (items this tier owns, noted on
#321's body):

1. **The unhealthy-walk clear window**: the rung-4
   extends-spelling same-package consult inherits rung 3's R11-2
   count discipline but NOT the M-2 health consult, so a rung-4
   clear (and the arm's PROVEN over it) can be computed on an
   unhealthy walk from a decoy unique match. The closure is this
   tier's rung-8 PROVEN baseline gate; the WRONG fix is a
   clear-path health consult (it flips the T-2 receipted
   import-based-definite pins — PLAN-319 §6). Fold: an
   unhealthy-walk decoy fixture cell asserting the rung-8 gate
   blocks the PROVEN.
2. **Rung 4's uniqueness-dependent SHADOWED skips the M-2 health
   gate**: revisit with the rung-8 gate in hand — if the gate
   covers the shape, receipt and close; only add the consult if a
   reachable marker-level observable still differs.
3. **The QUALIFIED extends spelling abstention**
   (`fullUniverseTypeFileInner` arm (i) abstains on any dotted
   spelling until the head qualification lands) — this tier's
   charter.

From `WildcardBindingResolution`'s class javadoc (the T-5 hand-off):

> the remaining supplier consults (the type-on-demand and
> package-on-demand flavors, the binary tri-state) and the PROVEN
> baseline are T-6's.

And `WildcardBindingUniverse.declaredUniverseHealthy`'s javadoc
already names the wiring: "T-6's rung-8 PROVEN block wires against
it; the import-based definite exits and the POSITIVE rung-5 hits
never consult it (a hit is a hit, GROUP D)."

## 1. What exists on main (preflight receipts, tree at 5609d535)

- **The T-4 interim abstain (the primary cut site)**:
  `WildcardBindingUniverse.fullUniverseTypeFileInner` lines ~870:
  `spelling.indexOf('.') >= 0` ⇒ `abstainOf()`, commented "the
  QUALIFIED head qualification is T-6's (PLAN-319 §2.3(i)); fail
  closed". Its simple-spelling ladder (tp-clause CR-1, lexical
  rung, T-5 single-static kind consult, same-CU rung #346,
  single-type import consult with the identity collapse,
  same-package unique) is COMPLETE for the HEAD resolution reuse.
- **The `$`-form discipline is already landed for the DOTTED
  consult** (`resolveDotted` + `dottedFormOf`, lines ~2306/~2376):
  the containment chain joins NESTING levels with dots, each
  identifier VERBATIM (a literal `$` inside one identifier is
  preserved), method-local declarations excluded (no canonical
  name, JLS 6.7), duplicates abstain (R11-2). The P18 receipt is
  already cited in `dottedFormOf`'s javadoc. T-6's cells PIN these
  invariants for the NEW head-qualification path; no re-derivation.
- **The on-demand extraction gap**: the ladder's own
  `singleTypeImportFqns` scan (possessive, whitespace-tolerant,
  literal-masked) exists for single-type imports, and T-5's
  `wellFormedSingleStaticPrefixes` + `malformedStaticImportReasons`
  exist for the static family, but there is NO ladder-grade scan
  of TYPE-IMPORT-ON-DEMAND packages. The only extractor is the
  LEGACY `SourceMetadataScannerTextLayer06
  .extractOnDemandImportPackages` (different grammar: `\\bimport`
  word-boundary anchor, non-possessive tail classes, mixed
  `\\s*\\.\\s*` handling, `{0,64}` iteration cap) consumed by
  `entryDecline`'s canonical-package check and TextLayer09 —
  byte-identical legacy lanes that this tier must NOT touch. The
  #321 body assigns the ladder's on-demand package extraction to
  this tier (the round-21 fold-1 regex discipline: the WHOLE dotted
  package captured).
- **Rung 6's landed arm**: `WildcardBindingSuppliers
  .staticOnDemandSupplierReasons` (the `import static P.*;`
  consult) with the accessibility gate
  (`prefixAccessibleToImporter`, P-k22), the determinate
  declared-member cut (JLS 8.5), and the single-level inherited
  consult. The class javadoc's rung-6 section header already says
  "the type-on-demand/package-on-demand/binary consults are T-6's".
- **Rung 5's binary tri-state machinery** (`WildcardBinaryLookup
  .binaryEntryState` FOUND/ABSENT/UNREADABLE +
  `binaryEntryEnumerable`): the R10-7 discipline's vehicle —
  UNREADABLE probes abstain, never prove. The health-gate reason
  vocabulary (`universeHealthReasons`: `missing_declared_root`,
  `unparsed_declared_file`, `unreadable_binary_input`) is
  memoized per scanner.
- **The value ladder's stub tail**: `adjudicateRaw` lines ~443–459
  — after rung 5's clear, the static-on-demand reasons collect and
  the comment reads "Rungs 6–8 stub ABSTAIN (T-6 owns them). The
  PROVEN no-competitor baseline is T-6's rung 8". This is the
  rung-8 cut site.
- **Test harness**: `WildcardTestHarness` + the per-tier test
  classes (skeleton/entry-gate, binary, same-package, inherited,
  same-CU extends, static kind gate). The extends-arm cells assert
  via `WildcardSameCompilationUnitExtendsTest`-style helpers
  (`abstains(...)`/hit pins over `fullUniverseTypeFile`); the
  value-lane cells assert through the `WildcardBindingSkeletonTest`
  scan-and-facts path.

## 2. Design

### 2.1 The ladder's on-demand package view (`onDemandImportedPackages`, NEW)

In `WildcardBindingResolution`, beside `singleTypeImportFqns`: a
possessive, whitespace-tolerant scan of the COMMENT-STRIPPED,
LITERAL-MASKED source for `import P.*;` — the SAME grammar family
as `singleTypeImportFqns` (the `(?<!…import…)` boundary classes,
`\s*+\.\s*+` joins, every quantifier possessive per the
REVIEW_320 stack-overflow receipt) with the `\.\s*+\*\s*+;`
on-demand tail. Captures:

- the WHOLE dotted package (`import a.b.c.*;` ⇒ `a.b.c`) — the
  round-21 fold-1 discipline: never a partial capture, never a
  `static.`-prefixed pseudo-FQN (the keyword boundary excludes it;
  `import static P.*;` never matches this scan — the static
  supplier consult owns that form);
- a ONE-SEGMENT `import p.*;` is LEGAL (single-segment package) —
  captured, unlike the single-type one-segment error shape;
- deduplicated, whitespace stripped from the capture.

The legacy extractor stays byte-identical for its own lanes; the
ladder's consults consume ONLY the new view. (A same-spelling
cross-check cell pins the two views agree on the simple shapes the
entry gate depends on — defense-in-depth, no legacy edit.)

### 2.2 The head qualification (`qualifiedSpellingResolution`, replacing the arm-(i) abstain)

`fullUniverseTypeFileInner`'s `indexOf('.') >= 0` early abstain is
replaced by a qualified-resolution path, JLS 6.5.2:

**(a) The HEAD resolves as a TYPE in scope, standard precedence.**
Split the spelling at the FIRST dot: head + tail. Resolve the head
by the ALREADY-LANDED simple-spelling machinery at the occurrence
site — in order: the tp-clause CR-1 guard and the lexical rung
(scope-kind-aware), the T-5 single-static TYPE kind consult, the
same-CU rung, the single-type import consult (with the identity
collapse and the distinct-duplicate abstention), and the
same-package unique resolution (R11-2 count; a same-package
AMBIGUITY abstains — two same-package heads in different files is
javac-ambiguous). Reuse is by the EXISTING method bodies
(`fullUniverseTypeFileInner`'s own rungs parameterized on the
HEAD), not a copy — the recursion guard keying
`(file, level, spelling)` already bounds a nested consult.

**(b) The TYPE-IMPORT-ON-DEMAND head candidates.** If the in-scope
ladder misses the head, every on-demand package (the §2.1 view)
that holds a TOP-LEVEL type named head is a candidate — resolved
against the declared universe by `resolveDotted(pkg + "." + head)`
with the accessibility gate (JLS 6.6.1/7.5.1: a package-private
head cross-package errors the CU — the P-k22 gate reused, WIDENED
to the head consult). Multiple DISTINCT candidate declarations ⇒
ABSTAIN (javac ambiguity — R21-5); a declared-binary-only head
(the package resolves, the type exists only as a classfile) ⇒
ABSTAIN as PRESENT-BUT-UNENUMERABLE (the tail cannot be walked);
an UNREADABLE binary probe ⇒ ABSTAIN (R10-7 — never prove).

**(c) The PACKAGE reading.** If the head is not a type in scope,
the spelling may be package-qualified: resolve the FULL dotted
spelling against the declared universe (`resolveDotted` — the
`$`-form discipline: package verbatim, only nesting joins convert).
JLS 6.5.2: a TYPE head beats a package reading, so (c) runs only
after (a)/(b) miss. Duplicate full spellings ⇒ ABSTAIN before any
binary consult (R19-1). A declared-universe miss falls to the
BINARY tri-state: a FOUND binary type matching the full spelling ⇒
ABSTAIN as present-but-unenumerable (its member tail cannot be
walked from a classfile at this tier); UNREADABLE ⇒ ABSTAIN
(R10-7); confirmed ABSENT ⇒ `noneOf()` (the miss is provable under
a healthy universe — the health gate is consulted for the
ABSENT-derived verdicts exactly as rung 3's M-2 discipline).

**(d) The TAIL walk.** Given a resolved head declaration, each tail
segment must name a DIRECT member type of the previous level —
positional containment (`typeContaining` renders, the #349
DIRECT-MEMBERSHIP discipline: a member must sit positionally
inside the RESOLVED declaration; a local class's member rendering
string-equal through a `$`-ordinal collision never counts) with the
accessibility gate per segment (JLS 6.6.1). A missing or
inaccessible tail segment ⇒ ABSTAIN (the CU is error-typed at the
extends clause — fail-closed, probe P-q6). The RESOLVED value of
the whole spelling is the FINAL tail declaration (its
`declaredName` carries the `$`-form — the internal binary name);
the `$`-form is NEVER matched against source spellings (the #321
pitfall: internal binary-name lookups never route through the
source-spelling match).

**(e) The `$`-form guards.** The head/tail split runs on DOTS
ONLY. A literal `$` never splits or joins: package `a$b` stays one
segment (the verbatim-package receipt, cell family Q7); a
top-level `Outer$Base` is ONE identifier — the spelling
`Outer$Base` (no dot) keeps the SIMPLE path, and the spelling
`Outer.Base` never resolves to it (P18); the R20-2 reverse
collision (a real nested `Outer.Base` beside a literal-`$`
top-level `Outer$Base` rendering the same `$`-form
`Outer$Base`) is discriminated POSITIONALLY, never by
`$`-name — the dotted spelling binds the nested one, and the
`$`-form identity comparison stays internal.

### 2.3 Rung 6's remaining supplier consults (the value ladder)

After T-5's `static_on_demand_supplier` collection, at the same
abstention-guard position, `WildcardBindingSuppliers` gains:

- **the TYPE-ON-DEMAND consult** (`import p.Outer.*;` — JLS
  7.5.1's static-free twin): one
  `on_demand_type_supplier:<p.Outer>` reason per prefix whose
  base type supplies (or may supply) the simple name as a type —
  the SAME member/inherited enumeration machinery as the static
  arm (`onDemandSupplierPresent`'s consult, re-anchored on the
  non-static prefix), minus the `staticEligible` gate (JLS 7.5.1
  imports member types regardless of staticness), keeping the
  accessibility gate and the determinate declared-member cut.
- **the PACKAGE-ON-DEMAND consult** (`import p.*;` — every
  on-demand package OTHER than the canonical's own, from the §2.1
  view): a DECLARED top-level type of the simple name in such a
  package ⇒ `on_demand_package_supplier:<p>`; a declared-binary
  hit ⇒ the same reason (present-but-unenumerable is still a
  supplier — javac would bind it ambiguously against the canonical
  wildcard); an UNREADABLE probe ⇒ the reason (R10-7 — abstain,
  never prove); confirmed ABSENT everywhere ⇒ nothing collected.
  Duplicate on-demand prefixes (two packages both supplying) ⇒
  the reasons collect for BOTH (the ambiguity is javac's, the
  abstention rides the marker).
- **the binary tri-state**: both consults consume
  `WildcardBinaryLookup`'s tri-state directly; no new binary
  machinery.

Definite exits still never see these reasons (JLS 6.4.1, P-k13);
the consults run ONLY at the guard.

### 2.4 Rung 8 — the PROVEN baseline

The `adjudicateRaw` stub tail (lines ~443–459) becomes:

1. the T-5 static-on-demand reasons collect (unchanged);
2. the §2.3 type-on-demand and package-on-demand reasons collect;
3. **the gate**: any collected reason (entry-gate UNKNOWN, clause
   abstention, inherited-set abstention, any supplier reason) ⇒
   the existing UNPROVABLE abstention — the wrapper semantics are
   unchanged;
4. **the baseline**: a reason-free fall-through with a HEALTHY
   declared universe (`declaredUniverseHealthy`) ⇒
   `PROVEN_CANONICAL` — every rung proved the absence of every
   competitor class (in-file, same-package source, same-package
   binary, every on-demand supplier), so the wildcard import is
   javac's binding and the wildcard-bound occurrences are TRUSTED
   (no marker). On an UNHEALTHY universe ⇒ UNPROVABLE (the health
   reasons ride the marker through the existing T-2 wrapper merge
   — no new merge path). This is the register's closure of the
   unhealthy-walk clear window: a decoy unique same-package match
   computed on a walk that cannot prove uniqueness can no longer
   stand under a PROVEN, because the PROVEN itself requires the
   healthy-universe proof of absence.

**The rung-4 SHADOWED asymmetry revisit** (register item 2): with
rung 8 in hand, the rung-4 uniqueness-dependent SHADOWED on an
unhealthy walk remains MARKER-ONLY observable (a SHADOWED keeps
the canonical fallback with no marker — identical fact output to
the rung-8-blocked PROVEN's fallback-with-marker EXCEPT the
marker's presence; the rung-8 gate fires only on the
fall-through, never over a definite SHADOWED, per GROUP D "a hit
is a hit"). The revisit conclusion — RECEIPTED in §6 residuals,
no clear-path health consult added (the PLAN-319 §6 warning: it
flips the T-2 receipted import-based-definite pins).

### 2.5 Prose that rides the squash

- `WildcardBindingUniverse` class javadoc + the
  `fullUniverseTypeFile(Inner)` javadoc: the QUALIFIED interim
  boundary sentences REPLACED by the head-qualification ladder
  ((a)–(e) above), the `$`-form structural rule, the R19-1/R21-5
  order, the declared-binary abstention.
- `WildcardBindingResolution` class javadoc: the rung list —
  rung 6's remaining consults and rungs 7–8 filled (T-6), the
  stubbed-rung list emptied, the rung-8 gate sentence (healthy
  universe required, GROUP D exceptions unchanged).
- `WildcardBindingSuppliers` rung-6 section header: "the
  type-on-demand/package-on-demand/binary consults are T-6's" —
  updated to the landed state.
- `declaredUniverseHealthy` javadoc: the "T-6's rung-8 PROVEN
  block wires against it" sentence updated to the landed wiring.
- `dottedFormOf`/`resolveDotted` javadocs: unchanged (already
  truthful); any comment in the touched hunks that still says
  "T-6" as future work audited.

## 3. Acceptance cells (RED first, then minimal GREEN)

New test classes (zero edits to existing cells; new fixtures under
the same source-tree suite discipline):

**`WildcardQualifiedNameResolutionTest`** (the extends-arm
qualification; asserts over `fullUniverseTypeFile`, the
`WildcardSameCompilationUnitExtendsTest` harness style):

- Q1 **the imported-qualifier pair** (a): head via a single-type
  import, tail a direct member — HIT pinning the tail's
  declaration identity; head via single-STATIC TYPE import (the
  T-5 consult feeding the head) — HIT.
- Q2 **the lexical/same-CU head** (a): head as an enclosing-level
  member type / same-CU top-level (the #346 rung feeding the
  head); head shadowed by a block-local class — the lexical
  abstention carries into the qualified path.
- Q3 **the same-package head family** (a): unique same-package
  head — HIT; TWO same-package heads — ABSTAIN (the ambiguity);
  the R11-2 count before the tail walk.
- Q4 **the on-demand head family** (b): multi-segment package
  (`import a.b.*;` + declared `a.b.Head.Tail`) — HIT;
  package-private head cross-package — ABSTAIN (the
  accessibility gate); declared-binary-only head — ABSTAIN
  present-but-unenumerable; two on-demand packages supplying
  distinct heads — ABSTAIN (R21-5 ambiguity).
- Q5 **the package reading** (c): full-spelling
  `resolveDotted`-shaped resolution — HIT; duplicate full
  spellings — ABSTAIN before the binary consult (R19-1); binary
  FOUND — ABSTAIN; binary UNREADABLE — ABSTAIN (R10-7); confirmed
  ABSENT on a healthy universe — NONE (the miss is provable);
  ABSENT on an unhealthy universe — ABSTAIN.
- Q6 **the tail discipline** (d): missing tail segment — ABSTAIN
  (javac error-typed, probe P-q6); tail through a local class —
  ABSTAIN (no canonical name); multi-level tail (Outer.Mid.Leaf)
  — HIT; the DIRECT-membership `$`-ordinal collision shape — the
  local's member never counts.
- Q7 **the literal-`$` family** (e): package `a$b` with
  `import a$b.*;`-free same-package head — the verbatim package
  preserved end-to-end (the relative-classfile `a$b/` spelling
  already pinned by rung 5); top-level `Outer$Base` — the SIMPLE
  spelling resolves it, the DOTTED `Outer.Base` NEVER does (P18);
  the R20-2 reverse-collision pair (nested `Outer.Base` +
  literal-`$` `Outer$Base` top-level) — the dotted spelling binds
  the nested declaration positionally.
- Q8 **the tp-clause head guard**: a head naming the level's own
  type parameter (`class U<T> extends T.Member`) — ABSTAIN
  (error-typed, the CR-1 discipline carried into the qualified
  path).

**`WildcardOnDemandSupplierRungTest`** (the value-lane rungs
6b–8; asserts through the skeleton scan-and-facts path):

- Q9 **the type-on-demand supplier**: `import p.Outer.*;` with a
  declared member type of the simple name — UNPROVABLE with
  `on_demand_type_supplier:p.Outer`; package-private member
  cross-package — no reason (supplies nothing); a FIELD namesake —
  no reason (P-k1b carry-over).
- Q10 **the package-on-demand supplier**: `import other.*;` with
  a declared `other.Path` — UNPROVABLE with
  `on_demand_package_supplier:other`; the CANONICAL's own package
  on-demand import — never a reason (that IS the binding);
  declared-binary-only `other.Path` — the reason
  (present-but-unenumerable); UNREADABLE probe — the reason
  (R10-7); confirmed absent — no reason.
- Q11 **duplicate on-demand prefixes**: two packages both
  supplying — BOTH reasons collect, UNPROVABLE.
- Q12 **the rung-8 PROVEN baseline**: the minimal wildcard-bound
  site — canonical on-demand import, simple occurrence, no
  namesake anywhere, healthy universe ⇒ PROVEN_CANONICAL, the
  wildcard-bound value TRUSTED, NO marker (the ladder's first
  fully-definite fall-through exit).
- Q13 **the rung-8 gate**: the same shape with a clause abstention
  / an inherited-set abstention / a supplier reason / an
  entry-gate UNKNOWN — UNPROVABLE, never PROVEN (each degradation
  cell separately).
- Q14 **the unhealthy-walk clear window closure** (register
  item 1): the decoy fixture — a rung-4 clear computed over a
  missing declared root that hides a second same-package namesake
  — the rung-8 gate blocks the PROVEN (UNPROVABLE with the health
  reason riding the marker). RED at head: the current stub
  abstains (the cell pins the GATE's degrade, so it is green
  trivially until rung 8 lands — the DISCRIMINATING form asserts
  the reason set, the marker, and the fallback; see §7 risks).
- Q15 **the rung-4 SHADOWED asymmetry receipt** (register item 2):
  the uniqueness-dependent SHADOWED on an unhealthy walk — pins
  the MARKER-FREE definite answer (GROUP D) beside Q14's blocked
  PROVEN, closing the revisit with an observable pin rather than
  a health consult.
- Q16 **the GROUP D carry-overs**: an import-based PROVEN and a
  positive rung-5 SHADOWED on an UNHEALTHY universe stay
  definite, marker-free (the rung-8 gate never touches them) —
  the anti-regression cells for the PLAN-319 §6 warning.

Method-name ownership (cell → test method, the plan's own
numbering is the commit split):

- Q1..Q8 → `WildcardQualifiedNameResolutionTest
  .{importedQualifierPairHeadResolves, singleStaticTypeImportHead,
  lexicalHeadMemberResolves, sameCompilationUnitHeadResolves,
  blockLocalHeadAbstains, samePackageHeadUnique, samePackageHeadAmbiguityAbstains,
  onDemandHeadMultiSegment, onDemandHeadPackagePrivateAbstains,
  onDemandHeadBinaryAbstains, onDemandHeadAmbiguousAbstains,
  packageReadingResolves, duplicateFullSpellingAbstains,
  packageReadingBinaryFoundAbstains, packageReadingBinaryUnreadableAbstains,
  packageReadingAbsentHealthyNone, packageReadingAbsentUnhealthyAbstains,
  tailMissingAbstains, tailThroughLocalAbstains, tailMultiLevelResolves,
  tailDirectMembershipCollision, literalDollarPackagePreserved,
  literalDollarSimpleOnly, p18DottedNeverNamesLiteralDollar,
  r20ReverseCollisionBindsPositionally, typeParameterHeadAbstains}`
- Q9..Q16 → `WildcardOnDemandSupplierRungTest
  .{typeOnDemandSupplierReason, typeOnDemandInaccessibleSuppliesNothing,
  typeOnDemandFieldNamesakeSuppliesNothing, packageOnDemandSupplierReason,
  canonicalPackageNeverASupplier, packageOnDemandBinarySupplierReason,
  packageOnDemandUnreadableReason, packageOnDemandAbsentNoReason,
  duplicateOnDemandPrefixesCollectBoth, provenBaselineNoCompetitor,
  gateClauseAbstentionBlocksProven, gateInheritedAbstentionBlocksProven,
  gateSupplierReasonBlocksProven, gateEntryUnknownBlocksProven,
  unhealthyWalkDecoyBlocksProven, rungFourShadowedUnhealthyStaysDefinite,
  importBasedDefiniteUnhealthyStaysDefinite}`

The seam-level helper cells (the §2.1 view) pin
`onDemandImportedPackages` extraction directly:
whitespace-around-dots, deep-dotted, one-segment package,
`static.`-excluded, `import static P.*;`-excluded, dedup —
in `WildcardOnDemandSupplierRungTest` as
`onDemandView*` cells.

## 4. Probes (empirical, never by inspection) — the pinned JDK 17.0.21.1+2

javac ground-truth probes (exit codes + javap, the
`JavacResolverAccuracyTest` discipline), each run BEFORE its
GREEN:

- P-q1 the imported-qualifier pair compiles and binds the tail
  (`javap` shows the `$`-form superclass).
- P-q2 the same-package head ambiguity: javac errors
  "reference to Head is ambiguous".
- P-q3 the package-private head cross-package: javac errors (the
  accessibility gate's ground truth).
- P-q4 the binary head: a classfile-only head — javac compiles the
  import-site but the tail is unenumerable to the adapter
  (present-but-unenumerable receipt).
- P-q5 the on-demand head multi-segment: `import a.b.*;` +
  `a.b.Head.Tail` compiles and binds.
- P-q6 the missing tail: javac errors "not an enclosing class" /
  "cannot find symbol" — the error-typed receipt.
- P-q7 the literal-`$` family: package `a$b` (directory `a$b`)
  compiles; `Outer$Base` source names the literal-`$` top-level
  (P18 re-run at the new path); the R20-2 pair — javap
  discriminates the two bindings.
- P-q8 the on-demand supplier family: `import other.*;` +
  `other.Path` — javac errors "ambiguous" ONLY when the canonical
  wildcard co-imports (the ambiguity ground truth for Q10/Q11);
  the single-import case compiles and binds the canonical.
- P-q9 the rung-8 baseline: the minimal PROVEN shape — javac exit
  0, javap shows the canonical binding; the decoy shape (Q14) —
  javac errors ambiguous (the hidden second namesake wins at
  runtime — the gate's ground truth).
- P-q10 the regex rejected-shape timing: the §2.1 scan on the
  deep-dotted unterminated adversarial input (the REVIEW_320
  probe discipline — possessive failure is linear; run the
  N=1000/N=2000 timing probe, not just the accept cases).

Boundary probes for every new substring/indexOf arithmetic
(AGENTS): empty package (default package + `import` impossible —
the one-segment `import p.*;` cell), single-char segments,
prefix/suffix overlap (`a.b.*` beside `a.*`), exact-boundary
lengths.

## 5. Gates (helios08, sequential)

- `make adapter-test` (zero failures), local pinned JDK.
- `make java-lint` (JDK_BOOTSTRAP= the local pinned 17.0.21.1+2;
  the touched classes' baseline entries refreshed at the fold with
  rationales — `adjudicateRaw` and `fullUniverseTypeFileInner`
  WILL move; refresh to measured, never suppress).
- `make adapter-coverage` on helios08: sync
  `~/p264t5/java-analysis-adapter` to head, `ssh helios08 'bash
  ~/p264t5/gates.sh'` (85% floor; JDK25_BOOTSTRAP pinned digest).
- The Q14/Q15 register-closure receipts ride the EVIDENCE commit.

## 6. Residuals REGISTERED on parent #264 (never re-fixed here)

- **Landed by this tier**: the QUALIFIED extends spelling
  abstention (charter); the unhealthy-walk clear window (the
  rung-8 gate); the rung-4 uniqueness-SHADOWED health asymmetry
  (RECEIPTED CLOSED — Q15 pins the marker-free GROUP D answer;
  no clear-path consult added per the PLAN-319 §6 warning); the
  remaining rung-6 supplier consults and the rung-8 PROVEN
  baseline (the T-5 hand-off).
- **NOT this tier's** (staying on the register, tracked-only or
  another issue's): the ){-walk inner-local-class false-reject
  (12-fold fresh-eyes; tracked-only); the extends-header
  annotated-clause over-decline (#347, MERGED d06416c6 — verified
  in-tier, not re-fixed); the R7-2 memoization follow-up
  (tracked-only; the new consults join its scope); the
  anonymous-owner rung-4 window (tracked-only); the MR-jar /
  leading-slash zip blindness, wildcard-expanded dependency
  entries, legacy `dependencyContains` divergence, TextLayer00
  `$`-to-dot conflation (#342), implicit-class/bodyless namesake
  edges, multi-level inheritance/superinterface FLPATH-5124
  policy work (all standing from T-1..T-5, unchanged).
- **New residuals this tier expects to register** (receipted at
  the EVIDENCE commit): the qualified tail's INHERITED member
  types (a tail segment naming an inherited-not-declared member
  of the head — javac binds it, the adapter abstains; the
  one-level walk could reach it but the DIRECT-members-only
  charter is the #321 body's rule); the binary head's member
  tail (present-but-unenumerable — a classfile-reflective tail
  walk is future work); the unicode-escape dot and non-ASCII
  whitespace in the §2.1 scan (the PLAN-250 §10.3 family — the
  new scan inherits the registered family, not a new gap).

## 7. Risks / confidence

- **Q14's RED discipline**: at head the stub abstains everywhere,
  so the rung-8 cells cannot fail against a "wrong PROVEN" — the
  discriminating pin is the REASON SET + marker + fallback, and
  the true RED is the BASELINE cell (Q12: PROVEN_CANONICAL fails
  at head's UNPROVABLE). Each gate-degradation cell (Q13) is
  RED-able only after Q12's GREEN lands — the cells commit in the
  plan's order, one RED/GREEN pair per finding, per AGENTS.
- **The head-resolution recursion**: reusing
  `fullUniverseTypeFileInner`'s rungs on the HEAD is a recursive
  consult; the `(file, level, spelling)` guard set already bounds
  it (a qualified head consult enters with the HEAD spelling — a
  cyclic `A extends A.B` shape self-guards). Probed at the GREEN.
- **The ladder-order regression risk**: the qualification changes
  ONLY the dotted-spelling path; every simple-spelling verdict
  must be byte-identical (the existing suites are the
  anti-regression net — zero edits, so any flip is a defect).
- **The rung-8 blast radius**: PROVEN fall-through shapes that
  today abstain with markers will TRUST values tomorrow — the
  Q12..Q16 matrix plus the four historical pins (the
  `SpringDataDelegationLadderTest` /
  `FrameworkEntrypointFactsTest` family) must stay green
  untouched; a flipped historical pin means a competitor consult
  is missing, not that the pin is stale.
- **Lint baseline**: both cut-site methods cross thresholds at
  the fold; the PMD-forced extraction pattern (behavior
  identical, placement documented per AGENTS) is budgeted.
