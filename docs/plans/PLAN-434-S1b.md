# PLAN-434-S1b — S1b1: the qualified-name resolution ladder rebuilt on the S1a facts surface

Plan of record (final version — design changes amend in place; history
goes to resolutions). Chartered by PLAN-434 §cut row S1 / PLAN-434-S1 §0
(owner-ruled S1b1/S1b2 split, 2026-12-25). Build base: main + S1a; the
reference branch is the content map only — cherry-picked as content,
never rebated. Anchor by SYMBOL, never line number.

## 0. Scope boundary and size verdict

1. S1b1 owns: the qualified-name ladder (the dotted-spelling path the
   current tree abstains on — the T-4 interim boundary at
   fullUniverseTypeFileInner's `spelling.indexOf('.') >= 0` branch) +
   #405/#406/#413 + their RED cells.
2. S1b2 owns (NOT here): the four #264-ledger residuals, the full
   75-cell matrix port, the #264 pin flips.
3. Size verdict — FITS the guard at its CEILING, ~2.2k under the
   discriminating-cell split (amended per the r1/r2 reviews' count
   reconciliation): production delta ~1.0k (the port census + the
   three fix insertions) + tests ~1.2k (10 fix cells + 24
   discriminating cells = 34 cells at the reference's measured 36
   lines/cell — WildcardQualifiedNameResolutionTest does NOT exist
   on this branch; S1b1 creates it). The all-75 reading (~3.8k)
   contradicts the owner-ruled split and is not recommended; the
   count amendment posts to the ratifying issue.

## 1. Verbatim requirements (spec of record)

1.1 #405 (5043574325, verified NOT-FIXED at 21849342): check
prefixAccessibleToImporter on the E2 inherited-head path before the
spelling is collected; abstain on an inaccessible prefix; direct-head
hits and genuine package misses unchanged. Defect: the E2 arm-1 path
validates only hierarchyEdgesValid and skips onDemandSupplierPresent —
the one consult carrying prefixAccessibleToImporter; inheritedHead-
Spelling never checks it; the (b) candidate gate checks only the
CANDIDATE. Fixture: package-private q.Child extends public q.Parent
(public static Head.Tail); `import q.Child.*;` from demo — javac-
invalid, yet the inherited head mints.

1.2 #406 (5043574348, verified MIXED): apply the EXISTING isInherited-
IntoPackage at the E2 inherited-head selection; abstain when the prefix
does not inherit the member. RED cell: package-access Head on the
parent, subclass in another package, `import q.Child.*;` — must abstain,
never mint. Do NOT re-add at the five sites that already carry it.

1.3 #413 (5051453101): check the head's hierarchy before the tail walk;
the same owner check inside tailWalk before each segment's member lookup
(covers intermediate owners like Mid in Outer.Mid.Tail; tailWalk
receives inProgress); a valid edge keeps the current result.

1.4 The fix designs (PLAN-434-S1 §2.6-2.8, owner-ratified): #413 =
EXTEND tailWalk, REUSE hierarchyEdgesValid, purely subtractive; #405 =
EXTEND the E2 arm-1 (a)-loop, REUSE Suppliers' identity-keyed
prefixAccessibleToImporter, one insertion point; #406 = REUSE
InheritedSuperclassResolution.isInheritedIntoPackage inside
inheritedHeadSpelling after the unique member; not inherited →
INCONCLUSIVE.

1.5 In scope by necessity: the ladder rungs of PLAN-434-S1 §1.5(d) —
the ladder IS residual (d)'s substrate. The OTHER three residuals
(a)/(b)/(c) and the four #264 pin FLIPS are S1b2's. S1b1 must leave the
four pinned expectations UNFLIPPED at its head (§4.2) — any flip is an
owner escalation.

1.6 Binding rules (PLAN-434-S1 §1.8, AGENTS): javac-parse-first; line-
level economy; TDD; the gates (adapter-test 0, java-lint 0, coverage
>=0.85, Temurin 17.0.21.1+2 pinned); abstention is the safe direction;
zero edits to existing tests unless plan-sanctioned; incomplete scans
emit diagnostics.

## 2. Design on the S1a-extended facts surface

2.1 Verified base state: PRESENT and consumed as-is — fullUniverseType-
File family + fullUniverseTypeFileInner (the T-4 abstain — S1b1's one
wiring seam), firstNameVerdict, levelInheritedVerdict, samePackageAdju-
dication, binaryShadowVerdict + WildcardBinaryLookup, declaredUniverse-
Healthy, resolveSamePackageUnique, singleStaticTypeImportResolution,
resolveDotted (the conflating-null twin), parsedFactsAt, uniqueRender-
Declaration, dottedFormOf, memberTypesOfName, locallyEnclosedOrFact
(the #368 item-5 facts-first shape — REUSE the tree's version; diff
the reference's signature at port time), prefixAccessibleToImporter,
onDemandSupplierPresent, staticOnDemandSupplierReasons (the S1a facts
arm), isInheritedIntoPackage, the facts-first views (onDemandImport-
Packages, singleTypeImportFqns). ABSENT → ported from the reference as
content: qualifiedSpellingResolution (the (a)/(b')/(b'')/(b)/(c)
stages), tailWalk, qualifiedMemberAccessible, declarationEndOf,
classfileSpelling, javaLangTypePresent,
binaryLookupHit, binaryBackEdgeReadableFound, binaryMediaMightHold-
Package, namesSourcePackage, firstSegmentNamesSourcePackage,
dottedSingleLevelResolution, resolveDottedResolution + dottedTypePrefix-
Resolves, samePackageUniqueHeadMint, the INCONCLUSIVE sentinel,
inheritedHeadSpelling, and Suppliers' hierarchyEdgesValid, singleExtends-
Name, typePrefixClassfiles, memberClassfiles, staticOnDemandPrefixes.

2.2 The wiring seam (exactly one): fullUniverseTypeFileInner's dotted
branch replaces the T-4 abstain with qualifiedSpellingResolution(scanner,
file, level, spelling, inProgress) — the guard set threads verbatim
(R1-6). resolveDotted becomes the wrapper over resolveDottedResolution
(reference shape: abstain-or-null → null), preserving its five existing
call sites' contracts.

2.3 Stage-by-stage facts consumption: (a) head-as-type recurses into
fullUniverseTypeFile (the simple ladder already facts-first);
(b') static-on-demand prefixes — EXTEND the S1a staticOnDemandSupplier-
Reasons facts arm: extract the staticImport && onDemand && !errorSentinel
prefix filter as the shared staticOnDemandPrefixes reader (the S1a
REFACTOR precedent cdiProducerImportsFromFacts; the drift rule — facts
and fallback run the identical filter); (b'') type-on-demand inherited
heads — REUSE onDemandImportPackages (the TL06-cached vs WBR-ladder
deliberate divergence PRESERVED per PLAN-434-S1 §5.2); prefix resolution
via resolveDottedResolution; the inherited head via inheritedHeadSpelling
(REUSE memberTypesOfName + singleExtendsName — singleExtendsName ports
facts-first over extendsEntries with the extendsClauseOf textual
fallback, the superclassIsSealed #301 pattern); (b) candidates —
resolveDottedResolution per on-demand package + the E2 inherited-
candidate join (same dedup key: physical file + declarationStart);
(c) package reading — resolveDottedResolution over the full spelling;
the R6-3 type-bearing proper-prefix abstention fold and the R7-2 scoped
prefix-miss gate ride inside it. Fallback-retirement interplay: the
ladder NEVER reads raw regex for syntax — every import fact flows
through the S1a Authority/lazy-slot views whose textual fallback fires
ONLY on the three degradation channels; the ladder must not bypass the
Authority (no direct PermitsAstIndex.parse, no fresh JavacTask.parse in
Universe/Suppliers); parsedFactsAt is the only facts entry (the 18-site census — all
in WildcardBindingUniverse, tree-verified per the r1 review).

2.4 The three fixes (all REUSE/EXTEND; option-selection audit):
#405 — insert prefixAccessibleToImporter(prefixResolution's file,
declarationStart, file.packageName()) AFTER hierarchyEdgesValid and
BEFORE inheritedHeadSpelling collects; inaccessible → abstain; one
insertion point; the (a)-stage and (b)-candidate accessibility gates
untouched (their cells pin no-change).
#406 — isInheritedIntoPackage inside inheritedHeadSpelling after
memberTypesOfName's unique member (member on the SUPERCLASS, inheriting
package = the PREFIX's package); not inherited → INCONCLUSIVE.
#413 — the head gate at BOTH tailWalk call sites; EXTEND tailWalk's
signature with inProgress (R1-6); validate each segment's current owner
before its member lookup; purely subtractive; hierarchyEdgesValid ports
unchanged from the reference (it does not exist on the base).
No NEW logic; no autonomous declines; a GREEN-phase misfit escalates
with the why before any new helper.

2.5 Degradation-lane contract (inherited verbatim): the ladder's
fail-closed abstentions ARE guards; the <error> sentinel declines ride
the existing ABSTENTION-REASON family; zero new scan-global diagnostics
planned.

## 3. RED-cell matrix (S1b1)

3.1 The three issues' fixtures verbatim (10 cells): #405 (the fixture;
public-prefix control; package-miss control); #406 (the fixture;
public-Head control; same-package control); #413 (final-superclass head
abstain; intermediate-owner abstain; valid-edge control; cyclic-owner
inProgress pin).

3.2 Ported discriminating cells (24, seeded VERBATIM — audited zero
removable; the count corrected per the r1 review): inheritedHeadFromOnDemandImportBindsParent, directHead-
ThroughTypeOnDemandResolves, onDemandHeadDirectOverInvalidEdgeAbstains,
binaryTypePrefixInheritedHeadAbstains, typeOnDemandDuplicatePrefixHead-
Abstains, memberlessTypeOnDemandCandidateKeepsDefinite, tailMultiLevel-
Resolves, missingMemberOfResolvedPrefixAbstains, tailProtectedCross-
PackageAbstains, tailInterfaceOwnedMemberResolves, escapedExtendsOn-
PrefixBindsInheritedHead, finalClassSubinterfaceControlResolves,
importedQualifierPairHeadResolves, singleStaticTypeImportHead,
singleTypeImportHeadBeatsOnDemandHead, sameCompilationUnitHeadResolves,
samePackageHeadUnique, packageReadingResolves, javaLangHeadAbstains,
staticOnDemandHeadSupplierAbstains, staticOnDemandHeadResolves
(NEW — the (b') resolve arm's cell: `import static q.Parent.Head.*`
resolving the head through the supplier arm; the abstain cell alone
pins only half the rung), importedInaccessibleHeadAbstains,
importedPublicHeadResolves, headNamingTypeAndPackageBindsType. (The
stage-skeleton minimums are discriminated by this set; the remaining
~58 ported cells are S1b2's matrix.)

3.3 Boundary probes (empirical, never inspection): empty segment,
single char, prefix/suffix overlap, exact-boundary lengths on EVERY
lastIndexOf/substring/indexOf in the port (the firstDot/tail split;
resolveDottedResolution's prefix-split loop; memberDotted's lastIndexOf;
classfileSpelling's '/' joins; the binary split-point; dropPackage-
Prefix) + CRLF; rejected-shape timing for retained textual fallbacks.

3.4 Lane: default JUnit; NO SootUp scenes, no @Tag. The new
WildcardQualifiedNameResolutionTest owns every cell; the #413 unhealthy-
universe shapes keep the file-based harness (abstains/none helpers port
verbatim).

## 4. Sibling sweeps (full, not spot)

4.1 The seam's blast radius — every caller's reachable outcomes change
when dotted spellings start resolving: firstNameVerdict (a dotted
extends-clause first name — rung 4's qualified-supertype path goes
live); the Universe consult sites (enclosing-inherited superclass,
sibling/kind-gate resolutions, the qualified supertype identity, the
back-edge resolutions); Suppliers' onDemandSupplierPresent prefix
consult and the inherited-member consult; resolveDotted's five call
sites (the R6-3 fold changes duplicate-prefix spellings from conflated-
null to terminal abstain — verify each caller's null-handling, pin the
delta); the adjudication seam (rung order and reason vocabulary
unchanged). None may mint a NEW definite without a discriminating cell;
each gets a before/after probe receipt at EVIDENCE.

4.2 The four #264 pinned expectations: run all four at S1b1's head;
EXPECTED: hold — the two SpringData pins' fixtures DO carry dotted
extends spellings (JpaRepository<...>) so the rung-4 qualified path
goes live on them, but the dotted spelling resolves to a MISS on
those shapes (no universe hit, dependencies empty, no binary match)
and the verdicts hold through the miss path. Any flip = STOP and
escalate (the flip's sanction is S1b2's; a flip here means either
the boundary is wrong or the miss-path assumption is — probe first).

4.3 Tail consumers: the E2 candidate join, the back-edge family, the
qualifiedSupertypeIdentity consult — each audited for the newly-live
owner check not over-abstaining a legal back-edge shape.

4.4 Out-of-seam negative space (receipted, none is a fullUniverse-
TypeFile caller): SpiClauseResolution.resolveHeaderSpelling (the
canonical-equality header mode, PLAN-266 receipt);
MintArbitrationSameUnit (the #354/S2b mirror deferral);
InheritedSuperclassResolution (delegates to resolveReferenceType,
not an abstain). The pre-implementation review verifies the census
against the tree (symbol-anchored, coordinates re-derived at review
time).

## 5. Sequencing, gates, lanes

5.1 RED_s1b1_1: the new suite's 34 cells (24 ported + 10 fix),
written against the BASE tree's vocabulary (no reference vocabulary
— the cells port as content, adapted to the base's TypeResolution
API). The RESOLVE-expecting cells are the RED subset (dotted spellings
abstain at the seam — quote their failures); the ABSTAIN-expecting
cells pass vacuously pre-skeleton and their discrimination is taken
at the GREEN_s1b1_1 head (mutation-verified, the neutralization
discipline). The fix cells' RED is observed against the GREEN_s1b1_1
skeleton head.
5.2 GREEN_s1b1_1 (skeleton): port the production census + the wiring
seam; the 17 pass; the 10 fix cells STAY RED.
5.3 GREEN_s1b1_2/3/4: one commit per fix; run-and-diff receipts.
5.4 REFACTOR_s1b1: qualifiedSpellingResolution (~330 lines) WILL trip
PMD — split the (b'') loop and the candidate join into named predicates
(the reference's own extraction shapes); the lint baseline re-derived
(sorted-key canonical JSON; a MOVE is re-derived, an EXTENSION is a
defect).
5.5 EVIDENCE_s1b1: the three gates, JDK pinned; every §3.3 probe; the
§4.1 before/after receipts; the §4.2 four-pin hold receipt.
5.6 Total ≈2.2k — at the guard ceiling (34 cells); growth past
    ~2.3k escalates before implementation continues.

## 6. Risks + probes

1. Parse-only discipline (BLOCKER): JavacTask.parse() only; Trees
   .instance/getElements in new Universe/Suppliers code = review
   blocker; probed by a pre-push source scan.
2. JDK pin + unit naming (Temurin 17.0.21.1+2; units named after the
   FILE).
3. Offset fidelity: tailWalk's positional membership bound + every §3.3
   arithmetic on the four boundary shapes + CRLF; never inspection.
4. R1-6 inProgress threading: no fresh sets mid-walk; the cyclic-owner
   cell pins no StackOverflowError.
5. The seam's blast radius (§4.1) is the PR's whole risk surface; the
   pre-existing suites are the no-change safety net — any existing-cell
   failure is a regression unless it is one of the four §4.2 pins.
6. Escaped-keyword shapes on head edges: the parse-fact read fires
   where the textual is blind; pinned.
7. Binary media path keys: blank-package and literal-$ shapes probed at
   the production paths (their cells are S1b2's).
8. Representation probes BEFORE GREEN: (a) the #405 fixture compiles-
   fails as claimed (the accessibility error attaches at the USE site);
   (b) #406/#413 fixtures likewise; (c) singleExtendsName's facts-first
   fit on extendsEntries (the misfit gate); (d) the staticOnDemand-
   Prefixes extraction preserves staticOnDemandSupplierReasons behavior
   (the shared-filter drift rule).
9. Zero new diagnostics; any addition states its blast radius.
10. The size guard re-checked at validation; a GREEN-phase growth past
    ~2.2k escalates BEFORE implementation continues.

## 7. Pre-implementation adversarial-review charter

1. A fresh-context subagent reviews THIS plan against the seven lenses
   + the §4 sweep completeness against the ACTUAL tree + §6 probe
   adequacy + §0/§5 honesty. Loop until no addressable findings,
   confidence >90%.
2. Post-implementation: plan-alignment + fresh-eyes cumulative-diff
   reviews. Loop until clean.
3. The ocr-gate-loop ensemble pre-push; the preemption charter +
   fixture-building passes before push.
4. Owner gates: the §0.3 all-75 alternative (declined unless
   overruled); any §2.4 misfit; any §4.2 pin flip; any waiver.
5. Escalations state the question in-thread; out-of-scope findings
   route to new issues.
