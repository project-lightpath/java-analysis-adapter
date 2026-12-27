# PLAN-434-S1 — the qualified-name resolution ladder (successor S1)

Plan of record (final version — design changes amend in place; history
goes to resolutions). Chartered by #434 / PLAN-434 §cut row S1. Fresh
off main (f33d3858 + the #381 merge 0b15126d); the reference branch is
the content map only — commits are cherry-picked as content, never
rebased. Coordinates in this plan are REFERENCE-BRANCH anchors;
the build base differs — anchor by SYMBOL, never by line number
(review finding 6: the E2 arm-1 (a)-loop is Universe:1066-1088 on
the base, not 1444-1468; onDemandSupplierPresent's consult is at
Suppliers:1450 inside the method, not 1782-1786).

## 0. Size verdict — OWNER RULED: SPLIT (2026-12-25)

Honest estimate, measured density 36 lines/cell (QNR on the build
base: 2699 lines / 75 @Test cells — counted on the base, not the
reference): S1a ~1.5-1.8k (carrier + matcher census + degradation +
tests).
BREACHES the ~2k guard. The owner ruled the split (the S4/S6
precedent):

- S1a (~1.5k): the ImportTree carrier + the 11 matcher migrations +
  malformed-guard degradation + the WBU fallback retirement via
  coverage. Unblocks S6a.
- S1b RE-SPLITS (review finding 3, owner-gated): S1b1 (~1.8k) the
  ladder rebuild + #413/#405/#406 + their RED cells; S1b2 (~1.6k) the
  four residuals + the 75-cell matrix port + the #264 pin flips.
  Both depend on S1a; S1b2 depends on S1b1.

S6a's mirror conjunct may start after S1a (its only S1 dependency
is the ImportTree consumption conjuncts).

## 1. Verbatim requirements (spec of record)

1.1 #403 (owner ruling 2026-12-24, AGENTS parser-selection): "import
facts are ALSO javac-derived — the former import-line exemption is
REVOKED." JavacTask.parse() + ImportTree (isStatic() +
getQualifiedIdentifier()) derives the whole import grammar by
construction. Probe receipts (pinned 17.0.21.1+2): all four forms
exact; whitespace-spelled parses clean; keyword-dot and escaped
stat\u0069c forms CU-error + <error> sentinel (fail-closed both
levels — the regex layer was BLIND to the escaped form, JLS 3.3 folds
before lexing); comment-resident lookalikes never parse; body-errored
CUs keep exact imports with errors riding separately (R3). Migration
scope (tree-reconciled — the full import-matcher census): TL06
(extractOnDemandImportPackages, hasOnDemandImport, the single-type
extractor), MalformedImportScanning (LOOSE_IMPORT_LINE, the
malformed-static family), the MintArbitration import trio,
WildcardBindingResolution (onDemandImportedPackages,
singleTypeImportFqns, malformedStaticImportReasons),
Suppliers.staticOnDemandPrefixes, State's STATIC_FOR_NAME_IMPORT +
STATIC_PROXY_IMPORT (:174/:273), ConfigurationLayer:112 (the inline
on-demand regex), TL05:43 (the CDI twin),
FrameworkMainMethodScanning:398 (the static-String import regex),
RepositoryLayer:167 (the masked-contains import probe). MintArbitrationImportGuards:159/268 (the #353 arbiter guard) stays
textual-with-receipt: out of scope per §2.3, routed to S6a per §5.9.
Every other site left textual carries an owner receipt per the
parser-selection rule. "The per-consumer semantics stay
(entry-gate reasons, supplier prefixes, conflict sets) — only the
EXTRACTION moves to the tree." "The parse-error channel replaces the
malformed-import regex family."

1.2 #405 (5043574325, verified NOT-FIXED at 21849342): check
prefixAccessibleToImporter on the E2 inherited-head path before the
spelling is collected; abstain on an inaccessible prefix; direct-head
hits and genuine package misses unchanged. Defect: the E2 arm-1 path
(Universe:1444-1468) validates only hierarchyEdgesValid and skips
onDemandSupplierPresent — the one consult carrying
prefixAccessibleToImporter (Suppliers:1782-1786); inheritedHeadSpelling
never checks it; the (b) candidate gate checks only the CANDIDATE.
Fixture: package-private q.Child extends public q.Parent (public
static Head.Tail); `import q.Child.*;` from demo — javac-invalid, yet
the inherited head mints.

1.3 #406 (5043574348, verified MIXED): apply the EXISTING
isInheritedIntoPackage at the E2 inherited-head selection
(Universe:6585-6609); abstain when the prefix does not inherit the
member. Do NOT re-add at the five #301-era sites
(InheritedSuperclassResolution:262-281; Suppliers:306-309, :1904-1908;
Universe:2855, :5444, :5479).

1.4 #413 (5051453101): check the head's hierarchy before the tail
walk; the same owner check inside tailWalk before each segment's
member lookup (covers intermediate owners like Mid in Outer.Mid.Tail;
tailWalk receives inProgress); a valid edge keeps the current result.

1.5 The four #264-ledger residuals (PR #381 discussion 5021599071 /
reply 5022453498, boundary ruled to T-6 — this PR IS the successor):
(a) single-type-import head check: abstain when the qualified token's
first segment matches a single-type import's simple name in the
candidate file, BEFORE the package walk, alongside the in-file head
check. Trigger of record: Top.java `import decoy.demo;` +
`Top.Other extends demo.@A Base`, sealed demo.Base permits Top.Other.
(b) matchedClauseToken dead path: superIsInterface computed from the
SIBLING's own kind makes the implements arm unreachable — compute the
clause from the RESOLVED superclass's kind; a class sibling
implementing an interface superclass must resolve through the
implements clause; the qualified-token head-qualification revisit
resolves through the ladder instead of unconditionally flipping
fail-closed.
(c) interface-occurrence over-decline: the facts arm reads List.of()
"to mirror the textual arm's keyword read (PARITY, not emptiness)" —
a non-sealed interface occurrence extending a sealed interface
over-declines. Probe the implementsEntries representation (an
interface's supertypes ride the implements lane); if the
representation holds, remove the over-decline; if not, the
over-decline stays receipted (safe direction). Probe outcome stated
either way.
(d) the full JLS 6.5.2/6.4.1 import/inherited-shadow/cross-file head
resolution: the ladder's rungs, §4's matrix as the spec; the
AGENTS-documented residuals (multi-level inheritance, implements
clauses after the first extends name, nested-qualified superclass
references, superclasses outside the selected set — FLPATH-5124)
stay explicitly receipted, not fixed here.

1.6 #264 charter: consult the full type universe when adjudicating a
wildcard-bound simple name; the four pinned expectations
(SpringDataDelegationLadderTest.inheritedQueryMemberTypeShadowsThe-
WildcardImport, samePackageQueryAnnotationShadowsTheWildcardImport,
FrameworkEntrypointFactsTest.wildcardImportListenerIsSuppressed,
k53VetoedWildcardImportEmits) "can be revisited WITH the resolution
proving the bindings" — the cross-file shadow rungs are that
resolution; each flip is plan-sanctioned with its JLS citation.

1.7 The 22-site regex deprecation ledger (PLAN-434 §S1): WBU's 8
fallback sites (clauseSpanNamesSpelling:1914, NON_SEALED_WORD:3230,
superclassIsSealed:4128, superclassIsFinal:4160,
extendingDeclarationHasSealedModifier:4266,
extendingDeclarationIsNonSealed:4298,
permitsEntryCarriesRequiredModifier:4836/4842) — all facts-first
already; the regex arms retire via INDEX COVERAGE, never patching.
The 11 import matchers retire via ImportTree; malformed guards become
degradation-only.

1.8 AGENTS binding rules: parser-selection (javac parse FIRST;
per-site regex needs owner receipt), line-level economy, the JLS
6.5.2/6.4.1 matrix derivation, TDD RED/GREEN/REFACTOR/EVIDENCE, the
gates (adapter-test, java-lint, adapter-coverage >=0.85, pinned
Temurin 17.0.21.1+2), incomplete scans emit diagnostics (scan-global
blast radius per commit), abstention is the safe direction, zero edits
to existing tests unless plan-sanctioned.

## 2. Migration design (option-selection audited)

2.1 Import-facts carrier — EXTEND PermitsAstIndex (no new index class
unless misfit stated). Add List<ImportFact> where ImportFact =
record(boolean staticImport, String qualifiedName, boolean onDemand,
boolean errorSentinel) — onDemand structural (the member-select
star), never a string endsWith to the existing per-unit parse (one JavacTask.parse()
per unit, never two). The parse-error channel: <error> sentinel
entries re-derive the malformed-import reason family
(malformed_static_import:*, malformed_single_type_import:*) with the
reason strings and dedup discipline preserved verbatim. Authority
plumbing REUSED (typeDeclarationAuthority decides the facts arm; NULL
facts = the R3 degradation signal). Extension point (review finding 5 — corrected): UnitFacts IS
per-unit; ImportFact fits it. The real plumbing gap: authorityOrText
(PermitsTypeDeclarations:88-105) DISCARDS UnitFacts after building
factsByStart, and the 24 consumers are declaration-keyed via
parsedFactsAt — import readers are FILE-keyed. The Authority record
gains a unit-level import-facts field on the same parse.

2.2 The 11 matchers — EXTEND each into a facts-first reader; the
textual arms retained verbatim as the degradation layer. The degenerate
captures become structural (ImportTree exposes on-demand as a
MemberSelectTree with identifier "*" — structural check preferred
over endsWith on rendered strings; last-dot segmenting,
single-segment detection). In-tree precedent for the facts-first/
textual-fallback retention: superclassIsSealed/superclassIsFinal
(Universe, the #301 pattern). Every name-segmentation site gets the four
boundary probes (§7).

2.3 MalformedImportScanning — degradation-only. LOOSE_IMPORT_LINE,
MALFORMED_BODY_CHARS, ASCII_ONLY_BLANK stay byte-identical
flag-off/unparseable-only (the contract §3). The #353 arbiter's
unterminated-import guard and count-mint residuals keep their
receipts — out of scope.

2.4 WBU's 8 fallback sites — retire via index coverage. No regex is
edited, tightened, or extended; the ladder makes the index
authoritative for every parse-recoverable unit it consults; the regex
arms fire ONLY in the degradation lane. clauseSpanNamesSpelling stays
as the R22 fallback for unparseable type-parameter clauses
(JavacTypeParameterClause owns the primary path); its parity pins
must not regress.

2.5 The ladder — rebuilt fresh off main, content from the reference
branch: uniqueRenderDeclaration, firstNameVerdict, tailWalk, the
(a)/(b)/(c) head-resolution stages, inheritedHeadSpelling,
resolveDottedResolution, fullUniverseTypeFile, the E2 arm-1
inherited-head half, the facts-first/textual-fallback frame,
parsedFactsAt plumbing. The 75 QNR cells seed verbatim (audited: zero
removable, zero filler).

2.6 #413 — EXTEND tailWalk (REUSE hierarchyEdgesValid). Head gate:
validate the head's hierarchy edges before each tailWalk call site.
Owner check: tailWalk receives inProgress (threaded from the ladder's
live set — R1-6) and validates each owner before its member lookup.
Purely subtractive; no admit-direction flips.

2.7 #405 — EXTEND the E2 arm-1 (a)-loop: insert prefixAccessibleTo-
Importer (REUSE Suppliers' identity-keyed helper) immediately after
hierarchyEdgesValid and BEFORE inheritedHeadSpelling collects;
inaccessible prefix → abstain. One insertion point (the caller owns
the gate); controls pin direct-head hits and genuine package misses.

2.8 #406 — REUSE InheritedSuperclassResolution.isInheritedIntoPackage
inside inheritedHeadSpelling after memberTypesOfName's unique member;
not inherited → INCONCLUSIVE (the fail-closed sentinel the caller
already treats as abstain).

2.9 The residuals:
(a) the single-type-import head conjunct — EXTENSION of the landed
in-file head check; the import view is the ImportTree-backed
singleTypeImportFqns (tree-exact by construction); applied before the
package walk; both spellings (annotated and plain) abstain; the
no-import-head control admits.
(b) matchedClauseToken — compute the clause from the RESOLVED
superclass kind; the dead implements arm goes live; the qualified
matched token resolves through the ladder with a pinned cell per
flip (JLS 6.5.2 cited, contract clause 4).
(c) interface-occurrence — probe the implementsEntries
representation FIRST; fix or receipt per the probe outcome.
(d) the ladder's rungs — §4's matrix; the FLPATH-5124 residuals stay
receipted.

2.10 Option-selection audit: every fix is REUSE or EXTEND as named
above. NEW logic only: (a) the ImportFact record on a stated
extend-probe misfit; (b) the single-type-import head conjunct (the
bot's own prescribed shape, owner-ruled). No autonomous declines;
size-guard and any unfixable-within-cap residual escalate to the
owner.

## 3. The degradation-lane contract (the S6 checkpoint)

CONFIRMED — PLAN-435-S6's four clauses verbatim, no delta. S1's
instantiation: "guards" = the malformed-import parse-error channel
and the ladder's fail-closed abstentions; the <error>-import decline
rides the existing ABSTENTION-REASON family, not a new scan-global
diagnostic (the vocabulary is the reason strings, review finding 11); "textual arms" = the eleven
matchers' regex forms + MalformedImportScanning, retained verbatim.
The strictly-more-exact changes on mirror-clean files are enumerated
and pinned: escaped-keyword malformed-static (JLS 3.3), comment-
resident lookalikes, whitespace spellings, the annotated matched
token (2.9b), the four #264 pin flips (2.9d). S6a's ImportTree
consumption conjuncts follow this PR; its mirror conjunct is
S1-independent.

## 4. RED-cell matrix (JLS 6.5.2/6.4.1 derived)

Precedence, weakest→strongest (AGENTS): on-demand < same-package
cross-file < single-type import < same-CU + inherited member types <
local class < in-scope variable < lambda param < catch param <
instanceof pattern variable. Every cell + pairwise interactions.

4.1 The 75 existing cells map onto the matrix (every cell names its
fixture class; the coverage audit at implementation): on-demand head
cells (inheritedHeadFromOnDemandImportBindsParent,
directHeadThroughTypeOnDemandResolves, onDemandHeadMultiSegment,
memberlessTypeOnDemandCandidateKeepsDefinite,
ownPackageOnDemandWithSamePackageHead); same-package
(samePackageHeadUnique, samePackageHeadAmbiguityAbstains,
headNamingTypeAndPackageBindsType); single-type
(importedQualifierPairHeadResolves, singleStaticTypeImportHead,
singleTypeImportHeadBeatsOnDemandHead); same-CU
(sameCompilationUnitHeadResolves, declaredHeadWinsOverInheritedPath);
inherited (inheritedHeadResolves, lexicalHeadMemberResolves,
duplicateInheritedCandidateDeduplicatesToHit); local/block
(blockLocalHeadAbstains, tailThroughLocalAbstains);
variable/lambda/catch/pattern (typeParameterHeadAbstains + the
occurrence-side cells in their owning suites — four NEW pairwise
head cells below); kind/validity (finalInterfaceSubinterfaceAbstains,
finalClassSubinterfaceControlResolves,
recordPrefixImplementsSealedResolves,
escapedExtendsOnPrefixBindsInheritedHead,
interfaceHeadKindGateDivergenceAbstains,
onDemandHeadDirectOverInvalidEdgeAbstains);
binary/split-package/media (12 cells);
health/accessibility (13 cells); blank-package/literal-$/tail (11
cells); static-on-demand (4); java.lang (javaLangHeadAbstains,
JLS 7.5.5).

4.2 New RED cells per issue: #413 (final-superclass head abstain;
intermediate-owner abstain; valid-edge control; cyclic-owner
inProgress pin); #405 (the fixture verbatim + public-prefix control +
package-miss control); #406 (the fixture verbatim + public-Head
control + same-package control); residual-1 (the 5021599071 trigger
verbatim + plain-spelling twin + no-import-head control);
residual-2 (class-implements-interface sibling resolves; annotated
interface arm; qualified matched token through the ladder);
residual-3 (non-sealed interface occurrence satisfies; parse-error
control declines; the representation probe pinned either way);
residual-4 (the four #264 pins re-run with the ladder, each flip
plan-sanctioned, JLS-cited).

4.3 Pairwise interactions (AGENTS minimum): import×declaration,
lambda×local head, catch×nested-type head, on-demand×same-package,
inherited-member×single-type-import (NEW — the inherited head must
not outrank a single-type import, JLS 6.4.1), escaped×on-demand. lambda×switch: the CLASSIC-switch cell (a
local declared in one switch arm vs a lambda body in another arm —
JLS 6.3 scope interaction, Java-8-parseable; the round-2 N/A receipt
was a premise error, pattern-variables conflated with switch
statements — corrected).

4.4 ImportTree migration cells: the #403 receipt table verbatim (six
rows) + one primary/degradation parity cell per migrated consumer.

4.5 Boundary probes (empirical, never inspection): empty segment,
single char, prefix/suffix overlap (a.b.java vs a.b.java.orig path
keys; META-INF-style sharing), exact-boundary lengths — on every
lastIndexOf/substring/dropPackagePrefix/endsWith(".*") arithmetic in
the fact-name segmentation.

## 5. Sibling sweeps (every consumer of each migrated matcher's output)

1. importedNames/importedTypes: AnnotationSurfaceWildcard.
   canonicalAmbiguity (EMPTINESS-AS-PROOF — must not gain entries),
   JavacFrameworkQualifierTable, the TL16 Resource lane,
   FrameworkMainMethodScanning, FrameworkLayer00, the TL14/TL21
   count-mint resolvers (size()==1 semantics), MintArbitration's
   injection-decline conjuncts.
2. onDemandImportPackages (the TL06-cached vs WBR-ladder deliberate
   divergence PRESERVED): Suppliers:1090-1102, :1234; Universe:1011,
   :1098; AnnotationSurfaceWildcard:143; ConfigurationLayer:113.
3. singleTypeImportFqns: Universe:898, :2271, :2309, :2447, :5599;
   AnnotationSurfaceWildcard:133, :222; WBR:449 (the shadow rung).
4. malformedStatic/SingleTypeImportReasons: WBR:113 (the abstention-
   reason union), Universe:2271 — reason STRINGS and dedup verbatim.
5. staticOnDemandPrefixes: Suppliers (the b' stage), Universe:998.
6. hasOnDemandImport + the CACHEABLE_PACKAGE gate (B-class, stays):
   the CDI producer lane.
7. State's STATIC_FOR_NAME/PROXY_IMPORT: the Class.forName/proxy
   static-import resolution lanes.
8. TL05's CDI twin: after migration BOTH read the same ImportFacts —
   the TL05/TL06 textual-identity drift receipt RETIRES.
9. MintArbitrationImportGuards: the mint entry-gate reasons — S6a's
   cross-slice contract review before it lands.
10. The 24 parsedFactsAt call sites: the coverage-retirement must not
    change any NULL-facts consumer's degradation behavior.
The pre-implementation review verifies this list against the tree
(full sweep, not spot check).

## 6. Sequencing, size guard, test lanes

6.1 TDD per step: RED (the issue/residual cells, failing on the
ported ladder) → GREEN (carrier → matchers → ladder fixes — the
ladder consumes the migrated views) → REFACTOR (own commits;
PMD-forced extractions documented) → EVIDENCE (gates + probes + the
lint baseline re-derivation via the sorted-key fingerprint recipe).

6.2 Size guard: §0 — the split is the owner's call.

6.3 Test lanes: default JUnit lane throughout (no SootUp scenes, no
@Tag). QNR matrix → WildcardQualifiedNameResolutionTest; import facts
→ PermitsAstIndexTest (+ its boundary/compact-unit siblings); matcher
consumers keep their owning suites (FrameworkEntrypointFactsTest,
GeneratedInjectionSurfaceMatrixTest, SpringDataDelegationLadderTest,
QuartzSpiMigrationPinTest, WsQualifiedAnnotationNameTest). Parallelism:
suite default; heap receipted in EVIDENCE.

## 7. Risks + probes

1. Parse-only discipline (BLOCKER): JavacTask.parse() only;
   Trees.instance/getElements in any new class = review blocker;
   probed by a pre-push source scan.
2. Offset fidelity: ImportFacts are unit-keyed (no declarationStart
   arithmetic); every fact→consumer offset bridge re-runs the four
   boundary shapes on both channels; CRLF probes.
3. JDK pin: Temurin 17.0.21.1+2 on every gate run; in-memory units
   named after the FILE (the 25+ JVM compact-unit caution).
4. Sentinel semantics: <error> imports decline, never mint; the
   escaped-keyword closure's outcome changes are strictly-more-exact
   receipted per contract clause 4.
5. Emptiness-as-proof: malformed entries stay OUT of the clean import
   fact list (sentinel-kept separately); negative cell pins it.
6. Rejected-shape timing: re-receipt every retained degradation regex.
7. Recursion: tailWalk's inProgress threading mints no fresh sets
   mid-walk (the R1-6 StackOverflow receipt); cyclic-owner cell.
8. Coverage floor + lint baseline: re-derived natively; WBU
   re-thresholding documented if PMD forces extractions.
9. Blast radius: every new diagnostic is scan-global; stated per
   commit.
10. Representation probes BEFORE GREEN: (a) implementsEntries for
    interfaces; (b) the Authority extension fit; (c) the sentinel's
    getQualifiedIdentifier shape; (d) all four fixture families
    javac-verified (#405's accessibility error attaches at USE, not
    the import line — probe the full fixture; #406, #413, the
    5021599071 trigger); (e) the #403 receipt table IN-TREE — ALL SIX
    rows (four import forms exact, whitespace folding, keyword-dot →
    CU-error + sentinel, escaped stat\u0069c → CU-error + sentinel,
    comment-resident lookalikes invisible, body-error/R3 separation
    for IMPORTS — no in-tree receipt exists; same harness as (c)).

11. Balanced count-guard shortfall (2026-12-25 MEDIUM-triage,
    probed: an escaped `import` keyword parses as a real fact with
    zero textual `import` tokens): one recovery-dropped import
    beside one folded-keyword import masks the shortfall — the
    facts lane serves incomplete imports and the degradation
    oracle never fires. Receipted residual (the GREEN_s1a_5d
    carrier-hardening receipt, contrived shape); a follow-up
    tracker is owner-gated.

## 8. Pre-implementation adversarial-review charter

1. A fresh-context subagent reviews THIS plan against the seven
   lenses (receipts-are-claims — compile every javac premise;
   fixtures-are-Java — probe-compile positive controls;
   sweeps-key-on-hazard; full-matrix; evidence-vocabulary;
   widening-cites-convention; data-flow-both-ends) + the §5 sweep
   completeness + the §7 probe adequacy + the §6.2 number honesty.
   Loop until no addressable findings, confidence >90%.
2. Post-implementation: plan-alignment review + fresh-eyes
   cumulative-diff review (regex backtracking on retained arms,
   data-integrity edges, sibling patterns, stale prose, test
   hygiene). Loop until clean.
3. The ocr-gate-loop ensemble pre-push: OCR to 0 open findings,
   strictly decreasing, class-lens convergence; the preemption
   charter + area-chartered fixture-building passes before push.
4. Owner gates: the §0 S1b re-split; the matcher-census scope
   additions (F1's five sites); the reason-string fallback (F7);
   any waiver; the #264 pin flips' sanctioned status. Escalations state the question in-thread.
5. Gates before every push: adapter-test 0 failures, java-lint 0
   findings, coverage >=0.85, JDK pinned; every §7 probe run, never
   inspection-dispositioned.
