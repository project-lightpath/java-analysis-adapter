# PLAN-264 — Cross-file wildcard-binding resolution: the full type universe behind the trust probe

Issue #264, carved from PR #263's trust-and-mark fold (issue #262, RESOLUTION-262's
CodeRabbit round-4/5 receipts). Branch: `issue-264-cross-file-resolution`,
based on `origin/main` `37fe0fe7` (fast-forwarded in this worktree; the local
branch pointed at the pre-#263 tree and was `git merge --ff-only origin/main`).

**Round-1 fold (NEEDS-WORK 0.45): M1** rung-6 verdict fixed (a competing
on-demand supplier is javac-AMBIGUOUS, never SHADOWED — the plan's own
SPIKE-3 receipt, previously self-contradicted); **M2** the repository
lane's hand-rolled wildcard arm is now IN scope (opted into the ladder —
its unselected-file window was a live false-DEFINITE and §3/§5's "proven
by the ladder" prose was false); **M3/M4** single-static-import and
type-parameter rungs added; **M5** every
`canonicalAnnotationOccurrences` consumer dispositioned (§2 table); **M6**
binary-universe gate made explicit (the declared-universe ruling, §1);
**M7** walk-cache home moved onto the scanner instance; **m1** the
generated-axis flip list corrected (2 marker assertions, not 5 classes);
**m2** line cites replaced by symbol names; **m3** per-pin RED
failure-cause receipts; **m4** cache init discipline stated.**

**Round-2 fold (fresh reviewer, NEEDS-WORK 0.72 — all §0 facts re-verified
and held): M1** static-import-ON-DEMAND is a competing supplier (extracted
and enumerated across the universe; unenumerable ⇒ UNPROVABLE — a
fabrication window closed); **M2** the type-parameter rung split into its
own error-typed UNPROVABLE rung 2b (the SHADOWED placement contradicted
§4/§5/§7); **M3** the §1a-vs-rung-6 collision resolved by the explicit
carve-out: an IMPORT STATEMENT declares its supplier (health-gated,
unenumerable ⇒ UNPROVABLE), a merely-absent universe input is
declared-absent; **M4** the single-level inherited-member-over-SINGLE-TYPE-
import false-DEFINITE (pre-existing, every opted-in lane) ledgered in §7(a)
with manifestations enumerated and a follow-up issue at close-out; **m1**
the IncludingSelf variant is site-form-pinned (header vs body); **m2**
cells 17/18 and the FES/veto halves of 2/3/5/6 reclassified GREEN-at-RED
regression guards; **m3** the repository arm's local-class precision
deltas pinned as cells 21/22; **m4** rung 3 must iterate typeDeclarations
per walked file (the walk's key map is first-top-level-biased); **m5**
java.lang named in rung 6 + residual; **m6** cache prose, lane-column
rationale, cell-9 both-suppliers clause.**

**Round-3 fold (fresh reviewer, NEEDS-WORK 0.82 — all round-2 folds
verified and held): M1** rungs 7/8 restored as table rows (the round-2
rewrite dropped them) + the rung-order note rewritten for the post-2b
verdict structure (order now decides the verdict CLASS); **M2** cell 2's
repository half re-reclassified RED (the arm ADMITS the unselected shadow
today — round-2 m2 over-swept); **M3** the §6 RED enumeration re-derived
per half against the probe's actual four arms (trust-narrowing cells
7-12/15b/16 now enumerated; cell 15 doubly RED); **M4** rung 3 gains the
top-level-only containment filter (a nested/local namesake in another CU
never shadows — a fabricated-SHADOWED window) + rung 4's
duplicates-abstain + cell 23; **M5** the anonymous/local-owner abstention
rung 6b + cell 24 (unresolvable chains keep the marker); **M6** the seam
signature gains the occurrence-site input (`rawBlock`, mirroring the
probe's own signature); **m1** §7's rung attribution fixed; **m2** the
NOT_WILDCARD_BOUND verdict token (rung 1 ≠ marker); **m3** the
both-canonical-unenumerable edge health-gated in rung 6 + §1a; **m4**
cell 4 gains the veto lane; **m5** compact-file implicit classes
ledgered; **m6** cell 5's classification parenthetical.**

**Round-4 fold (fresh reviewer, NEEDS-WORK 0.80 — all prior folds verified
and held): F1** rung 4b added (multi-level inherited-member
unenumerability ⇒ UNPROVABLE+marker — cell 7 previously fell through to
PROVEN, strictly worse than today; blast radius in §8); **F2** rung 2b
pinned BEFORE rung 2 (a type-parameter × member-namesake co-presence is
error-typed, never a member shadow) + cell 25; **F3** cell 23 re-bucketed
(green-at-RED guard on both lanes) + the 20/21/22 direction parenthetical
corrected (declined→admitted); **F4** the FES halves of 15/15b and cell
5's repository half added to the guard list; **F5** the blanket
"repository declines everything" sentence corrected (the arm admits);
**F6** cell 19's verdict column fixed (SHADOWED, the ladder proves the
shadow); **F7** the NOT_WILDCARD_BOUND parenthetical lists all four
rung-1 arms; **F8** rung 2b's header-form arm restricted to the
enclosing chain (JDK-4901280 analog — `@Path class Foo<Path>` binds the
wildcard ⇒ PROVEN), cell 16 split-expectation.**

**Round-5 fold (fresh reviewer, NEEDS-WORK 0.72, javac probes on the
pinned Temurin 17 — receipts P1-P4 in §0): M1** the round-4 F8 carve-out
FALSIFIED by probe P1 (`@Path class Foo<Path>` is an ERROR — JLS 6.3
scopes a class type parameter over the ENTIRE declaration; the
JDK-4901280 analogy applies to self-MEMBER types only, P1c): rung 2b's
header arm covers the owner's OWN type parameters at BOTH site forms,
cell 16 uniform UNPROVABLE, cell 25 split by site form; **M2** rung 4b
extended to implements clauses (probes P3/P3b: a direct superinterface
member namesake wins the binding; the round-4 extends-only trigger left
a silent false-DEFINITE that falsified §7(a)) + cell 26; **M3** rung 4's
superclass resolution declared source-walk + declared-binary, with
unenumerable/unresolvable superclasses abstaining + cell 27; **m1**
rung-1 token fixed to NOT_WILDCARD_BOUND; **m2** the table's 2-before-2b
row order annotated as reading-flow-only; **m3** §6 guard orphans added
(cells 13/14, cell 1's repository half, 26/27 halves); **m4** cell 15's
"unchanged behavior" corrected (the behavior change IS the cell);
**m5** cell 23's half relabel.**

**Round-6 fold (fresh reviewer, NEEDS-WORK 0.88 — all probes P1-P4
reproduced, the 2b-uniform × 2-split interaction matrix derived with NO
wrong-verdict interaction): M1** cells 26/27's repository halves
re-classified RED (today's arm admits both shapes; the guard-list entry
was self-contradictory); **M2** cell 25's stale duplicate bullet deleted
and the header form corrected to red-on-TRUST-only (the marker is
present on both sides — the cell-24 pattern; the round-5 "both trust and
marker" claim would have written a pins-nothing assertion); **m1** §4's
UNPROVABLE list gains rung 4b; **m2** residual (d) aligned with §1a/(b)
(declared-absent, admit-direction); plus residual (g) — the enclosing
static-nested type-parameter over-abstention (safe direction).**

**Round-8 fold (self-found at RED-implementation preflight, verified
against the lane's fact-minting direction): the verdict→behavior mapping
is LANE-SPECIFIC.** The repository lane's decline direction MINTS the
delegated_implementation fact at DEFINITE (the false-DEFINITE class), so
its abstention is the ADMISSION, not the decline: SHADOWED → decline
(the proven lookalike binding — rungs 3/4 fire before rung 4b);
PROVEN and UNPROVABLE → ADMIT. Consequences folded: the repository
halves of cells 7/26/27 re-classified GUARDS (4b abstention preserves
today's admission); the precision-gain cells 20/21/22 re-mechanized
(UNPROVABLE→admit, not PROVEN — every repository interface extends an
unresolvable library superinterface, so the lane's PROVEN is
unreachable); the repository lane GAINS vetoes in the decline direction
and admissions on the precision side (round-8 verification). The §6 lists
and §5 rows 7/20/21/22/26/27 updated; §2's mapping section added.**

CONFIDENCE: **0.91 pre-RED** (see §9). Every §0 fact was verified in
THIS tree (rounds 1-2 re-verified all structural claims); the javac
behavior claims the design rests on were probed empirically in a scratch
tree (receipts in §0, last rows). Line numbers are drift-prone and
deliberately NOT cited — symbol names + method identities are the
references.

## 0. Preflight facts (each verified in this tree, 2026-12-14)

- **The trust-and-mark fold is live and fragment-scoped.**
  `AnnotationSurfaceRegistry.wildcardCanonicalAmbiguity` (the probe),
  `wildcardTrustedArguments`, `wildcardAmbiguityEvidence`, and
  `sameFileTopLevelNamesake` — the probe is STATIC and sees only `file`;
  it cannot consult any other file. That is the residual this issue closes.
- **The probe has exactly three production consumer sites**, all with a
  `scanner` in hand: `FrameworkRouteScanning.routesForAnnotation`
  (method-path trust + the method-block marker),
  `FrameworkRouteValues.classValues` (via `trustedOrDefault`) and
  `FrameworkRouteValues.mediaValues` (class + method rows, trust + marker).
  Signature threading is local to the route lane; no other caller exists
  (find_referencing_symbols receipt, this session, round-1-confirmed).
- **The FES mechanism lane and the Arc veto lane gate through the shared
  engine**: `FrameworkEntrypointScanning.addMatchingMechanisms` (the
  mechanism occurrence scan) and the ClassCoAnnotation required-check in
  the same class, plus `ArcVetoScanning`'s veto probe and its shadow
  guard — all call `canonicalAnnotationOccurrences` (strict form;
  `importedTypes` reads explicit imports only, so an on-demand-imported
  `@KafkaListener`/`@Vetoed` is DECLINED today). These are the lanes whose
  contract pins flip when the family-wide wildcard arm lands.
- **The repository lane carries a hand-rolled wildcard arm TODAY**:
  `SourceMetadataScannerRepositoryLayer.queryAnnotated` admits a bare
  `@Query` spelling under an on-demand import of a canonical Spring Data
  package after FOUR selected-set checks (single-type import, whole-file
  `declaresQueryType` regex, same-package FIRST-top-level-type match,
  inherited member via `extendedFragmentInterfaces` over `files()`). A
  same-package `Query` in an UNSELECTED file invisibly wins the runtime
  binding while the arm admits — a live false-DEFINITE (delegation/override
  facts), exactly the charter's primary bug class. The two SpringData pins
  sit on the SELECTED-file side of this window.
- **The four contract pins** (the #262 attempt's empirical receipt, PLAN-262
  §5): `SpringDataDelegationLadderTest.inheritedQueryMemberTypeShadowsThe
  WildcardImport` and `.samePackageQueryAnnotationShadowsTheWildcardImport`
  — both shadow files ARE in the selected set. `FrameworkEntrypointFacts
  Test.wildcardImportListenerIsSuppressed` and `.k53VetoedWildcardImport
  Emits` — both fixtures are shadow-free; they pin the family-wide DECLINE
  and flip to EMIT (listener) and SUPPRESS (veto) under a proven-canonical
  resolution.
- **A FIFTH manifestation exists**: the e2e scenario
  `spring-listeners/wildcard-import-decline` (expected-facts pins
  `expectedAbsent` for `demo.Wildcard#onKafka`; the fixture carries
  `import org.springframework.kafka.annotation.*;` and no shadow). It flips
  with the FES pin. The scoping e2e (`scoping/same-package-beats-on-demand-
  import`) and the wildcard quartz fixtures (`FrameworkEntrypointFactsTest`
  registrar cells, e2e `registrar-on-demand-import`) are CALL-resolution
  lane (`resolveReferenceType`), already same-package-aware or orthogonal —
  dispositioned, not affected.
- **The full-universe vehicle exists**: `AdvisoryDeclaredRootWalk` walks
  EVERY declared root (any scope, any inclusion,
  `declaredRootsBySpecificity()`), memoizes (`walked()`), records — never
  throws — `missingDeclaredRoots()` and `unparsedDeclaredFiles()`, and
  computes `admittedToDefaultFacts` per file against the DEFAULT scan's
  membership. `SourceMetadataScannerState.files()` is the SELECTED
  fragment; the walk is the superset the charter names. Constraint carried
  from #71: advisory ANSWERS are never admitted to the default fact set —
  this plan uses the walk only to adjudicate bindings inside the existing
  binding engine, never to mint advisory facts.
- **The cross-file shadow machinery exists selected-set-scoped**:
  `InheritedSuperclassResolution.samePackageTypeName` (any declaration
  position, unique-match) and `inheritedMemberTypeShadowsImport
  [IncludingSelf]` (single-level superclass, JLS 8.5/8.2 visibility) —
  both consult `scanner.files()` only.
- **The classpath is consultable**: `SourceMetadataScannerConfigurationLayer`
  already checks `dependencyContains(entry, relative)` against
  `context.dependencyClasspath()`; `applicationClasses` is a directory in
  the context. Both are enumerable for the same-package binary shadow.
- **The import extractor misses static imports**: the
  `extractImportedNames` pattern matches only single-type imports, so
  `import static com.foo.Bar.Path;` is invisible to `importedTypes` (M3's
  gap — the ladder adds its own static-import extraction).
- **SPIKE RECEIPTS** (scratch trees `/private/var/folders/r7/.../opencode/
  spike264` and `.../spike264-r5` — the round-5 probes ran on the pinned
  Temurin 17.0.21.1, the repo's own lint JDK, identical on 27.0.1):
  1. A same-package type present ONLY AS A CLASSFILE on the classpath binds
     over an on-demand import — compiles clean, no ambiguity. The binary
     universe is load-bearing for the shadow veto.
  2. Without any same-package type, the on-demand import binds.
  3. TWO on-demand-imported packages both declaring the name ⇒ javac
     "reference to Thing is ambiguous" — error-typed. A competing
     on-demand supplier is therefore NEVER a proven shadow: it is an
     ambiguity (M1's fix).
  4. (round-5, P1) `import pkg1.*; @Path class Foo<Path> {}` ⇒ ERROR —
     "Path is a type-variable … cannot be converted to Annotation": the
     owner's OWN type parameter IS in scope at its own header (JLS 6.3 —
     the JDK-4901280 analogy applies to self-MEMBER types only, P1c:
     `@Path class Foo { interface Path {} }` compiles).
  5. (round-5, P2) `class Foo<Path> { interface Path {} @Path void m() }`
     ⇒ ERROR — the type parameter shadows the member (rung 2b before 2).
  6. (round-5, P3/P3b) a member namesake on a direct SUPERINTERFACE — or a
     superclass's superinterface — wins the binding over the wildcard:
     `class Foo implements Bar` with `Bar.Query` ⇒ ERROR (rung 4b's
     implements arm).
  7. (round-5, P4) `class Grand { interface Query {} } class Mid extends
     Grand {} class Foo extends Mid` ⇒ ERROR — the multi-level extends
     premise (rung 4b's extends arm).
  8. (RED-run, P5/PROBE-M) a METHOD's own type parameter IS in scope at
     the method's annotations (`@Path("/x") <Path> void m()` ⇒ ERROR) —
     rung 2b's method arm confirmed.

## 1. The design — `WildcardBindingResolution` (the ladder)

One package-private seam, `WildcardBindingResolution`, owning the JLS 6.4.1
adjudication of a wildcard-bound simple spelling. It is consulted by (a) the
route value trust probe (replacing `wildcardCanonicalAmbiguity`'s internals),
(b) the family-wide engine arm (§2), and (c) nothing else in this PR.

```java
enum Verdict { PROVEN_CANONICAL, SHADOWED, UNPROVABLE, NOT_WILDCARD_BOUND }
static Verdict adjudicate(SourceMetadataScanner scanner,
    SourceMetadataScannerState.SourceFile file, String owner,
    String rawBlock, String simpleName, Set<String> canonical,
    boolean headerScoped)
```

The seam signature carries the occurrence-site inputs the rungs need
(round-3 M6): `rawBlock` (the occurrence's block — rung 2b's method-arms
read the enclosing method's type-parameter list through it, the K90 scope
discipline) — mirroring `wildcardCanonicalAmbiguity`'s own signature.
`NOT_WILDCARD_BOUND` is rung 1's DISTINCT outcome (round-3 m2): no trust
and NO marker (the shape was never wildcard-bound — nothing is ambiguous);
`UNPROVABLE` is reserved for the error-typed/unprovable shapes where the
marker fires.

Ladder (JLS 6.4.1 precedence; each rung returning on a definite answer):

| # | Rung | Verdict |
|---|------|---------|
| 1 | Entry gate: a simple occurrence of `simpleName` absent from the raw block, or no canonical package on-demand-imported, or a single-type import of the name present, or a SINGLE-STATIC-IMPORT of a type named `simpleName` present (JLS 6.4.1/7.5.1 — shadows the on-demand form; the ladder carries its own static-import extractor) | NOT_WILDCARD_BOUND (round-5 m1 — the distinct no-marker token; the caller's existing strict behavior governs: canonical import already handled by `canonicalAnnotationOccurrences`; a noncanonical or static import means provably-not-canonical — no trust, no marker) |
| 2 | In-file namesakes, scope-aware: same-CU top-level namesake; member namesake in the enclosing chain (`memberTypeShadowsImportFor[Header]`, the JDK-4901280 header/body split). **EXECUTES AFTER 2b** (round-5 m2 — the table lists 2 first for reading flow; the rung-order note pins 2b-first execution) | SHADOWED |
| 2b | In-file TYPE PARAMETER named `simpleName` — on the owner, its enclosing chain, or the METHOD for method-block occurrences; the owner's OWN type parameters ARE in scope at its own header (round-5 M1, javac probe P1: `@Path class Foo<Path>` is an ERROR — JLS 6.3 scopes a class type parameter over the ENTIRE declaration; the JDK-4901280 analogy applies to self-MEMBER types only, probe P1c) — at BOTH site forms, uniformly | UNPROVABLE (error-typed — no trust, marker fires; NEVER SHADOWED, agreeing with §4/§5/§7; runs BEFORE rung 2 — round-4 F2: a type-parameter × member-namesake co-presence is error-typed, never a member shadow, probe P2) |
| 3 | **Cross-file same-package TOP-LEVEL namesake over the FULL universe** (declared-root walk; the `samePackageTypeName` shape — iterates `typeDeclarations` of each walked file, NOT the walk's first-top-level-type key map, which cannot see secondary positions, round-2 m4; **TOP-LEVEL ONLY** — the `isNestedDeclaration`/containment filter of the `sameFileTopLevelNamesake` precedent, round-3 M4: a MEMBER or method-local namesake in another CU is never in scope by simple name from this CU, JLS 6.5, and a nested hit would fabricate SHADOWED; the CU's own top-level types excluded — rung 2 owns them) | SHADOWED (unique match); UNPROVABLE on duplicates (illegal Java — abstain, marker fires) |
| 4 | **Inherited member namesake from a cross-file superclass** (single level, the AGENTS site-filter rule; `inheritedMemberTypeShadowsImport` for HEADER sites, `...IncludingSelf` for BODY sites — selected per `headerScoped`, round-2 m1 — re-based onto full-universe superclass lookup with the SAME duplicates-abstain discipline as rung 3, round-3 M4; JLS 8.5/8.2 visibility rules carried; only DIRECT member types — a local class inside a method body is never an inherited member, round-2 m3). **Round-5 M3**: superclass resolution covers the source walk AND the declared binary universe; when the resolved superclass's member set cannot be enumerated (a binary entry that is unreadable, a superclass that does not resolve at all), rung 4b abstains | SHADOWED |
| 4b | **Multi-level/inherited-member unenumerability** (round-4 F1, round-5 M2): the occurrence owner's single-level superclass RESOLVES in the full universe and itself DECLARES a resolvable **extends- OR implements-clause** (probes P3/P3b: member types inherited from direct superinterfaces — and from a superclass's superinterfaces — win the binding over the wildcard; textual clause detection, no member-following machinery); OR the owner itself declares a resolvable **implements-clause** (the superinterface member set is unenumerable); OR the resolved superclass's member set cannot be enumerated (round-5 M3 — binary/unresolvable). A superclass with NO extends- or implements-clause is enumerable (implicit Object declares no nested types) | UNPROVABLE (marker — strictly safer than today's trusted+marked). **Blast radius**: every wildcard adjudication whose owner or superclass has a visible resolvable extends/implements clause abstains; stated in §8 |
| 5 | **Same-package BINARY shadow**: `applicationClasses` and each `dependencyClasspath` entry declaring `<package>/<Name>.class` (the `dependencyContains` precedent), when those inputs are DECLARED (§1a) | SHADOWED |
| 6 | **Competing on-demand suppliers** — every import form in the file that could supply the name beside the canonical wildcard: any OTHER on-demand-imported package (checked against the JDK known-types list, the full-universe source types of that package, and the declared binary universe); a STATIC-IMPORT-ON-DEMAND (`import static com.X.Outer.*;` — round-2 M1: the ladder's extractor captures it, and the named type's MEMBER types are enumerated across the universe); the implicitly-imported `java.lang` (near-vacuous for today's canonical names — residual sentence, round-2 m5); and TWO canonical packages of the row both on-demand-imported (jakarta+javax, when both packages declare the name — the fixture carries both suppliers, round-2 m6) | supplier found or both-canonical ⇒ UNPROVABLE (javac ambiguity, SPIKE-3 — error-typed; the marker fires; **never SHADOWED** — round-1 M1). A supplier named by an IMPORT STATEMENT whose member set CANNOT be enumerated (no source, no declared binary entry — including the second canonical package of a both-canonical pair when neither is enumerable, round-3 m3) ⇒ UNPROVABLE (marker) — an import statement DECLARES its supplier and is health-gated (round-2 M3's carve-out), unlike a merely-absent universe input (§1a declared-absent) |
| 6b | **Unresolvable owner chains** (round-3 M5): the occurrence's owner chain cannot be resolved to declared positions — an ANONYMOUS owner (the `ANONYMOUS_OWNER` marker, which the positional enclosing-chain guard cannot satisfy) or a LOCAL-class owner in the chain | UNPROVABLE (marker kept — strictly safer than today's trusted+marked; the anonymous/local reachability of each opted-in lane is argued from the guard's resolution mechanics and pinned by a cell) |
| 7 | **Health gates** (round-3 M1, now a table row): `missingDeclaredRoots()` or `unparsedDeclaredFiles()` non-empty (walk health), or a DECLARED binary input that cannot be enumerated (unreadable `applicationClasses` dir or `dependencyClasspath` entry) | UNPROVABLE (absence cannot be proven — fail-safe; the marker stays). **PROVEN-only gate**: a shadow found on an unhealthy walk still vetoes — rungs 3-6 hits win over rung 7; rung 7 blocks ONLY the PROVEN verdict |
| 8 | none of the above | PROVEN_CANONICAL |

**§1a — the declared-universe ruling (M6).** The ladder proves bindings
within the DECLARED universe: the declared roots (the walk) plus the binary
inputs the context declares (`applicationClasses`, `dependencyClasspath`).
An input that is declared and enumerable is consulted (rung 5); declared
but unreadable ⇒ rung 7 (UNPROVABLE); NOT declared (an empty classpath with
`dependencyClasspathRequired(false)`, a null applicationClasses) ⇒
declared-absent — the adapter's whole model is bounded by the declared
context (the #256 strict-manifest precedent), and a same-package namesake
in an UNDECLARED third-party jar is the pathological same-package-canonical
family shape, ledgered (§7 residual b), not marker-blocked. **Round-3
m3's edge**: when BOTH canonical packages of a row are on-demand-imported
and NEITHER is enumerable, rung 6's pair-arm fires UNPROVABLE (the second
canonical import statement DECLARES a supplier the universe cannot check —
health-gated), so a classpath-less both-canonical shape keeps the marker;
this consequence is part of the escalation candidate below. This ruling is
explicitly flagged for the owner at review: if contested, rung 7 extends to
undeclared classpaths and the route/FES lanes in classpath-less contexts
keep the marker (the charter's narrowing then shrinks to contexts that
declare a complete classpath).

UNPROVABLE is the fail-safe verdict: the caller keeps the PRE-#264 behavior
(the value arms trust NOTHING extra and the marker fires; the family-wide
engine arm does not admit). PROVEN_CANONICAL and SHADOWED are the two
definite verdicts, each backed by a consulted universe.

**Rung-order note** (round-3 M1, round-4 F2): the rung order now decides
the VERDICT CLASS, not just the receipt — rung 2b (type parameters,
error-typed) runs BEFORE rung 2 and rung 3 (a type-parameter hit is
javac-correct ambiguity, never a member/top-level shadow, even at
co-presence), and rung 6b (unresolvable owner) runs before the PROVEN
gate; rung 4b runs before rung 5 (an unenumerable inherited set outranks
the binary consult). Rung 7 gates ONLY the PROVEN verdict (a shadow found
on an unhealthy walk still vetoes — a hit is a hit regardless of walk
health elsewhere).

**Cache (M7 + m4)**: ONE `AdvisoryDeclaredRootWalk` per SCAN, held in a
nullable field ON THE SCANNER INSTANCE, built lazily on the first
adjudication that reaches rung 3, with an initialization discipline that is
safe under the test lane's parallelism (each test cell constructs its own
scanner/context, and one analysis is single-threaded; the field uses a
`synchronized` accessor on the scanner — the BUILD is once per scan, the
accessor synchronizes per call — so a concurrent reader can never observe
a partially-built walk). The walk's
reader is the SAME scanner instance, so walked sources parse consistently
with the selected set. The walk memoizes internally; the field prevents
re-walking across lanes within one analysis.

**Cost**: the walk triggers only when rung 1 passes (a genuinely
wildcard-bound simple spelling at an opted-in site) — the common case pays
the in-file rungs only. Lanes without wildcard imports never walk.

## 2. The family-wide engine arm (scoped opt-in) + the full consumer disposition

`canonicalAnnotationOccurrences` keeps its signature and strict behavior —
the arm lands as a NEW overload taking the scanner; the strict result,
plus — when the strict result declined a simple occurrence — the
wildcard-PROVEN occurrences (`adjudicate == PROVEN_CANONICAL` admits the
simple occurrences as canonical; SHADOWED/UNPROVABLE stay declined).

**Opt-in callers (this PR)** — the lanes the charter and the pins name:

| Site | Lane | Why |
|------|------|-----|
| `FrameworkEntrypointScanning.addMatchingMechanisms` | FES mechanism occurrence scan | the `wildcardImportListenerIsSuppressed` pin flips |
| `FrameworkEntrypointScanning`'s ClassCoAnnotation required-check | FES co-annotation presence | same lane; a wildcard co-annotation must resolve coherently with its mechanism |
| `ArcVetoScanning`'s veto probe (+ its shadow guard's universe) | Arc veto | the `k53VetoedWildcardImportEmits` pin flips |
| `SourceMetadataScannerRepositoryLayer.queryAnnotated`'s wildcard arm | Spring Data delegation | M2: the arm's selected-set window is a live false-DEFINITE; the ladder REPLACES the four hand-rolled checks (strictly more precise: scope-aware same-CU instead of the whole-file regex, any-position same-package instead of first-top-level bias, full-universe inherited lookup) — the two SpringData pins are then genuinely LADDER-proven |

**The verdict→behavior mapping is LANE-SPECIFIC (the round-8 fold, found at
RED-implementation preflight):** for the FES, veto, and route-value lanes,
declining the annotation is ABSTENTION (a fact is not minted — false
silence, the safe direction), so PROVEN admits and SHADOWED/UNPROVABLE
stay declined. The REPOSITORY lane is INVERTED: declining the @Query
MINTS the delegated_implementation fact at DEFINITE — the false-DEFINITE
class — so abstaining there means KEEPING the admission. Its mapping:
SHADOWED → decline (the fact emits — the proven lookalike binding);
PROVEN and UNPROVABLE → ADMIT (the fact stays suppressed); the strict
form's single-type-import arm governs NOT_WILDCARD_BOUND unchanged.
Consequences: (a) the repository lane only ever GAINS VETOES in the
decline direction (proven same-package shadows — cells 2/3/6, whose rungs
3/4 fire before rung 4b, whose abstention preserves today's admission;
cell 4's proof rung 5 runs AFTER 4b, so its repository half is a guard —
the round-8 verification) and GAINS ADMISSIONS on the precision side
(cells 20/21/22 — the over-declining regex minted false-DEFINITE
delegation facts today; the corrected mapping suppresses them); (b) the
lane's rung-4b/6/7 shapes
(multi-level, superinterface, unenumerable-superclass, unhealthy walk)
are unobservable — today's arm admits them and the corrected mapping
admits them too; (c) every repository interface extends an unresolvable
library superinterface (the delegation contract), so the lane's PROVEN
verdict is unreachable in practice — its precision gains ride the
UNPROVABLE→admit mapping instead.

**Stays strict — every remaining consumer dispositioned (M5)**, each with a
boundary sentence in RESOLUTION-264 and a §7 ledger residual (false-silence
direction, wildcard-bound canonical annotations stay declined there):

| Site | Lane |
|------|------|
| `AnnotationSurfaceRegistry.surfaceDeclared` (ASR's own presence gates: route class gate, verb gate, injection markers) | the route/injection GATE boundary (ledger entry 9's existing "gate decline remains false silence" sentence narrows to these sites) |
| `AnnotationSurfaceRegistry`'s value-occurrence and source-symbols channels | value arms ride the trust channel at their call sites; symbol rendering stays strict (the #262 zero-edit symbol boundary) |
| `SourceMetadataScannerConfigurationLayer`'s `EnableJpaRepositories` scan | Spring Data config lane |
| `AutoAddScopeTypesScanning`'s ConsumeEvent/@Scheduled auto-add-scope probe | Quarkus auto-add-scope lane |
| `FrameworkInjectionScanning`'s `canonicalPathDeclared` | injection presence gate |
| `InheritedObserverScanning`'s `@Observes` correlation | observer lane |
| `SourceMetadataScannerTextLayer13`'s `canonicalAnnotation`/`canonicalSpringAnnotationOccurrences` | Spring proxy/bean arms (the legacy seam) |

**The #283 rebase fold (added after the plan loop)**: main's condition/
profile lane migration (#268/#283) extracted the trust machinery into
`AnnotationSurfaceWildcard` and added a SOURCES-trust channel to those
lanes AFTER this branch started. The fold's ruling: the ROUTE value
arms ride the ladder (the chartered deliverable — `AnnotationSurface
Wildcard`'s ladder channel carries scanner + methodTypeParameters);
the condition/profile lanes keep the LEGACY fragment-scoped probe
BYTE-IDENTICAL (the `legacy*` channel) — their generated matrices pin
the #263 semantics, the lanes postdate #264 and were never in its
charter, and the ladder migration there is a FOLLOW-UP charter
candidate recorded in ledger entry 9's stays-strict enumeration.

The route value arms keep their dedicated trust channel (§4) because their
semantics differ (value extraction with a marker, not gate admission).

## 3. The four pins + the fifth manifestation (sanctioned test edits)

- `SpringDataDelegationLadderTest.samePackageQueryAnnotationShadowsThe
  WildcardImport` and `.inheritedQueryMemberTypeShadowsTheWildcardImport`:
  **stay green, UNEDITED** — with M2's fold the ladder's rungs 3/4 now
  GENUINELY prove the shadow in these fixtures (the repository lane
  consults the ladder). Their proof is pinned by NEW cells (§5) that put
  the same shadows in UNSELECTED files, where the current fragment-scoped
  engine cannot see them and wrongly admits.
- `FrameworkEntrypointFactsTest.wildcardImportListenerIsSuppressed`:
  **flips** — the fixture is shadow-free; PROVEN_CANONICAL admits the
  wildcard @KafkaListener. Edited to assert the EMITTED fact (renamed
  `wildcardImportListenerIsResolved`), paired with the §5 shadow-veto
  cells (the pair is the contract; the edited cell alone proves nothing).
- `FrameworkEntrypointFactsTest.k53VetoedWildcardImportEmits`: **flips** —
  the wildcard @Vetoed now fires the veto, suppressing the ConsumeEvent
  fact. Edited to assert suppression (renamed
  `k53VetoedWildcardImportSuppresses`), same pairing rule.
- e2e `spring-listeners/wildcard-import-decline`: **flips** — renamed
  (`wildcard-import-resolution`), expected-facts asserts the present fact,
  matrixProvenance cites #264's proven-binding receipt. The e2e suite is
  source-tree-resolved (#231), so the rename leaves no stale-target
  phantom.

## 4. The route value arms and the marker narrowing

`wildcardCanonicalAmbiguity`'s internals move into the ladder; the route
lane consults `adjudicate`:

- PROVEN_CANONICAL: the simple occurrences' arguments are trusted (today's
  `wildcardTrustedArguments` shape) and **the marker does NOT fire**.
- SHADOWED: no trust (the pre-#263 canonical-only extraction stands) and
  **no marker** — the binding is proven NOT canonical.
- UNPROVABLE: no trust, and **the marker fires** — the narrowed ambiguous
  shape (unhealthy walk or declared binary input, duplicate same-package
  namesakes, competing on-demand supplier including static-on-demand, two
  canonical packages on-demand, an imported-but-unenumerable competing
  package, type-parameter namesake, unresolvable anonymous/local owner
  chains, multi-level or superinterface-clause inheritance, unenumerable
  binary/unresolvable superclass).
- NOT_WILDCARD_BOUND: no trust, **no marker** — the shape was never
  wildcard-bound (rung 1's four arms: the simple occurrence absent, no
  canonical package on-demand-imported, a single-type import of the name,
  a single-static import of the name); the caller's strict behavior
  governs unchanged.

**The generated-axis flip list (m1, corrected)**: exactly TWO marker
assertions flip — `GeneratedRouteMethodValueSurfaceMatrixTest`'s
wildcard-ambiguity-visibility cell and `GeneratedRouteMediaSurfaceMatrix
Test`'s (the media rows' marker sites). The CLASS-surface axis cell in
`GeneratedRouteClassSurfaceMatrixTest` is a GATE-decline cell (asserts
route count 0; no marker assertion) and does NOT flip — the route gate lane
stays strict (§2). The generator axis is extended to cover all three
verdicts: the existing no-shadow fixtures (PROVEN, marker-absent +
value-trusted), plus new SHADOWED (same-package lookalike in an unselected
root) and UNPROVABLE (e.g. a missing declared root) variants. These are
sanctioned edits to #262-authored cells: they pinned the #263 fold's
residual, which this PR closes.

## 5. Equivalence-class matrix (JLS 6.4.1/6.5 for the wildcard-bound name)

Derived from the spec, not from examples; every cell generated or bespoke,
each with its own fixture root (the #259 per-cell-root discipline):

| # | Binding form at the annotation site | javac binds | Expected verdict | Lane |
|---|-------------------------------------|-------------|------------------|------|
| 1 | Wildcard, no shadow anywhere (source, declared binary, JDK, competing imports) | canonical | PROVEN — trusted, no marker; FES/veto/repository admit | route values + FES + veto + repository |
| 2 | Same-package TOP-LEVEL namesake, UNSELECTED file (out-of-scope declared root) | the namesake | SHADOWED — no trust, no marker; FES/veto decline. RED-at-RED on BOTH halves (round-3 M2): the route-value half trusts+marks today, and the repository arm ADMITS today (its four checks read the selected set only — the §0 false-DEFINITE); the FES/veto halves are green-at-RED guards | all opted-in lanes |
| 3 | Same-package namesake at a NON-FIRST declaration position (secondary top-level type in an unselected file) | the namesake | SHADOWED. RED-at-RED on the route-value + repository halves; green guard on FES/veto | all opted-in |
| 4 | Same-package namesake only as a CLASSFILE (applicationClasses / declared dependency entry) | the namesake (SPIKE-1) | SHADOWED. Route-value half RED (trusted+marked today → untrusted, no marker — `Usage` has no superclass, so rung 5 fires); repository half is a GUARD under the round-8 mapping (every repository owner extends the unresolvable library superinterface, so rung 4b abstains BEFORE rung 5 fires — no observable flip; round-8 verification finding) | route values + FES + veto + repository (round-3 m4) |
| 5 | Inherited member namesake from a CROSS-FILE superclass (single level; public/protected/package-private-same-package; private never — JLS 8.2) | the member | SHADOWED. Green-at-RED guard on the repository half (today's `inheritedQueryMemberType` sees SELECTED superclasses — the pin's own shape, round-3 m6); RED-at-RED on the route-value half | all opted-in |
| 6 | Inherited member namesake, superclass in an UNSELECTED file | the member | SHADOWED. RED-at-RED on the route-value + repository halves; green guard on FES/veto | all opted-in |
| 7 | Multi-level inheritance chain member namesake (owner → superclass → grandparent declaring the namesake) | javac binds it; the engine cannot follow past level one | UNPROVABLE — marker (rung 4b, round-4 F1: previously fell through to PROVEN — strictly worse than today). Route-value half RED (trusted+marked today → untrusted+marked); repository half is a GUARD under the round-8 mapping (rung 4b abstains → the lane admits, exactly today's behavior) | route values + repository |
| 8 | Duplicate same-package namesakes (illegal Java) | compile error | UNPROVABLE — marker | route values |
| 9 | Two canonical packages on-demand-imported (jakarta.* + javax.*) | ambiguous — compile error (SPIKE-3) | UNPROVABLE — marker | route values |
| 10 | A competing on-demand import supplying the name (JDK known list, source universe, declared binary) | ambiguous — compile error (SPIKE-3; M1) | UNPROVABLE — marker | route values |
| 11 | A competing on-demand import of an UNENUMERABLE package (no source, no declared binary entry) | unknown | UNPROVABLE — marker | route values |
| 12 | Missing declared root / unparsed declared file / unreadable declared binary input | unknown | UNPROVABLE — marker | route values |
| 13 | Same-CU top-level namesake / enclosing-chain member namesake (the in-file forms) | the namesake | SHADOWED (existing checks; regression cells) | route values |
| 14 | Single-type import of the name (canonical or not) | the import | not wildcard-bound — regression cells (round-5 m4: the behavior CHANGE is the point — see §6) | route values |
| 15 | SINGLE-STATIC-IMPORT of a type named like the annotation (`import static com.X.Bar.Path;`) | the static-imported type (JLS 6.4.1) | not wildcard-bound — rung 1 (round-1 M3); today TRUSTED+MARKED because `importedTypes` misses static imports — post-#264 untrusted AND unmarked (NOT_WILDCARD_BOUND), the doubly-RED cell | route values + FES |
| 15b | STATIC-IMPORT-ON-DEMAND of a type whose NESTED member is named like the annotation (`import static com.X.Outer.*;` with `Outer.Path`) | ambiguous or the member — error-typed when both suppliers declare it (SPIKE-3 class) | UNPROVABLE — marker; an unenumerable Outer ⇒ UNPROVABLE (round-2 M1) | route values + FES |
| 16 | Type parameter named like the annotation, at BOTH site forms uniformly: owner, enclosing chain, or method (method-block) ⇒ error-typed ⇒ UNPROVABLE — marker (rung 2b; javac probe P1 — the round-4 F8 "header binds the wildcard" reading is FALSIFIED: `@Path class Foo<Path>` is an error; the JDK-4901280 analogy applies to self-MEMBER types only, probe P1c) | route values |
| 26 | DIRECT-SUPERINTERFACE member namesake (`class Foo implements Bar` with `Bar.Query`, or a superclass's superinterface — javac probes P3/P3b) | the superinterface member (error-typed against the annotation) | UNPROVABLE — marker (rung 4b's implements arm, round-5 M2); Route-value half RED (trusted+marked today → untrusted+marked); repository/FES/veto halves are GUARDS under the round-8 mapping (4b abstains → the repository lane admits, today's behavior; the FES/veto strict lanes decline on both sides) | route values + repository |
| 27 | A superclass that resolves only in the DECLARED BINARY universe (or does not resolve) — its member set unenumerable | unknown | UNPROVABLE — marker (rung 4's round-5 M3 clause); Route-value half RED (trusted+marked today → untrusted+marked); repository/FES/veto halves are GUARDS under the round-8 mapping | route values + repository |
| 25 | TYPE PARAMETER × MEMBER-NAMESAKE CO-PRESENCE (`class Foo<Path> { interface Path {} @Path … }` — rung 2b fires before rung 2; javac probes P2 and the header-form probe) | error-typed (the type parameter shadows the member, at BOTH site forms — probe P2 body, probe "header form" error) | UNPROVABLE — marker, NEVER SHADOWED (round-4 F2); cells at both site forms — the BODY form is red on the marker only (today the member-namesake arm vetoes: no trust, no marker); the HEADER form is red on TRUST only (today trusted+marked — the self-member header arm does not fire, probe P1c; post-#264 untrusted+marked) | route values |
| 17 | Wildcard-bound @KafkaListener with a same-package `demo.KafkaListener` lookalike in an unselected file | the lookalike | FES declines (the fabricated-entrypoint guard) — GREEN-at-RED regression guard for the GREEN admit, NOT a red cell (round-2 m2: today the strict engine declines every wildcard-bound occurrence in the FES lane) | FES |
| 18 | Wildcard-bound @Vetoed with an unselected same-package `demo.Vetoed` lookalike | the lookalike | veto does NOT fire — the ConsumeEvent fact emits — GREEN-at-RED regression guard (round-2 m2) | veto |
| 19 | The four pins' original shapes (selected-set shadows) | the shadow | SHADOWED — unchanged outcomes; the ladder PROVES the shadow (the repository lane consults the ladder post-GREEN) | repository (regression) |
| 20 | Same-CU SIBLING-nested namesake (a member Query in a sibling top-level type, out of the owner's enclosing chain) | the import (z23c10) | The delegation fact is SUPPRESSED post-#264 (admitted via the round-8 UNPROVABLE→admit mapping: rung 2's scope-aware check does not fire where the whole-file regex declined; the repository's library superinterface abstains at 4b) — a NEW cell pinning the precision gain | repository |
| 21 | LOCAL class `Query` inside a method body of the occurrence's file (a DIFFERENT method than the occurrence) | the import (locals span declaration-to-block-end, JLS 6.3 — K90) | The delegation fact is SUPPRESSED post-#264 (the same round-8 mapping; the ladder admits where the repository arm's whole-file regex declined — round-2 m3 precision delta, pinned) | repository |
| 22 | A superclass file whose `Query` is a LOCAL class inside a method body | the import (never an inherited member, JLS 8.5) | The delegation fact is SUPPRESSED post-#264 (the same round-8 mapping; the ladder's direct-member lookup admits where the regex declined — round-2 m3 precision delta, pinned) | repository |
| 23 | NESTED-MEMBER namesake in an unselected same-package file (a member `Query` inside another CU's type — never in scope by simple name from this CU, JLS 6.5) | the canonical import (wildcard) | PROVEN — rung 3's top-level-only filter (round-3 M4); a fabricated-SHADOWED regression cell | route values + repository |
| 24 | Occurrence inside an ANONYMOUS or LOCAL-class body whose enclosing chain cannot be resolved to declared positions | javac binds the in-scope member namesake | UNPROVABLE — marker kept (rung 6b, round-3 M5). **RED-run finding**: local/anonymous-class methods never mint route facts AT ALL (the FV11 binary-owner-unnameable discipline skips them before any binding question) — rung 6b has NO reachable observable in the opted-in lanes; the cell pins the SKIP as a lane guard, and the rung stays as defense-in-depth production logic, ledgered with residual (g) | route values (lane guard) |

Pairwise interactions probed (minimum): shadow × lane (2/5 × route-value /
FES / veto / repository), shadow × scope form (body vs header — the
member-namesake guard's JDK-4901280 split), shadow × site form (class block
vs method block), binary × source shadow co-presence, walk-health ×
shadow-found (rung-7 gate), wildcard × qualified-occurrence mix, FES admit ×
bean gate (a wildcard @KafkaListener on a non-bean still declines), veto ×
bean gate, type-parameter × header/body, type-parameter ×
member-namesake co-presence (cell 25), static-import × same-package
namesake co-presence.

## 6. TDD protocol and gates

- **PLAN_264_01..08**: this plan (documentation-only commits; 02-07 the
  review-round folds, 08 the lane-mapping self-fold).
- **Plan review**: fresh adversarial subagent loop (CodeRabbit-style,
  Engram-grounded) until zero addressable findings and confidence >90%,
  else escalate to the owner (§1a's declared-universe ruling is the
  pre-flagged escalation candidate).
- **RED_264_01**: the §5 cells that are RED today, enumerated per half
  (round-3 M3, round-4 F3/F4/F5 — today's probe has exactly four veto
  arms: canonical-simple admit, single-type import, same-CU top-level
  namesake, enclosing-chain member namesake; every other wildcard-bound
  shape is TRUSTED + MARKED on the route-value arms; the FES/veto strict
  lanes decline everything; the repository lane's hand-rolled wildcard
  arm ADMITS whatever its four selected-set checks cannot veto):
  - **Route-value trust halves (RED: trusted+marked today → untrusted)**:
    cells 2, 3, 5, 6 (the fragment-scoped probe trusts the shadowed
    binding), cell 4's route-value half, and the trust-narrowing cells
    7, 8, 9, 10, 11, 12, 15b, 16, 26, 27 (trusted today → UNPROVABLE,
    no trust), plus the marker-narrowing assertions (marker ABSENT on
    proven fixtures). **Cell 15 is doubly RED** — `importedTypes` misses
    single-STATIC imports, so today the shape is trusted AND marked;
    post-#264 it is untrusted AND unmarked (NOT_WILDCARD_BOUND) — both
    assertions fail at RED. **Cell 25 is split by site form**
    (round-5 M1, round-6 M2): the BODY form is red on the marker only
    (today the member-namesake arm vetoes: no trust, no marker; post-#264
    rung 2b fires first ⇒ untrusted+marked); the HEADER form is red on
    TRUST only (today trusted+marked — the self-member header arm does
    not fire, probe P1c, and type parameters are invisible to today's
    probe; post-#264 untrusted+marked — the marker is present on both
    sides, the cell-24 pattern).
  - **Repository halves (RED: the delegation fact is MINTED by the
    proven shadow — admitted today → declined)**: cells 2, 3, 6 (the
    hand-rolled arm's selected-set checks admit the unselected shadow —
    the §0 false-DEFINITE; rungs 3/4 fire before rung 4b, whose
    abstention preserves admission under the round-8 mapping; cell 4's
    proof rung is 5, which runs AFTER 4b — the round-8 verification
    moved it to the guard list).
  - **Repository precision-gain pins (RED: the whole-file regex
    over-declines today → the delegation fact EMITS; post-#264 the
    round-8 UNPROVABLE→admit mapping suppresses it)**: cells 20, 21, 22.
  - **Repository guards under the round-8 mapping (no observable flip)**:
    cells 7, 26, 27 (rung 4b abstains → the lane admits, exactly today's
    behavior), cell 4's repository half (4b abstains before rung 5),
    cell 1's repository half, cell 5's repository half.
  - **Repository precision-gain pins** are listed above (cells 20, 21,
    22 — the round-8 mapping section).
  - **FES/veto halves of cells 2/3/4/5/6 and cells 17/18**: GREEN-at-RED
    regression guards (round-2 m2, round-3 M2: the strict engine declines
    every wildcard-bound occurrence in those lanes today — their RED-phase
    job is to stay green and pin the GREEN admit's boundary), landing in
    the same commit with that classification stated per cell. Also
    guards (round-5 m3): the FES halves of cells 15/15b (round-4 F4),
    cells 13/14 (the in-file and single-type-import regression guards),
    and cells 26/27's FES/veto halves.
  - **Cell 23** (round-5 m5 relabel): the REPOSITORY half is a
    green-at-RED guard (the unselected nested namesake is invisible to
    every check today; post-#264 rung 3's top-level filter yields
    PROVEN-admit — under the round-8 mapping, and rung 4b's abstention
    admits regardless — no observable repository flip); the ROUTE-VALUE
    half is red on the marker only (today trusted+marked; post
    trusted-unmarked) — subsumed by the blanket marker-narrowing clause.
  - **Cell 24** (anonymous owner): RED — today trusted+marked; post-#264
    untrusted+marked.
  All as new test methods in new test classes
  (`WildcardBindingResolutionTest`, the generated-axis extensions) — zero
  production edits. The sanctioned pin edits (§3) land in the SAME RED
  commit, flipped to the post-resolution expectations. **Per-pin RED
  receipts (round-1 m3)**: the commit message records each flipped pin's
  SPECIFIC failure cause on the unchanged tree (the missing listener fact,
  the un-suppressed veto fact, the e2e absent-fact mismatch) — a flipped
  pin that PASSES unchanged is a pins-nothing defect (the K127b/K123
  class), found by comparing the recorded cause against the observed
  failure.
- **RED receipt discipline**: the full `make adapter-test` at RED surfaces
  EVERY other test the flipped expectations break — each reconciled
  against the §3 sanctioned list or dispositioned (the #262 attempt's
  four-pin receipt is the prior; the e2e scenario is expected; anything
  else is a finding, not a silent edit).
- **GREEN_264_01**: `WildcardBindingResolution` (§1 ladder + the scanner
  cache), the engine overload (§2), the four opt-in callers (FES mechanism
  + co-annotation, Arc veto, the repository wildcard arm's replacement),
  the route value arms' verdict threading. Gates AFTER (heavy-slot
  protocol — wait helper FIRST, claim within 2 minutes, lane in the
  foreground for its whole lifetime): `make adapter-test` (zero
  failures), `make java-lint` (zero findings, digest-pinned Temurin 17;
  PMD headroom on the new class and every grown class — the baseline
  holds zero entries for them today).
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
  trust-and-mark residual is closed for every shape the DECLARED universe
  can prove (source walk + declared binary inputs + JDK list); the
  marker's narrowed scope (rungs 2b/3-duplicates/6/6b/7 — type-parameter,
  duplicate namesakes, competing suppliers, static-on-demand
  unenumerable, both-canonical, unenumerable imported package,
  walk/binary health, unresolvable owner chains — plus the
  multi-level inheritance residual) is the new boundary sentence, citing
  #264.
- NEW residuals, each with direction-of-failure + issue link:
  (a) multi-level inheritance chains and implements-clause namesakes
  (FLPATH-5124 family, ADMIT-direction, now marker-visible instead of
  silent) — EXTENDED (round-2 M4): the SAME single-level residual shape
  shadows a canonical SINGLE-TYPE import too (JLS 6.4.1;
  `InheritedSuperclassResolution`'s own receipt: "inherited member types
  shadow single-type imports"): a cross-file superclass member named like
  the annotation beats `import canonical.Query;` and the engine's strict
  arm admits anyway — a PRE-EXISTING false-DEFINITE window in every
  opted-in lane (the #246-B guard reads same-FILE declarations; the
  engine overload does not re-vet strict-admitted occurrences), carried
  as the FLPATH-5124 family's recorded residual with its manifestations
  enumerated (repository delegation/override facts, FES entrypoints, the
  Arc veto, the route value arms) and a follow-up issue filed at
  close-out; (b) same-package namesakes in UNDECLARED binary inputs (an
  empty/not-required classpath, a null applicationClasses — the §1a
  declared-universe ruling; the pathological same-package-in-jar shape,
  ADMIT-direction for proven bindings, silent-by-design with the ruling
  cited); (b') a supplier named by an import statement that the declared
  universe cannot enumerate (round-2 M1/M3: static-on-demand of an
  unresolvable type, an on-demand package with no source and no declared
  binary entry) — UNPROVABLE, marker-visible, the health-gated carve-out
  from §1a; (b'') the JDK known-types list is 8 classloader types and
  `java.lang` is implicitly on-demand-imported for every CU (round-2 m5)
  — near-vacuous for today's canonical simple names, but a supplier in
  those packages outside the list is an unenumerable shape (marker);
  (c) the §2 stays-strict table — each lane's wildcard decline is
  false-silence, one ledger sentence each; (d) same-package types in
  packages with NO declared root at all (outside every declared root —
  an UNDECLARED universe input: declared-absent under §1a, same
  direction as residual (b) — ADMIT-direction for proven bindings,
  silent-by-design with the ruling cited, round-6 m2); (e) the walk's symlink envelope
  divergence (a shadow reachable only through a nested symlink is
  invisible to the default scan but VISIBLE to the walk — safe direction
  for rung-3 vetoes, noted for the proven direction); (f) compact source
  files (round-3 m5): an implicitly declared class has no textual
  declaration, so `typeDeclarations` cannot see it — reachable only in the
  unnamed package against another unnamed-package CU; a same-package
  implicit-class namesake is invisible to rung 3, ADMIT-direction, with
  the java25 lane's re-check note (revisit at the next java25-fixture
  rename, the AGENTS precedent); (g) a type parameter of an enclosing
  STATIC nested context is not in scope per JLS 8.1.2, but rung 2b's
  enclosing-chain arm abstains anyway (round-6 step 3) — over-abstention,
  marker direction, safe.
- `docs/entry-surface-coverage.md` and the generated-matrix axis docs move
  with the ledger.

## 8. Risks

| Risk | Mitigation |
|------|-----------|
| The walk is expensive on large declared-root sets | Lazy per-scan cache; triggers only on genuine wildcard adjudication; lanes without wildcards never walk |
| Rung 4b's abstention blast radius: every wildcard adjudication whose owner or resolved superclass has a visible resolvable extends/implements clause, or an unenumerable (binary/unresolvable) superclass, abstains (UNPROVABLE+marker) — PROVEN becomes rare on class hierarchies that inherit from anything (round-4 F1, round-5 M2/M3) | The safe direction (marker-visible abstention, never fabrication); the §7(a) ledger sentence carries the frequency consequence; the RED cells pin the verdict on both lane halves |
| The proven-admit direction fabricates when the universe is silently incomplete | Rung 7's health gates over BOTH the walk and the declared binary inputs; the marker on every UNPROVABLE shape; the §1a ruling is the bounded residual, owner-flagged |
| Flipping the FES/e2e pins breaks unknown other pins | The RED full-suite run is the empirical receipt; every breakage reconciled against the sanctioned list; per-pin failure-cause receipts |
| The repository arm's replacement changes existing delegation behavior (cell 20's precision gain admits shapes the whole-file regex declined) | The §5 cell-20 pin + the RED full-suite receipt; the z23c10 precedent is the JLS-correct direction |
| PMD GodClass on the ladder class | The ISR split precedent: rung helpers in their own class if the threshold bites; behavior-identical, documented in the commit message |
| The advisory-walk constraint (#71: advisory answers never admitted to default facts) | The ladder's walk consult is internal to the binding engine; no AdvisoryTypeAnswer/AdvisoryTypeLookup public surface is consumed; the ruling is cited in the GREEN commit message |
| Concurrent lanes observe a partially-built walk (m4) | The scanner-held cache is built under a `synchronized` accessor (once per scan); tests construct independent scanners per cell |

## 9. Confidence

**0.91 pre-RED** (round 7: READY-FOR-RED 0.95; the round-8 self-fold
deducts the mapping risk it closed). Deductions:
- −3%: the declared-universe ruling (§1a) plus the M3 carve-outs is a
  POLICY judgment the owner has not ratified — the pre-flagged
  OWNER-ESCALATION candidate.
- −2%: the repository-lane fold plus rung 4b's wide abstention blast
  radius grow the production surface; the RED reconciliation surface
  grows accordingly.
- −2%: the FES/e2e pin-flip surface (every other pin that flips is
  unknown until the RED run).
- −2%: performance of the walk on the large-archive/sootup lanes is
  unmeasured (the lazy cache bounds it, but the first wildcard
  adjudication in a 1M-entry-adjacent tree is unprobed).

Confidence rises above 90% only after the adversarial plan loop closes
with zero addressable findings and the RED run's reconciliation is clean.
