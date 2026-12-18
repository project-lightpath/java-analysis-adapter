# PLAN-302 — 243-C fresh TDD build: producer evidence + member gate + mint arbitration

Parent #243, issue #302 (PR 3 of the 4-way split). FRESH TDD BUILD off main
@ a0539686 (243-A = cba4a2df via PR #325 and 243-B = a0539686 via PR #335 both
merged). The issue body's slice mechanics (reference-tree SHAs, hunk routing,
the InheritedInjectionKeys hoist) are SUPERSEDED by the owner ruling
(issuecomment on #302, 2026-12-17): rebuild fresh, never transplant from the
closed PR #280 tree. The behavior inventory below is the indicative contract.

## Preflight census (verified on main @ a0539686)

Present on main:
- `memberGatewayAllows` (FrameworkInjectionScanning:240): anonymous decline,
  promoted admit, top-level `componentOrPath`, nested-candidate, nested-@Path
  arms. NO producer arm, NO producer-evidence set, NO defenses supplier.
- Registry mint consults at ALL THREE mint sites via
  `AnnotationSurfaceRegistry.injectionAnnotationDeclared` (constructor
  FrameworkInjectionScanning:56/:63, field InjectionMemberScanning:69, method
  :160) — the #262/#263 registry pilot IS landed; the "reconciliation" is done.
- The binding engine `canonicalAnnotationOccurrences`
  (SourceMetadataScannerTextLayer12:48): a SIMPLE spelling admits ONLY through
  a canonical SINGLE-TYPE import, guarded by member shadow
  (enclosing-chain) + inherited member shadow (#301 D5 arms, BODY/HEADER
  scoped). A WILDCARD-bound simple spelling is DECLINED at every mint —
  the lost-fact gap this PR's arbiter closes.
- Wildcard trust-and-mark machinery (AnnotationSurfaceWildcard +
  WildcardBindingResolution, #316 T-1): route/value lanes only, NOT wired to
  the injection mints.
- `cdiProducerAnnotation` (TextLayer12:326) with `importsCdiProducer`
  (TextLayer05:20, ws-qualified tolerant) and `wildcardCdiImporter` /
  `topLevelProduces` shadow arbitration.
- InheritedMemberNames / InheritedShadowScope (from B).
- Producer candidates (FrameworkBeanScanning.addProducerCandidates).
- Harness helpers in FrameworkEntrypointFactsTest (quarkusRoot,
  analyzeVerified, ...), 18k+ lines, B-stacked state.
- Existing C-family cells on main: k148, k156/k156b, k157 (anonymous-decline
  family), k158 (archive lane).

Missing on main (the fresh-build delta):
1. The ARBITER disjunct at the member mint sites: a wildcard-bound simple
   `@Inject` never admits (decline-direction lost fact).
2. The producer-evidence channel: `memberGatewayAllows` declines a nested
   type whose bean-ness comes from DECLARING a producer (C7vvC).
3. Witness point defenses at the mint (static/final defenses,
   `witnessPointDefensesDecline`).
4. The producer-admit shadow matrix (member-scope `@interface Produces` in
   the enclosing chain; interface-kind accessibility conjunct at the producer
   arms — thread 4950954419 producer half).
5. Identifier-ignorable tolerance on the import matchers' FINAL segments +
   normalize-before-precedence (thread 4950954389): `normalizeAnnotationText`
   already strips `\s` + `\p{javaIdentifierIgnorable}` (State:121), but the
   import CAPTURE classes are ASCII `\w` — `import other.Produces\u200C;`
   fails the tail `\s*;` and the whole line is INVISIBLE (canonical-import
   loss, decline-direction). Verified by inspection of TextLayer05:28-30;
   the RED probe will verify by run.
6. ~20 named test cells (see cell map).

## Design items (TDD: RED → GREEN → REFACTOR per item; gates after every item)

### D1 — MintArbitration seam + the wildcard-path simple-admit arbiter (the mint disjunction)

New package-private class `MintArbitration` (fresh home; the reference
tree's InheritedInjectionKeys never exists here). Entry point
`arbitratedSimpleInjectAdmit(...)`: the mint consult becomes

  registry consult (canonical single-type path, existing) ∨ arbiter (wildcard path)

The WILDCARD path admits a simple `Inject`/`Autowired`/`Resource` occurrence
ONLY when `import jakarta.inject.*` (or the row's canonical package
on-demand) is present AND NO conjunct of the full six shadows it:
(a) member-type shadow (memberTypeShadowsImportFor, enclosing-chain,
    BODY-scoped at the member mint);
(b) same-CU top-level namesake (sameFileTopLevelNamesake);
(c) inherited member namesake (InheritedMemberNames.inheritedMemberTypeNames
    BODY — the #301 machinery);
(d) same-package namesake (a same-package type declared in another
    compilation unit of the scan beats on-demand, JLS 6.4.1/6.5.5);
(e) single-static import (`import static x.Inject.REGION;` shadows;
    `import static x.Inject.*;` NEVER shadows — JLS 6.4.1);
(f) foreign single-type import (importedTypes non-empty and non-canonical →
    provably NOT canonical — no admit, no marker).
The CANONICAL single-type path keeps the engine's existing conjuncts
(member/CU-top per its own guards + inherited); per JLS 7.5.1/§11.2 the
same-package and single-static forms are compile conflicts beside a
single-type import — cells pin that reading (see k206).
Consult the arms DIRECTLY (the drift rule — never transcribe a conjunct
copy). The three mint sites gain the disjunction; the constructor site is
registry-only today and gains the arbiter ONLY if its RED shows a lost fact
(decide at plan review; default: field/method only, constructor
annotated-only arms untouched per K119).

Cells: k222 (per-marker mint gate), k202/k203 (static conjuncts),
k205/k205bSpacedCanonicalSingleTypeInjectAdmits (gap), k206 (boundary
tails), k207InaccessibleMemberTypeDoesNotShadow (gap), k209ImplicitInterface
MemberTypeIsPublic + k209UnitPinsImplicitPublicInterfaceMembers,
k210FieldOnlySelfImportDoesNotVeto + k210UnitPinsSameFileOrder (gaps),
k230 (occurrence short-circuit probe).

### D2 — Producer-evidence channel (C7vvC)

`producerEvidenceOwners(scanner, framework)`: the set of owner type names
whose members declare a CANONICAL producer (via the producer-admit arms of
D4, over the SAME producer predicates FrameworkBeanScanning uses — never a
transcribed copy), computed ONCE per model build in BoundedFrameworkModel
beside `promotionsFor`. `memberGatewayAllows` gains the set (+ the defenses
supplier, D3) and admits a NESTED owner in the set BEFORE the @Path fallthrough — a producer-declaring nested type IS an Arc bean (its @Inject
members are real injections; the K115/K118/K121 arm family extends).
Thread 4950954399 (producer evidence for the file's FIRST type): the
top-level arm's early `owner.equals(file.typeName())` return runs BEFORE any
producer evidence could be consulted — DECISION: implement (thread the
producer set + defenses supplier past the top-level arm; the top-level
componentOrPath decision stays authoritative for top-level owners — producer
evidence only completes the NESTED arm; receipt the top-level reading) and
post the disposition on the routed thread. If plan review finds the
top-level threading behavior-changing, file the follow-up + receipt instead
— never silent.

Cells: k148b (nested producer evidence; k148's anon half is on main),
k176 (post-outer nesting), k218 (spaced qualified producer).

### D3 — Witness point defenses at the mint

`witnessPointDefensesDecline(...)` in MintArbitration: the mint-side
anonymous/static/final defenses as ONE supplier consulted by the member
gate (the anon decline is K134-on-main already; the static/final defenses
at the FIELD mint exist on main via hasModifier — the witness-defense
packaging unifies them for the D2 arm without relaxing any existing check).

Cells: k158 (static defenses at the mint; the archive-lane k158 exists —
the FactsTest cell is new), k182/k190 (the @Produces shadow cells,
de-mis-routed from #301; K190 pins the qualified-spelling bypass:
`@jakarta.inject.Inject` stays valid when a namesake is inherited).

### D4 — Producer-admit shadow matrix (the producer arms)

At the producer admit sites (FrameworkBeanScanning.isProducer →
cdiProducerAnnotation and its import/shadow helpers):
- member-scope `@interface Produces` in the declaring type's enclosing chain
  rejects a simple `@Produces` occurrence (CR2 fix 3 class — the
  memberTypeShadowsImportFor discipline applied to the producer walk);
- the interface-kind accessibility conjunct reads the HOLDER's kind (JLS
  §9.5 implicitly-public members), never the member's own (thread 4950954419
  producer half — accept it HERE, receipt in the plan; #303 owns the
  witness-gate half);
- spaced wildcard producer admits (k201-class: the spaced
  `import jakarta . enterprise . inject . * ;` arms the shadow term
  exactly like the compact one — the #300 round-2 fold already did this on
  TextLayer12:336; the cells pin it at the FACT level).

### D5 — Identifier-ignorable tolerance on import matchers (thread 4950954389)

Three asks, all probed by run:
(i) FINAL-segment tolerance: every import matcher tail that ends at `;`
    tolerates identifier-ignorables (the ignorable-only class
    `[\p{javaIdentifierIgnorable}]`, NEVER `\p{javaJavaIdentifierPart}` —
    a substantive suffix is a DIFFERENT type and keeps declining);
(ii) normalize-before-precedence: identity comparisons against
    `CDI_PRODUCER_ANNOTATIONS` go through `normalizeAnnotationText` (it
    already strips ignorables) — mirror EVERY tolerance added to a matcher
    into the comparison or the admit silently flips foreign (decline loss);
(iii) negative control: `import other.ProducesX;` still ADMITS through the
    wildcard (over-tolerance silently drops genuine producers).
Walk-local arms use `javaJavaIdentifierStart/Part` (JLS 3.8 — `import
café.Produces;` is legal Java); the shared seams staying ASCII is the #246
receipt — cite it, never silently widen.

Cells: k197, k198, k201SpacedWildcardProducerAdmits (K201x/K201y are PROBE
LABELS; the foreign-import arms' real pins are k202/k203 under D1).

## Cell map (FactsTest cells this PR adds; one case per root — K191)

k148b, k158(facts), k176, k182, k190, k197, k198, k201SpacedWildcard,
k202, k203, k205, k205b, k206, k207, k209, k209Unit, k210, k210Unit,
k218, k222, k225 (compact units — JEP 512, all three isCompactUnit gates
satisfied by the fixture), k230. Existing cells are NEVER edited (zero-edit
rule) except the SANCTIONED harness additions the plan receipts explicitly.

## Routed-thread dispositions (no silent residuals)

- 4950954389 (foreign Produces imports + ignorables): FIXED by D5; reply
  on the thread with the pushed hash.
- 4950954529 (K225 fixture filename): k225 is built fresh here — the
  fixture naming follows the thread's rename from day one; receipt in the
  cell's commit.
- 4950954399 (producer evidence for the file's first type): DECIDE at plan
  review (D2). Implement or file follow-up + disposition — never silent.
- 4950954419 (sibling obligation): the producer half accepted HERE (D4);
  the witness-gate half is #303's — receipt the split in both dispositions.
- 4950954427: NON-INTERFERENCE — the `Inject\s*;` matchers move nowhere
  (no hoist in a fresh build); #303's fix lands directly in the seam class
  MintArbitration when it arrives. Receipt this in the PR body.

## Probes (every one run, none dispositioned by inspection)

- Boundary matrix per changed matcher: empty component, single char,
  prefix/suffix OVERLAP (`META-INF/versions/module-info.class`-class
  shapes), exact-boundary lengths.
- The bot's exact shapes by run: `import other.Produces\u200C;` (declines —
  foreign), `import jakarta.enterprise.inject.Produces\u200C;` (admits —
  canonical, post-D5), `import other.ProducesX;` (wildcard admits),
  `import café.Produces;` (walk-local arm).
- Rejected-shape timing for any regex change (backtracking fires on the
  FAILING match — hostile 2000-`.a` chains, the WsQualified precedent).
- Active-row fixtures: probe every child's CHILD_BEAN flag before trusting
  a red (the import-present/marker-absent class struck four times).
- Fixture gates: one case per root (K191); the three isCompactUnit gates
  for k225.

## Sibling sweeps (per finding, never site-scoped)

Every matcher/conjunct fixed triggers a full-tree sweep for the same
pattern class: all import matchers (TextLayer05/06/12, extractImportedNames,
onDemandImportPackages, importedTypes), all identity comparisons against
compact-string canonical sets (CDI_PRODUCER_ANNOTATIONS and siblings), all
mint sites, both producer arms (FrameworkBeanScanning:442-450/:527-533-class
sites re-derived at current lines). Fix or explicitly receipt each.

## Residuals (documented, decline-direction unless noted)

- The wrapper residual (ownerTypeName == null skips the shadow guard) is
  inherited from the engine and unchanged here.
- Multi-level inheritance / implements-clause namesakes: the #301-documented
  false-attribution residual stays (FLPATH-5124).
- Wildcard trust at the mint admits with DEFINITE mint but the FACT
  certainty path is unchanged (exactBinding/exactCandidate ceilings).

## Gates (EXIT CODE, after every item; JDK via bootstrap)

make adapter-test (zero failures) · make java-lint (zero findings) ·
make adapter-coverage (85% floor). The -Dtest= filter artifact fails the
second surefire execution with EXIT=1 — known, not a test failure.

## Confidence

PRE-PLAN-REVIEW: 0.84. Open items the adversarial loop must close:
(1) the constructor-site arbiter decision; (2) the 4950954399
implement-vs-file decision; (3) the D2 producer-set computation's exact
shape (reuse FrameworkBeanScanning predicates vs a lighter canonical-producer
probe); (4) whether EntrySurfaceCoverageLedger needs a new row for the
arbiter surface; (5) the k206 compile-conflict reading (same-package +
single-static beside a single-type import). Escalate if the loop cannot
clear these above 0.90.
