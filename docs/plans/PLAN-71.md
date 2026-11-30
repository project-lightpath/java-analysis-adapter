# PLAN-71 — Advisory-driven visibility: resolve named types wherever they live, labeled with scope

Issue #71. Branch `issue-71-advisory-visibility` from origin/main @ fb07b4e.
Test floor on main: **969** executions (`make adapter-test`).

## Preflight (probe-verified on this main, 2026-11-30)

- **#68's exclusion lives at two walkers, both gated by
  `AnalysisContext.includesSourceFile(path, declaredRootsBySpecificity)`**:
  `JavacSourceSymbolIndex.Inputs.collectRoot` (index units) and
  `SourceMetadataScannerState.files()` (textual scanner). A nested declared
  root that is excluded or out-of-scope never contributes files to the
  parent's walk. A TOP-LEVEL out-of-scope root (e.g. `src/test/java`
  declared with `Scope.TEST` under `analysisScope=PRODUCTION`) is never
  walked at all: `includedSourceRoots()` filters `included && scope ==
  analysisScope`.
- **`SourceRoot` shape**: `source(...)` roots are always `included=true`;
  only `generated(...)` roots can carry `included=false`. Scope values
  include `PRODUCTION`/`TEST`.
- **#69's labeling pattern**: `ServiceLoaderDescriptorProvenance.rootScopeLabel`
  returns `<scope>/<included|excluded>` of the most-specific declared root
  containing the path (real-path containment, lexical fallback for roots).
  Labeling never gates admission.
- **The javac index is cached per context** (`CACHE.computeIfAbsent`) and
  its maps (`typesByCanonical`, `typesByBinary`, `typesByFile`) back
  DEFINITE promotion for the default fact set. Adding excluded/out-of-scope
  units to those maps would contaminate the default fact set — the exact
  #68 bug class.
- **The textual read layer** (`SourceMetadataScannerTextLayer07.read`)
  derives `packageName` + top-level `typeName` (FQCN) per file; it throws
  `IllegalStateException` for a file with no top-level type;
  `files()` excludes `package-info.java`/`module-info.java`.
- **Consumer side for the CVE answer**: `JavaAnalysisAdapter.analyze`
  produces `SemanticCallFacts` (provider + framework facts, including
  #84's `framework_entrypoint` roots). No advisory query surface exists
  anywhere in main sources today (`rg Advisory|advisory` finds only
  comments referencing #71).
- **Parallel work**: #87/#88 (ServiceLoader precision) touch scanner
  layers. This plan does NOT touch ServiceLoader resolution, descriptor
  scanning, or `ServiceLoaderDescriptorScanner.isUnique`.

## Design decision (acceptance a): scanner-level advisory lookup; the javac index stays included-only

**The advisory path is a new, separate lookup over the textual read layer,
walking ALL declared roots (any scope, any inclusion). The javac index's
unit set and maps are NOT extended.**

Rationale:
1. **Structural safety beats gated safety.** The index maps feed DEFINITE
   promotion. Keeping excluded units out of them preserves #68 at the
   strongest level: no code path, no flag, no join can promote an
   excluded-root type through the index. A second "advisory index" would
   double javac compilation cost per context and create two sources of
   type truth that can drift.
2. **The advisory question needs declaration-site and scope, not member
   precision.** "Is `demo.VulnerableClient` declared anywhere, and in what
   scope?" is answered exactly by the textual layer's
   package + top-level-type derivation — the same recognition envelope the
   default scan already accepts (its limits are the documented bounded-
   contract residual, not a new one).
3. **One code path for all roots.** Consulting the index for included
   roots and the walk for excluded roots would give two answer shapes for
   one query surface. A single walk over all declared roots gives one
   consistent answer, labeled uniformly.

The index-level variant is recorded as a follow-up candidate if an
advisory consumer ever needs member-precision in excluded roots.

## API shape

New public class `AdvisoryTypeLookup` (+ nested public records), one file:

- `static AdvisoryTypeLookup of(AnalysisContext context)` — cheap holder;
  the declared-root walk is lazy and cached per instance.
- `Optional<AdvisoryTypeAnswer> resolve(String canonicalOrBinaryName)` —
  resolves the named type wherever it is declared under ANY declared root.
  A binary name with `$` resolves to the enclosing top-level declaration
  (the answer records `nestedTypeName` when the query named a nested type).
- `AdvisoryTypeAnswer` record: `requestedName`, `typeName` (top-level
  FQCN actually declared), `nestedTypeName` (nullable), `displayPath`,
  `sourceRootDeclaredPath`, `sourceRootGenerated`, `scopeLabel`
  (**non-null, compact-constructor-enforced** — the non-strippable
  constraint), and `admittedToDefaultFacts()` derived method (true only
  when the governing root is included AND in the analysis scope — mirrors
  `includesSourceFile` for the same most-specific-root rule).
- `List<String> unparsedDeclaredFiles()` — declared-root `.java` files the
  read layer could not parse (no top-level type). Advisory-local
  visibility only: **never** routed to `scan.diagnostics()` (that would
  block DEFINITE promotion scan-globally — the isUnique blast radius).
- `AdvisoryReachability reachability(AdvisoryTypeAnswer, SemanticCallFacts)`:
  the CVE-shaped join — reports whether any emitted fact (provider or
  framework, any certainty) mentions the resolved type
  (`caller`/`callee` `Type#member` identity match on the top-level type,
  exact segment boundary). Record: `mentionedByFacts` (bool), `basis`
  (which fact ids), and the answer's `scopeLabel` carried along, so the
  consumer's "found, test-scope, not reachable from production" is one
  object.

Walker rules (mirror `files()` exactly, minus the scope filter):
`.java` regular files, skip `package-info.java`/`module-info.java`, walk
every declared root in `rootsBySpecificity(declaredRootsBySpecificity)`
order, `putIfAbsent` most-specific-first, absolute-normalized keys. The
governing root for label/admission is the FIRST declared root containing
the file (most-specific), reusing `#69`'s label format
`<scope>/<included|excluded>`. Per-file read failures are caught and
recorded in `unparsedDeclaredFiles()`, never thrown.

Non-strippability: `scopeLabel` is a required record component validated
non-null in the compact constructor; `AdvisoryTypeAnswer` and
`AdvisoryReachability` are distinct types accepted by NO fact constructor
(downstream joins cannot convert an advisory answer into a
`SemanticCallFacts.Fact` without new code, which review gates). Pinned by
test: the E2E asserts the answer object never appears in the fact set and
the default scan output is byte-identical with and without a prior
advisory lookup (including `diagnostics()`).

## Test matrix (new class `AdvisoryTypeLookupTest`; E2E cell in it)

Derived from the #68/#69 root-scope equivalence classes:

| # | Cell | Expected |
|---|------|----------|
| A1 | type declared only in an included TEST-scope root, analysisScope=PRODUCTION (the CVE shape) | resolved, `test/included`, `admittedToDefaultFacts()=false` |
| A2 | type in nested EXCLUDED generated root under an included production root | resolved, label from the nested root (`production/excluded`), not admitted |
| A3 | type in nested included TEST root under included production root | resolved, `test/included`, not admitted (most-specific governs) |
| A4 | type in included production root | resolved, `production/included`, admitted; consistency: same file set as default scanner `files()` for that root |
| A5 | query misses (no such type anywhere) | empty Optional |
| A6 | binary nested name `demo.Outer$Inner` | resolved to `demo.Outer` with `nestedTypeName=Inner` |
| A7 | same simple type name in a production root AND a test root | resolve returns the most-specific-root answer for the queried FQCN; both queries distinguishable by FQCN |
| A8 | declared root contains an unparsable `.java` (no top-level type) | lookup does not throw; file listed in `unparsedDeclaredFiles()`; other types still resolve |
| A9 | `scopeLabel` non-null on every answer (compact-constructor contract) | implicit; A1–A4 pin the values |
| E1 | CVE-shaped E2E: production app (main-method entrypoint + a call edge) + test-only `demo.VulnerableClient`; full `JavaAnalysisAdapter.analyze` | (i) advisory resolve = found, test-scope; (ii) reachability join = not mentioned by any fact, scope label carried; (iii) NO fact (caller, callee, evidence path) references `VulnerableClient`; (iv) `diagnostics()` identical to a scan without any advisory lookup; (v) javac index `type("demo.VulnerableClient")` stays empty (#68 pin at the advisory seam) |

Pairwise interactions: A2×A4 (excluded nested under admitted parent),
A1×E1 (out-of-scope top-level root × full scan), A6×A1 (binary name ×
test scope).

## TDD items

1. **RED_71** — all cells A1–A9 + E1 in `AdvisoryTypeLookupTest`, plus a
   compile stub `AdvisoryTypeLookup` (behavior-neutral: `resolve` returns
   empty, documented in the commit message).
2. **GREEN_71** — minimal implementation: the declared-root walker, the
   answer/reachability records, the label join.
3. **EVIDENCE_71** — gates receipt, mutation checks (label stripped →
   A1/A9 fail; scope filter restored in walker → A1/A2/E1 fail; fact-mention
   join inverted → E1 fails), RESOLUTION-71.md, Makefile floor raise.

Zero edits to existing tests. No changes to ServiceLoader resolution,
descriptor scanning, the javac index unit set, or `includesSourceFile`.

## Gates (after every item)

- `make adapter-test` — floor 969, raised from observed.
- `make java-lint` — zero findings (JDK 27 local; helios08 JDK 17 check if
  GodClass is near the threshold — new class is small, one file).
- `make evidence-validate`.

## Residuals (documented, follow-up candidates)

- Textual recognition envelope: a type the read layer cannot parse is
  invisible to the advisory path (visible via `unparsedDeclaredFiles()`);
  javac-precision advisory index is the follow-up if a consumer needs it.
- Nested-type identity is enclosing-top-level only (no per-nested member
  resolution) — matches the query granularity of CVE name matching.
- The demo repo's Lightwell fixture has no test roots today; wiring the
  advisory path into the published demo consumer is follow-up work once
  this lands.

## Confidence

**0.80.** The seam is well-precedented (#68 walker, #69 label,
#62/#76 visibility-only channels), the design decision is strongly
constrained by the non-contamination requirement, and no existing surface
changes. Deductions: the E2E "no production reachability" join semantics
(fact-mention vs. true graph reachability from entrypoints) needs
adversarial pressure in plan review; possible review findings on the
real-path vs lexical containment choice for the label (we reuse #69's
real-path rule but the walk itself is lexical — a symlinked test root
could walk files whose real path lies elsewhere).
