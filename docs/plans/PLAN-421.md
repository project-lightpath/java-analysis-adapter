# PLAN-421 — S2b slice 2b: the flag-off arms

Issue #421 (stacked on merged 2a, `a7a8b8b8` = PR #486). Parent #354;
the frozen reference tree `split-s2b @ 2232bdbe` is the SPECIFICATION
(behaviors, fixture shapes, assertion targets), never a cherry-pick
source — every cell below is derived against current main.

## 0. Spec of record — mirror-002 (re-derived at ratification)

**READ `docs/design/mirror-002-flag-off-deployment-face.md` FIRST.** It
is the slice's DD — ACCEPTED (owner ruling in the slice session,
2027-01-01: the DD stands; the twins join the existing lane file). It
transcribes this section's coverage receipts into one spec of record:
the opt-out contract, the scanner-free gate, the flag-hygiene
discipline, the placement ruling. Where this plan and the DD disagree,
the DD governs. **READ
`docs/design/mirror-001-compiled-state-consult.md` SECOND.** It is the
flag-on lineage's design authority: the degradation lanes
(Terminology: flag-off, build-failed, release clamp, unseen, null
scanner), the seam (`MintArbitration.mirrorCompiledStateOf`), and the
degradation channel (`JavacCompileErrorDegradation` — "rows ride
their own conditional `javacCompileErrorDegradedFiles` JSON section,
never `diagnostics()`").

Coverage verdict (the pre-DD check, receipts — now carried by the DD):
- **Flag-off = today's textual behavior, byte-identically** — mirror-001
  The design §The seam ("degrade to today's textual behavior, never to
  fact loss, #211"); DD-001's accepted consequence (the cells' own
  framing: "Expected PASS pre- and post-fix"). The lineage's
  blindness-declines rule is DD-002.
- **No rows without a usable mirror; scanner-free shapes skip the sweep
  at the adapter's gate** — mirror-001 §The degradation channel;
  `JavacCompileErrorDegradation`'s javadoc on main (:12-19) receipts
  both gates; `JavaAnalysisAdapter:254-256` carries the landed ternary
  (PLAN-420 §1.1 row 7).
- **#108 byte-identity (no output may gain a key)** — the k156b class
  (FEFT:12515-12518); PLAN-420 §3 row 4 receipts the class against the
  writer's conditional section and the adapter's re-wrap.

No design delta exists in this slice: every cell pins a contract the
DD states (mirror-002, transcribing the ACCEPTED/RETROACTIVE
mirror-001/DD-001/002 receipts). Admission-001/002 and binding-001/002
govern the @Target/supplier seams — untouched here.

**The slice is TEST-ONLY and ALL-KEEPER.** 2a landed the production
surface; every 2b cell passes at HEAD and pins landed behavior (the
triage receipt: "Flag-off parity arms; test-only"). No GREEN commit
exists; discrimination is proven by the sabotage matrix (§3).

## 1. Scope

### 1.1 Cells riding `MirrorCompileErrorDegradationFlagOffTest`

The existing flag-off lane file (`@Isolated` + `SAME_THREAD`, the
Jep512LaunchProtocolFlagOffTest precedent; optOut/restore helpers
landed by 2a) gains, re-derived from the reference (its
`MirrorCompileErrorDegradationFlagOffTest` b2/b4/b5Off/b6Off arms):

| Cell | Pin (all flag-off: the property reads "false") |
|------|-----|
| `b2FlagOffErrorFileMintsThroughTheDegradationPath` | a COMPILED_ERRORS-shaped file (an undefined symbol beside the wildcard `@Inject`) MINTS through the TEXTUAL path — the flag-off twin of FEFT b1's decline |
| `b4FlagOffEscapeGuardStaysArmed` | a benign-escape file DECLINES through the armed textual guard (DD-002's blindness decline; the flag-off twin of retired b3) |
| `b6OffEscapeBatteryDeclinesUnderTheTextualGuards` | the k368c/k369c/k370c escape-battery hosts ALL decline under the armed textual guards |
| `b5OffNoDegradationRowsWithoutTheMirror` | the rendered facts JSON keeps the minted injection fact AND the `javacCompileErrorDegradedFiles` key stays ABSENT (the #108 class's two halves in-row; the k156b `Files.createTempFile` precedent) |
| `flagOptOutSaveRestoreRoundTripsTheIncomingValue` | the opt-out save/restore receipts in CELL ASSERTIONS, never a comment: the sentinel arm (an externally-set value survives optOut→restoreFlag) and the null arm (an originally-absent flag stays absent — no stray "false") |

Pairing receipts (the discriminating contract, never vacuous):
- b5Off pairs with FEFT b5 (flag-on, K116-partitioned via
  `Assumptions.assumeTrue(JSSI.enabled())`): the key PRESENT flag-on on
  the error arm, ABSENT flag-off. One arm without the other pins
  nothing.
- b2 pairs with FEFT b1; b4/b6Off pair with FEFT b6 (flag-on declines
  carrying mirror errors) and b15 (the always-run guard's flag-on pin).

Two receipted asymmetries (never "fixed" toward symmetry): the
scanner-free JSON carries no positive fact arm — its expected facts
are empty by construction (BINARY_ARCHIVE forbids source roots; the
empty model enriches nothing), so its no-fact-lost half is
vacuous-but-correct; and the b5Off pairing partner FEFT b5 SKIPS
under an ambient `false` (`Assumptions.assumeTrue(JSSI.enabled())`,
the sanctioned K116/K122 partition) — the flag-off lane PINS, the
flag-on lane SKIPS, both deliberately.

The #410 snapshot fence composes trivially with this lane: flag-off
there is no mirror, hence no compiled snapshot and no digest
comparison — the textual capture IS the scan's view; the fence's
disk-read parity (mirror-001 §The snapshot fence; FEFT b17/b20)
governs the flag-ON lane only. The lane-file javadoc carries this
one-line link so the parity asymmetry is receipted, not silent.

### 1.2 The new file: `ScannerFreeDegradationGateTest`

The reference's class verbatim-in-shape, re-derived against main
(verified API surface: `AnalysisGraph` record 7-arg canonical ctor;
`SemanticCallFactsJsonWriter.write(facts, null, out)`; the anon
`FrameworkModel` enrich-null shape):
- The scanner-free shape (BINARY_ARCHIVE input mode, caller-supplied
  graph, non-bounded empty model) reads NO scanner — the sweep must
  skip at the adapter's gate and the mirror must NEVER be built.
- The discriminating observable is the reflection probe over
  `JavacSourceSymbolIndex.CACHE` (WeakHashMap, context key; the test
  holds the strong reference): an unconditional `files(context)` call
  populates the cache with an EMPTY-but-BUILT index — the cache must
  hold NO entry.
- The JSON assert rides along: no `javacCompileErrorDegradedFiles` key
  (the #108 class), and `declinedDeclarations` stays empty (the
  pre-existing sibling gate).
- `@Isolated` + `SAME_THREAD` from birth (the reference's FIX_21
  receipt): the cache assert would pass VACUOUSLY if another class's
  property write landed mid-run — isolation removes the race — AND
  under an inherited `false` (JSSI.of returns before the CACHE
  insert). The class therefore pins the flag to an ENABLED value
  around the run and restores the incoming value after (its own
  static save/restore helpers, the lane file's discipline; a
  restore-then-check `@AfterEach` self-check pins leak-freedom).

### 1.3 NOT in this slice (boundaries)

- c3-FlagOff and m2Off → #423 (3b); d2-FlagOff → #424 (4). They never
  appear in this diff.
- The mirror-pinned flag-on cells, the ~43-cell lane-uniformity
  inventory (mirror-001 Open questions, owner ruling pending), and the
  sibling admission surfaces — all 2a/3b/follow-up territory. The 2b
  cells are lane-uniform TRIVIALLY (no mirror, no clamp sensitivity;
  mirror-001 Requirement 10 cannot fire on this lane).
- No production hunk. No `scannerFor` overload. No FEFT edit beyond
  nothing at all — FEFT is untouched.

## 2. Derivation receipts (reference → main deltas)

1. **Stubs kept.** The reference's flag-off b-cells all call
   `writeJakartaStubs`, and 2b's premises need them: b4's
   javac-clean premise and b2's single-deliberate-error premise
   require the jakarta types on the probe classpath (the reference's
   own green cells receipt the premise). b6Off/b5Off keep them for
   uniformity — their verdicts never depend on them (b6Off's hosts
   stay intrinsically non-compiling: the `x.Outer` static imports
   resolve nowhere). The k-arms' drop-the-stubs precedent does not
   apply: their shapes are intrinsically non-compiling. Fixtures
   otherwise keep the reference's spellings (the `\u0040` text-block
   escapes included).
2. **Helper names.** The reference's `injections(facts)` re-derives
   onto the landed `injectionFacts(facts)`; `analyzeQuarkus` and
   `write` are reused as-is; `writeJakartaStubs` joins as the class's
   own private helper (the reference's own shape, receipt 1).
3. **The lane-file javadoc is amended** — see §2.1 (RULED: join).

### 2.1 RULED at ratification — the lane file's membership: JOIN

Three owner-side texts name `MirrorCompileErrorDegradationFlagOffTest`
as the vehicle for b2/b4/b5Off/b6Off: the kickoff ("riding
MirrorCompileErrorDegradationFlagOffTest"), the issue body's scope
parenthetical ("(b2/b4/b5Off/b6Off/k421/k429/k430 relocated arms)"),
and the reference tree's layout; the landed FEFT javadoc
(:26987/:27097) points the b5-off arm at "the slice-2b flag-off lane".
Two 2a-era texts said the opposite: PLAN-420 §1.4 ("None of them ever
join the flag-off lane file 2a creates") and the landed file's
javadoc ("never join this file") — 2a's PR-boundary discipline,
superseded.

**Owner ruling (the slice session, 2027-01-01): the cells JOIN the
existing lane file.** The javadoc's boundary line is amended in the
same diff (b2/b4/b5Off/b6Off move from "never join" to members; the
3b/4 boundary — c3/m2Off/d2 never here — is kept verbatim), the
supersession receipted in the commit message. mirror-002's rev-3
Placement section carries the same ruling. Helper reuse
(`write`/`analyzeQuarkus`/`injectionFacts`/`optOut`/`restoreFlag`,
~30 lines) exists only under JOIN; `writeJakartaStubs` rides receipt
1's stub-kept ruling.

## 3. Probes (empirical, none by inspection)

1. **RED-classification:** every new cell at HEAD, quoted per cell
   (expected: ALL PASS — KEEPER). A cell that fails at HEAD is a
   finding, not a RED: the production contract it pins is absent or
   changed — escalate, never fix past.
2. **Sabotage matrix** (one stash-run per cell; the named defect each
   cell catches; quote the failing assertion, restore, re-green):
   - b2, b5Off: `JSSI.enabled()` forced true (the property read
     ignored) → the mirror runs flag-on → b2's admit dies to the
     wholesale decline; b5Off's key renders. Named defect: the lane
     consults a mirror it must not build.
   - b4, b6Off: OVER-DETERMINED (empirically corrected at EVIDENCE):
     single, pair, and triple neutralizations of the textual escape
     guards (unicodeEscapePresent; +unicodeEscapeOutsideImports;
     +unterminatedRelevantImportPresent) all leave the cells green —
     the declines ride the flag-independent arms (the AST-backed
     static-import parse; b4's raw-escaped annotation never mints
     through the textual occurrence layer). Named defect, corrected:
     the cells trip textual escape-decoding creep — a future
     text-layer change that decodes escapes mints the raw-escaped
     annotation and the count flips to ADMIT. CR round 1 sharpened b6Off:
     the fixture's holder is now RESOLVABLE (a field named Inject) —
     decoded, the hosts' imports resolve as field imports, so the
     escape arms alone carry the declines; the
     unicodeEscapePresent-neutralization stash-run flips the baseline
     assert (expected 0, was 3) — b6Off is single-arm discriminating.
     b4 keeps the over-determined form (its raw-escaped annotation
     never mints; the same decoding creep is its tripwire).
   - ScannerFree: the adapter ternary removed (unconditional
     `files(context)`) → the CACHE reflection assert fires — the
     enabled pin makes the stash-run discriminate under ANY
     inherited property state (the pin is the non-vacuity premise).
     Named defect: the sweep builds the mirror on scanner-free
     shapes (the reference's pre-fix defect).
   - save/restore: `restoreFlag` blindly `clearProperty`-ing → the
     sentinel arm fails; a missing null-guard → the null arm fails;
     the capture stored in the lifecycle-owned field (a body-called
     opt-out overwrites it) → the post-lifecycle self-check fires
     (the planted-value leak).
   - b5Off second arm: the writer rendering the key unconditionally →
     the assert fires (the conditional-section pin).
   - b5Off third arm: the writer dropping the framework-facts
     serialization flag-off → the positive fact assert fires (the
     no-fact-lost half — a writer emitting `{}` evades the
     key-absence check alone).
3. **API-surface probes** (compile-time; verified at plan time, re-run
   at RED): `AnalysisGraph` 7-arg record ctor; `write(facts, null,
   out)`; `JavacSourceSymbolIndex.CACHE` field name + `Map` type;
   `MethodSymbol` ("demo.App", "run", "()V") ctor.
4. **Fixture compile probes:** every positive-control fixture
   probe-compiles under the pinned JDK WITH the fixture-local jakarta
   stubs on the source path, where the shape claims
   "COMPILED_ERRORS-shaped" or legal-escape semantics (b2's undefined
   symbol is the ONE deliberate error — the stubs resolve the jakarta
   imports; b4's `\u0061ux` decodes to a legal identifier —
   javac-clean, the benign-escape premise). b6Off's hosts are
   intrinsically non-compiling by shape (the `x.Outer` static
   imports) — receipted, never claimed clean.
5. **Suite-parallelism receipt:** the lane file stays @Isolated +
   SAME_THREAD; the save/restore mechanics are static helpers whose
   capture RETURNS to the caller (the lifecycle field is
   lifecycle-owned — a test body never writes it); after each cell a
   single `@AfterEach` restores-then-checks: the flag reads its
   pre-`@BeforeEach` value, both null and non-null starts. The
   sentinel's planted values never touch the lifecycle capture, so
   the cell cannot leak them; the self-check, not the cell body,
   receipts the post-lifecycle state.
6. **saga-detector:** zero src hits outside one-line pointers.

## 4. TDD commit plan

- **RED_01:** the six new cells (five in the lane file + ScannerFree
  DegradationGateTest) + the javadoc amendment; all-KEEPER receipts
  quoted per cell (probe 1). The pre-commit lint probe runs first
  (standing practice).
- **GREEN:** none — receipted null (no production change, no failing
  cell). The null IS the receipt that the slice is test-only.
- **REFACTOR_01:** Form B (examined-and-cleared) — the batch grows
  test methods only; the metrics table lands in the commit message.
- **EVIDENCE_01:** gates, probes (the full §3 run), the sabotage
  receipts, the budget row.

## 5. Gates / acceptance / budget

Six gates EXIT 0 at the exact push HEAD (`make adapter-test`,
`make java-lint`, `make adapter-coverage` 85% floor, `make java25-e2e`,
`make supply-chain-scan`, `make license-inventory`), run remotely on
helios08 via git bundles (never path pushes; JDKs at
`~/.cache/project-lightpath/jdk-17.0.21.1+2` and `jdk-25.0.5.1+2`,
JAVA_HOME is the version dir; config hash verified per run).
saga-detector zero; OCR ensemble to 0 undispositioned
(ocr-gate-run.sh; corroboration-scoped exit) BEFORE the PR; the push
gate at zero actionable items. CodeRabbit: load the
coderabbit-review-loop skill by id FIRST before touching any finding.
The owner merges.

Budget: the issue's ~0.86k cell basis (size M, 0.3-1k); measured
estimate ~460 net (the four reference cells ≈ 220 + ScannerFree ≈ 130 +
save/restore cell ≈ 50 + javadoc ≈ 15 + the jakarta-stub helper ≈ 10) —
under budget, receipted in the PR body. Stop condition: CodeRabbit approval; the owner merges.

## 6. Ratification

Ratified in the slice session (2027-01-01, the owner's decision
cards): mirror-002 stands as the spec of record (this plan's §0
re-derived to point at it — the "no new DD" ruling superseded by the
later owner direction), and §2.1 rules JOIN. Everything else is
derivation. The DD-first flow (conventions-001 rev 8) is satisfied:
DD ratified, plan adjusted after, implementation next.
