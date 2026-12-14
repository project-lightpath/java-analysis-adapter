# PLAN-268 — Quarkus condition/profile lane: migrate simple-name identity to registry rows (#259/#262 pattern)

Charter: issue #268 — a ROW MIGRATION of an existing seam, exactly the
#259/#262 pattern. The profile/condition lane keeps its flow-control
(#202 conflict grades, #209 mirror-answer chain, CR-1 dominance
controller); its annotation-IDENTITY decisions move to
`AnnotationSurfaceRegistry` rows. The Spring arm's merged-set delegation
stays BYTE-IDENTICAL (the JFCV:96 receipt). The #202 slice-2 abstention
caps survive UNTOUCHED. Ledger entry 11 flips to rows.

## 0. Preflight facts (each verified in the tree, 2026-12-14, at 37fe0fe7)

- **The Quarkus arm runs simple-name identity at every consult of this
  seam.** In `FrameworkBeanScanning` (435 lines, read in full):
  - `:149-156` `beanValues` computes `boolean quarkus` and passes
    `!quarkus` as the `canonical` flag into BOTH arms:
    `valuesOutcome(mirrors, file, block, "Profile", null, !quarkus)`
    (the @Profile arm) and `conditionAnnotationsOutcome(mirrors, file,
    block, CONDITION_ANNOTATION_NAMES, !quarkus)` (the condition arm;
    `CONDITION_ANNOTATION_NAMES` at `:30-32` lists Conditional,
    ConditionalOnBean, ConditionalOnMissingBean, ConditionalOnClass,
    ConditionalOnMissingClass, ConditionalOnProperty,
    ConditionalOnExpression — seven names).
  - `:165-180` `textualValues` — the Quarkus textual re-guess reads RAW:
    `scanner.profileValues(block)` (TextLayer18:122-124 → raw
    `values(block, "Profile", null)` → raw `annotationArguments(block,
    "Profile")`, TextLayer12:329) and `scanner.conditionAnnotations(block)`
    (TextLayer11:112-122 — raw `annotationOccurrences(block, name)`
    sources, all seven names). The Spring arms
    (`scanner.profileValues(file, block)` TextLayer18:127-129 and
    `scanner.conditionAnnotations(file, block)` TextLayer16:229-233)
    are already canonical (merged-set, owner-null).
  - Call sites of `beanValues`: exactly TWO — `addTypeCandidate:78-81`
    (block = `file.classAnnotationBlock()`, mirrors =
    `javac.typeAnnotations(file)`, member identity = the type) and
    `producerValues:394-399` (class block + `method.annotationBlock()`,
    per-block fail-close, `producerValues:388-418`). The abstention
    evidence codes `profile_mirror_unattributed` /
    `condition_mirror_unattributed` are minted at `:99-101` (type) and
    `:400-414` (producer), via `valuesAbstention:105-110` — the #202
    fail-close, UNCHANGED by this plan.
- **The flag plumbing (raw reads) under `canonical=false`:**
  - `JavacFrameworkConditionValues.conditionName:86-156` — presence =
    `hasAnnotation(block, name)` raw (`:94`), textual args =
    `annotationArguments(block, name)` raw (`:124`), mirror filter =
    `uniqueMirror(mirrors, name, false)` → NO canonical filter
    (`:96`; the boolean overload at JavacFrameworkAnnotationValues
    :415-422 passes `null` when false — a LOOKALIKE
    `demo.ConditionalOnProperty` mirror is ADOPTED and its rendered
    arguments mint condition evidence through `conditionEvidence:159-164`).
  - The @Profile arm rides `argumentsOutcome(mirrors, file, block,
    "Profile", false)` (JavacFrameworkAnnotationValues:342-395; raw
    textual parity at `:348-350`; `uniqueMirror(..., false)` at
    `:367`/`:386`) wrapped by `valuesOutcome:79-93`.
- **The Spring arm's merged-set delegation (MUST stay byte-identical):**
  `uniqueMirror(mirrors, name, canonical)` at
  JavacFrameworkAnnotationValues:415-422 resolves
  `SourceMetadataScanner.canonicalSpringAnnotationTypes(name)` (the
  merged route+proxy+bean maps, State:202-257) when true. The
  condition lane's Spring consults (`JFCV:92-96/:122-124` with
  canonical=true) and the Spring @Profile arm are untouched by this
  plan. The #262 pilot's JFCV:96 receipt (PLAN-262 §1.2 adapter 3)
  already records this delegation.
- **The FABRICATION direction today (the gap):** a lookalike
  `demo.Profile` / `demo.ConditionalOnProperty` on a Quarkus bean
  (e.g. `@ApplicationScoped`) flows into `BeanCandidate.profiles()` /
  `.conditions()` through BOTH channels (raw presence+args in
  `conditionName`/`argumentsOutcome`, AND the raw textual re-guess),
  and mints bean-registration evidence: the `profiles`/`conditions`
  attributes on `bean_candidate` evidence (BoundedFrameworkModel:846-847)
  of `dependency_injection` facts, plus `hasConditions` /
  `profileSelectionUnknown` limitation text
  (BoundedFrameworkModelMetadataState:32/:45, fed at
  BoundedFrameworkModel:615-626).
- **The #202 slice-2 caps (MUST survive untouched):**
  `BoundedFrameworkModel.certainty:443-518` — the values-decline cap at
  `:469-473` fires UNRESOLVED when any matched candidate carries
  `profileAbstention()` or `conditionAbstention()`. The abstention
  fields ride `BeanCandidate` (State:648-649) and render at :855-856
  under the `javacProfileAbstention`/`javacConditionAbstention` keys
  (fail-closed families, JavacAbstentionEvidence:168-188). This plan
  does NOT add triggers to these fields: the wildcard marker (§1.4) is
  a SEPARATE visibility-only channel.
- **The #262 registry machinery is merged and reusable:**
  `AnnotationSurfaceRegistry` (405 lines, read in full) — the row
  schema (`AnnotationSurfaceRow`, :74-96), `Scope{CLASS_HEADER,
  METHOD_BLOCK}` (:57), `Kind` (:60-61, seven pilot kinds),
  `Gate{BEAN,DECLARED,BEAN_OR_DECLARED}` (:69), `row(kind, simpleName)`
  (:168-174), `canonicalSet` (:177-179), the PRESENCE adapter
  `surfaceDeclared` (:188-195, always-mask + guarded
  `canonicalAnnotationOccurrences`), the VALUES adapters
  `surfaceOccurrenceArguments`/`surfaceOccurrenceSources` (:217-238),
  the wildcard trust-and-mark pair `wildcardTrustedArguments`
  (:281-296) + `wildcardCanonicalAmbiguity` (:312-363) +
  `wildcardAmbiguityEvidence` (:395-402, the
  `route_values_wildcard_ambiguous` marker).
- **The #246-B guarded engine is live:**
  `canonicalAnnotationOccurrences(file, ownerTypeName, block,
  simpleName, canonical, headerScoped)` (TextLayer12:49-86) with
  `memberTypeShadowsImportFor` (body form) and
  `memberTypeShadowsImportForHeader` (JDK-4901280 header form). The
  Spring arm of THIS seam passes owner-null
  (`canonicalSpringAnnotationOccurrences`, TextLayer13:239-248 — the
  recorded wrapper residual); the Quarkus arm post-GREEN passes the
  owner (the route-lane rewiring precedent, PLAN-262 §1.3) — the
  asymmetry is the same one the route seam carries and is recorded in
  the boundary ledger (§3).
- **The #262 set-parameterized value forms exist:**
  `valuesOutcome(mirrors, annotation, attribute, textual, canonicalSet)`
  (JavacFrameworkAnnotationValues:100-113) and
  `argumentsOutcome(mirrors, annotation, textual, canonicalSet)`
  (:305-334) and `uniqueMirror(mirrors, name, canonicalSet)` (:403-412).
  The @Profile Quarkus arm re-points at the existing set-form; the
  condition arm needs ONE new set-form (§1.3).
- **The canonical FQNs for this lane exist in the Spring maps** (State:
  243-256): Profile → `org.springframework.context.annotation.Profile`;
  Conditional → `...context.annotation.Conditional`;
  ConditionalOn{Bean,MissingBean,Class,MissingClass,Property,Expression}
  → `org.springframework.boot.autoconfigure.condition.*`. NO jakarta or
  javax spelling exists for any of the eight names (verified: the
  Spring Boot condition/profile types are Spring-only) — the javax-admit
  AXIS skips every row of this lane (the Autowired precedent,
  GeneratedInjectionSurfaceMatrixTest:80-91).
- **`BeanCandidate` has exactly TWO production constructor call sites**
  (grep receipt: FrameworkBeanScanning:82 and :311) — adding the
  wildcard-evidence fields (§1.4) touches those two, the compact
  constructor (State:674-689), AND the 3-arg convenience constructor's
  positional delegation (State:651-672 — 19 positional args over the
  19 record components; a new component breaks its compilation,
  compile-visible, no behavior risk).
- **No existing test pins the raw Quarkus condition/profile behavior.**
  Swept: every `@Profile`/`@Conditional*` fixture in the suite runs
  under SPRING (JavacValuesDeclineAuthorityTest — Spring @Component
  fixtures; JavacFrameworkAnnotationMigrationTest — `springFixture`/
  `springContext` builders; JavaAnalysisAdapterTest:3055/:3328/:4094/:4155
  — @Service fixtures). No QUARKUS fixture in the tree carries a
  profile/condition annotation (grep receipt: zero matches for a
  Quarkus condition/profile fixture). The #202/#209/#216 pins are
  Spring-side and stay byte-identical. Zero-edit risk on existing
  tests therefore concentrates in the two consistency-test inventories
  (§4) — the flip is chartered.
- **`sourceAnnotations` (TextLayer17:42-86) does NOT include the
  profile/condition names** (its Quarkus name list is scopes/Named/
  Stereotype/Produces) — outside this seam; the §3 family-audit notes
  it stays as-is.
- **Ledger + inventories:** `EntrySurfaceCoverageLedger` entry 11
  (:192-207, NOT_COVERED) and its two independent inventories
  (EntrySurfaceCoverageLedgerTest:92-118 row inventory = 17 rows;
  :162-183 required-surface inventory includes
  `quarkus-condition-profile-lane`) plus the prose rendering
  `docs/entry-surface-coverage.md:53` — all move at GREEN (§4).

## 1. The GREEN change — sixteen rows, one engine, no per-arm forking

### 1.1 The rows

Four new `Kind`s — `PROFILE_CLASS`, `PROFILE_METHOD`, `CONDITION_CLASS`,
`CONDITION_METHOD` — and SIXTEEN rows (one per consumed site form; the
PLAN-262 §1.1 row-identity rule):

- `Profile` × `org.springframework.context.annotation.Profile` —
  PROFILE_CLASS (type-candidate class header) + PROFILE_METHOD
  (producer method annotation block);
- each of the seven CONDITION_ANNOTATION_NAMES × its Spring Boot FQN —
  CONDITION_CLASS + CONDITION_METHOD.

Row fields: `scope` CLASS_HEADER for the *_CLASS kinds, METHOD_BLOCK
for the *_METHOD kinds; `gate` = BEAN (the consults gate bean
candidates; MIGRATION-SCHEMA-ONLY as in the pilot); `coAnnotations`
empty (same inert marker); `ceiling` = DEFINITE (the per-kind
machine-check: profile/condition identity rides `bean_candidate`
evidence of `dependency_injection` facts that legitimately reach
DEFINITE through exactBindingSelection/exactCandidateSelection — the
INJECTION_MARKER precedent, EntrySurfaceCoverageLedgerTest:137-145);
`rationale` citing #268, the FABRICATION gap, and the #259/#262
pattern. Registry grows 17 → 33 rows.

### 1.2 The Quarkus @Profile arm (FrameworkBeanScanning.beanValues)

Under QUARKUS the arm consults the PROFILE row for its block form
(class header for `addTypeCandidate`, method block for
`producerValues`; the block form threads into `beanValues` — the two
call sites pass it):

- textual parity set = `surfaceOccurrenceArguments(row, file, owner,
  rawBlock)` (canonical occurrence arguments; owner =
  `file.typeName()` at the class site, the method owner at the
  producer site — the route-lane owner threading, PLAN-262 §1.3);
- mirror identity = the existing set-form `valuesOutcome(mirrors,
  "Profile", null, textual, canonicalSet(row))` — the #262 pilot form,
  zero new engine code on this arm;
- the textual re-guess (the `outcome.value()`-empty fallback,
  `textualValues`) becomes the trust-and-mark fold (§1.4).

### 1.3 The Quarkus condition arm (one new set-form)

`JavacFrameworkConditionValues` gains a registry-pilot overload:
`conditionAnnotationsOutcome(mirrors, rows, perNameTextualArguments)`
where `rows` is the seven CONDITION rows of the block form IN
CONDITION_ANNOTATION_NAMES ORDER and `perNameTextualArguments` is the
pre-computed canonical occurrence arguments per name (computed at the
call site via `surfaceOccurrenceArguments`). Inside, `conditionName`
gains the row consult: presence = the per-name textual set non-empty
(canonical occurrences — a lookalike occurrence never fires presence),
mirror filter = `uniqueMirror(mirrors, name, canonicalSet(row))` (the
SET form — a lookalike mirror is never adopted), textual parity = the
passed set. The CR-1 dominance controller, the #202 conflict grades,
the #209 mirror-answer chain, and the `mirrorReadable` sentinel gate
are UNTOUCHED — the controller logic is shared verbatim between the
boolean (Spring, byte-identical) and row (Quarkus) forms through a
private per-name core taking (mirrors, name, textual, canonicalSet).

The Spring boolean form keeps its exact signature and behavior (the
JFCV:96 receipt); its callers (FrameworkBeanScanning's Spring arm,
JavacFrameworkAnnotationValues:241-249 delegate) are untouched.

**Presence rides the RAW VALUES channel, deliberately (plan-review
round 3, finding 3):** presence is the canonical occurrence set over
the RAW block (`surfaceOccurrenceArguments` non-empty) — NOT the
masked `surfaceDeclared` PRESENCE adapter whose always-mask
invariant ("a VALUE-nested occurrence never fires a gate") the
#259 twins carry. At this seam a VALUE-nested canonical occurrence
under `@Wrap(...)` DOES count as presence (drives the decline →
re-guess) — required by axis 8's leak-pin "present before AND after"
half, and the same deviation the route VALUE rows carry (PLAN-262
§2.1 axis 7's scope note). A future refactor aligning this presence
with `surfaceDeclared` would break the leak pin — recorded here so
the alignment is a deliberate act, never a silent one.

### 1.4 The trust-and-mark fold on the re-guess arms (the #264 boundary)

The Quarkus textual re-guess (`textualValues`) becomes:

- Profile: `values(wildcardTrustedArguments(profileRow, file, owner,
  rawBlock) ?? canonicalArguments, null)` — a wildcard-bound
  `@Profile("prod")` whose probe passes (no explicit import, no
  same-CU namesake, no member namesake, one canonical package on
  demand) KEEPS its value (no FALSE_SILENCE regression vs the raw
  arm); strict canonical drops it otherwise.
- Condition: occurrence SOURCES (the evidence strings) over the same
  probe — a new registry helper `wildcardTrustedSources(row, file,
  owner, rawBlock)` (the `wildcardTrustedArguments` probe, collecting
  `.source()` instead of `.arguments()`), falling back to the
  canonical occurrence sources. **Aggregation pinned (plan-review
  round 3, finding 4):** the per-name lists concatenate in
  CONDITION_ANNOTATION_NAMES order, per-name occurrence order, NO
  dedup — byte-matching today's raw `conditionAnnotations(block)`
  shape (TextLayer11:112-122), because the consumers are order- and
  multiplicity-sensitive (`String.join(",", conditions)` at
  BoundedFrameworkModel:847; the producer path's `mergeValues`
  dedup is the existing seam behavior and stays).
- The marker: `wildcardAmbiguityEvidence` generalizes its CODE by kind
  — `profile_values_wildcard_ambiguous` /
  `condition_values_wildcard_ambiguous` (the route code stays for
  route rows) — and the markers ride TWO new `BeanCandidate` fields,
  `profileWildcard` and `conditionWildcard` (mirroring the
  `profileAbstention`/`conditionAbstention` pair; ONE merged field
  would let a profile marker mask a condition marker on the same
  candidate — the firstPresent-masking defect, plan-review round 1
  finding 3). Per kind, the class/method blocks firstPresent-merge in
  `producerValues` (the route-slot precedent), rendered under
  VISIBILITY-ONLY keys (`javacProfileWildcard`/`javacConditionWildcard`
  families — new `JavacAbstentionEvidence.keyedAttributes` consumers
  beside BoundedFrameworkModel:855-856). They NEVER enter
  `profileAbstention`/`conditionAbstention`, so the #202 caps at
  BoundedFrameworkModel:469-473 fire exactly as before — the
  migration changes IDENTITY, not the abstention ladder. The marker
  fires only when the mirror supplied no value (the FRS:319-322
  round-3 rule).
- The JavacAbstentionEvidence class javadoc gains the
  visibility-only `*_values_wildcard_ambiguous` family beside the
  `route_*` family paragraph.
- **Decline→skip reachability change, named (plan-review round 3,
finding 1):** today a LOOKALIKE-ONLY name takes the
`present && mirror.isEmpty() → declined` branch (JFCV:119-121 with
raw presence); with canonical presence the same name SKIPS
(:117). In the shape lookalike-only name + sibling name whose mirror
PROVABLY answers, today `conflictPresent && declined` (JFCV:64-67)
fails the whole set closed (`condition_mirror_unattributed` → the
#202 UNRESOLVED cap); post-GREEN the set answers from the mirror
with NO abstention and the fact may stay DEFINITE. The direction is
the charter's intent (the lookalike-driven abstention was itself the
fabrication-adjacent false state), but the "controller UNTOUCHED"
and "caps fire exactly as before" prose cover only the machinery,
not this reachability; axis 10's lookalike half PINS the cell so the
change is deliberate and loud.

**Signature threading (plan-review round 1, finding 9):**
  `beanValues` and `textualValues` gain the block-form selector (the
  row kind: PROFILE_CLASS vs PROFILE_METHOD / CONDITION_CLASS vs
  CONDITION_METHOD) and the occurrence owner as parameters; the three
  call sites pass them (`addTypeCandidate`: class header, owner
  `file.typeName()`; `producerValues`' two calls: class block and
  method annotation block with the method owner — the route-lane
  `methodOwner` threading precedent).

### 1.5 What does NOT change

- The Spring arm, end to end (boolean forms, merged set, raw
  `values(block,...)` re-guess stays Spring's own canonical path).
- The #202/#209 conflict machinery and both abstention codes.
- `scanner.profileValues(String)` / `scanner.conditionAnnotations(String)`
  raw helpers keep their bodies (zero production callers post-GREEN —
  the `hasInjectionAnnotation` retention precedent; their test pins,
  if any, stay green).
- The FES registries, `cdiBean`, `beanKind`, Alternative/Primary —
  the #262 §3 family-audit residuals stand.

## 2. Equivalence-class matrix (generated, per row — the mandatory trust mechanism)

`GeneratedProfileSurfaceMatrixTest` +
`GeneratedConditionSurfaceMatrixTest` (new test classes, `@TestFactory`
over the production rows, the AnnotationSurfaceMatrixSupport pattern —
its `Kind` enum gains the four constants; the sanctioned
existing-file edits are enumerated in §4). Harness: QUARKUS lane, an
admitted canonical bean (`@ApplicationScoped` + `@Inject` field point,
the GeneratedInjectionSurfaceMatrixTest `analyze` shape) minting
`dependency_injection` facts; assertions read the `profiles` /
`conditions` attributes of the `bean_candidate` evidence. CLASS rows
place the probed annotation on the bean class header; METHOD rows on
a `@Produces` producer method (the producer site form). Per row ×
axis, one fresh fixture root (the per-cell-root discipline).

**RED-stage row-spec source (plan-review round 1, finding 1 — the
K127b vacuous-pass guard):** at RED the production registry still
carries 17 pilot rows, so a generator filtering the new kinds would
iterate ZERO rows. The RED commit therefore carries TEST-DECLARED
row specs INSIDE the two new generator classes (a private
`rowSpecs()` list — the same 16 (kind, simpleName, FQN, scope)
tuples the production registry will carry, the PLAN-262 RED-stage
shape); each generator asserts its spec list is non-empty and its
cell count > 0 so a vacuous iteration fails loudly. At GREEN the
private lists collapse into `AnnotationSurfaceRegistry.rows()` (the
one-source-of-truth fold; the RED receipt lives in the commit
message).

**Assertion contract per channel (plan-review round 1, finding 7):**
the conditions attribute carries two spellings depending on the
channel — the mirror-armed path renders
`@<canonicalFqn>(<args>)` (JFCV `conditionEvidence:159-164`), the
textual paths carry the occurrence's source spelling
(`@ConditionalOnProperty("x")` — the raw shape today, the canonical
occurrence source post-GREEN; mixed/leak/wildcard cells can carry
both a canonical and a lookalike source, only the canonical one
survives). Matrix fixtures run with an EMPTY classpath (the index
compiles the fixture root; spring-boot is absent), so the canonical
annotation types are UNRESOLVED — mirrors are value-less and the
textual channel governs: cells assert the occurrence-source spelling
`@<Name>(...)` exactly, and the mirror-rendered canonical-FQN shape
stays pinned by the existing Spring-side suites untouched. Profile
values assert the literal string list (e.g. `["prod"]`).

**Axis-10 stub exception (plan-review round 4, finding 1; stub
attribute corrected round 5, finding 1):** the
mixed-set-sibling-answer cells REQUIRE value-bearing canonical
mirrors, which the empty classpath cannot produce (the canonical
import resolves to an error type → value-less mirror → unprovable
conflict, not answer). Those cells — and ONLY those — carry
fixture-root STUB annotation files
(`org/springframework/boot/autoconfigure/condition/{Name}.java`)
declaring `String value() default "";` — the VALUE attribute, not
`name()`, because the cells spell the value form
`@ConditionalOnProperty("x")` per the lookalike-shape rule (a
single-element annotation binds `value`; a `name()`-only stub fails
to compile the cell — empirically probed round 5; the
GeneratedRouteMethodValueSurfaceMatrixTest:162-163 route stub is the
in-tree precedent for the value-form spelling, and the
JavacValuesDeclineAuthorityTest:244-246 `name()`-form stubs pair
with that suite's own `name = "x"` fixtures). The stub mechanism
receipt is JavacValuesDeclineAuthorityTest:595-619 (the
deliberately-absent-stub contrast). A blanket stub is forbidden: it
would flip the wildcard cells into the mirror-answer arm and void
axis 9's predictions. 10(a)'s assertion uses the mirror-rendered
canonical-FQN spelling (the §2 assertion-contract's exception),
since both names answer from mirrors there.

**Anti-vacuity guard (plan-review round 2, finding 6):** the
`bean_candidate` evidence only materializes when an injection fact
SELECTS the candidate, so EVERY cell first asserts the
`dependency_injection` fact exists for the fixture's injection point
(the fact-existence assertion); an attribute assertion on a missing
fact is a vacuous pass. METHOD-row fixtures wire the requesting
`@Inject` field to the `@Produces` method's return type so the
producer candidate is selected (the producer-matching shape).

**Lookalike fixture shape (plan-review round 1, finding 8):** the
condition lookalikes carry `String value() default "";` (the
generator's own lookalike builder — `lookalikeSource` is
verb-specialized and shared with the pilot rows) and the cells spell
the VALUE form `@ConditionalOnProperty("x")` / `@Profile("prod")` —
never the `name =` attribute form the shared builder cannot compile.

1. **lookalike-decline** (all 16 rows): `demo/{Name}.java` lookalike +
   usage with NO canonical import → the `profiles`/`conditions`
   attribute is empty. RED today (both channels fabricate).
2. **canonical-admit** (all rows): the canonical import → today's
   behavior preserved (positive control).
3. **javax-admit**: SKIPPED — no row carries a javax spelling (the
   Autowired skip precedent).
4. **qualified-admit** (all rows): the qualified spelling
   (`@org.springframework...`) → admits.
5. **namesake-shadow-decline** (METHOD_BLOCK rows): canonical import +
   member `@interface {Name}` in the owner body → declines. At
   CLASS_HEADER rows the same shape ADMITS (JDK-4901280) — the
   header-scope-pin axis covers them.
6. **header-scope-pin + sibling-namesake** (CLASS_HEADER rows):
   self-member namesake at its own header ADMITS; a sibling
   top-level namesake does NOT shadow (z23c10). Predicted PER
   SUB-CELL (plan-review round 1, finding 6): the
   self-member-at-own-header sub-cell ADMITS both before and after
   (the raw arm admits; JDK-4901280 guarded admits) — a
   green-at-both-stages PIN; the sibling sub-cell — the z23c10
   shape, a MEMBER namesake inside a SIBLING top-level type of the
   same CU (GeneratedRouteClassSurfaceMatrixTest:109-118; a same-CU
   TOP-LEVEL namesake beside a canonical single-type import is a
   JLS 7.5.1 compile error, plan-review round 2, finding 5) —
   ADMITS today (the raw arm ignores siblings) and ADMITS post-GREEN
   (z23c10 — the guard does not shadow either) — also green at both
   stages, pinning that the guarded Quarkus form does NOT
   over-decline; the member-namesake DECLINE shape at header scope
   is unreachable (JDK-4901280) and is covered at method scope by
   axis 5.
7. **mixed-occurrence-values** (all rows): a block holding BOTH a
   qualified real occurrence AND a lookalike simple occurrence →
   only the canonical occurrence's values/evidence survive.
8. **leak-pin** (all rows): `@Wrap(@{Name}("leak"))` under a
   canonical import beside a direct real occurrence → the leaked
   value/evidence is PRESENT before AND after (the ledger entry 10
   family — this lane's VALUE arms read raw arguments; pinned so a
   silent closure fails loudly).
9. **wildcard-ambiguity-visibility** (all rows): on-demand
   `import org.springframework...*;` + simple spelling → value
   TRUSTED, the per-kind marker present (the
   `javacProfileWildcard`/`javacConditionWildcard` attribute key
   carrying `profile_values_wildcard_ambiguous`/
   `condition_values_wildcard_ambiguous`, §1.4 — plan-review round 2,
   finding 7); the explicit-noncanonical-import control (no value, NO
   marker) and the in-file namesake controls (member + top-level, no
   value, no marker) — the PR-#263 round-3/5/6 control set, ported.
10. **mixed-set-sibling-answer pin** (CONDITION rows — the pairwise
    interaction, plan-review round 2, finding 4; stub roots per the
    §2 exception, round 4 finding 1): TWO sub-cells — (a)
    wildcard-bound: a wildcard-bound `@ConditionalOnProperty("x")`
    BESIDE a stub-resolved canonical sibling condition on the same
    bean → BOTH names' evidence is present (the wildcard name's own
    value-bearing canonical mirror takes the `answeredConflict` arm,
    JFCV:108-116 — its rendered canonical-FQN evidence emits) and NO
    wildcard marker fires (the set answered from the mirror; the
    marker's mirror-supplied-no-value gate, §1.4, blesses the
    silence) — pins the §3 residual: the residual is the MISSING
    MARKER, not missing evidence; (b) lookalike-bound (round 3,
    finding 1): a lookalike-only name BESIDE a stub-resolved
    canonical sibling → the set answers from the mirror, NO
    `condition_mirror_unattributed` abstention, the fact's certainty
    keeps its clean ladder answer — pins the decline→skip
    reachability change (§1.4) so a revert of the canonical presence
    fails loudly.

Bespoke cells (outside the generator):
- The #202 cap survival pin: a canonical @Profile Quarkus bean whose
  mirror conflict is UNPROVABLE still caps the injection fact at
  UNRESOLVED with `javacProfileAbstention` attributes — green before
  and after (the ladder is untouched); its RED-exempt status is
  noted (documented-behavior cell). Shape pinned (round 5, finding
  2): the escape-spelled `@Profil\u0065("prod")` under an explicit
  canonical import in an empty-classpath root — present=false (the
  occurrence regex cannot see the escape), the adopted mirror
  value-less (no stub) → unprovable conflict → abstention on BOTH
  arms (the JavacValuesDeclineAuthorityTest cell-1 mechanism, the
  Quarkus-lane edition); a RESOLVED-stub mirror would take the
  answeredConflict arm instead and is the wrong fixture.
- The ledger/inventory consistency cells (§4) — the inventories move
  with the flip.

Budget (restated honestly, plan-review round 2, finding 3): every row
carries six axes (1/2/4/7/8/9) plus axis 5 (METHOD rows) or axis 6
(CLASS rows, two sub-cells), and axis 9 adds three control sub-cells —
~10-11 cells/row ≈ 160-176 small in-JVM-compilation fixtures across
two test classes for class-level parallelism — ABOVE the #262 load
(~116). The PLAN-262 §2.1 batching rule applies: if the RED run shows
the lane budget exploding, the per-row axes batch into one dynamic
test per row × axis GROUP with multiple assertions (still generated,
still named per row × axis) — a measured, documented fold, not a
scope cut.

## 3. Boundary / residual ledger (decline-direction unless noted; never fixed in-PR)

- **On-demand imports at the ADMISSION consults** (presence + mirror
  filter): strict family decline — a wildcard never arms the
  canonical presence or adopts through the mirror set. The VALUE arms
  (the re-guess) trust-and-mark (§1.4) with the #264 cross-file
  shadow residual carried by the marker. Same disposition as ledger
  entry 9's route text; entry 9's rationale gains the lane's sentence.
- **VALUE-nested extraction residual** (axis 8): the condition/profile
  VALUE arms need raw arguments; `AnnotationOccurrence` carries no
  positions. ADMIT-direction; leak-pin axis per row; ledger entry 10's
  rationale gains the lane.
- **Whitespace-qualified spellings / same-package-canonical files /
  cross-file inherited member namesake (FLPATH-5124)**: the shared
  family residuals, inherited verbatim from the engine; recorded in
  RESOLUTION-268.
- **Mixed-set sibling-answer wildcard masking** (axis 10, round 2
  finding 4; wording corrected round 4 finding 1): when the set
  answers from mirrors (a stub-resolved canonical sibling — or the
  wildcard name's own value-bearing canonical mirror through the
  `answeredConflict` arm), the wildcard marker NEVER FIRES — the
  values are real and present, but the #264 cross-file-shadow
  visibility is silently absent. FALSE_SILENCE (marker-only)
  direction, pinned by axis 10(a); a per-name marker redesign is a
  follow-up candidate if the owner wants it closed.
- **The lookalike decline→skip reachability change** (axis 10b,
  round 3 finding 1): canonical presence makes a lookalike-only name
  SKIP where the raw arm DECLINED, so a mirror-answered sibling set
  no longer fails closed — the false-abstention removal the charter
  intends, pinned so the change is loud.
- **The Spring arm's owner-null guard skip** (the recorded wrapper
  residual, TextLayer13:246): stays; the Quarkus arm's owner-passing
  form is strictly stricter, and the asymmetry is the route-seam
  precedent.
- **Sibling simple-name sites in the Quarkus bean seam** (cdiBean
  scopes, `beanKind`, Alternative/Primary, qualifier enrichment —
  the PLAN-262 §3 family-audit list): untouched, still
  simple-name/document-over-approximation; entry 12 (qualifier
  enrichment) stays NOT_COVERED.

## 4. The ledger flip (Track-2 discipline)

At GREEN: ledger entry 11 (`quarkus-condition-profile-lane`) is
REMOVED from `EntrySurfaceCoverageLedger` (the surface becomes ROWS —
the pilot's flip protocol, PLAN-262 §5); the independent inventories
move in the same change: the row inventory grows to the 33 exact
`kind/simpleName` identities, the required-surface inventory drops
`quarkus-condition-profile-lane`, and `docs/entry-surface-coverage.md`
re-renders (entry 11 removed; the coverage table carries the sixteen
rows).

**Sanctioned existing-file edits (plan-review round 1, findings 2/5 —
enumerated exhaustively; zero UNSANCTIONED edits to existing tests):**
- `EntrySurfaceCoverageLedgerTest.java`: the row-identity inventory
  (:92-118, 17 → 33 strings); the row count assertion
  (`assertEquals(17, rows.size())` :129 → 33); the per-kind ceiling
  ternary (:141-145 — gains the four new kinds on the DEFINITE arm);
  the required-surface inventory (:162-183, drops the entry); the
  "seventeen" javadoc/class-comment prose (:86).
- `AnnotationSurfaceMatrixSupport.java`: the `Kind` enum gains the
  four constants; the "seventeen" javadoc (:37) moves to the
  thirty-three-row count.
- `AnnotationSurfaceRegistry.java` (production javadoc, not a test):
  the "seventeen pilot rows" prose (:30, :117) moves with the rows.
- `BoundedFrameworkModel.java` evidence rendering (:855-856 side) and
  `SourceMetadataScannerState.BeanCandidate` (record + both
  constructors): the two wildcard fields (§1.4).
- `JavacAbstentionEvidence.java`: the `profileWildcardAttributes()` /
  `conditionWildcardAttributes()` consumers (the
  `keyedAttributes("javacProfileWildcard")` /
  `keyedAttributes("javacConditionWildcard")` forms beside
  `profileAttributes`/`conditionAttributes` :175-188) + the
  visibility-only family javadoc paragraph.
- `docs/entry-surface-coverage.md`: the coverage-table row for entry 11
  (:53), the row-count prose (:22 "Seventeen rows across four
  surfaces"), and the closing prose citing the lane's simple-name
  status (:66-67).

The generators' RED-stage specs live INSIDE the two new test classes
(§2); at GREEN they collapse into the production rows (the
one-source-of-truth fold; both inventory edits land at GREEN).

## 5. TDD protocol and gates

- **PLAN_268_01**: this plan (documentation-only commit).
- **Plan review**: fresh adversarial subagent (CodeRabbit-style,
  fact-grounded), full fact-check of every §0 row and every cell
  against the tree; loop fresh reviewers until zero addressable
  findings and confidence >90%, else escalate.
- **RED_268_01**: the two generators (carrying their own test-declared
  16-row specs, §2) + the matrix-support `Kind` constants + the
  #202-cap survival pin (zero production edits; the §4 existing-file
  edits are GREEN-only). The RED run is the empirical probe:
  lookalike/namesake/mixed-occurrence(axis 7 — the raw re-guess
  emits both sources today, round 3 finding 2)/wildcard-marker/
  axis-10 axes fail as predicted; canonical/qualified/leak/
  header-scope axes pass. Receipt in the commit message.
- **GREEN_268_01**: the sixteen rows + the condition set-form + the
  @Profile set-form re-pointing + the trust-and-mark re-guess + the
  `valuesWildcard` channel + the §4 flip. Gates after (heavy-slot
  protocol — wait helper FIRST, claim within 2 minutes, lane in the
  foreground of that shell for its whole lifetime): `make
  adapter-test` (zero failures), `make java-lint` (zero findings,
  digest-pinned Temurin 17; PMD's source scope is src/main only —
  includeTests false, so the generator TEST classes are outside the
  lane; headroom checked on FrameworkBeanScanning,
  JavacFrameworkConditionValues, JavacFrameworkAnnotationValues,
  AnnotationSurfaceRegistry, BoundedFrameworkModel, State, and
  JavacAbstentionEvidence — against config/java-lint-baseline.json,
  plan-review round 2, finding 8).
- **REVIEW**: fresh adversarial implementation review of the full diff
  (plan alignment, FULL-TREE re-hunt of the simple-name
  condition/profile class, prose-claim audit, fixture
  pins-nothing audit); loop to zero addressable findings and
  confidence >90%, else escalate.
- **EVIDENCE_268**: `make adapter-coverage` (85% floor) receipt;
  RESOLUTION-268; commit the resolution record.
- Push, PR, `@coderabbitai full review`, disposition findings with
  receipts; PR watch via wait.start — NOT merging without the owner's
  word.

## 6. Confidence

**0.92** — the seam is small (two consult arms + one re-guess + two
call sites), the pattern is twice-merged (#259, #262), every charter
line receipt verified in-tree, and no existing Quarkus fixture pins
the raw behavior. Plan-review round 1 (9 findings, 3 blocking) folded the RED-stage
spec source, the sanctioned ledger-test edit list (incl. the ceiling
ternary and the count/inventory/prose sites), and the per-kind
wildcard-marker fields; round 2 (9 findings, 0 blocking) folded the
exhaustiveness gaps (JavacAbstentionEvidence + the doc prose sites),
the z23c10 sibling shape, the anti-vacuity guard, the per-kind marker
keys, the honest cell budget (~160-176), and the mixed-set
sibling-answer residual (axis 10); round 3 (4 findings, 0 blocking)
folded the decline→skip reachability naming + its axis-10b pin, the
raw-values-channel presence rationale, the re-guess aggregation pin,
and axis 7's RED prediction; round 4 (1 blocker) folded the axis-10
stub exception (the JavacValuesDeclineAuthorityTest stub mechanism,
scoped to the axis-10 roots) and corrected 10(a)'s prediction — the
residual is the missing marker, not missing evidence; round 5 (1
blocker) corrected the axis-10 stub attribute to `String value()
default "";` (the value-form cell spelling — empirically probed) and
pinned the cap-survival cell's escape-spelling fixture shape. Residual risk: the wildcard
markers' `BeanCandidate` threading (record growth) and the
lane-budget cost of the generated fixtures — both empirical, both
bounded by the RED run.
