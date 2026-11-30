package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import javax.tools.JavaCompiler;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Issue #87 provider-eligibility cells: the JLS service-provider constructor
 * matrix (JLS 8.8.9 default-ctor access, 8.9.2 enum ctor privacy, 8.10.4.2
 * record canonical access, 8.10.3 component vector, 13.1 synthetic members)
 * plus the dependency (classfile) arm and the never-promote direction.
 */
class ServiceLoaderProviderEligibilityTest {
  @TempDir Path temp;

  // ---- Rule engine (source shapes) ----

  @Test
  void e1PublicClassImplicitConstructorIsEligible() {
    assertEquals("eligible", fromClass("public", "package", List.of()));
  }

  @Test
  void e2PublicClassExplicitPublicNoArgIsEligible() {
    assertEquals("eligible", fromClass("public", "public", List.of()));
  }

  @Test
  void e3PrivateNoArgConstructorIsIneligible() {
    ServiceLoaderProviderEligibility.Eligibility result = fromClassFull(
        "public", "private", List.of());
    assertEquals("ineligible", result.status());
    assertEquals("no_accessible_noarg_ctor", result.reason());
  }

  @Test
  void e4PackagePrivateClassImplicitConstructorIsIneligible() {
    ServiceLoaderProviderEligibility.Eligibility result = fromClassFull(
        "package", "package", List.of());
    assertEquals("ineligible", result.status());
    assertEquals("class_not_accessible", result.reason());
  }

  @Test
  void e5ParameteredConstructorsOnlyIsIneligible() {
    ServiceLoaderProviderEligibility.Eligibility result = fromClassFull(
        "public", "public", List.of("int"));
    assertEquals("ineligible", result.status());
    assertEquals("no_accessible_noarg_ctor", result.reason());
  }

  @Test
  void e6ZeroComponentRecordIsEligible() {
    ServiceLoaderProviderEligibility.Eligibility result =
        ServiceLoaderProviderEligibility.fromSourceShape(
            new ServiceLoaderProviderEligibility.SourceShape(
                "record", true, false, "TOP_LEVEL", true,
                List.of(new ServiceLoaderProviderEligibility.ConstructorShape(
                    "package", List.of()))));
    assertEquals("eligible", result.status());
  }

  @Test
  void e7RecordWithComponentsIsIneligible() {
    ServiceLoaderProviderEligibility.Eligibility result =
        ServiceLoaderProviderEligibility.fromSourceShape(
            new ServiceLoaderProviderEligibility.SourceShape(
                "record", true, false, "TOP_LEVEL", true,
                List.of(new ServiceLoaderProviderEligibility.ConstructorShape(
                    "package", List.of("int")))));
    assertEquals("ineligible", result.status());
    assertEquals("no_accessible_noarg_ctor", result.reason());
  }

  @Test
  void e8RecordWithComponentsAndPublicNoArgIsEligible() {
    ServiceLoaderProviderEligibility.Eligibility result =
        ServiceLoaderProviderEligibility.fromSourceShape(
            new ServiceLoaderProviderEligibility.SourceShape(
                "record", true, false, "TOP_LEVEL", true,
                List.of(
                    new ServiceLoaderProviderEligibility.ConstructorShape(
                        "public", List.of()),
                    new ServiceLoaderProviderEligibility.ConstructorShape(
                        "package", List.of("int")))));
    assertEquals("eligible", result.status());
  }

  @Test
  void e9NonStaticMemberClassIsIneligible() {
    ServiceLoaderProviderEligibility.Eligibility result =
        ServiceLoaderProviderEligibility.fromSourceShape(
            new ServiceLoaderProviderEligibility.SourceShape(
                "class", true, false, "MEMBER", false,
                List.of(new ServiceLoaderProviderEligibility.ConstructorShape(
                    "public", List.of("demo.Outer")))));
    assertEquals("ineligible", result.status());
    assertEquals("non_static_inner_provider", result.reason());
  }

  @Test
  void e10StaticMemberClassWithPublicNoArgIsEligible() {
    ServiceLoaderProviderEligibility.Eligibility result =
        ServiceLoaderProviderEligibility.fromSourceShape(
            new ServiceLoaderProviderEligibility.SourceShape(
                "class", true, false, "MEMBER", true,
                List.of(new ServiceLoaderProviderEligibility.ConstructorShape(
                    "public", List.of()))));
    assertEquals("eligible", result.status());
  }

  @Test
  void e11InterfaceProviderIsIneligible() {
    ServiceLoaderProviderEligibility.Eligibility result =
        ServiceLoaderProviderEligibility.fromSourceShape(
            new ServiceLoaderProviderEligibility.SourceShape(
                "interface", true, false, "TOP_LEVEL", true, List.of()));
    assertEquals("ineligible", result.status());
    assertEquals("interface_provider", result.reason());
  }

  @Test
  void e12EnumProviderIsIneligible() {
    ServiceLoaderProviderEligibility.Eligibility result =
        ServiceLoaderProviderEligibility.fromSourceShape(
            new ServiceLoaderProviderEligibility.SourceShape(
                "enum", true, false, "TOP_LEVEL", true, List.of()));
    assertEquals("ineligible", result.status());
    assertEquals("enum_provider", result.reason());
  }

  @Test
  void e13AbstractClassProviderIsIneligible() {
    ServiceLoaderProviderEligibility.Eligibility result =
        ServiceLoaderProviderEligibility.fromSourceShape(
            new ServiceLoaderProviderEligibility.SourceShape(
                "class", true, true, "TOP_LEVEL", true,
                List.of(new ServiceLoaderProviderEligibility.ConstructorShape(
                    "public", List.of()))));
    assertEquals("ineligible", result.status());
    assertEquals("abstract_provider", result.reason());
  }

  @Test
  void e21PackagePrivateClassWithPublicNoArgIsIneligible() {
    ServiceLoaderProviderEligibility.Eligibility result = fromClassFull(
        "package", "public", List.of());
    assertEquals("ineligible", result.status());
    assertEquals("class_not_accessible", result.reason());
  }

  @Test
  void localOrAnonymousNestingIsUnprovable() {
    for (String nesting : List.of("LOCAL", "ANONYMOUS")) {
      ServiceLoaderProviderEligibility.Eligibility result =
          ServiceLoaderProviderEligibility.fromSourceShape(
              new ServiceLoaderProviderEligibility.SourceShape(
                  "class", true, false, nesting, true, List.of()));
      assertEquals("unknown", result.status(), nesting);
      assertEquals("nesting_unprovable", result.reason(), nesting);
    }
  }

  @Test
  void e18AmbiguousIndexMatchesAreUnknown() {
    JavacSourceSymbolIndex.TypeShape shape =
        new JavacSourceSymbolIndex.TypeShape("class", false, false, true, true, false);
    JavacSourceSymbolIndex.TypeInfo first = new JavacSourceSymbolIndex.TypeInfo(
        "demo.Provider", "demo.Provider", "TOP_LEVEL", null, List.of(), List.of(),
        shape, List.of());
    JavacSourceSymbolIndex.TypeInfo second = new JavacSourceSymbolIndex.TypeInfo(
        "demo.Provider", "demo.Provider", "TOP_LEVEL", null, List.of(), List.of(),
        shape, List.of());
    ServiceLoaderProviderEligibility.Eligibility result =
        ServiceLoaderProviderEligibility.fromIndexMatches(List.of(first, second));
    assertEquals("unknown", result.status());
    assertEquals("ambiguous_index", result.reason());
  }

  // ---- Source arm through the index (integration) ----

  @Test
  void sourceArmResolvesPublicProviderEligible() throws IOException {
    SourceMetadataScanner scanner = scanner("eligible-source", Map.of(
        "demo/Bridge.java", """
            package demo;
            import java.util.ServiceLoader;
            class Bridge { void audit() { ServiceLoader.load(Provider.class); } }
            """,
        "demo/Provider.java", """
            package demo;
            public class Provider { }
            """));
    ServiceLoaderProviderEligibility.Eligibility result =
        ServiceLoaderProviderEligibility.eligibility(scanner.context, "demo.Provider");
    assertEquals("eligible", result.status());
    assertEquals("source", result.basis());
  }

  // ---- Dependency arm ----

  @Test
  void e14DependencyProviderInJarIsEligible() throws IOException {
    Path classes = compile("dep-jar", "demo/Provider.java", """
        package demo;
        public class Provider { }
        """);
    Path jar = jar(classes, "dep-jar-provider.jar");
    AnalysisContext context = context("dep-jar", jar, null);
    ServiceLoaderProviderEligibility.Eligibility result =
        ServiceLoaderProviderEligibility.eligibility(context, "demo.Provider");
    assertEquals("eligible", result.status());
    assertEquals("classfile", result.basis());
  }

  @Test
  void e22StaticNestedDependencyReferencingInnerSiblingStaysEligible() throws IOException {
    Path classes = compile("dep-static-nested", "demo/Outer.java", """
        package demo;
        public class Outer {
          public static class Provider {
            public Provider() { }
            public void use(Inner inner) { }
          }
          public class Inner { }
          void make() {
            new Provider().use(new Inner());
          }
        }
        """);
    Path jar = jar(classes, "dep-static-nested.jar");
    AnalysisContext context = context("dep-static-nested", jar, null);
    ServiceLoaderProviderEligibility.Eligibility result =
        ServiceLoaderProviderEligibility.eligibility(context, "demo.Outer$Provider");
    assertEquals("eligible", result.status(), result.toString());
  }

  @Test
  void e15MissingDependencyProviderIsAbsentWithoutDowngrade() throws IOException {
    Path classes = compile("dep-absent", "demo/Other.java", """
        package demo;
        public class Other { }
        """);
    Path jar = jar(classes, "dep-absent.jar");
    AnalysisContext context = context("dep-absent", jar, null);
    ServiceLoaderProviderEligibility.Eligibility result =
        ServiceLoaderProviderEligibility.eligibility(context, "demo.Provider");
    assertEquals("absent", result.status());
  }

  @Test
  void e16CorruptClassfileIsUnknown() throws IOException {
    Path jar = temp.resolve("corrupt.jar");
    try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(jar))) {
      out.putNextEntry(new JarEntry("demo/Provider.class"));
      out.write("not a class file".getBytes(StandardCharsets.UTF_8));
      out.closeEntry();
    }
    AnalysisContext context = context("corrupt", jar, null);
    ServiceLoaderProviderEligibility.Eligibility result =
        ServiceLoaderProviderEligibility.eligibility(context, "demo.Provider");
    assertEquals("unknown", result.status());
    assertEquals("dependency_unreadable", result.reason());
  }

  @Test
  void e16bUnreadableClasspathEntryIsUnknownNotAbsent() throws IOException {
    // A classpath entry that exists but cannot be read as an archive is OUR
    // limitation, not the provider's absence (implementation-review round 1,
    // finding 1).
    Path notAnArchive = temp.resolve("not-an-archive.jar");
    Files.writeString(notAnArchive, "definitely not a zip");
    AnalysisContext context = context("unreadable-entry", notAnArchive, null);
    ServiceLoaderProviderEligibility.Eligibility result =
        ServiceLoaderProviderEligibility.eligibility(context, "demo.Provider");
    assertEquals("unknown", result.status());
    assertEquals("dependency_unreadable", result.reason());
  }

  @Test
  void e17IndexDisabledFallsBackToClassfileBasis() throws IOException {
    Path classes = compile("flag-off", "demo/Provider.java", """
        package demo;
        public class Provider { }
        """);
    Path sourceRoot = temp.resolve("flag-off/src/main/java");
    AnalysisContext context = AnalysisContext.builder()
        .id("flag-off")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("eligibility-test")
        .javaRelease(17)
        .repositoryRoot(temp.resolve("flag-off"))
        .applicationClasses(classes)
        .selectedProfile("test")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
    String previous = System.getProperty("flpath.java.symbolindex");
    System.setProperty("flpath.java.symbolindex", "false");
    try {
      ServiceLoaderProviderEligibility.Eligibility result =
          ServiceLoaderProviderEligibility.eligibility(context, "demo.Provider");
      assertEquals("eligible", result.status());
      assertEquals("classfile", result.basis());
    } finally {
      if (previous == null) {
        System.clearProperty("flpath.java.symbolindex");
      } else {
        System.setProperty("flpath.java.symbolindex", previous);
      }
    }
  }

  // ---- Helpers ----

  private static String fromClass(String classAccess, String ctorAccess, List<String> params) {
    return fromClassFull(classAccess, ctorAccess, params).status();
  }

  private static ServiceLoaderProviderEligibility.Eligibility fromClassFull(
      String classAccess, String ctorAccess, List<String> params) {
    return ServiceLoaderProviderEligibility.fromSourceShape(
        new ServiceLoaderProviderEligibility.SourceShape(
            "class", "public".equals(classAccess), false, "TOP_LEVEL", true,
            List.of(new ServiceLoaderProviderEligibility.ConstructorShape(ctorAccess, params))));
  }

  private SourceMetadataScanner scanner(String id, Map<String, String> files)
      throws IOException {
    Path root = temp.resolve(id);
    Path sourceRoot = root.resolve("src/main/java");
    for (Map.Entry<String, String> entry : files.entrySet()) {
      Path file = sourceRoot.resolve(entry.getKey());
      Files.createDirectories(file.getParent());
      Files.writeString(file, entry.getValue());
    }
    AnalysisContext context = AnalysisContext.builder()
        .id(id)
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("eligibility-test")
        .javaRelease(17)
        .repositoryRoot(root)
        .applicationClasses(root.resolve("classes"))
        .selectedProfile("test")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
    return new SourceMetadataScanner(context);
  }

  private Path compile(String id, String fileName, String source) throws IOException {
    Path sourceRoot = temp.resolve(id).resolve("src/main/java");
    Path file = sourceRoot.resolve(fileName);
    Files.createDirectories(file.getParent());
    Files.writeString(file, source);
    Path classes = temp.resolve(id).resolve("classes");
    Files.createDirectories(classes);
    JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
    try (StandardJavaFileManager manager =
        compiler.getStandardFileManager(null, null, null)) {
      compiler.getTask(null, manager, null,
          List.of("-proc:none", "--release", "17", "-d", classes.toString()),
          null, manager.getJavaFileObjects(file)).call();
    }
    return classes;
  }

  private Path jar(Path classes, String name) throws IOException {
    Path jar = temp.resolve(name);
    try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(jar));
        var walk = Files.walk(classes)) {
      for (Path entry : walk.filter(Files::isRegularFile).toList()) {
        out.putNextEntry(new JarEntry(classes.relativize(entry).toString()));
        out.write(Files.readAllBytes(entry));
        out.closeEntry();
      }
    }
    return jar;
  }

  private AnalysisContext context(String id, Path jar, Path applicationClasses)
      throws IOException {
    if (applicationClasses == null) {
      applicationClasses = temp.resolve(id + "-classes");
      Files.createDirectories(applicationClasses);
    }
    Path sourceRoot = temp.resolve(id + "-src");
    Files.createDirectories(sourceRoot);
    return AnalysisContext.builder()
        .id(id)
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("eligibility-test")
        .javaRelease(17)
        .repositoryRoot(temp)
        .applicationClasses(applicationClasses)
        .selectedProfile("test")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspath(List.of(jar))
        .dependencyClasspathRequired(true)
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
  }
}
