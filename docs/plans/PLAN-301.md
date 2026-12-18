# PLAN-301 — Observer strict correlation + witness map (243-B, issue #301)

Fresh TDD build off `main` @ `cba4a2df` (includes merged #325/#300). Binding
contract: issue #301's rewritten fresh-build body (2026-12-17 owner ruling in
the issue comment: no #280 slices, hunks, or fixtures; cells derived from the
JLS and boundary conditions, fresh names). This plan cites review threads from
the CLOSED PRs #253/#280 only as requirement sources (verbatim bot asks +
owner dispositions) — no code is copied from those trees.

## 0. Requirement sources (verbatim anchors)

- **C7vvL** (PLAN-238.md:1107, in-tree): "Base correlates, child abstains
  (multi_type_file from an unrelated Helper class) → text/canonical key
  mismatch → the override is not suppressed | The \u0001 domain-tag residual's
  OPPOSITE arm: the tag correctly prevents a false collision, but it also
  prevents a TRUE collision when only one side correlates."
- **Thread 4950954466** (PR #280, UNRESOLVED, routed here): "Recover the
  child's canonical signature when its declaration can be verified
  independently of the comment-sensitive parameter split. Keep the file,
  owner, and declaration-window checks. Do not compare bare text across
  files: a same-spelled overload can bind to a different type." Requires a
  fixture arm where the BASE file is multi-type (the retry-on-base path),
  and certainty carried as ASSERTIONS, not prose.
- **Thread 4905615063** (PR #253, resolved): same-FILE text-twin suppression
  via the ONE shared text-key helper (`textSignatureKey`), never at
  union-merge/lookup, cross-file twins never fire. Intra-CU namesake
  over-suppression = documented decline-safe residual (owner disposition
  4906231192: "a false DEFINITE is the primary bug class; abstention is
  always the safe direction").
- **Thread 4906532066** (PR #253, disposition (a) §8.10): the CHILD-side
  mirror, same accepted residual.
- **Thread 4923679865** (PR #280, resolved): the inactive-child boundary is
  ADMIT-direction; the injection channel chose DROP + fail-open; the
  OBSERVER-side sibling is THIS PR's obligation (issue #301: the pin is the
  DEFAULT disposition).
- **Thread 4907176356** (K196): "Reject shadowed simple occurrences, but
  retain qualified canonical occurrences" — per-OCCURRENCE, never per-method.
- **K222 lesson**: a whole-window veto on any-shadowed marker FABRICATES;
  the gate is per-binding-marker with the qualified-canonical pre-gate first.
- **K125 invariant** (plan-review-confirmed on the reference tree): the
  index renders the obscured parameter as the nested qualified name
  (`demo.Child125.java.lang.String`), so the strict retry keeps K125 green.
- **K155 lesson**: the strict path's textual declarations are owner-scoped
  before the bijection; the STANDARD path keeps the unscoped list
  deliberately — documented baseline, never "unified".

## 1. Probe receipts (run on main @ cba4a2df, scratch class, 2026-12-17)

| # | Shape | Observed on main |
|---|---|---|
| P1 | `BaseP1` abstract `@ApplicationScoped` `onEvt(@Observes String)`; `ChildP1` bean overrides; unrelated top-level `HelperP1` in the CHILD file | child=1, **base=1** (extra fact; abstention `multi_type_file` visible in fact evidence) |
| P2 | `BaseP2 { interface Observes {} }`; bean child in another file with simple `@Observes` + single-type import | **child=1 — false observer minted** (inherited member type shadows the import, JLS 6.4.1) |
| P3 | same namesake; method with `@jakarta.enterprise.event.Observes` AND simple `@Observes`; second method simple-only | both mint (1, 1) |
| P4 | abstract base + bean child, child candidate row `active=false` | **base=1** (inactive child still witnesses) |
| P5 | multi-type BASE file (helper) + cross-file comment-corrupted child override | child=1, base=0 (both text keys → collision suppresses) |
| P6 | same-CU (one multi-type file) comment-corrupted child override | child=1, base=0 (both text) |

Consequences: P1 is the C7vvL RED. P2/P3 are the inherited-shadow REDs (the
plan-review probe "the direct observer mint path admits on the occurrence
scan alone" is CONFIRMED as a real false mint by run — the fix is required,
not a pin). P4 is the inactive-child RED. P5/P6 document the pre-strict
baseline: both go mixed-domain (extra fact) once the strict retry lands;
D3/D2 close them.

## 2. Design

### D1 — Strict correlation retry (`JavacMemberCorrelation.correlatedMethodStrict`)

New package-private entry point, called ONLY from
`InheritedObserverScanning.observerSignatureKey` (all other consumers keep
`correlatedMethod`):

1. Run the standard `correlatedMethod`. If it correlates → return it.
2. If it abstains with code `multi_type_file` (the abstention EVIDENCE is
   the trigger — `withSilencedEvidence` has already converted build-failed
   abstentions to EMPTY, so the trigger structurally cannot fire on a
   build-failed index) → retry: run the correlation with the
   `singleTypeFile` guard skipped, everything else unchanged:
   - comment-corruption guard still FIRST (comment shapes are D2's, not the
     retry's),
   - the group is already (file, owner)-scoped by `JavacMemberGroupIndex`
     (no change),
   - the bijection's textual sibling list is OWNER-SCOPED
     (`ownerScopedMethods`: methods of the file whose declaration-start
     owner equals the owner type) — an unrelated top-level type's
     same-name method must not break the sibling-count/vector bijection,
   - the declaration-window guard stays (the member must start within the
     textual declaration's window),
   - error-type/absent guards unchanged.
3. If the retry correlates → canonical key. Any decline → text fallback
   (the caller's existing text branch — never a silent loss).

The STANDARD path keeps its unscoped `SourceMetadataScanner.methods(file)`
list DELIBERATELY: the standard bijection only ever runs in single-type
files (the `singleTypeFile` guard precedes it), where unscoped ==
owner-scoped — verdict-identical today, and the asymmetry is the documented
baseline (the K155 lesson; a future "cleanup" unifying them must re-derive
this invariant). Receipt in the javadoc, no pin (the equivalence is
structural, nothing observable to pin).

### D2 — Comment-corrupted identity recovery (thread 4950954466 — the FIX arm of the bounding decision)

In the strict path (observer key machinery only), when the standard
correlation abstains with `comment_corrupted_parameters` (the parameter
split is untrustworthy, so the arity/group/bijection cannot run):

- **Member-identity recovery**: take `sameFileOwnerMembers(file, ownerType,
  index)` filtered to `name == method.name() && kind == "method"`, then
  filtered by `withinDeclarationWindow(member, declaration)`. If EXACTLY
  ONE member survives → the declaration's member identity is proven by
  (file, owner, name, kind, position) — independent of the parameter split
  — and the key renders that member's canonical parameter/return types.
- Zero or multiple survivors → abstain, keep the text key (residual bounded
  to shapes where position cannot prove identity — e.g. a declaration javac
  does not see; fail-closed).
- **Error-type guard**: a surviving member with `errorType() == true`
  abstains (text fallback) — the standard path refuses error-typed members
  before uniqueness (JavacMemberCorrelation:292-296), and rendering error
  parameter types into a key would be fail-open fabrication.
- The recovered key renders through the SAME `\u0001`-tagged canonical
  branch as a correlated member (InheritedObserverScanning:426-432), so a
  recovered key can never equal a cross-file TEXT key (the K125 tag
  invariant; C7's contract).
- Cross-file capable BY CONSTRUCTION: the identity checks are file, owner,
  and window — no text is compared across files anywhere.

This closes the routed thread's exact shape (P5): post-D1 the multi-type
base canonicalizes via the retry, the cross-file comment-corrupted child
recovers canonically, the genuine override collides canonical-to-canonical
and suppresses. The cell re-pin is AGENTS-sanctioned (the issue body's
explicit-edit clause): the expected base count flips 1 → 0 with a Certainty
assertion.

**Bounding decision (REQUIRED at plan review, made here): FIX, not the
follow-up escape hatch.** Reasons: (a) the thread is routed to THIS PR with
a concrete fix prompt and no owner instruction to defer; (b) the fix is
fail-closed (identity proven by position, never text); (c) the DEFAULT
disposition rule in the issue body favors the pin; (d) the escape hatch
requires owner escalation and none was given. Receipted here and in the PR
body; the PR body will link the thread and quote the pushed hash.

### D3 — Same-CU mixed-domain text-twin guards (K183/K192)

Post-D1/D2, a same-CU mixed-domain pair arises when one side's correlation
declines for a reason the retry and recovery do not fix (e.g. a
type-parameter overload bijection abstention). The guards restore the
pre-strict suppression for SAME-CU pairs only:

- `textSignatureKey` (D4) renders the TEXT twin of any declaration.
- **Threading (round-2 finding 2, pinned)**: the witness MAP keeps its
  type `Map<String, Set<String>>` (bare keys) — `witnessedFor`,
  `baseKeyNames`, and the gate-side lookup at
  FrameworkEntrypointScanning:268-271 are UNCHANGED. The base info
  (`BaseKeyInfo(key, declaringFile, method)`) is internal to
  `witnessedObserverSignatureKeys`: the walk is per-base, so the base's
  file and method are in hand there, and the union-merge merges bare keys
  exactly as today. "Each key carries its own base's file" holds WITHIN
  the walk (one base at a time); cross-base union needs no file info.
- **Base-side guard** (in `witnessedObserverSignatureKeys`): when the base
  key is canonical, ALSO test whether the child's declared key set contains
  the base declaration's TEXT twin — only when the child's file IS the
  base's declaring CU (path-positional identity check inside the walk,
  never at union-merge or lookup).
- **Child-side guard**: when the child's declared key is canonical, render
  its TEXT twin and test it against the base's TEXT key — same-CU only.
- Cross-file mixed-domain NEVER suppresses via twins (the bridging
  comparison is same-CU-gated; the existing plain same-domain containment
  — text==text and canonical==canonical, any file — is UNTOUCHED, so the
  K122 opt-out world and K125 keep their documented semantics).
- Accepted residual (both directions): intra-CU namesake over-suppression —
  a same-CU same-spelled parameter that binds a different type still
  suppresses. Decline-direction (a lost fact, never a fabricated
  DEFINITE), mirror of the resolved-thread dispositions; documented in the
  guards' javadoc, unpinned.

### D4 — Single-sourced twin renderer (`textSignatureKey`)

One static helper renders the text key from a textual declaration —
byte-identical to `observerSignatureKey`'s current text branch (extracted;
the fallback arm, both twin guards, and nothing else flow through it). A
hand-rolled variant anywhere is the "silently never matches" defect.
Byte-identity is load-bearing: the fallback arm and the twin renderers must
produce identical strings or the guards silently never match. Hygiene
(6358737334): probe P7 checks whether a spaced qualified annotation leaves
residue in a rendered text key; if the SHARED parameter cleaner needs a
fix, that is a SEPARATE behavior change (its own commit + cell — it alters
text keys in every consumer, the K122 partition), never folded into the
extraction.

### D5 — Inherited member-type shadow at the shared admit decision (P2/P3/K196)

`canonicalAnnotationOccurrences` (TextLayer12) already blanks SAME-FILE
member namesakes per occurrence (#246 item B). Extend the shadow test to
INHERITED member types using the EXISTING machinery — never a re-derived
variant:

- `InheritedSuperclassResolution.inheritedMemberTypeShadowsImportIncludingSelf`
  (the #159 P2.15 round-2 receiver-arm precedent) is the inherited shadow
  test: it carries the direct-member-types-only rule (JLS 8.5), the
  single-level site filter, and the accessibility discipline
  (`isInheritedIntoPackage`: private never, package-private same-package
  only, public/protected always — K39/K40 receipts), and fails DECLINE
  on unresolvable levels — never fabrication.
- **BODY-POSITION sites only, selected by an EXPLICIT new parameter** —
  `inheritedShadowScope: BODY | HEADER` threaded through the shared admit
  decision. Round-2 finding 1: `ArcVetoScanning.isArcVetoed` calls the
  admit decision on the CLASS-HEADER block with `headerScoped=false`
  (the recorded "#226-legacy defect, boundary-ruled to #243" — THIS
  family), so the existing headerScoped flag CANNOT carry the boundary:
  the veto site rides the body arm deliberately. Per the repo's recorded
  javac ruling (InheritedSuperclassResolution:205-214, JDK-4901280),
  javac binds a class-header spelling to the import even when an
  inherited member namesake exists — blanking it there would silently
  drop a veto and FABRICATE a bean (the primary bug class).
  **Scope arms defined precisely (round-4 finding 1)**: BODY =
  `inheritedMemberTypeShadowsImportIncludingSelf` (the owner's own
  inherited members + the enclosing chain); HEADER =
  `inheritedMemberTypeShadowsImport` (ENCLOSING-CHAIN ONLY — the exact
  variant `ArcVetoScanning:91` consults today; a type's own superclass
  is not yet in scope at its own class-annotation sites per the recorded
  ruling). `FrameworkInjectionScanning.canonicalPathDeclared`'s BOTH call
  sites (:196 file-level, :300 nested-member) read class-header
  annotation blocks (`declaringTypeAnnotationBlock`) and are BOTH
  HEADER: chain-only is inert at :196 (top-level owner, empty chain) and
  correct at :300 (the enclosing type's inherited members ARE in scope
  at the nested header; the nested type's own superclass is not).
  **Classification rule (round-3 findings 2/3/5): classify by BLOCK
  KIND, never by channel name, threaded per call site / per row:**
  method parameter lists, method annotation blocks, and the witness key
  path → BODY (this CORRECTS the earlier prose: AutoAddScopeTypesScanning:117
  is `canonicalMethodAnnotation` over `method.annotationBlock()` — a
  method annotation block, BODY, despite the channel name);
  `ArcVetoScanning`'s header block, class-level co-annotations
  (headerScoped=true), class-header blocks (including BOTH
  `canonicalPathDeclared` sites) → HEADER;
  `AnnotationSurfaceRegistry:257/285/297` is row-driven —
  `row.scope() == Scope.CLASS_HEADER ? HEADER : BODY`, evaluated per row.
  C13's mechanics are thereby precise: the veto consult at main rides the
  enclosing-chain variant (inert for a top-level subclass) → the
  subclass stays VETOED at main and C13 is a passing PIN.
  The veto site's HEADER classification carries
  the boundary-ruling receipt in its call-site comment.
- The guard stays:

- PER-OCCURRENCE (the stream filter), never per-method — a method carrying
  both a qualified `@jakarta…Observes` and a shadowed simple `@Observes`
  keeps the qualified fact (K196),
- at the SHARED ADMIT DECISION — the mint (`addMatchingMechanisms`), the
  witness key path (`observesMethodSignatureKeys`), co-annotations, veto,
  and every other `canonicalAnnotationOccurrences` consumer see the same
  verdicts; no witness-only shadow helper may diverge (the K36/K222 rules),
- with the QUALIFIED-CANONICAL PRE-GATE FIRST (a qualified occurrence is
  never blanked by any namesake).

**Mechanical ripple (receipted K155-style)**: `canonicalAnnotationOccurrences`
is static with no `scanner` parameter; threading the scanner AND the
BODY/HEADER scope flag ripples a signature change across every call
site — FrameworkEntrypointScanning:315/342, ArcVetoScanning:70-77,
AnnotationSurfaceRegistry:257/285/297, AutoAddScopeTypesScanning:117,
FrameworkInjectionScanning:150, TextLayer13:233/240,
SourceMetadataScannerConfigurationLayer:39,
SourceMetadataScannerRepositoryLayer:130, AnnotationSurfaceWildcard:125,
InheritedObserverScanning:188 (the exact list is re-verified and
classified BODY/HEADER at implementation; the commit message receipts
it). Prefer threading the `SourceMetadataScanner` instance so every
consumer shares ONE admit decision — no wrapper that skips the guard
(`ownerTypeName == null` keeps its recorded wrapper residual semantics).

**Cost (round-2 finding 5, memo key fixed round-3 finding 4)**:
`IncludingSelf` → `levelShadows` → `extendedSuperclass` →
`selectedTypeFile` scans all `scanner.files()` per call; D5 runs it
inside the per-occurrence stream filter. MEMOIZE the SUPERCLASS
RESOLUTION + MEMBER ENUMERATION per (file, ownerTypeName) — the
shadow verdict itself depends on `simpleName` (`levelShadows` matches
`member.name()`), so memoizing the BOOLEAN would cross-contaminate
annotation names (`Vetoed` inheriting `Observes`'s answer); the memo
holds the resolved superclass's member-type list, and the per-name
match runs live against it. WeakHashMap-by-index memo pattern; receipt
the suite-runtime delta at EVIDENCE (the lane has OOM/budget history).

Blast radius: the extension declines shadowed simple spellings for EVERY
mechanism family, decline-direction and JLS-correct. Sibling sweep (plan
review + suite): enumerate all consumers and verify no existing cell pins
a shadowed-simple mint. Residual (AGENTS): multi-level inheritance chains,
implements clauses, superinterfaces after the first extends name, nested-
type-qualified superclass references, and superclasses outside the selected
file set are NOT followed — a documented false-attribution residual shared
with the site-filter precedent.

Header scope: NOT extended (see above); C13 pins the header exclusion at
the recorded ruling.

### D6 — Inactive-child observer pin (thread 4923679865 sibling; DEFAULT disposition)

The witness channel receives an inactive-candidate-type set, threaded from
the model layer (which owns `AnalysisContext`):

- `BoundedFrameworkModelEntrypointFacts` computes the set once per build
  from `context.bindingCandidates()`: a type is INACTIVE iff it has at
  least one matching candidate row and EVERY matching row has
  `active == FALSE` (fail-open on absent rows, null-active rows, any
  active row, or type-spelling ambiguity — mirroring the injection
  channel's DROP + fail-open ruling 4925229439).
- **Row→type matcher (pinned this round, not deferred)**: match on
  `candidateType` ONLY (never contracts), via
  `canonicalType(row.candidateType(), childFile, scanner)` —
  `BoundedFrameworkModelMetadataState.nonGenericRawEquals`'s
  generics-gated precedent; a row spelling that does not resolve
  (or resolves ambiguously) matches NOTHING (fail-open: the child keeps
  witnessing — a DROP path must over-match nothing, per the
  decline-direction rule). Boundary probes P14: unqualified spelling,
  `$`-names, prefix/suffix overlap, generic-argument rows.
- **Divergence receipts (round-2 finding 3)**: (a) the injection
  channel's `inactiveOwner` ALSO treats profile mismatch as inactive;
  D6 is `active == FALSE`-only — the routed thread's binding contract
  is active=false only, so profile-inactive children still witness in
  the observer channel: RECEIPTED as bounded follow-up scope, stated in
  the PR body. (b) `candidateMetadataActive`/`matchingCandidateMetadata`
  are not structurally reusable at the walk (they key on a scanned
  `BeanCandidate`; the walk holds only type names) — the row-level
  all-rows-FALSE rule mirrors `candidateMetadataActive`'s state
  combination exactly; the re-derivation is receipted here.
- Threaded: `BoundedFrameworkModelEntrypointFacts` →
  `SourceMetadataScanner.messageListenerMethods(framework, inactiveTypes)`
  (the old single-arg signature was REPLACED, not overloaded — the
  scanner method has exactly one caller, and a delegating overload
  would be dead code; receipted here as a deviation from the plan's
  "new overload" wording, zero behavior impact) →
  `FrameworkEntrypointScanning` → `InheritedObserverScanning.
  inheritedObserverSignatures(..., inactiveTypes)` → the child walk skips
  inactive children (an inactive child contributes NO witness — DROP, not
  POSSIBLE-retention).

### D7 — Scan-local child index (behavior-identical refactor, no cell)

`inheritedObserverSignatures` currently walks ALL files × types PER BASE.
Refactor: ONE pass over all files/types resolves each type's
single-level superclass (via `InheritedSuperclassResolution`) and builds
`Map<baseTypeName, List<ChildSite(file, typeName)>>`; the per-base walk
becomes a lookup. Verdict-identical: resolution is deterministic and the
per-base loop's filters (bean evidence, declared keys, name pre-filter)
are unchanged per child. NO unresolved-result cache: only RESOLVED names
are keyed, so the (file, typeName) pair-poisoning hazard (a later-
resolvable name cached as absent) does not arise — the receipt the issue
body requires. The green suite is the equivalence pin (R13 item G: "a
behavior-identical mutation cannot redden"); a fresh RED cell is
impossible for a property main already has, so scan-locality is pinned by
a PASSING isolation cell instead (C12: two `AnalysisContext` instances in
one JVM with different file sets; the second scan's witness carries no
stale first-scan entries) — the no-RED rationale is receipted here and in
the PR body against the issue's "each pinned by fresh RED cells" clause
(the clause governs behavior CHANGES; D7 is a behavior-identical
refactor). D4's single-sourcing is pinned by C5/C6 (the twin guards are
its only consumers) plus mutation P11(i) (a divergent renderer render
must redden exactly them).

PMD GodClass: the channel will grow; if `make java-lint` forces it, add
the class-level `@SuppressWarnings("PMD.GodClass")` with the receipt
javadoc (or extract behavior-identically, placement documented in the
commit message per AGENTS).

## 3. Cell matrix (fresh names; FrameworkEntrypointFactsTest; RED-first)

Controls untouched: `k120NestedAnnotationValueObserverDeclines`, `k125`,
`ObserverSignatureKeyFlagStateTest` (K122/K122b). Every new cell carries a
`Certainty` assertion (POSSIBLE when emitted; the entrypoint ladder never
reaches DEFINITE, #160) and probe-true javadoc.

| # | Cell (name) | Shape | RED at | GREEN via |
|---|---|---|---|---|
| C1 | `strictRetryMultiTypeOverrideSuppressesBaseObserver` | P1 shape | main (base=1) | D1 |
| C2 | `strictRetryOwnerScopedSiblingUndisturbed` | child file also holds a top-level type with a same-name same-arity method | main | D1 (ownerScopedMethods) |
| C2b | `strictRetryRespelledOverrideCollides` | multi-type child, override `@Observes java.lang.String` (K116 flavor under multi-type) | main | D1 |
| C3 | `strictRetryBuildFailedNeverFires` | build-failed index via a MISSING second included source root (the `JavacProducerSignatureCapTest:142-152` precedent — `missing_source_root` trips buildFailed while the present root's members are preserved) + multi-type child RESPELLED override → base KEEPS the extra fact; the child's fact evidence carries NO `javacAbstention` attribute (withSilencedEvidence stripped it). Healthy control = a SEPARATE AnalysisContext with the same files (post-D1 it suppresses — C2b's shape). PROBE-VERIFIED direction (P10, run 2026-12-17: build-failed shape shows the abstention attribute absent from the evidence; healthy control shows `javacAbstention=multi_type_file`) | post-D1 (mutation-verified) | D1 (chain pin) |
| C4 | `commentCorruptedOverrideSuppressesCrossFile` | P5 shape: multi-type BASE file + comment-corrupted child in its own file; base 0, certainty asserted | post-D1 | D2 |
| C4b | `commentCorruptedChildMultiTypeFileSuppresses` | helper in the CHILD file + comment-corrupted child (the thread's original arm) | post-D1 | D2 |
| C5 | `baseSideTextTwinSameFileSuppresses` | one multi-type CU: base strict-retries clean; child declines via type-parameter overload bijection; same text → suppress | post-D1 | D3 |
| C6 | `childSideTextTwinSameFileSuppresses` | one multi-type CU: base text (bijection abstention), child canonical; the colliding base key suppressed, the non-declared base key retained | post-D1 | D3 |
| C7 | `textTwinCrossFileNeverSuppresses` | C5 shape across files → the extra fact is RETAINED (bounded cross-file residual), certainty asserted | post-D3 (pin) | D3 boundary |
| C8 | `inheritedObservesNamesakeDirectMintDeclines` | P2 shape → 0 facts | main (P2=1) | D5 |
| C9 | `qualifiedObservesSurvivesShadowedSimpleOccurrence` | P3 shape: both-spelling method keeps the qualified fact (1), simple-only method declines (0) | main (P3=1,1) | D5 |
| C10 | `inheritedObservesNamesakeWitnessDeclines` | abstract Mid extends Top (Top declares member `Observes`); Mid's simple-`@Observes` method is a lookalike → no witness → no base fact; a qualified-spelling control emits | main | D5 |
| C11 | `inactiveChildDoesNotWitnessObserverKeys` | P4 shape + active=false row → base 0; controls: active row → 1, null-active → 1, no row → 1 | main (P4=1) | D6 |
| C12 | `witnessScanIsScanLocal` (PIN, not RED) | two contexts in one JVM REUSING the same base type name: scan-1 has the witnessing child shape (emits); scan-2 declares only the same-named base with no child → zero base facts in scan-2 (a leaked witness redds; disjoint names would hide the leak — round-2 finding 4). Mechanics (round-3 finding 6): all persistent state is WeakHashMap-keyed by the JavacSourceSymbolIndex instance (JavacMemberGroupIndex:48-51; JavacSourceSymbolIndex.of's shared synchronized WeakHashMap), so two live contexts are naturally isolated — no @Isolated needed; the cell also asserts scan-1 STILL EMITS (else a globally-broken state passes the zero assertion trivially) | n/a (pin) | D7 |
| C13 | `inheritedNamesakeVetoedHeaderStillVetoes` | a CONCRETE subclass whose header carries simple `@Vetoed` (canonical import) while a member type named `Vetoed` is inherited from its superclass → the subclass stays VETOED (its own `@Observes` declines; it witnesses nothing) — pins the veto header boundary the recorded #226-legacy ruling froze (the real header site ArcVetoScanning:70-77 reads with headerScoped=false; the enclosing-chain variant is inert for a top-level subclass) | main (pin — the subclass stays vetoed at main; guards against D5 over-reach) | D5 boundary |

C2's RED is observationally identical to C1 at main (both render the
extra base fact; the sibling method matters only inside the retry) — the
cell javadoc states that mutation P11(b) is the differentiating receipt,
or the cell reads as a pins-nothing duplicate.

Interaction minimums (AGENTS/contract): retry × twin (C5/C6), blanking ×
qualified occurrence (C9), witness × bean gate (C11 + the standing K105
family), retry × blanking (C1's child carries a canonical simple
occurrence — the shared admit gates both), twins × recovery (C5/C6 use
bijection abstentions, NOT comments, so D2 does not preempt the guards —
verified by mutation: disabling D2 must redden C4/C4b ONLY).

## 4. Probes (run, never by inspection)

- P1–P6 above (done; receipts in §1).
- P7: spaced-qualified text-key hygiene — `@ jakarta . enterprise . event .
  Observes` inside a comment-corrupted parameter list leaves no residue in
  the rendered text key (C4-family boundary); if residue exists, the
  cleaner fix is its own commit+cell (D4).
- P8: recovery boundaries — zero window-survivors (escaped-comment
  lookalike javac does not index), UNKNOWN member position (null/negative
  start), multiple survivors, ERROR-TYPED survivor → text key retained in
  every case.
- P9: K125 control re-run under D1 (obscured nested type renders
  `demo.Child125.java.lang.String`; both facts retained).
- P10: build-failed chain — RUN (2026-12-17): the missing-second-root
  fixture yields a build-failed index with members preserved, and the
  child's fact evidence carries NO `javacAbstention` attribute
  (withSilencedEvidence converted it) while the healthy control's shows
  `javacAbstention=multi_type_file`; C3's asserted direction is
  probe-verified.
- P14: D6 matcher name arithmetic — unqualified row spelling, `$`-names,
  prefix/suffix overlap (a type named `Child` vs `MyChild`), generic-
  argument rows; every unresolvable shape fail-opens to a witness.
- P15: malformed twin-key fail-open — a base key without the `\u0000`
  delimiter under the new guards must fail open exactly like
  `baseKeyNames` does today (no `substring(0, -1)`, no silent drop).
- P16: same-CU path identity — the twin guards' file comparison uses
  absolute-normalized paths (the `sameFileOwnerMembers` precedent);
  probe with equivalent spellings of one path.
- P11: mutation receipts — (a) retry trigger disabled ⇒ red exactly
  {C1, C2, C2b, C3-control}; (b) owner-scoping removed ⇒ red exactly {C2};
  (c) recovery disabled ⇒ red exactly {C4, C4b}; (d) base-side twin guard
  killed ⇒ red exactly {C5}; (e) child-side mirror killed ⇒ red exactly
  {C6}; (f) same-CU gate removed (cross-file widening) ⇒ red exactly {C7};
  (g) inherited-shadow extension reverted ⇒ red exactly {C8, C9, C10}
  (C13 must stay green — the veto header boundary); (h) inactive filter
  removed ⇒ red exactly {C11}; (i) `textSignatureKey` replaced with a
  divergent render ⇒ red exactly {C5, C6}; (j) the veto site's scope flag
  flipped to BODY ⇒ red exactly {C13}. Each mutation run, reverted,
  receipted.
- P12: D5 sibling sweep — every `canonicalAnnotationOccurrences` consumer
  enumerated; the full suite green is the no-pinned-false-behavior receipt.
- P13: D7 equivalence — full suite green before/after the refactor
  (identical HEAD diff only refactor).

## 5. Pitfall preemptions (from the issue body)

- JLS: the shadow gate is per-binding-marker, qualified pre-gate first
  (K222); inherited member types shadow single-type AND on-demand imports
  (K36) — at the shared admit decision.
- The retry fires ONLY on `multi_type_file` from a non-build-failed index
  (C3, P10).
- Cross-file text twins never suppress via the twin guards (C7); the
  twin-residual class is enumerated: base-side, child-side, cross-file
  (bounded by D2 to non-comment abstentions), and the intra-CU namesake
  over-suppression on both guards (decline-direction, unpinned, javadoc).
- K155: the standard path's unscoped list is the documented baseline. The
  receipt cites the structural fact: `JavacSourceSymbolIndex`'s extractor
  (`visitClass` over every class — nested/local/anonymous included) feeds
  `typesIn`, so a single-type file provably has no second type and the
  standard bijection's unscoped sibling list IS owner-scoped — verdict-
  identical today, and unifying the lists would change nothing but must
  still be re-derived by any future cleanup.
- The inactive-child boundary is ADMIT-direction; the PIN is the default;
  no owner escalation was given, so D6 implements the pin.
- Every javadoc claim probe-true; assertion messages state the current
  contract; receipted boundary paragraphs get their pin or their cell.
- Stale-prose audit (post-D1): K125's cell javadoc
  (FrameworkEntrypointFactsTest:13929-13936, "the child's
  multi_type_file abstention ... its key stays TEXT") and
  `observerSignatureKey`'s own K125 paragraph
  (InheritedObserverScanning:416-425) become FALSE when the strict retry
  canonicalizes the child — both rewritten in the same commit as D1's
  GREEN, and the one-side-correlated mixed-domain paragraph in the same
  javadoc is updated to the post-D3 truth (same-CU twins suppress;
  cross-file mixed-domain stays the documented extra-fact residual,
  narrowed by D2 to non-comment abstentions). Post-D5:
  `inheritedMemberTypeShadowsImportIncludingSelf`'s javadoc scopes itself
  to "method bodies … the quartz receiver call sites" — rewritten in D5's
  GREEN to the parameter-list/annotation-block scope with the JLS 6.3
  receipt (inherited member types are in scope throughout the entire
  body of C, including method headers) — round-2 finding 6.
- Scan-global diagnostics: none of D1–D6 adds a diagnostic (all evidence
  stays in the per-member abstention channel); if one ever lands, the
  commit message states the isUnique blast radius.

## 6. Gates, commits, order

Gates after every GREEN/REFACTOR: `make adapter-test` (zero failures),
`make java-lint` (zero findings, pinned JDK via
`JDK_HOME="$(bash spike/scripts/bootstrap-jdk17.sh)"`), and
`make adapter-coverage` at EVIDENCE (85% floor). All by EXIT CODE (the
`-Dtest=` filter artifact fails the second surefire execution with EXIT=1
— known, not a test failure; single-cell runs are read from the first
execution's report).

Commit order (round-4 finding 2 — the D4 extraction precedes the guards
that consume it): PLAN_301_01 → REVIEW_301_plan_NN (adversarial rounds
appended) → RED_301_1/GREEN_301_1 (D5 cells C8–C10 + the C13 boundary
pin) → RED_301_2/GREEN_301_2 (D1 cells C1–C3) → RED_301_3/GREEN_301_3
(D2 cells C4/C4b) → REFACTOR_301_1 (the D4 `textSignatureKey` extraction,
behavior-identical, landed BEFORE the guards that consume it — a
hand-rolled render inside RED_301_4 is the exact "silently never
matches" defect D4 forbids) → RED_301_4/GREEN_301_4 (D3 cells C5–C7) →
RED_301_5/GREEN_301_5 (D6 C11) → REFACTOR_301_2 (D7 child index,
behavior-identical) → EVIDENCE_301 (P7–P16 mutations + all gates).
RESOLUTION-301.md at EVIDENCE.

PR: opens closing #301, body carries the 4950954466 bounding-decision
receipt + the thread disposition; merge order B before C (#302); owner
approval required before merge; `@coderabbitai full review` loop per
AGENTS (inline replies ≥65s apart, never resolve bot threads manually).

## 8. Post-push CodeRabbit round 1 (PR #335) — the resolution plan

Four Minor findings, each restated verbatim as the spec of record, with
sibling sweeps, probes, and stale-prose audits.

### F1 — thread 4972623824 (InactiveWitnessTypes: unqualified-row ambiguity)

> "An unqualified `candidateType` such as `Child` resolves against each
> child's own file. With `a.Child` and `b.Child` in different packages,
> one `active = FALSE` row can match both children. An active `b.Child`
> then loses its inherited-observer witness. Ambiguous simple names must
> not mark any child inactive. Either abstain when the name resolves to
> more than one candidate type, or require qualified metadata for
> inactive rows."

**Policy chosen: ABSTAIN ON AMBIGUITY, NARROWED TO FALSE-ROWS ONLY** (the
review round's finding-1 fold): an AMBIGUOUS row (a candidateType
matching more than one type in the scan) abstains ONLY when it would
vote FALSE — an ambiguous ACTIVE row keeps its veto exactly as today.
This is a strictly-shrinking change vs. today (only ambiguous FALSE
rows lose their deactivation), pure decline-direction, and honors the
bot's "active children unchanged" in the mixed-row cell too. A type is
inactive iff ≥1 participating FALSE row and every participating row is
FALSE, where a matching row participates unless it is an ambiguous
FALSE row. Implementation: pass 1 collects each row's global match
count; pass 2 applies the rule per type. Sibling sweep: the matcher
lives in `InactiveWitnessTypes` only (single consumer); the advisory
channel's own `$`-splitting (`AdvisoryTypeLookup`, `AdvisoryJavacNameAnswers`)
is a javac-backed lookup, not a source-position enclosure walk —
excluded, receipted. Javadoc: the EXISTING ambiguity sentence is
amended to cover cross-file ambiguity (no second sentence — the
stale-prose probe would flag the pair).
Probes: P17 — (a) two same-simple-name children in different packages +
one unqualified FALSE row → BOTH stay witnessed (RED pre-fix); (b) a
qualified FALSE row → only that child drops; (c) an unqualified FALSE
row with only ONE matching type → drops (today's behavior preserved);
(d) the MIXED-ROW cell: a qualified FALSE row on one child + an
ambiguous unqualified TRUE row → that child STAYS witnessed (the active
veto is ambiguity-blind — pins the narrow policy).

### F2 — thread 4972623834 (the $-chain walk is not positional)

> "A legal top-level name can contain `$`. In one compilation unit,
> declare `Outer extends Base` and an unrelated top-level
> `Outer$Independent`. If `Base` declares a public member annotation
> named `Scheduled`, this loop adds that name for `Outer$Independent`.
> The new BODY check then rejects a valid imported `@Scheduled` on
> `Outer$Independent.tick()`. Visit only actual lexical enclosing
> declarations."

Valid — the K147 discipline (positional containment, never a `$`-name
prefix: "a real top-level type named `Repo$X` is not nested inside
`Repo`") applies to the inherited-names walk. Fix in
`inheritedMemberTypeNames`: each `$`-prefix is consulted ONLY when it
names a type DECLARED in the same file (the `typeDeclaration(file,
prefix)` name lookup — a top-level `Outer$Independent` is NOT returned
for `"Outer"`, verified) whose `[start, end)` POSITIONALLY contains the
OWNER type's start (`typeDeclaration(file, typeName).start()` — the
lookup the review round's finding 4 spelled out; the
`isImmediatelyEnclosedByInterface` strict-containment arithmetic). The
INCLUDINGSELF zeroth level needs NO treatment (the review round's
finding 3): it resolves the level name by FULL name through
`typeHeader`/`typeDeclaration`, so a top-level `Outer$Independent`
reads its own header, never `Outer`'s — only the prefix loop borrows
non-enclosing prefixes. `typeDeclaration`'s `findFirst` ambiguity (a
top-level `A$B` coexisting with nested `A→B`) is PRE-EXISTING in
`typeHeader`; the fix neither worsens nor inherits it — receipted.
Real nested classes are unaffected (a `$`-prefix of a genuinely nested
name always has a positionally enclosing declaration); the pathological
`$`-named top-level class stops borrowing shadows. **Blast radius**: the
fix lands in the ONE shared walk, so the veto site, the quartz receiver
sites, and the admit decision all lose the WRONG shadow together — the
old behavior was the FABRICATION direction there too (a wrongly-blanked
veto admits a bean). **Coverage truth (the review round's finding 5)**:
no existing cell exercises this bug shape (K147's `Farm` has no
superclass, so the inherited walk adds nothing for `Farm$X`) — P18a is
GENUINELY NEW coverage; the veto/quartz pins cover real-nesting
non-regression only (the suite + C15 are the equivalence net for real
nesting). The walk's recursive re-entry stays correct: levels are
prefixes resolved in-file, so containment holds at every depth.
Javadoc + the memo comment updated.
Probes: P18 — (a) the `Outer$Independent` shape: the canonical imported
`@Scheduled` on the `$`-named top-level class still promotes and emits
(RED pre-fix); (b) C15 (a REAL `$`-chain) stays green; (c) the full
suite (the real-nesting veto/quartz pins).

### F3 — thread 4972623838 (index-dependent cells need Assumptions guards)

> "Three tests assert index-enabled results but have no guard... Add the
> same guard to these three tests. The opt-out arm stays in K122's
> partition."

Sibling sweep BY RUN (the flag-off analysis): of the 15 new cells,
exactly THREE fail under `flpath.java.symbolindex=false` — C2b and C3's
healthy control (respelled spellings keep distinct text keys) and C7
(identical text keys suppress, contradicting the retained-fact
expectation); every other new cell passes flag-off (its text keys
collide or the cell is index-independent — C4/C4b's flag-off pass
depends on the comment being stripped from the child's rendered text
key, which is exactly why the P19 RUN is load-bearing, never
dispositioned by inspection). The pre-existing suite is flag-off-green
by construction (K122/K122b's dedicated partition). Add
`Assumptions.assumeTrue(JavacSourceSymbolIndex.enabled())` to exactly
those three (the K116 precedent). Coverage receipt: guarding C3 at the
top also skips its build-failed arm (which passes flag-off) — the
bot's own suggested diff does the same; the build-failed arm's
flag-off coverage is sacrificed to the guard, receipted here.
Probe: P19 — run all 15 cells under the flag: the three skip, the rest
pass.

### F4 — thread 4972623845 (retained-fact certainty assertions)

> "C4b checks the retained child's count but not its certainty... Add a
> `POSSIBLE` assertion here. Apply the same check to C2's retained child
> facts and C12's positive control. Also check C11's null-active and
> absent-row controls."

Sibling sweep: every new cell that retains a fact now asserts
`Certainty.POSSIBLE` — C4b (child), C2 (both child facts), C12 (scan-1's
base fact), C11's null-active and no-row controls (the ACTIVE arm
already asserts — do not double-add). The F4 fix also repairs C11's
javadoc promise ("kept-fact controls assert certainty where a fact
survives"), which is currently false prose for the two control arms.
The already-asserted cells (C1, C2b, C4, C5, C6, C7, C9, C10) are
unchanged; C8/C13/C14/C15 retain no facts. Probe: P20 — the suite green
with the new assertions.

## 9. Post-push CodeRabbit round 2 (PR #335) — the resolution plan

Round 1's four threads: three resolved by the bot on the 0e6de86d push;
F2 (posit-ional enclosure) fixed in the same push, reply pending. Two
new Minor findings:

### F5 — thread 4972713149 (interface-owned member types are implicitly public)

> "JLS 9.5 makes every member class and interface of an interface
> implicitly `public`. `isInheritedIntoPackage` checks only explicit
> modifiers and package equality, so an interface member type without a
> modifier is rejected across packages. The name is then missing from
> the inherited-name set. An imported annotation with the same simple
> name is no longer shadowed and can be treated as a CDI injection
> point. Accept interface-owned member types as public. Keep the
> existing `private` and package-private class-member exclusions."

Valid — the miss is the FABRICATION direction. Fix in
`InheritedSuperclassResolution.isInheritedIntoPackage`: a member whose
immediate enclosing type (the walk already proves it is
`superTypeName`) is kind `interface` — including a source-level
`@interface`, which JLS 9.6 defines as a special interface declaration —
is implicitly `public` and accessible across packages. The `private`
exclusion stays (JLS 9.5 members can be explicitly private); class-owned
package-private members keep the same-package-only rule (the K39/K40
receipts unchanged for every non-interface shape). Sibling sweep: every
`isInheritedIntoPackage` consumer (the veto site, the quartz receiver
sites, the admit decision) gets the JLS correction together — the old
miss was the fabrication direction at each. The pre-existing
`isImmediatelyEnclosedByInterface` in FrameworkEntrypointScanning is
private and FILE-scoped (its own enclosure discipline) — not reusable
here; the walk's own owner check already proves the immediate
enclosure, so a `typeDeclaration` kind lookup suffices.
Probes: P21 — (a) an interface-owned unqualified member `Observes`
namesake in package `a`, a bean child in package `b`: the shadow
applies, the observer DECLINES (RED pre-fix); (b) an INTERFACE-owned
`private` member namesake stays excluded; (c) a CLASS-owned
package-private namesake cross-package stays excluded (the K39/K40
semantics — the suite's existing pins).

### F6 — thread 4972713154 (window-first, then the error-type survivor)

> "The error-type guard at lines 125-126 runs on every same-name method
> before the declaration-window filter. An unrelated error-typed
> overload outside the override's window therefore makes
> `identityRecovery` return the standard abstention... Apply the window
> filter first. Keep the single-survivor requirement, then reject the
> survivor if it is error-typed... Update the `identityRecovery`
> javadoc, which describes the all-candidates check as the safe
> direction."

Valid — the review-round-1 fold's "more abstention is the safe
direction" receipt was WRONG here: abstaining the recovery leaves a
text key, the mixed-domain pair fails to collide, and the base gains a
spurious POSSIBLE extra fact — the fabrication direction. The plan's
ORIGINAL wording ("an ERROR-TYPED SURVIVOR abstains") was right; the
implementation review's broader-check fold is reverted to it. Fix:
window filter → single-survivor → reject the error-typed SURVIVOR (the
bot's diff verbatim); javadoc updated back to the survivor wording
(the standard path's pre-uniqueness error check is NOT the mirror —
there the group selection itself needs the error pre-count; here the
window already proves identity).
Probes: P22 — (a) a multi-type base file + a comment-corrupted
override + an UNRELATED error-typed same-name overload outside the
override's window (e.g. `onEvt(@Observes MissingType m)`): the
recovery still fires, the override suppresses the base (RED pre-fix);
(b) an error-typed WINDOW SURVIVOR still abstains (fail-closed);
(c) C4/C4b stay green.

## 10. Post-push CodeRabbit round 3 (PR #335) — the resolution plan

Seven new Minor findings + the still-open F2 thread (fixed and replied;
a follow-up reply points the bot at the post-extraction location).

### F7 — thread 4973039316 (the P8 receipt conflates two error arms)

> "The receipt calls the error-typed window survivor run-verified, but
> describes an unrelated sibling returning `error_type_member`. That
> code comes from standard group correlation. `identityRecovery` returns
> the original `comment_corrupted_parameters` abstention when its sole
> window survivor is error-typed. Record a distinct probe with a
> comment on the error-typed declaration itself, or label that branch
> as checked by inspection."

Valid — the receipt conflated the arms. Fix BOTH: a run probe (the
comment-corrupted AND error-typed override itself — the sole window
survivor — keeps its `comment_corrupted_parameters` abstention, no
fabricated canonical key; an evidence-attribute assertion in the P22
cell) AND the receipt text corrected.

### F8 — thread 4973039323 (dotted nested candidateType never matches)

> "An inactive row for a static nested child can use the dotted
> spelling, such as `demo.Outer.Child`. `matches` compares that name
> with the binary site name `demo.Outer$Child`, so the row does not
> match... Compare both names in one form."

Valid — the loader accepts dotted spellings; the site names are
$-forms. Fix per the bot's diff: compare both sides with `$`
normalized to `.`. Boundary receipt: a package literally containing
`$` (legal, pathological) can collide with a nested spelling — the
over-match drops a witness, the decline direction; receipted in the
javadoc. Cell: a nested child + a dotted FALSE row → inactive (RED
pre-fix).

### F9 — thread 4973039330 (the ladder trust loop skips the inherited shadow)

> "When a route method's mirrors supply no media value, the fallback
> reads the method's arguments through
> `AnnotationSurfaceWildcard.ladderTrustedArguments`... It does not
> apply the inherited member-type shadow check that the canonical
> lookup applies. If a superclass declares its own `@interface
> Consumes`, the canonical lookup rejects a method's
> `@Consumes("shadow")`, but the ladder returns it... Apply the same
> inherited member-type shadow check inside `ladderTrustedArguments`,
> with the scope taken from the row: BODY for method rows and HEADER
> for class rows. Drop each occurrence that this check rejects, and
> keep every other occurrence unchanged."

Valid — the trust loop's PROVEN_CANONICAL verdict admits shadowed
simple occurrences the canonical lookup rejects; a foreign value
becomes a definite route fact (the fabrication direction). Fix inside
the ladder's occurrence loop: drop occurrences whose type equals the
row's simple name AND the inherited shadow fires (the row's scope:
METHOD_BLOCK rows → BODY, CLASS_HEADER rows → HEADER — the
inheritedScope discipline). Cells: (a) an inherited `@interface
Consumes` namesake + a method `@Consumes("shadow")` → the route keeps
its class/default media, never `"shadow"` (RED pre-fix); (b) the
no-shadow control `@Consumes("application/json")` still produces
`application/json` (the bot's explicit control); (c) the method-@Path
twin (the same loop) — the foreign path value does not surface.
Sibling sweep: BOTH ladder consumers (route media + method Path) feed
from the one loop — one fix covers both; the class-header arm rides
HEADER scope (inert for superclass-inherited namesakes by design).

### F10 — thread 4973039334 (C9's symbol assertion)

> "Assert that the mixed method's `observer_parameter_annotation`
> evidence contains only the qualified `@Observes` spelling."

Valid — the count/certainty pair passes even if both spellings leak
in. Add the evidence-symbols assertion.

### F11 — thread 4973039344 (the remaining retained-fact certainty gaps)

> "C3's build-failed child, C6's child, C7's two children, and P17(a)'s
> retained base... add assertions that each retained fact has POSSIBLE
> certainty."

Valid — the sweep list is verified complete by the bot's
also-applies-to ranges; add exactly those.

### F12 — thread 4973039349 (C5/C6 filename mismatch)

> "`Holder301k.java` and `Holder301l.java` declare `public Base301k`
> and `public Base301l`. Javac diagnoses the filename mismatches...
> Name the files `Base301k.java` and `Base301l.java`."

Valid — JLS 7.6: the fixtures must compile cleanly (the multi-type
property is preserved — Base + its package-private child stay in one
file). Rename the fixture files.

### F13 — thread 4973039357 (P17's mixed arm pins nothing)

> "The mixed arm scans `one`, where `Child301s` matches only
> `a.Child301s`. A matcher that ignores *all* ambiguous rows therefore
> passes this arm... give them separate observable base keys... assert
> both witnesses in the ambiguous-FALSE arm and assert that the
> ambiguous TRUE row preserves the witness of the child targeted by
> the qualified FALSE row."

Valid — the arm's fixture makes the TRUE row unambiguous, so the
narrowed policy is not actually pinned. Redesign P17: two bases
(a.BaseA301s / a.BaseB301s, one observed per child) so each witness is
separately observable; the ambiguous-FALSE arm asserts BOTH base
facts; the mixed arm asserts the qualified-targeted child's witness
survives (BaseA=1 — a blanket-ambiguity-ignore policy would drop it
to 0, reddening exactly this arm).

### Order

RED cells first (F8's nested-dotted drop, F9's shadow leak, F13's
redesigned mixed arm, F7's error-survivor evidence), one GREEN commit
covering F7-F13, gates by exit code, push, then the eight inline
replies (F2 follow-up + F7-F13) quoting the new hash, ≥65s apart.

## 7. Plan-review log

- **Round 1** (fresh subagent, 2026-12-17): confidence 72/100. 12 findings
  (1 BLOCKER: header extension contradicted the recorded #159 P2.15
  javac ruling; 4 MAJOR: D2 error-type guard, D2 tagged rendering, D5
  helper/reuse + signature ripple, D6 matcher unpinned, missing cells).
  All folded: D5 restricted to the IncludingSelf body-scope machinery,
  D2 guards added, D6 matcher pinned, C12/C13 added, probes P14-P16,
  stale-prose list extended, K155 structural citation added.
- **Round 2** (fresh subagent, 2026-12-17): confidence 88/100. 7 findings
  (1 BLOCKER: ArcVetoScanning's header site rides the BODY arm
  (headerScoped=false, the recorded #226-legacy boundary) — the inherited
  arm must be gated by a NEW explicit BODY/HEADER scope parameter, and
  C13 re-pinned on the veto site; 1 MAJOR: the witness map's type must
  stay Map<String,Set<String>> with BaseKeyInfo internal to the walk;
  1 MAJOR: D6's profile divergence from inactiveOwner receipted;
  C12 fixture sharpened; D5 cost memoization; IncludingSelf javadoc
  audit; call-site citations corrected). All folded above.
- **Round 3** (fresh subagent, 2026-12-17): confidence 84/100. 6 findings
  (C3/P10's build-failed premise unprobed → RUN P10: the missing-second-
  root fixture verified, abstention attribute absent, control split into
  a separate context; D5 prose mislabeled AutoAddScopeTypesScanning:117 →
  classification by BLOCK KIND; FrameworkInjectionScanning's
  canonicalPathDeclared is both block kinds → flag threaded per call
  site; memo key cross-contaminated annotation names → memo the
  superclass member enumeration, match per name live;
  AnnotationSurfaceRegistry row-driven classification rule; C12
  mechanics recorded). All folded above; P10 run-verified.
- **Round 4** (fresh subagent, 2026-12-17): confidence 90/100, no
  BLOCKER. 2 MAJOR folds: (1) the BODY/HEADER binary redefined —
  BODY = IncludingSelf, HEADER = the ENCLOSING-CHAIN-ONLY variant
  (`inheritedMemberTypeShadowsImport`, what ArcVetoScanning:91 consults
  today), and `canonicalPathDeclared`'s BOTH call sites are HEADER
  (both read class-header blocks; chain-only is inert at the top-level
  site and correct at the nested site); (2) §6 commit order fixed — the
  D4 extraction lands between GREEN_301_3 and RED_301_4, and C13 joins
  the RED_301_1/GREEN_301_1 batch as a passing pin. Both folded.
  Verdict: conditional implement → folds applied.
- **Round 5** (fresh subagent, 2026-12-17, the closure check): both
  round-4 folds verified line-accurate against the code
  (ArcVetoScanning's chain-only consult, canonicalPathDeclared's two
  declaringTypeAnnotationBlock reads, IncludingSelf's self-level split);
  cross-consistency of the P11 mutation list, the C13 batch assignment,
  and the D5 ripple list all coherent. No actionable findings.
  **Confidence 92/100. Ruling: IMPLEMENT — the plan loop is closed.**
