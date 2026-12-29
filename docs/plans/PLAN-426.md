# PLAN-426 — #412: the QCR tri-state consult + the five census consumers' veto policy

Issue #426 (absorbing the #412 owner-policy question), on merged slice 1b
(`3f49b034`, PR #449's merge). The issue's stack note ("10th, after #425")
is void at this position by the chartering brief: the tree is 1b, the five
census arms are on main (landed across 1a's retry rounds), and the design
depends on NO post-1b surface (`JavacSourceSymbolIndex.CompiledState`
absent from main, search at `3f49b034`). The frozen reference tree
`split-s2b @ 2232bdbe` is the fixture-shape specification; its QCR is
single-boolean — the tri-state is this slice's own design, derived from
the issue text and the #412 policy receipts.

## 1. Scope — derived against merged main (`3f49b034`)

**COVERED on main (no diff, one-line receipts):**

- **The @Query admission's unresolved-holder term** —
  `SourceMetadataScannerRepositoryLayer.queryAdmissionEscapeReach:211-214`
  consults `MintArbitration.staticImportRootUnresolved(file, "Query")`;
  the reach opens with NO escape anywhere, and the declined-spelling probe
  is class-agnostic. Cells:
  `SpringDataDelegationLadderTest.unresolvedStaticQueryHolderAbstainsNeverDefiniteDefault`
  (:1227) and `fieldOnlyStaticQueryImportKeepsTheAdmit` (:1196). KEEPERs.
- **The Arc veto sites' veto preservation** — both gates carry the
  fail-armed RAW fallbacks landed in 1a's FIX_03 (RESOLUTION-418:52):
  `ArcVetoScanning.vetoDeclinedByUnresolvedRoot:209-229` plus the escape
  arms at :121-125/:178-190. Twins:
  `FrameworkEntrypointFactsTest.unresolvedStaticRootVetoStillVetoes`
  (:13388) and `producerVetoReArmsOnUnresolvedStaticRoot` (:13471), both
  with PROVEN controls. KEEPERs. The veto sites do NOT consume the new
  verdict — the fallbacks stay the mechanism (PLAN-354 rev-4 finding 5:
  decline semantics are PER CONSULT SITE; the tri-state-core fork of the
  shared seam is REJECTED — the drift rule, stated once, governs every
  consumer below).
- **The k202d sentinel family** — FEFT:19113/:19167. KEEPERs.
- **The wildcard simple-admit family** — already carries the
  unresolved-holder veto through MintArbitration conjunct (e) :391-397
  (TL09:133/:143/:153, TL14:165, TL21:64/:111/:148/:214,
  MintArbitration:439, WildcardBindingResolution:427, TL12:500). No diff.
- **The escape-class census pins** — PR #449's seven cells and 1a's
  `escapeDeclined*` family. The tri-state and the new terms MUST keep
  every one green (probe 6).

**THE DELTA (this slice):**

1. The QCR consult's single boolean becomes a tri-state verdict
   (PROVEN_SHADOW / UNRESOLVED / NONE) — the issue's own ask ("the bot
   re-finds the single-boolean consult every round — the tri-state IS the
   fix"), with the escape decline riding as UNRESOLVED (the "identical
   inversion" clause).
2. The census arms that mint degraded facts on the unresolved-holder
   class gain the term their @Query sibling already carries — scoped to
   the lanes where the term is LIVE (§2.3's liveness receipts).

**THE WRAPPER REALITY (verified at HEAD; governs the whole slice):**
`canonicalSpringAnnotationOccurrences` (TL13:250-262) passes a NULL
scanner into `canonicalAnnotationOccurrences` — QCR's static-import arm
is structurally inert on that chain (receipted at TL13:235-243 and QCR's
javadoc :73-75). The chain's FILE-LOCAL arms still fire (the escape
decline drops the qualified occurrence there, so escape terms on these
lanes are LIVE), but the unresolved-holder class does NOT drop there.
Consequence per lane:

- **Spring mapping/media supplies** (`mappingPaths` TL18:89,
  `scanner.mediaValues`) ride the wrapper and would admit the qualified
  spelling — but every probed Spring route shape SELF-SUPPRESSES first
  (the scanner-backed annotation enumeration/presence consults drop the
  qualified mapping: both-qualified → no routes; qualified-class +
  simple-method → no routes — probed at GREEN_01): the wrapper's
  route-lane value channels are UNREACHABLE in fact shape. The residual
  is trace-level on the route lanes; its OBSERVABLE face is the
  condition/profile VALUES channels (below).
- **Spring condition/profile textual supply** also rides the wrapper and
  admits — the UNRESOLVED-class mint is fixed by this slice: the
  condition/profile term is supply-independent (it fires in `beanValues`
  BEFORE the supply consult, probing the raw block; §2.3). The supply's
  MISSED-SHADOW admit on the PROVEN shape (the wrapper cannot see the
  static-root shadow even when the holder resolves in scan) stays the
  wrapper residual — empirically receipted by the cells' PROVEN
  controls (§8 row 1).
- **Quarkus supplies** are scanner-backed (`surfaceDeclared` FRS:81-85,
  `surfaceOccurrenceArguments` FRV:94-96/FRS:319-325 → the ASW collectors
  → QCR with the live scanner) — the qualified spelling DROPS on the
  unresolved class; the arms' terms are LIVE there.

**The five consumers (the brief's census list) and their terms:**

| Census arm | Site(s) on main | Unresolved-class term |
|---|---|---|
| Query admission | RepositoryLayer:211 | COVERED (receipt above) |
| Route paths — method lane | `FrameworkRouteScanning.escapeDeclinedMethodPath:518-544` | ADDS — LIVE on Quarkus; Spring branch inert (§2.3 receipt) |
| Route paths — class lane | `FrameworkRouteScanning.classIsRouteable:177-185` | NO TERM — dead at the fact level on BOTH frameworks (§2.3 receipt) |
| Route media — method arm | `FrameworkRouteValues.methodMediaEscapeDeclined:485-508` | ADDS — LIVE on Quarkus; Spring branch inert (§2.3 receipt) |
| Route media — class arm | `FrameworkRouteValues.classMediaEscapeDeclined:429-468` | ADDS — LIVE on Quarkus; Spring branch inert (§2.3 receipt) |
| Route media — marker arm | `FrameworkRouteValues.escapeDeclinedMediaEvidence:532-549` | ADDS — Quarkus-only lane (Spring passes row=null); LIVE |
| Condition values | `FrameworkConditionProfileValues.beanValues:89-114` | ADDS — LIVE (supply-independent; both frameworks) |
| Profile values | same site (kind=profile) | ADDS — LIVE |

Out of scope by the brief's five, receipts §8: the qualifier seam
(`JavacFrameworkQualifierFamilies:224-239`, null-scanner), the bean-lane
`FrameworkBeanScanning.escapeDeclinedQualifiedPrimary:434-441` (probe
chain wrapper-admitted — an unresolved term there is dead code), and
`BoundedFrameworkModelSpringFacts` (the model-layer caps, a different
mechanism class). The TL16 tier-2 capture's null-scanner static-arm skip
stays the receipted wrapper residual (unchanged direction).

## 2. Production changes (GREEN)

### 2.1 The tri-state verdict at QCR

New nested enum (aligned with the sibling seam's
`WildcardBindingResolution.Verdict` naming):

```java
/** The root-shadow verdict: PROVEN_SHADOW (an arm proved the root binds
 *  an in-scope type), UNRESOLVED (a blindness class: the escape decline
 *  or a single-static UNRESOLVED holder — proof impossible either way),
 *  NONE (no arm fired — the qualified spelling is canonical). */
enum Verdict { PROVEN_SHADOW, UNRESOLVED, NONE }
```

`qualifiedCanonicalRootShadows` becomes
`qualifiedCanonicalRootShadowVerdict` returning `Verdict`:

- The escape decline (`unicodeEscapeOutsideImports`, :119-122) returns
  `UNRESOLVED` — the identical inversion riding the tri-state. Facts-gated
  view unchanged.
- The static-import arm consults MintArbitration's tri-state (§2.2): the
  PROVEN type-form member maps `PROVEN_SHADOW`; the UNRESOLVED holder
  maps `UNRESOLVED`; null (field form / vacuous) falls through. The
  value-lane malformed tolerance (sentinels excluded) is preserved — the
  entry is the existing `staticImportShadowsSimpleNameValueLane` fold's
  tri-state form, NEVER the binding lane's.
- Every proven arm returns `PROVEN_SHADOW`; no arm → `NONE`.

**The five call-site consumers keep the conservative decline for
UNRESOLVED** (the issue's producer-admission policy — behavior-identical
to today's `!shadows`; each site traced and verified):

- `SourceMetadataScannerTextLayer12:105` (canonical arm) and `:447`
  (producer contains arm): `verdict(...) == Verdict.NONE` keeps the
  occurrence.
- `AnnotationSurfaceWildcard:124` and `:238` (both value collectors):
  same mapping.
- `SourceMetadataScannerTextLayer16:413` (tier-2 capture):
  `file == null || verdict(...) == Verdict.NONE`.

The QCR javadoc's veto-consumer paragraph is re-worded with PRECISE
claims (lens 5): the verdict distinguishes BLINDNESS (`UNRESOLVED` — the
escape decline and the unresolved single-static holder collapse into ONE
verdict) from `PROVEN_SHADOW`; the veto sites' fallbacks cover both
blindness sources and stay the veto-preserving mechanism (the drift rule,
§1).

**Stale-reference audit (enumerated, GREEN-carried):** the rename orphans
`{@link ...#qualifiedCanonicalRootShadows}` at TL12:372 and TL16:396; the
MintArbitration javadoc family states the boolean contract at
`staticImportShadowsSimpleNameValueLane` (:506-533),
`staticImportRootUnresolved` (:540-555), and `staticImportTriState`
(:586-598) — all updated to the tri-state entry's wording. The arms'
decline paragraphs (§2.3) gain the unresolved-class sentence. The
WsQANT cell NAME at :70 is a behavior-pinning name, kept as-is (no
existing-test edit beyond the sanctioned :1970-1974 adaptation).

### 2.2 The shared root-unresolved fold (REUSE; ArcVeto delegates)

New package-private helper beside `staticImportRootUnresolved`
(`MintArbitration`) — the per-canonical-set fold the veto fallback
(:222-227) hand-inlines today; the @Query reach (:211) is the same
consult family's SINGLE-NAME precedent (it probes the member name
"Query" guarding the BARE spelling, never a canonical set — it does NOT
delegate and stays COVERED no-diff):

```java
static boolean canonicalSetRootUnresolved(
    SourceMetadataScanner scanner,
    SourceMetadataScannerState.SourceFile file,
    Set<String> canonicalNames) {
  for (String canonical : canonicalNames) {
    int dot = canonical.indexOf('.');
    if (dot <= 0) {
      continue; // boundary: no-dot entries are never qualified spellings
    }
    if (staticImportRootUnresolved(scanner, file, canonical.substring(0, dot))) {
      return true;
    }
  }
  return false;
}
```

- `ArcVetoScanning.vetoDeclinedByUnresolvedRoot`'s fold body DELEGATES to
  it (behavior-identical REUSE; both veto canonical families are dotted
  FQNs, so the `dot <= 0` guard is behavior-identical; the block probe
  and family-scoping stay at the call site). The guard is probed (§5
  probe 3): the existing fold assumed dotted FQNs; the widened caller
  set makes the boundary explicit rather than exceptional.
- **CR1 AMENDMENT (PR #458, comment 5088653093)**: the fold above is
  the ANY-ROOT shape; the route/condition gates consume its successor
  `occurrenceRootUnresolved(scanner, file, block, name, canonicalNames)`
  — the per-root occurrence tie (group FQNs by root; per group:
  unresolved root AND an occurrence of that root's FQNs; a javax
  blindness never declines a jakarta-only block). The veto fallback
  keeps the any-root fold (both its sets are SINGLE-FQN — trivially
  root-matched). The FCPV trigger ties per DECLINED ROW's own set.
- The MintArbitration tri-state entry for QCR is the EXPOSURE of the
  existing private `staticImportTriState` fold (:599-636, sentinels
  excluded at :610) as a package-private `Boolean`-returning entry — one
  mechanism, two projections, no copy (the drift rule). The binding-lane
  `staticImportShadows` keeps its sentinel conjunct untouched.

### 2.3 The census arms' unresolved-class terms (liveness-receipted)

Each LIVE arm's existing escape trigger gains the per-root occurrence
tie — `MintArbitration.occurrenceRootUnresolved(scanner, file, <the
arm's block view>, <the arm's probe name>, <the arm's canonical set>)`
(the @Query reach's established pattern at RepositoryLayer:211, made
root-matched per the CR1 amendment) — per-arm canonical set, per-arm
escape view
PRESERVED (the blanket-vs-facts-gated views are receipted per arm; the
term never narrows them). The arms do NOT consume the verdict: QCR's
escape view is facts-gated while several arms deliberately run the
BLANKET view (the receipted threading-family over-decline) — consuming
the verdict would narrow those pinned triggers; the terms consult the
fold directly, the same mechanism class as their @Query sibling and the
ArcVeto fallbacks (the drift rule).

- **Route method lane** (`escapeDeclinedMethodPath`): the term joins the
  escape guard after the `methodPaths.isEmpty()` early-return, canonical
  set = the arm's own (Quarkus: `canonicalSet(row)`; Spring:
  `canonicalSpringAnnotationTypes(probeName)`). Quarkus LIVE — the
  scanner-backed supply drops the qualified method mapping, the degraded
  class-prefix-only route mints at HEAD (cell 1's RED). Spring INERT —
  probed: every Spring route shape self-suppresses on the unresolved
  class (the scanner-backed annotation enumeration drops the qualified
  mapping; both-qualified and qualified-class shapes mint nothing), so
  no Spring shape reaches the term with a live consequence — kept for
  the shared predicate's shape with this probed receipt.
- **Route class lane** (`classIsRouteable:177-185`): NO TERM — dead at
  the fact level on BOTH frameworks, for different reasons:
  - Spring: probed at GREEN_01 — the unresolved-class shapes mint
    nothing (both-qualified and qualified-class + simple-method shapes
    both self-suppress through the scanner-backed consults upstream of
    this gate); the escape-free qualified-class shape keeps its routes,
    so the escape arm stays LIVE (the wrapper's file-local escape
    decline).
  - Quarkus: the scanner-backed supplies DROP the qualified class mapping
    → `quarkusClassPath=false` → `methodPathsAllowed`'s tail (:491,
    `framework != QUARKUS || request.quarkusClassPath()`) disallows
    every method route — the class-lane blindness self-suppresses with
    no term (all sub-shapes traced: gate-present :157-159, mixed supply,
    both-qualified — none mints wrongly; the escape class-path cell
    WBS:449 pins suppression through exactly this :491 mechanism).
  Adding the term would be unreachable dead code (line-level economy).
- **Media arms** (`classMediaEscapeDeclined` both branches,
  `methodMediaEscapeDeclined`, `escapeDeclinedMediaEvidence`): the term
  joins each escape conjunct with the arm's own canonical set (Quarkus:
  `canonicalSet(classRow/methodRow/row)`; Spring:
  `canonicalSpringAnnotationTypes(...)`). Quarkus LIVE (scanner-backed
  supplies, FRV:278-302); the marker arm is Quarkus-only (Spring passes
  row=null). Spring branches INERT — probed: the Spring route lanes
  self-suppress on the unresolved class upstream of the media arms (no
  route is ever built for a Spring unresolved shape), so the arms never
  see a live Spring shape — the term keeps the shared shape with this
  probed receipt.
- **Condition/profile** (`beanValues:89-92`): the file-level trigger
  becomes `(unicodeEscapePresent(scanner, site.file()) ||
  declinedRows.stream().anyMatch(row -> occurrenceRootUnresolved(
  scanner, site.file(), site.block(), row.simpleName(),
  canonicalSet(row))))`; the per-row
  `rowEscapeDeclined` probe and the mirror-answer rule are UNTOUCHED
  (the CR1 per-root tie: each declined ROW's own set, never the union
  fold).
  LIVE on both frameworks — the trigger is supply-independent and fires
  BEFORE the supply consult, converting the UNRESOLVED-class HEAD shape
  (the wrapper-admitted CONDITIONED/PROFILED bean on Spring — the
  fabricated DEFINITE; the scanner-backed UNCONDITIONED/UNPROFILED bean
  on Quarkus) into the unattributed abstention. The PROVEN class keeps
  the term silent; the wrapper-admitted supply's carry there is the
  missed-shadow residual (§8 row 1, empirically receipted).

Each arm's javadoc gains the family sentence (lens 5): the trigger fires
on BOTH consult-blindness classes — the arm's own escape view (receipted
over-decline where blanket) and the unresolved single-static root (the
open-world class, #412's receipted family: a dependency-gap holder is
textually indistinguishable from the type form, so the binding is
unprovable and the degraded mint abstains instead).

**Decline-consequence census (the diff's new guards):** every new term
FEEDS AN EXISTING DECLINE — the arms' outputs are unchanged channels
(route suppression, media abstention/marker, condition/profile
`BlockValues.unattributed`). Reverse-reference per output site at RED
(blast-radius tool where coverage allows; grep bounds receipted): no
consumer's default under the new decline is a mint — the arms abstain
by construction. The wrapper-admit lanes (§1) are upstream of every new
guard and stay admitted (§8 row 1). Retention: the census rows retained
at RED time.

## 3. Cells (RED/KEEPER protocol; classification by the HEAD run, clean-build-verified)

New cells (fixtures mirror the escape cells' shapes with the unresolved
static import replacing the escape — the twins'
`import static lib.Constants.<root>;` shape, root derived per arm; every
unresolved fixture is a COMPILE-ERROR fixture by design, mirroring the
twins' FEFT:13401):

| # | Home | Cell | Pins |
|---|------|------|------|
| 1 | WildcardBindingSkeletonTest | `unresolvedStaticRootMethodPathSuppressesTheRoute` | Quarkus method lane (the escape cell `escapeDeclinedQualifiedMethodPathSuppressesTheRoute` :410's mirror): `import static lib.Constants.jakarta;` + simple class `@Path("/api")` + qualified method `@jakarta.ws.rs.Path("/items")` → suppressed (RED at HEAD: the WRONG class-prefix-only `/api` route mints — the scanner-backed supply dropped the qualified method path, `methodPaths` → `List.of("")` FRS:377-378); escape-free control keeps `/api/items`; PROVEN control (in-scan holder declaring `public static class jakarta {}`, FEFT:13439-13444's precedent) keeps the javac-truth `/api` route |
| 2 | WildcardBindingSkeletonTest | `unresolvedStaticRootMethodMediaSuppressesTheRoute` | Media method arm (Quarkus, the :578 escape cell's mirror): simple class `@Consumes("text/plain")` + simple method `@Path("/items")` + qualified method `@jakarta.ws.rs.Consumes("application/json")` → suppressed (RED at HEAD: the route emits carrying the INHERITED class media); PROVEN control keeps the javac-truth inherited-media route (the method media binds through the member type; the simple method path isolates the media lane) |
| 3 | WildcardBindingSkeletonTest | `unresolvedStaticRootClassMediaSuppressesTheRoute` | Media class arm (Quarkus): qualified class `@jakarta.ws.rs.Consumes("text/plain")` + media-less method → suppressed (RED at HEAD: the route emits with NO media and no marker — the unattributable absence minted); PROVEN control |
| 4 | JavacValuesDeclineAuthorityTest | `unresolvedStaticRootQualifiedConditionAbstainsNeverUnconditions` | Spring condition arm (the :949 escape cell's mirror, `springContext` harness, condition annotation deliberately unstubbed): qualified `@ConditionalOnProperty("x.enabled")` + `import static lib.Constants.org;` → the unattributed abstention (RED at HEAD: the CONDITIONED bean mints — the wrapper-admitted textual supply, the fabricated DEFINITE class); PROVEN control pins the term's silence (no abstention) + the wrapper-admitted carry (the missed-shadow residual, §8 row 1) |
| 5 | JavacValuesDeclineAuthorityTest | `unresolvedStaticRootQualifiedProfileAbstainsNeverUnprofiled` | Spring profile arm (the :725 escape cell's mirror): qualified `@Profile("prod")` → abstention (RED at HEAD: the PROFILED bean mints); PROVEN control pins the term's silence + the wrapper-admitted carry (the missed-shadow residual, twin of cell 4's) |
| 6 | WsQualifiedAnnotationNameTest | `qualifiedCanonicalRootShadowVerdictBattery` | The tri-state at the consult surface on a REAL scanner: unresolved holder → `UNRESOLVED`; PROVEN in-scan type member → `PROVEN_SHADOW`; field form / no import → `NONE`; escape-bearing file → `UNRESOLVED` (the identical inversion). A NEW private `scannerFor` helper (FEFT:13548's builder shape — the static arm is scanner-gated, and WsQANT's `syntheticSource` null-scanner harness cannot produce the shapes) lands in WsQANT as part of this cell. Rides GREEN atomically (the new API's cell — the k353c precedent) |

Sanctioned test edit (explicit, per AGENTS):
`WsQualifiedAnnotationNameTest.qualifiedCanonicalConsultDeclinesEscapeBearingFiles`'s
direct consult call (:1970-1974) adapts to the verdict API — the
`assertTrue(shadows)` pin becomes the `UNRESOLVED` verdict assertion (the
same decline pin, sharpened by the tri-state); the tier-3 family
assertions are untouched. No other existing test is edited; cell 6's new
helper is an addition, not an edit.

KEEPERs re-verified at EVIDENCE (no edits): the twins (FEFT:13388/:13471),
the @Query pair (SDLT:1196/:1227), the k202d family (FEFT:19113/:19167),
the full `escapeDeclined*` family (PR #449's seven + 1a's cells), and the
producer-admission k-cells pinning the five call-site mappings.

PRE-REGISTERED CONTINGENCIES (the RED run decides, never inspection):
(a) if a cell's mirror ANSWERS on the unresolved-import fixture, the cell
pins the OBSERVED attributed shape and the arm's term is receipted as the
degradation-lane guard — the assertion is re-derived, never the
production shape guessed; (b) if a lane's RED shape differs from the
traced one, the cell's discrimination re-derives against the lane the run
shows — the sabotage target is corrected by the run (the PLAN-419
cell-1/3 precedent); (c) a term-site whose liveness receipt (§2.3) the
run contradicts is re-derivation work inside GREEN, never a surprise
production change; (d) the media marker arm's non-suppressing
(method-supplied) shape is covered by cell 3's twin only if the RED run
reaches it cleanly; otherwise it is a one-line receipt and a §8 row.

## 4. The #444 boundary receipt (disjointness; rows 5-6 are owner-gated, pending)

| #444 row | Why this slice does not preempt it |
|---|---|
| 5 — value-less ignorable over-decline (owner-gated restriction design) | The route/media probes stay occurrence-PRESENCE probes; no probe is restricted to value-bearing occurrences. The value-less over-decline residual remains EXACTLY as receipted; every new fixture carries value-bearing occurrences (literal paths, literal media, literal condition/profile values — cell 3's media value is explicit). Row 5's pending design is untouched. |
| 6 — route-scan escape diagnostic (owner-gated scan-level diagnostic design) | The new suppressions emit NO scan diagnostic and NO `diagnostics()` entry — the same silent shape the row-6 pins carry (the escape cells pin the silent class/method-lane suppressions, incl. WBS:544/:597). The owner's row-6 arbitration is not preempted; cells 1-3 pin the silent shape for the unresolved class, mirroring the escape pins. |
| 1 — parameter-path qualifier drop | The TL18→TL19 parameter seam; this slice touches neither (the TL16 mapping is behavior-identical). |
| 2 — beanKind precedence / 3 — @Primary marker | BeanCandidate kind and bindingPreference markers; no cell here asserts kind or primary. |
| 4 — sourceAnnotations miss | The producer-admission contains-arm mapping (TL12:447) is behavior-identical; the escape-class miss family keeps its FIX_36 receipt. |

The issue-444 worktree is never touched; no #444 row is implemented
here; rows 5-6 remain owner-gated designs pending with the owner.

## 5. Probes (empirical; none by inspection; clean-build-verified — the stale-class receipt governs every observation)

1. **The cell classification run at HEAD**: each new cell run RED/KEEPER
   with quoted failures; the sabotage matrix (one stash-run per cell,
   its named term disabled, the cell observed failing, the term
   restored) is the discrimination receipt — targets: cell 1 → the
   method-lane term; 2-3 → the media arms' terms; 4-5 → the FCPV term;
   6 → the tri-state arm mapping.
2. **The liveness probe** (per §2.3 receipt): for each term site, the
   fixture shape run with the term present vs absent — the LIVE sites
   flip, the INERT-receipted branches do not; quoted per site. A dead
   branch the run contradicts routes through contingency (c).
3. **The boundary probes** (AGENTS): the fold's substring arithmetic —
   empty set, no-dot entry, single-char root, root==whole-name; quoted.
4. **The verdict battery probe**: the four discrimination shapes at the
   consult surface (unresolved/proven/field-form/escape), quoted.
5. **Fixture compile probes**: every positive-control fixture
   probe-compiled under the pinned JDK 17.0.21.1 (the unresolved
   fixtures are COMPILE-ERROR fixtures by design — the probe receipts
   that the rest of the fixture is otherwise legal).
6. **The escape-pin regression probe**: the full `escapeDeclined*`
   family + PR #449's seven cells green at GREEN (the tri-state
   preserves the pinned abstentions).
7. **The consumer census probe**: reverse-reference per new term's
   output site — the decline-consequence census rows §2.3.
8. **saga-detector**: zero src hits outside one-line pointers at every
   recorded head.

## 6. TDD commit plan

- **RED_01**: the failing cells among 1-5 (quoted failures; the
  classification run decides the set). Cell 6 and the KEEPERs never ride
  RED.
- **GREEN_01**: the tri-state + the five call-site mappings + the fold
  helper + the ArcVeto delegation + the LIVE arms' terms + the javadoc
  family (incl. the stale-@link fixes) + cell 6 (with its harness) + the
  WsQANT adaptation + fixes for the RED failers + KEEPER
  re-verification receipts.
- **REFACTOR_01** (the R10 gate): Form A or Form B over the batch-grown
  methods (`classMediaEscapeDeclined`, `methodMediaEscapeDeclined`,
  `beanValues`, `escapeDeclinedMethodPath`, the QCR consult) — the PMD
  threshold re-derivation (config/pmd-production.xml, if grown methods
  cross thresholds) receipts the choice; full suite green.
- **EVIDENCE_01**: the six gates, the probe receipts, the ensemble
  register (RESOLUTION-426.md, the per-round disposition ledger).

## 7. Gates / acceptance

Six gates EXIT 0 (`make adapter-test`, `make java-lint` — zero findings
under config/pmd-production.xml, thresholds re-derived at REFACTOR_01 if
grown methods cross them — `make adapter-coverage` 85% floor, `make
java25-e2e`, `make supply-chain-scan`, `make license-inventory`); no
scan-global diagnostic added (the #444 row-6 boundary); saga-detector
zero; the OCR ensemble loop per the corroboration-scoped exit (>=2/4
zero NEW + every HIGH probe-verified; monotonicity keyed on
`findings_new`; 12-round cap); PR at zero actionable findings. ~0.8k
total (cells + main, the issue's own sizing — under the ~2k PR hard
threshold). JDK 17.0.21.1+2 pinned; Maven 3.9.11. Gates run on the
remote big-core box (helios08) per the gate-offload pattern: bundle →
clone → detached run → blocking watcher; the diff shape recorded per
run.

## 8. Residuals (decline-direction or owner-receipted, receipted)

- **The TL13 wrapper admit** (owner-receipted, QCR:73-75): the Spring
  value channels that ride the null-scanner chain would admit the
  qualified spelling on the unresolved class, but the ROUTE lanes'
  channels are UNREACHABLE in fact shape — every probed Spring route
  shape self-suppresses through the scanner-backed
  enumeration/presence consults (both-qualified → no routes;
  qualified-class + simple-method → no routes — probed at GREEN_01).
  The residual's OBSERVABLE face is the condition/profile VALUES
  channels: the UNRESOLVED-class mint is fixed by this slice's term
  (§2.3, cells 4-5); the MISSED-SHADOW carry on the PROVEN shape (the
  wrapper cannot see the static-root shadow even when the holder
  resolves — the cells' PROVEN controls pin the carried value) remains.
  Threading scanners into the wrapper is out of charter — FOLLOW-UP
  CANDIDATE (the #425 compiled-state consult supersedes the family on
  mirror-bearing deployments).
- The over-decline residual (benign escapes decline a file's admits) —
  BY DESIGN, closure #409; unchanged by this slice.
- The blanket-vs-facts-gated view divergence at the blanket arms — the
  receipted threading-family residual; preserved view-for-view.
- The value-less ignorable over-decline at the route/media probes —
  #444 row 5, owner-gated; untouched (§4).
- The route-lane suppressions' silence (no scan diagnostic) — #444 row
  6, owner-gated; untouched (§4).
- The bean-lane `escapeDeclinedQualifiedPrimary` and the qualifier seam
  (`JavacFrameworkQualifierFamilies:224-239`) — same-family siblings
  outside the brief's five; the bean-lane probe is wrapper-admitted
  (dead term by §2.3's receipt), the qualifier seam is the null-scanner
  tier-2 residual — FOLLOW-UP CANDIDATE rows (the #444 rows 3-4 receipt
  shape).
- `BoundedFrameworkModelSpringFacts` — the model-layer caps, a different
  mechanism class; out of the brief's five.
- The TL16 tier-2 capture's null-scanner static-arm skip — the recorded
  wrapper residual, unchanged direction.
- The #425 relationship: the compiled-state consult later converts these
  interim declines into mirror-backed resolutions on mirror-bearing
  deployments; the terms are the interim channel #425 supersedes. The
  degradation lane (mirror unavailable) keeps them.
