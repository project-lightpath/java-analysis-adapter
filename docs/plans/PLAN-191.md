# PLAN-191 — Member types of implicit classes keep flat names in classic-arm facts (ic3 residual)

Issue #191 (residual from #165 L4 / #187, documented in
RESOLUTION-187.md "Residuals"). Branch
`issue-191-implicit-member-names`.

## 1. Preflight (verified on this head, 2026-12-08)

### Mechanism (source-derived)

- `SourceMetadataScannerTextLayer07.read` routes a compact source file
  (JEP 512, `javaRelease >= 25`, no package, unenclosed method) to the
  implicit class name derived from the file base. The routed `SourceFile`
  has `typeName == simpleTypeName == implicitName` and
  `typeDeclarationStart == 0`; the implicit class has NO textual type
  declaration.
- `typeDeclarations(file)` (TextLayer08) therefore lists only the file's
  TEXTUAL types: a member type `Helper` of the implicit class appears as
  a depth-0 `TypeInfo` with NO enclosing textual type.
- `computeTypeContaining` (TextLayer16:54) builds the owner chain from
  that list: for an offset inside `Helper` the chain is `[Helper]`, and
  the result is the FLAT name `Helper` — a spelling that is not a real
  top-level type (javac's binary is `Nested$Helper`; the index already
  pins this — `Java25ResolverAccuracyTest` ic3: MEMBER entry with binary
  name `Nested$Helper`).
- Every classic-arm fact owner flows through this ONE choke point
  (`typeContaining`/`computeTypeContaining`, memoized in
  `SourceMetadataScannerFileExtracts`): classic main facts
  (`FrameworkMainMethodScanning:46` → callee `declaringType + "#main"`),
  reflection/proxy site types (ReflectionLayer02/03, TextLayer18,
  SourceMetadataScanner:175), injection/bean/route/repository/quartz
  owners, and the name-resolution candidate sets
  (`declaredTypeNames`, `allDeclaredTypeNames`,
  `directMemberTypeCandidates`, `samePackageTypeCandidates` —
  TextLayer17). A single fix at the choke point requalifies all of them.

### Why the flat name is a defect (the issue's primary bug class)

- Wrong-owner attribution: a classic-arm fact names `Helper` — a type
  that does not exist at that spelling.
- Collision: a real top-level `Helper` in another selected file is
  falsely matched by name. Concrete pre-fix manifestations found in the
  audit (all through the flat spelling):
  1. `samePackageTypeCandidates` (TextLayer17:204) filters
     `!candidate.contains("$")` — the compact file contributes FLAT
     `Helper` to that set, so a simple-name lookup for `Helper` from any
     file in the unnamed package returns both the real top-level
     `Helper` AND the compact member — a cross-file false join.
  2. Classic main facts: `Helper#main` (compact member) and `Helper#main`
     (real top-level) become indistinguishable callees.
  3. `FrameworkMainMethodScanning.chainTypeNames` (line 403) renders the
     shadow-scope chain FLAT for compact files
     (`chain.get(0).name()`), so `inheritedMemberTypeCandidates("Helper",
     …)` resolves the REAL top-level Helper's supertypes — a false
     shadow decline for a classic main inside the compact member.

### Guard already in place (why correlation does not borrow)

`JavacMemberCorrelation.correlatedWithIndex` abstains on
`multi_type_file` BEFORE any member lookup: a compact file with member
types has ≥2 indexed types (implicit TOP_LEVEL + MEMBER entries), so the
javac seam cannot borrow a same-named type's shape. The defect is purely
the classic-arm (textual, index-independent) fact spelling.

### Local classes in implicit-class methods (same weakness family)

A local class `L` directly inside a method of the implicit class has NO
textual enclosing type: today it also renders FLAT (`L`); the javac
binary is `Nested$1L` (`Elements.getBinaryName`, the index's spelling).
`isLocalType` returns false (its depth test needs a textual enclosing
type) and `localTypeOrdinal` returns 1 for the null-enclosing branch.
Closed in the same change (AGENTS: close the remaining cells of the
weakness class).

## 2. Design

### 2.1 `SourceFile.implicitClass` (additive record component)

`SourceMetadataScannerState.SourceFile` gains `boolean implicitClass`,
set `true` ONLY in the compact branch of `TextLayer07.read` (the routed
outcome — exactly the condition every downstream consumer needs; release
gating already applied there). The normal branch passes `false`.
Construction sites: TextLayer07 (2) + `ScannerExtractionCacheTest` (3).
No accessor collisions; the record is not serialized.

### 2.2 `computeTypeContaining`: the implicit class is the chain root

For an implicit-class file, the chain renders as
`implicitName('$'(localOrdinal)? memberName)*` — the implicit class
behaves exactly like a normal file's top-level type:

- member type: `Nested$Helper`
- nested-in-nested: `Nested$Helper$Inner`
- local class inside a member type: `Nested$Helper$1L` (existing
  enclosing-aware machinery, unchanged)
- offset inside no textual type: `file.typeName()` (the implicit name —
  today's behavior, already correct)

Non-implicit files keep the existing rendering byte-for-byte.

### 2.3 `isLocalType` / `localTypeOrdinal`: null-enclosing locals in implicit files

- `isLocalType`: a type with NO textual enclosing type in an
  implicit-class file is LOCAL iff `braceDepthAt(file, type.start()) > 0`
  (depth 0 = member of the implicit class; depth > 0 = inside a
  method/initializer body of it) AND it is not inside an anonymous-class
  body (`anonymousTypeContaining(file, type.start()) == null` — review
  r1 finding 4: without the guard, a local class inside an anonymous
  body would flow into `localTypeCandidates` and resolve to the
  spelling `"unknown"`; with the guard it stays unresolvable-abstain,
  today's behavior).
- `localTypeOrdinal` (null-enclosing branch): count same-named
  null-enclosing local types declared earlier in the file + 1 — the
  javac `$1L, $2L` discipline, probe-verified per-name-per-class by the
  plan reviewer (a different-named local restarts at 1: `Nested$1L2`).
  `braceDepthAt` reads literal-masked source (string/char/text-block
  literals masked), so literal braces cannot corrupt the depth.

### 2.4 `FrameworkMainMethodScanning.chainTypeNames` joins the choke point (rev r1, single-name reading)

The shadow-scope chain name is derived as ONE name —
`typeContaining(file, innermostChainType.start())` — replacing the flat
`pkg.Outer$Inner` fold. Consequences, stated explicitly (review r1
finding 2):

- Non-local chains: byte-identical to today's fold.
- LOCAL classes in the chain now render with the `$`-ordinal
  (`Outer$1L`), which — unlike today's `Outer$L` — RESOLVES in
  `declaredTypeNames`, so the local class's inherited member types are
  newly consulted by `inheritedMemberTypeCandidates`. This is a
  deliberate, correct widening of the #186 shadow space: JLS 6.5/8.1
  puts a local class's inherited members in scope at declarations
  inside it, so a classic main inside a local class whose supertype
  declares a member `String` is shadowed and must DECLINE — today it
  wrongly EMITS (a latent false fact of exactly the primary bug class).
  Pinned by j29j. No per-level widening: only the innermost chain name
  is consulted, as today.
- Compact files: the member chain resolves `Nested$Helper`, so a
  sibling top-level `Helper`'s supertypes no longer shadow-decline the
  compact member's main (manifestation 3, pinned by j29h).

### 2.5 `SourceFile`-derived fact identities outside the choke point (rev r1, finding 1 — the "one choke point" correction)

Bean/route/generated fact identities are derived from
`file.typeName()`, NOT `typeContaining` — for a producer declared
inside a member type of a compact file they name the implicit class
(`Nested#produce`), a wrong-owner attribution of the issue's bug
class. Fix, uniform and implicit-gated (normal files byte-identical):

- New scanner helper `factOwner(SourceFile, MethodInfo)`:
  `file.implicitClass() ? ownerTypeFor(file, method) : file.typeName()`.
- `BeanCandidate` carries its `ownerType` (set at construction);
  the identity sites switch to it: `FrameworkBeanScanning:147`
  (candidateId), `SourceMetadataScannerState.BeanCandidate.target()`,
  `BoundedFrameworkModelSpringFacts:51,71,72,115,166`,
  `BoundedFrameworkModelIdentity:224,231,243,251`,
  `SootUpRepositoryDeclaredInvokes:33`.
- `BoundedFrameworkModelGeneratedFacts:43-56` (Quarkus
  generated-source callee/caller/evidence symbol) switches to
  `factOwner` — this seam is gated ONLY on `file.generated()`, so it
  is LIVE for compact files: pre-fix it emitted a wrong-owner
  DEFINITE (`Gen#go`, a method that does not exist on `Gen`).
  Pinned by j29n (implementation review r2 finding 1, RED-first).
- `BoundedFrameworkModelRouteFacts:55` (route callee) switches to
  `factOwner`. NOT cell-pinnable today: compact files produce no route
  candidates at all (the `classAnnotationBlock` visibility gap below),
  so the switch is protected-but-unreachable for implicit files —
  recorded as such, verified by inspection, not by a test (review r1
  finding 1 folded: the switch is now real, and the plan no longer
  promises a j29i2 cell).
- Route scanning in compact files has a SEPARATE, safe-direction
  visibility gap enumerated as a residual: `classAnnotationBlock()` is
  the prefix before `typeDeclarationStart` (0 for compact files), so a
  member type's class-level `@RestController`/`@Path` is invisible to
  `classIsRouteable` and route candidates from compact member types
  DECLINE (abstention, never a wrong-owner fact). The same gate makes
  `FrameworkBeanScanning.addTypeCandidate` (ownerType =
  `file.typeName()`) unreachable for implicit files — the type
  candidate's owner IS the file-primary type when that gate ever
  opens, so it stays on `typeName()` deliberately.
- Comparison sites keep `typeName()` (file-identity equality):
  `BoundedFrameworkModel:617`, `BoundedFrameworkModelCandidateMetadata:55`.
- Enumerated residuals of the same family (documented in
  RESOLUTION-191 with manifestations): the `ProxyTarget`
  default candidateId and Quarkus registrar sites — metadata-gated
  or graph-matched seams where a compact-file member type requires
  framework metadata rows or SootUp graph nodes that do not exist
  for implicit classes in the current fixtures. The fragment-target
  map keys (`SourceMetadataScannerFragmentLayer`'s
  `RepositoryFragment.repositoryType`) are TYPE identities, not
  member-method owners: repository candidates carry
  `ownerType == file.typeName()` by construction, so the
  `fragmentTargetsByRepository` lookup is consistent today; revisit
  if the component gate ever opens for implicit files.

Pinned by j29i (Spring producer fact caller `Nested$Helper#produce`)
and j29n (Quarkus generated-source callee, RED-first) — the route
site is NOT cell-pinnable today (see §2.5: compact files decline the
route/component gates).

### 2.6 What does NOT change (rev r1, corrected)

- The javac index (no baseline re-record; ic3 already pins the MEMBER
  binary name — the textual fix JOINS to it).
- `singleTypeFile` correlation guard and the #186 shadow-space chain
  MEMBERSHIP rules (spelling only joins; j24 and the existing shadow
  suite stay green).
- `typeHeader`'s name-resolved lookup (resolves `Nested$Helper`
  to Helper's own header — strictly more precise than today's flat
  match), anonymous-class `"unknown"`, pre-25 routing (flag false).
- `FrameworkMainMethodScanning.isCompactUnit` keeps its own derivation
  (documented equivalent of the routing conditions; not on the
  `typeContaining` path).

### 2.7 What NEWLY EMITS (rev r1, finding 3 — the corrected "unchanged" claim)

- The launch-protocol arm: `JavacLaunchProtocol.launchableMain`
  resolves the owner through the SAME-file-filtered index lookup
  (JavacLaunchProtocol:80-88) — NOT through the `multi_type_file`
  correlation guard. Pre-fix, flat `Helper` resolved no same-file
  index entry, so a non-classic main inside a compact member type
  DECLINED; post-fix `Nested$Helper` resolves (dual-keyed index, same
  file, unique) and the `jep512` fact emits with callee
  `Nested$Helper#main`. The emission is CORRECT (javac compiles and
  launches `Nested$Helper`; pinned by the e2e member-launch cell).
- Mirror lookups through `JavacFrameworkMemberLookup`
  (`FrameworkBeanScanning:176`, `FrameworkRouteScanning:192`) newly
  resolve for compact member declarations — same-file shape truth,
  correct direction, enumerated here.
- The default lane (pre-25 runtime, release_clamped index) sees none
  of these: the index declines before owner resolution.

## 8. CodeRabbit round 2 — the unresolved-thread fold (round 6)

CodeRabbit's follow-up on the two replied threads (both still
unresolved on `d4a7e5d5`):

### 8.1 The per-request ordinal pass is still superlinear (TextLayer15)

The REVIEW_191_05 fold replaced the per-type stream recount with one
declaration-order pass — but the pass still runs once PER REQUESTED
local type, and each earlier same-named candidate pays
`enclosingType` (a full declaration scan) directly and again inside
`isLocalType`. N same-named locals therefore cost O(N·D²) — the
cubic shape CodeRabbit flagged survives (1000 locals ≈ 10⁹
declaration comparisons).

Fix — compute the table ONCE PER FILE, memoized in
`SourceMetadataScannerFileExtracts` (the `typeContaining` precedent),
covering BOTH `localTypeOrdinal` branches (plan review r6 finding 2:
the enclosing-aware branch has the identical per-request O(N·D²)
shape — N same-named locals inside one textual type of a NORMAL file
cost the same cubic; closing both cells of the weakness in one
change):

- TextLayer15 gains `buildLocalOrdinals(SourceFile)`: one pass over
  `typeDeclarations(file)` in declaration order; for every LOCAL type
  (`isLocalType` true — null-enclosing locals exist only in implicit
  files, enclosing-aware locals in any file), the per-(scope, name)
  counter increments and the map records `start → ordinal`, where the
  SCOPE is `enclosingType(file, type).start()` (null-enclosing → the
  implicit top scope, keyed apart from any declaration start). This
  reproduces both branches' exact semantics (same name, isLocalType,
  same enclosing scope, earlier declaration) in one O(D²) pass per
  file — one `enclosingType` scan per declaration — not per request.
- `FileExtracts` memoizes the map (synchronized lazy build, like
  `typeContaining`); `localTypeOrdinal` becomes
  `isLocalType(file, type) ? memo.getOrDefault(type.start(), 1) : 1`
  for both branches. This is CALL-SITE-identical (both callers guard
  with `isLocalType` before calling, and no test calls
  `localTypeOrdinal` directly), but not method-level identical
  (plan review r7 finding 1): today's enclosing-aware branch has no
  requested-type guard, so for a member type `H` declared after a
  same-named local `H` in the same textual enclosing
  (`class Outer { void m(){class H{}} class H{} }`), the method
  returns 2 today and 1 under the guarded lookup — dead at every
  call site, unobserved by any caller, and unpinned by direct units;
  the method-level contract tightens to 1 for non-locals, stated here
  rather than claimed away.

Scaling regression cell **j29o** — a large-N CORRECTNESS cell with a
hang guard, after THREE wall-clock oracle designs were tried and
empirically rejected (all receipts from this fold's runs):

1. **Absolute** (N=2000, `@Timeout(180)`): post-fix measured 3.5 s
   standalone but 262 s under the parallel lane at machine load ~120
   (an unrelated build) — timed out; the 352 s pre-fix discriminator
   was itself measured under load, so a calm fast runner compresses
   it toward the timeout. Machine-relative in both directions.
2. **Lane-conditioned** (the r7 design): the lane measurement IS the
   noisy one above; no stable lane number exists on a shared
   workstation.
3. **In-run ratio** (N=300 baseline vs N=1200, 20× threshold):
   defeated by 15× minute-scale load variance — the SAME N=2400 run
   measured 58.5 s and 4.1 s minutes apart; consecutive in-test
   measurements at different sizes land in different load regimes
   (observed: N=300 at 664 ms, N=1200 at 26.2 s, both post-fix).

Post-fix scaling is near-linear when uncontended (N=2400 in ~4.1 s,
flag-off serial probe; N=300 in ~0.3 s). The committed cell therefore
pins CORRECTNESS at N=2000 — all 2000 ordinal spellings
`Nested$1L#main` … `Nested$2000L#main` present and distinct, no flat
`L#main` — at a size where the per-request implementation took
minutes, with `@Timeout(600)` as a hang guard only (worst observed
lane elapsed 262 s, comfortably inside). A deterministic
operation-count oracle would need test instrumentation in production
code — rejected. Pre-fix probe numbers for the record: 4.7 s at
N=500, 13.4 s at N=1000, 352 s at N=2000, serial, under load.

### 8.2 The residual conflates two lookups (RESOLUTION-191:150-157)

The original residual bullet still implies the in-scope member
`Nested$Helper` should win for `Class.forName("Helper")` — wrong for
that surface: the literal is a BINARY name, and resolving the
top-level `Helper` is correct (j29k's 25+ branch pins it). The bullet
is consolidated with the later REVIEW_191_05 bullet (line 224) into
ONE residual that separates:

- BINARY-name lookup (reflection literals): correct as-is on a
  real-25 index; unproven duplicate_target on the clamped lane.
- SOURCE-name (simple-name) resolution — the lexical ladders
  (`resolveContractType`/`AdvisoryTypeLookup`) and the index's
  simple-name class lookup (`JavacReflectionTargets.classLookup`):
  site-scope-unaware on BOTH arms, the pre-existing residual —
  pre-fix behavior, no regression (a colliding simple name can
  resolve a sibling over an in-scope member when the other arm
  declines; the in-scope member should win per JLS 6.5, which is
  exactly what the ladders do not model). Fixing this needs
  scope-aware resolution on the ladders/index — work outside #191's
  textual-extraction scope (the disposition clause preserved from the
  original bullet, plan review r6 finding 4).

### 8.5 Round-7 plan-review fold

The round-7 review (session ses_da5291b7dffegy1o1LSVhG4Wfe, verdict
PLAN-REWORK — three MINOR plan-text findings; the unified-table
semantics, memo placement, j29k amendment, and residual consolidation
verified correct against the code) folded: finding 1 (the
"behavior-identical" claim corrected to call-site-identical — the
method-level contract tightens to 1 for non-locals, dead at every
call site, stated in §8.1); finding 2 (the post-fix measurement
pinned to adapter-test lane conditions with a ≤ 60 s / 3× headroom
numeric budget — a figure that died with the r7 wall-clock design it
calibrated: the shipped correctness cell's lane receipt is 167.3 s,
meeting the budget's surviving intent, the 3×-headroom reading,
against the final @Timeout(600) guard — implementation review r9
finding 1); finding 3 (the JLS 6.5 citation, the "pre-fix
behavior, no regression" qualifier, and the
`JavacReflectionTargets.classLookup` seam symbol carried into the
§8.2 residual).

The stale PLAN §3 j29k matrix row ("the resolved target names the
in-scope member") is amended in the same commit (plan review r6
finding 3 — the committed test asserts the opposite, correctly).

### 8.3 Gate receipts

CodeRabbit asked for confirmation of `make adapter-test` and
`make java-lint` on the final revision: both passed on `d4a7e5d5`
(receipts in REVIEW_191_05) and CI is green on that head; they are
re-run on this fold's head and stated in the inline reply.

### 8.4 Round-6 plan-review fold

The adversarial plan review (session ses_da536f7d0ffeNceL6H4xNAUgLD,
verdict PLAN-REWORK) folded: finding 1 (the "minutes at N=1000"
estimate was wrong — the empirical probe measured 13.4 s pre-fix at
N=1000, so the cell is calibrated to N=2000/@Timeout(180) with the
measured 352 s pre-fix discriminator); finding 2 (the memo extends to
the enclosing-aware branch — both `localTypeOrdinal` branches become
lookups into one unified per-file table); finding 3 (the stale §3 j29k
matrix row amended); finding 4 (the scope-aware-resolution
disposition clause preserved on the source-name residual).

## 3. Test matrix (pyramid: business-level fact assertions)

Default lane (`FrameworkEntrypointFactsTest`, release 25, textual arm —
runs under any lane JVM):

| Cell | Fixture shape | Assertion (RED pre-fix) |
|---|---|---|
| j29 | `Nested.java`: member `class Helper { public static void main(String[] a) {} }` + unenclosed `void main()` | exactly 1 classic fact callee `Nested$Helper#main`; ZERO facts with flat `Helper#main` |
| j29b | nested-in-nested `Helper.Inner` classic main | callee `Nested$Helper$Inner#main` |
| j29c | member type NAMED like the implicit class (`class Nested {}` in `Nested.java` — javac-LEGAL, compiles to `Nested.class` + `Nested$Nested.class`, reviewer probe) | no collapse: callee `Nested$Nested#main`, and the implicit class's own classic identity stays distinct |
| j29d | j29 + sibling real top-level `Helper.java` with its own classic main | BOTH facts present, distinct callees `Nested$Helper#main` / `Helper#main`, each exactly once |
| j29e | annotated member main (`@Deprecated`) | callee `Nested$Helper#main` (declarationStart/annotation-block interplay) |
| j29f | local class in the implicit main: `void main() { class L { public static void main(String[] a) {} } }` | callee `Nested$1L#main` (the javac binary discipline) |
| j29f2 | TWO same-named locals in two implicit-class methods, each with a classic main | callees `Nested$1L#main` AND `Nested$2L#main` (the per-name counter; probe-verified javac discipline) |
| j29f3 | local class inside a MEMBER type's method | callee `Nested$Helper$1L#main` (the enclosing-aware machinery under the new root) |
| j29g | second fact family through the choke point: reflection `Class.forName` inside `Helper.go()` | reflection fact's caller/site carries `Nested$Helper#go`, never flat `Helper` |
| j29h | j29 shape where the REAL top-level `Helper` extends a type declaring a member `String` | the compact member's classic main is NOT shadow-declined by the sibling's supertype (manifestation 3; pre-fix false decline) |
| j29i | Spring `@Bean` producer inside the compact member `Helper`, surfaced through an `@Autowired` injection binding (bean metadata OBSERVED) | the bean-candidate id is `Nested$Helper#produce(…)`, never `Nested#produce(…)` (§2.5 finding 1; non-vacuity guarded) |
| j29j | NORMAL file (release 17): classic main inside a LOCAL class whose supertype declares a member `String` | the main DECLINES (the local class's inherited String is in scope, JLS 6.5/8.1; pre-fix wrongly emits through the unresolvable flat fold `Outer$L` — review r1 finding 2's delta cell) |
| j29k | `Class.forName("Helper")` inside the compact implicit main + sibling real `Helper.java` | pre-25 runtime: the colliding literal stays UNPROVEN (duplicate_target); real-25 runtime: the proven target is the top-level `Helper` — CORRECT, the literal is a binary name (manifestation 1; wording amended r6) |

java25 lane (`Java25EndToEndTest`, fixture `compact-member-classic`,
pinned Temurin 25.0.5.1+2): `Nested.java` (member Helper classic main +
implicit no-arg main) + sibling `Helper.java` classic main +
`MemberLaunch.java` (member Helper with an instance no-arg main). Asserts
the compiled binaries `Nested$Helper.class` /
`MemberLaunch$Helper.class` exist (the wrong-owner risk is real), the
member classic main is launchable by binary name, and the analyze output
carries `Nested$Helper#main` as `jvm-main-entrypoint` distinct from
`Helper#main`, plus the NEWLY-EMITTING launch-protocol fact
`MemberLaunch$Helper#main` (§2.7, review r1 finding 3). No
observation-record change (index side untouched).

No new count gates anywhere (owner policy 2026-12-08).

## 4. TDD

- PLAN_191: this document. Rev r1 folds the adversarial plan review
  (session ses_da9b8082fffeBtcu719oLsurMZ, verdict PLAN-REWORK):
  finding 1 (bean producer identities, §2.5), finding 2
  (chainTypeNames single-name reading + the normal-file local-class
  delta, §2.4/j29j), finding 3 (launch-protocol/mirror seams newly
  emit, §2.7 + e2e member-launch cell), finding 4 (anonymous-body
  guard in isLocalType), finding 5 (j29c shape is javac-LEGAL —
  reviewer probe: compiles to `Dup.class` + `Dup$Dup.class`), finding 6
  (matrix cells j29f2/f3/i/i2/j/k).
- RED_191_01: all cells above, failing against this head (j29/d/f/h fail
  on spelling or presence; j29b/c/e/g fail on spelling).
- GREEN_191_01: §2.1–2.4, minimal.
- REFACTOR_191_01 if the fold admits one (behavior-identical only).
- EVIDENCE_191_01: `make adapter-test` (zero failures), `make java-lint`
  (JDK_BOOTSTRAP at Temurin 17.0.21.1), `make adapter-coverage` (85%
  floor; new branches covered by the cells), `make java25-e2e`
  (JDK25_BOOTSTRAP at Temurin 25.0.5.1+2), `make validator-test`.
- Adversarial plan review (session-dispatched, Engram-grounded) before
  RED; implementation review loop after GREEN until no new addressable
  findings; CodeRabbit on the PR with commit-anchored receipts.

## 5. Residuals (to document in RESOLUTION-191)

- Local classes directly in implicit-class methods stay outside
  `localTypeCandidatesForOwner` (its filter requires a textual enclosing
  type) — they resolve through the general arms only; their fact owners
  are now correctly spelled `Nested$1L`, and index correlation declines
  on `multi_type_file` either way. Not the flat-name defect; recorded.
- Multi-level textual chains under a member of an implicit class keep
  the existing single-file textual limits (same as normal files).

## 6. Control objectives

Classic-arm fact identity is the reachability evidence FedRAMP
(CM-2/CM-4 lineage), SOC2 (CC-8) and OWASP ASVS V14.2 consumers rely
on: a fact naming a nonexistent flat type is a wrong-owner attribution
that can silently wire an uninspected type into an entrypoint chain.
The fix makes the textual arm emit the same binary identity javac
compiles (`Nested$Helper`), verified against the pinned 25 record's
ic3 cell. No runtime attack surface; production change is
name-derivation only.
