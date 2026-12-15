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
EVIDENCE receipt covers it).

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

**Block iff NO marker in the window admits under:**
`qualifiedCanonical(marker)`
`∨ (registrySimpleBinding(marker) ∧ ¬inheritedNamesake(marker))`
`∨ (marker == Inject ∧ arbitratedWildcardShape(window) ∧
¬inheritedNamesake(Inject))`

where `registrySimpleBinding` is the registry's own per-marker
canonical-import binding (the TextLayer12 canonicalImport conjunct
transposed per marker: Autowired/Resource need their canonical import
present), and `arbitratedWildcardShape` is the arbiter's wildcard-leg
window shape (wide wildcard present + simple occurrence +
same-package-top-level clear). A marker with no occurrence admits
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
- `quarkus-k222b` (the counterexample control, round-1 finding 1):
  cross-file `Parent222b { public @interface Inject {} }`; child with
  `import jakarta.inject.*;` + `@Inject @Autowired Helper222b dep;`
  and NO Autowired import → 0 facts BOTH sides (the shadowed Inject
  blocks; Autowired binds nothing) — the pin that the naive clause
  would have broken (pre-naive-clause green; the guard against the
  under-veto regression).
- `quarkus-k222c` (the unshadowed-binding control): the k222b shape
  WITH `import org.springframework...Autowired;` present → the
  Autowired simple occurrence binds canonical, unshadowed → 1 fact
  (the SPRING admit survives beside the blocked Inject).
- `quarkus-k222d` (the pure shadowed control): `@Autowired` alone
  under the parent namesake + the Spring import → 0 facts (the K220rn
  behavior preserved).
- `quarkus-k222m` (the method-arm twin, round-1 finding 7): the
  k222a shape on an `@Inject public void init(...)` initializer →
  1 fact post-fix (the second mint site).
Mutation M44: revert to the any-shadowed-marker block → k222a/k222c
red (the qualified/unshadowed-binding admits die); k222b/k222d
unaffected (kill-attributed).

## 2. Fix B (4925333269, on thread 4923679886) — the guard moves BY PROBE, not by inspection

**REV 2 fold (round-1 finding 2): one scratch flag-off probe decides
BOTH the additions and the moves.** A dedicated-class scratch run
(the K211o precedent: @Isolated + SAME_THREAD +
`setProperty("flpath.java.symbolindex","false")`) executes all six
cells BEFORE any edit: k150InheritedInitializerDedup (~:21681),
k161InitializerParameterIdentity (~:14729),
k162SameArityOverloadsLocateByOffset (~:14795) — expected FAIL (the
bot's index-dependence claims) — and the three mis-guarded
(k150ClassHeaderShadow..., k161NoteGated...,
k162Anonymous...) — expected PASS-or-skip. The run's outcomes decide:
the failing cells gain the guard; a mis-guarded cell that PASSES
flag-off loses its guard (an unnecessary skip is a coverage loss); a
mis-guarded cell that FAILS flag-off keeps it. BOTH runs (pre- and
post-edit) are receipted in the commit message. No JVM property
writes from FactsTest.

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
REV 5 item-9 batch-cadence deviation receipt carries (the owner
sanctioned batching for this PR; the EVIDENCE head carries the full
sequence and each item commit receipts its targeted neighborhood).

## Revision log

- REV 1 (2026-12-15): consolidated from the three bot follow-up
  replies and the af584d0a seam reads.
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
