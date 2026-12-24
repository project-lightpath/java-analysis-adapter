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

## 5. DD-001 phases (IN SCOPE — one PR, owner ruling 2026-12-23)

Execution order A → B → C → D. Each phase lands RED → GREEN → REFACTOR
before the next begins; full gates serial after the batch; the preemption
charter and area-chartered fixture passes before the single push.

### 5.1 Phase B — arbiter mirror compile-error check + degraded-results model + guard-family retirement

**The consult (DD-001 roadmap rows 1/3/4).** A new FIRST conjunct in
`MintArbitration.wildcardSimpleNameAdmitted` (the shared core both arbiter
entries delegate to, so Inject and Resource get it by construction):

```
mirror = JavacSourceSymbolIndex.of(scanner.context)   // existing memoized accessor
if mirror present AND the REQUESTING file has a recorded compiled state:
    errors = mirror.errorCodesFor(file)               // per-file javac ERROR codes
    if errors non-empty → DECLINE (wholesale, both arbiter entries)
    else → the textual malformed-import guards are SKIPPED (javac compiled
           the file clean; a malformed import cannot survive compilation)
if mirror absent/unavailable/file-state-unknown → TEXTUAL GUARDS (degradation)
```

**Load-bearing invariant (probed, never assumed):** the consult MUST
distinguish "compiled clean" from "not in the mirror" — `errorCodesFor`
returns an empty list for BOTH. The index's per-file presence
(`typesIn`/`sitesByFile`-keyed membership — the exact accessor established
empirically at implementation) is the "recorded compiled state" gate; a file
whose state cannot be established falls back to the textual guards
(fail-closed toward the degradation layer, never silently clean). Probe
matrix: clean file (skip guards), error file (decline), mirror-off
(`-Dflpath.java.symbolindex=false` → guards), buildFailed (→ guards),
shape-rejected file (→ guards).

**Guard-family retirement (degradation-only).** The inline S2b deferral
javadocs at MintArbitrationImportGuards (:147+), MintArbitrationSameUnit
(:88-91), and the unparsedImportMentions/unicodeEscapePresent conjuncts
(MintArbitration :402-411) flip from "S2b will replace" to "degradation
layer — consulted only when the mirror's compiled-state verdict for the
requesting file is unavailable". The guards' CODE is unchanged (flag-off
deployments keep today's behavior — DD-001 accepted consequence).

**Degraded-results model (row 3).** A compile-error file's NON-wildcard
facts (bean discovery, explicit imports, qualified annotations) stay
confirmed; only the mirror-declined wildcard admits vanish. Visibility
rides the NON-BLOCKING limitation channel (the
`SourceArchiveDescriptorRouting.modeLimitations` precedent — the
`injection_wildcard_ambiguous` dedicated-family shape, NIL scan-global
certainty effect; scan-global `AdapterScanDiagnostics` would block DEFINITE
promotion scan-wide and is NOT used): one `javac_compile_error_degraded`
limitation row per error file, carrying the sanitized error codes (the
`AdvisoryDiagnosticScrubber` discipline — never raw javac messages with
paths). Probe: the limitation appears exactly when the mirror reported
errors, disappears flag-off.

**Cells (RED-first):** (b1) a wildcard-import injection fixture whose file
carries a compile error elsewhere in the file → DECLINE (RED: mints today);
(b2) the same shape flag-off → ADMIT via the degradation path (the guards
keep their verdict); (b3) clean file with a LEGAL exotic import spelling
the guards would veto (a false-veto regression probe — the guards are now
skipped; e.g. a k376-shaped legal multiline import) → ADMIT; (b4) clean
file + guard-veto shape, flag-off → DECLINE (the degradation layer stays
armed); (b5) the limitation-row visibility cell; (b6) the k368/k369/k370
S2a escape cells regression (flag-on: declined by the mirror, not the
detector — the detector fires only in degradation).

### 5.2 Phase C — mirror-primary member extraction + constructor-shape guard + WBU raw-split siblings

**PROBE FIRST (the charter's load-bearing receipt):** empirically probe
`WildcardBindingUniverse` raw-split siblings (:2729-2734, :2891-2893,
:3599-3603, :4477-4480 + `replace('$','.')` at :2734/:2894/:3604) with a
sealed declaration named `A$B` — the receipt says FAIL-OPEN (a mis-segmented
simple name lets a namer silently escape the sealed-permits sweep). Never
assume decline-safety. Fix: join-aware declared simple name
(`typeContainingJoins`-normalized, the DeclaringFileResolution.matchInFile
pattern) at each site; cells per site.

**Mirror-primary member extraction (TextLayer13 METHOD replacement).**
javac's parsed member table (`JavacSourceSymbolIndex.members` /
`MemberTypes` — `$`-names native, join-free simple names) becomes the
PRIMARY method table for the INJECTION MINT path; the `\w+` METHOD
extraction stays for flag-off and shapes the mirror rejects
(the same three-layer order as phase B). **COUPLING (k424 receipt,
load-bearing):** surfacing `$`-name methods to the mint sites makes
`wildcardAdmitsConstructorShape`'s raw-split mis-segmentation REACHABLE —
the guard is REASSESSED in the SAME change (join-aware owner simple name,
the same normalization), and the k424 cell's refutation prose flips from
"never reaches the injection mint" to the mirror-table reality (the cell
keeps pinning the no-mint under the new mechanism). The top-level-only
constructor cut (`file.simpleTypeName()`) is reassessed against the k431
probe (declared nested constructors mint as method points — pre-existing,
ABSTAINED unless the mirror table makes the fix cheap and cell'd).
**Upstream-input-audits lens:** enumerate EVERY METHOD consumer (~15,
receipted untouched in PLAN-340-CR1) and classify: mint-path consumers get
the mirror table, non-mint consumers keep the textual table (a blanket swap
ripples into count-mint and proxy surfaces outside this charter — each
divergence receipted).

**Cells (RED-first):** (c1) `$`-name method visible via mirror → mints
(k424 flips); (c2) `$`-name constructor stays registry-only (the guard now
correctly segments); (c3) flag-off → k424's no-mint (degradation preserved);
(c4-c7) one cell per WBU sibling site (the fail-open probe shapes, RED if
the probe confirms); (c8) the k431 nested-constructor cell (pins the
disposition).

### 5.3 Phase D — mirror-primary scope consult

`JavacTask.analyze()` + Scope resolution (via the mirror's existing
`AdvisoryJavacNameAnswers`/`ElementReader` surfaces — established in-process
javac, parse-then-analyze discipline per the AGENTS gate ruling) becomes the
PRIMARY consult for same-unit nested-name resolution, replacing the
`sameCompilationUnitNestedName` textual lexical walk (MintArbitrationSameUnit)
at its consult point; the walk remains the degradation layer (flag-off,
mirror-unavailable). Closes the compact-unit dotted residual (the P16
empty-joins contract — `Compact$Outer$Markers` resolves natively through
javac). **Cells (RED-first):** (d1) the T4 compact-unit dotted shape
(`k434`-shaped, javaRelease=25) → DECLINE via the mirror; (d2) flag-off →
the walk's current answer (degradation preserved); (d3-d5) the k427/k428/
k412/k422 regression battery green under the mirror-primary path.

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
