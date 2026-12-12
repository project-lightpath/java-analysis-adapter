# PLAN-246 — Pre-existing seam debt surfaced during PR #242's review loop

> Round-1 adversarial review (model enmaas-anthropic/rits/zai-org/glm-5-3#high,
> 2026-12-11) folded: 1 BLOCKER, 4 MAJOR, 6 MINOR, 1 NIT. §A redesigned around
> a three-class boundary model and the trim-safe `\uE000` codepoint; §D got its
> concurrency spec; sequencing changed to A→B→F→C→D→E; all prose citations
> corrected. Review record: findings list archived in this section header and
> RESOLUTION-246 §0.

**Scope**: exactly issue #246's A–F checklist, on origin/main (`1b338df3`),
branch `issue-246-seam-debt`. This is the parallel-fix track; it deliberately
carries none of the #238 seed changes. **Boundary rule (verbatim, quoted in
every review reply and the PR body):** "Findings outside THIS issue's A-F
checklist are #243/seed scope — reply with the issue link, never fix in-PR."

**Primary reference**: pushed branch `issue-242-reference-material`
(`c0ad6dc3` on `91981f12` on `ef8399bd`) holds runnable validated
implementations of most items with RED-verified cells (K130–K147, z23c8/z23c10).
Port and verify — every piece re-derives its own RED cycle on THIS branch,
because main's seams differ from the reference branch's seed-changed seams
(e.g. main has no member-level injection gate; the reference's K134 premise
"the promoted branch admitted" does not exist on main — the fabrication paths
were re-derived and round-1-verified to fire on main for all three cells).

**Preflight receipts (read + verified anchors; pin-map updated in round 1)**:
- Sentinel root: `SourceMetadataScannerTextLayer16.computeTypeContaining:54-57`
  returns the bare string `"unknown"` for anonymous ranges. DIFFERENT channels
  that also spell `unknown` and stay untouched: `dynamicTarget`
  (TextLayer12:159-168, reflection unknown targets), path/status `unknown`s
  (CallEdge, DynamicFeature path, SootUpCallGraphExtractor,
  PrintPreparationDiagnostics).
- **Pin map for the sentinel's RENDER** (round-1 finding 1/10): the anonymous
  owner IS legitimately rendered into output today by two open-world
  observation channels, pinned in unit tests:
  (a) dynamic facts from reflection/proxy sites inside anonymous bodies:
  caller string `unknown#run` pinned at `JavaAnalysisAdapterTest.java:6987`
  and `:7001` — construction via `new MethodSymbol(typeContaining(file,
  offset), ...)` (`SourceMetadataScannerTextLayer18.java:43`,
  `SourceMetadataScanner.java:175`), rendered by
  `MethodSymbol.displayName()` into `ProviderFactNormalizer.dynamicFact:221`,
  `dynamicProxyEvidenceAttributes` (`BoundedFrameworkModelUtilities.java:
  101-107`), `SemanticCallFacts:114-115`;
  (b) javac abstention identities `unknown#member(arity)` via
  `JavacAbstentionEvidence.memberIdentity:75` (fed at
  `JavacMemberCorrelation.java:168,272`, `JavacFrameworkMemberLookup.java:56`,
  `FrameworkRouteValues.java:122`, `FrameworkBeanScanning.java:326,367`,
  `FrameworkInjectionScanning.java:78,134,171,265`) into
  `javacAbstentionMember`/`javacCallerAbstentionMember` attributes.
  These are open-world observations (UNRESOLVED facts/evidence): they must
  NOT be declined — declining would silently drop a real input (AGENTS
  visibility rule). JSON fixtures pin no sentinel (grep: only
  `unknown#unknown` callee at `e2e/late-loading/reflection:30` and
  `path: unknown` pins exist).
- Sentinel consumers with string checks on main: `lexicalOwnerNames`
  (TextLayer17:187 `!owner.equals("unknown")` — must become an
  `isAnonymousOwner` check, round-1 finding 6; both current consumers
  verified comparison-only and fail-safe for the marker, so the change is
  provisional-behavior-neutral, pinned by the §A boundary cell), plus the
  TextLayer15 FV6 enum-constant-body abstention prose.
- Audit denominator (round-1 finding 4, corrected): `typeContaining(`
  occurs 55 times / 22 files on main (≈52 real call sites; 1 comment, 2
  wrapper definitions); `MethodSymbol.owner()` direct readers: 19 uses, to be
  enumerated in the §A site table.
- Item B: main ALREADY has an enclosing-scoped
  `QuartzRegistrarSiteScanning.memberTypeShadowsImport` (z23c8/z23c10 pins
  exist in `FrameworkEntrypointFactsTest.java:5558/5593`) with the
  `$`-prefix containment test the reference's `ownerNestedInEnclosing`
  replaces; main LACKS the `canonicalAnnotationOccurrences`
  member-shadow guard, the `cdiProducerAnnotation` shadow guard, and the
  Quarkus-runner owner-scoped guard; `isArcVetoed`'s guard shape is present
  but fed by the literal-blind `maskAnnotationArguments` (K130 applies
  through item F).
- Item C: `INJECT_FIELD` (SourceMetadataScannerState:98-101) — group(1)
  captures annotations AND modifiers; group(2) = type; group(3) = name. The
  reference's `end(1)->start(2)` modifier slice is EMPTY (modifiers consume
  the tail of group(1), so `end(1) == start(2)`). Correct: split the regex so
  modifiers get their OWN group. Group references occur in exactly one
  consumer (`FrameworkInjectionScanning.fieldInjectionPoints`, groups 1/2/3)
  and one prose test comment (`JavacFrameworkAnnotationMigrationTest.java:
  1033`, text only, no group use); whole-match set is invariant under the
  re-split.
- Item D: `JavacMemberCorrelation.sameFileOwnerMembers:250-260` streams
  `index.type(ownerType)` members into a fresh List on EVERY correlated
  method; the name/kind/arity filter runs per call
  (`correlatedWithIndex:281-286`). `JavacSourceSymbolIndex.of(context)` is
  served from a shared `Collections.synchronizedMap(new WeakHashMap<>())`
  cache (`JavacSourceSymbolIndex.java:74-75,120-126`) — the §D memo must be
  thread-safe for parallel JUnit scheduling.
- Item F: `maskAnnotationArguments` (TextLayer07:111-135) is literal- and
  comment-blind on main; `hasModifier` (TextLayer12:81-82) runs
  `maskAnnotationArguments(stripComments(...))` (no literal mask);
  `FileExtracts.declarationMaskedSource:144-149` runs the literal mask AFTER
  the argument mask and feeds BOTH `methods()` and `constructors()`
  (`:188-196`); `ArcVetoScanning.isArcVetoed` masks arguments with no
  literal/comment chain. K130/K131/K135/K136 shapes all reach these anchors
  on main.

## §A — the `unknown` sentinel design root (priority)

**Design (a distinct marker value, consumed eagerly at THREE boundary
classes).** `computeTypeContaining` returns
`SourceMetadataScanner.ANONYMOUS_OWNER = "\uE000anonymous"` for anonymous
ranges instead of `"unknown"`, plus sharing helpers
`isAnonymousOwner(String)` and `displayOwner(String)` (renders
`ANONYMOUS_OWNER` back to the display spelling `"unknown"`).

**Marker value argument (round-1 findings 3+12)**: U+E000 (private use) is
NOT `Character.isJavaIdentifierPart` (no real class binary/name spelling can
contain it — JLS §3.8), is NOT ≤ U+0020 (any `String.trim()` the string may
pass through — e.g. `BoundedFrameworkModelUtilities.simpleName` — cannot
strip it into a new collidable string `"anonymous"`), and is NOT a codepoint
already used as an in-repo separator (unlike `\u0000`, which joins
`dynamicFeatureIdentity` and attestation visited keys). Boundary probes cover
trim/strip/isBlank empirically (AGENTS boundary rule: never verify by
inspection).

**Boundary class 1 — comparisons**: nothing to do. The marker fails every
name-comparison against any real type name (`equals`, set `contains`,
`startsWith`, `Map.get`, promotion-set membership, `file.typeName().equals`).
The K134/K144/K145 borrowing class dies codebase-wide without positional
per-arm checks. Abstention/decline is the safe direction per AGENTS.

**Boundary class 2 — DECLINE mints (bean-model facts; anonymous owners never
emit)**: every site that would render an anonymous owner into a bean-model
fact, candidate id, promotion entry, or witness key adds
`isAnonymousOwner(owner) → decline`. Known main-reachable decline mints from
preflight + round 1: `FrameworkInjectionScanning` field/method/constructor
arms (file-level gate only on main), `FrameworkEntrypointScanning.entrypointMethods`
mint + `isBeanDeclared`/`cdiBeanDeclared` paths, `AutoAddScopeTypesScanning`
promotion builders, `InheritedObserverScanning` witness members,
`FrameworkMainMethodScanning.emitMain` (`:46-50`),
`BoundedFrameworkModelCandidateMetadata:139`, `FrameworkBeanScanning`
producer-owner derivations, `QuartzRegistrarSiteScanning.typeInDeclaringScope`
(`:170-171`, comparison-fails-safe — verify, likely no code). Plus
`lexicalOwnerNames` (TextLayer17:187): filter becomes `!isAnonymousOwner(owner)`.

**Boundary class 3 — RENDER mints (open-world observations; keep emitting,
display alias)**: `MethodSymbol.displayName()` renders
`displayOwner(owner) + "#" + name`, and `JavacAbstentionEvidence.memberIdentity`
renders `displayOwner(owner) + "#" + name + "(" + arity + ")"`. All pinned
outputs (`unknown#run` dynamic-fact callers, `unknown#member(arity)`
abstention identities) stay BYTE-IDENTICAL; `JavaAnalysisAdapterTest:6987/7001`
are NOT edited (sanctioned-edit clause does not trigger). Render aliasing
cannot resurrect decline-mint facts: those never construct.

**Completed-site-table gate (round-1 finding 4)**: the §A GREEN commit REQUIRES
the completed site table — every `typeContaining(` caller (55×/22 files),
every `MethodSymbol.owner()` reader (19 uses), every `memberIdentity` caller —
each row: reach/no-reach on main, boundary class, action. The table lands in
RESOLUTION-246 §A and is cross-checked by the k148 hygiene cell.

**RED baseline (cells ported from K134/K144/K145, re-derived for main and
round-1-verified to RED)**:
- `k134AnonymousInjectionFabricationDeclines`: real default-package class
  `unknown` (@ApplicationScoped, own `@Inject Helper` field) + a CANDIDATE
  `@ApplicationScoped` file with an anonymous `Runnable` body carrying
  `@Inject Missing`. Pre-fix: both mint — `unknown#helper` (real) and
  `unknown#missing` (fabricated). Post-fix: anonymous arm declines; real arm
  keeps its fact.
- `k144AnonymousObserverBorrowDeclines`: real `unknown` earns observer
  evidence via a canonical `@ConsumeEvent` method; an anonymous `@Observes`
  method in a separate file borrows it (gate at
  `FrameworkEntrypointScanning:474`). Post-fix: 0 borrowed; the real class's
  own listener keeps its fact.
- `k145AnonymousScheduleDoesNotMintOrPromote`: anonymous `@Scheduled` inside
  the real class `unknown` itself. Pre-fix: promotion builders record
  `unknown` AND the scheduled_task mint emits `unknown#phantom`. Post-fix:
  neither; the DECLARED control keeps both.
- `k148NoMarkerEverEmitted` (hygiene, round-1 finding 2): a fixture union of
  the three sentinel cells PLUS an anonymous-body reflection/proxy site PLUS
  an enum-constant-body member. Asserts: NO fact/evidence/candidate string
  contains U+E000, AND the anonymous reflection site still emits its
  `unknown#run`-shaped dynamic fact (open-world preservation), AND the
  enum-constant-body member's abstention identity still displays
  `unknown#member(...)`.
- Boundary cell `k149MarkerBoundaryProbes` (AGENTS boundary rule): classes
  named `unknow`, `unknown`, `unknowns`, `Unknown` coexisting in one scan
  with an anonymous body — each real class keeps its facts, the anonymous arm
  declines; PLUS string-arithmetic probes run-verified: `trim()`, `strip()`,
  `isBlank()` on the marker; marker vs `"unknown"`, `"\uE000"`,
  `"\uE000anonymousX"`, `"x\uE000anonymous"` (prefix/suffix OVERLAP shape).

**Mutation receipts**: mv-A (marker→`"unknown"`) reds exactly
{K134,K144,K145}; mv-A2 (delete a decline-guard row, e.g. the entrypoint arm)
reds exactly its owning cell — proving each row is load-bearing.

**Interaction with B**: B's guards take owner names as arguments; the marker
can ARRIVE as an owner argument (e.g. `ArcVetoScanning:83` passes a
`typeContaining` owner) and is safe there because the enclosing resolution
iterates declared `TypeInfo`s, never anonymous ranges. Verified in the §B
review round with a dedicated probe in k149 (veto guard with a marker owner).

## §B — member-type-shadows-import family (port)

1. `SourceMetadataScannerTextLayer12.memberTypeShadowsImportFor(file,
   simpleName, ownerTypeName)` — the ENCLOSING-CHAIN-SCOPED guard (verbatim
   reference semantics: member-only, local-excluded via `isLocalType`,
   enclosing = innermost containing declared type, shared shape with main's
   existing quartz helper) + `ownerNestedInEnclosing(file, ownerTypeName,
   enclosingName)` — POSITIONAL containment (declaration-span containment,
   left-edge inclusive for `owner == enclosing` self-containment); the
   name→declaration resolution must be UNIQUE — ZERO or MULTIPLE matches are
   UNRESOLVABLE and fail closed to the `$`-prefix test (the decline-safe
   direction), which handles the K147 `Repo$X`-named-top-level shape.
2. Re-point `QuartzRegistrarSiteScanning.memberTypeShadowsImport`'s
   containment test to `ownerNestedInEnclosing` (deleting the `$`-prefix
   string test); its existing callers (receiver arm, arm-B superclass
   resolution, `ArcVetoScanning`, `QuartzJobRegistrationScanning`,
   `InheritedSuperclassResolution` — five roles, four call sites) keep
   verdicts; z23c8/z23c10 stay green. The K90 local-class discipline
   comments carry over verbatim.
3. Thread `ownerTypeName` into `canonicalAnnotationOccurrences` (null owner =
   guard SKIPPED, the recorded wrapper residual — `canonicalAnnotation` and
   `canonicalSpringAnnotationOccurrences` wrappers pass null and keep
   pre-fix behavior); the Quarkus entrypoint/injection call sites pass the
   declaration-start-normalized owner. Full main caller set (round-1
   verified): FES, ArcVeto, ConfigurationLayer, RepositoryLayer,
   AutoAddScopeTypes, InheritedObserver + the two wrappers.
4. `cdiProducerAnnotation(file, ownerTypeName, block)` shadow guard:
   `memberTypeShadowsImportFor("Produces", ownerTypeName)` OR (wildcard CDI
   importer AND a TOP-LEVEL `Produces` declaration — `anyMatch`, the DDbGR
   inversion pin K143).
5. `FrameworkMainMethodScanning` Quarkus-runner arm: owner-scoped
   `memberTypeShadowsImportFor(file, "Quarkus", runnerOwner)`.

**Cells (RED on main — main's `canonicalAnnotationOccurrences` has NO
member-shadow guard (`TextLayer12:60-69`), `cdiProducerAnnotation` none
(`:83-91`), the quartz containment is the `$`-prefix string test)**: K133
(member `@interface Scheduled` shadows import → neither schedule nor
promotion; the class's own `@Observes` declines without promotion evidence),
K142 (member `@interface Produces` namesake → no producer candidate), K143
(wildcard producer EMITS + top-level namesake declines — the inverted-guard
twin), K147 (`Farm$X` top-level producer resolves; genuinely-nested namesake
inside `Farm` declines), z23c8/z23c10 (regression pins through the
containment-test swap). Mutation receipts: mv-B1 (remove the
`canonicalAnnotationOccurrences` guard conjunct) reds exactly {K133};
mv-B2 (remove cdiProducerAnnotation guard) reds exactly {K142,K143,K147-arm2};
mv-B3 (revert containment to `$`-prefix) reds exactly {K147-arm1}.

## §C — static/final injected-member contract (CDI 4.1 §3.6)

1. `INJECT_FIELD` regex: split group(1) into (1) annotations and (2)
   modifiers
   `(?:(?:public|protected|private|static|final|transient|volatile)\s+)*`
   (type→(3), name→(4); the stray `;` noted in round-1 finding 9e removed).
   Update the single consumer's group indices. This fixes the KNOWN OPEN
   DEFECT (modifiers live INSIDE group(1); the reference's `end(1)->start(2)`
   slice was empty).
2. `fieldInjectionPoints`: decline when `hasModifier(matcher.group(2),
   "static"|"final")` — for EVERY owner (top-level baseline convergence with
   the merge-base DFTIp note, recorded in RESOLUTION-246).
3. `methodInjectionPoints`: port the static-method skip
   (`hasModifier(method.annotationBlock(), "static") → continue`).

**Cells**: K146 verbatim (static field / final field / static initializer
method decline; instance field + instance initializer method EMIT —
controls). Probes: no-modifier field (empty group(2)); multiple modifiers.
Mutation: mv-C (remove the two declines) reds exactly {K146}.

**Boundary probes**: empty modifiers group, `static transient` chain, `final`
with initializer `= null;` slicing — scratch probe run before commit.

## §D — correlation perf: name/kind/arity index (DFTIz)

`sameFileOwnerMembers` streams and copies per correlated method. Fix: build
the group index ONCE per scan — a map
`Map<fileIdentity+ownerType, Map<name + '|' + kind + '|' + arity,
List<MemberInfo>>>` constructed lazily on first use and memoized per
`JavacSourceSymbolIndex` instance (the scan-scoped identity).
**Thread-safety spec (round-1 finding 5)**: the memo is a
`ConcurrentHashMap` populated via `computeIfAbsent` (JUnit parallel
scheduling; `JavacSourceSymbolIndex` itself comes from a shared synchronized
WeakHashMap); each group `List<MemberInfo` is built ONCE in the CURRENT
stream order and stored immutable — the error-type pre-count and the
`entries.size() != 1` ambiguity guards consume order-preserving lists, and
group order equality with the pre-index stream is pinned by
characterization. All verdicts preserved verbatim: same-file identity filter
first (R19-1), the error-type pre-count check, unique-owner ambiguity guards
for error-code attribution, the declaration-window discipline, the overload
bijection path (still receives a member GROUP from the index; its per-call
textual sibling resolution untouched), the `withSilencedEvidence`
build-failure suppression.

**Receipts**: characterization cells pin grouping equivalence: a fixture with
same-name/kind/arity overload groups spread across same-named types in two
files (the unique-owner ambiguity shape) keeps its exact abstention evidence
before/after (the existing correlation suite is the safety net); mutation
mv-D (per-call rebuild instead of index) must keep the suite green and is
recorded as reverted-perf. A timing receipt (1,000-observer-method walk,
wall-clock before/after, JDK 17) lands in RESOLUTION-246 as the
order-of-magnitude evidence.

## §E — remaining literal-blind keyword scans (audit only)

Audit — not a sweep. Prove by reading + scratch probes, record in
RESOLUTION-246: (a) `returnType(...)` scan — literal/comment blindness and
reachability; (b) `topLevelKeywordIndex` uses; (c) the FMS C-STYLE arm —
grammatical unreachability (re-verify the reference's recorded analysis;
re-run its wrong-side-both-ways redding claim as a scratch probe that is
DELETED afterwards, per the reference's K138 precedent — a deleted probe is
receipted in the resolution text, not the tree). Code changes ONLY if the
audit finds a LIVE blind path (then: RED cell first, same TDD gates).

## §F — the root mask chain transplant (decided: LANDS standalone)

Rationale (issue text): the swallowed `@Vetoed` case (K130) is a REAL
false-DEFINITE class, RED-verified on the reference branch — the internal
chain lets all ~9 remaining blind sites inherit the fix at the masker itself
(the recorded four-round site-scoped treadmill is exactly the failure class
AGENTS now names).

1. `maskAnnotationArguments` becomes
   `argMask(maskStringLiterals(stripComments(source)))` internally (the
   three steps 1:1-length, idempotent on own output, byte-identical for
   literal/comment-free input — the K131/K132 probe cells port). External
   chains at callers are redundant-but-harmless and stay (no churn of
   provenance prose).
2. `hasModifier` chain: `maskAnnotationArguments(maskStringLiterals(
   stripComments(...)))` (K135).
3. `FileExtracts.declarationMaskedSource`: literal mask BEFORE the argument
   mask. RED behavior on main (round-1 finding 7, wording corrected): an
   unbalanced `@c(` in a field-initializer literal desyncs the arg mask,
   blanks the declaration region, and the REAL method/constructor is NOT
   extracted (fabricated absence — an incomplete-scan defect; K131 asserts
   the method's scheduled_task fact EXISTS, failing on main; K136 asserts
   the constructor's `@Inject` parameter fact exists, failing on main).

**Cells (RED on main — preflight + round-1 confirmed)**: K130 (veto token
between two literals still vetoes — the false-DEFINITE dies), K131 (`@Scheduled`
method between two field-initializer literals EMITS), K136 (constructor
between trap literals EMITS), K135 (nested `static` modifier between
literal-carrying annotations survives `hasModifier`), K132 a/b/c
(idempotence, 1:1 length, literal-free byte-identity). Mutation: mv-F
(revert the internal chains) reds exactly {K130,K131,K135,K136}.

## §Gates, discipline, and sequencing

- TDD per AGENTS: RED → GREEN → REFACTOR → EVIDENCE commits per item,
  implementation order **A → B → F → C → D → E** (A first per the owner's
  direction; F BEFORE C by construction — round-1 finding 11: §F's
  `hasModifier` chain changes §C's modifier-probe inputs, so C is
  implemented and pinned under the FINAL hasModifier behavior, with the
  per-item `make adapter-test` gate re-verifying both; D after F so its
  equivalence runs on the final mask behavior; E last as the audit record).
- Gates after every item: `make adapter-test` (zero failures; serial
  fallback on this host via
  `JAVA_TOOL_OPTIONS=-Djunit.jupiter.execution.parallel.enabled=false`
  if memory-limited), `make java-lint` (digest-verified Temurin 17),
  `make adapter-coverage` (85% line floor) before the PR.
- Zero edits to existing tests except sanctioned cells folded per plan;
  enumerated sanctioned edits: `INJECT_FIELD` group renumbering touches no
  test; if a pinned expected-fact shifts due to §C/§F verdict changes, the
  affected fixture is a sanctioned edit listed in the review round;
  `JavaAnalysisAdapterTest:6987/7001` are NOT edited (§A render alias keeps
  them byte-identical).
- Adversarial review loop (owner directive): review subagents on
  `enmaas-anthropic/rits/zai-org/glm-5-3#high` — FULL-tree sweep per
  AGENTS: verify the round's fixes, re-hunt the fixed class codebase-wide,
  audit every prose claim in diff comments, probe fixtures for
  pins-nothing defects (canonical imports in the occurrence's own file).
  Loop until no actionable findings; a FRESH subagent each round. No
  merges without the owner's word.
- Pre-push: `@coderabbitai full review` on the PR; findings dispositioned
  with the boundary rule quoted; PR body declares the A–F scope up front.

## Confidence score

**0.80 (plan-sound after round 1, pre-run)**. Round 1 verified the RED-on-main
derivations for K134/K144/K145, the §B premises, the §C regex diagnosis, the
§F anchors, and the boundary/dependency hygiene; its §A redesign (render
boundary + `\uE000` + site-table gate) closed the BLOCKER and both audit
MAJORs, and §D's concurrency is now specified. Remaining open risks:
(1) item C's declination behavior must not break existing Spring
constructor-injection fixtures (possible legitimate `static`-adjacent
spellings — the run gates catch it, sanctioned-edit clause covers);
(2) the §A site table may still find a render/decline-mint site class not
anticipated (k148's expanded union backstops); (3) item E's audit may open a
new front (plan round 2+ re-scores); (4) the D timing receipt is host-noise
sensitive (order-of-magnitude, not percentage, evidence). Each converts to
cheap run-verified knowledge by the RED-first methodology before its GREEN
commit.
