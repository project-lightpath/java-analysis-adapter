# RESOLUTION-264 — Cross-file wildcard-binding resolution: the full type universe behind the trust probe

Issue #264 (carved from PR #263's trust-and-mark fold). Plan:
`docs/plans/PLAN-264.md` (PLAN_264_01..10 — the plan loop ran EIGHT
adversarial rounds: round 1 NEEDS-WORK 0.45 [7 MAJOR], round 2 NEEDS-WORK
0.72 [4+6], round 3 NEEDS-WORK 0.82 [6+6], round 4 NEEDS-WORK 0.80
[3+5], round 5 NEEDS-WORK 0.72 [3+5, javac-probed — falsified one
round-4 fold], round 6 NEEDS-WORK 0.88 [2+2], round 7 READY-FOR-RED
0.95], plus TWO self-folds found at RED-implementation preflight:
the round-8 lane-mapping fold (the repository lane's decline direction
MINTS delegation facts at DEFINITE, so its abstention is the ADMISSION)
and the round-8-verification fold (cell 4's repository half is a guard —
its proof rung 5 runs after 4b's abstention).

## What landed (in TDD order)

**RED_264_01** — `WildcardBindingResolutionTest` (27 cells: the
route-value trust/marker-narrowing cells, the FES/veto guards with
UNSELECTED lookalikes via a second TEST-scope declared root, the
repository red cells + precision-gain pins + guards) — zero production
edits. The sanctioned pin edits: `wildcardImportListenerIsSuppressed` →
`wildcardImportListenerIsResolved` (EMITS), `k53VetoedWildcardImportEmits`
→ `k53VetoedWildcardImportSuppresses` (the veto fires), e2e
`spring-listeners/wildcard-import-decline` → `wildcard-import-resolution`
(the fact EMITS), and the two generated-matrix marker assertions flipped
(marker ABSENT on proven fixtures). RED receipt (helios08): default lane
1761 tests / 30 failures — EVERY failure in the sanctioned set (23 red
cells, 5 marker cells, 2 pins), zero unsanctioned breakage; sootup e2e
lane 86 scenarios / 1 failure (the renamed scenario); per-pin failure
causes recorded (the missing listener fact; the un-suppressed veto; the
absent-fact mismatch). Two fixture-impossibility findings folded at RED:
local/anonymous-class methods never mint route facts (FV11) — cell 24
became a lane-skip guard and rung 6b stays defense-in-depth; the
delegation lane's observable is the CALLEE (SimpleJpaRepository#findAll
DEFINITE vs AbstractStringBasedJpaQuery#execute POSSIBLE), not fact
absence. PROBE-M recorded (a method's own type parameter is in scope at
its annotations).

**GREEN_264_01** — `WildcardBindingResolution` (the ladder: rungs 1,
2b-before-2, 2, 3, 4-before-4b, 5, 6, 6b, 7-PROVEN-only, 8; the four
verdict tokens incl. NOT_WILDCARD_BOUND; the single-static-import
extractor closing the shared extractor's gap; the method-type-parameter
extractor; the widened occurrence scan) + `WildcardBindingUniverse` (the
full-universe consults — the PMD GodClass split, the ISR precedent) +
the scanner-held declared-root walk cache (one walk per scan,
synchronized accessor) + the four opt-in sites (FES mechanism +
co-annotation via the widened scan; ArcVeto's proven-wildcard arm behind
the unchanged strict path; the repository wildcard arm REPLACED with the
round-8 lane mapping: SHADOWED declines, PROVEN and UNPROVABLE admit)
+ the route value arms' verdict threading (the marker narrows to
UNPROVABLE only). Two implementation bugs caught by the cells: the
dotted-vs-simple superclass name matching, and (test-side) the classfile
compiler's file naming.

**Lint folds** — PMD forced the GodClass split
(`WildcardBindingUniverse`), the CC decompositions (adjudicate,
inheritedMemberAdjudication), the CPD dedupe (dependencyContains
shared with the ConfigurationLayer, package-private widening), the
orphaned repository helpers' deletion
(declaresQueryType/inheritedQueryMemberType), and two reviewed GodClass
baseline entries (the #244 degenerate-TCC pattern; fingerprints derived
from the validator's own canonical JSON).

**REVIEW_264 (adversarial implementation round 1, NEEDS-WORK 0.90)**
— one MAJOR folded as a review-driven triple (RED_264_02/GREEN_264_02):
the type-parameter extraction missed legal shapes (generic return
types, annotated type parameters) and fell through toward PROVEN — the
fabrication direction — while its javadoc claimed an abstention that
did not exist (probe-confirmed). The fix: annotations stripped off
type-parameter names, generic returns spanned, and the ABSTENTION the
javadoc claimed implemented for real (an unparseable list ⇒ null ⇒
UNPROVABLE, never PROVEN); header sites pass List.of() so null is
unambiguous; four new cells pin the shapes (the method-arm cells
exercised a fixture-order subtlety — the grammar's only legal order
puts annotations before the type parameter, REVIEW_264's own red-hunt
finding); a first backstop draft regressed the repository cells
(JpaRepository's extends-clause generics read as a type-parameter
list) and was scoped to the declarator. Four minors folded: rung 6b's
local-class arm added (a `$digit` owner segment, defense-in-depth);
the both-canonical arm's missing declare-the-name check and the
single-static-FIELD over-decline ledgered in entry 9 (both
safe-direction); java.lang already ledgered. Everything else verified
clean: rung-by-rung plan alignment, the repository lane mapping
against the fact-minting path, strict-path preservation at all three
opt-in sites, marker narrowing at all three call sites, the cache
lifecycle, the orphan sweep, and the pins' discriminating power.

**EVIDENCE_264** — ledger entry 9 rewritten (the residual closed for
every shape the declared universe can prove; the marker's narrowed
scope and the stays-strict lane enumeration are the new boundary
sentences); `docs/entry-surface-coverage.md` row 9 updated; gate
receipts below.

## The verdict→behavior mapping (the round-8 fold)

For the FES, veto, and route-value lanes, declining the annotation is
ABSTENTION (a fact is not minted — false silence, safe): PROVEN admits,
SHADOWED/UNPROVABLE/NOT_WILDCARD_BOUND stay declined. The REPOSITORY
lane is INVERTED: declining the @Query MINTS the delegated_implementation
fact at DEFINITE (the false-DEFINITE class), so its abstention is the
ADMISSION — SHADOWED declines (the proven lookalike binding, the fact
emits), PROVEN and UNPROVABLE ADMIT (the fact stays suppressed), the
strict single-type arm governs NOT_WILDCARD_BOUND. Consequence: the
repository lane only ever GAINS vetoes in the decline direction (proven
shadows: cells 2/3/6) and GAINS ADMISSIONS on the precision side (the
whole-file regex over-declines: cells 20/21/22); its rung-4b shapes are
unobservable (every repository interface extends an unresolvable library
superinterface, so the lane's PROVEN is unreachable in practice).

## Residuals (the boundary ledger — never fixed in-PR)

Carried by ledger entry 9 (rewritten) and PLAN-264 §7, each with
direction-of-failure: the marker's narrowed UNPROVABLE scope (walk/binary
health, duplicate namesakes, competing on-demand suppliers incl.
static-on-demand and both-canonical, imported-but-unenumerable packages,
type-parameter namesakes, multi-level/superinterface inheritance,
unenumerable superclasses); the stays-strict lanes (route class gate,
verbs, injection markers, EnableJpaRepositories, auto-add-scope,
canonicalPathDeclared, the Spring proxy/bean arms (the @Observes
direct scan is now widened — parameter-applied through the shared
walk; only the inherited witness channel stays strict; the round-18
correction) — each a
false-silence residual); java.lang's implicit on-demand import
(near-vacuous, unenumerable beyond the 8-type JDK list); same-package
namesakes in UNDECLARED binary inputs or packages with no declared root
(the §1a declared-universe ruling, ADMIT-direction, silent-by-design —
the pre-flagged OWNER-ESCALATION candidate, carried to the owner at
merge time); the pre-existing single-level
inherited-member-over-SINGLE-TYPE-import window in every
canonicalAnnotationOccurrences consumer (FLPATH-5124 family,
ADMIT-direction — follow-up issue at close-out); rung 6b's
defense-in-depth status (unreachable in the opted-in lanes — FV11
skips such declarations before any binding question).

## Evidence (EVIDENCE_264 receipts)

- `make adapter-test` (helios08): zero failures — the default lane
  (1761 tests, 3 skipped pre-existing), the large-archive execution (1),
  and the sootup lane (321, including the e2e suite's 86 scenarios with
  the renamed wildcard-import-resolution emitting); re-run green on the
  final tree after the lint folds.
- `make java-lint` (helios08): PASS — "no findings outside the reviewed
  baseline" on both the PMD and CPD comparisons. The lint folds: the
  GodClass split (WildcardBindingUniverse), two CC decompositions, the
  CPD dedupe (dependencyContains shared with the ConfigurationLayer,
  package-private widening), the orphan deletions, and two reviewed
  GodClass baseline entries (the #244 degenerate-TCC pattern — both
  classes are all-static helper sets, TCC 0.000%; the Resolution class
  was already split once and the remaining rung sequence is one
  adjudication protocol). The fingerprints were derived from the
  validator's own canonical JSON. NOTE: the baseline carries a
  PRE-EXISTING drift on origin/main itself ("resolved baseline
  findings: 2", the FLPATH-5124 ZIP-reader entries — verified by
  running the gate on a clean main clone); untouched by this PR, noted
  for the owner.
- `make adapter-coverage` (helios08): PASS — jacoco `check@coverage-floor`
  "All coverage checks have been met" on the final tree (the mixed-JVM
  union lane, 85% line floor).
- `make java-lint` (helios08): PASS — re-run after the REVIEW_264
  fixups; the two GodClass baseline fingerprints refreshed (the WMC
  embeds in the finding message and GREEN_264_02's extraction
  hardening shifted both classes' counts; the degenerate-TCC rationales
  unchanged). NOTE: a chained `adapter-test && java-lint` invocation
  once measured under the system JDK 25 (the bootstrap hiccup) and
  reported phantom findings — the #64 JVM-divergence the pin guards
  against; the standalone bootstrap run is the authoritative gate and
  passes. The baseline also carries a PRE-EXISTING drift on
  origin/main itself ("resolved baseline findings: 2", the
  FLPATH-5124 ZIP-reader entries — verified on a clean main clone);
  untouched by this PR, noted for the owner.
- The four contract pins: the two SpringData pins stay green UNEDITED,
  now genuinely LADDER-proven (the repository lane consults the
  ladder); the two FES pins flipped WITH the resolution proving the
  bindings (paired with the unselected-lookalike guard cells).

## Follow-up ledger

The single-level inherited-member-over-single-type-import window (every
strict canonicalAnnotationOccurrences consumer) is the next false-
DEFINITE closure candidate (FLPATH-5124 family); the stays-strict lanes
are registry-row candidates; the route GATE arms' wildcard decline is a
charter decision for the owner.


## The CodeRabbit rounds (the coderabbit-review-loop record)

**Round 1 (15 inline findings: 10 Major, 5 Minor)** — all triaged
still-valid, consolidated into PLAN-264-coderabbit's six fix groups,
plan-reviewed through two adversarial subagent rounds (the
JavacTypeParameterClause reuse, the widened health gate, the veto
scope keying), implemented in GREEN_264_03/04 with 19 red-first cells,
and closed through implementation-alignment + fresh-eyes + round-2
verification subagent rounds (the last catching four claim-vs-tree
drifts — the silent-no-op class — all refolded with per-edit
assertions). All 15 findings replied inline quoting the pushed hash;
CodeRabbit resolved 6 threads on its own.

**Round 2 (5 new findings + 7 follow-ups)** — triaged R2-1..R2-10 in
PLAN-264-coderabbit §ROUND 2; R2-1..R2-9 implemented in GREEN_264_05
(the whitespace-tolerant no-arg anchor, the collect-across-scopes 2b
tri-state, the inherited-member consults in both import-kind gates,
the qualified-spelling fallback restriction, the package-branch
accessibility, the cached-mask parser overloads, the same-name
overload cell, the ancestor-readability binary walk); R2-10
(CR-…954's FES/Arc/repository surface) stands owner-flagged. The
round-2 closing verification found the mandatory lint gate red (four
PMD shifts from the new code) plus one dead branch — both folded
(F1a/F1b: the owner-chain extraction, the fingerprint refreshes, the
clause-parser baseline entry). All 12 open threads replied inline
quoting the pushed hash.

**Gates at the final tree**: `make adapter-test` zero failures (2,499
tests across the three lanes); `make java-lint` PASS (no findings
outside the reviewed baseline); `make adapter-coverage` PASS (85%
floor met).

**Round 4 (16 findings: 5 Major, 11 Minor, review run
`e4c40131-8219-4000-a798-880620df29a3`)** — triaged in
PLAN-264-coderabbit §ROUND 4 (PLAN_264_17..26): all 16 valid, every
semantic claim javac-probed (P1-P11b receipts: cross-package protected
non-supply, the member-type-wins-@-position kind discipline, the
unverifiable error-import-line abstention, the lexical-superclass
precedence incl. the P11b decoy). The adversarial plan-review loop ran
SEVEN rounds (15+11+7+4+5+1+0 behavior-changing findings, closed
READY-FOR-RED at 0.92); RED landed in four batches (~26 cells incl.
five labeled guards — the E/F cells moved to the FES scheduler lane
where nested/`$`-named declaring types mint facts, run-verified), and
GREEN implements the eight fix groups at commits
`8d618951..105a6bba` (the kind-gate probe-backed split, the lexical
rung with the ResolvedType threading, the declaration-containment
walks with the isLocalType local defense, the `$`-joined binary
spellings, the annotation-aware modifier window, the identifier
widening, the protected importer check, the applied-position
occurrence selection with the repeatable-container carve-out, the
no-arg anchor's annotation skip). Two implementation discoveries are
folded into the plan: the repository lane REDIRECTS a query-annotated
DECLARED method's delegation to `AbstractStringBasedJpaQuery#execute`
(suppression exists only for guaranteed methods — the
`queryOverriddenGuaranteedNames` seam), and the applied-position walk
needed the ordered-terminal + enumerated-tail-vocabulary refinement
(rounds 3-5). The lint baseline carries six refreshed/new
degenerate-TCC entries per the #244 precedent (the WBR GodClass
refreshed at WMC 64 — the containment/record folds dropped the
ladder's weight). Gates green on the final tree: adapter-test zero
failures, java-lint PASS, adapter-coverage PASS (both JVM lanes).

**Round-4 closing verification** (fresh-eyes subagent over the GREEN
tree): all eight groups verified landed as written; one MAJOR folded
(GREEN_264_08 — `accessibleStaticFieldOnPrefix` matched the name in
TYPE position, not the declarator's own name; the declarator
discipline now requires `=`/`;` to follow and no `.` to precede, and
the `static Path lookup;` shape abstains per P10) plus the third
import extractor widened (TextLayer05's `importsCdiProducer`), the
P11/P11b receipts documented, and the bounded-generics walk guard
added. Gates re-run green on the closing tree.

**Round 5 (one finding, on the plan doc itself)**: the container
carve-out required the IMMEDIATELY enclosing container to be applied —
`@Carrier(@KafkaListeners({@KafkaListener}))` emits nothing
(`containedByContainer` picks the innermost enclosing container and
requires `appliedToEnd`; GREEN_264_09, pinned by
`r4NestedContainerValueDoesNotQualify` beside the applied-container
guard). All three gates re-run green on the final tree `0f27fe14`;
all 17 round-4/5 threads replied inline quoting the hash.

**Round 6 (the verification pass's follow-ups)**: the declarator
terminator scan runs TO the semicolon (an uninitialized
`public static String Query;` is a declarator — GREEN_264_10,
`uninitializedFieldStaticImportContinues`); the staticness filter
threads through the static-on-demand inherited consult
(`staticOnDemandInheritedNonStaticMemberIsNoSupplier`); the stale
javadoc/plan/cell prose corrected.

**Round 7 (18 findings: 8 Major, 10 Minor)** — triaged in
PLAN-264-coderabbit §ROUND 7 (PLAN_264_27..31): four adversarial
plan-review rounds (14+4+3+3 folds; probes P12-P15a), RED in 17
cells (one root-skip discipline cell), GREEN for the seven groups at
commits through `GREEN_264_11`: the import-token normalization (the
whitespace-around-dots class across all five extractors), the
identifier boundary (`@Vetoed$Other`/`@Vetoed.Other` never
inner-match), the parameter-applied observers (the paren+angle-depth
anchor; `@Observes` in any parameter position emits), the container
identity (the FQNs in the mechanism registry; a user-defined
same-named container qualifies nothing), the dispatch/laziness
refactors, the hiding-first kind gate with the entry-gate poison
(collected, poisoning every definite exit — CR-…148 preserved, the
P15a receipt), the member-level field discipline, the extends slice
at top-level implements, and the rung-5 tri-state (whose surfacing
exposed and fixed the R2-9 walk's missing-vs-unreadable
conflation — a MISSING ancestor is ABSENT). A literal in the
parameter list no longer abstains the 2b parse (the masked-needle
fallback). Gates green on the final tree; 22 threads replied inline
quoting the hash.

**Round 8 (the verification pass on b29a1123 + the CI fold)**: two
real findings folded — the hiding rule extended to the
static-on-demand supplier path (an inaccessible direct member HIDES
the inherited consult) and the assignment-expression declarator
guard (`public static int other = (dummy = 0) + (Path = 1);` is not a
field of the name); both pinned by their cells. CodeRabbit WITHDREW
the SHADOWED-for-unknown-kind recommendation (the entry-gate poison
design stands). The CI Adapter-tests/adapter-coverage failures were
root-caused: the round-7 missing/unreadable discrimination used
exists() at the child level, where an unsearchable parent makes
exists() fail closed for EXISTING entries — the root host (where the
cell skips) could not exercise the shape. The binary ancestor walk
now decides a level only when its parent is traversable
(readable+executable), covering all five shapes; the walk is
extracted at the PMD thresholds. The branch merged the two
behind-commits from main (the #299/#296 merges). All three gates
green on the merged tree; the five rate-limit-bounced replies
re-sent.

**Round 9 (the verification pass on the round-8 tree)**: four folds —
the `permits` boundary is depth-aware (topLevelKeywordIndex, the
`@Mark(permits = 1)` argument cannot end the extends slice); the deep
binary-lookup failure rides the marker evidence's fact-level
diagnostics (a per-adjudication scanner slot,
`unreadable_binary_lookup:<relative>`, appended by
universeHealthReasons — the GROUP D ruling, asserted by the
root-skip-discipline cell); the stale tri-state comment corrected
(a replacement that briefly swallowed binaryEntryEnumerable — caught
by the compile gate and restored); and the two cell hardenings (the
871-cell route assertion, the same-name body call in the anchor
cell). All three gates green on the final tree; all five threads
replied inline quoting the hash.

**Round 10 (the verification pass of 2026-12-17 04:03Z — the split's
pre-publication fix list)**: 13 findings (5 Major, 8 Minor), all PR A.
One adversarial plan-review round (10 folds, READY-FOR-RED); probes
P16 (the same-package canonical binds — reflection receipt) and P17
(`package permits` compiles). RED in 14 cells (one withdrawn: the
same-package-canonical resource is harness-unreachable — the scanner
excludes framework-package sources from application types; the P16
receipt stands, the residual recorded); GREEN for the five groups:
the `&` intersection vocabulary (angle-depth-gated), the
per-declarator field grammar (segment-prefix discipline; the R8 guard
generalized), the positional permits boundary (five sites, the
empty-slice abstention), the binary tri-state everywhere (the
supplier arms, the root searchability — the walk's entry-level gate
replacing the tautological health probe — and the format-based
archive contract), the canonical identity in rungs 3/5, the container
strict identity, the ladder collector's applied filter with the
empty-admission marker, and the single-static type import with the
ladder's first cross-file recursion guard. The CPD dedup collapsed
the kind-gate variants into delegators. All three gates green on the
final tree; all 13 threads replied inline quoting the hash.

**Round 11 (the verification pass of 2026-12-17 07:49Z)**: ten
follow-ups on the round-10 fixes (all PR A), the refinement cycle of
a converged loop. All ten folded: the container spelling check (the
SELECTED occurrence must carry the imported FQN), the
duplicates-before-identity count with the canonical-binary
fall-through (the gates continue past a canonical classfile hit), the
annotation-aware segment prefix (the strip helper), the typeBranch
failure slot (the extracted prefix lookup), the iterative positional
permits boundary, the inherited static member's ACTUAL declaring type
(never a fabricated prefix-local name), the parent-aware existence
probe (the both-false shape is the FAILURE), the dependencyContains
sweep, and the two original-cell guard fixes. All three gates green
on the final tree; all eleven threads replied inline quoting the
hash.

**Round-4 residuals (owner-flagged alongside CR-…954 and §1a)**: (1)
the STRICT scan's value-occurrence admission
(`canonicalAnnotationOccurrences`, 12 call sites across the
legacy-pinned lanes — a behavior change would break the #268/#283
byte-identity pins; the `r4StrictLaneValueAdmissionResidualGuard`
cell pins it visibly); (2) ISR's `$`-split walk
(InheritedSuperclassResolution:190-202, the #226 veto guard — same
legacy-pin constraint) and the two `SourceMetadataScannerReflectionLayer02`/`TextLayer01`
siblings; (3) the local-class abstention arms are unobservable in the
lanes (the row-24 precedent — `localClassMethodMintsNoRoute` pins the
skip) and are dispositioned rather than celled. A possible follow-up
the owner may file per the #297 delegation doctrine: delegating the
ladder's rung-level consults to in-process javac where inputs compile
(the `javac-symbol-resolver-observation.json` spike measured this).

## Round 18 (2026-12-17, the full review pass of 12:18Z)

14 findings (2 Major, 12 Minor), all fixed in six groups:
- U: the @Observes ledger/resolution prose (the widened direct scan).
- V: the CDI import capture (fold-2 re-fix — the first was dead
  code), the non-sealed token + before-boundary, the
  whitespace-tolerant annotation-name scan, the malformed-import
  abstention.
- W: the container identity predicate (exact FQN / simple+import /
  simple+PROVEN), the deeper-hierarchy kind abstention, the guard
  threading through all three recursion sites.
- X: the head qualification (JLS 6.5.2 first-segment rule + the
  member walk), the structural dotted form (the package verbatim,
  only nesting separators convert — resolveQualified and
  declaredNameOf together), the distinct-import abstention.
- Y: the merged single-pass binary verdict (FOUND beats UNREADABLE),
  the notExists-confirmed-absence discrimination at all four probe
  sites.
- Z: the three field-declarator fixtures, the armed local-class cell.

RED evidence recorded in PLAN-264-coderabbit round 18; one
pins-nothing probe removed (the non-sealed class header is not
crossed by the applied walk's call graph). 12 cells added. The lint
baseline extended by 13 reviewed entries at the round-18 metrics;
the splice's unusedContainerStub removed. Gates green: adapter-test
zero failures, java-lint PASS, adapter-coverage floor met.
