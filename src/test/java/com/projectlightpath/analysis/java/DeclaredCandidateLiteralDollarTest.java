package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.projectlightpath.analysis.java.SourceMetadataScannerState.SourceFile;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.TypeReference;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.TypeInfo;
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
    return scanner(id, 17, files);
  }

  private SourceMetadataScanner scanner(String id, int javaRelease, String... files)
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
        .javaRelease(javaRelease)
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

  /**
   * FIX_26 (the ensemble-union round's R7 — the DECLINE CORRECTION's
   * sibling-sweep gap, the bare {@code Proxy} on-demand admit): the
   * wildcard-dependent owner resolution in
   * {@code resolveOwnerType}'s on-demand tail (and the
   * {@code knownOwnerType} Proxy arm it falls through to) admits a
   * bare simple name through an on-demand import — but an
   * ESCAPE-SPELLED single-type import of the same simple name
   * ({@code import com.acme.\u0050roxy;}, decoding to Proxy, JLS 3.3
   * — the file is COMPILED_CLEAN) shadows the on-demand import (JLS
   * 6.4.1) and is invisible to every raw-view import scan, so the
   * admit minted {@code java.lang.reflect.Proxy} — a fabricated
   * DEFINITE owner (the primary bug class). Fail closed like the
   * DECLINE CORRECTION's five guarded sites: an escape-bearing
   * requesting file declines the on-dependent admit (over-decline
   * receipted, the S2a residual (a) class; proper closure is the
   * javac-first import-resolution consult).
   */
  @Test
  void escapeShadowedBareProxyOnDemandOwnerResolutionDeclines()
      throws IOException {
    SourceMetadataScanner scanner = scanner("r7-escaped-proxy-shadow",
        "com/acme/Proxy.java", """
            package com.acme;
            public class Proxy { }
            """,
        "demo/Usage.java", """
            package demo;
            import java.lang.reflect.*;
            import com.acme.\\u0050roxy;
            public class Usage {
              public void h(Proxy p) { }
            }
            """);
    SourceFile usage = fileNamed(scanner, "demo.Usage");
    JavacSourceSymbolIndex mirror = JavacSourceSymbolIndex.of(scanner.context)
        .orElseThrow();
    assertTrue(mirror.errorCodesFor(
            usage.path().toAbsolutePath().normalize()).isEmpty(),
        "mirror pin: the escaped import DECODES to the legal "
            + "import com.acme.Proxy (JLS 3.3) — the fabricated owner was "
            + "reachable on a CLEAN file; codes: "
            + mirror.errorCodesFor(usage.path().toAbsolutePath().normalize()));
    int siteOffset = usage.source().indexOf("Proxy p");
    assertEquals(Optional.empty(),
        scanner.resolveOwnerType("Proxy", usage, siteOffset),
        "an escape-bearing file's on-demand owner admit declines — the "
            + "escaped single-type import shadows the wildcard (JLS 6.4.1), "
            + "so java.lang.reflect.Proxy is never minted (pre-fix RED "
            + "receipt: Optional.of(java.lang.reflect.Proxy))");
  }

  /**
   * Control twin for the escape decline above: the escape-free bare
   * Proxy keeps its on-demand admit — a bare {@code Proxy} over
   * {@code import java.lang.reflect.*} resolves
   * {@code java.lang.reflect.Proxy}, so the decline is the escape
   * guard's, never a dead on-demand consult.
   */
  @Test
  void escapeFreeBareProxyOnDemandOwnerResolutionKeepsTheAdmit()
      throws IOException {
    SourceMetadataScanner controlScanner = scanner("r7-wildcard-proxy",
        "demo/Usage.java", """
            package demo;
            import java.lang.reflect.*;
            public class Usage {
              public void h(Proxy p) { }
            }
            """);
    SourceFile controlUsage = fileNamed(controlScanner, "demo.Usage");
    int siteOffset = controlUsage.source().indexOf("Proxy p");
    assertEquals(Optional.of("java.lang.reflect.Proxy"),
        controlScanner.resolveOwnerType("Proxy", controlUsage, siteOffset),
        "the escape-free twin resolves the bare Proxy through the "
            + "wildcard — the on-demand admit is alive; only "
            + "escape-bearing files decline");
  }

  /**
   * An escape-bearing file declines the on-demand type admit in
   * {@code resolveReferenceType}: an escape-spelled single-type
   * import of the same simple name shadows the wildcard supply (JLS
   * 6.4.1) and is invisible to the raw import scan, so admitting the
   * wildcard's candidate would fabricate the binding the escaped
   * import owns. The fixture compiles clean — the decline is the
   * escape guard's, never a scan failure's.
   */
  @Test
  void escapeShadowedOnDemandReferenceResolutionDeclines()
      throws IOException {
    SourceMetadataScanner scanner = scanner("r9-escaped-reference-proxy",
        "com/acme/Proxy.java", """
            package com.acme;
            public class Proxy { }
            """,
        "lib/Proxy.java", """
            package lib;
            public class Proxy { }
            """,
        "demo/Usage.java", """
            package demo;
            import lib.*;
            import com.acme.\\u0050roxy;
            public class Usage {
              public void h(Proxy p) { }
            }
            """);
    SourceFile usage = fileNamed(scanner, "demo.Usage");
    JavacSourceSymbolIndex mirror = JavacSourceSymbolIndex.of(scanner.context)
        .orElseThrow();
    assertTrue(mirror.errorCodesFor(
            usage.path().toAbsolutePath().normalize()).isEmpty(),
        "the escaped import DECODES to the legal import com.acme.Proxy "
            + "(JLS 3.3) — the fabricated binding was reachable on a CLEAN "
            + "file; codes: "
            + mirror.errorCodesFor(usage.path().toAbsolutePath().normalize()));
    assertEquals(Optional.empty(),
        scanner.resolveReferenceType("Proxy", usage),
        "an escape-bearing file's on-demand type admit declines — the "
            + "escaped single-type import shadows the wildcard (JLS 6.4.1), "
            + "so lib.Proxy is never minted (pre-fix behavior: "
            + "Optional.of(lib.Proxy))");
    // The escape-free twin keeps the on-demand admit — the decline is
    // the escape guard's, never a dead on-demand consult.
    SourceMetadataScanner controlScanner = scanner("r9-wildcard-proxy",
        "lib/Proxy.java", """
            package lib;
            public class Proxy { }
            """,
        "demo/Usage.java", """
            package demo;
            import lib.*;
            public class Usage {
              public void h(Proxy p) { }
            }
            """);
    SourceFile controlUsage = fileNamed(controlScanner, "demo.Usage");
    assertEquals(Optional.of("lib.Proxy"),
        controlScanner.resolveReferenceType("Proxy", controlUsage),
        "the escape-free twin resolves through the wildcard — the guard "
            + "declines only escape-bearing files");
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

  // ------------------------------------------------------------------
  // CR-2 (CodeRabbit round 2; PLAN-342 §9)
  // ------------------------------------------------------------------

  /**
   * CR2-P10 — the test-fixture drift guard: for the representative
   * source shapes, the unit tests' structural Rendering builder must
   * produce EXACTLY what production's rendering construction produces
   * (name and true join indexes), so fixture drift fails a cell
   * rather than surviving by inspection. The compact-file shape runs
   * at javaRelease(25) — the loader gate is a builder parameter
   * (TextLayer07: the implicit-class route requires release >= 25).
   */
  @Test
  void fixtureBuilderJoinsMatchProductionConstruction() throws IOException {
    SourceMetadataScanner scanner = scanner("cr2-p10", 25,
        "demo/Outer.java", """
            package demo;
            public class Outer { public static class Inner { } }
            """,
        "demo/a$b.java", """
            package demo;
            public class a$b { public static class c$d { } }
            """,
        "x/M.java", """
            package x;
            public class M { }
            """,
        "x/M$N.java", """
            package x;
            public class M$N { public static class Hi$lo { } }
            """,
        "Implicit.java", """
            class Helper { }
            void main() { }
            """);
    assertRenderingAndJoins(scanner, "demo.Outer", "demo/Outer.java",
        QualifiedDeclaredTypeCandidatesTest.Rendering.topLevel("demo", "Outer"), "Outer");
    assertRenderingAndJoins(scanner, "demo.Outer", "demo/Outer.java",
        QualifiedDeclaredTypeCandidatesTest.Rendering.nested("demo", "Outer", "Inner"),
        "Inner");
    assertRenderingAndJoins(scanner, "demo.a$b", "demo/a$b.java",
        QualifiedDeclaredTypeCandidatesTest.Rendering.topLevel("demo", "a$b"), "a$b");
    assertRenderingAndJoins(scanner, "demo.a$b", "demo/a$b.java",
        QualifiedDeclaredTypeCandidatesTest.Rendering.nested("demo", "a$b", "c$d"),
        "c$d");
    assertRenderingAndJoins(scanner, "x.M", "x/M.java",
        QualifiedDeclaredTypeCandidatesTest.Rendering.topLevel("x", "M"), "M");
    assertRenderingAndJoins(scanner, "x.M$N", "x/M$N.java",
        QualifiedDeclaredTypeCandidatesTest.Rendering.topLevel("x", "M$N"), "M$N");
    assertRenderingAndJoins(scanner, "x.M$N", "x/M$N.java",
        QualifiedDeclaredTypeCandidatesTest.Rendering.nested("x", "M$N", "Hi$lo"),
        "Hi$lo");
    // The implicit-class shape (P16): the rendering is built with the
    // root $, but the joins are EMPTY — the builder's one exception.
    assertRenderingAndJoins(scanner, "Implicit", "Implicit.java",
        QualifiedDeclaredTypeCandidatesTest.Rendering.implicitRoot("Implicit", "Helper"),
        "Helper");
  }

  private static void assertRenderingAndJoins(
      SourceMetadataScanner scanner,
      String fileTypeName,
      String displayPath,
      QualifiedDeclaredTypeCandidatesTest.Rendering expected,
      String declarationName) {
    SourceFile file = scanner.files().stream()
        .filter(candidate -> candidate.typeName().equals(fileTypeName))
        .filter(candidate -> candidate.displayPath().endsWith(displayPath))
        .findFirst()
        .orElseThrow(() -> new AssertionError(scanner.files().toString()));
    SourceMetadataScannerState.TypeInfo declaration =
        SourceMetadataScanner.typeDeclarations(file).stream()
            .filter(type -> type.name().equals(declarationName))
            .findFirst()
            .orElseThrow(() -> new AssertionError(
                SourceMetadataScanner.typeDeclarations(file).toString()));
    assertEquals(expected.name(),
        SourceMetadataScanner.typeContaining(file, declaration.start()),
        "CR2-P10: production renders " + expected.name());
    assertEquals(expected.joins(),
        SourceMetadataScanner.typeContainingJoins(file, declaration.start()),
        "CR2-P10: production's true join indexes for " + expected.name()
            + " equal the fixture builder's");
  }

  /**
   * CR2-P11 — the 4994033401 consequence chain, asserting the REFUTED
   * direction's behavior is deliberate (P16) and not a consumer-path
   * regression: a compact source file's implicit class name is not
   * source-referenceable, so the dotted spelling `Implicit.Helper`
   * abstains at the owner-resolution surface (empty candidates; the
   * resolveOwnerType fallthrough through on-demand imports and
   * knownOwnerType stays empty).
   */
  @Test
  void compactFileDottedMemberSpellingAbstainsAtOwnerResolution()
      throws IOException {
    SourceMetadataScanner scanner = scanner("cr2-p11", 25,
        "Implicit.java", """
            class Helper { }
            void main() { Implicit.Helper helper = null; }
            """);
    SourceFile implicit = fileNamed(scanner, "Implicit");
    int siteOffset = implicit.source().indexOf("Implicit.Helper");
    assertEquals(List.of(),
        scanner.declaredOwnerCandidates("Implicit.Helper", implicit, siteOffset),
        "CR2-P11: the declared owner candidates for Implicit.Helper are"
            + " EMPTY — the implicit class's name is not source-referenceable"
            + " (P16), so the abstention is javac-correct, not a regression");
    assertEquals(Optional.empty(),
        scanner.resolveOwnerType("Implicit.Helper", implicit, siteOffset),
        "CR2-P11: resolveOwnerType abstains through the on-demand/knownOwner"
            + " fallthrough — the pre-fix match was the conflation (P16)");
  }
}
