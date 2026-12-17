# PLAN-243-CR3-R14 — the three CodeRabbit round-13 follow-up replies

Branch `issue-243-heavy-lifts-v2` (af584d0a + the rebase onto b7a79248,
the #284 SPI-super-type-rows head — see the rebase note below). Three
follow-ups on the round-13 receipts; the same standing loop applies.

## REBASE NOTE (pre-implementation)

Main advanced to b7a79248 (#284). Two files conflict; the resolution:
- `SourceMetadataScannerTextLayer19.parameters` — TAKE MAIN'S version
  wholesale: #284's CR-5 (`while (name.endsWith("[]"))` fold) +
  CR2-1 (the last-Java-whitespace split) is a SUPERSET of our
  POST_NAME_DIMS relocation (it also normalizes prefix-attached
  `Foo[]x`); our TextLayer19 POST_NAME_DIMS constant and its use in
  that method drop (TextLayer02's own copy stays — #284 did not touch
  it). The K211/K212/K211o cells must pass unchanged under main's
  version (verified by the post-rebase suite run; the K211o
  index-off class runs too).
- `InheritedSuperclassResolution` — keep BOTH sides: #284's
  `firstSuperclassSpelling` extraction (a CPD fold) + compact-unit
  gates compose with our isInheritedIntoPackage conjunct and the
  threaded superTypeName.
The full gate sequence runs on the rebased head BEFORE the round-14
implementation starts (the rebase is its own commit batch; the
EVIDENCE receipt covers it). COMMENT REPOINTS (REV 3 round-2 finding
6): main's `\s*\[\s*\]` collapse FIXES the `Foo x []` residual on
the parameters arm — TextLayer19's in-tree residual anchor DROPS
(the residual it receipted is gone on that arm), and TextLayer02's
comment (which still cross-references "TextLayer19's POST_NAME_DIMS
relocation") is updated to state the residual is fixed on the
parameters arm and lives only on TextLayer02's own arm.

## 1. Fix A (4925269556, on thread 4923679856) — the mint gate admits PER BINDING MARKER

**Defect (the bot's shape, verified).** With `Parent { public
@interface Autowired {} }` cross-file and a child field
`@jakarta.inject.Inject @Autowired Helper dep;`, the per-marker loop
skips the qualified Inject at the pre-gate, then finds Autowired's
simple occurrence shadowed and blocks the WHOLE window — the canonical
qualified Inject fact is lost.

**REV 2 BLOCKER FOLD (round-1 finding 1): the naive "unshadowed
simple admits" clause FABRICATES.** An unshadowed simple occurrence
binds nothing canonical by itself (`@Autowired` with no Spring import
declines at the registry's canonicalImport conjunct) — the
counterexample: `Parent222 { public @interface Inject {} }` + child
wildcard `import jakarta.inject.*;` + `@Inject @Autowired Helper
dep;` with NO Autowired import: the naive clause (c) vetoes the block
on Autowired's unshadowed simple occurrence, the arbiter's wildcard
leg admits the shadowed `@Inject` (the same-file namesake checks miss
the inherited one), and a FALSE DEFINITE ships. The block condition is
therefore a per-marker BINDING disjunction:

**Block iff NO marker in the window admits under (REV 3 round-2
finding 1+3 — the arms are CONSULTED DIRECTLY, never transposed: a
3-conjunct copy of the arbiter's 7-conjunct leg is a drift hazard,
and the SPACED single-type arm (the K205b/K205c leg,
InheritedInjectionKeys:364-369) is otherwise left out — the open cell
`@Inject @Autowired` + the spaced canonical Inject import + a parent
`@interface Autowired` + no Autowired import would still die):**
`qualifiedCanonical(marker)`
`∨ (AnnotationSurfaceRegistry.surfaceDeclared(row(INJECTION_MARKER,
marker), file, owner, window) ∧ ¬inheritedNamesake(marker))`
`∨ (marker == Inject ∧ arbitratedSimpleInjectAdmit(scanner, file,
owner, window) ∧ ¬inheritedNamesake(Inject))`

— leg 2 is the registry's own per-marker canonical-occurrence consult
(REV 4 round-3 finding 3: specified as `surfaceDeclared` — the
mint's own per-marker form — so the elided `headerScoped` boolean is
fixed structurally to the injection-marker rows' METHOD_BLOCK
(false); its internal arg-masking over the gate's already-masked
window is idempotent); leg 3 is the arbiter's OWN admit
decision (static in the gate's class, InheritedInjectionKeys) with
BOTH its legs (wildcard AND spaced single-type) riding for free, the
namesake conjunct applied on top. A marker with no occurrence admits
false; the qualified pre-gate short-circuits per marker.

**RED cells (K222) — all fixtures carry explicit import blocks
(round-1 finding 6):**
- `quarkus-k222a` (the bot's shape): cross-file `Parent222 { public
  @interface Autowired {} }`; `demo/Child222 extends Parent222` with
  `import jakarta.inject.*;` (the wildcard; the Inject occurrence is
  QUALIFIED so the import does not matter for it, but the fixture
  states it) + the field window
  `@jakarta.inject.Inject @Autowired Helper222 dep;` → the qualified
  Inject fact MUST admit (1 fact; pre-fix 0 — the block kills it).
- `quarkus-k222b` (the counterexample control, round-1 finding 1;
  the EXTENDS clause stated per round-2 finding 5 — without it the
  namesake is out of scope and the control pins nothing):
  cross-file `Parent222b { public @interface Inject {} }`; a child
  `extends` Parent222b with `import jakarta.inject.*;` +
  `@Inject @Autowired Helper222b dep;` and NO Autowired import → 0
  facts BOTH sides (the shadowed Inject blocks; Autowired binds
  nothing) — the pin that the naive clause would have broken.
- `quarkus-k222c` (the unshadowed-binding control): the k222b shape
  (child `extends` Parent222b) WITH
  `import org.springframework...Autowired;` present → the Autowired
  simple occurrence binds canonical, unshadowed → 1 fact (the SPRING
  admit survives beside the blocked Inject).
- `quarkus-k222d` (the pure shadowed control): a child `extends` a
  parent declaring `public @interface Autowired {}`, the field
  `@Autowired` alone + the Spring import → 0 facts (the K220rn
  behavior preserved).
- `quarkus-k222m` (the method-arm twin, round-1 finding 7): the
  k222a shape on an `@Inject public void init(...)` initializer →
  1 fact post-fix (the second mint site).
- `quarkus-k222e` (REV 4 round-3 finding 1 — leg 3's SPACED
  single-type arm, the exact cell the REV 3 fold names): a child
  `extends` a parent declaring `public @interface Autowired {}`,
  `import jakarta . inject . Inject ;` (the spaced spelling), the
  window `@Inject @Autowired Helper222e dep;`, NO Autowired import →
  0 facts pre-fix (the shadowed Autowired blocks the window — the
  wildcard-only leg 3 leaves the Inject dead too), 1 fact post-fix
  (Inject admits via leg 3's second arbiter leg). Kill-attributed to
  the new M45 (leg-3 wildcard-only revert): k222e reds, k222a/m admit
  via leg 1, k222c via leg 2 — k222e is the ONLY cell that
  discriminates the full-arbiter leg 3 (the K205b/K205c cells predate
  the gate and carry no namesake — they pin the arbiter's spaced leg
  in isolation, never the GATE's leg 3).
- `quarkus-k222x` (REV 4 round-3 finding 2 — the CONSTRUCTOR-site
  twin): the k222a shape on an `@Inject public Child222x(...)`
  constructor (the third mint site — the one whose only inherited
  defense is this gate, FrameworkInjectionScanning:143-145) → 1 fact
  post-fix.
- `quarkus-k222w` (REV 5 round-4 finding 1 — leg 3's WILDCARD arm
  through the gate: the R13 REV-5 item-11 receipt shape that
  motivated Fix A, now pinned): a child `extends` a parent declaring
  `public @interface Autowired {}`, `import jakarta.inject.*;`, the
  window `@Inject @Autowired Helper222w dep;`, NO Autowired import →
  0 facts pre-fix (the shadowed Autowired blocks the window), 1 fact
  post-fix (Inject admits via leg 3's wildcard arm — the k191..k207
  cells pin the arbiter's wildcard leg in isolation with no
  namesake, never the GATE's).
Mutations: M44 (revert to the any-shadowed-marker block) →
k222a/k222c/k222e/k222m/k222w/k222x red (the admits die — the
method-arm k222m included per round-4 finding 2); M45 (leg-3
wildcard-only revert — the REV 2 state) → k222e alone reds; M46
(leg-3 spaced-only revert — the inverse) → k222w alone reds;
k222b/k222d unaffected every time (kill-attributed). The leg matrix
closes: leg 1 (a/m/x), leg 2 (c), leg 3-wildcard (w), leg 3-spaced
(e), the namesake conjuncts (b/d).

## 2. Fix B (4925333269, on thread 4923679886) — the guard moves BY PROBE, not by inspection

**REV 2 fold (round-1 finding 2) + REV 3 (round-2 finding 2): one
scratch flag-off probe decides BOTH the additions and the moves —
and the mis-guarded three are probed GUARD-STRIPPED.** The three
mis-guarded cells carry `assumeTrue(JavacSourceSymbolIndex.enabled())`
(:11364/:12361/:12494) — under the flag-off run they SKIP, never
PASS-or-FAIL, so a still-guarded copy yields no evidence. The probe
(the K211o precedent: @Isolated + SAME_THREAD +
`setProperty("flpath.java.symbolindex","false")`) therefore runs
SCRATCH COPIES of all six cells BEFORE any edit: the three unguarded
(k150InheritedInitializerDedup, k161InitializerParameterIdentity,
k162SameArityOverloadsLocateByOffset — expected FAIL) verbatim, and
the three mis-guarded as guard-stripped copies (the assumeTrue line
removed in the scratch class only). The outcomes decide: failing
cells gain the guard; a guard-stripped copy that PASSES flag-off
loses its guard in FactsTest (an unnecessary skip is a coverage
loss); one that FAILS keeps it. A skip from a still-guarded copy is
NOT evidence. BOTH runs (pre- and post-edit) are receipted in the
commit message. No JVM property writes from FactsTest.

## 3. Fix C (4925276778, on thread 4923679871) — the claim check drops the tautological re-resolution

**Defect.** Children reach `unclaimedMethodKeys` only via
`childrenBySuperclass.getOrDefault(baseTypeName, ...)` — keyed by the
RESOLVED superclass — so the guard's second `extendedSuperclass`
call (InheritedInjectionKeys ~:1216-1218) recomputes a value already
known to be `survey.baseTypeName()`: tautologically redundant
(round-1 finding 4), and for simple superclass names it re-scans the
selected files.

**Fix (REV 2, the deletion form).** DELETE the
`extendedSuperclass(...).map(baseTypeName::equals).orElse(false)`
disjunct; keep only the same-name check (`typeName.equals(base)`) —
the index guarantees the superclass equality, and the same-name
check stays as the self-witness guard. No signature change, no
ChildType field. `resolutionCache` (InheritedInjectionScanning ~:109)
is KEPT as the defensive pair-key pin (the REV 5 item-10 receipt
stands: no re-entrant caller today, the cache guards future
re-entry).

**Observer audit outcome (REV 2, round-1 finding 3): the observer
walk has NO re-resolution to close.** `witnessedObserverSignatureKeys`
filters the indexed children and builds declared views with no
`extendedSuperclass` call anywhere in the per-child walk; the
`levelShadows` chain lives in the PER-BASE key/twin passes
(unshadowedCanonicalObservesMethods), outside the index's reach and
frozen as the AGENTS multi-level residual. NO ObserverChild change;
the earlier "bot's second script" attribution is DROPPED (not
quoteable from the reply text).

## Item order

1. The rebase (its own batch; full gates on the rebased head).
2. Fix A (RED → GREEN → M44).
3. Fix C (REFACTOR under green tests — one-line deletion).
4. Fix B (the probe decides; tests-only).
Gates: per AGENTS the sequence runs after every item; the round-13
REV 5 item-9 batch-cadence deviation receipt carries (the deviation
is RECORDED there, no owner sanction claimed — REV 3 round-2 finding
4; the EVIDENCE head carries the full sequence and each item commit
receipts its targeted neighborhood).

## Revision log

- REV 1 (2026-12-15): consolidated from the three bot follow-up
  replies and the af584d0a seam reads.
- REV 5 (2026-12-15): adversarial plan-review round 4 folded (verdict
  2 actionable, confidence 92; the k222e trace, the k222x
  constructibility, the surfaceDeclared spec, Fix B/C and the rebase
  — all verified sound):
  1. (MAJOR) k222w added — leg 3's WILDCARD arm pinned through the
     gate (the motivating receipt shape itself); mutation M46 added
     (the spaced-only revert reddens k222w alone).
  2. (Minor) k222m added to M44's red list (the method-arm instance).
- REV 4 (2026-12-15): adversarial plan-review round 3 folded (verdict
  3 actionable, confidence 92; the direct consults' callability, the
  no-double-masking proof, the block-condition directionality, the
  guard-stripped probe — all verified sound):
  1. (MAJOR) k222e added — leg 3's SPACED single-type arm pinned (the
     exact cell the REV 3 prose names; K205b/K205c pin the arbiter's
     leg in isolation, never the gate's); mutation M45 added (the
     leg-3 wildcard-only revert reddens k222e alone).
  2. (Minor) k222x added — the CONSTRUCTOR-site twin (the gate's most
     exposed mint site, its only inherited defense).
  3. (Nit) leg 2 specified as the mint's own per-marker
     surfaceDeclared consult (headerScoped fixed structurally to
     METHOD_BLOCK/false).
- REV 3 (2026-12-15): adversarial plan-review round 2 folded (verdict
  6 actionable, confidence 91; the k222 window semantics, Fix C's
  tautology, the observer audit, the rebase superset trace — all
  verified sound):
  1. (MAJOR) Fix A's legs 2/3 CONSULT the arms directly
     (TextLayer12.canonicalAnnotationOccurrences;
     arbitratedSimpleInjectAdmit with BOTH arbiter legs riding) —
     the transposed 3-conjunct copy left the SPACED single-type arm
     open and was a drift hazard.
  2. (MAJOR) Fix B's probe runs the mis-guarded three GUARD-STRIPPED
     (a still-guarded copy skips under flag-off — no evidence).
  3. (Minor) folded into 1 (the 7-conjunct leg is the consulted arm,
     never restated).
  4. (Minor) the "owner sanctioned" overclaim dropped.
  5. (Minor) the k222b/c/d EXTENDS clauses stated.
  6. (Nit) the rebase comment repoints (TextLayer19's residual anchor
     drops — main's collapse fixes that arm; TextLayer02
     cross-references updated).
- REV 2 (2026-12-15): adversarial plan-review round 1 folded (verdict
  7 actionable, confidence 93):
  1. (BLOCKER) Fix A's block condition rewritten as the per-marker
     BINDING disjunction (qualifiedCanonical ∨
     registrySimpleBinding∧¬shadowed ∨ Inject-arbiter∧¬shadowed); the
     naive unshadowed-simple clause FABRICATES (the k222b
     counterexample control added).
  2. (MAJOR) Fix B decided by ONE scratch flag-off probe over all six
     cells (both pre- and post-edit runs receipted) — not by
     inspection.
  3. (Minor) Fix C's observer sentence corrected: the walk was
     audited, has NO re-resolution, no ObserverChild change; the
     un-quoteable attribution dropped.
  4. (Minor) Fix C takes the DELETION form (the recompute is
     tautologically redundant); resolutionCache KEPT as the
     receipted defensive pin.
  5. (Minor) The gates cadence carries the owner-sanctioned batch
     receipt (round-13 REV 5 item 9).
  6-7. (Nit) The K222 fixtures state their import blocks; the
     method-arm twin (k222m) added.
  Plus the REBASE NOTE: main's #284 superset taken for
  TextLayer19.parameters; both sides kept in
  InheritedSuperclassResolution; full gates on the rebased head
  before the round-14 items begin.
