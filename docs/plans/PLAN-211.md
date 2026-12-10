# PLAN-211 — Javac-authority extraction, slice 5: TextLayer core endgame

Issue: project-lightpath/java-analysis-adapter#211. Parent umbrella: #197
(slices 1-2 landed: PR #200 qualifier seam, PR #208 values seam; slice 3
=#209 values completion, slice 4 =#210 matching-side authority, both IN
FLIGHT in parallel sessions).

## 0. Sequencing gate (binding)

This slice lands LAST. Implementation does not start until the #209 and
#210 PRs are MERGED; the branch is then rebased onto post-slice-3/4 main
and the plan's audit table and spike conclusions are re-verified against
the updated tree (§11 integration protocol). The preflight, spikes, and
this plan were produced on post-slice-2 main @ 512a3c91.

## 1. Scoping decision

**This PR makes javac the primary authority on the classic-main shape
gate and the advisory lane's type answers, converts every other
textual member-shape residual in the #197 inventory into a measured,
documented residual with its defect class and fail-closed
alternative, and recovers advisory answers the textual walk silently
misses.** It also runs the post-slice-3/4 deletion audit: textual
arms stranded dead by slices 3-4 are deleted behavior-identically.

Scope re-derivation (review round 2, finding 1 — probe-measured): on
the in-file-set corpus the classic ladder and the javac index AGREE
everywhere both speak (S2's zero-failure suite; the round-2 probe
falsified the multi-level-shadow wrong-emission premise — the
ladder's inherited-type walk is a transitive BFS with no depth
escape, §9-S4). The classic-gate flip is therefore javac-primary and
PROTECTIVE (it makes the index the authority and closes the
unmeasured out-of-file-set superclass escape, §7 cell 2), not a
wrong-fact retire on the current corpus; the fact-deciding surface
this slice REPAIRS is the advisory lane (silent textual-key misses
become javac-answered, §3.3). The wrong-answer inventory lives in
the documented residuals (§5), each with its defect class and
fail-closed alternative — which is what the issue's AC-1 demands.

Tree-reality correction (measured, exploration verified at 512a3c91):
the issue text names TextLayer01/02/03 as the extraction core, but in
the tree those three classes are almost entirely structural/positional
helpers; the extraction entry points live in TextLayer08 (types), 11
(constructors), 13 (methods), 15 (anonymous/initializer), 16/18
(containing type/method), 19/20 (parameters), memoized through
`SourceMetadataScannerFileExtracts`; `parameterType` is TextLayer02,
`parseAnnotation` is TextLayer08, `stripComments`/`maskStringLiterals`
are TextLayer05 delegates to `JavaSourceText`. The flip therefore
targets ANSWERS (fact-deciding shape/name questions), not the lexical
utility layer, and not the discovery pipeline (§5-R5).

Out of scope (unchanged): slices 1-4 surfaces (qualifier/values seams,
route values, injection shapes, bounded-model matching disjuncts,
`JavacAnnotationAccess` fallbacks) — coordinated boundaries in §11.

## 2. Current-semantics audit (the AC-1 table, verified at 512a3c91)

Every declaration/member/signature question in the #197 inventory, its
authority today, and this slice's disposition:

| # | Question | Today | Slice-5 disposition |
|---|---|---|---|
| A1 | Classic-main shape (`public static void main(String[])`) | `FrameworkMainMethodScanning.isClassicMain` decides textually (the #186 String-shadow ladder, PR #189); javac launch arm only sees rejects | **FLIP (§3.1)**: correlated member's canonical shape decides; ladder = decline/flag-off fallback |
| A2 | Classic-main candidate existence | textual `methods()` discovery, no javac existence check | **FLIP (§3.2)**: owner-conditioned `member_absent` decline, protective |
| A3 | Launch-main shape (JEP 512) | javac (`JavacLaunchProtocol`), silent decline | unchanged |
| A4 | Proxy/producer JVM + comma-canonical descriptors | correlated member first; textual ladder on correlation decline (pinned) | **documented residual R1** (§5) |
| A5 | Producer bean type | correlated canonical return first; textual `resolveReferenceType` on decline | **documented residual R1** |
| A6 | Producer-signature / proxy-metadata descriptor matching | descriptor match on A4 values | **documented residual R1** (§5; wrong-row attribution is the constructible harm — §5-R1's corrected defect class, round 1 finding 3) |
| A7 | Reflection parameter-type match | shape-PRIMARY ladder with textual vacuum-fill (slice 4, PLAN-210 §3.1/§3.2 — re-derived §11) | slice-4 surface — landed, no conflict (boundary PASS, §11) |
| A8 | Advisory type-name / nested-chain answers | textual walk keys (`AdvisoryTypeLookup.resolve` over `SourceFile.typeName()`, `JvmDeclarationChains.declaresDirectChain`) | **FLIP (§3.3)**: javac-first lookup/verification via `AdvisoryJavacIndex` when healthy |
| A9 | Advisory member shapes | javac (`AdvisoryJavacMemberLookup`, test-only today) | unchanged; gains a production consumer only if §3.3 wiring needs it |
| A10 | Type binary names | `JvmBinaryNames`: index rule 1 first, file-set chains, guarded abstentions | **documented residual R2** (§5) |
| A11 | Overload attribution | `JavacOverloadBijection` fails closed to textual on group conflicts (pinned) | **documented residual R1** |
| A12 | Member/parameter discovery (candidates) | textual extraction pipeline | **documented residual R5** (discovery, not answer) |

## 3. Design (RED targets)

### 3.1 Classic-main javac-first shape authority (spike-measured, §9-S2)

In `FrameworkMainMethodScanning.mainMethods`, after the shared
name+void gates and the `declaringType` computation, when
`JavacSourceSymbolIndex.enabled()`: correlate the candidate through
`JavacMemberCorrelation.of(scanner).correlatedMethod(file,
scanner.ownerTypeFor(file, method), method)` (the shared #77 owner
normalization).

- **Release-faithfulness precondition (GREEN_211_02, the coverage-lane
  lesson)**: the gate requires the index to have compiled at the
  estate's `javaRelease` (no `release_clamped` diagnostic). Under a
  runtime below the estate release the index clamps, the estate's
  newer-syntax units (compact source files) poison sibling name
  resolution, and the correlated shape is not provable at the estate's
  language level — the ladder decides (a degraded index degrades to
  today's behavior, never to fact loss). Found by `make
  adapter-coverage` (pinned Temurin 17, release-25 estate, j28g);
  the §11.1 S2 re-run covered `adapter-test` (ambient JDK 25) only —
  the lane-JDK difference was the missed variable, now cell 10's pin.
- **Member correlates** → the member's canonical shape decides classic
  eligibility: `publicMember() && staticMember() &&
  parameterTypes().equals(List.of("java.lang.String[]"))` (canonical
  array spelling per `MemberTypeShapes.canonicalType`,
  `java.lang.String[]`). Classic → emit the UNCHANGED `classicMain`
  record (evidence spelling, mechanism, and fact ID byte-identical —
  javac decides the GATE only); non-classic → fall through to the
  launch arm exactly as a textual-ladder rejection does today.
- **`member_absent` abstention** → decline the candidate (§3.2).
- **Any other abstention or empty correlation** (flag-off, index
  absent, build-failed-silenced, `multi_type_file`,
  `comment_corrupted_parameters`, `error_type_member`, overload-group
  conflicts) → the existing textual ladder, unchanged (the slice-1-R4
  no-opinion class; spike-measured behavior-preserving).

The #186 String-shadow ladder (`resolvesToJavaLangString` and its
helpers) is NOT deleted: it remains the authority for every
decline/flag-off path. Measured boundary (review round 2, finding 1):
the ladder's `inheritedMemberTypeCandidates` walk is a TRANSITIVE BFS
with a visited set and no depth limit
(`SourceMetadataScannerTextLayer21.java:156-190`), so in-file-set
multi-level inherited shadows ALREADY decline (§9-S4 probes P1/P1b/
Q1: zero classic facts today; Q2's unresolvable-superclass emission
is javac-correct). What changes with the flip is that on correlated
candidates the ladder's remaining escape axis — a superclass OUTSIDE
the selected file set (dependency classpath) declaring a member
`String` the textual walk cannot see — stops producing a wrong
classic-main emission when the index resolves the true canonical
parameter vector; that shape is cell 2's RED target, with an explicit
degradation path if it is not constructible at business level.

Varargs policy (review round 6, finding 2 — probe-verified in-tree):
the canonical shape gate `parameterTypes().equals(List.of(
"java.lang.String[]"))` and the textual ladder AGREE on the varargs
spelling `main(String... args)`: the textual parameter parser folds
`...` to `[]` (`SourceMetadataScannerTextLayer19.java:193-196`, so
`commandLineRunnerParameters` accepts it and
`resolvesToJavaLangString` sees `String[]`), and javac models the
varargs parameter as an ArrayTypeMirror that
`MemberTypeShapes.canonicalType` erases to `java.lang.String[]`. The
flip is therefore invisible on the shape; cell 1's RED set pins it
empirically (a varargs fixture asserted byte-identical across both
flag states) rather than by inspection.


### 3.2 `member_absent` candidate decline — owner-conditioned, protective (review round 1, findings 1-2)

`correlatedWithIndex` returns `member_absent` whenever the
name+kind+arity group is empty — INCLUDING owner-key misses (the owner
never resolved in the index; there is no owner-resolution check before
the empty-group return). A blind decline there would silently drop
legitimate mains on any owner-spelling divergence between the textual
dialect and the index (e.g. an escape-spelled package directive
defeats the textual `packageName` read but not javac — the §7 cell-6
fixture class). The decline is therefore CONDITIONED on the launch
arm's owner discipline (`JavacLaunchProtocol.java:80-89`): the owner
key must resolve to exactly one index type AND that type must be
declared in the candidate's own file. Owner miss/ambiguity → the
textual ladder (javac has no provable opinion about THIS declaration);
owner resolved in-file + empty group → the textual candidate is a
false attribution and is declined, following the launch-arm precedent
(no fact, no diagnostic — R4; the `withSilencedEvidence` guard already
protects build-failed indexes). Review round 6, finding 1: the decline
is further conditioned on NAME-LEVEL absence — the owner's index
member list for the name `main` (unfiltered by kind or arity,
`index.members(ownerType, "main")`) must be empty. The correlation
group's kind+arity filter can surface `member_absent` for a member
that EXISTS with a different recorded arity or kind (an error member
whose recorded arity diverges from the textual count is excluded at
the group stage), and for that shape the "false attribution"
derivation does not hold — it keeps the textual ladder exactly as
any other abstention does.

Measured boundary (review round 1, finding 1): this flip is
PROTECTIVE on the current corpus — no known wrong emission rides
`member_absent` today. The local-class shape does NOT reach it: a file
with a local class has ≥2 indexed types (the index's TreePathScanner
records local and anonymous ClassTrees), so `multi_type_file`
abstains and the ladder decides; and today's local-class classic main
is attributed to the ordinal spelling `pkg.Outer$NLocal`
(`TextLayer16`), not the enclosing top-level type — whether that
emission is wrong is unproven, recorded as R3a, unchanged by this
slice. The wrong-emission RETIRE cell of this slice is §3.1's shape
authority (cell 2), not this decline.

### 3.3 Advisory lane: javac-first type answers (design, cells measured at RED)

`AdvisoryTypeLookup.resolve` keeps the walk as the sole source of SITE
truth (governing root, display path, scope label,
admission-to-default-facts — walk-structural, no javac equivalent) but
takes the NAME answers from javac when the advisory index
(`AdvisoryJavacIndex`, built over the same walked files) is healthy:

- **Lookup:** exact `byCanonical`/`byBinary` hit answers the query
  before the textual walked-key lookup; a textual-key MISS with a
  javac hit becomes a resolved answer (recovery — e.g. an
  escape-spelled package directive defeats the textual
  `SourceFile.typeName()` key but not javac). Sites join through the
  walk's `filesByIdentity` (real-path keyed). Join-miss fallback
  (round 6, finding 5: the lookup walk and the index's build walk are
  two constructions; a file added/removed between them yields an index
  hit with no lookup-walk site): an index declaration with no walk
  site contributes NO site and does not by itself answer the query —
  the answer falls back to the textual verdict for that declaration
  (a javac name answer never fabricates a site).
- **Nested chains:** when the index is healthy, the nested-spelling
  verification uses the index's type nesting; the EXISTING
  `nestedTypeUnverified` flag carries the index verdict in BOTH
  directions (round 6, finding 4a: an index-confirmed chain CLEARS a
  textual unverified flag; an index-refuted chain SETS it — the flag
  is the verdict channel, never a fabricated confirmation). A nested
  spelling resolved by the index as a WHOLE (e.g. byBinary
  `demo.Outer$Inner`) decomposes into the existing record shape via
  the same QueryShape semantics (finding 4b: `typeName` = the
  top-level, `nestedTypeName` = the `$`-normalized remainder). PER-ANSWER FALLBACK (review round 2,
  finding 2): the index flips the flag only when it POSITIVELY
  resolves the query's top-level type (canonical/binary hit) and the
  nested spelling then misses — a top-level MISS keeps the textual
  verdict, so partially-degraded indexes (the advisory index's
  degradation codes — `advisory_group_failed`, `missing_classpath`,
  `advisory_group_cap`, `duplicate_binary_name` — are degradations,
  not failures, `AdvisoryJavacIndex.java:145-165`) degrade to today's
  behavior, never to extra abstention. Index unhealthy/absent → the
  textual chain check, unchanged.
- **Index unhealthy/absent** → today's textual behavior byte-identical
  (the golden).
- The advisory section stays investigation-only: the fact set and
  `scan.diagnostics()` stay byte-identical with and without
  `--advisory` (existing pin); only the section's query answers
  change on the divergent/miss fixtures.

### 3.4 Byte-stable fact IDs (the #41 precedent applied)

No fact ID changes in this slice, by construction and by measurement:

- The classic-main flip decides a GATE only; emitted facts keep the
  `classicMain` record verbatim (evidence, mechanism, ID). Full-suite
  green under the crude flip (§9-S2) is the empirical proof.
- Producer `candidateId` (`file.typeName() + "#" + method.name() +
  "(" + raw textual parameter text + ")"`, `FrameworkBeanScanning`)
  and proxy target identities stay derived from the textual dialect:
  IDs are STABILITY anchors, not authority answers (the #41
  dedicated-namespace rationale: legacy IDs never compete with new
  spellings). Documented; no new ID namespace is needed because no
  fact's identity spelling changes.
- A RED cell pins ID stability explicitly on the new fixtures
  (§7 cell 8): facts emitted in BOTH flag runs keep byte-identical IDs;
  cell 2's declined fact is absent flag-on, never re-spelled.

### 3.5 Post-slice-3/4 deletion audit (§11 protocol)

At rebase time: enumerate textual arms whose consumers slices 3-4
removed. **AUDITED at aa0210b3 (REVIEW_211_plan_05, reference counts
measured over src/main + src/test, re-verified by the implementation
session with git grep):**

- **DELETABLE (zero references anywhere, one REFACTOR-class commit,
  `safe_delete`-verified):**
  1. `SourceMetadataScannerState.ConstructorInfo`
     (`SourceMetadataScannerState.java:534`) — orphaned exactly as the
     plan predicted; `FrameworkInjectionScanning` uses its own private
     record (`FrameworkInjectionScanning.java:284`).
  2. `JavacFrameworkAnnotationValues.mediaValues` (`:157`) — zero
     callers; superseded by the #202/#209 outcome seam
     (`FrameworkRouteValues` calls `scanner.mediaValues` textual
     fallbacks and `valuesOutcome`, never this wrapper).
  3. `JavacFrameworkAnnotationValues.pathValues` (`:168`) — zero
     callers; route callers use `pathValuesOutcome`
     (`FrameworkRouteValues.java:71`).
  4. `JavacFrameworkAnnotationValues.values` (`:74`) — sole caller is
     the dead `mediaValues` wrapper; transitively dead, deleted
     together with #2.
  5. Unused import blocks: `FrameworkRouteScanning` (16 imports;
     partly slice-3-stranded — the `Pattern`/`Optional`-using arms
     moved to `FrameworkRouteValues` — partly a pre-existing copied
     header, verified UNCHANGED between 512a3c91 and aa0210b3 by the
     real diff), `BoundedFrameworkModelTypeMatching` (10, pre-existing
     copied header), `FrameworkInjectionScanning` (9, pre-existing).
     Zero body references today; behavior-identical removal, with the
     provenance stated honestly in the commit message.
- **NOT deletable (verified LIVE — the R1/R5 residuals):** every route
  textual re-guess fallback (`scanner.pathValues`, `scanner.values`,
  `scanner.mediaValues`, `scanner.mappingPaths`, … consumed at
  `FrameworkRouteValues.java:75-190`), the pre-#210 textual replicas
  (`textualErasedRaw`, `textualInjectionTypesMatch`,
  `identityDivergent` — load-bearing divergence predicates in
  `BoundedFrameworkModelTypeSupport`), the
  `JavacAnnotationAccess.methodDescriptor` textual fallback arms
  (slice 4 did not take them), and the test-referenced
  `JavacAnnotationAccess` members (`repairedParameterType`, `member`,
  `enabled` — zero production but nonzero test references; the plan
  sanctions deleting zero-reference code only).

Slice 4's own `indexContract` disjunct removal left no stranded
helpers (`contractShapes` is consumed by the replacement shape arm at
`BoundedFrameworkModelTypeMatching.java:143`). The "mostly deletion"
expectation from the issue is realized HERE, conditionally on what
slices 3-4 actually remove; this plan sanctions deleting dead code
only, never live behavior.

## 4. Pin disposition (sanctioned test edits, enumerated)

Expected set from the spike measurements: **ZERO existing-test edits**
for §3.1/§3.2 (full suite green under the crude flip, §9-S2). For
§3.3, the recovery cells change advisory-section answers on fixtures
that do not exist yet (new fixtures); existing advisory pins
(`AdvisoryTypeLookupTest`, `ManualAnalysisAdvisoryTest`) run against
fixtures where textual and javac agree or the index is absent, and
stay green (measured at RED; any failure outside the new cells is a
dispositioned deviation documented in the commit message). Zero edits
to existing tests are planned; any RED-run surprise gets the PLAN-197
§6 treatment (enumerated expectation, deviation documented).

MEASURED DEVIATION (GREEN full-suite run, sanctioned here): exactly
ONE existing pin fails under §3.3 — `AdvisoryTypeLookupTest` A10
`secondaryTopLevelTypeIsInvisible`: the walk's first-type-only
envelope key made a SECONDARY top-level type (`class Second` in
`First.java`) invisible to `resolve("demo.Second")`; the §3.3 recovery
resolves it from the index (typeName `demo.Second`, site `First.java`)
— the javac-true answer and exactly the umbrella-AC direction for the
investigation-only advisory lane (the default fact set and
`scan.diagnostics()` are untouched by §3.3). The round-7 fixture sweep
missed this shape (it checked escape-spelled directives, not
secondary-type envelope keys). SANCTIONED EDIT: A10's second assertion
updates to expect the recovered answer, with the javadoc noting the
#211 supersession; the first assertion (`demo.First` resolves) is
unchanged. This is the only deviation in the 1246-test run.

## 5. Documented residuals (defect class + fail-closed alternative)

- **R1 — descriptor/producer-type ladders keep textual on correlation
  declines** (`BoundedFrameworkModelCandidateMetadata
  .methodDescriptor/producerDescriptor` textual ladders,
  `JavacAnnotationAccess.methodDescriptor` per-parameter/textual arms,
  `FrameworkBeanScanning` producer type, `JavacOverloadBijection`
  fail-closed-to-textual). Measured (§9-S1): crudely fail-closing
  these ladders breaks 12 pins across 5 test classes, INCLUDING the
  #62 abstention-evidence pins — the keep-textual completions are
  pinned, deliberate behavior ("fail closed to textual" IS the
  fail-closed alternative to wrong canonical attribution: the
  bijection would derange vectors, `typeVariableParameters
  FailClosedInTheBijection` and `commentCorruptedOverloadStaysTextual
  WhileCleanSiblingUpgrades` pin exactly this). Defect class
  (corrected, review round 1, finding 3): (i) non-canonical display
  spelling on UNPROMOTED features (TS6/TS9 spelling-drift class);
  (ii) WRONG-ROW ATTRIBUTION on the metadata-matching consumers —
  the "two methods cannot share a descriptor" argument holds only
  for TRUE descriptors: a wrong TEXTUAL rendering of method M can
  equal the true descriptor of a same-name sibling N (constructible:
  `produce(String s)` under a doubly-inherited shadow the
  `resolveReferenceType` tail arms render as `java.lang.String`, next
  to `produce(java.lang.String s)` — both render
  `(Ljava/lang/String;)…`, and the shadowed candidate matches the
  java.lang row via `producerSignatureMatches`). The collision needs
  the FLPATH-5124 unfollowed-shadow shape on a same-name producer
  overload pair plus a matching user-supplied row (rows are
  user-supplied JSON, not javac-derived — the earlier "javac-derived"
  premise is retracted). Fail-closed alternative measured to lose
  correct facts and break the pins (S1) — declined deliberately; the
  targeted cure (cap exact-selection certainty at UNRESOLVED when the
  selection rested on a textual-on-decline descriptor match) LANDED
  in this slice at the owner's direction (the D14-2 owner round,
  §14: red-first as RED_211_05/GREEN_211_05, both exact arms gated,
  flag-off goldens unchanged).
- **R2 — `JvmBinaryNames` textual-dialect rendering** stays: rule 1
  is already index-first (`TypeInfo.binaryName()`), rules 2-3 abstain
  when unproven and never fall through to a weaker rule, and rule 4
  keeps the guarded JLS-default rendering (`binary == canonical`
  unless a `$` precedes the last dot) — the documented residual.
  Defect class: binary-name rendering when the
  index and file-set chains both abstain (guarded `$` spellings);
  fail-closed alternative: empty descriptor (loses the fact) —
  declined; the guard IS the abstention.
- **R3 — classic-arm ladder residuals on decline paths**: when the
  correlation declines, the #186 ladder (with its FLPATH-5124
  residual family) still decides. Defect class (re-worded, review
  round 3, finding 2 — the S4-falsified in-file-set multi-level
  qualifier is withdrawn): the ONE surviving escape is the
  out-of-file-set superclass — a dependency-classpath supertype
  declaring a member `String` the purely-textual transitive BFS
  (`TextLayer21.java:155-171`) cannot see — the same axis cell 2
  targets; on correlation-decline paths (comment-corrupted,
  multi-type files) that escape stays UNPROBED and is recorded as
  RED-time probe material, not as a measured wrong emission.
  Fail-closed alternative: decline the candidate (fact loss on
  shapes javac cannot attribute); declined — the ladder is
  javac-probed on its followed set, the unfollowed set is the
  documented FLPATH-5124 policy work.
- **R3a — local-class classic mains keep today's attribution**
  (review round 1, finding 1): a `main` in a local class emits a
  classic fact attributed to the ordinal spelling
  `pkg.Outer$NLocal`; the correlation abstains `multi_type_file` (the
  index records local ClassTrees), so neither §3.1 nor §3.2 touches
  it, and the launch arm declines the shape via its own
  `$<digit>` guard. Whether the classic emission is wrong (can the
  launcher run a local class by binary name?) is unproven — no flip
  without a wrongness proof; recorded here to avoid rediscovery.
- **R4 — `member_absent` declines are silent** (no fact, no
  diagnostic): follows the launch-arm precedent (j6 lookalikes
  decline silently). The AGENTS incomplete-scan-visibility rule is
  satisfied by the decline's PIN, not a diagnostic (a scan-global
  diagnostic would downgrade the whole scan — the blast-radius rule).
- **R5 — the textual discovery pipeline stays** (`methods()`,
  `constructors()`, `typeDeclarations()`, `parameters()`): it
  generates CANDIDATES; every fact-deciding answer a candidate feeds
  is either javac-correlated (A1/A3/A4/A5 javac-first arms), an
  evidence-carrying textual completion (R1), or certainty-capped
  (slices 1-2). Defect class: textual false-positive discovery —
  closed on the classic-main lane by §3.2 (`member_absent`); the
  remaining lanes' false positives fall through to correlation
  declines and R1/R2 abstentions. Fail-closed alternative:
  index-driven discovery (a rewrite of every framework scanner) —
  out of scope for the umbrella, recorded as the terminal state.
- **Boundary (stays, per #197 scope question 3):**
  `ServiceLoaderSourceMasker` / `ServiceLoaderCallSiteSource` are
  offset/line position correlation (FLPATH-5142), verified
  decoupled from every seam this slice touches.

## 6. Defect oracle

`spike/results/javac-symbol-resolver-observation.json` stays frozen;
`JavacResolverAccuracyTest` untouched and green. The re-measurement
AC: the TS6/TS7/TS9 wrong-canonical-spelling cells map to R1's
documented display-spelling class (with R1's corrected wrong-row
defect class on the metadata-matching consumers, §5-R1); TS7's lost-overload-shapes and TS8's lost-constructor
shapes map to the bijection's fail-closed-to-textual (the shapes are
EMITTED textually rather than lost — the pins assert this); the
AN5 wrong-DEFINITE cell is the values/matching side (slices 3-4).
The classic-main wrong-emission class (cell 2's conditional target,
per the §1 re-scope) has no frozen-record cell — its RED cells are new business-level pins
(§7), which is the production-path re-measurement the AC asks for.

## 7. Pyramid invariant / control-objective tie

Business-level RED cells in a new `JavacMainMethodAuthorityTest`
(the slice-1/2 test-class precedents: fixture scaffolding,
`@Isolated`/`SAME_THREAD` flag discipline, one flag-on cell + one
flag-off golden per shape):

1. `correlatedClassicMainShapeFollowsTheIndex` — control: plain
   classic main, flag-on fact byte-identical to today (gate flip is
   invisible on agreeing shapes); flag-off golden identical. Includes
   the varargs shape `main(String... args)` (round 6, finding 2:
   both arms canonicalize it to `java.lang.String[]`; asserted
   byte-identical across both flag states — the empirical pin the
   in-tree derivation above predicts).
2. `classpathSuperclassStringShadowDeclinesUnderJavacAuthority` —
   the ladder's remaining escape axis (review round 2, finding 1;
   the in-file-set multi-level shape is FALSIFIED — the transitive
   BFS already declines it, §9-S4): a superclass OUTSIDE the selected
   file set (a dependency-classpath type declaring a member
   `String`) shadows `String` in the main's declaring class — the
   textual walk cannot see the supertype, resolves
   `java.lang.String`, and emits a classic main; post-flip the
   correlated member's canonical parameter vector (the classpath
   supertype's `String`, e.g. `demo.Base$String[]`) declines it.
   Fixture: `demo/C.java` in the file set extending a `demo.Base`
   from a test classpath dependency. (Constructibility probe at RED:
   if the fixture machinery cannot carry the dependency, or the index
   does not resolve the supertype's member against the compile
   classpath, the cell DEGRADES to a control cell pinning
   ladder-index agreement on the transitive-walk shapes, §1's
   re-scoped claim stands on the advisory repair, and the commit
   message records the boundary — the flip remains protective.)
3. `ownerMissKeepsTheTextualLadder` — §3.2's owner-conditioning: an
   escape-spelled package directive (`pack\u0061ge demo;`) defeats
   the textual `packageName` read, so the owner key misses the index
   — flag-on MUST keep the classic main fact (owner-conditioned
   decline would silently drop a legitimate main; review round 1,
   finding 2). Flag-off golden identical. (Constructibility note,
   review round 3 finding 4: the round-2 probe established the
   escape-spelled directive parses with a BLANK textual package and
   stays a walkable, index-compiled unit — the classic fact survives
   flag-off; if the RED run shows the file dropping to
   `unparsedDeclaredFiles`, the cell's divergence mechanism falls
   back to any owner-key-vs-index divergence shape and the commit
   message records which.)
4. `memberAbsentWithResolvedOwnerDeclinesTheCandidate` — the
   owner-resolved false-attribution decline: the correlation abstains
   `member_absent`, the owner resolves uniquely in the candidate's own
   file, AND the name-level member list is empty (round-6 F1:
   `index.members(ownerType, "main")` unfiltered by kind or arity) →
   no classic fact, no launch fact (both arms decline). MEASURED
   BOUNDARY (§9-S5 probes, scratch, reverted): NO business-level
   fixture reaches this state — a stray top-level main abstains
   `multi_type_file` (javac recovery adds a type); an unclosed-brace
   main CORRELATES (javac recovers the member, shape agrees, the
   classic fact is javac-approved); a generic-comma overload pair
   correlates through the bijection (the textual arity splitter does
   not miscount). The decline branch is VACUOUS on constructible
   input (the slice-1 vacuous-decline precedent): the decline
   decision is extracted into a
   package-private seam in `FrameworkMainMethodScanning` (a tiny
   predicate over correlation + owner discipline + name-level
   absence), and the cell pins it UNIT-LEVEL through that seam with
   real index state — a hand-constructed `member_absent` abstention
   over a fixture whose owner genuinely resolves in its own file with
   no `main` member (decline TRUE), plus the owner-miss and
   name-level-non-empty variants (decline FALSE). RED-commit
   sequencing (round 8, finding 1): the RED commit carries the seam
   as an unwired, fixed-return stub (never-decline — behavior-neutral
   today, documented in the commit message per the AGENTS compile-
   stub sanction); GREEN wires the real predicate. The commit message
   records the boundary; the flip is protective.
4b. `memberNamedMainWithMismatchedGroupKeepsTheTextualLadder` — the
   round-7 companion pin for the F1 keeps-ladder branch: a same-named
   `main` member existing outside the correlation group (arity/kind
   mismatch) means the false-attribution derivation does not hold, so
   the ladder decides. Also not business-observable (the measured
   arity-miscount shapes correlate); pinned at the same seam with a
   real `main`-bearing fixture (decline FALSE), protecting the
   name-level condition against silent deletion under green gates.
5. `localClassMainKeepsTodaySAttribution` — R3a boundary pin: the
   local-class main keeps its `demo.App$1Local` classic fact in both
   flag states (documents the deliberate non-change).
6. `advisoryLookupAnswersFromTheIndexOnTextualKeyMiss` — §3.3
   recovery: escape-spelled package directive fixture; today
   `resolved=false`; post-flip resolved with javac-true typeName and
   walk-supplied sites. Index-unhealthy control keeps
   `resolved=false`. (Same constructibility note as cell 3: the
   round-2 probe verified `resolve("demo.App")` is empty TODAY on
   this fixture shape; a RED surprise falls back to any textual-key
   miss with an index hit, recorded in the commit message.)
7. `advisoryNestedChainVerificationFollowsTheIndex` — nested chain
   confirmed/unverified per the index when healthy; textual chain
   check when unhealthy. RED shape: the escape-spelled-package fixture
   with a nested type — today both `demo.Outer$Inner` (confirm) and
   `demo.Outer$Missing` (refute) resolve EMPTY (the textual top-level
   key misses); post-flip the first resolves with
   `nestedTypeUnverified=false` and the second with `true` (both
   directions of the F4a verdict channel). Constructibility note
   (round 7, finding 2): the join-miss fallback (index hit with no
   walk site) is NOT deterministically constructible at business
   level — the two walks run over the same stable tree — so the
   branch stays defensive, documented here, with no dedicated cell
   (an answer whose every index hit fails the site join falls back to
   the textual verdict by construction of the sites-join code).
8. `factIdsAreStableAcrossTheAuthorityFlip` — facts emitted in BOTH
   flag runs keep byte-identical IDs on the new fixtures; cell 2's declined fact is ABSENT flag-on, never re-spelled (§3.4; review round 3, finding 1 — the flag-off golden emits what flag-on declines, so the invariant is surviving-facts identity, not set equality).
9. (added at GREEN_211_02) `releaseClampedIndexKeepsTheTextualLadder`
   — the §3.1 release-faithfulness precondition: under a runtime
   below the estate release (runtime-conditional cell, the j19
   precedent), a release-25 estate with compact-file siblings keeps
   the classic main fact flag-on (j28g's fixture shape; the
   coverage-lane JDK-17 lesson).

UT coverage: new branches (correlation gate, member_absent decline,
advisory javac-first lookup, unhealthy fallbacks) exercised through
these cells; 85.0 line floor is the regression gate; no tests added
for coverage's sake alone.

## 8. Gates (after every item, per AGENTS.md)

- `make adapter-test` — zero failures.
- `make java-lint` — zero findings (pinned Temurin 17.0.21.1;
  `FrameworkMainMethodScanning` growth watched here).
- `make adapter-coverage` — 85.0 line floor (JaCoCo-native
  `check@coverage-floor`, #190).
- `make e2e-test` — scenario pins green or dispositioned.
- No new `scan.diagnostics()` anywhere (scan-global blast radius):
  stated in each GREEN commit message. No diagnostic is added by
  this slice at all.

## 9. Planning spikes (measured 2026-12-08, scratch probes, reverted, not committed)

**S1 — crude fail-close of the descriptor/type ladders.** The four
textual fallbacks (proxy-target descriptor, producer descriptor,
annotation-access descriptor, producer bean type) replaced with
empty-on-ANY-correlation-abstention, flag-on only. Full
`make adapter-test`: **12 failures / 1207** across
`JavacAbstentionEvidenceTest` (6 — the #62 evidence pins broke by
candidate LOSS: emptying `producerType` on `multi_type_file` etc.
drops the candidate from injection matching entirely),
`JavacProxyTargetMigrationTest` (1), `JavacAnnotationMigrationTest`
(1), `JavacTypeShapeMigrationTest` (4). Conclusion: the ladders'
keep-textual completions are pinned correct behavior; flipping them
loses facts (wrong direction) — disposition R1, not a flip. The
crude run is the enumeration boundary for §4.

**S2 — javac-first classic-main gate + `member_absent` decline.**
The §3.1/§3.2 design applied verbatim. Targeted
`FrameworkEntrypointFactsTest`: **216/216 green** (all j1-j28g
String-ladder cells, launch cells, correlation cells).
Full `make adapter-test`: **BUILD SUCCESS** — 1207 default + 1
large-archive + 213 sootup executions, zero failures, e2e 86/86.
Conclusion: the flip is behavior-preserving on the entire corpus;
the blast radius is exactly the new RED cells; the ladder and the
index agree everywhere both speak (the ladder was javac-probed).

**S4 (review round 2, finding 1 — probe-measured, scratch, outside
the tree).** The in-file-set multi-level-shadow wrong-emission
premise is FALSIFIED: `inheritedMemberTypeCandidates` is a transitive
BFS (visited set, parents = first extends + all implements names,
`SourceMetadataScannerTextLayer21.java:156-190`,
`SourceMetadataScannerTextLayer10.java:20-39`) with no depth limit.
Probes (release 17, current tree): P1 `A{class String} ← B ← C{main}`
(the original cell-2 fixture): **0 classic facts today**; P1b
three-level chain: **0**; Q1 nested-qualified superclass
`C extends Holder.Base`: **0**; Q2 unresolvable superclass
`C extends MissingBase`: 1 — javac-correct (String resolves to
java.lang for javac too). The escape-pair cell 2 re-targets
(out-of-file-set classpath supertype) remains unprobed: its
constructibility and the index's classpath resolution are RED-time
measurements with a recorded degradation path (§7 cell 2).

**S5 (round-7/8 fold probes, measured 2026-12-09, scratch, reverted,
not committed — receipts cited by §7 cell 4).** Three probe families
on the crude-flip scratch tree: (a) stray top-level `main` (before or
after the class body): correlation abstains `multi_type_file` (javac
recovery adds a type), the ladder decides, the classic fact survives
both flag states; (b) unclosed-brace `main`: the member CORRELATES
(javac recovers it; shape `java.lang.String[]`, public static — the
classic fact is javac-approved and identical across flags); (c)
generic-comma overload pair `main(String[])` + `main(Map<String,
String>)`: BOTH correlate (the bijection resolves; the textual arity
splitter does not miscount the generic comma). Also: the
escape-spelled-package fixture keeps `OwnerMiss#main` in both flag
states (owner-key miss → ladder) and `AdvisoryTypeLookup
.resolve("demo.OwnerMiss")` is EMPTY today in both flags (the §3.3
recovery cell's RED premise); the classpath-superclass shadow emits
`demo.C#main` flag-off and NOTHING flag-on (cell 2's RED premise,
constructible per the D8 dependency-classpath precedent).

**S3 (design derivation, CORRECTED by review round 1, finding 3).**
The original harm-direction derivation ("a wrong textual rendering
only misses, never matches wrongly") was FALSIFIED: descriptor
uniqueness holds for TRUE descriptors only — a wrong textual
rendering of method M can equal the TRUE descriptor of a same-name
sibling N (the doubly-inherited-shadow + java.lang overload pair),
and metadata rows are user-supplied JSON, not javac-derived. R1's
defect class is amended accordingly (§5-R1), and the targeted cure
(exact-selection certainty cap on textual-on-decline descriptor
matches) is recorded as a follow-up candidate — the S1 measurement
(empty-the-descriptor) does not measure the cap and the cap is NOT
part of this slice. **[SUPERSEDED by §14 (the owner round's D14-2)
and §16 T6: the cap LANDED in GREEN_211_05, then was strengthened to
the construction-site signal — this historical round-1 narrative
records the pre-landing state.]**

## 10. Commit plan

PLAN_211_01 (this document) → adversarial plan-review round(s)
(REVIEW_211_plan_nn, findings folded here) → **WAIT for #209/#210
merges** → rebase + §11 re-verification → RED_211_01 (the §7 cells
failing, expected failure set stated) → GREEN_211_01 (minimal fix)
→ REFACTOR_211_nn (the §3.5 deletion audit, behavior-identical) →
EVIDENCE_211_01 (four-gate receipts) → REVIEW_211_nn implementation
review rounds to zero new addressable findings → PR → CodeRabbit
follow-up rounds per the #200/#208 precedent → RESOLUTION_211_01
(the §5 dispositions record, per the issue's AC-5 and the
RESOLUTION-202 precedent, written with the review rounds' final
dispositions before merge).

## 11. Integration protocol (post-slice-3/4 rebase) — EXECUTED at aa0210b3

1. Rebase onto post-slice-3/4 main; re-run S2 verbatim (crude flip,
   full suite) — any new failure names a slice-3/4 interaction and is
   dispositioned BEFORE RED. **DONE (REVIEW_211_plan_05): the branch
   was cut fresh from origin/main aa0210b3 (the slice-4 merge); the S2
   crude flip re-applied verbatim on a scratch copy ran the FULL suite
   — BUILD SUCCESS, zero failures across the default + large-archive +
   213 sootup executions, e2e 86/86 in-suite. No slice-3/4 interaction;
   the 512a3c91 measurement reproduces on the updated tree.**
2. Re-derive the §2 audit table rows A4-A7, R1 against the landed
   slice-3/4 code. **DONE: A4/A5/A6 exist-as-documented — the real
   `git diff --stat 512a3c91..aa0210b3` proves
   `JavacAnnotationAccess`, `FrameworkBeanScanning`,
   `BoundedFrameworkModelCandidateMetadata`, `JavacOverloadBijection`
   untouched by slices 3-4; R1's four ladders and both matching
   consumers keep-textual on decline, intact. A7's "Today" cell
   amended: slice 4 landed shape-PRIMARY `erasedRaw` with textual
   vacuum-fill (`BoundedFrameworkModelTypeSupport.java:62-72`), while
   the descriptor matching arms (`producerSignatureMatches`,
   `matchingProxyMetadata`) were NOT flipped — R1's wrong-row defect
   class applies verbatim.**
3. Run the §3.5 deletion audit on the rebased tree. **DONE — the
   measured deletion set is recorded in §3.5.**
4. Boundary check with slice 4's landed changes. **DONE: PASS —
   slices 3-4 did not touch `FrameworkMainMethodScanning` or
   `JavacLaunchProtocol` (diff-proven); the §3.1 gate decides in
   `mainMethods` before any bounded-model consumer runs, so it cannot
   sit after a slice-4-flipped arm; `JavacMemberCorrelation.of` is a
   stateless cheap constructor, so the shared correlation call adds no
   evidence double-construction hazard.**
5. Slice-3 route evidence channel. **DONE: confirmed
   `route_values_mirror_unattributed` is VISIBILITY-ONLY
   (`JavacAbstentionEvidence.routeAttributes`, `FrameworkRouteValues`);
   the classic-main lane's divergent outcomes are byte-identical
   control facts or candidate declines with no surviving fact to mark
   — R4's deliberate difference (pin, not channel) stands.**

## 13. CodeRabbit round (PR #220, reviewed at 9df6b980) — triage and fixes

Seven findings (1 MAJOR, 6 MINOR), all probe-verified on HEAD before
acceptance; the two production fixes land red-first (RED_211_03 /
GREEN_211_03):

- **CR-1 (MAJOR, §3.3) + CR-M2 + CR-M3 + CR-M-ownership — the index
  branch derives the answer from the QUERY'S SPELLING instead of the
  INDEX HIT'S STRUCTURE.** Four measured manifestations: (a) a dotted
  nested query over a secondary top-level type
  (`demo.Secondary.Inner`) leaves `<code>deriveQuery`'s progressive
  cut nowhere to stop (the walk keys only primary types — the A10
  envelope), so the whole query becomes `typeName` with
  `nestedTypeName=null`, while the binary equivalent decomposes
  correctly (CR-1, breaks `namedByFacts`); (b) a mixed spelling
  `demo.A$B.C` verifies textually today (`B$C` normalized) but the
  whole-spelling lookup misses both index spellings and DEGRADES the
  answer to `nestedTypeUnverified=true` (CR-M2); (c) an unrelated
  top-level type literally named `Outer$Inner` (a legal identifier)
  matches the whole-spelling lookup and FABRICATES chain
  confirmation for an empty `demo.Outer` (CR-M-ownership); (d) a
  nested-query recovery joins only the whole-spelling hit's file and
  DROPS sibling declarations of the enclosing type (CR-M3). THE FIX:
  the whole-spelling verdict requires a MEMBER-nested hit whose
  BINARY-NAME CHAIN equals the query's normalized segments (nesting
  ownership proven by the index's own nestingKind + binaryName, never
  by spelling); the whole-spelling lookup tries the raw AND the
  normalized spelling; the answer's sites come from the ENCLOSING
  top-level hits (walk sites when the textual key hit — byte-identity
  for agreement fixtures; every duplicate retained on the recovery),
  with the chain verdict computed independently; and when the query's
  top-level spelling resolves only MEMBER hits (the CR-1 shape), the
  answer's decomposition is re-derived from the hit's binary name
  (top-level = prefix before the first `$`, nested remainder
  `$`-normalized) so both query spellings produce the same answer.
- **CR-M6 (§3.1) — name+arity correlation is not declaration
  identity.** A `\u002f\u002a … \u002a\u002f` unicode-escape comment
  hides `void main(int n)` from javac but not from the textual
  scanner (it does not decode unicode escapes); the fake candidate
  (void, arity 1) correlates to the REAL `main(String[])` member in
  the name+kind+arity group and BORROWS its classic shape — the gate
  emits a fabricated classic fact for the commented-out declaration
  (probe-measured: flag-on emits `demo.App#main` with the fake
  declaration's line and the real shape's symbols; flag-off correctly
  declines — the flip regressed the pre-slice behavior). THE FIX: the
  CLASSIC/LAUNCH_ONLY authority requires the correlated member to BE
  the candidate's own declaration — the launch-arm offset window
  (`position().startOffset()` within `[method.start(),
  method.end())`, the `withinDeclarationWindow` semantics) — an
  identity miss keeps the textual ladder.
- **CR-M4 (plan §2-A6) and CR-M5 (RESOLUTION-211)** — documentation
  corrections: the A6 row's "misses, never wrong matches" harm
  direction contradicts R1's corrected wrong-row defect class
  (round 1, finding 3, §5-R1); the resolution's umbrella-AC sentence
  overclaims — narrowed to "no wrong-canonical-value answers remain;
  wrong-DEFINITE answers remain constructible through R1's documented
  descriptor fallback on correlation declines (the recorded
  follow-up candidate is the certainty cap)". **[SUPERSEDED by
  §14/§16 T6: the cap landed — this historical round narrative
  records the pre-landing state.]**

### Round 2 (7 new minor findings, all in the §3.3 advisory surface)

Reviewer follow-up at 0e80ea94 — consolidated here, verified against
the code, fixed red-first (RED_211_04 / GREEN_211_04):

- **7O5T** the recovery path lacked the index-side exact-name-first
  precedence: a secondary top-level type literally named
  `Tool$Config` resolved false (the `$`-split sent the query to the
  nested ladder, which discarded the TOP_LEVEL exact hit) — fixed
  with an exact TOP_LEVEL hit check on the raw query before the
  split shape applies.
- **7O6D** `joinedSites` joined against the CACHED index's build-time
  walk, so a file deleted between two lookups on the same context
  still reported as a site — fixed by joining each hit's file against
  the CURRENT lookup's walk (`filesByIdentity`), stable trees
  unaffected.
- **7O56** `memberChainHits` matched the hit's BINARY name alone, so
  a single member literally named `B$C` confirmed the DOTTED chain
  query `demo.Outer.B.C` (a regression of the pre-flip textual
  verdict, which refutes: the segment chain is [B, C], not the one
  member `B$C`) — fixed by matching the requested SEGMENTS against
  the hit's CANONICAL declaration chain (`canonicalName` equals
  topLevel + '.' + the dot-joined requested segments), which
  preserves the literal member under its own spellings and never
  collides.
- **7O5i** a textual-hit answer dropped index-visible DUPLICATE
  enclosing sites (a test-root secondary `Outer` that verified the
  chain) — fixed by merging the keyed walk sites with the index's
  enclosing hits, deduplicated by walked-file identity (agreement
  fixtures: merged == walk sites, byte-identity preserved).
- **7O5z** the first-`$` split mis-derived the top-level owner for
  `$`-named top-level types (secondary `A$B` with member `C`:
  derivedTop `demo.A` does not exist) — fixed by deriving the owner
  from the hit's binary name through the index's own TOP_LEVEL
  declarations: the `$`-prefixes of the binary name, filtered to
  TOP_LEVEL hits, longest first — `demo.A$B` wins over the
  non-existent `demo.A`, and a nested `A.B`'s owner resolves because
  `demo.A$B` is MEMBER-kind, not TOP_LEVEL.
- **7O5t** mixed spellings of multi-level chains
  (`demo.Secondary.Middle$Leaf`) recovered nothing (no candidate
  normalization on the re-derivation path) — fixed with the
  binary-normalized candidate spelling (keep the first `.`, replace
  every later `.` with `$`), which is the index's binary key for
  every mixed separator sequence.
- **7O5c** a group-capped / duplicate-poisoned advisory index
  REFUTED chains the textual walk can verify (the coverage
  degradations `advisory_group_cap` / `duplicate_binary_name` /
  `advisory_group_failed` leave members unrecorded) — fixed per the
  per-answer-fallback discipline: when the index carries a coverage
  degradation, a nested MISS does not refute the textual verdict
  (positive member hits still confirm); complete indexes keep
  refuting.

## 14. Owner round (PR #220 handoff, the twin PR #222 closed in favor of this branch)

Two steering directives (the owner's comment, 2026-12-09), both
landed red-first (RED_211_05 / GREEN_211_05):

- **D14-1 — shared-seam positional identity.** The round-1
  declaration-identity window closed only the classic-gate arm; the
  group-scoped correlation itself
  (`JavacMemberCorrelation.correlatedMethod` — owner + name + kind +
  arity, unique → correlated) has no positional identity check, and
  EVERY consumer (proxy descriptors, producer types, injection
  shapes, the bijection's selection) shares the exposure. The clean
  close: the window check moves INTO the correlation — every outcome
  carrying a member is validated against the launch-arm
  `withinDeclarationWindow` discipline
  (`JavacLaunchProtocol.java:163-171`, offset window [candidate
  start, match end)); a mismatch abstains with the new
  `declaration_window_mismatch` evidence code (the #62
  blast-radius-safe channel, never `scan.diagnostics()`), and every
  consumer's existing decline path (the textual ladders) takes over.
  The authority-local window from the round-1 fix comes OUT (single
  authority, no duplicated evidence); the classic gate's LADDER
  fallback is unchanged by construction. RED cell: the
  unicode-escape fixture through `correlatedMethod` directly
  (a correlated member today → the abstention after).
- **D14-2 — the R1 certainty cap (BLOCKING, the #202 cap pattern).**
  PLAN-211 §5-R1's wrong-row defect class is constructible (S3: a
  wrong TEXTUAL rendering of method M equals the TRUE descriptor of a
  same-name sibling N; rows are user-supplied JSON, not javac truth),
  and an exact-selection rule on that match grants an unfounded
  DEFINITE. The targeted cure (the empty-the-ladder S1 measurement is
  the documented NON-fix — 12 pins broken): when the selected
  candidate's producer-signature row match rested on a descriptor the
  correlation DECLINED (`producerDescriptor(...).abstention()`
  present — the textual ladder's output), the exact rules cap at
  UNRESOLVED. Flag-off unchanged (no abstentions exist; the goldens
  keep their DEFINITE — the #66 opt-out discipline). RED cell: the
  doubly-inherited-shadow producer overload shape with a matching
  user-supplied row; blast radius measured at the full-suite run.

## 15. CodeRabbit thread triage (the 10 unresolved threads, OWNER round at cdadbaba)

Each thread read in full (GraphQL), verified against the tree at
cdadbaba, and re-probed (the pinning cells run fresh at HEAD before
this section). Disposition classes: **FIXED-AND-PINNED** (the finding
was accepted when filed, fixed red-first in this slice, and the
pinning cell is green at HEAD — the receipt table below); nothing was
rejected as still-invalid (every finding reproduced on the tree at
filing time; the four-round record lives in §13).

| Thread | Finding | Triage verdict | Pinned by (green at cdadbaba) |
|---|---|---|---|
| a0l | Check ownership before confirming a nested chain (a literal-named top-level `Outer$Inner` is not Outer's member) | FIXED-AND-PINNED — GREEN_211_03 memberChainHits (nesting-kind ownership), hardened by GREEN_211_04's canonical-chain check | cell 14 `literalDollarTopLevelDoesNotConfirmAChain` |
| a1M (MAJOR) | Normalize index-only nested hits before constructing the answer (dotted secondary queries mis-decompose; breaks namedByFacts) | FIXED-AND-PINNED — GREEN_211_03/GREEN_211_04 re-derivation from the hit's binary name + the owner hierarchy (`AdvisoryJavacNameAnswers.reDerivedAnswer`) | cell 12 `dottedNestedQueryDerivesTheAnswerFromTheIndexHit` (both spellings agree) |
| a1Z | Classic authority can attach to a commented-out main (name+arity ≠ declaration identity) | FIXED-AND-PINNED — GREEN_211_03 (gate window) then SUPERSEDED and broadened by GREEN_211_05 D14-1: the identity window lives in the SHARED correlation seam (`declaration_window_mismatch`), protecting every consumer | cells 11 (business: no classic fact either flag) + 23 (seam: the fake candidate abstains) |
| 7O5T | Check the exact indexed top-level name before splitting (`Tool$Config`) | FIXED-AND-PINNED — GREEN_211_04 exact-name-first on the raw query (`reDerivedAnswer`) | cell 16 `secondaryDollarNameResolvesByExactIndexHit` |
| 7O5c | Keep textual verification when the index omits a duplicate group member (cap/poison blind spot) | FIXED-AS-DEFENSIVE + PINNED — GREEN_211_04 `coverageDegraded` (a capped/poisoned index never REFUTES; positive hits confirm); measured honestly: the 11-duplicate fixture still records the member, so cell 22 pins the discipline green pre- and post-fix | cell 22 `groupCappedIndexMissDoesNotRefuteTheTextualChain` |
| 7O5i | Keep indexed duplicate sites when the walk finds only one declaration | FIXED-AND-PINNED — GREEN_211_04 `mergeSites` (walk sites + enclosing hits, deduped by walked-file identity; agreement fixtures byte-identical) | cell 19 `indexedDuplicateEnclosingSitesMergeWithTheWalk` |
| 7O5t | Resolve mixed spellings when the walk has no enclosing key | FIXED-AND-PINNED — GREEN_211_04 `candidateSpellings` (binary-normalized query: first `.` kept, later `.`→`$`) + the owner-hierarchy re-derivation | cell 21 `mixedMultiLevelSpellingRecovers` |
| 7O5z | Use the member's declared top-level owner instead of the first `$` | FIXED-AND-PINNED — GREEN_211_04 `topLevelOwner` (longest `$`-prefix resolving to a TOP_LEVEL index type; nested prefixes are MEMBER-kind and never match) | cell 20 `dollarNamedTopLevelOwnerRecovers` |
| 7O56 | Do not verify a dotted chain through a binary-name collision (a literal member `B$C` is not the chain [B, C]) | FIXED-AND-PINNED — GREEN_211_04 canonical-segment matching (`canonicalName` == topLevel + `.` + dot-joined `$`-segments) | cell 18 `dottedChainIsNotConfirmedByALiteralDollarMember` (both spellings) |
| 7O6D | Join against the current lookup's walk, not the cached index's | FIXED-AND-PINNED — GREEN_211_04 `joinedSites` re-keys THIS lookup's current walk (absolute-normalized, the TypeInfo.file spelling; the #109 real-path keys re-keyed because they differ) | cell 17 `deletedFileIsNotARecoverySite` |

Fresh verification receipt at cdadbaba (this triage):
`JavacMainMethodAuthorityTest` 23/23 (1 skip = the JDK-conditional
clamp cell, thread-unrelated; the 10 threads' cells all ran),
`JavacProducerSignatureCapTest` 1/1, `AdvisoryTypeLookupTest` 43/43.
No thread requires a new behavior change; the implementation step of
this round is VERIFICATION-ONLY (the fixes landed in
GREEN_211_03/04/05 under the four-gate receipts EVIDENCE_211_02..04).

### Round-1 verification amendments (the adversarial §15 review)

- **7O5c — why `missing_classpath` is NOT in the suppression
  (review finding 1, MINOR):** the advisory partitioner's
  `missing_classpath` row (`AdvisoryJavacPartitioner.java:224-236`)
  is a walk-time diagnostic recorded while the compilation
  PROCEEDS — javac's enter phase still records every declaration,
  and the advisory index keeps error-typed members in its maps
  (`AdvisoryJavacIndex.resolve` filters only LOCAL/ANONYMOUS
  nesting). The code degrades member TYPE RESOLUTION, never
  declaration recording, so it cannot cause a whole-spelling MISS;
  it stays out of `coverageDegraded`, whose three codes
  (`advisory_group_cap`, `duplicate_binary_name`,
  `advisory_group_failed`) are the ones that can un-record members.
- **7O5t — the get(0) ambiguity note (review finding 2, INFO):** in
  the exotic overlap where a member is LITERALLY named
  `Middle$Leaf` (canonical `demo.Secondary.Middle$Leaf` — the raw
  spelling) while a genuine `Middle`→`Leaf` chain also exists (the
  normalized spelling), `memberHit.get(0)` picks by
  candidate-spelling order. Both referents exist in such a fixture,
  so no wrong-existence answer is constructible; recorded as the one
  `$`/dot prefix/suffix-overlap cell without a dedicated pin.
- **Receipt-currency note (review finding 3, INFO):** the commits
  between the receipt HEAD (cdadbaba) and this section are PLAN
  documentation only (verified: `git diff --stat cdadbaba..HEAD` =
  docs/plans/PLAN-211.md only) — the receipts stand; the final
  four-gate run of this round re-executes the suites on the final
  HEAD.


## 12. Confidence score**0.82** (re-scored at REVIEW_211_plan_05, the §11 integration round,
from 0.78 — S2 re-run zero-failure on aa0210b3, audit rows re-derived
against the real diff, deletion set measured; the original round-2
scoring follows: the classic-main
wrong-emission retire premise was falsified by probe — the ladder's
transitive BFS already declines in-file-set multi-level shadows — so
the slice's fact-level deliverables are the advisory recovery, the
javac-primary gate flips (protective, S2-measured zero-failure), and
the residual documentation; the classpath-supertype retire cell
carries an explicit degradation path). Raised by the spike and review
probes (S2 zero-failure full suite; S4 falsification table; the
round-1 F1-F4 corrections). Residual risks: (i) RESOLVED by the
executed §11 protocol (slices 3-4 verified against the landed tree,
REVIEW_211_plan_05);
(ii) cell 2's classpath-dependency fixture constructibility is
probed at RED, not pre-flighted; (iii) the §3.3 advisory recovery
changes answers beyond decline sites — bounded to the advisory
section, measured at RED; (iv) PMD GodClass on
`FrameworkMainMethodScanning` after the gate insertion (the #94
extraction precedent is the fallback); (v) the owner may judge the
protective-only classic flip + advisory repair + residual
documentation too thin a fact-level delta for the endgame slice —
the §1 re-derivation states the measured truth and the §3.5 deletion
audit (post slices 3-4) is where the "mostly deletion" weight lands;
if the owner wants more, the R1 follow-up (descriptor-match
certainty cap) is the natural strengthening candidate, deliberately
not smuggled into this slice. **[SUPERSEDED by §14: the cap landed as
the owner round's D14-2, strengthened by §16 T6 — this closing
narrative predates the landing.]**

## 16. Owner round 2 triage: the six wave-3 threads (2026-12-09 20:27Z batch)

All six read in full, verified against the tree at 884a1784 (two
doc-only commits over the pushed cdadbaba; the working tree clean).

- **T1 — PRRT_kwDOVi-Ers7B-68g (MINOR, PLAN-211.md, ACCEPT, doc-only).**
  Earlier sections call the R1 certainty cap a "follow-up candidate"
  (lines ~630, ~923) while §14 + GREEN_211_05 landed it. Fix: mark both
  earlier references as superseded by §14 (the landed state), keeping
  the historical text readable.
- **T2 — PRRT_kwDOVi-Ers7B-68v (MINOR, RESOLUTION-211.md, ACCEPT,
  doc-only).** Line 105 says the degraded index "unconditionally" skips
  the javac answer; the accurate statement has two conditions — a
  whole-spelling MISS on a degraded index returns no javac answer (the
  textual verdict stands), AND a javac answer with no walked site also
  falls back. Fix per CodeRabbit's suggested diff shape.
- **T3 — PRRT_kwDOVi-Ers7B-69C (MINOR, RESOLUTION-211.md, ACCEPT,
  doc-only).** Line ~197's "no wrong-canonical-value answers remain in
  production paths" must name the recorded residual: the R1
  display-spelling class on correlation-DECLINE paths (the cap changes
  selection certainty to UNRESOLVED, not the textual descriptor value
  itself). Fix: qualify the sentence with the decline-path residual.
- **T4 — PRRT_kwDOVi-Ers7B-69Q (MINOR, code, ACCEPT, red-first).**
  Mechanism verified at AdvisoryJavacNameAnswers.java:106-114: the
  re-derivation branch's MEMBER whole-spelling hit confirms the chain
  WITHOUT validating the hit's file against the CURRENT walk — a lookup
  created after a source deletion reuses the cached index (same
  AnalysisContext), so a stale member hit (file deleted) confirms a
  chain the current walk does not declare, while `joinedSites`/the
  surviving duplicate enclosing site lets the answer return with
  `nestedTypeUnverified=false`. This is the 7O6D staleness family on
  the MEMBER-hit arm. Fix: before the member hit clears the chain
  verification, require the hit's own file to be among the current
  lookup's walked sites; a stale hit keeps the chain UNVERIFIED (the
  enclosing-site selection stays separate, the 7O5i discipline). RED
  cell 25: build with a test duplicate Outer declaring Inner, delete
  the test file, second lookup on the same context — pre-fix the
  answer resolves with nestedTypeUnverified=false; post-fix the chain
  is unverified (site answer retained with the unverified flag).
- **T5 — PRRT_kwDOVi-Ers7B-69a (MINOR, code, ACCEPT, red-first).**
  Mechanism verified at AdvisoryJavacNameAnswers.java:61-67: the
  coverage-degraded `!chainConfirmed` branch returns empty BEFORE the
  enclosing sites are merged — for a duplicate_binary_name-degraded
  index and a nested query whose secondary top-level has no walk key
  (the walk keys primary type names), the answer degrades to
  resolved=false while the control top-level query returns both sites.
  The degraded index cannot refute the chain, but it still OWNS the
  enclosing-declaration sites it saw. Fix: the degraded branch returns
  the answer with the merged enclosing sites and the chain UNVERIFIED
  (the same answer shape as the non-degraded unconfirmed chain), and
  the textual fallback keeps the chain verdict. RED cell 26:
  two walked files each declaring a secondary top-level Second, query
  demo.Second$Missing — pre-fix resolved=false; post-fix resolved with
  both enclosing sites and nestedTypeUnverified=true.
- **T6 — PRRT_kwDOVi-Ers7B-69j (MAJOR, code, ACCEPT, red-first — the
  blocking one).** Mechanism verified at
  BoundedFrameworkModelCandidateMetadata.java:87-95: the D14-2 cap gate
  `signatureRowMatchedOnTextualDescriptor` triggers on
  `producerDescriptor(...).abstention().present()` — but under a
  buildFailed index `withSilencedEvidence` (JavacMemberCorrelation.java
  silencing) REMOVES the multi_type_file abstention while the
  descriptor STILL comes from the textual ladder (the wrong rendering
  javac disproves). Line 94 returns false and `exactBindingSelection`
  grants DEFINITE on a javac-disprovable row match: the exact class the
  cap exists to close, bypassed through evidence silence. Fix: the
  gate tracks textual-fallback usage INDEPENDENTLY of the (silenceable)
  evidence — the descriptor outcome carries the correlated-member
  presence (descriptor present AND correlation member absent ⇒ the
  textual ladder rendered it), and the gate uses THAT signal
  (constructor change to JavacDescriptorOutcome or its producer subset;
  the abstention check becomes redundant and is removed from the gate).
  RED cell 27: the cell-24 fixture plus an additional missing included
  source root (buildFailed, members preserved, abstentions silenced) —
  pre-fix DEFINITE flag-on; post-fix UNRESOLVED flag-on, the flag-off
  golden unchanged.

Order: T6 first (the wrong-DEFINITE), then T4/T5 (advisory
completeness), then the three doc fixes. All three code cells are
additions to the existing test classes (no existing-test edits). After
GREEN: four gates, push (including the two unpushed documentation
commits), then inline replies to ALL SIXTEEN unresolved threads — the
ten §15 threads with their fixed-and-pinned receipts, the six above
with these actions.

### §16 amendments (plan-review round 1, REVIEW_211_plan_11)

- **F1 → T4 (MAJOR, corrected):** the thread anchors at the MAIN
  path's `chainConfirmed` via `memberChainHits` (lines 58-60, its
  cached-`Outer` fixture keeps `enclosing` non-empty), not only the
  re-derivation arm. BOTH arms share the exposure — `memberChainHits`
  (58-60, 155-171) never checks `hit.file()` against the current walk,
  and the re-derivation `memberHit` (106-127) only joins the OWNER's
  top-level hits. T4's fix validates EVERY confirming member hit —
  both `memberChainHits` results and the re-derivation `memberHit` —
  against the current lookup's walked files (the joinedSites byFile
  join, the 7O6D identity discipline). Cell 25 pins BOTH arms: the
  `demo.Outer$Inner`-shaped query exercising the main path, and a
  spelling reaching the re-derivation arm.
- **F2 → T5 (MAJOR, respecified):** the flag is NOT set unconditionally.
  Per the thread's own semantics: the degraded branch retains the
  enclosing sites and computes `nestedTypeUnverified` from the MERGED
  WALKED SITES through the same chain check `AdvisoryTypeLookup.resolve`
  applies (expose/derive `declaresNestedChain`) — a textual chain
  confirmation by a walked site still yields `nestedTypeUnverified=false`
  even when the poisoned member is unrecorded. Cell 26 gains a second
  half (26b): duplicate-degraded index, nested member
  poisoned-unrecorded but TEXTUALLY declared by a walked site →
  post-fix resolved with sites and `nestedTypeUnverified=false`
  (the discriminator the original cell 26 lacked).
- **F3 → T2 (MAJOR, ordering hazard):** CodeRabbit's literal suggested
  diff is accurate only PRE-T5 — adopting it verbatim would write a
  false sentence into the renamed §3.3 note. The replacement describes
  the post-T5 tree: (i) a non-degraded nested miss with at least one
  joined site answers with `nestedTypeUnverified=true`; (ii) a javac
  arm with no walked site falls back to the textual verdict; (iii) the
  degraded arm retains the enclosing sites with the chain flag
  computed per F2.
- **F4 → T6 (MINOR, deliberate disclosure):** the new member-absent
  signal also fires flag-ON with NO index for the context
  (`JavacMemberCorrelation.correlated` returns empty; member absent,
  abstention NONE — the old gate was silent there). Direction safe
  (UNRESOLVED never upgrades); flag-off structurally safe via the
  consumer guard at BoundedFrameworkModel.java:481. Recorded
  deliberately; the four-gate run measures whether any flag-on
  no-index golden shifts.
- **F5 → T1 (MINOR):** PLAN-211 line ~743 (the CR-M4/M5 summary's
  "recorded follow-up candidate is the certainty cap") is the third
  same-class manifestation — marked superseded alongside ~630/~923.

Verified sound this round (no action): the T6 signal INDEPENDENCE
(withSilencedEvidence rewrites only member-ABSENT outcomes, so
silencing can never mask member presence); the abstention check's
strict-suberset redundancy over the flag-on signatureRow-matched set
(compact-constructor both-set prohibition); the cap's precedence over
all three exact arms; cell 27's constructibility (the multi_type_file
decline persists under buildFailed); cells 25/26 constructibility; T3's
line targets; the 16-thread accounting completeness.

### §16 amendments (plan-review round 2, REVIEW_211_plan_12)

- **R2-F1 → 26b (MAJOR, respecified):** 26b's fixture state is NOT
  deterministically constructible — the recording granularity closes
  the wedge: `flaggedCopy` RETAINS members under duplicate_binary_name
  (the §15 7O5c measurement: a recorded duplicate always confirms via
  memberChainHits, never reaching the degraded branch);
  `advisory_group_cap` still compiles its tail; `advisory_group_failed`
  drops the DECLARING FILE'S whole top-level from the enclosing hits
  (so the textually-declaring site never joins and the flag computes
  true, destroying the discriminator); recording is per-compilation-
  unit. Disposition: the F2 walked-sites flag computation is
  implemented as a DEFENSIVE branch with NO dedicated cell (the §15
  cell-7 precedent: "NOT deterministically constructible — no
  dedicated cell"), recorded here with the mechanism that would
  construct it (an unprobed javac error-recovery gap in a poisoned
  tail group) as the boundary.
- **R2-F2 → T6 (MAJOR, signal respecified):** the member-absence
  predicate mis-classifies the THIRD state — member PRESENT with
  `jvmDescriptorFromMember` empty (the R2 guarded binary-name
  abstention: javac correlates, the binary render is unprovable) —
  where producerDescriptor's TEXTUAL arm renders the descriptor with
  abstention NONE: exactly the S3 unproven-textual-descriptor class,
  constructible, and BOTH the specified and the old gate are silent
  there. The signal is redefined as the construction-site fact:
  "the outcome's descriptor was RENDERED BY producerDescriptor's
  TEXTUAL ARM" (the JavacDescriptorOutcome constructor change carries
  this flag; member-absent, no-index, and render-abstain all become
  instances). The abstention field stays untouched for the #62
  evidence channel. Scope: 9 construction sites (JavacAnnotationAccess
  x4 — the producer subset needing no signal; the 5
  CandidateMetadata/`of` sites that do); the gate is the only
  abstention reader whose change is sanctioned.
- **R2-F3 → T5 (MINOR, deviation path pre-stated):** cell 22
  (groupCappedIndexMissDoesNotRefuteTheTextualChain) and the other
  degraded pins in AdvisoryTypeLookupTest exercise the CHANGED answer
  shape; they stay green only if merged sites == walk sites on their
  fixtures. The §4/PLAN-197-§6 deviation path is pre-stated: any such
  pin that drifts is a DISCLOSED, deliberate edit (the flag outcome
  on capped fixtures is nestedTypeUnverified=true either way — the
  chain was not confirmed — so only the site SET could differ; the
  RED run enumerates it).
- **R2-F4 → cell 25 (MINOR, re-derivation half specified):** the
  re-derivation arm's post-fix behavior is EMPTY → the textual verdict
  (ownership unproven — the arm derives BOTH the name decomposition
  and the sites from the stale hit's owner, so retaining the answer
  would keep spellings the current walk does not contain; abstention
  is the safe direction per AGENTS). Cell 25's second half asserts the
  resolved=false/textual-verdict outcome.

### §16 amendments (plan-review round 3, REVIEW_211_plan_13)

- **R3-F1 → cell 28 (MAJOR, decided):** the render-abstain state
  (correlated member, blank binary component → jvmDescriptorFromMember
  abstains → producerDescriptor's textual arm renders with abstention
  NONE) is an ADMITTED-CONSTRUCTIBLE equivalence class with a pre-fix
  wrong-DEFINITE that both the old gate and the round-1 predicate miss
  — per the plan's own precedent it gets a DEDICATED cell, not a
  defensive-branch hand-wave. **Cell 28:** a correlated producer
  member whose binary render abstains (the R2 guarded binary-name
  shape) + a user-supplied row matching the TEXTUAL descriptor + a
  resolved binding row — pre-fix DEFINITE, post-fix UNRESOLVED
  (the cell also settles R2-F2's constructibility claim empirically;
  if RED-time construction fails, the 26b defensive-branch disposition
  applies verbatim, disclosed in the RED message).
- **R3-F2 → T6 scope (MINOR, restated):** 11 `new
  JavacDescriptorOutcome(` sites total (the `of` factory,
  BoundedFrameworkModelCandidateMetadata :141/:143/:148/:190/:192/:200,
  JavacAnnotationAccess :121/:129/:132/:152). The gate-relevant arm is
  producerDescriptor ONLY (:190 index-rendered → flag=false, :192
  textual arm → flag=true — the only load-bearing assignments); the
  annotation-access sites, methodDescriptor's three, and the flag-off
  textual site :200 are gate-unreachable behind the :481 consumer
  guard (the flag is carried for honesty, never read there).
- **R3-F3 (INFO):** `JavacDescriptorOutcome.of` is dead code (zero
  references, main and test) — deleted in GREEN, behavior-neutral.
- **R3-F4 (INFO):** the base §16 T6 predicate text
  ("correlated-member presence", above) is SUPERSEDED by R2-F2's
  construction-site signal (REVIEW_211_plan_12) — this marker prevents
  an implementer reading only the base block from building the
  round-1 predicate round 2 proved wrong.

### §16 amendments (plan-review round 4, REVIEW_211_plan_14)

- **R4-F1 (MINOR, doc-only — the R3-F4 marker discipline extended):**
  THREE more superseded-text markers: (i) base T4's cell sentence
  ("site answer retained with the unverified flag") is SUPERSEDED by
  R2-F4 for the re-derivation arm (empty → textual verdict; cell 25's
  second half asserts that); (ii) base T5's fix sentence ("the chain
  UNVERIFIED") is SUPERSEDED by round-1 F2 (the flag is COMPUTED from
  the merged walked sites via declaresNestedChain — may be false);
  (iii) R2-F2's "9 construction sites" is SUPERSEDED by R3-F2 (the
  real count: 11).
- **R4-F2 (INFO — GREEN-message rider):** the new record field is named
  at the general semantic level (`textuallyRendered`) so the values
  carried at the gate-unreachable sites (methodDescriptor x3,
  JavacAnnotationAccess x4, the flag-off textual site) have a
  defensible meaning.
- **R4-F3 (INFO — GREEN-message rider):** RESOLUTION-211:199-202's
  "R1 wrong-DEFINITE class is CLOSED by the certainty cap" is accurate
  only once §16 T6 lands — the GREEN message states the sentence is
  backed by the §16-strengthened gate, not the §14 gate as originally
  worded.

## 17. Owner round 3: the six remaining threads (2026-12-09 pass)

Four §15 threads (B5a1Z, 7O5T, 7O5t, 7O56) remain unresolved by the
bot while our receipts stand (verified: the pinning cells are green at
HEAD in this round's four evaluation runs; the receipt table §15 with
per-thread commits and cells is unchanged). No new action exists for
them; the pass re-plies receipts only if the bot persists.

Two new threads on our new T4/T5 code (both verified on the tree at
3579f98f):

- **T7 — B-CCrLT (MINOR, ACCEPT, quick win).** `reDerivedAnswer`'s
  `memberHit.get(0)` guards only the FIRST cached hit: if both
  duplicate `A$B` declarations declare `C` and the first hit's file
  is deleted while the second survives, the guard rejects the answer
  entirely — the caller receives nothing for a chain a current
  declaration supports. Fix: filter the `memberHit` candidates by
  `walkedFileByPath()` membership FIRST, then select; return empty
  only when no usable candidate remains (CodeRabbit's suggested
  direction verbatim). RED cell 29: the cell-25b fixture with the
  chain declared in BOTH duplicate files — pre-fix post-deletion
  resolve is empty (wrong); post-fix the surviving hit answers
  present-and-verified.
- **T8 — B-CCrLd (MINOR, ACCEPT, the content-staleness half).**
  Deeper staleness than existence: a cached MEMBER hit whose file
  still EXISTS but whose CONTENT changed so the nested type is no
  longer declared still passes the T4 file check and confirms the
  chain (`nestedTypeUnverified=false` for a type the current source
  does not declare). Fix (CodeRabbit's suggested direction): the walk
  is the site-truth source, so the CHAIN CONFIRMATION grounds in the
  current walked source — a `memberChainHits` confirmation counts
  only when at least one merged current site passes the same
  `declaresNestedChain` check `chainUnverified` applies. A
  content-stale hit degrades to UNVERIFIED (the flag set, the
  enclosing sites retained — the §16 T5 answer shape), never a
  fabricated confirmation; a full content-index rebuild stays the
  recorded follow-up (its cost is the plan-accepted cache lifetime).
  RED cell 30: the cell-25b fixture variant where the deleted file is
  REWRITTEN (file exists, content no longer declares C) — pre-fix
  present-and-verified (wrong); post-fix present with
  `nestedTypeUnverified=true`.

Order: T7 (mechanical) then T8 (the shared confirmation grounding).
The healthy path is byte-identical: a current-walk memberChainHit
whose file is current content also passes `declaresNestedChain`
(measured: the cell-25b warm assertion and every §13 cell assert
flag=false on exactly that shape).

### §17 amendments (plan-review round 1, REVIEW_211_plan_16)

- **F1 → T8 (MAJOR, DUAL-ARM).** The fix as scoped could not turn
  cell 30 green: the c25b-variant query reaches the RE-DERIVATION arm
  (deriveQuery splits `demo.A$B$C` at the first `$`; topLevel
  `demo.A` resolves no record), where the flag is hardcoded `false`
  and `memberChainHits` never runs — the §16-F1 arm-scope class
  again. T8 grounds BOTH confirmation surfaces: the main arm's
  `memberChainHits` AND the re-derivation arm's selected hit — after
  owner re-derivation, the flag computes via `declaresNestedChain`
  over the merged current ownerSites with (owner, the derived nested
  segments), replacing the hardcoded `false` (the §16 T5 answer
  shape; sites retained). Cell 30 green both ways: the retell fails
  on the stale content → flag true; cell 29 unaffected (the survivor
  retells C → present-and-verified).
- **F2 → cell 29 (MAJOR, construction pinned).** The deleted file is
  the one whose cached hit resolves FIRST — the build order is
  absolute-path-lexicographic (`AdvisoryJavacIndex.build` sorts units
  by path; `resolve` returns build order), so the MAIN duplicate's
  hit is `get(0)`: delete the MAIN duplicate, keep the TEST one (the
  mirror of c25b's deletion; mirroring c25b verbatim produces NO red
  — the surviving main hit would be `get(0)` and the T4 guard
  passes). The RED-time probe verifies the resolve order per the
  constructibility-note precedent.
- **F3 → T8 boundary (MINOR, recorded).** Post-T8, an index-confirmed
  chain clears the flag only when a merged current site TEXTUALLY
  retells it (the walk's declaration tree gains veto power over javac
  confirmations). Corpus-measured, not structural: a javac-decoded
  but textual-opaque shape (a unicode-escaped NESTED NAME — javac
  canonicalizes post-decode, the textual extractor records the
  escaped spelling, the CR-M6 divergence family) flips flag
  false→true. Direction safe (degradation with sites retained —
  abstention per AGENTS); every flag=false fixture in the corpus
  retells (verified round-1: cells 12/13/19/20/21 direct, through one
  intermediate, or `$`-named; 14/18 assert true; 16 trivial-null).
  Recorded as the retellability narrowing; no dedicated cell (the
  shape has no flag=false fixture to post-pin).
- **INFO-verified**: the four §15 receipts stand (8/8 pinning cells
  green at HEAD; 7O5T/7O5t/7O56 are `isOutdated` anchored pre-REFACTOR
  — the replies note the anchors moved with REFACTOR_211_04); the
  content-freshness premise verified at the code level
  (`SourceMetadataScannerFileExtracts.CACHE` re-extracts on changed
  content — the walk's declaration tree reads the CURRENT bytes; the
  only stale surface is `ADVISORY_CACHE` itself, exactly what T8
  targets).

### §17 amendments (plan-review round 2, REVIEW_211_plan_17)

- **F-R2-1 → cell 30 (MAJOR, doc-only, construction pinned — the F2
  class).** "The cell-25b fixture variant" was ambiguous: the
  both-duplicates-declare-C variant (built for T7's cell 29) leaves
  the OTHER duplicate still declaring C after any one rewrite — the
  post-fix retell passes there, flag=false, present-and-verified
  (which is then the CORRECT answer: a current declaration exists);
  cell 30 cannot go red on it. Cell 30 builds on the COMMITTED c25b
  shape (C declared ONLY in the TEST duplicate) and rewrites that
  duplicate to `class A$B {}` so NO current site declares C: pre-fix
  the cached hit (file current, content stale) confirms with the
  hardcoded false; post-fix the retell fails on every merged site —
  present with `nestedTypeUnverified=true`.
- **F-R2-2 (INFO, residual rider).** The F1 retell grounds the NESTED
  CHAIN but not the OWNER top-level spelling (joinedSites validates
  file existence, not content): a rewrite that removes the top-level
  `A$B` itself still yields a present answer whose typeName no
  current site declares (flag=true — the safe direction, strictly
  better than the pre-F1 hardcoded false). Recorded inside the
  already-documented "full content-index rebuild" follow-up as the
  retell's remaining stale surface.

### §17 amendments (plan-review round 3, REVIEW_211_plan_18)

- **F-R3-1 (MINOR, doc-only).** The F-R2-2 example overstated the
  single-rewrite case: in the c25b-derived two-file geometry,
  rewriting only the test duplicate away from `A$B` leaves main's
  site still declaring the typeName — the answer's `typeName` IS
  declared (only the derived nested spelling is stale, correctly
  covered by the flag's retell). Qualify the clause: "a rewrite that
  removes `A$B` from EVERY current site still yields a present
  answer whose typeName no current site declares (single-file
  removal in the two-file geometry leaves the other declarer — the
  flag still computes true)." Same discipline as the R4-F1 marker:
  keeps the content-rebuild follow-up rider correctly scoped.
  Everything else verified sound this round (T7's get(0) guard, the
  F2 ordering pin, F1's dual-arm implementation surfaces, cell 30's
  committed-fixture construction, the T8-T5 branch identity, the F3
  corpus claim, and the §16/§17 cross-consistency with the committed
  cells).

## 18. Owner round 4: the three standing threads — closure evidence

The three unresolved §15 threads whose fixes landed in GREEN_211_03/04
are re-verified at the current HEAD `e95b7747` with fresh runs:
`JavacMainMethodAuthorityTest` 23/23 and `AdvisoryTypeLookupTest`
48/48 — every pinning cell inside them green (the targeted run also
confirmed both a1Z pinning cells 2/2). No code change is required by
any of the three; the plan records the closure evidence for the
inline replies:

- **a1Z** (commented-out main): the D14-1 shared-seam declaration
  window (`declaration_window_mismatch`) abstains the fake candidate
  at the correlation seam for every consumer; cells 11 and 23 pin.
- **7O5T** (exact indexed top-level name): reDerivedAnswer's
  exact-name-first on the raw query; cell 16 pins.
- **7O5t** (mixed spellings): candidateSpellings' binary-normalized
  query + owner-hierarchy re-derivation; cell 21 pins.

The resolving action is CodeRabbit's analysis pass (rate-limited at
press time); the receipts are re-posted pointing at this section.

## 19. The §18 closure-evidence round (the review that caught the receipts)

The closure-evidence adversarial review REFUTED §18's causal claim:
CodeRabbit did NOT stall on a rate limit — its 02:55Z analysis
replies on all three threads document concrete still-open sub-cells,
each verified at HEAD by the review. §18's "no code change required"
is corrected here; the honest state and dispositions:

- **F1 (honesty, doc).** §18 amended: partial-closure framing; the
  three open cells enumerated below; CodeRabbit's refusal recorded.
- **F2 (a1Z cross-file window — probe-measured GREEN, cell 31).**
  `withinDeclarationWindow` compares only the per-CU startOffset, but
  the corridor to a cross-file same-named-type member requires a
  DUPLICATE top-level declaration — a compile error before the window
  is reached (probe cell 31: a padded duplicate `class App` in a
  second file with its `main(int n)` at a numerically-overlapping
  offset — the fake candidate does not correlate, green at HEAD).
  Recorded as a boundary pin with the mechanism; NO file-identity
  change (the corridor is closed upstream; adding file identity to
  the window would be dead-defensive code — recorded as the
  follow-up IF javac ever tolerates cross-unit duplicates).
- **F3 (7O5T owner-present precedence — code fix + one sanctioned
  pin edit).** With BOTH the enclosing `demo.Outer` (a nested Inner
  chain) and a top-level `demo.Outer$Inner` declared, the javac
  answer picks the split-owner branch and DISCARDS the exact
  TOP_LEVEL declaration — diverging from deriveQuery's documented
  walk-side precedence (the exact name wins; a `$` is a legal
  identifier char and a top-level `class A$B` is keyed whole).
  Degradation-only harm (unverified, sites retained), but the
  coherence fix is to MIRROR the walk-side rule: in `answer()`, an
  exact TOP_LEVEL resolve of the raw query answers BEFORE the
  enclosing-hit/split-owner branch. **Cell 14 — an EXISTING test —
  is thereby legitimately flipped** (it pins the contested outcome
  per the review's reading of its own comment; this plan explicitly
  sanctions that single pin edit; flag-off unchanged). Its current
  unicode-divergence intent is preserved in the cells that remain
  its subject (the walk/hint divergence is pinned elsewhere via
  cell 12/13 shapes) — the REFACTOR-era comment on cell 14 is
  corrected in the same commit.
- **F4 (7O5t multi-segment packages — code fix + new cell 32).**
  `candidateSpellings` keeps only the FIRST dot (the
  single-package-segment assumption): `com.demo.Secondary.Middle$Leaf`
  normalizes to `com.demo$Secondary$Middle$Leaf`, hitting neither key.
  Fix: generate a candidate for EVERY split point (each dot in turn
  kept as the package/type boundary, rest `$`-joined) — the
  exact-map lookup safely discards wrong candidates. Harm today is
  abstention (safe direction), but the AGENTS boundary rule demands
  closing the cell. Cell 32: a two-segment-package fixture
  (`com.demo.Secondary` declaring `Middle$Leaf`) resolving through
  the normalization.

### §19 amendments (plan-review round 1, REVIEW_211_plan_19 — a BLOCKER that reverses F2's disposition)

- **R19-1 (BLOCKER) — F2 FLIPPED: the cross-file corridor is OPEN.**
  Cell 31's green was path-order-accidental geometry: javac's
  duplicate handling kills the LATER-ENTERED unit's members, so with
  the duplicate-named class in the file sorting FIRST and the fake
  candidate's file sorting LATER, the correlation group's surviving
  members all live in the FOREIGN file, and the killed unit's own
  member cannot reject the fake same-file — the window passes on the
  foreign member's numerically-overlapping per-CU offset, and a
  business-level probe measured **flag-on = 2 classic facts (one
  fabricated for the commented-out declaration), flag-off = 1** at
  HEAD. The wrong-DEFINITE primary bug class, live. F2 is redesigned
  as a RED-FIRST CODE FIX in the shared correlation seam: the
  correlation group (correlatedWithIndex) restricts members to the
  owner entries whose FILE equals the candidate's file
  (absolute-normalized; MemberInfo carries no file, so the identity
  threads through the group construction). New RED cell 33: the
  MIRRORED fixture (duplicate file sorting first) — business-level
  no-classic-fact-both-flags + seam-level abstention; cell 31 gains
  the abstention-CODE assertion; the mirrored cell is JDK-lane-pinned
  (the enter-order behavior measured on ambient JDK — the RED run
  re-verifies under the pinned lane JDK). Blast radius (stated per
  the scan-global rule): the fix closes the corridor for EVERY
  D14-1 consumer (descriptors, producer types, injection shapes,
  bijection).
- **R19-2 (MAJOR) — the blocking-layer wording corrected:** even in
  the closed orientation the window IS reached and fires
  (same-file mismatch); the compile error's actual effect is MEMBER
  NON-RECORDING on the later-entered unit. All probed manifestations
  enumerated: public-duplicate-in-misnamed-file (cell 31 — closed
  orientation), non-public duplicate, duplicate across two source
  roots — all OPEN in the mirrored order; padding-independent
  (0/1/12/100-line paddings identical).
- **R19-3 (MAJOR) — F3 sites/join semantics pinned (the arm-scope
  failure family, fourth instance):** the new exact-first branch's
  sites = `mergeSites(sites, joinedSites(exact))` (NOT the
  reDerivedAnswer single-join — walk-keyed sites survive degraded/
  duplicate fixtures); an exact hit whose join comes up empty
  (stale-deleted file) FALLS THROUGH to the enclosing branch
  (never returns empty — the round-1 class the plan has hit in §16
  and §17).
- **R19-4 (MINOR) — reDerivedAnswer's own exact check becomes dead:**
  DELETED (the R3-F3 dead-code precedent), disclosed in GREEN.
- **R19-5 (MINOR) — F3 rationale corrected:** the walk-side
  exact-first is WALK-KEYED (primary types only) — a secondary
  literal top-level SPLITS walk-side; the index-side exact-first
  EXCEEDS the walk rule on that shape (the A10 recovery direction,
  cell 16), it does not mirror it. Cell 14's flip rests on the
  COHERENCE principle (one precedence rule across both authorities),
  not on a false mirror claim. Preservation cells NAMED correctly:
  the walk/unicode-divergence pins are cell 17 (escape-spelled
  package) and the §7-cell-6 recovery fixture — cells 12/13 contain
  no unicode fixture (the §19 text was wrong). a0l's ownership
  intent stays pinned by cell 18 + memberChainHits' canonical check
  (verified unaffected).
- **R19-6 (MINOR) — F4 arithmetic specified:** for each boundary dot
  i (dots 1..i KEPT too), replace dots i+1..n with `$`; order
  raw-first then boundary-dot rightmost-backward; empirical probes
  pre-committed for empty component, single char, trailing dot,
  double dot (the AGENTS boundary rule — never inspection). The
  widened reDerived memberHit set's get(0) ambiguity recorded as the
  extension of §15's get(0) INFO note (double-existence fixtures
  remain unconstructible for a wrong-existence answer).
- **R19-7 (INFO) — cell 32 assertion decided:** the real CHAIN
  `Middle { Leaf }` (not a literal member) — the cell pins the full
  `unverified=false` recovery through the fixture-com multi-segment
  normalization.

### §19 amendments (plan-review round 2, REVIEW_211_plan_20)

- **R20-1 (MAJOR — design confirmed exact, implementation guard-rails
  recorded).** The R19-1 file-identity design verified on every axis:
  identity = the CANDIDATE'S file at group construction (zero API
  change; the in-repo key precedent is
  JavacMainMethodAuthority.ownerResolvedInOwnFile); the bijection is
  covered by construction (it consumes the group); single-file
  behavior byte-identical (the killed duplicate unit records ZERO
  members pre-fix as well — the filter is a no-op except in the open
  orientation); no existing cell pins cross-file group spanning
  (impossible: cross-file duplicates are compile errors). GUARD-RAIL:
  do NOT add a shapeIsUsable filter to the group — both duplicate
  copies are duplicate-FLAGGED, so a usable-filter would empty cell
  31's same-file group and change the real main's standing pins; the
  bare file-equality wording is exactly right (stated here for the
  GREEN message).
- **R20-2 (MAJOR — cell 33's business assertion pinned).** The
  fixture's TEXTUAL content: NEITHER textual main is classically
  shaped (int-return main(String[] args) + void main(int n) — the
  textual ladder emits no classic fact for either), so the expected
  callee set is ZERO classic facts in BOTH flags post-fix (flag-off
  is fix-independent by construction — the flag-off ladder never
  consults the index; it doubles as the order-independence control).
- **R20-3 (MAJOR — the sibling seam dispositioned: annotation
  seam-B carries the SAME open corridor).**
  JavacAnnotationMemberLookup.lookup flattens
  index.members(typeName, memberName) with no duplicate/flag/file
  guard: in the mirrored geometry the surviving FOREIGN @interface
  member looks unique and a member shape can be DEFINITELY attributed
  to a usage whose owner's own declaration is the killed duplicate —
  same family as the R19-1 BLOCKER, reachable without the window, and
  OUTSIDE "every D14-1 consumer" (seam-B is not one). Disposition: a
  probe-measured RED cell (cell 34 — the mirrored duplicate
  @interface geometry, business-level via a @Foo(value=default)
  annotation-member fact path) closing with the same file-identity
  guard at JavacAnnotationMemberLookup's lookup; if the RED-time probe
  measures the corridor unreachable (the annotation flow's guard
  chain), the cell lands green-at-HEAD as the boundary pin with the
  measured mechanism disclosed (the RESOLUTION-202 precedent).
- **R20-4 (MINOR — F3's multi-entry exact arm pinned).** The new
  exact-first branch on a MULTI-entry (duplicate-flagged) TOP_LEVEL
  resolve FALLS THROUGH to the enclosing/split-owner branch — never
  get(0) (the §16/§17 pick-first failure family's last open cell).
- **R20-5 (MINOR — cell 33 pins the code).** The post-fix mirrored
  seam outcome is deterministically `member_absent` (the killed
  unit's group is empty); cell 33 asserts that CODE — strengthening
  the pin and guarding against a future javac behavior change
  surfacing as a cell failure rather than a silent corridor
  reopening. The enter order rests on units() sorted by Path.toString
  (deterministic within a temp root); the JDK-lane re-verification
  happens at RED.
- **R20-6 (verified):** R19-6's arithmetic confirmed (i ranges 1..n-1
  rightmost-backward; wrong-boundary candidates structurally
  non-keys); F2/F3/F4 mutually orthogonal; no other interactions.

### §19 amendments (plan-review round 3, REVIEW_211_plan_21)

- **R21-1 (MAJOR, doc-only — the R19-1/R20-2 fixture fork
  reconciled).** R19-1's measured numbers (flag-on 2 / flag-off 1)
  belong to the round-1 probe fixture (whose candidate file carried
  one textually-classic main); R20-2's pinned cell-33 content has no
  classic textual main. Cell 33's CANONICAL fixture, resolving the
  fork so the business assertion is neither failing nor vacuous:
  the CANDIDATE file declares an int-return `main(String[] args)`
  and the escaped-comment fake `void main(int n)` (both textually
  NON-classic); the DUPLICATE foreign file (sorting first) declares
  `public static void main(String[] args)` (classic). Expectations —
  RED: flag-on = 2 classic facts (the fake AND the int-return
  candidate both borrow the foreign member's classic shape through
  the open corridor; flag-off = 0 — the documented control,
  fix-independent by construction); GREEN: flag-on = 0 / flag-off =
  0. The seam-level assertion (correlated member PRESENT at RED,
  `member_absent` post-fix — R20-5's code pin) is the cell's second
  arm; both arms fail at RED by measurement. The round-1 probe's
  flag-off=1 is recorded here as the probe fixture's own content,
  superseded by the canonical cell.
- **INFO (verified, no action):** the seam-B guard threads through
  both callers' in-scope candidate file; the §19 fold convention is
  consistent with the earlier amendment blocks.
