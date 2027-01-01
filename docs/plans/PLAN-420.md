# PLAN-420 — S2b slice 2a: Phase B, the per-file compiled-state consult + degradation channel

Issue #420 (stacked on merged 1b, `3f49b034` = PR #449's merge). Parent #354;
the frozen reference tree `split-s2b @ 2232bdbe` is the SPECIFICATION
(behaviors, fixture shapes, assertion targets), never a cherry-pick source —
every hunk below is derived against merged main `3f49b034`. The staged trial
mechanics govern and are measured: R10 REFACTOR gate, R11 construct-class
subtraction, D2 probe-receipt dispositions, monotonicity keyed on
`findings_new`, corroboration-scoped exit (>=2/4 + every HIGH
probe-verified), 12-round cap. 1b's register (`RESOLUTION-419.md`) is the
A-baseline.

## 0. AMENDMENT (post-ratification): the PLAN-425 §9 rebase contract executed

Main advanced past `3f49b034` during the slice's review loop, landing
#425 (the javac-first import-resolution consult — the closure this plan's
residuals cite), #458 (the QCR tri-state consult), and the binding-family
work. PLAN-425 §9's owner ruling (2026-12-28, "PARALLEL — cut from main
now") pre-receipted the convergence: "**#420 re-plumbs the gate
mechanically later** (the seam is one predicate)" and "the b-family cells'
expectations re-derive against the post-2a head." This amendment records
the execution (commits MERGE_420_13 through GREEN_420_15):

- **The merge** (`origin/main` @ `c6f90381`): the three conflicted files
  composed per §9's shared-surface report — JSSI (one `compiledUnits` set
  + the fence + the truncation belt), MintArbitration (main's member+kind
  memo key + the ghost guards composed with the compiled-state consult
  and the skip-set), TL12 (main's `CdiProducerAdmission` extraction wins;
  the three producer conjuncts ported into the collaborator).
- **The gate re-point**: `EscapeResolutionConsult.liftedUncached` consults
  `index.compiledStateOf(path, file.source())` — the fence-inclusive
  verdict. **CLAMP-TOLERANT** (main's own semantics): the first re-point
  imported the releaseClamped lane and killed every earned admit on the
  JDK-17 gate lanes (13 main cells at zero facts, `expected: <2> but
  was: <0>`); the clamp lane belongs to the DECLINE consults only
  (b10's pin). The truncation belt composes unchanged.
- **The cell re-derivations** (the merged-tree run decided, never
  inspection): b3/m2c/m2d RETIRED (their pinned interim declines are
  superseded by the earned lift; main's own cells pin the lifted admits
  at the same shapes); m2e re-derived (the null-scanner lane KEEPS the
  decline — the lift requires a scanner — and the scanner-backed control
  flips to the ADMIT: the null-lane discriminator). b15 keeps its decline
  through the decoded explicit-import arm (the binding is a REAL
  single-type import; the decoded view sees it).
- **Superseded prose**: the 1b DECLINE CORRECTION's "always-run" framing
  is superseded on the merged tree — the escape decline survives exactly
  on the degradation lanes (mirror-off, build-failed, unseen, null
  scanner, COMPILED_ERRORS), which was always the safe direction.

**READ `docs/design/mirror-001-compiled-state-consult.md` FIRST (2026-01-01).**
That RETROACTIVE DD is the design this slice implemented — the
tri-state verdict and fence, the seam's usable gate / null mapping /
truncation belt, the consumers' fail-closed directions, the
degradation channel, the canonical-alias association — and it is the
AUTHORITY: where the two documents disagree, the DD governs. This
plan DERIVES from it and holds only what a DD excludes
(conventions-001): the implementation record and the receipts —
§1's hunks implement the DD's design; §2's cells execute the DD's
acceptance table; §4's probes verify the DD's requirements; §7's
residuals are the DD's residuals at receipt granularity. The issue's
original scope text is updated IN PLACE to the AS-BUILT shape: the
sections describe what LANDED (the merged-tree composition, the
CR-round corrections), and the amendment receipts above remain as
the record of how the shape converged — where a receipt below
describes a superseded plan step, the receipt stands and the
superseding delta is stated beside it.

## 1. Scope

### 1.1 Production (~430 planned; as-built ~640 with the contract's convergence cost)

| # | File | Hunk (AS-BUILT) |
|---|------|-------------------------------|
| 1 | `JavacSourceSymbolIndex` | `CompiledState` enum; `compiledUnits` membership (every walk key, aliases included); the #410 fence with the compiled-snapshot digest basis; the canonical-alias dedup in compile()'s loop (ONE `toRealPath()` resolution per walk key BEFORE the parse; the first spelling's single read is the group's snapshot; the name-compatibility delegate built from the walk path); `compiledStateOf(Path, String)`; `errorCodesByFile()`; the truncation-belt field; the consolidated `finish(diagnostics, aggregates, compiledUnits, …)` with the alias TYPE association (path-keyed file-swapped copies AFTER the name-keyed maps) |
| 2 | `MintArbitration` | `mirrorCompiledStateOf(scanner, file)` — ONE seam: the usable gate (buildFailed/releaseClamped → NOT_COMPILED), the null mapping at the seam, the truncation belt (a truncated capture degrades every verdict to the wholesale-decline arm for the admit sites); the consult in `wildcardSimpleNameAdmitted` AFTER the occurrence short-circuit and the top-level null decline, BEFORE `canonicalAmbiguity`; the namesake-shadow arms (c)/(d)/(e)/(g) extracted to `namesakeShadowPresent` (the lint threshold's forced split, same arm order); the skip-set = `unparsedImportMentions` ONLY |
| 3 | `ArcVetoScanning` | the veto-site consult BEFORE the shared-predicate fall-through: COMPILED_ERRORS → veto stays ARMED; the occurrence-gated null arm (a wildcard occurrence with a null scanner stays armed — a lost veto fabricates a bean; the no-occurrence and canonical/qualified shapes keep their textual answers) |
| 4 | `CdiProducerAdmission` (extracted from TL12 by the merge) | `mirrorState`/`mirrorClean` through the seam (null → NOT_COMPILED at the seam); the `unparsedImportMentions` conjunct gated on mirrorClean; the COMPILED_ERRORS wholesale-decline conjunct (explicit-import admits ungated) |
| 5 | `SemanticCallFacts` | `javacCompileErrorDegradedFiles` field; the 8-arg constructor + the 7-arg delegating form; the accessor; `deterministicRows` |
| 6 | `SemanticCallFactsJsonWriter` | the conditional `javacCompileErrorDegradedFiles` section (rendered ONLY when non-empty); the re-wrap forwards the rows |
| 7 | `JavaAnalysisAdapter` | the scanner-gated sweep wiring (`sharedScanner == null ? List.of() : JavacCompileErrorDegradation.files(context)`) + the re-wrap forwarding |
| 8 | `JavacCompileErrorDegradation` | NEW class: ONE pass over the mirror's per-file error map AFTER the mint pass; rows in their own conditional section, never `diagnostics()`; deliberately runs under truncation |
| 9 | `JavacSnapshotSupport` | NEW class (the GodClass-threshold extractions, each placement receipted in its commit): the verdict branch logic (`stateOf`/`branchOf`), the fence digest, the in-memory unit + the name-compatibility delegate, `canonicalFileOf` (the catch-and-fallback), the post-compile aggregation (error tables + digests + the belt flag + the alias error association), the build-environment helpers |
| 10 | `EscapeResolutionConsult` | the §9 re-plumb: the lift consults `compiledStateOf` directly, CLAMP-TOLERANT by its own design, with main's truncation belt composed unchanged |

**Emission point (R8):** the sweep runs AFTER the mint pass, NEVER inside the
consult — error files that never reach a wildcard consult must still emit,
and the consult runs inside two `computeIfAbsent` memo lambdas where side
effects are forbidden.

**Diagnostics blast radius (AGENTS, stated here for the commit message):** the
rows ride their own conditional JSON section and NEVER enter
`diagnostics()` — the ServiceLoader `isUnique` DEFINITE-promotion gate is
untouched; the degradation channel adds ZERO scan-global diagnostics.

### 1.2 The #410 TOCTOU snapshot fence (AS-BUILT; the CR rounds' shape)

The mirror reads each unit ONCE at build while the textual scanner holds the
scan-time capture — a mid-scan edit makes the mirror's verdict answer for
bytes the textual arms never saw. The fence as built:

- At build, each CANONICAL group is read ONCE (the first walk spelling's
  `readSource` IS the compiled snapshot — an alias's own second read does
  not exist), served to javac as an in-memory
  `SimpleJavaFileObject` whose `isNameCompatible` DELEGATES to the file
  manager's own object built from the walk path (URI = the real path, so
  `errorCodesByFile` keys are unchanged; `getName()` overridden to the path
  spelling so rendered diagnostic messages keep their plain-path form; a
  source the file manager compiled clean classifies identically through
  the fence — b19), and digested (SHA-256 over the decoded string). Every
  alias key records the GROUP's digest — the compiled snapshot is every
  spelling's fence basis.
- `compiledStateOf(Path, String scanCapturedContent)`: the verdict from
  membership + per-file errors, then ANY state ≠ NOT_COMPILED with a digest
  mismatch degrades to NOT_COMPILED — the mirror never answers for bytes
  the scanner did not capture (fail-closed toward the textual layer, which
  IS the scan's view).
- The alias association: ONE canonical resolution per walk key BEFORE the
  parse (the sole grouping input); the unit's error rows copied to every
  alias; file-swapped TypeInfo copies added after the name-keyed maps; the
  package-annotation map aliased the same way (rev-2 delta, the open
  round). Distinct same-class files still parse twice and error.
- Consumers without a scanner capture (the degradation sweep,
  correlation lanes) make no cross-content claim — no comparison applies.

### 1.3 The k421/k429/k430 contract — the relocation (the plan's one derived ruling)

Post-Phase-B the three cells' ADMIT arms fail flag-on (their pinned shapes ARE
non-compiling fixtures: the bare `import XInject` parse error; the
unresolvable `implements Outer.Markers` — surgery cannot fix them without
deleting the pinned shape, the reference's rev-8 STOP receipts). The issue's
contract: "the deletions pair ATOMICALLY with the flag-off re-additions in 2b
— the deletions wait for 2b if 2a would strand them". Gates-green (the
acceptance) forbids leaving them failing in 2a; deleting without re-adding
strands the degradation arms on main between the merges — exactly the
clause's condition; in-place flag-off gating inside FEFT is
concurrency-unsafe (the suite runs concurrently; a property flip is safe
only inside `@Isolated` + `SAME_THREAD`, the reference's own flag-off class
discipline). The only resolution satisfying every clause: 2a creates the
flag-off lane file (`MirrorCompileErrorDegradationFlagOffTest`, the
reference's own shape) carrying the THREE relocated arms + the
optOut/restore helpers — the deletions and re-additions are ONE atomic pair
INSIDE 2a, nothing is ever stranded. **This is a #421 SCOPE ADJUSTMENT,
receipted in the open**: the #420 ratification comment states it, the 2a PR
body carries it, and #421's own contract text is amended when 2a merges
(its scope inherits b2/b4/b5Off/b6Off + `ScannerFreeDegradationGateTest` +
the #108 byte-identity cells). b12/b13/b14 (the flag-on DECLINE pins for the
same three shapes) ride the FEFT matrix here — coverage-preserving, never
coverage-shifting. k421's OTHER arms (the Host421 decline, the Host421c
legal-terminator admit) survive relocation intact — under flag-off the
whole cell keeps today's textual verdicts.

- **Landing receipt (post-review):** the deletions did NOT land
  atomically in the GREEN batch — the first implementation pass missed
  them, and the fresh-eyes review caught the half-landed relocation.
  The premise "post-Phase-B the ADMIT arms fail flag-on" is TRUE only
  with a USABLE mirror: on the pinned JDK-17 lanes the FEFT originals
  (release 21) CLAMPED and kept passing through the textual
  fall-through — an invisible lane dependence (any JDK >= 21 runtime
  would have flipped all three). That lane dependence is exactly why
  the originals cannot stay: b12/b13/b14 pin the flag-on DECLINES at
  release 17, and the flag-off lane pins the textual ADMITs — the
  delete/re-add pair landed as one commit, receipts in its message.

### 1.4 Boundaries (NOT in this slice)

- b2/b4/b5Off/b6Off flag-off cells → 2b (#421); c3-FlagOff/m2Off → 3b
  (#423); d2-FlagOff → 4 (#424). None of them ever join the flag-off lane
  file 2a creates (§2.2). The m2 FLAG-ON family rides 2a (§2.1's #423
  scope adjustment — hunk 4's coverage + 1b's receipts); #423 inherits
  m2Off + the c-family + m3 only.
- `scannerFor` keeps its ONLY existing overload `(Path, String, int)`
  (FEFT :13548); 2a adds NO overload — b8/b8b are QUARKUS-only and
  re-derive onto it (`scannerFor(root, "quarkus-b8…", 21)`, zero behavior
  delta). The Framework-typed and extra-root forms belong to the slices
  whose cells call them (their own derivations, never 2a's).
- Phase C (MirrorMemberExtraction, WBU, k424) and Phase D
  (JavacScopeConsult, d1) surfaces stay absent; SameUnit's javadoc names
  neither.
- The escape guard stays always-run (1b's landed correction) — no skip-set
  change touches it; the MME one-line javadoc citation in the arbiter's
  census paragraph stays forward-looking to 3a (#422).

## 2. Cells (~1,190 + the §1.3 relocation)

**AS-BUILT cell set (the merged-tree + CR-round deltas; the rows below
are the derivations):** RETIRED at the merge — b3, m2c, m2d (their
interim-decline pins superseded by #425's earned lift; §0 receipts the
re-derivation run). ADDED — b8c (the null-scanner wildcard-occurrence
residual, closed fail-closed), b18 (the truncation belt at the seam),
b19 (the name-compatibility delegation), b20 (the canonical-alias
association). RE-DERIVED — m2e (the null-lane discriminator), the r14
proven-root arm (stub surgery + release 17, lane-uniform). The open
CR round (rev 2 of the DD) adds: the k222/k348/k349/k353c lane-uniform
stubs, the veto no-occurrence control's stubs, and b20's package-info
alias arm.

### 2.1 FEFT b-matrix (b1–b16) + the m2 producer-seam family (m2a–m2e), reference-shaped, re-derived

**Release discipline (the lane-clamp rule — load-bearing):** the default and
coverage lanes run the pinned JDK 17; a fixture at release 21 CLAMPS the
mirror (`release_clamped` → unusable → NOT_COMPILED → degradation), which
would void every flag-on decline pin on those lanes. Every mirror-DEPENDENT
fixture that is release-neutral therefore runs at release **17** (the
existing `analyze(…, int)` / `mirrorFor(int, Path)` forms; no new API),
receipting verdict-equivalence per shape — exactly the reference's own
discipline (b1/b3/b5/b11/b12/b13/b14/b15 call the 4-arg analyze with 17).
KEEPER cells pinning degradation-tolerant verdicts (b6/b7/b9) may run at
the framework default; b10 pins the clamp ITSELF; b8/b8b stay at 21 (the
veto arms hold under both — the clamped build still populates
`errorCodesByFile`, and the textual fall-through re-arms); b16 runs at 17
(its vacuity receipt requires the mirror CLEAN under the JDK-17 lanes —
at the framework default the cell would receipt degradation, not
clean-totality). The m2 family (m2a/b/c/d) runs at 17 — the four
mirror-pinned cells; m2e rides at 17 for family uniformity alone (its
arms never touch the mirror — both ride the always-run escape guard).

**Mirror-pin scope (the clamp-neutral pin rule):** the 17-release mirror-pinned
cells (b1/b3/b5/b11–b15/b16/m2a–m2d) carry mirror-level pins receipting
the COMPILED state their fact-level asserts ride on; the framework-default
cells (b6/b7/b8/b9) pin `errorCodesFor`
CONTENT only (clamp-neutral — the JDK-17 lanes clamp their mirrors, and an
assert on the compiled-state enum would fail there); m2e carries no
mirror pin (its arms ride the always-run escape guard).

| Cell | Class | Verdict at HEAD (pre-implementation; RED_01 receipts) |
|------|-------|--------------------------|
| b1 `b1CompileErrorFileDeclinesTheWildcardInject` | RED | mints today; clean-sibling control pins per-file scope |
| b3 `b3BenignEscapeNowDeclinesTheWildcardAdmit` | KEEPER | 1b's always-run guard already declines; mirror pin: the file is CLEAN |
| b5 `b5CompileErrorDegradationRowRendersOnTheFactsOutput` | RED | the section/key does not exist; clean-root arm pins #108 key-absence; the error arm ALSO asserts `facts.diagnostics()` carries NO `javac_compile_error_degraded` code — the scan-global blast-radius claim PINNED, never just prose (round-1 finding 5) |
| b6 `b6EscapeBatteryDeclinesCarryMirrorErrors` | KEEPER | guard declines today; mirror pins give the decline mirror authority |
| b7 `b7SameCuInjectNamesakeStillDeclinesOnACleanFile` | KEEPER | the skip-set boundary: shadowing conjuncts never skipped on clean |
| b8 `b8VetoStaysArmedOnACompileErrorFile` | KEEPER | predicate-level R2 pin (interim-dead consumer, #356 inherits e2e) |
| b8b `b8bVetoPreCheckToleratesANullScanner` | KEEPER | null → NOT_COMPILED → textual answers (the b8b probe premise) |
| b9 `b9TypelessAndCollapsedUnitsDegradePerFile` | KEEPER | package-info conflation + collapsed-unit mirror-level arms |
| b10 `b10ReleaseClampedIndexDegradesNeverEstateWideDeclines` | KEEPER | R4: clamp degrades, never poisons per-file codes |
| b11 `b11DependencyGapDeclinesSafeAndEmitsTheRow` | RED | the k230-family dependency-gap shape (R9 over-decline receipt) |
| b12 `b12BareUnterminatedImportDeclinesFlagOn` | RED | k421's XImport control shape, flag-on decline |
| b13 `b13UnresolvableImplementsDeclinesFlagOn` | RED | k429's shape, flag-on decline |
| b14 `b14UnresolvableImplementsDollarFreeDeclinesFlagOn` | RED | k430's shape, flag-on decline (rides here despite its Phase-C commit — its fixture is Phase-B's own) |
| b15 `b15EscapedExplicitImportDeclinesTheWildcardAdmit` | KEEPER | the DECLINE CORRECTION pin: clean verdict + escaped explicit import still declines |
| b16 `b16LegalImportSpellingsStaySilentOnACleanFile` | KEEPER | THE SKIP-SET VACUITY RECEIPT (round-1 finding 1, resolved by derivation — the probe receipts it): the guard-firing clean shape does NOT EXIST. Four mechanisms close it: comments are stripped before the matchers (TextLayer07:59), string literals AND text blocks are masked (JavaSourceText's LiteralMasker TEXT_BLOCK mode), BOTH bounded matchers are total over legal Java (SINGLE_STATIC_IMPORT MintArbitration:145-148 and extractImportedNames TL06:80-127 — unbounded segments/dots/whitespace, Java's own identifier classes), and every guard-firing shape (a dropped relevant terminated line, an unterminated relevant line) is illegal Java. Therefore `unparsedImportMentions` is PROVABLY silent on COMPILED_CLEAN files — the skip-set's positive arm is unreachable, and the `!mirrorClean` gating documents the DD-001 contract against a future parser NARROWING (the invariant's regression risk). The cell pins the totality invariant: a clean stub'd file with a wildcard `@Inject` admit + a battery of LEGAL relevant-adjacent import spellings (spaced, cross-line-terminated, a 66-ws-join static-FIELD import backed by a deep-package stub) ADMITS at HEAD and post-GREEN — any future parser narrowing flips it RED. The guard's stale "the bounded parsers" wording (MintArbitration:427-432 and :676 — the historical {0,64} bound's removal is receipted at TL06:82) is corrected by the §1.1 row-2 javadoc flip |
| m2a `m2aWildcardProducesOnCompileErrorFileDeclinesTheAdmit` | RED | HUNK 4's FLAG-ON PIN (round-3 finding 1 — the producer-path consult's decline cell): a wildcard-bound `@Produces` on a COMPILED_ERRORS file (writeCdiProducerStubs + a broken method) declines the `cdiProducerAnnotation` admit — at HEAD the admit stands (no consult), the mirror pin (`mirrorGuarded(scanner.context)`, errorCodesFor non-empty) receipts the error state. Reference :25913, re-derived: `scannerFor(root, fixtureId, 17)`; `scanner.sourceFile("demo.ProducerM2").orElseThrow()` KEEPS the reference spelling (main declares it, TextLayer00:19-22); the block via `SourceMetadataScanner.methods(file)` (MirrorMemberExtraction is Phase C — absent). **#423 scope adjustment**: #423's text claims the m2 flag-on family by method name; these five cells ride 2a because hunk 4 lands here (an untested conjunct is the round-3 coverage hole) and 1b's interim-deadness receipt named m2c/m2e for #420 — receipted in the open like §1.3's #421 mechanism (ratification comment, 2a PR body, #423 amended at merge to keep m2Off + the c-family + m3 only) |
| m2b `m2bExplicitImportProducerAdmitStaysUngatedOnCompileErrorFile` | KEEPER | the over-decline boundary: the EXPLICIT canonical import admit stays UNGATED on the same COMPILED_ERRORS shape — passes at HEAD and post-GREEN. Reference :25965, same re-derivations |
| m2c `m2cWildcardProducesOnEscapeBearingFileDeclinesTheAdmit` | KEEPER | 1b's conjunct TRUE-ARM pin at the producer seam (PLAN-419's interim-deadness receipt named it for this slice): a CLEAN escape-bearing wildcard producer file declines via the always-run escape guard; explicit stays ungated. Reference :26023 |
| m2d `m2dQualifiedProducesOnEscapeBearingFileDeclinesViaQcr` | KEEPER | pins 1b's coverage claim ("the QUALIFIED contains arm is covered by QCR's own decline") against QCR's actual arms: a qualified `@jakarta.enterprise.inject.Produces` on a clean escape-bearing file declines through QCR's always-run guard. Reference :26097 |
| m2e `m2eNullScannerEscapeBearingProducerAdmitDeclines` | KEEPER | the null-scanner fail-close contract of the producer escape guard (1b's conjunct carries NO scanner-null gate by design): `cdiProducerAnnotation(null, …)` still declines the escape-bearing wildcard producer; the scanner-backed twin is the control. Reference :26163 |

Every 17-release **mirror-pinned** cell carries its mirror-level pin
(`mirrorFor` / `mirrorGuarded` + `errorCodesFor`) receipting the COMPILED
state the fact-level assert rides on; the framework-default cells pin
`errorCodesFor` content (clamp-neutral, per the release-discipline note);
b8b and m2e carry no mirror pin (null-scanner shapes — their arms never
touch the mirror); b10 pins the clamp verdict itself (unusable →
degraded, never a compiled-state enum pin). All cells
compile at HEAD (they reference only existing APIs) — RED cells FAIL on
assertions, never compile errors.

### 2.2 The relocation (§1.3)

`MirrorCompileErrorDegradationFlagOffTest` (NEW, `@Isolated` +
`SAME_THREAD` + property save/restore, the Jep512LaneFlagOffTest sanctioned
pattern): the k421/k429/k430 relocated degradation arms (their FEFT originals
deleted in the SAME commit) + the flag-hygiene discipline (FRESH scanner per
cell — `JSSI.of` reads the property per call and the arbiter memos key by
scanner instance).

### 2.3 Harness helpers (FEFT)

`writeJakartaStubs` / `writeCdiProducerStubs` / `writeSpringJakartaStubs`
(the P0b stub discipline: fixture-local stubs turn the empty-classpath
dependency gap into COMPILED_CLEAN), `mirrorFor(int, Path)` +
`mirrorGuarded` (both `Assumptions.assumeTrue(JSSI.enabled())` — the K116
opt-out partition), `demoFile`. NO `scannerFor` overload is added (§1.4).

### 2.4 Fixture surgery (~40 k-cell inserts; GREEN-time, empirically enumerated)

The harness's empty classpath makes every jakarta/spring-importing fixture
COMPILED_ERRORS — post-Phase-B their wildcard admits decline. PRE-SANCTIONED
protocol (the reference's rev-7 blast-radius discipline, applied proactively):
(i) run the FULL suite at GREEN; (ii) enumerate EVERY flipping cell; (iii)
classify each flip FIRST — (a) missing-stub dependency gap → MINIMAL stub
surgery (a `writeJakartaStubs(root)` / `writeSpringJakartaStubs(root)`
insert — assertions NEVER weakened); the VETO-ARMING flip is its own
VISIBLE member of this bucket (round-2 finding 2): cells asserting
NOT-vetoed on jakarta-importing COMPILED_ERRORS fixtures (the r14 proven
control, the arc-method-veto family) flip false→true because the new
consult arms vetoes on error files — stub surgery restores the clean
verdict and the textual fall-through keeps the assertion; never weaken;
(b) an intrinsically non-compiling
pinned shape → the §1.3 STOP class → relocation lane, never a silent
expectation flip; (c) a clean-file guard-firing decline flipping to ADMIT
→ PROVABLY EMPTY (the b16 vacuity derivation, §2.1 — such a flip REFUTES
the derivation and becomes an explicit GREEN_01 escalation, never a
silent edit); (iv) receipt each edit in
GREEN_01's message. The seven 1b cells (the regression net) MUST stay
green — the inserts exist for exactly that.

### 2.5 The #410 fence cell

Predicate-surface cell (runs at release 17 — the §2.1 discipline):
scanner captures C1 → mutate the file on disk → mirror builds over C2 →
`mirrorCompiledStateOf` answers NOT_COMPILED (digest
mismatch) → the textual answer governs; the matching-content control answers
the real verdict. Pins the fence both directions.

## 3. Decline-consequence census (the diff's guards; reverse-reachability receipted)

Definite consumer chains (callgraph blast-radius queries at plan time; the
name-based possible-callers tail is the known noise class, excluded):

1. `wildcardSimpleNameAdmitted` (the COMPILED_ERRORS wholesale decline's
   carrier) ← `wildcardMarkerAdmitted` ← `arbitratedSimpleInjectAdmit`
   (→ `InjectionMemberScanning.field/methodInjectionPoints` →
   `FrameworkInjectionScanning.injectionPoints` →
   `BoundedFrameworkModel.injectionFacts`) and `wildcardResourceAdmitted`
   (the `ResourceDefault:` enrichment) — a declined admit = a MISSED
   fact/enrichment (miss-direction, safe); PLUS
   `ArcVetoScanning.isArcVetoedProducerMethod` — the one consumer where
   the decline DISARMS something (the veto): the site consults
   compiled-state ITSELF and stays ARMED (R2) — verified at GREEN by b8.
2. `cdiProducerAnnotation` (TL12's new decline) ←
   `FrameworkBeanScanning.isProducer` ← `addProducerCandidates` ←
   `beanCandidates` — missed producer fact (miss-direction, safe; 1b's
   census receipted this chain).
3. `isArcVetoedProducerMethod` has NO production caller on main
   (interim-dead; #356 inherits) — the over-veto on COMPILED_ERRORS
   files affects zero production consumers today; the in-tree receipt
   governs.
4. The degradation rows' consumers: the writer's conditional section and
   the adapter's re-wrap — both pinned against the #108 byte-identity
   class (b5's clean-root arm: no output gains a key) and the
   diagnostics() emptiness assert (b5's error arm).

Every consumer's default under the decline is abstention or a kept veto —
never a fabricated DEFINITE. The census rows re-verified at GREEN land in
the EVIDENCE commit.

## 4. Probes (empirical, none by inspection)

1. RED_01 classification: all b-cells + m2 cells + relocated cells at HEAD,
   quoted per cell (expected: b1/b5/b11/b12/b13/b14/m2a RED; the rest
   KEEPER).
2. The b16 VACUITY probe (BEFORE RED_01): empirically attempt to
   construct a guard-firing COMPILED_CLEAN fixture — the four closure
   mechanisms (§2.1 b16) are static-derived; the probe RUNS the
   candidate shapes (a >64-ws-join static-FIELD import with the
   deep-package stub; a text-block-carried unterminated import) and
   receipts their NON-firing (guard silent, mirror clean, admit
   stands). If any candidate FIRES, the vacuity derivation is
   REFUTED and b16 reverts to the round-1 finding's RED cell against
   that shape — the run decides, never inspection.
3. Sabotage matrix: one stash-run per KEEPER cell (the named guard
   disabled → the cell fails → restored), quoted — the discrimination
   receipts. Targets named per cell at RED_01 (the 1b empirically-corrected
   pattern: the run decides, never inspection).
4. The k421/k429/k430 flip receipts: the three cells at GREEN pre-surgery
   (failing flag-on), post-relocation green — quoted.
5. The flip enumeration: full suite at GREEN; every surgery receipted
   (§2.4).
6. The #410 fence probe (the fence cell runs at release 17 — the §2.1
   discipline's own rule, mirror-dependent and release-neutral):
   capture→mutate→build→consult answers NOT_COMPILED;
   the match control answers the recorded verdict; `errorCodesByFile` keys
   unchanged under in-memory objects (the P0 re-verification); the
   diagnostic MESSAGE spellings unchanged (the getName() override's
   receipt — one rendered message compared pre/post-fence).
7. The b7 mutation probe (the reference's): neutralizing the (d) arm alone
   keeps green; (b)+(d) together flips — the operative-arm receipt.
8. Fixture compile probes: every positive-control fixture probe-compiles
   under the pinned JDK (the escape fixtures decode legally, JLS 3.3).
9. The readString-identity premise: scanner capture == mirror build read
   for unchanged files (the fence's exactness premise) — probed via the
   fence cell's match control.
10. saga-detector: zero src hits outside one-line pointers.
11. The PLAN-319 javac-race flake: ONE rerun receipt if it fires.

## 5. TDD commit plan

- **RED_01**: the seven RED cells (b1/b5/b11/b12/b13/b14/m2a) + the KEEPER
  cells + the relocated cells +
  the harness helpers (compile-clean at HEAD; RED failures quoted). If a
  KEEPER-classified cell unexpectedly fails, the 1b protocol applies: the
  failure rides RED with its verbatim receipt.
- **GREEN_01**: the production hunks (§1.1) + the §1.3 relocations (FEFT
  deletions + flag-off re-additions, ONE commit) + the §2.4 surgery
  (enumerated, receipted) + the fence cell.
- **REFACTOR_01** (R10 gate): Form A or Form B (examined-and-cleared rows)
  over the batch-grown methods; full suite green.
- **EVIDENCE_01**: gates, probes, census rows, the trial measurement row
  (findings_new trend vs the 1b A-baseline register).

## 6. Gates / acceptance

Six gates EXIT 0 (`make adapter-test`, `make java-lint` baseline RE-DERIVED,
`make adapter-coverage` 85% floor, `make java25-e2e`,
`make supply-chain-scan`, `make license-inventory`); remote offload on
helios08 (git bundle; config hash verified per run); saga-detector zero;
OCR ensemble per the corroboration-scoped exit; PR ~1.62k measured at
GREEN (ceiling ~1.8k; the §1.3 relocation is the known over-budget risk —
if measured past the ceiling, the lean-relocation fallback applies and the
overage is receipted in the PR body, the harness-family precedent). JDK
17.0.21.1+2 pinned; Maven 3.9.11.

## 7. Residuals (decline-direction, receipted)

- The dependency-gap over-decline (R9): a legal file missing a classpath
  symbol declines its wildcard admits — never a false DEFINITE; the
  degradation row makes the decline VISIBLE (b11).
- The veto site's over-veto on COMPILED_ERRORS files with no
  @VetoedProducer occurrence — safe direction; #356's consumer keeps its
  no-occurrence short-circuit AHEAD of the consult (the in-tree receipt).
- The b8 interim-deadness: the veto consult's e2e consumer rides #356.
- The b8b null-wildcard-occurrence case: with a null scanner, a
  WILDCARD-occurrence `@VetoedProducer` makes `isArcVetoedProducerMethod`
  return true (the armed veto, ArcVetoScanning.java:226-232). It does
  not throw. `wildcardSimpleNameAdmitted` returns false for a null scanner
  (MintArbitration.java:390-392), so its other callers decline without an
  exception. The pre-check's null → NOT_COMPILED tolerance covers exactly
  the shapes main completed without touching the scanner. #356's consumer
  wiring owns any wrapper shape it needs.
- The clean-skip invariant (b16's complement, CONDITIONAL — vacuous today):
  IF a future parser narrowing ever drops a legal import line, the
  always-run textual shadow conjuncts are as blind to it as the skipped
  guard — the totality invariant (b16's sweep) is the mechanical tripwire;
  the proper closure for any real narrowing is the javac-first
  import-resolution consult (#403, the same family the b15 javadoc cites).
- The fence's scanner-less consumers (the sweep) make no cross-content
  claim — the digest comparison applies only at the consult.
- **The sibling admission class (implementation-review finding 6):** the
  consult covers exactly the three admission sites this slice wires
  (wildcardSimpleNameAdmitted, the TL12 producer wildcard arm, the veto
  pre-check). The SAME bug class — on-demand-import-dependent DEFINITEs
  minting on COMPILED_ERRORS files — remains live at the other
  1b-family admission surfaces MintArbitration.java:326-337 names: the
  TextLayer09/14/21 on-demand admits, the QCR contains-arm, and the
  repository-layer wildcard @Query admission. Not covered here, not
  silently dropped: the follow-up ticket inherits them (Phase C/D
  wiring or a dedicated sweep); the consult seam
  (mirrorCompiledStateOf) is the one-call fix at each site.
- **Probe 6's message-spelling arm is a NEGATIVE PROXY:** the plan
  promised a pre/post-fence rendered-message comparison; b17 asserts the
  diagnostic rows carry the display path and NO URI form instead (a
  pre-fence comparison is impossible post-GREEN — the fence is in).
- **Conjunct-order deviation (implementation-review finding 7):** plan
  row 4 places the TL12 mirror conjunct BEFORE the 1b escape conjunct;
  it landed AFTER (cost-favorable: the memoized escape guard
  short-circuits first on escape-free files). Pure &&-commutation, no
  behavior delta.
- Cross-file declaration blindness — pre-existing, tree-wide, #302's owner
  decision (unchanged by this slice).
- **The battery-wide lane-uniformity inventory (the DD's Open
  question, owner ruling pending):** the empirical JDK-25 sweep
  (2027-01-01) enumerates 43 FEFT cells whose fixtures import
  unresolvable annotation types — their positive admits die on an
  unclamped runtime through the COMPILED_ERRORS wholesale decline.
  Five (the CR round's named cells) are lane-uniform in this slice;
  the ~38 remaining are pre-existing FIXTURES whose failure mode is
  THIS slice's consult — a regression on unclamped runtimes (CR's
  round-3 attribution correction), exposed only on local JDK 21+
  runs (no CI lane executes the battery above JDK 17), and they
  therefore FAIL the design's Requirement 10 (lane-uniformity) as
  the target stands. Per the
  PR-granularity hard-threshold rule the ~40-hunk stub sweep is a
  stop-and-escalate: the owner rules in-PR sweep versus the
  dedicated follow-up issue (the round-2 surgery is the fix
  pattern).
- **Round-4 (mirror-001 rev 5):** the clamp degradation scoped to
  the usable-gate consumers (the escape lift's clamp-tolerance
  preserved in the Terminology); the package-annotation alias
  guarantee and Requirement 7 qualified to spellings that collect;
  the veto's armed null-fallback gains the proven-foreign-binding
  exception (an explicit single-type import owning the simple name
  is provably not the ArC veto — b8c's new arms pin it).
- **The escape-battery over-determination (sabotage receipts, batch 2):**
  b6's declines hold under EVERY single-guard stash — four independent
  arms fire: the mirror consult, the always-run escape guard, the
  unparsed-import guard, and the AST-backed static-import arm (importFacts
  — javac's own parse DECODES escapes by construction; its
  FALSE/unresolved verdict is decline-direction). b15 is likewise
  doubly-guarded (the escape guard + canonicalAmbiguity's
  explicit-import arm, AST-decoded). The 1b-era premise "every textual
  import arm is blind to escapes" holds only for the REGEX arms; the
  AST-backed arms see through escapes. All declines, safe direction;
  the pins hold under every single-arm removal — over-determined, never
  vacuous. Corollary receipt: breaking the static-import REGEX is dead
  code for AST-parsed files (the regex is the parse-collapsed
  fallback); b16's javadoc names the AST extractor as the totality
  surface.
