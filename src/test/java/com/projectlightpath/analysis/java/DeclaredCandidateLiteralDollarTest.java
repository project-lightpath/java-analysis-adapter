package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.projectlightpath.analysis.java.SourceMetadataScannerState.SourceFile;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.TypeReference;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.Test;

/**
 * Issue #342 — the consumer direction cells (PLAN-342 §5.2). A wrong
 * resolved-type candidate feeds the javac-correlation owner resolution
 * ({@code declaredOwnerCandidates}) and the inheritance surfaces
 * ({@code resolveParentTypes}) — both are false-DEFINITE surfaces, so
 * the literal-`$` conflation must ABSTAIN there (javac rejects the
 * dotted spelling of a literal-`$` name: PLAN-342 probes P4/P5c/P13c)
 * while the verbatim and nesting spellings keep resolving.
 */
final class DeclaredCandidateLiteralDollarTest {

  @TempDir
  Path temp;

  private static void write(Path file, String contents) throws IOException {
    Files.createDirectories(file.getParent());
    Files.writeString(file, contents);
  }

  private SourceMetadataScanner scanner(String id, String... files)
      throws IOException {
    Path root = temp.resolve(id + "/src/main/java");
    for (int index = 0; index < files.length; index += 2) {
      write(root.resolve(files[index]), files[index + 1]);
    }
    AnalysisContext context = AnalysisContext.builder()
        .id(id)
        .framework(AnalysisContext.Framework.SPRING_BOOT)
        .frameworkVersion("2.7.18")
        .fixtureId("issue-342-consumers")
        .javaRelease(17)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve(id + "/classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", root,
            AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
    return new SourceMetadataScanner(context);
  }

  private static SourceFile fileNamed(
      SourceMetadataScanner scanner, String typeName) {
    return scanner.files().stream()
        .filter(file -> file.typeName().equals(typeName))
        .findFirst()
        .orElseThrow(() -> new AssertionError(scanner.files().toString()));
  }

  // ------------------------------------------------------------------
  // C1: the javac-correlation owner resolution surface
  // ------------------------------------------------------------------

  /**
   * C1 (RED): the DOTTED spelling of a literal-`$`-package type must
   * abstain — {@code declaredOwnerCandidates} returns empty and
   * {@code resolveOwnerType} falls through the on-demand/known-owner
   * arms (which know no jakarta shapes) to empty. At HEAD the
   * literal-`$` candidate resolves — the false-DEFINITE direction the
   * issue registers (probe receipt P4).
   */
  @Test
  void dottedSpellingOfLiteralDollarPackageAbstainsAtOwnerResolution()
      throws IOException {
    SourceMetadataScanner scanner = scanner("c1-literal",
        "jakarta$ws/rs/Path.java", """
            package jakarta$ws.rs;
            public @interface Path { String value() default ""; }
            """,
        "demo/Usage.java", """
            package demo;
            public class Usage {
              public void h(jakarta.ws.rs.Path annotation) { }
            }
            """);
    SourceFile usage = fileNamed(scanner, "demo.Usage");
    int siteOffset = usage.source().indexOf("jakarta.ws.rs.Path");
    assertEquals(List.of(),
        scanner.declaredOwnerCandidates("jakarta.ws.rs.Path", usage, siteOffset),
        "C1: the declared owner candidates for the dotted spelling must be"
            + " EMPTY — the literal-$ package never conflates (P4)");
    assertEquals(Optional.empty(),
        scanner.resolveOwnerType("jakarta.ws.rs.Path", usage, siteOffset),
        "C1: resolveOwnerType abstains — the empty declared list falls"
            + " through onDemandImportedTypes and knownOwnerType"
            + " (TextLayer21:96-99; knownOwnerType knows only"
            + " java.lang.reflect shapes), so the abstention is real");
  }

  /** C1 control: the VERBATIM `$` spelling resolves (probe P3). */
  @Test
  void verbatimLiteralDollarSpellingResolvesAtOwnerResolution()
      throws IOException {
    SourceMetadataScanner scanner = scanner("c1-verbatim",
        "jakarta$ws/rs/Path.java", """
            package jakarta$ws.rs;
            public @interface Path { String value() default ""; }
            """,
        "demo/Usage.java", """
            package demo;
            public class Usage {
              public void h(jakarta$ws.rs.Path annotation) { }
            }
            """);
    SourceFile usage = fileNamed(scanner, "demo.Usage");
    int siteOffset = usage.source().indexOf("jakarta$ws.rs.Path");
    assertEquals(List.of("jakarta$ws.rs.Path"),
        scanner.declaredOwnerCandidates("jakarta$ws.rs.Path", usage, siteOffset),
        "C1-control: the verbatim spelling resolves its declared type");
    assertEquals(Optional.of("jakarta$ws.rs.Path"),
        scanner.resolveOwnerType("jakarta$ws.rs.Path", usage, siteOffset),
        "C1-control: the verbatim spelling resolves the owner");
  }

  // ------------------------------------------------------------------
  // C2: the inheritance-resolution surface
  // ------------------------------------------------------------------

  /**
   * C2 (RED): the dotted parent spelling {@code a.b.Base} must NOT
   * resolve to the declared literal-`$` type {@code a$b.Base} — at
   * HEAD the conflation feeds the inheritance surface (probe P5c:
   * javac rejects the dotted spelling).
   */
  @Test
  void dottedParentSpellingNeverResolvesLiteralDollarParent()
      throws IOException {
    SourceMetadataScanner scanner = scanner("c2-literal",
        "a$b/Base.java", """
            package a$b;
            public class Base { }
            """,
        "demo/Usage.java", """
            package demo;
            public class Usage extends a.b.Base { }
            """);
    TypeReference usage = scanner.findTypeReference("demo.Usage");
    assertFalse(scanner.resolveParentTypes(usage).contains("a$b.Base"),
        "C2: the parent list must not contain a$b.Base — the dotted"
            + " spelling a.b.Base abstains (P5c: demo.a.b does not resolve)");
  }

  /** C2 control: the verbatim parent spelling resolves. */
  @Test
  void verbatimParentSpellingResolves() throws IOException {
    SourceMetadataScanner scanner = scanner("c2-verbatim",
        "a$b/Base.java", """
            package a$b;
            public class Base { }
            """,
        "demo/Usage.java", """
            package demo;
            public class Usage extends a$b.Base { }
            """);
    TypeReference usage = scanner.findTypeReference("demo.Usage");
    assertTrue(scanner.resolveParentTypes(usage).contains("a$b.Base"),
        "C2-control: the verbatim extends clause resolves the parent");
  }

  /** C2 nesting parity: the dotted parent spelling of a NESTED type resolves. */
  @Test
  void dottedParentSpellingOfNestedTypeResolves() throws IOException {
    SourceMetadataScanner scanner = scanner("c2-nesting",
        "demo/Outer.java", """
            package demo;
            public class Outer { public static class Inner { } }
            """,
        "demo/Child.java", """
            package demo;
            public class Child extends demo.Outer.Inner { }
            """);
    TypeReference child = scanner.findTypeReference("demo.Child");
    assertTrue(scanner.resolveParentTypes(child).contains("demo.Outer$Inner"),
        "C2-nesting: the dotted spelling of the nested parent still"
            + " resolves (the nesting $-join tolerance is javac-correct, P1)");
  }
}
