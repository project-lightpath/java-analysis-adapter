# PLAN-425 — #409: the javac-first import-resolution consult (the DECLINE's proper closure)

Issue #425 (parent #354, the S2b re-cut of PR #397; grandparent #302 /
DD-001). Stack position per the issue's own scope line: rides S2b-0's
extraction layer (#417) and 2a's compiled-state verdict (#420). Current
main `3f49b034` (slice 1b, PR #449) carries BOTH consumption seams
already — `SourceMetadataScannerFileExtracts.importFacts` (the parse
facts, 1a-landed, coverage-guarded) and
`JavacSourceSymbolIndex.of(context).errorCodesFor(path)` (the per-file
compile verdict) — so the design below derives against main and states
the rebase contract for the stacked case (§9). Rev 2 folded the
round-1 review's twelve findings (site census, verdict-gate coverage,
the escaped-annotation probe, fixture-harness derivations, line
cites); rev 3 folds the round-2 findings (the per-deciding-file lane
derivation, the member-annotation probe's position-span key, the
retained units-set mechanics, the TL09 run-probe, the stub-package
specification, bookkeeping); rev 4 folds the round-3 findings (the
family-4 reach-closure rule, the ambiguity-abstention landing spot,
the FLIP-row sabotage runs, the null/NOPOSITION and
start-disagreement probe shapes, cross-reference and estimate
repairs); rev 5 folds the round-4 findings (the landing spot
re-pinned to the reach's requesting term `:200` — `:158` is
unreachable in the canonical lane — and the arm→view mapping
repaired).

## 1. Scope — the six consult families and their guards

The 1a/1b escape declines are interim by their own prose (the "BY
DESIGN, closure #409" assertion messages; the "DECLINE CORRECTION"
javadoc family; the "fail closed" receipts — the §5 probe-6 audit
anchored on those families, not on a `#409` javadoc marker, which
main's src carries zero of). This slice converts them into
resolutions: an escape-bearing file the mirror PROVABLY compiled clean
resolves through the javac-decoded view; the decline survives exactly
where the mirror cannot prove the file (§2's gate —
mirror-unavailable, null-facts, COMPILED_ERRORS, unseen-by-the-mirror,
null-scanner). The over-decline residual class shrinks to those lanes
(the issue's acceptance).

The consult sites (the issue's six families), with the guard each
rides today (line cites verified on `3f49b034`):**

| # | Family | Today's guard (view) | Consumers of the lifted answer |
|---|--------|----------------------|-------------------------------|
| 1 | `MintArbitration.wildcardSimpleNameAdmitted` tail (`MintArbitration:439`) | blanket `unicodeEscapePresent` | the marker wildcard admits (`@Inject`/`@Resource`/…), `wildcardResourceAdmitted` |
| 2 | TL12 producer admit (`SourceMetadataScannerTextLayer12:500` conjunct) | blanket | `FrameworkBeanScanning.isProducer` → producer registration; the runner fact |
| 3 | QCR root-shadow (`QualifiedCanonicalResolution:119-122`) | facts-gated `unicodeEscapeOutsideImports` | TL12's qualified contains arm, ASW's ladder arms (`:124/:238`), TL16's capture (NULL-scanner lane) |
| 4 | RepositoryLayer `@Query` family — EIGHT consult sites: `:158` (the identities' requesting term), `:200` (the reach's requesting term), `:218` (sibling), `:228` (super), `:300` (`queryAnnotated`'s requesting fail-close feeding the same-package arm), `:306` (the `queryAnnotated` sibling arm), `:330` (the `queryAnnotated` own requesting fail-close), `:447` (`inheritedQueryMemberType`'s super arm) — PLUS the raw `declaresQueryType` scan (`:284`), which is not a `unicodeEscape*` site but feeds the same admission and is blind to escaped `Query` member types | facts-gated requesting + blanket cross-file | `queryAnnotated` → delegation facts; `queryAdmissionEscapeDeclinedIdentities` |
| 5 | TL21/TL14/TL09 on-demand admits (`TextLayer21:64/:111/:148/:214`, `TextLayer14:165`, `TextLayer09:133/:143/:153`) | blanket | `resolveOwnerType`/`resolveReferenceType`/`resolveContractType` owner+reference resolution |
| 6 | The Universe ladder seam — the `:427-428` PROVEN gate AND the kind-consult abstention channel feeding `static_import_kind_unresolved` | facts-gated + kind consult | the WBR adjudication verdict, route binding/value lanes |

**Arm-parity lockstep (family 4's contract, the in-tree rule at
`SourceMetadataScannerRepositoryLayer:318-323` and
`MintArbitrationImportGuards:199-201`):** the admission's declines
(`:300/:306/:330`) and the abstention's reach (`:158/:200/:218/:228`)
lift TOGETHER or not at all — wiring one side alone either strands the
twins or mints a DEFINITE default backing over an unprovable surface.
The wiring lands GREEN-atomic across all eight sites + `:284`.

OUT OF SCOPE (receipted, each by the issue's own family list): the
route/media/condition/profile/qualifier decline consumers
(`FrameworkRouteScanning:179/:521`, `FrameworkRouteValues:448/:462/:
495/:542`, `FrameworkConditionProfileValues:90`,
`JavacFrameworkQualifierFamilies:235`, `ArcVetoScanning:121/:179`,
`FrameworkBeanScanning:436`'s @Primary probe) — declines/vetoes whose
consult is NOT in the six families; their cells keep the blanket
behavior (the standing 1a receipts). MirrorMemberExtraction is 3a's
(#422). The import captures' ignorable-character shapes ride #417's
matcher migration. No new scan-global diagnostic (a lifted decline
emits NOTHING; the resolution rides the sites' existing fact
channels).

## 2. The consult — `EscapeResolutionConsult` (NEW, one class)

Package-private, `com.projectlightpath.analysis.java`. Five blocks —
the gate plus four decoded predicates; every one traces to a twin, an
arming cell, or a probe (§4/§5).

```java
/** TRUE when the file's escape blindness is LIFTED. ALL conjuncts:
 *  scanner non-null; the mirror present (flag-on, of() non-empty);
 *  the index build did NOT fail (buildFailed() false — a failed build
 *  serves present-with-empty-maps and would read as "clean"); the
 *  file IS one of the mirror's compiled units (positive membership,
 *  NOT errorCodesFor-emptiness — an unseen file also reads empty,
 *  JavacSourceSymbolIndex:216-222 getOrDefault); the unit compiled
 *  CLEAN (errorCodesFor(file) empty); the parse facts authoritative
 *  (importFacts non-null — the coverage-guarded parse, an index
 *  INDEPENDENT of the mirror). */
static boolean blindnessLifted(scanner, SourceFile file)

/** The file's DECODED type declarations (mirror typesIn(path)):
 *  top-level and nested, simple names; LOCAL/ANONYMOUS entries are
 *  EXCLUDED (they are present in typesIn but are not in scope at
 *  headers/member positions — an over-veto class; the nestingKind
 *  filter mirrors JavacSourceSymbolIndex:783-793's own). Empty on any
 *  unlifted file. */
static List<String> decodedTypeNamesIn(scanner, SourceFile file)

/** One decoded namesake probe: TRUE when the mirror declares a type
 *  named simpleName in the file — same-CU/enclosing-chain scope when
 *  ownerTypeName is given (binaryName $-nesting), any scope when
 *  null; local/anonymous excluded. */
static boolean decodedFileDeclaresTypeNamed(scanner, SourceFile file,
    String ownerTypeName, String simpleName)

/** The decoded SAME-PACKAGE namesake probe: mirror-declared types
 *  named simpleName in the file's package, other files, top level
 *  (the raw samePackageTypeCandidates arm's decoded input; read-only
 *  over type(canonicalOrBinaryName)/typesIn — no JSSI edits). */
static boolean decodedSamePackageNamesake(scanner, SourceFile file,
    String simpleName)

/** The decoded MEMBER-ANNOTATION probe (family 4 only): the mirror's
 *  rendered annotations (MemberInfo.annotations,
 *  JavacSourceSymbolIndex:897) for the file's members — closes the
 *  escaped-ANNOTATION fabrication path (an escape-spelled `@Que\u0079`
 *  is invisible to every raw occurrence probe and the 1b javadoc
 *  receipts it as probed-DEFINITE-mint,
 *  SourceMetadataScannerRepositoryLayer:139-146): the mirror's
 *  AnnotationInfo canonical name answers WHICH annotation binds (the
 *  Spring one ⇒ the admit; a local shadow ⇒ the proven-shadow
 *  decline; none ⇒ the plain path). MATCHING KEY: the raw method's
 *  declaration start must fall inside the mirror MemberInfo's
 *  MemberPosition span (name is a pre-filter, never the answer —
 *  `members(typeName, memberName)` returns every same-named member,
 *  JavacSourceSymbolIndex:158-168, and an overload pair or a
 *  same-named member in another file type would fabricate in BOTH
 *  directions); NO unambiguous match ⇒ decline (never admit on a
 *  name-keyed guess) — the ABSTENTION is the decline vehicle: an
 *  ambiguous match keeps the reach's requesting term raw-open
 *  (§3.4), so the unprovable surface abstains. */
static List<String> decodedMemberAnnotationNames(scanner,
    SourceFile file, String memberName, long declarationStart)
```

- **The verdict gate** is the #420 `CompiledState` seam consumed in its
  main-tree form, HARDENED per the review: `buildFailed()` +
  positive units-membership + `errorCodesFor` empty (the three
  together = COMPILED_CLEAN; any weaker reading lifts on
  unseen/failed lanes and mints false DEFINITEs — the primary bug
  class). Positive units-membership needs ONE edit to
  JavacSourceSymbolIndex: a RETAINED `Set<Path>` of compiled-unit
  paths (a field + constructor + population change — `Inputs` is
  build()-local, `JavacSourceSymbolIndex:388-501`, and the built
  index retains no units today; populated in `compile()`, with
  `failed()` yielding the empty set, a belt beside the `buildFailed()`
  conjunct) exposing `compiledUnit(Path)`. If #420 lands first, the gate re-points to
  `mirrorCompiledStateOf`/`CompiledState.COMPILED_CLEAN` mechanically
  (§9). The flag-off lane (`flpath.java.symbolindex=false`) keeps
  every decline — 2b's (#421) flag-off parity contract, NOT this
  slice's cells.
- **Memoization**: the gate and the decoded views ride the
  `MintArbitrationImportGuards.fileScoped` memo pattern (per
  (scanner, file, conjunct)) — `typesIn`/`errorCodesFor`/units are
  map lookups after the one build.
- **No decoder**: no textual JLS 3.3 decode of the source (the
  escape-formed-comment reintroduction class, `MintArbitration`'s own
  javadoc receipt). javac's own views — parse facts (imports) and
  compiled elements (declarations, member annotations) — are the
  consult's only inputs. Parser-selection ruling honored: no new
  regex for Java syntax.

## 3. Production wiring (per family; ~250 lines with javadoc)

Each site's decline becomes `blindnessLifted ? decodedArms :
decline`. The decoded arms answer the SAME shadow/admission questions
the site's raw arms answer, consulted only on the escape-bearing
provably-clean lane (the common escape-free lane is byte-identical —
the memoized guard short-circuits first).

1. **MintArbitration:439** — the tail keeps its position; the
   escape-bearing branch consults `blindnessLifted` + the decoded
   same-CU/enclosing-chain member namesake and the decoded
   same-package sibling namesake; a decoded shadow vetoes (the arms'
   own semantics), no decoded shadow admits. The facts-first import
   arms above the tail already resolve escaped imports — unchanged.
   The occurrence short-circuit's miss-direction (an escape-spelled
   marker never reaches the tail) is unchanged — miss, never a
   fabrication.
2. **TL12:500** — identical shape scoped to the producer simple-name
   admit: lifted + no decoded `Produces` namesake (declarations) ⇒
   the admit proceeds; the explicit-import arm stays ungated (m2b's
   contract, unchanged). NO member-annotation probe here: an
   escape-spelled `@Produces` occurrence is a MISS (decline-direction,
   the 1b receipts and `escapeDeclinedProducerType…`'s own title),
   and the facts-first `explicitOther` arm
   (`SourceMetadataScannerTextLayer05:90-114`) already covers the
   explicit-import surface — the probe is family 4's (where the
   default-backing DEFINITE is the real fabrication); this exclusion
   is receipted, not silent.
3. **QCR:119** — the facts-gated decline's outside-import branch
   gains the consult: lifted + no decoded root-shadow (decoded
   same-CU member/top-level, decoded same-package) ⇒ NOT shadowed.
   The NULL-scanner lane keeps the decline (mirror-unavailable by
   construction — the TL16 capture's own null-wrapper residual,
   receipted in-tree).
4. **RepositoryLayer — ALL EIGHT sites + `declaresQueryType` lift
   TOGETHER** (the arm-parity lockstep, §1). CLOSURE RULE (the
   family's load-bearing semantic): a LIFTED deciding file CLOSES its
   reach term OUTRIGHT — the reach terms (`:200` requesting, `:218`
   sibling, `:228` super) consult the GATE ONLY, never the decoded
   DECLARATION views (the probe's matchability is the landing
   spot's own condition below);
   the abstention (`:158` identities) never fires over a lifted,
   PROBE-MATCHED file; the decoded answers live ONLY in the
   admission's arms (`:300`'s and `:306`'s same-package arms consult
   `decodedSamePackageNamesake`; `:330`'s own-requesting fail-close
   consults the same-file declaration view; `:447` consults
   `decodedFileDeclaresTypeNamed` scoped by the extended interface's
   binary name; `:284`'s raw `Query`-member-type scan gains the
   decoded same-file/super-file arms; plus the decoded
   member-annotation probe) — whose
   declines then flow through the escape-free path's own downstream
   (reach closed at `:154` ⇒ identities empty ⇒ DEFINITE). Mixed lanes
   stay correct: an UNLIFTED escaped sibling keeps `:218`
   raw-declined and the abstention survives. THE AMBIGUITY LANDING
   SPOT (the probe's decline vehicle — `:158` sits BEHIND the reach
   gate at `:154` and is unreachable in the canonical lane, so the
   landing spot must be the REACH ITSELF): the requesting term
   `:200` closes on lift ONLY when the member-annotation probe
   unambiguously resolves the file's Query-shaped surfaces; when it
   cannot (overload collisions, synthetic members with null
   MemberPosition, NOPOSITION `-1` offsets, raw-start-outside-span),
   `:200` KEEPS ITS RAW DECLINE OPEN — ambiguity = unprovable
   surface = the abstention fires through `:158`, never a DEFINITE
   default backing over an escape-spelled `@Query` (the `:139-146`
   probed shape; the file-level over-abstention is the safe
   direction, matching the identities javadoc's own "every declared
   row abstains" semantics). A decoded
   `Query` namesake at any admission arm ⇒ the admission declines as
   a PROVEN namesake shadow (the visible-namesake path's own
   downstream: DEFINITE SimpleJpaRepository backing, no escape
   marker); no decoded namesake AND the probe binds the Spring
   `@Query` (or binds none) ⇒ the wildcard admits (or the plain
   path) — the escaped-annotation shape resolves through the mirror's
   rendered annotation names, never a raw occurrence probe.
5. **TL21/TL14/TL09** — the on-demand admits' declines gain the
   consult on the same shape as (1), scoped per lane; the UNGATED
   arms stay ungated (the escape-hybrid matrix receipts,
   `TextLayer14:140-156`'s probed contract). TL09's `java.lang`
   known-shape arms (`:133-163`) admit with NO import consult —
   safe under the lift only because the upstream facts-first import
   arms answer first (probe 10's run-receipt); the wiring touches
   only its escape-guard sites.
6. **WBR seam — BOTH channels**: the `:427-428` PROVEN gate's
   escape-bearing branch gains the decoded namesake arms (the gate
   exists because "the namesake-precedence consults minting this
   PROVEN read the raw view", `WildcardBindingResolution:420-424` —
   lifting it without decoded namesake probes mints PROVEN over
   escaped same-CU namesakes: `chain.namesake()` and
   `namesakeOrArmVerdict()`'s namesake inputs gain the decoded
   same-CU/same-package probes on the lifted lane); the kind consult
   resolves the escaped STATIC import's kind through the decoded
   ImportFact on a lifted file (the fact carries the decoded
   qualified name; the holder/member resolution is the existing
   facts-first consult) — `static_import_kind_unresolved` fires only
   on the degradation lanes and genuinely-unresolvable holders.

**Javadoc debt (stale-prose audit, §5 probe 6):** the prose families
that pin the interim declines — the "BY DESIGN" assertion messages,
the "DECLINE CORRECTION" paragraph (`MintArbitration:320-341`), the
"fail closed" receipts at the six families, the "threading-family
residual" notes (`TextLayer14:169-173`), and the four test
assertion-message `#409` pointers — update to name the consult and
the surviving degradation lanes. The
`unicodeEscapePresent`/`unicodeEscapeOutsideImports` javadocs keep
their territory semantics (the guards are unchanged — the consult
sits beside them).

## 4. Cells — the seven twins, the arming cells, the parent matrix

### 4.0 Fixture-harness derivations (the review's finding 4 — binds §4.1/§4.3)

The SDLT harness writes every fixture as `demo/Source<N>.java` while
declaring `public interface AccountRepository` (a JLS 7.6 file-name
error) against an EMPTY dependency classpath
(`dependencyClasspathRequired(false)`; `SDLT:1147/:1150/:1266`) — its
REQUESTING files are COMPILED_ERRORS by construction and can never be
mirror-CLEAN. Same for `JavaAnalysisAdapterTest:638`'s fixture
(unresolvable Spring imports). **The lane derives per DECIDING file**
(the file whose escape/compile state arms the guard), never per
harness: a package-private, self-contained SIBLING source
(`demo/Source0.java` with no public type, no imports) compiles CLEAN
and its facts are non-null (the in-memory parse of self-contained
source succeeds) — so a cell whose decline rides the SIBLING arms
(`:218`/`:306`) is a clean-lane cell even in the SDLT harness, while
a cell whose decline rides the REQUESTING file's own escape is an
errors-lane cell. CONSEQUENCE, made explicit:
- Cells whose deciding file is errors-lane (SDLT rows 3/4 below — the
  requesting file itself; the super-file `public interface
  BaseRepository` in a mismatched file name; JAAT:638) pin the
  COMPILED_ERRORS degradation lane — their declines SURVIVE; UNCHANGED,
  with a one-line lane receipt.
- Cells whose deciding file is clean-lane (SDLT rows 5/8 below — the
  siblings) FLIP: the decoded arms resolve them.
- Every NEW clean-lane cell (the twins and arming cells for those
  families) carries a SANCTIONED fixture delta: correctly-named
  fixture files (`demo/AccountRepository.java` et al.) plus resolvable
  supertypes/annotations — in-scan stub sources carrying a `Query`
  annotation type INSIDE `org.springframework.data.jpa.repository`
  (so `import org.springframework.data.jpa.repository.*` genuinely
  supplies it and the escaped namesake shadow is javac-real —
  otherwise the delegation declines on no-supply, a different ground,
  and the twin pins the wrong thing) or a classpath dependency per
  the `SDLT:371` classpath-dependency pattern — and the §5 probe-3
  premise line (`errorCodesFor` clean, asserted).

### 4.1 The seven twins (NEW cells; fixtures derived from their 1b parents')

| # | Home | Twin (name) | Fixture delta from parent | Resolved assertion (the flip) |
|---|------|-------------|---------------------------|-------------------------------|
| 1 | DeclaredCandidateLiteralDollarTest | `escapeShadowedBareProxyOnDemandOwnerResolutionResolves` | NONE (the DCLD harness writes real files; the parent's own premise asserts CLEAN, `DCLD:216-219`) | `resolveOwnerType("Proxy")` → `Optional.of("com.acme.Proxy")` (the escaped import's own binding — the parent's own disarmed-guard receipt names it) |
| 2 | DeclaredCandidateLiteralDollarTest | `escapeShadowedOnDemandReferenceResolutionResolves` | NONE (benign-escape arm; parent premise CLEAN, `DCLD:297-301`) | `resolveReferenceType("Proxy")` → `Optional.of("lib.Proxy")` (the wildcard supply resumes); the folded-precedence second arm keeps its assertion unchanged |
| 3 | SpringDataDelegationLadderTest | `escapedSameCompilationUnitQueryTypeResolvesLikeTheVisibleNamesake` | §4.0 delta (renamed files + stubs) | the visible-namesake parent's (`SDLT:764`) observable: DEFINITE certainty (that parent asserts certainty only, `:776-778`); the escape marker ABSENT; contingency (iii) governs the exact arm set |
| 4 | SpringDataDelegationLadderTest | `escapedInheritedQueryMemberTypeResolvesLikeTheVisibleNamesake` | §4.0 delta | the visible inherited-namesake parent's observable: DEFINITE; no escape marker |
| 5 | SpringDataDelegationLadderTest | `escapedSamePackageQueryTypeResolvesLikeTheVisibleNamesake` | §4.0 delta | the visible same-package parent's observable (DEFINITE, the `SimpleJpaRepository#findAll` callee arm at `:736-738`); no escape marker |
| 6 | WildcardBindingSkeletonTest | `escapedStaticImportResolvesAtTheSeam` | the holder becomes a LEGAL static-member supplier (`com.other.Holder` declaring a static `Path` type) AND the parent's `import jakarta.ws.rs.Path;` single-type import is DROPPED — beside a resolved single-static import of the same simple name it is a JLS 7.5.1/7.5.3 compile error, and the twin must be CLEAN (the wildcard stays, so the static-vs-on-demand competition the seam adjudicates stays live) | the seam returns a BINDING verdict (the static import's PROVEN shadow per JLS 6.4.1), no `static_import_kind_unresolved`; BOTH visibility channels re-derived at the probe (the PLAN-419 cell-6 contingency pattern) |
| 7 | WsQualifiedAnnotationNameTest | `qualifiedCanonicalConsultResolvesEscapeBearingFilesUnderTheMirror` | the parent's benign-escape fixture + a SCANNER-bearing surface (the null-scanner predicate arm keeps the decline — receipted) | `qualifiedCanonicalRootShadows(scanner, file, …)` → FALSE (not shadowed); the null-scanner lane's retention pinned as the residual-class control |

Pre-registered contingencies (probes decide, never inspection): (i) a
twin whose post-wiring probe shows a MINT over a CU javac rejects is a
fabricated-DEFINITE defect and becomes an explicit GREEN production
item; (ii) a twin whose observed channel differs re-derives against
the OBSERVED channel, never an unsanctioned production change; (iii)
twins 3-5's downstream assertions re-derive against the
visible-namesake parents' ACTUAL assertions at implementation time
(read before writing the twin — the parents differ in which arms they
carry).

### 4.2 The arming cells (families 1/2/5's discrimination — NEW)

The seven twins cover families 3-6. Families 1 (MintArbitration), 2
(TL12), 5 (TL09) get one arming cell each (the b3/m2c shapes PLAN-419
§8 deferred; their main-tree derivability is 1b's own receipt): a
benign-escape + wildcard-admit fixture asserting the RESUMED admit
plus the escape-free control direction. The TL12 cell carries §4.0's
fixture delta (JAAT's `escapeDeclinedProducerType…` fixture is
errors-lane). Homes: MintArbitration's cell in
`FrameworkEntrypointFactsTest` (the k-cell home; NOTE the file hosts
no 1b decline neighbors — the out-of-scope ArcVeto escape cells at
`:9148/:25066` are a different family; the arming cell is family 1's
FIRST escape-lane cell there); TL12's in `JavaAnalysisAdapterTest`;
TL09's in `DeclaredCandidateLiteralDollarTest`. Names:
`benignEscapeWildcardInjectAdmitsUnderTheMirror`,
`benignEscapeWildcardProducerAdmitsUnderTheMirror`,
`benignEscapeOnDemandOwnerAdmitsUnderTheMirror`.

### 4.3 The parent matrix (EXISTING cells — post-wiring disposition)

| Cell (today) | Site | Post-wiring disposition |
|---|---|---|
| `escapeShadowedBareProxyOnDemandOwnerResolutionDeclines` (`DCLD:198`) | TL21:148 | FLIPS (DCLD fixtures are clean) — assertion to row 1's resolution; the RED run confirms |
| `escapeShadowedOnDemandReferenceResolutionDeclines` (`DCLD:279`) | TL14:165 | FLIPS — row 2's resolution |
| `escapedSameCompilationUnitQueryTypeDeclinesTheWildcardImport` (`SDLT:1001`) | RepoLayer | UNCHANGED — the deciding file is the REQUESTING file itself (errors-lane per §4.0: mismatched file name + empty classpath); the decline survives the gate; one-line lane receipt added |
| `escapedInheritedQueryMemberTypeDeclinesTheWildcardImport` (`SDLT:1044`) | RepoLayer | UNCHANGED — the deciding file is the SUPER-file (`public interface BaseRepository` in a mismatched file name ⇒ errors-lane); same §4.0 receipt |
| `escapedSamePackageQueryTypeDeclinesTheWildcardImport` (`SDLT:1099`) | RepoLayer | FLIPS — the DECIDING file is the sibling (`class SiblingHolder` + the escaped `@interface Query`, both package-private, self-contained ⇒ CLEAN, facts non-null): `:218`/`:306` lift, `decodedSamePackageNamesake` proves `demo.Query` ⇒ DEFINITE SimpleJpaRepository, no escape marker (the `:720` parent's full observable); probe 3 pins the sibling's premises |
| `escapedStaticImportBesideSingleTypeDeclinesAtTheSeam` (`WBS:1913`) | WBR | UNCHANGED — the fixture is COMPILED_ERRORS by its own asserted premise (`:1926-1930`); receipt in place |
| `qualifiedCanonicalConsultDeclinesEscapeBearingFiles` (`WQANT:1962`) | QCR | UNCHANGED — both arms ride the NULL-scanner lane; receipt updated to name the lane |
| `escapeDeclinedQueryAbstainsInsteadOfDefiniteCrudBacking` (`SDLT:788`) | RepoLayer sibling arm | FLIPS — the deciding sibling (`class Sibling { int \u0061ux = 1; }`) is CLEAN and escape-bearing, the requesting file is escape-free (its errors-lane state never consulted): the reach closes (`:218` lifted, no decoded namesake) and the admission passes (`:306` lifted) ⇒ the query delegation fact (AbstractStringBasedJpaQuery, DEFINITE — the harness demonstrably mints these callees on errors-lane files today, `SDLT:1214`); probe 3 pins the sibling's premises |
| `escapeDeclinedParentFailsOwnerLookupClosed` (`DCLD:427`) | TL21 | probe at RED (DCLD harness; clean-lane flip expected) — re-derive per contingency (ii) |
| `escapeDeclinedProducerTypeMissesTheRunnerFact` (`JAAT:638`) | TL12 | UNCHANGED — §4.0 errors-lane receipt (its clean-lane twin is §4.2's TL12 arming cell) |
| `escapeSpelledMemberNamesakeBesideProvenImportDeclines` (`WBS:232`) | Universe ladder | UNCHANGED — the cell's own javadoc receipts the degradation lane ("the facts index yields null for it", `WBS:226-229`); the gate can never lift it |
| `escapeFilePrimitivesResolveBeforeTheDecline` (`DCLD:49`) | ordering pin | probe at RED — expected UNCHANGED |
| `escapeShadowedSamePackageReferenceResolutionAdmitsCurrentBehavior` (`DCLD:376`) | TL14 ungated arm | UNCHANGED behavior; javadoc re-derived (the "resolution twin" prose names the consult) |
| `escapedEnclosingDeeperHierarchyAbstains` (`WSCE:5711`) | extends/hierarchy lane | probe at RED — outside the six families; expected UNCHANGED, receipted |
| `escapedDeeperHierarchyClauseStillAbstains` (`PIBM:197`), `escapedBackEdgeIsStillCyclic` (`PIBM:232`) | PermitsAstIndex lanes | probe at RED — outside the six families; expected UNCHANGED |
| `escapedStarSentinelAbstainsViaTheMarker` (`WBS:1107`), `escapeOutsideStarStillNeverShadows` (`WBS:1125`) | sentinel/star lanes | probe at RED — the star-sentinel lanes; expected UNCHANGED (sentinel = the parse-error channel, orthogonal to the gate); any flip is contingency (ii) |

The k368/k369/k370 (escaped keyword/body imports) and b3/k432 mixed
staging cells: escaped-keyword fixtures are COMPILED_ERRORS (javac
rejects, PLAN-403's probe receipts) — UNCHANGED; the b3/k432 twins
ride #420's post-2a staging (PLAN-419 §8). The FULL matrix re-derives
against the actual stack head at implementation time (§9).

## 5. Probes (empirical, none by inspection)

1. **The twin/arming RED run at HEAD**: every §4.1/§4.2 cell run
   pre-wiring, failures quoted (the resolution absent today = the
   RED); the §4.3 parents run pre-wiring as the baseline.
2. **Sabotage matrix**: one stash-run per twin/arming cell with the
   consult disarmed (`blindnessLifted` ⇒ false) — the cell fails back
   to the decline; the §4.3 FLIP rows (`SDLT:1099`/`:788`) JOIN the
   stash-run list (they share no fixture with any twin, so the
   disarmed-consult run is the only proof the consult carries their
   flips); the retained-decline receipts (§4.3's UNCHANGED rows)
   sabotaged on their named lanes (errors premise, null-scanner,
   null-facts).
3. **Compile-health premises**: one `errorCodesFor` line per twin and
   per retained decline (clean / errors respectively) — the 1b cells'
   own pattern; §4.0's delta verified here (the renamed/stubbed
   fixtures assert CLEAN before any resolved assertion runs); the
   FLIP rows' DECIDING files (the clean siblings) get their own
   facts-non-null + mirror-clean premise lines.
4. **Arming probes both directions** for families 1/2/5's wirings
   (1b's probe-5 pattern: conjunct present/absent, quoted).
5. **Sibling sweep**: every `unicodeEscape*` consult site on the head
   re-enumerated with its post-wiring view (extends PLAN-419 §5
   probe 6's sweep with the consult column) — including the
   `declaresQueryType:284` non-guard site; the out-of-scope decline
   consumers re-verified unchanged.
6. **Stale-prose audit**: the §3 prose families grep-verified against
   the landed behavior (the four `#409` assertion messages, the
   "DECLINE CORRECTION" paragraph, the "fail closed"/"threading-
   family" notes).
7. **Decline-consequence census** (Tier 2 trigger): the lifted sites'
   consumer set enumerated (§1's right column) with each consumer's
   post-lift verdict receipted; a consumer whose default under the
   lifted input is not a resolution the site already emits is a
   finding.
8. **Verdict-gate lanes**: the FAILED-index lane
   (`buildFailed` ⇒ never lifted — probed with a deliberately-broken
   context per the `AdvisoryTypeLookup:72-73` precedent), the
   UNSEEN-file lane (a scannable file outside the mirror's units —
   `module-info.java` is excluded from units,
   `JavacSourceSymbolIndex:454` — probed), the null-facts lane, the
   null-scanner lane: each keeps every decline, quoted.
9. **Boundary probes on the decoded predicates**: empty and
   single-char simple names; `$`-nested binary scoping
   (ownerTypeName matching); LOCAL/ANONYMOUS exclusion (a local-class
   namesake must NOT veto — the over-veto class) AND the
   members-of-locals shape (a member type OF a local class carries
   `NestingKind.MEMBER` and survives the filter — over-veto,
   decline-direction; probed and receipted in §8); prefix/suffix
   overlap (`QueryX`/`XQuery` never match); the escaped-annotation
   shape (a member whose annotation is escape-spelled — the decoded
   member-annotation probe answers, quoted both directions) AND the
   OVERLOAD-COLLISION shape (two same-named members with different
   annotations — the position-span key must disambiguate or decline,
   never the name-keyed guess) AND the null/NOPOSITION shapes (a
   synthetic member's null MemberPosition,
   `JavacMemberDiagnostics:33-35`; NOPOSITION end offsets of `-1`,
   `JavacSourceSymbolIndex:1309-1316` — both take the
   ambiguity-decline path) AND the raw-vs-mirror start-disagreement
   shape (a placement where the raw `MethodInfo.start()` falls
   outside the javac member span — containment, never equality, is
   the key; the boundary probed).
10. **TL09's known-shape arms — RUN, never inspection**: an escaped
    single-type import of a java.lang simple name on a clean file,
    with `resolveReferenceType` asserted against the import's
    binding (the upstream facts-first import arms must answer first —
    the probe quotes the observed binding; scope: TL09's `:133-163`
    no-import-consult arms). If the probe shows the known-shape arm
    answering over an escape-bearing clean file, the shape becomes an
    arming-cell direction, never a silent pass.
11. **Parallel-suite receipt**: the consult adds NO system-property
    mutation (2b owns the flag-off cells); adapter-test green under
    the JUnit-parallel pool is the receipt.
12. **saga-detector**: zero src hits outside one-line pointers.

## 6. TDD commit plan

- **RED_01**: the ten new cells (seven twins + three arming), quoted
  failures at HEAD.
- **GREEN_01**: `EscapeResolutionConsult` + the six families' wiring
  (family 4 atomic across all eight sites + `:284`) + the §4.3
  sanctioned edits + the stale-prose rewrites.
- **REFACTOR_01** (R10 gate): Form A restructuring or Form B
  examined-and-cleared rows over the batch-grown methods; full suite
  green.
- **EVIDENCE_01**: six gates, the ensemble register
  (RESOLUTION-425.md), the trial measurement row (findings_new
  trend), probes 1-11 quoted.

## 7. Gates / acceptance

Six gates EXIT 0 (`make adapter-test`, `make java-lint` with
re-derived baseline, `make adapter-coverage` 85% floor, `make
java25-e2e`, `make supply-chain-scan`, `make license-inventory`); no
scan-global diagnostic added; saga-detector zero; OCR ensemble per the
corroboration-scoped exit (≥2/4 + every HIGH probe-verified;
monotonicity keyed on findings_new; 12-round cap); PR ~1.5k ceiling
(current estimate ~1.45k code+test, including the retained-units
field and the flipped-parent re-derivations). JDK 17.0.21.1+2
pinned; Maven 3.9.11.

## 8. Residuals (receipted, decline-direction)

- The degradation lanes keep every decline: mirror-unavailable
  (flag-off — 2b's parity cells), FAILED index, UNSEEN file,
  null-facts (coverage shortfall), COMPILED_ERRORS, and the
  NULL-scanner capture lanes (TL16's qualifier-family channel).
- Cross-file escape blindness OUTSIDE the mirror's declaration view
  (binary-only siblings, unresolved holders) — the pre-existing
  open-world family, unchanged.
- The route/media/condition/profile/qualifier decline consumers stay
  blanket (§1's out-of-scope receipt) — the follow-up candidate if the
  owner extends the consult family.
- The escaped-annotation fabrication path is CLOSED by the decoded
  member-annotation probe (§2/§3.4, position-span keyed; ambiguity ⇒
  the reach's requesting term stays raw-open ⇒ the abstention, never
  a mint) on lifted files and by the decline everywhere else — not a
  residual; the probe receipt is §5.9's.
- Member types OF local classes carry `NestingKind.MEMBER` and
  survive the decoded view's LOCAL/ANONYMOUS exclusion — over-veto
  (decline-direction, safe) that silently defeats the consult on that
  shape; probed (§5.9) and receipted here as a follow-up refinement
  candidate, never a fabrication path.
- The consult consumes the COMPILED_CLEAN verdict in its hardened
  main-tree form; #420's degradation channel re-plumbing is §9's
  rebase contract, not this slice's.

## 9. Stack contract + the shared-surface report (the coordinator's gate)

**RULING RECEIVED (owner, 2026-12-28):** "whatever is less costly to
maintain" ⇒ **PARALLEL — cut from main now.** Rationale: both
consumption seams exist on main, so the plan derives with zero
re-derivation; the sequence-behind path's only advantage (consuming
#420's `CompiledState` directly) costs more in total maintenance than
the one budgeted re-point it saves — sequence-behind strands this
slice behind ~3k LOC of unstarted review loops and forces a second
impact-matrix derivation, while parallel reaches the identical end
state with one mechanical gate re-point that #420's slice performs
under this plan's rebase contract. The parallel-vs-sequence stop
condition is lifted; implementation proceeds once the plan is
ratified and the adversarial loop exits clean.

Stack: the issue's own line — after the extraction slice (#417) and the compiled-state slice (#420)
(compiled-state verdict). Both consumption seams exist on main TODAY
(`importFacts`, `of/errorCodesFor/typesIn/buildFailed`), so the plan
derives against main and holds under either ruling:

- **SEQUENCE-BEHIND ruling** (#425 stacks on merged #417+#420): the
  verdict gate re-points to `CompiledState`/`mirrorCompiledStateOf`;
  the §4.3 impact matrix re-derives against the post-2a head (the
  b-family cells' expectations); NO other design change.
- **PARALLEL ruling** (cut from main now): the plan implements as
  written; #420 re-plumbs the gate mechanically later (the seam is
  one predicate).

**The exact file/module surface** (the report):

- NEW: `src/main/java/com/projectlightpath/analysis/java/EscapeResolutionConsult.java`
- REWIRED (escape-guard hunks only): `MintArbitration.java`,
  `MintArbitrationImportGuards.java` (memo reuse; the guards
  themselves unchanged), `QualifiedCanonicalResolution.java`,
  `SourceMetadataScannerTextLayer09.java`, `…TextLayer12.java`,
  `…TextLayer14.java`, `…TextLayer21.java`,
  `SourceMetadataScannerRepositoryLayer.java` (EIGHT sites +
  `declaresQueryType`, atomic),
  `WildcardBindingResolution.java` (the `:427` gate + the namesake
  arms) + the kind-consult channel in `WildcardBindingSuppliers.java`
  if the probe places it there.
- ONE reserved edit to `JavacSourceSymbolIndex.java`: a RETAINED
  `Set<Path>` of compiled-unit paths + the `compiledUnit(Path)`
  predicate (a field + constructor + population change — `Inputs` is
  build()-local and the built index retains no units today; populated
  in `compile()`, `failed()` yields the empty set; the
  failed-index/unseen-file lanes close on it — §5 probe 8). NO other
  JSSI edits.
- READ-ONLY seams: `SourceMetadataScannerFileExtracts.importFacts`,
  `PermitsAstIndex` (NO edits).
- TESTS: the four 1b homes + `JavaAnalysisAdapterTest` +
  `FrameworkEntrypointFactsTest` (the new cells' homes); the
  sanctioned §4.3 edits span `SpringDataDelegationLadderTest`,
  `DeclaredCandidateLiteralDollarTest`,
  `WsQualifiedAnnotationNameTest` (javadoc-only),
  `WildcardBindingSkeletonTest` (javadoc/probe-decided).
- DOCS: this plan + `docs/resolutions/RESOLUTION-425.md` (the loop
  register, EVIDENCE_01).

Overlap facts for the ruling: #417's migration scope
(`SourceMetadataScannerTextLayer06`, `MalformedImportScanning`,
`MintArbitration`/`Suppliers`/`ImportGuards` matcher retirement,
`WildcardBindingResolution`/`Suppliers` matcher arms) touches the SAME
FILES as this slice's rewiring — different hunks (it retires the
textual degradation matchers; #425 rewires the escape guards beside
them), but hunk-level merge interleaving is real. #420's
`CompiledState`/degradation channel owns the verdict surface #425
consumes. No worktree of #417 is touched by this slice.
