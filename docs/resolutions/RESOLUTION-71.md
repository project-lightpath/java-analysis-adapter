# RESOLUTION-71 — Advisory-driven visibility: resolve named types wherever they live, labeled with scope

Issue #71. Branch `issue-71-advisory-visibility`, merged state at PR
creation: df5ffd2 (RED_71) … d02bb3a (REVIEW_71_6 polish). Base
origin/main @ fb07b4e.

## The decision (acceptance a)

**Scanner-level advisory lookup; the javac index stays included-only.**
The advisory path is a new, separate lookup (`AdvisoryTypeLookup` +
`AdvisoryFactMentions`) over the shared textual read layer, walking
ALL declared roots (any scope, any inclusion). The index's unit set and
maps are NOT extended: they feed DEFINITE promotion, and keeping
excluded units out of them preserves #68 at the strongest structural
level (no code path, flag, or join can promote an excluded-root type
through the index). The advisory question needs declaration-site and
scope, not member precision. The index-level variant is a documented
follow-up candidate.

## What was built

- `AdvisoryTypeLookup.of(context).resolve(name)` — resolves a named
  type wherever it is declared under any declared root. Exact-name
  first (a `$` is a legal identifier character: top-level `class A$B`
  is keyed whole); on a miss, binary `demo.Outer$Inner` splits at the
  first `$` and dotted `demo.Outer.Inner` at progressively earlier
  segments, the nested remainder normalized to the binary `$` form
  (multi-level keeps the full remainder: `demo.A$B$C` → `demo.A` +
  `B$C`). Duplicate declarations are never collapsed: one answer, every
  site with its own label, ordered by governing-root specificity then
  display path.
- **Real-path dedup, lexical display**: the walk follows links
  (`FOLLOW_LINKS`; a plain `Files.walk` does not descend a symlinked
  START — probe-verified), dedups on `toRealPath()` (aliasing roots and
  symlinked subdirectories yield ONE site), and keeps the lexical
  spelling for display and governing-root selection, deterministically
  the smallest on a same-root collision.
- **Label** `<scope>/<included|excluded>` of the advisory discovery's
  governing root (first declared root to claim the file, specificity
  order). **Admission** (`admittedToDefaultFacts`) is computed
  INDEPENDENTLY as membership in the DEFAULT scan's actual file set (a
  plain no-follow walk of the included roots with the #68
  `includesSourceFile` filter) — true exactly when the default scan
  would publish the file. Label and admission each claim their own
  axis; A16 pins the pair where they differ (test-scoped alias of an
  admitted root: label `test/included`, admitted `true`).
- **Non-strippability**: `scopeLabel` is a required record component
  (blank-rejected in the compact constructor); `AdvisoryTypeAnswer`,
  `DeclarationSite`, and `AdvisoryReachability` are distinct types
  accepted by no fact constructor — the type system makes conversion
  compile-time impossible.
- `unparsedDeclaredFiles()` / `missingDeclaredRoots()` — advisory-local
  visibility only (never `scan.diagnostics()`; no isUnique blast
  radius). Per-root and per-file failure containment: a symlink cycle
  or an unreadable subdirectory surfaces as an `UncheckedIOException`
  DURING stream consumption (probe-verified) and is caught per root
  (A20/A21); the walk emits in walk order (an eager `sorted()` would
  buffer and discard everything seen before a mid-walk failure).
- `namedByFacts(answer, facts)` — the CVE-shaped join: fact
  caller/callee owners (generic two-segment dialect-prefix strip,
  owner before the first `#`, a no-`#` string is its own owner),
  evidence symbols (same normalization), exact evidence attribute
  values, and the known comma-/pipe-joined list keys with a `.class`
  suffix strip. `NAMED` over-approximates reachability; NOT named is
  the strong claim ("no captured fact references this type").

## Acceptance b and c (pinned by the cells)

- **(b)** A1/A2/A3/A13: a named type declared only in an
  excluded/out-of-scope root resolves with its scope label; E1(iii)/(iv)
  pin that it never appears in the default scan output and that the
  scan is byte-identical with and without a prior advisory lookup.
- **(c)** E1 (CVE-shaped end to end): advisory names a test-only
  `demo.VulnerableClient`; the answer reports `test/included`, not
  admitted; `namedByFacts` reports false with empty basis (no
  production reachability); the production app's `framework_entrypoint`
  facts exist and mention nothing from the test root.

## Review lineage

- Plan: 5 adversarial rounds (23 findings: duplicate-FQCN collapse,
  mention-join soundness incl. comma lists/symbols/no-`#`
  identities/conditions-qualifiers, missing-root visibility, symlink
  labeling, RED-vacuity enumeration, ordering pins, generic prefix
  regex). Confidence 0.87 at close.
- Implementation: 6 rounds. R1 (7: `$`-named top-level types, symlink
  alias duplicate sites, trailing separators, order drift, basis pins).
  R2 (4: pipe-split regex bug, admission invariant, mixed-spelling
  normalization, plan drift). R3 (2: documentation only). R4 (1:
  walk-failure containment — `UncheckedIOException`). R5 (1: the same
  class on the membership walk + walk-order emission). R6 (1 LOW:
  deterministic alias spelling — applied as polish). Every code finding
  was reproduced red-first before its fix.
- CodeRabbit (PR #106): 4 inline findings, all Minor, all valid and
  addressed red-first where testable (A22/A23): unverified nested
  segments now carry `nestedTypeUnverified` (verified against the
  declaring files' type declarations); membership is all-or-nothing per
  root with the failure recorded; unparsed files keep the governing
  root's declared spelling; A21 skips when permission bits are not
  enforced. PMD placement: the walk machinery moved to
  `AdvisoryDeclaredRootWalk`.

## Mutation receipts (EVIDENCE_71, focused class runs, all reverted)

| Mutation | Result |
|---|---|
| M1 scope filter restored in the walker (included+analysisScope only) | 10 failures: A1, A2, A3, A7, A13, A16, E1, … |
| M2 blank-label compact-constructor check dropped | 0 failures — not test-pinned: no reachable path produces a blank label; enforcement is structural (required record component arity), and the label VALUES are pinned by A1–A4/A7/A16 |
| M3 dialect-prefix strip dropped | E2 fails |
| M4 comma-split arm dropped | E3 and E4 fail |
| M5 `.class` strip dropped | E4 fails |
| M6 duplicate sites collapsed to the first root | A7 fails |
| M7 site order reversed | A7 (ordered equality) fails |
| M8 join inverted (`namedByFacts = basis.isEmpty()`) | E1(ii), E2, E3, E4, E5 fail |

## Gates

- `make adapter-test`: 994 executions (floor raised 969 → 994 across
  RED/GREEN/review rounds; +25 new cells in
  `AdvisoryTypeLookupTest`).
- `make java-lint`: PASS (JDK 27 local; PMD forced two documented
  placements: `AdvisoryFactMentions` extraction, `deriveQuery`
  extraction — behavior identical under green tests; CPD forced the
  shared `collectJavaSources` helper).
- `make evidence-validate`: PASS.
- One full-suite run hit a pre-existing parallel-lane flake
  (`JavacResolverAccuracyTest.harnessRun…` reading
  `flpath.java.resolver` while a concurrent test clears it); clean on
  re-run and unrelated to this diff (no system-property code in it).

## Residuals (from PLAN-71, unchanged)

Textual-envelope invisibility (secondary top-level types — A10 pins the
miss; unparsable files visible via `unparsedDeclaredFiles`); nested
identity is enclosing-top-level only; mentions in free text and JVM
descriptor form are not joined; the list-valued key set and the
arm-(b) invariant are enumerated snapshots (review-gated extensions);
symlink labeling diverges from #69's real-path rule (label/admission
each true on its own axis, A13/A16 pin); demo-repo consumer wiring is
follow-up.
