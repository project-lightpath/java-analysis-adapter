# PLAN-423 — S2b slice 3b: the join-aware raw-split sweep + the c-family

Issue #423. Parent #354; register slice 7 (the #354 re-cut register
comment). Branch `split-s2b-3b`, cut from origin/main @ 596ee971.
The frozen reference tree `split-s2b @ 2232bdbe` is the SPECIFICATION
(behaviors, fixture shapes, assertion targets), never a cherry-pick
source; every cell below is derived against current main.

## 0. Spec of record

**READ `docs/design/universe-001-join-aware-segmentation.md` FIRST.**
It is the slice's DD. Where this plan and the DD disagree, the DD
governs. The plan holds sequencing, placement anchors, and the
mutant matrix — everything the DD excludes by conventions-002.

Coverage check (the DD-first preflight, receipts): binding-001/002
govern the @Target supplier family; mirror-001/002 the mirror's
compiled-state channel and its flag-off face; admission-001/002 the
sealed-admission lane; DD-001/002 javac-first resolution and the
fallback-lane declines. None covers the `$`-join segmentation
discipline or the Universe-ladder escape pins — the DD is new, area
`universe` (conventions-001's ledger gains the row with it).

## 1. Scope (derived)

| Item | Vehicle | Direction |
|---|---|---|
| `JoinAwareSegmentation` (new file) | `src/main/.../JoinAwareSegmentation.java` (reference shape, 107 lines) | the join-aware simple-name/dotted read; degradation to the raw split receipted |
| WBU site 1 | `everyNamingSiblingAdmits` (:2823) → `JoinAwareSegmentation.simpleName`/`dotted` | fail-open → fail-closed (c4 RED) |
| WBU site 2 | `siblingResolvesTo` (:2996) → join-aware | keep-pin (c5) |
| WBU site 3 | `permitsEntryIdentity` (:3724) → KEPT RAW + the site receipt | c6 pins the abstention; either join-aware arm would flip UNPROVABLE→SHADOWED |
| WBU site 4 | `cyclicPairWithOccurrence` (:4651) → `declarationChain` occurrence name + kind-gate-BEFORE-name reorder | c7 RED; c8/c8b/c8c pin the reorder |
| IMS guard | `wildcardAdmitsConstructorShape` (:53) → the `$`-boundary candidate set | c2 predicate arm RED; K119 receipt; unreachable-until-#422 dead code receipted at the site |
| FRS cut | the route method loop gains `method.name().equals(methodType.name())` | m3 RED |
| Universe-ladder escape pins | WSCUET cell only — ZERO production change | pin the facts-first ladder's answers: window 1 RESOLVES the imported type, window 3 ABSTAINS (both FLIPPED from the reference, receipts in the DD's cell table); window 2 NEVER asserted (the discovered fail-open, follow-up #519) |
| FEFT cells | c1, c2, c8, m3 | c1 = the textual-blindness KEEPER + the #422-flip receipt; c2 = predicate + e2e; c8 = registry double-mint (de-mirrored prose); m3 = route cut (RED on the textual loop, the METHOD-regex probe receipt) |
| k415/k423 mods | the stub-write + Inert-kind deltas | the cells' control arms stay lane-uniform on unclamped runtimes (the k352 in-scan-stubs precedent; attribution in the DD) |
| Flag-off twins | NEW file (OQ3: `ConstructorShapeDegradationFlagOffTest`), `@Isolated` + `SAME_THREAD`, own static save/restore helpers (returned capture + restore-then-check, PLAN-421's receipts) | c3-FlagOff + m2Off |
| GRC comment | `GeneratedRouteClassSurfaceMatrixTest:147` | the 4-line prose refresh |

Out (receipts in the DD's Non-goals): `MirrorMemberExtraction` and
its slicer cells (#422, v1.1); the k424 mirror-table javadoc flip
(#422); the m2 FLAG-ON family (2a, landed); the escaped-malformed-
STATIC fail-open's CLOSURE (follow-up #519 — the DD's OQ4); the
escape-guard family's own evolution (#403/#409, pre-existing).

The mirror-consult drop list (the DD's receipt): every reference
body that consults `MirrorMemberExtraction` re-derives to
`SourceMetadataScanner.methods(file)` — m3's route loop, c1/c2/c8's
member reads, m2Off's annotation block; the mirror-table prose
re-derives to the textual table with the #422-flip receipted
in-cell.

## 2. Placement anchors (by symbol, fixed at RED)

- **WSCUET** — the c-family lands at the cyclic/back-edge region's
  tail (after `backEdgeClauseTailKindChecked` :4432 or the file's
  final cell, preserving the reference's family grouping); the
  escape-guard cell joins it (the reference's own placement: file
  tail). Helpers reused: `root`/`write`/`abstains`/`seam`/`scanner`/
  `file`/`resolvedDeclaredName`/`registryCanonicals` (all verified on
  main); `JavacSourceSymbolIndex.of(...)` for the premise pins.
- **FEFT** — c1/c2/c8/m3 land adjacent to the k424 coupling
  (`k424DollarNameNestedConstructorStaysRegistryOnly` :25330, the
  k427 cell after it), preserving the reference's order (k424 … m3,
  c1, c2, c8). Helpers reused: `temp`/`quarkusRoot`/
  `writeSpringJakartaStubs`/`writeJakartaStubs`/`analyze`/`metadata`;
  the c2 reflection arm targets
  `wildcardAdmitsConstructorShape(boolean, String, String)` (the
  signature is unchanged by this slice).
- **Twins** — the new file; fixture shapes from the reference's
  `MirrorCompileErrorDegradationFlagOffTest` c3 (:485) / m2Off (:678)
  arms; the save/restore helpers mirror the 2b lane file's shape
  (returned capture; the sentinel discipline's own file-local twin
  rides ONLY if the OCR loop demands a leak pin — the 2b sentinel
  already pins the shared helper DISCIPLINE, not this file's copy).
- **WBU/IMS/FRS** — in place; `JoinAwareSegmentation` package-private,
  WBU-only consumers (the reference's PMD-forced placement).

## 3. TDD order (RED → GREEN → REFACTOR → EVIDENCE)

1. **RED_423_01** — all cells in, run at the pre-implementation tree:
   - RED arms (expected FAIL, quoted): c4 (raw split ⇒ sweep returns
     true past the non-admitting namer), c7 (raw level split ⇒
     SHADOWED over the cyclic CU), c8 (name-gate-first ⇒ guard FALSE +
     walk SHADOWED), c2 predicate arm (raw split ⇒ guard returns
     false for `A$B`), m3 (no cut ⇒ the constructor route mints).
   - KEEPER arms (expected PASS, quoted): c5, c6(a)/(b), c8b/c8c,
     the escape-guard windows 1 and 3 (verdicts per the DD's
     re-derived table — window 1 RESOLVES the imported type, window 3
     ABSTAINS; premise pins via the mirror's `errorCodesFor`; window
     2 NEVER asserted — the fail-open, #519), c1, c2's e2e arm,
     c8-FEFT, c3-FlagOff, m2Off, the k415/k423 mods (the cells stay
     green on the clamped lane; the stubs' lane-uniformity effect is
     receipted by the unclamped-runtimes question in the OCR/CR
     round), the GRC comment.
   - Any KEEPER observed RED is a finding, not a RED: stop, RCA,
     escalate — never fix past (PLAN-421's probe-1 discipline).
2. **GREEN_423_01** — the minimal production delta, per cell:
   `JoinAwareSegmentation` + WBU sites 1/2/4 + the IMS candidate set
   + the FRS cut. Site 3 gains ONLY its kept-raw receipt comment.
3. **REFACTOR_423_01** — Form A or B per the gate's diff-derived
   metrics (the batch-grown methods examined; the null receipted).
4. **EVIDENCE_423_01** — gates, the boundary probes, the mutant
   matrix, the budget row.

## 4. Boundary probes (the AGENTS mandate; scratch, receipts in EVIDENCE)

The segmentation arithmetic, probed empirically before commit:
empty rendering, single character, canonical-equal, package-less
suffix, single-segment suffix, MID-SEGMENT cut (`"uter$X$Y"` of
canonical `"pkg.Outer$X$Y"`), the literal-`$` name (`"A$B"` — the
name's own `$` is not a join). The candidate set: trailing-`$` tail
(empty segment), ordinal strip per segment (`Outer$1Inner$2Deep`),
the plain nested cut, the raw last-segment answer — all inside the
set. The escape spellings decode legally (JLS 3.3) — fixture compile
probes under the pinned Temurin 17.0.21.1.

## 5. Mutant/sabotage matrix (per cell, key-scoped)

| Cell | Mutant → observed kill |
|---|---|
| c4 | revert site 1 to the raw split → c4 fails (sweep true past the namer) |
| c5 | both segmentations keep TRUE — the kill is the reference's own null-receipt (fail-closed under the null-token arm AND the resolved hit); the stash-run reverts site 2 anyway and quotes the still-green cell |
| c6 | either join-aware arm at site 3 → c6(b) flips to SHADOWED — the FORBIDDEN flip is the mutant (the cell must stay UNPROVABLE under the kept-raw site; the mutant proves the pin discriminates) |
| c7 | revert site 4's chain read to the raw split → c7 fails (SHADOWED) |
| c8/c8b/c8c | swap the kind gate back after the name early-return → c8's guard arm fails (FALSE), c8b/c8c stay green (the reorder narrows exactly the javac-invalid shape) |
| escape-guard | no mutant (KEEPER of pre-existing behavior); the premise pins' stash-run: the sentinel guard disabled → window 3 flips (the pin's tripwire) |
| c1 | no mutant reachable (the guard is dead code on the textual table — receipted); the e2e no-mint rides k424's own pin |
| c2 | the predicate arm IS the mutant receipt: the pre-fix raw split is quoted RED in the cell; post-fix stash-run reverts the guard and re-observes the RED |
| c8-FEFT | the registry mint is pre-existing (k352's own M5 receipt); the wildcard-decline arm reverts via the guard → the arm fails |
| m3 | delete the FRS cut → the constructor route mints; the genuine-method control stays green |
| c3-FlagOff | the flag pinned ENABLED around the run (the vacuity guard, PLAN-421's ScannerFree discipline) |
| m2Off | `JSSI.enabled()` forced true → the mirror runs → the admit dies to the flag-on decline (the 2b b2 sabotage twin) |
| GRC | prose-only; no cell |

## 6. Gates

Six, all EXIT 0 at the exact push HEAD, JAVA_HOME pinned to
`~/.cache/project-lightpath/jdk-17.0.21.1+2/Contents/Home` (the
recipe does not pin it; the ambient JDK fires the 43-cell
lane-uniformity inventory as a false failure): `make adapter-test`,
`make java-lint` (the baseline RE-DERIVED — the WBU GodClass/CC
metrics shift with the site call pairs, the reference's own GREEN
receipt), `make adapter-coverage` (85% floor), `make java25-e2e`,
`make supply-chain-scan`, `make license-inventory`.
Baseline: FEFT verified green serially under the pinned JDK
(612/612, 2027-01-01); a clean full `make adapter-test` at the
pre-implementation tree before RED (the environment receipt; the
10-minute foreground cap does not fit the suite — run it in the
background or remotely). saga-detector zero before every push; the
OCR ensemble push gate (`ensemble-concurrent.sh`, 4 runs,
corroboration-scoped exit at zero new actionable) BEFORE the PR is
created; preemption charter + area-chartered fixture passes; then
`@coderabbitai full review` — `skill({id: "coderabbit-review-loop"})`
loaded FIRST before touching any finding. The owner merges.

## 7. Budget

Main ~330 (JoinAwareSegmentation 107 + the sites + the guard + the
cut + the k415/k423 mods + the comment); cells ~0.6-0.8k measured
basis (the reference's RED_04: 545 lines + the re-derivation
deltas; the issue's ~1,130 figure predates the m2 carve-outs);
ceiling ~1.46k; the measured figure is receipted in the PR body.
Stop condition: CodeRabbit approval; the owner merges.

## 8. Ratification vehicle

The DD posts to #423 for ratification with OQ1 (c1's flip ownership
→ #422), OQ2 (the k415/k423 mods' vehicle — the stub-write +
Inert-kind deltas, lane-uniformity attribution), OQ3 (the twins'
lane file name), OQ4 (the window-2 fail-open's priority, follow-up
#519). Implementation begins only on the ratification ruling
(conventions-001 rev 8).
