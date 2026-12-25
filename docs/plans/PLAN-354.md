**Revision 18 (2026-12-25) — the pre-push refactor gate receipts (the owner's
expanded-gate ruling: helper consolidation + saga-comment compression, its
OWN commits).** REFACTOR_20 (e1d3839f): the escape-decline consolidation —
one canonical contract javadoc on MintArbitrationImportGuards
.unicodeEscapePresent replacing the ~21 pasted DECLINE-CORRECTION saga
blocks (11 src/main sites collapsed, -151 lines, comment-only); receipts
moved to the commit message per the 2026-12-25 comment rules. REFACTOR_21
(3de7713d) + REFACTOR_22 (dca8d4b4): the saga-comment compression across
34 files (src/main -98 net, src/test -124 net) — every remaining
detector hit is a one-line decision-record pointer or a kept residual /
vacuous-arm declaration (346 -> 115 src hits, zero unclassified). All
line-number cross-references rewritten to stable method names. Verifier:
lexer-stripped code byte-identical across all 37 touched files; fresh-eyes
review verdict SHIP. Six gates at dca8d4b4, all EXIT 0: adapter-test
3,027+1+335/0 failures; java-lint PMD 45=baseline 45, new 0;
adapter-coverage floor met (18/18 java25 in-phase, digest guards clean);
java25-e2e 18/18; supply-chain EXIT 0; license inventory current. The
full site census, per-family dispositions, and acceptance criteria:
docs/plans/plan-397-refactor-gate register (the EVIDENCE commit's
companion, the working plan is receipted in the closing-session records).

**Revision 3 (2026-12-23) — adversarial review round 1 folded (12 findings,
6 Major; confidence 35% → target >90%).** The round's verified-positive
Phase-A preflight is receipted (finding 12); the Phase B/C/D corrections:
exact skip-scope (R1), per-consult-site decline semantics (R2), the NEW
compiled-state accessor (R3), releaseClamped degradation (R4), the Phase-C
representation gap (R5), the Phase-D new-consult honesty (R6), §2/§3 marked
SUPERSEDED (R7), the per-file limitation carrier specified (R8), the
dependency-gap probe (R9), the WBU cite corrections (R10), conjunct cites
(R11).

**Revision 4 (2026-12-23) — adversarial round 2 folded (10 findings, 3
Major; confidence 88% → target >90%).** Skip-set corrected to the exact
malformed-import predicates (round-2 finding 1 — three always-run conjuncts
route through the fileScoped wrapper in the SAME class); the visibility
carrier corrected from modeLimitations to a NEW declinedDeclarations-
discipline channel with an explicit post-mint emission sweep (findings 2,
6); the fabricated "k431" cell replaced by the receipted k352c (finding 3);
the mint-path constructor cut re-cited to InjectionMemberScanning:261
(finding 4); the veto design pinned to the compiled-state consult at the
veto site, tri-state-core alternative rejected as a drift-rule fork
(finding 5); flag hygiene for the flag-off cells (finding 7); k434's
never-landed provenance (finding 8); b3's fixture made concrete, k376's
opposite-direction cite dropped (finding 9); MemberPosition null/point-span
per-member degradation named up front (finding 10). Round-2 verified-correct
receipts: all conjunct cites, the WBU sites, Phase-A cell census (all 14
exist at 1cfc22a3, zero collisions on main), JSSI's no-JavacTask-retention
(honest Phase-D sizing), the memo safety argument.

# PLAN-354 — S2b: producer-arm consult wiring + QualifiedCanonicalResolution + the DD-001 javac-first work (one PR)

Parent #302, issue #354 (slice 3 of 5 of the PR #340 re-split), riding merged
S2a (main @ f33d3858, PR #370). DD-001 (docs/design/DD-001-javac-first-
resolution.md, ACCEPTED 2026-12-23) names S2b (#354) as the vehicle for its
implementation roadmap.

**Revision 2 (2026-12-23) — OWNER RULING: ONE PR.** The §2 granularity STOP
fired and the §3 split was proposed (issue comment 8016618168); the owner
ruled: one PR carrying the FULL combined charter (§4 + §5 phases A-D),
cross-slice items (#368/#308) stay in their own lanes. Owner note (verbatim
receipt): "now that we have ocr-review skill we can take in more scope in PRs
since we can preempt coderabbit comments and manage to reduce to zero. The
initial self limit to 2k was before we started using ocr-review task that
helped us to reign the massive amount of comments from coderabbit." The
loop-shape watch stays armed per AGENTS: if rounds exceed ~10 or findings
stop decaying, STOP and escalate. §4 (PR-A detail) is unchanged and executes
FIRST; §5 is now in-scope implementation detail, not a proposal.

## 0. Spec of record

- Issue #354 body (production hunks, cell list, pitfalls, acceptance) — the
  ORIGINAL scope: producer-arm consult wiring + QualifiedCanonicalResolution.
- The S2b charter (branch session, 2026-12-23): the six deliverables,
  including the four DD-001 items receipted in PLAN-370-CR14 rev-11 deferral
  flags (MintArbitrationImportGuards javadoc :147-151, MintArbitrationSameUnit
  javadoc :88-91, InjectionMemberScanning k424 javadoc /
  FrameworkEntrypointFactsTest:22860-22865, WBU raw-split sweep).
- DD-001 (ACCEPTED): three-layer architecture, degraded-results model,
  roadmap rows 1-4 all naming S2b (#354).
- AGENTS.md: PR granularity HARD THRESHOLD, standing CodeRabbit loop,
  parser-selection ruling, TDD/gate definitions, upstream-input-audits lens.
- PLAN-353 (S2a) — the arbiter surface this slice consumes;
  PLAN-370-CR13/CR14 — every deferral receipt and coupling warning.

## 1. Preflight census (measured on main @ f33d3858, 2026-12-23)

- The reference tree `javac-ctor-gate` @ 1cfc22a3 (Dec 19) is STALE vs main
  (the #308 capture harness and 20+ PRs landed after): its whole-tree diff is
  unusable. Every #354 hunk is verified HUNK-BY-HUNK against current main
  (the S2a precedent — rebuild fresh, never slice from a debt-carrying tree).
- `QualifiedCanonicalResolution.java`: does NOT exist on main; 146 lines at
  1cfc22a3 — whole-file transplant, verified against main's current
  `canonicalAnnotationOccurrences` / `cdiProducerAnnotation` shapes.
- TextLayer12 hunks (verified by diff): (i) `cdiProducerAnnotation` gains the
  scanner param; (ii) the two MintArbitration consults
  (`staticImportShadowsSimpleName` + `unparsedImportMentions`, threads
  4980952616/4980952571); (iii) the #302 D4 inherited-Produces conjunct
  (k182b); (iv) three QCR sites (canonical arm :91, contains arm,
  `cuTopLevelTypeNamed` + `crossFileSamePackageNamesakeShadowsWildcard`);
  (v) removal of the S1-synthesized inline `topLevelProduces` filter
  (behavior-neutral, verified: QCR's `cuTopLevelTypeNamed` reproduces it).
- AnnotationSurfaceWildcard: two QCR consult hunks (ladderTrustedArguments,
  trustedOccurrences — the thread-4981606934 value-arm siblings) + the
  stale-prose edit at :294-297 ("the @VetoedProducer veto's consult rides
  the S2b slice" — this slice makes it FALSE, per PLAN-353 §6 pre-decided
  list).
- The signature cluster is ATOMIC (issue body): cdiProducerAnnotation
  signature + FrameworkBeanScanning call-site + the
  WsQualifiedAnnotationNameTest `spacedWildcardImportArmsAndDisarmsThe
  ProducesShadow` modification + k182b/k190 land together.
- `MintArbitration.wildcardSimpleNameAdmitted` exists on main with the S2a
  javadoc naming S2b as the consumer (verified).
- DD-001 surfaces on main: `JavacSourceSymbolIndex` (1,323 lines) exposes
  `diagnostics()`, `buildFailed`, `errorCodesFor(file)` — the per-file
  error codes exist, but the compiled-state membership accessor is NEW
  (rev 3 R3, §5.1); `MintArbitrationImportGuards` (338, deferral javadoc
  :147-155), `MintArbitrationSameUnit` (272, walk + S2b deferral javadoc
  :88-96), TextLayer13 METHOD extraction (via FileExtracts; ~15 consumers,
  receipted untouched in PLAN-340-CR1), `WildcardBindingUniverse` (4,998;
  the four raw-split sibling sites :2721-2726/:2883-2886/:3591-3596/:4469-
  4472 + `replace('$','.')` constructions at :2726/:2886/:3596 — FAIL-OPEN
  direction receipted, MUST be probed before any landing, never assumed
  decline-safe; rev 3 R10 corrected the cites).

## 2. Sizing arithmetic — the granularity STOP (SUPERSEDED by rev 2, kept as history)

**NOTE (rev 3, R7): this section and §3 are SUPERSEDED by the rev-2 owner
ruling (§6.1): ONE PR carrying A-D. They remain as the split-proposal
history. The loop-shape watch stays armed per AGENTS: STOP and escalate at
~10 rounds or non-decaying findings.**

| Slice | Measured / estimated | Basis |
|---|---|---|
| A. Original #354 scope (producer arm + QCR) | ≈1.65k | issue body's own acceptance estimate; ~330 production lines verified by hunk diff + ~1.3k test cells (14 cells + harness) |
| B. DD-001: arbiter mirror compile-error check + degraded-results model + guard-family retirement | ≈0.8-1.2k | new consult in `wildcardSimpleNameAdmitted` + diagnostic plumbing with scan-global blast-radius design + ~8-12 cells |
| C. DD-001: mirror-primary member extraction + constructor-shape guard + WBU raw-split siblings | ≈0.8-1.2k | the COUPLING RECEIPT binds extraction + guard + WBU probes into one change (k424/PLAN-370-CR14 F1); TextLayer13 has ~15 downstream consumers |
| D. DD-001: mirror-primary scope consult (replaces the lexical walk; closes the compact-unit dotted residual) | ≈0.5-0.8k | MintArbitrationSameUnit walk + P16 empty-joins contract + cells |
| **Combined charter** | **≈3.7-4.9k** | **~2x the ~2.2k ceiling; 3 of 4 slices each near the ceiling alone** |

Per AGENTS (one PR per heavy lift; the plan's own item numbering is the
split) and the charter's explicit STOP instruction: propose the split BEFORE
implementing. The alternative — one PR — is the #243/#280 loop-spiral shape
the post-mortems forbid: B's diagnostics are scan-global (every finding
re-reads the whole diff against the arbiter's 15-round receipt history).

## 3. Proposed split (SUPERSEDED by rev 2 — one PR; kept as history)

- **PR-A — this branch, keeps #354 as issued**: the ORIGINAL scope —
  producer-arm consult wiring + QualifiedCanonicalResolution + the
  @VetoedProducer veto consult + the eligibility gate's jakarta-only @Inject
  consult, all riding `MintArbitration.wildcardSimpleNameAdmitted`. ~1.65k.
  Keeps the #340 re-split landing order (S2b → S3b #355 → S3a #356) intact.
- **PR-B — new sub-issue under #302 (DD-001 rows 1, 3, 4)**: arbiter-level
  mirror compile-error check + degraded-results model + guard-family
  retirement-as-degradation. One coherent unit: the check, the visibility
  model it requires, and the retirement it enables.
- **PR-C — DD-001 row 2 (member/mint family)**: mirror-primary member
  extraction + `wildcardAdmitsConstructorShape` reassessment + top-level-only
  constructor cut reassessment + WBU raw-split siblings (fail-open probe
  first). The k424 coupling receipt binds these.
- **PR-D — DD-001 row 2 (scope family)**: mirror-primary scope consult
  replacing `sameCompilationUnitNestedName` + the compact-unit dotted
  residual (P16).
- Landing order: A → B → C → D (A is fully specified and unblocks S3b/S3a;
  B gives C/D the degraded-model plumbing they consume).
- Cross-slice items routed by owner direction (#368 permits-lane findings,
  #308 CaptureMain --output= validation): **recommend they stay in their own
  lanes** — none is a prerequisite of A-D, and pulling them in re-trips the
  ceiling.

## 4. PR-A detailed plan (this branch)

### 4.1 Production hunks (hunk-level ownership, all verified against main)

1. **QualifiedCanonicalResolution.java** — whole file from 1cfc22a3,
   re-audited against main's shapes (the S2a-era MintArbitration* extractions
   changed sibling file layout, not the consulted predicates).
2. **TextLayer12** — the five arms (§1): signature change, both arbiter
   consults, D4 conjunct, three QCR sites, topLevelProduces filter removal.
3. **AnnotationSurfaceWildcard** — the two QCR consult hunks + the :294-297
   stale-prose edit.
4. **FrameworkBeanScanning** — the `cdiProducerAnnotation` call-site hunk
   (ATOMIC with the signature change).
5. **BoundedFrameworkModel** — remaining #340 hunks EXCLUDING hunk 1
   (producerEvidenceOwners — S3a #356).
6. **JavacFrameworkQualifierFamilies / eligibility gate** — the jakarta-only
   @Inject consult rides the shared arbiter predicate (drift rule: one
   implementation with every row consumer, ASW:291-301).

**Rev 12 (2026-12-24, FIX batch M3) — item-5/6 divergence receipts.**
§4.1 items 5 and 6 DIVERGED during execution and are receipted here
rather than silently dropped:
- **Item 5 (BoundedFrameworkModel hunks)**: the remaining #340 hunks
  excluding hunk 1 — the exclusion was correct, because those hunks
  ARE hunk 1: `producerEvidenceOwners` and its BFM plumbing are the
  S3a #356 producer-evidence arm itself (the W4 census and the
  ArcVetoScanning interim-deadness receipts name #356 as the sole
  consumer). NOTHING landed under item 5 in this slice; the
  obligation transfers to #356's plan (verified during GREEN prep
  against main's BFM shapes).
- **Item 6 (the eligibility gate's jakarta-only @Inject consult)**:
  the consult does NOT land in S2b — it rides S3b (#355), landing
  WITH `arcConstructorEligible` (the gate it arms), and it must carry
  the R2 compiled-state semantics (COMPILED_ERRORS at a gate site
  means the jakarta binding is unprovable — decline the eligibility,
  never keep a wildcard-dependent gate fact on an un-compilable
  file). The three prose hunks now agree (MintArbitration class
  javadoc, `wildcardMarkerAdmitted` javadoc,
  `wildcardSimpleNameAdmitted` javadoc — all "S3b (#355)"); #355's
  plan inherits this obligation.

### 4.2 TDD order

**Rev 5 (2026-12-23, RED_01 receipts folded, commit 12861efc):** the
reference cell list re-derived against ACTUAL main — the reference list was
drafted against the #340 monolith and drifted:

- **RED-committed (RED_01):** k182b, k190, k353u (+ the `scannerFor` helper,
  ref :13222-13249, absent on main; the SECOND harness) + the
  WsQualifiedAnnotationNameTest modification (the cell passes pre-fix BY
  DESIGN — a keep-behavior pin; the 4-arg scanner calls land in GREEN
  atomically with the signature change).
- **DROPPED — S2a-covered (pass on main, verified):** k203, k203u (+ the
  `staticImportShadows` harness — k203u is its only consumer; an unused
  private harness breaks `make java-lint`), k346, k347, k352, k356 — S2a
  already wired `arbitratedSimpleInjectAdmit`, the CR3 forward token scan,
  and `wildcardAdmitsConstructorShape`. Transplanting pins-nothing.
- **ADAPTED (RED_02, commit 9bed448e; rev 6 correction):** k351, k351d,
  k353, k353c, k357. Rev 5's `@ApplicationScoped`-everywhere adaptation
  over-corrected: k351/k353/k357's e2e zero-asserts ("the shadowed producer
  grants no bean evidence → the @Inject member does not mint") ride the
  S3a #356 member-gate producer-evidence arm, and a bean-defining
  annotation on the SHADOWED owner makes the zero un-satisfiable forever
  (the bean route mints the member regardless of producer evidence).
  Rev 6: the annotation is applied to the CLEAN CONTROL owners only —
  their positive controls mint via the bean-defining route (green now and
  after #356); the shadowed owners keep reference fidelity (no
  bean-defining annotation), so their e2e zeros pass VACUOUSLY pre-#356
  and become DISCRIMINATING when #356 lands its arm — the receipted
  interim-deadness pattern (the witnessPointDefensesDecline precedent)
  applied to asserts, with the receipt in each cell's javadoc and named
  for #356's plan to inherit. The cells' DISCRIMINATING arms for THIS
  slice are the candidate/predicate asserts (probe-verified green at
  GREEN with the e2e zeros neutralized — Probe B, reverted byte-exact).
  k351d needs no correction: its e2e rides annotation resolution and
  flips correctly.

Each RED-confirmed (git stash push src/main for the pre-fix run; never
commit a cell that passed at RED). GREEN: minimal hunks in
compile-dependency order (QCR → TextLayer12 → ASW → FrameworkBeanScanning →
BFM → gate). REFACTOR: only if PMD forces placement; receipt in the commit
message. EVIDENCE: gates + receipts.

### 4.3 Probes

- Probe-compile every positive-control fixture AS JAVA (the k351/k352
  producer shapes; the k353u unicode-escape shape).
- QCR boundary probes: root-shadow empty/single-char/overlap/exact-boundary
  (jakarta/javax-named member types, nested roots, dotted spellings).
- No regex changes in this slice (QCR is AST-consult-based; import-line
  matching exempt per the parser-selection ruling).

### 4.4 Residuals (receipted, cited by link)

- The QCR residuals from the round-2 GREEN receipt: single-type-import root
  supply, on-demand root supply, K90 local-class roots, qualifier-lane trio
  (cited PR-D / #302 by link, per the issue pitfalls).
- The cross-file unicode-escape blindness (PLAN-353 §7) — unchanged; DD-001
  PR-B's mirror compile-error check is its principled closure.
- No "bounded by contrivedness" claim without a probe receipt.

### 4.5 Gates

`make adapter-test` (zero failures) → `make java-lint` (pinned Temurin
17.0.21.1; retry on intermittent JVM-vendor failures) → `adapter-coverage`
(85% floor, ~17 min detached + status endpoint + 1-min poller) →
`supply-chain-scan` + `license-inventory`. Serial, never concurrent maven.
Pre-push: guarantee line-trace → fan-out area reviews (parallel subagents) →
chained synthesis → OCR loop to 0 (backgroundFile of prior receipts;
classify re-derived separately) → the preemption charter (transcribe the
bot's fixture shapes into RED cells) → area-chartered fixture passes → push
→ `@coderabbitai full review` → paced replies (>=65s apart), never resolve,
never merge.

### 4.6 Acceptance

Under the owner's one-PR ruling the measured ceiling is the combined A-D
charter (≈3.7-4.9k); the loop-shape watch is the guard (AGENTS HARD
WARNING stands armed). Onto merged S2a; all gates EXIT 0 under pinned JDKs;
no false DEFINITE; **no scan-global diagnostic is added** (degradation
visibility rides the non-blocking limitation channel, §5.1 R8 — so the
ServiceLoaderDescriptorScanner.isUnique blast radius stays nil; stated per
AGENTS).

## 5. DD-001 phases (IN SCOPE — one PR, owner ruling 2026-12-23)

Execution order A → B → C → D. Each phase lands RED → GREEN → REFACTOR
before the next begins; full gates serial after the batch; the preemption
charter and area-chartered fixture passes before the single push.

### 5.1 Phase B — arbiter mirror compile-error check + degraded-results model + guard-family retirement

**R3 — the compiled-state accessor is NEW.** `JavacSourceSymbolIndex
.errorCodesFor(Path)` (:216-222) keys on `toAbsolutePath().normalize()` and
returns empty for BOTH "clean" and "absent"; `typesIn(Path)` (:140-146) is
the only per-file membership but conflates "absent" with "clean but
type-less" (package-info units, parse-collapsed units). A NEW package-level
accessor on JSSI — `compiledUnitStates()` / a per-file CompiledState enum
{NOT_COMPILED, COMPILED_ERRORS, COMPILED_CLEAN} built from the extractor's
per-file diagnostic map ∪ per-file compiled-unit set — is added in this
phase. The conflation cells are SAFE-direction (both degrade to the textual
guards) but are PINNED: a clean-but-type-less unit (package-info.java) and
a parse-collapsed unit each get a probe cell.

**The consult (DD-001 roadmap rows 1/3/4).** A new FIRST conjunct in
`MintArbitration.wildcardSimpleNameAdmitted` (the shared core both arbiter
entries delegate to):

```
mirror = JavacSourceSymbolIndex.of(scanner.context)   // memoized (:120-126)
usable = mirror present
          && !mirror.buildFailed()          // integrity codes → unusable
          && !mirror.releaseClamped()       // R4: clamped → degradation (#211 discipline)
state  = usable ? mirror.compiledStateOf(file) : UNKNOWN
if state == COMPILED_ERRORS → DECLINE (wholesale; per-site semantics below)
if state == COMPILED_CLEAN  → skip ONLY the malformed-import guards
if state == UNKNOWN/NOT_COMPILED → TEXTUAL GUARDS (degradation)
```

**R1 (rev 4 — round-2 finding 1 corrected) — the skip-set is the
malformed-import PREDICATES, not the class.** Skipped on COMPILED_CLEAN:
`unicodeEscapePresent` (MintArbitration:411), the terminated/unterminated
passes behind `unparsedImportMentions` (:405) — the family as the guard's
own deferral javadoc defines it (MintArbitrationImportGuards:147-155:
"this matcher, the join, the terminated-pass guards"). NOT skipped, and
explicitly NOT to be confused with the class-level name: three always-run
shadowing conjuncts are invoked THROUGH the `fileScoped` memoizing wrapper
(MintArbitrationImportGuards:45-56) — same-package (:359),
`staticImportShadowsSimpleName` (:366-368), competing supplier (:393-397) —
plus `canonicalAmbiguity` (:333) and inherited-member namesakes (:350-353).
Never skip the wrapper or its callers. Their mirror-primary counterparts
are DD-001 row-2 work NOT scheduled here; receipted. A file with a same-CU
`Inject` + `jakarta.inject.*` compiles clean and still declines through the
shadowing conjuncts — cell b7 pins this (the false-DEFINITE guard cell).

**R2 (rev 4 — round-2 finding 5 resolved: ONE chosen design, no fork) —
decline semantics are PER CONSULT SITE, not blanket.**
- Inject mint, Resource mint, eligibility gate: mirror-errors DECLINE the
  fact (safe — the consult gates a mint); the boolean
  `wildcardSimpleNameAdmitted` maps the mirror's unprovable state to
  decline.
- The `@VetoedProducer` veto (wired in Phase A at AnnotationSurfaceWildcard
  :294-297): `wildcardSimpleNameAdmitted == false` DISARMS the veto, so on
  a COMPILED_ERRORS file the veto consult must NOT consume the boolean —
  the veto site calls the compiled-state consult ITSELF before consulting
  the shared predicate: COMPILED_ERRORS (or unprovable) at the veto site
  means the producer fact's wildcard dependence is UNPROVABLE → the VETO
  stays armed (the underlying producer fact degrades, never keeps a
  wildcard-dependent DEFINITE on an un-compilable file). The tri-state-core
  alternative is REJECTED: it forks the shared seam (the drift rule).
  Cell b8 pins both arms.

**Guard-family retirement (degradation-only).** The inline S2b deferral
javadocs at MintArbitrationImportGuards (:147-155), MintArbitrationSameUnit
(:88-96), and the two conjunct sites (MintArbitration :399-411) flip from
"S2b will replace" to "degradation layer — consulted only when the mirror's
compiled-state verdict for the requesting file is unavailable". The guards'
CODE is unchanged (flag-off deployments keep today's behavior — DD-001
accepted consequence).

**R8 (rev 4 — round-2 finding 2 corrected: the carrier).** The
`SourceArchiveDescriptorRouting.modeLimitations` lane (:70-86) is NOT the
carrier — it fires only on an empty dependency-resolution entry set (a
condition unrelated to compile errors) and its sole consumer is the
ServiceLoader descriptor scan's resolution prose
(ServiceLoaderDescriptorReader:49 → ServiceLoaderDescriptorScanner:278-279);
mint degradation rows there would never fire or would pollute that prose.
It stands ONLY as the non-blocking discipline precedent. The carrier is a
NEW scan-level non-blocking channel following the `declinedDeclarations`
discipline (#246 §CR1 P10, SemanticCallFacts.java:557-571: "NEVER enter
diagnostics() … never affect certification … ride their own conditional
JSON section") — a `javacCompileErrorDegradedFiles` section on the facts
output, one row per error file (scan-relative path + sanitized error
codes, the `AdvisoryDiagnosticScrubber` discipline). **Emission point
(round-2 finding 6): a scan-level sweep over the mirror's per-file error
map AFTER the mint pass — never inside the consult (error files that never
reach a wildcard consult must still emit; and the consult runs inside two
`computeIfAbsent` memo lambdas, MintArbitration:237-249 and
MintArbitrationImportGuards:50-55, where side effects are forbidden).**

**Probe/cell matrix (RED-first):**
- (b1) wildcard-injection fixture with a compile error elsewhere in the
  file → DECLINE (RED: mints today).
- (b2) same shape flag-off → ADMIT via the degradation path. **Flag hygiene
  (round-2 finding 7): the flag-off cells (b2/b4/b6) use a FRESH scanner
  per cell and save/restore `flpath.java.symbolindex` around the run —
  `JSSI.of` reads the property per call (:114-117) and the arbiter memos
  are keyed by scanner instance, so a property flip against a live scanner
  yields memo-stale verdicts.**
- (b3) clean file with a NEW legal-exotic-import fixture the malformed-import
  predicates would veto but javac admits — concretely: an unterminated
  static-import body followed on the SAME line by further code that makes
  the file legal Java via a semicolon later on the line (e.g.
  `import static x.Outer.Inject; class C {}` written across an exotic
  whitespace spelling) — NOT "k376-shaped" (k376 on main,
  `k376DotSplitTerminatedMemberStaticImportStillAdmits` :20210, pins the
  OPPOSITE direction: a shape the guards already admit) → ADMIT (guards
  skipped on clean; the fixture is probed AS JAVA to confirm it compiles).
- (b4) clean file + guard-veto shape, flag-off → DECLINE (degradation
  armed).
- (b5) the `javac_compile_error_degraded` limitation row appears exactly
  when the mirror reported errors; absent flag-off.
- (b6) the k368/k369/k370 S2a escape-cell battery regresses green (the
  escape shapes now decline via the mirror on flag-on, the detector in
  degradation).
- (b7) R1: same-CU type named `Inject` + `jakarta.inject.*` (compiles
  clean, shadowing conjunct still fires) → DECLINE.
- (b8) R2: @VetoedProducer veto on a COMPILED_ERRORS file → veto stays
  armed; the producer fact degrades; both arms pinned.
- (b9) R3: clean-but-type-less unit (package-info.java) and parse-collapsed
  unit → degradation (guards consulted), pinned.
- (b10) R4: releaseClamped index (a javaRelease>current fixture) →
  degradation, never estate-wide decline.
- (b11) R9: dependency-gap — a legal file that misses a dependency symbol
  (incomplete classpath) → decline-safe direction PINNED + the limitation
  row fires (attribution to the requesting file is the mirror's behavior;
  over-decline is the accepted direction, receipted).

### 5.2 Phase C — member-extraction hybrid + constructor-shape guard + WBU raw-split siblings

**PROBE FIRST (the charter's load-bearing receipt):** empirically probe
`WildcardBindingUniverse` raw-split siblings — R10 CORRECTED sites:
:2721-2726, :2883-2886, :3591-3596, :4469-4472 (site 4 splits the `level`
rendering, NOT `declaredName()` — its probe/cell uses the level input), and
`replace('$','.')` at :2726/:2886/:3596 — with a sealed declaration named
`A$B`. The receipt says FAIL-OPEN (a mis-segmented name lets a namer
silently escape the sealed-permits sweep); never assume decline-safety.
Fix at each site: join-aware normalization (the `typeContainingJoins` /
DeclaringFileResolution.matchInFile pattern); one cell per site.

**R5 — the extraction swap is a HYBRID, not a drop-in.** The mirror's
`MemberInfo` (JSSI :1257-1295) carries structured `AnnotationInfo` and
erased spellings but NO raw annotation-block or parameter text; the
mint-path consumers (`cdiProducerAnnotation` regexes
`method.annotationBlock()`, FrameworkBeanScanning:200-202; `hasModifier`,
`hasInjectionAnnotation`, and ~15 receipted METHOD consumers) parse raw
text. The design: the mirror supplies the member IDENTITY table (name,
owner, start/end positions — `$`-names native, join-free simple names) and
the textual layer keeps its block/parameter SLICING, keyed by the
mirror-provided positions: `methods(file)` becomes mirror-primary
(mirror-present → its member table drives; textual METHOD extraction
remains for flag-off / mirror-unavailable / COMPILED_ERRORS files — a file
declined wholesale still needs its degradation table). This is an
implementation SPIKE with an explicit ESCALATION CLAUSE: if the position
keying proves unstable against the mirror's recorded offsets (probed in
the first RED cell), STOP and re-ratify Phase C's scope with the owner
(the fallback scope: shape-guard + WBU only; extraction stays textual —
the k424 coupling means the guard's mis-segmentation remains unreachable
dead code in that fallback, receipted).

**COUPLING (k424 receipt, load-bearing):** surfacing `$`-name methods to
the mint sites makes `wildcardAdmitsConstructorShape`'s raw split
(InjectionMemberScanning:53-60) REACHABLE — the guard is REASSESSED in the
SAME change (join-aware owner simple name), and the k424 cell's refutation
prose flips to the mirror-table reality (the cell keeps pinning no-mint
under the new mechanism where no-mint is still correct: the
registry-only constructor ruling). The top-level-only constructor cut on
the MINT path (InjectionMemberScanning:261 — round-2 finding 4: NOT
TextLayer13:260, which is the Spring proxy lane's own cut) is reassessed
against the k352c receipt (round-2 finding 3: "k431" does not exist in any
tree — the receipted cell for "declared nested constructors mint as method
points" is k352c, PLAN-340-CR1 round-3: zero `demo.Outer352c$Inner352c#
<init>` facts, only the method-shaped double-mint — pre-existing,
ABSTAINED unless the mirror table makes the fix cheap and cell'd).

**Position-keying edge cases (round-2 finding 10, named up front):** the
mirror's `MemberPosition` (JSSI :1300-1316) carries raw-source char
offsets and `Trees.getSourcePositions().getStartPosition` spans
annotations+modifiers, so the annotation-block slice is recoverable — but
SYNTHETIC members carry a null position and IMPLICIT constructors carry
point spans (endOffset −1): the mirror-primary `methods(file)` table must
degrade PER-MEMBER for those shapes (fall back to the textual row, or drop
with a receipt — the b9-class conflation cell pattern).

**Upstream-input-audits lens:** enumerate EVERY METHOD consumer (~15,
receipted untouched in PLAN-340-CR1) and classify mint-path vs other —
each divergence receipted in the plan's coverage map.

**Cells (RED-first):** (c1) `$`-name method visible via mirror → mints
(k424 flips); (c2) `$`-name constructor stays registry-only (the guard
correctly segments); (c3) flag-off → k424's no-mint (degradation
preserved); (c4-c7) one cell per WBU sibling site (fail-open probe shapes,
RED if confirmed); (c8) the k352c nested-constructor disposition cell
(pins the ABSTAIN or the fixed answer under the mirror table).

### 5.3 Phase D — a NEW javac scope consult (R6 — honestly sized)

R6 correction: `AdvisoryJavacNameAnswers`/`AdvisoryTypeLookup` answer
whole-name type resolution ("where is `demo.A$B` declared"); the walk
(`sameCompilationUnitNestedName`, MintArbitrationSameUnit:126, called from
MintArbitrationInterfaces:235) answers HOLDER-POSITION lexical scope (JLS
6.3/6.4.1) — a different query. Phase D builds a NEW consult:
`JavacTask.analyze()` + `Trees`/`Scope` traversal at the holder position
(parse-then-analyze per the AGENTS gate ruling), exposed beside the mirror
as a package-level consult (`mirrorNestedNameBindingAt(file, position,
spelling) → Optional<rendering>`). The walk remains the degradation layer
(flag-off, mirror-unavailable, COMPILED_ERRORS). Closes the compact-unit
dotted residual (P16 empty-joins — `Compact$Outer$Markers` resolves
natively). **Sizing honestly raised: ≈0.9-1.4k** (the consult, the trees
plumbing, the degradation gate, the cells). ESCALATION CLAUSE: if the
Trees/Scope consult's first RED cell shows the holder-position binding
cannot be extracted from the analyzed AST without per-position re-analysis
cost unacceptable for the scan, STOP and re-ratify (fallback: the walk
stays primary, the compact-unit dotted residual stays receipted to #302).

**Cells (RED-first):** (d1) the T4 compact-unit dotted shape — the fixture
is built FRESH in this slice (round-2 finding 8: k434 was planned in
PLAN-370-CR14:841 but never landed in any tree; k433 is the landed simple
twin; the dotted shape's deferral provenance is the CR14 T4 receipt),
javaRelease=25 → DECLINE via the mirror; (d2) flag-off → the walk's
current answer (degradation preserved); (d3-d5) the k427/k428/k412/k422
regression battery green under the mirror-primary path.

### 5.1.1 Rev 7 (2026-12-23) — Phase-B probe receipts, RED_03, and the GREEN fixture-surgery pre-sanction

**Probe receipts (scratch, deleted):** P0 CONFIRMED — the mirror runs in
the FrameworkEntrypointFactsTest harness (lane JDK feature 27);
`errorCodesFor` returns per-file codes (`compiler.err.cant.resolve.location
.args` undefined symbol / `compiler.err.expected` missing semicolon / `[]`
clean); `typesIn` still indexes error files (analyze() recovers). P1 —
releaseClamped (release 32 > 27) yields a `release_clamped` diagnostic,
buildFailed=false, per-file codes EMPTY for legal files (clamp ≠ per-file
error). P3 — package-info conflates (R3 confirmed); a parse-collapsed unit
carries 4 codes but the TEXTUAL pipeline refuses it wholesale
(TextLayer07:93 IllegalStateException) — such files never reach a consult
today (new receipt; the b9 collapsed arm is mirror-level only). P4 — the
unterminated/exotic-whitespace shapes are ALREADY admitted by the
terminated pass; the discriminating legal+guard-vetoed shape for b3 is the
BENIGN UNICODE ESCAPE (`int \u0061ux = 1;` — JLS 3.3-decoded, javac-clean,
`unicodeEscapePresent=true`). P5 — the veto site is interim-dead pre-#356;
b8 pins R2 at the PREDICATE level (veto stays armed on a COMPILED_ERRORS
file); #356's plan inherits the e2e arm.

**Harness consequence (P0b/R9):** the harness's EMPTY classpath makes
every jakarta-importing fixture COMPILED_ERRORS (the dependency-gap
shape) — the b-cells use FIXTURE-LOCAL JAKARTA STUBS
(`jakarta/inject/Inject.java` + an ApplicationScoped stub in the fixture
root) to obtain COMPILED_CLEAN states. Real scans carry real classpaths;
the harness shape is artificial.

**RED_03 (commit 1e9c15ba):** 13 cells — b1/b3/b5/b11 RED (verbatim
receipts in the commit); b2/b4/b5-off/b6-off/b6/b7/b8/b9/b10 receipted
keep-behavior pins. Deviations receipted: the flag-off cells live in a new
`@Isolated @Execution(SAME_THREAD)` class
(`MirrorCompileErrorDegradationFlagOffTest`, the
`Jep512LaunchProtocolFlagOffTest` sanctioned pattern — in-class property
flips would race the concurrent JUnit methods); b3's fixture is the escape
shape; b9's collapsed arm is mirror-level.

**GREEN fixture-surgery PRE-SANCTION (the blast radius):** post-Phase-B,
the R9 dependency-gap decline flips existing wildcard-admit cells that
assert admits on unresolvable-jakarta roots — known: k204, k353c (and the
k202/k202b pair, to be enumerated exhaustively at GREEN). The GREEN step
MUST: (i) enumerate EVERY flipping cell by running the full suite;
(ii) apply the fixture-local jakarta-stub discipline minimally to each
(the P0b pattern), receipting each edit in the commit message; (iii) NOT
weaken the b-cell assertions. This is the rev-5/6 adaptation precedent
applied proactively; without it the harness cannot express COMPILED_CLEAN
wildcard admits at all).

### 5.1.2 Rev 8 (2026-12-24) — the GREEN_02 STOP adjudication (k421/k429/k430)

GREEN_02 landed all Phase-B production hunks and flipped all 13 b-cells
green; the exhaustive flip enumeration found 42 flipping cells, 39
stub-b surgery green, and 3 STOPs — cells pinning flag-on ADMITS on
deliberately non-compiling fixtures (k421's Host421b control: the bare
unterminated `import XInject` parse error IS the shape; k429/k430: the
unresolvable `implements Outer.Markers` P3 shape). Post-Phase-B these
decline flag-on — exactly DD-001's "never keep a wildcard-dependent fact
on an un-compilable file."

**Ruling (option b + the strengthening):** the three cells pin
DEGRADATION-layer arms (k421: the exact-equals guard's no-over-veto
precision; k429/k430: the P3 owner-side-skip policy, the CR14 receipts) —
under DD-001 that layer is tested FLAG-OFF. (a) flipping their
expectations to decline would silently delete the degradation-layer
precision pins; (b) RELOCATING them to the
`MirrorCompileErrorDegradationFlagOffTest` lane keeps every arm live
where that machinery still runs. ADDED: three small flag-on DECLINE pins
(b12: the unterminated-import shape; b13/b14: the two unresolvable-
implements shapes) so both lanes pin the shapes — the relocation is
coverage-preserving, not coverage-shifting.

**Other GREEN_02 receipts folded:** b3's fixture repair (the RED fixture
escaped BOTH the occurrence and the guard — occurrence now a real @Inject,
assertion unchanged, still RED pre-fix); k415's pre-existing fixture
defect surfaced by the mirror (p/Inert was a class the host implements —
now an interface, control semantics unchanged); the five field-import
holder surgeries (the k350-receipted accessible-field shape);
writeSpringJakartaStubs (Resource with name() for k344); the two
PMD-forced WMC extractions (JavaAnalysisAdapter, JavacSourceSymbolIndex,
behavior-identical, receipted in commit messages); java-lint PASS
(pinned 17.0.21.1).

### 5.2.1 Rev 9 (2026-12-24) — Phase-C receipts (RED_04 1e5e1fdf, GREEN_03 865a0d33)

**Probes:** W1 confirmed the fail-open at WBU sites 1 (predicate) and 4
(end-to-end: a false SHADOWED definite over a javac error-typed CU) and
refuted the "never assume" presumption at sites 2/3; W2 cleared the R5
escalation clause (position-keying stable; three per-member degradation
rules: synthetic null-positions, implicit-ctor point spans, anonymous
owners); W3 confirmed the k424 coupling; W4 bound the mirror table to
exactly three mint-path consumers (InjectionMemberScanning:240,
FrameworkBeanScanning:156, FrameworkRouteScanning:110 — all else keeps
the textual table, each divergence receipted); W5 found k352c's cells
reference-tree-only — c8 rebuilt the shape and pins the R16c/R26e
disposition.

**GREEN_03:** `MirrorMemberExtraction` (identity table + textual slicing,
span-overlap merge, `[;{}\n]` row anchors so `FallBackToTextual` pins stay
byte-identical), the join-aware guard (K119 over-approximation direction,
22-case boundary matrix, 2 probe findings folded), WBU sites 1/2/4 +
joinAwareSimpleName/joinAwareDotted. Gates: adapter-test 2982+1+335 zero
failures (two full runs), java-lint PASS (JoinAwareSegmentation PMD
extraction + WBU baseline re-derivation at WMC/CC=710, receipts in the
commit). Zero diagnostics; isUnique untouched.

**SITE 3 RESIDUAL (owner item, push-time):** `permitsEntryIdentity`
(:3591-3596) kept RAW. The probe refuted the W1-e unreachability receipt:
the mis-segmented spellings ARE the fail-closed mechanism behind c6(b)'s
pinned UNPROVABLE; either join-aware arm flips it to SHADOWED —
javac-correct, plain-twin parity — which the committed c6 pin forbids.
Disposition: keep raw (decline-safe abstention, the AGENTS-blessed
direction), receipt in the site comment; the javac-correct SHADOWED
correction is a NAMED FOLLOW-UP for the owner (it requires re-ratifying
the c6(b) pin — an owner-authorized behavior change on an exotic
`$`-named-sealed shape, not a mid-loop decision).

**Rev 12 (2026-12-24, FIX batch M6) — the W4 per-consumer census table.**
Every `methods(file)` consumer in src/main, classified mirror-table vs
textual keeper (the W4 binding, restated with exact line sites at the
FIX_01 tree):

| Consumer | Site | Table |
|---|---|---|
| `InjectionMemberScanning.methodInjectionPoints` | :282 | MIRROR (`MirrorMemberExtraction.methods`) |
| `FrameworkBeanScanning.addProducerCandidates` | :156 | MIRROR |
| `FrameworkRouteScanning` | :110 | MIRROR |
| `InheritedObserverScanning` | :255, :350 | textual (javac-correlation ternaries) |
| `SpiSuperTypeScanning` | :181 | textual (ternary) |
| `AutoAddScopeTypesScanning` | :41, :79 | textual (ternaries) |
| `FrameworkMainMethodScanning` | :34 | textual (ternary) |
| `JavacStrictMemberCorrelation` | :175 | textual (ternary) |
| `JavacMemberCorrelation` | :144, :403 | textual (:144 direct; :403 ternary) |
| `RegistrationCallSiteTextualScanning` | :99 | textual (ternary) |
| `BoundedFrameworkModelCandidateMetadata` | :117 | textual |
| `JavacTypeParameterBinding` | :84 | textual (ternary) |
| `BoundedFrameworkModelIdentity` | :158, :216, :291 | textual |
| `QuartzJobRegistrationScanning` | :138 | textual (ternary) |
| `FrameworkEntrypointScanning` | :243 | textual (ternary) |
| `WildcardBindingUniverse.bandMethodParamsShadow` | :1449 | textual |
| `SourceMetadataScannerFileExtracts` | :257 | the TEXTUAL table's own cache fill (`extractMethods` — the table every keeper above reads) |

The "javac-correlation ternaries" are the javac-lane-or-textual
disjunctions (`javac rows present ? javac : SourceMetadataScanner
.methods(file)`) — each keeps the textual table as the degradation
side by design; each divergence was receipted untouched in
PLAN-340-CR1 and re-verified by the W4 sweep.

**Rev 12 (FIX batch M6) — `bandMethodParamsShadow` PRE-EXISTING
residual (owner follow-up).** `WildcardBindingUniverse
.bandMethodParamsShadow` (:1440-1474) builds its band scope table
from the TEXTUAL `methods(file)` — the `$`-name blindness the Phase-C
extraction closed for the three mint-path consumers still applies
here: a type parameter declared on a `$`-named method in a transition
band is invisible to the guard, so a genuine band-local
type-parameter shadow is MISSED and the resolution HITs instead of
abstaining — the FAIL-OPEN (missed-shadow) direction. PRE-EXISTING
(it never consulted the mirror table; the Phase-C swap did not touch
it, per the W4 binding above). Added to the owner follow-up list
BESIDE the site-3 residual: both are textual-blindness residuals in
shadow guards whose closure requires re-ratifying pinned cells (site
3: c6(b); here: the band-battery expectations), owner-authorized
behavior changes on exotic `$`-name shapes, not mid-loop decisions.

### 5.3.1 Rev 10 (2026-12-24) — Phase-D receipts (RED_05 7152b53e, GREEN_04 a7d9aea9)

**Probes:** D1 — the consult is buildable (analyze + attributed
implements-clause lookup; span-containment keyed off the textual
TypeInfo.start(); Trees.getPath does not exist — probed); P16's compact
unit dotted shape resolves natively (`Compact$Outer$Markers`). **D1b
(load-bearing):** unresolvable shapes return an ERROR ELEMENT with a
FABRICATED binary name (kind CLASS, TypeMirror kind ERROR — the JSSI
:1120 discipline; the guard is the TYPE kind, not the element kind) —
the consult gates on the Phase-B compiled-state verdict first
(COMPILED_CLEAN only) and treats ERROR-kind types as unresolved, never
consuming the fabrication. D3: ~8-50ms/unit warm, per-(scanner,file)
memoized, failed passes memoize empty.

**GREEN_04 (a7d9aea9, 3 files +391/−39):** `JavacScopeConsult` (own
parse+analyze pass, scan roots on sourcepath, same-CU restriction),
wired at MintArbitrationInterfaces ahead of the walk; walk code
unchanged (degradation layer, javadocs flipped: P16 residual → CLOSED).
Gates: adapter-test 2987+1+335 zero failures ZERO FLIPS; java-lint PASS
(one sanctioned suppression: JavacScopeConsult.java:181). Zero
diagnostics added.

**All four phases (A-D) are GREEN. Remaining pipeline:** the EVIDENCE
gates (adapter-coverage 85% floor, supply-chain-scan, license-inventory),
the pre-push topology (guarantee line-trace → parallel area reviews →
chained synthesis), the OCR loop to 0, the preemption charter +
area-chartered fixture passes, then push → PR → paced replies.

### 5.5 Rev 11 (2026-12-24) — the pre-push synthesis register (5 area reviews + coverage lane)

Deduped across the five areas (two findings independently confirmed by
multiple reviewers): **M1** MirrorMemberExtraction slicer — charAt(-1)
crash on the skipWhitespace/skipAnnotation sentinel, the closeParen
sentinel conflation slicing the member BODY into `parameters` (a
fabricated-parameter mint window on COMPILED_ERRORS files — the primary
bug class; one-char guard: require `charAt(close) == ')'`), the merge
overlap test dropping an uncovered textual row (anchor semantics), the
"byte-identical rows" prose false in `end`/`parameters`; CELLS required.
**M2** the producer admit path (cdiProducerAnnotation wildcard arm) has
NO compiled-state consult — a wildcard @Produces keeps evidence on a
COMPILED_ERRORS file (the DD-001 class Phase B closes for the injection
mint); fix: route the wildcard arm through the mirror consult + the
ImportGuards retirement javadoc correction + a cell; the unparsed-import
conjunct firing on CLEAN files there is over-decline (safe) but
inconsistent with the degradation contract. **M3** the gate-consult
prose contradicts itself (MintArbitration class javadoc "later phase of
S2b" vs two sibling hunks "S3b #355") — reconcile to S3b #355; §4.1
items 5/6 (BFM hunks, gate consult) slipped and need divergence
receipts (the gate consult rides WITH arcConstructorEligible in #355;
the BFM hunks ARE hunk 1, #356's). **M4** k204's ZWNJ stub is
probe-redundant (javac strips U+200C; the plain stub resolves the
tailed import) and introduces an un-receipted duplicate-class error —
remove the stub, fix the false comment. **M5** the four field-holder
surgery cells (k378/k379/k381/k411) carry now-false javadocs (the
imports now resolve to the added FIELDS) — rewrite with the
shape-shift disclosure. **M6** the W4 census needs its per-consumer
table HERE; `WildcardBindingUniverse.bandMethodParamsShadow` keeps the
textual `$`-name blindness in a FAIL-OPEN (missed-shadow) direction —
PRE-EXISTING (not introduced), receipted to the residual ledger as an
owner follow-up. **M7** the coverage lane (pinned JDK 17) fails 11
b/d cells written at javaRelease 21/25 — lane wiring per the
established java25-cell pattern (b-cells to a JDK-17-safe release if
behavior-neutral, d1 to the java25 group), verified by a full
adapter-coverage run. **M8** prose/nit batch: JavacScopeConsult
"mirror-primary" precedence prose (third in order, not primary),
flag-off class javadoc enumeration + a REAL save/restore per the C7vvk
discipline, the relocation banner's "byte-identical" overstatement,
DD-001 roadmap row-2 partial-delivery note, the double blank line,
scanRelativePath catch branch, deleteRecursively result ignored,
JoinAwareSegmentation suffix-overlap probe, the veto no-occurrence
#356 inheritance note. Zero scan-global diagnostics (verified by two
areas); the degradation channel, memos, accessor keying, relocation
fidelity, and pins-nothing audit are CLEAN.

### 5.6 Rev 12 (2026-12-24) — the FIX-batch execution receipts (M1-M8)

Executed as one pre-push batch (RED-first per cell; production stashed
for the RED runs; probe receipts below, scratch files deleted).

**M1 receipts.** Probe P1 (slicer shapes, release 17): the unbalanced
`void broken(int x {` member is recovered by javac with a full span;
the PRE-fix merged table carried the garbage mirror row
(`parameters=[int x { …body… ]`, `end` = the mirror endOffset — the
body sliced into the parameter window). Cells `m1a`/`m1b`
(`MirrorMemberExtractionSlicerTest`) RED at the parameters assert
pre-fix, GREEN post-fix; `m1b` is the anchor-overlap discriminator
(probe-verified shape: a `foo(a, b);` call inside the degraded body
gives the textual regex a closing paren so its row exists without
swallowing the successor — with only the closeParen fix staged the
degraded member's row vanished entirely; with both fixes the textual
row survives). Sibling sweep (every skipXxx/char-consumer in the
class and its siblings): the -1 sentinel reaching `charAt` existed
ONLY in `declarationNameStart`/`skipAnnotation` (fixed); the
TextLayer07/11/13 `-1`-returning helpers are `position < 0`-guarded
at every consumer; `WildcardBindingSuppliers`' skippers return
bounded positions. The crash shapes themselves are UNREACHABLE
through javac-provided positions (probed: both EOF-truncation
variants assign the recovered member a null position, caught by the
existing null guard) — the one-char guards land as defensive
hardening with that receipt. The "byte-identical rows" javadoc is
corrected on the class (divergence in `end`/`parameters`; the three
consumers' pinned fields — start/annotationBlock/parameters/
returnType — unchanged).

**M2 receipts.** Probe P3: the wildcard `@Produces` admit stood on a
COMPILED_ERRORS file pre-fix. Cell `m2a` RED pre-fix (admit=true),
GREEN post-fix; `m2b` (explicit-import control, ungated) PASS both
states; `m2Off` (flag-off twin) PASS both states. Sibling sweep
(every wildcard-admit consumer of the guard family): the direct
guard-family consumers are `wildcardSimpleNameAdmitted` (gated since
Phase B) and the `cdiProducerAnnotation` unparsed conjunct (the M2
fix site) — no other ungated consumer exists; the veto site consults
the compiled state itself (R2). The ImportGuards retirement javadoc
now states the family is degradation-only WHERE the verdict is
consulted — both mint paths.

**M3 receipts.** All three MintArbitration prose hunks agree on
"S3b (#355)"; the §4.1 item-5/6 divergence receipts are in §4.1's
rev-12 block; the veto no-occurrence note for #356 rides the
`ArcVetoScanning.isArcVetoedProducerMethod` comment (the
compiled-state arm fires before any occurrence check — #356's
consumer must keep its no-occurrence short-circuit ahead of the
consult or every producer on an error file loses bean evidence
wholesale).

**M4 receipts.** Probe P2: WITH the ZWNJ stub, Host204 compiles clean
(codes=[]) and the STUB file carries `[compiler.err.duplicate.class]`
(javac strips U+200C; the tailed import resolves against the plain
stub); WITHOUT the stub the admit is byte-identical. Stub removed,
comment fixed, cell re-run green.

**M5 receipts.** k378/k379/k381/k411 javadocs rewritten with the
shape-shift disclosure (the static imports now resolve to the added
`public static final int Inject` FIELDS — field-form imports never
shadow; the field-vs-type discrimination is k350's lane; the asserted
verdicts unchanged). Cells re-run green.

**M6 receipts.** The W4 census table and the `bandMethodParamsShadow`
pre-existing residual are receipted in §5.2.1's rev-12 blocks.

**M7 receipts.** Diagnosis: the coverage lane's phase-1 suite runs
under the pinned Temurin 17.0.21.1 while `make adapter-test` runs the
ambient JDK (27) — a fixture above release 17 CLAMPS the mirror
(JSSI's `release_clamped`, compile at the runtime feature) and
degrades the very arms under test. The 11 failing cells were the
mirror-dependent ones at release 21/25 whose verdicts FLIP under
degradation (b1/b3/b5/b11/b12/b13/b14: flag-on declines/admits and
degradation rows; d1: compact-source syntax; d3/d4/d5: consult
answers). Wiring: (i) the b-cells' and d3-d5's fixtures are plain
Java — probed behavior-neutral at 17 (probe P5: identical errorCodes
and facts at 17 vs 21) — dropped to 17 via release-parameterized
`mirrorFor`/`analyze`/`scannerFor` overloads so the mirror drives in
EVERY lane; (ii) `d1` (genuinely release-25: compact source files)
joins the `java25` group — RELOCATED to its OWN class
`PhaseDScopeConsultJava25Test` (fixture/assertions/javadoc verbatim),
because the java25 lanes' `-Dtest` lists enumerate CLASSES (probed: a
method-level tag inside FrameworkEntrypointFactsTest ran in NO lane —
the first coverage run's java25 reports held only the three
enumerated classes); the class joins both recipes' lists
(adapter-coverage's JDK-25 phase and `make java25-e2e`) and d1 is
EXCLUDED from the JDK-17 default execution. Untouched: k410/k433 and the
other >17 cells (their assertions are textual or degrade-invariant —
that is HOW they survive the coverage lane; verified by the failing
set being exactly the 11). VERIFIED by the full `make
adapter-coverage` run (the gate receipt in this section's gate line).

**M8 receipts.** JavacScopeConsult precedence prose corrected (THIRD
at the consult site; supersedes only the dotted walk; the two earlier
textual arms exact-by-receipt) at the class javadoc, the gate-order
paragraph, the method javadoc, and the MintArbitrationInterfaces
consult-site comment. The flag-off class: REAL save/restore of the
incoming property value (C7vvk), b12/b13/b14 added to the flag-on
enumeration, the relocation banner softened (stub additions + the
@-escape disclosure; assertions unchanged). DD-001 roadmap row 2
gains the landed-status note. JavaAnalysisAdapter double blank line
removed; `JavacCompileErrorDegradation.scanRelativePath` catch branch
falls through to repositoryRelative (the host-path-leak class);
`JavacScopeConsult.deleteRecursively`'s ignored result receipted in
the finally block. JoinAwareSegmentation suffix-overlap boundary
probe (mid-segment cut): run, NO DEFECT — a suffix shifts every
character uniformly, so canonical joins map onto the rendering's own
`$` positions exactly (`"uter$X$Y"` of canonical `"pkg.Outer$X$Y"`
normalizes to `"uter.X.Y"`), cut-off joins drop, and
`joinNormalized` only converts positions holding a `$` (receipt in
the `dotted` javadoc; boundary cells: canonical-equal, package-less
suffix, single-segment suffix, mid-segment cut, empty, literal-`$`
name).

**Gates (rev 12, all run serially, all EXIT 0):** `make adapter-test`
zero failures (BUILD SUCCESS, re-run after the d1 relocation); `make
java-lint` PASS under the pinned Temurin 17.0.21.1 ("no findings
outside the reviewed baseline" — two in-batch PMD findings from the
M8 edits, EmptyCatchBlock on the scanRelativePath catch and
EmptyControlStatement on the deleteRecursively receipt, were fixed by
restructuring: the rendersRelative helper and the
JavacSourceSymbolIndex.build finally precedent); `make
adapter-coverage` EXIT 0, "All coverage checks have been met" (the
lane this batch existed to fix — the 11 cells green under the pinned
JDK 17 phase, d1 green in the JDK-25 phase); `make java25-e2e` PASS
(18 tests, PhaseDScopeConsultJava25Test included); `make
supply-chain-scan` EXIT 0; `make license-inventory` EXIT 0
("THIRD-PARTY-NOTICES.md is current"). Zero scan-global diagnostics
added anywhere (blast radius nil).

### 5.6 Rev 13 (2026-12-24) — the OCR loop and pre-push receipts

**OCR loop (8 passes, full cumulative diff each):** pass 1: 1 finding
(dead scannerFor helper → FIX_03 f78c30ab); passes 2-3: 12 findings →
FIX_04 95823364 (7 fixed, 4 refuted-by-probe/measurement/precedent — R1's
closeParen claim refuted with the span-truncation mechanism, R7 measured
1.8µs/call, R9/R10 refuted against tree and house style); pass 4: 5 →
FIX_05 da54d3ff (S1 the null-scanner NPE at the veto pre-check FIXED with
RED cell b8b; S2/S3 fixed; S5 refuted by the 8-shape probe; the AGENTS
mid-gate-freeze rule added after the coverage lane's class-id guard caught
a mid-gate comment edit); pass 5: 3 → FIX_06 27795b04 (T1 VALID: k353u's
pin was masked by the M2 decline — the mutation probe proved it
pins-nothing; the cell now runs on the mirror-degraded shape where the
namesake arm is the sole decline. T2 VALID: skipAnnotation's whitespace
intolerance was reachable on CLEAN files — RED cell m1c + 14-shape matrix;
sibling sweep: 4/5 claimed-discriminating cells flip under mutation, b7's
javadoc corrected); pass 6: **0**; FIX_07 e822ef02 (the area-chartered
fixture pass — 20 probes, 19 PASS including the duplicate-class per-file
design and the symlinked-unit walk; 1 finding: JavacScopeConsult
.dottedNameOf returned null on TYPE_USE-annotated qualified clauses —
javac models `implements @Tag Outer.Markers` with the AnnotatedTypeTree as
the MEMBER_SELECT qualifier — a wrong UNPROVABLE on clean files; fixed
qualifier-recursively with RED cell d6, the 8-cell flip-risk battery
green); pass 7: 1 doc error → FIX_08 43b2045a (the literalMaskedSource
INTACT claim); pass 8: **0**.

**Final gates at 43b2045a (frozen tree, serial, all EXIT 0):**
adapter-test (zero failures across the three lanes), java-lint (pinned
Temurin 17.0.21.1, no findings outside baseline), adapter-coverage (85%
floor, java25 phase in the denominator), java25-e2e, supply-chain-scan,
license-inventory.

**Owner-facing follow-ups (named in the PR body):** WBU site 3 kept-raw
(the javac-correct SHADOWED re-ratification of c6(b));
WildcardBindingUniverse.bandMethodParamsShadow pre-existing fail-open
residual; the #355 inheritance (the gate's jakarta consult carries the R2
compiled-state semantics; arcConstructorEligible) and #356 inheritance
(the veto e2e arm, the Phase-A vacuous e2e zeros, the veto
no-occurrence-on-error-file pin); DD-001 roadmap row 2 PARTIALLY LANDED
(the always-run shadowing conjuncts' mirror-primary counterparts remain
textual by receipt).

### 5.7 Rev 14 (2026-12-24) — the CodeRabbit round-1 fix round + the remote verification

**The round:** all 14 registered findings (8 CodeRabbit threads + 3
first-validation escape-class + 3 composed-package) verified against the
tree, none refuted wholesale, fixed RED-first across FIX_09-FIX_14
(8f79c9bf..141e75c9) + FIX_15 (the OCR pass over the round diff: 8 more,
incl. one real escaped-`@` gap in the A1 fix itself — m1g). Design
decisions receipted in-commit: the JLS 3.3 decoder at 12 import-matching
sites (the bot's translate option; the escape fail-close kept as the
degradation backstop); the header-bounded name search (a body call can
never be selected); the file-local seam for the tier-2 root-shadow
sibling; the nested-type-body containment test. Pushed at **b8e0d6b9**
(2f4d0789..b8e0d6b9, 8 commits). All 8 bot threads answered with
disposition + probe receipt + hashes, paced 70s; zero threads resolved.

**Gates, twice-verified:** local serial sequence EXIT 0 across all six
lanes at the pushed HEAD; REMOTE verification on helios08 (40-core
Fedora, pinned JDKs 17.0.21.1/25.0.5.1 + Maven 3.9.11 bootstrapped,
Trivy 0.72.0 installed) — six for six, identical verdicts (adapter-test
3,346/0 in 6:04; lint, coverage floor, java25-e2e, supply-chain,
license all EXIT 0). Two independent environments, no lane-portability
divergence.

**The standing-layer conclusion (jointly receipted with the T-6
session):** the 90% preemption bar is unreachable by any tested
read-based configuration (triple-receipted: 0/8 twice controlled, the
pointer-ignored run, the bounded-out census misses); the composed
package (census + recipes, execution harness) catches sibling-gap and
escape-class defects the converged loop misses, with residual gaps in
tool bounding (the per-section census budgets — T-6's backlog) and
consequence-reading. The execution pass joins the loop as a STANDING
LAYER, recorded in the rules-repo README and the methodology skill.
The rules consolidation: nine rules on origin/main (594532f), this
session's canonical-form delta as rules[8], EXTEND references
re-anchored; the enumeration script (enumerate-context.py, the
computed-cap fix 8e7748a) in the rules repo lineage.

**Round status:** bot re-review armed on the pushed HEAD; the loop
continues per the standing discipline (round-count watch armed). The
owner-facing follow-ups stand as documented (WBU site-3, the
bandMethodParamsShadow residual, the #355/#356 inheritance notes).

### 5.8 Rev 15 (2026-12-24) — the CodeRabbit round-2 fix round (FIX_16-FIX_22)

The bot's re-review at c56a5878 returned 9 open threads (the round-1
escaped-import thread 5045013096 still awaiting the bot's own
acknowledgment of the FIX_10 reply, plus 8 new). All 8 new findings
triaged per the (a)-(e) discipline — every one verified against the
tree and probed empirically before any fix; none refuted:

- **FIX_16 (5048660472)** — the JLS 3.3 translated-backslash run
  parity: a backslash produced by a translation counts in the parity
  of the raw run that follows it (the bot's `// \u005c\\u000a`
  fixture); the detector's fast path proven safe by construction (any
  translated backslash implies a prior odd-run translation the
  detector sees first).
- **FIX_17 (5048660480 + 5048660487)** — skipAnnotation advances past
  the COMPLETE escaped-@ group before its whitespace skip, and an
  escape group decoding to `.` takes the qualified-name separator
  path (exactly four hex digits consumed; the tail stays name
  characters). The PMD lint gate then forced a behavior-identical
  extraction (annotationNameEnd, FIX_16b) — the cc-17/cognitive-21
  findings were the round's only lint deltas.
- **FIX_18 (5048660493)** — both declaresQueryType shadow checks read
  the decoded view, closing the fail-open window the FIX_10 decoded
  wildcard check had opened against the raw declaration check; the
  M9 receipt that deliberately kept them raw is superseded (the
  supersession receipted in the code comment and the commit).
- **FIX_19 (5048758160)** — the constructor-shape cut in the route
  loop (the K119 identification rule at its third consumer site; the
  kind-precise alternative rejected as a mid-review contract change —
  the MethodInfo record stays untouched). Two probe iterations were
  needed to reach the bot's code path (the @Target stub, then the
  qualified spellings past the DD-001 wildcard-on-errors decline);
  both siblings probed: injection already declines twice (k352c), the
  beans returnType gate holds (a @Produces constructor mints nothing
  beside a minting control).
- **FIX_20 (5048758172)** — normalizeAnnotationText at the three
  import-group captures; the NUL-import SHADOWED verdict is PRE-EXISTING
  (the regex/capture/strip byte-identical on origin/main — probed
  against the main ref), re-derived by the bot through the decoded-view
  lens; fixed regardless as a fabricated DEFINITE.
- **FIX_21 (5048758188 + 5048758205)** — the flag-off assumption guards
  (mirrorFor + a mirrorGuarded helper for the six direct lookups; RED:
  all seven cells errored flag-off, GREEN: all seven skip) and
  @Isolated + SAME_THREAD on ScannerFreeDegradationGateTest.
- **FIX_22** — the OCR pass over the round-2 diff: 2 findings, both
  LOW maintainability on the FIX_18 file (the `masked`-now-`decoded`
  rename; the single memoized local for the same-view contract), both
  fixed; the samePackageQuery sibling classified settled per the
  background file's receipted escape-blindness residual.

Pushed at a16a5a91 (c56a5878..a16a5a91, 7 commits). The old thread
(5045013096) needs only the bot's acknowledgment — FIX_16 extends its
translate-option coverage; the parent's reply cites the parity fix.
The escaped-brace point the bot raised in the resolved thread
5045013102 (r5048797255: an escaped `{` in headerEnd) remains
unaddressed by round 2 — the thread shows resolved in GraphQL; left
for the parent to confirm the owner's disposition.

Gates at the final HEAD: the six-lane serial sequence, all EXIT 0
(adapter-test zero failures across the three lanes; lint zero new
findings after FIX_16b; the JaCoCo floor met natively; java25-e2e,
supply-chain, license all green).

### 5.9 Rev 16 (2026-12-24) — FIX_23: the escaped-brace header bound (bot 5048797255)

> **SUPERSEDED by rev 17 (the owner's revert-and-decline ruling):** the
> FIX_09-FIX_23 decoder family this section receipts was REVERTED; see
> §5.10.

The round-2 residual the plan left for the parent (r5045013102,
"not marking this finding as addressed"), fixed preemptively as
FIX_23. The probe confirmed the bot's shape end-to-end: a member
whose body-opening brace is spelled `\u007b` (decoding per JLS 3.3
BEFORE tokens — legal, CLEAN-compiling Java) is INVISIBLE to
`headerEnd`'s literal-`{` scan, so the header bound landed at the
member END, the name-search window spilled into the body, and the
escaped-name member's mirror row was FABRICATED from the body call
(RED receipt: `parameters="call"`, the annotation block swallowing
the header, `returnType=\u007b` — the m1d defect class reopened on a
CLEAN file).

The fix is minimal and stays in the masked view (the decoded view is
NOT length-preserving, so offsets cannot move): in `headerEnd`, an
escape group is ATOMIC (skipped whole via `escapeGroupLength`) and a
group decoding to `{` (007b, case-insensitive — the encodedDotAt
spelling discipline) IS the bound, returned at the group's own start
offset. The simplified adjacency over-joins only the even-backslash
spelling — ending the header EARLY, the decline direction, the skip
family's receipted over-join.

Cells (MirrorMemberExtractionSlicerTest): m1j (RED-first — the
fabricated row reproduced pre-fix, dropped post-fix, plus the
textualAnchor newline-anchor parity assert against the textual row);
m1j2 (control — a plain-named escaped-body member keeps its correctly
sliced row, no over-decline, and escaped braces inside an annotation
argument group stay consumed by the paren-balanced skip); m1j3 (the
sibling-sweep pin — the escaped close paren declines via the
closeParen sentinel + `charAt(close) == ')'` guard, never a
body-sliced window; CLEAN-compiling shape, empirically probed).

Sibling sweep (every brace/paren scanner in the round's NEW code —
all of it in MirrorMemberExtraction; `git diff origin/main...HEAD`
shows ZERO newly-added delimiter scans outside this class, and the
pre-existing scanners keep the receipted Jls33 raw-view design, the
S2a owner follow-up register standing): `headerEnd` FIXED (m1j);
`closeParen` decline-pinned (m1j3); `declarationNameStart`'s
`charAt(probe) == '('` candidate guard and `skipAnnotation`'s
`charAt(index) == '('` argument-group check decline-or-unreachable on
CLEAN files (annotation arguments are constant expressions — no
`name(` shapes to expose); `textualAnchor`'s `[;{}]` rewind is
equally escape-blind as the textual regex it mirrors — the parity
assert in m1j; `annotationNameEnd`'s escape tolerance stays pinned by
m1e/m1g/m1g2/m1i. The m1 suite regression: all 12 cells green.


### 5.10 Rev 17 (2026-12-24) — the revert-and-decline rework (owner ruling; REVERT_M9 fcc15614 + DECLINE_M9 40a425b6)

**OWNER RULING:** the ~2k-line textual-lexer fix layer the CodeRabbit
rounds built for the JLS 3.3 escape findings (the FIX_09-FIX_23 decoder
family) is a scope violation — the correct fix for the escape findings
was the DECLINE option, not the translate option. Executed as
REVERT_M9 (fcc15614, the RED cells) + DECLINE_M9 (40a425b6, GREEN).

**Classification.** KEEP: FIX_11 (tier-2 root-shadow guard), FIX_12
(scanner gate + site scope), FIX_13 (E1 containment — VERIFIED
decoder-independent; E2 kind-before-name reorder), FIX_14 (k353c
discriminating arm, the d7 whitespace consult), FIX_15's non-decoder
items (the JavacScopeConsult safety note, the b15 stray-`/**`), FIX_19
(the K119 route cut), FIX_21 (flag-off guards + @Isolated). REVERT:
Jls33UnicodeEscapes + its test (deleted); importMatchingSource at
every site; the MirrorMemberExtraction escape grammar (headerEnd, the
escape-group consumption, escapedAtSignAt, encodedDotAt, the FIX_09
dot-join); FIX_18/FIX_22's decoded view at declaresQueryType; FIX_20's
normalizeAnnotationText threading (the NUL-import SHADOWED verdict is
PRE-EXISTING on origin/main — FIX_20's own probe receipt); the
FIX_16/23 grammar additions; m1c's FIX_09 arm.

**The DECLINE correction (five sites, the GREEN commit):** (1)
`wildcardSimpleNameAdmitted`'s `unicodeEscapePresent` guard is
ALWAYS-RUN — removed from the COMPILED_CLEAN skip set (a clean mirror
verdict proves the DECODED semantics, not the textual layer's ability
to see the imports); (2) QCR's root-shadow consult declines
escape-bearing requesting files wholesale; (3) the producer admit's
wildcard arm; (4) the repository layer's wildcard @Query admission
(requesting file AND the extended-interface super file); (5) the
slicer's mirror table (the merged table IS the textual degradation
table for escape-bearing files).

**RED receipts (14 cells, run against the REVERT_M9 tree):** b15 (the
bot's round-1 fixture — the false DEFINITE declines), b3 (PROBED: a
local-variable escape now declines the file's admits — the over-decline
RECEIPTED, the S2a residual (a) class; the cell pins the direction
change), m2c, the QCR predicate cell, the two delegation cells
(fixtures made DISCRIMINATING — plain wildcard + escaped declaration;
the pushed fixtures' escaped wildcard imports passed vacuously through
raw-view blindness), and the eight slicer cells m1d/m1e/m1g/m1g2/m1i/
m1j/m1j2/m1j3. All green post-correction; the full three-lane suite
green with ZERO flips outside the rewritten cells (the k368/k369/k370
battery declines through the always-run guard — same verdicts).

**Interim defects receipted (closed by the follow-ups):** the
`@ demo. make("tag")` non-escape dot-join fabrication and the
ignorable-character import capture return to their pre-existing
textual behavior.

**Follow-ups filed:** #409 (the javac-first import-resolution consult
— the DECLINE's proper closure, cross-ref #403), #410 (the TOCTOU
snapshot fence at JavacSourceSymbolIndex:291), #411 (the local/
anonymous binary-name divergence at JavacScopeConsult:387), #412 (the
QCR unresolved-holder veto policy question).

**The rework's OCR pass (one pass, origin/main..3ed59616, background
file ocr-background-354.md, 33 items, 4m38s): 2 findings, BOTH on
pre-existing/kept code — NOT on the rework's new lines, left for the
parent's validated 4-run OCR ensemble per the hold-the-push update:**
(1) LOW maintainability — a dead `index < 0` sentinel in the
pre-FIX_09 skipAnnotation (unreachable defensive check); (2) MEDIUM —
the KEPT FIX_13 E1 nested-body exemption un-covers textual STATEMENT
matches anchored inside a nested type body (an over-merge shape the
m1f javadoc's dichotomy does not enumerate; no cell pins it; the E1
hunk is charter-mandated KEEP-as-pushed, so the disposition — pin the
over-merge shape and receipt the consumers' positional gates, or
narrow insideNestedTypeBody — belongs to the parent's ensemble round).


### 5.4 Phase ordering and cross-phase invariants

- A first (independent, fully specified); B second (C and D consume its
  degradation plumbing); C before D (both touch the mirror consult seam;
  C's extraction change is cell'd before D's scope change shifts fixtures).
- Every phase's degradation path is probed flag-off — flag-off deployments
  keep TODAY's behavior byte-identical (DD-001 accepted consequence).
- No scan-global diagnostic is added anywhere (stated per AGENTS blast
  radius; visibility rides the non-blocking limitation channel).
- The upstream-input-audits lens applies to every changed predicate:
  enumerate producers, probe the assumed input space end-to-end.

## 6. Owner rulings (2026-12-23, issue comment 8016618168 + the render answer)

1. **One PR** — the combined A-D charter (rev 2 header, verbatim note above).
2. PR-B/C/D issue numbers: moot (no split).
3. **Cross-slice items (#368/#308) stay in their own lanes.**
4. PR-B degradation visibility: the dedicated non-blocking limitation
   channel (§5.1) — consistent with the owner's pre-registered
   recommendation; scan-global diagnostics remain unused.
