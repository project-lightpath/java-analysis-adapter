# PLAN-318 — T-3: rung 3, the cross-file same-package SOURCE namesake

Status: the T-3 tier plan of the #264 from-scratch decomposition
(`docs/plans/SPLIT-264-v2.md`, PR-286 branch — SPECIFICATION only).
Issue #318; depends on T-1 (#316, merged) and T-2 (#317, merged at
e681439a). The reference implementation (PR-286 head 477aa3f1:
`WildcardBindingUniverse.samePackageTopLevelNamesakes` /
`samePackageAdjudication` and its round-11/12 cells) is read as the
acceptance matrix; its code is rebuilt fresh against the T-1/T-2 seam.

## 0. Spec basis (verbatim requirements of record)

From the #318 body / SPLIT-264-v2 T-3:

- **Goal**: "a same-package top-level type of the simple name beats
  the on-demand import (SHADOWED, no marker — the shadow is
  definite); the CANONICAL same-package type is NOT a shadow
  (identity compared by resolved FQN against the canonical set — the
  P16 receipt; pinned at the LADDER SEAM with a non-framework
  canonical — the route-observable cell is withdrawn with the harness
  limitation on the parent: the scanner excludes framework-package
  sources); duplicate same-package top-level types ABSTAIN (the
  R11-2 walk-order ambiguity discipline). A rung-3 SHADOWED consults
  T-2's health gate: on an unhealthy walk it degrades to UNPROVABLE
  (the M-2 interaction)."
- **Acceptance cells**: "the namesake shadow; the ladder-seam
  canonical identity cell; the duplicate-roots abstention (R11-2);
  the health-gate interaction (the round-12 M-2 shape); same-package
  vs single-type-import precedence; the poison flip (a rung-3
  SHADOWED flipped to UNPROVABLE by an entry-gate UNKNOWN — pinned
  through a DURABLY-UNKNOWN gate fixture, the R18-7 Grand shape, so
  the cell survives T-5/T-6)."
- **Pitfalls**: "uniqueness is a COUNT, never a first-match."

From PLAN-264-coderabbit (the rows this tier owns):

- **R11-2**: "Duplicates counted first (non-canonical OR canonical
  duplicates ⇒ UNPROVABLE); the canonical binary identity CONTINUES
  through the remaining rungs (only the shadow answer is suppressed,
  never the gates)."
- **R10-3 / P16 (source arm)**: "The canonical same-package
  annotation counts as a shadow" was VALID — probed (P16: javac binds
  the canonical, no ambiguity): "carry the resolved FQN, compare with
  `canonical` before SHADOWED; demo.Path stays a shadow". The
  route-observable canonical cell was WITHDRAWN on the recorded
  harness limitation (the scanner's route lane cannot reach a
  framework-package site — the R10-3 disposition note; the identity
  rule stands on the P16 javac receipt and the seam pin).
- **GROUP D / M-2 (round-12 shape)**: rung 3's count==1 SHADOWED
  depends on same-package UNIQUENESS over the walk — "on an unhealthy
  walk the count is not provably unique (a second namesake can hide
  in the missing root; javac would be ambiguous ⇒ the
  duplicates-abstain verdict). Therefore rung 3's unique-match
  SHADOWED degrades to UNPROVABLE whenever the walk is unhealthy."
  POSITIVE rung-4/5 hits never degrade (a hit is a hit) — the
  asymmetry T-2's cell 18 already pins for rung 5.
- **JLS 6.4.1 precedence**: on-demand import < same-package type in
  another CU < single-type import — rung 3 sits BELOW the arm in the
  ladder (the arm answers first; the precedence cell is a GREEN
  regression pin).

## 1. Preflight receipts (this tree at e681439a)

- The seam: `WildcardBindingResolution.adjudicateRaw` — entry decline
  checks → reason collection (static/malformed/duplicate/conflict) →
  `namesakeOrArmVerdict` (the in-file rung + the single-type arm) →
  rung 5 (`WildcardBindingUniverse.binaryShadowVerdict`) → the
  abstention guard → the poison wrapper. Rung 3 slots between the arm
  and rung 5 (the reference's ladder order; JLS 6.4.1).
- The health gate: `WildcardBindingUniverse.declaredUniverseHealthy`
  exists with NO production consumer (its javadoc says so; T-3 is the
  first — the javadoc is amended by this tier).
- The namesake index machinery, all on main:
  `scanner.declaredRootWalk().walked()` (the DECLARED universe —
  every declared root of any scope, deduped by real path, per-root
  fail-contained; memoized since T-2's scanner accessor);
  `SourceMetadataScanner.typeDeclarations(file)` (top-level AND
  nested declarations with body spans — a file's SECONDARY top-level
  type is visible here, which the walk's by-typeName key alone would
  miss); `SourceMetadataScanner.typeContaining(file, start)` (the
  package-qualified `$`-joined enclosing chain — for a top-level
  declaration exactly its own FQN).
- The ladder's consumers are ONLY the three QUARKUS route arms
  (`FrameworkRouteScanning`, `FrameworkRouteValues.classValues`,
  `FrameworkRouteValues.mediaValues` — receipted by grep): the
  condition/profile lanes keep the LEGACY channel byte-identical
  (#283), and the CDI/entrypoint lanes do not consult the ladder at
  all. The T-3 blast radius is therefore the Quarkus route-lane
  tests only.
- **Existing-cell sweep (no sanctioned edits)**: every wildcard-import
  route fixture was enumerated for a cross-file same-package
  top-level namesake of a canonical simple name:
  `WildcardBindingSkeletonTest` (all cross-file `@interface Path`
  fixtures live in `other`/`jakarta` packages; `demo/WrapPath`/
  `WrapProduces`/`WrapConsumes` carry different simple names;
  same-CU namesake cells answer at the in-file rung before rung 3),
  `WildcardBinaryUniverseTest` (single `Usage.java` + `Clean.java`),
  `GeneratedRoute{MethodValue,Class,Media}SurfaceMatrixTest`
  (wildcard cells are single-file; the namesake controls are same-CU
  or in `other`), `JavacValuesMirrorAnswerTest` (the
  `ladderDoesNotTrustInheritedNamesakeMediaValues` fixture's
  `demo/Top301z` declares a MEMBER `@interface Consumes` — nested,
  filtered by rung 3, and the site carries explicit canonical imports
  so the single-type arm answers first), `JavacFrameworkAnnotationMigrationTest`
  / `JavaAnalysisAdapterTest` (demo `GetMapping`/`Path` lookalikes sit
  beside EXPLICIT imports or Spring-lane sites — never a jakarta/javax
  wildcard route site; Spring lanes are not ladder consumers). The
  `GeneratedRoute*SurfaceMatrix` LOOKALIKE cells that DO pair a
  cross-file same-package top-level namesake with a same-package site
  (`mixed-occurrence-values`'s `demo/Path.java`) are safe because the
  SITE carries NO on-demand import — the entry gate answers
  NOT_WILDCARD_BOUND before rung 3 is ever consulted (the wildcard
  CELLS themselves are single-file); the e2e scenarios (`spring-listeners/wildcard-import-decline` imports
  `org.springframework.kafka.annotation.*` — not a canonical package,
  the entry gate declines; the `framework-entrypoint` fixture has NO
  wildcard import at all; `scoping/same-package-beats-on-demand-import`
  and the quartz/service-loader fixtures are not route-lane and not
  canonical-wildcard). CONCLUSION: no existing cell's observable
  flips; the RED/GREEN split of the NEW cells is stated per cell in §3
  (the plan-review round-1 receipt: the plain-abstention shapes are
  GREEN on main — main's guard abstains with the marker for every
  shape rung 3 will answer differently, so the red arms are the
  marker-REMOVAL and control halves, not the abstention itself).
- The #243-documented CDI same-package residual (the
  `FrameworkEntrypointFactsTest` `NamesakeProd143` boundary note) is a
  DIFFERENT lane's boundary (jakarta.enterprise.inject.*, not the
  route ladder) — out of T-3's charter, untouched.
- Harness: the `WildcardBinaryUniverseTest` builder/seam/route helper
  patterns are reused verbatim (the `extraDeclaredRoot` TEST-scope
  root declaration — cell 11/22's shape — is the M-2 cell's
  unhealthy-walk trigger; a declared TEST root's files ARE walked,
  receipted by cell 22's unparsed-file reason).
- Walk cost: rung 3's consult is the first SHADOWED-path walk
  consumer; the walk is memoized and the health reasons memoized
  (T-2), so the per-site cost is the flattened-sources scan — the
  R7-2 memoization residual on parent #264 covers the shape.

## 2. Design

### 2.1 `WildcardBindingUniverse` additions (the rung-3 machinery)

- `static List<SourceMetadataScannerState.SourceFile> walkedSources(
  SourceMetadataScanner scanner)` — the flattened declared-universe
  sources (the walk's `walked().values()` — every declared root of
  any scope, admitted or not; deduped by real path by the walk
  itself).
- `static boolean isNested(SourceFile file, TypeInfo type)` —
  positional containment against `typeDeclarations(file)`: a
  declaration strictly inside another declared type's `[start, end]`
  span is nested (member and method-local alike; the #246 positional
  discipline, never a `$`-name prefix).
- `static List<String> samePackageTopLevelNamesakes(scanner, file,
  simpleName)` — every TOP-LEVEL type of the simple name in the
  occurrence's own package, EXCLUDING the occurrence's own
  compilation unit (REAL-path identity — `toRealPath` with the
  lexical-normalize fallback, matching the walk's own dedup
  function, so an aliasing declared root cannot double-count the
  site's own CU; the reference's plain lexical-normalize compare is
  tightened, the aliasing shape noted in §6), each rendered by
  `typeContaining` (the resolved FQN — for a top-level declaration,
  its package-qualified own name).
- `static WildcardBindingResolution.Verdict samePackageAdjudication(
  scanner, file, simpleName, Set<String> canonicalFqns)` — the rung-3
  consult (NULL = continue, the seam's fall-through convention):
  1. **R11-2 — the count FIRST, over ALL namesakes, canonical ones
     included**: `namesakes.size() > 1` ⇒ UNPROVABLE (uniqueness is a
     COUNT, never a first-match; two declarations of the CANONICAL
     itself are illegal Java and abstain — a canonical-filter-first
     implementation would let them reach PROVEN at T-6, the R11-2
     bug). No reason is appended (a shape abstention under a healthy
     universe is not a gap — the T-1/T-2 discipline).
  2. **P16 identity**: the unique namesake's resolved FQN, compared
     VERBATIM (the CodeRabbit round-1 fold on PR #337: a literal `$`
     in a package spelling must never convert to the dotted canonical
     — `jakarta$ws.rs.Path` is a shadow, not the canonical
     `jakarta.ws.rs.Path`; the declaredNameOf tolerance converts
     NESTING `$`-joins, a shape rung 3's `isNested` filter excludes),
     against the canonical set — a canonical namesake is NOT a shadow
     (the javac binding is the canonical; probed P16) ⇒ NULL
     (continue: the ladder proceeds to rung 5 and the remaining
     rungs — only the shadow answer is suppressed, never the gates).
  3. **M-2 — the health-gate consult on the SHADOW arm only**: a
     unique NON-canonical namesake ⇒
     `declaredUniverseHealthy(scanner) ? SHADOWED : UNPROVABLE` —
     the FIRST production consumer of the T-2 gate. The degrade's
     health reasons ride the abstaining marker automatically through
     the T-2 wrapper merge (nothing new is appended here). Zero
     namesakes ⇒ NULL (continue).

### 2.2 The ladder wiring (`WildcardBindingResolution.adjudicateRaw`)

Between `namesakeOrArmVerdict` and the rung-5 block:

```java
if (definite == null) {
  // Rung 3 — the cross-file same-package SOURCE namesake (T-3, #318)
  Verdict samePackage = WildcardBindingUniverse.samePackageAdjudication(
      scanner, file, simpleName, canonicalFqns);
  if (samePackage == Verdict.UNPROVABLE) {
    return Verdict.UNPROVABLE;
  }
  if (samePackage == Verdict.SHADOWED) {
    definite = Verdict.SHADOWED;
  }
}
```

The duplicate abstention returns BEFORE rung 5 (the site is
error-typed — no binary consult can rescue it); a canonical identity
or an empty namesake set CONTINUES to rung 5 (the binary shadow is a
POSITIVE hit that never degrades — GROUP D; the canonical-identity
continue keeps that arm reachable). The poison wrapper at the
definite exit is UNCHANGED: a rung-3 SHADOWED over a collected
entry-gate UNKNOWN degrades with the reasons riding along (the R18-7
Grand-shaped cell pins it; the poison is collected once at the entry
gate, never re-derived per rung — the T-1 contract).

**No new reason vocabulary** — the reference appends none; the
degrade's visibility rides the T-2 health merge, and the duplicate
abstention is a shape abstention (empty diagnostics under a healthy
universe).

### 2.3 Prose that rides the squash

- `WildcardBindingResolution` class javadoc: rung 3 filled (T-3), the
  stubbed-rung list updated (4 and 6–8 remain), the R11-2 count rule,
  the P16 identity rule, the M-2 health consult.
- `WildcardBindingUniverse` javadoc: the rung-3 section beside rung 5
  (the declared-universe SOURCE consult; the count-first discipline;
  the health-gate consult).
- `declaredUniverseHealthy` javadoc: its T-3-consumer sentence is
  already present (naming the rung-3 degrade); the now-stale tail is
  the "at T-2 … pinned by the seam cells only" clause — amended.
- `adjudicateRaw`'s INLINE stub comment ("Rungs 3–4 and 6–8 stub
  ABSTAIN", WildcardBindingResolution.java:211-217) — rung 3 leaves
  that list; amended in place.
- `AnnotationSurfaceWildcard`'s TWO seam notes (lines ~26-28 and
  ~66-69, the "not-yet-landed rungs" clauses): neither NAMES rung 3
  and both stay non-false after T-3 (rungs 4/6–8 still stub; the
  single-type arm stays the only PROVEN path) — reviewed and left
  accurate as-is, or lightly amended to state rung 3's definite
  SHADOWED among the ladder's answers (round-3 fold: the bullet
  previously pointed an implementer at a nonexistent literal rung-3
  mention).
- `EntrySurfaceCoverageLedger` entry 9: append the T-3 sentence
  beside the T-2 one (rung 3 landed — a unique non-canonical
  same-package SOURCE namesake is a definite unmarked SHADOWED,
  degrading to UNPROVABLE on an unhealthy walk; duplicates abstain).
- `FrameworkRouteScanning`'s trust-fold comment (line ~304-309: "the
  not-yet-landed rungs stub ABSTAIN until T-6's PROVEN baseline")
  — rung 3 leaves the stub list; amended (the round-2 fold: a
  production sibling of the seam's own clause).
- The matching TEST-cell comments
  (`GeneratedRouteMethodValueSurfaceMatrixTest:147-152`,
  `GeneratedRouteMediaSurfaceMatrixTest:199-204`) are RECEIPTED
  UNTOUCHED — the zero-edits rule keeps them; the T-2 precedent left
  its own; the deviation stated here per the stale-prose audit law.
- The reference's stale prose is NOT transplanted (rebuilt fresh).

## 3. Acceptance cells (RED first, then minimal GREEN)

New test class `WildcardSamePackageNamesakeTest` (the
`WildcardBinaryUniverseTest` helper patterns: the builder-based
`scan` with `extraDeclaredRoot`, the `seam` direct-adjudication
helper — EXTENDED with a custom-canonical variant, `routeDiagnostics`,
`routeAbstentionCode`). Standard fixture: `package demo; import
jakarta.ws.rs.*;` + qualified class `@jakarta.ws.rs.Path("/api")` +
simple method `@Path("/items")` — plus, per cell, the namesake
file(s).

The red/green split (plan-review round-1 receipt: main's guard
already abstains WITH the marker for every shape rung 3 answers
differently, so the RED arms are the marker-REMOVAL and the control
halves — never the abstention itself):
1. `samePackageSourceNamesakeShadows` — RED-by-run on the marker:
   `demo/Path.java` declaring a top-level `@interface Path` ⇒ route
   `/api` ONLY, NO marker, EMPTY diagnostics (main abstains WITH the
   marker).
2. `canonicalSamePackageNamesakeIsNotAShadowAtTheSeam` — the
   non-framework canonical (P16, the withdrawal's replacement): site
   `custom/Usage.java` carrying BOTH `import custom.*;` AND `import
   jakarta.ws.rs.*;` beside the simple `@Path("/items")`, namesake
   `custom/Path.java` (round-2 fold: BOTH on-demand imports must be
   present — the primary half is bound through `custom` and the
   control half through `jakarta.ws.rs`; with only `custom.*` the
   control's registry set fails the entry gate
   NOT_WILDCARD_BOUND). Canonical set `Set.of("custom.Path")` at a
   DIRECT `adjudicate` call ⇒ UNPROVABLE (the identity continue; at
   T-3 the guard abstains — this PRIMARY half is GREEN on main, a
   wrong-rung-3 guard). The CONTROL half is the RED arm: the same
   fixture against the REGISTRY canonical set ⇒ SHADOWED at the seam
   (main abstains — the identity compare is load-bearing both ways).
3. `duplicateSamePackageNamesakesAbstain` — GREEN regression pin
   (main's guard abstains with the marker; the cell guards a
   FIRST-MATCH implementation, which mints an unmarked SHADOWED and
   fails it): `demo/Path.java` AND `demo/Other.java` — the latter
   declaring `class Other {}` FOLLOWED by a SECONDARY top-level
   `@interface Path` (round-2 fold: the secondary shape pins the
   `typeDeclarations`-based count — a walk-keyed implementation
   misses it; `extractTypeDeclarations` TextLayer08:112-127 sees
   every top-level declaration, the walk's by-typeName key only the
   file's primary) — illegal Java alongside `demo/Path.java`'s own
   `Path` (the parser accepts; the harness scans textually past the
   compile error, the T-1 precedent) ⇒ `/api` + marker + EMPTY
   diagnostics.
4. `canonicalDuplicateNamesakesAbstainBeforeTheIdentityFilter` — the
   R11-2 canonical arm, made DISCRIMINATING at T-3 through the reason
   channel: TWO `custom/Path` namesakes (`custom/Path.java` and a
   secondary top-level `@interface Path` in `custom/Other.java` —
   the cell-3 shape), canonical `custom.Path`, a corrupt-jar
   dependency, and the site carrying the cell-2 DUAL on-demand
   imports (`import custom.*;` — the gate passes for the custom
   canonical; round-3 fold: without it the gate declines and the
   reason-channel red arm never materializes). Correct: rung 3
   abstains BEFORE rung 5 ⇒
   diagnostics carries `unreadable_binary_input:<jar>` (the wrapper's
   health merge) but NOT `unreadable_binary_lookup:custom/Path.class`
   (rung 5 never ran). A filter-first implementation continues to
   rung 5, consults the corrupt jar, and mints the lookup reason —
   the cell fails.
5. `rungThreeShadowedDegradesOnTheUnhealthyWalk` — the M-2
   interaction (the round-12 shape): the unique namesake of cell 1
   PLUS a MISSING declared TEST root (`extraDeclaredRoot` naming a
   nonexistent path) ⇒ `/api` + marker + `missing_declared_root:`
   riding the diagnostics (this DEGRADE half is GREEN on main — the
   T-2 health merge already paints the guard abstention); the RED
   arm is the HEALTHY CONTROL: the same fixture without the extra
   root ⇒ SHADOWED, NO marker (main abstains with the marker — a
   missing degrade fails it). The clean-callee scoping control (a
   qualified-spellings second file) carries neither marker nor
   reason.
6. `singleTypeImportArmOutranksTheSamePackageNamesake` — GREEN
   regression pin (JLS 6.4.1: single-type import > same-package):
   `import jakarta.ws.rs.Path;` + the wildcard + the cell-1 namesake
   ⇒ `/api/items` TRUSTED, no marker (a rung-3-before-arm ordering
   mints SHADOWED and fails the cell).
7. `rungThreeShadowedFlippedByEntryGateUnknown` — the poison flip,
   pinned through the DURABLY-UNKNOWN Grand fixture (R18-7): `import
   static other.Holder.Path;` with `other/Holder.java extends
   Parent`, `other/Parent.java extends Grand`, `other/Grand.java`
   declaring the member `@interface Path` (the kind stays UNKNOWN
   after T-5 lands — the deeper-hierarchy kind abstention — so the
   cell survives T-5/T-6), beside the cell-1 namesake ⇒ `/api` +
   marker + `static_import_kind_unresolved:other.Holder` (the T-5
   tier may amend the reason vocabulary with its own squash; the
   VERDICT flip is the durable pin). The PRIMARY half is GREEN on
   main (the guard abstains with the marker and the reason); the RED
   arm is the CONTROL without the static import: SHADOWED, NO marker
   (main abstains with the marker — the flip is observable only
   through it).
8. `namesakeInDeclaredButUnselectedRootShadows` — the
   declared-universe semantic: the namesake lives in a DECLARED
   TEST-scope root (selected profile production ⇒ the namesake is
   NOT in the selected files) ⇒ SHADOWED, `/api`, no marker (a
   `files()`-based implementation misses it and abstains with the
   marker — the cell fails; the walk is the model of javac's
   universe, the reference shape).
9b. `dollarPackageNamesakeShadows` (CodeRabbit round 1 on PR #337 —
   the §8 coverage map's cell; the literal-`$` package boundary).
9. `blankPackageSamePackageNamesakeShadows` — RED-by-run on the
   marker: the boundary family (AGENTS: probe by run): default-package
   site + default-package namesake (typeContaining renders the bare
   `Path`) ⇒ SHADOWED at the route (`Usage#h` observables, the T-2
   cell-15a harness pattern; main abstains with the marker).
10. `nestedNamesakeInAnotherFileIsNotARungThreeNamesake` —
   RED-by-run on the marker: `demo/Path.java` (top-level) +
   `demo/Other.java` with a MEMBER `@interface Path` inside `class
   Other` ⇒ the nested declaration is filtered (`isNested`,
   positional) ⇒ count 1 ⇒ SHADOWED, no marker (main abstains with
   the marker; a span-blind count reads 2 and abstains — the cell
   fails on the GREEN side).
11. `nestedOnlyNamesakeDoesNotShadow` — GREEN regression pin: a
    member namesake alone (no top-level namesake anywhere) is not in
    scope by simple name from another CU (JLS 6.5) ⇒ the abstention
    stands (`/api` + marker), pinning that rung 3 does not
    over-reach.

Sanctioned edits to EXISTING cells: NONE (the §1 sweep receipts that
no wildcard route fixture carries a cross-file same-package top-level
namesake; the T-1/T-2 cells keep passing unchanged — rung 3 only
NARROWS the abstention, and every T-1/T-2-asserted marker sits on a
fixture rung 3 cannot answer).

## 4. Probes

- All cells are deterministic (no chmod shapes: the M-2 trigger is a
  MISSING declared root, not permission bits) — they fire on helios08
  AND locally, carrying their own branch coverage to the 85% floor.
- The blank-package and custom-package site shapes reuse the
  T-2-proven harness acceptance (cell 15a / cell 17 patterns).
- The Grand fixture's kind-UNKNOWN durability is javac-probed by the
  reference (P-receipts, PLAN-264 round 18) — re-probed at T-5's
  tier, not here; the T-3 pin is the flip, not the reason string.

## 5. Gates (helios08, ~/p264t3, sequential; marker-file watchers)

`mvn clean test` (JAVA_HOME=/root/.cache/project-lightpath/jdk-17.0.21.1+2,
/root/.cache/project-lightpath/apache-maven-3.9.11/bin/mvn,
ADAPTER_TEST_PARALLELISM=8, zero failures) → `make java-lint`
(JDK_BOOTSTRAP the same JDK; refresh ONLY the entries this change
shifts, with rationale — `WildcardBindingUniverse` grows by the rung-3
machinery) → `make adapter-coverage`
(JDK25_BOOTSTRAP=/root/.cache/project-lightpath/jdk-25.0.5.1+2; 85%
floor; the rung-3 surface is covered by cells 1–11 — all
deterministic, no root-skip shapes).

TDD: RED_318 receipt (the plan-review round-1 re-enumeration, the
round-2 amendment): cells 1, 8, 9, 10 RED-BY-RUN on the marker;
cell 4 RED-BY-RUN via the REASON CHANNEL (main's rung 5 mints
`unreadable_binary_lookup:custom/Path.class` on the corrupt jar —
the duplicate abstention must suppress it; verdict and marker are
identical on main); cells 2, 5, 7 red via their CONTROL halves (the
primary halves are green on main — the guard abstains with the
marker); cells 3, 6, 11 GREEN regression pins (3 guards a
first-match implementation, 6 the JLS precedence order, 11 the
rung's reach) → GREEN_318 (minimal: the rung-3 machinery + the
ladder wiring + the prose) → REFACTOR under green.
ONE squashed commit off main; PR title references #318 and #264; the
PR links to issue #318.

## 6. Residuals REGISTERED on parent #264 (never re-fixed here)

- The canonical-package route-observable limitation (carried from
  T-2's cell-17 note; T-3's canonical identity cell is the SEAM pin
  the withdrawal named — the route-observable arm stays withdrawn).
- The R7-2 per-analysis memoization follow-up, now covering rung 3's
  per-adjudication flattened-sources scan (the same cost class as the
  reference's).
- The literal-`$` package edge of the rung-3 identity compare is
  FIXED by the CodeRabbit round-1 fold on PR #337 (the compare is
  VERBATIM; a separate `jakarta$ws.rs.Path` shadows `import
  jakarta.ws.rs.*` as it must) — the registration's "unreachable"
  claim was wrong and the finding's coverage map lives in §8. The
  implicit-class `$`-join rendering below is the surviving arm of
  this residual (the round-1 review fold splits the sentence: the
  compare's `$`, if any, is a literal package spelling or that
  implicit-class rendering; neither is ever a canonical spelling).
- The TextLayer00 one-sided `$`-to-dot conflation (the fresh-eyes
  round-1 fold on the CR round, PR #337): `qualifiedDeclaredTypeCandidates`
  (TextLayer00:90-105) converts a declared candidate one-sidedly
  against a dotted source spelling, and its candidate set
  (`allDeclaredTypeNames`) carries literal-`$` top-level FQNs —
  RUN-PROBED: the dotted `jakarta.ws.rs.Path` resolves the declared
  `jakarta$ws.rs.Path`. Consumers: `declaredOwnerCandidates`
  (TextLayer20:34-39, javac-correlation owner resolution) and
  `resolveParentType` (TextLayer21:116-135) — a wrong resolved-type
  candidate, the primary-bug-class direction. PRE-EXISTING main
  behavior in the declared-type-candidate machinery, NOT the wildcard
  ladder, NOT this PR's diff; its fix shifts the javac-correlation and
  parent-resolution lanes and belongs to its own tier. Registered on
  the parent #264 residual register with the probe receipt.
- Bodyless/unmatched-brace namesake declarations (plan-review
  round-1 MINOR): `extractTypeDeclarations` silently skips a
  declaration whose `{`/`}` cannot be matched while the read layer
  still parses the file — the R11-2 count undercounts and NO
  `unparsed_declared_file` reason fires (the read succeeded). A
  silent-incomplete-scan shape the reference shares; registered on
  the parent, never re-fixed here.
- Implicit-class (compact-source) member namesakes (plan-review
  round-1 MINOR): in an implicit-class file a member type has no
  enclosing TypeInfo ⇒ `isNested` false and `typeContaining` renders
  `pkg.Implicit$Path`, so it counts as a top-level namesake javac
  would never bind cross-CU by simple name — direction-safe
  (SHADOWED declines, no fabricated DEFINITE) but a wrong fact
  without a marker; registered on the parent.
- Carried: the MR-jar/leading-slash zip blindness, wildcard-expanded
  dependency entries, the legacy dependencyContains divergence, the
  mirror-unattributable reason loss, the NBSP/unicode-escape
  invisibility family, the legacy probe's pseudo-FQN
  over-approximation, the cross-file inherited member namesake
  (FLPATH-5124 — T-4's clause-tier rung; the
  `ladderDoesNotTrustInheritedNamesakeMediaValues` cell is untouched).

## 7. Risks / confidence

- The duplicate fixture (cell 3) and the Grand fixture (cell 7) are
  non-compilable BY CONSTRUCTION — the harness scans textually past
  the compile error (the T-1 precedent, receipted by the RED run).
- The M-2 degrade widens the DIAGNOSTICS payload of the abstaining
  marker only on unhealthy universes — no T-1/T-2 pin moves (their
  fixtures are healthy, receipted in the §1 sweep).
- PMD may force helper placement (the rung-3 machinery into
  `WildcardBindingUniverse` or a sibling); keep behavior identical
  and document the placement in the commit message.
- Confidence: 93% after the plan-review round-2 fold (NEEDS-WORK 90 →
  folded: cell 2's control-half fixture carries BOTH on-demand
  imports; cell 4 restored to the §5 receipt with its reason-channel
  red arm; cell 3's second namesake is a SECONDARY top-level
  declaration, pinning the typeDeclarations-based count;
  FrameworkRouteScanning's sibling clause joins §2.3 with the
  test-comment deviation receipted). Both rounds verified the design
  sound against the reference and the live tree; the remaining risk
  is the empirical RED run and the helios08 gates.

## 8. The CodeRabbit round-1 resolution (the coderabbit-review-loop
## coverage map — the $-tolerance finding, PR #337 comment
## r4980264433)

**Both fields verbatim (they AGREE):** Issue field — "For an
occurrence in `jakarta$ws.rs`, a separate `jakarta$ws.rs.Path` must
shadow `import jakarta.ws.rs.*`. This replacement changes the
namesake to `jakarta.ws.rs.Path` and incorrectly treats it as
canonical. With no binary hit, the ladder returns `UNPROVABLE`
instead of `SHADOWED`." Prompt field — "Update the namesake
comparison in `WildcardBindingUniverse` to preserve literal dollar
signs in top-level FQNs; do not replace `$` with `.`. Keep nested
declarations excluded and ensure a separate `jakarta$ws.rs.Path` can
shadow `import jakarta.ws.rs.*` when there is no binary hit."

**Validity:** VALID — this is the §6 literal-`$` residual, and the
registration's "unreachable against the registry's framework
canonicals" was WRONG: `jakarta$ws.rs.Path`.replace('$','.') IS a
registry canonical. The tolerance has NO defensible role at rung 3:
the compared FQN is a TOP-LEVEL declaration's rendering (nested
declarations are excluded upstream by `isNested`; the ONE residual
exception is the implicit-class member rendering of §6,
`pkg.Implicit$Path` — its `$`-join is never equal to a dotted
canonical either, so the verbatim compare is direction-safe for it
too — the round-1 review fold), so its `$`, if any, is literal or
that residual — either way never a canonical spelling — converting it
is always wrong. The declaredNameOf precedent converts NESTING
`$`-joins, a shape rung 3 cannot see.

| requirement | code location | probe or evidence | observed result |
|---|---|---|---|
| Preserve literal `$` in the top-level FQN compare (both fields) | `samePackageAdjudication` — drop the `replace('$','.')`, compare verbatim | new cell `dollarPackageNamesakeShadows` (the bot's own example: site `jakarta$ws.rs` + namesake `jakarta$ws.rs/Path.java` + `import jakarta.ws.rs.*;` ⇒ SHADOWED, `/api` only, no marker) | GREEN by run after the fix: 12/12 cells pass (was RED on 512218de: the marker fired, `Tests run: 12, Failures: 1`) |
| A separate `jakarta$ws.rs.Path` shadows with no binary hit | same cell — the binary inputs stay declared-absent (on the RED trace rung 5 reads ABSENT and the guard abstains; on the GREEN side rung 3's definite verdict short-circuits rung 5) | route run | `/api` only, no marker, empty diagnostics — the verdict comes from rung 3 |
| The true-canonical direction keeps working | cell 2 unchanged (`custom.Path` verbatim == `custom.Path` canonical ⇒ continue) | the existing 11 cells re-run green | 74/74 across the three wildcard suites (`Tests run: 74, Failures: 0`) |
| Nested declarations stay excluded | `isNested` untouched | cells 10/11 | green by run (same 74/74 receipt) |
| Sibling sweep: every `replace('$','.')` in main/ | InactiveWitnessTypes:120-121 (BOTH sides converted — symmetric, with its own decline-safe boundary receipt at its javadoc :100-108); TextLayer18:187/202 (nested-name $-joins, both arms); QuartzJobRegistrationScanning:186-188 (its own javadoc at :170 states the careful prefix-strip discipline); AdvisoryFactMentions:105 / AttestationReverseChainComposition:222 (one-sided renderings of NESTED names — the legitimate declaredNameOf shape); TextLayer00:90-105 — WRONG in the round's first draft (the fresh-eyes round-1 fold): the compare at :90-91 is ONE-SIDED and its candidate set (`allDeclaredTypeNames`, `typeContaining` renderings) includes literal-`$` TOP-LEVEL FQNs, so the defect class IS shared — RUN-PROBED (the ephemeral scratch probe, deleted after the run): `qualifiedDeclaredTypeCandidates("jakarta.ws.rs.Path", site, declared)` returns `[jakarta$ws.rs.Path]` — the dotted spelling conflates with the literal-`$` declared rendering; consumers: `declaredOwnerCandidates` (TextLayer20:34-39, the javac-correlation owner resolution) and `resolveParentType` (TextLayer21:116-135) — a wrong resolved-type candidate, the primary-bug-class direction; rung 5's `binaryFqn` and the arm's `selfFqn` compare VERBATIM already | run probe (receipt above) | the flagged site is fixed by this round; the TextLayer00 sibling is PRE-EXISTING MAIN behavior in the declared-type-candidate machinery (NOT this PR's diff, NOT the wildcard ladder) — REGISTERED on parent #264's residual register with the probe receipt and the direction-of-error analysis; its fix shifts the javac-correlation and parent-resolution lanes and belongs to its own tier, never smuggled into this PR |
| Stale prose (skill (d)) | the inline comment at the compare ("the $-to-dot tolerance is the declaredNameOf precedent"); PLAN-318 §2.1 item 2 (the tolerance clause); §6's residual bullet | prose folds | (folded) |

**RED/GREEN**: the new cell is RED on 512218de (the tolerance
converts ⇒ identity continue ⇒ rung 5 ABSENT ⇒ the guard abstains
WITH the marker); GREEN after the one-line fix. The §6 residual is
REWRITTEN (the rung-3 arm of the literal-`$` edge is FIXED by this
round; the implicit-class rendering residual stays).
