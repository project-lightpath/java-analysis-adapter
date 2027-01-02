# The Join-Aware Segmentation of `$`-Bearing Renderings (#423)

Status: DRAFT (owner ratification pending on issue #423)
Deciders: @jordigilh
References: issues #423, #354 (parent), #422 (the mirror-primary member
table — the deferred coupling), #302/DD-001 (the K119 tracker),
#403/#409 (the escape-family residuals), #425 (the javac-first
import-resolution consult — the facts-first lane this design pins),
mirror-001/mirror-002 (the flag-off lane discipline the twins ride);
PLAN-354 §5.2 (the original Phase-C text, in the frozen reference
tree), PLAN-420 §1.4/§2.1 (the register split and the m2 ruling),
PLAN-421 (the 2b receipts: the returned-capture save/restore, the
restore-then-check lifecycle); the frozen reference tree
`split-s2b @ 2232bdbe` (the SPECIFICATION — behaviors, fixture shapes,
assertion targets, never a cherry-pick source); conventions-001,
conventions-002; JLS 3.3, 3.8, 6.4.1, 7.5.1

## Changelog

- rev 1 (2027-01-01): the initial draft, DD-first (conventions-001
  rev 8): derive → adversarial review → owner ratification →
  implement. Mints the `universe` area (conventions-001's ledger
  gains the row at ratification).
- rev 2 (2027-01-01): the adversarial review's amendments — the
  escape windows re-derived per-window from the facts-first main
  (window 1 RESOLVES, window 3 ABSTAINS — the reference's
  assertions flip, both receipts in the cell table); window 2
  re-scoped from a pin to a DISCOVERED DEFECT (the escaped
  malformed STATIC import fails open — the static-shaped sentinel
  gap, follow-up #519, never pinned by a cell here); OQ2's false
  premise replaced (the k415/k423 cell deltas are the stub-write +
  Inert-kind mods, attributed below); the mirror-consult drop list
  for the FEFT/twin cells; the java-lint baseline re-derivation
  line item; revision-independent phrasing; the budget restated on
  the reference's measured basis.
- rev 3 (2027-01-02): the CodeRabbit round's amendment — the kind
  gate's consumer-side contract completed: the implements-context
  consult skips the rung's final gate WITH its kind gate, so the
  consumer re-applies BOTH; a kind-COMPATIBLE final class tail
  (a class extends a final class) rejects the edge fail-closed
  (c8d, the join-aware name no longer reaching the identity
  consult's final rejection through the accidental raw-split name
  match). The TYPE-PARAMETER tail joins the same contract (c8e,
  a later round's catch): a tail naming the superclass's own type
  parameter abstains at the rung's type-parameter gate and the
  consumer re-applies that rejection too; the classpath shape
  stays unchecked. A further round widened the tp rejection to
  the full JLS 6.3 in-scope set (c8f): a tail naming an
  ENCLOSING class level's parameter abstains at the rung's
  per-level walk and the consumer re-applies it across the whole
  enclosing chain — the member-first interleave preserved
  structurally (the re-check fires only when nothing bound the
  tail; a member shadowing the parameter keeps the legal
  binding's answer).

## Context

Three consumers segment declaration renderings — strings that mix
package dots, nesting-join `$`s, and legal literal-`$` identifier
characters (JLS 3.8) — with a raw
`Math.max(lastIndexOf('$'), lastIndexOf('.'))` split and a
`replace('$','.')` construction:

1. `WildcardBindingUniverse` — four sites (the sibling sweep's naming
   gate, the sibling resolution gate, the permits-entry identity, the
   cyclic-pair occurrence name). The reference probe receipts the
   split FAIL-OPEN here: a top-level `sealed class A$B` mis-segments
   to `B`, and a TRUE namer silently escapes the sealed-permits sweep
   (a fabricated DEFINITE admit — the primary bug class).
2. `InjectionMemberScanning.wildcardAdmitsConstructorShape` — the
   K119 constructor cut. The raw split mis-segments a `$`-named owner
   (`demo.Dollar$A$B` yields `B`, not `A$B`), so the cut misses the
   constructor shape it exists to decline.
3. `FrameworkRouteScanning` — no constructor cut at all: a
   target-invalid `@GET` on a constructor mints a route.

The reference tree landed the join-aware fix at every site
(`JoinAwareSegmentation`, extracted for PMD placement) plus the route
cut; the mirror-PRIMARY member extraction that makes the injection
guard's mis-segmentation REACHABLE is a separate register slice
(#422, milestone v1.1) — on the textual table the guard is
unreachable dead code, receipted (the PLAN-354 §5.2 pre-named
fallback scope: shape-guard + WBU only).

The Universe ladder's import consults are FACTS-FIRST on this tree
(`PermitsAstIndex.importFacts` — the javac-parse matcher decodes
unicode escapes, #417/#425): the reference's always-run
`unicodeEscapePresent` declines at the import-minted rungs were
superseded by the sentinel and never-admitted gates plus the decoded
facts. Per window, the mechanism that now carries it:

- **The escaped single-type import** (window 1) — the facts arm of
  `singleTypeImportFqns` carries the DECODED spelling, so the
  single-type rung resolves the imported type on a COMPILED_CLEAN
  file (never the same-package namesake). The reference's abstain is
  stale: the supersession CLOSED this window's blind spot.
- **The escaped import CLASH** (window 3) — the same facts arm feeds
  `rungGuardsAbstain`'s clash loop (`importedName ≠ matchFqn` →
  abstain): the same-CU rung ABSTAINS over the error-typed CU. The
  #403 "one-segment blindness" residual the reference receipted for
  this window was CLOSED on the ladder by the same supersession.
- **The escaped malformed STATIC import** (window 2) — NOT covered:
  `malformedStaticImportReasons` reads the raw masked source (its
  javadoc registers the unicode-escape residual family), and
  `singleTypeShapedSentinelPresent` requires `!staticImport` — the
  facts lane sees the shape (`staticImport=true, errorSentinel=true`)
  but no gate consumes it, so the same-package rung fails OPEN: a
  fabricated DEFINITE over javac-rejected source. A DISCOVERED
  DEFECT (the review's probe receipt), pre-existing on main —
  follow-up #519 owns the closure; this design neither pins the
  fail-open nor fixes it (the escape-guard family is a Non-goal).

The escape-family residuals at the ladder (#403/#409) are
pre-existing; the two CLOSED windows pin current behavior, the open
one routes to its tracker.

## Terminology

- **Rendering** — the string form of a resolved declaration:
  `resolved.declaredName()` (the declared-name rendering) or `level`
  (the occurrence-level rendering).
- **Nesting join** — a `$` BETWEEN rendering segments (package to
  type, outer type to nested). A `$` INSIDE a simple name (a legal
  JLS 3.8 identifier character) is never a join.
- **Join-normalization** —
  `DeclaringFileResolution.joinNormalized`: only TRUE nesting-join
  positions convert `$`→`.`; a rendering equal to the canonical
  rendering converts exactly; a SUFFIX inherits the canonical's joins
  shifted into its own coordinates; any other constructed rendering
  degrades to the raw `replace('$','.')`.
- **The raw split** — `Math.max(lastIndexOf('$'), lastIndexOf('.'))`
  + 1: mis-segments a literal-`$` simple name (yields `B` for `A$B`).
- **K119 class** — the identification-by-simple-name over-approximation:
  a genuine METHOD sharing the owner's simple name declines with the
  constructor (decline direction, the safe direction; tracker #302).
- **Sentinel** — a single-type-shaped compile-error import whose name
  is unrecoverable; the ladder abstains fail-closed on it.
- **KEEPER** — a cell expected PASS pre- and post-implementation;
  discrimination receipted by the sabotage/mutant matrix.

## The design

### The join-aware segmentation (JoinAwareSegmentation)

**Simple name.** The declared type's own name never contains a
nesting join (joins exist only between rendering segments), so the
simple name is read from the DECLARATION — the innermost type at the
declaration start — which is join-free by construction and
`$`-native. Degradation: when no textual declaration matches the
start (a constructed rendering), the raw split stands. Local-class
ordinals (`Nested$1L` renders segment `1L`, declared name `L`) read
the declared name — the javac-correct segment; the flip direction is
fail-closed (a previously-escaping namer now applies its admission
predicate).

**Dotted spelling.** Join positions are indexed in the CANONICAL
rendering's coordinates (`typeContaining` at the declaration start).
Three cases: canonical-equal converts exactly; a SUFFIX of the
canonical rendering shifts every canonical join uniformly into the
suffix's own coordinates (a join cut off by the suffix start drops; a
mis-shifted join landing on a non-`$` character is inert); anything
else keeps the raw replace. The empty rendering is guarded.

**WBU site 3 (permits-entry identity) stays RAW.** The
mis-segmented spellings are themselves the fail-closed mechanism
behind the pinned abstention: either join-aware arm would flip the
compiling `$`-sealed twin from UNPROVABLE to a definite SHADOWED —
the silent verdict flip the pin forbids. The disposition is
receipted at the site; the join-aware fix plus the pin's
re-ratification ride together as an owner follow-up.

**WBU site 4 (cyclic-pair occurrence name).** The occurrence name
reads the DECLARATION CHAIN's innermost declared name (raw-split
fallback only when the chain is empty); the recovered cycle then
fails CLOSED (UNPROVABLE over the error-typed cyclic CU), never a
false not-cyclic. The back-edge KIND check runs BEFORE the
occurrence-name early return: the join-aware name (`B$X`) no longer
matches a plain back-edge spelling (`extends B`), so a name gate
running first would answer not-cyclic before the kind gate can
reject a javac-invalid `interface Base extends B` with a CLASS-valued
B; an INTERFACE-valued back edge stays kind-compatible and keeps the
legal verdict.

### The join-aware candidate set (InjectionMemberScanning)

A rendering's true nesting joins are not recoverable from the string
alone (`Dollar$A$B` the literal name renders identically to Dollar's
nested `A$B`), so EVERY `$`-boundary suffix of the post-package tail
is admitted as a possible simple name — the plain nested cut and the
raw last-segment answer stay inside the set; the K119 local-ordinal
strip is preserved per segment. An empty member name is never
constructor-shaped (the trailing-`$` boundary). A genuine method
named like any possible simple-name segment declines the WILDCARD arm
only — the K119 over-approximation, decline direction, tracker #302.
The string-only shape is fixed: the owner rendering arrives without
its declaring file. On the TEXTUAL member table the guard is
unreachable (the extraction never emits `$`-containing member names
— the k424 refutation receipt); it becomes reachable when the
mirror-primary table lands (#422).

### The constructor-shape cut (FrameworkRouteScanning)

A route method named like its innermost owner's simple name declines
(route suppression, miss-direction): a target-invalid `@GET` on a
constructor must not mint a route. The same K119 over-approximation
and decline-direction trade as the injection site. Kind pairing:
`methodType.name()` is the occurrence's innermost declared type.

### The Universe-ladder escape pins

The ladder's import consults are facts-first (decoded escapes) with
fail-closed abstains (sentinels, malformed-import retention,
never-admitted entries); the STRUCTURAL rungs are never declined on
escape-bearing files. Pinned windows, as the facts-first ladder
answers them: (1) an escaped single-type import RESOLVES the
imported type (the decoded facts arm, never the same-package
namesake) on a COMPILED_CLEAN file; (2) the escaped malformed STATIC
import is the discovered fail-open — never pinned here, tracker
#519; (3) an escaped import CLASHING with a same-CU namesake
ABSTAINS — the decoded facts feed the clash guard, which rejects the
import-versus-match mismatch over the error-typed CU (the reference's
same-CU-hit-stands residual was closed by the supersession).

### The flag-off twins (c3-FlagOff, m2Off)

Flag-off is the textual baseline byte-identically (mirror-002's
opt-out contract). c3 pins the k424 no-mint preserved flag-off: a
`$`-name member stays textually invisible with the mirror opted out
(the degradation twin of the extraction-blindness residual — the
twin pins the divergence that #422's flip will widen). m2Off pins
the m2 flag-off twin: a wildcard `@Produces` on a COMPILED_ERRORS
file KEEPS the degradation admit with the mirror opted out (the
flag-on consult never fires without a mirror). Property flips run
only inside an `@Isolated` + `SAME_THREAD` class; the save/restore is
the returned-capture discipline (the capture returns to the caller;
the lifecycle field stays lifecycle-owned) with a restore-then-check
`@AfterEach` (PLAN-421's receipts). Placement: mirror-002's Placement
ruling reserves 3b's twins for their OWN lane file — never the 2b
file — carrying their own static save/restore helpers.

## Non-goals

- The mirror-primary member extraction (`MirrorMemberExtraction`,
  its slicer cells, the three mint-path consumer swaps, and the
  k424 javadoc's mirror-table flip) — register slice #422
  (milestone v1.1). This design's injection guard is receipted
  unreachable-until-#422 dead code on the textual table.
- The m2 FLAG-ON family — landed with 2a (PR #486; PLAN-420 §2.1);
  m2c/m2d retired at the #425 merge, m2e re-derived as the null-lane
  discriminator.
- The escaped-malformed-STATIC fail-open's CLOSURE — follow-up
  #519 (a facts-first static-sentinel gate, escape-guard-family
  production work); this design only receipts the defect.
- The escape-guard family's own evolution — the #403/#409 consult
  family and the ladder's gates are pre-existing; this design PINS
  the two closed windows.
- The Universe ladder's rung order, the permits-entry join-aware fix
  (rides with its pin's re-ratification as an owner follow-up), and
  any `scannerFor` overload.

## Interfaces

- `JoinAwareSegmentation.simpleName(file, declarationStart,
  rendering)` / `.dotted(...)` — package-private, WBU-only consumers.
- `wildcardAdmitsConstructorShape(boolean, String, String)` —
  unchanged signature; behavior narrows (join-aware candidate set).
- `FrameworkRouteScanning`'s method loop — the constructor cut; no
  signature change.
- The flag-off lane file for the twins — NEW, `@Isolated` +
  `SAME_THREAD`, its own optOut/restore static helpers.
- `declaredName()`/`level` renderings — consumed read-only; the
  declared-name read consults `SourceMetadataScanner.innermostType`
  and `typeContaining`/`typeContainingJoins` (existing seams).

## Alternatives considered

- **Fixing WBU site 3 join-aware too** — rejected: either arm
  silently flips a pinned UNPROVABLE to a definite; the kept-raw
  disposition is receipted at the site.
- **Name gate before the kind gate at the cyclic pair** — rejected:
  the join-aware name no longer matches the plain back-edge spelling;
  kind-first rejects exactly the javac-invalid shape.
- **Extending the guard to the registry path** — rejected: the K119
  ruling keeps the constructor mint REGISTRY-ONLY; the cut declines
  the WILDCARD arm only.
- **Landing the twins into the 2b lane file** — rejected: mirror-002
  rev-3's Placement ruling (their own lanes, their own slices);
  supersession needs a fresh owner ruling.
- **Re-opening the escape guard family** — rejected: the facts-first
  consults superseded the reference's always-run declines; the cells
  pin current behavior (the issue's own pitfall direction).

## Requirements

1. A sibling that NAMES a `$`-named sealed declaration never escapes
   the sealed-permits sweep (site 1, join-aware).
2. The sibling resolution gate keeps flipping (fail-closed) under
   both segmentations (site 2, keep-pin).
3. The permits-entry identity keeps its raw split; both `$`-sealed
   shapes abstain (site 3, receipted kept-raw).
4. A `$`-named occurrence's direct cyclic pair abstains — never a
   false not-cyclic over the error-typed CU (site 4, join-aware chain
   read).
5. The kind gate precedes the occurrence-name early return: a
   class-valued back edge rejects the whole edge (UNPROVABLE); an
   interface-valued one keeps the legal SHADOWED; the plain-named
   control keeps TRUE under both orders; and a kind-COMPATIBLE
   FINAL class tail rejects the edge too (the consumer re-applies
   the rung's skipped final gate — c8d) while the non-final control
   keeps its SHADOWED.
6. The wildcard constructor cut admits every `$`-boundary suffix of
   the post-package tail as a possible simple name (K119
   over-approximation, decline direction, tracker #302); the empty
   member name never matches.
7. A route method named like its innermost owner declines — no
   constructor route (miss-direction); genuine methods keep their
   routes.
8. The escape windows pin the facts-first ladder's answers: window 1
   RESOLVES the imported type (decoded facts, clean file); window 3
   ABSTAINS (the clash guard's decoded mismatch over the error-typed
   CU); the canonical-spelled control keeps its hit; each premise
   (clean/error-typed) is pinned in-row via the mirror's
   `errorCodesFor`. Window 2 is the receipted fail-open (#519) —
   never asserted as expected behavior.
9. Flag-off: `$`-name members stay textually invisible (c3); the
   error-file wildcard `@Produces` keeps the degradation admit
   (m2Off); the opt-out save/restore round-trips the incoming value
   (returned capture, restore-then-check).
10. Every cell is discriminating: RED arms quote the pre-fix
    failure; KEEPER arms carry the sabotage/mutant receipt; every
    positive-control fixture probe-compiles under the pinned JDK
    (deliberate errors receipted).

## Acceptance cells

Batteries: `WildcardSameCompilationUnitExtendsTest` (c4–c8c + the
escape-guard cell), `FrameworkEntrypointFactsTest` (c1, c2, c8, m3,
the k415/k423 mods), the new flag-off lane file (c3, m2Off), the
`GeneratedRouteClassSurfaceMatrixTest` comment. Fixture shapes and
assertion TARGETS derive from the reference; every ASSERTION the
facts-first supersession flipped carries its flip receipt in-row.

| Cell | Probe receipt → expected verdict |
|---|---|
| c4 | `$`-sealed sibling sweep: the reflection-invoked `everyNamingSiblingAdmits` returns FALSE past a non-admitting namer (RED: the raw split yields `B`, the sweep returns true — the FAIL-OPEN) |
| c5 | `siblingResolvesTo` keeps flipping (TRUE) under both segmentations (KEEPER; the null-token arm pre-fix, the resolved hit post-fix) |
| c6 | both `$`-sealed permits shapes abstain end-to-end — (a) the error-typed CU, (b) the compiling permitted-only twin where the plain twin resolves SHADOWED (KEEPER; either join-aware arm would flip (b) — the silent flip the pin forbids) |
| c7 | `$`-named occurrence's direct cyclic pair → UNPROVABLE (RED: the raw level split misses the cycle and answers SHADOWED — the FAIL-OPEN) |
| c8/c8b/c8c | kind gate before the name early return: class-valued B ⇒ guard TRUE + walk UNPROVABLE (RED: FALSE + SHADOWED); interface-valued B ⇒ guard FALSE + walk SHADOWED; plain-named control ⇒ TRUE under both orders |
| c8d | the FINAL-tail rejection: a kind-compatible final class tail ⇒ UNPROVABLE (RED: SHADOWED — the false DEFINITE the raw-split name match used to catch); the non-final control keeps SHADOWED; premise pin: javac's cant.inherit.from.final |
| c8e | the TYPE-PARAMETER tail rejection: a tail naming the superclass's own type parameter ⇒ UNPROVABLE (RED: SHADOWED); the classpath-shaped control keeps the registered residual's not-cyclic |
| c8f | the ENCLOSING type-parameter tail rejection: a tail naming an enclosing class's parameter (the JLS 6.3 in-scope set) ⇒ UNPROVABLE (RED: SHADOWED); the member-shadows-parameter control keeps the legal binding's answer (the member-first interleave preserved structurally) |
| escape-guard | window (1): the escaped import RESOLVES the IMPORTED type + the javac-clean premise pin — FLIPPED from the reference's abstain by the facts-first supersession, receipted; window (3): the clash ABSTAINS + the error premise pin — FLIPPED from the reference's standing same-CU hit, receipted (the #403 one-segment residual closed on the ladder); canonical-spelled control keeps the hit. Window (2) is NEVER asserted (the fail-open, #519) |
| c1 | a legal `$`-name METHOD stays textually invisible (no-mint KEEPER; the extraction-blindness residual — the pin flips to a mint when #422 lands, receipted in the cell) |
| c2 | predicate arm: the guard cuts `A$B` of `demo.Dollar$A$B` (RED: the raw split yields `B` and returns false) and keeps cutting the plain `Inner352c` shape; e2e arm: zero `A$B#A$B` wildcard facts both directions + the genuine-method control admits |
| c8-FEFT | the registry path keeps the `Inner352c#Inner352c` method-shaped double-mint; zero `#<init>` facts; the WILDCARD twin declines the constructor shape while the genuine nested method admits |
| m3 | a target-invalid `@GET` on a constructor never mints a route (RED arm — the plain-named constructor DOES enter the textual route loop, the METHOD-regex probe receipt); the genuine method's route stands |
| c3-FlagOff | flag-off, `$`-name member: no mint; genuine method control keeps its admit |
| m2Off | flag-off, wildcard `@Produces` on a COMPILED_ERRORS file: the degradation admit STANDS (the flag-on consult never fires without a mirror) |
| k415/k423 mods | the stub-write + Inert-kind deltas the reference carries (attribution below) — the cells' control arms stay lane-uniform on unclamped runtimes |
| GRC | the `AnnotationSurfaceWildcard` citation comment's prose refresh (the reference's REFACTOR_22 drift, provenance receipted) |

**The mirror-consult drop list** (the reference bodies consult
`MirrorMemberExtraction`; the extraction is #422's): every such
consult re-derives to `SourceMetadataScanner.methods(file)` — m3's
route loop, c1/c2/c8's member reads, m2Off's annotation block. The
prose that names the mirror table re-derives to the textual table
with the #422-flip receipted in-cell (c1, c8-FEFT).

**The k415/k423 mods, attributed:** the reference cells call
`writeJakartaStubs(root)` (k423) and additionally declare `Inert`
as an `interface` (k415); the mainline cells predate Phase B and
carry neither. The mechanism, pinned: the quarkus k-lane analyzes
at release 21, so under the pinned JDK 17 the mirror clamps
(`releaseClamped` → NOT_COMPILED) and the cells pass on the
degraded TEXTUAL lane; on an unclamped JDK 21+ runtime the mirror
compiles the fixture, the unresolvable jakarta imports error every
host file, and the compiled-state consult's wholesale decline kills
the cells' CONTROL arms (the lane-uniformity failure class). The
stub writes make the fixtures COMPILED_CLEAN, keeping the cells
lane-uniform (the k352 in-scan-stubs receipt is the landed
precedent; `writeJakartaStubs`'s javadoc states the contract). The
mods land here per the issue body's Contracts line.

Probes: the §"Probe first" discipline — the RED arms ARE the
fail-open probes (c4/c7/c8 observed RED at the pre-fix tree,
quoted); the mutant/sabotage matrix per KEEPER; fixture compile
probes under the pinned Temurin 17.0.21.1 (the escape spellings
decode legally, JLS 3.3); the boundary probes for the segmentation
arithmetic (canonical-equal, package-less suffix, single-segment
suffix, mid-segment cut, empty rendering, the literal-`$` name);
the suite-parallelism receipt for the twins' lane.

## Open questions

- **OQ1 — c1's flip ownership.** c1 lands here as the textual-blindness
  KEEPER; its mirror-table flip (the `$`-name method minting) is #422's
  product. Confirm the flip's cell mod rides #422 (register rule 3,
  cell ownership by method name) and this slice carries only the
  pre-flip pin.
- **OQ2 — the k415/k423 mods' vehicle.** The deltas are attributed
  above (stub-write + Inert-kind, the lane-uniformity mechanism);
  the issue body's Contracts line says they ride here. Confirm the
  attribution and the vehicle, or rule the mods to the slice that
  owns the lane they ride.
- **OQ3 — the twins' lane file name.** mirror-002 reserves 3b's twins
  for their own file; propose
  `ConstructorShapeDegradationFlagOffTest` (name at ratification).
- **OQ4 — the window-2 fail-open's priority.** The escaped-malformed-
  STATIC fail-open is receipted to follow-up #519 (decline-first:
  no production change here). Rule whether it stays a follow-up or
  is pulled into a nearer slice — the class is the primary bug
  class, but the shape requires an escaped keyword in an on-demand
  static import, a contrived-input window.

## Residuals

- The K119 over-approximation (a genuine method sharing the owner's
  simple name declines) — decline direction, receipted on this issue,
  tracker #302.
- The null/empty occurrence-chain fallback keeps the raw split: a
  back-edge name matching the raw-fallback segment fails closed, but
  an UNMATCHED one whose resolved tail is kind-compatible or
  unresolved keeps the pre-fix not-cyclic — the degradation,
  fail-open for that constructed-rendering shape.
- The injection guard is unreachable dead code until #422 lands
  (textual extraction never emits `$`-names) — receipted at the site.
- The permits-entry kept-raw disposition (site 3) — the join-aware fix
  rides with the pin's re-ratification (owner follow-up).
- The escaped-malformed-STATIC fail-open (window 2) — pre-existing,
  discovered by this design's review; follow-up #519 owns the
  closure. Never pinned here.
- The #403/#409 escape-family residuals at the ladder beyond the
  three windows — pre-existing; the two closed windows pin the
  facts-first answers.
- The c1 extraction blindness (a legal `$`-name method is invisible)
  — the false-negative direction, safe per AGENTS; #422 closes it.
- The constructor-shape cut covers the ROUTE lane (and the injection
  mint path); the ENTRYPOINT lane iterates the same textual member
  table uncut — a target-invalid entrypoint annotation on a
  constructor would mint there. Unreachable on the MVP's compiling
  input (no compiling application annotates a constructor with a
  METHOD-targeted annotation); the parity gap is a follow-up.

## Budget, gates

Main ~330 (JoinAwareSegmentation 107 + the four WBU sites + the IMS
guard + the FRS cut + the k415/k423 mods + the GRC comment); cells
measured from the reference's own landed additions (RED_04: 545 test
lines — FEFT ~227, WSCUET ~265, flag-off ~53) plus the re-derivation
deltas (the twins' own-file helpers, the escape-cell premise pins):
expectation ~0.6-0.8k, under the issue's ~1.46k ceiling — the issue's
"cells ~1,130" figure predates the m2 carve-outs; the measured figure
is receipted in the PR body per the harness-family precedent.
The java-lint baseline is RE-DERIVED, never extended: the WBU site
call-pair changes shift the GodClass/CyclomaticComplexity metrics
(the reference's own GREEN receipt), so `make java-lint` includes the
baseline re-derivation as a line item.
Gates: `make adapter-test` (JAVA_HOME pinned to the digest-verified
Temurin 17.0.21.1), `make java-lint`, `make adapter-coverage` (85%
floor), `make java25-e2e`, `make supply-chain-scan`, `make
license-inventory` — zero failures each at the exact push HEAD.
saga-detector zero src hits outside one-line pointers; OCR ensemble
pass (corroboration-scoped exit) at zero new actionable BEFORE the
PR is created; preemption charter + area-chartered fixture passes
before push. Stop condition: CodeRabbit approval; the owner merges.
