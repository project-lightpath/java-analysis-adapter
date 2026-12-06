# PLAN-165 — JEP 512 entrypoint recognition via the javac index

Status: DRAFT for adversarial review. Issue #165 (from #155 part 2).
Branch: `issue-165-jep512-recognition` (rebased on main @ c14770d, PR #170 merged).

## 0. Preflight question (issue-required, answered FIRST)

**Q: Which seam is canonical for entrypoints now that the java25 lane exists,
and is a port of entrypoint extraction to the javac seam a prerequisite?**

**A: No port is required.** Evidence (code-verified on this tree):

- Entry point facts are emitted by `BoundedFrameworkModelEntrypointFacts.mainFacts`
  from `SourceMetadataScannerState.FrameworkEntrypointMethod` records produced by
  the TEXTUAL scanner (`FrameworkMainMethodScanning.mainMethods`,
  `FrameworkEntrypointScanning`). That emission path is the canonical seam for
  ALL entrypoint kinds (listeners, scheduled, main, quartz).
- The javac index is consumed elsewhere through CORRELATION seams
  (`JavacFrameworkAnnotations` → `JavacFrameworkMemberLookup`,
  `JavacInjectionTypeShapes`, `JavacMemberCorrelation`): a textual candidate is
  enumerated by the scanner, and the index decides/refines via
  `JavacSourceSymbolIndex.MemberInfo` (unique owner+name+kind+arity lookup,
  silent decline when off/absent/ambiguous).
- Therefore the #165 shape is: enumerate main candidates textually (as today),
  and let a NEW javac correlation seam decide JEP 512 launch-protocol
  eligibility using canonical member shape from the index. This mirrors the
  seam pattern the issue names and does not touch the other entrypoint kinds.

Proceeding (not stopping): the port question is answered "not a prerequisite."

## 1. Primary-source and spike evidence (all claims below are verified)

JEP 512 (final, JDK 25) — verified via openjdk.org JEP text, the Bierman JLS
draft, and EMPIRICAL probes under the lane's digest-pinned Temurin 25.0.5.1+2
(`spike/scripts/bootstrap-jdk25.sh`), run outside the tree:

- Launch protocol: the launcher prefers a main with a `String[]` parameter
  (declared or inherited) over a no-arg main; the chosen method may be static
  (invoked directly) or instance (class instantiated first).
- Launchable shapes: `void main()`, `void main(String[])`, static or
  instance, any access EXCEPT private — probe: `private void main()` in a
  normal class is rejected by the 25 launcher ("Main method not found");
  package-private and protected instance mains launch; `static void main()`
  launches; an inherited instance main launches.
- Compact source files: implicitly declared class is final, top-level, in the
  unnamed package, may not have a package declaration, name derived from the
  file base name; the file must contain a launchable main.
- Index probe (the REAL `JavacSourceSymbolIndex`, driven under the pinned 25
  over a compact file + instance mains): the implicit class is recorded
  (`canonical=Compact`, `nesting=TOP_LEVEL`, `declarationKind=class`) with its
  top-level `main` member (`params=[]`, `ret=void`, `access=package`,
  position lines). Instance/protected/private mains are recorded with exact
  canonical parameter types and JLS access strings.
- GAP found: `MemberInfo` records `access` and `publicMember` but NOT
  staticness — required to distinguish `static void main()` from
  `void main()` in fact symbols.
- Scanner gap reproduced (from #164 handoff): `SourceMetadataScannerTextLayer07.read:66`
  throws `IllegalStateException("Java source has no top-level type")` for a
  compact source file. `package-info.java`/`module-info.java` are excluded
  before `read()`, so the throw only fires for genuinely type-less units.
- `computeTypeContaining` returns `file.typeName()` for offsets outside any
  declared type, and `declarationStart` returns the method's own start — so
  once `read()` derives an implicit class name, top-level methods get
  `declaringType = <implicit class name>` with NO further textual changes.

## 2. Design

### 2.1 Index extension (additive): `MemberInfo.staticMember`

Add `boolean staticMember` to `JavacSourceSymbolIndex.MemberInfo`, populated
in `Extractor` from `element.getModifiers().contains(Modifier.STATIC)`
(mirrors `TypeShape.staticType`, the #87 `access` precedent). Single
construction site (Extractor, ~line 871); no test constructs `MemberInfo`
directly (searched). No behavior change for existing consumers.

### 2.2 New seam: `JavacLaunchProtocol` (src/main/java, package-private final)

Mirrors the `JavacFrameworkAnnotations`/`JavacFrameworkMemberLookup` pattern:

```
static Optional<MemberInfo> launchableMain(SourceMetadataScanner scanner,
    SourceMetadataScannerState.SourceFile file,
    SourceMetadataScannerState.MethodInfo method, String declaringType)
static String shapeSpelling(MemberInfo member)   // "void main()" / "static void main(String[])"
```

- Gates (in order): `JavacSourceSymbolIndex.enabled()` (default on, opt-out
  via `-Dflpath.java.symbolindex=false` — silent decline, the established
  flag-off bisection behavior); index present for the context.
- Correlate the textual candidate:
  `JavacFrameworkMemberLookup.forContext(scanner.context).lookup(
     declaringType, "main", "method", JavacFrameworkAnnotations.parameterArity(method.parameters()))`
  — unique usable owner + unique same-arity member, silent decline on
  absent/ambiguous/error-type (the #22/#62 discipline, reused verbatim).
- Launch-protocol shape test on the correlated member: `returnType()`
  equals `"void"`, `parameterTypes()` equals `[]` or
  `[java.lang.String[]]` (canonical erased spelling — this is what kills
  lookalikes: `main(String)`, `main(int)`, `int main()`, two-param mains all
  decline naturally), and `access()` is not `"private"` (probe-verified:
  private mains are not launchable).
- Staticness does NOT gate (both static and instance are launchable); it only
  feeds the shape spelling.

### 2.3 `FrameworkMainMethodScanning.mainMethods`: JEP 512 arm

The arm's PRECONDITION mirrors `isClassicMain`'s first gate
(`FrameworkMainMethodScanning.java:59`): the arm is consulted only for
textual main candidates — `method.name().equals("main")` AND
`method.returnType().equals("void")` — and only when the classic arm
missed. Without the name gate the arm would correlate a non-main textual
method (`void foo()`) against the class's real `main` member and emit a
wrongly-attributed fact — the primary bug class (review r1, BLOCKER). The
seam lookup uses the method's OWN name (never a hardcoded "main"), so the
correlation can only confirm a candidate the textual layer already named.

When `scanner.context.javaRelease() >= 25` and the precondition holds,
consult the seam. On a correlated launchable member, emit the SAME
`FrameworkEntrypointMethod` record with:

- kind `"main"` (unchanged),
- mechanism `"jep512"` (or `"jep512-quarkus"` when the body uses the Quarkus
  runner — `usesQuarkusRunner` unchanged, works for top-level methods),
- symbols = index-derived shape spelling, e.g. `["void main()"]`,
  `["static void main(String[])"]`, plus `"Quarkus.run("` for the runner.

Classic spellings (`public static void main(String[])`-shaped) keep the
classic arm and its `jvm-main-entrypoint` rule — the new arm only fires for
shapes the classic arm rejects, so M1–M9 are unchanged and no method emits
twice. Overload collisions (two same-erasure mains) are illegal Java and
decline via the ambiguity/error-type paths.

### 2.4 `BoundedFrameworkModelEntrypointFacts.mainFacts`: rule mapping

Mechanism → rule/caller/limitation mapping extended:
- `"quarkus"`, `"jep512-quarkus"` → `quarkus-main-runner` (unchanged text),
- `"jep512"` → rule `jvm-launch-protocol-entrypoint`, caller
  `external JVM launcher`, evidence kind `main_declaration`,
- else → `jvm-main-entrypoint` (unchanged).

Certainty ladder UNCHANGED: always POSSIBLE bounded candidates
(`metadataAvailable = true` arm), limitation text adapted: a declared
launch-protocol main does not prove the deployed launcher; instance-main
constructor availability and launcher preference order
(String[]-over-no-arg) are not captured.

### 2.5 Compact source files: `read()` fallback

In `SourceMetadataScannerTextLayer07.read`, when the file has NO TOP-LEVEL
type. This covers BOTH shapes (review r2, finding 1): the TYPE matcher
finds no match at all, AND the case where the first TYPE match sits at
brace depth > 0 (count unmatched `{` in `maskedStructuralSource` before
`typeMatcher.start()`) — a nested or method-local type inside an
implicitly declared class. JEP 512 allows nested types in compact files, so
`void main() {} class Helper {}` must take the compact path, not
`typeName = "Helper"` (which both silently drops the launchable root and
opens a wrong-owner attribution path when another file declares a usable
`Helper`). In legal classic Java the first type-keyword match is always at
depth 0, so the depth check cannot misfire on normal files.

The fallback fires when all of these hold:
- `context.javaRelease() >= 25`,
- the package matcher found NO package declaration (JEP 512: compact files
  are unnamed-package only),
- the file base name (minus `.java`) is a valid, non-empty Java identifier
  (implicitly declared class naming, JEP 512),
- the masked structural source contains at least one method-BODY-shaped
  declaration: a METHOD-pattern match whose terminator is `{` (review r2,
  finding 3 — the raw METHOD regex also matches `return foo();` and
  `new Foo() {` control/statement shapes, which `TextLayer13` filters via
  `isControlFlowKeyword`; requiring a body is the compact-file membership
  test, since every legal compact file has a main method with a body; a
  fields-only file has no parenthesized member and keeps the loud failure).

Then: derive `simpleName` from the file base name, `typeName = simpleName`
(package is blank by the gate), `typeDeclarationStart = 0`.

The positive gate matters because a type-less compilation unit is LEGAL
Java at every release (JLS 7.3: imports-only or `;`-only units) and garbage
content exists: without it, those inputs would flip from today's loud
`IllegalStateException` to a silently fabricated implicit class.

- Otherwise: keep the existing `IllegalStateException`. This deliberately
  preserves today's loud behavior for imports-only / `;`-only / garbage
  units at every release (a pre-existing loud-failure class, unchanged
  here), for a non-identifier or empty base name (`.java`), for a file
  with a package declaration but no type (illegal compact shape), for a
  method-body-shaped type-less unit under a pre-25 release (where it
  cannot be a compact source file), and for nested-first units under a
  pre-25 release (not legal Java there — same loud failure as today's
  `typeName` mis-attribution would be, but loud).

Boundary probes (AGENTS discipline) before GREEN, each pinned as a cell:
empty file, file with only a package declaration, file with a package
declaration + methods (illegal compact shape → throw), non-identifier file
name under release 25, a file named exactly `.java` (empty base component →
throw, never a fabricated empty class name — review r1 finding 3),
single-character and prefix-overlap file names, an imports-only file
(legal Java, throw preserved), a `;`-only file, and garbage-content files
with a valid identifier name — both a `)))` file and the METHOD-regex
lookalikes `return foo();` and `new Foo() {}` (review r2 finding 3: they
match the raw METHOD pattern but have no method body / are filtered as
control-flow by `TextLayer13` — the positive gate must still throw).
Name/identifier/brace-depth arithmetic is probed empirically, never
verified by inspection.

Under the DEFAULT (17) lane with `javaRelease >= 25` over a compact fixture:
`read()` succeeds, the index build clamps to `--release 17` (existing
`release_clamped` diagnostic) and records the implicit class as a per-file
compile error with the type ABSENT — the correlation declines, analyze()
completes, NO fact. This no-crash decline is pinned as a default-lane cell.
True compact-file recognition is asserted only in the java25 lane (runtime
javac 25, no clamping).

Default-lane correlation mechanics (review r1 finding 6, stated): the J1–J9
cells run against a release-clamped index — instance/static mains in normal
classes are legal Java 17, so member shapes (staticness, canonical params,
access) are identical under the clamped compile, and the release gate is the
ESTATE claim (`context.javaRelease()`), not the runtime javac. The
`release_clamped` diagnostic is an index-level row (served by the index,
tolerated in the default-on lane, `JavacSymbolIndexDefaultOnTest`), not a
`ServiceLoaderDescriptorScanner` scan-diagnostic, so it does not downgrade
certainty for other facts in the same scan; implementation adds an
assertion pinning that a release-25 default-lane scan still emits its
non-entrypoint facts at full certainty.

### 2.6 Residuals (documented, deliberately not fixed)

- Inherited mains launch (probe-verified) but extraction is declaration-based
  — same residual class as the classic arm.
- Interface-declared mains: the launch arm does not gate on declaring-type
  kind, symmetric with the classic arm (which also does not); over-emission
  is bounded by the POSSIBLE ladder.
- Index off/unavailable under release 25: launch-protocol shapes silently
  decline (the flag-off bisection contract shared by every javac seam).
- The launcher's preference order and the instance-main constructor
  requirement are not modeled (limitation text states this).
- `typeHeader` (`SourceMetadataScannerTextLayer19`) renders junk for a
  compact file's fabricated type start (`"void main("`); no crashing
  consumer was traced (review r1 finding 7) and the full-lane L2 analyze
  covers it — recorded as a known-benign residual.
- `read()` keeps today's loud `IllegalStateException` for imports-only,
  `;`-only, and garbage-content units (legal-but-type-less or invalid
  inputs) at every release — a pre-existing loud-failure class, deliberately
  unchanged (review r1 finding 2 disposition).

## 3. Test matrix (cells from the issue)

Default lane (`FrameworkEntrypointFactsTest`, NEW @Test methods only, plus an
additive `analyze(framework, root, metadata, release)` overload — no edits to
existing tests):

- J1 instance `void main()`, release 25 → POSSIBLE, rule
  `jvm-launch-protocol-entrypoint`, symbols `["void main()"]`.
- J2 instance `void main(String[])`, release 25 → fact, symbols
  `["void main(String[])"]`.
- J3 `static void main()` (no args), release 25 → fact, symbols
  `["static void main()"]`.
- J4 access modifiers: protected + package-private instance mains → facts;
  `private void main()` → NO fact (probe-verified launcher rejection).
- J5 release 21, same shapes → NO fact (classic protocol only).
- J6 lookalikes under release 25: `main(String)`, `int main()`,
  `main(int[])`, two-parameter main → NO fact (index canonical-shape
  rejection).
- J7 classic `public static void main(String[])` under release 25 → exactly
  ONE fact, rule `jvm-main-entrypoint` (no duplicate launch-protocol fact).
- J7b a class with BOTH a classic main and `void main()` (no-arg instance)
  under release 25 → exactly TWO facts with distinct rules
  (`jvm-main-entrypoint` + `jvm-launch-protocol-entrypoint`), distinct
  mechanisms, and DISTINCT fact ids (the id digests mechanism — verified,
  review r1 finding 8); both are accurate bounded declarations of the two
  launchable candidates.
- J7c wrong-attribution guard (review r1 BLOCKER): a class with `void foo()`
  and `void main()` under release 25 → exactly ONE fact, callee
  `demo.<Type>#main`; `#foo` never emits.
- J7d same-class instance-main overloads (review r2 finding 4):
  `void main()` + `void main(String[])` in one class under release 25 →
  exactly TWO jep512 facts with distinct ids and correct symbols
  (`["void main()"]`, `["void main(String[])"]`).
- J8 `-Dflpath.java.symbolindex=false` under release 25 → no
  launch-protocol fact (silent decline). PLACEMENT (review r2 finding 2):
  a NEW dedicated test class (e.g. `Jep512LaunchProtocolFlagOffTest`),
  `@Isolated @Execution(ExecutionMode.SAME_THREAD)`, setting the flag in
  `@BeforeEach` and clearing it in `@AfterEach` — the exact
  `JavacTypeShapeMigrationTest` shape. It must NOT live in
  `FrameworkEntrypointFactsTest`: that class runs concurrently
  (`junit-platform.properties`, 4 workers), every existing flag-writing
  class is isolated, and `ServiceLoaderProviderEligibilityTest` records an
  observed CI race from a leaked flag window. Annotating the existing class
  would change the execution mode of ~200 existing cells (forbidden edit).
- J9 varargs/final/C-style/annotated instance-main parameter spellings →
  recognized (index canonicalization).
- J10 compact file under the default lane, release 25: analyze() completes
  (no crash — the #164 gap), no fact (index clamped to 17 declines).
- J11 read() fallback boundary cells (each its own @Test or one
  parameterized cell set): empty file, package-only file,
  package+methods file, non-identifier file name, a file named exactly
  `.java`, imports-only file, `;`-only file, garbage-content file with a
  valid identifier name — all keep the loud IllegalStateException under
  release 25; single-character and prefix-overlap identifier names
  (e.g. `C.java`, `Compact.java` + `Compact2.java` in one root) take the
  fallback and stay distinct.

java25 lane (`Java25EndToEndTest`; editing `instanceMainCompilesAndRuns`
assertions is SANCTIONED — #164 left it assertion-free for exactly this):

- L1 `instanceMainCompilesAndRuns` gains recognition assertions:
  `demo.InstanceMain#main` POSSIBLE, rule `jvm-launch-protocol-entrypoint`,
  symbols `["void main()"]`.
- L2 NEW `compactSourceFileInAnalysisRootEmitsEntrypointRoot`: new fixture
  `java25-e2e/compact-analyze/` covering BOTH issue cells — one compact file
  with NO other top-level members (`Compact.java`: only `void main()`), and
  one WITH other top-level members (`RichCompact.java`: a field, a helper
  method, and `void main(String[])`); both compiled and analyzed; asserts a
  POSSIBLE launch-protocol fact for `Compact#main` AND for
  `RichCompact#main` (the String[]-arg instance shape, in the lane).
  The full-lane analyze() over these fixtures also exercises every
  no-declared-types consumer end-to-end (the `typeHeader`-junk nit is
  covered here: no crash, facts correct).
- L3 NEW `compactQuarkusRunnerMainEmitsRunnerFact`: compact file whose
  top-level main body calls `Quarkus.run(...)` with the canonical import →
  `quarkus-main-runner` rule (mechanism `jep512-quarkus`).
- L4 NEW nested-type cells (review r2 finding 1): compact file with a
  NESTED class (`void main() {} class Helper {}` → fact for `Compact#main`,
  never attributed to `Helper`) and compact file with a LOCAL class inside
  main's body — both take the depth-aware compact path and emit the
  implicit-class root. Folded into L2's fixture set or a sibling fixture.
- Makefile: `--expected-tests 3` → the new lane total; adapter-test counter
  `1293` → `1293 + (new default-lane @Test count, including the new J8
  flag-off class)`.

## 4. TDD sequence and gates

- RED_165_01: failing J-cells (default lane) + failing L1–L3 lane assertions
  + boundary-probe cells for `read()`.
- GREEN_165_01: minimal implementation (§2.1–2.5) in the smallest coherent
  commit set (index flag → seam → arm → rule mapping → read fallback).
- REFACTOR_165_01 (only if needed, behavior-identical).
- EVIDENCE_165_01: `make adapter-test` (count bumped, no reduction),
  `make java-lint` (Temurin 17.0.21.1 pin — the 25 lane is NEVER a
  measurement lane), `make java25-e2e` (expected-tests bumped),
  `make validator-test`.
- No edits to existing tests other than the sanctioned L1 assertion addition
  and the Makefile count bumps.

## 5. Confidence

**0.88.** The seam mechanics, fact plumbing, index model, and scanner fallback
are all spike- or code-verified end-to-end under the real components. Review
round 1 verified the preflight answer, the additive `staticMember` extension,
the shape-test spellings, the null-safety of every no-declared-types
consumer, and fact-id non-collision; its blockers (textual name gate;
positive read() gate) are folded. Round 2 verified the folds, the analyze
overload convergence, index-cache isolation, and rule-mapping extension, and
its findings (nested-first TYPE match, flag-off test isolation, body-shaped
positive gate, overload cell) are folded into §2.5/§3. The residual 0.12:
(a) PMD GodClass pressure may force a behavior-identical helper extraction;
(b) the brace-depth check in read() is new arithmetic — the J11/L4 probes
must close it empirically before GREEN; (c) symbol spellings are taste.
