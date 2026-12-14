# PLAN-264 — Cross-file wildcard-binding resolution: the full type universe behind the trust probe

Issue #264, carved from PR #263's trust-and-mark fold (issue #262, RESOLUTION-262's
CodeRabbit round-4/5 receipts). Branch: `issue-264-cross-file-resolution`,
based on `origin/main` `37fe0fe7` (fast-forwarded in this worktree; the local
branch pointed at the pre-#263 tree and was `git merge --ff-only origin/main`).

CONFIDENCE: **0.86 pre-review** (see §9 for the deduction ledger). Every §0
fact was verified in THIS tree; the two javac behavior claims the design rests
on were probed empirically in a scratch tree (receipts in §0, last two rows).

## 0. Preflight facts (each verified in this tree, 2026-12-14)

- **The trust-and-mark fold is live and fragment-scoped.**
  `AnnotationSurfaceRegistry.wildcardCanonicalAmbiguity(row, file, owner,
  rawBlock)` (ASR:312-363) is the probe: canonical-simple absent, no
  single-type import of the name, no same-CU top-level namesake
  (`sameFileTopLevelNamesake`, ASR:372-387), no scope-aware member namesake
  (`memberTypeShadowsImportFor[Header]`, TL12:100/170), a simple occurrence
  present, and one of the row's canonical packages on-demand-imported ⇒ TRUE.
  `wildcardTrustedArguments` (ASR:281-296) then extracts the simple
  occurrence's arguments; `wildcardAmbiguityEvidence` (ASR:395-402) attaches
  `route_values_wildcard_ambiguous`. The probe is STATIC and sees only `file`
  — it cannot consult any other file. That is the residual this issue closes.
- **The probe has exactly three production consumer sites**, all with a
  `scanner` in hand: `FrameworkRouteScanning.routesForAnnotation` (FRS:307-309
  method-path trust + :322-327 marker), `FrameworkRouteValues.classValues`
  (FRV:86-96, via `trustedOrDefault` FRV:138-145) and `FrameworkRouteValues.
  mediaValues` (FRV:266-276, class + method rows). Signature threading is
  local to the route lane; no other caller exists (find_referencing_symbols
  receipt, this session).
- **The FES mechanism lane and the Arc veto lane gate through the shared
  engine**: `FrameworkEntrypointScanning.addMatchingMechanisms` (FES:315-318)
  and `ArcVetoScanning` (:71-79, plus the shadow guard at :89-91) call
  `canonicalAnnotationOccurrences` — an on-demand-imported `@KafkaListener`
  or `@Vetoed` is DECLINED today (importedTypes reads explicit imports only,
  TL12:56). These are the lanes whose contract pins flip when the family-wide
  wildcard arm lands.
- **The four contract pins** (the #262 attempt's empirical receipt, PLAN-262
  §5): `SpringDataDelegationLadderTest.inheritedQueryMemberTypeShadowsThe-
  WildcardImport` (:506) and `.samePackageQueryAnnotationShadowsTheWildcard-
  Import` (:445) — both shadow files ARE in the selected set; they broke the
  #262 attempt because that attempt's in-file checks could not see CROSS-FILE
  namesakes. `FrameworkEntrypointFactsTest.wildcardImportListenerIsSuppressed`
  (:243) and `.k53VetoedWildcardImportEmits` (:8834) — both fixtures are
  shadow-free; they pin the family-wide DECLINE and flip to EMIT (listener)
  and SUPPRESS (veto) under a proven-canonical resolution.
- **A FIFTH manifestation exists**: the e2e scenario
  `spring-listeners/wildcard-import-decline` (expected-facts.json pins
  `expectedAbsent` for `demo.Wildcard#onKafka`; the fixture carries
  `import org.springframework.kafka.annotation.*;` and no shadow). It flips
  with the FES pin. The scoping e2e (`scoping/same-package-beats-on-demand-
  import`) is the CALL-resolution lane (resolveReferenceType, already
  same-package-aware) and does NOT flip.
- **The full-universe vehicle exists**: `AdvisoryDeclaredRootWalk`
  (ADR:33-309) walks EVERY declared root (any scope, any inclusion,
  `declaredRootsBySpecificity()`), memoizes (`walked()`), records — never
  throws — `missingDeclaredRoots()` and `unparsedDeclaredFiles()`, and
  computes `admittedToDefaultFacts` per file against the DEFAULT scan's
  membership (ADR:174-212). `SourceMetadataScannerState.files()` (State:347)
  is the SELECTED fragment; the walk is the superset the charter names.
  Constraint carried from #71: advisory ANSWERS are never admitted to the
  default fact set — this plan uses the walk only to VETO or PROVE bindings
  inside the existing binding engine (the veto direction is pure decline;
  the proven-admit direction is bounded by §3's health gate), never to mint
  advisory facts.
- **The cross-file shadow machinery exists selected-set-scoped**:
  `InheritedSuperclassResolution.samePackageTypeName` (ISR:103-125, any
  declaration position, unique-match) and `inheritedMemberTypeShadowsImport
  [IncludingSelf]` (ISR:159-203, single-level superclass, JLS 8.5/8.2
  inheritance visibility) — both consult `scanner.files()` only.
  `SourceMetadataScannerRepositoryLayer:152-160` is the same-package Query
  veto that keeps the two SpringData pins green today (first-top-level-type
  bias via `simpleTypeName()`, unlike ISR's any-position arm).
- **The classpath is consultable**: `SourceMetadataScannerConfigurationLayer:
  134-140` already checks `dependencyContains(entry, relative)` against
  `context.dependencyClasspath()`. `applicationClasses` is a directory in the
  context. Both are enumerable for the same-package binary shadow.
- **SPIKE RECEIPTS** (scratch tree `/private/var/folders/r7/.../opencode/
  spike264`, javac, this session):
  1. A same-package type present ONLY AS A CLASSFILE on the classpath binds
     over an on-demand import — compiles clean, no ambiguity (SPIKE1/1b/3).
     The binary universe is load-bearing for the shadow veto.
  2. Without any same-package type, the on-demand import binds (SPIKE4).
  3. TWO on-demand-imported packages both declaring the name ⇒ javac
     "reference to Thing is ambiguous" — error-typed, the decline shape.

## 1. The design — `WildcardBindingResolution` (the ladder)

One package-private seam, `WildcardBindingResolution`, owning the JLS 6.4.1
adjudication of a wildcard-bound simple spelling. It is consulted by (a) the
route value trust probe (replacing `wildcardCanonicalAmbiguity`'s internals),
(b) the family-wide engine arm (§2), and (c) nothing else in this PR.

```java
enum Verdict { PROVEN_CANONICAL, SHADOWED, UNPROVABLE }
static Verdict adjudicate(SourceMetadataScanner scanner,
    SourceMetadataScannerState.SourceFile file, String owner,
    String simpleName, Set<String> canonical, boolean headerScoped)
```

Ladder (weakest-to-strongest JLS 6.4.1 precedence, each rung returning on a
definite answer):

| # | Rung | Verdict |
|---|------|---------|
| 1 | A simple occurrence of `simpleName` absent from the raw block, or no canonical package on-demand-imported, or a single-type import of the name present | UNPROVABLE (not wildcard-bound; the caller's existing behavior governs — canonical import already handled by `canonicalAnnotationOccurrences`, noncanonical import means provably-not-canonical) |
| 2 | Same-CU top-level namesake; scope-aware member namesake in the enclosing chain (the existing in-file checks, ASR:330-352, kept verbatim) | SHADOWED |
| 3 | **Cross-file same-package TOP-LEVEL namesake over the FULL universe** (declared-root walk; any declaration position, the ISR:103 shape; the CU's own top-level types excluded — rung 2 owns them) | SHADOWED (unique match); UNPROVABLE on duplicates (illegal Java — abstain, marker fires) |
| 4 | **Inherited member namesake from a cross-file superclass** (single level, the AGENTS site-filter rule; `inheritedMemberTypeShadowsImportIncludingSelf` shape re-based onto full-universe superclass lookup; JLS 8.5/8.2 visibility rules carried) | SHADOWED |
| 5 | **Same-package BINARY shadow**: `applicationClasses` and each `dependencyClasspath` entry declaring `<package>/<Name>.class` (the `dependencyContains` precedent) | SHADOWED |
| 6 | **Competing on-demand imports**: any OTHER on-demand-imported package that can supply the name — checked against the JDK known-types list (`onDemandImportedJdkTypes`, TL12:341), the full-universe source types of that package, and the binary universe; TWO canonical packages of the row both on-demand-imported (jakarta+javax) is UNPROVABLE by construction (the adapter cannot prove which single package javac would bind; SPIKE-3 ambiguity shape) | supplier found ⇒ SHADOWED; package not enumerable ⇒ UNPROVABLE |
| 7 | **Walk-health gate**: `missingDeclaredRoots()` or `unparsedDeclaredFiles()` non-empty | UNPROVABLE (absence cannot be proven — the fail-safe direction; the marker stays) |
| 8 | none of the above | PROVEN_CANONICAL |

UNPROVABLE is the fail-safe verdict: the caller keeps the PRE-#264 behavior
(the value arms trust NOTHING extra and the marker fires; the family-wide
engine arm does not admit). PROVEN_CANONICAL and SHADOWED are the two
definite verdicts, each backed by a consulted universe.

**Rung-order note**: rungs 2-6 are a disjunction of shadows; their relative
order matters only for which receipt the decline carries, not the verdict.
Rung 7 gates only the PROVEN verdict (a shadow found on an unhealthy walk
still vetoes — a hit is a hit regardless of walk health elsewhere).

**Cache**: one `AdvisoryDeclaredRootWalk` per SCAN, lazily built on first
genuine wildcard adjudication and memoized (the walk memoizes internally,
ADR:56-58; the scan-scoped holder avoids re-walking per call site). Holder
home: a package-private static `of(SourceMetadataScanner)` factory returning
a small resolver object caching the walk (the `JavacFrameworkAnnotations.of`
precedent, JFA:29-31) — the scanner instance is per-analysis
(`sharedScanner`), and `scanner.context` is the established package-private
access (JAML:24). The walk's reader is the SAME scanner instance, so walked
sources parse consistently with the selected set.

**Cost**: the walk triggers only when rung 1 passes (a genuinely
wildcard-bound simple spelling at a route value/FES/veto site) — the common
case pays the in-file rungs only. Lanes without wildcard imports never walk.

## 2. The family-wide engine arm (scoped opt-in)

`canonicalAnnotationOccurrences` (TL12:49) keeps its signature and strict
behavior — the arm lands as a NEW overload taking the scanner:

```java
static List<AnnotationOccurrence> canonicalAnnotationOccurrences(
    SourceMetadataScanner scanner, SourceFile file, String ownerTypeName,
    String block, String simpleName, Set<String> canonical, boolean headerScoped)
```

Behavior: the strict result, plus — when the strict result declined a simple
occurrence — the wildcard-proven occurrences (`adjudicate == PROVEN_CANONICAL`
admits the simple occurrences as canonical; SHADOWED/UNPROVABLE stay
declined). The existing 7-arg form delegates with the strict-only behavior
(every other consumer unchanged — the family-wide blast radius of the #262
attempt is contained to the lanes the charter names).

**Opt-in callers (this PR)**: `FrameworkEntrypointScanning.
addMatchingMechanisms` (FES:315-318) and `ArcVetoScanning` (:71-79) — the
two lanes the four/eive pins name. The route value arms keep their dedicated
trust channel (§4) because their semantics differ (value extraction with a
marker, not gate admission).

**Deliberately NOT opted in** (each a documented boundary sentence, ledger
updates in §7): the route GATE arms (ROUTE_CLASS_GATE, ROUTE_VERB, the
`:344` presence probe) keep the strict decline — the ledger's "gate decline
remains false silence for class-level wildcard @Path" boundary narrows only
if a follow-up charters it; the injection markers; the Spring route arm;
cdiBean; the repository lane (its same-package veto already rides the
selected set and is superseded for the pins by the ladder's rung 3 — no edit
needed there).

## 3. The four pins + the fifth manifestation (sanctioned test edits)

- `SpringDataDelegationLadderTest.samePackageQueryAnnotationShadowsThe-
  WildcardImport` and `.inheritedQueryMemberTypeShadowsTheWildcardImport`:
  **stay green, UNEDITED** — rungs 3/4 prove the shadow that the repository
  lane's selected-set veto currently asserts. The resolution's proof is
  pinned by NEW cells (§5) that put the same shadows in UNSELECTED files
  (a second declared root with a non-included scope), where the current
  fragment-scoped engine cannot see them.
- `FrameworkEntrypointFactsTest.wildcardImportListenerIsSuppressed`:
  **flips** — the fixture is shadow-free; PROVEN_CANONICAL admits the
  wildcard @KafkaListener. The cell is edited to assert the EMITTED fact
  (renamed `wildcardImportListenerIsResolved`), with the resolution proven
  by the §5 shadow-veto cells (the edited cell alone proves nothing without
  them — the pair is the contract).
- `FrameworkEntrypointFactsTest.k53VetoedWildcardImportEmits`: **flips** —
  the wildcard @Vetoed now fires the veto, suppressing the ConsumeEvent
  fact. Edited to assert suppression (renamed `k53VetoedWildcardImport
  Suppresses`), same pairing rule.
- e2e `spring-listeners/wildcard-import-decline`: **flips** — the scenario
  is renamed (`wildcard-import-resolution`), expected-facts asserts the
  present fact, and the matrixProvenance note cites #264's proven-binding
  receipt. The e2e suite's scenario set is data-driven; the rename follows
  the #231 source-tree resolution (no stale-target phantom).

## 4. The route value arms and the marker narrowing

`wildcardCanonicalAmbiguity`'s internals move into the ladder; the route
lane consults `adjudicate`:

- PROVEN_CANONICAL: the simple occurrences' arguments are trusted (today's
  `wildcardTrustedArguments` shape) and **the marker does NOT fire** — the
  binding is proven, nothing is ambiguous.
- SHADOWED: no trust (the pre-#263 canonical-only extraction stands) and
  **no marker** — the binding is proven NOT canonical.
- UNPROVABLE: no trust, and **the marker fires** — this is the narrowed
  ambiguous shape (unhealthy walk, duplicate same-package namesakes,
  two canonical packages on-demand, an unenumerable competing on-demand
  package).

The generated `wildcard-ambiguity-visibility` axis cells (five classes)
carry fixtures WITHOUT shadows ⇒ they flip from marker-asserts to
marker-absent + value-trusted. The generator axis is edited to cover all
three verdicts: the current no-shadow fixture (PROVEN), plus new SHADOWED
(same-package lookalike in an unselected root) and UNPROVABLE (e.g. a
missing declared root) variants. These are sanctioned edits to #262-authored
cells: they pinned the #263 fold's residual, which this PR closes.

## 5. Equivalence-class matrix (JLS 6.4.1/6.5 for the wildcard-bound name)

Derived from the spec, not from examples; every cell generated or bespoke,
each with its own fixture root (the #259 per-cell-root discipline):

| # | Binding form at the annotation site | javac binds | Expected verdict | Lane |
|---|-------------------------------------|-------------|------------------|------|
| 1 | Wildcard, no shadow anywhere (source, binary, JDK, competing imports) | canonical | PROVEN — trusted, no marker; FES/veto admit | route values + FES + veto |
| 2 | Same-package TOP-LEVEL namesake, UNSELECTED file (out-of-scope declared root) | the namesake | SHADOWED — no trust, no marker; FES declines | all three lanes (RED today: the trust fires and the FES gate is blind) |
| 3 | Same-package namesake at a NON-FIRST declaration position (secondary top-level type in an unselected file) | the namesake | SHADOWED | all three |
| 4 | Same-package namesake only as a CLASSFILE (applicationClasses / dependency jar entry) | the namesake (SPIKE-1) | SHADOWED | route values + FES |
| 5 | Inherited member namesake from a CROSS-FILE superclass (single level; public/protected/package-private-same-package; private never — JLS 8.2) | the member | SHADOWED | route values + FES |
| 6 | Inherited member namesake, superclass in an UNSELECTED file | the member | SHADOWED | route values + FES |
| 7 | Multi-level inheritance chain member namesake | javac binds it; the engine does not follow | UNPROVABLE (the documented FLPATH-5124 house residual, now marker-visible) | route values |
| 8 | Duplicate same-package namesakes (illegal Java) | compile error | UNPROVABLE — marker, no trust | route values |
| 9 | Two canonical packages on-demand-imported (jakarta.* + javax.*) | ambiguous — compile error (SPIKE-3) | UNPROVABLE — marker | route values |
| 10 | A competing on-demand import supplying the name from the JDK known list | the JDK type | SHADOWED | route values |
| 11 | A competing on-demand import of an UNENUMERABLE package (a dependency-jar package with no source) | unknown | UNPROVABLE — marker | route values |
| 12 | Missing declared root / unparsed declared file | unknown | UNPROVABLE — marker | route values |
| 13 | Same-CU top-level namesake / member namesake (the in-file forms) | the namesake | SHADOWED (existing checks; regression cells) | route values |
| 14 | Single-type import of the name (canonical or not) | the import | not wildcard-bound — unchanged behavior (regression cells) | route values |
| 15 | Wildcard-bound @KafkaListener with a same-package `demo.KafkaListener` lookalike in an unselected file | the lookalike | FES declines (the fabricated-entrypoint guard) | FES |
| 16 | Wildcard-bound @Vetoed with an unselected same-package `demo.Vetoed` lookalike | the lookalike | veto does NOT fire — the ConsumeEvent fact emits | veto |
| 17 | The four pins' original shapes (selected-set shadows) | the shadow | unchanged outcomes, now PROVEN by the ladder | ladder (regression) |

Pairwise interactions probed (minimum): shadow × lane (2/5 × route-value /
FES / veto), shadow × scope form (body vs header — the member-namesake
guard's JDK-4901280 split), shadow × site form (class block vs method
block), binary × source shadow co-presence, walk-health × shadow-found
(rung-7 gate), wildcard × qualified-occurrence mix (the qualified arms
untouched), FES admit × bean gate (a wildcard @KafkaListener on a non-bean
still declines), veto × bean gate.

## 6. TDD protocol and gates

- **PLAN_264_01**: this plan (documentation-only commit).
- **Plan review**: fresh adversarial subagent (CodeRabbit-style,
  Engram-grounded), full fact-check of every §0 row and every matrix cell
  against the tree; loop fresh reviewers until zero addressable findings
  and confidence >90%, else escalate to the owner.
- **RED_264_01**: the matrix cells of §5 that are RED today (2, 3, 4, 5, 6,
  15, 16 — the fragment-scoped engine trusts/admits wrongly; plus the
  marker-narrowing cells asserting marker-ABSENT on proven fixtures), as new
  test methods in new test classes (`WildcardBindingResolutionTest`, the
  generated-axis extensions) — zero production edits. The sanctioned pin
  edits (§3) land in the SAME RED commit, already flipped to the
  post-resolution expectations, so the RED run fails on the new cells AND
  on the flipped pins, proving the contract change in one receipt.
- **RED receipt discipline**: the full `make adapter-test` at RED surfaces
  EVERY other test the flipped expectations break — each reconciled against
  the §3 sanctioned list or dispositioned (the #262 attempt's four-pin
  receipt is the prior; the e2e scenario is expected; anything else is a
  finding, not a silent edit).
- **GREEN_264_01**: `WildcardBindingResolution` (§1 ladder), the engine
  overload (§2), the two opt-in callers, the route value arms' verdict
  threading, the walk cache. Gates AFTER (heavy-slot protocol — wait helper
  FIRST, claim within 2 minutes, lane in the foreground for its whole
  lifetime): `make adapter-test` (zero failures), `make java-lint` (zero
  findings, digest-pinned Temurin 17; PMD headroom on the new class and the
  grown FRS/FRV/FES/ASR classes — the baseline holds zero entries for them
  today).
- **REVIEW**: fresh adversarial implementation review of the full diff
  (plan-alignment, FULL-TREE re-hunt of the wildcard-trust class — every
  sibling site, not just the diff's; prose-claim audit; fixture
  pins-nothing audit per AGENTS); loop to IMPL-SOUND >90% or escalate.
- **EVIDENCE_264**: `make adapter-coverage` (85% floor) receipt;
  RESOLUTION-264; ledger/coverage-doc updates (§7).
- Push, PR, `@coderabbitai full review`, disposition findings (rate-limit
  windows via timers), PR watch via wait.start — NOT merging without the
  owner's word.

## 7. Boundary / residual ledger updates (never fixed in-PR)

- Ledger entry 9 (`canonical-family-residuals`) is REWRITTEN: the
  trust-and-mark residual is closed for every shape the full universe can
  prove; the marker's narrowed scope (rungs 7/8/9/11/12 + the multi-level
  inheritance residual) is the new boundary sentence, citing #264.
- NEW residuals, each with direction-of-failure + issue link: (a) multi-level
  inheritance chains and implements-clause namesakes (FLPATH-5124 family,
  ADMIT-direction, now marker-visible instead of silent); (b) unenumerable
  competing on-demand packages (dependency-jar packages with neither source
  nor a classpath entry — the marker stands); (c) the route GATE arms keep
  the strict wildcard decline (false-silence, unchanged); (d) same-package
  types in packages with NO declared root at all (outside every declared
  root — outside the universe, marker stands); (e) the walk's symlink
  envelope divergence (a shadow reachable only through a nested symlink is
  invisible to the default scan but VISIBLE to the walk — divergence is in
  the SAFE direction for rung 3 vetoes, noted for the proven direction).
- `docs/entry-surface-coverage.md` and the generated-matrix axis docs move
  with the ledger.

## 8. Risks

| Risk | Mitigation |
|------|-----------|
| The walk is expensive on large declared-root sets | Lazy per-scan cache; triggers only on genuine wildcard adjudication; lanes without wildcards never walk |
| The proven-admit direction fabricates when the universe is silently incomplete | Rung 7's health gate + the marker on every UNPROVABLE shape; the #209 channel is visibility-only, and the FES/veto admits are gated by the SAME ladder |
| Flipping the FES/e2e pins breaks unknown other pins | The RED full-suite run is the empirical receipt; every breakage reconciled against the sanctioned list (the #262 four-pin precedent) |
| PMD GodClass on the ladder class | The ISR split precedent: rung helpers in their own class if the threshold bites; behavior-identical, documented in the commit message |
| The advisory-walk constraint (#71: advisory answers never admitted to default facts) | The ladder's walk consult is internal to the binding engine; no AdvisoryTypeAnswer/AdvisoryTypeLookup public surface is consumed, and no advisory record reaches the fact set — the owner's #71 ruling is cited in the GREEN commit message |

## 9. Confidence

**0.86 pre-review.** Deductions:
- −5%: the ladder's rung inventory (especially rung 5's binary shadow and
  rung 6's competing-import enumeration) is MY derivation of the JLS
  competition set; the plan-review loop must confirm no rung is missing
  (e.g. static-import-on-demand, type-variable shadows) — each miss is a
  fabrication window.
- −4%: the family-wide-vs-scoped-opt-in decision (§2) is a scope judgment;
  the charter's "family-wide resolution" wording supports the shared helper,
  but the opt-in lane list is my reading of the pins. Owner escalation if
  review contests it.
- −3%: the walk-cache placement and the FES/e2e pin-flip surface (every
  other pin that flips is unknown until the RED run).
- −2%: performance of the walk on the large-archive/sootup lanes is
  unmeasured (the lazy cache bounds it, but the first wildcard adjudication
  in a 1M-entry-adjacent tree is unprobed).

Confidence rises above 90% only after the adversarial plan loop closes with
zero addressable findings and the RED run's reconciliation is clean.
