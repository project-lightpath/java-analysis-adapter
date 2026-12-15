package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.Isolated;

/**
 * Issue #109: javac-precision advisory member lookup cells (PLAN-109
 * test matrix M1–M22).
 *
 * <p>The class runs same-thread and {@link Isolated isolated} because
 * it owns the {@code flpath.java.symbolindex} flag, the shared
 * {@code COMPILER} seam, and the {@code ADVISORY_COMPILATIONS} counter;
 * every counter assertion is a delta, never an absolute value.
 */
@Isolated
@Execution(ExecutionMode.SAME_THREAD)
class AdvisoryJavacMemberLookupTest {

  private static final String FLAG = "flpath.java.symbolindex";
  private static final Supplier<JavaCompiler> REAL_COMPILER =
      JavacSourceSymbolIndex.COMPILER.get();

  @TempDir Path temp;

  /** The saved incoming flag value (K231, 4935586493). */
  private String savedIncomingFlag;

  @BeforeEach
  void saveIncomingFlag() {
    savedIncomingFlag = System.getProperty(FLAG);
  }

  @AfterEach
  void restoreSeams() {
    if (savedIncomingFlag == null) {
      System.clearProperty(FLAG);
    } else {
      System.setProperty(FLAG, savedIncomingFlag);
    }
    JavacSourceSymbolIndex.COMPILER.set(REAL_COMPILER);
  }

  // ------------------------------------------------------------------
  // M-cells: resolution, precision, and labeling
  // ------------------------------------------------------------------

  /** M1: the CVE shape — members of a test-only type, javac-verified. */
  @Test
  void testOnlyTypeResolvesWithJavacVerifiedMembers() throws IOException {
    Path root = temp.resolve("m1");
    Path sourceRoot = root.resolve("src/main/java");
    Path testRoot = root.resolve("src/test/java");
    write(sourceRoot, "demo/App.java", "package demo; public class App {}");
    write(testRoot, "demo/VulnerableClient.java", """
        package demo;
        public class VulnerableClient {
          public String fetch(int id) { return null; }
          public boolean flag;
        }
        """);
    AnalysisContext context = baseBuilder("m1", root, sourceRoot)
        .sourceRoot("src/test/java", testRoot, AnalysisContext.Scope.TEST, true)
        .build();

    Optional<AdvisoryJavacMemberLookup.AdvisoryMemberAnswer> answer =
        AdvisoryJavacMemberLookup.of(context).resolve("demo.VulnerableClient");

    assertTrue(answer.isPresent());
    assertEquals("demo.VulnerableClient", answer.get().requestedName());
    assertEquals(1, answer.get().declarations().size());
    AdvisoryJavacMemberLookup.AdvisoryTypeDeclaration declaration =
        answer.get().declarations().get(0);
    assertEquals("test/included", declaration.site().scopeLabel());
    assertFalse(declaration.site().admittedToDefaultFacts());
    assertEquals("demo.VulnerableClient", declaration.canonicalName());
    assertEquals("demo.VulnerableClient", declaration.binaryName());
    assertFalse(declaration.errorType());
    AdvisoryJavacMemberLookup.AdvisoryMember fetch =
        member(declaration, "fetch");
    assertEquals("method", fetch.kind());
    assertEquals("public", fetch.access());
    assertTrue(fetch.publicMember());
    assertFalse(fetch.errorType());
    assertEquals(List.of("int"), fetch.parameterTypes());
    assertEquals("java.lang.String", fetch.returnType());
    assertEquals(List.of("int"), fetch.parameterBinaryTypes());
    assertEquals("java.lang.String", fetch.returnBinaryType());
    assertEquals("boolean", member(declaration, "flag").returnType());
  }

  /** M2: admitted production type; shapes agree with the default index. */
  @Test
  void productionTypeIsAdmittedAndShapeMatchesDefaultIndex() throws IOException {
    Path root = temp.resolve("m2");
    Path sourceRoot = root.resolve("src/main/java");
    write(sourceRoot, "demo/App.java", """
        package demo;
        public class App {
          public java.util.List<String> names(String prefix) { return null; }
        }
        """);
    AnalysisContext context = baseBuilder("m2", root, sourceRoot).build();

    Optional<AdvisoryJavacMemberLookup.AdvisoryMemberAnswer> answer =
        AdvisoryJavacMemberLookup.of(context).resolve("demo.App");

    assertTrue(answer.isPresent());
    AdvisoryJavacMemberLookup.AdvisoryTypeDeclaration declaration =
        answer.get().declarations().get(0);
    assertEquals("production/included", declaration.site().scopeLabel());
    assertTrue(declaration.site().admittedToDefaultFacts());
    AdvisoryJavacMemberLookup.AdvisoryMember advisory =
        member(declaration, "names");
    List<JavacSourceSymbolIndex.MemberInfo> defaults =
        JavacSourceSymbolIndex.of(context).orElseThrow().members("demo.App", "names");
    assertEquals(1, defaults.size());
    assertEquals(defaults.get(0).parameterTypes(), advisory.parameterTypes());
    assertEquals(defaults.get(0).returnType(), advisory.returnType());
    assertEquals(defaults.get(0).parameterBinaryTypes(), advisory.parameterBinaryTypes());
    assertEquals(defaults.get(0).returnBinaryType(), advisory.returnBinaryType());
    assertEquals(defaults.get(0).kind(), advisory.kind());
  }

  /** M3: nested type resolves as its OWN declaration, both spellings. */
  @Test
  void nestedTypeResolvesAsOwnDeclaration() throws IOException {
    Path root = temp.resolve("m3");
    Path sourceRoot = root.resolve("src/main/java");
    write(sourceRoot, "demo/Outer.java", """
        package demo;
        public class Outer {
          public class Inner { public void ping() {} }
        }
        """);
    AnalysisContext context = baseBuilder("m3", root, sourceRoot).build();
    AdvisoryJavacMemberLookup lookup = AdvisoryJavacMemberLookup.of(context);

    Optional<AdvisoryJavacMemberLookup.AdvisoryMemberAnswer> binary =
        lookup.resolve("demo.Outer$Inner");
    Optional<AdvisoryJavacMemberLookup.AdvisoryMemberAnswer> dotted =
        lookup.resolve("demo.Outer.Inner");

    assertTrue(binary.isPresent());
    assertTrue(dotted.isPresent());
    assertEquals(1, binary.get().declarations().size());
    AdvisoryJavacMemberLookup.AdvisoryTypeDeclaration declaration =
        binary.get().declarations().get(0);
    assertEquals("demo.Outer$Inner", declaration.binaryName());
    assertEquals("demo.Outer.Inner", declaration.canonicalName());
    assertEquals("MEMBER", declaration.nestingKind());
    assertTrue(member(declaration, "ping") != null);
    assertEquals("demo.Outer.Inner", dotted.get().declarations().get(0).canonicalName());
  }

  /**
   * M3b: flat-name OVERLAP — top-level {@code Outer$Inner} vs nested
   * {@code Outer.Inner} share the flat binary name and must partition
   * apart (no duplicate-class poisoning); both resolve.
   */
  @Test
  void flatNameOverlapPartitionsApart() throws IOException {
    Path root = temp.resolve("m3b");
    Path sourceRoot = root.resolve("src/main/java");
    write(sourceRoot, "demo/DollarNamed.java", """
        package demo;
        class Outer$Inner { public void one() {} }
        """);
    write(sourceRoot, "demo/Outer.java", """
        package demo;
        public class Outer { public class Inner { public void two() {} } }
        """);
    AnalysisContext context = baseBuilder("m3b", root, sourceRoot).build();

    Optional<AdvisoryJavacMemberLookup.AdvisoryMemberAnswer> answer =
        AdvisoryJavacMemberLookup.of(context).resolve("demo.Outer$Inner");

    assertTrue(answer.isPresent());
    assertEquals(2, answer.get().declarations().size(),
        () -> answer.get().declarations().toString());
    for (AdvisoryJavacMemberLookup.AdvisoryTypeDeclaration declaration :
        answer.get().declarations()) {
      assertEquals("demo.Outer$Inner", declaration.binaryName());
      assertFalse(declaration.errorType(),
          "duplicate-class poisoning: " + declaration.javacErrorCodes());
    }
    assertTrue(answer.get().declarations().stream()
        .anyMatch(declaration -> declaration.canonicalName().equals("demo.Outer$Inner")
            && member(declaration, "one") != null));
    assertTrue(answer.get().declarations().stream()
        .anyMatch(declaration -> declaration.canonicalName().equals("demo.Outer.Inner")
            && member(declaration, "two") != null));
  }

  /**
   * M4: duplicate declarations across roots are never collapsed, with
   * distinct javac-verified shapes and duplicate flags.
   */
  @Test
  void duplicateDeclarationsAcrossRootsNeverCollapse() throws IOException {
    Path root = temp.resolve("m4");
    Path sourceRoot = root.resolve("src/main/java");
    Path testRoot = root.resolve("src/test/java");
    write(sourceRoot, "demo/Client.java", """
        package demo;
        public class Client {
          public String run(int count) { return null; }
          public int prodOnly;
        }
        """);
    write(testRoot, "demo/Client.java", """
        package demo;
        public class Client {
          public java.util.List<String> run(int count) { return null; }
          public boolean testOnly;
        }
        """);
    AnalysisContext context = baseBuilder("m4", root, sourceRoot)
        .sourceRoot("src/test/java", testRoot, AnalysisContext.Scope.TEST, true)
        .build();

    Optional<AdvisoryJavacMemberLookup.AdvisoryMemberAnswer> answer =
        AdvisoryJavacMemberLookup.of(context).resolve("demo.Client");

    assertTrue(answer.isPresent());
    assertEquals(2, answer.get().declarations().size());
    for (AdvisoryJavacMemberLookup.AdvisoryTypeDeclaration declaration :
        answer.get().declarations()) {
      assertTrue(declaration.duplicateBinaryName());
      assertFalse(declaration.errorType(),
          "duplicate-class poisoning: " + declaration.javacErrorCodes());
    }
    boolean prodShape = answer.get().declarations().stream().anyMatch(declaration ->
        member(declaration, "run").returnType().equals("java.lang.String")
            && member(declaration, "prodOnly") != null);
    boolean testShape = answer.get().declarations().stream().anyMatch(declaration ->
        member(declaration, "run").returnType().equals("java.util.List")
            && member(declaration, "testOnly") != null);
    assertTrue(prodShape, "the production declaration's shape is missing");
    assertTrue(testShape, "the test declaration's shape is missing");
    // CodeRabbit round 3 on PR #115: the duplicate row identifies each
    // declaration by its SITE spelling (governing root + relative
    // path), not by an ambiguous basename.
    List<String> diagnostics =
        AdvisoryJavacMemberLookup.of(context).buildDiagnostics();
    assertTrue(diagnostics.stream().anyMatch(line ->
            line.contains("duplicate_binary_name")
                && line.contains("src/main/java")
                && line.contains("src/test/java")),
        "the duplicate row distinguishes the declaring sites: " + diagnostics);
  }

  /** M5: a test declaration's reference to a prod-only type resolves. */
  @Test
  void duplicateContextCrossGroupReferenceResolves() throws IOException {
    Path root = temp.resolve("m5");
    Path sourceRoot = root.resolve("src/main/java");
    Path testRoot = root.resolve("src/test/java");
    write(sourceRoot, "demo/Util.java",
        "package demo; public class Util { public long v; }");
    // The duplicate Client forces the cross-group split; the test
    // declaration's Util reference must resolve through the CHAINED
    // classpath (group 0's generated output), not intra-group.
    write(sourceRoot, "demo/Client.java",
        "package demo; public class Client { public int prodOnly; }");
    write(testRoot, "demo/Client.java", """
        package demo;
        public class Client {
          public demo.Util wrap(demo.Util input) { return input; }
        }
        """);
    AnalysisContext context = baseBuilder("m5", root, sourceRoot)
        .sourceRoot("src/test/java", testRoot, AnalysisContext.Scope.TEST, true)
        .build();

    Optional<AdvisoryJavacMemberLookup.AdvisoryMemberAnswer> answer =
        AdvisoryJavacMemberLookup.of(context).resolve("demo.Client");

    assertTrue(answer.isPresent());
    assertEquals(2, answer.get().declarations().size());
    AdvisoryJavacMemberLookup.AdvisoryMember wrap = answer.get().declarations()
        .stream().filter(declaration -> declaration.site().scopeLabel()
            .equals("test/included"))
        .findFirst().orElseThrow()
        .members().stream()
        .filter(member -> member.name().equals("wrap"))
        .findFirst().orElseThrow();
    assertFalse(wrap.errorType(),
        "the cross-group reference resolves through the chained classpath");
    assertEquals(List.of("demo.Util"), wrap.parameterTypes());
    assertEquals("demo.Util", wrap.returnType());
  }

  /** M6: a member with a missing dependency is labeled, not dropped. */
  @Test
  void missingDependencyMemberIsLabeledNotDropped() throws IOException {
    Path root = temp.resolve("m6");
    Path sourceRoot = root.resolve("src/main/java");
    Path testRoot = root.resolve("src/test/java");
    write(sourceRoot, "demo/App.java", "package demo; public class App {}");
    write(testRoot, "demo/Broken.java", """
        package demo;
        public class Broken {
          public missing.Lib lib;
          public void touch() { lib.go(); }
        }
        """);
    AnalysisContext context = baseBuilder("m6", root, sourceRoot)
        .sourceRoot("src/test/java", testRoot, AnalysisContext.Scope.TEST, true)
        .build();

    Optional<AdvisoryJavacMemberLookup.AdvisoryMemberAnswer> answer =
        AdvisoryJavacMemberLookup.of(context).resolve("demo.Broken");

    assertTrue(answer.isPresent());
    AdvisoryJavacMemberLookup.AdvisoryTypeDeclaration declaration =
        answer.get().declarations().get(0);
    AdvisoryJavacMemberLookup.AdvisoryMember lib = member(declaration, "lib");
    assertTrue(lib != null, "the error-typed member is present, not dropped");
    assertTrue(lib.errorType(), "the unresolved shape is flagged");
    assertFalse(declaration.javacErrorCodes().isEmpty(),
        "the file's javac error codes ride the declaration");
  }

  // ------------------------------------------------------------------
  // M8: non-contamination
  // ------------------------------------------------------------------

  /** M8: the default scan and the default index are unaffected. */
  @Test
  void scanOutputAndDefaultIndexUnaffected() throws IOException {
    Path root = temp.resolve("m8");
    Path sourceRoot = root.resolve("src/main/java");
    Path testRoot = root.resolve("src/test/java");
    write(sourceRoot, "demo/App.java", """
        package demo;
        public class App {
          public static void main(String[] args) { new Helper().run(); }
        }
        """);
    write(sourceRoot, "demo/Helper.java",
        "package demo; public class Helper { public void run() {} }");
    write(testRoot, "demo/VulnerableClient.java", """
        package demo;
        public class VulnerableClient { public void useVulnerableLibrary() {} }
        """);
    AnalysisContext context = baseBuilder("m8", root, sourceRoot)
        .sourceRoot("src/test/java", testRoot, AnalysisContext.Scope.TEST, true)
        .build();

    SemanticCallFacts before = new JavaAnalysisAdapter()
        .analyze(context, AnalysisGraph.empty());

    long defaultBefore = JavacSourceSymbolIndex.COMPILATIONS.get();
    Optional<AdvisoryJavacMemberLookup.AdvisoryMemberAnswer> answer =
        AdvisoryJavacMemberLookup.of(context).resolve("demo.VulnerableClient");
    assertTrue(answer.isPresent());

    assertEquals(0, JavacSourceSymbolIndex.COMPILATIONS.get() - defaultBefore,
        "the advisory path never runs a default-index compilation");
    assertTrue(JavacSourceSymbolIndex.of(context).orElseThrow()
            .type("demo.VulnerableClient").isEmpty(),
        "the default index still excludes the test-only type");
    SemanticCallFacts after = new JavaAnalysisAdapter()
        .analyze(context, AnalysisGraph.empty());
    assertEquals(before.providerFacts(), after.providerFacts());
    assertEquals(before.frameworkFacts(), after.frameworkFacts());
    assertEquals(before.diagnostics(), after.diagnostics());
  }

  // ------------------------------------------------------------------
  // M9/M9b/M10/M11: availability, absence, caching
  // ------------------------------------------------------------------

  /** M9: the seam opt-out is a clean absence, not an integrity failure. */
  @Test
  void seamOptOutIsCleanAbsence() throws IOException {
    System.setProperty(FLAG, "false");
    Path root = temp.resolve("m9");
    Path sourceRoot = root.resolve("src/main/java");
    write(sourceRoot, "demo/App.java", "package demo; public class App {}");
    AnalysisContext context = baseBuilder("m9", root, sourceRoot).build();

    AdvisoryJavacMemberLookup lookup = AdvisoryJavacMemberLookup.of(context);

    assertEquals(Optional.empty(), lookup.resolve("demo.App"));
    assertFalse(lookup.buildFailed());
    assertEquals(List.of(), lookup.buildDiagnostics());
  }

  /** M9b: an unavailable compiler is fail-visible, never a throw. */
  @Test
  void unavailableCompilerIsFailVisible() throws IOException {
    JavacSourceSymbolIndex.COMPILER.set(() -> null);
    Path root = temp.resolve("m9b");
    Path sourceRoot = root.resolve("src/main/java");
    write(sourceRoot, "demo/App.java", "package demo; public class App {}");
    AnalysisContext context = baseBuilder("m9b", root, sourceRoot).build();

    AdvisoryJavacMemberLookup lookup = AdvisoryJavacMemberLookup.of(context);

    assertEquals(Optional.empty(), lookup.resolve("demo.App"));
    assertTrue(lookup.buildFailed());
    assertTrue(lookup.buildDiagnostics().stream()
            .anyMatch(line -> line.contains("javac_unavailable")),
        lookup.buildDiagnostics().toString());
  }

  /** M10: a query miss is an empty answer. */
  @Test
  void queryMissIsEmpty() throws IOException {
    Path root = temp.resolve("m10");
    Path sourceRoot = root.resolve("src/main/java");
    write(sourceRoot, "demo/App.java", "package demo; public class App {}");
    AnalysisContext context = baseBuilder("m10", root, sourceRoot).build();

    assertEquals(Optional.empty(),
        AdvisoryJavacMemberLookup.of(context).resolve("demo.Nope"));
  }

  /** M11: a second resolve starts no second advisory compilation set. */
  @Test
  void secondResolveStartsNoCompilation() throws IOException {
    Path root = temp.resolve("m11");
    Path sourceRoot = root.resolve("src/main/java");
    write(sourceRoot, "demo/App.java", "package demo; public class App {}");
    AnalysisContext context = baseBuilder("m11", root, sourceRoot).build();
    AdvisoryJavacMemberLookup lookup = AdvisoryJavacMemberLookup.of(context);

    long beforeFirst = AdvisoryJavacMemberLookup.ADVISORY_COMPILATIONS.get();
    assertTrue(lookup.resolve("demo.App").isPresent());
    // Exact delta on the single-group corpus (REVIEW_109_IMPL_1
    // finding 5): a partition regression collapsing groups cannot
    // hide behind a mere "second resolve adds nothing" pin.
    assertEquals(1,
        AdvisoryJavacMemberLookup.ADVISORY_COMPILATIONS.get() - beforeFirst);
    long afterFirst = AdvisoryJavacMemberLookup.ADVISORY_COMPILATIONS.get();
    assertTrue(lookup.resolve("demo.App").isPresent());
    assertEquals(0,
        AdvisoryJavacMemberLookup.ADVISORY_COMPILATIONS.get() - afterFirst);
  }

  // ------------------------------------------------------------------
  // M12/M13/M15/M16/M17/M18: walk, precision, and scope cells
  // ------------------------------------------------------------------

  /** M12: a missing declared root is recorded; other roots still resolve. */
  @Test
  void missingDeclaredRootRecordedOthersResolve() throws IOException {
    Path root = temp.resolve("m12");
    Path sourceRoot = root.resolve("src/main/java");
    Path absentRoot = root.resolve("src/absent/java");
    write(sourceRoot, "demo/App.java", "package demo; public class App {}");
    AnalysisContext context = baseBuilder("m12", root, sourceRoot)
        .sourceRoot("src/absent/java", absentRoot,
            AnalysisContext.Scope.TEST, false)
        .build();

    AdvisoryJavacMemberLookup lookup = AdvisoryJavacMemberLookup.of(context);

    assertTrue(lookup.resolve("demo.App").isPresent());
    assertTrue(AdvisoryTypeLookup.of(context).missingDeclaredRoots()
        .stream().anyMatch(path -> path.contains("src/absent/java")),
        "the missing root is visible through the shared walk");
    // CODERABBIT_115 CR-B: the omission is ALSO advisory-local — the
    // member lookup's own diagnostics carry it.
    assertTrue(lookup.buildDiagnostics().stream()
            .anyMatch(line -> line.contains("missing_source_root")
                && line.contains("src/absent/java")),
        "the missing root is visible in buildDiagnostics: "
            + lookup.buildDiagnostics());
  }

  /**
   * M24 (CODERABBIT_115 CR-B): a declared-root file the read layer
   * cannot parse is not an advisory-javac unit — the omission is
   * visible in the advisory build's own diagnostics, never silent.
   */
  @Test
  void unparsedDeclaredFileIsVisibleInAdvisoryDiagnostics() throws IOException {
    Path root = temp.resolve("m24");
    Path sourceRoot = root.resolve("src/main/java");
    Path testRoot = root.resolve("src/test/java");
    write(sourceRoot, "demo/App.java", "package demo; public class App {}");
    write(testRoot, "demo/NotJava.java", "this is not java source at all");
    AnalysisContext context = baseBuilder("m24", root, sourceRoot)
        .sourceRoot("src/test/java", testRoot, AnalysisContext.Scope.TEST, true)
        .build();

    AdvisoryJavacMemberLookup lookup = AdvisoryJavacMemberLookup.of(context);

    assertTrue(lookup.resolve("demo.App").isPresent(),
        "the parsed unit still resolves");
    assertTrue(lookup.buildDiagnostics().stream()
            .anyMatch(line -> line.contains("advisory_unparsed_unit")
                && line.contains("NotJava.java")),
        "the unparsed unit is visible in buildDiagnostics: "
            + lookup.buildDiagnostics());
    assertFalse(lookup.buildFailed(),
        "an unparsed unit is a labeled omission, not a build failure");
  }

  /**
   * M23 (CODERABBIT_115, outside-diff Minor): a field whose type
   * variable erases to an UNRESOLVED bound carries
   * {@code errorType=true} — the erased shape must not surface as a
   * verified canonical spelling. A VALID bound ({@code T extends
   * Number}) stays unflagged.
   */
  @Test
  void typeVariableFieldWithUnresolvedBoundIsFlagged() throws IOException {
    Path root = temp.resolve("m23");
    Path sourceRoot = root.resolve("src/main/java");
    Path testRoot = root.resolve("src/test/java");
    write(sourceRoot, "demo/App.java", "package demo; public class App {}");
    write(testRoot, "demo/Box.java", """
        package demo;
        public class Box<T extends missing.Thing> {
          public T unresolved;
          public String fine;
        }
        """);
    write(testRoot, "demo/Ok.java", """
        package demo;
        public class Ok<T extends Number> {
          public T bounded;
        }
        """);
    AnalysisContext context = baseBuilder("m23", root, sourceRoot)
        .sourceRoot("src/test/java", testRoot, AnalysisContext.Scope.TEST, true)
        .build();

    AdvisoryJavacMemberLookup lookup = AdvisoryJavacMemberLookup.of(context);

    AdvisoryJavacMemberLookup.AdvisoryMember unresolved =
        member(lookup.resolve("demo.Box").orElseThrow().declarations().get(0),
            "unresolved");
    assertTrue(unresolved.errorType(),
        "the unresolved type-variable bound is flagged");
    assertFalse(member(lookup.resolve("demo.Box").orElseThrow()
            .declarations().get(0), "fine").errorType());
    AdvisoryJavacMemberLookup.AdvisoryMember bounded =
        member(lookup.resolve("demo.Ok").orElseThrow().declarations().get(0),
            "bounded");
    assertFalse(bounded.errorType(),
        "a valid bound (T extends Number) erases cleanly and stays unflagged");
  }

  /** M13: a secondary top-level type resolves (beyond the read layer). */
  @Test
  void secondaryTopLevelTypeResolves() throws IOException {
    Path root = temp.resolve("m13");
    Path sourceRoot = root.resolve("src/main/java");
    write(sourceRoot, "demo/First.java", """
        package demo;
        public class First {}
        class Second { public void s() {} }
        """);
    AnalysisContext context = baseBuilder("m13", root, sourceRoot).build();

    Optional<AdvisoryJavacMemberLookup.AdvisoryMemberAnswer> answer =
        AdvisoryJavacMemberLookup.of(context).resolve("demo.Second");

    assertTrue(answer.isPresent());
    assertEquals(1, answer.get().declarations().size());
    assertTrue(member(answer.get().declarations().get(0), "s") != null);
    assertTrue(answer.get().declarations().get(0).site().admittedToDefaultFacts());
  }

  /** M15: aliasing declared roots (symlink) yield ONE declaration. */
  @Test
  void symlinkedAliasingRootsYieldOneDeclaration() throws IOException {
    Path root = temp.resolve("m15");
    Path sourceRoot = root.resolve("src/main/java");
    Path realTestRoot = root.resolve("src/test/java");
    Path aliasRoot = root.resolve("src/test-alias/java");
    write(sourceRoot, "demo/App.java", "package demo; public class App {}");
    write(realTestRoot, "demo/VulnerableClient.java",
        "package demo; public class VulnerableClient { public void go() {} }");
    Files.createDirectories(aliasRoot.getParent());
    Files.createSymbolicLink(aliasRoot, realTestRoot);
    AnalysisContext context = baseBuilder("m15", root, sourceRoot)
        .sourceRoot("src/test/java", realTestRoot, AnalysisContext.Scope.TEST, true)
        .sourceRoot("src/test-alias/java", aliasRoot,
            AnalysisContext.Scope.TEST, true)
        .build();

    Optional<AdvisoryJavacMemberLookup.AdvisoryMemberAnswer> answer =
        AdvisoryJavacMemberLookup.of(context).resolve("demo.VulnerableClient");

    assertTrue(answer.isPresent());
    assertEquals(1, answer.get().declarations().size(),
        "one physical file is one declaration (real-path dedup)");
  }

  /** M16: a three-way duplicate yields three labeled declarations. */
  @Test
  void threeWayDuplicateYieldsThreeDeclarations() throws IOException {
    Path root = temp.resolve("m16");
    Path sourceRoot = root.resolve("src/main/java");
    Path testRoot = root.resolve("src/test/java");
    Path test2Root = root.resolve("src/it/java");
    write(sourceRoot, "demo/Client.java", """
        package demo; public class Client { public String run(int c) { return null; } }
        """);
    write(testRoot, "demo/Client.java", """
        package demo; public class Client { public int run(int c) { return 0; } }
        """);
    write(test2Root, "demo/Client.java", """
        package demo; public class Client { public long run(int c) { return 0; } }
        """);
    AnalysisContext context = baseBuilder("m16", root, sourceRoot)
        .sourceRoot("src/test/java", testRoot, AnalysisContext.Scope.TEST, true)
        .sourceRoot("src/it/java", test2Root, AnalysisContext.Scope.TEST, true)
        .build();

    Optional<AdvisoryJavacMemberLookup.AdvisoryMemberAnswer> answer =
        AdvisoryJavacMemberLookup.of(context).resolve("demo.Client");

    assertTrue(answer.isPresent());
    assertEquals(3, answer.get().declarations().size());
    assertEquals(3, answer.get().declarations().stream()
        .filter(declaration -> declaration.duplicateBinaryName()
            && !declaration.errorType())
        .count(),
        "all three keep shapes and the duplicate flag");
  }

  /** M17: no walkable unit at all is fail-visible, not silently clean. */
  @Test
  void allRootsMissingIsFailVisibleMissingSource() throws IOException {
    Path root = temp.resolve("m17");
    Path absentRoot = root.resolve("src/main/java");
    AnalysisContext context = baseBuilder("m17", root, absentRoot).build();

    AdvisoryJavacMemberLookup lookup = AdvisoryJavacMemberLookup.of(context);

    assertEquals(Optional.empty(), lookup.resolve("demo.App"));
    assertTrue(lookup.buildFailed());
    assertTrue(lookup.buildDiagnostics().stream()
            .anyMatch(line -> line.contains("missing_source")),
        lookup.buildDiagnostics().toString());
    // CodeRabbit round 3 on PR #115: the omission rows ride the EMPTY
    // build too — a consumer learns WHICH root was missing, not just
    // that the build is empty.
    assertTrue(lookup.buildDiagnostics().stream()
            .anyMatch(line -> line.contains("missing_source_root")
                && line.contains("src/main/java")),
        "the missing root is identified on the empty build: "
            + lookup.buildDiagnostics());
  }

  /** M18: analysisScope=TEST mirrors admission. */
  @Test
  void testScopeMirrorsAdmission() throws IOException {
    Path root = temp.resolve("m18");
    Path sourceRoot = root.resolve("src/main/java");
    Path testRoot = root.resolve("src/test/java");
    write(sourceRoot, "demo/App.java", "package demo; public class App {}");
    write(testRoot, "demo/TestCase.java",
        "package demo; public class TestCase { public void t() {} }");
    AnalysisContext context = AnalysisContext.builder()
        .id("advisory-member-m18")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("advisory-member-test")
        .javaRelease(17)
        .repositoryRoot(root)
        .applicationClasses(root.resolve("classes"))
        .selectedProfile("test")
        .analysisScope(AnalysisContext.Scope.TEST)
        .sourceRoot("src/main/java", sourceRoot,
            AnalysisContext.Scope.PRODUCTION, true)
        .sourceRoot("src/test/java", testRoot, AnalysisContext.Scope.TEST, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();

    AdvisoryJavacMemberLookup lookup = AdvisoryJavacMemberLookup.of(context);

    Optional<AdvisoryJavacMemberLookup.AdvisoryMemberAnswer> test =
        lookup.resolve("demo.TestCase");
    assertTrue(test.isPresent());
    assertEquals("test/included", test.get().declarations().get(0).site().scopeLabel());
    assertTrue(test.get().declarations().get(0).site().admittedToDefaultFacts());
    Optional<AdvisoryJavacMemberLookup.AdvisoryMemberAnswer> prod =
        lookup.resolve("demo.App");
    assertTrue(prod.isPresent());
    assertEquals("production/included",
        prod.get().declarations().get(0).site().scopeLabel());
    assertFalse(prod.get().declarations().get(0).site().admittedToDefaultFacts());
  }

  // ------------------------------------------------------------------
  // M19/M20: cost cap and pre-pass containment
  // ------------------------------------------------------------------

  /** M19: beyond MAX_GROUPS the cost is capped and the state visible. */
  @Test
  void groupCapBoundsCost() throws IOException {
    Path root = temp.resolve("m19");
    Path sourceRoot = root.resolve("src/main/java");
    write(sourceRoot, "demo/App.java", "package demo; public class App {}");
    AnalysisContext.Builder builder = baseBuilder("m19", root, sourceRoot);
    for (int index = 1; index <= 10; index++) {
      Path generatedRoot = root.resolve("generated-" + index);
      write(generatedRoot, "demo/Gen.java",
          "package demo; public class Gen { public int v" + index + "; }");
      builder.generatedSourceRoot("generated-" + index, generatedRoot,
          AnalysisContext.Scope.PRODUCTION, index == 1, index == 1);
    }
    AnalysisContext context = builder.build();

    long before = AdvisoryJavacMemberLookup.ADVISORY_COMPILATIONS.get();
    Optional<AdvisoryJavacMemberLookup.AdvisoryMemberAnswer> answer =
        AdvisoryJavacMemberLookup.of(context).resolve("demo.Gen");
    long compilations =
        AdvisoryJavacMemberLookup.ADVISORY_COMPILATIONS.get() - before;

    assertTrue(answer.isPresent());
    assertEquals(10, answer.get().declarations().size());
    // MAX_GROUPS resolved groups + the trailing tail + at most one
    // clean-unit supplement for an ERRORED group (the tail's duplicate
    // class error leaves its first file clean — its supplement is the
    // chainable output): the cap bounds the main passes, the
    // supplement is one per errored group.
    assertTrue(compilations <= 10,
        "at most MAX_GROUPS + 2 compilations (tail + one errored-group "
            + "supplement), got " + compilations);
    assertTrue(AdvisoryJavacMemberLookup.of(context).buildDiagnostics().stream()
            .anyMatch(line -> line.contains("advisory_group_cap")),
        "the degradation is visible");
  }

  /** M20: a pre-pass parse failure is contained and visible. */
  @Test
  void preParseFailureIsContainedAndVisible() throws IOException {
    Path root = temp.resolve("m20");
    Path sourceRoot = root.resolve("src/main/java");
    Path testRoot = root.resolve("src/test/java");
    write(sourceRoot, "demo/App.java", "package demo; public class App {}");
    // Deeply nested parentheses: the regex read layer parses this file
    // (a top-level type exists), javac's recursive-descent parser does
    // not — the reliable pre-pass failure trigger.
    StringBuilder expression = new StringBuilder("int x = ");
    for (int index = 0; index < 50_000; index++) {
      expression.append('(');
    }
    expression.append('1');
    for (int index = 0; index < 50_000; index++) {
      expression.append(')');
    }
    write(testRoot, "demo/Deep.java",
        "package demo;\npublic class Deep { " + expression + "; }");
    AnalysisContext context = baseBuilder("m20", root, sourceRoot)
        .sourceRoot("src/test/java", testRoot, AnalysisContext.Scope.TEST, true)
        .build();

    AdvisoryJavacMemberLookup lookup = AdvisoryJavacMemberLookup.of(context);

    // Stack-size independence (REVIEW_109_IMPL_1 finding 4): the SOE
    // trigger is depth-dependent, so the cell pins the CONTAINMENT
    // contract on both outcomes — the pathological file either fails
    // the pre-pass (recorded, isolated) or parses and resolves; the
    // resolved group is unaffected either way.
    Optional<AdvisoryJavacMemberLookup.AdvisoryMemberAnswer> deep =
        lookup.resolve("demo.Deep");
    Optional<AdvisoryJavacMemberLookup.AdvisoryMemberAnswer> app =
        lookup.resolve("demo.App");
    assertTrue(app.isPresent(), "the resolved group is unaffected");
    boolean preParseFailed = lookup.buildDiagnostics().stream()
        .anyMatch(line -> line.contains("advisory_preparse_unresolved"));
    if (preParseFailed) {
      assertTrue(deep.isEmpty() || deep.get().declarations().stream()
              .allMatch(declaration -> declaration.errorType()
                  || !declaration.javacErrorCodes().isEmpty()),
          "the failed file's declarations are labeled, never clean");
    } else {
      assertTrue(deep.isPresent(),
          "no pre-pass failure means the file parsed and must resolve");
    }
  }

  // ------------------------------------------------------------------
  // M21/M22/M14: ordering, sanitization, E2E
  // ------------------------------------------------------------------

  /** M21: declaration order (group, then file order) and member order. */
  @Test
  void declarationAndMemberOrderIsPinned() throws IOException {
    Path root = temp.resolve("m21");
    Path sourceRoot = root.resolve("src/main/java");
    Path testRoot = root.resolve("src/test/java");
    write(sourceRoot, "demo/Client.java", """
        package demo;
        public class Client {
          public String run(int count) { return null; }
          public int prodOnly;
        }
        """);
    write(testRoot, "demo/Client.java", """
        package demo;
        public class Client {
          public java.util.List<String> run(int count) { return null; }
          public boolean testOnly;
        }
        """);
    AnalysisContext context = baseBuilder("m21", root, sourceRoot)
        .sourceRoot("src/test/java", testRoot, AnalysisContext.Scope.TEST, true)
        .build();

    Optional<AdvisoryJavacMemberLookup.AdvisoryMemberAnswer> answer =
        AdvisoryJavacMemberLookup.of(context).resolve("demo.Client");

    assertTrue(answer.isPresent());
    List<AdvisoryJavacMemberLookup.AdvisoryTypeDeclaration> declarations =
        answer.get().declarations();
    assertEquals(2, declarations.size());
    assertEquals("production/included", declarations.get(0).site().scopeLabel());
    assertEquals("test/included", declarations.get(1).site().scopeLabel());
    assertEquals(List.of("Client", "run", "prodOnly"),
        declarations.get(0).members().stream()
            .map(AdvisoryJavacMemberLookup.AdvisoryMember::name).toList(),
        "members keep source declaration order (constructors included, "
            + "named after the owner — the default index's member model)");
    assertEquals(List.of("Client", "run", "testOnly"),
        declarations.get(1).members().stream()
            .map(AdvisoryJavacMemberLookup.AdvisoryMember::name).toList());
  }

  /** M22: no absolute host path in build diagnostics. */
  @Test
  void diagnosticsScrubAbsolutePaths() throws IOException {
    Path root = temp.resolve("m22");
    Path sourceRoot = root.resolve("src/main/java");
    write(sourceRoot, "demo/App.java", """
        package demo;
        public class App { public demo.Broken broken; public demo.Outside outside; }
        """);
    Path classpathDir = root.resolve("repo-cp");
    write(classpathDir, "demo/Broken.class", "not a class file");
    // A second corrupt entry OUTSIDE the repository root, directly
    // under java.io.tmpdir: pins the INHERITED temp-dir scrub
    // independently of the new <repo> rewrite (REVIEW_109_IMPL_1
    // finding 3). A unique temp directory, not a fixed name, so
    // concurrent JVMs sharing TMPDIR cannot collide on it
    // (REVIEW_109_IMPL_2 finding 2).
    Path outsideRepo = Files.createTempDirectory("flpath-m22-outside-");
    write(outsideRepo, "demo/Outside.class", "not a class file either");
    try {
      AnalysisContext context = AnalysisContext.builder()
          .id("advisory-member-m22")
          .framework(AnalysisContext.Framework.QUARKUS)
          .frameworkVersion("3.40.1")
          .fixtureId("advisory-member-test")
          .javaRelease(17)
          .repositoryRoot(root)
          .applicationClasses(root.resolve("classes"))
          .selectedProfile("test")
          .analysisScope(AnalysisContext.Scope.PRODUCTION)
          .sourceRoot("src/main/java", sourceRoot,
              AnalysisContext.Scope.PRODUCTION, true)
          .dependencyClasspath(List.of(classpathDir, outsideRepo))
          .dependencyClasspathRequired(true)
          .provenance(AnalysisContext.Provenance.forTesting())
          .build();

      List<String> diagnostics =
          AdvisoryJavacMemberLookup.of(context).buildDiagnostics();

      assertTrue(diagnostics.stream().anyMatch(line -> !line.isBlank()),
          "the broken classpath entries produced diagnostics");
      for (String line : diagnostics) {
        assertFalse(line.contains(root.toString()),
            "repository root never leaks: " + line);
        assertFalse(line.contains(System.getProperty("java.io.tmpdir")),
            "the temp root never leaks: " + line);
      }
    } finally {
      deleteRecursively(outsideRepo);
    }
  }

  private static void deleteRecursively(Path directory) throws IOException {
    if (!Files.exists(directory)) {
      return;
    }
    try (var paths = Files.walk(directory)) {
      for (Path path : paths.sorted(java.util.Comparator.reverseOrder()).toList()) {
        Files.deleteIfExists(path);
      }
    }
  }

  /** M14: the CVE-shaped E2E — labels agree with the #71 type answer. */
  @Test
  void cveShapedEndToEndAgreesWithTypeLookupLabel() throws IOException {
    Path root = temp.resolve("m14");
    Path sourceRoot = root.resolve("src/main/java");
    Path testRoot = root.resolve("src/test/java");
    write(sourceRoot, "demo/App.java", """
        package demo;
        public class App {
          public static void main(String[] args) { new Helper().run(); }
        }
        """);
    write(sourceRoot, "demo/Helper.java",
        "package demo; public class Helper { public void run() {} }");
    write(testRoot, "demo/VulnerableClient.java", """
        package demo;
        public class VulnerableClient {
          public void useVulnerableLibrary() {}
        }
        """);
    AnalysisContext context = baseBuilder("m14", root, sourceRoot)
        .sourceRoot("src/test/java", testRoot, AnalysisContext.Scope.TEST, true)
        .build();

    SemanticCallFacts before = new JavaAnalysisAdapter()
        .analyze(context, AnalysisGraph.empty());
    AdvisoryJavacMemberLookup memberLookup =
        AdvisoryJavacMemberLookup.of(context);
    AdvisoryTypeLookup typeLookup = AdvisoryTypeLookup.of(context);

    Optional<AdvisoryJavacMemberLookup.AdvisoryMemberAnswer> members =
        memberLookup.resolve("demo.VulnerableClient");
    Optional<AdvisoryTypeLookup.AdvisoryTypeAnswer> type =
        typeLookup.resolve("demo.VulnerableClient");

    assertTrue(members.isPresent() && type.isPresent());
    assertEquals(type.get().sites().get(0).scopeLabel(),
        members.get().declarations().get(0).site().scopeLabel(),
        "the two advisory surfaces agree on the label");
    assertTrue(member(members.get().declarations().get(0),
            "useVulnerableLibrary") != null);
    SemanticCallFacts after = new JavaAnalysisAdapter()
        .analyze(context, AnalysisGraph.empty());
    assertEquals(before.providerFacts(), after.providerFacts());
    assertEquals(before.frameworkFacts(), after.frameworkFacts());
    assertEquals(before.diagnostics(), after.diagnostics());
  }

  /**
   * M25 (CODERABBIT_115 round 2): a non-duplicated type trapped in a
   * LATER group by a file-level collision — the prod file references
   * the test file's SECONDARY type. The bounded recompilation round
   * resolves it (both directions, duplicate isolation preserved).
   */
  @Test
  void forwardReferenceIntoCollisionDisplacedFileResolves() throws IOException {
    Path root = temp.resolve("m25");
    Path sourceRoot = root.resolve("src/main/java");
    Path testRoot = root.resolve("src/test/java");
    write(sourceRoot, "demo/Client.java",
        "package demo; public class Client { public int prodOnly; }");
    write(sourceRoot, "demo/UsesExtra.java", """
        package demo;
        public class UsesExtra { public Extra extra; }
        """);
    // The test file collides on demo.Client (displacing it to a later
    // group) and declares the secondary type Extra that the PROD file
    // references — a forward reference across groups.
    write(testRoot, "demo/Client.java", """
        package demo;
        public class Client { public boolean testOnly; }
        class Extra { public long trapped; }
        """);
    AnalysisContext context = baseBuilder("m25", root, sourceRoot)
        .sourceRoot("src/test/java", testRoot, AnalysisContext.Scope.TEST, true)
        .build();

    Optional<AdvisoryJavacMemberLookup.AdvisoryMemberAnswer> answer =
        AdvisoryJavacMemberLookup.of(context).resolve("demo.UsesExtra");

    assertTrue(answer.isPresent());
    assertEquals(1, answer.get().declarations().size());
    AdvisoryJavacMemberLookup.AdvisoryMember extra =
        member(answer.get().declarations().get(0), "extra");
    assertFalse(extra.errorType(),
        "the forward reference resolves through the recompilation round: "
            + extra);
    assertEquals("demo.Extra", extra.returnType());
    assertEquals(List.of(), answer.get().declarations().get(0).javacErrorCodes(),
        "the resolved declaration carries no stale first-pass error codes");
    // CodeRabbit round 4 on PR #115: a SUCCESSFUL recompilation
    // supersedes the first-pass error rows — no stale "cannot find
    // symbol" diagnostics reported against resolved declarations.
    List<String> diagnostics =
        AdvisoryJavacMemberLookup.of(context).buildDiagnostics();
    assertTrue(diagnostics.stream().noneMatch(line ->
            line.contains("cannot find symbol")),
        "the superseded first-pass error rows are removed: " + diagnostics);
    // The displaced duplicate still resolves with its own shape.
    Optional<AdvisoryJavacMemberLookup.AdvisoryMemberAnswer> client =
        AdvisoryJavacMemberLookup.of(context).resolve("demo.Client");
    assertEquals(2, client.get().declarations().size());
  }

  /**
   * M26 (CODERABBIT_115 round 2, outside diff): descriptor files
   * (package-info.java) excluded by the walk are recorded — the
   * omission is visible, never silent.
   */
  @Test
  void excludedDescriptorFilesAreVisibleInAdvisoryDiagnostics() throws IOException {
    Path root = temp.resolve("m26");
    Path sourceRoot = root.resolve("src/main/java");
    Path testRoot = root.resolve("src/test/java");
    write(sourceRoot, "demo/App.java", "package demo; public class App {}");
    write(testRoot, "demo/package-info.java", "package demo;");
    AnalysisContext context = baseBuilder("m26", root, sourceRoot)
        .sourceRoot("src/test/java", testRoot, AnalysisContext.Scope.TEST, true)
        .build();

    AdvisoryJavacMemberLookup lookup = AdvisoryJavacMemberLookup.of(context);

    assertTrue(lookup.resolve("demo.App").isPresent());
    assertTrue(lookup.buildDiagnostics().stream()
            .anyMatch(line -> line.contains("advisory_descriptor_excluded")
                && line.contains("package-info.java")),
            "the excluded descriptor is visible in buildDiagnostics: "
                + lookup.buildDiagnostics());
    assertFalse(lookup.buildFailed());
  }

  /**
   * M27 (CodeRabbit round 3): aliasing declared roots (symlink) yield
   * ONE descriptor-exclusion entry per physical file (real-path
   * dedup, first spelling retained).
   */
  @Test
  void aliasingRootsYieldOneDescriptorExclusionEntry() throws IOException {
    Path root = temp.resolve("m27");
    Path sourceRoot = root.resolve("src/main/java");
    Path testRoot = root.resolve("src/test/java");
    Path aliasRoot = root.resolve("src/test-alias/java");
    write(sourceRoot, "demo/App.java", "package demo; public class App {}");
    write(testRoot, "demo/package-info.java", "package demo;");
    Files.createDirectories(aliasRoot.getParent());
    Files.createSymbolicLink(aliasRoot, testRoot);
    AnalysisContext context = baseBuilder("m27", root, sourceRoot)
        .sourceRoot("src/test/java", testRoot, AnalysisContext.Scope.TEST, true)
        .sourceRoot("src/test-alias/java", aliasRoot,
            AnalysisContext.Scope.TEST, true)
        .build();

    List<String> diagnostics =
        AdvisoryJavacMemberLookup.of(context).buildDiagnostics();

    assertEquals(1, diagnostics.stream()
            .filter(line -> line.contains("advisory_descriptor_excluded")).count(),
        "one physical descriptor file is one exclusion entry: " + diagnostics);
  }

  /**
   * M28 (CodeRabbit round 3): a declared root whose declaredPath is
   * ABSOLUTE and outside the repository never leaks — neither through
   * the scrubber (which renders absolute declared paths as
   * {@code <external>/<fileName>}) nor through the advisory omission
   * rows (whose root-relative spellings inherit that rendering).
   */
  @Test
  void absoluteDeclaredRootPathNeverLeaksThroughScrubber() throws IOException {
    Path root = temp.resolve("m28");
    Path sourceRoot = root.resolve("src/main/java");
    Path absoluteDeclared = temp.resolve("m28-outside-src");
    write(sourceRoot, "demo/App.java", "package demo; public class App {}");
    // An unparsable file under the absolute-declared root: its
    // advisory_unparsed_unit row is built from a root-relative
    // spelling that would carry the absolute declaredPath.
    write(absoluteDeclared, "demo/NotJava.java", "not java at all");
    AnalysisContext context = baseBuilder("m28", root, sourceRoot)
        .sourceRoot(absoluteDeclared.toString(), absoluteDeclared,
            AnalysisContext.Scope.TEST, true)
        .build();

    List<String> diagnostics =
        AdvisoryJavacMemberLookup.of(context).buildDiagnostics();

    assertTrue(diagnostics.stream()
            .anyMatch(line -> line.contains("advisory_unparsed_unit")),
        "the omission row exists: " + diagnostics);
    for (String line : diagnostics) {
      assertFalse(line.contains(absoluteDeclared.toString()),
          "an absolute declared path never leaks: " + line);
    }
  }

  /**
   * M29 (CodeRabbit round 3, unresolved thread PRRT_kwDOVi-Ers698Bk2,
   * premise probe-verified): a group with ANY compile error produces
   * no class files — even for its error-free units — so a LATER
   * group's reference to a clean type declared in the errored group
   * stays {@code errorType}. The clean-unit supplement restores the
   * chainable output: the group's error-free units recompile alone,
   * and their output is what later groups chain against.
   */
  @Test
  void erroredGroupCleanUnitsRemainChainable() throws IOException {
    Path root = temp.resolve("m29");
    Path sourceRoot = root.resolve("src/main/java");
    Path testRoot = root.resolve("src/test/java");
    // The prod Client references a missing dependency (a real, labeled
    // error); the prod Good is clean but shares group 0 with it.
    write(sourceRoot, "demo/Client.java", """
        package demo;
        public class Client { public missing.Lib broken; }
        """);
    write(sourceRoot, "demo/Good.java",
        "package demo; public class Good { public long v; }");
    // The test Client duplicates demo.Client (displacing it to group 1)
    // and references the CLEAN type from the errored group.
    write(testRoot, "demo/Client.java", """
        package demo;
        public class Client { public Good good; }
        """);
    AnalysisContext context = baseBuilder("m29", root, sourceRoot)
        .sourceRoot("src/test/java", testRoot, AnalysisContext.Scope.TEST, true)
        .build();

    Optional<AdvisoryJavacMemberLookup.AdvisoryMemberAnswer> answer =
        AdvisoryJavacMemberLookup.of(context).resolve("demo.Client");

    assertTrue(answer.isPresent());
    assertEquals(2, answer.get().declarations().size());
    AdvisoryJavacMemberLookup.AdvisoryTypeDeclaration test =
        answer.get().declarations().stream()
            .filter(declaration -> declaration.site().scopeLabel()
                .equals("test/included"))
            .findFirst().orElseThrow();
    AdvisoryJavacMemberLookup.AdvisoryMember good = member(test, "good");
    assertFalse(good.errorType(),
        "the clean type from the errored group resolves through the "
            + "clean-unit supplement: " + good);
    assertEquals("demo.Good", good.returnType());
    // The genuine error stays labeled on the production declaration.
    AdvisoryJavacMemberLookup.AdvisoryTypeDeclaration prod =
        answer.get().declarations().stream()
            .filter(declaration -> declaration.site().scopeLabel()
                .equals("production/included"))
            .findFirst().orElseThrow();
    assertTrue(member(prod, "broken").errorType(),
        "the real missing-dependency member keeps its error flag");
  }

  /**
   * M30 (CodeRabbit, unresolved thread PRRT_kwDOVi-Ers6-DZ5N): when
   * EVERY group has an unresolved reference (ordinary repositories —
   * test roots import test-only libraries), the recompilation round
   * must still run for groups that have another group's chainable
   * output to resolve against; a missing dependency in one group says
   * nothing about another group's forward reference.
   */
  @Test
  void recompileRoundRunsWhenAllGroupsHaveUnresolvedReferences() throws IOException {
    Path root = temp.resolve("m30");
    Path sourceRoot = root.resolve("src/main/java");
    Path testRoot = root.resolve("src/test/java");
    write(sourceRoot, "demo/Client.java",
        "package demo; public class Client { public int prodOnly; }");
    write(sourceRoot, "demo/Marker.java",
        "package demo; public class Marker { public int m; }");
    write(sourceRoot, "demo/UsesExtra.java", """
        package demo;
        public class UsesExtra { public Extra extra; }
        """);
    // The test Client imports a test-only library (a real, labeled
    // error in group 1); the clean test Marker carries the secondary
    // Extra its supplement makes chainable.
    write(testRoot, "demo/Client.java", """
        package demo;
        import org.junit.jupiter.api.Test;
        public class Client {
          @Test public void t() {}
        }
        """);
    write(testRoot, "demo/Marker.java", """
        package demo;
        public class Marker { public int m; }
        class Extra { public long trapped; }
        """);
    AnalysisContext context = baseBuilder("m30", root, sourceRoot)
        .sourceRoot("src/test/java", testRoot, AnalysisContext.Scope.TEST, true)
        .build();

    Optional<AdvisoryJavacMemberLookup.AdvisoryMemberAnswer> answer =
        AdvisoryJavacMemberLookup.of(context).resolve("demo.UsesExtra");

    assertTrue(answer.isPresent());
    AdvisoryJavacMemberLookup.AdvisoryMember extra =
        member(answer.get().declarations().get(0), "extra");
    assertFalse(extra.errorType(),
        "the forward reference resolves even though EVERY group has an "
            + "unresolved reference (the test root's junit import): "
            + extra);
    assertEquals("demo.Extra", extra.returnType());
    // The genuine test-only import error stays labeled (a missing
    // package reports as the compiler.err.doesnt.exist family).
    Optional<AdvisoryJavacMemberLookup.AdvisoryMemberAnswer> client =
        AdvisoryJavacMemberLookup.of(context).resolve("demo.Client");
    assertTrue(client.get().declarations().stream()
        .filter(declaration -> declaration.site().scopeLabel().equals("test/included"))
        .findFirst().orElseThrow()
        .javacErrorCodes().stream()
        .anyMatch(code -> code.contains("cant.resolve")
            || code.contains("doesnt.exist")),
        "the junit import error keeps its error codes");
  }

  /**
   * M31 (CodeRabbit, unresolved thread PRRT_kwDOVi-Ers6-DZ5U): a
   * PERSISTING error's row survives a successful recompilation — the
   * supersession removes only the first attempt's row INSTANCES, never
   * the retry's own value-equal rows.
   */
  @Test
  void persistingErrorRowSurvivesSuccessfulRecompilation() throws IOException {
    Path root = temp.resolve("m31");
    Path sourceRoot = root.resolve("src/main/java");
    Path testRoot = root.resolve("src/test/java");
    write(sourceRoot, "demo/Broken.java", """
        package demo;
        public class Broken { public missing.Lib lib; }
        """);
    write(sourceRoot, "demo/Holder.java",
        "package demo; public class Holder { public int h; }");
    write(sourceRoot, "demo/UsesExtra.java", """
        package demo;
        public class UsesExtra { public Extra extra; }
        """);
    // The clean test Holder (a collision mate) carries the secondary
    // Extra that the recompilation resolves against.
    write(testRoot, "demo/Holder.java", """
        package demo;
        public class Holder { public int h; }
        class Extra { public long trapped; }
        """);
    AnalysisContext context = baseBuilder("m31", root, sourceRoot)
        .sourceRoot("src/test/java", testRoot, AnalysisContext.Scope.TEST, true)
        .build();

    Optional<AdvisoryJavacMemberLookup.AdvisoryMemberAnswer> answer =
        AdvisoryJavacMemberLookup.of(context).resolve("demo.UsesExtra");

    assertTrue(answer.isPresent());
    AdvisoryJavacMemberLookup.AdvisoryMember extra =
        member(answer.get().declarations().get(0), "extra");
    assertFalse(extra.errorType(), "the forward reference resolves: " + extra);
    // The STILL-PRESENT missing-package error keeps exactly one
    // visible row: the retry's own row is not collateral damage of
    // the first-pass supersession (javac reports a missing package as
    // the doesnt.exist family).
    List<String> diagnostics =
        AdvisoryJavacMemberLookup.of(context).buildDiagnostics();
    assertEquals(1, diagnostics.stream()
            .filter(line -> line.contains("package missing does not exist"))
            .count(),
        "the persisting error keeps exactly one row: " + diagnostics);
    assertTrue(AdvisoryJavacMemberLookup.of(context).resolve("demo.Broken")
        .orElseThrow().declarations().get(0).javacErrorCodes().stream()
        .anyMatch(code -> code.contains("cant.resolve")
            || code.contains("doesnt.exist")),
        "the error codes and the rows agree");
  }

  // ------------------------------------------------------------------
  // helpers
  // ------------------------------------------------------------------

  private static AdvisoryJavacMemberLookup.AdvisoryMember member(
      AdvisoryJavacMemberLookup.AdvisoryTypeDeclaration declaration,
      String name) {
    return declaration.members().stream()
        .filter(member -> member.name().equals(name))
        .findFirst()
        .orElse(null);
  }

  private AnalysisContext.Builder baseBuilder(
      String id, Path root, Path sourceRoot) {
    return AnalysisContext.builder()
        .id("advisory-member-" + id)
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("advisory-member-test")
        .javaRelease(17)
        .repositoryRoot(root)
        .applicationClasses(root.resolve("classes"))
        .selectedProfile("test")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot,
            AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting());
  }

  private void write(Path root, String relativePath, String content)
      throws IOException {
    Path file = root.resolve(relativePath);
    Files.createDirectories(file.getParent());
    Files.writeString(file, content);
  }
}
