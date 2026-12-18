# PLAN-317 — T-2: the binary universe (rung 5) and the universe health gate

Status: the T-2 tier plan of the #264 from-scratch decomposition
(`docs/plans/SPLIT-264-v2.md`, PR-286 branch — SPECIFICATION only).
PR #286's tree (head 1b2fb34b) is SPECIFICATION: its
`WildcardBindingUniverse` binary section and its round-7/10/13/14/15/
18/19/20 cells are read as the acceptance matrix; its code is rebuilt
fresh against the T-1 seam (merged 1e6a12ca). Issue #317.

## 0. Spec basis (verbatim requirements of record)

From SPLIT-264-v2 T-2 body:

- **Goal**: "the tri-state lookup (FOUND / UNREADABLE / ABSENT) over
  the declared binary inputs, with: the single-pass merged verdict
  (any FOUND ⇒ SHADOWED — definite beats abstention; else any
  UNREADABLE ⇒ UNPROVABLE; else PROVEN); confirmed absence =
  `notExists` (exists AND notExists both false is the lookup FAILURE)
  at the entry, the ancestor walk, and the child probe; the
  nearest-existing-ancestor discipline; the format-based archive
  contract (a readable .zip is consulted like a .jar); the UNIVERSE
  HEALTH GATE (a walk that cannot prove uniqueness — an unsearchable
  root can hide a second namesake — degrades UNIQUENESS-DEPENDENT
  definite verdicts (rung-3 SHADOWED, the final PROVEN) to
  UNPROVABLE: the M-2 rule every later definite-emitting rung
  consults; POSITIVE rung-4/5 hits never degrade — a hit is a hit,
  the GROUP D ruling)."
- **Acceptance cells**: "the classfile shadow; the unsearchable-root /
  higher-ancestor / symlink-target / declared-entry-symlink family
  (R10-10, the round-13/14/15 records, R19-3, R20-1); the .zip parity
  (R10-11); the double-read race discipline (R18-11); the health-gate
  cells T-2 can pin at its own merge — the rung-5 UNREADABLE degrade
  (the R7-16/GROUP O shape) and the rung-8 PROVEN block."
- **Pitfalls**: "permission-gated cells carry the privileged-user
  assumption; the reason evidence asserts the EXACT relative path
  (`unreadable_binary_lookup:demo/Path.class`) on the affected marker."

From PLAN-264-coderabbit (the acceptance matrix rows this tier owns):

- **GROUP O (R7-16)**: "Rung-5 tri-state: any entry FOUND ⇒ SHADOWED;
  no FOUND + any UNREADABLE ⇒ UNPROVABLE; all ABSENT ⇒ continue."
- **GROUP D (CR-…954, M-2)**: fact-level visibility, never scan-global:
  the health-gate reasons ride the marker evidence's diagnostics on
  the abstaining fact (the #62 blast-radius rule: a scan-global
  diagnostic would block DEFINITE promotion for the WHOLE scan via
  `isUnique`, and a missing out-of-scope root is common in
  production-only checkouts). POSITIVE rung-4/5 hits stay definite on
  an unhealthy walk ("a hit is a hit").
- **R10-10**: an unsearchable-but-readable ROOT makes the child lookup
  a FAILURE (UNREADABLE), and "the health gate's probe must match"
  (the enumerability probe mirrors the walk: readable AND executable).
- **R10-11**: "the lookup reads any readable zip-format archive; the
  health gate agrees" — the archive contract is FORMAT-based
  (ZipFile open), never extension-based; a non-archive file fails the
  open ⇒ UNREADABLE.
- **R19-3**: "the entry-level discrimination before the ancestor walk:
  exists AND notExists both false ⇒ UNREADABLE."
- **R20-1**: the declared-entry symlink cell "points INSIDE the
  unsearchable directory; both probes asserted false; the marker AND
  the fact-level `unreadable_binary_lookup:demo/Path.class` reason
  asserted."
- **GROUP Y (R18-11/12)**: "the binary read discipline (single-read
  merge, notExists-confirmed absence)" — one pass reads every entry's
  state ONCE; a classfile appearing between two reads can no longer
  flip the verdict; confirmed absence requires notExists (exists false
  AND notExists false is undeterminable — the lookup FAILED).
- **R10-3 (P16 binary arm)**: the rung-5 FQN is entry-independent
  (derived from the occurrence's own package); a FOUND entry that IS
  the canonical classfile is not a shadow — the ladder continues
  (only the shadow answer is suppressed, never the gates).

## 1. Preflight receipts (what exists on main at 1e6a12ca)

- The T-1 seam: `WildcardBindingResolution.adjudicateRaw` — entry
  decline checks → single-static/malformed reason collection →
  duplicate/conflict → `namesakeOrArmVerdict` (the in-file namesake
  rung + the single-type arm) → null fall-through → the T-1
  abstention guard; the poison wrapper at the definite exit; the
  `wildcardEntryGateAbstentionReasons` scanner slot (reset at entry,
  snapshotted into `Adjudication` at return — PLAN-316 §2 reserves
  `unreadable_binary_lookup:<path>` for THIS tier's vocabulary).
- `AnnotationSurfaceWildcard.ladderTrustedArguments` /
  `ladderAmbiguityEvidence` (the LADDER channel; the LEGACY channel
  and all five condition/profile call sites byte-identical, the #283
  ruling). The three route call sites consume the ladder channel;
  signatures do not change in this tier.
- `AnalysisContext`: `applicationClasses()` and `dependencyClasspath()`
  (the DECLARED entries — wildcards and symlinks can be present).
  REVIEW RECEIPT (round 1): `applicationClasses` is NEVER NULL on the
  builder path — `AnalysisContext.normalize` is
  `requireNonNull`-based (AnalysisContext.java:794-796) and both
  accessors normalize (AnalysisContextAccessors.java:42,47-49) — so
  the null guard the reference carried is DEAD CODE here and is NOT
  rebuilt (the AGENTS stale-prose law). The LOADER SWEEP (round 1,
  the plan-breaking question resolved in favor): the builder path
  performs NO existence/IO validation of binary inputs — SOURCE_TREE
  mode validates only that a required source root is DECLARED
  (AnalysisContextInputModeValidator.java:32-36; the classpath checks
  fire only for BINARY_ARCHIVE, line 87); manifest-absent +
  non-empty classpath passes with `Provenance.forTesting()`
  (DependencyCoordinateManifestValidator.java:25-34); the two-arg
  harness path never builds a SootUp view, `resolveDependencies`
  records skipped entries without throwing
  (SootUpInputLocationFactory.java:108-136), and the downstream
  consumers are fail-tolerant (ServiceLoaderProviderClassfile.java:
  96-103; AdvisoryJavacGroupCompiler.java:367-371;
  SourceMetadataScannerConfigurationLayer.java:147-162) — so symlinked,
  looping, corrupt, and missing binary inputs all survive
  `analyze(builder.build(), AnalysisGraph.empty())` (end-to-end
  receipt: the reference cells ran this exact invocation green for
  18 rounds).
- `AdvisoryDeclaredRootWalk(context, scanner)` on main: lazily walked,
  `missingDeclaredRoots()` / `unparsedDeclaredFiles()` /
  `walked()`; the scanner has NO memoized accessor on main — this
  tier adds `declaredRootWalk()` (synchronized memoization, the
  reference shape; every consult would otherwise re-walk all roots).
- `scanner.context` is package-private accessible (the
  `JavacMemberCorrelation` precedent).
- The legacy `SourceMetadataScannerConfigurationLayer.dependencyContains`
  (repository lane): UNTOUCHED — its boolean contract stays
  byte-identical; the repository lane's ladder migration is T-8's.
- Harness: `AnnotationSurfaceMatrixSupport.quarkusRoutes(temp, root)`
  builds contexts with `applicationClasses(temp/classes)` (a
  NONEXISTENT path — declared-absent, §1a: healthy, so every T-1 pin
  survives the health merge unchanged — probed: no T-1 fixture ever
  creates it). `WildcardBindingSkeletonTest` carries the
  builder/seamVerdict/routeDiagnostics patterns this tier reuses.
- Scratch probes (jshell, 2026-12-17, receipts below §4): the symlink
  LOOP is undeterminable at both the entry and the child level
  (exists=false, notExists=false — the R19-3 shape, DETERMINISTIC
  under a privileged user); a corrupt jar fails the ZipFile open
  (ZipException ⊂ IOException — DETERMINISTIC); a .zip is consulted
  by ZipFile with case-sensitive getEntry; plain getEntry does NOT
  see `META-INF/versions/9/...` entries (the MR-jar residual,
  registered on the parent); a dangling symlink reads ABSENT
  (notExists=true, nearest-existing-ancestor readable); the local
  host runs UNPRIVILEGED (permission bits effective locally), the
  helios08 gate host runs as root (the chmod cells skip there via
  the reference's `Assumptions.assumeTrue` root-skip discipline).

## 2. Design

### 2.1 The fresh class `WildcardBindingUniverse` (package-private)

Holds ONLY the T-2 surface (T-3/T-4 grow it later):

- `enum BinaryLookup { FOUND, ABSENT, UNREADABLE }` — the tri-state.
- `static BinaryLookup binaryEntryState(Path entry, String relative)`
  — the CR-…197 tri-state lookup of one relative classfile on one
  declared entry (rebuild of the reference shape, probed):
  1. `!Files.exists(entry)`: `!Files.notExists(entry)` too ⇒
     UNREADABLE (R19-3, the entry-level discrimination FIRST);
     else the NEAREST-EXISTING-ANCESTOR decides (walk up: the first
     ancestor whose exists() is true answers readable+executable ⇒
     ABSENT, else UNREADABLE; an undeterminable ancestor ⇒
     UNREADABLE; no ancestor ⇒ ABSENT).
  2. `Files.isDirectory(entry)`: the PARENT-AWARE ancestor walk over
     the child chain (`binaryAncestorWalk`): the ENTRY's own
     searchability gates every child lookup (R10-10: not
     readable+executable ⇒ exists/notExists discrimination); a level
     that is unreachable THROUGH its traversable parent is decided by
     the parent level's probe (the reference's bottom-up rule);
     confirmed absence requires `notExists` (R18-12); NULL when the
     chain is clear, then `Files.isRegularFile(child)` ⇒ FOUND,
     `notExists(child)` ⇒ ABSENT, else UNREADABLE.
  3. Otherwise (a regular file): FORMAT-based archive consult —
     `new ZipFile(...)`; getEntry != null ⇒ FOUND, else ABSENT;
     IOException ⇒ UNREADABLE (a corrupt jar, a non-archive file —
     the R10-11 contract; a .zip is consulted exactly like a .jar).
- `static Verdict binaryShadowVerdict(scanner, file, simpleName,
  List<String> reasons)` — the single-pass merged rung-5 consult
  (R18-11: ONE pass, each entry read ONCE, any FOUND returns
  immediately — definite beats abstention): media =
  applicationClasses + dependencyClasspath entries (no null guard —
  §1 receipt);
  FOUND ⇒ SHADOWED; no FOUND + any UNREADABLE ⇒ append
  `unreadable_binary_lookup:<relative>` ONCE PER PASS via
  `addDeduplicated` (the relative path is entry-independent — the
  same reason for every unreadable entry; the reason set is
  kind:detail, the T-1 dedup discipline) and UNPROVABLE; all ABSENT ⇒
  NULL (continue — at T-2 the PROVEN baseline is T-6's rung 8; the
  reference's all-ABSENT PROVEN exit is NOT rebuilt). The reference's
  `catch (AccessControlException | UnsupportedOperationException)`
  runtime guards are DELIBERATELY DROPPED (round-2 review NIT): the
  manifestation set is empty on this harness (no SecurityManager is
  installed anywhere in the suite — the probes throw plain POSIX
  IOExceptions, which the exists/notExists/ZipFile paths already
  contain); disposition recorded per the AGENTS weakness law.
- `static boolean binaryEntryEnumerable(Path entry)` /
  `static boolean jarReadable(Path entry)` — the health-gate probes,
  matching the walk's own discrimination (R10-10: readable AND
  executable for directories; ZipFile open for archives; a missing
  entry is declared-absent ⇒ enumerable, §1a).
- `static List<String> universeHealthReasons(scanner)` — the
  fact-level health vocabulary: `missing_declared_root:<root>` and
  `unparsed_declared_file:<file>` from the declared-root walk, plus
  `unreadable_binary_input:<path>` for every EXISTING declared binary
  input that is not enumerable. The `<path>` spelling is the entry's
  ABSOLUTE NORMALIZED toString (the accessor's own shape — pinned so
  the cell's reason text is deterministic across `@TempDir` runs).
  The binary reasons are collected INDEPENDENTLY per input — an
  unreadable dependency entry reports when applicationClasses is
  healthy, and vice versa (the reference MINOR-4 fold, restated
  correctly). EMPTY when the universe is healthy.
- `static boolean declaredUniverseHealthy(scanner)` —
  `universeHealthReasons(scanner).isEmpty()`; the M-2 consultable API
  (T-3's rung-3 SHADOWED degrade and T-6's rung-8 PROVEN block wire
  against it; at T-2 it is pinned by seam cells only — no production
  consumer is fabricated, per the T-1 dead-code discipline).

### 2.2 The ladder wiring (inside `WildcardBindingResolution`)

In `adjudicateRaw`, the null fall-through of `namesakeOrArmVerdict`
consults rung 5 BEFORE the abstention guard:

```java
if (definite == null) {
  // Rung 5 — the same-package BINARY shadow (T-2):
  Verdict binary = WildcardBindingUniverse.binaryShadowVerdict(
      scanner, file, simpleName, reasons);
  if (binary == Verdict.UNPROVABLE) {
    return Verdict.UNPROVABLE;   // the unreadable_binary_lookup reason rides the slot
  }
  if (binary == Verdict.SHADOWED) {
    // R10-3/P16 binary arm: the canonical's OWN classfile is not a
    // shadow — only the shadow answer is suppressed, never the gates.
    String binaryFqn = (file.packageName().isBlank() ? "" : file.packageName() + ".")
        + simpleName;
    definite = canonicalFqns.contains(binaryFqn) ? null : Verdict.SHADOWED;
  }
}
// the abstention guard: null ⇒ UNPROVABLE (unchanged)
// the poison wrapper: a collected entry-gate UNKNOWN degrades the
// definite exit (rung 5's SHADOWED included — never a definite
// verdict over a possibly-error-typed site; unchanged T-1 code path)
```

And in `adjudicate` (the wrapper), the health-gate REASON merge —
the CR-…954 fact-level ruling, adapted to the T-1 snapshot
discipline:

```java
Verdict verdict = adjudicateRaw(...);
if (verdict == Verdict.UNPROVABLE) {
  // GROUP D: the health reasons ride the abstaining marker's
  // evidence — per fact, never a scan-global diagnostic. Rung
  // reasons (collection order) stay first; health reasons append.
  for (String reason : WildcardBindingUniverse.universeHealthReasons(scanner)) {
    addDeduplicated(slot, reason);
  }
}
```

The merge runs BEFORE the `Adjudication` construction — the snapshot
is taken after the merge (`return new Adjudication(verdict, slot)`;
round-2 review MINOR: a merge after the snapshot-in-the-return would
be a silent no-op).

Design notes:
- The rung-5 `unreadable_binary_lookup` reason is appended DURING
  `adjudicateRaw` (the snapshot discipline — no live-field read, the
  T-1 contract); the root-level health reasons are merged at the
  wrapper for EVERY UNPROVABLE verdict (the reference's
  ambiguityEvidence shape: the marker evidence is built only on
  UNPROVABLE, so definite verdicts and NOT_WILDCARD_BOUND stays
  reason-free; the reference's `lastBinaryLookupFailure` live slot is
  NOT rebuilt — the T-1 slot subsumes it).
- Determinism: `universeHealthReasons` is a pure function of the
  scanner state (context + memoized walk) — safe under the T-1
  double-adjudication (trust + evidence) contract.
- POSITIVE rung-5 hits never degrade (GROUP D): the SHADOWED exit
  bypasses the health merge (definite verdicts mint no evidence).
- Performance: the consult opens every declared archive per
  adjudication (twice per site under the T-1 double adjudication) —
  the R7-2 memoization follow-up is the registered parent residual;
  this tier matches the reference's cost shape.

### 2.3 The scanner addition

`synchronized AdvisoryDeclaredRootWalk declaredRootWalk()` on
`SourceMetadataScanner` — memoized, `new AdvisoryDeclaredRootWalk(
context, this)` (the reference shape). No other scanner change.

### 2.4 Reason vocabulary (the T-1 slot contract, amended)

`kind:detail`, appended in collection order, deduplicated:
- `unreadable_binary_lookup:<relative>` — rung 5's UNREADABLE
  (one reason; the relative path is entry-independent — derived from
  the occurrence's own package);
- `missing_declared_root:<root>`, `unparsed_declared_file:<file>`,
  `unreadable_binary_input:<path>` — the health vocabulary (merged at
  the wrapper on UNPROVABLE only).
EMPTY reasons ⇒ `javacRouteAbstentionDiagnostics` stays absent (the
T-1 pin; a shape abstention under a HEALTHY universe is not a gap).
The javadoc pin from T-1 (the mirror-first `firstPresent` keeps the
mirror's empty diagnostics and this vocabulary disjoint) is carried.

## 3. Acceptance cells (RED first, then minimal GREEN)

New test class `WildcardBinaryUniverseTest` (the
`WildcardBindingSkeletonTest` patterns: the R18-5 wildcard fixture
shape, builder-based contexts, `routeDiagnostics`, `seamVerdict`).
The standard fixture: `package demo; import jakarta.ws.rs.*;` +
qualified class `@jakarta.ws.rs.Path("/api")` + simple method
`@Path("/items")`.

RED-by-run on main (the marker/value/reason flips):
1. `binaryClassfileShadowShadows` — applicationClasses with
   `demo/Path.class` (stub bytes; the lookup consults ENTRY
   EXISTENCE, never the classfile bytes) ⇒ route `/api` only, NO
   marker, NO diagnostics (main abstains WITH the marker).
2. `zipDependencyShadowsLikeJar` (R10-11) — a `.zip` dependency
   containing `demo/Path.class` ⇒ SHADOWED, no marker.
   2b. `zipDirectoryEntryIsNotAClassfile` (fresh-eyes round-1 MAJOR
   1) — a zip DIRECTORY entry named `demo/Path.class/` is the
   lookup FAILURE (UNREADABLE — the filesystem branch's directory
   parity; probed: getEntry falls back to the directory entry and
   would fabricate a FOUND ⇒ SHADOWED without the isDirectory
   check), marker + reason.
3. `foundBeatsUnreadable` (the R18-11 merge discipline) — the media
   ORDER forces the merge (impl-review round-1 MEDIUM 1):
   applicationClasses is the deterministic symlink LOOP (UNREADABLE,
   probed FIRST — media order puts applicationClasses before the
   dependencies), the `.zip` dependency holds `demo/Path.class`
   (FOUND, probed second) ⇒ SHADOWED (definite beats abstention), no
   marker — a wrong build aborting on the FIRST UNREADABLE abstains
   and fails the cell.
4. `unreadableDeepBinaryLookupDegrades` (R7-16/GROUP O) — the package
   directory itself chmod-unreadable (content written first, the
   reference's order) ⇒ marker +
   `unreadable_binary_lookup:demo/Path.class` (RED fires on the
   REASON: main's marker carries empty diagnostics). Root-skip
   `assumeTrue(!Files.isReadable(demoDir))`.
5. `unsearchableRootIsLookupFailure` (R10-10) — chmod -x on the
   classes root; assumeTrue(readable && !canExecute) ⇒ marker +
   `unreadable_binary_lookup:demo/Path.class`.
   5b. `directoryNamedLikeClassfileIsLookupFailure` (the §4
   degenerate probe, PINNED — impl-review round-1 MEDIUM 2) — a
   DIRECTORY named `demo/Path.class` inside an existing classes
   root: isRegularFile false, notExists false (it exists) ⇒ the
   lookup FAILURE, probed UNREADABLE by run, marker + reason.
6. `declaredEntrySymlinkIsLookupFailure` (R19-3/R20-1) — the declared
   applicationClasses entry is a symlink INSIDE a chmod-000 dir;
   assertFalse both probes (the cell proves undeterminability before
   asserting); assumeTrue the bits are effective ⇒ marker + the
   exact-path reason.
7. `inaccessibleSymlinkTargetIsLookupFailure` (round-15) — the
   `demo` component inside the classes root is a symlink to a
   chmod-000 target ⇒ marker + reason. Root-skip.
7b. `unsearchableHigherAncestorIsLookupFailure` (round-2 precision:
   this cell pins the R13 ARM of the entry-level ancestor walk — a
   MISSING declared entry whose nearest EXISTING ancestor, at an
   intermediate level above it, is chmod-unsearchable ⇒ UNREADABLE ⇒
   marker + `unreadable_binary_lookup:demo/Path.class`. Root-skip
   assumeTrue. The R14 arm (an EXISTING entry undeterminable through
   an unsearchable intermediate ancestor) is pinned by cell 6/7's
   undeterminable-entry shapes; the walk's deterministic branches
   (existing readable ancestor ⇒ ABSENT) are covered by cell 16's
   existing-classes control and every T-1 plain-abstention cell; the
   UNREADABLE ancestor return is chmod-gated only (noted in §6's
   coverage split).
8. `symlinkLoopEntryIsLookupFailure` (NEW, deterministic — the R19-3
   entry discrimination under a PRIVILEGED host: a looping symlink
   exists=false/notExists=false for every user) — a dependency entry
   that is a symlink loop ⇒ marker + reason. Runs on helios08.
9. `symlinkLoopChildIsLookupFailure` (NEW, deterministic) — a `demo`
   symlink loop INSIDE a real classes root ⇒ the ancestor walk's
   UNREADABLE return fires (the branch the chmod cells cannot reach
   under root) ⇒ marker + reason. Runs on helios08.
10. `corruptDependencyJarDegradesWithReason` (NEW, deterministic) —
    a non-archive `broken.jar` dependency ⇒ UNREADABLE at the archive
    branch ⇒ marker + reason. Runs on helios08.
11. `markerEvidenceCarriesHealthReasons` (CR-…954) — a MISSING
    declared source root beside the plain wildcard abstention ⇒
    marker + `missing_declared_root:` (RED on the reason).
12. `unreadableBinaryInputFailsHealth` — a corrupt jar dependency
    beside a CLEAN lookup (no classfile anywhere) ⇒ marker carrying
    BOTH reasons: `unreadable_binary_lookup:<relative>` (the rung-5
    consult itself fails on the corrupt archive — the archive branch)
    AND `unreadable_binary_input:<broken-jar path>` (the health
    vocabulary), in collection order — cell 13's order pin covers the
    pair (round-1 review MINOR: the cell must name both; a
    single-reason assertion writes a failing cell) — plus the
    rung-8-PROVEN-block surrogate note: the shape's verdict stays
    UNPROVABLE with the reasons when T-6 lands the baseline —
    durable.
    12b. `undeterminableInputFailsHealthToo` (fresh-eyes round-1
    MAJOR 2, deterministic) — an UNDETERMINABLE declared input (a
    looping symlink dependency): the health collector probes with NO
    exists()-precondition — BOTH the rung reason and the
    `unreadable_binary_input:<loop>` health reason ride the marker
    (the gate must never claim a universe it cannot see).
13. `reasonCoexistenceInCollectionOrder` — an unreadable lookup +
    a missing declared root in one fixture ⇒ BOTH reasons, rung
    reason first.
14. `calleeScopedHealthReasons` — the malformed/unreadable fixture
    beside a clean second file ⇒ the reason rides ONLY the affected
    callee's fact.
15. Boundary family (AGENTS: probe by run, never inspection):
    `blankPackageRelativePathShadow` (relative `Path.class`),
    `singleCharPackageShadow` (`p/Path.class`), and the
    `a$b`-package relative spelling (probed: `a$b/Path.class`).
16. `allAbsentNeverMintsProven` (the atomicity guard) — an EXISTING
    classes dir without the classfile ⇒ the T-1 abstention stands
    (marker, declined value, EMPTY diagnostics under a healthy
    universe) — pins that rung 5 does not rebuild the reference's
    all-ABSENT PROVEN exit at T-2.

GREEN regression pins (main already green; guard the new wiring):
17. `canonicalBinaryIdentityIsNotAShadow` (R10-3/P16) — REACHABILITY
    PROBED IN RED (round-1 review MAJOR 2): the fixture puts the site
    in the canonical package (`jakarta.ws.rs`) with the canonical's
    own classfile present. Round-1 sweep found NO framework-package
    exclusion on this tree (no package filter in
    `includesSourceFile` AnalysisContextAccessors.java:156-165, nor
    `selectEntries` SourceMetadataScannerState.java:624-686, nor the
    route arms) — but the fixture is a compile-error shape
    (unresolvable `@jakarta.ws.rs.Path` with no framework jar on the
    harness classpath), and the SPLIT's T-3 record withdrew its
    route-observable twin on a recorded harness limitation. The SEAM
    pin is the load-bearing assertion (the `seamVerdict` consult
    answers UNPROVABLE directly — a wrong rung 5 mints SHADOWED →
    the cell fails); the route-observable arm is a CONDITIONAL pin
    (fresh-eyes round-1 NIT: never a vacuous disjunction — when the
    harness scans the site the marker-present assertion fires; an
    empty route set is the T-3 recorded limitation, registered on
    the parent #264 alongside T-3's entry).
    17b/17c. `canonicalClassfileDoesNotStopTheScanClassesFirst` /
    `canonicalClassfileDoesNotStopTheScanLoopFirst` (CodeRabbit
    round 1 on PR #334): a canonical-only classfile is treated as
    ABSENT for the scan — the pass CONTINUES past it, so a
    canonical FOUND never terminates the scan and never suppresses
    a later (or earlier) entry's `unreadable_binary_lookup` reason
    (the incomplete-scan visibility law; the verdict fails closed
    either way, but the reason identifying the unreadable input
    must ride the marker). Both media orders pinned at the seam:
    canonical classes entry probed FIRST with a corrupt-jar
    dependency after (17b), and a symlink-loop applicationClasses
    probed FIRST with the canonical classfile in a .zip dependency
    after (17c) — the reason asserted with the exact relative path
    `jakarta/ws/rs/Path.class`.
18. `definiteExitsStayUnmarkedUnderUnhealthyUniverse` (GROUP D) — a
    rung-5 SHADOWED site beside a missing declared root ⇒ NO marker
    (a positive hit is a hit).
19. `singleTypeImportArmIgnoresTheBinaryUniverse` — the canonical
    single-type-import PROVEN cell from T-1 re-run with a
    same-package classfile PRESENT (the arm outranks rung 5; the
    import binds regardless of the universe).

Seam-level cells (the `seamVerdict` pattern + direct API pins):
20. `triStateVerdictsAtTheSeam` — FOUND/UNREADABLE/ABSENT × the
    seam's verdict answers (SHADOWED / UNPROVABLE-with-reason /
    UNPROVABLE-empty-reasons).
21. `healthGateApiShapes` — `universeHealthReasons` /
    `declaredUniverseHealthy`: healthy (empty), missing root,
    unreadable input; the enumerability probe matches the walk
    (R10-10).
22. `unparsedDeclaredFileCarriesReason` — a declared root containing
    an unparsable `.java` (no top-level type) ⇒ the reason rides the
    abstaining marker.

Sanctioned edits to EXISTING cells: NONE. The T-1 cells keep passing
unchanged (their `quarkusRoutes` contexts carry a declared-absent
applicationClasses and no dependency entries — the health merge is
empty and rung 5 reads ABSENT; probed). No matrix cell flips in this
tier (rung 5 only NARROWS the abstention; every T-1-asserted marker
stays or is removed by a NEW cell's own fixture, never an edited
one). E2E/JAVA25 LANES (round-1 review MINOR, the sweep completed
one lane further): the e2e route scenarios with real compiled
classes dirs are safe by CONSTRUCTION, not by the healthy-universe
argument alone — both of rung 5's definite outcomes (SHADOWED)
decline the wildcard value exactly as the abstention does, so the
route observables are unchanged; and no e2e/java25 expected-facts
file pins `javacRouteAbstentionDiagnostics` or a wildcard marker
(round-1 receipt: only `WildcardBindingSkeletonTest` references the
attribute; `spring-listeners/wildcard-import-decline` pins
`expectedAbsent`, not a marker, expected-facts.json:12-14). Round-2
completes the per-lane sweep over the OTHER route-fact test classes
that declare created or populated binary inputs —
`FrameworkEntrypointFactsTest` (13 harnesses), `QuarkusGeneratedGateTest`,
`JavaAnalysisAdapterTest` (`nested-service-loader/classes`, real
dependency archives), `JavacMainMethodAuthorityTest`
(`dependencyClasspath(List.of(classes))`) — two-pronged receipt per
class: no fixture carries a same-package annotation-namesake
classfile for a wildcard-scanned simple name (the relative path is
occurrence-package-derived; the real jakarta/javax jars on their
classpaths can never shadow their `com.example`/`demo`-packaged
sites), and no fixture declares an unhealthy input (missing entries
are declared-absent ⇒ enumerable ⇒ healthy).

## 4. Probes (scratch, run before commit; receipts so far)

- Symlink loop: exists=false, notExists=false at entry and child
  level ✓ (jshell, 2026-12-17); corrupt jar: ZipException ⊂
  IOException ✓; `.zip` consulted by ZipFile, getEntry
  case-sensitive ✓; plain getEntry does NOT see
  `META-INF/versions/9/...` (the MR-jar residual — REGISTERED on
  parent #264) ✓; dangling symlink: notExists=true ⇒ ABSENT ✓;
  blank/`a$b` relative arithmetic ✓; local host unprivileged / gate
  host root (the root-skip discipline) ✓.
- STILL TO RUN: the helios08-root behavior of the chmod cells
  (assumeTrue skips) — verified during the gate run by the suite
  report; `Files.isRegularFile` on a directory named
  `Path.class` — RUN AND PINNED: UNREADABLE, fail-closed (cell 5b;
  the impl-review round-1 probe and the cell agree); the
  BLANK-PACKAGE fixture's harness acceptance (round-2 review MINOR:
  the read layer accepts a package-less file —
  SourceMetadataScannerTextLayer07.java:61-96 — but no existing
  route fixture drives one through `quarkusRoutes`; RED-run
  receipt: the route observable fires — cell 15a discriminates on
  the marker removal, green only after GREEN_317).

## 5. Prose that rides the squash

- `WildcardBindingResolution` javadoc: rung 5 filled (T-2), the
  stubbed-rung list updated (3–8 minus 5), the slot contract
  amended (the rung-5 + health vocabularies, the wrapper merge on
  UNPROVABLE), the canonical-binary identity rule.
- `WildcardBindingUniverse` javadoc: the tri-state contract, the
  single-pass discipline (R18-11), the format-based archive
  contract (R10-11), the root-skip/privileged-user assumption on
  the permission-gated branches, the GROUP D fact-level ruling.
- `EntrySurfaceCoverageLedger` entry 9: check staleness (the T-1
  interim text names rung 5 among the abstaining stubs — amend to
  the T-2 interim).
- The reference's stale `binaryEntryEnumerable` comment is NOT
  transplanted (rebuilt fresh with correct prose).

## 6. Gates (helios08, ~/p264t2, sequential; marker-file watchers, not polling)

`mvn clean test` (JAVA_HOME=/root/.cache/project-lightpath/jdk-17.0.21.1+2,
$HOME/.cache/project-lightpath/apache-maven-3.9.11/bin/mvn,
ADAPTER_TEST_PARALLELISM=8) → `make java-lint` (JDK_BOOTSTRAP the
same JDK; refresh ONLY the entries this change shifts, with
rationale) → `make adapter-coverage` (JDK25_BOOTSTRAP=
/root/.cache/project-lightpath/jdk-25.0.5.1+2; 85% floor; the
deterministic cells 8/9/10/15/16/20/21 must cover the
permission-independent branches — the chmod-only branches
(binaryAncestorWalk's entry guard, the level-UNREADABLE under
chmod) are unreachable under the root gate host and are covered
LOCALY by cells 4–7; the bundle floor is the gate-host measure).

TDD: RED_317 (the new cells; the reason assertions and marker/value
flips red by run) → GREEN_317 (minimal: WildcardBindingUniverse +
the ladder wiring + the scanner accessor) → REFACTOR under green.
ONE squashed commit off main; PR title references #317 and #264;
link the PR to issue #317.

## 7. Residuals REGISTERED on parent #264 (never re-fixed here)

- MR-jar versioned entries: plain `ZipFile.getEntry` does not see
  `META-INF/versions/N/...` classfiles (probed) — a shadow visible
  only through a versioned entry reads ABSENT. At T-2 the direction
  is abstention (safe); at T-6 (PROVEN baseline) this becomes a
  false-PROVEN exposure. ADMIT direction; probe question: javac's
  own classpath handling of MR jars.
- Wildcard dependency entries: the consult reads the DECLARED
  entries (the reference shape); a `lib/*.jar` entry's expanded
  archives are invisible to rung 5 (the sootup lane's expansion
  owns them). Same T-2-safe / T-6-exposed shape as above.
- Leading-slash zip entries (fresh-eyes round-1 NIT, probed): an
  entry stored as `/demo/Path.class` is invisible to
  `ZipFile.getEntry("demo/Path.class")` — same T-2-safe /
  T-6-exposed shape; receipted beside the MR-jar residual in the
  class javadoc.
- The sibling divergence, receipted (fresh-eyes round-1 MINOR 3):
  the legacy `dependencyContains` is extension-based (.jar only) and
  fail-open (missing and unreadable both read as absent) — it and
  the new universe disagree for a .zip dependency and an unreadable
  jar; the unification lands with T-8's repository-lane migration.
- The R7-2 per-analysis memoization follow-up, now with the round-1
  fold: the wrapper merge also puts the MEMOIZED DECLARED-ROOT WALK
  (a FOLLOW_LINKS walk of every declared root,
  `scanner.declaredRootWalk()`) onto the route lane's first UNPROVABLE
  adjudication — lanes that previously never walked. Correctness
  -neutral (the walk is advisory-local by design); the memoization
  follow-up owns the cost.
- The legacy `dependencyContains` unreadable-as-absent residual,
  with its CONCRETE manifestation on this tree (round-1 review):
  `resolvableOnDependencyClasspath` / `typeInAnalysisScope`
  (SourceMetadataScannerConfigurationLayer.java:107-145) read an
  unreadable dependency entry as ABSENT and can silently suppress an
  unresolved-type diagnostic — the exact invisibility class AGENTS
  forbids, hidden behind the T-8 lane boundary (the legacy lane stays
  byte-identical by the #283 ruling; CR-…197's "apply this to both
  binary-input paths" completes at T-8's repository-lane migration).
- The canonical-package route-observable limitation, if the cell-17
  RED probe receipts it (the T-3 withdrawal precedent).
- Carried from T-1: the mirror-unattributable reason loss, the
  NBSP/unicode-escape invisibility family, the legacy probe's
  pseudo-FQN over-approximation.

## 8. Risks / confidence

- The health merge changes the DIAGNOSTICS payload of every
  abstaining marker on an unhealthy universe — the T-1 cells pin
  EMPTY diagnostics under HEALTHY universes only (probed: their
  harness never declares an unhealthy input), so no pin moves.
- The chmod cells skip under the root gate host — the deterministic
  twins (8/9/10) carry the branch coverage locally and the floor on
  helios08; cells 4–7 keep the skip discipline (the reference
  precedent).
- The canonical-identity shape requires a site file IN the canonical
  package — harness-shaped (the registry row's canonical set is
  consulted, so the fixture binds whatever package the row names).
- PMD may force helper placement; keep behavior identical and
  document. Anticipated (round-1 review NIT): PMD may flag
  `declaredUniverseHealthy` as an unused production method (its
  T-2 consumers are seam cells only) — the T-1 test-pinned-method
  precedent (`singleStaticImportReasons`) covers it; if the lint
  lane disagrees, refresh the baseline entry with that rationale.
- Confidence: 93% after the round-2 adversarial fold (verdict
  PLAN-SOUND 91%: 2 MINOR + 1 MINOR clarity + 3 NIT, all folded —
  the per-lane sweep completed over the remaining route-fact test
  classes, the blank-package fixture made a §4 probe, the
  merge-before-snapshot discipline stated, the once-per-pass reason
  append pinned, the dropped runtime guards dispositioned, cell 7b's
  R13/R14 arm split stated). Both review rounds verified the reason
  channel end to end (comma-join rendering at
  JavacAbstentionEvidence.java:256, firstPresentMerged dedup,
  mirror-first disjointness) and the walk's advisory-local
  re-entrancy safety.
- The wrapper-level health merge is a DELIBERATE WIDENING of the
  reference's evidence-level merge, not an equivalence (round-1
  review MINOR 4): on every shape the reference adjudicated, the
  two merges produce identical evidence (verified:
  `ladderAmbiguityEvidence` builds evidence only on UNPROVABLE and
  `firstPresentMerged` unions same-code snapshots with dedup —
  FrameworkRouteValues.java:151-170); the wrapper merge ADDITIONALLY
  paints entry-gate-conflict UNPROVABLE shapes the reference never
  produced evidence for (its entry gate returned NOT_WILDCARD_BOUND
  for any single-type-import site and had no conflict vocabulary) —
  defensible toward CR-…954's "every fact whose adjudication
  consulted an unhealthy walk", stated here as the T-2 contract.
