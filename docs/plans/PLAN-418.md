# PLAN-418 — S2b slice 1a: QCR + producer-arm consult wiring

Parent #354 (S2b of #302 / DD-001), issue #418. Re-cut of the
closed-unmerged PR #397 per the owner rulings (2026-12-25):
reimplemented FROM SCRATCH against current main (f33d3858, S2a merged).
The frozen reference tree `split-s2b @ 2232bdbe` is the SPECIFICATION
(behaviors, fixture shapes, assertion targets); its comment style is
not — comments here are contract-first per AGENTS (2026-12-25 ruling),
saga-detector runs over every batch.

## 0. Spec of record

- Issue #418 body: scope, budgets (~560 main / ~1,540 cells / ~2.1k
  LOC ceiling), adjacency contracts, pitfalls, acceptance.
- PLAN-354 §4 — the phase-A design history, read from the reference
  tree (`git show 2232bdbe:docs/plans/PLAN-354.md`); it never landed
  on main (PR #397 closed unmerged) and is NOT committed here — every
  citation of it in this tree means that git ref, never a local file.
  GREEN_01 (`d31a1b1a` on the same branch) is the nearest reference
  point for the pre-Phase-B production shapes.
- AGENTS.md — TDD/gates, parser-selection, boundary-probe and
  review-scope rules.
- Reference tree `2232bdbe` — behaviors only; every hunk re-derived
  against main's ACTUAL signatures (main carries S2a: the 8-arg
  `canonicalAnnotationOccurrences(scanner, InheritedShadowScope, …)`,
  `MintArbitration.staticImportShadowsSimpleName`,
  `unparsedImportMentions`, `wildcardSimpleNameAdmitted`,
  `unicodeEscapePresent`, `InheritedMemberNames.inheritedMemberTypeNames`,
  `samePackageTypeCandidates`, `normalizeAnnotationText` — all verified
  present on main).

## 1. Slice boundary (re-derived, per issue budgets)

IN (production): QualifiedCanonicalResolution (new), TextLayer12 §4
hunks, AnnotationSurfaceWildcard value arms, TextLayer16 tier-2 fifth
sibling, ArcVetoScanning method-level veto, FrameworkBeanScanning call
site, RepositoryLayer (FIX_46 + escape arms), TL05/09/14/21 (prose +
on-demand-admit escape guards), WBR/WBS (import-capture
ignorable-character normalization + import-arm escape decline),
MintArbitration javadoc (veto-consumer naming), MintArbitrationImportGuards
(canonical `unicodeEscapePresent` javadoc).

OUT (later slices, hard boundary):
- 2a (#420): every `JavacSourceSymbolIndex.CompiledState` /
  `mirrorCompiledStateOf` reference, the COMPILED_ERRORS wholesale
  declines, the `mirrorClean` skip-set conjuncts,
  `writeSpringJakartaStubs`/`writeCdiProducerStubs`/`mirrorGuarded`,
  the M2-family degradation cells. ArcVetoScanning and the
  MintArbitration hunks here compile against main's pre-Phase-B shapes
  (adjacency contract).
- 1b (#419): the escape-guard family's CONSUMING cells
  (DeclaredCandidate escape declines, SpringDataLadder escape @Query
  cells, SkeletonTest escape static-import cell, WsQANT
  `qualifiedCanonicalConsultDeclinesEscapeBearingFiles`), the
  MintArbitration always-run/DECLINE-CORRECTION javadoc sentences that
  reference the COMPILED_CLEAN skip set, and the TL12
  `wildcardDependentAdmit && unicodeEscapePresent` conjunct.
- 3a (#422): `MirrorMemberExtraction` — FrameworkBeanScanning keeps
  `SourceMetadataScanner.methods(file)` (the :155 MME loop is 3a's).
- k415/k423 Phase-C mods stay out.
- The WsQANT `seamAdjudication`/`seamMirror` helper refactor rides 1b
  (it exists to carry the escape cell's reason snapshot).

**Budget arithmetic** (main lines, target ≈ the issue's ~560): QCR 167,
TL12 ≈59, TL16 ≈51, RepositoryLayer ≈46, ASW ≈23, WBR/WBS ≈44,
TL05/09/14/21 ≈41, MintArbitration ≈20, ArcVeto ≈51, FBS 3 — sum 505.
Cell side: the issue's ~1,540 plus the four review-added cells
(k357s/k357u/arcMethodVeto/aswQualifiedRootShadow — compact
predicate-surface pins, single fixture roots each, est. ≤120 lines)
keeps the total inside the ~2.1k ceiling with the same >10% escalation
path; the ceiling check runs at RED with measured numbers.

**Overlap flag for the coordinator:** the stacked issue's main list
repeats the TL09/TL14/TL21 and RepositoryLayer escape arms that this
budget carries as full-file deltas (TL05/09/14/21 41 = the exact sum
of the reference deltas; RepositoryLayer 46 = the exact file delta).
This plan takes them HERE per the issue's own budget text and the
restated constraint ("the on-demand-admit escape guards on
TL09/TL14/TL21"); the stacked issue then carries only their consuming
cells plus the escape conjuncts it names that are NOT in this list
(MintArbitration conjunct javadoc, TL12 escape conjunct, MME javadoc
citation). Flagged at plan ratification; the coordinator may trim
before push.

## 2. Production design (per file)

### 2.1 QualifiedCanonicalResolution.java (new)

Package-private final class, three statics — the reference behaviors
re-derived against main:

- `cuTopLevelTypeNamed(file, simpleName)` — the former inline
  `topLevelProduces` filter, extracted (PMD GodClass relief for
  TextLayer12; behavior-identical): exact name, non-local,
  anonymous-contained excluded, zero enclosing declarations.
- `qualifiedCanonicalRootShadows(scanner, file, ownerTypeName,
  headerScoped, qualifiedName)` — JLS 6.5.2/6.5.5.1 root-shadow
  consult. Arms, weakest to strongest: escape decline (always-run
  `unicodeEscapePresent` — an escape-bearing requesting file is
  treated as shadowed, identity-preserving abstention; the guard runs
  unguarded on the scanner param because the memo accepts a null key
  and still fail-closes) → single-type-imported root
  (`importedTypes(root, file)` non-empty; file-local, no scanner) →
  single-static-imported root
  (`MintArbitration.staticImportShadowsSimpleName`, scanner-gated) →
  same-CU top-level root (`cuTopLevelTypeNamed`) → enclosing-chain
  member root (`memberTypeShadowsImportFor[Header]`, owner-gated,
  headerScoped selects the header variant) → inherited member root
  (`InheritedMemberNames.inheritedMemberTypeNames`, BODY→IncludingSelf)
  → cross-file same-package root (`samePackageTypeCandidates`,
  scanner-gated). Unqualified spellings (no `.`) are FALSE (simple-name
  guards' business). Null scanner/owner keep the pre-round answer on
  the scanner-armed/owner-armed arms (wrapper residual, one line).
- `crossFileSamePackageNamesakeShadowsWildcard(wildcardCdiImporter,
  scanner, file)` — the wildcard-only cross-file same-package
  `Produces` namesake shadow; explicit-import authority gate computed
  inside (TL05.explicitCdiProducerImport).

Residuals (documented in the class javadoc, one line each, per
PLAN-354 §4.4 at the reference ref above): on-demand root supply,
local-class roots (K90 discipline); #412 owns the static-import
unresolved-holder veto question; #409 owns the DECLINE's proper
closure.

**Null-wrapper blast radius (receipt):** the escape decline runs
UNGUARDED on the scanner param — `MAIG.fileScoped` backs onto a
synchronized WeakHashMap that accepts a null key — so the QCR guard
changes the null-scanner wrapper seams `canonicalAnnotation`
(TextLayer13:237, the Spring stereotype lane) and
`canonicalSpringAnnotationOccurrences` (TextLayer13:246) on
escape-bearing files from admit to decline. That is the guard's intent
(identity-preserving abstention), stated here so the wrapper-residual
sentence is not read as behavior-preserving there.

**Canonical-arm consumer census (sibling sweep, each site probed):** the
root-shadow arms and the unguarded escape decline flow to EVERY
consumer of `canonicalAnnotationOccurrences` on main; all flips are
decline-direction (fail-closed) — site by site:
TextLayer13:237/:246 (the null wrappers, above); AnnotationSurface-
Wildcard:302 `canonicalAmbiguity` (the ambiguity consult declining a
shadowed/escaped qualified spelling is the same fail-closed direction
the veto consult takes); FrameworkEntrypointScanning:317/:344
(`canonicalPathDeclared`, HEADER sites — a shadowed qualified
`@Path`/route spelling is not the canonical annotation, decline is
javac-truth); AnnotationSurfaceRegistry:257/:321/:335 (k351d's lane);
ArcVetoScanning:70 (k44b's lane); ConfigurationLayer:39
(EnableJpaRepositories, HEADER — same javac-truth decline);
RepositoryLayer:130 `queryAnnotated` (a shadowed qualified `@Query`
spelling is not the Spring Data annotation); AutoAddScopeTypesScanning:117
and FrameworkInjectionScanning:161 (injection/scope lanes, decline =
abstain); InheritedObserverScanning:260 (a lost observer is a missed
fact, never a fabricated one). Cells pin the load-bearing lanes
(k351d, k44b, aswQualifiedRootShadow, the k351 family); the rest are
receipted declines.

### 2.2 TextLayer12

- `canonicalAnnotationOccurrences`: the canonical (qualified) arm gains
  `&& !QualifiedCanonicalResolution.qualifiedCanonicalRootShadows(
  scanner, file, ownerTypeName, inheritedShadowScope ==
  InheritedShadowScope.HEADER, annotationType(occurrence.source()))`.
  **The guard reads the SITE scope, not `headerScoped`**: main's
  ArcVetoScanning.isArcVetoed passes scope=HEADER with
  headerScoped=false (the frozen #226-legacy simple-name boundary), and
  a BODY-scoped member-shadow arm at a class header would blank a
  qualified veto javac binds (JDK-4901280) — a lost veto fabricates a
  bean (k44b is the RED cell). The simple-name guards keep
  `headerScoped` untouched.
- `cdiProducerAnnotation` gains the leading `scanner` param (the
  S2a signature-adaptation); javadoc updated: cross-file same-package
  wildcard shadow, qualified-spelling root guard, producer consults.
  Body: `topLevelProduces` → `QCR.cuTopLevelTypeNamed(file, "Produces")`;
  `shadowed` gains `|| QCR.crossFileSamePackageNamesakeShadowsWildcard(...)`
  and `|| (scanner != null && InheritedMemberNames
  .inheritedMemberTypeNames(scanner, file, ownerTypeName, true)
  .contains("Produces"))` (the #302 D4 inherited conjunct, BODY-scoped
  IncludingSelf); the occurrence anyMatch's canonical contains arm
  gains the QCR root-shadow guard (site scope = body: `false`); the
  simple arm gains `&& !(scanner != null &&
  MintArbitration.staticImportShadowsSimpleName(scanner, file,
  "Produces"))` and `&& !MintArbitration.unparsedImportMentions(scanner,
  file, "Produces")` — the ALWAYS-RUN Phase-A form (no `mirrorClean ||`
  skip; that rides 2a). Discriminating cells: k357s (single-static
  member-type `Produces` shadows the wildcard producer admit;
  field-only static control keeps it) and k357u (a parser-dropped
  relevant import line mentioning `Produces` declines the admit) —
  predicate-surface pins via the scannerFor helper, RED pre-fix.
- FrameworkBeanScanning:199 call site switched to the 4-arg
  `SourceMetadataScannerTextLayer12.cdiProducerAnnotation(scanner, file,
  ownerTypeFor, block)` — ATOMIC with the signature change and the
  WsQANT spacedWildcard modification.
- Sibling sweep (compile closure): `canonicalAnnotationOccurrences`
  already threads the scanner on main (S2a); the WsQANT:1447/:1456
  direct calls are the only `cdiProducerAnnotation` callers besides
  FrameworkBeanScanning:199 (census verified).

### 2.3 AnnotationSurfaceWildcard

Both value collectors (`ladderTrustedArguments` and the
trusted-occurrences sibling) wrap their `canonicalSet(row).contains(type)`
arms with `&& !QCR.qualifiedCanonicalRootShadows(scanner, file, owner,
row.scope() == Scope.CLASS_HEADER, type)`; the
`:288-297` javadoc sentence claiming the @VetoedProducer veto's consult
"rides the S2b slice" is now FALSE — replaced (this slice arms it).
Discriminating cell: aswQualifiedRootShadow — a member type named
`jakarta` in scope makes the qualified `@jakarta.ws.rs.Path("...")`
route value arm contribute nothing (the root binds through the member
type, JLS 6.5.2); the escape-free control keeps the value (RED
pre-fix). **Fixture gate (pins-nothing guard):** `ladderTrustedArguments`
runs only on a live PROVEN_CANONICAL row, so the fixture carries a
simple unshadowed `@Path` keeping the route registered while the
qualified `@jakarta.ws.rs.Path` carries the tested value, and the
control arm (member `jakarta` removed) keeps the value — the cell
discriminates the value arm, not a vanishing row.

### 2.4 TextLayer16 — the tier-2 fifth sibling

`canonicalQualifiedAnnotationName(file, capture, simpleKey)`: the
vetoed/CDI-table and SPRING_BEAN list checks compute first; when
EITHER lists the capture, the answer is
`!(file != null && QCR.qualifiedCanonicalRootShadows(null, file, null,
false, capture))` — the NARROW file-local arms only (null
scanner/owner: the recorded wrapper residual; threading the scanner
through qualifierNames' static chain is out of scope — cascade
receipted in the class javadoc). Every flip is a tier-3 fall-through,
never a fabricated simple-key mint. The signature gains the `file`
param; the sole call site (TL16:294, inside
`annotationQualifiers(file, …)` where `file` is in scope) is edited in
the same commit — the complete caller census for the private method.

### 2.5 ArcVetoScanning — the method-level producer veto

`isArcVetoedProducerMethod(scanner, file, owner, rawBlock)`:
`VETOED_PRODUCER_CANONICAL = Set.of("io.quarkus.arc.VetoedProducer")`;
argument-masked block; the canonical consult
(`canonicalAnnotationOccurrences(scanner, BODY, file, owner, block,
"VetoedProducer", VETOED_PRODUCER_CANONICAL, false)` — HEADER site
scope is k44b's boundary for the CLASS-level veto; the method-level
veto's occurrences sit in a method annotation block, BODY) OR
`MintArbitration.wildcardSimpleNameAdmitted(scanner, file, owner,
block, "VetoedProducer", VETOED_PRODUCER_CANONICAL)`.
**NO compiled-state consult** (2a's surface) — the 1a arm set is a
re-derivation THIS plan owns: the reference tree embeds the Phase-B
mirror block here (ref ArcVetoScanning:176-180), and the pre-Phase-B
arm set exists only at GREEN_01 (`d31a1b1a`, +51 lines) — the
canonical consult OR `wildcardSimpleNameAdmitted`, exactly the two
arms above. Interim-dead (no consumer until #356 wires
producerEvidenceOwners) — one-line receipt in the javadoc, per the
explicitCdiProducerImport precedent.
Discriminating cell: arcMethodVetoPredicate pin (k-veto) — an explicit
canonical import of `io.quarkus.arc.VetoedProducer` plus a
method-level `@VetoedProducer` on a producer-shaped method flips the
predicate TRUE; the no-occurrence control stays FALSE. The cell keeps
the method inside the JaCoCo bundle denominator (the coverage floor
absorbs it; the escape-guard conjuncts elsewhere are line-covered by
every existing non-escape call — only their true-arms stay dead until
#419's cells, receipted in §3).

### 2.6 RepositoryLayer

- FIX_46: `declaresQueryType`'s trailing boundary becomes
  `Query(?![\\p{javaJavaIdentifierPart}])` — `$` is an identifier part
  (JLS 3.8) but not a word character, so `\\b` wrongly matched
  `Query$Other`. Both call sites (same-unit, inherited super-file)
  share the predicate.
- The three escape fail-closes (always-run): same-package sibling arm
  (`|| unicodeEscapePresent(candidate)` — an escape-bearing sibling can
  hide a Query declaration the raw simpleTypeName comparison never
  sees; the requesting file may be escape-free so its own guard cannot
  cover it), requesting-file arm (before the wildcard admission loop),
  and the super-file arm in `inheritedQueryMemberType`. The
  `(SourceMetadataScanner) this` cast follows the reference; the
  runtime instance is always the concrete scanner. Consuming cells
  ride #419 (interim-deadness receipted in the commit message); the
  arms are the same guard family QCR/TL09/14/21 carry, each fail-close
  independently safe.

### 2.7 TL05 / TL09 / TL14 / TL21

- TL05: the `explicitCdiProducerImport` javadoc's interim-deadness
  sentence becomes live (QCR cross-file consumer now consults it).
- TL09 `knownOwnerType` Proxy arm, TL14 `resolveReferenceType`
  on-demand arm, TL21 `resolveOwnerType`/`resolveParentType` on-demand
  arms: `unicodeEscapePresent` fail-close conjuncts before the
  on-demand consult (an escape-spelled single-type import of the same
  simple name shadows the on-demand supply, JLS 6.4.1, and is invisible
  to the raw scans; explicit/declared arms above stay ungated).
  Consuming escape cells ride #419; the escape-free control cells in
  DeclaredCandidateLiteralDollarTest (this slice) pin that the admits
  stay ALIVE for escape-free files (an over-broad guard fails them).

### 2.8 WBR / WBS — import-capture ignorable-character normalization

The three import-capture sites (`singleTypeImportFqns` ×2 hunks and the
static on-demand supplier prefix in WBS) replace
`.replaceAll("\\s+", "")` with
`SourceMetadataScannerState.normalizeAnnotationText(...)` (strips `\s`
AND `\p{javaIdentifierIgnorable}` — a superset, byte-identical for
ignorable-free captures). Main's captures are still the regex matcher
(#417/S2b-0's javac-parse extraction is NOT on main), so the
normalization transplants unshrunk; the #417 re-derivation flag is
receipted here: when #417 lands, javac decodes/normalizes natively and
these hunks may shrink — #417's plan inherits the check.
**Sibling sweep (same `.replaceAll("\\s+", "")` capture class,
required at GREEN):** the sweep's SCOPE is raw-source import/annotation
captures matched against canonical spellings. Enumerate every
remaining site of that class on main — `JavacFrameworkQualifierFamilies:305`
(qualifier-capture normalization), `TextLayer07:63` (package capture),
`WBR:780` (malformed-reason string, non-capture) — and fix or receipt
each with a one-line disposition. Rendering/key/POM normalizations
(MethodSymbol:66, TextLayer02:86, ReflectionLayer05:290,
JavacReflectionArguments:59, InheritedObserverScanning:632-660,
BoundedFrameworkModelTypeParsing:35, FrameworkLayer00:177,
MavenProjectPoms:192) are OUT of the class — not matched against
canonical spellings. The reference tree's non-changes are evidence,
not authority (AGENTS weakness-disposition rule).
Plus the import-arm escape decline (WBR:398 region): when
`definite == PROVEN_CANONICAL` and `unicodeEscapePresent(scanner,
file)`, collect `unicode_escape_present` into
`wildcardEntryGateAbstentionReasons` and return `UNPROVABLE` — placed
BEFORE the clauseAbstained degrade so the combined case still surfaces
the reason. The escape-consuming cell (escapedStaticImport) rides #419.

### 2.9 MintArbitration / MintArbitrationImportGuards (javadoc only)

- MintArbitration: the S2a slice-note javadocs name the veto consumer
  (ArcVetoScanning landed, its consumer dead until #356) and the
  jakarta consult stays #355's. NO compiled-state prose, no
  DECLINE-CORRECTION-always-run sentences (2a/1b's).
- MAIG: `unicodeEscapePresent` gets the canonical CONTRACT javadoc
  (eligible JLS 3.3 escape definition; every wildcard-dependent admit
  consulting it fails closed — missed admit, never a false DEFINITE;
  mechanism: single pass, no regex, memoized per (scanner, file) under
  the file-scoped key — O(1) per occurrence through QCR's per-arm
  consults — null-scanner safe, no re-entry; probed boundaries). The
  UNTERMINATED_IMPORT_LINE S2b-deferral javadoc is left as main has it
  (2a rewrites it). The `unicodeEscapePresentUncached` code comment
  loses its round-history narration (contract-first rewording).

## 3. Cells (TDD: RED → GREEN → REFACTOR)

RED confirmed pre-fix per cell (git stash push src/main for the
pre-fix run; never commit a cell that passed at RED). Keep-behavior
pins (pass pre-fix BY DESIGN, atomic with a signature change) are
marked KEEPER.

**RED compile-stub discipline (AGENTS TDD rule):** cells calling the
not-yet-existing surface (the 4-arg `cdiProducerAnnotation`, the new
`isArcVetoedProducerMethod`) carry behavior-neutral compile stubs
committed WITH the RED cell and documented in its message: a 4-arg
overload delegating to the 3-arg body (k357s/k357u/k353u), and a
`return false` stub method (arcMethodVeto) — so the pre-fix run
compiles and fails on BEHAVIOR, never on compilation. GREEN replaces
the stub with the real hunk. KEEPERs (k353c, spacedWildcard) ride
GREEN atomically with the signature change and never need a stub.

| Cell | File | Named defect caught | RED? |
|------|------|--------------------|------|
| k182b | FEFT | inherited member Produces shadows the canonical import at the producer admit; lookalike candidate false-forms | RED (lookalike candidate forms pre-fix) |
| k190 | FEFT | qualified Produces bypasses the inherited shadow (per-occurrence) | RED on the simple arm (emits pre-fix) |
| k351 (+e/f/g/h arms) | FEFT | member/cross-file/top-level/inherited/javax root shadows the qualified Produces — no producer evidence | RED (qualified arm mints pre-fix) |
| k351d | FEFT | registry lane: qualified @jakarta.inject.Inject declines under the root shadow | RED |
| k353 | FEFT | cross-file same-package top-level Produces shadows the CDI wildcard; explicit import stays authoritative; a DIRECT Host353b predicate pin closes the clean-wildcard x namesake cross-product single-conjunct | RED (the pin declines pre-fix; the e2e zero is the receipted vacuous arm) |
| k353c | FEFT | no-namesake wildcard positive stands (predicate pin, 4-arg call) | KEEPER (atomic with signature) |
| k353u | FEFT | tolerantly-parsed `jakart\u200Ca` wildcard IS the CDI wildcard (parser-recognition pin) + namesake decline at the predicate surface; NO mirror-degradation shaping in 1a (no M2 decline exists) | RED |
| k357 | FEFT | imported-root arms: single-type import of a root-named type, member-type static import bind the root; field-only static and explicit canonical imports do not | RED |
| k357s | FEFT | single-static member-type `Produces` shadows the wildcard producer admit; field-only control keeps it | RED |
| k357u | FEFT | a parser-dropped relevant import line mentioning `Produces` declines the producer admit (always-run unparsed conjunct) | RED |
| arcMethodVeto | FEFT | isArcVetoedProducerMethod predicate pin: canonical import + method-level `@VetoedProducer` TRUE; no-occurrence control FALSE | RED |
| aswQualifiedRootShadow | FEFT | ASW trusted value arm: member `jakarta` in scope drops the qualified `@jakarta.ws.rs.Path` route value; control keeps it | RED |
| k44b | FEFT | site-scope (HEADER) at the QCR canonical arm; member jakarta does not shadow the qualified veto at its own header — main already holds the veto (no guard exists), so this is the atomic pin AGAINST the wrong-scope implementation (`headerScoped` instead of site scope) | KEEPER (atomic guard pin) |
| k432 | FEFT | MAIN-behavior variant ALREADY on main — stays untouched (green regression watch through the consult changes); the stubs variant rides 2a | KEEPER (no diff) |
| tierTwoQualifier cell | WsQANT | fifth sibling at TextLayer16: same-CU jakarta namesake forces tier-3 full-name family; control keeps simple-key | RED |
| spacedWildcard mod | WsQANT | 4-arg signature adaptation; arms pin exactly what they pinned before | KEEPER (atomic) |
| dollarSuffixed ×2 | SpringDataLadder | `Query$Other` is not a Query declaration (same-unit + inherited); genuine Query still declines | RED (pre-fix `\b` over-declines) |
| escapeFree controls | DeclaredCandidate | escape-free bare Proxy on-demand admits stay ALIVE (TL09/TL21/TL14 guards not over-broad) | KEEPER (main behavior pin) |
| identifierIgnorable | Skeleton | NUL inside the canonical import normalizes → PROVEN_CANONICAL (pre-fix: fabricated SHADOWED) | RED |


Cell javadocs: contract-first (behavior + JLS cite), no round history,
`\u0040`-style spellings replaced by plain `@` in new code; fixture
provenance one-liners where the reference carried multi-paragraph
sagas. The k351/k353/k357 fixture-root isolation rules from the
reference are KEPT (separate roots for the cross-file/top-level arms —
a shared root shadows the controls' qualified spellings).

FEFT helper: `scannerFor(Path root, String fixtureId, int release)` is
added (absent on main) for the predicate-surface pins; the
release-parameterized `analyze` already exists.

**Interim-deadness receipts** (1a arms whose discriminating escape
cells ride #419, receipted in the commit message + one javadoc line):
RepositoryLayer's three escape arms, TL09/14/21 guards, WBR import-arm
decline, QCR's escape decline (its WsQANT cell rides 1b). Each guard's
decline direction is fail-closed by construction (an armed guard
abstains, never fabricates); #419's cells make them discriminating.

## 4. Probes (empirical, none by inspection)

1. Fixture compile probe: every positive-control fixture probe-compiled
   AS JAVA (javac, pinned 17.0.21.1) — the k351 chain shapes, k44b,
   k357 static-import forms, Query$Other declarations, the NUL-import
   fixture (javac exit 0 receipt), the k353u fixture (its raw
   `jakart\u200C` spelling pinned byte-exact in the cell; the expected
   failure is PACKAGE RESOLUTION of the ignorable-bearing identifier —
   `\u200C` is a legal identifier part, so javac parses the token and
   rejects the nonexistent package, never the token itself).
2. QCR boundary matrix (JLS 6.5.2 cells): empty root, single-char
   root, prefix/suffix overlap (jakarta vs jakart), exact-boundary
   `javax`, dotted vs simple spellings, nested roots — each probed at
   the predicate surface in RED cells or scratch probes.
3. javaJavaIdentifierPart boundary: `Query$Other` admits,
   `Query` declines, `Query_Other` never matched pre-fix (control),
   plus exact-boundary trailing shapes (`class Query` at EOF and
   followed by `;`) and the prefix reject (`class QueryX`); empty
   masked-source probed (find() returns false, no exception).
4. Ignorable-normalization boundary: NUL at dot-adjacent,
   identifier-interior and absent positions; benign-whitespace capture
   byte-identical to the old strip (superset check).
5. FIX_46 regex justification (parser-selection ruling): the site
   matches Java DECLARATIONS — the import-line exemption does NOT
   cover it. The receipt is continuity: the regex pre-exists on main
   and this slice corrects only its trailing boundary (a lookahead
   over the same character class, constant-factor, no new syntax
   parsing); the javac-parse migration candidate is filed to #417's
   family. Rejected-shape timing probed with WsQANT:597's hostile
   shapes.
6. No other regex changes (import-line matching exempt per the
   parser-selection ruling; receipted per site at GREEN).

## 5. Gates and loop

Six gates serial on the frozen tree, all EXIT 0: `make adapter-test`,
`make java-lint` (baseline RE-DERIVED, not extended — the TL12/WBR
method growth may add entries only with re-measured rationale),
`make adapter-coverage` (85% floor), `make java25-e2e`,
`make supply-chain-scan`, `make license-inventory`.
Pre-push: guarantee line-trace → parallel area reviews (fresh-context
subagents: data-integrity, scope-identity/wiring, test hygiene,
finding-grounded fresh eyes) → chained synthesis → the 4-run OCR
ENSEMBLE (`~/.agents/skills/ocr-gate-loop/ensemble.sh <repo> --from
<merge-base> --to HEAD`; probe-verify every novel HIGH) → preemption
charter + one area-chartered fixture pass → saga-detector clean →
push → PR against main referencing #418. The ocr-gate
plugin (`~/.config/opencode/plugins/ocr-gate/ocr-gate-run.sh`) blocks
push on open PRs until a recorded pass shows 0 open findings.

**Saga-detector:** the skill's cited `saga-detector.py`
(kubernaut-ocr-review-rules) is NOT present on this host (verified —
stale skill citation). This slice substitutes a locally written,
mechanically equivalent detector at
`/private/var/folders/r7/gktmmltd1zq7wqhsjjslwsm80000gn/T/opencode/saga-detector-418.py`
(outside the tree, per document hygiene): it scans each batch's ADDED
`src/` comment lines for review-history narration markers (FIX_/RED_/
REFACTOR_ labels, CodeRabbit/OCR/round/thread/bot references,
"pre-fix"/"receipt"/"probed" narration in comments) and fails on any
hit outside a one-line decision-record pointer (`Receipts:` /
`Closure:` / tracker-link lines). Run per batch pre-commit.

## 6. Residuals (receipted, cited by link)

- QCR root-supply residuals: on-demand root supply, local-class roots
  (K90) — PR-D/#302 by link (PLAN-354 §4.4 at the reference ref).
- #412: the static-import arm's unresolved-holder veto question —
  when re-found at QCR, reply with the tracker link, never re-litigate.
- #409: the ignorable-char declaration-side gap is pre-existing on
  main; its cells pin CURRENT behavior; no "fix" here.
- #417: javac-parse import-matcher migration may shrink the WBR/WBS
  normalization — its plan inherits the re-derivation.
- The Query$Other boundary is already correct in the reference; its
  two cells land unchanged in shape.
- Cross-file unicode-escape blindness (PLAN-353 §7) unchanged; 2a's
  mirror compile-error check is its principled closure.
- Budget note: the ArcVeto 1a delta measures ≈51 lines (GREEN_01's
  shape) against the issue's ~60 figure — a ceiling, not a target;
  every other §1 budget line matches the measured reference delta.
- LOST-VETO DIRECTION (synthesis finding, FIXED in-slice): the QCR
  escape decline drops a GENUINE qualified @Vetoed on an
  escape-bearing file — pre-slice the qualified veto held (the
  canonical filter had no root-shadow guard), so the lost veto + bean
  mint was a 1a-introduced false-DEFINITE regression, NOT an
  inherited residual (the synthesis corrected the first receipt's
  premise). Fix: fail-armed RAW fallbacks at both veto consumers
  (isArcVetoed, isArcVetoedProducerMethod) re-assert the qualified
  veto per their own "the qualified spelling always applies"
  contract; k44c is the discriminating cell (RED confirmed against
  the regression). Residual: the over-veto on an escape file whose
  root is genuinely shadowed — decline-direction; closure: #409.
- IGNORABLE-BLIND SHADOW LOOKUPS (pre-existing main asymmetry the new
  guards inherit): importedTypes/samePackageTypeCandidates/
  typeDeclarations compare RAW names, so an ignorable control inside
  a shadowing name (k198's no-collapse family, legal Java to javac)
  is invisible — a missed shadow. Decline-direction receipts added at
  JavacFrameworkQualifierFamilies:306, TextLayer07:64, the FIX_46
  javadoc, and QCR; closure #409/#417.
- SAME-PACKAGE ADMIT ON ESCAPE FILES (pre-existing, probe-verified
  and PINS CURRENT per the issue's own #409 pitfall rule): TL14's
  same-package arm admits on escape-bearing files although an escaped
  single-type import of the same name would shadow the namesake
  (JLS 6.4.1) — the blanket hoist the OCR HIGH asked for regressed
  the escape-hybrid matrix cells (legitimate same-package resolutions
  through escape-bearing candidate files, probed), so the arm stays
  ungated with the residual receipted at the site and pinned by the
  inverted twin cell; closure: #409.
- SILENT ESCAPE DECLINES: RepositoryLayer/TL09/TL14/TL21 return plain
  declines with no fact-level marker — visibility work receipted to
  #403. The WBR reason channel (unicode_escape_present) is the one
  visible decline; its pinning cells ride #419.
- Pre-existing comment narration on main (the reference tree's
  saga-compression targets) is OUT of scope here — no cosmetic churn;
  only ADDED lines are held to the detector.

## 7. Acceptance

Six gates EXIT 0; zero failures; no scan-global diagnostic added (the
escape declines ride per-file guards and the WBR reason channel, never
`scan.diagnostics()` — the ServiceLoaderDescriptorScanner.isUnique
blast radius stays nil); saga-detector zero unclassified src hits;
OCR ensemble union zero new actionable; ~2.1k LOC ceiling; every added
line grounded (this plan §2/§3 names the demand for each).
