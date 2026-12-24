# PLAN-354 — S2b: producer-arm consult wiring + QualifiedCanonicalResolution, and the DD-001 re-vehicleing split proposal

Parent #302, issue #354 (slice 3 of 5 of the PR #340 re-split), riding merged
S2a (main @ f33d3858, PR #370). DD-001 (docs/design/DD-001-javac-first-
resolution.md, ACCEPTED 2026-12-23) names S2b (#354) as the vehicle for its
implementation roadmap.

**Revision 1 status: PRE-OWNER-RATIFICATION — the granularity STOP fired.**
The combined charter (the original #354 producer-arm scope + the four DD-001
deliverables receipted in PLAN-370-CR14's deferral flags) measures well past
the AGENTS ~2k HARD WARNING — this plan proposes the split per the charter's
own instruction ("If the DD-001 work + the #354 producer-arm wiring exceed
~2.2k lines, STOP and propose the split to the owner early — do not spiral")
and details PR-A only. The DD-001 phases get their own plans after
ratification.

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
- DD-001 surfaces on main: `JavacSourceSymbolIndex` (1,323 lines) already
  exposes `diagnostics()`, `buildFailed`, `errorCodesFor(file)`,
  `errorCodesForMember` — the mirror compile-error consult has an existing
  API to ride; `MintArbitrationImportGuards` (338), `MintArbitrationSameUnit`
  (272, walk + S2b deferral javadoc :88-91), TextLayer13 METHOD extraction
  (via FileExtracts; ~15 consumers, receipted untouched in PLAN-340-CR1),
  `WildcardBindingUniverse` (4,998; the four raw-split sibling sites
  :2729-2734/:2891-2893/:3599-3603/:4477-4480 + `replace('$','.')`
  constructions at :2734/:2894/:3604 — FAIL-OPEN direction receipted, MUST
  be probed before any landing, never assumed decline-safe).

## 2. Sizing arithmetic — the granularity STOP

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

## 3. Proposed split (owner ratification required)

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

### 4.2 TDD order

RED: transplant the reference cells (k182b, k190, k203, k203u + the
staticImportShadows harness, k346, k347, k351, k351d, k352, k353, k353u,
k353c, k356, k357 — assertion-internal arms k352c, k357b/d ride their
parent), each RED-confirmed (git stash push src/main for the pre-fix run;
never commit a cell that passed at RED). GREEN: minimal hunks in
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

Under ~2.2k (measured ≈1.65k); onto merged S2a; all gates EXIT 0 under
pinned JDKs; no false DEFINITE; no scan-global certainty change; no
diagnostics added (any diagnostic would be scan-global per
ServiceLoaderDescriptorScanner.isUnique — none is needed for PR-A).

## 5. DD-001 phase outlines (expand into PLAN-<new-issue>.md after ratification)

- **PR-B**: consult `JavacSourceSymbolIndex.errorCodesFor(file)` at the top
  of `wildcardSimpleNameAdmitted` (the shared core covering both arbiter
  entries) — a file the mirror reports failing declines its wildcard admits
  wholesale; the import-guard family becomes the degradation layer
  (flag-off/mirror-unavailable only). Degraded-results model: fact-level
  limitation notes + per-file error visibility + scan-level flag — designed
  AGAINST the scan-global blast radius (prefer the dedicated
  `injection_wildcard_ambiguous`-style visibility family over scan-global
  diagnostics unless the owner rules otherwise). Inline deferral javadocs at
  each guard site flip from "S2b will" to "the degradation layer".
- **PR-C**: EMPIRICAL PROBE FIRST on WildcardBindingUniverse
  (:2729-2734/:2891-2893/:3599-3603/:4477-4480 + replace('$','.') sites) —
  receipt says FAIL-OPEN, do not assume decline-safety; then javac parsed
  method table replaces the TextLayer13 METHOD extraction ($-names native,
  join-free simple names), with `wildcardAdmitsConstructorShape` and the
  `file.simpleTypeName()` top-level-only constructor cut reassessed in the
  SAME change (the k424/k431 coupling receipts). ~15 METHOD consumers
  enumerated and audited (upstream-input-audits lens).
- **PR-D**: `JavacTask.analyze()` + Scope resolution replaces the
  `sameCompilationUnitNestedName` lexical walk; closes the compact-unit
  dotted residual (P16 empty-joins contract); the walk becomes degradation.

## 6. Open questions for the owner

1. Ratify the split (A-D) and the landing order? Alternative: #354 is
   re-vehicled to DD-001 PR-B and the producer-arm scope moves to a new
   issue (NOT recommended — the issue body is PR-A's spec of record, and
   S3b/S3a depend on the producer arm landing).
2. New issue numbers for PR-B/C/D (owner-created, or delegate creation)?
3. Cross-slice items (#368 PermitsAstIndex NOPOS guard, MemSource URI-unsafe
   names, pins-nothing unicodeEscaped cell; #308 CaptureMain --output=):
   confirm they stay in their own lanes (recommendation) or are pulled into
   one of A-D?
4. PR-B blast-radius granularity: dedicated visibility family (recommended,
   nil scan-global effect) vs scan-global diagnostic (blocks DEFINITE
   promotion scan-wide — needs an explicit owner ruling per AGENTS).
