# RESOLUTION-246 — Pre-existing seam debt surfaced during PR #242's review loop

Status: IN PROGRESS — items land A-first per PLAN-246; this record fills in
per item as EVIDENCE commits land. Scope and boundary rule as in PLAN-246:
"Findings outside THIS issue's A-F checklist are #243/seed scope — reply with
the issue link, never fix in-PR."

## §0 Review-loop records

- PLAN round 1 (enmaas-anthropic/rits/zai-org/glm-5-3#high): 12 findings —
  1 BLOCKER (the §A render channel), 4 MAJOR, 6 MINOR, 1 NIT. Folded in
  commit `399a6ad9`.
- PLAN round 2: 8 findings — 3 MAJOR (§C leading-modifier hole — empirically
  probed; §A generated-seam mint; lexicalOwnerNames non-neutrality), 4
  MINOR, 1 NIT. Folded in `67292353`.
- PLAN round 3: 8 findings — 2 MAJOR (generated-gate form decision; k148
  vacuous-RED), 3 MINOR (§C residuals), 2 NIT, 1 MINOR citation set. Folded
  in `75f20915`. §C re-split verified by a 22-shape scratch probe
  (count/end/triple invariance, start monotone earlier, owner computation
  shift-safe: the leading-modifier text lies within the same declaration
  region; `typeContaining` bounds are declaration-inclusive).
- PLAN round 4 (narrow scope): verified the generated-gate form, k148's two
  generated arms constructible in the j29n seam, §C residual mechanisms;
  1 MINOR folded (in-literal example precision: the live residual is the
  MODIFIER-FREE in-literal spell). Verdict **PLAN-SOUND** (`0b7484d4`).

## §A — the `unknown` sentinel design root

**Design landed**: `SourceMetadataScanner.ANONYMOUS_OWNER`
(`"" + (char) 0xE000 + "anonymous"` — U+E000 private use, not an identifier
character, not trim-strippable, not a codepoint used as an in-repo
separator) + `isAnonymousOwner` + `displayOwner` sharing helpers;
`computeTypeContaining` returns the marker for anonymous ranges.

**Boundary classes, as landed**:

1. *Comparisons* — no action; every owner comparison against a real type
   name fails by construction (borrowing dies codebase-wide).
2. *Decline mints* — explicit `isAnonymousOwner → decline` /
   FV11-style positional gate rows (below).
3. *Render mints* — `MethodSymbol.displayName()` and
   `JavacAbstentionEvidence.memberIdentity` render through
   `displayOwner`; the pinned `unknown#run` dynamic-fact callers
   (`JavaAnalysisAdapterTest:6987/7001`) and every abstention identity
   stay byte-identical.

**Decline-mint site table** (the completed §A audit):

| Site | Form | Cell |
|---|---|---|
| `FrameworkInjectionScanning` field arm | `isAnonymousOwner(owner) → continue` | K134 |
| `FrameworkInjectionScanning` method arm | same, after `ownerTypeFor` | K134 family |
| `FrameworkInjectionScanning` constructor arm | same | K134 family |
| `FrameworkEntrypointScanning.entrypointMethods` | `isAnonymousOwner(declaringType) → continue` (before the mechanism match) | K144, K145 |
| `AutoAddScopeTypesScanning.consumeEventAutoAddScopeTypes` | `isAnonymousOwner(declaringType) → continue` | K145 |
| `AutoAddScopeTypesScanning.schedulerAutoAddScopeTypes` | same (mirror) | K145 |
| `FrameworkMainMethodScanning` main-candidates mint `:46ff` | `isAnonymousOwner(declaringType) → continue` | (belt; pre-fix minted only for a real-class unknown collision shape) |
| `FrameworkBeanScanning.addProducerCandidates` | FV11-style positional gate (declarationStart-normalized `anonymousTypeContaining`) — one gate covers the implicit-arm (ownerTypeFor chain → marker) and the explicit-arm (position-blind flat `file.typeName()` fabricated member) | k148 discipline |
| `SourceMetadataScannerFrameworkLayer00.generatedMethods` | FV11-style positional gate — the round-3 chosen form; a REAL verdict delta for non-implicit generated files (an anonymous-body member that minted `GenNon#hopAnon` DEFINITE on main now declines) | k148 |

**Comparison-only / no-reach rows** (verified, no action): FMS type-chain
`:467`; `QuartzRegistrarSiteScanning.typeInDeclaringScope:170-171` and
`memberTypeShadowsImport` (enumerate declared `TypeInfo`s only — the marker
can arrive as an owner ARGUMENT (`ArcVetoScanning:83`) and is safe because
the enclosing resolution never consults anonymous ranges);
`InheritedObserverScanning` loops (`typeContaining(...).equals(typeName)`
declines naturally; the witness channel never mints under a marker — the
type loop reads declared `TypeInfo`s whose local-in-anonymous owners were
"unknown" pre-fix with identical comparison-only behavior);
`SourceMetadataScannerTextLayer18:62`;
lexical-resolution chains (`lexicalOwnerNames` now filtered by
`isAnonymousOwner` — the K149 empirical correction: pre-fix the fallback
channels already produced the correct verdict for a real class `unknown`
inheriting a member type; the cell pins the verdict stays correct);
`JavacMemberCorrelation` lookups (`index.type(marker)` is empty →
member_absent abstention, identity rendered through the alias);
`BoundedFrameworkModelCandidateMetadata:139` (correlation owner argument,
same-member_absent); `samePackageTypeCandidates`/`directMemberTypeCandidates`
(marker can never equal a source spelling — U+E000 is not an identifier
character); ServiceLoader (call-edge owners are Soot-derived binary names);
`dynamicTarget` (TextLayer12:159-168 — the REFLECTION unknown-target
channel, independent of `typeContaining`); CallEdge/DynamicFeature/
SootUpCallGraphExtractor path fields (a different `unknown` domain).
Bean-candidate class arms are `file.typeName()`-based (never anonymous-
reachable through the sentinel); producer abstention identities
(`FrameworkBeanScanning:326/:367`) are `file.typeName()`-based;
`registeredSpringBeanTypes` resolveReferenceType is comparison-class.
DEAD ROW: `SourceMetadataScannerTextLayer06:34 sourceLineContains` has zero
callers on main — no action; flagged for #243/seed hygiene.

**Map-generation**: dynamic-feature digests hash the raw owner
(`dynamicFeatureIdentity`, `dynamicProxyFactId`) — their VALUES shift for
anonymous-body features, but no e2e JSON pins those ids (round-2 verified
against `e2e/dynamic/dynamic-proxy`); the DISPLAY channels are unchanged.

**Cells**: K134/K144/K145 (RED-verified in `ca674c2`), k148 (generated arms
RED, reflection-survival + no-marker hygiene), K149 (regression pin with
the empirical correction recorded in the cell javadoc — the round-3
predicted RED direction does not fire on main because the fallback channels
already decline).

**Mutation receipts (run in the EVIDENCE session, worktree restored clean)**:
- Baseline: 5/5 cells green.
- mv-A (marker → `"unknown"`): reds exactly {K134, K144} — the
  REAL-CLASS halves of the cells: with a collidable marker the real
  class `unknown`'s own members are declined by the boundary rows and
  the control assertions fail (the no-over-correction direction). The
  plan's predicted third red (K145) did NOT fire because that cell has
  no real-class-preserving assertion — its fabrication half is pinned
  by the rows instead (mv-A2/mv-A3 below plus the RED commit at
  `ca674c2` which caught the fabrication pre-marker on main).
- mv-A2 (generatedMethods positional gate removed): reds exactly
  {k148} — the generated row is load-bearing.
- mv-A3 (injection field-arm decline row disabled): reds exactly
  {K134} through the cell's marker-hygiene pin (the field arm would
  mint a marker-keyed garbage fact; the attribution assertion alone
  passes because the misspelled owner no longer impersonates the real
  class — the hygiene pin is what owns the row).
- Restored: 5/5 green; `git diff --stat` empty.

## §B — member-type-shadows-import family

Landed in `148b38b6` (GREEN; RED at `756c24d3`). The enclosing-scoped
`memberTypeShadowsImportFor` + positional `ownerNestedInEnclosing` live in
TextLayer12 as shared statics; `canonicalAnnotationOccurrences` and
`cdiProducerAnnotation` take the occurrence owner; the quartz helper was
deleted and its four call sites re-pointed; the FMS Quarkus-runner arm got
the owner-scoped guard.

**Wrapper-null residual, manifestations enumerated** (PLAN-246 §B): the
`canonicalAnnotation`/`canonicalSpringAnnotationOccurrences` wrappers pass a
null owner, so the guard is skipped at `springComponent`
(`SourceMetadataScannerTextLayer15:278-286` — a member-type
`Service`/`Component` namesake keeps false-canonical resolution) and the
Spring `@Bean` check (`FrameworkLayer00:171`, a `Bean` namesake alike) —
both are #243/seed scope per the boundary rule.

**Empirical corrections vs the plan's predicted partitions** (recorded in
the cell javadocs): K143 and K147 are GREEN on unguarded main — the
same-file namesake candidates already decline through main's own
multi-type/ambiguity channels (on the REFERENCE branch they were RED
because the guard existed there). They stay as regression pins; the plan's
predicted mv-B2 partition ({K142,K143,K147-arm2}) narrows to {K142} by the
same mechanism.

**Mutation receipts (worktree restored clean)**: baseline 5/5 green;
mv-B1 (canonicalAnnotationOccurrences guard conjunct removed) reds exactly
{K133}; mv-B2 (cdiProducerAnnotation shadow guard removed) reds exactly
{K142}; restored 5/5 green. The mv-B3 receipt's partition is PINNED, not
empty: reverting `ownerNestedInEnclosing` to a `$`-prefix test inside
`memberTypeShadowsImportFor` would read the top-level `Farm$X` as nested
inside `Farm` and kill its real producer — the committed K147 cell's
FIRST arm (Farm$X resolves) is exactly the live pin, and the z23c8/z23c10
quartz shapes pin the shadow-FIRING direction (both green through the
swap by run). Post-impl round 1 corrected this paragraph's earlier
wording.

**Cells**: K133/K142 (RED on main, GREEN post-guard), K143/K147 (regression
pins, GREEN both sides), z23c8/z23c10 (quartz boundary regression, GREEN).
Gates: adapter-test zero failures; java-lint PASS (0 new findings, 1
baseline finding resolved).

## §F — the root mask chain transplant (decided: lands standalone)

Landed in `9e6d533d` (GREEN; RED at `949ac9f0`). The decision rationale: the
swallowed-`@Vetoed` case (K130) is a REAL false-DEFINITE bean-registration
class, RED-verified on main — the internal chain lets every remaining blind
call site inherit the fix at the masker itself, closing the four-round
site-scoped treadmill the AGENTS full-tree rule now names.

Changes: `maskAnnotationArguments` → internal
`argMask(maskStringLiterals(stripComments(source)))`; `hasModifier` → the
interposed-literal chain; `FileExtracts.declarationMaskedSource` → literal
mask before argument mask. External chains at call sites stay
(redundant-but-harmless, the K132-probe contract).

**Empirical corrections**: K135 is GREEN on main (its shape check survives
main's mask through another view) — kept as the regression pin for the
hasModifier chain swap; the K132 probe's first fixture itself contained a
literal and was corrected before receipt (the byte-identity arm requires a
literal- AND comment-free input by definition).

**Mutation receipts (worktree restored clean)**: mv-F (all three chains
reverted simultaneously — the item is one transplant) reds exactly
{K130, K131, K136}; restored 5/5 green. Gates: adapter-test zero failures;
java-lint PASS (0 new findings; the resolved-baseline counter reads 1 —
the SAME single fingerprint §A resolved, re-reported at every subsequent
gate, NOT an additional resolution — post-impl round 1 receipt
correction).

## §C — static/final injected-member contract (CDI 4.1 §3.6)

Landed in `b1b413e2` (GREEN; RED at `1a9fb96c` — five fabricated facts on
main, including both leading-modifier spells).

The `INJECT_FIELD` re-split: DISTINCT capture groups — (1) leading
modifiers, (2) annotations, (3) trailing modifiers, (4) type, (5) name —
fixing the KNOWN OPEN DEFECT (modifiers lived INSIDE the reference's
group(1), making its planned `end(1)->start(2)` slice empty) AND the
round-2 probe-proven leading-modifier hole (the regex anchors at the
annotation). The `(?:=[^;]*)?;` terminator retained (a dropped-terminator
control probe matched a bare `@Inject|H|f` sequence — the round-3 receipt).

**Implementation-loop probe receipts**: the first draft collapsed the
annotation and modifier parts into one outer capture (3 groups) — caught
not by the decline assertions but by the instance-field CONTROL losing its
match; corrected to 5 groups after an isolated regex probe printed the
actual group values. Two Java regex character-class subtleties: a bare
`[` inside a class opens a NESTED class union (unclosed-class
PatternSyntaxException), and the escaped `\[\]` pair must match the
original byte-for-byte.

**Recorded residuals (probe-proven, #243/seed scope per the boundary rule;
PLAN-246 §C)**: interleaved annotations on one field
(`@Inject static @Qual H f;`) capture only the contiguous annotation run —
the field declparts silently today and old and new alike; INJECT_FIELD
matches inside string literals — the LIVE residual is the MODIFIER-FREE
in-literal spell (`String s = "@Inject H f;"`, the static-spelled variant
declines via §C's own gate). §CR1 P7 (CR-9): the AGENTS runtime
visibility requirement for these silent declines is NOT satisfied by #246
and stays DEFERRED to #243 with the boundary link — these records
document the residuals for reviewers, never as runtime coverage.

**Merge-base convergence note (DFTIp)**: the declines bind at the
field/method arms in `FrameworkInjectionScanning`, which are
framework-shared — static/final injected members now decline for EVERY
owner and BOTH frameworks (top-level and nested), converging the merge-base
behavior that emitted static-field facts for top-level beans.

**§CR1 P8 ERRATUM (impl-review round 1, finding F1)**: the sentence
above's "and BOTH frameworks" clause is RETRACTED — §CR1 P8 (CR-10)
restored Spring parity for `final` instance fields (Spring
field-injects them reflectively; k152 pins the fact keeping), so the
final decline is QUARKUS-only (CDI 4.1 §3.6); STATIC still declines
under both (Spring skips @Autowired static fields by its own
contract). The convergence claim now covers static under both
frameworks and final under CDI/Quarkus only.

**Mutation receipt (worktree restored clean)**: mv-C (both declines
removed) reds exactly {K146}; restored green.
Gates: adapter-test zero failures; java-lint PASS (0 new findings; the
resolved-baseline counter reads 1 — the same single §A fingerprint, not a
new resolution).

## §D — correlation perf: the once-per-scan name/kind/arity index (DFTIz)

Landed as a REFACTOR-class change (behavior-identical restructuring under
green tests; no RED cell by design — PLAN-246 §D): the group index is
keyed by RECORD composites (`OwnerKey` = absolute-normalized file identity
+ owner type — the R19-1 same-file discipline; `GroupKey` = name + kind +
arity — precisely the triple the inline stream filtered on). MEMO LIFECYCLE
+ THREAD SAFETY: a static `Collections.synchronizedMap(WeakHashMap<
JavacSourceSymbolIndex, ...>)` keyed by the index instance (the scan-scoped
identity from `JavacSourceSymbolIndex.of`'s shared cache — the memo dies
with its index), holding a `ConcurrentHashMap` populated under
`computeIfAbsent` (JUnit parallel scheduling). Each group list is built
ONCE in the pre-refactor `sameFileOwnerMembers` stream order and frozen —
the error-type pre-count, the unique-owner ambiguity guards, the
declaration-window discipline, the overload bijection, and the
build-failure suppression are byte-identical consumers of the same lists.

Perf shape: pre-fix, `correlatedWithIndex` copied the same-file member
list PER CORRELATED METHOD (the observer-key walk at 1,000+ observers);
post-fix, one grouped map per (file, owner) per scan, and the group lookup
is a map get. Verdict equivalence receipts: the correlation-heavy suites
(516 cells incl. JavacReflectionTargetMigrationTest 45,
AdvisoryJavacMemberLookupTest 32, JavacAbstentionEvidenceTest 32+2,
JavacSourceSymbolIndexTest 22, FrameworkEntrypointFactsTest 335) green
under the index; the full adapter-test lane green (the mv-D-style
equivalence run — per-call rebuild vs index — is the suite itself).

## §E — remaining literal-blind keyword scans (audit only, as planned)

Audit results (recorded; no code change — no LIVE blind path found):
- `returnType(String)` (TextLayer12:21): pre-§F this was a
  literal/comment-sensitive scan (`maskAnnotationArguments(stripComments())`
  without the literal mask). POST-§F it inherits the full internal chain
  (`maskStringLiterals` inside `maskAnnotationArguments`) — every caller of
  the extractor is closed by the item-F transplant; the external
  `stripComments` is redundant-but-harmless (K132's contract).
- `topLevelKeywordIndex` (12 call sites): every probed site reads a
  comment-stripped and literal-masked header view — ConfigurationLayer:73,
  FragmentLayer:119/138/157, FrameworkLayer00:250, FrameworkLayer01:27/75
  each apply `maskStringLiterals` explicitly; InheritedSuperclassResolution
  derives parents from `literalMaskedSource`; `structuralSource` strips
  comments by construction. The keyword scans see only structural text.
- The FMS C-STYLE arm (`FrameworkMainMethodScanning:189-192`):
  **DIVERGENT FROM THE REFERENCE ANALYSIS** — the reference branch's
  recorded "grammatically unreachable" verdict does NOT hold on main.
  Empirically pinned live right: `parameters()` (TextLayer19:177) leaves
  the trailing `[]` on the NAME for `String args[]` (type renders
  `String`), so `commandLineRunnerParameters` declines the C-style shape
  and the C_STYLE_STRING_ARRAY arm at :192 is the ONLY admit path for it —
  `mainShapeVariantsEmit` (FactsTest:695/:707) pins BOTH the plain
  `public static void main(String args[])` and the annotated
  `final @SuppressWarnings("x") String args[]` shapes as EMITTING in the
  green baseline. The arm stays, load-bearing. The reference's
  unreachability analysis was true only of ITS own seed-changed seam
  (post-#165-rounds); the recorded K138 probe there was deleted there per
  its discipline, and no probe is added HERE because the arm's reach is
  pinned by existing committed cells.

## Final gates (pre-PR)

- `make adapter-coverage` (#75 lane): PASS — the mixed-JVM bundle (17-pinned
  suite + the digest-pinned JDK-25 java25 append, fail-closed guards intact)
  with all A-F changes in the denominator, `check@coverage-floor` BUILD
  SUCCESS (BUNDLE LINE COVEREDRATIO >= the 0.85 floor, `ManualAnalysisMain`
  excluded per #75).
- `make adapter-test`: zero failures at every item's gate. FIFTEEN new
  cells ride the DEFAULT lane (k130, k131, k132, k133, k134, k135, k136,
  k142, k143, k144, k145, k146, k147, k148, k149 — all plain `@Test`, none
  sootup-tagged), plus k149b landed in the post-impl round: the final
  post-D gate run reports 1358 default-lane tests (baseline 1343 + 15),
  1 large-archive, 320 sootup — all zero failures; the k149b probe run
  post-dates that log (1/1 green) and the pre-PR full-gate re-run carries
  it.
- `make java-lint`: PASS at every item's gate — ZERO new PMD findings
  introduced by #246 (the one GodClass trip in §D was fixed in-place by
  the documented placement change before the gate); EXACTLY ONE baseline
  finding resolved (the §A chain change: each gate log's
  `resolved baseline findings: 1` is the SAME fingerprint re-reported,
  not an additional resolution — post-impl round 1 reconciliation).

## Post-implementation round 1 (2026-12-12, enmaas-anthropic/rits/zai-org/glm-5-3#high)

Verdict: docs-only round — 8 findings, ZERO code defects (all A-F rows
verified landed; codebase-wide sentinel/shadow/mask/index re-hunt clean;
the reviewer's OWN probes re-verified the marker boundary claims,
the §C 24-shape language, and the §F idempotence by run; all 15 cells
green in the reviewer's serial spot-run). Folds:

- **F1/F2 (counts)**: the Final gates section was restated from the
  actual gate logs — 15 default-lane cells; 1358/1/320 final counts;
  EXACTLY ONE baseline finding resolved (the same §A fingerprint
  re-reported at each gate — the "cumulative" tallies in the §F/§C
  gate lines were double-counts, corrected in place).
- **F3**: §B's mv-B3 paragraph reworded — the partition is PINNED by
  the committed K147 first arm, not empty (the earlier "the producer
  seam never consults the containment test" wording was factually
  wrong: cdiProducerAnnotation's guard IS the containment consumer).
- **F4 (§D timing receipt — DELIBERATE DISPOSITION)**: the walk receipt
  is dropped, superseded threefold: (a) the algorithmic change is a
  strict copy-elimination (per-method member-list copy → one grouped
  map build per (file, owner) + a map get — the identical-list
  equivalence is what the suites pin); (b) the plan itself recorded the
  receipt as host-noise-sensitive order-of-magnitude evidence; (c) the
  post-impl reviewer independently re-verified the equivalence claims
  by inspection-against-code plus the green 516-cell correlation run.
  A wall-clock number under a contended CI host would carry less
  evidentiary value than the receipts we hold.
- **F5 (the plan-promised probes)**: LANDED as the committed
  `k149bMarkerStringAndGuardInteractionProbes` cell (FactsTest, green by
  run): trim/strip survival, non-blank, the near-name collision set
  (unknow/unknown/unknowns/Unknown, bare marker, prefix/suffix OVERLAP,
  the "anonymous" spelling), displayOwner alias both directions,
  isAnonymousOwner null-safety, and the §B interaction probe
  (memberTypeShadowsImportFor with the MARKER as owner argument:
  the control shadow fires inside its enclosing type, the marker-owner
  probe declines — the guard is safe at anonymous positions).
- **F6 (site-table appendix)**: comparison-class rows accounted for —
  TextLayer19:73/:106/:119, ReflectionLayer02/03, FrameworkLayer01:59/:102,
  FragmentLayer:38, RepositoryLayer:41/:97/:119/:132,
  QuartzJobRegistrationScanning:56/:201, TextLayer18:63/:117/:195, and
  InheritedSuperclassResolution:
  **ERRATUM (§CR1 F4 + impl-review F1: the Quartz row above was
  FALSE)** — a class declared inside an anonymous body DOES flow to
  quartzJobEntrypoints under the marker (the anonymous check in
  computeTypeContaining precedes declared-type containment), through
  jobNameMatches' prefix-strip into an x.nonymous-class aliasing (the
  probe-verified arithmetic in §CR1 P12). §CR1 P12 landed the
  anonymous-owner decline after the typeName computation (k155, incl.
  the raw-marker hygiene arm); the row's other entries are unaffected.
  The remaining text is the round-1 disposition as it stood: audited
  by the round-1 reviewer and the per-item sweeps.
- **F7 (the k148 harness correction, now dispositioned)**: the GREEN_A
  commit's k148 reflection arm switched harnesses (quarkusRoot +
  analyze(QUARKUS, …, List.of()) → springRoot +
  analyzeWithDynamicFeatures(…, 17)) — the RED commit's harness could
  not produce dynamic facts (AnalysisGraph.empty() drives no provider
  facts in that seam), a latent fixture defect hidden by the RED run
  aborting at the generated-arms assertion first. The correction was
  legitimate and necessary; its omission from the GREEN_A commit
  message's sanctioned-edit list is corrected HERE. Companion nit
  receipted: the fixture path still reads `quarkus-k148-reflect` while
  analyzed as SPRING_BOOT (harmless — reflection is open-world and
  framework-independent; left untouched to keep the probe diff minimal).
- **F8**: k132's in-GREEN fixture correction was already documented
  (§F) — recorded for pattern history only.

Round 1's verdict: round-2-required (documentation-only). This appendix
+ the corrections above + the k149b cell constitute the fold; round 2
re-checks them.

## Post-implementation round 2 (2026-12-12, fresh subagent, verdict: IMPLEMENTATION-SOUND)

Narrow fold re-verification + fresh-eyes final sweep, all green: the
reviewer re-ran k149b to green under its own heavy-slot ticket, reproduced
the 1358/1/320 final counts from the on-disk surefire reports (88 XMLs, all
zero-failure, with the 320/335/1 lane arithmetic cross-checked against the
@Test census), verified the mv-B3 rewording, the §D disposition, the
site-table appendix, and the k148 harness disposition against the code,
and swept the complete 1b338df3..HEAD diff for leftovers and scope creep
(none; zero debug text; test diffs pure additions except the receipted
4-line pin edit).

Path note (finding 3, the last immutable-message erratum): EVIDENCE_246_A's
gate tuple `(1348+1+325)` mis-assigns the item's five new DEFAULT-lane
cells to the sootup position — the sootup lane is 320 at every point on
this branch (RED_A's own baseline receipt: 1343+1+320; zero sootup-tagged
classes touched; final reports 320). The correct tuple is 1348+1+320.
The reviewer's accepted residual risks are receipted as its findings 1, 4
(closed by the pre-push full run below), and the documented #243/seed
residuals (unchanged by design, boundary-ruled).

## §CR1 implementation-review round 2 — IMPLEMENTATION-SOUND (confidence ~93%)

The loop closed at round 2 (round 1 review at f1d8000d's parent, round 2 at
HEAD ea8a637e/68c5c8ee, each a FRESH subagent on the mandated model; the
reviewer's own heavy-slot run held the fold cells green). Production code
was verified round-1 at ~93% correct with zero behavioral defects; round 2
confirmed the six folds (two RESOLUTION errata, k150c, k156b, k153 arm,
disclosure) and swept the final diff clean of scope creep. Four
NIT/disposition items closed in THIS commit:

- **F6 pointer erratum**: the round-1 fold commit (f1d8000d) claimed the
  prose nits + the stale `typeInDeclaringScope` javadoc were "noted in the
  resolution appendix" — no such note existed. The appendix note is THIS
  entry; the stale javadoc ("yield `"unknown"`", pre-#246 wording) is now
  fixed in-code (comment-only, the behavioral conclusion unchanged), and
  the mojibake round 2 found in cdiProducerAnnotation's comment (`§ \s*;`
  — garbled `\s*;`) is repaired. Commit-message prose nits recorded for
  pattern history: 89f02ad6's subject carries a literal section-escape;
  the REFACTOR message wraps "namesakeEnclos/ingOwner" mid-word; the
  RED message spells "aInterleade" for the cell field `aInterleaved`.
- **F4 disclosure relocated into the resolution record** (the k7-erratum
  precedent — RESOLUTION-158.md:53 — records GREEN-time test corrections
  here, not only in commit messages): k150b's RED-time fixture had a
  BROKEN two-line import (the decline fired from the missing import, so
  the RED receipt's cause attribution was unfounded); k154's lookalike
  arm used a vacuous `demo.`-prefixed callee filter on a DEFAULT-PACKAGE
  fixture (the RED fired only via the control arm). Both were repaired
  in GREEN (89f02ad6/68c5c8ee) and the repaired cells carry in-fixture
  probe receipts.
- **a238f11b mislabel**: labeled `GREEN_246_CR1_P7` but is docs-only —
  docs commits are ordinary commits per AGENTS and the GREEN_ prefix
  belongs to code+tests. Erratum: read it as the docs-only P7 retraction
  commit; the actual GREEN_246_CR1 is 89f02ad6.
- **Process notes receipted**: the fold pair f1d8000d+68c5c8ee is one
  unit (the \u0040 escape repair made f1d8000d alone non-compiling);
  the round-2 spot-run overwrote `target/surefire-reports` with the
  three fold cells — the committed 1372/1/320 full-gate receipt is the
  pre-spot-run fold-state run (`gates-fold.log`); a full re-run rides
  the pre-push gates.

Round-1's review record (verdict round-2-required, six findings F1-F6,
production-correctness ~93%) and round-2's table live in the two subagent
transcripts; this appendix is the durable ledger.

## §CR2 — CodeRabbit round 2 on PR #247: the 6-thread disposition

Plan: PLAN-246 §CR2 (plan-review round 1 at 92% — 12 findings folded, the
F1 MAJOR (k143b's own stale filter) + the full set in commit 196723be).

- **Q1** (CR 4898901346, Major NPE) — the P9 interface gate's `innermostType
  (file, matcher.start()).kind()` NPE'd on IN-HEADER-LITERAL matches (the
  `@Note("@Inject H f;")` class-annotation shape: a match BEFORE any type
  body, innermostType null) killing `injectionPoints()` for the whole file.
  Fixed: null → decline (the truthful verdict — the §C in-literal class).
  **Vs-merge-base delta (fold F4)**: the shape MINTED at merge base (the
  containing-empty branch owners it to file.typeName) — post-Q1 it declines;
  RESOLUTION §C's in-literal row now covers the IN-BODY shape only. The
  containing-empty branch is defensive dead code at this site (fold F11).
  Cell k159 (RED by ERROR: the NPE; green post-fix with the REAL control
  member the CR fixture lacked).
- **Q2** (CR 4898901361) — the [\\w$] lookarounds missed Unicode identifier
  parts (Java's \\w is ASCII-only by default): éstatic-class return types
  false-tripped `static`. Fixed: BOTH lookarounds use
  `\\p{javaJavaIdentifierPart}`. **EMPIRICAL CORRECTION (k160 re-derived; impl-review round-1 finding 4
  CORRECTED the mechanism leg)**: the full-pipeline shape is UNREACHABLE
  today — the per-channel trace: METHOD's return-type charset and
  INJECT_FIELD's type/name groups ARE ASCII-\w-bound (a Unicode return
  type is never extracted — the mangled first draft's red was NO-FACT,
  not a boundary decline; the earlier leg claiming TYPE_DECLARATION is
  ASCII-bound is FALSE — its name groups are Unicode-aware ((?U) +
  \p{javaJavaIdentifierPart}) — and irrelevant: type names never reach
  hasModifier's inputs, typeAnnotationBlock returns only the pre-keyword
  prefix); for #243's widen-extraction record: the REAL gates are
  METHOD's return type and INJECT_FIELD's groups; k160 pinsk160 pins
  the boundary directly at the shared hasModifier seam over the receipted
  family (é, ¥, U+0301, U+00AD, U+200E + $) with true-modifier controls.
  U+0000 is javaIdentifierPart=true but unreachable (mask fills are spaces
  only) — a declared non-vector. Unicode-identifier EXTRACTION stays outside
  scope (#243 class).
- **Q3** (CR 4898901356) — the mixed-prefix REGEX's nested annotation-`+`
  was ambiguous (840ms-vs-9ms-at-800-annotations backtracking class, CR's
  probe; 146ms-vs-0.62ms in the plan-review probe). Fixed: de-nested — ONE
  annotation per outer repetition; language byte-identical over the
  44-shape probe. The ANNOTATED-LOOP-VARIABLE shape (`for (@Deprecated int
  i = 0; ...)` matches, both forms) is a declared PRE-EXISTING non-invariant
  with the #243 boundary link (fold F7 — never recorded as a no-match
  claim). Timing receipt by scratch probe, deleted after (the J29o
  precedent forbids wall-clock cells).
- **Q4+Q6** (CR 4898901362 + 4898906503) — the k143b namesake fixture moved
  to `other/` (mirroring P6: a same-package package-private `@interface
  Produces` shadowed SpacedProd143b's wildcard import, parasitizing the
  positive control per the reviewer's javac probe), and BOTH cells'
  demo.-prefixed assertion filters fixed in the same batch (k143:11906 —
  the CR-flagged vacuity; k143b plus the F12 message sweep). The
  namesake's own negative genuinely fires post-fix (verified by run).
- **Q5** (CR 4898901351) — the adapter now builds the scanner itself whenever
  the selected model is the BoundedFrameworkModel (the only path that would
  otherwise construct a PRIVATE scanner whose P10 records never reached the
  facts): SOURCE_ARCHIVE and the two-arg BINARY_ARCHIVE shape both gain the
  channel. Memory DOWN (shared replaces private); the isUnique blast radius
  provably safe (all four scanDiagnostics sub-producers gate on
  SOURCE_TREE/SPRING_BOOT BEFORE any scanner consult; plan-review F10).
  Cell k158 in the SourceArchiveAdapterTest harness (keys on note+line; the
  source path derives from the temp extraction root).

**Gate receipts**: RED by run: k159 (ERROR-NPE); the k160 FIRST DRAFT's red
  was NO-FACT (the ASCII-extraction un-reach — falsifying the RED commit's
  stated 'wrongly declines' expectation, recorded above); the re-derived
  cell pins the boundary directly and the regex probes false-tripped
  pre-fix;
GREEN by run (k158/k159/k160 + the Q3/Q4/Q6 regression batch:
k146/k146b/k151/k152/k153/k143/k143b — 9-of-9 + k158 standalone); full
gates post-implementation (adapter-test + java-lint, the lane receipts in
the EVIDENCE commit).

**§C residual row erratum (fold F8)**: the interleaved-annotation row is
STALE on the landed tree — the mixed-lead capture covers
`@Inject static @Qual H f;` (probe: `g1=[@Inject static @Qual ]`,
declined as static — correct); the row now applies only to shapes the
charset ordering still hides. The IN-LITERAL mint row stands (the in-body
literal still matches; the IN-HEADER literal is declined by Q1).

## §CR2 implementation-review round 1 — IMPLEMENTATION-SOUND (93%), dispositions

The fresh-subagent round (mandated model) re-ran BOTH gates itself from
scratch (adapter-test 1375/1/320 zero failures; java-lint PASS under the
digest-pinned Temurin 17.0.21.1, PMD/CPD 0 new), traced the full Q5 blast
radius (diagnostics + facts byte-identical on every shape; memory
down-or-equal on every path), re-probed Q3's de-nesting byte-identity over
26 shapes, per-channel-traced Q2's un-reach, and re-hunted the NPE/regex/
boundary classes clean. Its 2 MAJOR + 5 MINOR + 1 NIT dispositions:

- **F1 (MAJOR, Q5 RED-first breach — DEVIATION RECORDED)**: k158 was born
  in the GREEN commit and used the two-arg entry that REJECTS
  SOURCE_ARCHIVE (repaired in d10e1e28/8b83f2af). The pre-fix red was
  never observed by run at GREEN time. **Scratch RED-verify RE-RUN for
  this fold** (receipt: cr2-redverify.log, script deleted): against the
  pre-Q5 production tree (530a4e36 -- src/main, backup-restore cycle)
  the current cell reds with `declinedDeclarations: [] expected: <1> but
  was: <0>` (the private-scanner loss of the records — exactly the
  finding's shape), and green on restore (1/1, sootup lane). The
  deviation class (RED cells land WITH the GREEN rather than before) is
  recorded for the process ledger; the k160 re-derivation's RED history
  is the same class (its first draft's red was NO-FACT — the ASCII
  un-reach — which the re-derivation itself disclosed).
- **F2 (MAJOR, missing EVIDENCE/gates receipts)**: this section IS the
  EVIDENCE record — the reviewer's from-scratch gate runs (above) + the
  working session's per-item runs (the GREEN cell batches receipted in
  the commit bodies; k158's clean-green just now: 1/1 sootup lane) + the
  Q5 red-verify (F1). F9's per-item gate discipline was followed in the
  working session for the Q1-Q4+Q6 batch (9-of-9 + the migration suites)
  and Q5 (k158 standalone + full lanes); the per-lane full runs are the
  reviewer's receipts.
- **F3 (MINOR)**: the two stale comments LANDED in this fold commit —
  AdapterScanDiagnostics ("other modes read no scanner / dead-allocation"
  superseded — the scanner is ALIVE on Bounded-model archive runs) and
  ProviderFactNormalizer (null-scanner is now the non-Bounded custom
  model only).
- **F4 (MINOR, the k160 un-reach receipt's FALSE LEG — corrected)**:
  TYPE_DECLARATION's name groups are Unicode-aware ((?U) +
  \p{javaJavaIdentifierPart}); the real ASCII gates are METHOD's return
  type and INJECT_FIELD's groups. RESOLUTION §CR2 corrected (the
  per-channel trace); the tree javadoc fixed in this fold. For #243's
  widen-extraction work: re-widening TYPE_DECLARATION would re-widen an
  already-Unicode pattern and MISS the real gates.
- **F5 (MINOR)**: k158 tagged @Tag("sootup") + the EXTRACTION_LOCK its
  siblings take (AGENTS #206 — the archive analyze path builds a SootUp
  scene; the shared 6GB/parallelism-2 budget, not the default lane's).
- **F6 (MINOR, mojibake)**: the ONE tree instance (FactsTest:12418's
  U+061C bidi control in k160's javadoc) fixed; the \u00E5/\u00E9 family
  spelling aligned to \u00E9 (the cell probes \u00E9). The commit-message
  mojibake (c55d0875/7edfcbcf/2a8c7f1b's `\u061C` artifacts — a zsh
  heredoc escape-eating pattern, record-only: commit messages are
  immutable) is receipted as a follow-up to the GREEN_A mojibake class:
  STOP USING \u escapes in commit messages.
- **F7 (MINOR, RESOLUTION internal inconsistencies)**: corrected — the
  §CR2 RED receipts re-worded (k160's first-draft red was NO-FACT);
  the §C residual rows re-verified on the landed tree (the interleaved
  REACHABLE row now pins the mixed-lead capture — `@Inject static @Qual
  H f;` declines as static, correct; the row applies only to the charset
  ordering's hidden shapes) — the reader of §C no longer reads the false
  claim.
- **F8 (NIT)**: the stale 5-group comment above INJECT_FIELD replaced
  with the current 4-group layout note.
- **OBSERVATIONS (record-only)**: (9) the INJECT_FIELD lead's
  java.util.regex recursion depth is unchanged by Q3 (SOE on
  failing-tail annotation piles at ~1600-3200/default stacks,
  pre-existing, loud-fail — #243 with the seam family; Q3's latency fix
  reproduced: 9.27s → 3.9ms at n=3200); (10) the lint baseline
  drift-down (resolved: 1) is owner floor-raise material, not blocking.

## §CR3 implementation-review round 1 — 95% production-sound, round-2 test/docs folds

The reviewer's own gate tie re-reproduced 1421/1/321 zero failures +
lint PASS; the S3 atom byte-verified against the plan, probed over 23
shapes + the n=800 piles (its independent worst-case FAIL-pile
construction: 182-210ms bounded, no SOE; the first-draft atom's SOE
independently reproduced — the BLOCKER claim vindicated); the S2 arms
trace-identical to the isLocalType predicate; S1's isClassicMain call
site verified side-effect-free (no javac-authority consult in the anon
branch). The commit-ledger repair verified tree-preserving (all four
reword-rebases tree-hash-identical).

Folds (this commit + its docs entries):
- **F1 MAJOR**: the k162 WILDCARD twin — the R1-F4 production change
  was reversion-blind (all existing wildcard cells lack anonymous
  bodies; the k162 twin's single-type import made the arm inert).
  The twin (namespaceWildcard163, its own scan) is now the only cell
  that reds on a topLevelProduces-filter revert.
- **F2**: k161's dead conjunct (string-literal test) — replaced with
  a live callee predicate.
- **F3/F4/F5 (ledger errata, immutable messages recorded here)**:
  27c9efe1's "Fixture repair" bullet omits the zero-depth-twin
  rework that made the k154-discipline assertion non-vacuous
  (@interface RealDepth → @interface Produces, @ApplicationScoped
  dropped); e7b1f7a7's RED narrative overclaimed (the twins never
  executed at RED — JUnit stops at the first assert — and the
  package-decl fixture state made two of the three claims vacuous);
  16a7400a/e7b1f7a7's subjects carry literal \u00a7 escapes (the
  heredoc class again — messages immutable, recorded).
- **F6 (receipt clarification)**: the n=800 FAIL-pile numbers are
  pile-shape-dependent; the load-bearing claims (VALID 0-4ms, no
  SOE, first-draft SOE) all reproduce.
- **Out-of-scope re-hunts (#243, boundary-ruled)**: INITIALIZER_FIELD
  carries the pre-S3 atom (braced initializer fields escape
  capture); the S3 residual set re-opens the static-shed via
  {"a;b"}-in-brace with a later @Inject; braced reflection
  arguments decline (safe direction, audit candidate).

### Round-2 errata (the F2 landed-claim)

The round-1 F2 fold was recorded as landed but absent from the tree
(a failed anchor in the first fold script aborted the write before
the k161 hunk reached disk). Caught by round-2 (`git log -S` empty;
k161 byte-identical between 27c9efe1 and HEAD). Landed now, re-
verified by run (k161/k162/k163 3/3 green). The F1 twin pin is
revert-probe-PROVEN this round; the dead-conjunct sweep found exactly
the one k161 instance; PMD/CPD blind to the twin; the on-disk FactsTest
surefire XMLs were degraded by round-2 single-cell runs (receipt still
recomputable: 1027 non-FactsTest + 394 @Test = 1421).

## §CR4 — CodeRabbit round 4 (review 6317193531): U1 + U2 implemented and reviewed

Round 4 = 2 inline threads + the Linked-Issues pre-merge check. Plan
(PLAN-246 §CR4 + R4-F1..F10 folds, PLAN-SOUND 92%) → RED 16b02fe6 →
GREEN 3da52bd1 → impl-review round 1 verdict **IMPLEMENTATION-SOUND 92%**
(fresh mandated-model subagent; atom re-probed on the production
pattern; span-reintroduction attacks failed; U1 traced on all four k164
arms; ledger + receipts re-verified from the gate logs).

### What landed
- **U1 (4901957378)**: stringShadowedAtDeclarationSite gains the
  anonymous-scope filter (innermost containing range via
  anonymousTypeContaining — R4-F1's nested-anon discriminator
  load-bearing; own-body shadows in both orders — R4-F2's tripwire
  arm). Cell k164 (four arms), RED receipt: zero records for the
  CR sibling shape.
- **U2 (4901957379)**: the INJECT_FIELD arg atom — paren-free
  interiors outside bounded groups, PLUS one nesting level each of
  parens/braces interleaved. Cell k165 (repro, scalar twin, plain
  control, static control) + five-way P2-family + escaped-quote
  re-verify. n=800 receipts on the FINAL atom: valid 3ms / braced 1ms /
  nested-paren pile 4ms / failing tails 3ms / empty-brace-method 5ms
  800/800 — no SOE, linear shape kept.
- **PMD-forced placement** (documented per AGENTS): the complexity
  ceiling (cyclomatic 15 / cognitive 21>20 after the inline filter)
  forced the behavior-identical extractions
  anonymousScopeExcludesCandidate + stringCandidateShadows.

### The gate-caught correction (the round's honest headline)
The plan-review round judged nested-paren args a SAFE args-skip
residual (R4-F6/F8 wording). The FIRST GREEN draft implemented exactly
that — and the full gate run **caught it**: `escapedQuoteInRendered
ValueKeepsMirrorParity` ERRORED (gates-cr4.log:5354/5373, 1433/0/1,
NoSuchElement — no injection point for the field), because
args-skip leaves the unparseable annotation's `(` blocking the type
position with NO restart behind a LAST-place nested-arg annotation —
whole-field VANISH, not annotation-bare mint. The reviewer's F8 probe
receipt ("drops @X exactly") was miscalibrated; the plan's residual
wording was FALSIFIED by the round's own gate. The landed fix admits
one nesting level (the S3 one-brace-level decision mirrored), probe-
verified byte-identical restoration. **Erratum for PLAN-246 §CR4's
"args-skip safe direction" sentence — recorded here, the plan text
stands as history.**

### Impl-review round-1 folds (this commit)
- **F1 MAJOR: the corrected vanish boundary** (was understated as
  "LAST before the type"): the field VANISHES whenever EVERY injection
  annotation precedes the FIRST unparseable one (probed counter-
  example: `@Inject @Resource(name = "a)b") @Bar(1) H f;` — the OLD
  atom minted, the new one vanishes mid-sequence); bare-mint recovery
  needs an injection annotation at-or-after the LAST unparseable one.
  Same unqualified caveat for 2-deep nesting and brace-in-paren (both
  probed NO-MATCH). New residual registered: `)` inside a NESTED arg
  string — NO accidental recovery (probed; cancels the reviewer's
  on-paper guess). The State.java comment carries the corrected
  wording; any FIX is #243 scope.
- **F2 MAJOR**: this section is the required plan erratum + residual
  boundary fold.
- **F3 MINOR**: k165 gains the in-family nested-args arm
  (@Foo(role = @Role("x")) @Inject H165 nestedField mints) — green by
  run; the escaped-quote cell stays as the cross-family pin.
- **F4 NIT**: "ONE bounded paren group" → "one NESTING LEVEL" (the *
  repetition admits any count of one-level groups — probed
  @B(a = @C(1), b = @D(2)) matches).
- **F5 NIT**: the PMD-splice javadoc indent artifacts repaired.

### U3 (Linked-Issues pre-merge check) — owner-facing, recorded
The #246 item-C letter (final decline, all frameworks) is superseded
by the §CR1-P8 disposition (RESOLUTION-246 §C erratum :230-237 —
final declines QUARKUS-only; Spring final instance fields keep their
facts; k152 pins it; javac-probed Spring CAN reflectively inject
non-static final fields). Path (2) of the check taken: PR-description
citation + an owner-amendment request posted on #246. No code change.

### Out-of-scope re-hunts (boundary rule: "Findings outside THIS
issue's A-F checklist are #243/seed scope — reply with the issue link,
never fix in-PR.")
- INITIALIZER_FIELD: its arg interior cannot span a method body (no
  brace group) and already parses nested args via backtracking —
  correctly untouched; its thinner nested-args test coverage is a
  #243 note.
- Reflection-layer `[^;{}]*$` patterns are $-anchored single-
  expression scans — the span class cannot apply.
- The corrected residual set of THIS round (vanish-class unparseable
  args) lives with the #243 link.

## §CR5 — CodeRabbit round 5 (thread 4902920333): the string-aware scanner + the bounded possessive repeat

Round 5 = one thread, two findings: the MAJOR StackOverflowError (the
repeated paren arm; CR's Corretto 17.0.21.1 -Xss1m probe: 400 '()' pairs
clean, 800 SOE) and the Minor vanish (@Inject @Named("a)b") H f; — the
round-4 #243 wave-off rejected per the AGENTS visibility rule; the
rejection was RIGHT). Plan PLAN-246 §CR5 + folds R5-F1..F8; impl-review
round-1 verdict **IMPLEMENTATION-SOUND ~91%, round-2-light** (docs+cell
folds, zero production change; all claims re-probed under the PINNED
Temurin 17.0.21.1 at -Xss1m — the host default JDK 27 does NOT
reproduce JDK 17 Loop/GroupHead SOE: receipts are 17-pinned).

### What landed (RED 305df7bd -> GREEN 91a3debc)
- fieldInjectionPoints matches the LITERAL-MASKED structural source
  (FileExtracts.literalMaskedSource — the extractInitializerFields
  precedent; the masker is length/offset-preserving, contents blanked
  to spaces, delimiters KEPT) and slices ALL FOUR groups from the RAW
  source at matcher.start(n)/end(n) — downstream byte-identical.
- The INJECT_FIELD atom: args alternation
  (?:\([^;{}()]*+(?:(?:\([^;{}()]*+\)|\{[^;{}]*+\})[^;{}()]*+){0,63}+\)?
  and lead {1,127} — BOUNDED, args-arm POSSESSIVE (the lead is NOT
  possessive, correctly: its modifier/annotation interleave has real
  ambiguity — the GREEN message's "BOTH ... possessive" wording is an
  ERRATUM, recorded here; messages immutable). Possessivity ≡ greedy
  at every rep count (the marked classes exclude exactly their
  follow-set tokens — probed identical on a 30-shape battery + at-cap
  63 parity).
- Closed false-DEFINITE classes: the in-body in-literal mint (a field
  declaration spelled inside a method-body string literal — k166's
  ghost arm; RED-by-run reproduced in the RED worktree: the
  fabricated fact minted) and the initializer-tail ghost (fold F4).
- k167 sized honestly: pairs 800 (between CI's 1m raw boundary ~800
  and the sibling METHOD detonation; the 4000-pair SOE RED receipt
  stands in 305df7bd, 1042s Pattern Loop/GroupHead by run; ~17min raw
  pipeline churn receipt retained as the sibling evidence).

### Erratum superseding §CR4's residual register (the reviewer's F1)
The §CR4 vanish-condition wording (")' inside scalar strings ...
field-vanish when the unparseable annotation is LAST") is SUPERSEDED:
the masked match fixes every literal-content shape — a ')' or ';' or
'()' INSIDE any quoted argument is inert (k166's arms pin the scalar,
brace-interior, nested-annotation, and scalar-';' recoveries). The
surviving residuals: >127 annotations on one field ({1,127}) and >63
nested one-level groups in one arg ({0,63}) — ORDERING-DEPENDENT
(impl-review round-1 F3): inject-FIRST orderings fail closed; an
injection annotation at-or-after the last unparseable one still mints
via mid-pile restart (truncated qualifier lead; L167's 128-annot
inject-LAST arm pins the mint; the injection-spelled-inner edge in a
>63 nested pile can fabricate — named). The masker's text-block
divergence (a `\""` before the closer) flips post-block fields
mint->vanish (R5-F6, masker-level fix #243). The 1026s pre-possessive
churn receipt: direction verified by the bound+possessive final form
(0ms by isolated probe on the exact B167 shape could NOT reproduce
the churn — recorded as unverified-not-falsified, pipeline-context;
the final form is deterministic-slow-free by construction and by all
isolated probes).

### Sibling findings, #243-filed (boundary rule: "Findings outside
THIS issue's A-F checklist are #243/seed scope — reply with the issue
link, never fix in-PR." — https://github.com/project-lightpath/
java-analysis-adapter/issues/243)
- extractMethods' METHOD pattern over the item-F declarationMaskedSource:
  super-cubic on masked-arg runs (116ms@200 / 893ms@400 / 10.4s@900 /
  ~17min@4000) AND SOEs at 800 annotations on an annotated method
  (impl-review round-1 cold probe).
- extractConstructors (TextLayer11:29): SOE at 850 adjacent annotations
  on a real constructor.
- FrameworkInjectionScanning:363's constructor pattern: SOE at the same
  shape on declarationMaskedSource.
- FrameworkMainMethodScanning:407 matches `import static x.String;` on
  RAW file.source() — a text block can forge the shadow (fail-closed).
- Probed SAFE at the same sizes: INITIALIZER_FIELD (3ms@2000),
  ReflectionLayer02 FIELD_START, ReflectionLayer03 SHARED/BASIC_FOR.

### Receipts
Gates by run on the GREEN tree: adapter-test 1540/0/0 (+1 skip; the
arithmetic: 1538 + k166 + k167), java-lint PASS (PMD 0 new, 2
resolved). -Xss1m pinned-17 probes on the final atom: masked-pairs-800
0ms, 850-annot bounded fail-closed 89-110ms, separate-fields 3-4ms,
64-nested ~0ms, empty-brace-method-800 6ms — no SOE anywhere. The
fold cells (k166 +3 arms, k167 +L167 arm) green by run. The escaped-
`)` scalar row (@Named("a\)b")) stays a PROBE receipt — `\)` is not
a legal Java string escape, so no compiling fixture can carry it.
