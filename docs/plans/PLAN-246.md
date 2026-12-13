# PLAN-246 — Pre-existing seam debt surfaced during PR #242's review loop

> Round-1 adversarial review (model enmaas-anthropic/rits/zai-org/glm-5-3#high,
> 2026-12-11) folded: 1 BLOCKER, 4 MAJOR, 6 MINOR, 1 NIT. §A redesigned around
> a three-class boundary model and the trim-safe `\uE000` codepoint; §D got its
> concurrency spec; sequencing changed to A→B→F→C→D→E; all prose citations
> corrected.
> Round-2 (same model, fresh subagent): 3 MAJOR, 4 MINOR, 1 NIT folded — §C's
> modifier group must ALSO precede the annotations (regex anchors at `@`, so
> `static @Inject H f;` mints — empirically probed pre-fold); §A gains the
> generated-facts seam decline row; lexicalOwnerNames' change documented as a
> REAL de-collision verdict change with a k149 RED probe; memberIdentity
> site count corrected to 11; §D keys made record-shaped; dead-row
> disposition for sourceLineContains.
> Round-3 (same model, fresh subagent): 8 findings folded — §A
> generated-facts row DECIDED: the FV11-style positional gate (with
> declarationStart normalization) at generatedMethods() is THE form (the
> mint-side isAnonymousOwner alternative caught only implicit files, leaving
> the non-implicit generated+anonymous mint live); k148's generated arms get
> REAL RED directions (pre-fix they EMIT — the no-marker assertion alone was
> vacuously green); two §C probe-proven residuals recorded (interleaved
> annotations silently invisible; in-literal mint) with #243/seed boundary
> links; §B wrapper-residual manifestations enumerated; citations re-pinned.
> §C's both-sides re-split itself verified sound by a 22-shape probe
> (count/end/triple invariance, start monotone earlier, owner shift-safe) —
> probe deleted after receipt per the K138 discipline.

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
  `JavacAbstentionEvidence.memberIdentity:75` — 11 call sites (round-2
  corrected): `JavacMemberCorrelation.java:168,272`,
  `JavacFrameworkMemberLookup.java:56`,
  `JavacAnnotationMemberLookup.java:52` (round-2 addition),
  `FrameworkRouteValues.java:122`, `FrameworkBeanScanning.java:326,367`,
  `FrameworkInjectionScanning.java:78,134,171,265` — into
  `javacAbstentionMember`/`javacCallerAbstentionMember` attributes.
  These are open-world observations (UNRESOLVED facts/evidence): they must
  NOT be declined — declining would silently drop a real input (AGENTS
  visibility rule). JSON fixtures pin no sentinel (grep: only
  `unknown#unknown` callee at `e2e/late-loading/reflection:30` and
  `path: unknown` pins exist).
- Sentinel consumers with string checks on main: `lexicalOwnerNames`
  (TextLayer17:187 `!owner.equals("unknown")` — must become an
  `isAnonymousOwner` check, round-1 finding 6; round-2 finding 3: the change
  is NOT behavior-neutral — today the filter also drops a REAL default-package
  class `unknown`, and post-fix that class keeps its owner-local precedence in
  `lexicalTypeCandidates` (TextLayer21:139-152, owner-local → direct member →
  inherited member before same-package) — the INTENDED de-collision verdict
  change, pinned by a k149 RED probe: real `unknown` whose inherited member
  type namesake wins over a same-package namesake, RED on main in the
  wrong-resolution direction), plus the TextLayer15 FV6 enum-constant-body
  abstention prose.
- Audit denominator (round-1 finding 4, corrected): `typeContaining(`
  occurs 55 times / 22 files on main (≈52 real call sites; 1 comment, 2
  wrapper definitions); `MethodSymbol.owner()` direct readers: 19 uses, to be
  enumerated in the §A site table.
- Item B: main ALREADY has an enclosing-scoped
  `QuartzRegistrarSiteScanning.memberTypeShadowsImport` (z23c8/z23c10 pins
  exist in `FrameworkEntrypointFactsTest.java:5558/5593`) with the
  `$`-prefix containment test the reference's `ownerNestedInEnclosing`
  replaces; main LACKS the `canonicalAnnotationOccurrences`
  member-shadow guard (TextLayer12:49-61, main line numbers — round-2
  finding 6 re-cited), the `cdiProducerAnnotation` shadow guard
  (TextLayer12:69-77), and the Quarkus-runner owner-scoped guard;
  `hasModifier` runs `maskAnnotationArguments(stripComments(...))`
  (TextLayer12:63-67, no literal mask); `isArcVetoed`'s guard shape is present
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
preflight + rounds 1-2: `FrameworkInjectionScanning` field/method/constructor
arms (file-level gate only on main), `FrameworkEntrypointScanning.entrypointMethods`
mint + `isBeanDeclared`/`cdiBeanDeclared` paths, `AutoAddScopeTypesScanning`
promotion builders, `InheritedObserverScanning` witness members,
`FrameworkMainMethodScanning` main-candidates mint (`:46`/`:50`) + type-chain
(`:467`, comparison-class, fails safe — round-2 finding 8),
`BoundedFrameworkModelCandidateMetadata:139`, `FrameworkBeanScanning`
producer-owner derivations, and — the ROUND-2 FINDING 2 seam, DECIDED in
round 3 — the GENERATED-FACTS seam: **THE CHOSEN FORM is the FV11-style
POSITIONAL gate at `generatedMethods()`
(`SourceMetadataScannerFrameworkLayer00:220-231`), carrying FV11's
`declarationStart` normalization** (`FrameworkRouteScanning:112-115`
precedent; the seam renders owner by DIRECT CONCAT at
`BoundedFrameworkModelGeneratedFacts:51-52,65`, no
`MethodSymbol.displayName` alias — the marker would leak into a
DEFINITE-capable fact). Round-3 finding 1: the alternative mint-side
`isAnonymousOwner(factOwner)` form catches only IMPLICIT files — `factOwner`
(`SourceMetadataScannerReflectionLayer00:171-173`) is position-blind for
non-implicit files, so a NON-IMPLICIT generated file with an anonymous-body
member still mints `Gen#run` (a fabricated member name on a real type,
DEFINITE-capable) under that form. The positional gate declines BOTH shapes
— a REAL verdict delta for non-implicit generated files beyond the sentinel
goal, recorded in RESOLUTION-246 §A as part of this row. Plus
`QuartzRegistrarSiteScanning.typeInDeclaringScope` (`:170-171`,
comparison-fails-safe — verify, likely no code) and
`ServiceLoader`/`QuartzJobRegistrationScanning`/route scanning (documented
NO-REACH rows: route gated by FV11; Quartz iterates declared types only;
ServiceLoader CallEdge owners are Soot-derived binary names). Disposition the
DEAD row `SourceMetadataScannerTextLayer06:34 sourceLineContains` (zero
callers on main, round-2 finding 7b). Plus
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
- `k148NoMarkerEverEmitted` (hygiene; round-1 finding 2, rounds 2-3 hardened):
  a fixture union of the three sentinel cells PLUS an anonymous-body
  reflection/proxy site PLUS an enum-constant-body member PLUS TWO
  generated-file arms — an IMPLICIT-CLASS (compact) generated file and a
  NON-IMPLICIT generated file, each with an anonymous-body method (round-3
  finding 2: the arms' RED direction is the DECLINE — pre-fix the generated
  seam EMITS, `unknown#run`-shaped for the implicit arm, `Gen#run` for the
  non-implicit arm; the no-marker assertion alone is vacuously green
  pre-fix; k148 owns the mv-A2 receipt for the generated row) — with a
  documented NO-REACH row for ServiceLoader (Soot-derived call-edge owners,
  no test arm needed). Post-fix asserts: NO fact/evidence/candidate string
  contains U+E000, the anonymous reflection site still emits its
  `unknown#run`-shaped dynamic fact (open-world preservation), the
  enum-constant-body member's abstention identity still displays
  `unknown#member(...)`, and BOTH generated anonymous-body arms decline.
- Boundary cell `k149MarkerBoundaryProbes` (AGENTS boundary rule): classes
  named `unknow`, `unknown`, `unknowns`, `Unknown` coexisting in one scan
  with an anonymous body — each real class keeps its facts, the anonymous arm
  declines; PLUS the lexicalOwnerNames de-collision probe (round-2 finding 3):
  real default-package `unknown` whose INHERITED member type wins over a
  same-package namesake through `lexicalTypeCandidates` precedence — RED on
  main in the wrong-resolution direction, GREEN post-fix; PLUS string-
  arithmetic probes run-verified: `trim()`, `strip()`, `isBlank()` on the
  marker; marker vs `"unknown"`, `"\uE000"`, `"\uE000anonymousX"`,
  `"x\uE000anonymous"` (prefix/suffix OVERLAP shape); PLUS the veto-guard
  marker-owner probe (§B interaction).

**Mutation receipts**: mv-A (marker→`"unknown"`) reds exactly
{K134,K144,K145}; mv-A2 (delete a decline-guard row, e.g. the entrypoint arm
or the generated-seam gate) reds exactly its owning cell (the generated row's
owner is k148) — proving each row is load-bearing.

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
   string test); its existing callers — four call sites, four roles
   (round-3 finding 7: the internal receiver arm
   `QuartzRegistrarSiteScanning:107`, `QuartzJobRegistrationScanning:155`,
   `ArcVetoScanning:83`, `InheritedSuperclassResolution:68`) keep
   verdicts; z23c8/z23c10 stay green. The K90 local-class discipline
   comments carry over verbatim.
3. Thread `ownerTypeName` into `canonicalAnnotationOccurrences` (null owner =
   guard SKIPPED, the recorded wrapper residual — `canonicalAnnotation` and
   `canonicalSpringAnnotationOccurrences` wrappers pass null and keep
   pre-fix behavior; ROUND-3 FINDING 6, manifestations enumerated: the
   residual leaves the K133-class false-DEFINITE live at the NULL-OWNER
   wrapper call sites — reachably `springComponent`
   (`SourceMetadataScannerTextLayer15:278-286`: a member-type
   `Service`/`Component` namesake keeps false-canonical resolution) and the
   Spring `@Bean` check (`FrameworkLayer00:171`: a `Bean` namesake alike) —
   each manifestation carries the #243/seed boundary link);
   the Quarkus entrypoint/injection call sites pass the
   declaration-start-normalized owner. Round-2-verified owner choices:
   `InheritedObserverScanning.observesMethodSignatureKeys` passes `typeName`
   (invariantly equal to each kept method's `typeContaining` — the loop
   pre-filters on it); `AutoAddScopeTypesScanning:37/:68` pass their
   in-scope `declaringType`. Full main caller set (round-1/2 verified): FES,
   ArcVeto, ConfigurationLayer, RepositoryLayer, AutoAddScopeTypes,
   InheritedObserver + the two wrappers.
4. `cdiProducerAnnotation(file, ownerTypeName, block)` shadow guard:
   `memberTypeShadowsImportFor("Produces", ownerTypeName)` OR (wildcard CDI
   importer AND a TOP-LEVEL `Produces` declaration — `anyMatch`, the DDbGR
   inversion pin K143).
5. `FrameworkMainMethodScanning` Quarkus-runner arm: owner-scoped
   `memberTypeShadowsImportFor(file, "Quarkus", runnerOwner)`.

**Cells (RED on main — main's `canonicalAnnotationOccurrences` has NO
member-shadow guard (`TextLayer12:49-60`), `cdiProducerAnnotation` none
(`:69-75`), the quartz containment is the `$`-prefix string test)**: K133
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

1. `INJECT_FIELD` regex re-split (round-2 finding 1 folded — the empirically
   probed hole): the regex anchors at `@`, so modifiers BEFORE the annotation
   (`static @Inject H f;`, JLS 8.3 permits any interleaving) sit OUTSIDE any
   annotation-following group and mint today — the probe ran against main's
   exact pattern and both the old group(1) and the round-1 re-split missed
   them. The new shape repeats the modifier group on BOTH sides of the
   mandatory annotation+ group: `(1)=leading modifiers`,
   `(2)=annotations`, `(3)=trailing modifiers`,
   `(4)=type`, `(5)=name`, with the trailing
   `(?:=[^;]*)?;` terminator RETAINED unchanged (round-2 finding 5:
   it is load-bearing for whole-match invariance — without it, for-loop
   headers match; "stray `;`" in the round-1 text referred to plan prose
   only). The annotation+ group stays mandatory, so the match language is
   unchanged — probe boundary shapes (`public @interface Foo`,
   `static void foo()`) before commit. `fieldInjectionPoints` declines when
   EITHER modifier group (1) or (3) carries `static`/`final` — for EVERY
   owner (top-level baseline convergence with the merge-base DFTIp note,
   recorded in RESOLUTION-246).
2. `methodInjectionPoints`: port the static-method skip
   (`hasModifier(method.annotationBlock(), "static") → continue`).

**Round-3 probe-proven residuals, recorded here so implementation reviews do
not re-find them (both are PRE-EXISTING on main and match-set-invariant under
the re-split; both are OUTSIDE item C's letter — #243/seed scope,
boundary-rule links recorded in RESOLUTION-246 §C)**:
- Interleaved annotations on one field (`@Inject static @Qual H f;`): the
  regex captures only the contiguous annotation run after the leading
  modifiers (`anns=@Qual`), `hasInjectionAnnotation` is false, and the field
  is silently never scanned — old and new alike. The AGENTS runtime
  visibility requirement is NOT satisfied by #246 (a docs record satisfies
  reviewers, not scan consumers) and remains DEFERRED to #243 with the
  boundary link — this paragraph documents the residual for review
  rounds, never as runtime coverage (§CR1 P7, CR-9).
- In-literal mint (`String s = "static @Inject H f;";`): `INJECT_FIELD`
  matches inside string literals (`FrameworkInjectionScanning:108` runs the
  matcher on raw `structuralSource`; §F's mask chains wrap other seams, not
  this matcher's input) — pre-existing. ROUND-4 precision: the
  `static`-spelled example itself DECLINES post-§C via the new modifier
  gate (leading modifier group captures `static`), so the LIVE residual
  class is the MODIFIER-FREE in-literal spell (`String s = "@Inject H f;";`)
  — probe THAT shape when testing the residual; do not misread the
  static-spelled decline as the class being closed.

**Cells**: K146 (static field / final field / static initializer method
decline; instance field + instance initializer method EMIT — controls) EXTENDED
per round-2 finding 1 with the leading-modifier spells: `static @Inject H
staticFirst;` and `final @Inject H finalFirst = null;` decline in the same
bean. Probes: no-modifier field (empty leading AND trailing groups);
`static transient @Inject` (both sides mixed). Mutation: mv-C (remove the two
declines) reds exactly {K146}.

**Boundary probes**: empty modifiers groups, leading/trailing/mixed modifier
chains, `public @interface Foo` and `static void foo()` non-field shapes
staying unmatched, `final` with initializer `= null;` slicing — scratch probe
run before commit (the round-2 probe that exposed the leading-modifier hole
is the precedent; deleted after receipt, per the reference's K138
discipline).

## §D — correlation perf: name/kind/arity index (DFTIz)

`sameFileOwnerMembers` streams and copies per correlated method. Fix: build
the group index ONCE per scan — a map keyed by RECORD-SHAPED composite keys
(round-2 finding 7a: no string `+`-concat keys — a `fileIdentity+ownerType`
string key is probe-bait for `+`-bearing paths; use a
`record OwnerKey(Path fileIdentity, String ownerType)` and
`record GroupKey(String name, String kind, int arity)`), mapping each
OwnerKey to `Map<GroupKey, List<MemberInfo>>`, constructed lazily on first
use and memoized per `JavacSourceSymbolIndex` instance (the scan-scoped
identity).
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

**0.87 (plan-sound after rounds 1-3, pre-run)**. Round 3 verified §C's
both-sides re-split by a 22-shape probe (count/end/triple invariance,
start monotone earlier, owner computation shift-safe, zero pinned fixtures
with leading modifiers), pinned k149's RED construction, re-verified every
§D citation, confirmed no decline path touches `scan.diagnostics()`
(no blast-radius messages required), and corrected the generated-facts
gate decision (FV11-style positional gate at `generatedMethods()` — the
mint-side form was position-blind for non-implicit files). Round 4 re-checks
only the round-3 folds (generated-gate form + k148 RED directions + the two
§C residual rows). Open risks: (1) the generated-seam verdict delta for
non-implicit generated files is a REAL behavior change whose RED cell must
fire pre-fix (k148 owns it); (2) item E's audit may open a new front;
(3) the D timing receipt is host-noise sensitive (order-of-magnitude
evidence). Each converts to run-verified knowledge by the RED-first
methodology before its GREEN commit.

## §CR1 — CodeRabbit round 1 on PR #247: the 14-thread disposition plan

**Triage**: all 14 threads read in full; each verified against current code
(untrusted-input discipline). 12 are VALID and in-scope (refinements or
regressions of #246's own changes, or item-letter completions); 2 are
test-fixture corrections. None are #243/seed scope (each cites machinery
this PR touched or an item's letter). Sizes: 9 quick wins, 4 heavy lifts.

### P1 (CR-1 FES:295 + CR-2 ConfigurationLayer:41) — class-header occurrences
use the ENCLOSING scope, not the class's own members

JLS 6.3: a member type's scope is the class BODY — the class's own
annotation header sits OUTSIDE it, so a member namesake does NOT shadow a
single-type import at class-header annotations. `coAnnotationsSatisfied`
(FES) and `springRepositoryBaseClasses` (ConfigurationLayer) currently pass
the class itself as the owner, so the class's own member namesake wrongly
rejects a valid class-header annotation (CR-1: a real @RabbitListener
entrypoint lost; CR-2: a valid @EnableJpaRepositories configuration
dropped — with the SimpleJpaRepository DEFINITE-selection consequence).

Fix: a HEADER-scoped variant `memberTypeShadowsImportForHeader(file,
simpleName, typeName)` — same iteration, but the containment test checks
only ENCLOSING scopes (owner-nested-in an ANCESTOR of the class, never the
class's own members: skip namesakes whose enclosing owner is typeName or
nests in it — for a top-level class nothing fires). Method-body/parameter
occurrences keep the current owner-scoped guard (K133's discipline
unchanged). Callers: coAnnotationsSatisfied passes
`memberTypeShadowsImportForHeader` view; springRepositoryBaseClasses'
class-block occurrence likewise (null-cover design not needed — a new
boolean parameter on the shared helper avoids signature churn:
`canonicalAnnotationOccurrences(file, owner, block, name, canonical,
headerScoped)` — single call-site set, all updated).

Cells: k150 — **harness pinned (round-2 fold 1): the RabbitHandler family
— class-header @RabbitListener + member @RabbitHandler with a same-CU
member @interface RabbitListener namesake, under
metadata("spring-listener-annotations")** (the E1b precedent at
FactsTest:3622; @EnableScheduling is NOT in the mechanism table —
coAnnotationsSatisfied returns EARLY on required.isEmpty(), so a cell
built on it would never read the header and stays vacuous — round-2
caught this): the @RabbitHandler entrypoint EMITS (RED on current tree —
the self-member namesake fires at the header today via the K133
left-edge shape, the co-annotation declines, the entrypoint is lost);
the method-level namesake twin still declines (K133 unchanged, regression
pin); k150b — the @EnableJpaRepositories configuration fixture (CR-2's
shape): the configured repositoryBaseClass survives.

**ROUND-1 FOLD (F1): the SAME defect class exists in `isArcVetoed`'s
simple-spelling arm (ArcVetoScanning:83) at the class-header position** —
`@Vetoed class X { @interface Vetoed {} }` wrongly declines a REAL veto
today (self-member namesakes do NOT shadow at the class's own header —
javac probes p1/p3/p4/p5 bind the import; JDK-4901280 makes this stable
across JDK majors; the #226 record's "self-member" claim matches only the
ENCLOSING-member shape, probe p2). This manifestation is PRE-EXISTING
#226 machinery, NOT one of the 14 threads and NOT a #246 change —
**boundary-ruled to #243 with this evidence attached** ("Findings outside
THIS issue's A-F checklist are #243/seed scope — reply with the issue
link, never fix in-PR"); the #226 record is flagged for a provenance
erratum the owner can action. **ROUND-2 FOLD 3: the deferred #243 fix
must cover BOTH arms** — the simple arm's member helper (a one-line
switch to the header-scoped variant) AND the inherited arm
(`inheritedMemberTypeShadowsImport`, ArcVetoScanning:85-86: an INHERITED
member's scope is also the class BODY, not the class header, so the
inherited arm wrongly declines a real header veto for superclass-member
namesakes too — a member-only switch leaves that half broken). #246's
cells pin ONLY the two touched sites. The enclosing-member half of the
veto guard stays UNTOUCHED and correct (probe p2).

### P2 (CR-4 INJECT_FIELD interleaved modifiers) — the mixed-prefix re-split

`static @Deprecated public @Inject Service value;`: the current 5-group
regex matches from `public`, leaving `static` outside every group — a
spurious injection point (pre-dates the PR in part, but squarely inside
item C's letter: "declining static injected fields", both orders).
Fix: group (1) becomes the MIXED prefix —
`((?:(?:<MODS>\s+)*(?:@ann\s*)+)+)` (annotation clusters, each optionally
preceded by modifiers, ≥1 annotation mandatory); group (2) keeps the
trailing `(?:<MODS>\s+)*`; type (3), name (4). The static/final decline
tests hasModifier(1) || hasModifier(2) — GROUP COUNT DROPS BY ONE (was 5
groups), so the consumer renumbers again; P3's hasModifier boundary fix
makes hasModifier-on-mixed safe (annotation args masked by the §F chain).
**ROUND-1 FOLD (F10)**: the renumbering is also a CONTENT change at one
consumer — the annotations INPUT to `hasInjectionAnnotation` and
`injectionQualifiers` now comes from the MIXED group(1) (interleaved
with modifier words), not today's pure-annotation group(2), while the
`memberAnnotations` lookup KEY is the renumbered name group (round-2
fold 5c decouples the two changes); safe by construction (annotation
occurrence scanning keys on @-tokens; args masked) but enumerated here
per §C's preflight discipline.
Match-language probe set (22+ shapes re-run): the whole-match set must
stay invariant for every previously-matching shape.

Cell: k146b — `static @Deprecated public @Inject H146 a;` declines
(RED on current tree — probe-verified: the match starts at `public` today
with static outside every group); `public @Deprecated static @Inject
final H146 b;` is a REGRESSION PIN, NOT a RED (ROUND-1 FOLD F2: the
current 5-group form already matches it from `static` with both modifier
groups populated — the missed class is strictly a modifier run BETWEEN
two annotation clusters); the nested-header control arm (class's own member namesake never fires
at its own header) is STAGED INTO k150/P1's cell (round-2 fold 4: P2
lands before P1, so the P1-variant arm cannot be red-verified at P2's
RED time; it rides k150 and the end-of-round re-verification); ordinary + leading/trailing-only orders stay covered by k146.

### P3 (CR-5 hasModifier `R$static`) — identifier-boundary fix

`\b` treats `$` as a boundary, but `$` IS a Java identifier part
(JLS 3.8) — a return type `T$static` (nested class named `$static`, legal)
falsely trips the initializer-method static skip (and every hasModifier
consumer shares the exposure). Fix: hasModifier's matcher becomes
`(?<![\\w$])quote(modifier)(?![\\w$])` — a true identifier boundary. All
callers inherit; k135's literal arm unaffected (masked args carry no
`$static`).

Cell: k151 — `class T { static class $static { } @Inject T$static
crossRead(H151 h) { } }` in a real bean: the initializer fact EMITS (RED on
current tree — wrongly declined today); control `static @Inject void
s()` still declines.

**ROUND-1 FOLD (F6) + ROUND-2 FOLD 2 (complete enumeration + direction
correction, the AGENTS every-caller rule)**: the complete hasModifier
consumer set is — the proxy eligible-methods filter
(SourceMetadataScanner:284-285), springProxyMethod (TextLayer13), the
entrypoint static skips (FES entrypointMethods), the QUARKUS
scheduled-static arm (AutoAddScopeTypes:93-94), the Arc abstract gate
(FES:403-404), the Arc nested-static evidence (FES:417-418), the Quartz
abstract gate (QuartzJobRegistration:94-95), the Quartz nested-static
evidence (:238-239), the superclass accessibility arms
(InheritedSuperclassResolution:266-270), the inherited-observer abstract
gate (InheritedObserverScanning:104-105), and the classic-main
public/static REQUIRE gates (FrameworkMainMethodScanning:177-178).
DIRECTION: the change RESTORES wrongly-dropped members in
decline-direction channels (proxy/springProxy/entrypoint-static/
scheduled-static/nested-evidence arms may gain REAL facts) and REMOVES
fabricated accepts in REQUIRE-direction consumers (the classic-main
gate — a pre-fix \bstatic\b hit inside a $-adjacent spelling would
falsely ACCEPT; the name/void prefilter makes that vector
near-unreachable, recorded). Risk probed: zero $-adjacent keyword
spellings across all of src/test (both sides of every tested modifier)
— no pinned test flips either direction; the full-suite gate carries
the channels' pins.

### P4 (CR-6 wildcard-import check consistency) — one import parser

`importsCdiProducer` (TextLayer05:20-31) accepts `import
jakarta.enterprise.inject.* ;` (regex `\\s*;`); my `wildcardCdiImporter`
substring test does not — the K143 namesake guard silently disarms on the
spaced spelling. Fix: replace the substring test with the same parsed
shape: regex `(?m)\\bimport\\s+(?:jakarta|javax)\\.enterprise\\.inject\\
.\\*\\s*;` on `literalMaskedSource()` (the same view
`importsCdiProducer` reads; single-spelling consistency by construction).

Cell: k143b — the spaced wildcard spelling: the namesake file's
lookalike DECLINES (RED on current tree — ROUND-1 FOLD F3 resolved the
hedge by trace: the substring `contains` check misses the spaced spelling
while `importsCdiProducer` still parses it, so the false-DEFINITE emits
today); the spaced WILDCARD producer WITHOUT a namesake emits (control);
and an IN-LITERAL arm pins the `literalMaskedSource()` view switch —
`String s = "import jakarta.enterprise.inject.*;"` inside a method body
must NOT arm the guard (the old `structuralSource()` substring could read
it inside a literal; pinned closed by the view change).

### P5 (CR-7 test fixture case-collision) — k149's Unknown case probe

**ROUND-1 FOLD (F9)**: this lands FIRST in the round — the collision is
live on this case-insensitive macOS host (the second write clobbers the
first TODAY, so every local k149 run is corrupt; CI/Linux masks it).

On case-insensitive filesystems `Unknown.java` overwrites `unknown.java`.
Fix: declare the case-variant as a SECOND top-level (non-public) type
inside `unknown.java` — one file, both declarations, no FS collision; the
scan still extracts both; javac compiles (file matches its public class).

### P6 (CR-8 k143 fixture same-package parasitism) — the namesake moves to
another package

The package-private top-level `@interface Produces` in `demo` also shadows
the WILDCARD import in WildProd143.java (same-package binding beats
on-demand — CR's javac probe), so the "wildcard producer is REAL" positive
never tested the claimed binding. Fix: NamesakeProd143 → package `other`
(directory `other/`), `import demo.Widget143;`; the WildProd/WildConsumer
pair stays in `demo`. The positive then binds the canonical import (the
scanner's emission is ArC-correct), and the namesake's own CU-wide shadow
decline (assertion 2, via topLevelProduces) is unchanged. Note: the
same-package shadow ARM itself remains the documented #243 residual —
this fix isolates the cell from it instead of implementing the
same-package arm (boundary rule).

### P7 (CR-9 PLAN wording) — the §C residual record's visibility claim

The record claims the AGENTS silent-skip rule "is satisfied by THIS
record" — a docs record satisfies a REVIEWER, not a scan consumer; the
runtime requirement stays UNSATISFIED. Fix: re-words the §C residual rows
(and RESOLUTION-246 §C mirrors it): "the runtime visibility requirement is
NOT satisfied by #246; deferred to #243 with the boundary link — this
record documents the residual for reviewers, not for scan consumers."

### P8 (CR-10 Spring final fields) — framework-correct final handling

Spring DOES field-inject final instance fields (reflection setAccessible;
the merge base emitted those facts); CDI 4.1 §3.6 forbids them. §C applied
the CDI contract framework-wide and silently regressed Spring. Fix scope:
static fields decline for BOTH frameworks (Spring does not inject static
@Autowired fields — its own documented skip; the pre-#246 static Spring
fact was fabricated); `final` declines ONLY under QUARKUS;
SPRING_BOOT final instance fields keep their facts (merge-base parity).
fieldInjectionPoints already knows the framework.

Cell: k152 — Spring bean with `@Autowired final S s;` EMITS (RED on
current tree), `@Autowired static S t;` declines, and a QUARKUS final
field continues to decline (k146 regression pins). **Blast-radius note**:
this RESCINDS part of GREEN_246_C's "every owner/framework" claim — the
C item's contract narrows to the CDI/Quarkus arm with Spring parity
restored; documented in the commit + RESOLUTION §C erratum.

### P9 (CR-11 interface implicit modifiers) — interface-owned fields decline

`@Inject Helper value = null;` inside an interface is implicitly
`public static final` (JLS 9.3) — both modifier groups empty, the gate
passes, a `dependency_injection` fact fabricates even without a provider.
Fix: after the owner computation in fieldInjectionPoints, resolve the
innermost declared type at matcher.start() (`innermostType(file, index)`
follows the FV11 discipline) and decline when kind == "interface" — for
BOTH frameworks (no container injects interface fields implied here);
annotation-type (@interface) members are implicitly static too — the
probe outcome is READ-OFF (ROUND-1 FOLD F8): `TYPE_DECLARATION`'s kind
group is restricted to class|interface|record|enum
(SourceMetadataScannerState:19-20), so `@interface Foo` renders kind
"interface" and the single kind check covers annotation types (their
fields are implicitly public static final — correct); enums' constant
bodies are already declined by the §A anonymous gate; records cannot
declare instance fields. The probe still runs per the boundary rule.

Cell: k153 — `@ApplicationScoped class Bean { interface Constants
{ @Inject H146 value = null; } @Inject H146 real; }`: the interface member
declines (RED on current tree), the class's own instance field emits.

### P10 (CR-3 + CR-12 decline visibility for the anonymous gates) — a
non-blocking limitations channel

Two of #246's own gates silently drop REAL inputs: anonymous-body
generated methods (CR-3) and anonymous-class mains (CR-12's Corretto
probe — `App$1` is genuinely launchable). AGENTS: silent skips are
defects. scan.diagnostics() is BARRED (isUnique consults `isEmpty()` —
any entry downgrades ServiceLoader certainty scan-globally). Design: a
per-declaration, NON-certainty-affecting channel on SemanticCallFacts —
`declinedDeclarations: List<{sourcePath, line, note}>` — collected at the
two gates (the scanner records the skip where it `continue`s; the
adapter/model copies it into the facts), rendered by the JSON writer ONLY
when non-empty (NO e2e fixture can change: no existing fixture has these
shapes; the writer is additive). The DECLINES STAY (k148's no-fact
assertions untouched — a limitation record is not a fact, does not enter
frameworkFacts/providerFacts, and does not reach scan.diagnostics()).
Blast radius: none on facts or certification; output additive; unit cells
only.

Cells: k156 (generated anonymous member: no generated fact — k148 held —
PLUS a decline record with the path+line); k157 (anonymous main: no main
fact PLUS the record; the real top-level main's control fact stays).

**ROUND-1 FOLD (F5), three implementation requirements**: (a) the
SOURCE-ARCHIVE re-wrap at `JavaAnalysisAdapter:70-76` constructs a fresh
SemanticCallFacts forwarding only `facts.diagnostics()` — the new list
MUST be forwarded there too or archive runs silently drop the records;
(b) determinism: sort+distinct at construction, exactly like the
diagnostics channel (SemanticCallFacts:592-597), or the JSON section is
unordered; (c) the writer renders the section ONLY when non-empty (the
neighboring `diagnostics` renders unconditionally, writer:66 — a #108
byte-identity class would break on the unconditional form).

### P11 (CR-13 implicit-class member namesake) — item B completion on compact files

In a Java 25 compact file, a zero-depth `@interface Produces` has no
enclosing declared TypeInfo → memberTypeShadowsImportFor skips it → the
import binds → a false producer candidate (CR-13's shape; pre-existing,
but squarely item B's letter: "JLS 6.4.1"). Fix: in
memberTypeShadowsImportFor, when a namesake has NO enclosing declared
type AND `file.implicitClass()`, the implicit class IS the enclosing
scope — **enclosing := `file.typeName()`** (ROUND-1 FOLD F7: implicit
files are constrained to `!hasPackage` (TextLayer07:74-78), so typeName ==
simpleTypeName, and computeTypeContaining returns exactly that string for
containing-empty offsets (TextLayer16:70-71) — identity by construction,
no hand-built package spelling); the containment test then fires for any
owner inside the implicit class. Genuine top-level declarations in
ORDINARY files stay excluded (the implicitClass() conjunct is the
discriminator). k154 gets a control arm for occurrences inside an
implicit MEMBER type (the fail-closed prefix path is the only entry
there) — pinned by run.

Cell: k154 — a compact-file fixture (javaRelease 25): the member-namesake
@Produces method declines (RED on current tree); a no-namesake compact
producer control keeps its candidate.

### P12 (CR-14 Quartz marker aliasing) — anonymous-owner decline after
typeName computation

With the marker flowing to Quartz's nested-type resolution, `jobNameMatches`
(gets the marker, strips the assumed package via the dotted build) can
alias it onto a REAL class (`x.nonymous`) and fabricate a job-registration
match the merge base never made (typeDeclaration matches computed owners —
the marker resolves nested Job headers). Fix: in
QuartzJobRegistrationScanning, after the typeName is computed for the
nested-declaration arm, decline `SourceMetadataScanner.isAnonymousOwner`.
The real x.nonymous job and the open-world display paths unchanged.

Cell: k155 — the CR shape verbatim (package x: hall-class nonymous
implements Job + the anonymous Holder/Hidden/Nested nesting + a registrar
`JobBuilder.newJob(x.nonymous.class)`): exactly ONE quartz entrypoint
(x.nonymous#execute); the marker-owned alias does not appear (RED on
current tree — the alias arithmetic is probe-verified:
`"\uE000anonymous".substring("x".length()+1)` → `nonymous`, dotted build
→ `x.nonymous`, match); AND a k148-style hygiene assertion that NO
fact/evidence string carries the raw marker.

**ROUND-1 FOLD (F4): RESOLUTION-246 §A's Quartz NO-REACH row is FALSE**
— a class declared inside an anonymous body flows to
`quartzJobEntrypoints` with the marker owner (the anonymous check in
`computeTypeContaining` fires BEFORE declared-type containment), even
into the entrypoint fact symbol. An erratum lands with the fix. The
`jobNameMatches` `substring(packageName.length()+1)` boundary hazard gets
a comment, guarded by the decline.

### Sequencing and gates

**ROUND-2 FOLD 5a: P10's plumbing made explicit** — a scan-scoped
mutable list on the SCANNER (mirroring the diagnostics channel),
appended at the two gate continues with {displayPath, lineAt(offset),
gate-note}; the enrich/construct step passes it into the full
SemanticCallFacts; the re-wrap forwards it (F5a); sort+distinct at
construction (F5b — REQUIRED anyway because generatedMethods() runs
twice per scan, BoundedFrameworkModelGeneratedFacts:39 +
BoundedFrameworkModelIdentity:170, and an appending list
double-records; identical records collapse under distinct); the
test-visible convenience constructors default the component empty.

Implementation order: P5 first (k149's local-evidence repair) → P3
(hasModifier boundary — the k146b/k151 REDs must pin under the FINAL
helper; ROUND-1 FOLD F11 notes the §F arg-masking is P3-independent and
no qualified annotation name can contain the keyword `static`, so the
real ordering reason is pin-finality, not a functional dependency) → P2
(regex re-split + renumber) → P9 (interface decline; same consumer) →
P8 (framework-split final) → P1 (header scope) → P4 (import parser) →
P11 (implicit-class namesake) → P12 (quartz decline) → P10 (visibility
channel) → P6/P7 (test/doc fixes; round-2 fold 5b corrected the tail —
P5 already landed first). RED-first per production change
(each cell verified red-by-run before its GREEN); gates after each
production item (`make adapter-test`, `make java-lint`); coverage lane
before the push. All cells + regression pins (K133, K143 post-P6 move,
k146, k148, k149, z23c8/z23c10, mainShapeVariants) re-verified green at
the end. Inline replies on all 14 threads after the push, quoting the
boundary rule where applicable.

## §248-routed sub-items — CARVED OUT to #250 (no longer a #246 round)

Receipted by the #248 seed session (issue #246 comments 7652322919 and
7652480667; probe fixtures in PLAN-248-review §1 on branch
issue-238-seed-dispositions). **SCOPE DECISION (the owner's suggestion,
accepted by the #246 session 2026-12-12): all four are CARVED OUT to
[#250](https://github.com/project-lightpath/java-analysis-adapter/issues/250)**
— a dedicated seams-family issue — keeping #246 on its A-F track. #246's
checklist was stripped back to A–F with a split note; the text below is
retained as the historical triage record ONLY (the tasks, constraints,
and RED baselines live in #250):

- **A-add**: qualified anonymous allocations
  (`new Outer<String>.Inner<Integer>(){...}`) unrecorded in the anonymous
  range list — `anonymousConstructorOpening`'s `(`/`<` interaction. A
  root-family fix (the range list feeds every §A positional gate).
- **E-add-1**: `hasInjectionAnnotation` rawness at the field/method
  injection arms — a nested `@Carrier(@Inject)` VALUE admits. Fix binds
  BOTH observation and fact paths; preserve the original block for
  qualifier-value consumers where a masked block is introduced.
- **E-add-2**: `cdiBeanDeclared` → raw `cdiBean` counting
  `@Carrier(@ApplicationScoped)` values as bean evidence. Constraint:
  `cdiBeanDeclared` stays shape/veto-blind for the #172 base arm — no
  semantic forking between call sites.
- **E-add-3** (follow-up from the same session, [comment
  7652480667]): the simple-name `@Path` rigor, BOTH twins — the
  nested-resource arm (`hasAnnotation(maskedBlock, "Path")`, FIS) and
  the file-level disjunct admit a user-defined same-package
  `@Path("/x")` as REST evidence. One seam-wide canonical-resolution
  policy change covers both (jakarta.ws.rs.Path-only identity across
  ALL simple-name sites); per-arm divergence would fork the twins'
  rigor (the same partial-fix class as E-add-1/2). PLAN-238 round 8
  recorded the deliberate parity (the K81 family); PLAN-248-review §1
  T5 carries the probe receipts.

Verification will run against BOTH the merge-base population and the
#248-relaxed tree (the population delta is the #248 interaction; the
seam is ours). RED baselines lift the receipted fixtures directly.

## §CR2 — CodeRabbit round 2 on PR #247: the 6-thread disposition plan

**Triage** (all verified against current code): the round-2 sweep is
CONFIRMATORY on the 14 closed threads (6 explicit acks / skip-OK marks)
and opens 6 new items — 5 fresh findings + 1 latent defect IN MY ROUND-1
FIXES surfaced by their probes. One is a MAJOR regression-crash. All six
are in-scope (each rides #246's own round-1 machinery).

- **Q1 (4898901346, MAJOR NPE — a P9 regression)**: the in-literal
  pre-class shape `@ApplicationScoped @Note("@Inject H f;") class Bean {}`
  lets INJECT_FIELD match inside the class-header literal (CR-probed).
  The P9 gate calls `innermostType(file, matcher.start()).kind()` and
  innermostType returns null for a match BEFORE any type body → NPE →
  `injectionPoints()` dies for the whole file (Stability Major; the
  pre-P9 `typeContaining` path handled the region gracefully). Fix:
  null-check — `innermostType(...) == null → continue` — which is ALSO
  the truthful verdict (a match before any class body is the documented
  §C in-literal garbage; the residual keeps its in-body shape only).
  RED cell k159 (the CR fixture verbatim: the crash reds by ERROR
  pre-fix; post-fix no injection fact, the class's real arms emit).
- **Q2 (4898901361, Unicode boundary — a P3 refinement)**: Java's `\\w`
  is ASCII-only by default, so my `[\\w$]` lookarounds miss Unicode
  identifier parts — `éstatic` return types false-trip "static" again
  (the exact class P3 was built to kill). Fix: BOTH lookarounds use
  `\\p{javaJavaIdentifierPart}` (Unicode by definition, and includes
  `$` — Character.isJavaIdentifierPart('$')=true). RED cell k160
  (`@Inject éstatic init(H h)` in a bean: EMITS pre-corrupted-red...
  current-tree behavior = wrongly declines → RED asserts EMIT).
- **Q3 (4898901356, nested-quantifier Regex ambiguity — P2 perf)**: the
  mixed prefix `((?:M*(?:A+))+)` is ambiguous (the inner/outer `+`
  overlap) — CR's probe: 800-annotation files 840ms vs 9ms at merge
  base; a pathological-input-day class. Fix: de-nest to
  `((?:(?:M\\s+)*(?:A\\s*))+)` — ONE annotation per outer repetition
  (adjacent annotations consume two reps; identical language, provably
  unambiguous). Receipts: the 22-shape language probe re-run verbatim +
  all P2-family cells (k146/k146b/k151/k152/k153) green + an
  EVIDENCE-commit scratch-perbe timing receipt (deleted after; the J29o
  precedent forbids wall-clock cells).
- **Q4 (4898901362, k143b same-package parasitism — the P6 twin)**: the
  k143B namesake fixture ALSO sits in `demo`, so its package-private
  `@interface Produces` shadows SpacedProd143b's wildcard — the same
  defect class round-2's earlier fold fixed for k143. Fix: mirror the
  move — `other/Namesake143b.java`, package `other`,
  `import demo.Widget143b;`. Post-fix the positive binds the canonical
  import for real javac too; all k143b assertions stay green
  (scanner verdicts unchanged by the move — RED-verify by run).
- **Q5 (4898901351, SOURCE_ARCHIVE declines lost — a P10 gap)**: for
  SOURCE_ARCHIVE runs `AdapterScanDiagnostics.needsScanner` is false →
  the adapter passes sharedScanner=null → the BoundedFrameworkModel
  creates a PRIVATE scanner (BoundedFrameworkModel:1121-1122) whose
  declined-declaration records never reach the facts. Fix: in the
  adapter's enrich, when the selected model is the BoundedFrameworkModel
  (the only path that builds a private scanner anyway), construct the
  scanner in the ADAPTER and pass it — memory-neutral (the model would
  create one anyway; sharing beats privacy), behavior-identical for
  facts, and the records flow through the existing P10 plumbing. RED
  cell k158 (archive-mode run over a fixture with an anonymous-body main:
  declinedDeclarations NON-empty in the output — relies on the
  SourceArchive test harness (SourceArchiveAdapterTest precedent)).
- **Q6 (4898906503, k143's STALE ASSERTION FILTER — a P6 miss)**: the P6
  move updated the fixture but not the negative assertion's
  `startsWith("demo.NamesakeProd143#lookalike")` filter — the class is
  now `other.NamesakeProd143`, so the filter is vacuous (CR says it
  plainly: "can pass without checking the moved producer"). Fix: update
  to `other.NamesakeProd143#lookalike`; verify the negative genuinely
  fires (mutation: re-adding a namesake candidate reds it).

**Sequencing**: Q1 first (crash), Q2, Q3, then Q4+Q6 (one fixture
family), then Q5. RED-first per production change; full gates after
each production item batch; regression pins (k146/k146b/k150*/k151/
k152/k153/k154/k155/k156/k156b/k157/k148/k133/k142/k143*/k147/z23c*)
re-verified at the end. Boundary rule as always; inline replies on all
six after the push.

### §CR2 round-1 reviews fold (12 findings, 1 MAJOR / 7 MINOR / 4 NIT)

Verdict: PLAN-SOUND at 92% (the loop bar met). Folds binding the
implementation:
- **F1 MAJOR → Q4**: the move must ALSO fix k143b's own negative filter
  at FactsTest:11906 (`demo.Namesake143b#` → `other.Namesake143b#`) —
  otherwise the exact Q6 vacuity ships in k143b. F12: the batch sweeps
  every `demo.Namesake*` literal in both cells (:11071, :11906, :11913,
  :11920, :11934).
- **F2**: the fixture is `Namesake143b` (the `Prod` slip is the k143
  sibling's name).
- **F3 → Q5**: the condition `selectedModel instanceof
  BoundedFrameworkModel` is mode-blind — BINARY_ARCHIVE two-arg runs
  gain the channel too; the delta is recorded in RESOLUTION-246 §CR2,
  and the self-contradicting comments (AdapterScanDiagnostics:66-71's
  dead-allocation rationale; BoundedFrameworkModel:1110-1112) get
  erratum'd in the GREEN. Receipt (F10): all four scanDiagnostics
  sub-producers gate on SOURCE_TREE/SPRING_BOOT BEFORE the scanner —
  no new archive diagnostics, isUnique blast radius safe; memory is
  down (the shared walk replaces the model's private duplicate);
  k158's harness is the SourceArchiveAdapterTest helpers, and the
  assertion keys on note/line (the record's sourcePath derives from
  the temp extraction root).
- **F4 → Q1**: k159's fixture adds a REAL `@Inject` control member;
  RESOLUTION-246 §CR2 records the vs-merge-base delta (the in-header-
  literal injection was MINTED at merge base via the containing-empty
  branch — post-Q1 it declines).
- **F5 → Q2**: the corrupted sentence replaced ("the current tree
  wrongly declines → RED asserts EMIT"); k160's fixture declares the
  `éstatic` type (the k151 `$static` precedent).
- **F6 → Q2 receipts**: é, ¥, U+0301, U+00AD, U+200E all false-trip
  today and all covered by `\p{javaJavaIdentifierPart}`; `$`/_/digits/
  ASCII behave identically in both forms; keywords keep matching;
  U+0000 is also javaIdentifierPart=true but unreachable (mask fills
  are spaces only) — a declared non-vector; zero non-ASCII-adjacent
  spellings across src/test.
- **F7 → Q3 receipts**: 44-shape probe byte-identical (match + group
  contents); failing-tail timing 146ms→0.62ms at n=800; the
  `for (@Deprecated int i = 0; ...)` header is NOT a no-match
  invariant (pre-existing in both forms — the annotated-loop-variable
  mint shape is recorded as a declared non-invariant with the #243
  boundary link, never as "headers: no match").
- **F8**: RESOLUTION-246 §C erratum — the interleaved-annotation
  residual row is stale on the landed tree (the mixed-lead capture
  now covers `@Inject static @Qual H f;` and the shape is declined
  as static, correct); the in-literal mint row stays true.
- **F9**: gates are PER production item (`make adapter-test` +
  `make java-lint` each), per AGENTS.
- **F11**: the GREEN commit notes `computeTypeContaining`'s
  containing-empty branch left as defensive dead code at the
  fieldInjectionPoints site.

### Post-#248 rebase (2026-12-12, origin/main e0f48d51)

PR #248 merged the seed track into main; this branch rebased on top
(48 commits, five conflict sites, resolutions recorded here):
- **AutoAddScopeTypesScanning.rb**: adopted the seed's anonymous gate
  (`promotableDeclaringType` — a positional probe equivalent to my
  §A owner-mark check for the promotion builders) and its
  `canonicalMethodAnnotation` wrapper; re-threaded MY §B owner param
  through the wrapper (now (file, method, declaringType, name,
  canonical) — the shadow guard's scope anchor) instead of the raw
  6-arg canonicalAnnotationOccurrences calls.
- **FrameworkEntrypointScanning.rb**: adopted the seed's K144
  positional anonymous gate at the entrypoint loop (equivalent to my
  §A isAnonymousOwner skip; the marker makes every name-keyed
  membership test fail anyway, the gate is the loop-level explicit
  decline).
- **Layer00.rb (generated)**: adopted the seed's #238-item-4 comment
  framing for the same FV11-style gate both sides landed.
- **TextLayer07/TextLayer12.rb (\u00a7F duplicates)**: #248 independently
  landed the SAME root mask chain as "S0/S6" — kept the seed's prose
  (identical bodies; my K-cell receipts point at either numbering).
- **InheritedObserverScanning.rb**: adopted the seed's witness-side
  mask chain (C6BFi S2 discipline) INSIDE my owner-threaded call —
  the parameters block keeps the full external chain AND the \u00a7B
  owner; body scope (headerScoped=false) for method-parameter
  occurrences.
Semantic-merge rule applied throughout: where both tracks landed the
same guard, the SEED's naming stays (main is the trunk); my commits
re-apply only the deltas main lacks (the marker, the owner/hdrtScoped
threading, the Q1-Q6 refinements). All post-rebase content claims
re-verified: the marker, the javaIdentifierPart lookarounds, the
6-arg canonicalAnnotationOccurrences, the seed's promotableDeclaringTy
pe, S0 chain, and the declinedDeclarations channel all present on the
rebased tree.

## §CR3 — CodeRabbit round 3 on PR #247 (rebased tree): the 3-thread plan

All three are refinements of #246's own machinery (in-scope per the
boundary rule; each predates-or-rides a §A/§B/§C fix):

- **S1 (4901178623, FMS:61 — the P10 note's over-claim)**: the anonymous-
  body main decline records the "launchable as Outer$1" coverage note for
  ANY name-main/void shape — including `private void main(int)` in an
  anonymous body, where the launchability claim is FALSE and no real
  coverage is lost. Fix: gate the NOTE on the launch-protocol shape —
  record it only when the method passes a minimal classic-shape check
  (@classic: static modifier + the commandLineRunnerParameters/C-STYLE
  String[]-shaped parameter list, the same predicates isClassicMain uses);
  non-launch-shaped anonymous mains still decline but record NOTHING
  (nothing real was lost). The decline and the channel both stay
  (reviewer's own constraint). Cell **k161**: launchable-shaped anon main
  → one note with the coverage text (k157 regression); `private void
  main(int)` anon → declined, ZERO records.
- **S2 (4901178628, FMS:520/TextLayer12:123-145 — the P11 fallback's
  scope over-reach)**: in a compact file, a namesake declared INSIDE AN
  ANONYMOUS body (`new Object(){ static class Quarkus {} }`) has no
  declared outer, so my §CR1-P11 fallback assigns the IMPLICIT class as
  enclosing — but JLS scoping keeps it inside the anonymous body only;
  the runner guard (and cdiProducerAnnotation the same way) then
  wrongly rejects the canonical `Quarkus.run`. Fix: the fallback in
  namesakeEnclosingOwner excludes anonymous-CONTAINED declarations:
  `file.implicitClass() && anonymousTypeContaining(file, type.start())
  == null` (zero-depth members of compact files stay covered — the
  k154 regression arm; the declared-outer case is already safe: an outer
  inside an anonymous body computes to the MARKER owner, and the guard's
  positional test fails closed). Cells: **k162** — the exact CR shape
  (compact App + anon-contained Quarkus + Quarkus.run in main → the
  runner fact EMITS again; RED on current tree) + the k154 zero-depth
  twin stays green.
- **S3 (4901178634, State.java:122 — the P2 mixed-prefix annotation
  atom vs BRACED argument)**: `[^;{}]*` cannot span the braces of an
  ARRAY annotation argument, so `static @SuppressWarnings({"unused"})
  @Inject Service value;` breaks the annotation atom and re-loses the
  leading modifier (CR's probe: the field mints; scalar-arg twin
  declines). Pre-existing at merge base; item C incomplete without it.
  **R1-FOLD (BLOCKER, the plan-review round's probe)**: the first-draft
  atom `(?:[^;{}]|\{[^}]*\})*` STACK-OVERFLOWS at n=800 arg-bearing
  annotations on a DEFAULT thread stack (valid pile, the Q1 crash
  class reborn at the very bar Q3 set) — the probe-verified Curly
  idiom is THE atom instead:
  `(?:\s*\([^;{}]*(?:\{[^;{}]*\}[^;{}]*)*\))?` — n=800 clean on
  all six piles (0.16–467 ms, no SOE), identical to current on all
  37 non-braced shapes, admits every intended braced shape including
  multi-group args. The `[^;{}]*` brace interiors keep SEMICOLONS out
  even inside braces (R1-F2: the first-draft `\{[^}]*\}` admitted
  `{"a;b"}` and contradicted the plan's own invariant) and fast-fail
  the unbalanced-brace pile. Residual set (precise, #243 link):
  nested brace groups (`{{...}}`), close-braces inside brace-interior
  strings, and semicolons inside brace-interior strings. Receipts:
  the n=800 stack/timing receipt is MANDATORY (the Q3 precedent),
  the 44-shape + braced-additions language probe, the in-literal
  braced shape `@Note({"@Inject H f;"})` (identical-to-current row),
  and the new-match families the admission opens — `for (@Suppress
  Warnings({"x"}) int i...)` and `@X({"a"}) FOO, BAR;` (both
  NO-MATCH→match, scalar-twin-admitted classes, extensions of the
  F7 non-invariant, enumerated so implementation review does not
  re-find them). Cell **k163**: `static @SuppressWarnings({"unused"})
  @Inject H163 s;` declines; the instanceField control emits; the
  scalar-arg twin declines.

Sequencing: S3 (regex re-probe + the n=800 stack receipt) → S2
  (fallback + the topLevelProduces arm + k162) → S1 (isClassicMain gate
  + k161); RED-first per production change; full gates; review loop;
  push; inline replies. **R1-F7 regression list (explicit, the CR2
  convention)**: S3 re-verifies the P2 family (k146/k146b/k151/k152/
  k153/k159/k160 — the regex changes again); S2 adds k150c + k149b
  (its marker-owner arm cannot flip — trace-verified, asserted by run);
  S1 re-verifies k148/k156/k157 (the note gate touches only
  FMS:48-62).

## §CR4 — CodeRabbit round 4 on PR #247: the 2-thread + pre-merge-check plan

Round 4 (review 6317193531, served after the quota window): 2 actionable
inline threads + 1 failed pre-merge check. Both inline findings verified
against the current tree by trace before planning; both are refinements
of #246's own §CR3 machinery (in-scope per the boundary rule):

- **U1 (4901957378, FMS stringShadowedAtDeclarationSite — the S1 gate's
  sibling-anon hole)**: the shadow helper builds the String candidate's
  enclosing chain from `typeDeclarations` ONLY — anonymous bodies are not
  TypeInfos, so a `class String` declared in SIBLING anonymous body `a`
  computes its enclosing to the NAMED `Holder`, which is on the method's
  chain too → shadow=true → `isClassicMain` fails → the §CR3-S1 note is
  skipped for a GENUINELY launchable main (CR's disposable Corretto
  17.0.21.1 probe: `Holder$2` launches; AGENTS: incomplete scans must be
  visible). Fix: make the helper anonymous-scope-aware (JLS 6.3 — a
  member type is in scope only within its anonymous body): a String
  candidate contained in an anonymous range R shadows only if the METHOD
  is also inside R. Implementation: reuse
  `SourceMetadataScannerFileExtracts.of(file).anonymousTypes()` (the
  S2/k162 precedent — inclusive both ends, no new seam): filter out
  every String candidate whose containing anon range does not contain
  `method.start()` (covers BOTH directions: sibling-anon String vs an
  ordinary main, and the CR repro; a String in the main's OWN body keeps
  shadowing — the k156/k157 discipline). **R4-F1 (BINDING): the
  predicate is the INNERMOST containing range** — the
  `anonymousTypeContaining`-style selection (innermost by
  `range.start()`), NOT any-containing-range: a String that is a member
  of INNER anon `C` inside anon `A`, with the main in `A`'s body outside
  `C`, must NOT shadow (JLS 6.3 — scope is C's body only). The chain
  `chainStarts.contains` arm is untouched (an arm-1 candidate always
  survives the filter). **R4-F4 (wording): the inherited arm
  (chainTypeNames/inheritedMemberTypeCandidates) is candidate-BLIND and
  needs NO filter** — a JLS inherited member IS in scope at an
  anon-body position; do not add a filter there. Cell **k164**: the exact CR shape (two sibling anon bodies;
  one declares `class String {}`, the other `public static void
  main(String[])`) → ONE note record (RED today: zero); arm 2 — the
  negative `private void main(int)` anon twin → NO note (unchanged);
  **arm 3 (R4-F2 BINDING): the own-anon-body String twin, BOTH orders
  (String member declared before AND after the main — JLS 6.3 member
  scope is position-independent) → mint declined AND ZERO notes** — the
  over-filtering tripwire: a filter that dropped EVERY anon-range
  String would emit a FALSE launchability note (a fabricated coverage
  record); plus R4-F1's nested-anon discriminator arm (String in inner
  anon `C`, main in outer `A`'s body outside `C` → note EMITS);
  regressions: k161 (both arms) and k157 re-run green.
- **U1 named residuals (R4-F3 + R4-F5, recorded not fixed — the
  P7/§C-residual convention, #243-linked)**: (i) a LOCAL class `String`
  inside the SAME anon body (in a sibling method of the body, or inside
  main's own body — never in scope where the parameter type resolves)
  survives the anon filter and arm 2 still resolves its enclosing to
  the named type → false shadow → a launchable main records NO note
  (silent coverage loss — probe rows 4/5); (ii) pre-existing and
  named-type-ladder-live: a local-class String in a NAMED type false-
  shadows too (row 8); (iii) R4-F5: an anonymous class INHERITING a
  member `String` from its supertype is under-shadowed (the chain holds
  only named declared types) → the S1 note can record a genuinely
  NON-launchable main (unreachable fixture today — trace-verified by
  code only). All three enumerated in RESOLUTION-246 at GREEN with the
  #243 link.
- **U2 (4901957379, State.java:122 — the S3 atom spans an EMPTY method
  body)**: the Curly-idiom interior `[^;{}]*` admits `)` and newlines, so
  when the correct arg closure makes the rest of the match fail (the
  annotation fronts a METHOD: tail needs `;` after `helper`), backtracking
  closes the arg group at a LATER `)` — the `@Inject()` of the next field —
  by eating the empty method body `{}` as one brace group (no semicolon
  inside to stop it). group1 then contains `static void helper() {}`,
  `hasModifier(group1, "static")` fires, and a VALID instance field is
  declined (CR's probe: both the `@SuppressWarnings({})` empty-array and
  scalar `@SuppressWarnings("")` shapes). Fix (R4-F9: byte-exact pin): ONLY the two NON-BRACE interior
  char classes change `[^;{}]*` → `[^;{}()]`; the brace interiors
  (`\{[^;{}]*\}`), the group layout, and the terminator are UNCHANGED —
  inside the existing annotation-atom iteration the arg group becomes
  `(?:\s*\([^;{}()]*(?:\{[^;{}]*\}[^;{}()]*)*\))?\s*` (a misplaced
  class edit is this round's sharpest implementation risk; the probe
  receipt used exactly this). (braces keep their `[^;{}]*` interior: a brace group's contents may
  legitimately contain parens, e.g. `{"call() text"}`). After the fix the
  arg group can ONLY close at the first `)` outside braces — no spanning
  closure exists — and the failed first start falls through to the plain
  `@Inject()` match: the field MINTS as an instance field. DELTA split (R4-F6 BINDING: the masking question resolves
  NOT-masked — `InjectionMemberScanning:30` runs INJECT_FIELD over
  `structuralSource()` with comments stripped but LITERALS INTACT, so
  the DELTA is production-reachable; both manifestations
  probe-pinned): (a) FIELD-VANISH — `@Resource(name = "a)b") H f;`
  MATCHES today and takes NO MATCH AT ALL after the fix: a real
  Spring-observed field silently vanishes from the scan with no record
  — NOT waivable as a safe direction; recorded per the P7/§C-residual
  convention with the #243 link (the reviewer's row, the binding
  wording); (b) ANNOTATION-BARE MINT — `@Named("a)b") @Inject H f;`
  mints with `@Named` lost from group 1 (under-detected qualifier — the
  genuinely safe half). Residuals (named, #243 link): nested parens in annotation args
  (`@X(@Y(1))`, `@X(value=(1+2))`) — the same args-skip safe direction.
  Receipts: the n=800 stack/timing probe RE-RUNS on the new atom (the
  Q3/R1-F1 precedent) — the plan-review round's pre-probe numbers to
  CONFIRM at GREEN: scalar-FAIL 1ms (current 204ms), braced-FAIL 1ms
  (current 228ms), empty-brace-method pile 7ms, zero SOE, linear Curly
  shape kept (R4-F7); the 44-shape + braced language probe RE-RUNS (the
  plan-review round already probed byte-identical on: the k163 arms,
  k146/k146b/k152/k153 shapes, multigroup args, paren-in-string inside a
  BRACED arg, the `@A("x") void m() {} @Inject H f;` wrong-attribution
  pile — no pre-Q3 restart class, the k159/k163 in-literal rows, the F7
  for-loop row — R4-F8), plus the CR repro pair. Cell **k165**:
  the CR repro (`@SuppressWarnings({}) static void helper() {}` newline
  `@Inject() H field;` → the field MINTS, no `static` attribution) + the
  scalar twin + the k163 three arms re-run green.
- **U3 (pre-merge Linked-Issues check, no code change)**: the checker
  flags PR behavior vs the #246 item-C letter (final-field decline, all
  frameworks) — superseded by §CR1-P8's disposition (Spring final
  instance fields KEEP their dependency facts; static still declines
  both; javac-probed Spring CAN reflectively inject non-static final
  fields). Path (2) of the check: cite the P8 amendment in the PR
  description (R4-F10: cite the RESOLUTION-246 §C ERRATUM paragraph
  (":230-237, final declines QUARKUS-only"), NOT the DFTIp merge-base
  sentence at :224-228, which still carries the retracted
  "BOTH frameworks" wording inline) + post an owner-amendment request comment on #246 (the
  issue text is the owner's; the k152 cell already pins the Spring
  behavior). NOT merged into any commit that changes code.

Sequencing: U2 (regex + n=800 probe, self-contained) → U1 (shadow filter
+ k164) → U3 (PR/issue text actions, owner-facing). RED-first per
production change; full gates per item; regression lists: U2 re-runs the
P2 family (k146/k146b/k151/k152/k153/k159/k160/k163) — the regex changes
again; U1 re-runs k148/k156/k157/k161/K161-family; plan-review loop to
PLAN-SOUND >90% BEFORE implementation (the U2 `)`-in-string DELTA and
the k146-family interaction are the sharp probes); implementation-review
loop to IMPLEMENTATION-SOUND >90% or escalate.

## §CR5 — CodeRabbit round 5 on PR #247: the string-aware scanner + the bounded alternation

Round 5 (thread 4902920333, two findings): a MAJOR stability defect
(the repeated paren arm SOEs at ~800 reps — CR's Corretto 17.0.21.1
probe: a string argument containing consecutive `()` pairs; the caller
does not recover, the analysis dies) and a Minor functional loss
(`@Inject @Named("a)b") H f;` field-vanish — CR REJECTS the round-4
#243-residual wave-off for this shape: it is a NEW loss of
previously-supported output and the AGENTS visibility rule applies).
Both findings share ONE root cause, verified against the tree:
**INJECT_FIELD matches the UNMASKED structuralSource** — string
contents inject `()`, `)`, `;` into the arg scan. The sibling
INITIALIZER_FIELD scanner already matches the LITERAL-MASKED source
(FileExtracts.literalMaskedSource — TextLayer15
extractInitializerFields precedent); INJECT_FIELD is the outlier.
maskStringLiterals is LENGTH- AND OFFSET-PRESERVING (LiteralMasker
masks the source's own char[] copy, blanking literal contents and
delimiters to spaces, escapes handled) — so a masked match keeps all
group offsets valid against the raw text.

- **V1+V2 (the root-cause fix — masked match, raw slice)**:
  InjectionMemberScanning matches INJECT_FIELD against the file's
  literal-masked structural source (the ALREADY-COMPILED
  FileExtracts.maskedSource — the anonymousTypes() path caches it;
  add the accessor if missing) and recovers each captured group's
  ORIGINAL text by slicing `file.structuralSource()` at
  `matcher.start(n)/end(n)`. Only group (1) (the mixed lead — the
  annotation text feeding qualifier extraction) carries literals;
  groups (3)/(4) are identifiers. Downstream behavior
  (hasInjectionAnnotation, hasModifier, the §F chain — which masks
  annotation arguments itself) sees byte-identical RAW text for
  every match that exists today. Effects, each probe-pinned:
  (a) V2 fixed — `@Named("a)b")`: the `)` is masked to a space, the
  arg closes at its own paren, the field MINTS (RED today: vanish);
  the nested-string twin `@Foo(a = @Role("x)y")) @Inject H f;`
  mints too; (b) V1's probe manifestation fixed — in-string `()`
  pairs cannot reach the alternation (a 800-pair string arg MINTS;
  RED today: StackOverflowError kills the whole analysis); (c) BONUS
  correct-match recoveries from the same root (pin the
  representative): `@X({"a;b"})` — a `;` inside a brace-interior
  STRING was a documented unparseable-args residual (vanish); masked,
  the brace group matches and the field mints again. Language
  identity row to re-probe (potentially DELTA, honest receipt if so):
  initializer strings containing `;` (`@Inject H f = "x;y";`) — the
  raw tail today terminates at the in-string `;` (a match with an odd
  boundary); the masked tail terminates at the real `;` — verify
  group(4)/mint identity holds, probe before committing to it.
  - **V1's residual root — the unbounded alternation rep count**:
    masking removes the REALISTIC trigger, but a VALID annotation
    arg list with hundreds of one-level nested groups
    (`@Foo(a=@Y(1), b=@Y(2), …)`) still drives the alternation reps
    → SOE per CR's probe (Java's Loop node recurses per rep; their
    boundary: 400 OK / 800 SOE at -Xss1m). Per CR's directive
    ("remove recursive repetition OR use non-recursive scanning"),
    the alternation gets a PROBED BOUND: `*` → `{0,N}` with N chosen
    from an empirical -Xss1m safe-margin probe (draft N=63; the
    plan-review round must run the probe and pin N). ABOVE-cap args
    take the args-skip fail-closed path (the established residual
    class — field-vanish, documented, #243 link; an annotation arg
    list with >63 members is beyond any real-world shape).
- **Cells**: **k166** (V2 arms): `@Inject @Named("a)b") H f;` MINTS
  with the @Named qualifier preserved; the nested-string twin MINTS;
  the `@X({"a;b"})` recovery arm MINTS; controls `@Named("ab")` MINT,
  the CR4 static shapes unchanged (RED today: the first three arms
  vanish — no facts). **k167** (V1 arms): a Spring fixture whose
  string argument contains 800 consecutive `()` pairs — the analysis
  COMPLETES and the field MINTS (RED today: the cell ERRORS with
  StackOverflowError through the production path); the >cap nested-
  args arm (N+1 nested groups in one arg list) completes fail-closed
  (no mint, NO crash) — the bound tripwire. Regression re-runs: the
  P2 family + k163/k165 + the escaped-quote mirror-parity pair + the
  k146 orders + the 44-shape/braced/n=800 probe suite re-runs on the
  FINAL atom (the atom bytes change only at the {0,N} quantifier);
  the in-literal k159 row re-probes (masked input now).
- **Prose folds**: RESOLUTION-246 gains the §CR5 erratum — the
  round-4 residual register's vanish-condition wording is
  SUPERSEDED by this round's masked match (the `)`-in-string entries
  move from residual to FIXED; the above-cap-nested-args entry is
  the surviving residual). The round-4 inline reply's #243 wave-off
  stands as history; the new inline reply states the reversal
  openly (CR's rejection was right — AGENTS visibility).

Sequencing: masked-match+slice (V2 root) → the alternation bound
probe + {0,N} (V1 root) → the cells RED-first → gates → the
implementation-review loop. Sharp probes for the plan review: the
offset-preservation claim vs escaped quotes and text blocks (probe
`"\\"`, `"\"`, `"""…"""` in arg positions — the masker's
text-block branch blanks 3-char delimiters — verify group offsets
stay aligned); whether ANY existing suite cell matches the
raw-pattern-but-not-masked-pattern (grep the fixture corpus for
group-boundary-relevant literal shapes — the k159 in-literal row is
the known one: its behavior must be re-probed and its cell re-run);
whether FileExtracts.maskedSource needs a new accessor (PMD-safe
placement) and whether InjectionMemberScanning's other callers
(componentOrPath's masks chain — FrameworkInjectionScanning:148-151
ALREADY masks on its own path, unchanged) are untouched.

### §CR5 round-1 folds (R5-F1..F8, the plan-review round's verdict: ~72% as-written, clears >90% folded)

- **R5-F1 MAJOR (BINDING): the {0,N} bound does NOT close the SOE
  class alone — the OUTER LEAD `+` recurses per-annotation rep and
  SOEs at ~850 adjacent annotations (-Xss1m; the {0,63} args cap
  leaves it alive to 1000+). BOTH quantifiers get probed bounds: the
  args alternation `*` -> `{0,63}` AND the lead `+` -> `{1,127}`
  (5x margin under the plan-review round's measured onset of 650+ at
  -Xss1m; every receipt pile — 800 SEPARATE one-annotation fields —
  is 1 lead rep each, unaffected; at-cap parity probed identical).
  Above-cap fields (64+ nested groups in one arg; 128+ annotations on
  one field — beyond any real-world shape) fail closed. The modifier
  `*` loop SOEs only on non-compiling input (3200 reps) — declared
  residual. GREEN must re-probe both caps at -Xss1m.
- **R5-F2 MAJOR: k167's RED premise is stack-dependent** — the raw
  800-pair pile does NOT crash at this host's default 2048k gate
  stack (raw boundary ~3200); the fixture sizes to >=4000 pairs so
  the RED fires by SOE on the mac lane too, and the cell comment
  records the stack dependence (CR's Corretto/CI run ~1m stacks).
- **R5-F3 MAJOR: k166's arm orderings pinned** — the vanish-RED arms
  are the INJECT-FIRST spellings (`@Inject @Named("a)b") H f;` —
  probe row 1; today 0 facts); the annotation-first twins
  (`@Foo(...) @Inject H f;`) ALREADY mint today BARE (group1=`@Inject
  `, the leading annotation lost) — the `<- qualifier-preservation
  delta is pinned by the in-repo escaped-quote mirror-parity cell
  (qualifiers surface there), NOT by FactsTest observability; the
  k166 draft spells every arm explicitly.
- **R5-F4 MAJOR (the unenumerated verdict delta — a BUG CLOSES): the
  masked match KILLS the in-body in-literal mint.** Today the raw
  matcher fabricates a field from INSIDE a string literal
  (`void m() { String s = "@Inject H ghost;"; }` mints `ghost` — the
  false-DEFINITE primary bug class, the §C in-literal residual row
  "stays true"); post-mask NO MATCH. k166 gains the ghost arm (assert
  ZERO facts for the ghost name — RED today by the fabricated fact's
  EXISTENCE), and the §CR5 erratum supersedes the §C in-literal-mint
  residual row.
- **R5-F5 MINOR: the >cap fail-closed mechanism is RESTART-INSIDE-
  THE-ARG, not type-blocking** — with nested-group args the scan at
  n=64 produces a garbage span whose `=[^;]*;` tail swallows the real
  field; the no-mint verdict holds only while inner annotations are
  not injection-spelled. k167's >cap arm asserts ZERO facts FROM THE
  FILE (no fabricated names at all, either ordering), and the
  residual register names the injection-spelled-inner-annotation
  edge (>63 nested groups with an @Inject-spelled inner value CAN
  fabricate) with the #243 link.
- **R5-F6 MINOR: the masker's text-block `\""`-before-closer
  divergence** (3 early closes; a spurious literal swallows following
  code; length still preserved so slicing stays safe) — newly
  REACHABLE for INJECT_FIELD by this fix: fields after such a block
  flip mint->vanish on masked input while minting today. Valid-but-
  rare Java; named §CR5 residual with the probe receipt; the masker-
  level fix is #243 scope.
- **R5-F7 MINOR (prose fixes):** the accessor EXISTS
  (`FileExtracts.literalMaskedSource()`, eagerly computed final in the
  constructor — no new accessor, no PMD/CPD surface; the plan's
  "add if missing"/"anonymousTypes caches it" wording was wrong);
  string delimiters are KEPT (only CONTENTS blanked — the pattern's
  classes accept the kept quotes); the match site is
  InjectionMemberScanning:30.
- **R5-F8 NIT: k159 post-fix** — under masked input the in-header
  garbage match never fires; the Q1 innermost==null branch becomes
  defensive-dead for that fixture. The cell re-runs green (probe
  row); the fold marks the null-check defensive-dead so
  implementation review does not re-flag it.

Sequencing unchanged (cells RED-first -> masked-match+slice + both
bounds -> probes -> gates -> the implementation-review loop re-audits
plan alignment INCLUDING these folds).
