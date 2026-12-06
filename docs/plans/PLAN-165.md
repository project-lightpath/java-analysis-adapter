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

After the classic `isClassicMain` arm misses, if
`scanner.context.javaRelease() >= 25`, consult the seam. On a correlated
launchable member, emit the SAME `FrameworkEntrypointMethod` record with:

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

In `SourceMetadataScannerTextLayer07.read`, when the TYPE matcher fails:

- If `context.javaRelease() >= 25` AND the package matcher found NO package
  declaration (JEP 512: compact files are unnamed-package only) AND the file
  base name (minus `.java`) is a valid Java identifier (implicitly declared
  class naming, JEP 512): derive `simpleName` from the file base name,
  `typeName = simpleName` (package is blank by the gate),
  `typeDeclarationStart = 0`.
- Otherwise: keep the existing `IllegalStateException` — under a pre-25
  release a type-less compilation unit is not legal Java for that estate,
  and a non-identifier file name is illegal under any release; the loud
  failure is bounded to illegal input (the #164 "handle or bound" gap is
  handled for the only release where such files are legal).

Boundary probes (AGENTS discipline) before GREEN: empty file, file with only
a package declaration, file with a package declaration + methods (illegal
compact shape → throw), non-identifier file name under release 25,
single-character and prefix-overlap file names.

Under the DEFAULT (17) lane with `javaRelease >= 25` over a compact fixture:
`read()` succeeds, the index build clamps to `--release 17` (existing
`release_clamped` diagnostic) and records the implicit class as a per-file
compile error with the type ABSENT — the correlation declines, analyze()
completes, NO fact. This no-crash decline is pinned as a default-lane cell.
True compact-file recognition is asserted only in the java25 lane (runtime
javac 25, no clamping).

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
- J8 `-Dflpath.java.symbolindex=false` under release 25 → no
  launch-protocol fact (silent decline).
- J9 varargs/final/C-style/annotated instance-main parameter spellings →
  recognized (index canonicalization).
- J10 compact file under the default lane, release 25: analyze() completes
  (no crash — the #164 gap), no fact (index clamped to 17 declines).

java25 lane (`Java25EndToEndTest`; editing `instanceMainCompilesAndRuns`
assertions is SANCTIONED — #164 left it assertion-free for exactly this):

- L1 `instanceMainCompilesAndRuns` gains recognition assertions:
  `demo.InstanceMain#main` POSSIBLE, rule `jvm-launch-protocol-entrypoint`,
  symbols `["void main()"]`.
- L2 NEW `compactSourceFileInAnalysisRootEmitsEntrypointRoot`: new fixture
  `java25-e2e/compact-analyze/` — compact file WITH other top-level members
  (a field and a helper method) in `src/main/java`, compiled and analyzed;
  asserts `Compact#main` POSSIBLE launch-protocol fact.
- L3 NEW `compactQuarkusRunnerMainEmitsRunnerFact`: compact file whose
  top-level main body calls `Quarkus.run(...)` with the canonical import →
  `quarkus-main-runner` rule (mechanism `jep512-quarkus`).
- Makefile: `--expected-tests 3` → `5`; adapter-test counter `1293` →
  `1293 + (new default-lane @Test count)`.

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

**0.8.** The seam mechanics, fact plumbing, index model, and scanner fallback
are all spike- or code-verified end-to-end under the real components. The
residual 0.2: (a) unmeasured blast radius of the `read()` fallback on OTHER
textual scans over a compact file in the default lane (mitigated: J10 + full
lane analyze); (b) PMD GodClass placement pressure on
`BoundedFrameworkModelEntrypointFacts` may force a helper extraction
(behavior-identical, documented in the commit); (c) exact symbol spelling
choices are reviewable taste, not mechanics.
