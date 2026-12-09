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

**This PR makes javac the primary authority on the two remaining
declaration/member/signature surfaces where a textual answer decides a
FACT today — the classic-main shape gate and the advisory lane's type
answers — and converts every other textual member-shape residual in the
#197 inventory into a measured, documented residual with its defect
class and fail-closed alternative.** It also runs the post-slice-3/4
deletion audit: textual arms stranded dead by slices 3-4 are deleted
behavior-identically.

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
| A2 | Classic-main candidate existence | textual `methods()` discovery, no javac existence check | **FLIP (§3.2)**: `member_absent` declines the candidate |
| A3 | Launch-main shape (JEP 512) | javac (`JavacLaunchProtocol`), silent decline | unchanged |
| A4 | Proxy/producer JVM + comma-canonical descriptors | correlated member first; textual ladder on correlation decline (pinned) | **documented residual R1** (§5) |
| A5 | Producer bean type | correlated canonical return first; textual `resolveReferenceType` on decline | **documented residual R1** |
| A6 | Producer-signature / proxy-metadata descriptor matching | descriptor match on A4 values | **documented residual R1** (harm direction derived: misses, never wrong matches) |
| A7 | Reflection parameter-type match | javac disjunct + textual ladder | slice-4 surface; coordinate (§11) |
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
decline/flag-off path. What changes is that on correlated candidates
the ladder's documented residuals (multi-level inherited member types,
FLPATH-5124) stop producing wrong classic-main emissions — javac's
canonical parameter vector is the truth.

### 3.2 `member_absent` candidate decline (spike-measured)

A textual main candidate whose owner type resolves in a healthy index
but has no `main` method member of matching kind+arity is a textual
false attribution (e.g. a `main` declared in a LOCAL class: textual
`methods()` finds it, `typeContaining` attributes it to the enclosing
top-level type, and today's ladder emits a classic entrypoint fact for
a type javac knows has no main — the classic-arm twin of the launch
arm's j7c wrong-attribution guard). Decline follows the launch-arm
precedent: no fact, no diagnostic (invariant: no new
`scan.diagnostics()`); the decline is pinned by RED cells, not by a
diagnostic. The `withSilencedEvidence` guard already protects partial
indexes: a build-failed index returns the empty correlation (no
abstention), so the textual ladder keeps deciding.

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
  walk's `filesByIdentity` (real-path keyed).
- **Nested chains:** when the index is healthy, the nested-spelling
  verification uses the index's type nesting instead of
  `JvmDeclarationChains.declaresDirectChain`; divergence sets the
  EXISTING `nestedTypeUnverified` flag (fail-visible, never a
  fabricated confirmation). Index unhealthy → the textual chain check,
  unchanged.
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
  (flag-on vs flag-off fact IDs identical).

### 3.5 Post-slice-3/4 deletion audit (§11 protocol)

At rebase time: enumerate textual arms whose consumers slices 3-4
removed (expected candidates: route textual re-guesses if #209 flips
route values; bounded-model textual disjunct helpers if #210 flips
matching; `JavacAnnotationAccess` fallback arms if #210 takes them).
Delete only provably-dead code (zero remaining references,
`safe_delete` verification), as behavior-identical REFACTOR-class
commits under green gates. Also: `SourceMetadataScannerState
.ConstructorInfo` is orphaned today (zero production references,
`FrameworkInjectionScanning` uses its own private record) — deletion
candidate verified at implementation time. The "mostly deletion"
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
  WhileCleanSiblingUpgrades` pin exactly this). Defect class:
  non-canonical display spelling on UNPROMOTED features (TS6/TS9
  spelling-drift class) — the carrying facts (`DynamicFeature`
  proxy features, bean-candidate evidence) are never DEFINITE without
  independent registration evidence. Harm-direction derivation for
  the one DEFINITE-adjacent consumer (metadata descriptor matching,
  A6): metadata rows carry javac-derived, method-identifying
  descriptors; a wrong textual rendering therefore MISSES its row
  (conservative) — two different methods cannot share a descriptor,
  so a wrong match is not constructible. Fail-closed alternative
  (empty descriptor) measured to lose correct facts and break the
  pins — declined deliberately, with the derivation above recorded
  for review attack.
- **R2 — `JvmBinaryNames` textual-dialect rendering** stays: rule 1
  is already index-first (`TypeInfo.binaryName()`), rules 2-4 abstain
  rather than guess. Defect class: binary-name rendering when the
  index and file-set chains both abstain (guarded `$` spellings);
  fail-closed alternative: empty descriptor (loses the fact) —
  declined; the guard IS the abstention.
- **R3 — classic-arm ladder residuals on decline paths**: when the
  correlation declines, the #186 ladder (with its FLPATH-5124
  multi-level-inheritance residual) still decides. Defect class:
  wrong classic-main emission on doubly-inherited shadowed String in
  a comment-corrupted or multi-type file. Fail-closed alternative:
  decline the candidate (fact loss on shapes javac cannot attribute);
  declined — the ladder is javac-probed on its followed set, the
  unfollowed set is the documented FLPATH-5124 policy work.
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
documented display-spelling class (never wrong-DEFINITE, §5-R1
derivation); TS7's lost-overload-shapes and TS8's lost-constructor
shapes map to the bijection's fail-closed-to-textual (the shapes are
EMITTED textually rather than lost — the pins assert this); the
AN5 wrong-DEFINITE cell is the values/matching side (slices 3-4).
The classic-main wrong-emission class (this slice's flip target) has
no frozen-record cell — its RED cells are new business-level pins
(§7), which is the production-path re-measurement the AC asks for.

## 7. Pyramid invariant / control-objective tie

Business-level RED cells in a new `JavacMainMethodAuthorityTest`
(the slice-1/2 test-class precedents: fixture scaffolding,
`@Isolated`/`SAME_THREAD` flag discipline, one flag-on cell + one
flag-off golden per shape):

1. `correlatedClassicMainShapeFollowsTheIndex` — control: plain
   classic main, flag-on fact byte-identical to today (gate flip is
   invisible on agreeing shapes); flag-off golden identical.
2. `multiLevelInheritedStringShadowDeclinesUnderJavacAuthority` —
   the FLPATH-5124 residual closed: `class A { class String {} }`,
   `class B extends A {}`, `class C extends B { public static void
   main(String[] args) {} }` — today the ladder misses the two-level
   inherited `A.String` and emits a classic main for a main whose
   parameter is NOT `java.lang.String[]`; post-flip the correlated
   member's canonical vector (`demo.A$String[]`) declines it.
   (Constructibility probe at RED: if the ladder's single-level
   following happens to catch this shape, the cell degrades to the
   next-depth chain that escapes it and the commit message records
   the measured depth.)
3. `localClassMainIsNotTheEnclosingTypesEntrypoint` — §3.2: a main
   declared in a local class inside a method; today's textual walk
   attributes a classic main to the enclosing top-level type (wrong
   fact); post-flip `member_absent` declines it. Flag-off keeps the
   textual (wrong-but-golden) emission — the opt-out golden.
4. `memberAbsentDeclineKeepsLaunchArmSemantics` — the declined
   candidate never reaches the launch arm either (both arms decline).
5. `advisoryLookupAnswersFromTheIndexOnTextualKeyMiss` — §3.3
   recovery: escape-spelled package directive fixture; today
   `resolved=false`; post-flip resolved with javac-true typeName and
   walk-supplied sites. Index-unhealthy control keeps
   `resolved=false`.
6. `advisoryNestedChainVerificationFollowsTheIndex` — nested chain
   confirmed/unverified per the index when healthy; textual chain
   check when unhealthy.
7. `factIdsAreStableAcrossTheAuthorityFlip` — flag-on vs flag-off
   fact IDs byte-identical on the new fixtures (§3.4).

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

**S3 (design derivation, code-cited).** The R1 harm-direction
derivation (§5-R1): metadata descriptor rows are javac-derived and
method-identifying; `producerSignatureMatches` /
`BoundedFrameworkModelMetadataMatching` compare by equality, so a
wrong textual rendering misses (conservative) — a wrong match needs
two methods sharing one descriptor, which the JVM descriptor
dialect precludes.

## 10. Commit plan

PLAN_211_01 (this document) → adversarial plan-review round(s)
(REVIEW_211_plan_nn, findings folded here) → **WAIT for #209/#210
merges** → rebase + §11 re-verification → RED_211_01 (the §7 cells
failing, expected failure set stated) → GREEN_211_01 (minimal fix)
→ REFACTOR_211_nn (the §3.5 deletion audit, behavior-identical) →
EVIDENCE_211_01 (four-gate receipts) → REVIEW_211_nn implementation
review rounds to zero new addressable findings → PR → CodeRabbit
follow-up rounds per the #200/#208 precedent.

## 11. Integration protocol (post-slice-3/4 rebase)

1. Rebase onto post-slice-3/4 main; re-run S2 verbatim (crude flip,
   full suite) — any new failure names a slice-3/4 interaction and
   is dispositioned BEFORE RED.
2. Re-derive the §2 audit table rows A4-A7, R1 against the landed
   slice-3/4 code (their flips may have removed or renamed the
   textual arms this plan documents); amend §5 residuals to the
   post-rebase truth.
3. Run the §3.5 deletion audit on the rebased tree.
4. Boundary check with slice 4's landed `JavacAnnotationAccess`
   changes: the §3.1 gate must sit BEFORE their flipped arms, and
   the shared correlation call must not double-construct evidence.
5. Slice-3 route evidence channel: if routes gained an abstention
   channel, confirm no classic-main cell needs the same (R4 records
   the deliberate difference).

## 12. Confidence score

**0.82.** Raised by the spike measurements (S2's zero-failure full
suite is a strong behavior-preservation proof; S1's 12-failure
enumeration grounds the R1 disposition). Residual risks: (i) slices
3-4 are unseen — the §11 protocol mitigates but the audit table may
shift; (ii) the §7 cell-2 constructibility (ladder escape depth) is
probed at RED, not pre-flighted; (iii) the §3.3 advisory recovery
changes answers beyond decline sites (mirrors slice-3's
mirror-answer pattern) — its blast radius is bounded to the
advisory section but is measured only at RED; (iv) PMD GodClass on
`FrameworkMainMethodScanning` after the gate insertion (the #94
extraction precedent is the fallback); (v) the R1 harm-direction
derivation is code-cited but not probe-executed — offered to the
adversarial review for attack.
