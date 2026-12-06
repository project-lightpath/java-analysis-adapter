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
static String shapeSpelling(MemberInfo member)   // see grammar below
```

- Shape-spelling grammar (pinned, review r4 finding 2): symbols carry NO
  access modifier (access is not the distinguishing feature; the classic
  arm's `public static void main(String[])` spelling is a protocol
  statement, not a convention to extend) — the spelling is
  `(staticMember ? "static " : "") + "void main(" + (no-arg ? "" : "String[]") + ")"`,
  e.g. `"void main()"`, `"void main(String[])"`,
  `"static void main()"`; `+ "Quarkus.run("` appended for the runner.

- Gates (in order) — the first three come FREE via
  `JavacFrameworkMemberLookup.lookup` (it checks
  `JavacSourceSymbolIndex.enabled()`, owner null/empty, and index presence
  itself, `JavacFrameworkMemberLookup.java:46-52`; review r3 finding 5 —
  the seam does not duplicate flag reads):
  Correlate the textual candidate (§2.3's precondition guarantees
  `method.name()` is `"main"`; the lookup passes the method's OWN name —
  review r1 BLOCKER disposition, never a hardcoded literal):
  `JavacFrameworkMemberLookup.forContext(scanner.context).lookup(
     declaringType, method.name(), "method", JavacFrameworkAnnotations.parameterArity(method.parameters()))`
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

In `SourceMetadataScannerTextLayer07.read`, the file is routed to the
COMPACT path when it has UNENCLOSED member content — method declarations at
top level, outside every explicit type body (review r3, finding 1: a
brace-depth>0 trigger on the first TYPE match fails the plan's own
`void main() {} class Helper {}` example, where `Helper` is a depth-0
member of the implicit class; JEP 512 makes unenclosed classes, fields, and
methods the members of the implicitly declared class, so "unenclosed member
exists" is the membership test itself, covering the main-first, type-first,
and local-class orderings alike).

Detection (all primitives reachable from TextLayer07: `METHOD` and `TYPE`
are package-private statics in `SourceMetadataScannerState`,
`maskAnnotationArguments` is local to 07, `maskStringLiterals` and
`matchingDelimiter`/`braceDepthAt` live in the lower layers):
over `maskAnnotationArguments(maskedStructuralSource)` — the SAME input
`extractMethods` scans (review r3, finding 4) — there exists a METHOD-pattern
match such that:
- its terminator is `{` (`charAt(matcher.end() - 1)`, the idiom
  `usesQuarkusRunner` already uses),
- the captured name is not a control-flow keyword (`isControlFlowKeyword`),
- `braceDepthAt(masked, start of the captured NAME group) == 0` — the match
  is enclosed by no explicit type body, using the STATIC
  `SourceMetadataScannerTextLayer02.braceDepthAt(reference, index)` form
  over the PASSED declaration-masked string (pinned, review r4 finding 5 —
  not the `FileExtracts` field form, which reads a differently-masked
  cached source; the two are equivalent for balanced annotation arguments
  but GREEN implements one, deliberately).
  `matcher.start(1)`, NOT at the match start: the METHOD anchor
  `(?:^|[;{}\n])` INCLUDES an opening or closing brace character in the
  match, so depth-at-match-start is off by one for exactly the
  class-body-anchored matches (probed: `class Foo { void m() {} }`
  misclassifies as compact with depth-at-match-start, and the type-first
  compact ordering misclassifies as classic when the anchor is the nested
  type's closing brace).
- TYPE-TOKEN discriminator (replaces the r3 preceding-token wording —
  probed: `new Foo() {` anchors at line start with `new` AS THE TYPE
  TOKEN, so there is no preceding token to inspect): the type token — the
  text between the match anchor and the captured name, modifiers and
  annotations stripped — must not end with `new`, `class`, `interface`,
  `record`, `enum`, `return`, or `throw`. This kills the anonymous-
  allocation (`new Foo() {`, `Object o = new Object() { void run() {} };`)
  and record-header (`record R(int x) {}`) lookalikes, which pass the body
  terminator and control-flow filters.

Detection probe receipts (21 cells, run outside the tree with the METHOD
and TYPE patterns verbatim from `SourceMetadataScannerState.java:23-24`,
detection logic per this section):
compact=true: `void main() {} class Helper {}`,
`class Helper {} void main() {}`, `void main() { class L {} }`,
`int x = 1; void main() {…}`, `int[] xs = {1,2}; void main() {…}`,
`void main(String[] args) throws Exception {}`
(candidate only, rejected by the package gate: candidate=true, routed to
the loud failure);
compact=false: `class Foo { void m() {} }`,
`class A {} class B { void m() {} }`, `record R(int x) {}` (bare and
packaged), `interface I { default void m() {} }`,
`@SuppressWarnings({"a","b"}) class Foo { void m() {} }`,
`class Foo { void m() throws Exception {} }`, `import java.util.List;`,
`;`, `)))`, `return foo();`, `new Foo() {…}`,
`Object o = new Object() { void run() {} };`, empty string.

In legal classic Java the top level admits only package/import/type
declarations, `;`, and type-annotations, so a classic file yields no
qualifying depth-0 name-anchored match once the discriminators above kill
the header lookalikes.

When the file is a compact candidate AND `context.javaRelease() >= 25` AND
the package matcher found NO package declaration (JEP 512: compact files
are unnamed-package only) AND the file base name (minus `.java`) is a valid,
non-empty Java identifier (implicitly declared class naming, JEP 512):
derive `simpleName` from the file base name, `typeName = simpleName`
(package is blank by the gate), `typeDeclarationStart = 0`. The implicit
name is derived from the FILE, never from a nested member type — this is
what closes the wrong-owner attribution path (a `class Helper {}` member of
`Compact.java` must never become `typeName`).

- Otherwise: keep the existing behavior — when a TYPE match exists, the
  classic first-match path (unchanged, including its pre-existing
  first-match-wins quirk for type-less-adjacent shapes under pre-25
  releases); when no TYPE match exists, the existing
  `IllegalStateException`. This deliberately preserves today's loud
  behavior for imports-only / `;`-only / garbage units at every release
  (a pre-existing loud-failure class, unchanged here; JLS 7.3 makes
  imports-only and `;`-only units legal Java, so the loud failure there is
  a recorded pre-existing residual, not a new one), for a non-identifier or
  empty base name (`.java`), for a package declaration with unenclosed
  members (illegal compact shape), and for unenclosed members under a
  pre-25 release (not a legal compact file there; the classic path or the
  throw applies as today).

Boundary probes (AGENTS discipline) before GREEN, each pinned as a cell —
the detection arithmetic is NEW and every claim about it must be probed
empirically (r3 probed the METHOD regex and depth verbatim from
`SourceMetadataScannerState`; the record-header and preceding-token
hazards are probed at RED time):
- Compact positives, both orderings and the local class:
  `void main() {} class Helper {}` (main-first),
  `class Helper {} void main() {}` (type-first),
  `void main() { class L {} }` (local class in main's body) — all take the
  compact path under release 25 with the implicit name from the file.
- Classic negatives that must NOT take the compact path (release 25,
  identifier base names): a normal `class Foo { void m() {} }`; a
  multi-type classic file `class A {} class B { void m() {} }` (m is
  depth-1 inside B); a top-level `record R(int x) {}` (header matches
  METHOD — the declaration-keyword discriminator must reject it); an
  interface with a default method; an annotation with array arguments
  before a type declaration.
- Loud-failure negatives (throw preserved): empty file, package-only file,
  package + unenclosed methods (illegal compact shape), non-identifier
  file name, a file named exactly `.java` (empty base component — r1
  finding 3), imports-only file (legal Java, throw preserved), `;`-only
  file, `)))` garbage, `return foo();` (terminator `;`), `new Foo() {`
  and `Object o = new Object() { void run() {} };` (anonymous allocations
  — r3 finding 2 probes; the type-token discriminator must reject both),
  and a field-only unenclosed unit `int x = 1;` (review r4 finding 3:
  javac itself rejects field-only implicit classes, so the loud throw is
  correct behavior, pinned as a cell).
- Identifier boundary probes: single-character (`C.java`) and
  prefix-overlap (`Compact.java` + `Compact2.java` in one root) names stay
  distinct.
- Pre-25 routing: `void main() {} class Helper {}` under release 21 keeps
  today's classic first-TYPE-match behavior (`typeName = Helper`), and a
  no-TYPE unenclosed-member file under release 21 keeps the throw.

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
- L4 NEW nested-type cells (review r2 finding 1, both orderings pinned per
  review r3 finding 1): compact file with a nested class in the MAIN-FIRST
  ordering (`void main() {} class Helper {}`) and one in the TYPE-FIRST
  ordering (`class Helper {} void main() {}`), plus the local-class shape
  (`void main() { class L {} }`) — all emit the implicit-class root
  (`Compact#main` etc.), never attributed to `Helper`. A SEPARATE `@Test`
  method (decided, review r3 finding 3): the lane total becomes 6
  (`--expected-tests 3` → `6`).
- Makefile: `--expected-tests 3` → `6`; adapter-test counter `1293` →
  `1293 + (new default-lane @Test count, including the new J8 flag-off
  class)`.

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

**0.87.** The seam mechanics, fact plumbing, index model, and scanner routing
are spike- or code-verified end-to-end under the real components, and three
adversarial rounds have hardened §2.5 (r1 positive gate → r2 depth trigger →
r3 unenclosed-member detection with preceding-token discriminators — the
current formulation handles every probed ordering and lookalike, and every
unprobed hazard is a pinned RED-time cell). Round 3 additionally verified
layer reachability of all detection primitives, the flag-off test isolation
shape, the additive analyze overload, bookkeeping targets, and fixture
hygiene. The residual 0.13 is concentrated in §2.5's new regex/depth
arithmetic: the record-header and preceding-token discriminators are
specified but not yet empirically probed (mandated RED-time probes close
this), and PMD may force a behavior-identical helper extraction.
