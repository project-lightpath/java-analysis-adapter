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
  derives `packageName` + ONE top-level `typeName` (FQCN) per file — the
  FIRST `class|interface|record|enum` match; secondary top-level types in
  the same file are invisible to it. It throws
  `IllegalStateException` for a file with no top-level type;
  `files()` excludes `package-info.java`/`module-info.java`.
- **Fact identity spellings**: provider facts spell caller/callee as
  `MethodSymbol.displayName()` = `owner#name` where Soot owners use
  `$`-nested binary spellings; framework facts add dialect-prefixed
  identities (`spring:injection:owner#member`); reflection targets also
  appear in evidence ATTRIBUTES (`javacSymbol`), not only caller/callee.
- **Consumer side for the CVE answer**: `JavaAnalysisAdapter.analyze`
  produces `SemanticCallFacts` (provider + framework facts, including
  #84's `framework_entrypoint` roots). No advisory query surface exists
  anywhere in main sources today.
- **Parallel work**: #87/#88 (ServiceLoader precision) touch
  ServiceLoader-layer files. This plan does NOT touch ServiceLoader
  resolution, descriptor scanning, or `ServiceLoaderDescriptorScanner.isUnique`,
  and deliberately does NOT modify `ServiceLoaderDescriptorProvenance`
  (shared-file contention with the parallel session; see Label encoding).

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
   default scan already accepts (its limits, including the
   first-top-level-type-only rule, are the documented bounded-contract
   residual, not a new one).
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
  BOTH nested spellings map to the enclosing top-level declaration:
  binary `demo.Outer$Inner` and canonical dotted `demo.Outer.Inner`
  resolve to `demo.Outer` with `nestedTypeName=Inner`. **Duplicate
  declarations are never collapsed**: when the same FQCN is declared in
  more than one root (the test-stub-override pattern), the answer carries
  EVERY declaration site with its own label — the consumer sees
  "declared in production AND test" rather than one silently-chosen site.
- `AdvisoryTypeAnswer` record: `requestedName`, `typeName` (top-level
  FQCN actually declared), `nestedTypeName` (nullable), and
  `sites: List<DeclarationSite>`. **`DeclarationSite`** record:
  `displayPath`, `sourceRootDeclaredPath`, `sourceRootGenerated`,
  `scopeLabel` (**non-null, compact-constructor-enforced — the
  non-strippable constraint, per site**), and
  `admittedToDefaultFacts()` derived method (true only when the site's
  governing root is included AND in the analysis scope — mirrors
  `includesSourceFile`'s most-specific-root rule). `resolve` returns a
  present answer only when at least one site exists; sites are ordered
  by the governing root's specificity order, then display path in
  natural `String` order (deterministic, implementation-pinned).
- `List<String> unparsedDeclaredFiles()` — declared-root `.java` files the
  read layer could not parse (no top-level type). Advisory-local
  visibility only: **never** routed to `scan.diagnostics()` (that would
  block DEFINITE promotion scan-globally — the isUnique blast radius).
- `List<String> missingDeclaredRoots()` — declared roots whose directory
  is unavailable at advisory-walk time (the javac index's
  `missing_source_root` analog, advisory-local; `files()`'s silent
  `continue` is NOT copied — AGENTS forbids silent skips).
- `AdvisoryReachability namedByFacts(AdvisoryTypeAnswer, SemanticCallFacts)`:
  the CVE-shaped join. Semantics (precise): the resolved type is NAMED by
  the fact set when any emitted fact (provider or framework, any
  certainty) references it through
  (a) `caller` or `callee`: strip any dialect prefix using the GENERIC
  two-segment form `^[a-z][a-z0-9-]*:[a-z][a-z0-9-]*:` (known instances
  in the tree: `spring:injection:`, `quarkus:injection:`,
  `spring:dynamic-proxy:`, `quarkus:dynamic-proxy:`,
  `quarkus:arc-client-proxy:`, `spring:aop-proxy:`,
  `quarkus:generated-source:` — the enumeration is characterization
  only; the regex governs, so a future `xxx:yyy:` prefix cannot silently
  reopen the hole), then take the owner segment BEFORE the first `#`
  (a string with NO `#` — e.g. a reflection class-target callee
  `demo.Present` — is its own whole owner segment), then compare for
  equality against the resolved spellings;
  (b) any evidence attribute VALUE: either an exact equality against the
  resolved spellings, or — for the KNOWN list-valued keys — a split and
  per-element comparison (each element additionally stripped of a
  trailing `.class` suffix, the `@ConditionalOnClass(demo.Foo.class)`
  shape): `providerCandidates`, `providers`, `parameterTypes`,
  `annotationNames`, `conditions`, `qualifiers` split on `,`;
  `malformedProviderEntries` split on `|`. Keys verified NOT to carry
  user FQCNs and therefore excluded: `profiles`, the
  `javacAbstention*Diagnostics` joins (comma-joined javac error codes).
  (A provider FQCN inside a comma-joined `providerCandidates` list, and
  a condition class inside `conditions`, must not be missed — pinned by
  test cells E3/E4.);
  (c) every `evidence.symbols()` entry, swept with the same
  prefix-strip/owner-extraction normalization as (a).
  Arm (b)'s exact-equality design rests on a stated invariant: every
  `owner#member`-shaped attribute value in the current tree is
  duplicated in a fact's caller/callee (covered by arm (a)); a future
  emitter adding an owner-qualified attribute NOT mirrored in fact
  fields must extend the join (review-gated, like the list-valued key
  set).
  The resolved spellings of one answer are: the top-level FQCN
  (`demo.Outer`), and when `nestedTypeName` is set, its binary
  (`demo.Outer$Inner`-shaped, keeping the full remainder for multi-level
  nesting, e.g. `demo.A$B$C` → `demo.A` + nestedTypeName `B$C`) and
  canonical dotted (`demo.Outer.Inner`) forms.
  Record: `namedByFacts` (bool), `basis` (the naming fact ids, empty when
  false), and the answer's `scopeLabel` per site carried along. The
  conservative direction is documented: NAMED is an over-approximation of
  reachability (a mention is not an edge); NOT named is the strong claim
  the CVE consumer relies on ("no captured fact references this type"),
  and the normalization above is what makes it sound. Free-text fields
  (limitation strings, messages) are NOT joined — documented residual.

Walker rules (mirror `files()` minus the scope filter, with two
probe-verified divergences from the GREEN_71 round): `.java` regular
files, skip `package-info.java`/`module-info.java`, walk every declared
root in `declaredRootsBySpecificity()` order, most-specific-first
`putIfAbsent` dedup keyed on the REAL path (a file reachable under two
lexical spellings — aliasing declared roots, a symlinked subdirectory —
is ONE declaration; a spurious second site would fabricate a "declared
in test too" CVE answer), the lexical walked spelling kept for display
and governing-root selection. The walk follows links
(`FOLLOW_LINKS`), because a plain `Files.walk` does NOT descend a
symlinked START (empirical probe: plain walk yields only the root
itself; `FOLLOW_LINKS` descends and preserves the declared root's
lexical spelling, so governing-root containment and display paths stay
lexical). Consequence: a symlinked declared root and files under nested
symlinked directories are visible to the advisory path but not to the
default scan's plain walk — the default scan's own envelope residual,
unchanged here. A root whose walk fails (e.g. a symlink cycle under
`FOLLOW_LINKS`) is recorded in `missingDeclaredRoots()` instead of
thrown, keeping one broken root from failing the whole lookup. The
site's LABEL reports the governing root of the advisory discovery (the
first declared root to claim the file, LEXICAL containment — the same
specificity order `includesSourceFile` uses); ADMISSION is computed
INDEPENDENTLY as membership in the DEFAULT scan's actual file set (a
plain no-follow walk of the included roots with the #68 filter — the
membership `files()` computes), so it is true exactly when the default
scan would publish the file, and a label/admission pair can
legitimately differ for a file discovered through an out-of-scope alias
of an admitted root (A16 pins the pair; each claim is true on its own
axis). Files under NO declared root are invisible to the advisory walk
by construction (only declared roots are walked; the fail-open branch
of `includesSourceFile` never applies).

**Label encoding** (decision): `<scope>/<included|excluded>` of the
lexical governing root, encoded locally in `AdvisoryTypeLookup`
(deliberately NOT a call into `ServiceLoaderDescriptorProvenance`, to
avoid file contention with the parallel #87/#88 session). A consistency
test pins agreement with `rootScopeLabel` on shared root shapes so the
two encoders cannot drift silently. Divergence from #69's real-path
containment is a documented residual (below).

Non-strippability: `scopeLabel` is a required record component validated
non-null in `DeclarationSite`'s compact constructor; `AdvisoryTypeAnswer`,
`DeclarationSite`, and `AdvisoryReachability` are distinct types accepted
by NO fact constructor — the type system makes the non-conversion
compile-time impossible, which the plan records instead of asserting it
in the E2E (a runtime "answer not in fact set" check would be vacuous).
The REAL behavioral pins are: (i) the default scan output is identical
with and without a prior advisory lookup — same facts, same
`diagnostics()`; (ii) the label is present on every site of every answer.

## Test matrix (new class `AdvisoryTypeLookupTest`; E2E cell in it)

| # | Cell | Expected |
|---|------|----------|
| A1 | type declared only in an included TEST-scope root, analysisScope=PRODUCTION (the CVE shape) | resolved, one site `test/included`, `admittedToDefaultFacts()=false` |
| A2 | type in nested EXCLUDED generated root under an included production root | resolved, one site labeled from the nested root (`production/excluded`), not admitted |
| A3 | type in nested included TEST root under included production root | resolved, `test/included`, not admitted (most-specific governs) |
| A4 | type in included production root | resolved, `production/included`, admitted; consistency: the site's file is in the default scanner `files()` set |
| A5 | query misses (no such type anywhere) | empty Optional |
| A6 | nested spellings: `demo.Outer$Inner`, `demo.Outer.Inner`, AND multi-level `demo.A$B$C` / `demo.A.B.C` | first pair → `demo.Outer` + `nestedTypeName=Inner`; multi-level → `demo.A` + `nestedTypeName=B$C` (full remainder), both spellings resolved |
| A7 | SAME FQCN declared in a production root AND a test root (duplicate declaration) | ONE answer, TWO sites in ORDER (governing-root specificity, then display path): `production/included` (admitted) and `test/included` (not admitted) — never collapsed |
| A8 | declared root contains an unparsable `.java` (no top-level type) | lookup does not throw; file listed in `unparsedDeclaredFiles()`; other types still resolve |
| A9 | label present and well-formed on every site of every answer (compact-constructor contract; null label impossible) | implicit; A1–A4, A7 pin the values |
| A10 | secondary package-private top-level type in the same file as the first | not resolved — pins the read-layer envelope (documented residual, not a defect) |
| A11 | declared root directory missing | recorded in `missingDeclaredRoots()`; other roots still walked; no exception |
| A12 | label-encoder consistency with `ServiceLoaderDescriptorProvenance.rootScopeLabel` on the same root shapes | identical strings |
| A13 | symlinked declared root (lexical alias) | the site's label and `admittedToDefaultFacts()` derive from the SAME lexical governing root — internally consistent (documented #69 divergence) |
| E1 | CVE-shaped E2E: production app (main-method entrypoint + a call edge) + test-only `demo.VulnerableClient`; full `JavaAnalysisAdapter.analyze` | (i) advisory resolve = found, one site, test-scope label, not admitted; (ii) `namedByFacts` = false, basis empty; (iii) NO fact (caller, callee, evidence attribute value) references the type; (iv) `diagnostics()` and the full fact set identical to a scan run without any prior advisory lookup |
| E2 | mention-join soundness: production facts whose callee/caller owner uses a `$`-nested spelling and dialect-prefixed spellings (at least `quarkus:injection:owner#member`, a `spring:dynamic-proxy:` caller with a bare no-`#` owner, and the `quarkus:generated-source:` prefix + bare-type shape) of the resolved type | `namedByFacts` = true with each fact id in `basis` (generic prefix strip pinned) |
| E3 | mention-join list arm: the resolved type appears inside a comma-joined evidence attribute (`providerCandidates`), as a bare no-`#` reflection callee, and inside `evidence.symbols()` | `namedByFacts` = true with each naming fact id in `basis` (comma-split, no-# owner, symbols arms pinned) |
| E4 | mention-join condition arm: the resolved type appears inside a `conditions` attribute as `demo.Foo` and as `demo.Bar.class` (`.class` suffix shape) | `namedByFacts` = true with the fact id in `basis` |
| E5 | mention-join pipe arm: the resolved type appears inside a `malformedProviderEntries` value (pipe-joined) | `namedByFacts` = true with the fact id in `basis` |

### REVIEW_71_1 / REVIEW_71_2 amendments (implementation-review rounds)

- **A14** — a top-level type whose name contains `$` (a legal identifier
  character) resolves EXACTLY: the exact-name lookup runs FIRST for `$`
  queries; only a miss splits at the first `$`. The enclosing spelling
  (`demo.A`) must not be fabricated from a `demo.A$B` file.
- **A15** — when a top-level FQCN (`demo.Outer.Inner`, package
  `demo.Outer`) and an enclosing type (`demo.Outer`) coexist, the exact
  dotted match wins over the nested split.
- **A16** — two declared roots aliasing one directory (symlink) yield
  ONE site (real-path dedup); the label reports the first discovery's
  root, and ADMISSION mirrors the default scan's actual file membership
  (see the admission invariant below).
- **A17** — a symlinked subdirectory inside a root: a file reachable
  plainly AND through the symlink yields ONE admitted site; a file
  reachable ONLY through the symlink is visible but NOT admitted (the
  default plain walk does not follow it).
- **A18** — trailing separators name no nested type (blank remainder is
  absent, not an empty ghost spelling); `requestedName` is trimmed.
- **A19** — a mixed binary-then-dotted query (`demo.A$B.C`) normalizes
  to the binary form (`demo.A` + `B$C`).
- **E2** additionally pins `basis` per sub-case.
- **Admission invariant (REVIEW_71_2)**: `admittedToDefaultFacts` is
  defined as membership in the DEFAULT scan's actual file set — a plain
  no-follow walk of the included roots with the #68
  `includesSourceFile` filter (the membership `files()` computes) —
  NOT as a property of the advisory walk's governing root. The label
  keeps reporting the advisory discovery's governing root; each claim
  is true on its own axis.
- **Pipe-split arm**: `split` uses a quoted separator (`|` is a regex
  alternation otherwise — the arm could never fire).
- **A20 (REVIEW_71_4)** — a declared root whose walk fails (a
  symlink-to-ancestor cycle under `FOLLOW_LINKS`) is recorded in
  `missingDeclaredRoots()`, never thrown: the cycle surfaces as an
  `UncheckedIOException` wrapping `FileSystemLoopException` DURING
  stream consumption (probe-verified), not as the stream-open
  `IOException`, so the per-root catch covers both.
- **A21 (REVIEW_71_5)** — the same containment holds for the DEFAULT
  membership walk: a traversal-time failure in one included root (an
  unreadable subdirectory, `AccessDeniedException` as an
  `UncheckedIOException`) is caught per root, conservatively omitting
  that root from the membership set while other roots still resolve
  and stay admitted. The shared walk helper emits files in WALK ORDER
  (no eager `sorted()` — a buffered sort would discard every file seen
  before a mid-walk failure); site determinism comes from `resolve()`'s
  own (root-order, display-path) sort.
- **CodeRabbit round (PR #106, 4 findings, all Minor, all addressed)**:
  CR-1 an unverified nested segment is reported with
  `nestedTypeUnverified=true` instead of a fabricated confirmation
  (verified against the declaring file's type declarations — cell A22);
  CR-2 membership is all-or-nothing per root, with the failure RECORDED
  in `missingDeclaredRoots` (no partial admission, no silent skip);
  CR-3 unparsed files are recorded relative to the governing root's
  declared path (no absolute host paths for out-of-scope roots — cell
  A23); CR-4 A21 skips when permission bits are not enforced (root
  containers). The walk machinery moved to
  `AdvisoryDeclaredRootWalk` (PMD GodClass placement, behavior
  identical).
- **CodeRabbit follow-up rounds (PR #106)**: CR-1 follow-up — the
  nested verification checks OWNERSHIP via
  `JvmDeclarationChains.declaresDirectChain` (direct-member chains:
  containment + no-intermediate + type-body brace depth; cell A22
  extended with the misplaced-`Inner` case, red-first). CR-2 follow-up
  — the membership walk records an included root that vanished between
  the walks (TOCTOU). Round 2: empty nested segments
  (`demo.Outer$$`) split with limit -1 so they stay UNVERIFIED
  (A22 extension); a dangling `.java` symlink (probe-verified: the
  FOLLOW_LINKS walk yields it as a non-regular non-existing entry) is
  recorded in `unparsedDeclaredFiles` instead of silently dropped
  (cell A24, red-first).

Pairwise interactions: A2×A4 (excluded nested under admitted parent),
A1×E1 (out-of-scope top-level root × full scan), A6×A1 (nested spelling ×
test scope), A7×E1 (duplicate declaration × the no-collapse contract).

## TDD items

1. **RED_71** — all cells A1–A13 + E1–E4 in `AdvisoryTypeLookupTest`,
   plus a compile stub `AdvisoryTypeLookup` (behavior-neutral: `resolve`
   returns empty, `unparsedDeclaredFiles`/`missingDeclaredRoots` return
   empty, `namedByFacts` returns false). The RED commit message lists the
   exact failing set — A1–A4, A6–A8, A11–A13, E1(i) only, E2, E3, E4 —
   and the vacuous/green-by-stub set: A5, A9, A10 (no answers exist to
   assert on), E1(ii) (the stub's `false` equals the expected value;
   turns red only under the E2–E4-family mutations), E1(iii) (a control
   over real `analyze` output, green by fixture design), and E1(iv)
   (green by stub neutrality — the #68 non-contamination pin, which has
   no red-making mutation BY DESIGN: the advisory path structurally
   cannot touch the scan).
2. **GREEN_71** — minimal implementation: the declared-root walker, the
   answer/site/reachability records, the label encoder, the mention join.
3. **EVIDENCE_71** — gates receipt, mutation checks (strip a site's label
   → A9 constructor/A1 fail; restore the scope filter in the walker →
   A1/A2/E1 fail; collapse duplicate sites → A7 fails; shuffle the site
   order → A7's ordered equality fails; drop the
   normalization step → E2/E3 fail; drop the comma-split arm → E3 fails;
   drop the `.class` strip → E4 fails; invert the join → E1(ii) fails),
   RESOLUTION-71.md, Makefile floor raise.

Zero edits to existing tests. No changes to ServiceLoader resolution,
descriptor scanning, `ServiceLoaderDescriptorProvenance`, the javac index
unit set, or `includesSourceFile`.

## Gates (after every item)

- `make adapter-test` — floor 969, raised from observed.
- `make java-lint` — zero findings (JDK 27 local; helios08 JDK 17 check if
  GodClass is near the threshold — new class is small, one file).
- `make evidence-validate`.

## Residuals (documented, follow-up candidates)

- Textual recognition envelope: a type the read layer cannot parse is
  invisible to the advisory path (visible via `unparsedDeclaredFiles()`).
  **Secondary top-level types in a file are invisible** — `read()`
  derives only the FIRST top-level type (A10 pins this knowingly); a
  CVE-named package-private secondary class is a plausible miss.
  javac-precision advisory index is the follow-up if a consumer needs it.
- Nested-type identity is enclosing-top-level only (no per-nested member
  resolution) — matches the query granularity of CVE name matching.
- The mention join covers fact identity fields, exact/list-split
  evidence attribute values (enumerated key set), and evidence symbols;
  mentions embedded in free text (limitation strings, messages) and
  mentions in JVM-descriptor form (`targetDescriptor` values like
  `Ldemo/Outer;`) are not joined — follow-up if a consumer needs
  descriptor-form matching.
- Label containment is LEXICAL (mirrors `includesSourceFile`, guaranteeing
  label/admission consistency within a site), while #69's
  `rootScopeLabel` uses real-path containment — a symlinked alias can
  label differently across the two lanes (A13 pins internal consistency);
  unifying on real paths is a follow-up if a consumer needs it.
- The demo repo's Lightwell fixture has no test roots today; wiring the
  advisory path into the published demo consumer is follow-up work once
  this lands.

## Confidence

**0.87.** Three adversarial review rounds closed the duplicate-declaration,
mention-join soundness (comma lists incl. conditions/qualifiers,
symbols, no-`#` identities, dialect-prefix enumeration), root-visibility,
RED-vacuity, and ordering gaps; the design is strongly constrained by
the non-contamination requirement and no existing surface changes.
Deductions: the list-valued key set and the arm-(b) invariant are
enumerated snapshots of the current tree — future fact families need
review-gated join extensions (E3/E4 pin the current set); symlink
labeling divergence from #69 is accepted, not unified.
