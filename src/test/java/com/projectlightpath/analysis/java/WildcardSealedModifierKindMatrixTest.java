package com.projectlightpath.analysis.java;

import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.write;

import java.io.IOException;
import java.nio.file.Path;
import java.util.HashSet;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The S2a (#428) kind-matrix predicate cells (thread 5052243161):
 * the sealed-hierarchy modifier requirement is DECLARATION-KIND-
 * AWARE — an interface subinterface of a sealed interface requires
 * sealed or non-sealed (a {@code final interface} is
 * javac-illegal), while the CLASS kind keeps {@code final} and the
 * RECORD kind carries implicit final. Pinned at the predicate level
 * ({@code hierarchyEdgesValid} over the resolved prefix); the
 * fixtures are the frozen dba26e72 cells' verbatim bodies. RED
 * discipline: the head's compile stub admits unconditionally, so
 * the abstain cell FAILS at RED and the two controls PASS.
 *
 * <p>COVERAGE RESIDUAL (round-3 union): the cells pin the FACTS arm
 * (the index owns these clean fixtures, so ModifiersTree flags
 * decide); the textual-fallback regex arm of the matrix — the
 * {@code (final|sealed|non-sealed)} vs {@code (sealed|non-sealed)}
 * kind-split pattern — is unreachable in this harness (forcing
 * prefixFacts == null requires a file the index declines to parse;
 * the malformed-header cells in the rung file pin the parse-error
 * retain instead). The textual arm rides the #383 facts-first
 * migration's cells.
 *
 * <p>Every cell is deterministic and fires under any user.
 */
final class WildcardSealedModifierKindMatrixTest {

  @TempDir
  Path temp;

  private Path root(String name) {
    return temp.resolve(name + "/src/main/java");
  }

  /** The scanner over one fixture root (the seam builder chain). */
  private SourceMetadataScanner scanner(String id, Path sourceRoot) {
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id(id + "-predicate")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("wildcard-428-predicate")
        .javaRelease(21)
        .repositoryRoot(temp)
        .applicationClasses(
            temp.resolve(id + "/absent-classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot,
            AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-rest-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"));
    return new SourceMetadataScanner(builder.build());
  }

  /**
   * The prefix-level hierarchy admission: the ONE predicate over the
   * prefix's every extends/implements edge.
   */
  private boolean hierarchyAdmits(String id, Path sourceRoot,
      String prefixDotted) {
    SourceMetadataScanner scan = scanner(id, sourceRoot);
    WildcardBindingUniverse.ResolvedType prefix =
        WildcardBindingUniverse.resolveDotted(scan, prefixDotted);
    Assertions.assertNotNull(prefix,
        "the fixture's prefix must resolve uniquely: " + prefixDotted);
    return WildcardBindingSuppliers.hierarchyEdgesValid(scan, prefix,
        new HashSet<>());
  }

  /**
   * Decision: the {@code final interface} subinterface RETAINS —
   * assertFalse on hierarchyEdgesValid.
   *
   * <p>Q17ca / thread 5052243161 (RED): a `final interface` direct
   * subinterface of a sealed interface is javac-illegal ("illegal
   * combination of modifiers: interface and final" — probed); the
   * sealed-hierarchy modifier gate must be declaration-kind-aware:
   * an interface requires sealed or non-sealed; final stays valid
   * for classes.
   */
  @Test
  void finalInterfaceSubinterfaceAbstains() throws IOException {
    Path root = root("q17ca-final-interface");
    write(root, "p/I.java",
        "package p;\n"
            + "public sealed interface I permits Child {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "public final interface Child extends I {\n"
            + "  class Head {\n"
            + "    public static class Tail {\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import p.Child.*;\n"
            + "public class Usage extends Head.Tail {\n"
            + "}\n");
    Assertions.assertFalse(
        hierarchyAdmits("q17ca-final-interface", root, "p.Child"),
        "a final interface direct subinterface of a sealed"
            + " interface is javac-illegal — the kind-aware modifier"
            + " gate retains the edge, never an admit over the"
            + " illegal hierarchy");
  }

  /**
   * Decision: the legal `final class` subtype of a sealed interface
   * ADMITS — assertTrue on hierarchyEdgesValid (the kind-matrix
   * control).
   *
   * <p>Q17ca-b (control, the range-ensemble fold): a legal `final
   * class` subtype of a sealed interface keeps its admission — the
   * interface-kind narrowing must never reject the CLASS kind's
   * required modifier (a wrong all-kind exclusion would retain this
   * legal shape).
   */
  @Test
  void finalClassSubinterfaceControlResolves() throws IOException {
    Path root = root("q17ca-final-class-control");
    write(root, "p/I.java",
        "package p;\n"
            + "public sealed interface I permits Child {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "public final class Child implements I {\n"
            + "  public static class Head {\n"
            + "    public static class Tail {\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import p.Child.*;\n"
            + "public class Usage extends Head.Tail {\n"
            + "}\n");
    Assertions.assertTrue(
        hierarchyAdmits("q17ca-final-class-control", root, "p.Child"),
        "the final CLASS kind keeps its required modifier — the"
            + " narrowing is interface-scoped, never all-kind");
  }

  /**
   * Decision: a NON-SEALED INTERFACE direct subinterface of a sealed
   * interface ADMITS — assertTrue on hierarchyEdgesValid (the
   * interface-kind ADMIT arm of the matrix; a wrong all-kind or
   * sign-flipped narrowing would retain this legal shape).
   */
  @Test
  void nonSealedInterfaceSubinterfaceControlResolves()
      throws IOException {
    Path root = root("q17ca-nonsealed-interface-control");
    write(root, "p/I.java",
        "package p;\n"
            + "public sealed interface I permits Child {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "public non-sealed interface Child extends I {\n"
            + "}\n");
    Assertions.assertTrue(
        hierarchyAdmits("q17ca-nonsealed-interface-control", root,
            "p.Child"),
        "the non-sealed INTERFACE kind admits — the interface arm"
            + " accepts sealed or non-sealed, never an all-kind"
            + " reject");
  }

  /**
   * Decision: an ENUM prefix implementing an admitting sealed
   * interface ADMITS — assertTrue on hierarchyEdgesValid (the
   * enum-kind implicit-final arm; a wrong record-only narrowing
   * would retain this legal shape).
   */
  @Test
  void enumPrefixImplementsSealedResolves() throws IOException {
    Path root = root("q17ca-enum-prefix");
    write(root, "p/I.java",
        "package p;\n"
            + "public sealed interface I permits Kind {\n"
            + "}\n");
    write(root, "p/Kind.java",
        "package p;\n"
            + "public enum Kind implements I {\n"
            + "  ONE, TWO\n"
            + "}\n");
    Assertions.assertTrue(
        hierarchyAdmits("q17ca-enum-prefix", root, "p.Kind"),
        "the ENUM kind's implicit final admits — the implicit-final"
            + " arm covers record AND enum, never record alone");
  }

  /**
   * Decision: a RECORD prefix implementing an admitting sealed
   * interface ADMITS — assertTrue on hierarchyEdgesValid (the
   * kind-matrix completion).
   *
   * <p>Q17ca-c (the range-ensemble kind-matrix completion): a RECORD
   * prefix implementing a sealed interface — implicitly final (the
   * R351-3 receipts; javac-probed: plain and explicit-final records
   * are legal subtypes) — the matrix returns TRUE for the record
   * kind instead of requiring an explicit modifier on the class
   * arm.
   */
  @Test
  void recordPrefixImplementsSealedResolves() throws IOException {
    Path root = root("q17ca-record-prefix");
    write(root, "p/I.java",
        "package p;\n"
            + "public sealed interface I permits Rec {\n"
            + "}\n");
    write(root, "p/Rec.java",
        "package p;\n"
            + "public record Rec() implements I {\n"
            + "  public static class Head {\n"
            + "    public static class Tail {\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import p.Rec.*;\n"
            + "public class Usage extends Head.Tail {\n"
            + "}\n");
    Assertions.assertTrue(
        hierarchyAdmits("q17ca-record-prefix", root, "p.Rec"),
        "the record kind carries implicit final — the modifier"
            + " requirement is satisfied without an explicit flag");
  }
}
