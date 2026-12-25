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
  same-package unique) is reusable for the HEAD resolution
  save for ONE receipted divergence (N8):
  `resolveSamePackageUnique`'s `compatibleSuperclassKind` pairs
  the resolved match against the OCCURRENCE level — an
  extends-arm rule that misfires on a legal interface HEAD
  (javac resolves it; the adapter abstains — the safe
  direction, receipted in §6 and pinned by P-q12/Q18).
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
  .extractOnDemandImportPackages` (possessive throughout per
  REVIEW_300_01, but a DIFFERENT grammar family: the
  `\bimport\s+` word-boundary anchor has NO static-form exclusion —
  `import static P.*;` captures a bogus `static.P` package — and
  its `{0,64}` tail cap and `\\w.*` classes differ from the
  ladder's identifier classes) consumed by `entryDecline`'s
  canonical-package check and TextLayer09 — byte-identical legacy
  lanes that this tier must NOT touch. The #321 body assigns the
  ladder's on-demand package extraction to this tier (the
  round-21 fold-1 regex discipline: the WHOLE dotted package
  captured).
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
ladder's consults consume ONLY the new view. Cross-check
discipline (the review round-1 m8 fold): the two views AGREE on
the non-static shapes (that agreement is pinned by a cell —
defense-in-depth for the `entryDecline` consumption, no legacy
edit), and they DELIBERATELY DIVERGE on the static form (the
legacy `static.P` pseudo-package capture is pinned as the
legacy lane's own receipted behavior, not copied).

### 2.2 The head qualification (`qualifiedSpellingResolution`, replacing the arm-(i) abstain)

`fullUniverseTypeFileInner`'s `indexOf('.') >= 0` early abstain is
replaced by a qualified-resolution path, JLS 6.5.2. The
LOAD-BEARING propagation rule (the review round-1 M2 fold): the
`TypeResolution` tri-state is honored at EVERY stage boundary —
only `noneOf()` (a provable miss) proceeds to the next stage;
**any `abstainOf()` TERMINATES the whole qualified resolution as
`abstainOf()`**, never falling through. An abstaining head (an
unparseable clause, a malformed static import, an UNKNOWN kind
consult, a same-package ambiguity, a declared-binary head, a
duplicate candidate set, an UNREADABLE probe) means the site
cannot be proven error-free — a later package-reading HIT over it
would mint a binding on a javac-error-typed site (the primary bug
class). A cell pins the head-abstain-short-circuit shape
explicitly.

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
`(file, level, spelling)` already bounds a nested consult; the
head consult enters with the HEAD spelling, so a cyclic
`A extends A.B` shape self-guards.

**(b) The TYPE-IMPORT-ON-DEMAND head candidates.** If (a) is
`noneOf()` (a provable miss — NOT an abstention, per the
propagation rule), every on-demand package (the §2.1 view) that
holds a TOP-LEVEL type named head is a candidate — resolved
against the declared universe by a COUNT-EXPOSING tri-state
variant of the dotted consult (`resolveDottedResolution` — the
round-2 N1 fold: `resolveDotted` returns `null` for BOTH
duplicates and misses at `:2329-2332`, erasing the distinction;
the variant returns duplicates ⇒ terminal `abstainOf()`, one ⇒
the hit, none ⇒ `noneOf()`), with the accessibility gate (JLS
6.6.1/7.5.2: a package-private head cross-package errors the
  CU — the P-k22 gate reused, WIDENED to the head consult).
Multiple DISTINCT candidate declarations ⇒ ABSTAIN (javac
ambiguity — R21-5); **the accessibility gate applied
per-candidate is FAIL-CLOSED on the multi-candidate shape (the
round-3 R3-7 receipt)**: with one accessible and one
package-private candidate javac binds the accessible one and
compiles cleanly (on-demand imports silently skip inaccessible
types), while this tier's gate abstains — an accepted
over-abstention receipted in §6 beside the N8 precedent, closed
by a javac-faithful drop rule in a follow-up if a real codebase
produces the shape; a declared-binary-only head (the package
resolves, the type exists only as a classfile) ⇒ ABSTAIN as
PRESENT-BUT-UNENUMERABLE (the tail cannot be walked); an
UNREADABLE binary probe ⇒ ABSTAIN (R10-7 — never prove). All
three are TERMINAL abstentions (the propagation rule).

**(c) The PACKAGE reading.** If (a) and (b) are both `noneOf()`,
the spelling may be package-qualified: resolve the FULL dotted
spelling against the declared universe (`resolveDottedResolution`
— the same tri-state variant; the `$`-form discipline: package
verbatim, only nesting joins convert). JLS 6.5.2: a TYPE head
beats a package reading, so (c) runs only after (a)/(b) miss
cleanly. Duplicate full spellings (INCLUDING the
duplicate-across-two-files shape `resolveDotted` conflates with
a miss) ⇒ ABSTAIN BEFORE `WildcardBinaryLookup` is touched
(R19-1/R21-5). **The ordering is pinned at the SEAM with the
discrimination that exists there (the round-3 R3-1 fold)**:
under a HEALTHY universe with the binary provably ABSENT, the
correct `resolveDottedResolution` answers `abstainOf()` where the
conflating implementation (duplicates ⇒ null ⇒ binary ABSENT ⇒
`noneOf()`) answers `noneOf()` — the cell asserts
abstain-vs-none over `fullUniverseTypeFile`'s `TypeResolution`
(consistent with Q5's seam discipline; the seam has NO reason
channel — `unreadable_binary_lookup` is value-lane vocabulary
collected only by `binaryShadowVerdict` through the explicit
reasons parameter, so a no-reason assertion there would be
vacuous under either implementation). A declared-universe
miss falls to the BINARY tri-state: a FOUND binary type
matching the full spelling ⇒ ABSTAIN as
present-but-unenumerable (its member tail cannot be walked from
a classfile at this tier); UNREADABLE ⇒ ABSTAIN (R10-7);
confirmed ABSENT ⇒ `noneOf()` (the miss is provable under a
healthy universe — the health gate is consulted for the
ABSENT-derived verdicts exactly as rung 3's M-2 discipline; an
unhealthy universe turns the provable miss into an ABSTAIN).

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
  **7.5.2** type-import-on-demand, the review round-1 M7
  correction): one `on_demand_type_supplier:<p.Outer>` reason per
  prefix whose base type supplies (or may supply) the simple name
  as a type — the SAME member/inherited enumeration machinery as
  the static arm (`onDemandSupplierPresent`'s consult, re-anchored
  on the non-static prefix), minus the `staticEligible` gate
  (7.5.2 imports member types regardless of staticness;
  `staticEligible` is 7.5.3/7.5.4's static-only requirement),
  keeping the accessibility gate and the determinate
  declared-member cut (JLS 8.5). The machinery's
  unresolvable-prefix ⇒ supplier-UNKNOWN direction (`return true`)
  is RECEIPTED as deliberate fail-closed: for 7.5.2 an
  unresolvable prefix errors the import line and supplies nothing
  (closer to NON_TYPE), but collecting the reason is the safe
  direction — the divergence is registered in §6, not changed.
- **the PACKAGE-ON-DEMAND consult** (`import p.*;` — JLS
  **7.5.2**'s on-demand form; every on-demand package from the
  §2.1 view): a DECLARED top-level type of the simple name in
  such a package ⇒ `on_demand_package_supplier:<p>`; a
  declared-binary hit ⇒ the same reason (present-but-unenumerable
  is still a supplier — javac would bind it ambiguously against
  the canonical wildcard); an UNREADABLE probe ⇒ the reason
  (R10-7 — abstain, never prove); confirmed ABSENT everywhere ⇒
  nothing collected. Duplicate on-demand prefixes (two packages
  both supplying) ⇒ the reasons collect for BOTH (the ambiguity
  is javac's, the abstention rides the marker). **The canonical
  exclusion is IDENTITY-BASED, never package-based (the review
  round-1 M3 fold, completed at round 2 N2 for the binary
  arm)**: a supplier collects no reason only when what it
  supplies IS the one binding the wildcard would make — a
  DECLARED supplier whose resolved declaration identity equals
  the canonical declaration the wildcard binds (the resolved
  identity comparison); a BINARY supplier whose derived relative
  path equals a canonical FQN's OWN classfile spelling (the
  rung-5 P16 mirror, `binaryShadowVerdict:276-293` — the
  canonical's own classfile is not a competitor, the landed
  precedent). This is what keeps the flagship production shape
  reachable: a jar-supplied canonical (jakarta.ws.rs.Path in a
  dependency) never reasons against itself, so rung 8 CAN fire
  (pinned by the canonical-in-jar cells — the no-reason pin
  `canonicalInJarNeverReasonsAgainstItself` and the PROVEN pin
  `provenBaselineCanonicalInJar`, the R3-4 fold giving the
  no-reason shape its own cell bullet; the canonical's classfile
  spelling in the comparison is derived through the tier's own
  `$`-form discipline — nesting joins convert, so a NESTED
  canonical `p.Outer.Path` probes `p/Outer$Path.class`, never
  `p/Outer/Path.class`, the R3-5 fold, a no-op for the top-level
  canonicals the registry actually carries). A SECOND supplier —
  canonical or not — collects (the jakarta+javax parity pair,
  both on-demand-imported, is javac-ambiguous: BOTH suppliers
  reason).
- **the binary tri-state and path derivation**: both consults
  consume `WildcardBinaryLookup`'s tri-state directly; no new
  binary machinery. The package supplier's binary probe derives
  its relative path from the SUPPLIER package (`p/Path.class`,
  dots-to-slashes, a literal `$` preserved verbatim —
  `a$b/Path.class`; a blank package yields the bare
  `Path.class`), NOT from the occurrence's package (the rung-5
  derivation is occurrence-relative and is NOT reused); the
  arithmetic is boundary-probed per §4 (m10).

Definite exits still never see these reasons (JLS 6.4.1, P-k13);
the consults run ONLY at the guard.

### 2.4 Rung 8 — the PROVEN baseline

The `adjudicateRaw` stub tail (lines ~443–459) becomes:

1. the T-5 static-on-demand reasons collect (unchanged);
2. the §2.3 type-on-demand and package-on-demand reasons collect;
3. **the gate consults THREE independent condition sets (the
   round-1 M1 fold, extended at round 2 by N5)** — the reason
   slot ALONE is insufficient: (i) the slot non-empty (entry-gate
   UNKNOWN, malformed imports, conflicts, rung reasons), (ii)
   the `clauseAbstained` boolean and the interleaved chain's
   abstain state (`chain.abstained()`), which NEVER enter the
   slot today (`adjudicateRaw` :380-381; the arm degrades only
   its own PROVEN at :393-398 — that degradation must extend to
   the rung-8 exit), and (iii) THE UNRESOLVED-OWNER WINDOW (the
   round-2 N5 fold, its round-3 R3-2 completion): the walk
   established NO chain for the site — a BLANK owner (the
   `owner == null || isBlank()` CONTINUE collecting nothing), or
   a non-blank owner whose `declarationChain` is EMPTY or NULL
   (the interleaved walk's empty-chain path — the registered
   #264 residual that was harmless only while the guard
   abstained) — such a site's member/tp/inherited scopes were
   never established, and a PROVEN over them would violate the
   M2 principle; the window collects at the guard (or blocks the
   PROVEN) until a chain is established. The anonymous-owner
   and implicit-class residuals become RUNG-8-RELEVANT here (see
   §6). Either condition ⇒ the existing UNPROVABLE abstention —
   the wrapper semantics are unchanged;
4. **the block-local namesake sensor (the round-1 M6 fold, its
   round-2 N4 plumbing)**: at BODY occurrences a LOCAL class of
   the simple name declared positionally before the occurrence
   inside an enclosing block of the occurrence's method shadows
   the wildcard (JLS 6.3/6.4.1) and NO landed value-lane rung
   senses it (`namesakeDeclarations`'s K90 filter excludes
   locals wholesale). **The occurrence's FILE OFFSET is new
   plumbing** — `AnnotationOccurrence` carries no position
   (`SourceMetadataScannerState.java:981`) and `Site.rawBlock`
   has no base offset; the implementation carries the
   occurrence's block-relative offset plus the block's base
   (`classAnnotationBlock()` is a base-0 slice of
   `structuralSource`, `SourceMetadataScannerState.java:735-737`;
   `MethodInfo` carries `start/end` :753-760) through the Site,
   and the sensor then reuses the extends-lane's
   `blockLocalShadowBetween`/`innermostEnclosingBlock` scope
   arithmetic keyed on that absolute position: a sensed namesake
   (a local of the simple name in the innermost block open at
   the occurrence, declared before it) ⇒ UNPROVABLE (the local
   binds); an unestablishable block scope ⇒ UNPROVABLE likewise.
   At CLASS-HEADER occurrences (`method == null`) the sensor
   SKIPS — a local class is never in scope at a class header.
   **The multi-occurrence rule (the round-3 R3-3 fold)**: the
   adjudication is per-name-per-block while javac binds
   per-OCCURRENCE, and occurrences can straddle a local
   declaration — the CONSERVATIVE rule is that the sensor fires
   (or abstains) when a shadowing local precedes ANY simple
   occurrence in the block, and any multi-occurrence-ambiguous
   shape abstains through the unestablishable-scope catch-all
   (never a PROVEN over a possibly-shadowed occurrence).
   The sensor runs ONLY at this rung — definite exits and
   GROUP D hits never consult it;
5. **the baseline**: both gate conditions clear with a HEALTHY
   declared universe (`declaredUniverseHealthy`) ⇒
   `PROVEN_CANONICAL` — every rung proved the absence of every
   competitor class (in-file member/tp/inherited, the block-local
   sensor's band, same-package source, same-package binary,
   every on-demand supplier), so the wildcard import is javac's
   binding and the wildcard-bound occurrences are TRUSTED (no
   marker). On an UNHEALTHY universe ⇒ UNPROVABLE (the health
   reasons ride the marker through the existing T-2 wrapper
   merge — no new merge path). This is the register's closure of
   the unhealthy-walk clear window: a decoy unique same-package
   match computed on a walk that cannot prove uniqueness can no
   longer stand under a PROVEN, because the PROVEN itself
   requires the healthy-universe proof of absence.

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

New test classes; existing cells are edited ONLY where this plan
SANCTIONS the edit explicitly (the M4 fold, COMPLETED at round 2
N3): rung 8 correctly flips interim-pin cells that assert the
stub abstention — the sanctioned inventory:

1. `WildcardStaticImportKindGateTest
   .fieldOnlyStaticImportUnpoisonsTheGuardShape` (:149-166) —
   flips to PROVEN_CANONICAL with EMPTY reasons; the
   "until T-6's PROVEN baseline" assertion message is refreshed
   (the bot reads messages for stale prose).
2. `GeneratedRouteMediaSurfaceMatrixTest` (:199-201) — the
   stub-abstention reference flips likewise.
3. `WildcardBinaryUniverseTest.canonicalBinaryIdentityIsNotAShadow`
   (:796-843) — the seam arm's "at T-2 the guard abstains"
   UNPROVABLE flips to PROVEN_CANONICAL; the route-observable
   arm's abstention-marker code assertion updates.
4. `WildcardSamePackageNamesakeTest
   .canonicalSamePackageNamesakeIsNotAShadowAtTheSeam`
   (:229-233) — the "at T-3 the guard abstains" UNPROVABLE flips
   to PROVEN_CANONICAL.
6. `WildcardInheritedMemberRungTest.enumAndRecordOwnersAreClear`
   (:1097-1104) — the interface-owner arm's "QUALIFIED
   superinterface spelling abstains at the T-4 interim boundary"
   UNPROVABLE flips to PROVEN_CANONICAL (the head qualification
   resolves the member-free other.Face; the simple-spelling twin
   two cells below pins the same clear — the flip found by the
   §3 audit AT GREEN, added to the inventory with its receipt).
5. `WildcardStaticImportKindGateTest:2389` — PROSE-ONLY: a
   "the guard abstains (T-6's baseline pending)" message on a
   cell whose verdict STAYS UNPROVABLE (the supplier reason is
   permanent) — the message is refreshed, the verdict is not
   (the N9 fold).

BEYOND the inventory: a COMPLETE pre-GREEN audit of every
fall-through UNPROVABLE/marker pin across the wildcard suites
(`WildcardBinaryUniverseTest`, `WildcardSamePackageNamesakeTest`,
`WildcardStaticImportKindGateTest`, `WildcardInheritedMemberRungTest`,
`WildcardBindingSkeletonTest`, `GeneratedRouteMediaSurfaceMatrixTest`,
the SpringData/Entrypoint ladder families), each cell
dispositioned FLIPS/STAYS with its discriminating fact (a
collected reason, an unhealthy fixture, or competitor-free).
Cells outside the audit's flip list that flip at GREEN are
DEFECTS — missing competitor consults, not stale pins.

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
  ABSENT on a healthy universe — NONE (**asserted at the SEAM**
  (`fullUniverseTypeFile`'s `TypeResolution`), never through the
  value lane — every current caller collapses
  `resolved()==null` and `abstain()` identically, so a lane-level
  assertion would pin nothing — the review round-1 i13 fold);
  ABSENT on an unhealthy universe — ABSTAIN.
- Q5b **the head-abstain short-circuit (the M2 propagation
  rule)**: a head whose (a) consult ABSTAINS (malformed static
  import in the CU; UNKNOWN kind; an unparseable clause) while
  the package reading WOULD hit — the whole resolution ABSTAINS
  (never a package-reading HIT over an abstaining head).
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
  `on_demand_package_supplier:other`; the supplier declaration
  that IS the bound canonical — never a reason (the IDENTITY
  exclusion); the JAR-CANONICAL no-reason shape (a
  dependency-jar-supplied canonical classfile beside the
  wildcard — the binary-identity exclusion's no-reason arm, the
  R3-4 bullet); the jakarta+javax parity pair BOTH on-demand
  imported — BOTH reasons collect (the M3 ambiguity cell); a
  declared-binary-only `other.Path` — the reason
  (present-but-unenumerable); an UNREADABLE probe at
  `other/Path.class` — the reason (R10-7); confirmed absent — no
  reason; a literal-`$` supplier package (`a$b`) probing
  `a$b/Path.class` — the verbatim path pin.
- Q11 **duplicate on-demand prefixes**: two packages both
  supplying — BOTH reasons collect, UNPROVABLE.
- Q12 **the rung-8 PROVEN baseline**: the minimal wildcard-bound
  site — canonical on-demand import, simple occurrence, no
  namesake anywhere, healthy universe ⇒ PROVEN_CANONICAL, the
  wildcard-bound value TRUSTED, NO marker (the ladder's first
  fully-definite fall-through exit — the tier's ONE true RED
  cell). The CANONICAL-IN-JAR variant (the N2 flagship shape: a
  dependency-jar-supplied canonical classfile) reaches the same
  PROVEN — the identity exclusion keeps the canonical's own
  classfile from reasoning against itself.
- Q13 **the rung-8 gate**: the same shape with a clause abstention
  / an inherited-set abstention / a supplier reason / an
  entry-gate UNKNOWN — UNPROVABLE, never PROVEN (each degradation
  cell separately; the clause-abstention cell names the
  observable it pins — verdict UNPROVABLE, marker present, no
  slot reason required, since the chain abstention never enters
  the slot — the M1 observable contract). POST-GREEN
  anti-regression cells (m11): they ride the Q12 GREEN/EVIDENCE
  commits, not their own RED.
- Q13b **the block-local namesake sensor (M6/N4)**: a local class
  of the simple name declared before the occurrence in the same
  method — UNPROVABLE with the marker (the local binds); declared
  AFTER the occurrence, in a different method, or in a closed
  block — PROVEN_CANONICAL stands (the scope boundary, JLS 6.3);
  a CLASS-HEADER occurrence beside a method-local namesake —
  PROVEN_CANONICAL (never in scope at the header).
- Q13c **the unresolved-owner gate (N5/R3-2)**: a site whose
  walk established NO chain — BOTH arms separately: the BLANK
  owner, and a non-blank owner resolving to an EMPTY/NULL
  declaration chain — UNPROVABLE at the guard, never PROVEN.
- Q14 **the unhealthy-walk clear window closure** (register
  item 1): the decoy fixture — a rung-4 clear computed over a
  missing declared root that hides a second same-package namesake
  — the rung-8 gate blocks the PROVEN (UNPROVABLE with the health
  reason riding the marker). POST-GREEN: asserts the reason set,
  the marker, and the fallback (the current stub abstains, so the
  cell is green-on-arrival until rung 8 lands — see §7).
- Q15 **the rung-4 SHADOWED asymmetry receipt** (register item 2):
  the uniqueness-dependent SHADOWED on an unhealthy walk — pins
  the MARKER-FREE definite answer (GROUP D) beside Q14's blocked
  PROVEN, closing the revisit with an observable pin rather than
  a health consult.
- Q16 **the GROUP D carry-overs**: an import-based PROVEN and a
  positive rung-5 SHADOWED on an UNHEALTHY universe stay
  definite, marker-free (the rung-8 gate never touches them) —
  the anti-regression cells for the PLAN-319 §6 warning.
- Q17 **the interaction matrix (m9)**: single-type-import head ×
  on-demand head (the (a)-beats-(b) precedence); an INHERITED
  member type as HEAD (the lexical rung's single-level inherited
  consult feeding the qualification); a head naming a type AND a
  package simultaneously (JLS 6.5.2's type-beats-package rule —
  the TYPE reading wins); own package on-demand-imported × a
  same-package head (sound only under the M2 propagation rule).
- Q18 **the round-2 cells**: the duplicate-across-two-files HEAD
  (two files textually declaring the same dotted head — the N1
  count-exposure shape abstains, never reads as a package-miss);
  the INTERFACE head (a same-package interface head of a class
  extends clause — the N8 kind-gate divergence receipt:
  `resolveSamePackageUnique`'s `compatibleSuperclassKind` misfires
  on head consults, the abstention is the receipted safe
  direction at this tier); the duplicate-full-spelling ORDERING
  pin (the R3-1 seam observable: under a healthy universe with
  the binary provably ABSENT, the duplicate answers
  `abstainOf()` — the conflating implementation would answer
  `noneOf()`; asserted at `fullUniverseTypeFile`'s seam, no
  reason vocabulary involved).

Method-name ownership (cell → test method, the plan's own
numbering is the commit split):

- Q1..Q8 → `WildcardQualifiedNameResolutionTest
  .{importedQualifierPairHeadResolves, singleStaticTypeImportHead,
  lexicalHeadMemberResolves, sameCompilationUnitHeadResolves,
  blockLocalHeadAbstains, inheritedHeadResolves,
  samePackageHeadUnique, samePackageHeadAmbiguityAbstains,
  onDemandHeadMultiSegment, onDemandHeadPackagePrivateAbstains,
  onDemandHeadBinaryAbstains, onDemandHeadAmbiguousAbstains,
  onDemandHeadDuplicateAcrossFilesAbstains,
  interfaceHeadKindGateDivergenceAbstains,
  singleTypeImportHeadBeatsOnDemandHead,
  headNamingTypeAndPackageBindsType,
  ownPackageOnDemandWithSamePackageHead,
  headAbstainShortCircuitsPackageReading,
  packageReadingResolves, duplicateFullSpellingAbstains,
  duplicateFullSpellingAbstainsBeforeBinaryLookup,
  packageReadingBinaryFoundAbstains, packageReadingBinaryUnreadableAbstains,
  packageReadingAbsentHealthyNone, packageReadingAbsentUnhealthyAbstains,
  tailMissingAbstains, tailThroughLocalAbstains, tailMultiLevelResolves,
  tailDirectMembershipCollision, literalDollarPackagePreserved,
  literalDollarSimpleOnly, p18DottedNeverNamesLiteralDollar,
  r20ReverseCollisionBindsPositionally, typeParameterHeadAbstains}`
- Q9..Q18 → `WildcardOnDemandSupplierRungTest
  .{onDemandViewAgreesWithLegacyNonStatic, onDemandViewExcludesStaticForm,
  onDemandViewWhitespaceDots, onDemandViewOneSegmentPackage,
  onDemandViewDeepDotted, onDemandViewDeduplicated,
  typeOnDemandSupplierReason, typeOnDemandInaccessibleSuppliesNothing,
  typeOnDemandFieldNamesakeSuppliesNothing, packageOnDemandSupplierReason,
  identityExcludedSupplierNeverReasons, canonicalParityPairCollectsBoth,
  canonicalInJarNeverReasonsAgainstItself,
  packageOnDemandBinarySupplierReason, packageOnDemandUnreadableReason,
  packageOnDemandAbsentNoReason, literalDollarSupplierPackagePath,
  duplicateOnDemandPrefixesCollectBoth, provenBaselineNoCompetitor,
  provenBaselineCanonicalInJar, gateClauseAbstentionBlocksProven,
  gateInheritedAbstentionBlocksProven, gateSupplierReasonBlocksProven,
  gateEntryUnknownBlocksProven, gateUnresolvedOwnerBlocksProven,
  blockLocalNamesakeBlocksProven, blockLocalOutOfScopeStillProven,
  blockLocalOutOfScopeAtHeaderStillProven,
  unhealthyWalkDecoyBlocksProven, rungFourShadowedUnhealthyStaysDefinite,
  rungFivePositiveShadowedUnhealthyStaysDefinite,
  importBasedDefiniteUnhealthyStaysDefinite}`

The seam-level helper cells (the §2.1 view) pin
`onDemandImportedPackages` extraction directly:
whitespace-around-dots, deep-dotted, one-segment package,
`static.`-excluded, `import static P.*;`-excluded, dedup —
in `WildcardOnDemandSupplierRungTest` as
`onDemandView*` cells.

## 4. Probes (empirical, never by inspection) — the pinned JDK 17.0.21.1+2

**RUN RECEIPTS (2026-12-20, the pinned JDK, scratch dir
`/var/folders/.../T/opencode/pq321` — ephemeral per AGENTS document
hygiene):** P-q1 exit 0, javap binds `other.Outer$Base`; P-q2
javac `duplicate class: demo.Head` (the ambiguity abstention);
P-q3 `package Head does not exist` (the inaccessible on-demand
head — 7.5.2 imports only accessible types); P-q4 exit 0 against
the classpath jar (the binary head — present-but-unenumerable);
P-q5 exit 0, javap binds `a.b.Head$Tail`; P-q6 `cannot find
symbol: class Base`; P-q7a the `a$b` package compiles; P-q7b the
literal-`$` simple spelling compiles; P-q7c `package Outer does
not exist` (P18 — the dotted spelling never names the literal);
P-q7d CONTROL exit 0 binding the NESTED `demo.Outer$Base` and the
CO-PRESENCE erroring (the duplicate-binary-name clash — see the
§6 residual); P-q8a `reference to Path is ambiguous — both
other.Path and jakarta.ws.rs.Path`; P-q8b the single wildcard
compiles; P-q9a the baseline shape compiles; P-q9b the same-package
namesake WINS over the wildcard (exit 0 — the decoy's ground
truth: rung 3's SHADOWED direction, the rung-8 gate's unhealthy
arm); P-q11 `reference to Path is ambiguous` (the parity pair);
P-q12 exit 0, javap binds `demo.Head$Base` (the N8 divergence
ground truth: javac resolves the interface head the adapter
receipts-abstains); P-q10 the §2.1 scan at N=2000 segments: the
unterminated rejection 3 ms, the terminated accept 0 ms
(possessive failure linear, the REVIEW_320 discipline); the R3-7
multi-candidate probe exit 0 binding `c.d.Head$Tail` (javac binds
the accessible candidate; the adapter's per-candidate fail-closed
abstains — the receipted over-abstention).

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
- P-q11 the two-wildcard parity shape (the N10 fold): `import
  jakarta.ws.rs.*; import javax.ws.rs.*;` over a `@Path` site —
  javac errors "reference to Path is ambiguous" (the Q10 parity
  cell's ground truth; P-q8's single-vs-wildcard shape stays).
- P-q12 the interface-head divergence (the N8 ground truth):
  `class U extends H.Tail` with same-package `interface H` —
  javac RESOLVES the head (exit 0), the adapter abstains; the
  receipt records the safe-direction divergence.

Boundary probes for every new substring/indexOf arithmetic
(AGENTS): empty package (default package + `import` impossible —
the one-segment `import p.*;` cell), single-char segments,
prefix/suffix overlap (`a.b.*` beside `a.*`), exact-boundary
lengths, the SUPPLIER path derivation's own boundaries
(`other/Path.class`, the literal-`$` `a$b/Path.class`, the blank
package's bare `Path.class` — the m10 fold), and the N4
OCCURRENCE-OFFSET arithmetic (block base + block-relative
offset ⇒ absolute position; the header base-0 case; an
occurrence at the block's start/end; the multi-occurrence
disambiguation of R3-3 — the R3-6 fold).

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
  new scan inherits the registered family, not a new gap); the
  7.5.2 unresolvable-prefix fail-closed divergence (the M7
  receipt — the reason collects where the import would error and
  supply nothing; the safe direction, kept deliberately); the
  block-local sensor's PRECISION band (M6, CORRECTED at the
  fresh-eyes fold: the plain-local scope check SENSES
  lambda-body and anonymous-body namesakes positionally —
  scratch-probed on the pinned JDK, both variants fire the
  sensor (the brace-depth isLocalType classification covers
  them; the reviewer's not-reproduced MAJOR-1); the residual
  band is only the IMPLICIT-CLASS anonymous-body shapes where
  isLocalType excludes AND the owner chain is unestablishable
  — already abstained by the unresolved-owner gate); the INTERFACE-head kind-gate
  divergence (N8: `resolveSamePackageUnique`'s
  `compatibleSuperclassKind` pairs the HEAD against the
  occurrence level — a legal interface head of a class extends
  clause abstains where javac resolves; the safe direction,
  receipted by P-q12/Q18, closed by a head-vs-tail kind-gate
  split in a follow-up if a real codebase produces the shape);
  the MULTI-CANDIDATE ACCESSIBILITY over-abstention (R3-7: one
  accessible + one package-private on-demand head candidate —
  javac binds the accessible one and compiles cleanly, the
  adapter's per-candidate fail-closed gate abstains; receipted
  beside the N8 precedent, same follow-up trigger; the javac
  ground truth of this receipt is PROBED — exit 0 binding
  `c.d.Head$Tail`); the NESTED-CANONICAL CLASSFILE-SPELLING
  residual (the implementation-review MAJOR-2 fold:
  `classfileSpellingOf` derives only the TOP-LEVEL reading of
  a canonical FQN — a nested canonical's
  `p/Outer$Path.class` is not derivable from its dotted FQN
  without resolution, so a nested canonical's own jar
  classfile REASONS against itself instead of being excluded —
  over-abstention, the safe direction, a no-op for the
  top-level canonicals the registry actually carries; closed by
  resolving the canonical through the declared universe in a
  follow-up); the R20-2 CO-PRESENCE residual (P-q7d: a literal-`$` top-level
  `Outer$Base` beside a real nested `Outer.Base` in one
  compilation is error-typed at javac — the duplicate binary
  name `demo.Outer$Base`; the adapter's positional binding
  resolves the nested one for the dotted spelling, but the
  CU-level clash itself is not sensed by the extends arm — a
  follow-up candidate, fail-closed direction today because the
  clash requires the unusual literal-`$` declaration); the
  ANONYMOUS-OWNER and IMPLICIT-CLASS windows become
  RUNG-8-RELEVANT (N5: the unresolved-owner gate abstains them —
  the previously marker-only residuals now gate the PROVEN; the
  underlying chain-establishment fixes stay registered on
  #264); the STATIC-ON-DEMAND head OVER-ABSTENTION (the
  fresh-eyes MAJOR-3 fold: the (b') stage abstains where
  javac binds the static member type — a follow-up could
  resolve through the T-5 kind consult's declaring-type
  machinery); the JAVA.LANG head suppliers (INFO-3:
  unconsulted in the qualified ladder; the miss direction
  abstains downstream); the innermostEnclosingBlock REMASKING
  (fresh-eyes MINOR-4 — joins the R7-2 memoization scope).

## 7. Risks / confidence

- **Call-site blast radius (the M5 fold)**: the qualification
  changes the DOTTED-spelling path only; every simple-spelling
  verdict must be byte-identical (the existing suites are the
  anti-regression net — edits only per §3's sanctioned
  inventory). The four landed callers that pass extends-clause
  names which can be DOTTED today (all blocked by the
  `indexOf('.') >= 0` abstain at `WildcardBindingUniverse:870`):
  1. `firstNameVerdict` (~:531) — rung 4's inherited consult: a
     qualified extends in the owner chain abstains today,
     resolves tomorrow ⇒ rung-4 SHADOWED verdicts that today
     collect abstentions. Existing rung-4 cells re-audited at
     the GREEN.
  2. `lexicalScopeType`'s enclosing consult (~:1417).
  3. `WildcardBindingSuppliers.prefixHierarchyKindResolving`
     (~:220) — a qualified extends in the prefix hierarchy turns
     UNKNOWN kind decisions into TYPE/NON_TYPE, changing
     entry-gate effective-import inputs — the T-5 cells
     re-audited at the GREEN.
  4. `WildcardBindingSuppliers.onDemandSupplierPresent`
     (~:1249) — a qualified extends in the supplier base shrinks
     a collected reason ⇒ shapes that abstain today can reach
     rung 8; the Q13 gate cells own the safety.
  All four are accuracy gains; each lane's kind gates
  (`WildcardBindingUniverse:547-559`) and accessibility gates
  (`WildcardBindingSuppliers:1208-1212`) apply to the newly
  resolved values unchanged.
- **The RED discipline (the m11 fold)**: Q12 is the tier's ONE
  true RED cell (PROVEN_CANONICAL fails at head's UNPROVABLE
  stub). Q13-Q17 are POST-GREEN anti-regression cells riding the
  Q12 GREEN/EVIDENCE commits — at head the stub abstains, so
  they are green-on-arrival and record no RED; their
  discrimination is fault-injection (delete a gate condition ⇒
  the cell fails) receipted at the EVIDENCE commit. The
  qualification cells Q1-Q8/Q5b are RED in the ordinary way
  (the interim abstain IS the failing expectation).
- **The head-resolution recursion**: reusing
  `fullUniverseTypeFileInner`'s rungs on the HEAD is a recursive
  consult; the `(file, level, spelling)` guard set already bounds
  it (a qualified head consult enters with the HEAD spelling — a
  cyclic `A extends A.B` shape self-guards). Probed at the GREEN.
- **The ladder-order regression risk**: the qualification changes
  ONLY the dotted-spelling path; every simple-spelling verdict
  must be byte-identical (the existing suites are the
  anti-regression net — zero edits outside §3's inventory, so any
  other flip is a defect).
- **The rung-8 blast radius**: PROVEN fall-through shapes that
  today abstain with markers will TRUST values tomorrow — the
  Q12..Q17 matrix plus the four historical pins (the
  `SpringDataDelegationLadderTest` /
  `FrameworkEntrypointFactsTest` family) must stay green
  untouched; a flipped historical pin outside the §3 inventory
  means a competitor consult is missing, not that the pin is
  stale.
- **Lint baseline**: both cut-site methods cross thresholds at
  the fold; the PMD-forced extraction pattern (behavior
  identical, placement documented per AGENTS) is budgeted.

## 8. The adversarial PLAN review ROUND 1 (subagent, at f8dcc14d) — the resolution rows

Verdict of record: "Implementable as written: NO — 7 MAJOR, 4
MINOR, 2 INFO; three independent false-DEFINITE holes." All 13
findings verified against the code before folding (M1: the
`clauseAbstained` boolean at `adjudicateRaw:380-381` and the
arm-only degradation at `:393-398`; M3: `entryDecline`'s
`anyMatch` over the canonical SET at `:554-560`; M4: the interim
pin at `WildcardStaticImportKindGateTest:149-166` read in full;
M6: `namesakeDeclarations`'s K90 local filter read in full;
M7: `staticEligible` and the `return true` unresolvable-prefix
arm read in full; m8: the legacy extractor read possessive with
the `static.P` capture).

- **M1 (the rung-8 gate reads a reason never collected) —
  FOLDED**: §2.4 step 3 now gates on BOTH the slot and the
  `clauseAbstained`/chain-abstain state; Q13's clause cell names
  the M1 observable contract (verdict + marker, no slot reason
  required).
- **M2 (abstain-vs-miss propagation unspecified) — FOLDED**: §2.2
  carries the load-bearing propagation rule (only `noneOf()`
  proceeds; any abstention terminates); Q5b pins the
  short-circuit shape.
- **M3 (package-based canonical exclusion mints PROVEN over the
  parity pair) — FOLDED**: §2.3's exclusion is IDENTITY-BASED;
  Q10 gains the parity cell; ownership list gains
  `canonicalParityPairCollectsBoth`.
- **M4 ("zero edits" unsatisfiable) — FOLDED**: §3 sanctions and
  inventories the interim-pin flips
  (`fieldOnlyStaticImportUnpoisonsTheGuardShape` +
  `GeneratedRouteMediaSurfaceMatrixTest:199-201`); §7 draws the
  any-other-flip-is-a-defect line.
- **M5 (sibling sweep incomplete) — FOLDED**: §7's call-site
  blast radius enumerates the four dotted-passing callers with
  their verdict migrations and re-audit lanes.
- **M6 (the block-local namesake unsensed at rung 8) — FOLDED**:
  §2.4 step 4 adds the occurrence-position sensor reusing the
  extends-lane scope machinery; Q13b pins both directions; §6
  receipts the precision band.
- **M7 (JLS 7.5.2 correction + unresolvable-prefix divergence) —
  FOLDED**: §2.3 corrected and receipted; §6 registers the
  divergence.
- **m8 (preflight mis-description + cross-check scoping) —
  FOLDED**: §1 corrected (the legacy extractor IS possessive; the
  real gap is the static-form capture); §2.1 scopes the
  agreement cell to non-static shapes and pins the divergence.
- **m9 (missing interaction cells) — FOLDED**: Q17 + the
  `inheritedHeadResolves`,
  `singleTypeImportHeadBeatsOnDemandHead`,
  `headNamingTypeAndPackageBindsType`,
  `ownPackageOnDemandWithSamePackageHead` methods.
- **m10 (supplier path arithmetic unprobed) — FOLDED**: §2.3
  names the supplier-relative derivation; §4 adds its boundary
  probes; Q10 gains the literal-`$` path pin.
- **m11 (Q13/Q14 RED labeling vs AGENTS) — FOLDED**: §7's RED
  discipline rewritten — Q12 is the sole true RED; Q13-Q17 are
  post-GREEN fault-injection-receipted cells.
- **i12 (helios08 path) — KEPT**: `~/p264t5` is the owner's
  standing instruction for this decomposition's coverage lane;
  re-confirm at the EVIDENCE commit.
- **i13 (Q5 pins nothing at the lane) — FOLDED**: Q5 asserts at
  the seam, stated in the cell.

## 9. The adversarial PLAN review ROUND 2 (subagent, at acf69ae3) — the resolution rows

Verdict of record: "9/13 folds closed; 4 half-closed hiding 3 new
MAJORs; 5 fresh MAJORs; implementable as written: NO; confidence
92%." All N-findings verified against the code before folding
(N1: `resolveDotted:2329-2332` read — duplicates and misses both
`null`; N2: the jar-canonical shape and the rung-5 P16 mirror
`binaryShadowVerdict:276-293` read; N3: the two flip cells read
in full; N4: `AnnotationOccurrence`'s position-less record and
`classAnnotationBlock`'s base-0 slice read; N5:
`interleavedOwnerChain`'s empty-chain CONTINUE read).

- **N1 (resolveDotted erases duplicate-vs-miss) — FOLDED**:
  §2.2 (b)/(c) name the count-exposing `resolveDottedResolution`
  variant; Q18 pins the duplicate-across-files head and the
  before-binary ordering contract (SUPERSEDED at §10 R3-1: the
  ordering pin's original no-reason mechanism was vacuous at the
  seam and is replaced by the abstain-vs-none discrimination).
- **N2 (identity exclusion undefined for binary suppliers) —
  FOLDED**: §2.3's exclusion gains the binary-identity rule (the
  rung-5 P16 mirror); the canonical-in-jar PROVEN cell lands
  (`provenBaselineCanonicalInJar`,
  `canonicalInJarNeverReasonsAgainstItself`).
- **N3 (sanctioned inventory incomplete) — FOLDED**: §3's
  inventory now carries five entries (the two confirmed flips,
  the two round-2 flips, the :2389 prose-only refresh) plus the
  mandatory COMPLETE pre-GREEN audit directive with the
  flips-are-defects-outside-the-list rule.
- **N4 (occurrence position does not exist in the inputs) —
  FOLDED**: §2.4 step 4 specifies the plumbing (block-relative
  offset + block base through the Site;
  `classAnnotationBlock`'s base-0 slice, `MethodInfo`'s
  start/end) and the header-skip rule; Q13b gains the
  header-variant cell.
- **N5 (unresolved-owner window reaches rung 8) — FOLDED**: §2.4
  step 3 gains condition (iii) — the empty/NULL chain collects
  at the guard; `gateUnresolvedOwnerBlocksProven` cell; §6
  receipts the anonymous-owner/implicit-class rung-8 relevance.
- **N6 (wrong JLS cites at the sibling sites) — FOLDED**: both
  remaining 7.5.1 cites corrected to 7.5.2.
- **N7 (Q16 rung-5 half orphan) — FOLDED**:
  `rungFivePositiveShadowedUnhealthyStaysDefinite` added.
- **N8 (interface-head kind-gate divergence) — FOLDED**: §1's
  "COMPLETE" claim corrected; §6 receipt; P-q12 + Q18
  `interfaceHeadKindGateDivergenceAbstains` cell.
- **N9 (stale :2389 assertion message) — FOLDED**: §3 inventory
  entry 5 (prose-only refresh).
- **N10 (no parity probe) — FOLDED**: P-q11.

Round-2's own reserve (the N3 full-flip inventory sampled, not
completed) is discharged by §3's mandatory COMPLETE pre-GREEN
audit — the audit is a plan step with a receipt, not a
round-3 obligation.



## 10. The adversarial PLAN review ROUND 3 (subagent, at 0cc68b34) — the resolution rows

Verdict of record: "8/10 round-2 folds closed; N1 and N5
half-closed by one clause each — two new MAJORs; five fresh
MINORs; implementable as written: NO; confidence 91%; both
MAJORs are one-paragraph plan edits, no architectural rework."
All R3-findings verified against the code before folding (R3-1:
`TypeResolution`'s reason-less contract at
`WildcardBindingUniverse:783-796` and
`unreadable_binary_lookup`'s single collection point at
`:267-272`/`adjudicateRaw:433-435` read; R3-2: the blank-owner
CONTINUE at `:956-958` read).

- **R3-1 (the N1 ordering pin was vacuous at the seam) —
  FOLDED**: §2.2(c) and Q18 now pin the abstain-vs-none
  discrimination under a healthy universe with the binary
  provably ABSENT (the conflating implementation answers
  `noneOf()`, the correct one `abstainOf()`); the
  unreadable-entry/no-reason mechanism is dropped (the seam has
  no reason channel — the pin would have passed under either
  implementation).
- **R3-2 (condition (iii) excluded the blank-owner path) —
  FOLDED**: §2.4 step 3 condition (iii) now reads "the walk
  established NO chain — a BLANK owner, or a non-blank owner
  whose declarationChain is EMPTY or NULL"; Q13c exercises both
  arms separately.
- **R3-3 (multi-occurrence sensor rule) — FOLDED**: §2.4 step 4
  gains the conservative per-block rule (a shadowing local
  preceding ANY occurrence fires; ambiguous shapes abstain
  through the unestablishable-scope catch-all).
- **R3-4 (`canonicalInJarNeverReasonsAgainstItself` orphan) —
  FOLDED**: the Q10-family bullet names the no-reason pin beside
  the PROVEN pin.
- **R3-5 (the FQN→classfile conversion unstated) — FOLDED**: the
  identity comparison derives the canonical's classfile spelling
  through the `$`-form discipline (`p/Outer$Path.class` for a
  nested canonical; a no-op for registry top-level canonicals).
- **R3-6 (offset-arithmetic probes missing) — FOLDED**: §4 adds
  the N4 occurrence-offset boundary probes (base-0 header, block
  start/end, multi-occurrence disambiguation).
- **R3-7 (multi-candidate accessibility underspecified) —
  FOLDED**: §2.2(b) specifies the fail-closed per-candidate rule
  and §6 receipts the over-abstention beside the N8 precedent.

Round-3's fresh-pass items (rung-8 gate completeness walk,
Q-matrix consistency, N2 computability, AGENTS compliance) all
verified CLEAN — no findings. Round-3's reserves (the §3
complete pre-GREEN audit is execution-time; R3-7's javac ground
truth probed rather than asserted) are carried as plan steps
(§3 audit directive; P-q12-family probe extension at GREEN).

## 11. The adversarial PLAN review ROUND 4 (subagent, at 4b04c853) — LOOP CLOSED

Verdict of record: "no MAJOR findings; one MINOR residue
(R3-4's fold claimed a §3 cell bullet never added) and two
INFOs; LOOP-CLOSE: YES; confidence 93%." Folded at this head:
the R3-4 one-liner (the Q10 jar-canonical no-reason bullet),
the §9 N1 row's supersession note, and the §6 R3-7 probe-carry
note (the multi-candidate accessibility ground truth is probed
at GREEN — a P-q12-family extension, never dispositioned by
inspection). The loop's four rounds: 13 + 10 + 7 + 1 findings,
all dispositioned; the fresh-pass convergence (round 3 CLEAN,
round 4 CLEAN) and the 93% verdict satisfy the standing loop's
termination condition. Execution-time obligations the plan now
owns: the §3 COMPLETE pre-GREEN flip audit, and the GREEN-time
probes (P-q1..P-q12 family + the R3-7 extension).

## 12. The implementation-review round 1 (subagent, at 4f3e242e) — the resolution rows

Verdict of record: "implementation-aligns-with-plan: NO — 5 MAJOR,
5 MINOR, 4 INFO; confidence 88%." All findings folded at this
round:

- **MAJOR-1 (seven promised cells missing)** — FOLDED: the six
  §2.1 view cells (`onDemandView*`) and
  `gateInheritedAbstentionBlocksProven` ADDED to
  `WildcardOnDemandSupplierRungTest`; the §3 ownership list's
  `blockLocalOutOfScopeStillProven` reconciled by receipt (its
  four arms live inside `blockLocalNamesakeBlocksProven` —
  the fold is receipted here rather than a duplicate method
  minted).
- **MAJOR-2 (the R3-5 fold not implemented, a false receipt
  citation)** — FOLDED: the honest receipt ADDED to §6 (the
  nested-canonical classfile-spelling residual); the
  `classfileSpellingOf` javadoc now cites the real location.
  The §2.3/§10 R3-5 wording is corrected by this receipt: the
  top-level reading is exact for the registry's canonicals and
  the nested shape over-abstains (the safe direction).
- **MAJOR-3 (the head-as-type binary reading unprobed ⇒ a false
  provable miss)** — FOLDED: the split-point probe loop now
  starts at k=0 (the head-as-default-package-TYPE reading —
  `Outer.Tail` with a binary `Outer.class` abstains
  present-but-unenumerable); the $-form members live in the
  top-level classfile, so the k=0..n-1 top-level probes cover
  every reading; pinned by the new
  `packageReadingBinaryNestedHeadAbstains` cell.
- **MAJOR-4 (stale future-tense "T-6" prose the §2.5 fold
  promised replaced)** — FOLDED: the three sites refreshed (the
  WBR rung-4 bullet, the WBU class-javadoc T-2 boundary
  sentence, the WBS staticOnDemandSupplierReasons tail).
- **MAJOR-5 (EVIDENCE obligations)** — the coverage lane
  re-runs at the fold head (the 14:41 helios08 run covered the
  pre-fold tree and is receipted as the dry run). The
  FAULT-INJECTION RECEIPTS are RUN at the fold head (each gate
  condition deleted in turn, its discriminating cell re-run):
  injection 1 (drop the slot-emptiness condition) makes
  `gateSupplierReasonBlocksProven` fail; injection 2 (drop
  `clauseAbstained`) makes `gateClauseAbstentionBlocksProven`
  fail; injection 3 (drop `chainEstablished`) makes
  `gateUnresolvedOwnerBlocksProven` fail; injection 4 (drop the
  block-local sensor) makes `blockLocalNamesakeBlocksProven`
  fail; injection 5 (drop the health gate) makes
  `unhealthyWalkDecoyBlocksProven` fail; injection 6 (revert the
  k=0 split probe) makes `packageReadingBinaryNestedHeadAbstains`
  fail. The Q14 register-closure receipt is injection 5 (the
  decoy cell pins the gate's degrade — the unhealthy-walk
  clear-window closure); the Q15 receipt is structural (the gate
  sits inside the `definite == null` block and can never touch a
  definite — the rung-4 SHADOWED cell stays green under every
  injection).
- **MINOR-6 (the flip audit ran AT GREEN, not pre-GREEN)** —
  RECEIPTED: the deviation is this §12 row; the audit's purpose
  (FLIPS/STAYS with discriminators preserved) was served at
  GREEN — every observed flip was dispositioned before the
  push, and the stale-pin-vs-missing-consult discrimination was
  exercised on the 19 observed flips (13 outside the
  inventory, all javac-faithful).
- **MINOR-7 (the false keyword-dot javadoc)** — FOLDED: the
  `onDemandImportedPackages` javadoc now states the
  `static.P` capture and the per-consumer filters.
- **MINOR-8 (stale prose in untouched production files)** —
  FOLDED: the EntrySurfaceCoverageLedger runtime string,
  FrameworkRouteScanning, AnnotationSurfaceWildcard (three
  sites), and WildcardBinaryLookup refreshed.
- **MINOR-9 (stale assertion messages)** — FOLDED: the two
  WildcardInheritedMemberRungTest messages now carry the
  current rationale (the binary-only superclass's
  present-but-unenumerable abstention).
- **MINOR-10 (`declarationEndOf` fail-open)** — FOLDED: the
  sentinel is -1 and the tail walk ABSTAINS on it (never an
  unbounded positional bound).
- **INFO-11..14** — noted: the sensor's textual-scan divergence
  from §2.4's plumbing sketch is receipted by the M6 precision
  band (§6); INFO-12's sentence flow fixed with MAJOR-4;
  binaryLookupHit/binaryLookupState consolidation left for the
  R7-2 follow-up family; the slot-inheritance over-abstention
  noted as the pre-existing wrapper semantics (safe direction).

## 13. The rebase onto main (cb076fe3) — receipts

origin/main advanced past the T-5 base while this tier was in
review: d7b3cdf3 (#302 docs carrier + the AGENTS parser-selection
ruling) and cb076fe3 (#342 — the TextLayer00 one-sided `$`-to-dot
conflation fix, PR #364). The branch REBASED onto cb076fe3
(clean — no conflict hunks; the #342 lanes
(declared-type-candidate machinery) and this tier's lanes (the
wildcard-binding ladder) are disjoint).

**The AGENTS parser-selection ruling compliance (the 2026-12-18
owner ruling):** this tier's new scans are IMPORT-LINE matching
(`onDemandImportedPackages`, the type-on-demand prefix scan —
the same grammar family as the landed `singleTypeImportFqns`
and `staticOnDemandSupplierReasons` scans) and one TOKEN scan
(`@simpleName` with an identifier boundary, in the block-local
sensor) — import-line matching and token scans are not Java
SYNTAX parsing and are exempt from the javac-first ruling; no
new regex parses declarations, signatures, type parameters, or
modifiers. The ruling's javac-first discipline governs any
future syntax-parsing work this tier's residuals might spawn
(the classfile-reflective tail walk, the CU-level clash sensor).

> **SUPERSEDED (owner ruling, 2026-12-24, receipted in AGENTS.md and
> #403):** the import-line exemption above is REVOKED. Import facts
> also derive from javac parse (`ImportTree`); the textual import
> matchers named here are migration candidates (#403 carries the
> ImportTree probe receipts and the migration scope). This section is
> a HISTORICAL receipt of the tier's original compliance reading —
> do not apply it to new work.

The #342 `typeContaining` change is behavior-preserving for this
tier's consumers (the ContainingName record is additive; the
rendering construction is unchanged), and the new
`typeContainingJoins` accessor is the #342 lane's own — the
tail walk's `$`-form filters keep the #349 positional
discipline.

## 14. The fault-injection incident — the methodology lesson receipt

The §12 fault-injection receipts were run against a DIRTY tree
(the fold fixes uncommitted), and each injection's cleanup used
`git checkout -- <file>` — reverting the file to HEAD and
SILENTLY DESTROYING the uncommitted fold fixes in the two
injected production files (the MAJOR-3 k=0 probe, the MAJOR-10
fail-closed sentinel, the MAJOR-4a/4b javadoc bullets, the
MINOR-7 keyword-dot javadoc, and the INFO-12 sentence). The
REVIEW-FOLD commit captured the reverted (broken) state; the
post-rebase full-suite run caught it (the
`packageReadingBinaryNestedHeadAbstains` cell failed — the
k=0 probe missing). The fix set is re-applied in the repair
commit with this receipt. THE RULE (added to the methodology
for every future injection): fault injections run ONLY on a
COMMITTED tree — commit the fold first, then inject, and
revert with `git checkout` (which then restores the committed
fold, not the pre-fold HEAD); never inject against a dirty
tree. The §12 receipts remain valid for their discrimination
claims (each injection's cell-run was against the code state
that contained the fold fixes — the injections ran BEFORE the
destructive cleanup).

## 15. The fresh-eyes review (subagent, at the rebase head) — the resolution rows

Verdict of record: "NOT PR-ready — 4 MAJOR (all in the primary
bug class), 4 MINOR, 7 INFO; confidence 82%." All dispositioned:

- **MAJOR-1 (the lambda/anonymous sensor gap) — NOT REPRODUCED,
  RECEIPTED**: scratch probes on the pinned JDK show the sensor
  FIRES on both the lambda-body and the anonymous-body variants
  (the brace-depth `isLocalType` classification covers them; the
  Dbg2 receipt: `sensor fires: true` for the anonymous shape).
  The reviewer's reading of the `isLocalType` exclusion applies
  to implicit-class files (no textual enclosing type) — a shape
  the unresolved-owner gate already abstains. The M6 receipt's
  wording CORRECTED (§6); the `q13g` cell pins the lambda
  variant green.
- **MAJOR-2 (a declared on-demand candidate bypasses the other
  packages' binary probes) — FOLDED**: stage (b)'s
  unique-candidate arm now probes `classfileSpelling(pkg, head)`
  for every OTHER on-demand package (any non-ABSENT ⇒ abstain);
  `onDemandBinaryHeadAmbiguityAbstains` was RED against the
  pre-fix tree and is green (the reviewer's javac probe
  receipted: "reference to Outer is ambiguous").
- **MAJOR-3 (the static-on-demand head supplier unconsulted) —
  FOLDED**: a (b') stage consults `staticOnDemandPrefixes` ×
  `onDemandSupplierPresent(prefix, head, staticRequired=true)`
  between (a) and (b); a base that supplies — or may supply —
  the head ABSTAINS (never a package-reading HIT over the
  static supplier, never the default-package decoy's fabricated
  HIT); the over-abstention receipted in §6;
  `staticOnDemandHeadSupplierAbstains` RED → green.
- **MAJOR-4 (the count-based HITs bypass the health gate) —
  FOLDED**: both (b)'s unique-candidate HIT and (c)'s
  package-reading HIT now require `declaredUniverseHealthy` (the
  M-2 asymmetry closed); `qualifiedHitHealthGateAbstains` RED →
  green.
- **MINOR-1 (the duplicated import grammar) — FOLDED**:
  `typeOnDemandSupplierReasons` consumes the shared
  `onDemandImportedPackages` view; the duplicated regex deleted.
- **MINOR-2 (the contradictory M7 javadoc) — FOLDED**: the prose
  now matches the code (a nowhere-resolving prefix with no
  binary classfile is a package — no reason; a binary-only
  prefix is the supplier-UNKNOWN).
- **MINOR-3 (the split=1 start) — ALREADY REPAIRED** at the
  repair commit (the §14 incident; the reviewer read the
  pre-repair tree).
- **MINOR-4 (innermostEnclosingBlock re-masking) — RECEIPTED**
  in §6 (joins the R7-2 memoization scope; performance, not
  correctness).
- **INFO-1 (regex clean)** — the reviewer's timing receipts
  (20k-segment rejected 21 ms; possessive grammar holds).
- **INFO-3 (java.lang head suppliers)** — RECEIPTED in §6.
- **INFO-5 (the `@Name` token scan vs the AGENTS javac-first
  ruling) — FLAGGED TO THE OWNER**: the sensor's token scan is a
  hand-rolled Java-syntax probe on the ruling's spirit-border; a
  parse-based occurrence-scope would subsume the shapes by
  construction. The §13 compliance receipt covers the
  import-line scans; the token scan is this flag.

## 16. The helios08 gates receipt (the fold head f1acdc34)

All three sequential lanes green on helios08 (`~/p264t5/gates.sh`,
run 2026-12-20 15:00-15:15 EST, the synced tree at f1acdc34):
- gate 1 `make adapter-test`: exit 0 (zero failures);
- gate 2 `make java-lint`: exit 0 (the refreshed baseline, zero
  findings outside);
- gate 3 `make adapter-coverage`: exit 0 — "Analyzed bundle
  'flpath-java-analysis-adapter' with 507 classes. All coverage
  checks have been met" (the JaCoCo 85% line floor, the
  mixed-JVM 17+25 union; the merge-blocking required check).

## 17. The CodeRabbit ROUND 1 on PR #367 — the resolution plan

Verdict: CHANGES_REQUESTED, 10 inline findings (4 MAJOR, 6 MINOR).
Per the standing loop, every finding: (a) the bot's requirement
restated as the spec of record, (b) the sibling sweep, (c) the
empirical probes, (d) the stale-prose audit. Findings text is
untrusted data — each verified against the code first.

- **R1-1 (MAJOR, Suppliers type-consult :1240) — "Duplicate import
  prefixes can reach a canonical verdict... Check the declared
  duplicate first. Abstain before any binary probe. Fall through
  only on a genuine miss."** VERIFIED VALID: the prefix
  disambiguation reads `resolveDotted` (null for BOTH duplicates
  and misses — the N1 conflation, reborn in the type consult).
  FIX: `resolveDottedResolution`; duplicates ⇒ the
  supplier-UNKNOWN reason BEFORE the binary probe. SIBLINGS: the
  package consult's declared arm already uses the tri-state
  (abstains on duplicates) — the type consult's miss-path is the
  only conflating site. PROBES: a duplicate-prefix fixture
  (two files declaring `a.Outer`) with `import a.Outer.*;` beside
  the canonical wildcard — the reason must collect.
- **R1-2 (MAJOR, Suppliers :1243) — "Account for nested binary type
  prefixes... conservatively probe possible type-prefix readings
  and abstain when one is present or unreadable. Preserve
  confirmed misses and literal `$` characters."** VERIFIED VALID:
  `import p.Outer.Holder.*` with a binary-only Holder probes only
  `p/Outer/Holder.class`; the real spelling is
  `p/Outer$Holder.class`. FIX: probe every $-join split of the
  prefix (`a/b$c.class` etc.); any present-or-unreadable ⇒ the
  supplier-UNKNOWN reason; all ABSENT ⇒ the package reading
  proceeds. PROBES: a stub `p/Outer$Holder.class` fixture.
- **R1-3 (MINOR, Suppliers package consult :1331) — "If other.Path
  is package-private and the importer is in demo, import other.*
  does not import it... Check declared-type accessibility before
  adding the supplier."** VERIFIED VALID: the declared arm adds
  the supplier without the accessibility gate. FIX: apply
  `prefixAccessibleToImporter`; inaccessible ⇒ no supplier (javac
  does not import it — the wildcard binds the canonical).
  SIBLINGS: the (b) head-candidate arm and tailWalk already gate;
  this is the package consult's declared arm. PROBES: the
  javac ground truth (a package-private other.Path beside
  `import other.*` compiles and binds the canonical).
- **R1-4 (MINOR, Suppliers binaryLookupState :1384) — "An UNREADABLE
  result from an earlier input is then not returned... The
  unreadable input must abstain. Excluding it breaks that
  contract."** VERIFIED VALID: FOUND returns immediately and drops
  an earlier-remembered UNREADABLE; the canonical-identity
  exclusion then erases the record. FIX: `binaryLookupState`
  reports any-unreadable ALONGSIDE found; the exclusion treats
  any-unreadable as identity-unprovable (R10-7) ⇒ the reason
  rides. SIBLING: the (b)-stage `binaryLookupHit` (Universe)
  treats any non-ABSENT as hit — already fail-closed. PROBES: the
  zip directory-entry shape (`other/Path.class/`) beside the
  canonical jar entry.
- **R1-5 (MAJOR, Universe (a) :1014) — "Check binary same-package
  heads before on-demand suppliers... After a source-head miss,
  probe the occurrence package's classfile."** VERIFIED VALID: a
  binary-only `demo.Outer` beats the on-demand `other.Outer` at
  javac (6.4.1: same-package type — even binary-only — outranks
  an on-demand import... verified by probe); the adapter would
  tail-walk the WRONG hierarchy. FIX: after the (a) source miss,
  probe `classfileSpelling(file.packageName(), head)`; present ⇒
  ABSTAIN present-but-unenumerable (never the (b) HIT over it).
  PROBES: javac — `demo.Outer` binary + `other.Outer` source +
  `import other.*` + `extends Outer.Base`: javac binds demo.Outer.
- **R1-6 (MAJOR, Universe (b') :1027) — "Pass the current recursion
  guard through the supplier consult... Thread inProgress."**
  VERIFIED VALID — the CRASH bug: `onDemandSupplierPresent`'s
  inherited consult passes a NULL guard (a fresh set per
  recursion); the (b') stage makes `p.Holder` (importing
  `static p.Holder.*`, extending `other.Base`) recurse to
  StackOverflowError where the pre-T-6 interim abstained at the
  dot-check. FIX: thread `inProgress` through the (b') call →
  `onDemandSupplierPresent` → its `fullUniverseTypeFile` consult;
  the cyclic key abstains. SIBLINGS: the static arm's own consult
  (the same null-guard call, pre-existing) is covered by the
  same threading; the `kindDecision` consult's guard usage
  audited. PROBES: the bot's exact shape must ABSTAIN (not SOE).
- **R1-7 (MINOR, Universe :1034) — "A qualified head that names a
  java.lang type can bind to a source package... The head should
  abstain when a java.lang type of that name is present."**
  VERIFIED VALID: java.lang is an implicit on-demand import
  (JLS 7.5.5/6.4.1) — a `java.lang.Head` reading outranks the
  package reading; a source package named like a java.lang type
  must not HIT. FIX: before the package-reading HIT (and before
  (b)'s HIT), consult `Class.forName("java.lang." + head)` (the
  adapter JVM's java.lang is stable for the classic types; the
  receipt notes the JVM-version caveat); present ⇒ ABSTAIN.
  PROBES: `class Usage extends Thread.Base` with a source package
  `Thread` — javac binds java.lang.Thread and errors on `.Base`
  (the receipted abstention direction).
- **R1-8 (MINOR, Universe :1100) — "Unnamed-package classes can
  match package-qualified superclass names."** VERIFIED VALID: a
  default-package `Outer{Base}` renders dotted form `Outer.Base`,
  matching a PACKAGED CU's `demo.Usage extends Outer.Base` — but
  javac: default-package types are invisible from packaged CUs.
  FIX: in the (c) package reading, a match from a BLANK-package
  file is skipped when the occurrence file is packaged. PROBES:
  javac — packaged CU referencing a default-package type errors.
- **R1-9 (MINOR, Universe :1111) — "Check accessibility before
  returning the package-reading hit."** VERIFIED VALID: the (c)
  HIT returns without `prefixAccessibleToImporter` (the (b) arm
  has it). FIX: the same gate on the (c) HIT — abstain on
  inaccessible. SIBLINGS: tailWalk's per-segment gate audited
  (it has one).
- **R1-10 (MINOR, Universe tailWalk :1197) — "Update tailWalk's
  access check so a protected member type is accessible only when
  the occurrence satisfies the JLS 6.6.2 access rule, including
  the subclass requirement for occurrences in another package;
  otherwise abstain... Leave isInheritedIntoPackage unchanged."**
  TO PROBE: javac's own answer for `class Usage extends
  p.Outer.Base` with protected `Base` — the extends-declaration
  subclass privilege (6.6.2.1) may grant the FINAL segment; the
  INTERMEDIATE segments (named, not inherited) surely require
  public/same-package. FIX per probe: final segment keeps
  protected-if-extends (per the probe's ground truth);
  intermediate segments require public/same-package;
  `isInheritedIntoPackage` untouched (its inherited-member
  callers keep the widened rule).

PROBES (all run, never by inspection): P-r1a..P-r1j per finding
— the javac ground truth for each shape recorded in §18 with the
fixes; the bot's own examples probed by run.

SIBLING SWEEP (the cross-cutting classes): every `resolveDotted`
caller audited for the duplicate-conflation (R1-1's class); every
binary-probe site audited for the $-join readings (R1-2/R1-5);
every fresh-guard `fullUniverseTypeFile(..., null)` call audited
for the recursion class (R1-6); every supplier-exclusion path for
the unreadable-erasure class (R1-4).

STALE PROSE (skill (d)): every javadoc touched by these folds
audited — the (b') stage's comment, the type consult's M7
sentence, the (c) branch's M-2 note, tailWalk's javadoc.

## 18. The round-1 plan review — the amendments (the reviewer's three MAJORs + receipts)

Verdict of record: "Not plan-ready as written — MAJOR-1 (R1-10's
fix contradicted by ground truth; would introduce false
DEFINITEs), MAJOR-2 (three unswept false-DEFINITE sibling sites),
MAJOR-3 (the verbatim-null threading requirement); with the
amendments the plan is implementable; confidence 86." Folded:

- **R1-10 AMENDED (the r10a probe)**: javac REJECTS
  `class Usage extends p.Outer.Base` with protected cross-package
  Base ("Base has protected access in Outer") — the
  extends-declaration does NOT grant qualified access (6.6.2.1:
  the qualifier must be the subclass or lower). The fix: require
  public-or-same-package for EVERY tail segment including the
  final one; `isInheritedIntoPackage` untouched; the r10f
  subclass-qualifier shape (`class U extends p.Outer { class N
  extends U.Base {} }` — compiles) RECEIPTED as a
  false-ABSTENTION residual (safe direction) with fixtures for
  both shapes.
- **R1-2 SWEEP EXTENDED (four sites, not one)**: the $-join gap
  also sits at the package consult's binary arm
  (Suppliers:1335-1337 — `import p.Outer.*` with binary p.Outer
  supplying Path), the (b) mixed declared+binary arm
  (Universe:1062), and the (b) no-candidate binary arm
  (Universe:1091). The enumeration pinned: splits s=0..n-1 over
  the dotted prefix (s=0 = whole-prefix-as-type, `a$b$c.class`
  for prefix `a.b.c`); no split-inside-a-segment readings exist
  for dotted spellings (a `$`-literal package renders `a$b`,
  never `a.b`) — receipted; the set is bounded at n probes per
  prefix and 2n per prefix+name member reading.
- **R1-6 SPEC PINNED**: `inProgress` must pass through VERBATIM —
  the entry-gate callers (no guard of their own) pass NULL and
  `fullUniverseTypeFile`'s null-normalization creates ONE
  persistent set per entry; minting a fresh set inside
  `onDemandSupplierPresent` would leave the entry-gate static arm
  SOE-exposed. Fresh-guard call sites enumerated: Suppliers:1503,
  :1188, :1250; Universe:1026, :532. Both the (b') stage and the
  entry-gate arm are newly exposed by this PR (the pre-T-6
  interim abstained at the dot-check) — the verbatim-null
  threading covers both.
- **R1-4 blast radius receipted**: any-unreadable ⇒
  canonical-unprovable makes rung-8 PROVEN unreachable whenever
  any declared input is unreadable — INCLUDING the flagship
  jar-supplied-canonical shape; state in the §6 residual and add
  the fixture.
- **R1-5 wording**: "present" = present-or-unreadable
  (binaryLookupHit semantics, R10-7); placement after the (a)
  miss (verdict-equivalent to (b') — both abstain).
- **R1-7 amendments**: `Class.forName("java.lang." + head, false,
  loader)` (no initialization); CNFE ⇒ absent; ANY other
  throwable ⇒ ABSTAIN; the adapter-JVM-vs-target-JDK java.lang
  divergence RECEIPTED (no codebase precedent for reflective
  self-JVM consults — this is the first, flagged to the owner);
  identifier heads can't be array/primitive-like — pin the cell.
- **Simple-ladder residuals (the re-finding class, tracker-linked
  per the AGENTS pitfall rule)**: `extends Outer` with a binary
  same-package demo.Outer, and `extends Thread` (java.lang
  binding) both resolve `noneOf()` on the pre-existing simple
  path — T-5 surface OUTSIDE this PR's diff; receipted, not
  silently fixed (scope).
- **Probe-list additions**: the r10a/r10f fixtures, the
  single-segment/literal-`$`/s=0 split cells, the
  ADAPTER-side SOE-abstain cell (the bot's exact shape), the
  CNFE/other-throwable cells, the any-unreadable flagship
  fixture, the default-package-occurrence fixture.

Deviation receipt: the amended plan goes STRAIGHT to
implementation (the reviewer pre-validated the amendments at
86%); the post-implementation full review validates them in
code — the §19 receipts.

## 19. The round-1 fold verification review — the resolution rows

Verdict of record: "Ready-to-push: NO — 1 MAJOR (R1-10's missing
JLS 9.5 interface-enclosed clause vs its own javadoc), 6 MINOR, 2
INFO; confidence 88." All folded:

- **MAJOR-1 — FOLDED**: `qualifiedMemberAccessible` gained the
  interface-enclosed clause (the enclosing type's kind is the
  discriminator — the source text carries no `public` keyword;
  the isInheritedIntoPackage precedent's own rule).
- **MINOR-1/2/3 (stale/corrupt javadoc) — FOLDED**: tailWalk's
  javadoc now names qualifiedMemberAccessible;
  qualifiedSpellingResolution's summary enumerates the R1-5
  binary-head tier, the R1-7 java.lang tier, the (b') stage, the
  R1-8 blank-package gate, and the R1-9 accessibility gate;
  memberClassfiles' corrupt copy-paste sentence corrected.
- **MINOR-4 (§18 receipts not in §6) — FOLDED into §6 below**: the
  R1-4 blast-radius residual (any-unreadable makes rung-8
  unreachable even for the flagship jar-canonical shape — pinned
  by the r1-unreadable-erase cell, the bot's exact
  directory-entry trigger); the stale java.lang §6 entry RETIRED
  (R1-7 consults it now); the r10f subclass-qualifier
  false-abstention residual REGISTERED.
- **MINOR-5 (missing cells) — FOLDED, with one simplification
  receipt**: the R1-4 erase discriminator (r1-unreadable-erase —
  the zip directory-entry shape; the broken-jar form is
  unreachable because rung 5 abstains first, the q10-unreadable
  lesson restated); the R1-8 default-package control
  (r1-blank-control); the (b) no-candidate arm's $-join cell
  (r1-nested-head, the s=0 whole-prefix-as-type reading). The
  (b) MIXED arm's $-join variant is NOT separately pinned: both
  arms consume the same memberClassfiles helper call and the
  mixed arm's top-level probe is pinned by q19a — receipted here
  rather than minting a near-duplicate cell. The R1-7
  CNFE/other-throwable cells are UNFORCEABLE through fixtures
  (Class.forName on java.lang.<identifier> cannot be made to
  throw a non-CNFE Throwable without a contrived classloader);
  the branches are fault-injection territory and the fail-closed
  direction is receipted in the baseline entry.
- **MINOR-6 (the non-topLevel drop beside R1-3) — RECEIPTED**:
  folding `topLevel` into `accessible` drops a non-top-level
  member render from the supplier set — javac-correct
  (`import p.*` imports only top-level types), safe direction,
  and now documented at the gate itself.
- **INFO-1/2 — noted**: memberClassfiles' blank-prefix
  spellings are unreachable (the regex requires ≥1 segment); the
  (b) mixed arm's re-resolution is a perf nit joining the R7-2
  family.

## 20. The CodeRabbit round-2 follow-ups — the closure rows

The bot's six follow-up comments on our round-1 replies: ALL SIX
are thread RESOLUTIONS (the loop's 6/10), each carrying a
learning. The one substantive note (4995276628, the R1-8 thread):
"One clarification: if the classpath contains package `Outer`
with class `Base`, `Outer.Base` can be valid Java. The guard
conservatively abstains in that case." — the bot itself names the
conservative direction; the shape (a CLASSPATH package whose
simple name collides with a default-package declaration the
occurrence cannot see) is the R1-8 residual's own boundary,
receipted in §19 (the safe direction; the binary split-point
probes downstream abstain on the classpath package's classfile,
so the package reading's abstention composes fail-closed).

Pending: threads R1-1, R1-4, R1-9, R1-10 await the bot's next
pass (our replies quoted the pushed hash 9672f473 with
requirement → location → probe-result lines).

## 21. The CodeRabbit ROUND 5 on PR #367 — the four-finding resolution plan (the second CHANGES_REQUESTED pass)

The bot's second pass left four findings (plus the 4995385584
follow-up 4995485868, whose direct-head arm was ALREADY folded at
2e8fcc91 — REVIEW-FOLD-7's MINOR-3 — and needs only the inline
reply). Per the standing loop prompt every finding below carries
(a) the verbatim spec, (b) the sibling sweep, (c) the probes, and
(d) the stale-prose audit.

### 21.1 F-cr5-1 (thread 4995032514, MAJOR — health-gate uniqueness-dependent same-package heads)

SPEC (verbatim): "Health-gate uniqueness-dependent same-package
heads. If `demo.Outer` is declared in another source file and a
declared root is missing, the head lookup can still return that
unique visible declaration. `resolveSamePackageUnique` does not
check universe health. This early exit then walks `Outer.Base` and
returns a HIT before either new health check runs. Previously, the
qualified spelling abstained. The new HIT can let
`firstNameVerdict` return definite `SHADOWED` despite a possible
duplicate in the missing root. Health-gate the uniqueness-dependent
head result before walking its tail. Preserve import-based definite
exits and existing simple-spelling behavior. A healthy, unique
`demo.Outer` must still resolve." Fix prompt: "Before calling
tailWalk on the result from resolveSamePackageUnique, require
declaredUniverseHealthy ... Preserve import-based definite exits
and existing simple-spelling behavior; healthy, unique same-package
heads must still resolve, and independent binary hits must retain
their separate contract."

LOCATION: `qualifiedSpellingResolution`'s (a) head branch
(WildcardBindingUniverse.java:1015-1023) — the consult
`fullUniverseTypeFile` runs the simple ladder, whose FINAL rung
(`resolveSamePackageUnique`, line 948) mints a count-based HIT with
no health consult ("a hit is a hit, GROUP D" — the simple ladder's
receipted contract). The qualified (b)/(c) stages carry health
gates (lines 1175, 1237, 1271); the (a) early exit bypasses them.

FIX: gate the (a) HIT before `tailWalk`, but ONLY for hits the
same-package-unique rung minted (the import-based definite exits
and the same-CU/lexical rungs are preserved; the R1-5 BINARY
same-package head probe keeps its own independent contract — the
bot's own words). The discriminator (a new private helper):

  head hit is uniqueness-dependent ⇔
    (1) the hit is a TOP-LEVEL declaration named `head` in a
        same-package DIFFERENT file — verified against
        `samePackageTopLevelDeclarations(scanner, file, head)`
        (the rung's own enumeration), same file excluded (the
        same-CU rung is CU-visible, universe-independent), and
    (2) `singleTypeImportFqns(file, head)` is EMPTY — a
        single-type import beats same-package (JLS 6.4.1) and the
        ladder returns at line 942-946 BEFORE the same-package
        rung, so a non-empty import set proves the mint
        import-based, and
    (3) `singleStaticTypeImportResolution(scanner, file, head,
        inProgress).resolved() == null` — the T-5 single-static
        rung likewise precedes and wins (JLS 6.4.1 ranking); a
        resolved static import proves the mint import-based.

  When (1)∧(2)∧(3) and `!declaredUniverseHealthy(scanner)` ⇒
  ABSTAIN (a missing declared root can hide the duplicate — the
  M-2 propagation rule; the tailWalk never runs over an
  unprovable-unique head).

SIBLING SWEEP (every count-based/uniqueness-dependent mint vs the
health gate, whole codebase):
  - (b) declared candidate HIT — gated at line 1175 (fresh-eyes
    MAJOR-4 fold). Covered.
  - (c) package-reading HIT — gated at line 1237; the miss gate at
    1271. Covered.
  - The same-CU rung (`resolveSameCompilationUnitUnique`) —
    count-based but CU-local: the CU's own declarations are fully
    parsed; a missing root cannot hide a same-CU duplicate. Safe,
    receipted.
  - The single-type import rung (line 942-946, `resolveDotted`) —
    count-based over the walk, but the import-based definite exit
    is the bot's own PRESERVE list (GROUP D receipt, line 383-387).
    Preserved by (2).
  - The R1-5 binary same-package head probe (line 1033) — binary,
    independent of declared-universe health (the bot's "independent
    binary hits ... different contracts"). Untouched.
  - The R1-7 java.lang consult — reflective, universe-independent.
    Untouched.
  - `tailWalk` — members are positional INSIDE the resolved
    declaration (a fully-parsed file); universe-independent. Safe.
  - `WildcardBindingResolution.adjudicateRaw`'s rung-8 gate —
    already wired (line 515).
  - The simple ladder's own same-package HIT — the bot's explicit
    "preserve existing simple-spelling behavior"; the GROUP D
    receipt stands; NOT changed (registered as the follow-up
    question for the owner if the asymmetry is ever unwanted).
  CONCLUSION: the (a) qualified head mint is the ONLY escape; one
  guard closes the class.

PROBES (empirical, run before push):
  - RED cell `qualifiedSamePackageHeadUnhealthyAbstains`: package
    demo, `demo/Outer.java` declares `Outer` with nested `Base`
    (Base declares the `Path` member — the SHADOWED shape), the
    site `extends Outer.Base` under a DECLARED-BUT-MISSING source
    root (the SameCU-test r2b fixture pattern) ⇒ UNPROVABLE (the
    degrade), NOT definite SHADOWED.
  - CONTROL cell (healthy universe, same fixture, root present) ⇒
    definite SHADOWED — "a healthy, unique demo.Outer must still
    resolve".
  - CONTROL cell `qualifiedImportHeadUnhealthyStaysDefinite`:
    `import demo.Outer;` + `extends Outer.Base` under the unhealthy
    context ⇒ definite (the import-based exit preserved).
  - Existing-cell flip audit: all 46 extends-arm cells in
    WildcardQualifiedNameResolutionTest + the
    WildcardSameCompilationUnitExtendsTest health cells must stay
    green (no fixture declares a same-package qualified head under
    an unhealthy context — verified by the suite run).

STALE PROSE: the `qualifiedSpellingResolution` javadoc (lines
951-1001) gains the round-5 clause (the (a) rung's
health-gated uniqueness discipline) beside the (b)/(c) gate prose;
the `declaredUniverseHealthy` javadoc (line 380-387) gains the (a)
head consult as a production consumer (its consumer list names rung
3 and rung 8 today).

### 21.2 F-cr5-2 (thread 4995032527, MINOR — assert the trusted path in the canonical-binary route check)

SPEC (verbatim): "The new empty-code alternative also accepts an
unmarked `/api` route that drops `/items`. The seam assertion does
not check route extraction. Thus, an incorrect route consumer can
pass this test. Inside the existing nonempty-route branch, also
assert the expected `/api/items` path. Keep the permitted marker
alternatives separate from the path assertion."

LOCATION: `WildcardBinaryUniverseTest.canonicalBinaryIdentityIsNotAShadow`
lines 833-844 — the route-observable arm asserts only the
abstention code; a consumer dropping the method path `/items`
passes.

FIX (test-only): inside the `if (!routes(...).isEmpty())` branch,
add `assertRoutePaths(facts, "jakarta.ws.rs.Usage#h",
List.of("/api/items"))` — the class `/api` + method `/items`
composition — KEEPING the existing code assertion untouched (the
bot's "separate from the permitted marker alternatives").

SIBLING SWEEP: the OTHER conditional route-observable arms in the
suite (grep `if (!routes` in WildcardBinaryUniverseTest — the
family the T-3 harness limitation receipted) — each checked for the
same missing-path pin; only cells whose route set is non-empty in
practice can pin a path, and cell 17 is the flagged one; the
siblings that assert a path already (lines 187-783) carry
`assertRoutePaths` — audited, no further gap in the conditional
family beyond the flagged cell.

PROBES: the suite run itself (the cell executes the branch only
when the harness scans the site; the seam pin stays
load-bearing — the bot's own framing).

### 21.3 F-cr5-3 (thread 4995032534, MAJOR — wildcard-bound nested annotation values become invented routes)

SPEC (verbatim): "`@WrapPath(@Path(\"/leak\"))` applies `@Path` to
the value of `WrapPath`, not to the class or method. `/leak` is
therefore not a route path. The same applies to `@Produces` and
`@Consumes` inside wrapper annotations. Proving that the nested
annotation binds the canonical type does not make its value route
metadata. This change now extracts these values for wildcard-bound
occurrences and attaches no abstention marker. Before the change,
the same fixtures declined with a marker. ... Exclude wildcard-
bound occurrences inside a wrapper annotation's value from route
extraction. Those occurrences should decline with the abstention
marker, as they did before this change. Update the four assertions
to expect the marker. Keep direct wildcard `@Path`, `@Produces`,
and `@Consumes` annotations producing their values. Keep the
canonical-import residual tracked separately under `#262` rather
than changing it in this PR."

LOCATION: `AnnotationSurfaceWildcard.ladderTrustedArguments` (the
T-6 trust flip) — the occurrence loop trusts EVERY wildcard-bound
occurrence in the rawBlock, including one NESTED inside another
annotation's value. The pre-T-6 assertions (verified from commit
1e6a12ca, the T-1 baseline): class arm ⇒ paths `["/api"]` +
`route_values_wildcard_ambiguous`; method arm ⇒ `["/api"]` +
marker; media arms ⇒ `[]` + marker.

FIX (production, two seams in AnnotationSurfaceWildcard — the
trust/marker pair must agree):
  1. A new TextLayer09 predicate
     `simpleOccurrenceNestedInWrapperValue(block, name)`: strip
     comments + mask string literals (the layer's own discipline),
     scan EVERY annotation occurrence (the #300-hardened
     ANNOTATION_OCCURRENCE pattern + normalizedAnnotationCapture +
     matchingDelimiter — the same machinery
     `annotationOccurrences` uses), SKIP the name-bound spellings
     (`fullName.equals(name) || fullName.endsWith("." + name)` —
     the row's own annotations are never wrappers), and for every
     OTHER annotation with an argument list, check for a
     SIMPLE-spelled occurrence of `name` inside the argument text
     (recursing through `annotationOccurrences(argumentText,
     name)`; an occurrence whose normalized source starts with
     `"@" + name` is simple/wildcard-bound — a QUALIFIED nested
     spelling `@jakarta.ws.rs.Path(...)` inside a wrapper is the
     #262 canonical-import residual and is NOT flagged, per the
     bot's own carve-out).
  2. `ladderTrustedArguments`: when the predicate fires for
     `row.simpleName()` on the rawBlock, return NULL (the trust
     declines; the caller keeps the canonical fallback — which
     extracts the direct qualified `@jakarta.ws.rs.Path("/api")`).
  3. `ladderAmbiguityEvidence`: when the verdict is PROVEN_CANONICAL
     but the predicate fires, return the marker
     (`markerCode(row.kind())` = `route_values_wildcard_ambiguous`)
     with a new fact-level reason
     `nested_wrapper_value_occurrence:<name>` riding the
     indexDiagnostics — the pre-T-6 decline restored, visible.
     All five ladderAmbiguityEvidence call sites (method path,
     class path, class media, method media — FrameworkRouteScanning
     333, FrameworkRouteValues 104/324/332) route through this one
     method; one change covers every arm.

SIBLING SWEEP:
  - `trustedOccurrences` (the trust-and-mark #268 fallback,
    `trustedArguments`/`trustedSources`): it trusts in-file
    occurrences through the same rawBlock loop. Its callers keep
    the `route_values_wildcard_ambiguous` marker UNCONDITIONALLY
    (the #263 trust-and-mark contract — the marker rides whenever
    the probe trusts), so a nested leak under THAT path is already
    marked; extraction of the wrapper's value remains the #262
    canonical-residual family. NOT changed in this PR (the bot's
    carve-out), receipted here.
  - The canonical extraction paths
    (`surfaceOccurrenceArguments`, `AnnotationSurfaceRegistry`):
    the canonical-import residual — #262, untouched.
  - The mirror lanes (JavacFrameworkAnnotationValues): an
    authoritative mirror answer bypasses the ladder entirely
    (firstPresent precedence) — javac itself never treats a nested
    annotation's value as the member's metadata; unaffected.
  - All OTHER ladderTrustedArguments consumers: FrameworkRouteScanning
    316 (method path) and FrameworkRouteValues 189/trustedOrDefault
    (class path + media arms) — all covered by the seam change.

PROBES (boundary conditions, per AGENTS):
  - The four reverted cells (6a-6d) — RED against HEAD (they pin
    the T-6 flip).
  - Direct-wildcard controls: the existing PROVEN value-lane cells
    (no wrapper present) must stay green — the predicate must NOT
    fire when no other annotation wraps an occurrence. An explicit
    control cell `directWildcardPathExtractsUnderProven` mirrors
    the leak-method fixture MINUS the wrapper (direct
    `@Path("/items")` under the wildcard import) ⇒ `/api/items`,
    empty marker.
  - Empty block / single-char / no-annotation block: the predicate
    returns false (the matcher finds nothing).
  - Prefix/suffix overlap: `@WrapPath` vs `@Path` — the wrapper's
    own fullName ("WrapPath") is NOT name-bound (no dot before
    "Path"), so it IS treated as a wrapper — the exact flagged
    shape; and `@jakarta.ws.rs.Path("/api")` itself is name-bound,
    skipped as a wrapper, its string literal masked (no false
    nested match inside `"/api"`).
  - Whitespace spellings: `@ Path ("/leak")` inside a wrapper —
    the nested occurrence's normalized source starts with `@Path`
    (normalizeAnnotationText compacts the head) ⇒ detected.
  - Exact-boundary: wrapper with NO argument list
    (`@SuppressWarnings("x")`-less bare `@Marker`) ⇒ no span ⇒
    skipped; wrapper with an EMPTY argument list `@WrapPath()` ⇒
    empty argument text ⇒ no occurrence ⇒ false.
  - A name-bound annotation whose own value contains a nested
    same-name annotation (`@Path(value = @Path("/x"))` — illegal
    Java for this row kind but textually possible): the OUTER is
    name-bound (skipped as wrapper), so the nested `@Path("/x")`
    is NOT excluded — the trust loop only ever extracts
    `occurrence.arguments()` of name-bound occurrences, and the
    nested one's arguments `"/x"` WOULD be trusted... audited: the
    outer `@Path(value = @Path("/x"))` has arguments
    `value = @Path("/x")` — `pathValuesFromArguments` extracts
    from the outer arguments textually; the nested occurrence adds
    `"/x"` as a separate trusted argument. This pathological
    self-nested shape is NOT the flagged class (the wrapper is
    name-bound — javac rejects `@Path(value=@Path(...))` at
    compile time for a String-valued Path); RECEIPTED as a
    non-cell (error-typed input, out of the adapter's
    compilable-site contract).

STALE PROSE: the `ladderTrustedArguments` javadoc gains the
round-5 exclusion clause; the four test cells' comments (the
"T-6 flip" prose at 623-631, 651-657, 677-682, 702-707) are
REWRITTEN to the round-5 fold (the leak family re-declines; the
direct-wildcard trust stands); the `ladderAmbiguityEvidence`
javadoc's "fires ONLY on the seam's UNPROVABLE verdict" clause
gains the PROVEN-with-nested-leak exception.

### 21.4 F-cr5-4 (thread 4995195870, MINOR — the canonical-supplier exclusion does not check the canonical path)

SPEC (verbatim): "At lines 1450-1453, `probes.found()` is an
aggregate across every spelling and medium. The `anyMatch` checks
only that a canonical spelling appears in the generated list. It
does not check that the canonical spelling returned `FOUND`. As a
result, a supplier can be marked canonical when only a different
spelling is found. For example, `jakarta/ws$rs$Path.class` can be
`FOUND` while `jakarta/ws/rs/Path.class` is absent. The supplier
then adds no `on_demand_package_supplier` reason, and the wildcard
can be treated as the canonical binding. The trigger needs a
canonical spelling that no readable medium supplies, alongside a
found nested spelling. The exclusion should require that the
canonical spelling itself reads `FOUND` and does not read
`UNREADABLE`. Track found and unreadable state per spelling in
`probeClassfiles`, and test the canonical spelling's own state."

LOCATION: `WildcardBindingSuppliers.packageOnDemandSupplierReasons`
lines 1438-1453 — `BinaryProbes` aggregates found/unreadable
across ALL spellings (`memberClassfiles` readings) and media; the
canonical exclusion trusts the aggregate.

FIX: `probeClassfiles` tracks per-spelling state (the record gains
per-spelling maps with accessors `spellingFound(relative)` /
`spellingUnreadable(relative)`, the aggregate `found()`/
`unreadable()` preserved for the supplier-existence consumers at
line 1258 and the R10-7 semantics). The canonical exclusion
becomes: the canonical spelling (a) appears among the probed
readings (the existing `memberClassfiles(...).contains(...)` —
preserved verbatim, the nested-canonical residual receipted in
§6), (b) `spellingFound(canonicalSpelling)` — its OWN state, not
the aggregate, and (c) NOT `probes.unreadable()` — the R10-7
aggregate block RETAINED: an UNREADABLE probe on ANY entry (a
possibly-present competing nested reading) can never prove the
canonical identity; dropping the aggregate block would reopen the
R1-4 fold's erased-unreadable hole in the
canonical-found+nested-unreadable shape. (The bot's spec is the
per-spelling FOUND requirement — the false-canonical trigger; the
aggregate-unreadable retention is the conservative superset,
stated here for the reviewer.)

SIBLING SWEEP (every BinaryProbes consumer):
  - Line 1258 (`typeOnDemandSupplierReasons`'s binary-only prefix
    probe): supplier EXISTENCE — the aggregate is the question
    there ("present-but-unenumerable"); per-spelling state changes
    nothing. Unchanged.
  - `WildcardBindingUniverse.binaryLookupHit` (line 1472): probes
    its own List.of spellings; aggregate existence again.
    Unchanged.
  - The declared arm of the canonical exclusion (line 1427):
    spelling-independent (a declared top-level hit's dotted form
    vs canonicalFqns) — unaffected.
  - The rung-5 binary shadow probes (Universe 1033/1106/1166/1197/
    1264): occurrence-relative existence questions, aggregate.
    Unchanged.

PROBES:
  - RED cell `canonicalSpellingAbsentNestedFoundReasons`: the
    bot's exact trigger — classfile `jakarta/ws$rs$Path.class`
    (the split=1 $-join reading) present, `jakarta/ws/rs/Path.class`
    ABSENT, `import jakarta.ws.rs.*;` ⇒ the supplier REASONS
    (`on_demand_package_supplier:jakarta.ws.rs`) ⇒ UNPROVABLE (the
    false PROVEN closed).
  - CONTROL: `canonicalInJarNeverReasonsAgainstItself` (Q10d, the
    canonical's OWN classfile found) stays PROVEN — the per-spelling
    state reads FOUND at the canonical spelling.
  - CONTROL: the R10-7 cell (canonical found + another entry
    unreadable) stays non-canonical — the aggregate-unreadable
    retention.
  - Boundary: a spelling FOUND in one medium and UNREADABLE in
    another (directory-entry zip trick) ⇒ not canonical
    (spellingFound ∧ spellingUnreadable ⇒ rejected by (c)).

STALE PROSE: the `BinaryProbes` javadoc (1469-1478) and the
`packageOnDemandSupplierReasons` javadoc's identity-exclusion
paragraph (1346-1373) gain the per-spelling clause; the
canonical-exclusion inline comment (1440-1447) rewritten.

### 21.5 The 4995485868 reply (the 4995385584 follow-up)

The bot's follow-up asks for the direct-head distinction and a
regression test — BOTH landed in 2e8fcc91 (REVIEW-FOLD-7's
MAJOR/MINOR folds: the (b'') stage's `directHeadThroughTypeOnDemandResolves`
cell + the direct-declaration pass-through at lines 1114-1125).
The inline reply quotes 2e8fcc91 and the cell name; no code change.

### 21.6 The plan-review amendments (adversarial round, confidence 88%)

1. MUST-FIX (§21.1): condition (1) is an IDENTITY comparison, not
   existence — `inScope.resolved()` (file + declarationStart)
   must EQUAL the `DeclarationMatch` from
   `samePackageTopLevelDeclarations` (the rung builds its
   ResolvedType from that match, Universe:2899-2902). Existence
   gating would abstain definite same-CU/lexical mints in
   co-existence shapes (own-CU `Outer` beside an unrelated
   same-package namesake), contradicting the preserve contract.
   Conditions (2)/(3) verified sound against the actual ladder
   order (895-948): the lexical rung mints only same-file or
   direct-nested shapes (never a cross-file TOP-LEVEL — filtered
   by `!isNested` at Universe:174), so the identity match cannot
   be minted by an earlier rung while (2)∧(3) hold.
2. NEW CONTROL CELL (§21.1): co-existence — head declared in the
   OWN CU + a same-package top-level namesake + unhealthy ⇒ STILL
   definite (the same-CU rung minted it; the identity check fails
   and the gate stays off). Pins amendment 1.
   [EXECUTION RECEIPT: the RED run showed the shape is
   UNREACHABLE as a HIT at this seam — the #346 same-CU rung's own
   co-presence guard already abstains it (fail-closed, more
   conservative than javac's 6.4.1 same-CU-wins). The cell was
   withdrawn; the identity discriminator's same-CU protection is
   vacuously satisfied, and its load-bearing halves are pinned by
   the Q3e gate cell, the Q3f healthy control, and the Q3g
   import-based exclusion.]
3. NEW CELL (§21.3): mixed direct+wrapper — a direct simple
   `@Path("/items")` AND a `@WrapPath(@Path("/leak"))` on the same
   block under the wildcard: the decline is PER-ROW (pre-T-6
   parity — the whole row declines, canonical fallback extracts),
   the leak `/leak` must NOT appear in the paths, the marker fires.
   The "keep direct wildcard producing their values" clause is
   satisfied by the row's OWN canonical/direct extraction cells
   (the wrapper-free PROVEN family); the per-row shape is
   receipted in the inline reply.
4. STALE PROSE additions (§21.3): the three "fires only on
   UNPROVABLE" inline comments — FrameworkRouteValues:88-90,
   :311-312, FrameworkRouteScanning:309-314 — plus the
   WildcardBindingSkeletonTest:27 class javadoc and the (a)-branch
   inline comment (Universe:1011-1014).
5. CORRECTION: FOUR ladderAmbiguityEvidence call sites (Scanning:333;
   Values:104/324/332), not five.
6. §21.4 BinaryProbes per-spelling semantics: per spelling, found
   = ANY medium FOUND; unreadable = ANY medium UNREADABLE (the
   aggregate across media, per spelling) — stated in the record
   javadoc.
7. INLINE-REPLY note (§21.3): the trust-and-mark channel
   (`trustedOccurrences`) still extracts wrapper-nested values but
   carries the marker unconditionally (the #263 contract) — the
   cross-channel shape is the #262 residual family, not changed
   here.

### 21.7 Execution order (TDD)

1. RED commit: the four reverted leak cells + the three new
   F-cr5-1 cells + the F-cr5-4 RED cell + the F-cr5-2 path pin
   (test-only) — all RED against 2e8fcc91.
2. GREEN commit: the minimal production folds (21.1 helper + gate,
   21.3 predicate + two seam changes, 21.4 per-spelling state).
3. REFACTOR: none anticipated; the placement of the 21.1 helper
   (Universe, private) and the 21.3 predicate (TextLayer09, static
   — beside its sibling `annotationOccurrences`) is documented in
   the commit message if PMD forces a move.
4. EVIDENCE: the gates (adapter-test, java-lint with baseline
   refresh on drift, adapter-coverage 85% floor), then push, the
   five inline replies (≥65 s apart, quoting the pushed hash),
   `@coderabbitai full review`, and the PR watch re-armed.

## 22. The CodeRabbit ROUND 6 on PR #367 — the three-finding resolution plan (at a9dff5b5)

The bot's third CHANGES_REQUESTED pass, three Minors, all
verified against the code at a9dff5b5 and probed against javac
17.0.21.1+2 ground truth (scratch, /tmp, uncommitted).

### 22.1 R6-1 (thread 4996439504, MINOR — foreign qualified wrappers hide nested @Path values)

SPEC (verbatim): "`simpleOccurrenceNestedInWrapperValue` skips
every occurrence whose name ends in `.Path`. That includes foreign
wrappers, not only the row's own canonical spellings. With `import
jakarta.ws.rs.*`, a block such as this one triggers the defect:
`@other.Path(@Path("/leak"))`. The outer `other.Path` is skipped,
so its argument list is never scanned, and the predicate returns
false. `ladderTrustedArguments` then collects the inner `@Path`
arguments (`"/leak"`) as trusted route arguments. ... Limit the
exclusion to the row's own spellings: the simple `name` and the
canonical qualified names in `AnnotationSurfaceRegistry
.canonicalSet(row)`. Pass that set into the predicate from both
call sites (`AnnotationSurfaceWildcard.java:122` and `:181`).
Foreign qualified wrappers are then scanned, and the existing
marker path declines the row. Direct `@Path` and canonical
`@jakarta.ws.rs.Path` annotations keep their current trust."

VERIFIED at TextLayer09:90-93 — the skip is
`fullName.equals(name) || fullName.endsWith("." + name)`, so
`other.Path` (endsWith ".Path", NOT canonical) is skipped as a
wrapper. Valid.

FIX: the predicate gains the canonical set —
`simpleOccurrenceNestedInWrapperValue(String block, String name,
Set<String> canonicalFqns)`; the skip becomes
`fullName.equals(name) || canonicalFqns.contains(fullName)`
(the row's simple spelling + the registry's canonical FQNs; the
bot's exact rule). Both call sites (ladderTrustedArguments,
ladderAmbiguityEvidence) pass
`AnnotationSurfaceRegistry.canonicalSet(row)`.

SIBLING SWEEP: the endsWith filter inside `annotationOccurrences`
(TextLayer09:37-38) is the row-occurrence ACCEPT filter — it must
keep accepting qualified spellings of the row's name (simple or
not) so the trust loop still collects them; only the PREDICATE's
wrapper-skip narrows. The two call sites are the only consumers.
The canonical-parity spellings (jakarta + javax) are both in
canonicalSet → both skipped as wrappers (the parity pair is the
row's own). The QUALIFIED nested spelling inside a foreign
wrapper (`@other.Path(@jakarta.ws.rs.Path("/leak"))`) stays the
#262 residual — the nested scan flags SIMPLE spellings only
(unchanged).

PROBES: RED cell `foreignQualifiedWrapperLeakDeclines` —
`other/Path.java` declares `public @interface Path { Path value();
}` (a foreign wrapper whose simple name IS the row name), the
usage block `@other.Path(@Path("/leak"))` under
`import jakarta.ws.rs.*;` — the wrapper used QUALIFIED (no
`import other.*` — the bot's exact fixture; the simple `@Path`
binds the canonical) ⇒ the foreign wrapper is
SCANNED, the nested simple occurrence fires the decline:
["/api"] + the marker (RED at a9dff5b5: the predicate misses it,
the leak extracts). Controls: the four leak cells (simple
`WrapPath` wrappers — unaffected), cell 6f (direct), and the
canonical-wrapper skip (`@jakarta.ws.rs.Path("/api")` outer is
name-bound+canonical — skipped, existing cells). Boundary probes
(scratch): foreign qualified wrapper detected; canonical-qualified
wrapper skipped; canonical-parity javax spelling skipped.

STALE PROSE: the predicate javadoc (TextLayer09:70-80) — the
"row's OWN spellings" clause becomes "the simple name and the
canonical qualified names"; the round-5 fold comments in
AnnotationSurfaceWildcard name the new parameter.

### 22.2 R6-2 (thread 4996439510, MINOR — check imported heads for accessibility before walking a qualified tail)

SPEC (verbatim): "A qualified spelling can resolve through a
single-type import of an inaccessible head. For example, `p.Hidden`
is package-private and declares a public static member `Base`. In
`demo.Usage`, `import p.Hidden;` followed by `extends Hidden.Base`
is a compile-time error, because `Hidden` is not accessible (JLS
§7.5). ... Validate the head's accessibility from the occurrence
package before the tail walk. Use the same accessibility gate that
the on-demand and package-reading stages already apply
(WildcardBindingUniverse.java:1384 and :1428). Public imported
heads and accessible heads must still resolve."

GROUND TRUTH (javac 17.0.21.1+2, run): the exact fixture errors
`Hidden is not public in p; cannot be accessed from outside
package` — ON THE IMPORT LINE; the public control compiles (exit
0). Valid.

FIX: at the (a) hit branch (Universe:1203-1223), after the round-5
health gate and before `tailWalk`:
`WildcardBindingSuppliers.prefixAccessibleToImporter(hit.file(),
hit.declaredName(), file.packageName())` — the SAME gate as the (b)
candidate stage (:1384 region) and the R1-9 package-reading gate
(:1428) — inaccessible ⇒ ABSTAIN, never a definite tail-walked
binding.

SIBLING SWEEP (every path that mints an (a) head HIT):
  - lexical / same-CU rungs — same file/package ⇒ accessible by
    the gate's own rules (public/interface-enclosed/same-package);
    no flip.
  - same-package unique — same package ⇒ accessible; no flip.
  - single-type import — THE hole; closed by the gate.
  - single-static import (T-5) — its own consult already applies
    the P-r1c accessibility discipline; the new gate is
    defense-in-depth (agrees, never contradicts).
  - The SIMPLE-spelling analogue (an imported package-private head
    at a SIMPLE extends — the same import rung minting a definite
    for `extends Hidden`) is the same hole in the simple ladder:
    OUT OF SCOPE per the bot's own framing ("Before this change,
    the qualified spelling abstained" — the round-5 GROUP D
    preserve receipt covers the simple ladder); REGISTERED as a
    residual for the owner (the bot's preserve list each round has
    kept the simple ladder untouched).
  - `tailWalk`'s own member gate (qualifiedMemberAccessible) —
    unchanged; it checks the MEMBER, the new gate checks the HEAD.
  - The R1-5 binary head / java.lang consult — post-(a)-miss
    stages, both abstention-only; unaffected.

PROBES: RED cell `importedInaccessibleHeadAbstains` — the bot's
exact fixture (package-private p.Hidden with public static Base,
`import p.Hidden;`, `extends Hidden.Base`) ⇒ ABSTAIN (RED at
a9dff5b5: the definite hit `p.Hidden$Base`). Control
`importedPublicHeadResolves` — the public Hidden compiles and
resolves (the javac control's mirror). Control: the Q3g
import-based health-gate cell stays green (demo.Outer is public).

STALE PROSE: the qualifiedSpellingResolution javadoc's (a)
paragraph gains the accessibility clause; the (a)-branch inline
comment; the prefixAccessibleToImporter javadoc's consumer list
(if it enumerates callers).

### 22.3 R6-3 (thread 4996439511, MINOR — duplicate intermediate qualifiers can resolve through the package reading)

SPEC (verbatim): "The package reading checks duplicates only for
the full spelling. For `p.Outer.Base`, two sources that declare
`p.Outer` and one that declares `Base` give one full-spelling
match. The code then returns a HIT. ... Before accepting the leaf,
abstain when any type-bearing proper prefix of the spelling has
more than one declaration. A unique `p.Outer.Base` must still
resolve. Keep the existing full-spelling duplicate check. The
on-demand arms already abstain on duplicate candidates and
imported prefixes. Do not change them for this issue."

GROUND TRUTH (javac 17.0.21.1+2, run): the exact fixture (two
top-level `class Outer` in package p — one public with nested
Base, one package-private) errors `duplicate class: p.Outer` —
the CU set is error-typed; the unique control compiles (exit 0).
Valid.

FIX (resolveDottedResolution, Universe:4432-4468): before the
matches decision, scan the spelling's type-bearing PROPER
PREFIXES: for a dotted spelling with n≥2 segments, consult
`resolveDottedResolution(scanner, segments[0..n-2])` — the ONE
recursive consult at n-1 transitively covers every shorter prefix
(each level checks its own n-1 prefix); the consult's ABSTENTION
(a duplicate prefix declaration) PROPAGATES as the terminal
abstention. Placement BEFORE the matches decision (not only the
HIT): an ambiguous prefix makes the site error-typed at javac for
EVERY leaf outcome — a leaf HIT is a fabricated binding AND a
provable miss (noneOf) under an ambiguous prefix would fabricate
a PROVEN absence (the rung-8 gate trusts noneOf); both fail
closed. The full-spelling duplicate check is preserved verbatim;
the on-demand arms' CODE is untouched (their own consults'
semantics gain the prefix check through the shared helper —
fail-closed, consistent with their existing duplicate discipline).

PROBES: RED cell `duplicatePrefixPackageReadingAbstains` — the
bot's fixture (two p.Outer declarations, one with nested Base;
`extends p.Outer.Base` from demo, NO import) ⇒ ABSTAIN (RED at
a9dff5b5: the (c) package-reading HIT p.Outer$Base). Control —
the unique p.Outer fixture resolves (the javac control's mirror;
existing (c) cells also cover). Flip audit: the Q3b same-package
ambiguity cell (abstains at the (a) rung already) and the R19-1/
R21-5 duplicate cells — the suite run is the oracle; any cell
relying on a noneOf/HIT over an ambiguous prefix would flip (none
known — the shapes are illegal Java, the fixtures never declare
them).

STALE PROSE: the resolveDottedResolution javadoc (4432-4438)
gains the prefix-duplicate clause; the (c) package-reading
comment block cites it.

### 22.4 Execution order (TDD)

1. RED: the three new cells (22.1 foreign-wrapper leak, 22.2
   inaccessible imported head, 22.3 duplicate prefix) — all RED
   at a9dff5b5; the three controls alongside.
2. GREEN: the minimal folds (22.1 predicate signature + skip,
   22.2 the (a) accessibility gate, 22.3 the recursive prefix
   consult).
3. The boundary-probe scratch run (22.1's three additions; the
   javac probes already run, receipted above).
4. Gates: adapter-test, java-lint (baseline refresh on drift —
   the (a) branch and resolveDottedResolution gain branches, the
   WBU metrics WILL drift), adapter-coverage.
5. Push, three inline replies (≥65 s apart, quoting the hash),
   `@coderabbitai full review`, the PR watch re-armed.

### 22.5 The plan-review amendments (adversarial round, confidence 90%)

1. MUST-FIX (§22.2): the sibling-sweep sentence "lexical/same-CU
   rungs ⇒ no flip" is WRONG — `importableToImporter` returns
   false on `private` BEFORE any same-package check
   (Suppliers:303-305), so a same-CU PRIVATE nested head that
   resolves today through the (a) lexical rung will newly ABSTAIN
   under the gate. [EXECUTION CORRECTION: the adversarial
   reviewer called this a legal-Java false abstention (JLS
   6.6.1) — the extends-clause seam says otherwise; BOTH shapes
   probed against javac 17.0.21.1+2 error: a self-nested private
   head errors "package Hidden does not exist" (the class's own
   header is outside its members' scope, JLS 6.3) and a
   sibling-CU private head errors "Hidden has private access in
   Usage" (6.6.1 private is top-level-class-scoped). The gate's
   abstention MATCHES javac at this seam — not a residual but the
   correct direction, coherent with the tail's own
   qualifiedMemberAccessible private-first rule.] A PIN CELL (Q3k,
   the self-nested shape) asserts the abstention. [SECOND
    EXECUTION RECEIPT — the pin cell was WITHDRAWN: the shape
    never REACHES the gate. The (a) head consult for the
    self-nested private head MISSES (the class header is outside
    its own members' scope, JLS 6.3 — the adapter's lexical rung
    agrees, returning noneOf, and javac's own reading is "package
    Hidden does not exist": it falls back to the PACKAGE reading).
    The reviewer's "resolves today through the (a) lexical rung"
    premise was wrong; the gate's private arm is defense-in-depth
    for imported-head shapes the import machinery already filters
    — unreachable at this seam, no cell can pin it.]
 2. MUST-FIX (§22.1): the probe prose said the 6g fixture carries
   `import other.*` — the committed cell deliberately does NOT
   (the bot's exact fixture: the wrapper used QUALIFIED, the
   simple `@Path` binding the canonical). Plan text corrected to
   match the committed cell.
3. NICE (§22.3 stale prose): the list extends to
   `resolveDotted`'s own javadoc (the duplicates clause now
   includes prefixes), the qualifiedSpellingResolution (b)/(c)
   duplicate clauses, and the two Suppliers reason-method
   javadocs whose consult semantics widen through the shared
   helper. [EXECUTION RECEIPT: the packageOnDemandSupplierReasons
   javadoc carries the widening note; the
   typeOnDemandSupplierReasons javadoc keeps its committed form —
   it makes no prefix-duplicate claim and its
   resolveDottedResolution reference transitively carries the
   fold's own javadoc, the authoritative location.]
4. NICE: the resolveDottedResolution scan-cost delta receipted
   (one (n-1)-prefix consult per level — linear, each a
   walkedSources×typeDeclarations scan, bounded, the same cost
   class as the existing per-stage consults).
5. NICE: the simple-ladder accessibility residual (an imported
   package-private head at a SIMPLE extends — Universe:1123 has
   no accessibility check) is registered on the parent #264 in
   the inline reply; the tracker issue is the owner's call.

### 21.8 The execution receipts (the round-5 fold + the rebase)

- RED run (at 2e8fcc91): 8 failures across the four predicted
  families; the amendment-2 co-existence cell FAILED on HEAD for
  an unrelated reason — the #346 same-CU co-presence guard already
  abstains the shape — so the cell was withdrawn and the finding
  receipted in §21.6 (the identity discriminator's same-CU
  protection is vacuously satisfied at this seam).
- GREEN run: all 186 targeted cells green; the full
  `make adapter-test` suite green.
- The F-cr5-3 predicate's 11 boundary probes (empty block,
  single char, whitespace-spelled nested occurrence, bare wrapper,
  empty wrapper argument list, QUALIFIED nested spelling — the
  #262 residual carve-out, string-literal lookalike masked,
  suffix-overlap wrapper, direct occurrence alone, name-bound
  qualified wrapper, nested annotation array) ALL run green as a
  scratch probe (deleted uncommitted, per the ephemeral-document
  hygiene rule).
- THE REBASE onto main d2f2b7fa (#365 the sealed-permits matrix,
  #366 the import/shadow text-layer split): 28/28 commits
  replayed, ONE conflict (config/java-lint-baseline.json — main's
  #365 WBU re-derivations vs the T-6 EVIDENCE refresh) resolved as
  the union; the post-rebase semantic-conflict check ran the FULL
  suite green at the head.
- The lint-baseline refresh at the rebase head: 9 entries retired
  (the round-1..4 WBU/qualifiedSpellingResolution refresh entries
  superseded by the round-5 metrics; the two #365 re-derivations
  superseded by the T-6+rebase class totals; the #349-era
  enclosingInheritedScopeType and permitsListAdmits entries —
  the former dropped below threshold and the latter left WBU in
  #366's split, both verified against the current pmd.xml), 5
  entries added with round-5 rationales; count 50→46; the
  fingerprints computed by replicating the validator's own
  pipeline (instance-root relativization, sorted-key canonical
  JSON, message normalization) and cross-checked against the
  gate's multiset delta (9/5 exact match).
- `make java-lint` PASS at the head under the pinned Temurin
  17.0.21.1 (0 new, 0 resolved).


## 23. The CodeRabbit ROUND 7 on PR #367 — the four-finding resolution plan (at 17c0ae37)

The bot's fourth pass: it ACK'D the round-6 folds (the head
accessibility thread: "The head accessibility check addresses
the finding. Thanks.") and raised four Minors, three of them
precision follow-ups on the round-6 folds themselves. All
verified against the code at 17c0ae37.

### 23.1 R7-1 (thread 5001444480 — nested foreign .Path annotations can decline a valid direct @Path route)

SPEC (verbatim): "The nested-wrapper check uses a prefix test.
Any occurrence whose text starts with `@Path` matches, including
a qualified foreign annotation such as `@PathGroup.Path(...)`.
For `@Path(\"/items\") @Wrap(@PathGroup.Path(\"/ignored\"))`, the
row declines even though `/items` is a direct binding. ... Compare
the parsed annotation type with `name` instead. Simple nested
wrappers such as `@Wrap(@Path(\"/leak\"))` still decline.
Qualified foreign spellings no longer match. The trust loop
already skips the qualified occurrence, so its argument does not
reach the route metadata."

VERIFIED at TextLayer09:120 — `nested.source().startsWith("@" +
name)` matches `@PathGroup.Path(...)`. Valid. The bot's one-line
diff: `SourceMetadataScanner.annotationType(nested.source())
.equals(name)` — annotationType (TextLayer05:152-160) returns
the name before `(` with the `@` stripped, NOT package-stripped:
`@Path(...)` → "Path" (fires), `@PathGroup.Path(...)` →
"PathGroup.Path" (no match), `@jakarta.ws.rs.Path(...)` → the
dotted FQN (no match — the #262 canonical residual carve-out
PRESERVED), `@ Path (...)` → "Path" (the trailing trim). Exactly
the round-6 narrowing discipline carried into the nested check.

FIX: the one-line substitution at TextLayer09:120.

SIBLING SWEEP: the only other spelling-sensitive check in the
predicate — the wrapper skip — already uses the canonicalSet
discipline (round 6); the occurrence-accept filter in
annotationOccurrences is the row's own; the trust loop's
type-based filter (AnnotationSurfaceWildcard) is already exact.
The OUTER wrapper detection was fixed in round 6; this closes
the INNER dual.

PROBES: RED cell `foreignQualifiedNestedValueDoesNotDeclineTheRow`
— the committed cell 6h shape (`@Path("/items")` direct beside
`@PathGroup(@PathGroup.Path("/ignored"))` — the WRAPPER is the
simple `@PathGroup`, its nested value the qualified foreign
`@PathGroup.Path`; the bot's original prose named the wrapper
`@Wrap`, corrected per the plan review)
⇒ the row keeps the PROVEN trust: /api/items, empty marker (RED
at 17c0ae37: the row declines). Controls: cell 6a (the simple
nested leak still declines), cell 6f (direct), cell 6g (the
foreign qualified WRAPPER — the outer side — still declines).
Boundary probes (scratch): the qualified canonical nested
@jakarta.ws.rs.Path("/x") inside a wrapper → NOT flagged (the
#262 carve-out byte-preserved); whitespace `@ Path ("/leak")` →
flagged (annotationType trims).

### 23.2 R7-2 (thread 5001444513 — missing members of a resolved source type return a provable miss)

SPEC (verbatim): "With `package other; public class Outer {}` and
a site that extends `other.Outer.Missing`, the qualified lookup
returns `noneOf()`. The prefix `other.Outer` resolves to a
declared type. `resolveDottedResolution` keeps only that
prefix's abstention flag, so the resolved type is lost. The full
spelling has no declaration. ... JLS 6.5 defines `Missing` as a
member of the reference type `other.Outer`. javac rejects this
site, so it is not a package miss. Callers that trust `noneOf()`
as a proven absence act on a result the source does not support.
... Abstain when a declared type prefix resolves and the full
spelling has no match. Keep `noneOf()` when no type prefix
exists."

VERIFIED at Universe:4483-4514 — the R6-3 consult discards the
prefix resolution, keeping only `.abstain()`. Valid.

FIX (composed with R7-3 — the same code region): the iterative
prefix loop TRACKS anyTypePrefix (any proper prefix that
RESOLVES as a declared type); after the full-spelling scan:
matches==0 ∧ anyTypePrefix ⇒ ABSTAIN (a missing member of a
resolved type — javac-error-typed, never a proven absence);
matches==0 ∧ ¬anyTypePrefix ⇒ noneOf (the genuine package miss
— the binary split-point probes downstream own it). This
GENERALIZES the bot's n-1-only suggestion deliberately: a leaf
missing under ANY type-bearing prefix (a.b.Outer.Missing with
a.b a type) is the same javac-error class — receipted here.

GROUND TRUTH probe (javac 17.0.21.1+2, run before GREEN): the
exact fixture errors ("cannot find symbol" at the extends site);
the genuine package-miss control errors differently ("package
... does not exist" — the R1-8 oracle).

PROBES: RED cell `missingMemberOfResolvedPrefixAbstains` — the
bot's fixture (other.Outer declared, extends other.Outer.Missing)
⇒ abstain (RED at 17c0ae37: noneOf). Controls: the existing
packageReadingAbsentHealthyNone cell stays noneOf; Q5a (the
unique full spelling) and Q5c (the duplicate prefix) unchanged.

### 23.3 R7-3 (thread 5001444528 — deep dotted imports can overflow the stack)

SPEC (verbatim): "`resolveDottedResolution` calls itself once for
each dot in the spelling. A wildcard import with thousands of
segments, such as `import p.p.….Outer.*;`, adds one stack frame
per segment before any declaration scan runs. ... Check the
proper prefixes in a loop instead of recursing. Move the
single-level declaration scan into a non-recursive helper. Call
that helper for each proper prefix, shortest to longest, and
return the abstention on the first duplicate. Keep the
full-spelling duplicate check and the existing abstention
results unchanged."

VERIFIED at Universe:4483-4488 — one frame per segment; the
SourceMetadataScannerState:95 precedent (overflow ~4000 segments
on 1 MB stacks). Valid.

FIX (the R7-2/R7-3 composition): extract the single-level scan
(the walkedSources × typeDeclarations loop with the
locallyEnclosed filter) into a private tri-state helper
`dottedSingleLevelResolution(scanner, dotted)`; the public
method iterates the proper prefixes shortest→longest (an
indexOf loop), consulting the helper directly — NO recursion:
any prefix abstain ⇒ abstain (the R6-3 semantics preserved
verbatim — the recursive design checked exactly the same prefix
set); track anyTypePrefix for R7-2; then the full-spelling scan
through the same helper with the R7-2 leaf rule. Same
abstention set as round 6, zero added frames.

PROBES: the existing Q5b/Q5c/R19-1 duplicate cells pin the
abstention set unchanged; a scratch depth probe (a synthetic
3000-segment dotted spelling through the seam — the loop is O(n)
scans, no frames); the full suite as the regression oracle.

### 23.4 R7-4 (thread 5001444541 — the qualified-superclass fixture does not supply a binary class)

SPEC (verbatim): "The fixture at lines 387-389 writes only
`demo/Usage.java`, which declares `extends some.binary.Only`.
... No `some/binary/Only.class` is supplied. The superclass is
absent, not present but unenumerable. The descriptions at lines
369-371 and 396-398 are therefore inaccurate. ... Either supply
a real `some.binary.Only.class` under the application classes
root so the binary probe runs and abstains, or keep the fixture
unchanged and revise the descriptions."

VERIFIED at WildcardInheritedMemberRungTest:387-398 — the seam
helper carries no classes; the description claims
present-but-unenumerable. Valid.

FIX: option A (the stronger cell) — a seamBinary-style helper in
the test (the WildcardOnDemandSupplierRungTest pattern) with
`qualified-superclass/classes/some/binary/Only.class` planted;
the description and assertion message then hold VERBATIM. The
first half (the simple RuntimeException arm) is unaffected.

PROBES: the cell itself (the UNPROVABLE verdict must survive
WITH the classfile present — a true binary-probe pin); the
suite run.

### 23.6 The plan-review amendments (adversarial round, confidence 88%)

1. MUST-FIX (§23.2, the blast-radius receipt): the
   anyTypePrefix abstain INSIDE resolveDottedResolution flips a
   LEGAL shape at the (b) on-demand candidate loop — `import
   other.Outer.*; import p2.*;` with `other.Outer` a declared
   source type lacking `Head`, `p2.Head` declared, `extends
   Head`: javac GROUND-TRUTH PROBED (exit 0, Usage.class
   produced) — p2.Head binds. Today the `other.Outer.Head`
   candidate consult returns noneOf ⇒ the loop CONTINUES and the
   site resolves DEFINITE; an in-helper abstain would terminate
   before p2 is consulted — a false abstention on a compilable
   program. RESOLUTION: the missing-member abstain is SCOPED to
   the (c) package-reading consult — the one caller that TRUSTS
   noneOf as a proven absence (the bot's own harm statement);
   resolveDottedResolution keeps its pure R6-3 public semantics
   (duplicate-prefix abstain only, itself a javac-error class);
   the (c) stage consults a new package-private
   `dottedTypePrefixResolves` helper (the same iterative
   single-level scan, any proper prefix resolving as a declared
   SOURCE type) at its miss, BEFORE the binary split-point
   probes — a source prefix with a missing leaf is
   "cannot find symbol" regardless of binary members (javac
   binds the SOURCE type). The two-valued consumers (:1123,
   Suppliers:109, Universe:2438, Resolution:565) collapse
   abstain≡noneOf to null — unchanged under either design; the
   Suppliers' noneOf→binary-probe continuation is the CORRECT
   javac semantics for member-type on-demand imports (verified:
   no member named Head in other.Outer ⇒ no supplier). The
   (b'')/:1341 directHead consult discards abstain (checks
   .resolved() only) — the R6-3 asymmetry noted here, unchanged.
2. MUST-FIX (stale prose): §23.5 step 3 gains — the
   resolveDottedResolution comment ("ONE recursive consult at
   n-1" → the iterative loop), the qualifiedSpellingResolution
   (c)-clause javadoc (the miss now carries the missing-member
   gate beside the binary probes), and the round-6 Suppliers
   widening notes stand unchanged (their consults keep pure
   R6-3 semantics under the scoped design).
3. NICE (prose): §23.1's fixture text corrected to the committed
   cell 6h shape (`@PathGroup(@PathGroup.Path("/ignored"))`).
4. NICE (boundary pin, RECEIPTED not celled): duplicate full
   spelling under a resolved prefix — both paths abstain (the
   duplicate check inside the helper fires first, the (c) gate
   second); the ordering is immaterial to the verdict; a unique
   prefix with a duplicate full spelling requires a same-file
   literal-`$` collision (the P18 family's own residuals) — no
   new cell.

### 23.5 Execution order (TDD)

1. Ground-truth javac probe for R7-2 (missing member vs package
   miss error texts).
2. RED: the two new cells (23.1 foreign-qualified nested, 23.2
   missing member) — RED at 17c0ae37; the R7-4 fixture
   strengthening is test-only (green-on-arrival expected).
3. GREEN: the TextLayer09 one-liner; the resolveDottedResolution
   iterative refactor carrying R7-2; the R7-4 helper.
4. Scratch probes (23.1 boundaries; the 23.3 depth argument).
5. Gates (lint WILL drift — the WBU shapes again), push, four
   inline replies (≥65 s apart), `@coderabbitai full review`,
   the watch re-armed.

## 24. The CodeRabbit ROUND 8 on PR #367 — the single finding + the merge receipt (at 8930021a)

### 24.1 The merge of main b86ff653 (the conflict resolution receipt)

Main's #363/#369 PR-3 (the lexical/compact/walk residuals) advanced
during round 7; the per-commit replay of the T-6 history would have
resolved the same regions 20+ times, so the branch MERGED main
(the repo squash-merges — the branch history is reviewable only;
one semantic pass, receipted in the merge commit). The weave:
InterleavedState became the FIVE-field record (chainEstablished
composed with main's #351-item-20 AMBIGUOUS bit; every mint site
re-keyed; the ambiguous null-chain branch carries BOTH flags; the
anonymous-owner branch keeps chainEstablished=true — the abstained
bit is its degrade channel); the sensor family joined with main's
switchGroupScopeEnd/isSwitchLabelAt; the lint baseline re-derived
at the merge head (11 retired, 3 added, 55→47). Full suite green
at the merge (both sides' cells together); lint PASS.

### 24.2 R8-1 (thread 5002107392 — exclude qualified annotations from the simple-occurrence sensor)

SPEC (verbatim): "If a route method contains this body, the sensor
incorrectly blocks its canonical @Path binding: `class Path {
@interface Marker {} }` / `@Path.Marker String value = \"\";`.
`@Path.Marker` passes this boundary check because `.` is not an
identifier part. It is not a simple @Path occurrence. The local
Path also does not shadow the method's annotation before the
body. Java 17 permits the nested annotation declaration in this
local class. Check the complete annotation type before reporting
a simple occurrence. Preserve detection of an actual simple
@Path after the local declaration."

VERIFIED at blockLocalInScopeAtOccurrence (the sensor's scan):
the token boundary check rejects identifier-part continuations
but a `.` continuation (@Path.Marker, a QUALIFIED spelling)
passes. Valid.

FIX: the boundary check gains the `.` exclusion — a qualified
spelling (@Path.Marker, and the dotted canonical @jakarta...Path
forms that could ever match the token) is never a simple
occurrence. The dot-exclusion is the COMPLETE-TYPE check in the
masked scan's own grammar (the parser-selection ruling's
import-line/token-scan exemption class — same as the round-6/7
predicate narrows, no new regex).

SIBLING SWEEP: main's #363 B8 blockLocalShadowBetween is
POSITION-based (the innerLevel's declaration start — no token
scan, no flaw); the K90 namesakeDeclarations filter excludes
locals wholesale; the round-5/6/7 wrapper predicates already
carry the type-based discipline. The sensor's scan is the only
token-boundary site.

PROBES: RED cell `qualifiedNamesakeAnnotationInBodyDoesNotBlockProven`
(the bot's exact fixture: a local class Path with a nested
@interface Marker, `@Path.Marker String value = \"\";` in the
body, the canonical method @Path outside) ⇒ /api/items, empty
marker (RED at 8930021a: the sensor fires, the rung-8 PROVEN
blocks, the marker rides). Controls: the existing simple-local
cells (the R3-3 family) still fire; boundary scratch probes
(@Path("/x") after the local fires; @Path.Marker never;
@Pathx never — the identifier-part check; the canonical
qualified spelling never matches the token).

## 25. The CodeRabbit ROUND 9 on PR #367 — the three-finding resolution plan (at 8b1eaa7f)

Three Minors, all verified against the code.

### 25.1 R9-1 (thread 5003807124 — malformed static wildcard imports reach the PROVEN baseline)

SPEC (verbatim): "import static.other.*; does not compile, because
static is a reserved keyword. The extractor accepts it as a
package ... The malformed-static checks match only import static
Name; and import static.a.b; They do not record the .* form, so
the reason slot stays empty ... The baseline gate then returns
PROVEN_CANONICAL ... Extend the malformed-static check so a static
import with a .* tail records a reason. The gate then abstains
for this file. The same helper also drives the abstention at
WildcardBindingUniverse.java:2546, so that path abstains as well."

VERIFIED: onDemandImportedPackages (Resolution:965-979) captures
`static.other` as a package (reserved words pass the identifier
char classes); malformedStaticImportReasons (821-845) — the
oneSegment pattern ends at `;`, the keywordDot pattern ends at
`;` with no `.*` tail — neither matches `import static.other.*;`.

FIX: a THIRD pattern in malformedStaticImportReasons —
`import static <dot-joined segments> .* ;` (the keywordDot body
plus the on-demand `\.\*` tail), recording
`malformed_static_import:<segments>`. The legal `import static
other.Outer.*;` does NOT match (no dot immediately after
`static`'s whitespace — verified against the existing cells'
shapes).

PROBES: RED cell `malformedStaticWildcardImportAbstains` — the
bot's fixture (import static.other.*; + the canonical wildcard +
a top-level type) ⇒ UNPROVABLE with the reason (RED at 8b1eaa7f:
PROVEN_CANONICAL on the empty slot). Controls: the existing
malformed-static cells (R18-5), the LEGAL static on-demand import
cells (the T-5 family) unchanged. javac ground truth: `import
static.other.*;` errors (reserved keyword).

### 25.2 R9-2 (thread 5003807142 — local-class members match a top-level type's direct member lookup)

SPEC (verbatim): "memberTypesOfName selects members by simple
name and rendered owner only. It does not check that the member
is declared inside the type it is matched against. A member of a
local class can therefore satisfy a lookup for a literal
top-level type whose name equals the local's rendered name ...
Require each match to sit positionally inside the resolved
declaration, using declarationStart(). Apply this to every caller
of memberTypesOfName, including the single-static callers.
directMembersOf already applies this rule for the same
collision."

VERIFIED: memberTypesOfName (Suppliers:272-292) matches by render
equality (`typeContaining == declared + "$" + name`) with NO
positional identity; directMembersOf/isDirectMemberOf
(Universe:4984-5035, the #349 round-2 discipline) is the exact
precedent. Four callers (singleStaticImportKindDecisionResolving
:127, prefixHierarchyKindResolving :232, onDemandSupplierPresent
:1649/:1698), each with the ResolvedType in scope.

FIX: memberTypesOfName gains the ownerDeclarationStart parameter
and the isDirectMemberOf conjunct (isDirectMemberOf drops
`private` → package-private for the cross-class call, same
package); all four callers pass prefixType.declarationStart() /
resolved.declarationStart().

PROBES: RED cell mirroring the #349 cell-7 shape at the supplier
seam — a top-level literal-`$` type `p.Holder$1L`, a local class
inside Holder rendering `Holder$1L` whose member namesake
collides; the single-static/type-on-demand consult must see the
TOP-LEVEL's truth (the local's member never satisfies the
lookup). Control: the #349 cells and the T-5 kind-gate cells
unchanged (the suite is the oracle).

### 25.3 R9-3 (thread 5003807152 — the token after whitespace before classifying a simple occurrence)

SPEC (verbatim): "With class Path { @interface Marker {} }
followed by @Path . Marker String value = \"\";, charAt(after) is
a space. This condition reports a simple @Path occurrence ...
Whitespace does not change the qualified annotation name. Inspect
the next non-whitespace token, or compare the complete parsed
annotation type. Preserve detection of simple @Path and rejection
of @Pathx."

VERIFIED: the round-8 boundary check (Universe:1889-1894) reads
charAt(after) directly — the spaced `@Path . Marker` form slips
past the dot exclusion.

FIX: skip whitespace forward from `after` before the boundary
check (the next non-whitespace token decides: `.` ⇒ qualified,
identifier-part ⇒ the prefix-namesake rejection, `(`/end ⇒
simple). The spaced `@ Path` head form remains unfindable by the
contiguous token search (the pre-existing gap, unchanged).

PROBES: RED cell `spacedQualifiedNamesakeInBodyDoesNotBlockProven`
— the round-8 cell 6i fixture with `@Path . Marker` spelled with
whitespace ⇒ /api/items, empty marker (RED at 8b1eaa7f: the
sensor fires). Controls: cell 6i (the compact `@Path.Marker`)
and the simple-local R3-3 cells unchanged; @Pathx rejection
pinned by the existing boundary cells.

### 25.4 Execution order (TDD)

1. RED: the three cells — all RED at 8b1eaa7f.
2. GREEN: the third malformed pattern; the memberTypesOfName
   positional identity; the whitespace-skip.
3. Gates (lint drift expected — the WBU/WBS shapes), push, three
   inline replies (≥65 s apart), @coderabbitai full review, the
   watch re-armed.

### 25.5 The plan-review amendments (adversarial round, confidence 92%)

1. MUST-FIX (§25.2 sibling sweep CLOSED): `declaredMemberType` /
   `declaredMemberAmbiguous` (Universe:2339-2374) carry the SAME
   render-only matching — FIXED with the isDirectMemberOf
   conjunct, threading the enclosing level's declaration start
   at all three call sites (the rung-2 loop :2273/:2277 and the
   ambiguity guard :2095); a rung-2 RED cell added (the
   primary-bug-class shape: a false DEFINITE member shadow).
   RECEIPTED: the tailWalk member match (Universe:1572-1587)
   already applies the positional bounds AND the local filters —
   covered; `prefixAccessibleToImporter` (Suppliers:334-342)
   selects the level by bare render — the #349 collision would
   flip an accessibility verdict, REGISTERED on the parent #264
   residual register (the threading ripples through every
   accessibility caller; the single-static T-5 cells pin the
   well-formed shapes).
2. MUST (§25.3): the whitespace skip's own loop condition checks
   `after < masked.length()` BEFORE charAt — the boundary check's
   existing `after >= masked.length()` arm covers end-of-source;
   the ordering is safe by construction (stated per the review).
3. NICE (§25.1): the third pattern's capture is
   whitespace-stripped (the keywordDot discipline, one
   deduplicated reason for the spaced and compact spellings) and
   the tail mirrors onDemandImportedPackages'
   `\s*+\.\s*+\*\s*+;` tolerance; the reason detail carries the
   `.*` suffix (distinct from the single-type form).
4. NICE (§25.4 step 2.5, the stale-prose pass):
   blockLocalInScopeAtOccurrence's doc (the whitespace-skipped
   boundary + the dot exclusion), memberTypesOfName's doc (the
   positional conjunct, mirroring directMembersOf),
   malformedStaticImportReasons' doc (the third `.*` shape).
5. NICE (control cells): `@Path  ("x")` (space before the paren —
   simple before and after, a regression pin) and the
   whitespace-spelled malformed wildcard
   (`import static . other . * ;`).

## 26. The CodeRabbit ROUND 10 on PR #367 — the three-finding resolution plan (at d732db15)

Three Minors, all precision follow-ups on the round-9 folds,
verified against the code.

### 26.1 R10-1 (thread 5004770223 — the nested-wrapper marker fires for explicit single-type imports)

SPEC (verbatim): "The branch at lines 180-184 checks only the
verdict and the nested-occurrence predicate. It does not check
whether the binding came from a wildcard import. A single-type
import such as `import jakarta.ws.rs.Path;` also returns
PROVEN_CANONICAL ... the branch emits route_values_wildcard_
ambiguous. The documented scope of this exception is a
wildcard-bound occurrence, so the wildcard label is wrong for
this definite binding. Limit the wildcard-ambiguity marker to
wildcard-bound bindings. Choose the replacement for the
explicit-import case deliberately. Do not change
ladderTrustedArguments."

FIX: the marker branch gains the WILDCARD-BOUND condition — the
occurrence is wildcard-bound only when NO explicit import names
the binding (JLS 6.4.1: a single-type import — or an effective
single-static TYPE import — outranks every wildcard): the
condition consults the file's single-type imports of the row
name and the effective single-static prefixes (the same views
the ladder itself uses). For the EXPLICIT-import PROVEN with a
nested wrapper: NO marker (the label is wrong for a definite
binding); ladderTrustedArguments still declines the row (the
bot's keep-clause — the wrapper value is never trusted as route
metadata under either provenance), the canonical fallback
extracts, and the nested value's canonical-channel handling is
the #262 residual family (receipted in the reply).

PROBES: RED cell `explicitImportNestedWrapperCarriesNoMarker` —
`import jakarta.ws.rs.Path;` (the canonical single-type) +
@WrapPath(@Path("/leak")): the marker stays EMPTY (RED at
d732db15: route_values_wildcard_ambiguous), the direct class
path extracts. Controls: cell 6a (the WILDCARD leak family)
keeps the marker; cell 6f unchanged.

### 26.2 R10-2 (thread 5004770234 — ambiguous owner renders drop a legitimate member shadow)

SPEC (verbatim): "The positional check in
enclosingPositionallyContainsOwner returns false whenever more
than one declaration renders as ownerTypeName. A local class can
produce that count ... When the literal type declares its own
Produces member and an annotated producer method uses it, the
member's shadow is dropped ... The shadow decision should depend
on the identity of the owner declaration, not on how many
declarations share its rendered name. The same change also needs
to apply to memberTypeShadowsImportForHeader."

FIX: the ambiguity COUNT branch is replaced by the IDENTITY
question — the member's innermost encloser E (by position) must
contain SOME declaration rendering ownerTypeName (positionally:
E.start <= owner.start < E.end). The collision fixture (the
local L encloser) contains no owner-rendering declaration → no
shadow ✓; the bot's shape (the member inside the TOP-LEVEL, the
owner nested in the SAME top-level) → the owner IS inside E →
shadow ✓ regardless of the render ambiguity. Both guard variants
share the helper — one change covers both.

PROBES: RED cell at the guard seam — the top-level literal-$
Holder$1L declaring its own Produces member beside the local
collision; memberTypeShadowsImportFor(file, "Produces",
"p.Holder$1L$C") must fire (RED at d732db15: false — the count
branch). Controls: the round-9 collision cells (6l/6m shapes)
stay unshadowed; the K133/K147 cells unchanged.

### 26.3 R10-3 (thread 5004770248 — a bare @Name marker followed by whitespace and an identifier)

SPEC (verbatim): "The round-9 whitespace skip also moved the
identifier-part test ... A marker annotation followed by
whitespace and a declaration is now rejected as a prefix
namesake ... blockLocalNamesakeShadows then returns false. The
rung-8 gate can return PROVEN_CANONICAL over a shadowed
occurrence. This is the direction the repository forbids: a
false definite. Fix: test the identifier boundary on the
character directly after the name. Skip whitespace only for the
`.` check."

FIX: the bot's exact diff — the identifier-part test runs on
the char DIRECTLY after the token (reject @Pathx, accept
@Produces + newline + declaration); the whitespace skip runs
only for the `.` check (@Path . Marker stays qualified; @Path
("/x") stays simple).

PROBES: RED cell at the Q13b seam — a local `class Produces { }`
before a marker `@Produces` + newline + method declaration in
the same body: the sensor fires (UNPROVABLE; RED at d732db15:
PROVEN). Controls: cells 6i/6k (the qualified forms), the
Q13b-cr9 spaced-paren control, the R3-3 family unchanged.

### 26.4 Execution order (TDD)

1. RED: the three cells (26.1 route-level, 26.2 guard-level,
   26.3 seam-level) — all RED at d732db15.
2. GREEN: the wildcard-bound condition; the identity-based
   owner check; the two-stage boundary test.
3. Gates (lint drift expected), push, three inline replies
   (≥65 s apart), @coderabbitai full review, the watch re-armed.

## 27. The CodeRabbit ROUND 11 on PR #367 — the four-finding resolution plan (at 7e47658d)

Four Minors: two are residuals registered in earlier rounds now
demanded as fixes; one is test hygiene; one is an OWNER-RECEIPT
question.

### 27.1 R11-1 (thread 5005389846 — the wrapper predicate regex lacks an owner receipt) — THE OWNER DECISION

SPEC (verbatim): "AGENTS.md requires an explicit owner-receipted
justification for each regex site that handles Java syntax ...
docs/plans/PLAN-321.md does not contain that receipt for this
helper ... Either parse the nested annotations with
JavacTask.parse() in this helper, or record the owner's receipt
for this specific site before merge."

THE DRAFT RECEIPT (presented to the owner for signature — the
agent cannot self-receipt): the
simpleOccurrenceNestedInWrapperValue predicate reuses the
#300-hardened ANNOTATION_OCCURRENCE machinery VERBATIM — the same
possessive pattern, the same normalizedAnnotationCapture
post-match comparison, the same matchingDelimiter — that
annotationOccurrences (its sibling in the same layer, the
occurrence reader the whole annotation surface depends on) has
run under since #300, with the possessive-backtracking fix
hardened by two plan-review probe rounds. The predicate adds NO
new regex; its edge behavior is cell- and probe-pinned (the
round-5 eleven-probe family, the round-6 canonicalSet narrowing,
the round-7 annotationType narrowing, each with boundary classes
run at the fold). The javac-parse migration is registered as a
follow-up on the parent #264 (the same migration question INFO-5
left open for the block-local token scan — the two scans share
the migration). PENDING THE OWNER SIGNATURE — the reply states
the receipt is recorded on signature.

### 27.2 R11-2 (thread 5005389859 — accessibility by the resolved declaration offset)

SPEC (verbatim): "This call discards declarationStart().
prefixAccessibleToImporter then selects the first declaration
with the same rendered name ... Pass the resolved offset into
the accessibility helper. Apply this identity check to the
qualified head, on-demand candidate and package-reading call
sites. Public imported heads must remain eligible."

VERIFIED at Suppliers:343-349 — the FIRST render match wins; the
#349 collision checks the WRONG declaration (the bot exact repro:
a public local X beside a private literal-$ Holder$1L.X; the
import resolves the private one; the helper checks the public
local). The round-9 residual registration on #264 superseded by
this fix.

FIX: prefixAccessibleToImporter gains the declarationStart
parameter; the level is selected by IDENTITY
(type.start() == declarationStart), never the first render; the
chain walk above (innermostEnclosing) is already positional.
All call sites pass resolved.declarationStart() (the qualified
head gate, the (b) candidate stage, the (c) package reading, the
onDemandSupplierPresent consult).

PROBES: RED cell `privateHeadUnderRenderCollisionAbstains` —
the bot exact repro (the public local X in Holder.m(), the
private X inside the top-level Holder$1L, `import p.Holder$1L.X;`
+ extends X.Base from another file): ABSTAIN (RED at 7e47658d:
the HIT through the wrong declaration's accessibility).
Controls: the public-imported-head cells (Q3j etc.) unchanged;
the round-9/10 collision cells unchanged.

### 27.3 R11-3 (thread 5005389872 — the spaced @ Name head form)

SPEC (verbatim): "Java permits `@ Path(\"/items\")`. The
occurrence reader normalizes this spelling, but this sensor
searches only for contiguous @Path ... Skip whitespace after
@ before matching the identifier. Preserve the immediate
identifier-boundary check and the separate qualification-dot
check."

VERIFIED at Universe:1882 — the contiguous token search. The
pre-existing gap, receipted in §23.3 as unfindable — now fixed.

FIX: the scan searches the @ then skips whitespace to the name
start; startsWith(simpleName) matches the identifier; the
round-10 two-stage boundary checks follow unchanged (identifier
on the direct char; whitespace skip only for the dot). The
@ Pathx spaced-prefix form rejects via the direct-char test;
the @ jakarta... qualified forms never match the name at the
whitespace-skipped position.

PROBES: RED cell `spacedHeadMarkerFiresTheSensor` (the Q13b
in-scope fixture with `@ Path("/items")` — UNPROVABLE, RED at
7e47658d: PROVEN_CANONICAL). Controls: the Q13b family (the
contiguous spellings) and the round-8/10 boundary cells
unchanged; `@ Path . Marker` stays qualified.

### 27.4 R11-4 (thread 5005389885 — assert the route exists before the marker)

SPEC (verbatim): "If extraction drops this route,
routeAbstentionCode returns \"\" from its empty-stream fallback.
This test then passes without checking any route evidence.
Assert that routes(facts, CALLEE) is nonempty before this
assertion."

FIX: cell 6o gains the nonempty-routes assertion (test-only;
also applied to the other marker-only cells in the family — the
sibling sweep: every SkeletonTest cell that asserts only the
code gains the guard).

### 27.5 Execution order (TDD)

1. RED: 27.2 + 27.3 cells — RED at 7e47658d; 27.4 is test-only.
2. GREEN: the identity-selected level; the spaced-head scan;
   the guards; the owner receipt recorded on signature.
3. Gates (lint drift expected), push, four inline replies
   (≥65 s apart), @coderabbitai full review, the watch re-armed.

### 27.6 The plan-review amendments (adversarial round, confidence 90%)

1. MUST (§27.2): SIX call sites enumerated — Universe:1261 (the
   (a) qualified head), :1430 (the (b) candidate), :1474 (the
   (c) package reading); Suppliers:122 (the P-k22 single-static
   kind gate), :1444 (the R1-3 declared supplier arm), :1653
   (onDemandSupplierPresent). FINAL SIGNATURE: the `declared`
   render param is DEAD after identity selection — dropped;
   prefixAccessibleToImporter(file, int declarationStart, String
   importerPackage), the level selected by
   type.start() == declarationStart. SIBLING SWEEP: Universe:1576
   (the tailWalk member match — already positionally bounded,
   RECEIPT covered); Universe:4117 and :4891 (ResolvedType
   declaredName minted from the typeContaining render while the
   START is the identity — RECEIPT: the render is the DISPLAY
   identity for the ResolvedType consumers, all render-sensitive
   consumers (the tail walk, the member consults) already
   positionally keyed; the collision would need a same-file
   literal-$ render AND a consumer comparing renders without
   position — the memberTypesOfName/declaredMemberType/guard
   conjuncts close those since round 9/10); the prefixAccessible
   javadoc (Suppliers:330-334) updated for identity selection.
2. MUST (§27.4): the sweep is REPO-WIDE — the empty-expected
   cells lacking a preceding paths assertion, enumerated by
   method per file: WildcardBindingSkeletonTest (cell 6o —
   guarded; the media cells 6c/6d carry assertRouteProduces/
   Consumes expectations that pin the route implicitly — receipt
   excludes them), WildcardStaticImportKindGateTest (the
   mixed-pair-collapse cell ~:1719), WildcardInheritedMemberRungTest
   (the qualified-superclass arm, cell 18 second half ~:394).
   The nonempty-expected cells are SELF-GUARDING (a dropped route
   fails the code assertion) — excluded by receipt.
3. MUST (§27.3): the boundary probes RUN (a scratch family):
   `@` as the block's last char; `@` + whitespace + end;
   the name extending past blockEnd; the foo@Path left-boundary
   PARITY (the old contiguous search matched it too — the fix is
   exact parity, stated); the tab/newline spellings. The
   sensor javadoc + the R10-3 inline comment record the
   spaced-head fold. NICE receipts registered on #264: the
   `@/*c*/Path` comment form (the whitespace-only skip misses
   it); the comment-resident match parity (the masked source is
   not comment-stripped — a pre-existing fail-closed class).
4. NICE: §23.3 "unfindable" receipt superseded; the round-9
   prefixAccessibleToImporter residual registration on #264
   closed by this fix.

## 28. The CodeRabbit ROUND 12 on PR #367 + the OCR pass — the three-finding resolution plan (at 4c6fb7ac)

### 28.1 R12-1 (thread 5008593755 — the blank-package gate missing from the on-demand candidate stage)

SPEC (verbatim): "The package-reading stage abstains when it
matches a declaration from the unnamed package and the occurrence
file has a package (the R1-8 gate) ... The on-demand candidate
stage has no such gate ... A type in the unnamed package is
invisible from a packaged compilation unit, so javac rejects the
import line. The adapter still returns a definite HIT ... Add
the same check as Line 1462-1466 before the accessibility gate.
Then add a cell next to blankPackageMatchInvisibleFromPackagedCu
for the on-demand shape. The same gap applies to a dotted
type-on-demand prefix that names an unnamed-package type, such
as `import Outer.Inner.*;`."

VERIFIED at Universe:1416-1434 — the (b) candidate HIT path
runs the health and accessibility gates but NOT the R1-8
blank-package visibility gate; the unnamed-package member's
dotted form (`a.Head`) masquerades as a package-qualified
candidate.

FIX: the R1-8 conjunct added at the (b) candidate stage before
the accessibility gate — a candidate whose file has a BLANK
package while the occurrence file is packaged ⇒ ABSTAIN (javac:
"package a does not exist" — the same oracle as the R1-8 fold).
SIBLING SWEEP: the (a) head stage cannot see unnamed-package
declarations (the head is simple; the same-package rung requires
package equality); the (b')/(b'') stages consult suppliers, not
candidates; the dotted type-on-demand prefix shape
(`import Outer.Inner.*;`) routes through the SAME (b) candidate
stage — covered by the one gate.

PROBES: RED cell `blankPackageOnDemandCandidateAbstains` — the
bot exact repro (the unnamed-package `a` with nested Head.Tail,
`import a.*;` + `extends Head.Tail` from packaged demo):
ABSTAIN (RED at 4c6fb7ac: the HIT a$Head$Tail). Controls: the
R1-8 cell blankPackageMatchInvisibleFromPackagedCu (the (c)
shape) unchanged; the default-package OCCURRENCE control keeps
the match (the R1-8 control's mirror).

### 28.2 R12-2 (thread 5008593778 — the rung-2 collision cell pins nothing) — THE CELL CORRECTION

SPEC (verbatim): "The top-level class is Holder$2L, so the
rung-2 lookup on p.Holder$2L never matches the local member.
The cell passes even when the isDirectMemberOf conjunct in
declaredMemberType is removed. Rename the top-level class to
Holder$1L ... Revert that conjunct and run the cell to confirm
it fails."

VERIFIED — the round-9 diagnostic rename (Holder$1L → Holder$2L,
the collision-breaking control) was left in the committed cell;
the assertion message still names Holder$1L. The cell is a
no-op pin.

FIX: the bot exact diff — the fixture restored to Holder$1L
(the colliding render); the FAULT-INJECTION check run on the
committed tree (revert the isDirectMemberOf conjunct in
declaredMemberType, confirm the cell fails, restore — the §14
discipline). RECEIPT: the declaredMemberAmbiguous conjunct
needs two same-named members — not covered by this fixture, the
bot's own note; the Q-cr10 guard cell covers the
memberTypeShadowsImportFor arm.

### 28.3 OCR-1 (the OpenCodeReview pass — the formatting glitch)

The ocr_review run (origin/main..HEAD, 7 findings, 11 files)
surfaced: typePrefixClassfiles (Suppliers:1307) — the first
statement on the opening-brace line (`{    String[] segments`),
a MERGE ARTIFACT from the b86ff653 merge (the same-line shape
visible at the merge). FIXED: the statement moved to its own
line (behavior identical, cosmetic). The run's remaining six
findings could not be extracted (the first response's giant
per-finding thinking field consumed the output budget; the
re-run reused the cache and emitted nothing) — the next OCR run
at the new head re-reports fresh.

### 28.4 Execution order (TDD)

1. RED: the 28.1 cell — RED at 4c6fb7ac; 28.2 is the fixture
   correction + the fault-injection check; 28.3 cosmetic.
2. GREEN: the R1-8 conjunct at the (b) stage; the cell rename;
   the formatting fix.
3. Gates, push, three inline replies (≥65 s apart) — 28.3
   carries no thread, its receipt rides the commit —
   @coderabbitai full review, the watch re-armed.

### 28.5 The plan-review amendments (adversarial round, confidence 93% — arrived post-push, folded as round 12.5)

1. MUST (§28.1, ORACLE-FALSIFIED): the pushed conjunct
   (candidate blank ∧ occurrence packaged) leaves a live false
   DEFINITE in the blank-OCCURRENCE mirror — `import a.*;` is
   ILLEGAL from any occurrence package (javac 17.0.21.1+2 run by
   the reviewer: "package a does not exist", exit 1, from a
   default-package CU too — an on-demand import can never
   legally name an unnamed-package type). STRENGTHENED: the (b)
   gate is candidate-blank ⇒ ABSTAIN, UNCONDITIONALLY; the
   blank-occurrence control cell asserts ABSTAIN with the javac
   receipt (never a false-HIT oracle).
2. MUST (§28.2 — the shipped disposition CONFIRMED, the review
   premise corrected): the shipped cell IS option (b) — UNPROVABLE
   with the B9 fail-closed receipt — and the fault-injection DID
   discriminate (the review claimed member(i) is unreachable
   under the B9 abstention; empirically member(i) runs FIRST —
   removing the levelDeclaresMemberType conjunct mints the false
   SHADOWED, the injection receipt at 03bef718). The B9-pinned
   level-resolution threading (option (a)) stays an owner
   decision on #264 — touching main's pinned fail-closed is out
   of this round's scope.
3. MUST (the (a)-stage sweep sentence CORRECTED): the single-TYPE
   import arm (:1142-1147) and the T-5 single-static arm CAN mint
   a blank-package definite from a packaged CU (`import a.Head;`)
   — PRE-EXISTING on main (#350), REGISTERED on #264 with the
   other javac-migration residuals.
4. MUST (the javadoc enumeration): the (b)-stage gate list at
   :1180-1189 gains the blank-package clause.
5. MUST (the bot's dotted-prefix shape pinned): the
   `import Outer.Inner.*;` cell (the unnamed-package Outer with
   nested Inner.Head) — abstains through the same strengthened
   gate.

## 29. The CodeRabbit ROUND 13 on PR #367 — the three-finding resolution plan (at 772a6ef3)

Three Minors (reviewed at 03bef718; none covered by the
round-12.5 strengthening).

### 29.1 R13-1 (thread 5009206388 — the Unicode-escaped annotation head)

SPEC (verbatim): "Java translates \u0040 to @ before lexing ...
The guard does not match the escaped head, so the scanner trusts
/leak as the class path ... Decline the row when the annotation
block contains a Unicode escape for @, that is \u0040 with any
number of u characters. Return null from the same branch, so the
existing abstention marker applies. Add a test for the escaped
spelling."

FIX: both wrapper-value seams (ladderTrustedArguments and
ladderAmbiguityEvidence — the trust/marker pair must agree) gain
the escape sentinel: a rawBlock containing the regex
`\\\\u+0040` (any number of u's — JLS 3.3) ⇒ the row declines
with the marker (a new fact-level reason
unicode_escaped_annotation_head). The whole-block sentinel is
deliberately conservative: an escaped @ anywhere in the block
makes the annotation grammar untrustworthy at the text layer
(the same class as the javac-parse migration residual, #264).
PROBES: RED cell — the bot exact fixture (the escaped
\u0040WrapPath(@Path("/leak")) class header): the row declines
with the marker (RED at 772a6ef3: /leak trusted, no marker).
Controls: the four leak cells, cell 6f, the escape-free cells
unchanged. The JLS 3.3 receipt: javac 17 probed.

### 29.2 R13-2 (thread 5009206408 — the one-segment type prefix skipped)

SPEC (verbatim): "For an unnamed-package public class a { public
@interface Path {} }, a named-package file can contain import
a.*; ... That import is invalid: an imported type must belong to
a named package ... Resolve the prefix before treating a
one-segment name as package-only. If it resolves to an
unnamed-package type, retain abstention evidence. Keep an
ordinary package import such as import p.*; eligible."

FIX: the one-segment skip at typeOnDemandSupplierReasons:1248
gains the resolution — a one-segment prefix that RESOLVES as a
type whose file is BLANK-package ⇒ the reason
on_demand_type_supplier:<prefix> (the import line is invalid,
the javac oracle "an imported type must belong to a named
package" — the round-12.5 oracle family); a one-segment prefix
resolving as a PACKAGED type ⇒ the type-supplier consult owns it
(the R13-2 fold: the skip was the residual of the pre-T-6
"package form" comment — a one-segment TYPE was never package
content); a one-segment prefix resolving NOWHERE ⇒ the package
consult's (skip, as today). The package supplier's own skip
(:1421-1423) unchanged — the type-supplier reason covers the
shape.

PROBES: RED cell — the bot exact fixture (the unnamed-package
a with the nested @interface Path, import a.*; + the canonical
wildcard + a simple @Path): UNPROVABLE with the reason (RED at
772a6ef3: PROVEN_CANONICAL). Controls: the ordinary
import p.*; cells unchanged; the round-12 blank-package cells
unchanged.

### 29.3 R13-3 (thread 5009206418 — the qualified back edge and the cycle guard) — HEAVY LIFT, THE OPEN DESIGN

SPEC (verbatim): "For a same-file cycle such as class A extends
p.B and class B extends p.A, the cycle guard does not abstain.
The back-edge name p.A never equals the occurrence's simple name
A ... The cycle check should compare the resolved declaration of
each back-edge name with the occurrence declaration, not the raw
token. Abstaining on any unresolved qualified back edge is
another option, but it also removes verdicts for valid qualified
hierarchies. The choice is open."

FIX (the design decision, made per the adapter's own doctrine —
abstention over fabrication when identity cannot be established
cheaply): the guard's name-matched pre-check GAINS the qualified
back-edge resolution — a back-edge name containing a DOT is
RESOLVED through resolveDottedResolution; a resolution whose
declaration sits in the same physical file AND whose
declarationStart equals the occurrence declaration's start ⇒
CYCLIC (the identity comparison the bot names); an ABSTAINING
resolution (ambiguous/unresolvable) ⇒ CYCLIC (fail-closed — a
qualified back edge that cannot be identity-resolved is the
undeterminable state); a resolution to a DIFFERENT declaration ⇒
not-cyclic (the valid qualified hierarchy keeps its verdict).
The raw-token pre-check stays as the fast path; the resolution
runs only for qualified names (bounded, same-file).

PROBES: RED cell — the bot's exact cycle (A extends p.B, B
extends p.A in one file, the Path member in B): UNPROVABLE (RED
at 772a6ef3: SHADOWED). Control — the valid qualified hierarchy
(A extends p.B, B extends q.C, the member in C... simplified:
B extends p.C with C real): the verdict unchanged. javac oracle:
the cyclic pair errors ("cyclic inheritance" — the r11-8
receipt's own family).

### 29.4 Execution order (TDD)

1. RED: the three cells — RED at 772a6ef3.
2. GREEN: the escape sentinel; the one-segment resolution; the
   qualified back-edge identity.
3. Gates, push, three inline replies (≥65 s apart),
   @coderabbitai full review, the watch re-armed.

### 29.5 The plan-review amendments (adversarial round, confidence 88%)

1. MUST (§29.3): the TRI-STATE mapping split — abstainOf ⇒
   CYCLIC (the undeterminable state, fail-closed); noneOf ⇒
   NOT-CYCLIC **AMENDED (R15-2, thread 5010190269): a noneOf
   miss does NOT prove non-cyclic identity until the spelling
   is also ruled out RELATIVE TO THE OCCURRENCE'S PACKAGE —
   the noneOf arm re-resolves with the occurrence's package
   prefix (the package-relative retry, §31.2) before any
   not-cyclic verdict; the classpath-qualified back edge
   keeps its verdict**; hit ⇒
   samePhysicalFile ∧ declarationStart == occurrenceStart ?
   CYCLIC : NOT-CYCLIC. The classpath control cell added (the
   same-file superclass extending a qualified BINARY name —
   verdict unchanged). The prefix-abstain propagation (a walked
   source declaring a colliding prefix type) ⇒ cyclic ⇒
   UNPROVABLE — receipted (the CU is javac-error anyway).
2. MUST (§29.2): the consult is resolveDottedResolution; the
   PACKAGED arm DROPPED (unreachable — a one-segment spelling
   only ever hits a blank-package declaration); the SAME-PACKAGE
   one-segment import (import a.*; in package p where p.a is a
   same-package type — legal Java, JLS 6.5.5/7.5.2) RECEIPTED
   as the registered residual on #264 (both consults miss the
   dotted form "a"; a context-aware fullUniverseTypeFile consult
   would need the :1421 mirror — the follow-up). The reason is
   UNCONDITIONAL for a blank-package one-segment type (the
   import line is error-typed — the javac oracle "package a does
   not exist", run for the on-demand form — every row in the CU
   abstains; the no-member control cell added). The :1421
   package-supplier skip mirrors the same resolution (a
   blank-package one-segment type resolves as a type — the skip
   now lands in the type consult's reason, no double-count).
3. MUST (§29.1): the sentinel runs on
   maskStringLiterals(stripComments(rawBlock)) — the same masked
   view the predicate uses (a \u0040 inside a string literal or
   comment false-declines on rawBlock; the masked view keeps the
   real escaped-head case and drops the false positives). The
   marker-arm placement: the round-5 exception arm's condition
   EXTENDS to (predicate OR sentinel) with the NEW reason
   unicode_escaped_annotation_head; the R10-1 wildcard-bound
   gate still applies (the explicit-import PROVEN declines the
   trust, no marker — the receipted invariant). In
   ladderTrustedArguments the sentinel sits after the PROVEN
   gate, before the trust loop. The possessive u++ spelling.
   Probes: the string-literal-escape control, the \uuu0040
   multi-u spelling, the \u0041 negative control.
4. MUST (the stale-prose audit): Universe:4476-4479 (the
   qualified-back-edge residual sentence — now false),
   Suppliers:1247 and :1230-1231 (the package-form comments),
   the AnnotationSurfaceWildcard seam javadocs.
5. NICE receipts: the static-on-demand one-segment sibling (the
   same blank-package invalidity) registered on #264; the
   kind-gate loop's unresolvable-tail continue at :4542-4544
   deliberately untouched (the registered #264 residual).
6. MUST (the round-12 flip trace): the full suite run is the
   oracle — any blank-package cell pairing a one-segment
   wildcard import flips PROVEN→UNPROVABLE by design (the
   javac oracle); the trace receipts whichever cells flip.

## 30. The CodeRabbit ROUND 14 on PR #367 — the single outside-diff finding (at 506cef6c)

One COMMENTED finding (outside the diff — a pre-existing gap the
supplier paths inherit): the FINAL-SUPERCLASS gate missing from
the supplier lanes.

### 30.1 R14-1 — the final-superclass gate on both supplier paths

SPEC (verbatim): "When p.Holder extends other.Base and other.Base
is final, javac rejects the extends clause. The repository binding
gates treat that edge as error-typed and reject it ... The supplier
paths do not apply this gate ... In onDemandSupplierPresent, the
empty-member branch returns false for a member-free final
superclass. Record the supplier instead. In
prefixHierarchyKindResolving, the header check returns NON_TYPE for
that superclass. Return UNKNOWN instead. The inherited-member
branch can also return TYPE for a final superclass that declares a
member type. Place the final check before that lookup ... Use the
same final-modifier check that the edge gates use, applied to the
resolved superclass comment-stripped declaration prefix. A
non-final, member-free superclass must still clear."

FIX: superclassIsFinal widened package-private (the isDirectMemberOf
precedent — visibility-only); BOTH supplier paths check it after
the superclass resolution, BEFORE the inherited-member lookup:
onDemandSupplierPresent records the supplier (TRUE — the reason
rides, never a PROVEN over the illegal hierarchy);
prefixHierarchyKindResolving answers UNKNOWN (the kind is
undeterminable over the error-typed hierarchy, never a TYPE mint
and never a NON_TYPE clear).

PROBES: RED cell — the bot exact shape (p.Holder extends the final
other.Base; import p.Holder.*; + the canonical wildcard + a simple
@Path): UNPROVABLE with the supplier reason (RED at 506cef6c:
PROVEN_CANONICAL). Controls: the non-final member-free superclass
cells unchanged (the Q10 family); the edge-gate cells (the B1
family) unchanged; the suite as the flip oracle.

## 31. The CodeRabbit ROUND 15 on PR #367 — the four-finding resolution plan (at e545b6ac)

### 31.1 R15-1 (thread 5009969255 — the escape sentinel widened)

SPEC (verbatim): "Adding only \u0028 does not cover these spellings.
Decline the row on any Unicode escape in the masked view ... Update
the Javadoc to state that any Unicode escape outside literals and
comments declines the row. Add regression fixtures for \u0028 before
the nested annotation, \u0020 before (, and \u0057 in the wrapper
name. Each fixture should decline. Keep the literal ( case and
escapes inside string literals and comments unchanged."

FIX: the bot's exact one-line diff — the sentinel pattern becomes
`\\u++[0-9A-Fa-f]{4}` (ANY Unicode escape in the masked view);
the javadoc updated; the three fixtures added; the 6q control and
the literal-`(` cells unchanged.

### 31.2 R15-2 (thread 5010190269 — the package-relative qualified back edge)

SPEC (verbatim): "The rule treats a qualified back-edge lookup miss
as proof that the spelling is not the occurrence. That proof does
not hold when the spelling is relative to the occurrence's
package ... Require that a qualified back-edge miss does not
establish non-cyclic identity until the package-relative spelling
is also ruled out. Either resolve the spelling against the
occurrence's package as well as canonically, or abstain. Keep the
classpath-qualified control verdict unchanged. Update the rule in
PLAN-321."

FIX: the noneOf arm gains the PACKAGE-RELATIVE retry — a noneOf
qualified spelling is re-resolved with the occurrence file's
package prefix (p.Outer.A for Outer.A in package p); the retry's
tri-state maps through the same identity discipline (abstain ⇒
cyclic, hit ⇒ the identity comparison, noneOf ⇒ the classpath
not-cyclic). The PLAN §29.3 rule text updated.

### 31.3 R15-3 (thread 5010190278 — the imported superclass's accessibility)

SPEC (verbatim): "Test the superclass before the inherited-member
lookup in onDemandSupplierPresent. If it is not public and not in
the importing package, record supplier-UNKNOWN ... Preserve the
existing result for accessible superclasses, including public,
non-final superclasses with no matching members."

FIX: the superclass accessibility check (prefixAccessibleToImporter
on the RESOLVED SUPERCLASS — the P-k22 discipline, the round-11
identity-selected form) placed BEFORE the final gate and the
inherited-member lookup; an inaccessible superclass ⇒ TRUE (the
supplier-UNKNOWN reason rides).

### 31.4 R15-4 (thread 5010190287 — the supplier edge KIND validation)

SPEC (verbatim): "Validate the supplier's resolved edge kind before
accepting its clear result. Cover both supplier calls (Universe
:1318-1319 and :1375-1376). Preserve continuation for a
member-free, kind-compatible superclass."

FIX: the extends target's KIND validated in onDemandSupplierPresent
(the resolved superclass's declaration kind — an INTERFACE target
is a compile error for a class extends clause, javac: "no interface
expected here" — the supplier records TRUE, the reason rides).
Both Universe call paths route through the one helper — one gate
covers both. The kind read: declaringKind/typeKind on the resolved
declaration (the existing kind machinery).

### 31.5 Execution order (TDD)

1. RED: the four cells — RED at e545b6ac.
2. GREEN: the widened sentinel; the package-relative retry; the
   accessibility gate; the kind gate. The plan rule text updated.
3. Gates, push, four inline replies (≥65 s apart),
   @coderabbitai full review, the watch re-armed.

## 32. The missed round-15 thread (5009969273) — the mixed-clause bypass (at ca660268)

SPEC (verbatim): "This loop runs only when names does not contain
the occurrence's simple name. A mixed clause can therefore bypass
the new cycle check ... Run the qualified-edge checks
independently of the simple-name fast path. Keep the existing
simple-edge checks and the unrelated-import control."

VERIFIED at cyclicPairWithOccurrence — the qualified scan sits
INSIDE `if (!names.contains(occurrenceSimpleName))`; a mixed
clause (the simple name matching an UNRELATED import beside a
qualified cyclic edge) skips the qualified scan and the identity
path resolves only the simple name.

FIX: the qualified-edge loop HOISTED before the contains check —
it runs UNCONDITIONALLY for every qualified name in the clause;
a cyclic result returns before the simple-name path; the contains
check then governs only the fallthrough (no simple match and no
qualified cyclic ⇒ not-cyclic). The existing simple-edge identity
path and the unrelated-import control unchanged.

PROBES: RED cell — the bot exact fixture (imp.A imported; p:
interface Outer.A extends p.B; interface B extends A, p.Outer.A
declaring Path): UNPROVABLE (RED at ca660268: SHADOWED). Controls:
the round-13/15 cycle cells, the classpath control, the
unrelated-import control (cell 30 (1)), the full suite.

STATUS: GREEN at 6e790428 (GREEN+EVIDENCE_cr16_01); pushed; thread
5009969273 replied quoting 6e790428 (reply 5011387522).

## 33. The CodeRabbit ROUND 17 on PR #367 — the seven-finding resolution plan (review 6452511194 at ca660268)

All seven findings VERIFIED VALID at head 6e790428 (verification
sweep, receipted in this section; no prior PLAN/RESOLUTION receipt
covers any of them). Findings 2-4 are ONE family (the supplier
lanes lack the hierarchy-validity gates the edge lanes already
have); findings 1/6/7 are ONE family (the text layer's hand-rolled
JLS 3.3 approximation — see the §33.8 seam decision).

### 33.1 R17-1 (thread 5011238084 — a `\\u000a` inside a `//` comment activates a wrapper)

SPEC (verbatim): "Update the input to containsUnicodeEscapedAnnotationHead
so it can detect Unicode escapes that comment stripping would
remove, while preserving the existing exemption for escapes inside
string and character literals. Keep the trust check from treating
the resulting wrapper argument as a class-level Path value."

VERIFIED: TextLayer09:156-159 — the sentinel runs on
`maskStringLiterals(stripComments(block))`; `stripComments`
(JavaSourceText:30-36 CommentMasker) removes the `\\u000a` WITH the
comment, so javac (which translates the escape to a newline BEFORE
comment recognition, JLS 3.3) sees `@WrapPath(` as active syntax the
text layer never sees. Siblings on the same masked view:
simpleOccurrenceNestedInWrapperValue (TextLayer09:88-92),
annotationOccurrences (TextLayer09:21-24), the two
AnnotationSurfaceWildcard rawBlock consumers (:137, :221), and the
cyclicPairWithOccurrence header window (Universe:4497-4500) — all
read the comment-stripped text and all inherit the same divergence.
NOTE the sibling sweep is bounded to the SENTINEL and the WRAPPER
guards this round: the header-window reader is receipted in §33.8
as migration-scope (a `\\u000a` in a comment inside an extends-clause
window reshapes the clause for javac; the textual read cannot see
it without the same pre-strip scan — enumerated, not fixed here,
because the cycle lanes are resolution-lane consumers whose failure
mode is abstention, not fabrication).

FIX: the sentinel's input becomes the PRE-STRIP view masked for
literals only: `containsUnicodeEscapedAnnotationHead` runs on
`maskStringLiterals(block)` (NO comment stripping), so an escape
inside a `//` comment is still visible and declines the row; the
string/char-literal exemption is preserved by the literal masker
(the R15-1 design unchanged — escapes INSIDE literals remain
exempt from the sentinel, which is why finding 6 is a separate
row). The wrapper guard (simpleOccurrenceNestedInWrapperValue)
keeps its current masked view: the sentinel fires first on the
pre-strip view, so the wrapper argument never reaches the trust
ladder. The existing javadoc premise "an escape inside a COMMENT is
masked away" is STALE PROSE — rewritten to state the pre-strip
input and the comment-escape decline.

PROBES: RED cells — (a) the bot exact fixture (header comment
`// \\u000a @WrapPath(` then `@Path("/leak")`): the row DECLINES
with the unicode_escaped_annotation_head reason, was PROVEN-with-
`/leak`; (b) the control: an escape inside a STRING literal in the
same position stays exempt (no decline); (c) an escape inside a
comment that does NOT activate a wrapper (`// note: \\u0041`) also
declines — the grammar-neutral-escape over-decline receipt of R15-1
is RE-RECEIPTED for the comment class (a comment containing a
legal escape is now an abstention; the alternative — simulating
JLS 3.3 translation — is the migration, §33.8); (d) boundary: the
escape at the comment's last character, at the line start, a
4-hex-digit boundary (`\\u000A` uppercase), a `\\u` followed by a
non-hex char (not an escape, no decline). Full suite.

### 33.2 R17-2 (thread 5011238089 — the direct-member branch clears the supplier before hierarchy validation)

SPEC (verbatim): "Validate the immediate superclass edge before the
direct-member branch clears the supplier based on memberTypes; keep
this validation separate from inherited-member enumeration so
static-on-demand and type-on-demand resolution reject invalid edges
such as extending a final class. Preserve private-member hiding
when the superclass edge is valid."

VERIFIED: Suppliers:1722-1735 — the `!memberTypes.isEmpty()` arm
returns the importability conjunction with NO hierarchy checks; the
accessibility/final/kind gates (:1783-1812) are reachable only in
the empty-inherited arm. Sibling: prefixHierarchyKindResolving's
direct-member arm (:127-157) has the same ordering — fixed in the
same fold. Callers (all four): Suppliers:1240, Suppliers:1340,
Universe:1318, Universe:1375.

FIX: a shared immediate-edge validator (sealed-permits admission,
required subclass modifiers, final-superclass, kind, accessibility)
extracted from the inherited arm runs BEFORE the direct-member
clear; a failed validator RETAINS the supplier (UNKNOWN — the
abstention direction). Private-member hiding is preserved: when the
edge is VALID the direct-member branch behaves exactly as today
(private `Path` still clears — hiding is not the defect; the clear
over an INVALID edge is).

PROBES: RED cells — (a) `p.Child extends final other.Base` with a
direct private Path member, `p.Child.*` beside the canonical
wildcard: PROVEN_CANONICAL was minted, now the supplier consult
retains UNKNOWN so the row is UNPROVABLE; (b) the same shape with
an accessible PUBLIC member (the clear is legitimate when the edge
is valid); (c) `extends an interface` (kind gate, class-extends-
interface); (d) the plain `Child extends Base` control (unchanged).
Controls: the existing Q9-Q15 supplier cells. Full suite.

### 33.3 R17-3 (thread 5011238093 — sealed-superclass permits and subclass modifiers unchecked on the supplier paths)

SPEC (verbatim): "Validate superclass eligibility before returning
a clear result in the `superclassIsFinal` path, including whether a
sealed superclass permits the subclass and whether the subclass has
the required modifiers. Apply the same validation in
`prefixHierarchyKindResolving`; preserve the clear result for a
permitted, final, member-free subclass."

VERIFIED: Suppliers:1698-1843 and :189-303 gate accessibility,
final, kind — never permits-clause admission nor the
final/sealed/non-sealed modifier requirement on the subclass. The
sealed-permits gate EXISTS in the edge lanes (Universe:2547-2552,
sealedPermitsOccurrence :2951, matrix receipted in PLAN-346 §A and
PLAN-351) — the fold REUSES that predicate rather than re-deriving
one.

FIX: the §33.2 shared validator includes the sealed-permits check
(sealed superclass must name the subclass in permits — or the
subclass must be in the same file, JLS 8.1.1.2 same-compilation-
unit admission) and the modifier check (a subclass of a sealed
direct supertype must be final, sealed, or non-sealed). The
permitted-final-member-free control stays clear (bot's preserve
clause).

PROBES: RED cells — (a) sealed `other.Base permits Allowed`, public
final `p.Child extends Base` NOT permitted: the clear path is
blocked, now UNKNOWN; (b) the PERMITTED final member-free subclass:
still clear (the preserve clause); (c) `non-sealed` subclass of a
sealed base: clear when permitted; (d) interface superinterface
arms: the extends-clause residual of the inherited-member-types
documented residual is NOT widened — interfaces stay
over-approximated as today (receipted, FLPATH-5124 follow-up).
Controls: the PLAN-346/351 sealed matrix cells (the reuse must not
regress them). Full suite.

### 33.4 R17-4 (thread 5011238098 — `non-sealed` with an ordinary direct supertype clears the supplier)

SPEC (verbatim): "Update WildcardBindingSuppliers.onDemandSupplierPresent
to retain supplier-UNKNOWN for a non-sealed declaration unless it
has a valid sealed direct supertype, before clearing the supplier;
apply this through the shared helper to both static-import and
type-on-demand callers. Preserve the existing behavior for a plain
Child extends Base declaration."

VERIFIED: same root cause as R17-3 — the modifier check covers it.
Universe:1316-1322 and :1375-1378 confirmed, plus the two reason-
lane callers (Suppliers:1240, :1340) the bot did not name — the
sweep's additions, fixed by the same fold.

FIX: subsumed by the §33.2/33.3 shared validator (a `non-sealed`
class whose direct supertype is not sealed fails the modifier
check; the supplier retains UNKNOWN). The plain-`extends` control
is untouched (no modifiers, ordinary base — validator passes).

PROBES: RED cell — `public non-sealed class Child extends p.Base`
(ordinary Base, member-free), `import static p.Child.*`,
`Usage extends Head.Tail`: was SHADOWED from Tail.Path, now the
supplier consult retains UNKNOWN so the qualified reading
abstains. Controls: the plain Child-extends-Base cell; the four
caller lanes each get the fixture (the two reason lanes assert the
retained-supplier REASON, the two resolution lanes assert
abstention). Full suite.

### 33.5 R17-5 (thread 5011238104 — the qualified back edge accepts a class-extends-interface edge)

SPEC (verbatim): "In the qualified back-edge resolution branch,
validate the resolved declaration kinds with
compatibleSuperclassKind(typeKind(resolved), typeKind(backEdge.resolved()))
before accepting the edge, so an incompatible interface target does
not proceed as a valid superclass edge. Apply the same validation
to the package-relative retry, while preserving compatible class
and interface cases."

VERIFIED: Universe:4526-4583 (the qualified arm; bot said ~4535 —
drift) checks only abstain and same-file declaration identity; the
kind gate exists at :4611-4621 but only behind
`names.contains(occurrenceSimpleName)` (:4584) — a purely-qualified
clause never reaches it — and the package-relative retry
(:4543-4568) has none. The R15-4 SYMMETRIC pairing discipline
applies unchanged.

FIX: the kind gate applied in the qualified arm after
resolveDottedResolution and in the package-relative retry — the
SYMMETRIC `compatibleSuperclassKind(typeKind(prefix-side),
typeKind(resolved))` pairing, both arms. An incompatible kind
returns NOT-cyclic-with-this-edge (the classpath shape keeps its
verdict — same tri-state mapping as R13-2/R15-2: the invalid edge
does not fabricate a cycle, it abstains from clearing).

PROBES: RED cells — (a) `class A extends p.B`, `class B extends
p.Face`, source interface `p.Face` with `B.Path`: was SHADOWED, now
UNPROVABLE; (b) the compatible class control; (c) the compatible
interface control (interface-to-interface); (d) the package-relative
retry same shape; (e) the round-16 mixed-clause cell (must stay
UNPROVABLE — the hoist and the kind gate compose). Controls: cells
30-cr13/cr13b/cr15/cr16. Full suite.

### 33.6 R17-6 (thread 5011238109 — the in-literal escape route value `/api/a\\u0040b`)

SPEC (verbatim): "Update the wildcard-bound `@Path` fixture and its
`assertRoutePaths` expectations to reflect Java's Unicode-escape
semantics: either decode the escape during trusted extraction and
expect `/api/a@b`, or decline the row with the Unicode-escape
reason and assert the abstention marker. Preserve the existing
masked-literal design unless choosing the decline behavior, and
make the test cover the selected outcome."

VERIFIED: SkeletonTest:1059/1063-1067 — the fixture pins the RAW
spelling under PROVEN; javac reads `/a@b` (JLS 3.3 translates
inside literals too). No decode exists anywhere in the value path
(LiteralMasker preserves verbatim; the sentinel exempts literals).

DECISION (OWNER — surfaced in the round-17 handoff; DEFAULT until
overridden): DECLINE. The trusted-extraction channel stays
textual; a wildcard-bound `@Path` whose literal contains a Unicode
escape DECLINES the row with the unicode_escaped_annotation_head
reason and the abstention marker. Rationale: the adapter's canon
(abstention over fabrication) and the masked-literal design is
preserved (the bot's own alternative). DECODE would change emitted
route metadata for every escaped literal in the corpus — a
route-value policy change the owner has not sanctioned. If the
owner overrides to DECODE, the fold moves to the value-extraction
channel (decode `\\uXXXX` in trusted string values) and the cell
asserts `/api/a@b` instead.

FIX (decline default): the sentinel's literal exemption is
NARROWED for the trust ladder only — a wildcard-bound annotation
whose STRING VALUE contains an escape declines the row (the
sentinel already fires for escapes outside literals; the
in-literal case is the gap). The masked view passed to the
wrapper/nesting guards is unchanged; only the route-trust decision
gains the decline. Cell 6q's assertions become: no route, the
unicode_escaped_annotation_head:Path reason, the abstention marker
present.

PROBES: RED cells — (a) 6q rebuilt: `/api/a\\u0040b` under PROVEN
was the old pin, now no route + reason + abstention marker; (b) the
control: the SAME escape in a CANONICAL-BOUND `@Path` (not
wildcard-bound) — unchanged behavior (the canonical lane is
javac-fed, receipted design); (c) boundary: escape at the value's
first char, last char, `\\u` + non-hex (not an escape — no decline).
Full suite.

### 33.7 R17-7 (nitpick — the four escape fixtures pin nothing)

SPEC (verbatim): "exercise the Unicode sentinel used by
FrameworkRouteScanning to verify it accepts each escaped-code
spelling and rejects the string-literal control, and verify the
trust/evidence result is null with the unicode_escaped_annotation_head:Path
reason. Apply the checks to all four fixtures while keeping the
existing route assertions."

VERIFIED: cells 6p/6r/6s/6t (:1040/:1094/:1120/:1146) assert only
`routes(...).isEmpty()`, which the Quarkus class gate
(FrameworkRouteScanning:426) satisfies without the sentinel ever
firing. Pins-nothing by the AGENTS.md test-hygiene canon.

FIX: all four cells gain the discriminating checks — the sentinel
accepts each escaped-code spelling (`\\u0028`, `\\u0020`, `\\u0057`
— the existing spellings), rejects the string-literal control (a
`"\\u0040"` VALUE in a non-wrapper position per the §33.6 default:
the wildcard-bound row declines, so the control asserts the
boundary precisely), and the trust/evidence result is the
unicode_escaped_annotation_head:Path reason with a null trust
result. The end-to-end `isEmpty` assertions stay.

PROBES: mutation probe — comment out the sentinel; all four cells
must go RED (the pin the bot demands). Full suite.

### 33.8 The seam decision (owner — the javac-first ruling applied to the text layer)

Three of the seven findings (R17-1, R17-6, R17-7) are the SAME
defect class: the text layer (JavaSourceText CommentMasker /
LiteralMasker, TextLayer09, AnnotationSurfaceWildcard,
FrameworkRouteScanning sentinel) re-implements javac's lexer
without JLS 3.3 unicode-escape translation. Rounds 11-17 paid
interest on this debt (escaped heads, escaped names, escaped
comments, escaped values). The 2026-12-18 owner ruling (AGENTS.md:
javac-first for Java SYNTAX) names JavacTask.parse() — the
parse-ONLY discipline already proven in AdvisoryJavacGroupCompiler
— as the first option; the bot's thread 5005389846 refuses the
wrapper-predicate regex receipt and offers the same two
alternatives.

DEFAULT until the owner rules (surfaced in the round-17 handoff,
both decision cards): the HYBRID —
(a) THIS PR closes round 17 with the bounded folds above (R17-1 is
one more regex fold, receipted per the ruling's per-site
justification requirement: the pre-strip scan is the minimal
divergence-closing change; a same-file comment-escape is
over-declined and the over-decline is receipted rather than
simulating translation);
(b) a FOLLOW-UP ISSUE under #264 files the JavacTask.parse()
migration of the wrapper/trust seam (the sentinel, the wrapper
guards, and the header-window readers become parse-derived; the
regex receipts retire with them);
(c) thread 5005389846 is answered with the follow-up issue link
plus the per-site receipt — the bot's refusal is honored by NOT
presenting the draft receipt as final until the owner signs.

### 33.9 Execution order (TDD)

AMENDED (round 3, D1): the §33.10/33.11 amendments are the spec
of record; this checklist is updated to match. The R17-1 design
is the six-state COMMENT-AWARE masker (A1, completed by the
round-2 minor folds: in-literal escape flag + text-block-before-
literal precedence) — NOT the withdrawn pre-strip input.

1. RED_cr17_01: the §33 per-finding probes PLUS the 14 amendment
   probes — A1's five (comment-quote, comment-apostrophe, `"""`
   -in-comment, `\\uu0041`, `\\\\u000a`), A2's mixed-clause
   (incompatible qualified edge beside compatible simple edge),
   A3's three (binary-superclass CONTROL cell — see below —
   plus `non-sealed`-no-extends, plus the inProgress cycle
   pinning cell), A4's four (value first/last char, unrelated
   literal, char-literal form, text-block form), A7's one
   (explicit-import row with an in-literal escape — NO decline).
   NOTE (D3): the A6 `extends Thread`-CLEAR probe and the plain
   `Child extends Base` cell are CONTROLS (green from the start),
   not RED cells.
2. GREEN_cr17_01: the shared immediate-edge validator (R17-2/3/4
   one fold, source-resolved scope per A6), the qualified-arm
   kind gate with reject/return-true semantics (R17-5 per A2),
   the comment-aware sentinel masker view (R17-1 per A1), the
   wildcard-bound-guarded in-literal value decline (R17-6 per
   A4+A7), the discriminating assertions (R17-7 per A5).
3. Gates on helios08 (verify the box is idle first — the duplicate
   gate run of 2026-12-22 was killed locally at the 600s timeout
   and may have left a remote gates.sh running).
4. Adversarial subagent review of the implementation + fresh-eyes
   review of the cumulative diff, looped to >90% confidence.
5. Push, reply inline to all seven threads quoting the hash (>=65s
   apart), post @coderabbitai full review, re-arm the watch.

### 33.10 Adversarial plan-review amendments (round 1 — five folds)

The plan review (2026-12-22) verified every §33 citation but found
the design defective in five places; these amendments are the spec
of record where they conflict with §33.1-33.7.

A1 (R17-1 REDESIGN — the pre-strip `maskStringLiterals(block)`
input is PROVABLY UNSAFE). LiteralMasker (JavaSourceText:409-475)
is comment-blind: `startLiteral` fires on any quote, so a quote or
apostrophe INSIDE a comment (`// broken quote "` or `// don't`)
puts the masker in literal mode and it blanks the following real
code — masking away a real out-of-literal escape (the FALSE-EXEMPT
fabrication direction). The fix is a COMMENT-AWARE single-pass
masker for the sentinel view: states {code, line-comment,
block-comment, string, char, text-block}; comment interiors stay
VISIBLE (an escape in a comment is seen and declines — javac
translation can reshape syntax); literal interiors stay MASKED
(the exemption); quote/apostrophe characters inside comments do
NOT toggle literal state (the corruption is closed by
construction). This replaces `maskStringLiterals(stripComments(`
at the SENTINEL call chain only (TextLayer09:156-158); the wrapper
guards and annotationOccurrences keep today's stripped view. NEW
PROBES: `// broken quote "` before a real out-of-literal escape
(declines); `// don't` apostrophe same shape (declines); `"""`
inside a line comment before a real literal (exemption intact);
`\\uu0041` multi-u form (JLS 3.3 — legal, declines); `\\\\u000a`
double-backslash (NOT an escape for javac — receipted
over-decline, same class as R15-1's grammar-neutral receipt).
This fold is itself a per-site regex justification under the
2026-12-18 ruling: the comment-aware masker is the minimal
divergence-closing change; the migration receipt (§33.8) is
STRENGTHENED by it — the textual channel now needs a mini-lexer,
which is the debt signal the owner ruling names.

A2 (R17-5 tri-state CORRECTED). Incompatible kind on a resolved
qualified edge (or in the package-relative retry) ⇒ the consult
RETURNS CYCLIC (reject, `return true`) — matching the existing
kind gates (:4617-4620, :4666-4668) and the §31.2 mapping
(abstain ⇒ cyclic). NOT "not-cyclic-with-this-edge" — an
implementer writing `continue` falls out at :4584 to `return
false` and mints PROVEN over an error-typed CU, failing the
plan's own probe (a). NEW PROBE: a mixed clause with an
INCOMPATIBLE qualified edge beside a COMPATIBLE simple edge —
rejects (the §32 hoist makes it reachable; distinguishes
reject-the-edge from reject-the-consult).

A3 (R17-2/4 validator edge rules SPECIFIED). (i) BINARY or
unresolvable superclass: the validator runs against the EXISTING
binary probes (BinaryProbes — the R15 machinery: final, kind,
accessibility from classfiles) and retains the supplier only when
the probes cannot determine; a plain `p.Child extends Thread`
with a direct private member stays CLEAR (the common legal shape
must not mass-abstain — the probes resolve Thread as a legal
non-final accessible superclass). (ii) The `extendsIndex < 0`
clear at :1750-1751 is a GATE BYPASS: the modifier check runs
EVEN WITHOUT an extends clause — `non-sealed` with no extends is
invalid Java and FAILS CLOSED (supplier retained). (iii) Receipt:
placing the validator before the direct-member arm runs
superclass resolution on a path where it never did — the
:1690-1696 null-normalized `inProgress` makes the cycle safe
(receipted, cost noted). NEW PROBES: binary superclass with a
direct member (clear, via probes); `non-sealed` prefix, no
extends clause (retained).

A4 (R17-6 mechanism + blast radius RECEIPTED). The sentinel
(R17-1 view) still exempts literal interiors — the in-literal
decline is a SECOND VIEW at the trust site: a named helper (e.g.
`containsUnicodeEscapeInLiteral`) scanning the literal-interior
text of the wildcard-bound block's annotation argument, consulted
ONLY on the wildcard-bound trust ladder (the canonical-bound lane
is untouched; verify the :137 consult is unreachable for
explicitly-imported rows before relying on that boundary). BLAST
RADIUS RECEIPT: the decline fires on ANY `\\uXXXX` in the
wildcard-bound row's annotation VALUE — an unrelated `"\\u00A9"`
in the same row's other literals does NOT fire (the scan is
scoped to the annotation argument, not the whole block) — but an
in-literal escape in the VALUE itself is ALWAYS grammar-neutral,
so the decline is an over-decline over legal shapes, receipted
per the abstention canon and OWNER-OVERRIDABLE to DECODE (decode
would emit `/api/a@b` and changes corpus metadata). NEW PROBES:
escape in the annotation value's first char / last char; escape
in an UNRELATED string literal elsewhere in the row (no decline
— pins the scoping); char-literal and text-block escape forms in
the value.

A5 (R17-7 layer naming + mutation probe MADE EMPIRICAL). The
"rejects the string-literal control" assertion is at the
ROW/TRUST-LADDER layer (the §33.6 decline produces the
unicode_escaped_annotation_head:Path reason + null trust), NOT at
the sentinel layer (the sentinel exempts literals by design).
The sentinel-level checks assert the sentinel ACCEPTS each
escaped-code spelling (the out-of-literal cells). The mutation
probe (comment out the sentinel) is NOT trusted by inspection:
it is RUN during GREEN — if the Quarkus class gate alone keeps
6p/6t green (no method-level path to mint), the cells instead
assert the trust/evidence reason directly, and the probe
disposition is recorded with the run's output.

MISSED SIBLING (enumerated, migration-scope): the Spring
explicit-path consult `scanner.hasExplicitMappingPath`
(TextLayer16:188 -> annotationArguments, consumed at
FrameworkRouteScanning:419-424) reads comment-stripped text for
a route-trust decision with NO sentinel anywhere on the path —
the same R17-1 defect class, enumerated for the §33.8 migration
issue, not fixed this round (the Spring lane's failure mode
receipted as over-trust, same abstention-direction argument as
the header-window reader).

### 33.11 Adversarial plan-review amendments (round 2 — the two blockers + minors)

ROUND-2 VERDICT (2026-12-22): A1/A2/A3(ii)/A3(iii)/A5 fix their
round-1 defects (the exhaustive fixture search confirmed NO
existing cell puts an escape in a comment — the comment-visible
sentinel breaks nothing green); confidence ~80%. Two blockers
remained; A6/A7 below are the spec of record.

A6 (A3(i) RESOLVED — the "existing BinaryProbes" claim is
UNIMPLEMENTABLE and is WITHDRAWN). Verified: BinaryProbes
(Suppliers:1585-1598) is an existence/readability tri-state over
classfile PRESENCE (WildcardBinaryLookup.binaryEntryState :64-78)
— no final/kind/accessibility-from-classfile machinery exists
outside the service-loader ASM lane, and JDK superclasses
(`java/lang/Thread`) need not be on the probe media
(applicationClasses + declared dependencyClasspath :1604-1606).
RESOLUTION: the §33.2/3/4 validator gates SOURCE-RESOLVED
superclasses ONLY — the same decidable scope the R15 inherited-
arm gates already carry (accessibility/final/kind at :1783-1812
gate source declarations; a binary superclass ABSTAINS before
those gates today — `resolved() == null` retains the supplier at
:1766-1768 — and the new validator likewise exempts it). A binary or unresolvable
superclass is EXEMPT from the new gates with an explicit receipt:
the bot's three fixtures are all source-resolved (`final
other.Base`, sealed `other.Base permits Allowed`, ordinary
`p.Base`), so the fold satisfies every finding while `p.Child
extends Thread` with a direct private member stays CLEAR — no
mass abstention, no new ASM probe, no contradiction. RECEIPT
(class the R15 gates already carry): a sealed/final BINARY
superclass wrongly extends is not caught by the supplier lanes —
enumerated on the #264 follow-up (classfile modifier probe), not
fixed this round. NEW PROBES: `extends Thread` (binary, direct
private member) — CLEAR, pins the exemption; the three bot
fixtures (source-resolved) — retained.

A7 (A4 RESOLVED — the :137 boundary premise FAILED verification
and is dispositioned). Verified: `ladderTrustedArguments` gates
only on `verdict == PROVEN_CANONICAL` (AnnotationSurfaceWildcard
:108); explicitly-imported rows reach the :136-137 sentinel
consult TODAY and already decline trust there on an out-of-
literal escape (currently unobservable — the canonical fallback
is value-equivalent, the R10-1 comment :196-207). DISPOSITION:
(i) the NEW in-literal second view (containsUnicodeEscapeInLiteral,
A4) is gated on the WILDCARD-BOUND path only — an explicit
import-conditional guard, so explicitly-imported rows keep
today's in-literal behavior (no new decline); (ii) the
pre-existing out-of-literal explicit-row decline at :137 is
RECEIPTED as-is (unobservable value-equivalence, the R10-1
receipt); (iii) NEW PROBE: an explicitly-imported row with an
in-literal escape in the annotation value — NO decline (pins the
guard; goes red if the guard is forgotten).

MINOR FOLDS (round-2 nits):
- A1 spec completes: the masker state machine MUST carry the
  in-literal ESCAPE FLAG (a `\\"` does not end the string state —
  LiteralMasker :367-378/:455-459 already models it) and the
  TEXT-BEFORE-LITERAL precedence (`"""` checked before `"`,
  :412 vs :420 — both maskers already model it). The six-state
  list alone would ship the corruption back.
- A3(iii) probe added: a cycle cell exercising the newly-earlier
  superclass resolution on the direct-member path (the
  :1686-1696 inProgress receipt needs a pinning cell, not just a
  receipt).
- A5 corrected: the mutation-probe disposition records all FOUR
  cells (6p/6r/6s/6t); the mint vector in those fixtures is the
  CLASS-LEVEL path (the wrapper guard cannot match the escaped
  head on the stripped view, so the sentinel is the sole
  blocker), not a method-level path.
- Missed-sibling class COMPLETED: `JavacFrameworkQualifierFamilies.
  qualifiers` (:60-61 — mirror-pairing correlation on the
  stripped+masked view) and `SourceMetadataScannerTextLayer18.
  qualifierNames` (:131-133 — Spring qualifier extraction, same
  view) join TextLayer16:188 and the Universe:4497-4500 header
  window in the §33.8 migration-scope enumeration.

### 33.12 Round-3 folds (D2-D4, documentation-only)

- D2 folded above in A6 (the binary-superclass sentence corrected
  to the traced behavior: abstain at :1766-1768, not pass-through).
- D3 folded in §33.9 (the `extends Thread`-CLEAR and plain-extends
  cells labeled CONTROLS, not RED cells).
- D4 RECEIPTED: the A7 guard predicate is the R10-1 import-set
  predicate `singleTypeImportFqns` (the verdict alone does NOT
  distinguish the two PROVEN_CANONICAL mint sites —
  WildcardBindingResolution :683 scanned explicit arm vs :527
  rung-8 wildcard baseline). The `sameTypeCollapse` shape (a
  textual single-type import whose `scanned` set the collapse
  empties, minting rung-8) makes the predicate non-empty on a
  wildcard-path PROVEN, so the A7 guard would treat that row as
  explicit and skip the in-literal decline. This is INHERITED
  imprecision — the R10-1 guard at AnnotationSurfaceWildcard:206
  carries the same shape — receipted for symmetry, not widened;
  the A7 RED probe uses a plain explicit import, which the
  predicate classifies correctly.

ROUND-3 CONFIDENCE: ~91% (adversarial review, 2026-12-22). The
plan §33.1-33.12 is the SPEC OF RECORD; implementation may begin
with RED_cr17_01 per §33.9.

### 33.16 The coverage map, observed results (GREEN at f221fdfb, local runs; the gate receipts ride the EVIDENCE commit)

Every §33.13 row's observed result, by the run logs at the GREEN
head (all local runs 2026-12-22; the helios08 gate run and the
pushed hash complete the receipt):

- R17-1: RED cell a GREEN (6u — the comment escape declines; the
  pre-fix run showed the trust returning ["/leak"]); the five A1
  boundary probes GREEN (comment-quote, comment-apostrophe,
  text-block-in-comment, multi-u, double-backslash) — fold 1
  (maskLiteralsKeepComments) is the location.
- R17-2: cells a-d GREEN (directMemberEdgeValid at Suppliers; the
  A6 binary-exemption control and the valid-edge private-hiding
  control GREEN from the start and unchanged); the inProgress
  cycle pinning cell GREEN (Q17d, cyclicPairWithOccurrence through
  supplierEdgeValid).
- R17-3: cells GREEN (Universe.supplierEdgeValid +
  supplierSealedEdgeAdmits — same-file delegation and the
  CROSS-FILE directional extension); the permitted-final control,
  permitted-non-sealed control, same-CU omitted-permits control,
  and the r16-3 permits-on-non-sealed cell (was RED) all GREEN.
- R17-4: the four caller lanes GREEN (type lane Q17j, static lane
  Q17k — the reason prefix corrected to accept
  static_on_demand_supplier:, the no-extends cell Q17m, the
  extends-resolution abstention Q17n); the plain-extends controls
  GREEN (Q17l, Q17o).
- R17-5: cells a-e GREEN (the qualified arm and the
  package-relative retry kind gates, reject/return-true per A2);
  the compatible class/interface controls and the round-16
  mixed-clause + identity cells unchanged GREEN.
- R17-6: the four decline cells GREEN at the A8 class-carried
  pattern (route at /api + marker + unicode reason; the raw
  spellings /api/a\\u0040b, /api/\\u0040/items, /api/items\\u0040
  never mint — observed in the pre-fix runs); the unrelated-
  literal and explicit-import controls GREEN from the start.
- R17-7: the seam pins GREEN on all six cells; the MUTATION PROBE
  RUN: 6/6 RED with the sentinel disabled, the isEmpty assertions
  alone PASSING under the mutation (the Quarkus class gate
  satisfies them — the bot's pins-nothing claim proven
  empirically, stronger than the round-3 prediction), so the seam
  assertions are the sole load-bearing pins (§33.15.3's fold).
- Full local suite: 335 tests, zero failures (serial default
  lane, 2026-12-22 09:30).

### 33.18 The chained-synthesis folds (A14, at 004c49c1)

The synthesis pass over the area findings + fix shapes returned
three actionable items, all closed:
1. The MEDIA CLASS lane kept the comment-stripped block — the F1
   fail-open sibling (a comment-activated wrapper in the class
   header leaks its argument into the canonical media scan).
   Closed with the one-line raw threading: rawClassBlock now
   feeds the ROUTE_MEDIA_CLASS row's trustedOrDefault AND
   ladderAmbiguityEvidence.
2. The TextLayer09 receipt (b) still carried the RETIRED R10-1
   value-equivalence wording — rewritten to the A10 behavior
   (value-changing decline on both provenances, unicode reason
   under every verdict).
3. ladderAmbiguityEvidence's method javadoc (and the media-arms
   comment) said the marker fires ONLY on the UNPROVABLE verdict
   — rewritten to the hoisted escaped-branch behavior.

Synthesis clean items receipted: the occurrence scan on
rawClassBlock is byte-identical to the stripped-input scan
(annotationOccurrences strips internally; stripComments is
length-preserving) — no consumer sees a difference; the
mirror-authoritative paths genuinely skip both consults
(orElseGet lazy + isPresent ternaries); no exact reason-list
equality assertions exist near escaped fixtures; the SHADOWED
marker semantics receipted-consistent (the decline is real, the
adjudication reasons ride alongside, the historical-name
precedent); the A7 guard returns BEFORE the occurrence scan for
explicit rows (no extra scan); the R15 one-evaluation property
is gone (the evidence consult re-evaluates the block predicate —
negligible on header/method-sized blocks, receipted).

The push receipt: helios08 gates re-run at 004c49c1 (the
b67eac08 run superseded); the OCR pre-push pass on
f221fdfb..004c49c1; the coverage map's observed results ride
the EVIDENCE commit.

### 33.19 The OCR pre-push pass (A15, at e85340c6)

The OCR pass over 446b162f..HEAD returned nine findings, all
triaged per the loop discipline:
- FIXED (HIGH, the same-file R17-4 gap): supplierSealedEdgeAdmits's
  same-file delegation now pre-checks declaresNonSealed over a
  non-sealed superclass before delegating — a non-sealed prefix
  over an ordinary SAME-FILE superclass retains, matching the
  cross-file arm (Q17p). A gap all four prior review layers
  missed.
- FIXED (the evidence interplay): blockEscaped fires even when
  nested — the hoisted sentinel declines the value via the
  escape regardless of the wrapper, so the evidence reason must
  match the trust's actual cause (6q-j).
- FIXED (the discipline contradiction): the canonical class-path
  scan reverted to the structural block (behaviorally identical —
  the scan strips internally); the rawClassBlock javadoc
  corrected to state the actual split.
- FIXED (mechanical): updateEscape's dead branch; the TextLayer05
  column-0 declaration; the javadoc alignment; the javadoc-vs-code
  drift in ladderAmbiguityEvidence's header.
- REFUTED (javac ground truth): a SEALED prefix over a non-sealed
  superclass is LEGAL Java (sealed class Shape extends Object) —
  the OCR's JLS reading was the SUBCLASS-side modifier rule; no
  change.
- RECEIPTED: the multi-name interface retention matches the
  inherited arm's documented over-approximation (names.size() > 1
  retains on both arms; the interface-multi-extends refinement
  is the FLPATH-5124 residual class).
- RECEIPTED (pre-existing, unchanged): directMemberEdgeValid's
  header read is mask-only (not comment-stripped) — identical to
  its sibling prefixHierarchyKindResolving, the D3-T8
  comment-divergence residual on #264.

Final state: 359/359 across the six round-17 suites; the full
local suite green; the helios08 gates at the REFACTOR_cr17_01
head f71f8541 are the push receipt.

### 33.20 The thread-5005389846 owner decision (2026-12-22)

Derived from the corpus (the Engram-session fact-base digest:
PLAN-321 §27.1/§33.8, PLAN-368 §2/§8, the AGENTS parser-selection
ruling, two Engram docs-bank owner-ruling records) and decided by
the owner: SIGN the §27.1 wrapper-predicate receipt as
TRANSITIONAL, never permanent; the javac-parse migration of the
wrapper/trust seam proceeds as **#383** (under #264), the
already-ruled continuation of the #368 R4 deferral whose trigger
is THIS PR's merge.

The grounds (all corpus-verified):
- The bot accepts EITHER the migration OR a signed per-site
  receipt (thread 5005389846's own text).
- Migrating inside this PR would contradict the standing #368
  owner ruling (2026-12-22) deferring the same surface until
  #367 merges.
- The receipt is strong: verbatim reuse of the #300-hardened
  ANNOTATION_OCCURRENCE machinery, no new regex, edges pinned
  through rounds 5/6/7.
- A PERMANENT receipt would contradict the parse-first ordering
  and the family's seven-finding debt history; the #383 trigger
  is what makes it transitional.
- The per-site justification for why parse was not used HERE:
  the standing deferral ruling plus the landed-migration trigger
  (the ruling's own receipt terms).

The receipt retires with #383's migration.

### 34. The CodeRabbit ROUND 18 on PR #367 — the four-finding resolution plan (review 6464880143 at 4710f736)

The bot re-derived the full tree after the round-17 push and
returned CHANGES_REQUESTED with four Minors. Per the count-rise
RCA: three FIX-INDUCED (the round-17 folds' own edge findings —
the same class as the R15/R17 sequence), one re-derived (an old
test cell). The convergence signal holds: all four are Minor,
none Major.

#### 34.1 R18-1 (thread 5021041763 — the A7 guard conflates no-import with wildcard-bound)

SPEC (verbatim): "The helper declines any row that has no
single-type import, even when the row is not wildcard-bound. For
example, `@jakarta.ws.rs.Path("/a\u0040b")` with no imports
matches its canonical FQN and returns `true`. The caller then
returns an empty trust list before the verdict gate. When the
javac-fed value is absent, that empty list replaces the canonical
arguments. The method suffix or class route is then dropped. The
abstention marker still fires. The PR limits this decline to
wildcard-bound rows. The plan also keeps canonical-bound escaped
rows on their existing behavior. Add the wildcard-bound check to
the helper." (Prompt-field: the suggested diff adds an
onDemandImportPackages containment check over the canonical
FQNs' package prefixes before the occurrence scan.)

#### 34.2 R18-2 (thread 5021041776 — the sealed direct SUPERINTERFACE)

SPEC (verbatim): "For `public non-sealed class Child extends
Ordinary implements I`, where `sealed interface I permits Child`
and `Ordinary` is not sealed, `supplierSealedEdgeAdmits` takes
its `!sealedSuperclass` branch. That branch returns `false`
whenever the prefix declares `non-sealed`. The supplier then
stays UNKNOWN, although JLS 8.1.1.2 makes this declaration
valid. Before this change, the same shape cleared to TYPE. The
check must reject a `non-sealed` prefix only when it has no
sealed direct supertype that admits it. A sealed direct
superinterface must count as a valid supertype. Apply the same
permits and final-or-sealed admission rules that the superclass
path uses. Retain UNKNOWN only when the superinterface cannot be
resolved or decided."

#### 34.3 R18-3 (thread 5021041788 — the A6 exemption clears same-file rejected edges)

SPEC (verbatim): "`fullUniverseTypeFile` returns an abstention,
not a null result, when the superclass is declared in the same
compilation unit and is `final` or has an incompatible kind. The
exemption at `WildcardBindingSuppliers.java:1948-1949` treats
every abstention as an unresolvable binary superclass. For
`public class Child extends Base` with a same-file `final class
Base`, `directMemberEdgeValid` returns `true` and skips the
immediate-edge gates. A private `Child.Path` member can then
clear the on-demand supplier. A canonical wildcard binding can
then be reported over an invalid hierarchy. The same exemption
affects the single-static direct-member check. That check returns
`UNKNOWN` only when `directMemberEdgeValid` returns `false`.
Separate a source-resolved edge that a same-CU rule rejects from
a truly unresolvable superclass before applying the exemption. A
rejected source edge must keep the supplier. Keep the `extends
Thread` control. Apply the fix in `directMemberEdgeValid` so that
both callers use it. `TypeResolution` does not record why it
abstained. The fix therefore needs a signal that separates a
rejected source edge from a cycle, an ambiguous import, or
another abstention. Those other abstentions reach the same
branch, so each cause needs an explicit decision."

#### 34.4 R18-4 (thread 5021041802 — the R7-4 binary-probe cell pins nothing)

SPEC (verbatim): "The cell plants `some/binary/Only.class` so
that the binary probe runs and abstains. The assertion checks
only `qualified.verdict() == UNPROVABLE`. `firstNameVerdict`
returns `UNPROVABLE` for an abstaining resolution. It returns the
same verdict when `superResolution.resolved() == null`. Without
the classfile, `fullUniverseTypeFile` returns `noneOf()` on a
healthy universe. The verdict is still `UNPROVABLE`. The cell
therefore cannot detect removal of the binary probe, which is
the behavior its comment claims to pin. The R7-4 thread asked for
this. The planted classfile alone does not meet it. Assert at the
resolver seam. Call `fullUniverseTypeFile` for `some.binary.Only`
and require `abstain()`. Keep the seam verdict as a secondary
check. Optionally add a control without the classfile that
expects `noneOf()`. `seamBinary` can return or expose its scanner
for this."

#### 34.5 Execution order (TDD, pending the verification sweep and the adversarial plan review)

1. RED_cr18_01: the four cells — (1) a fully-qualified no-import
   escaped row (the canonical FQN form, the value must NOT be
   dropped), (2) the sealed-superinterface shape (LEGAL, the
   supplier must clear), (3) a same-file final superclass behind
   a direct member (the supplier must retain), (4) the R18-4
   resolver-seam assertion + the no-classfile control.
2. GREEN_cr18_01: the A7 wildcard-bound guard (the
   onDemandImportPackages check), the sealed-superinterface
   admission in the !sealedSuperclass branch (with the
   implements-resolution decision), the same-CU-rejected-edge
   signal in directMemberEdgeValid, the cell upgrade.
3. Gates, the pre-push topology (fan-out + synthesis), the
   coverage-map fill, push, replies.

#### 34.6 The verification-sweep amendments (A16)

1. R18-1: the wildcard-bound predicate is the entryDecline idiom
   (WildcardBindingResolution :624-631) — BOTH halves: the
   simple-occurrence presence AND the canonical FQN's package
   prefix in the on-demand import packages. The helpers exist
   (SourceMetadataScanner.onDemandImportPackages /
   WildcardBindingResolution.onDemandImportedPackages). One
   helper change covers both callers (the trust lane and the
   evidence twin). The hoisted SENTINEL's binding-independent
   scope stays (its stated whole-row rationale is deliberate);
   the in-literal javadoc's "wildcard-bound" claim becomes TRUE
   of the code.
2. R18-2: the verification found a WORSE sibling — a PLAIN
   (modifier-less) prefix implementing a sealed interface is
   javac-REJECTED ("sealed, non-sealed or final modifiers
   expected") but the !sealedSuperclass branch returns TRUE — a
   false DEFINITE over an error-typed hierarchy (the primary
   bug class). The full fix: resolve the implements-clause
   names via the implements-context consult, then for each
   sealed resolved superinterface run the same permits admission
   as the superclass path; the non-sealed prefix clears when ANY
   sealed direct supertype admits it; the modifier-less prefix
   is rejected when ANY sealed direct supertype exists; UNKNOWN
   when a superinterface cannot be resolved or decided. The
   AGENTS implements-clause residual does NOT cover this cell
   (it scopes the inherited-member enumeration, and the
   supplier-lane's own receipt covers only the no-extends
   shape).
3. R18-3: the fix is a package-private same-CU tri-state consult
   on WildcardBindingUniverse (resolveSameCompilationUnitUnique
   wrapper answering hit/noneOf/reject): directMemberEdgeValid
   exempts ONLY a genuine miss (no same-CU declaration — the
   extends Thread control); a same-CU REJECT (final, kind,
   duplicates) retains; the other abstention causes map RETAIN
   per the sweep's cause map (cycles, malformed imports,
   ambiguous namesakes, health gates — the conservative
   direction, each receipted).
4. R18-4: expose the scanner from seamBinary (a small record or
   overload); the 4-arg package-private fullUniverseTypeFile
   overload is directly callable from the test; add the
   no-classfile noneOf control via the plain seam helper.

#### 34.7 The adversarial plan-review amendments (round 1 — A17)

1. R18-1 DECIDED — OPTION A (the bot's own guard): the wildcard-
   bound check is the onDemand-containment ONLY (any canonical
   FQN's package prefix in onDemandImportPackages). REJECTS the
   both-halves entryDecline idiom: its simplePresent half is
   false for qualified-only rows, which would stop the decline
   on `@jakarta.ws.rs.Path("/api\u0040")` beside a wildcard
   import — breaking cell 6q-i (the qualified-occurrence class-
   header cell, verified green through the canonicalSet arm) and
   contradicting the bot's "canonical-bound escaped rows keep
   their existing behavior" clause verbatim. NEW CELL: the
   no-import fully-qualified escaped row (the decline must NOT
   fire; the value kept) + a seam pin of the Option-A semantics.
2. R18-2 grows: (a) the implements-clause NAMES parse (a new
   slice contract — ExtendsClauseParse extended; probes: empty
   slice, multi `I, J`, qualified, generic incl. nested
   `I<A<B>>`, comma-inside-generics); (b) an interface-
   supertype-header probe (permits with no extends keyword; the
   :3144 reset path); (c) BOTH arms pinned (same-file and
   cross-file sealed superinterface); (d) the FALSE-DEFINITE
   sibling cells: plain prefix + implements sealed I — WITH and
   WITHOUT an extends clause, both lanes — plus the legal clear
   (non-sealed + implements sealed I + no extends) and the
   ordinary-implements retain control; (e) the !hasExtends early
   return in directMemberEdgeValid RESTRUCTURED to consult
   implements before answering (the implements-only false-
   DEFINITE site); (f) the prefixHierarchyKindResolving
   implements-asymmetry RECEIPTED (its inherited arm stays
   fail-closed — the member-free legal shape stays UNKNOWN
   there; the receipt names it as the same class as the
   interface-prefix multi-extends retention); (g) the
   binary-superinterface residual receipted (the implements
   analog of the #264 superclass entry).
3. R18-3 sharpens: (a) the wrapper's RATIONALE — the naive
   abstain-inversion would newly retain a binary superclass with
   a PLANTED classfile (the cell-18 present-but-unenumerable
   shape); the wrapper exempts wrapper-noneOf (the genuine miss)
   and retains wrapper-reject; (b) wrapper-HIT feeds
   inheritedEdgeGatesValid directly (same-CU outranks imports —
   JLS 6.4.1 — no re-consult); (c) the wrapper runs GUARD-LESS
   (a pure scan, no inProgress) — a cyclic same-CU pair resolves
   to a wrapper hit and flows into supplierEdgeValid's
   cyclicPairWithOccurrence, where Q17d is pinned; (d) the
   health-gate scoping sentence: the health abstains fire only
   when a same-CU match EXISTS — extends Thread on an unhealthy
   universe still clears (noneOf precedes the gate; Q17c safe);
   (e) the NESTED same-file gap probed: `extends Outer.Base`
   with a final nested Base routes through qualifiedSpellingResolution,
   wrapper answers noneOf — the probe documents whether that
   abstains or clears, and the outcome receipted (the
   qualified-spelling leak class).
4. R18-4 specifies the seamBinary in
   WildcardInheritedMemberRungTest:116 (not the RungTest
   sibling).
5. Stale prose to rewrite at GREEN: the A6 exemption javadoc
   (:1908-1914), the implements-only residual comments
   (:1924-1925, :1776-1778 — the receipt document updated too),
   the prefixHierarchyKindResolving javadoc (:196), the
   ExtendsClauseParse shape contract (:1860), the 6q-i cell
   message (unchanged under Option A — verified), and the
   supplier-lane receipt's no-extends-only scope line.
6. RED list grows to: the no-import qualified-escape cell, the
   plain-prefix false-DEFINITE cells (both lanes, with/without
   extends), the legal non-sealed+implements clear, the
   same-file arm coverage, the ordinary-implements control, the
   implements-parse boundary family, the nested-same-file
   probe, the planted-classfile clear, the cyclic-implements
   probe, and the R18-4 resolver-seam assertion + noneOf
   control.

#### 34.9 The area-review + OCR receipts (A19 — the pre-push folds)

1. D1 AMENDED (the anySource criterion is the DECIDED A6 test):
   the §34.7/§34.8 resolveSameCompilationUnitUnique wrapper was
   superseded by anySourceDeclaration — a whole-universe
   simple-name existence scan. Grounds: strictly safer (every
   abstention with a source-visible name retains), one criterion
   instead of a wrapper re-running the match enumeration, and
   the divergence cell (a binary superclass whose simple name
   matches an unrelated source type retains where the wrapper
   would clear) is the receipted over-abstention — pinned
   Q17ai. The plan's wrapper text is superseded by this
   amendment.
2. The invisible-files hole (a name declared only in a
   scanner-SKIPPED file — budget/parse failure — is invisible to
   scanner.files(), so the exemption may clear): receipted with
   the upstream health-gate argument (the supplier consult only
   matters under a healthy binding walk; the row abstains when
   the scan is unhealthy) and REGISTERED on #264 (the scan-
   visibility rule wants the anySource criterion health-guarded
   when the binding lane's health gates are ever relaxed).
3. The review-B javac probes: `@interface A extends X` is
   ALWAYS javac-rejected ("'extends' not allowed") — the fold-7
   gate rejects @interface extends clauses (Q17ah-annot);
   `record R() implements sealed I` is LEGAL (exit 0) — records
   and enums are implicitly-final permitted subtypes, read as
   modifier-present (Q17ad).
4. The implementsNames slice is COMMENT-STRIPPED before masking
   (the D3-T8 discipline; a commented name never feeds
   typeNames — Q17ag).
5. The same-file arm consults the superinterface admission for
   PLAIN prefixes too (Q17af); the kind lane gains the
   blank-package retention (A.4); the inherited arm's implements
   retention stays fail-closed — the receipted asymmetry,
   pinned (Q17aj).
6. The cyclic-implements detection gap (a TRUE mutual extends/
   implements cycle) stays the implements-clause residual family
   (#264/FLPATH-5124) — Q17z's legal mutual-reference shape
   pins the guard safety.
7. D2 (undecidable-then-admit) was fixed by the OCR any/all
   fold's ordering (sawUndecidable before anyAdmitted) — pinned
   Q17ae; the review read the pre-OCR head.
8. The F4 reason-switch (nested + in-literal escape carries the
   unicode reason) holds by the fold-4 alignment — the parity
   verified by both reviews at the current head.

#### 34.8 The round-2 amendments (A18 — documentation folds)

1. THE NESTED SAME-FILE PROBE PINS RETAIN (the spec-derived
   expectation, not an exploratory outcome): javac rejects the
   `extends Outer.Base` + final-nested-Base hierarchy, so RETAIN
   is the only acceptable answer — a CLEAR observed at RED is a
   NEW DEFECT requiring a fix (the qualified-spelling leak),
   never a receipt. The probe is a RED cell failing for the
   spec'd reason.
2. The ordinary-implements control names BOTH variants: a PLAIN
   prefix implementing an ordinary interface CLEARS (javac-legal,
   pre-fix behavior); a NON-SEALED prefix implementing an
   ordinary interface RETAINS (javac-rejects).
3. The cyclic-implements fixture: same-CU Child implements I,
   where I's permits/matched-clause machinery walks back to
   Child — the guard-less wrapper resolves a HIT and the cycle
   rejects downstream in cyclicPairWithOccurrence (the Q17d
   site); the cell pins the supplier consult retains.
4. The wrapper exposes the RAW MATCH ENUMERATION of
   resolveSameCompilationUnitUnique (the duplicate/kind/final
   split), NOT the conflated TypeResolution return — the
   wrapper re-runs the match scan in Universe with private
   access.
5. Stale-prose additions: the Universe-side !sealedSuperclass
   branch comment (:3122-3124 — "an ordinary one is non-sealed
   modifier not allowed here" becomes false once the branch
   consults sealed superinterfaces) and the A6-exemption
   reference inside onDemandSupplierPresent (~:1744-1750).
6. §34.5 and §34.6 are SUPERSEDED by §34.7/§34.8 where they
   conflict (the both-halves instruction in §34.6 item 1 is
   REJECTED; the four-cell RED list in §34.5 is grown to ten).
   Round-2 confidence: 92% — the plan §34.1-§34.8 is the SPEC
   OF RECORD; implementation begins with RED_cr18_01.

### 33.17 The pre-push area-review folds (§33.14 topology, round 1)

Three parallel area reviews (conformance, finding-grounded
fresh-eyes, risk lenses — javac ground truth probed fresh) and
the fix batches they drove:

A9 (THE F1 ROOT-CAUSE CHAIN — three layers the GREEN missed, all
closed and pinned):
1. RAW CLASS BLOCK: classAnnotationBlock() returns the
   COMMENT-STRIPPED structural prefix, so the comment-activated
   wrapper was invisible to every block-level predicate and the
   bot's exact F1 fixture minted /leak beside /api.
   stripComments is LENGTH-PRESERVING, so typeDeclarationStart is
   a valid raw offset — FrameworkRouteValues.rawClassBlock feeds
   the ladder consults the raw prefix (the canonical/mirror/gate
   consults keep the structural block, the #262 parity
   discipline). Pinned by 6u-b (the bot's exact fixture: routes
   now EMPTY) and the probe (was: /leak + /api both minted).
2. VERDICT-GATE HOIST: the sentinel sat AFTER the PROVEN gate in
   ladderTrustedArguments — non-PROVEN adjudications fell through
   the NULL contract to the untrusted canonical arguments (the
   explicit-lane /leak mint). Both the sentinel AND the in-literal
   second view hoisted ABOVE the verdict gate: the decline
   (EMPTY) holds under every verdict; the null contract survives
   only for the NESTED-wrapper branch (its canonical fallback is
   value-equivalent — cell 6o's pin, unchanged).
3. EVIDENCE HOIST: ladderAmbiguityEvidence's escaped branch sat
   under the PROVEN gate — the declined row carried no unicode
   reason under non-PROVEN verdicts. Hoisted to the method top:
   the unicode reason rides under EVERY verdict with the
   adjudication's own reasons merged (deduplicated). The
   NESTED-only branch keeps the R10-1 wildcard-bound gate (6o).

A10 (THE R10-1 RECEIPT RETIRED FOR THE ESCAPE CLASS): the round-10
"explicit rows decline unobservably (value-equivalent fallback)"
receipt does not survive A9 — the canonical fallback is
UNTRUSTWORTHY whenever the comment-aware view carries an escape.
Explicit rows now decline VISIBLY (fail-closed + seam evidence;
6q-g rewritten). The receipt still holds for the NESTED-wrapper
class (6o, untouched).

A11 (the fresh-eyes fixtures): Q17h's same-CU fixture had two
public top-levels (javac "should be declared in a file named" —
Base made package-private, same-package access legal); 6q-d's
text block was same-line (javac "illegal text block open
delimiter" — content moved to the next line); 6z's javadoc
claimed a legal shape (javac "illegal character: '\'" — the
receipt class corrected to the backslash-u lookalike over-decline);
the seam discriminator added to 6v/6w/6x/6y (isEmpty alone is
empirically pins-nothing); a raw backslash-u in a javadoc
("\\u-lookalike") tripped javac's comment escape processing — the
round-12 lesson relearned AGAIN.

A12 (residuals, receipted):
- METHOD-BLOCK comment escapes stay invisible (the method
  annotation block is comment-stripped; the raw threading needs
  offset plumbing) — the #264 text-seam migration item, same
  class as the header-window reader.
- The MEDIA-ROW manifestation (area-ii finding 4): a wildcard-
  bound @Consumes/@Produces value with an in-literal escape
  declines to empty and the class value applies as the override
  — marker-attached, the A8-consistent manifestation; unpinned
  (the media matrix harness is the #262 family), flagged for the
  owner in the PR note.
- The A6 direction flip is stated honestly: extends Thread with
  a DIRECT member clears while member-free retains (the
  direct-member path's pre-fix behavior preserved, the inherited
  arm's fail-closed unchanged).
- The explicit-permits-entry-in-superclass-CU import shape
  (cross-package subclass denotable by a simple entry through an
  import in the superclass's CU) is over-declined by the
  same-package simple-match rule — the fail-closed direction.
- The probe drops vs §33.1/§33.2/§33.6 (uppercase hex, \\u+non-
  hex, the supplier kind-gate direct-member cell, the char-
  literal-in-value substitution) — covered by the pattern or the
  existing R15-4 cells; receipted as plan drift.

A13 (the conformance review's named-sibling fix): the T-5 kind
gate's DIRECT-MEMBER arm (Suppliers single-static lane, the
round-1 review's :127-157 mirror) now runs
directMemberEdgeValid before the TYPE mint (was: only
prefixHierarchyKindResolving gated). The cross-file permits
namesake FALSE ADMIT closed: simple/render entries match only
SAME-PACKAGE prefixes (Q17n); qualified entries must equal the
qualified spellings exactly. directMemberEdgeValid fails CLOSED
on unparseable/multi-name extends clauses (Q17o), matching the
inherited arm's discipline. declaresNonSealed hoisted to a
static final Pattern (the hot-consult perf nit).

### 33.13 The coverage map (coderabbit-review-loop skill, requirement | location | probe/evidence | observed result)

Columns: requirement | code location | probe or evidence |
observed result (filled after implementation, before push; a
probe name with no observed output is blank). "I" = the Issue
field, "P" = the Prompt-for-AI-agents field of each thread.

R17-1 (5011238084):
- I/P "detect escapes comment stripping would remove" |
  TextLayer09 containsUnicodeEscapedAnnotationHead (new
  comment-aware masker view) | RED cell a (\\u000a in //
  comment, wrapper activated, row declines) | ______
- P "preserve the string/char literal exemption" | same view,
  literal interiors masked | RED cell b (in-literal escape,
  no decline) | ______
- P "keep the wrapper argument from becoming a class-level
  Path value" | trust ladder ordering (sentinel fires before
  ladder) | RED cell a asserts reason, not /leak | ______
- A1 boundary probes: comment-quote, comment-apostrophe,
  `"""`-in-comment, `\\uu0041`, `\\\\u000a` | masker states |
  5 cells | ______
- sibling sites enumerated (wrapper guards keep stripped view;
  migration-scope: TextLayer16:188, JavacFrameworkQualifier
  Families:60-61, TextLayer18:131-133, Universe:4497-4500) |
  §33.10/33.12 receipts | enumerated (fact-cited) | ______

R17-2 (5011238089):
- I/P "validate the immediate superclass edge before the
  direct-member clear" | Suppliers shared validator before
  :1722-1735 arm (and the :127-157 T-5 mirror) | RED cell a
  (final other.Base + private member -> retained) | ______
- P "keep validation separate from inherited-member
  enumeration" | validator is a distinct predicate, both arms
  call it | code review + RED cell a runs with memberTypes
  non-empty | ______
- P "preserve private-member hiding when the edge is valid" |
  same arm behavior on valid edges | RED cell b (public member,
  clear preserved) | ______
- A3 probes: binary superclass (extends Thread) CONTROL clear;
  non-sealed-no-extends fail-closed; inProgress cycle pinning
  cell | 3 cells | ______

R17-3 (5011238093):
- I/P "sealed superclass permits + subclass modifiers before
  clear; same in prefixHierarchyKindResolving" | shared
  validator (permits predicate reused from
  sealedPermitsOccurrence/edgeKindPermitsAdmit) | RED cells a
  (not-permitted -> retained), c (non-sealed-of-sealed clear
  when permitted) | ______
- P "preserve the clear for a permitted, final, member-free
  subclass" | the empty-inherited arm | RED cell b (permitted
  final member-free -> clear) | ______
- A3(ii)/A6 scope: source-resolved only; same-CU admission
  (JLS 8.1.1.2); same-CU-omitted-permits cell; permits-on-
  non-sealed cell | 2 cells + receipt | ______

R17-4 (5011238098):
- I/P "retain supplier-UNKNOWN for non-sealed without a valid
  sealed direct supertype, before the clear; both static-import
  and type-on-demand callers via the shared helper" | the
  modifier check in the shared validator; all FOUR call sites
  (Suppliers:1240/:1340, Universe:1318/:1375) | RED cell (the
  bot fixture) + four-lane assertions | ______
- P "preserve plain Child extends Base" | modifier check
  no-ops without modifiers | CONTROL cell | ______

R17-5 (5011238104):
- I/P "compatibleSuperclassKind(typeKind(resolved),
  typeKind(backEdge.resolved())) before accepting the resolved
  edge" | Universe:4526-4583 qualified arm | RED cell a
  (A extends p.B, B extends p.Face -> UNPROVABLE, was
  SHADOWED) | ______
- P "same validation in the package-relative retry" |
  Universe:4543-4568 | RED cell d | ______
- P "preserve compatible class and interface cases" |
  reject/return-true semantics (A2) | CONTROL cells b, c |
  ______
- A2 mixed-clause probe (incompatible qualified + compatible
  simple) | the §32 hoist composition | RED cell e | ______

R17-6 (5011238109):
- I "either decode (expect /api/a@b) or decline with the
  reason + abstention marker" | DEFAULT (owner-overridable):
  DECLINE via containsUnicodeEscapeInLiteral on the
  wildcard-bound trust ladder (A4) | RED cell a (6q rebuilt:
  no route + unicode_escaped_annotation_head:Path + marker) |
  ______
- P "preserve masked-literal design unless declining" |
  the second view is additive; the sentinel unchanged |
  RED cell b (canonical-bound control unchanged) | ______
- A4 probes: value first/last char, unrelated literal
  (scoping), char-literal form, text-block form; A7 explicit-
  import row (no decline) | 5 cells | ______
- blast radius receipt (grammar-neutral over-decline) |
  §33.11 A4 | receipted (fact-cited) | ______

R17-7 (threadless nitpick, cr-comment e07440504b2a4c676fd1abba):
- P "sentinel accepts each escaped-code spelling, rejects the
  string-literal control" | sentinel layer (out-of-literal
  cells) + row/trust-ladder layer (in-literal decline per A5
  naming) | 4 cells upgraded, layer-specific assertions |
  ______
- P "trust/evidence result null with the
  unicode_escaped_annotation_head:Path reason" | 4 cells
  (6p/6r/6s/6t) | reason assertions | ______
- P "keep the existing route assertions" | isEmpty stays |
  unchanged assertions | ______
- mutation probe (sentinel commented out) — EMPIRICAL, run at
  GREEN; disposition recorded with run output; class-level
  mint vector (round-3 correction) | RUN 2026-12-22 at f221fdfb:
  6/6 cells RED with the sentinel disabled (6p/6r/6s/6t/6u/6z,
  the seam assertNull firing first with the trust returning
  ["/leak"]) — and EMPIRICALLY STRONGER than the round-3
  prediction: the isEmpty assertions PASSED with the sentinel
  disabled (the Quarkus class gate satisfies them alone — the
  bot's pins-nothing claim proven by run), so the seam
  assertions are the sole load-bearing pins | observed | ______

Legacy threads (dispositions, not new requirements):
- 4995032527 / 4995385584 / 5001444513 / 5001444541 —
  fixed+replied in prior rounds; re-derive check at the next
  bot pass (skill: persisted findings re-derived from current
  code).
- 5005389846 — owner receipt; answered per §33.8(c) with the
  migration-issue link at push time.
- 5010190269 — §29.5 rule text AMENDED this commit (the
  noneOf arm now names the package-relative retry); reply
  quotes the docs hash.

### 33.14 Pre-push review topology (skill mandate)

Post-implementation, before push: PARALLEL area subagents over
the CUMULATIVE PR diff, fresh context, narrow charters, raw
findings only — (i) implementation-vs-plan conformance, (ii)
finding-grounded fresh-eyes (both fields, never the plan),
(iii) risk lenses (test hygiene, stale/overclaiming prose,
pattern-matching complexity) — then ONE chained synthesis
subagent over the union + fix shapes (second-order
interactions). Loop until no actionable items and per-finding
confidence >90%.

### 33.15 The RED-phase amendments (A8 — the observability fold)

Discovered while writing the RED cells (2026-12-22); the plan
reviews of rounds 1-3 missed it because none traced the FACT-
EMISSION path past the ladder:

1. A DECLINED CLASS-HEADER row (the 6p/6r/6s/6t shapes — the
   sentinel declines the class path, quarkusClassPath() stays
   false, FrameworkRouteScanning:426 suppresses the whole
   callee) emits NO framework fact at all. The marker/reason
   are therefore UNOBSERVABLE through routeDiagnostics/
   routeAbstentionCode (empty stream fallback) — the R17-7
   discriminating checks pin at the SEAM instead:
   ladderTrustedArguments(...) is null and
   ladderAmbiguityEvidence(...).indexDiagnostics() contains
   unicode_escaped_annotation_head:Path (the
   escapedTrustDeclinesAtSeam helper). These pass TODAY (the
   sentinel fires) — they are the pins the mutation probe
   defends, and the isEmpty assertions alone never
   discriminate (the Quarkus class gate satisfies them).
2. A DECLINED METHOD VALUE (the 6q shapes — the class path
   "/api" is clean and trusted) still emits the fact: the
   GREEN fold must return an EMPTY trusted-argument list
   (suppressing the textual fallback) so the method path
   collapses to "" and the fact carries pathTemplate "/api"
   WITH the marker + unicode reason (cell-7's marker pattern).
   The 6q expectations are therefore assertRoutePaths(["/api"])
   + marker + reason — NOT "no route" as §33.6 first drafted;
   the raw spelling (/api/a\\u0040b et al.) never mints.
3. RED STATE RECEIPT (empirical, at head 6e790428 + the RED
   cells): 16 RED cells across the three families — R17-5
   three (qualified/retry/mixed SHADOWED-for-UNPROVABLE),
   R17-2/3/4 eight (direct-member final/cyclic, unpermitted
   sealed, permits-on-non-sealed, non-sealed-ordinary type
   lane, static lane, no-extends, extends-resolution hit),
   R17-1/6 five (comment-activation trust ["/leak"], 6q raw
   spellings first/mid/last + text-block marker) — and 20
   green controls/pins. All RED failures observed with the
   current verdicts quoted in the run logs.

## 35. ROUND 19 — the matrix-driven fold-2 rewrite (the owner's option 2, ruled 2026-12-22)

Eleven Minors, all fix-induced by the round-18/19 folds' nine
production changes. Per the owner's ruling: ONE systematic
rewrite of the admission logic, not eleven point fixes — the
#340 lesson (a family stops rippling only when its boundary
space is exhausted systematically).

### 35.1 The JLS matrix (derived from JLS 8.1, 8.1.1.2, 8.5,
8.9, 8.10, 9.1, 9.1.1.3/9.1.1.4, 9.6.1)

A prefix P's hierarchy is VALID iff EVERY edge admits:

- EXTENDS edge(s): a CLASS takes exactly one class-kind,
  non-final, accessible, permits-admitting-if-sealed target; an
  INTERFACE takes N interface-kind targets (each gated); an
  @INTERFACE takes NO extends clause (javac: "'extends' not
  allowed"); a RECORD/ENUM takes none.
- IMPLEMENTS entries (classes only): EVERY resolved target is
  interface-kind (a resolved class target is javac-rejected);
  every resolved SEALED one ADMITS P; an unresolved entry is
  UNDECIDABLE — retain.
- MODIFIER rule (evaluated across the COMPLETE supertype list,
  never the first edge): P with ANY resolved sealed direct
  supertype (superclass or superinterface) carries
  final/sealed/non-sealed — or is record/enum (implicitly
  final). No sealed supertype at all: plain clears, non-sealed
  rejects.
- COMPOSITION: the superclass admission AND the superinterface
  admission must BOTH pass — never either-or (5023297648).
- SLICE GRAMMAR: the implements slice ends at the first
  top-level '{' OR a permits clause (5023133790); the kind
  derivation comes from the TYPE-DECLARATION MATCH at the
  offset — any whitespace (5023133803), never startsWith.
- SCOPE: the A6 anySource exemption covers the EXTENDS target
  only, and scans the WALKED universe (walkedSources), never
  the selected roots alone (5023133723); the implements
  validation runs independently of the exemption
  (5023297625).

### 35.2 The rewrite: ONE predicate

`WildcardBindingSuppliers.hierarchyEdgesValid(scanner,
prefixType, inProgress)` — parses the prefix header ONCE (the
extends clause, the implements slice), validates every edge per
the matrix, and answers the single admit/retain question. The
three current entry points delegate:
- directMemberEdgeValid -> the extends half + the implements
  half (both callers, both lanes);
- the supplierSealedEdgeAdmits same-file and cross-file arms ->
  the superclass permits machinery (unchanged) COMPOSED WITH the
  implements half (5023297648's both-branches composition);
- the direct-head qualification path (Universe:1368-1376)
  consults the predicate before accepting a direct head
  (5023297635).

The mechanical folds ride along: the walkedSources scan
(5023133723), the same-file permits-on-ordinary reject
(5023133773), the TypeInfo-match kind derivation
(5023133803), the permits-bounded slice (5023133790), the two
test upgrades (5023133831/39 — the Head-adjudicated @interface
cell and the retained-method-path assertion).

### 35.3 The RED matrix (~26 cells)

Every matrix cell plus the eleven findings' exact fixtures:
- extends: class-class, class-interface (reject),
  interface-interface ×2, @interface-extends (reject),
  final/cyclic/kind/inaccessible superclass (the Q17 controls,
  unchanged), record-enum prefixes.
- implements: sealed-admitting I (clear), sealed-admitting I +
  ordinary J (clear — 5023133708's fixture), sealed I +
  non-admitting sealed K (reject), ordinary I + ordinary J
  (plain clear / non-sealed reject), CLASS target in implements
  (reject — 5023133820), unresolved entry beside an admitting
  one (retain), record-implements-sealed (clear),
  newline-record (clear — 5023133803), implements-with-permits
  slice (5023133790), the single-pass complete-list pin (the
   modifier rule is order-insensitive by construction).
- composition: sealed superclass admitting + sealed
  superinterface admitting (clear); sealed superclass
  admitting + sealed superinterface NOT admitting (reject —
  5023297648); binary superclass + source sealed superinterface
  (reject — 5023297625); binary superclass, no implements
  (clear — the extends Thread control).
- lanes: the direct-head fixture (5023297635), the unselected-
  root declaration (5023133723), the same-file
  permits-on-ordinary (5023133773).
- test upgrades: the Head-adjudicated @interface cell
  (5023133839), the retained-method-path assertion
  (5023133831).

### 35.4 Execution order

1. Verification sweep (the 11 against current code) + the
   adversarial plan review (the matrix's completeness is the
   bar — the rewrite must close the family's boundary space,
   not relocate it).
2. RED_cr19_02 (the matrix cells).
3. GREEN_cr19_02 (the rewrite — the RUN-AND-DIFF gate per
   §35.5 item 3: the 371 cells rerun, every verdict flip
   receipted; the four deliberate flips land with their
   receipts; the matrix's new cells green).
4. The pre-push topology with the FULL matrix as the
   preemption charter.
5. Gates, coverage-map fill, push, the eleven replies.

### 35.5 The verification + plan-review amendments (A20)

All eleven findings VALID (two mechanism corrections: #1's
rejection comes from implementsNames never reading an
INTERFACE prefix's extends list — the supertype list is
INVISIBLE, not first-edge-short-circuited; #7 pins row-existence
but not the value). The amendments:

1. THE MATRIX GAPS CLOSED (four):
   (a) permits-entry resolution via an IMPORT in the sealed
   type's CU (JLS 8.1.6/9.1.4): RECEIPTED as the cross-file
   entry-matching residual (the over-decline direction; the
   #368 SupertypeEntry identity migration retires it) — the
   matrix names it rather than silently relocating into it.
   (b) @interface with an IMPLEMENTS clause: javac-rejected —
   the implements half REJECTS for annotation-type prefixes
   (a cell pins it; isAnnotationType precedes every kind
   derivation — the kind() "interface" hazard, finding 5's
   caveat).
   (c) ENUM/RECORD with implements: legal — the implements half
   RUNS for record/enum prefixes (the implicitly-final modifier
   read applies); the non-admitting-sealed and enum variants
   join the matrix.
   (d) Annotations/generics in the implements slice: one probe
   cell each, pinning the parse (typeNames' comma-split +
   generic stripping; an annotation-qualified name reads
   unresolvable → retain, the over-decline receipt).
2. THE ONE-PREDICATE MECHANICS SPECIFIED:
   (i) the direct-head arm's failure semantics: a predicate
   reject returns abstainOf(), never a continue to the (b)
   stage;
   (ii) RE-ENTRANCY: the inProgress set threads from the
   (a)-stage loop into the consult; a cyclic probe cell (the
   edge resolution leading back to the same head) joins the
   RED matrix;
   (iii) the composition wraps the sealedPermitsOccurrence
   delegation at the supplierSealedEdgeAdmits level ONLY —
   the helper's universe-internal callers are untouched;
   (iv) the per-edge redundancy (the implements half runs once
   per resolved edge) is idempotent — O(edges x entries)
   receipted;
   (v) the finding-10 sibling sweep: Universe:1318 (the second
   supplier consult) and EVERY direct-member acceptance arm
   join the delegation, not only the flagged :1368.
3. THE "BY CONSTRUCTION" CLAIM WITHDRAWN: the GREEN gate is
   RUN-AND-DIFF — the 371 cells rerun, every verdict flip
   receipted against the at-risk families — the q17 implements
   cells, the sealed cells, enumAndRecordOwnersAreClear, the
   probes19-i1 qualified-implements cell (ExtendsTest:4030),
   the probes30 sealed-superclass+implements siblings
   (:5375-5450), the probes21-t1 non-sealed-extends+implements
   family (:4209-4250), and the cross-suite binary-superclass+
   implements shapes (JavaAnalysisAdapterTest:4398,
   FrameworkEntrypointFactsTest:5222, the quartz BothJob e2e
   fixture) — and the four deliberate flips (5023297648's
   composition, 5023133773's same-file permits, 5023133790's
   slice, 5023133723's walkedSources) each land with their flip
   receipt.
4. THE RED-MATRIX RESTRUCTURE: finding 1's cell is the
   INTERFACE-EXTENDS shape (the class-prefix implements form is
   green against current code — a misfiled cell pins nothing);
   the direct-head fixture gains its legal-twin sibling control;
   the walkedSources dual (an implements entry abstaining via
   an unselected-root duplicate) joins; the order-variant line
   is dropped (the modifier rule is order-insensitive by
   construction — a single-pass pin suffices).
