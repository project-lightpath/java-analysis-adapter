# The Flag-Off Deployment Face of the Mirror's Degradation Channel (#421)

Status: ACCEPTED (owner ruling in the slice session, 2027-01-01: the
DD stands as the spec of record; the twins join the existing lane
file)
Deciders: @jordigilh
References: issues #421, #354 (parent), #420 (2a — the channel this
face deploys, PR #486), #302/DD-001 (javac-first resolution — the
accepted consequence this face pins), #410 (the snapshot fence),
#423/#424 (the 3b/4 boundary), #108 (the byte-identity class);
mirror-001 (the channel's DD — the flag-on face); PLAN-420 §1.3/§1.4
(the scope amendment and the never-join ruling); the frozen reference
tree `split-s2b @ 2232bdbe` (the SPECIFICATION — behaviors, fixture
shapes, assertion targets, never a cherry-pick source);
conventions-001, conventions-002; the Jep512LaunchProtocolFlagOffTest
precedent

## Changelog

- rev 1 (2027-01-01): the initial draft, DD-first (conventions-001
  rev 8): derive → adversarial review → owner ratification →
  implement.
- rev 2 (2027-01-01): the adversarial round's amendments — the
  sentinel cell drives the SHARED static helpers (never an in-body
  copy); revision-independent phrasing; the sootup probe receipts the
  AGENTS clause; b4's flag-on pin cites the live FEFT cell; the
  sentinel marked issue-derived; b5Off's sabotage targets named.
- rev 3 (2027-01-01): the ratification amendments — the twins JOIN
  the existing lane file (the owner ruling: the issue body's scope
  line, the landed FEFT :26987/:27097 pointers, and the ~30-line
  helper-reuse economy outweigh PLAN-420 §1.4's never-join line,
  which was 2a's PR-boundary discipline); the class-name open
  question closed; status flips to ACCEPTED.
- rev 4 (2027-01-01): the CodeRabbit round's amendments (PR #507,
  four Minor findings) — b5Off pins BOTH byte-identity halves in-row
  (the rendered JSON retains the minted facts; the false cross-cell
  claim removed); the scanner-free probe pins the flag to an ENABLED
  value (the CACHE assertion exercises insertion under any inherited
  state — the isolation rationale widens to cover both hazards); the
  fixture-local jakarta stubs stay (the reference's own b-cell shape;
  b4's javac-clean premise and b2's single-error premise require
  them); the save/restore mechanics gain the RETURNED-CAPTURE
  discipline (a rev-4 extension: the capture returns to the caller,
  the lifecycle field stays lifecycle-owned) and the
  restore-then-check post-lifecycle self-check.
- rev 5 (2027-01-01): the round-2 clarification — the opt-out
  contract's byte-identity is the Terminology's two halves; rendering
  formatting is lane-neutral (the same writer renders both lanes), so
  the whole-output golden the round demanded stays rejected (the
  Alternatives entry — a golden pins unrelated rendering churn).

## Context

Phase B (2a) landed the per-file compiled-state consult and the
degradation channel behind the `flpath.java.symbolindex` flag;
mirror-001 governs that flag-on face. The channel's flag-off
deployment face — what an opt-out deployment keeps, byte-identically —
is pinned only in the frozen reference tree: 2a's own flag-off file
(`MirrorCompileErrorDegradationFlagOffTest`) carries just the three
relocated k-arms. The b-family flag-off twins (b2/b4/b5Off/b6Off), the
scanner-free gate (`ScannerFreeDegradationGateTest`), and the #108
byte-identity cells are this slice. It is TEST-ONLY: every production
hunk it exercises belongs to 2a; every cell is a keep-behavior pin,
PASS pre- and post-implementation.

The #410 fence link: the fence is why the flag-on lane's disk-read
parity stays honest; flag-off, no mirror exists — the textual
scanner's capture IS the scan's view, and the fence cells (mirror-001's
b17) remain the flag-on pins — this face composes with the fence
trivially and never re-pins it.

## Terminology

- **The flag** — `flpath.java.symbolindex`; `false` opts the mirror
  out (`JSSI.of` returns before the build and before the CACHE
  insert).
- **The textual baseline** — the pre-Phase-B adapter behavior: the
  textual guards own every verdict, no mirror exists.
- **Byte-identity (the #108 class)** — flag-off output gains no key
  and loses no fact versus the textual baseline; an empty channel
  renders nothing.
- **Flag-off twins** — the flag-off counterparts of FEFT's flag-on
  b-cells; where the flag-on verdict moved (b1 declines; the
  benign-escape shape's earned lift admits), the twin pins the
  divergence, not the agreement.
- **Scanner-free shapes** — inputs that construct no scanner
  (BINARY_ARCHIVE input mode, a non-Spring framework, a
  caller-supplied non-bounded model).
- **Keep-behavior pin (KEEPER)** — a cell expected PASS pre- and
  post-implementation; its discrimination is receipted by the
  sabotage matrix (the named production line disabled → the cell
  fails → restored, quoted).
- **The sweep** — `JavacCompileErrorDegradation.files(context)`,
  gated by the shared scanner's existence (`sharedScanner == null ?
  List.of() : …`).

## The design

### The opt-out contract

Flag-off is not a degraded flag-on: the mirror never builds, every
consult answers from its absent-mirror lane, and the adapter's output
is byte-identical to the textual baseline (DD-001's accepted
consequence — a deployment that opts out keeps today's behavior
exactly). Byte-identity here is the Terminology's two halves — no key
gained, no fact lost; rendering formatting (whitespace, field order)
is lane-neutral — the same writer renders both lanes, so a formatting
change is never a flag-off defect, and the face pins no golden. Four
consequences, each pinned:

1. An error-shaped file (an undefined symbol beside a wildcard
   `@Inject`) MINTS through the textual path — flag-on's wholesale
   decline (b1) never fires without a mirror (b2).
2. The textual escape guard stays ARMED on the flag-off lane: a
   javac-clean benign-escape shape DECLINES flag-off, while flag-on
   the earned lift admits it (the live pin:
   `benignEscapeWildcardInjectAdmitsUnderTheMirror`, FEFT:19055) —
   the twin pins the divergence (b4).
3. The escape battery (the k368/k369/k370 shapes) declines under the
   textual guards — the armed guards own the verdicts (b6Off).
4. No degradation rows without the mirror: the
   `javacCompileErrorDegradedFiles` section stays ABSENT on
   error-shaped fixtures — the #108 byte-identity class (b5Off).

### The scanner-free gate

A scanner-free shape never builds the mirror at all: the sweep is
gated by the shared scanner's existence, so
`JavacCompileErrorDegradation.files(context)` never runs — the
reflection probe over `JavacSourceSymbolIndex.CACHE` holds NO entry
for the context (an unconditional call would build an empty-but-built
index — the class-contract contradiction), the rendered JSON carries
no degradation section, and the pre-existing `declinedDeclarations`
sibling gate stays empty (ScannerFreeDegradationGateTest). The probe
class pins the flag to an ENABLED value around the run (restoring the
incoming value after — the lane file's save/restore discipline, its
own static helpers): under an inherited `false`, `JSSI.of` returns
before the CACHE insert and the probe would pass vacuously — the pin
makes the insertion-exercising assertion unconditional.

### The flag-hygiene discipline

The suite runs JUnit-parallel; a property flip is safe only inside an
`@Isolated` + `SAME_THREAD` class (the Jep512 precedent). Every cell
uses a FRESH root, context, and scanner (`JSSI.of` reads the property
per call; the arbiter memos key per scanner instance). The save/restore
is REAL — the mechanics are static helpers whose CAPTURE RETURNS to
the caller (a rev-4 extension): `optOut()` returns the incoming
property value, `restore(incoming)` restores it; the lifecycle
methods keep their own capture in a field a test body never writes,
and a blind `clearProperty` would
destroy an externally-set value the suite borrowed the flag from. THE
RESTORE IS A CELL ASSERTION, never a comment: the sentinel cell drives
the SAME static helpers (a test body cannot re-trigger its own
`@BeforeEach`/`@AfterEach`, so an in-body copy would pin nothing) — it
plants a non-null incoming value, drives the real opt-out and restore,
and asserts the sentinel survived; its null arm clears the property
first and asserts the restore clears, never writes the literal
`"null"`. After every cell a single `@AfterEach` restores-then-checks:
the flag reads its pre-`@BeforeEach` value, for both null and
non-null starts — the sentinel's planted values never reach the
lifecycle capture.

### Placement

The twins join the existing flag-off lane,
`MirrorCompileErrorDegradationFlagOffTest` — the one-lane-one-file
shape the reference pins, reusing the landed helpers
(`write`/`analyzeQuarkus`/`injectionFacts`/`optOut`/`restoreFlag`).
PLAN-420 §1.4's "never join" line and the file's landed javadoc
boundary were 2a's PR-boundary discipline, superseded by the owner
ruling (the issue body's scope line, the landed FEFT :26987/:27097
pointers, and the helper-reuse economy); the javadoc's boundary line
is amended in the implementation diff, the supersession receipted in
its commit. The c3/m2Off (3b) and d2 (4) twins stay out — their
slices' own lanes. `ScannerFreeDegradationGateTest` stays its own
file (its isolation rationale covers both the CACHE-assertion race
and its own flag write — a concurrent unflagged mirror build, or an
inherited `false`, would make its assertion pass vacuously).

## Non-goals

- c3-FlagOff/m2Off → 3b (#423); d2-FlagOff → 4 (#424) — never here
  (PLAN-420 §1.4).
- The k421/k429/k430 relocation arms — 2a's, pinned in the existing
  flag-off file.
- Production-code changes of any kind — the slice is test-only.
- The flag-on face — mirror-001 owns it; FEFT's flag-on cells are
  untouched.
- The lane-uniformity inventory (mirror-001's Open question) — the
  flag-off cells are lane-independent by construction (no mirror, no
  clamp) and add nothing to it.
- No `scannerFor` overload, no FEFT harness change.

## Interfaces

- `flpath.java.symbolindex` — the consumed seam; the cells set and
  restore it.
- `javacCompileErrorDegradedFiles` — the conditional JSON section
  whose flag-off absence is the byte-identity pin.
- `JavacSourceSymbolIndex.CACHE` — the reflection probe seam
  (test-only coupling; a private-field rename breaks the cell —
  accepted, the reference's own shape).
- The flag-off lane file — it gains the four twins and the sentinel
  cell; 3b/4's twins (c3/m2Off/d2) never join it (their own lanes,
  their own slices).

## Alternatives considered

- **A new sibling flag-off class** — rejected at ratification: three
  owner-side texts name the existing lane file (the issue body's
  scope line, the merge-amendment comment, the landed FEFT
  :26987/:27097 pointers); joining reuses the landed helpers (~30
  lines, the addition budget); the reference's one-lane-one-file
  shape. PLAN-420 §1.4's never-join line was 2a's PR-boundary
  discipline — superseded in the implementation diff, receipted.
- **In-place flag-off gating inside FEFT** — rejected: the suite runs
  concurrently; a property flip is safe only inside `@Isolated` +
  `SAME_THREAD` (the §1.3 ruling).
- **A whole-output golden byte-comparison** — rejected: the #108 class
  pins per-key absence and fact-level verdicts — the discriminating
  observables; a golden file pins unrelated rendering churn.
- **Receipting the restore in prose** — rejected: the restore is
  asserted in a cell, never receipted in a comment.

## Requirements

1. Flag-off, an error-shaped file's wildcard admit MINTS through the
   textual path — the flag-on wholesale decline never fires without a
   mirror (b2).
2. Flag-off, a javac-clean benign-escape shape DECLINES through the
   armed textual guard — the flag-on earned lift never fires without
   a mirror (b4).
3. Flag-off, the escape battery's three shapes all DECLINE under the
   textual guards (b6Off).
4. Flag-off, no output gains a key and no expected fact is lost:
   `javacCompileErrorDegradedFiles` stays ABSENT while the rendered
   JSON retains the fixture's minted facts (b5Off) — the #108 class's
   two halves, both pinned in-row.
5. A scanner-free shape builds NO mirror cache entry and renders NO
   degradation section; the `declinedDeclarations` sibling gate stays
   empty; the probe pins the flag ENABLED around the run so the cache
   assertion exercises insertion under any inherited state
   (ScannerFree).
6. The flag opt-out never leaks: the incoming property value is
   restored verbatim — a null incoming is cleared, a set incoming is
   restored, never blindly cleared and never overwritten with a
   literal (sentinel cell, both arms); after every cell's lifecycle
   the flag reads its pre-`@BeforeEach` value, the restore and the
   check running as one `@AfterEach` (restore-then-check).
7. Property flips run only inside `@Isolated` + `SAME_THREAD` classes,
   fresh scanner per cell.
8. Every cell is a KEEPER (PASS pre- and post-implementation); each
   carries a named sabotage target (the production line whose
   disabling fails it) — the discrimination receipt, never vacuity.

## Acceptance cells

Battery: `MirrorCompileErrorDegradationFlagOffTest` (the four twins +
the sentinel cell) and `ScannerFreeDegradationGateTest`.

| Cell | Probe receipt → expected verdict |
|---|---|
| b2 | error-shaped host + wildcard `@Inject`, flag-off → ADMIT (fresh scanner; today's textual verdict) |
| b4 | javac-clean benign-escape host (a legal JLS 3.3 escape spelling), flag-off → DECLINE (the armed guard) |
| b6Off | the k368/k369/k370 escape battery, flag-off → all three DECLINE |
| b5Off | error-shaped host, flag-off, rendered JSON → the degradation key ABSENT AND the minted injection fact PRESENT (both byte-identity halves in-row; targets: the `JSSI.of` flag read, the writer's conditional section, the writer's fact serialization) |
| sentinel | non-null incoming planted → the real opt-out/restore helpers → the sentinel survives; null arm → cleared, never literal `"null"` (issue-derived, no reference counterpart) |
| scannerFree | flag pinned ENABLED around the run; BINARY_ARCHIVE + caller-supplied graph + non-bounded model → CACHE holds no entry, JSON key absent, `declinedDeclarations` empty |

Probes (empirical, never inspection): the KEEPER receipts (all cells
PASS pre- and post-implementation, quoted); the sabotage matrix (one
stash-run per cell, the named line disabled → the cell fails →
restored, quoted); the fixture compile probes (every positive-control
fixture probe-compiles with the fixture-local jakarta stubs on the
source path — b2 keeps its ONE deliberate error, b4 stays javac-clean;
the escape spellings decode legally, JLS 3.3; b6Off's hosts are
intrinsically non-compiling by shape — receipted, never claimed
clean); the sootup-tag probe for the scanner-free cell (AGENTS names
`SootUpBaseGraphProvider` direct as a carrying shape; the 2-arg
`analyze(context, graph)` never invokes the provider — the
construction is inert — but the run decides: a built JavaView means
the cell carries `@Tag("sootup")`); saga-detector zero src hits
outside one-line pointers.

## Open questions

None — rev 1's one question (the twins' class name) closed at
ratification: they join the existing lane file.

## Residuals

- The CACHE reflection probe is test-only seam-coupling — a private
  field rename breaks the cell; accepted, the reference's own shape.
- The sentinel cell drives the same static helpers the lifecycle
  methods use; 3b/4's lanes carry their own restore receipts.
- The twins pin the TEXTUAL verdicts, which stay coupled to the
  textual layer — a future change that moves a textual verdict moves
  the twins with it (that coupling is the point of the face).

## Budget, gates

Test-only; ceiling ~0.86k (the issue's budget). The figure predates
the 3b/4 carve-outs and 2a's k-relocation; the as-scoped expectation
is ~0.5k, the measured figure receipted in the PR body per the
harness-family precedent.
Gates: `make adapter-test`, `make java-lint`, `make adapter-coverage`
(85% floor), `make java25-e2e`, `make supply-chain-scan`, `make
license-inventory` — zero failures each, at the exact push HEAD.
Saga-detector zero; OCR pass at 0 (the corroboration-scoped exit per
the methodology). Stop condition: CodeRabbit approval; the owner
merges.
