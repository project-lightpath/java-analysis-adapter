package com.projectlightpath.analysis.java;

import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.write;

import java.io.IOException;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The S2a  predicate-level sealed-hierarchy admission cells: the
 * the plan B' conversion of the frozen rung cells — every frozen
 * fixture is kept verbatim (a receipt), the seam verdict assertion
 * becomes the direct predicate call ({@code hierarchyEdgesValid},
 * {@code inheritedEdgeGatesValid}, {@code supplierEdgeValid},
 * {@code sealedSuperinterfaceAdmits}), and the frozen UNPROVABLE
 * verdicts become {@code assertFalse} (retain) while the frozen
 * PROVEN_CANONICAL/SHADOWED controls become {@code assertTrue}
 * (admit). RED discipline: the head's compile stubs admit
 * unconditionally, so every retain cell FAILS at RED and every
 * control PASSES; 01's transplanted bodies flip the retain
 * cells. The rung-level reason-string and exemption-guard halves
 * are
 * here.
 *
 * <p>Every cell is deterministic and fires under any user.
 */
final class WildcardOnDemandSupplierRungTest {

  @TempDir
  Path temp;

  /** The standard wildcard-route fixture body with custom imports. */
  private String usage(String imports) {
    return "package demo;\n"
        + imports
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET"
        + " public String h(String r) { return r; }\n"
        + "}\n";
  }

  private Path root(String name) {
    return temp.resolve(name + "/src/main/java");
  }

  /** The declaration start of the named top-level type in a file. */
  private static int declarationStartOf(
      SourceMetadataScannerState.SourceFile file, String typeName) {
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(file)) {
      if (typeName.equals(type.name())) {
        return type.start();
      }
    }
    return -1;
  }

  // ------------------------------------------------------------------
  // The predicate harness (the frozen seam's scanner, minus the
  // adjudicate call; fixtureId wildcard-428-predicate). The helpers
  // pass a LIVE fresh HashSet as inProgress — the threaded-set shape
  // the ladder's mid-walk consults use; production ENTRY gates pass
  // null (Universe's null-guard mints a per-consult set — the R1-6
  // receipt). Both entry shapes exist in production; the cells pin
  // the threaded one, and the recursion guard handles both.
  // ------------------------------------------------------------------

  /** The scanner over one fixture root (the seam builder chain). */
  private SourceMetadataScanner scanner(String id, Path sourceRoot) {
    return new SourceMetadataScanner(predicateBuilder(id)
        .sourceRoot("src/main/java", sourceRoot,
            AnalysisContext.Scope.PRODUCTION, true).build());
  }

  /**
   * The shared predicate-harness builder (the CR2 refactor fold: the
   * two-root variant is the same 13-line chain plus a second declared
   * root — one builder, both scanners).
   */
  private AnalysisContext.Builder predicateBuilder(String id) {
    return AnalysisContext.builder()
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
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-rest-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"));
  }

  /**
   * The prefix-level hierarchy admission: the ONE predicate over the
   * prefix's every extends/implements edge (kind pairing, final,
   * accessibility, sealed-permits, the modifier matrix, the
   * composition arms).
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
   * The shared immediate-edge gates over one resolved superclass:
   * accessibility (against the PREFIX's package), final, the
   * symmetric kind pairing, and the cyclic/sealed consults.
   */
  private boolean inheritedGatesAdmit(String id, Path sourceRoot,
      String prefixDotted, String superDotted) {
    SourceMetadataScanner scan = scanner(id, sourceRoot);
    WildcardBindingUniverse.ResolvedType prefix =
        WildcardBindingUniverse.resolveDotted(scan, prefixDotted);
    WildcardBindingUniverse.ResolvedType supertype =
        WildcardBindingUniverse.resolveDotted(scan, superDotted);
    Assertions.assertNotNull(prefix,
        "the fixture's prefix must resolve uniquely: " + prefixDotted);
    Assertions.assertNotNull(supertype,
        "the fixture's superclass must resolve uniquely: " + superDotted);
    return WildcardBindingSuppliers.inheritedEdgeGatesValid(scan,
        prefix, supertype, new HashSet<>());
  }

  /**
   * The supplier-lane sealed edge: the prefix's resolved SUPERCLASS
   * edge admission (the direct cyclic pair and the sealed-permits
   * admission incl. the R17-4 modifier rule). The superclass is
   * resolved from the PREFIX's own context (the production consult's
   * resolution), never by global lookup.
   */
  private boolean supplierEdgeAdmits(String id, Path sourceRoot,
      String prefixDotted, String superSimpleName) {
    SourceMetadataScanner scan = scanner(id, sourceRoot);
    WildcardBindingUniverse.ResolvedType prefix =
        WildcardBindingUniverse.resolveDotted(scan, prefixDotted);
    Assertions.assertNotNull(prefix,
        "the fixture's prefix must resolve uniquely: " + prefixDotted);
    WildcardBindingUniverse.TypeResolution resolution =
        WildcardBindingUniverse.fullUniverseTypeFile(scan,
            prefix.file(), prefix.declaredName(), superSimpleName,
            new HashSet<>());
    Assertions.assertFalse(resolution.abstain(),
        "the fixture's superclass must not abstain: " + superSimpleName);
    Assertions.assertNotNull(resolution.resolved(),
        "the fixture's superclass must resolve: " + superSimpleName);
    return WildcardBindingUniverse.supplierEdgeValid(scan, prefix,
        resolution.resolved(), new HashSet<>());
  }

  /**
   * The implements-lane sealed-superinterface admission over one
   * explicitly supplied implements list (the fixture's clause names;
   * {@code implementsNames} is S2a machinery the cells do not
   * reference — the cell hands the names the production read
   * produces).
   */
  private boolean sealedSuperinterfaceAdmits(String id, Path sourceRoot,
      String prefixDotted, List<String> implementsNames) {
    SourceMetadataScanner scan = scanner(id, sourceRoot);
    WildcardBindingUniverse.ResolvedType prefix =
        WildcardBindingUniverse.resolveDotted(scan, prefixDotted);
    Assertions.assertNotNull(prefix,
        "the fixture's prefix must resolve uniquely: " + prefixDotted);
    return WildcardBindingUniverse.sealedSuperinterfaceAdmits(scan,
        prefix, implementsNames, new HashSet<>(), false,
        new HashSet<>(),
        WildcardBindingUniverse.preparedHeaderOf(prefix));
  }

  // ------------------------------------------------------------------
  // The :1293-:1485 edge-gate family (inheritedEdgeGatesValid).
  // ------------------------------------------------------------------

  /**
   * Decision: the final-superclass edge RETAINS — assertFalse on
   * inheritedEdgeGatesValid.
   *
   * <p>Q14/R14-1 (RED): the FINAL imported superclass — a public
   * p.Holder extending the final other.Base is a compile error at
   * every extends site; the shared immediate-edge gates must reject
   * the error-typed hierarchy, never a PROVEN over it.
   */
  @Test
  void finalSuperclassSupplierReasons() throws IOException {
    Path root = root("q14-final-superclass");
    write(root, "other/Base.java",
        "package other;\n"
            + "public final class Base {\n"
            + "}\n");
    write(root, "p/Holder.java",
        "package p;\n"
            + "import other.Base;\n"
            + "public class Holder extends Base {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import p.Holder.*;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    Assertions.assertFalse(
        inheritedGatesAdmit("q14-final-superclass", root, "p.Holder",
            "other.Base"),
        "the final-superclass hierarchy is error-typed — the shared"
            + " edge gates reject it, never a PROVEN over the"
            + " illegal hierarchy");
  }

  /**
   * Decision: the inaccessible-superclass edge RETAINS — assertFalse
   * on inheritedEdgeGatesValid.
   *
   * <p>Q15-cr15a (RED): the INACCESSIBLE imported superclass — a
   * public p2.Child extending the PACKAGE-PRIVATE p3.Base is a
   * compile error at the extends site ("Base is not public in p3");
   * the gate (wired against the PREFIX's package) rejects the
   * error-typed hierarchy.
   */
  @Test
  void inaccessibleSuperclassSupplierReasons() throws IOException {
    Path root = root("q15-inaccessible-superclass");
    write(root, "p3/Base.java",
        "package p3;\n"
            + "class Base {\n"
            + "}\n");
    write(root, "p2/Child.java",
        "package p2;\n"
            + "import p3.Base;\n"
            + "public class Child extends Base {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import p2.Child.*;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    Assertions.assertFalse(
        inheritedGatesAdmit("q15-inaccessible-superclass", root,
            "p2.Child", "p3.Base"),
        "the inaccessible superclass errors the prefix's CU — the"
            + " shared edge gates reject it, never a PROVEN over the"
            + " error-typed hierarchy");
  }

  /**
   * Decision: the legal same-package superclass ADMITS — assertTrue
   * on inheritedEdgeGatesValid (the load-bearing predicate
   * conversion: the stub fails rung-7's verdict level).
   *
   * <p>Q15-cr15b (control): the LEGAL same-package superclass — a
   * public p2.Child extending its OWN package-private p2.Base,
   * imported cross-package by demo — legal Java (the same-package
   * access at the extends site); the prefix-package gate must NOT
   * fire.
   */
  @Test
  void samePackageSuperclassStaysClear() throws IOException {
    Path root = root("q15-same-package-superclass");
    write(root, "p2/Base.java",
        "package p2;\n"
            + "class Base {\n"
            + "}\n");
    write(root, "p2/Child.java",
        "package p2;\n"
            + "public class Child extends Base {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import p2.Child.*;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    Assertions.assertTrue(
        inheritedGatesAdmit("q15-same-package-superclass", root,
            "p2.Child", "p2.Base"),
        "the same-package superclass is LEGAL at the extends site —"
            + " the prefix-package gate never fires over it (the"
            + " amendment-1 discipline)");
  }

  /**
   * Decision: the interface extends-target edge RETAINS —
   * assertFalse on inheritedEdgeGatesValid.
   *
   * <p>Q15-cr15c (RED): the interface EXTENDS target — `public class
   * p.Child extends p.Face` with Face an INTERFACE is a compile
   * error ("no interface expected here"); the symmetric kind gate
   * rejects the error-typed hierarchy.
   */
  @Test
  void interfaceSuperclassTargetSupplierReasons() throws IOException {
    Path root = root("q15-interface-target");
    write(root, "p/Face.java",
        "package p;\n"
            + "public interface Face {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "public class Child extends p.Face {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import p.Child.*;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    Assertions.assertFalse(
        inheritedGatesAdmit("q15-interface-target", root, "p.Child",
            "p.Face"),
        "the interface extends target errors the CU — the symmetric"
            + " kind gate rejects it, never a definite over the"
            + " invalid hierarchy");
  }

  // ------------------------------------------------------------------
  // The :1894-:2019 direct-member family (hierarchyEdgesValid —
  // the shared immediate-edge validator ahead of the clear).
  // ------------------------------------------------------------------

  /**
   * Decision: the direct-member path's final-superclass edge
   * RETAINS — assertFalse on hierarchyEdgesValid.
   *
   * <p>Q17a (RED): the DIRECT-MEMBER branch must not clear the
   * supplier BEFORE the superclass-edge validation — a public
   * p.Child extending a FINAL other.Base while declaring a PRIVATE
   * Path member would clear via importability alone (a private
   * member supplies nothing cross-package), and the consult would
   * PROVEN over the error-typed hierarchy. The shared
   * immediate-edge validator runs BEFORE the direct-member clear:
   * the final-superclass edge is invalid, the supplier retains, and
   * the row abstains.
   */
  @Test
  void directMemberClearOverFinalSuperclassRetains() throws IOException {
    Path root = root("q17-direct-member-final");
    write(root, "other/Base.java",
        "package other;\n"
            + "public final class Base {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "import other.Base;\n"
            + "public class Child extends Base {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertFalse(
        hierarchyAdmits("q17-direct-member-final", root, "p.Child"),
        "R17-2: the direct-member clear never runs over an invalid"
            + " superclass edge — the final-superclass supplier"
            + " retains, never a PROVEN over the error-typed"
            + " hierarchy");
  }

  /**
   * Decision: over a VALID edge the private member still hides —
   * assertTrue on hierarchyEdgesValid (load-bearing conversion).
   *
   * <p>Q17b (control): the same shape with Base NOT final — the edge
   * is valid, the private member legitimately hides, and the clear
   * keeps the PROVEN_CANONICAL.
   */
  @Test
  void directMemberClearOverValidEdgeKeepsPrivateHiding()
      throws IOException {
    Path root = root("q17-direct-member-valid");
    write(root, "other/Base.java",
        "package other;\n"
            + "public class Base {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "import other.Base;\n"
            + "public class Child extends Base {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertTrue(
        hierarchyAdmits("q17-direct-member-valid", root, "p.Child"),
        "R17-2 control: over a VALID edge the private member still"
            + " clears the supplier — private-member hiding is"
            + " preserved");
  }

  /**
   * Decision: a BINARY (source-unresolvable) superclass is EXEMPT —
   * assertTrue on hierarchyEdgesValid.
   *
   * <p>Q17c (control): a BINARY superclass — p.Child extends
   * java.lang.Thread (not on any probe medium) with a direct private
   * Path member. The validator EXEMPTS source-unresolvable
   * superclasses: the clear keeps its verdict, no mass abstention
   * over the common legal shape.
   */
  @Test
  void directMemberClearOverBinarySuperclassStaysClear()
      throws IOException {
    Path root = root("q17-binary-superclass");
    write(root, "p/Child.java",
        "package p;\n"
            + "public class Child extends Thread {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertTrue(
        hierarchyAdmits("q17-binary-superclass", root, "p.Child"),
        "R17-2/A6 control: a binary (source-unresolvable) superclass"
            + " is EXEMPT from the new gates — no mass abstention"
            + " over extends Thread");
  }

  /**
   * Decision: the CYCLIC hierarchy RETAINS — assertFalse on
   * hierarchyEdgesValid.
   *
   * <p>Q17d (RED, the A3(iii) cycle pinning cell): the validator runs
   * superclass resolution on the DIRECT-MEMBER path where it never
   * did — a CYCLIC hierarchy (Child extends Cycle, Cycle extends
   * Child) behind a direct private member must abstain through the
   * null-normalized inProgress discipline, never PROVEN over the
   * cyclic CU.
   */
  @Test
  void directMemberClearOverCyclicHierarchyRetains() throws IOException {
    Path root = root("q17-direct-member-cyclic");
    write(root, "p/Child.java",
        "package p;\n"
            + "public class Child extends Cycle {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "class Cycle extends Child {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertFalse(
        hierarchyAdmits("q17-direct-member-cyclic", root, "p.Child"),
        "R17-2/A3(iii): the newly-earlier superclass resolution on"
            + " the direct-member path abstains on the cyclic"
            + " hierarchy — never a PROVEN over it");
  }

  // ------------------------------------------------------------------
  // The :2022-:3280 sealed family.
  // ------------------------------------------------------------------

  /**
   * Decision: the UNPERMITTED sealed-superclass edge RETAINS —
   * assertFalse on supplierEdgeValid.
   *
   * <p>Q17e (RED): the SEALED-PERMITS gate — a public sealed
   * other.Base permitting ONLY Allowed, with public final p.Child
   * extending Base uninvited: javac rejects the edge ("Child is not
   * a permitted subclass"); a member-free-superclass clear would
   * PROVEN over the illegal hierarchy. The validator reuses the
   * edge-lane permits predicate and retains.
   */
  @Test
  void unpermittedSealedSuperclassRetainsSupplier() throws IOException {
    Path root = root("q17-sealed-unpermitted");
    write(root, "other/Base.java",
        "package other;\n"
            + "public sealed class Base permits Allowed {\n"
            + "}\n");
    write(root, "other/Allowed.java",
        "package other;\n"
            + "public final class Allowed extends Base {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "import other.Base;\n"
            + "public final class Child extends Base {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertFalse(
        supplierEdgeAdmits("q17-sealed-unpermitted", root, "p.Child",
            "Base"),
        "R17-3: the unpermitted sealed-superclass edge is"
            + " error-typed — the supplier retains, never a PROVEN"
            + " over the illegal hierarchy");
  }

  /**
   * Decision: the PERMITTED, final, member-free subclass ADMITS —
   * assertTrue on supplierEdgeValid.
   *
   * <p>Q17f (control): sealed Base permits Child; the clear result is
   * preserved.
   */
  @Test
  void permittedFinalMemberFreeSubclassStaysClear() throws IOException {
    Path root = root("q17-sealed-permitted");
    write(root, "other/Base.java",
        "package other;\n"
            + "public sealed class Base permits Child {\n"
            + "}\n");
    write(root, "other/Child.java",
        "package other;\n"
            + "public final class Child extends Base {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import other.Child.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertTrue(
        supplierEdgeAdmits("q17-sealed-permitted", root, "other.Child",
            "Base"),
        "R17-3 control: a permitted, final, member-free subclass"
            + " keeps its clear result — the permits gate never"
            + " over-declines legal shapes");
  }

  /**
   * Decision: the NON-SEALED modifier on a PERMITTED subclass
   * ADMITS — assertTrue on supplierEdgeValid.
   *
   * <p>Q17g (control): the NON-SEALED modifier on a PERMITTED
   * subclass of a sealed base — legal Java (JLS 8.1.1.2); the
   * modifier check passes and the clear keeps its verdict.
   */
  @Test
  void nonSealedPermittedSubclassStaysClear() throws IOException {
    Path root = root("q17-non-sealed-permitted");
    write(root, "other/Base.java",
        "package other;\n"
            + "public sealed class Base permits Child {\n"
            + "}\n");
    write(root, "other/Child.java",
        "package other;\n"
            + "public non-sealed class Child extends Base {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import other.Child.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertTrue(
        supplierEdgeAdmits("q17-non-sealed-permitted", root,
            "other.Child", "Base"),
        "R17-3 control: a permitted non-sealed subclass is legal —"
            + " the modifier check passes, the clear keeps its"
            + " verdict");
  }

  /**
   * Decision: the member-carrying permitted non-sealed subclass's
   * sealed SUPERCLASS edge ADMITS — assertTrue on supplierEdgeValid
   * (the S2a half of the MIXED cell; the single-static bind
   * assertion is
   * hunk is S2b-3).
   *
   * <p>Q17bm (RED, the area-review F1 — the member-carrying twin of
   * Q17g, single-static lane): a NON-SEALED permitted subclass of a
   * sealed base with a minted member — legal Java. The predicate's
   * implements precompute re-applied the R17-4 fallback (the
   * modifier rule) without the "no sealed supertype at all"
   * precondition and left the kind UNKNOWN. The sealed SUPERCLASS
   * provides the sealed direct supertype; the fallback must not
   * re-apply.
   */
  @Test
  void memberCarryingNonSealedPermittedSubclassClears()
      throws IOException {
    Path root = root("q17bm-member-non-sealed-permitted");
    write(root, "other/Base.java",
        "package other;\n"
            + "public sealed class Base permits Child {\n"
            + "}\n");
    write(root, "other/Child.java",
        "package other;\n"
            + "public non-sealed class Child extends Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "import static other.Child.Path;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    Assertions.assertTrue(
        supplierEdgeAdmits("q17bm-member-non-sealed-permitted", root,
            "other.Child", "Base"),
        "a member-carrying permitted non-sealed subclass is legal"
            + " — the sealed SUPERCLASS provides the sealed direct"
            + " supertype; the R17-4 fallback must not re-apply");
  }

  /**
   * Decision: the ordinary superinterface beside the sealed
   * superclass does not disturb the ADMITTING superclass edge —
   * assertTrue on supplierEdgeValid (the S2a half of the MIXED
   * cell; the bind assertion is.
   *
   * <p>Q17bn (RED, F1's second shape): the same member-carrying
   * non-sealed permitted subclass with an ORDINARY superinterface
   * beside the sealed superclass — legal Java; the fallback fired
   * on the ordinary-only implements list and left the kind
   * UNKNOWN.
   */
  @Test
  void memberCarryingNonSealedWithOrdinaryImplementsClears()
      throws IOException {
    Path root = root("q17bn-member-ordinary-implements");
    write(root, "other/Base.java",
        "package other;\n"
            + "public sealed class Base permits Child {\n"
            + "}\n");
    write(root, "other/Ordinary.java",
        "package other;\n"
            + "public interface Ordinary {\n"
            + "}\n");
    write(root, "other/Child.java",
        "package other;\n"
            + "public non-sealed class Child extends Base"
            + " implements Ordinary {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "import static other.Child.Path;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    Assertions.assertTrue(
        supplierEdgeAdmits("q17bn-member-ordinary-implements", root,
            "other.Child", "Base"),
        "an ordinary superinterface beside the sealed superclass"
            + " is legal — the modifier rule rides the SUPERCLASS"
            + " admission, never the implements fallback");
  }

  /**
   * Decision: the same-CU omitted-permits subclass ADMITS —
   * assertTrue on supplierEdgeValid (the D02 control: the plain
   * sibling is absent here).
   *
   * <p>Q17h (control, JLS 8.1.6 same-CU admission): a sealed Base
   * OMITTING the permits clause with the subclass in the SAME
   * compilation unit — the subclass is inferred-permitted; the
   * validator admits the edge and the clear keeps its verdict.
   */
  @Test
  void sameCompilationUnitOmittedPermitsStaysClear() throws IOException {
    Path root = root("q17-same-cu-permits");
    write(root, "p/Child.java",
        "package p;\n"
            + "sealed class Base {\n"
            + "}\n"
            + "public final class Child extends Base {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertTrue(
        supplierEdgeAdmits("q17-same-cu-permits", root, "p.Child",
            "Base"),
        "R17-3 control: the same-CU omitted-permits admission (JLS"
            + " 8.1.6) keeps the clear result");
  }

  /**
   * Decision: the permits-on-non-sealed superclass edge RETAINS —
   * assertFalse on supplierEdgeValid.
   *
   * <p>Q17i (RED): a permits clause on a NON-sealed superclass is
   * error-typed ("invalid permits clause") — Child's edge into it is
   * invalid, the supplier retains. A member-free Base clear would
   * PROVEN over the illegal hierarchy.
   */
  @Test
  void permitsOnNonSealedSuperclassRetainsSupplier() throws IOException {
    Path root = root("q17-permits-non-sealed");
    write(root, "other/Base.java",
        "package other;\n"
            + "public class Base permits Child {\n"
            + "}\n");
    write(root, "other/Child.java",
        "package other;\n"
            + "public final class Child extends Base {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import other.Child.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertFalse(
        supplierEdgeAdmits("q17-permits-non-sealed", root,
            "other.Child", "Base"),
        "R17-3 (the r16-3 receipt): a permits clause on a non-sealed"
            + " superclass errors the edge — the supplier retains,"
            + " never a PROVEN over the illegal hierarchy");
  }

  /**
   * Decision: non-sealed over an ORDINARY supertype RETAINS —
   * assertFalse on hierarchyEdgesValid (the S2a half of the MIXED
   * cell; the type-lane reason-string assertion lands with S2b-1's
   * seam cells, F2).
   *
   * <p>Q17j (RED, the type-on-demand lane): a `non-sealed` class
   * whose direct supertype is ORDINARY — invalid Java ("non-sealed
   * modifier not allowed here"); the modifier check fails closed
   * and the supplier retains across all four caller lanes.
   */
  @Test
  void nonSealedOverOrdinarySupertypeRetainsTypeLane()
      throws IOException {
    Path root = root("q17-non-sealed-ordinary-type");
    write(root, "p/Base.java",
        "package p;\n"
            + "public class Base {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "public non-sealed class Child extends Base {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertFalse(
        hierarchyAdmits("q17-non-sealed-ordinary-type", root,
            "p.Child"),
        "R17-4 (type lane): non-sealed over an ordinary supertype"
            + " is error-typed — the supplier retains, never a"
            + " PROVEN over the illegal hierarchy");
  }

  /**
   * Decision: the static-lane twin RETAINS identically —
   * assertFalse on hierarchyEdgesValid (the reason-string
   * assertion is S2b-1's, F2).
   *
   * <p>Q17k (RED, the static lane): the same invalid `non-sealed`
   * Child consulted through `import static p.Child.*` — the
   * static-on-demand reason lane records the retained supplier
   * too.
   */
  @Test
  void nonSealedOverOrdinarySupertypeRetainsStaticLane()
      throws IOException {
    Path root = root("q17-non-sealed-ordinary-static");
    write(root, "p/Base.java",
        "package p;\n"
            + "public class Base {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "public non-sealed class Child extends Base {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertFalse(
        hierarchyAdmits("q17-non-sealed-ordinary-static", root,
            "p.Child"),
        "R17-4 (static lane): non-sealed over an ordinary supertype"
            + " is error-typed — the static supplier retains, never"
            + " a PROVEN over the illegal hierarchy");
  }

  /**
   * Decision: a plain Child-extends-Base declaration ADMITS —
   * assertTrue on hierarchyEdgesValid.
   *
   * <p>Q17l (control): no modifiers, ordinary base: the modifier
   * check no-ops and the verdict is unchanged.
   */
  @Test
  void plainChildExtendsBaseStaysClear() throws IOException {
    Path root = root("q17-plain-extends");
    write(root, "p/Base.java",
        "package p;\n"
            + "public class Base {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "public class Child extends Base {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertTrue(
        hierarchyAdmits("q17-plain-extends", root, "p.Child"),
        "R17-4 control: a plain Child extends Base keeps its clear"
            + " result — the modifier check never fires over it");
  }

  /**
   * Decision: `non-sealed` with NO extends clause RETAINS —
   * assertFalse on hierarchyEdgesValid.
   *
   * <p>Q17m (RED, the no-extends shape): `non-sealed` with NO
   * extends clause at all — the `extendsIndex < 0` clear bypasses
   * every gate; the modifier check must run even without an edge
   * and fail closed.
   */
  @Test
  void nonSealedWithoutExtendsClauseFailsClosed() throws IOException {
    Path root = root("q17-non-sealed-no-extends");
    write(root, "p/Child.java",
        "package p;\n"
            + "public non-sealed class Child {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertFalse(
        hierarchyAdmits("q17-non-sealed-no-extends", root, "p.Child"),
        "R17-4/A3(ii): non-sealed with no extends clause is"
            + " error-typed — the modifier check fails closed even"
            + " past the extendsIndex < 0 clear");
  }

  /**
   * Decision: the cross-package namesake permits entry does NOT
   * admit — assertFalse on supplierEdgeValid.
   *
   * <p>Q17n (pin, the fresh-eyes cross-package namesake finding): a
   * sealed other.Base whose permits clause lists the SIMPLE name
   * {@code Child} (denoting other.Child in Base's CU), while a
   * DIFFERENT p.Child in another package extends Base — javac
   * rejects p.Child ("not a permitted subtype"). The simple entry
   * can never denote a CROSS-PACKAGE subclass, so the tightened
   * cross-file match retains — never a PROVEN over the unpermitted
   * edge. The fixture is DELIBERATELY non-compiling: the
   * CROSS-PACKAGE shape IS the point.
   */
  @Test
  void crossPackageNamesakePermitsEntryRetains() throws IOException {
    Path root = root("q17-namesake-permits");
    write(root, "other/Base.java",
        "package other;\n"
            + "public sealed class Base permits Child {\n"
            + "}\n");
    write(root, "other/Child.java",
        "package other;\n"
            + "public final class Child extends Base {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "import other.Base;\n"
            + "public final class Child extends Base {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertFalse(
        supplierEdgeAdmits("q17-namesake-permits", root, "p.Child",
            "Base"),
        "the simple permits entry denotes other.Child, never the"
            + " cross-package p.Child — the unpermitted edge"
            + " retains, never a PROVEN over it");
  }

  /**
   * Decision: the multi-name class extends clause RETAINS —
   * assertFalse on hierarchyEdgesValid.
   *
   * <p>Q17o (pin, the fresh-eyes fails-open finding): a MULTI-NAME
   * extends clause on a CLASS ({@code extends Base, Face} — javac
   * "'{' expected") behind a DIRECT member — the validator fails
   * CLOSED on the unparseable/multi-name clause, matching the
   * inherited arm's discipline, never a clear.
   */
  @Test
  void multiNameExtendsBehindDirectMemberRetains() throws IOException {
    Path root = root("q17-multi-name-extends");
    write(root, "p/Child.java",
        "package p;\n"
            + "public class Child extends Base, Face {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "class Base {\n"
            + "}\n"
            + "interface Face {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertFalse(
        hierarchyAdmits("q17-multi-name-extends", root, "p.Child"),
        "the multi-name extends clause is error-typed — the"
            + " direct-member validator fails CLOSED, matching the"
            + " inherited arm's discipline");
  }

  /**
   * Decision: non-sealed over an ordinary SAME-FILE superclass
   * RETAINS — assertFalse on hierarchyEdgesValid.
   *
   * <p>Q17p (RED): a NON-SEALED prefix over an ORDINARY superclass
   * in the SAME compilation unit — javac "non-sealed modifier not
   * allowed here"; the same-file delegation must apply the same
   * modifier rule the cross-file arm carries.
   */
  @Test
  void sameFileNonSealedOverOrdinarySuperclassRetains()
      throws IOException {
    Path root = root("q17-samefile-non-sealed-ordinary");
    write(root, "p/Child.java",
        "package p;\n"
            + "class Base {\n"
            + "}\n"
            + "public non-sealed class Child extends Base {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertFalse(
        hierarchyAdmits("q17-samefile-non-sealed-ordinary", root,
            "p.Child"),
        "non-sealed over an ordinary SAME-FILE superclass is"
            + " error-typed — the edge retains (the cross-file arm's"
            + " discipline), never a PROVEN over it");
  }

  /**
   * Decision: a PLAIN prefix implementing a sealed interface
   * RETAINS — assertFalse on sealedSuperinterfaceAdmits.
   *
   * <p>Q17r (RED — the FALSE-DEFINITE sibling): a PLAIN
   * (modifier-less) prefix implementing a SEALED interface that
   * permits it — javac rejects ("sealed, non-sealed or final
   * modifiers expected"). The supplier must RETAIN. The sealed
   * hierarchy sits in ONE package with simple permits spellings, so
   * the missing modifier is the fixture's ONLY defect.
   */
  @Test
  void plainPrefixImplementingSealedInterfaceRetains()
      throws IOException {
    Path root = root("q17r-plain-implements-sealed");
    write(root, "other/Ordinary.java",
        "package other;\n"
            + "public class Ordinary {\n"
            + "}\n");
    write(root, "p/I.java",
        "package p;\n"
            + "public sealed interface I permits Child {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "import other.Ordinary;\n"
            + "public class Child extends Ordinary implements I {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertFalse(
        sealedSuperinterfaceAdmits("q17r-plain-implements-sealed",
            root, "p.Child", List.of("I")),
        "a plain prefix implementing a sealed interface is"
            + " javac-rejected — the supplier retains, never a"
            + " DEFINITE over the error-typed hierarchy");
  }

  /**
   * Decision: a non-sealed prefix with an ADMITTING sealed direct
   * superinterface ADMITS — assertTrue on sealedSuperinterfaceAdmits.
   *
   * <p>Q17s (RED): a NON-SEALED prefix extending an ordinary class
   * while implementing a sealed interface that permits it — LEGAL
   * Java (JLS 8.1.1.2: the sealed direct supertype may be a
   * superinterface); the modifier rule must read the COMPLETE
   * supertype list, never the superclass edge alone.
   */
  @Test
  void nonSealedPrefixImplementingSealedInterfaceClears()
      throws IOException {
    Path root = root("q17s-nonsealed-implements-sealed");
    write(root, "other/Ordinary.java",
        "package other;\n"
            + "public class Ordinary {\n"
            + "}\n");
    write(root, "p/I.java",
        "package p;\n"
            + "public sealed interface I permits Child {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "import other.Ordinary;\n"
            + "public non-sealed class Child extends Ordinary"
            + " implements I {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertTrue(
        sealedSuperinterfaceAdmits("q17s-nonsealed-implements-sealed",
            root, "p.Child", List.of("I")),
        "a non-sealed prefix with an ADMITTING sealed direct"
            + " superinterface is legal Java — the supplier"
            + " clears, the R17-4 reject never fires over the"
            + " superinterface");
  }

  /**
   * Decision: a PLAIN implements-only prefix over a sealed interface
   * RETAINS — assertFalse on sealedSuperinterfaceAdmits.
   *
   * <p>Q17t-a (RED, the !hasExtends restructure): a PLAIN
   * implements-only prefix over a sealed interface — javac rejects
   * (the modifier requirement); the A3(ii) early return answers
   * !declaresNonSealed = true today — the false DEFINITE site. Must
   * retain. Fixture legality: the permits entry
   * names the prefix itself, so the missing modifier is the
   * fixture's ONLY javac error.
   */
  @Test
  void plainImplementsOnlyPrefixOverSealedInterfaceRetains()
      throws IOException {
    Path root = root("q17ta-plain-implements-only");
    write(root, "p/I.java",
        "package p;\n"
            + "public sealed interface I permits Child {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "public class Child implements I {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertFalse(
        sealedSuperinterfaceAdmits("q17ta-plain-implements-only",
            root, "p.Child", List.of("I")),
        "a plain implements-only prefix over a sealed interface"
            + " is javac-rejected — retains");
  }

  /**
   * Decision: a NON-SEALED implements-only prefix with an admitting
   * sealed superinterface ADMITS — assertTrue on
   * sealedSuperinterfaceAdmits.
   *
   * <p>Q17t-b (RED, the !hasExtends relaxation): a NON-SEALED
   * implements-only prefix over a sealed interface that permits it
   * — LEGAL; the A3(ii) early return retains today. Must clear.
   */
  @Test
  void nonSealedImplementsOnlyPrefixOverSealedInterfaceClears()
      throws IOException {
    Path root = root("q17tb-nonsealed-implements-only");
    write(root, "p/I.java",
        "package p;\n"
            + "public sealed interface I permits Child {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "public non-sealed class Child implements I {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertTrue(
        sealedSuperinterfaceAdmits("q17tb-nonsealed-implements-only",
            root, "p.Child", List.of("I")),
        "a non-sealed implements-only prefix with an admitting"
            + " sealed superinterface is legal — clears");
  }

  /**
   * Decision: the ordinary-implements controls split by modifier —
   * plain ADMITS (assertTrue), non-sealed RETAINS (assertFalse).
   *
   * <p>Q17u (control, §34.8 item 2): the ordinary-implements
   * variants — a PLAIN prefix implementing an ORDINARY interface
   * clears (javac-legal, pre-fix behavior preserved); a NON-SEALED
   * prefix implementing an ordinary interface retains (javac
   * rejects: non-sealed requires a sealed direct supertype).
   */
  @Test
  void ordinaryImplementsControlsAdjudicateByModifier()
      throws IOException {
    Path plainRoot = root("q17u-plain-ordinary-implements");
    write(plainRoot, "p/Iface.java",
        "package p;\n"
            + "public interface Iface {\n"
            + "}\n");
    write(plainRoot, "p/Child.java",
        "package p;\n"
            + "public class Child implements Iface {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(plainRoot, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertTrue(
        sealedSuperinterfaceAdmits("q17u-plain-ordinary-implements",
            plainRoot, "p.Child", List.of("Iface")),
        "a plain prefix implementing an ordinary interface is"
            + " legal — clears");
    // NOTE: the per-name predicate's declaration-identity dedup pair
    // lives in the q17bd cell below — this fixture's p.Iface is an
    // ORDINARY target and the full-universe consult ABSTAINS on it
    // (the composed path's own receipt), so no resolved identity
    // exists to record here.

    Path nonSealedRoot = root("q17u-nonsealed-ordinary-implements");
    write(nonSealedRoot, "p/Iface.java",
        "package p;\n"
            + "public interface Iface {\n"
            + "}\n");
    write(nonSealedRoot, "p/Child.java",
        "package p;\n"
            + "public non-sealed class Child implements Iface {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(nonSealedRoot, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertFalse(
        sealedSuperinterfaceAdmits("q17u-nonsealed-ordinary-implements",
            nonSealedRoot, "p.Child", List.of("Iface")),
        "a non-sealed prefix implementing an ordinary interface"
            + " is javac-rejected — retains");
  }

  /**
   * Decision: the same-file FINAL superclass RETAINS — assertFalse
   * on hierarchyEdgesValid (the S2a half of the MIXED cell; the
   * rung-level no-clear-over-reject guard rides S2b, F3).
   *
   * <p>Q17v (RED — the same-CU rejected edge): a same-file FINAL
   * superclass behind a direct member — the abstention is a
   * REJECTED SOURCE EDGE, never an unresolvable binary; the A6
   * exemption must not clear it.
   */
  @Test
  void sameFileFinalSuperclassBehindDirectMemberRetains()
      throws IOException {
    Path root = root("q17v-samefile-final");
    write(root, "p/Child.java",
        "package p;\n"
            + "final class Base {\n"
            + "}\n"
            + "public class Child extends Base {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertFalse(
        hierarchyAdmits("q17v-samefile-final", root, "p.Child"),
        "a same-file FINAL superclass abstains at the rung gate"
            + " — the abstention is a REJECTED SOURCE EDGE, never"
            + " an unresolvable binary; the supplier retains");
  }

  /**
   * Decision: the same-file final NESTED superclass RETAINS —
   * assertFalse on hierarchyEdgesValid (the exemption-guard half
   * rides S2b, F3).
   *
   * <p>Q17w (RED, §34.8 item 1 — the nested same-file probe, RETAIN
   * pinned): `class Child extends Outer.Base` with a same-file
   * final NESTED Base — javac rejects the hierarchy; the
   * qualified-spelling resolution arm must never exempt a rejected
   * source edge. RETAIN is the only acceptable answer; a clear
   * observed here is a new defect (the leak), never a receipt.
   */
  @Test
  void sameFileNestedFinalSuperclassRetains()
      throws IOException {
    Path root = root("q17w-samefile-nested-final");
    write(root, "p/Child.java",
        "package p;\n"
            + "class Outer {\n"
            + "  public static final class Base {\n"
            + "  }\n"
            + "}\n"
            + "public class Child extends Outer.Base {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertFalse(
        hierarchyAdmits("q17w-samefile-nested-final", root, "p.Child"),
        "a same-file final NESTED superclass is javac-rejected —"
            + " the supplier retains; the qualified-spelling arm"
            + " never exempts a rejected source edge");
  }

  /**
   * Decision: the same-file sealed-superinterface shapes split by
   * modifier — plain RETAINS (assertFalse), non-sealed ADMITS
   * (assertTrue).
   *
   * <p>Q17x (RED, the same-file arm coverage — §34.7 (c)): (a) a
   * plain prefix implementing a same-file sealed interface:
   * javac-rejected, must retain; (b) a non-sealed prefix with a
   * same-file sealed superinterface that permits it: legal, must
   * clear.
   */
  @Test
  void sameFileSealedSuperinterfaceShapes()
      throws IOException {
    Path plainRoot = root("q17x-plain-samefile-sealed");
    write(plainRoot, "p/PlainChild.java",
        "package p;\n"
            + "sealed interface I permits PlainChild {\n"
            + "}\n"
            + "public class PlainChild implements I {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(plainRoot, "demo/Usage.java",
        usage("import p.PlainChild.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertFalse(
        sealedSuperinterfaceAdmits("q17x-plain-samefile-sealed",
            plainRoot, "p.PlainChild", List.of("I")),
        "a plain prefix implementing a same-file sealed interface"
            + " is javac-rejected — retains");

    Path goodRoot = root("q17x-nonsealed-samefile-sealed");
    write(goodRoot, "p/GoodChild.java",
        "package p;\n"
            + "sealed interface I permits GoodChild {\n"
            + "}\n"
            + "public non-sealed class GoodChild implements I {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(goodRoot, "demo/Usage.java",
        usage("import p.GoodChild.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertTrue(
        sealedSuperinterfaceAdmits("q17x-nonsealed-samefile-sealed",
            goodRoot, "p.GoodChild", List.of("I")),
        "a non-sealed prefix with a same-file admitting sealed"
            + " superinterface is legal — clears");
  }

  /**
   * Decision: the family's baseline shape RETAINS — assertFalse on
   * sealedSuperinterfaceAdmits.
   *
   * <p>Q17y (pin, the implements-parse boundary family): the parse
   * contract over the implements slice — the shapes retain (the
   * sealed interface admits only by permits list; the plain prefix
   * does not carry the modifier) or clear per the modifier rules;
   * the parse never fabricates an admission and never crashes.
   */
  @Test
  void implementsParseBoundaryFamilyNeverFabricates()
      throws IOException {
    Path root = root("q17y-implements-parse-boundary");
    write(root, "p/GoodChild.java",
        "package p;\n"
            + "sealed interface I permits GoodChild {\n"
            + "}\n"
            + "interface Box<T> {\n"
            + "}\n"
            + "interface Pair<A, B> {\n"
            + "}\n"
            + "public class GoodChild implements I {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.GoodChild.*;\nimport jakarta.ws.rs.*;\n"));
    // The implements READER pinned directly beside the composed call
    // (the cell's requirement IS the textual slice boundary — the
    // composed list is a value, never a read).
    SourceMetadataScanner yScan =
        scanner("q17y-implements-parse-boundary", root);
    WildcardBindingUniverse.ResolvedType yChild =
        WildcardBindingUniverse.resolveDotted(yScan, "p.GoodChild");
    Assertions.assertNotNull(yChild,
        "the fixture's prefix must resolve: p.GoodChild");
    Assertions.assertEquals(List.of("I"),
        WildcardBindingUniverse.implementsNames(yChild,
            WildcardBindingUniverse.preparedHeaderOf(yChild)),
        "the implements slice reads exactly [I]");
    Assertions.assertFalse(
        sealedSuperinterfaceAdmits("q17y-implements-parse-boundary",
            root, "p.GoodChild", List.of("I")),
        "the plain prefix implementing the sealed I retains (the"
            + " family's baseline shape)");
  }

  /**
   * Decision: the mutual permits/implements reference ADMITS —
   * assertTrue on sealedSuperinterfaceAdmits.
   *
   * <p>Q17z (pin, the mutual permits/implements reference — the
   * §34.7 3(c) guard-safety probe): a same-CU sealed interface
   * permitting a prefix that implements it — LEGAL Java (the mutual
   * reference is not a cycle: I does not extend Child). The consult
   * resolves the mutual reference without a stack overflow (the
   * inProgress guard bounds the recursion) and the non-sealed
   * prefix with its admitting sealed superinterface clears.
   */
  @Test
  void mutualPermitsImplementsReferenceClearsWithoutOverflow()
      throws IOException {
    Path root = root("q17z-mutual-reference");
    write(root, "p/Child.java",
        "package p;\n"
            + "sealed interface I permits Child {\n"
            + "}\n"
            + "public non-sealed class Child implements I {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertTrue(
        sealedSuperinterfaceAdmits("q17z-mutual-reference", root,
            "p.Child", List.of("I")),
        "the mutual permits/implements reference is legal Java —"
            + " the consult terminates (the inProgress guard bounds"
            + " the recursion) and the admitting shape clears");
  }

  /**
   * Decision: the non-sealed interface's sealed direct superinterface
   * (through its EXTENDS clause) ADMITS — assertTrue on
   * hierarchyEdgesValid (the S2a half of the MIXED kind-lane cell;
   * the single-static bind assertion is
   * at S2a, the :94 kind-gate hunk is S2b-3).
   *
   * <p>Q17ba (RED, the INTERFACE-EXTENDS form): a NON-SEALED
   * interface extending an ordinary interface beside a SEALED
   * interface that permits it — legal Java; a consult that reads
   * only implementsNames never sees an interface's extends list, so
   * the supertype is INVISIBLE and the kind consult would answer
   * UNKNOWN instead of TYPE. The sealed hierarchy sits in ONE
   * package with a simple permits spelling; the ordinary Ordinary
   * stays cross-package.
   */
  @Test
  void nonSealedInterfaceExtendsSealedSuperinterfaceClears()
      throws IOException {
    Path root = root("q17ba-interface-extends-sealed");
    write(root, "other/Ordinary.java",
        "package other;\n"
            + "public interface Ordinary {\n"
            + "}\n");
    write(root, "p/Sealed.java",
        "package p;\n"
            + "public sealed interface Sealed permits Holder {\n"
            + "}\n");
    write(root, "p/Holder.java",
        "package p;\n"
            + "import other.Ordinary;\n"
            + "public non-sealed interface Holder extends Ordinary,"
            + " Sealed {\n"
            + "  @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "import static p.Holder.Path;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    Assertions.assertTrue(
        hierarchyAdmits("q17ba-interface-extends-sealed", root,
            "p.Holder"),
        "a non-sealed interface with an admitting sealed direct"
            + " superinterface through its extends clause is legal"
            + " Java — the edge admits");
  }

  /**
   * Decision: a resolved CLASS target in the implements list RETAINS
   * — assertFalse on sealedSuperinterfaceAdmits.
   *
   * <p>Q17bb (RED, 5023133820): a resolved CLASS target in the
   * implements list — javac rejects; the consult must retain over
   * the rejected target, never clear on the sealed-admitting I
   * beside it. The class-in-implements reject is the fixture's only
   * defect.
   */
  @Test
  void classTargetInImplementsListRetains() throws IOException {
    Path root = root("q17bb-class-in-implements");
    write(root, "p/I.java",
        "package p;\n"
            + "public sealed interface I permits Child {\n"
            + "}\n");
    write(root, "other/Bad.java",
        "package other;\n"
            + "public class Bad {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "import other.Bad;\n"
            + "public non-sealed class Child implements I, Bad {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertFalse(
        sealedSuperinterfaceAdmits("q17bb-class-in-implements", root,
            "p.Child", List.of("I", "Bad")),
        "a resolved CLASS target in the implements list is"
            + " javac-rejected — the consult retains");
  }

  /**
   * Decision: a RECORD with a line break after the keyword ADMITS —
   * assertTrue on sealedSuperinterfaceAdmits.
   *
   * <p>Q17bc (RED): a RECORD with a line break after the keyword —
   * implicitly final, legal; a startsWith kind read misses the
   * newline. Must clear.
   */
  @Test
  void newlineRecordImplementingSealedClears() throws IOException {
    Path root = root("q17bc-newline-record");
    write(root, "p/I.java",
        "package p;\n"
            + "public sealed interface I permits R {\n"
            + "}\n");
    write(root, "p/R.java",
        "package p;\n"
            + "public record\n"
            + "R() implements I {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.R.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertTrue(
        sealedSuperinterfaceAdmits("q17bc-newline-record", root,
            "p.R", List.of("I")),
        "a record separated from its header by a line break is"
            + " implicitly final — the kind-derived read admits");
  }

  /**
   * Decision: the implements slice ends before the permits clause —
   * the legal sealed shape ADMITS (assertTrue).
   *
   * <p>Q17bd (RED): the implements slice bounded by a permits clause
   * — legal Java; the slice must end before "permits", never
   * swallow "I permits Grand" as one garbage name.
   */
  @Test
  void implementsSliceEndsBeforePermitsClause() throws IOException {
    Path root = root("q17bd-implements-permits-slice");
    write(root, "p/I.java",
        "package p;\n"
            + "public sealed interface I permits Child, Grand {\n"
            + "}\n");
    write(root, "p/Grand.java",
        "package p;\n"
            + "public non-sealed class Grand extends Child"
            + " implements I {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "public sealed class Child implements I permits Grand {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    // The implements READER pinned directly (the review's finding:
    // the composed call below receives the list as a VALUE — a
    // reader regression returning "I permits Grand" as one garbage
    // name would leave the admission assertion passing).
    SourceMetadataScanner sliceScan =
        scanner("q17bd-implements-permits-slice", root);
    WildcardBindingUniverse.ResolvedType sliceChild =
        WildcardBindingUniverse.resolveDotted(sliceScan, "p.Child");
    Assertions.assertNotNull(sliceChild,
        "the fixture's prefix must resolve: p.Child");
    Assertions.assertEquals(List.of("I"),
        WildcardBindingUniverse.implementsNames(sliceChild,
            WildcardBindingUniverse.preparedHeaderOf(sliceChild)),
        "the implements slice ends at the permits clause — the "
            + " READER returns exactly [I], never the swallowed "
            + " \"I permits Grand\" spelling");
    Assertions.assertTrue(
        sealedSuperinterfaceAdmits("q17bd-implements-permits-slice",
            root, "p.Child", List.of("I")),
        "the implements slice ends at the permits clause — the"
            + " legal sealed shape adjudicates");
  }

  /**
   * Decision: an @interface with an implements clause RETAINS —
   * assertFalse on hierarchyEdgesValid (the @interface reject lives
   * in hierarchyEdgesValid's annotationPrefix branch).
   *
   * <p>Q17be (pin): an @interface with an implements clause —
   * javac-rejected; NO member supplier mints over it. The imported
   * member is named Path (the queried name), so the kind gate over
   * Holder's implements clause is genuinely on the adjudication
   * path: a wrongly-accepting implementation would bind the
   * single-static import first; the reject leaves the kind UNKNOWN.
   */
  @Test
  void annotationTypeWithImplementsClauseRetains() throws IOException {
    Path root = root("q17be-annot-implements");
    write(root, "p/I.java",
        "package p;\n"
            + "public interface I {\n"
            + "}\n");
    write(root, "p/Holder.java",
        "package p;\n"
            + "public @interface Holder implements I {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "import static p.Holder.Path;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    Assertions.assertFalse(
        hierarchyAdmits("q17be-annot-implements", root, "p.Holder"),
        "the @interface Holder's implements clause is javac-rejected"
            + " — the edge retains (the fail-closed family"
            + " discipline: never a member bind over the"
            + " error-typed holder)");
  }

  /**
   * Decision: an ENUM implementing an admitting sealed interface
   * ADMITS — assertTrue on sealedSuperinterfaceAdmits.
   *
   * <p>Q17bf (pin): an ENUM implementing an admitting sealed
   * interface — implicitly final, legal; clears.
   */
  @Test
  void enumImplementingAdmittingSealedClears() throws IOException {
    Path root = root("q17bf-enum-implements-sealed");
    write(root, "p/I.java",
        "package p;\n"
            + "public sealed interface I permits E {\n"
            + "}\n");
    write(root, "p/E.java",
        "package p;\n"
            + "public enum E implements I {\n"
            + "  ONE;\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.E.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertTrue(
        sealedSuperinterfaceAdmits("q17bf-enum-implements-sealed",
            root, "p.E", List.of("I")),
        "an enum is implicitly final — a legal permitted subtype");
  }

  /**
   * Decision: a record implementing a NON-admitting sealed interface
   * RETAINS — assertFalse on sealedSuperinterfaceAdmits.
   *
   * <p>Q17bg (pin): a record implementing a NON-admitting sealed
   * interface — javac rejects; retains. The sealed hierarchy (I
   * permits Dummy) sits in ONE package (other); R living in p is
   * deliberate (a permitted subtype is the only package-constrained
   * role, and R is NOT permitted — the non-admission is the point).
   */
  @Test
  void recordImplementingNonAdmittingSealedRetains()
      throws IOException {
    Path root = root("q17bg-record-non-admitting");
    write(root, "other/I.java",
        "package other;\n"
            + "public sealed interface I permits other.Dummy {\n"
            + "}\n");
    write(root, "other/Dummy.java",
        "package other;\n"
            + "public final class Dummy implements I {\n"
            + "}\n");
    write(root, "p/R.java",
        "package p;\n"
            + "import other.I;\n"
            + "public record R() implements I {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.R.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertFalse(
        sealedSuperinterfaceAdmits("q17bg-record-non-admitting",
            root, "p.R", List.of("I")),
        "a record implementing a NON-admitting sealed interface"
            + " is javac-rejected — retains");
  }

  /**
   * Decision: the slice probes resolve — the consult ADMITS over the
   * SUPPLIED list; the stripping itself is the facts ENTRIES read's
   * job, pinned by its own cells — this cell supplies the already-
   * stripped spellings that read produces (the generic arm's
   * {@code Box}, the annotation-qualified arm's entry).
   *
   * <p>Q17bh: the generic and annotation-qualified arms of the
   * supplied-list contract; the over-decline stays scoped to the
   * textual fallback, whose slice cannot strip the annotation.
   */
  @Test
  void sliceProbeGenericAndAnnotationQualifiedNames()
      throws IOException {
    Path genericRoot = root("q17bh-generic-implements");
    write(genericRoot, "other/Box.java",
        "package other;\n"
            + "public interface Box<T> {\n"
            + "}\n");
    write(genericRoot, "p/Child.java",
        "package p;\n"
            + "import other.Box;\n"
            + "public class Child implements Box<String> {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(genericRoot, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertTrue(
        sealedSuperinterfaceAdmits("q17bh-generic-implements",
            genericRoot, "p.Child", List.of("Box")),
        "the consult resolves the (facts-read-supplied) generic entry");

    Path annotRoot = root("q17bh-annot-qualified-implements");
    write(annotRoot, "p/TypeUseMarker.java",
        "package p;\n"
            + "import java.lang.annotation.ElementType;\n"
            + "import java.lang.annotation.Target;\n"
            + "@Target(ElementType.TYPE_USE)\n"
            + "public @interface TypeUseMarker {\n"
            + "}\n");
    write(annotRoot, "p/I.java",
        "package p;\n"
            + "public interface I {\n"
            + "}\n");
    write(annotRoot, "p/Child.java",
        "package p;\n"
            + "public class Child implements @TypeUseMarker I {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(annotRoot, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    // `implements @TypeUseMarker I` is LEGAL Java (the fixture
    // annotation carries @Target(ElementType.TYPE_USE)); the
    // facts-first entry strips the annotation by tree descent and
    // resolves, so the shape clears (the over-decline stays
    // fallback-scoped). The FACTS entry pinned directly: the strip
    // is the facts-lane behavior — the always-textual reader keeps
    // the annotation, so the composed list is a value here and the
    // parsed entry is the observable.
    SourceMetadataScanner annotScan =
        scanner("q17bh-annot-qualified-implements", annotRoot);
    WildcardBindingUniverse.ResolvedType annotChild =
        WildcardBindingUniverse.resolveDotted(annotScan, "p.Child");
    Assertions.assertNotNull(annotChild,
        "the fixture's prefix must resolve: p.Child");
    PermitsAstIndex.TypeFacts annotFacts =
        WildcardBindingUniverse.parsedFactsAt(annotChild.file(),
            annotChild.declarationStart());
    Assertions.assertNotNull(annotFacts,
        "the fixture's prefix must be index-owned: p.Child");
    Assertions.assertEquals(1, annotFacts.implementsEntries().size(),
        "the facts entry carries exactly one implements target");
    Assertions.assertEquals("I",
        annotFacts.implementsEntries().get(0).spelling(),
        "the facts-first entry STRIPS the type-use annotation —"
            + " the spelling is exactly I");
    Assertions.assertTrue(
        sealedSuperinterfaceAdmits("q17bh-annot-qualified-implements",
            annotRoot, "p.Child", List.of("I")),
        "an annotation-qualified implements name is legal Java —"
            + " the facts-first entry strips the annotation and"
            + " resolves; the shape clears");
  }

  /**
   * Decision: the sealed-superclass-admitting / superinterface-
   * non-admitting composition RETAINS — assertFalse on
   * sealedSuperinterfaceAdmits (the implements half alone decides;
   * the superclass half admits).
   *
   * <p>Q17bi (RED — the composition): a sealed SUPERCLASS admitting
   * beside a sealed SUPERINTERFACE NOT admitting — javac rejects; a
   * consult that checks only the superclass branches would clear.
   * Must retain. The sealed Base sits in Child's package; I and its
   * permitted Dummy stay in other (Child's non-admission by I is
   * the point).
   */
  @Test
  void sealedSuperclassAdmittingWithNonAdmittingSuperinterfaceRetains()
      throws IOException {
    Path root = root("q17bi-composition-non-admitting");
    write(root, "p/Base.java",
        "package p;\n"
            + "public sealed class Base permits Child {\n"
            + "}\n");
    write(root, "other/I.java",
        "package other;\n"
            + "public sealed interface I permits other.Dummy {\n"
            + "}\n");
    write(root, "other/Dummy.java",
        "package other;\n"
            + "public final class Dummy implements I {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "import other.I;\n"
            + "public non-sealed class Child extends Base implements I {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertFalse(
        sealedSuperinterfaceAdmits("q17bi-composition-non-admitting",
            root, "p.Child", List.of("I")),
        "a sealed superclass admitting beside a sealed"
            + " superinterface NOT admitting is javac-rejected —"
            + " the composition retains");
  }

  /**
   * Decision: both halves admitting ADMIT — assertTrue on
   * sealedSuperinterfaceAdmits.
   *
   * <p>Q17bj (control, the both-admitting twin): both admit — legal;
   * the composition clears. The sealed hierarchy sits in ONE
   * package with simple permits spellings.
   */
  @Test
  void sealedSuperclassAndSuperinterfaceBothAdmittingClear()
      throws IOException {
    Path root = root("q17bj-composition-both-admitting");
    write(root, "p/Base.java",
        "package p;\n"
            + "public sealed class Base permits Child {\n"
            + "}\n");
    write(root, "p/I.java",
        "package p;\n"
            + "public sealed interface I permits Child {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "public non-sealed class Child extends Base implements I {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertTrue(
        sealedSuperinterfaceAdmits("q17bj-composition-both-admitting",
            root, "p.Child", List.of("I")),
        "a sealed superclass and superinterface both admitting —"
            + " legal; the composition clears");
  }

  /**
   * Decision: a BINARY superclass does not bypass the implements
   * validation — the modifier-less prefix over a sealed
   * superinterface RETAINS (assertFalse on sealedSuperinterfaceAdmits;
   * the rung-level exemption guard rides S2b, F3).
   *
   * <p>Q17bk (RED): a BINARY superclass with a source sealed
   * superinterface and NO modifier — the binary exemption must not
   * bypass the implements validation. The QUALIFIED permits spelling
   * (`permits p.Child`) is deliberate and stays: it is the
   * same-package qualified-entry spelling-coverage arm (JLS 8.1.6
   * admits qualified names), the counterpart to the simple spellings
   * the other families carry.
   */
  @Test
  void binarySuperclassWithSealedSuperinterfaceRetains()
      throws IOException {
    Path root = root("q17bk-binary-plus-sealed-superinterface");
    write(root, "p/I.java",
        "package p;\n"
            + "public sealed interface I permits p.Child {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "public class Child extends Thread implements I {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertFalse(
        sealedSuperinterfaceAdmits(
            "q17bk-binary-plus-sealed-superinterface", root,
            "p.Child", List.of("I")),
        "a binary superclass does not bypass the implements"
            + " validation — a modifier-less prefix over a sealed"
            + " superinterface is javac-rejected; retains");
  }

  /**
   * Decision: a parseable-but-nameless extends slice RETAINS —
   * assertFalse on hierarchyEdgesValid.
   *
   * <p>Q17bo (the fixture's extends-with-no-list is a javac PARSE
   * error, so the facts-arm cell was shadowed by
   * hierarchyEdgesValid's parse-error gate and pinned nothing on the
   * R10-8 arm): the R10-8 empty-slice retention lives on the TEXTUAL
   * fallback (an unparsed file's slice can be nameless WITHOUT a
   * parse error — no parse-clean facts shape exists, the grammar
   * requires a type list). The cell pins the TEXTUAL reader
   * directly: parseExtendsClause over the whitespace-nameless slice
   * reads hasExtends &amp;&amp; parseable &amp;&amp; empty names, and
   * the empty-slice rule retains (zero names never clear).
   */
  @Test
  void interfaceWithEmptyExtendsSliceRetains() throws IOException {
    Path root = root("q17bo-empty-extends-slice");
    write(root, "p/Holder.java",
        "package p;\n"
            + "public interface Holder extends {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    SourceMetadataScanner scanner = scanner("q17bo-empty-extends-slice",
        root);
    WildcardBindingUniverse.ResolvedType holder =
        WildcardBindingUniverse.resolveDotted(scanner, "p.Holder");
    Assertions.assertNotNull(holder);
    WildcardBindingSuppliers.ExtendsClauseParse clause =
        WildcardBindingSuppliers.parseExtendsClause(holder,
            WildcardBindingUniverse.preparedHeaderOf(holder));
    Assertions.assertTrue(
        clause.hasExtends() && clause.parseable()
            && clause.names().isEmpty(),
        "the nameless textual extends slice reads present-but-nameless"
            + " (the R10-8 uniform empty-slice rule — zero names never"
            + " clear)");
    Assertions.assertFalse(
        hierarchyAdmits("q17bo-empty-extends-slice", root, "p.Holder"),
        "the error-typed hierarchy retains end-to-end");
  }

  /**
   * Decision: an implements clause on a plain interface RETAINS —
   * assertFalse on hierarchyEdgesValid.
   *
   * <p>Q17bp (JLS 9.1.4): a plain INTERFACE with an IMPLEMENTS
   * clause — javac-rejected as a PARSE error (an interface has no
   * implements clause; "'{' expected"); a consult that reads the
   * extends clause for interface prefixes would silently drop the
   * illegal entries and clear the edge. The parse error dominates
   * the facts lane here (the header-error gate retains first) —
   * the cell pins the end-to-end retain over the rejected shape.
   */
  @Test
  void plainInterfaceWithImplementsClauseRetains() throws IOException {
    Path root = root("q17bp-interface-implements");
    write(root, "p/I.java",
        "package p;\n"
            + "public interface I {\n"
            + "}\n");
    write(root, "p/Holder.java",
        "package p;\n"
            + "public interface Holder implements I {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "import static p.Holder.Path;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    Assertions.assertFalse(
        hierarchyAdmits("q17bp-interface-implements", root,
            "p.Holder"),
        "an implements clause on a plain interface is javac-rejected"
            + " (JLS 9.1.4) — the edge retains, never a member bind"
            + " over the error-typed hierarchy");
  }

  /**
   * Decision: a class implementing an ANNOTATION interface ADMITS —
   * assertTrue on sealedSuperinterfaceAdmits (the S2a half of the
   * MIXED kind-lane cell; the single-static bind assertion is
   *.
   *
   * <p>Q17bq (pin): a class implementing an ANNOTATION interface —
   * the SUPERTYPE relationship is LEGAL (javac's Attr.checkBase
   * requires only the INTERFACE flag, which @interface carries; a
   * CONCRETE class fails ONLY on the unimplemented annotationType()
   * — an abstract-method completeness check the adapter does not
   * model, a registered residual). ABSTRACT Holder silences the
   * completeness check while keeping the supertype under test.
   */
  @Test
  void classImplementingAnnotationTypeClears() throws IOException {
    Path root = root("q17bq-implements-annotation");
    write(root, "p/Anno.java",
        "package p;\n"
            + "public @interface Anno {\n"
            + "}\n");
    write(root, "p/Holder.java",
        "package p;\n"
            + "public abstract class Holder implements Anno {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "import static p.Holder.Path;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    Assertions.assertTrue(
        sealedSuperinterfaceAdmits("q17bq-implements-annotation",
            root, "p.Holder", List.of("Anno")),
        "an @interface is a VALID supertype (the javac probe: only"
            + " the unimplemented annotationType() errors — a"
            + " completeness check outside the adapter's model,"
            + " receipted) — the legal member edge admits");
  }

  /**
   * Decision: an interface EXTENDING an annotation interface ADMITS
   * — assertTrue on hierarchyEdgesValid (the S2a half of the MIXED
   * kind-lane cell; the bind assertion is
   * at S2a).
   *
   * <p>Q17br (pin): an interface EXTENDING an annotation interface —
   * LEGAL Java (JLS 9.1: an annotation interface IS an interface;
   * the family compiles clean under the pinned JDK).
   */
  @Test
  void interfaceExtendingAnnotationTypeClears() throws IOException {
    Path root = root("q17br-extends-annotation");
    write(root, "p/Anno.java",
        "package p;\n"
            + "public @interface Anno {\n"
            + "}\n");
    write(root, "p/Holder.java",
        "package p;\n"
            + "public interface Holder extends Anno {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "import static p.Holder.Path;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    Assertions.assertTrue(
        hierarchyAdmits("q17br-extends-annotation", root, "p.Holder"),
        "an @interface is a valid superinterface (the javac probe"
            + " compiles clean) — the legal member edge admits");
  }

  /**
   * Decision: an interface's binary-only extends target is the A6
   * exemption shape — the edge ADMITS (assertTrue on
   * hierarchyEdgesValid; the S2a half of the MIXED kind-lane cell).
   *
   * <p>Q17bv (RED — the kind-paired mapping): an INTERFACE prefix
   * whose extends target is BINARY-ONLY (no source declaration
   * anywhere). javac's InterfaceTree carries the extends list in
   * getImplementsClause, so the parse index's implementsEntries hold
   * the extends names; a clause reader that reads extendsEntries
   * (EMPTY for interfaces) silently skips the extends half and
   * retains via sawUndecidable where the extends half's exemption
   * clears. The exemption's clear must hold.
   */
  @Test
  void interfaceExtendsBinaryOnlyTargetClearsViaA6() throws IOException {
    Path root = root("q17bv-interface-binary-extends");
    write(root, "p/Holder.java",
        "package p;\n"
            + "public interface Holder extends some.binary.Only {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "import static p.Holder.Path;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    Assertions.assertTrue(
        hierarchyAdmits("q17bv-interface-binary-extends", root,
            "p.Holder"),
        "an interface's extends target with NO source declaration"
            + " anywhere is the A6 binary-only shape — the extends"
            + " half's exemption clears; never the implements"
            + " half's sawUndecidable retain");
  }

  /**
   * Decision: the escaped non-sealed spellings split by supertype —
   * the REJECT arm RETAINS (assertFalse on hierarchyEdgesValid),
   * the POSITIVE arm ADMITS (assertTrue on hierarchyEdgesValid; the
   * single-static bind assertions are
   * S2a).
   *
   * <p>Q17by (RED pair — the escaped modifier spelling, JLS 3.3
   * folds before lexing): an escaped {@code non-sealed} modifier
   * spelling is legal Java a textual NON_SEALED_WORD match cannot
   * see. TWO arms: (a) the REJECT — an escaped non-sealed prefix
   * over an ORDINARY superclass retains; (b) the POSITIVE — an
   * escaped non-sealed prefix over a legal admitting sealed
   * superinterface clears.
   */
  @Test
  void escapedNonSealedModifierReachesFactsArm() throws IOException {
    Path rejectRoot = root("q17by-escaped-nonsealed-reject");
    write(rejectRoot, "p/Base.java",
        "package p;\n"
            + "public class Base {\n"
            + "}\n");
    write(rejectRoot, "p/Holder.java",
        "package p;\n"
            + "public \\u006Eon-sealed class Holder extends Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(rejectRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "import static p.Holder.Path;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    Assertions.assertFalse(
        hierarchyAdmits("q17by-escaped-nonsealed-reject", rejectRoot,
            "p.Holder"),
        "an escaped non-sealed prefix over an ORDINARY superclass is"
            + " javac-rejected — the facts arm retains");

    Path positiveRoot = root("q17by-escaped-nonsealed-positive");
    write(positiveRoot, "p/Sealed.java",
        "package p;\n"
            + "public sealed interface Sealed permits Holder {\n"
            + "}\n");
    write(positiveRoot, "p/Holder.java",
        "package p;\n"
            + "public \\u006Eon-sealed class Holder implements Sealed {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(positiveRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "import static p.Holder.Path;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    Assertions.assertTrue(
        hierarchyAdmits("q17by-escaped-nonsealed-positive",
            positiveRoot, "p.Holder"),
        "an escaped non-sealed prefix over an ADMITTING sealed"
            + " superinterface is legal Java — the facts arm clears");
  }

  /**
   * Decision: the composition arms do not re-adjudicate the extends
   * names — the edge ADMITS (assertTrue on hierarchyEdgesValid; the
   * S2a half of the MIXED kind-lane cell).
   *
   * <p>Q17bv2 (RED — the vacuous-guard rule on the composition
   * arms): the Q17bv multi-name shape through the SUPPLIER lane —
   * `non-sealed interface Holder extends Ordinary, Sealed` with
   * Ordinary a binary-only interface (no source declaration
   * anywhere) and Sealed an admitting sealed source interface. The
   * extends half's per-name loop clears Ordinary via the binary
   * exemption and admits Sealed; the composition arms must not
   * re-feed the extends names to sealedSuperinterfaceAdmits, where
   * the unresolved Ordinary sets sawUndecidable and retains the
   * whole edge — a false-UNPROVABLE over legal Java. The
   * superclass admission alone decides.
   */
  @Test
  void interfaceCompositionArmsDoNotReadjudicateExtends()
      throws IOException {
    Path root = root("q17bv2-composition-vacuous");
    write(root, "p/Sealed.java",
        "package p;\n"
            + "public sealed interface Sealed permits Holder {\n"
            + "}\n");
    write(root, "p/Holder.java",
        "package p;\n"
            + "public non-sealed interface Holder extends"
            + " some.binary.Ordinary, Sealed {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "import static p.Holder.Path;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    Assertions.assertTrue(
        hierarchyAdmits("q17bv2-composition-vacuous", root,
            "p.Holder"),
        "the A6-exempt extends name cleared by the extends half must"
            + " not be re-adjudicated by the composition arms — the"
            + " vacuous rule holds (the Q17bv receipt, now through"
            + " the supplier lane)");
  }

  /**
   * Decision: the escaped interface keyword over a sealed supertype
   * with NO modifier RETAINS — assertFalse on hierarchyEdgesValid.
   *
   * <p>Q17bx (PROBE — the escaped interface keyword with a sealed
   * supertype and NO modifier): a legal
   * {@code \u0069nterface Holder extends Sealed} where Sealed
   * permits Holder — javac REJECTS the missing modifier (a
   * permitted subtype must carry sealed/non-sealed/final). The
   * sealed hierarchy sits in ONE package with a simple permits
   * spelling, so the missing modifier is the fixture's only defect.
   */
  @Test
  void escapedInterfaceKeywordWithSealedParentRetains()
      throws IOException {
    Path root = root("q17bx-escaped-interface-sealed");
    write(root, "p/Sealed.java",
        "package p;\n"
            + "public sealed interface Sealed permits Holder {\n"
            + "}\n");
    write(root, "p/Holder.java",
        "package p;\n"
            + "public \\u0069nterface Holder extends Sealed {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "import static p.Holder.Path;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    Assertions.assertFalse(
        hierarchyAdmits("q17bx-escaped-interface-sealed", root,
            "p.Holder"),
        "an escaped interface keyword over a sealed supertype with"
            + " no modifier is javac-rejected — the modifier"
            + " requirement retains");
  }

  /**
   * Decision: the LEGAL escaped extends keyword over a FINAL
   * superclass RETAINS — assertFalse on hierarchyEdgesValid.
   *
   * <p>Q17bu (RED, the OCR post-refactor HIGH — the LEGAL escaped
   * keyword): `Child \u0065xtends Base` — JLS 3.3 folds the escape
   * before lexing, so this is LEGAL Java with NO header parse
   * error; the facts-first clause read must see the extends clause
   * (the textual reads cannot) and retain over the final
   * superclass — never a member bind over the illegal hierarchy.
   */
  @Test
  void legalEscapedExtendsKeywordRetains() throws IOException {
    Path root = root("q17bu-escaped-extends");
    write(root, "other/Base.java",
        "package other;\n"
            + "public final class Base {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "public class Child \\u0065xtends other.Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "import static p.Child.Path;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    Assertions.assertFalse(
        hierarchyAdmits("q17bu-escaped-extends", root, "p.Child"),
        "a legal escaped extends keyword over a FINAL superclass"
            + " is error-typed — the facts-first clause read retains,"
            + " never a member bind over the illegal hierarchy");
  }

  /**
   * Decision: a present-but-EMPTY implements clause RETAINS —
   * assertFalse on hierarchyEdgesValid.
   *
   * <p>Q17bt (RED — the present-but-EMPTY implements clause):
   * `public class Holder implements { }` — javac-rejected (an
   * implements clause requires at least one interface); a
   * clause-presence reader that returns the empty list would read it
   * as an absent clause and clear — a PROVEN over the error-typed
   * hierarchy. Must retain.
   */
  @Test
  void presentEmptyImplementsClauseRetains() throws IOException {
    Path root = root("q17bt-empty-implements");
    write(root, "p/Holder.java",
        "package p;\n"
            + "public class Holder implements {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "import static p.Holder.Path;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    Assertions.assertFalse(
        hierarchyAdmits("q17bt-empty-implements", root, "p.Holder"),
        "a present-but-empty implements clause is javac-rejected —"
            + " the hierarchy retains, never a member bind over the"
            + " error-typed declaration");
  }

  /**
   * Decision: the escaped interface-implements keyword RETAINS —
   * assertFalse on hierarchyEdgesValid.
   *
   * <p>Q17bs: an interface-implements clause spelled with a
   * UNICODE-ESCAPED keyword ({@code \u0069mplements}) —
   * javac-rejected identically to the literal spelling, but
   * invisible to every textual read in the predicate; the
   * parse-only index's HEADER-ERROR fact retains. The
   * interface-implements shape is a javac PARSE error
   * ("'{' expected" at the escaped keyword), so this cell's
   * retain is dominated by the parse-error gate — the
   * DISCRIMINATING facts-arm shape (parse-clean, entries
   * non-extractable: {@code implements I<?>[]}) is pinned by
   * presentButEmptyNonExtractableRetains below.
   */
  @Test
  void escapedInterfaceImplementsKeywordRetains() throws IOException {
    Path root = root("q17bs-escaped-implements");
    write(root, "p/I.java",
        "package p;\n"
            + "public interface I {\n"
            + "}\n");
    write(root, "p/Holder.java",
        "package p;\n"
            + "public interface Holder \\u0069mplements I {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "import static p.Holder.Path;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    Assertions.assertFalse(
        hierarchyAdmits("q17bs-escaped-implements", root, "p.Holder"),
        "an escaped interface-implements keyword is javac-rejected"
            + " — the parse-error gate retains, never a member bind"
            + " over the error-typed hierarchy");
  }

  /**
   * Decision: a same-file permits clause on an ordinary superclass
   * RETAINS — assertFalse on supplierEdgeValid.
   *
   * <p>Q17bl (RED): a same-file permits clause on an ordinary
   * superclass — javac rejects it; the same-file arm must apply the
   * cross-file arm's rule. Must retain.
   */
  @Test
  void sameFilePermitsOnOrdinarySuperclassRetains()
      throws IOException {
    Path root = root("q17bl-samefile-permits-ordinary");
    write(root, "p/Child.java",
        "package p;\n"
            + "class Base permits Allowed {\n"
            + "}\n"
            + "class Allowed {\n"
            + "}\n"
            + "public class Child extends Base {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertFalse(
        supplierEdgeAdmits("q17bl-samefile-permits-ordinary", root,
            "p.Child", "Base"),
        "a permits clause on a non-sealed same-file superclass is"
            + " javac-rejected — the arm retains");
  }

  /**
   * Decision: a NON-ADMITTING second sealed superinterface RETAINS —
   * assertFalse on sealedSuperinterfaceAdmits.
   *
   * <p>Q17ac (RED — every sealed direct supertype must admit): a
   * prefix implementing TWO sealed superinterfaces where only ONE
   * permits it — javac rejects (JLS 8.1.1.2: the prefix must be a
   * permitted subtype of EVERY sealed direct supertype); an
   * any-match early clear would be a false DEFINITE. The all-match
   * consult retains. The sealed Good sits in Child's package; Bad
   * and its permitted Dummy stay in other (Child's non-admission by
   * Bad is the point).
   */
  @Test
  void nonAdmittingSecondSealedSuperinterfaceRetains()
      throws IOException {
    Path root = root("q17ac-all-must-admit");
    write(root, "p/Good.java",
        "package p;\n"
            + "public sealed interface Good permits Child {\n"
            + "}\n");
    write(root, "other/Bad.java",
        "package other;\n"
            + "public sealed interface Bad permits other.Dummy {\n"
            + "}\n");
    write(root, "other/Dummy.java",
        "package other;\n"
            + "public final class Dummy implements Bad {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "import other.Bad;\n"
            + "public non-sealed class Child implements Good, Bad {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertFalse(
        sealedSuperinterfaceAdmits("q17ac-all-must-admit", root,
            "p.Child", List.of("Good", "Bad")),
        "a prefix implementing a NON-ADMITTING sealed superinterface"
            + " is javac-rejected — the all-match consult retains,"
            + " never a PROVEN over the error-typed hierarchy");
  }

  /**
   * Decision: a RECORD implementing a sealed interface that permits
   * it ADMITS — assertTrue on sealedSuperinterfaceAdmits.
   *
   * <p>Q17ad (pin): a RECORD implementing a sealed interface that
   * permits it — implicitly final, LEGAL Java; the modifier
   * requirement reads records as modifier-present and the consult
   * clears.
   */
  @Test
  void recordImplementingSealedInterfaceClears() throws IOException {
    Path root = root("q17ad-record-implements-sealed");
    write(root, "p/I.java",
        "package p;\n"
            + "public sealed interface I permits R {\n"
            + "}\n");
    write(root, "p/R.java",
        "package p;\n"
            + "public record R() implements I {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.R.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertTrue(
        sealedSuperinterfaceAdmits("q17ad-record-implements-sealed",
            root, "p.R", List.of("I")),
        "a record is implicitly final — a legal permitted subtype;"
            + " the modifier requirement reads it present and the"
            + " consult clears");
  }

  /**
   * Decision: an unresolvable superinterface beside an admitting one
   * RETAINS — assertFalse on sealedSuperinterfaceAdmits.
   *
   * <p>Q17ae (pin — undecidable-then-admit): a non-sealed prefix
   * implementing an ADMITTING sealed interface beside an
   * UNRESOLVABLE one — javac rejects the CU (cannot find symbol);
   * the sawUndecidable check retains even after an admission. The
   * sealed Good sits in Child's package, so the unresolvable Missing
   * beside the admitting Good is the fixture's only defect.
   */
  @Test
  void undecidableSuperinterfaceBesideAdmittingRetains()
      throws IOException {
    Path root = root("q17ae-undecidable-beside-admitting");
    write(root, "p/Good.java",
        "package p;\n"
            + "public sealed interface Good permits Child {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "public non-sealed class Child implements Good, Missing {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertFalse(
        sealedSuperinterfaceAdmits("q17ae-undecidable-beside-admitting",
            root, "p.Child", List.of("Good", "Missing")),
        "an unresolvable superinterface beside an admitting one —"
            + " javac rejects the CU; the consult retains");
  }

  /**
   * Decision: a plain same-file prefix over a sealed superinterface
   * RETAINS — assertFalse on sealedSuperinterfaceAdmits.
   *
   * <p>Q17af (pin, the review-B B.1 shape): a PLAIN same-file prefix
   * extending an ordinary same-file superclass while implementing a
   * sealed interface that permits it — javac rejects (the modifier
   * requirement); the same-file arm consults for PLAIN prefixes too
   * and retains.
   */
  @Test
  void sameFilePlainSealedSuperinterfaceRetains() throws IOException {
    Path root = root("q17af-samefile-plain-sealed");
    write(root, "p/PlainChild.java",
        "package p;\n"
            + "class Ordinary {\n"
            + "}\n"
            + "sealed interface I permits GoodChild, PlainChild {\n"
            + "}\n"
            + "public class PlainChild extends Ordinary implements I {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "p/GoodChild.java",
        "package p;\n"
            + "public non-sealed class GoodChild implements I {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.PlainChild.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertFalse(
        sealedSuperinterfaceAdmits("q17af-samefile-plain-sealed",
            root, "p.PlainChild", List.of("I")),
        "a plain same-file prefix implementing a sealed interface"
            + " is javac-rejected — the same-file consult retains");
  }

  /**
   * Decision: the commented name is stripped — the ordinary-only
   * implements ADMITS (assertTrue on sealedSuperinterfaceAdmits with
   * the comment-stripped list).
   *
   * <p>Q17ag (pin — the comment-fabrication guard): a COMMENTED
   * implements name beside the real one — a commented-out interface
   * name inside the implements list never feeds the consult (the
   * comment-stripped slice); the ordinary-only shape keeps the
   * plain-clear semantics.
   */
  @Test
  void commentedImplementsNameNeverFeedsTheConsult()
      throws IOException {
    Path root = root("q17ag-commented-implements");
    write(root, "p/Child.java",
        "package p;\n"
            + "public class Child implements /* I */ Iface {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "p/Iface.java",
        "package p;\n"
            + "public interface Iface {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    // the union: the facts path never runs the textual strip (the
    // index owns clean fixtures), so the TEXTUAL reader is pinned
    // DIRECTLY — implementsNames must strip the comment and read only
    // the live Iface entry; the admission then keeps the plain clear.
    SourceMetadataScanner scanner = scanner("q17ag-commented-implements",
        root);
    WildcardBindingUniverse.ResolvedType child =
        WildcardBindingUniverse.resolveDotted(scanner, "p.Child");
    Assertions.assertNotNull(child);
    Assertions.assertEquals(List.of("Iface"),
        WildcardBindingUniverse.implementsNames(child,
            WildcardBindingUniverse.preparedHeaderOf(child)),
        "the commented name is stripped — the textual slice reads only"
            + " the live entry");
    Assertions.assertTrue(
        hierarchyAdmits("q17ag-commented-implements", root, "p.Child"),
        "the ordinary-only implements keeps the plain clear");
  }

  // ------------------------------------------------------------------
  // The D01/D02/D03 and// fresh cells (predicate-level,
  // no frozen verdict anchor).
  // ------------------------------------------------------------------

  /**
   * Decision: the literal-{@code $} namesake is NOT admitted by the
   * "Usage" permits entry — assertFalse on supplierEdgeValid (D01).
   *
   * <p>D01 (RED, the mis-split spelling): a sealed Top permitting
   * {@code Usage} while a DIFFERENT top-level literal-{@code $}
   * namesake {@code Top$Usage} extends Top uninvited — a spelling
   * matcher that mis-splits the literal-{@code $} identifier (the
   * naive {@code substring(lastIndexOf('$') + 1)} read drops the
   * "Top$" prefix and reads "Usage") would admit the unpermitted
   * edge — the false-DEFINITE direction. The spelling-set matcher
   * must reject: the entry denotes Usage, never Top$Usage.
   */
  @Test
  void literalDollarPermittedEntryMisSplitRetains() throws IOException {
    Path root = root("d01-literal-dollar-permits");
    write(root, "p/Top.java",
        "package p;\n"
            + "public sealed class Top permits Usage {\n"
            + "}\n"
            + "final class Usage extends Top {\n"
            + "}\n"
            + "class Top$Usage extends Top {\n"
            + "}\n");
    Assertions.assertFalse(
        supplierEdgeAdmits("d01-literal-dollar-permits", root,
            "p.Top$Usage", "Top"),
        "the literal-$ namesake Top$Usage is not the permitted"
            + " Usage — the mis-split spelling match must not"
            + " admit the unpermitted edge (D01)");
  }

  /**
   * Decision: the QUALIFIED nested permits entry ADMITS its permitted
   * nested subtype — assertTrue on supplierEdgeValid (D01's
   * over-reject control).
   *
   * <p>D01 (control): a sealed Top whose permits clause carries the
   * QUALIFIED nested spelling {@code Top.Nested}, with the permitted
   * final nested subtype directly extending Top — legal Java (JLS
   * 8.1.6 admits qualified entries); the spelling-set matcher must
   * match the nested prefix's render spellings, never over-reject
   * the qualified entry into a retain.
   */
  @Test
  void dottedPermittedEntryAdmits() throws IOException {
    Path root = root("d01-dotted-permits-entry");
    write(root, "p/Top.java",
        "package p;\n"
            + "public sealed class Top permits Top.Nested {\n"
            + "  public static final class Nested extends Top {\n"
            + "  }\n"
            + "}\n");
    Assertions.assertTrue(
        supplierEdgeAdmits("d01-dotted-permits-entry", root,
            "p.Top.Nested", "Top"),
        "the qualified permits entry Top.Nested denotes the nested"
            + " permitted subtype — the edge admits (D01's"
            + " over-reject control)");
  }

  /**
   * Decision: the same-file permits-omitted arm with an ILLEGAL
   * plain sibling RETAINS — assertFalse on sealedSuperinterfaceAdmits
   * (D02).
   *
   * <p>D02 (RED, the sibling sweep): a sealed interface SI OMITTING
   * the permits clause in one file with its non-sealed subtype C and
   * a PLAIN sibling also implementing SI — the plain sibling makes
   * javac reject the whole CU (a permitted subtype must carry
   * sealed/non-sealed/final/record); the inferred-permits admission
   * must sweep the same-CU siblings and retain over the error-typed
   * compilation unit, never infer-admit C in isolation. The Q17h
   * control (no plain sibling) stays the admitting twin.
   */
  @Test
  void sameFilePermitsOmittedPlainSiblingRetains() throws IOException {
    Path root = root("d02-permits-omitted-plain-sibling");
    write(root, "p/C.java",
        "package p;\n"
            + "sealed interface SI {\n"
            + "}\n"
            + "public non-sealed class C implements SI {\n"
            + "}\n"
            + "class Plain implements SI {\n"
            + "}\n");
    Assertions.assertFalse(
        sealedSuperinterfaceAdmits("d02-permits-omitted-plain-sibling",
            root, "p.C", List.of("SI")),
        "the plain same-CU sibling makes the permits-omitted"
            + " sealed hierarchy error-typed — the inferred"
            + " admission must sweep the siblings and retain (D02)");
  }

  /**
   * Decision: an implements clause on an interface header is not
   * swallowed by the extends slice — RETAINS (assertFalse on
   * hierarchyEdgesValid, D03).
   *
   * <p>D03 (RED, the extends-slice cap): {@code interface I extends
   * A implements B} — javac-rejected (JLS 9.1.4: an interface has no
   * implements clause); a slice reader that caps the extends read at
   * the clause end and drops the implements half would clear the
   * edge over the error-typed header. The extends-slice cap at the
   * top-level implements keyword must retain.
   */
  @Test
  void implementsSliceNotSwallowedByExtendsRetains() throws IOException {
    Path root = root("d03-implements-not-swallowed");
    write(root, "p/I.java",
        "package p;\n"
            + "interface A {\n"
            + "}\n"
            + "interface B {\n"
            + "}\n"
            + "public interface I extends A implements B {\n"
            + "}\n");
    Assertions.assertFalse(
        hierarchyAdmits("d03-implements-not-swallowed", root, "p.I"),
        "the interface's implements clause is javac-rejected — the"
            + " edge validation retains, never an admit over the"
            + " error-typed header (D03)");
  }

  /**
   * Decision: a WILDCARD implements entry is present-but-never-
   * admitted — assertFalse on hierarchyEdgesValid ( the facts
   * path's machinery: implementsWildcardPresent at the shape gate).
   *
   * <p> (RED): a permitted final prefix implementing the sealed
   * generic interface through a WILDCARD type argument
   * ({@code implements I<?>}) — absent the wildcard the prefix is a
   * legal admitted subtype (the fixture's ONLY defect is the
   * wildcard — javac "unexpected type"; the interface IS generic, so
   * the wildcard would be legal nested, {@code I<Box<?>>}, but is
   * illegal as the supertype's own argument); the pre-fix spelling
   * reduction strips the wildcard to "I" and the consult would
   * admit over the shape javac rejects. Re-routed:
   * the cell now drives the PRODUCTION machinery end-to-end — the
   * prefix's own facts/implements read detects the wildcard — never
   * a hand-minted {@code List.of("I<?>")} spelling no production
   * read produces.
   */
  @Test
  void wildcardArgumentImplementsEntryRetains() throws IOException {
    Path root = root("n399-wildcard-implements-entry");
    write(root, "p/I.java",
        "package p;\n"
            + "public sealed interface I<T> permits C {\n"
            + "}\n");
    write(root, "p/C.java",
        "package p;\n"
            + "public final class C implements I<?> {\n"
            + "}\n");
    Assertions.assertFalse(
        hierarchyAdmits("n399-wildcard-implements-entry", root,
            "p.C"),
        "a wildcard-carrying implements entry is present-but-"
            + "never-admitted — the edge validation retains over the"
            + " wildcard shape (#399)");
  }

  /**
   * Decision: a NESTED wildcard (under an array type argument) is
   * LEGAL Java — assertTrue on hierarchyEdgesValid (the,
   * probe w4: G&lt;G&lt;?&gt;[]&gt; compiles clean; the cell
   * wrongly pinned the over-decline as design).
   *
   * <p> only a DIRECT type-argument
   * wildcard is javac-rejected (w1/w3/w8); a wildcard nested under
   * an ARRAY element type is legal ({@code Box<?>[]} is a valid
   * type) and the depth-1 facts read must NOT flag it — the edge
   * admits.
   */
  @Test
  void nestedWildcardUnderArrayAdmits() throws IOException {
    Path root = root("n399-array-type-arg-implements");
    write(root, "p/I.java",
        "package p;\n"
            + "public sealed interface I<T> permits C {\n"
            + "}\n");
    write(root, "p/Box.java",
        "package p;\n"
            + "public interface Box<T> {\n"
            + "}\n");
    write(root, "p/C.java",
        "package p;\n"
            + "public final class C implements I<Box<?>[]> {\n"
            + "}\n");
    Assertions.assertTrue(
        hierarchyAdmits("n399-array-type-arg-implements", root,
            "p.C"),
        "a wildcard nested under an array type argument is legal"
            + " Java — the depth-1 wildcard read must not flag it"
            + " (#399 round-2)");
  }

  /**
   * Decision: a NESTED type-argument wildcard is LEGAL Java —
   * assertTrue on hierarchyEdgesValid (the union HIGH's repro,
   * probe w2: G&lt;L&lt;?&gt;&gt; compiles clean).
   *
   * <p> the recursive scan flagged
   * ANY wildcard and over-declined this legal shape; the depth-1
   * design admits it.
   */
  @Test
  void nestedWildcardArgumentAdmits() throws IOException {
    Path root = root("n399-nested-wildcard-implements");
    write(root, "p/I.java",
        "package p;\n"
            + "public sealed interface I<T> permits C {\n"
            + "}\n");
    write(root, "p/L.java",
        "package p;\n"
            + "public interface L<X> {\n"
            + "}\n");
    write(root, "p/C.java",
        "package p;\n"
            + "public final class C implements I<L<?>> {\n"
            + "}\n");
    Assertions.assertTrue(
        hierarchyAdmits("n399-nested-wildcard-implements", root,
            "p.C"),
        "a nested wildcard is legal Java — the edge admits (#399"
            + " round-2)");
  }

  /**
   * Decision: a WILDCARD extends entry is present-but-never-admitted
   * — assertFalse on hierarchyEdgesValid .
   *
   * <p> (RED): a permitted non-sealed interface extending the
   * sealed generic interface through a WILDCARD type argument
   * ({@code extends I<?>}) — absent the wildcard the prefix is a
   * legal admitted subtype; the facts-first extends read must treat
   * the wildcardPresent entry as present-but-never-admitted and
   * retain the extends half, never clear over the shape javac
   * rejects.
   */
  @Test
  void wildcardArgumentExtendsEntryRetains() throws IOException {
    Path root = root("n399-wildcard-extends-entry");
    write(root, "p/I.java",
        "package p;\n"
            + "public sealed interface I<T> permits D {\n"
            + "}\n");
    write(root, "p/D.java",
        "package p;\n"
            + "public non-sealed interface D extends I<?> {\n"
            + "}\n");
    Assertions.assertFalse(
        hierarchyAdmits("n399-wildcard-extends-entry", root, "p.D"),
        "a wildcard-carrying extends entry is present-but-never-"
            + "admitted — the extends half retains (#399)");
  }

  /**
   * Decision: a SUPERCLASS whose (javac-representation) implements
   * entry carries a wildcard makes the edge validation RETAIN —
   * assertFalse on supplierEdgeValid ('s back-edge cell).
   *
   * <p> (the back edge): an interface P extending an
   * interface S whose own supertype entry carries a WILDCARD
   * ({@code S extends I<?>}) — the cyclic guard's back-edge read
   * is the FIRST gate over S's error-typed hierarchy (the edge
   * consult's own clause read backstops the same wildcard; this
   * cell pins the END-TO-END retain over the composition, not the
   * back-edge gate in isolation). S and P share ONE file (the
   * back-edge read is the same-file consult).
   */
  @Test
  void wildcardArgumentBackEdgeRetains() throws IOException {
    Path root = root("n399-wildcard-back-edge");
    write(root, "p/I.java",
        "package p;\n"
            + "public sealed interface I<T> permits Good {\n"
            + "}\n");
    write(root, "p/Good.java",
        "package p;\n"
            + "public final class Good implements I<String> {\n"
            + "}\n");
    write(root, "p/P.java",
        "package p;\n"
            + "interface S extends I<?> {\n"
            + "}\n"
            + "public interface P extends S {\n"
            + "}\n");
    Assertions.assertFalse(
        supplierEdgeAdmits("n399-wildcard-back-edge", root, "p.P",
            "S"),
        "a superclass whose implements entry carries a wildcard is"
            + " error-typed — the back-edge read retains the edge"
            + " validation (#399)");
  }

  /**
   * Decision: a class extending and implementing the SAME resolution
   * RETAINS — assertFalse on hierarchyEdgesValid ('s shared
   * resolved-set shape, reshaped per the the).
   *
   * <p> (RED, the cross-clause duplicate): {@code class C
   * extends Base implements Base} — one declaration reached from
   * both clauses. RESHAPE receipt: the pre-reshape fixture
   * ({@code extends Iface implements Iface}, an INTERFACE extends
   * target) short-circuited at the single-name tail's kind pairing
   * BEFORE any implements consult — the dedup was never reached;
   * the extends target is now a resolvable, kind-legal CLASS so the
   * extends tail passes its gates and the implements half
   * RE-RESOLVES the same declaration and rejects. the scope
   * receipt: the retain is a COMPOSITE — the implements half's
   * KIND gate alone rejects the class-kind target, so this cell
   * cannot isolate the identity dedup (a kind-legal cross-clause
   * duplicate cannot exist: a class's extends target is class-kind,
   * its implements target interface-kind); an implementation with
   * the dedup removed still retains here. The DEDUP's own
   * discrimination lives in the multi-name extends cell below (the
   * same-clause shape where kind pairing is uniform).
   */
  @Test
  void crossClauseExtendsImplementsDuplicateRetains() throws IOException {
    Path root = root("n400-cross-clause-duplicate");
    write(root, "p/Base.java",
        "package p;\n"
            + "public class Base {\n"
            + "}\n");
    write(root, "p/C.java",
        "package p;\n"
            + "public class C extends Base implements Base {\n"
            + "}\n");
    Assertions.assertFalse(
        hierarchyAdmits("n400-cross-clause-duplicate", root, "p.C"),
        "the same resolution in both clauses is javac-rejected — the"
            + " edge validation retains, never an admit over the"
            + " repeated supertype (#400)");
  }

  /**
   * Decision: an interface multi-name extends clause resolving ONE
   * declaration twice RETAINS — assertFalse on hierarchyEdgesValid
   * ('s multi-name extends dedup).
   *
   * <p> (RED): {@code interface D extends Iface, p.Iface} — two
   * spellings, one resolved declaration; the declaration-identity
   * dedup threaded through the interface multi-name extends loop
   * must reject the repeated resolution ("repeated interface"),
   * never clear over the shape javac rejects.
   */
  @Test
  void multiNameExtendsDuplicateResolutionRetains() throws IOException {
    Path root = root("n400-multiname-extends-duplicate");
    write(root, "p/Iface.java",
        "package p;\n"
            + "public interface Iface {\n"
            + "}\n");
    write(root, "p/D.java",
        "package p;\n"
            + "public interface D extends Iface, p.Iface {\n"
            + "}\n");
    Assertions.assertFalse(
        hierarchyAdmits("n400-multiname-extends-duplicate", root,
            "p.D"),
        "the duplicate resolved supertype in the interface's"
            + " multi-name extends clause is javac-rejected — the"
            + " edge retains (#400)");
  }

  /**
   * Decision: a permits clause on an ORDINARY (non-sealed) interface
   * target RETAINS — assertFalse on sealedSuperinterfaceAdmits (
   * amendment: the interface arm's implements loop).
   *
   * <p> amendment (RED): {@code public interface I permits Child}
   * WITHOUT sealed, a plain Child implementing I — javac rejects the
   * permits clause ("invalid permits clause"); the interface arm's
   * implements loop must reject a resolved target that carries
   * permits without sealed, never clear over the error-typed
   * hierarchy.
   */
  @Test
  void permitsOnOrdinaryInterfaceOriginalShapeRetains()
      throws IOException {
    Path root = root("n400-permits-on-ordinary-interface");
    write(root, "p/I.java",
        "package p;\n"
            + "public interface I permits Child {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "public class Child implements I {\n"
            + "}\n");
    Assertions.assertFalse(
        sealedSuperinterfaceAdmits(
            "n400-permits-on-ordinary-interface", root, "p.Child",
            List.of("I")),
        "a permits clause on an ordinary interface is javac-rejected"
            + " — the implements loop retains over the error-typed"
            + " target (#400 amendment)");
  }

  /**
   * Decision: the 5043574318 original shape RETAINS — assertFalse on
   * sealedSuperinterfaceAdmits .
   *
   * <p> (RED): {@code public interface I permits Child} with no
   * sealed modifier and a plain Child implementing it — the original
   * 5043574318 shape; the permits-without-sealed reject in the
   * interface arm's implements loop must retain. A near-duplicate of
   * the amendment cell by shape — kept a SEPARATE cell because
   * the defect IDs differ (the amendment rides the dedup PR,
   * the enumerated sibling sweep).
   */
  @Test
  void permitsOnOrdinaryInterfaceRetains() throws IOException {
    Path root = root("n404-permits-ordinary-interface");
    write(root, "p/Iface.java",
        "package p;\n"
            + "public interface Iface permits Child {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "public class Child implements Iface {\n"
            + "}\n");
    Assertions.assertFalse(
        sealedSuperinterfaceAdmits("n404-permits-ordinary-interface",
            root, "p.Child", List.of("Iface")),
        "a permits clause on an ordinary interface (the 5043574318"
            + " original) is javac-rejected — the admission"
            + " retains (#404)");
  }

  /**
   * Q17bw (pin, the synthesis L3+L2 fold — the unbounded backward
   * walk, unit-pinned; 01's added cell): the wide-separated
   * {@code @ interface} spelling reads as an annotation type through
   * nearestPreKeywordTokenIsAt — 40 spaces (beyond the former
   * 32-char bound), a comment between the @ and the keyword, and
   * the contiguous fast path; the controls: an annotated PLAIN
   * interface (@Deprecated — the nearest token is the annotation's
   * argument), an empty prefix, and the registered
   * unterminated-comment residual. Even an unterminated-comment
   * unit stays parse-owned (javac recovery yields usable trees,
   * the facts arm answers ANNOTATION_TYPE) — the walk serves only
   * genuinely facts-null files, hence the direct unit pin.
   */
  @Test
  void wideSeparatedAtInterfaceWalkPins() {
    StringBuilder wide = new StringBuilder();
    for (int index = 0; index < 40; index++) {
      wide.append(' ');
    }
    Assertions.assertTrue(
        WildcardBindingUniverse.nearestPreKeywordTokenIsAt(
            "public @" + wide + "interface",
            ("public @" + wide + "interface").indexOf("interface")),
        "the 40-space @ interface spelling — beyond the former"
            + " 32-char bound — reads true (the unbounded walk)");
    Assertions.assertTrue(
        WildcardBindingUniverse.nearestPreKeywordTokenIsAt(
            "public @/* c */ interface",
            "public @/* c */ interface".indexOf("interface")),
        "a comment between the @ and the keyword strips to"
            + " whitespace — reads true");
    Assertions.assertFalse(
        WildcardBindingUniverse.nearestPreKeywordTokenIsAt(
            "@Deprecated\npublic interface",
            "@Deprecated\npublic interface".indexOf("interface")),
        "an annotated PLAIN interface — the nearest pre-keyword"
            + " token is the annotation NAME, never '@'");
    Assertions.assertFalse(
        WildcardBindingUniverse.nearestPreKeywordTokenIsAt(
            "interface", "interface".indexOf("interface")),
        "an empty prefix reads false");
    Assertions.assertFalse(
        WildcardBindingUniverse.nearestPreKeywordTokenIsAt(
            "/* unterminated @ interface",
            "/* unterminated @ interface".indexOf("interface")),
        "a prefix inside an unterminated comment strips to"
            + " whitespace — the receipted fail-open residual");
  }

  /**
   * Decision: a present implements clause whose entries are ALL
   * non-extractable parses CLEAN and RETAINS — assertFalse on
   * hierarchyEdgesValid (the; probe:
   * {@code class C implements I<?>[]} reads "unexpected type" with
   * parseErrorsInHeader == 0 — the rejection is attribution-time, so
   * only the presentButEmptyImplementsEitherLane facts arm catches
   * it).
   */
  @Test
  void presentButEmptyNonExtractableRetains() throws IOException {
    Path root = root("r5-present-empty-nonextractable");
    write(root, "p/I.java",
        "package p;\n"
            + "public interface I<T> {\n"
            + "}\n");
    write(root, "p/C.java",
        "package p;\n"
            + "public final class C implements I<?>[] {\n"
            + "}\n");
    Assertions.assertFalse(
        hierarchyAdmits("r5-present-empty-nonextractable", root,
            "p.C"),
        "the attribution-time-rejected implements shape parses clean —"
            + " the present-empty facts gate retains, never a clear"
            + " over the illegal hierarchy");
  }

  /**
   * Decision: an ERROR-TYPED sibling (a never-admitted entry in its
   * kind-paired clause) REJECTS the permits-omitted sweep — assertFalse
   * on sealedSuperinterfaceAdmits (+ D02: the array sibling is
   * javac-rejected with the whole CU; the sweep must reject over it,
   * never silently exclude it and infer-admit over the live sibling).
   */
  @Test
  void sameFilePermitsOmittedArraySiblingRetains() throws IOException {
    Path root = root("d02-permits-omitted-array-sibling");
    write(root, "p/C.java",
        "package p;\n"
            + "sealed interface SI {\n"
            + "}\n"
            + "public non-sealed class C implements SI {\n"
            + "}\n"
            + "class Sib implements SI[] {\n"
            + "}\n");
    Assertions.assertFalse(
        sealedSuperinterfaceAdmits("d02-permits-omitted-array-sibling",
            root, "p.C", List.of("SI")),
        "the array sibling makes the permits-omitted CU error-typed —"
            + " the sweep must reject over the never-admitted entry,"
            + " never exclude the sibling and admit C in isolation");
  }

  /**
   * Decision: an implements TARGET whose own supertype clause carries a
   * never-admitted entry REJECTS the consult — assertFalse on
   * hierarchyEdgesValid ( target-side: the implements lane never
   * runs the cyclic back-edge consult the extends half uses, so the
   * target's own error-typed clause is gated HERE; `interface S extends
   * I<?>` is parse-clean, attribution-rejected).
   */
  @Test
  void implementsTargetWithNeverAdmittedClauseRetains()
      throws IOException {
    Path root = root("r10-target-never-admitted");
    write(root, "p/I.java",
        "package p;\n"
            + "public interface I {\n"
            + "}\n");
    write(root, "p/S.java",
        "package p;\n"
            + "public interface S extends I<?> {\n"
            + "}\n");
    write(root, "p/Good.java",
        "package p;\n"
            + "public interface Good {\n"
            + "}\n");
    write(root, "p/C.java",
        "package p;\n"
            + "public class C implements Good, S {\n"
            + "}\n");
    Assertions.assertFalse(
        hierarchyAdmits("r10-target-never-admitted", root, "p.C"),
        "an implements target whose own clause is javac-rejected"
            + " makes the hierarchy error-typed — the consult"
            + " retains, never a clear over the rejected source");
  }

  /**
   * Decision: the inherited arm admits a LEGAL non-sealed prefix over
   * a SEALED superclass — assertTrue on onDemandSupplierPresent
   * (the; probe: the shape compiles clean; the
   * gate hardcoded sealedSuperclassPresent=false and
   * false-retained it — this cell is the discriminator 
   * fix shipped without).
   */
  @Test
  void inheritedArmNonSealedOverSealedAdmits() throws IOException {
    Path root = root("r5-inherited-nonsealed-over-sealed");
    write(root, "p/S.java",
        "package p;\n"
            + "public sealed class S permits C {\n"
            + "  public static class X { }\n"
            + "}\n");
    write(root, "p/C.java",
        "package p;\n"
            + "public non-sealed class C extends S {\n"
            + "}\n");
    SourceMetadataScanner scanner =
        scanner("r5-inherited-nonsealed-over-sealed", root);
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("p.C").orElseThrow();
    // the boolean CANNOT discriminate the flag fix
    // at predicate level (true) over this
    // legal shape and the fix supplies (true); the observable
    // difference rides the REASON channel (S2b-1's seam cells, the
    // q17x UNPROVABLE-vs-PROVEN family). The cell pins the CORRECT
    // post-fix behavior so a regression to a CLEAR (false) fires.
    Assertions.assertTrue(
        WildcardBindingSuppliers.onDemandSupplierPresent(scanner, file,
            "p.C", "X", true, null),
        "the legal non-sealed-over-sealed inherited shape supplies —"
            + " the F1 fold admits (the real flag, probes-round5/i1)");
  }

  /**
   * Decision: the inherited arm RETAINS a non-sealed prefix over an
   * ORDINARY superclass — assertTrue on onDemandSupplierPresent
   * (the retain observable: a non-sealed declaration with no sealed
   * supertype is javac-rejected source, so the consult retains,
   * never a clear). The boolean cannot discriminate the
   * sealedSuperclassPresent wiring at predicate level — the
   * reason-channel seam (S2b-1) owns that discrimination; this
   * cell pins the correct post-fix behavior so a regression to a
   * clear (false) fires.
   */
  @Test
  void inheritedArmNonSealedOverOrdinaryRetains() throws IOException {
    Path root = root("r5-inherited-nonsealed-over-ordinary");
    write(root, "p/S.java",
        "package p;\n"
            + "public class S {\n"
            + "  public static class X { }\n"
            + "}\n");
    write(root, "p/C.java",
        "package p;\n"
            + "public non-sealed class C extends S {\n"
            + "}\n");
    SourceMetadataScanner scanner =
        scanner("r5-inherited-nonsealed-over-ordinary", root);
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("p.C").orElseThrow();
    Assertions.assertTrue(
        WildcardBindingSuppliers.onDemandSupplierPresent(scanner, file,
            "p.C", "X", true, null),
        "the non-sealed-over-ordinary shape is javac-rejected — the"
            + " consult RETAINS (supplier-unknown), never a clear"
            + " (false) over the illegal hierarchy");
  }

  /**
   * Decision: an ARRAY entry in the extends clause RETAINS — assertFalse
   * on hierarchyEdgesValid ( an array type is javac-rejected in
   * every supertype position at attribution time; the entry must read
   * present-but-never-admitted, never dropped behind a live sibling).
   *
   * <p>The plain-array-with-sibling shape: `extends A[], B` parses
   * clean (the rejection is attribution-time), so the parse-error gate
   * never fires; a reader that silently drops the array entry admits
   * over the sibling.
   */
  @Test
  void interfaceExtendsWithPlainArrayRetains() throws IOException {
    Path root = root("r6a-extends-plain-array");
    write(root, "p/A.java",
        "package p;\n"
            + "public interface A {\n"
            + "}\n");
    write(root, "p/B.java",
        "package p;\n"
            + "public interface B {\n"
            + "}\n");
    write(root, "p/I.java",
        "package p;\n"
            + "public interface I extends A[], B {\n"
            + "}\n");
    Assertions.assertFalse(
        hierarchyAdmits("r6a-extends-plain-array", root, "p.I"),
        "an array supertype entry is javac-rejected source — the"
            + " clause must retain, never admit over the sibling");
  }

  /**
   * Decision: a WILDCARD-UNDER-ARRAY extends entry RETAINS — assertFalse
   * on hierarchyEdgesValid ( `A<?>[]` is attribution-rejected; the
   * wildcard never reaches the wildcard scan because the array wraps
   * it — the entry is never-admitted by its array shape alone).
   */
  @Test
  void interfaceExtendsWithWildcardUnderArrayRetains() throws IOException {
    Path root = root("r6a-extends-wildcard-array");
    write(root, "p/A.java",
        "package p;\n"
            + "public interface A {\n"
            + "}\n");
    write(root, "p/B.java",
        "package p;\n"
            + "public interface B {\n"
            + "}\n");
    write(root, "p/I.java",
        "package p;\n"
            + "public interface I extends A<?>[], B {\n"
            + "}\n");
    Assertions.assertFalse(
        hierarchyAdmits("r6a-extends-wildcard-array", root, "p.I"),
        "a wildcard-under-array supertype entry is javac-rejected"
            + " source — the clause must retain, never admit over"
            + " the sibling");
  }

  /**
   * Decision: a CLASS with an ARRAY implements entry RETAINS —
   * assertFalse on hierarchyEdgesValid ( `implements I[], J` is
   * attribution-rejected; the array entry must read present-but-never-
   * admitted, never dropped behind the live J).
   */
  @Test
  void classImplementsPlainArrayWithSiblingRetains() throws IOException {
    Path root = root("r6a-implements-plain-array");
    write(root, "p/I.java",
        "package p;\n"
            + "public interface I {\n"
            + "}\n");
    write(root, "p/J.java",
        "package p;\n"
            + "public interface J {\n"
            + "}\n");
    write(root, "p/C.java",
        "package p;\n"
            + "public class C implements I[], J {\n"
            + "}\n");
    Assertions.assertFalse(
        hierarchyAdmits("r6a-implements-plain-array", root, "p.C"),
        "an array implements entry is javac-rejected source — the"
            + " consult must retain, never clear over the sibling");
  }

  /**
   * Decision: a WILDCARD-UNDER-ARRAY implements entry RETAINS (the
   * regression pin — the belt-and-braces textual ?-scan retains this
   * shape today; the facts-lane gate must keep it retained,).
   */
  @Test
  void classImplementsWildcardUnderArrayRetains() throws IOException {
    Path root = root("r6a-implements-wildcard-array");
    write(root, "p/I.java",
        "package p;\n"
            + "public interface I {\n"
            + "}\n");
    write(root, "p/J.java",
        "package p;\n"
            + "public interface J {\n"
            + "}\n");
    write(root, "p/C.java",
        "package p;\n"
            + "public class C implements I<?>[], J {\n"
            + "}\n");
    Assertions.assertFalse(
        hierarchyAdmits("r6a-implements-wildcard-array", root, "p.C"),
        "a wildcard-under-array implements entry is javac-rejected"
            + " source — the consult retains (the textual ?-scan and"
            + " the facts-lane gate agree)");
  }

  /**
   * Decision: a QUALIFIED wildcard implements entry beside a live
   * sibling RETAINS — assertFalse on hierarchyEdgesValid (
   * `implements Good, p.G<?>` — the qualified spelling is EXTRACTABLE
   * and wildcardPresent, so the never-admitted gate fires; the entry
   * never drops silently behind the sibling).
   */
  @Test
  void qualifiedWildcardImplementsWithSiblingRetains()
      throws IOException {
    Path root = root("r6a-qualified-wildcard-implements");
    write(root, "p/G.java",
        "package p;\n"
            + "public interface G<T> {\n"
            + "}\n");
    write(root, "p/Good.java",
        "package p;\n"
            + "public interface Good {\n"
            + "}\n");
    write(root, "p/C.java",
        "package p;\n"
            + "public class C implements Good, p.G<?> {\n"
            + "}\n");
    Assertions.assertFalse(
        hierarchyAdmits("r6a-qualified-wildcard-implements", root,
            "p.C"),
        "a qualified wildcard entry is javac-rejected source — the"
            + " never-admitted gate fires over the extracted"
            + " spelling, never a clear over the sibling");
  }

  /**
   * Decision: a wildcard under a PARAMETERIZED QUALIFIER beside a
   * live sibling RETAINS — assertFalse on hierarchyEdgesValid (
   * `implements Good, Outer<String>.Inner<?>` — cleanNameTree strips
   * the qualifier's arguments and the entry is EXTRACTABLE with
   * wildcardPresent, so the gate fires).
   */
  @Test
  void parameterizedQualifierWildcardImplementsRetains()
      throws IOException {
    Path root = root("r6a-parameterized-qualifier-wildcard");
    write(root, "p/Outer.java",
        "package p;\n"
            + "public class Outer<X> {\n"
            + "  public interface Inner<T> {\n"
            + "  }\n"
            + "}\n");
    write(root, "p/Good.java",
        "package p;\n"
            + "public interface Good {\n"
            + "}\n");
    write(root, "p/C.java",
        "package p;\n"
            + "public class C implements Good, Outer<String>.Inner<?> {\n"
            + "}\n");
    Assertions.assertFalse(
        hierarchyAdmits("r6a-parameterized-qualifier-wildcard", root,
            "p.C"),
        "a parameterized-qualifier wildcard entry is javac-rejected"
            + " source — the gate fires, never a clear over the"
            + " sibling");
  }

  // ------------------------------------------------------------------
  // The declaration-scope superclass arm, the literal-$ spelling
  // family, and the cross-package named-module permits arm. Every
  // shape is probe-pinned under the pinned Temurin 17.0.21.1+2
  // (cr1-probe.sh: C1-C6, B1-B4c, A1-A5).
  // ------------------------------------------------------------------

  /**
   * Decision: a public Child extending a PRIVATE nested Base in the
   * same top-level body ADMITS — assertTrue on hierarchyEdgesValid
   * (probed C1: private access spans the whole enclosing top-level
   * body, JLS 6.6.1; the import-scope helper the gate reused rejects
   * every private type, retaining this legal edge — the CR thread
   * r5075303194).
   */
  @Test
  void privateNestedSuperclassSameFileAdmits() throws IOException {
    Path root = root("cr2-private-nested-superclass");
    write(root, "p/Outer.java",
        "package p;\n"
            + "public class Outer {\n"
            + "  private static class Base {}\n"
            + "  public static class Child extends Base {}\n"
            + "}\n");
    Assertions.assertTrue(
        hierarchyAdmits("cr2-private-nested-superclass", root,
            "p.Outer.Child"),
        "a private nested superclass is accessible within the same"
            + " top-level body (JLS 6.6.1, probed C1) — the"
            + " declaration-scope arm admits, never the import-scope"
            + " retain");
  }

  /**
   * Decision: the sibling-BRANCH shape — Child in one branch of Outer,
   * private Base inside the sibling branch Mid — ADMITS (probed C2:
   * JLS 6.6.1 grants the whole TOP-LEVEL body, not just the same
   * enclosing class; C6 extends it through a private enclosing
   * level). Pinned at the direct gate predicate — the fixture's
   * qualified extends clause abstains at the clause resolution
   * (the registered T-6 head-qualification residual), so the
   * end-to-end predicate cannot reach the accessibility gate on
   * this shape.
   */
  @Test
  void siblingBranchPrivateSuperclassAdmits() throws IOException {
    Path root = root("cr2-sibling-branch-private");
    write(root, "p/Outer.java",
        "package p;\n"
            + "public class Outer {\n"
            + "  static class Mid {\n"
            + "    private static class Base {}\n"
            + "  }\n"
            + "  public static class Child extends Mid.Base {}\n"
            + "}\n");
    Assertions.assertTrue(
        inheritedGatesAdmit("cr2-sibling-branch-private", root,
            "p.Outer.Child", "p.Outer.Mid.Base"),
        "a private Base inside sibling Mid is accessible from"
            + " Child's extends site anywhere in the same top-level"
            + " body (probed C2) — the declaration-scope arm admits");
  }

  /**
   * Decision: a chain-private ENCLOSING level — private static Mid,
   * public Base nested inside it, Child extending Mid.Base from a
   * sibling branch — ADMITS (probed C6). STATIC members required: the
   * non-static variant is javac-rejected by the 8.1.3
   * enclosing-instance rule, not access — a different failure mode
   * this cell must not depend on.
   */
  @Test
  void chainPrivateEnclosingSuperclassAdmits() throws IOException {
    Path root = root("cr2-chain-private-enclosing");
    write(root, "p/Outer.java",
        "package p;\n"
            + "public class Outer {\n"
            + "  private static class Mid {\n"
            + "    public static class Base {}\n"
            + "  }\n"
            + "  public static class Child extends Mid.Base {}\n"
            + "}\n");
    Assertions.assertTrue(
        inheritedGatesAdmit("cr2-chain-private-enclosing", root,
            "p.Outer.Child", "p.Outer.Mid.Base"),
        "the private Mid qualifier is accessible throughout Outer's"
            + " body (probed C6) — the declaration-scope arm admits"
            + " through the private enclosing level");
  }

  /**
   * Decision: a DIFFERENT top-level body's private Base — same FILE,
   * different top-level declaration — RETAINS (probed C3: javac
   * "Base has private access in A"; the top-level-body scope ends at
   * A's body). Control: passes before and after the fix.
   * FIXTURE RECEIPT (CR4 n=20, the Fixtures-Are-Java split): the
   * pre-CR4 fixture declared the pair in AB.java where javac rejects
   * the CU at the FILENAME rule first ("class B is public, should
   * be declared in a file named B.java") — before the C3
   * accessibility error this cell pins, so the assertFalse could
   * pass for the wrong reason. The split (one file named after its
   * single public type) keeps the same-file different-top-level
   * shape IS the C3 pin and makes the accessibility error the CU's
   * only defect (javac-probed: exactly one error).
   */
  @Test
  void crossTopLevelPrivateSuperclassRetains() throws IOException {
    Path root = root("cr2-cross-toplevel-private");
    write(root, "p/B.java",
        "package p;\n"
            + "class A { private static class Base {} }\n"
            + "public class B extends A.Base {}\n");
    Assertions.assertFalse(
        hierarchyAdmits("cr2-cross-toplevel-private", root, "p.B"),
        "a private member of a DIFFERENT top-level body is not"
            + " accessible at B's extends site (probed C3) — the"
            + " declaration-scope arm never fires, the import-scope"
            + " walk retains");
  }

  /**
   * Decision: a cross-FILE private nested superclass RETAINS (probed
   * C4: javac "Base has private access in A" — the declaration-scope
   * arm is same-file by construction). Control: passes before and
   * after. Mechanism note (the fresh-eyes CR2 pass): the fixture's
   * cross-file QUALIFIED head may abstain at the resolution consult
   * first (the registered T-6 cross-file-head residual) — the retain
   * then fires at the A6 abstention rather than the accessibility
   * gate; the outcome is the control either way (the same-file-head
   * counterpart crossTopLevelPrivateSuperclassRetains pins the gate
   * itself).
   */
  @Test
  void crossFilePrivateNestedSuperclassRetains() throws IOException {
    Path root = root("cr2-cross-file-private");
    write(root, "p/A.java",
        "package p;\n"
            + "public class A { private static class Base {} }\n");
    write(root, "p/B.java",
        "package p;\n"
            + "public class B extends A.Base {}\n");
    Assertions.assertFalse(
        hierarchyAdmits("cr2-cross-file-private", root, "p.B"),
        "a private nested superclass in another file is never"
            + " accessible (probed C4) — the gate retains");
  }

  /**
   * Decision: a Child with a PRIVATE Path member over the legal
   * private-superclass edge still retains the supplier — assertFalse
   * on onDemandSupplierPresent (the CR thread's guard: once the
   * superclass edge admits, the MEMBER-level importableToImporter
   * check must still exclude the private member — the exclusion
   * moves from the broken edge gate to the member gate it always
   * owned). RED at head: the broken edge gate retains first.
   */
  @Test
  void privatePathMemberOverValidEdgeRetains() throws IOException {
    Path root = root("cr2-private-path-member");
    write(root, "p/Outer.java",
        "package p;\n"
            + "public class Outer {\n"
            + "  private static class Base {}\n"
            + "  public static class Child extends Base {\n"
            + "    private static class Path {}\n"
            + "  }\n"
            + "}\n");
    SourceMetadataScanner scan =
        scanner("cr2-private-path-member", root);
    SourceMetadataScannerState.SourceFile file =
        scan.sourceFile("p.Outer").orElseThrow();
    Assertions.assertFalse(
        WildcardBindingSuppliers.onDemandSupplierPresent(scan, file,
            "p.Outer.Child", "Path", true, null),
        "the superclass edge now admits (C1), so the private Path"
            + " member must be excluded by the MEMBER accessibility"
            + " check — the consult clears (no supplier), never a"
            + " retain riding the edge gate");
  }

  /**
   * Decision: a literal-$ permits entry ADMITS — assertTrue on
   * hierarchyEdgesValid (probed B1: `permits p.C$X` is the canonical
   * qualified spelling of the top-level C$X; the old blanket
   * replace('$','.') mangled it to p.C.X and retained the legal edge
   * — the CR thread r5075303210). RED at head.
   */
  @Test
  void literalDollarPermitsEntryAdmits() throws IOException {
    Path root = root("cr2-literal-dollar-permits");
    write(root, "p/Base.java",
        "package p;\n"
            + "public sealed class Base permits p.C$X {}\n");
    write(root, "p/C$X.java",
        "package p;\n"
            + "public final class C$X extends Base {}\n");
    Assertions.assertTrue(
        hierarchyAdmits("cr2-literal-dollar-permits", root, "p.C$X"),
        "the qualified permits entry p.C$X names the top-level C$X"
            + " (probed B1) — the identity-based dotted spelling"
            + " preserves the literal $, the edge admits");
  }

  /**
   * Decision: the NESTED literal-$ shape — permits p.Outer$Mid.Inner
   * (literal $ in the outer identifier, dot at the nesting join) —
   * ADMITS (probed B4b; the mangled p.Outer.Mid.Inner is javac
   * "inaccessible", probed B4c). RED at head.
   */
  @Test
  void literalDollarNestedPermitsEntryAdmits() throws IOException {
    Path root = root("cr2-literal-dollar-nested-permits");
    write(root, "p/Base.java",
        "package p;\n"
            + "public sealed interface Base permits p.Outer$Mid.Inner"
            + " {}\n");
    write(root, "p/Outer$Mid.java",
        "package p;\n"
            + "public class Outer$Mid {\n"
            + "  public static final class Inner implements Base {}\n"
            + "}\n");
    Assertions.assertTrue(
        hierarchyAdmits("cr2-literal-dollar-nested-permits", root,
            "p.Outer$Mid.Inner"),
        "the entry preserves the literal $ of Outer$Mid and converts"
            + " only the nesting join (probed B4b) — the edge"
            + " admits");
  }

  /**
   * Decision: the MANGLED spelling `permits p.C.X` over the
   * top-level C$X RETAINS — assertFalse (probed B2: javac "C$X is
   * not visible"). RED at head in the ADMIT direction: the old
   * matcher's own mangled form equaled the mangled entry and
   * FALSE-ADMITTED over javac-rejected source — the primary bug
   * class; the identity-based spellings close it.
   */
  @Test
  void mangledLiteralDollarPermitsRetains() throws IOException {
    Path root = root("cr2-mangled-literal-dollar");
    write(root, "p/Base.java",
        "package p;\n"
            + "public sealed class Base permits p.C.X {}\n");
    write(root, "p/C$X.java",
        "package p;\n"
            + "public final class C$X extends Base {}\n");
    Assertions.assertFalse(
        hierarchyAdmits("cr2-mangled-literal-dollar", root, "p.C$X"),
        "the mangled entry p.C.X names NOTHING (probed B2) — the"
            + " identity-based spellings never match it, the edge"
            + " retains; the old mangle-matches-mangle admit is the"
            + " closed false-DEFINITE");
  }

  /**
   * Decision: a cross-package permits entry in a NAMED module
   * ADMITS — assertTrue on the direct gate predicate (probed A1:
   * with module-info.java the cross-package permits is legal Java;
   * unnamed-module javac: "class Base in unnamed module cannot
   * extend a sealed class in a different package", probed A2 — the
   * CR thread r5075433023). RED at head: the doubly-prepended
   * canonical (q.q.Child) matched nothing legal.
   *
   * <p>REGISTERED RESIDUAL: the end-to-end hierarchyEdgesValid form
   * of this shape additionally needs the QUALIFIED cross-package
   * extends clause to RESOLVE — the supplier lane's resolution
   * consult is same-package-scoped (the pre-existing rung-3/5
   * boundary; the A6 abstention retains first). The cell pins the
   * permits matcher and the named-module gate through the direct
   * gate predicate, matching the production consult's own
   * resolution-produced inputs.
   */
  @Test
  void crossPackagePermitsNamedModuleAdmits() throws IOException {
    Path root = root("cr2-cross-package-named-module");
    write(root, "module-info.java",
        "module m {\n"
            + "  exports p;\n"
            + "  exports q;\n"
            + "}\n");
    write(root, "p/Base.java",
        "package p;\n"
            + "public sealed class Base permits q.Child {}\n");
    write(root, "q/Child.java",
        "package q;\n"
            + "public final class Child extends p.Base {}\n");
    Assertions.assertTrue(
        inheritedGatesAdmit("cr2-cross-package-named-module", root,
            "q.Child", "p.Base"),
        "a named module's cross-package permits entry q.Child is"
            + " legal (probed A1) — the qualified spelling matches"
            + " under the named-module gate, never the doubled"
            + " package");
  }

  /**
   * Decision: the SAME cross-package shape WITHOUT module-info.java
   * RETAINS — the module gate's descriptor check pins the retain
   * (probed A2: the unnamed-module reject is javac's own error; the
   * bot's warning: never simply drop the package). Pinned at the
   * direct gate predicate so the retain fires AT the module gate
   * (the end-to-end predicate retains earlier at the qualified-clause
   * resolution abstention).
   */
  @Test
  void crossPackagePermitsUnnamedModuleRetains() throws IOException {
    Path root = root("cr2-cross-package-unnamed");
    write(root, "p/Base.java",
        "package p;\n"
            + "public sealed class Base permits q.Child {}\n");
    write(root, "q/Child.java",
        "package q;\n"
            + "public final class Child extends p.Base {}\n");
    Assertions.assertFalse(
        inheritedGatesAdmit("cr2-cross-package-unnamed", root, "q.Child",
            "p.Base"),
        "the unnamed-module cross-package permits is javac-rejected"
            + " (probed A2) — the named-module gate retains");
  }

  /**
   * Decision: a cross-package SIMPLE entry (permits Child) RETAINS
   * even in a named module — a simple entry's stage-1 resolution is
   * same-package-exhaustive (probed A5: javac "cannot find symbol");
   * the single-type-import reading for simple entries is the
   * consult's registered residual (retain direction). Pinned at the
   * direct gate predicate.
   */
  @Test
  void crossPackageSimpleEntryRetains() throws IOException {
    Path root = root("cr2-cross-package-simple-entry");
    write(root, "module-info.java",
        "module m {\n"
            + "  exports p;\n"
            + "  exports q;\n"
            + "}\n");
    write(root, "p/Base.java",
        "package p;\n"
            + "public sealed class Base permits Child {}\n");
    write(root, "q/Child.java",
        "package q;\n"
            + "public final class Child extends p.Base {}\n");
    Assertions.assertFalse(
        inheritedGatesAdmit("cr2-cross-package-simple-entry", root,
            "q.Child", "p.Base"),
        "the simple spelling never admits cross-package (probed A5)"
            + " — the same-package scan is exhaustive for simple"
            + " names, the entry never resolves");
  }

  /**
   * Decision: a DEFAULT-PACKAGE sealed supertype cross-package
   * RETAINS even with module-info.java at the root — assertFalse on
   * the direct gate predicate (JLS 7.4.2: the unnamed package cannot
   * belong to a named module; javac rejects default-package
   * cross-references unconditionally). Control: passes before and
   * after.
   */
  @Test
  void blankSuperPackageCrossPackagePermitsRetains()
      throws IOException {
    Path root = root("cr2-blank-super-package");
    write(root, "module-info.java",
        "module m {\n"
            + "  exports q;\n"
            + "}\n");
    write(root, "Sealed.java",
        "public sealed class Sealed permits q.Child {}\n");
    write(root, "q/Child.java",
        "package q;\n"
            + "public final class Child extends Sealed {}\n");
    Assertions.assertFalse(
        inheritedGatesAdmit("cr2-blank-super-package", root, "q.Child",
            "Sealed"),
        "a default-package sealed supertype cannot be permitted"
            + " cross-package (the unnamed package joins no module)"
            + " — the blank-SUPER exclusion retains");
  }

  /**
   * Decision: a cross-ROOT cross-package permits shape RETAINS even
   * when the supertype's root carries module-info.java — the module
   * gate's SAME-GOVERNING-ROOT conjunct pins the retain
   * (same-compilation identity is unprovable across declared roots).
   * Pinned at the direct gate predicate over BOTH resolved
   * declarations (the end-to-end predicate retains earlier at the
   * qualified-clause resolution abstention).
   */
  @Test
  void crossRootPermitsRetains() throws IOException {
    Path first = root("cr2-cross-root-first");
    Path second = root("cr2-cross-root-second");
    write(first, "module-info.java",
        "module m {\n"
            + "  exports p;\n"
            + "  exports q;\n"
            + "}\n");
    write(first, "p/Base.java",
        "package p;\n"
            + "public sealed class Base permits q.Child {}\n");
    write(second, "q/Child.java",
        "package q;\n"
            + "public final class Child extends p.Base {}\n");
    SourceMetadataScanner scan =
        twoRootScanner("cr2-cross-root", first, second);
    WildcardBindingUniverse.ResolvedType prefix =
        WildcardBindingUniverse.resolveDotted(scan, "q.Child");
    Assertions.assertNotNull(prefix,
        "the fixture's prefix must resolve uniquely: q.Child");
    WildcardBindingUniverse.ResolvedType supertype =
        WildcardBindingUniverse.resolveDotted(scan, "p.Base");
    Assertions.assertNotNull(supertype,
        "the fixture's supertype must resolve uniquely: p.Base");
    Assertions.assertFalse(
        WildcardBindingSuppliers.inheritedEdgeGatesValid(scan, prefix,
            supertype, new HashSet<>()),
        "the supertype and prefix resolve through DIFFERENT declared"
            + " roots — the same-named-module reading is unprovable"
            + " and the cross-package arm retains");
  }

  /**
   * Decision: an UNRESOLVABLE sibling entry RETAINS the supplier —
   * assertFalse on the direct gate predicate (probed D1 under the
   * pinned 17.0.21.1+2: `permits q.Child, q.Missing` draws "cannot
   * find symbol" + "invalid permits clause" — javac invalidates the
   * WHOLE hierarchy, so a supplier clear over it is a false
   * DEFINITE). Every entry must resolve to a direct subtype.
   */
  @Test
  void unresolvablePermitsEntryRetains() throws IOException {
    Path root = root("cr3-unresolvable-entry");
    write(root, "module-info.java",
        "module m {\n"
            + "  exports p;\n"
            + "  exports q;\n"
            + "}\n");
    write(root, "p/Base.java",
        "package p;\n"
            + "public sealed class Base permits q.Child, q.Missing"
            + " {}\n");
    write(root, "q/Child.java",
        "package q;\n"
            + "public final class Child extends p.Base {}\n");
    Assertions.assertFalse(
        inheritedGatesAdmit("cr3-unresolvable-entry", root, "q.Child",
            "p.Base"),
        "the unresolvable q.Missing entry makes the whole permits"
            + " list javac-invalid (probed) — the consult retains,"
            + " never a clear over the rejected hierarchy");
  }

  /**
   * Decision: a SHADOWED package qualifier RETAINS the supplier —
   * assertFalse (probed D2: package p declares a type q, so the
   * qualified entry `q.Child` names p.q.Child per JLS 6.5.2 — the
   * top-level q.Child draws "not listed in its permits clause").
   * The entry must resolve to THE PREFIX declaration, never match
   * its spelling.
   */
  @Test
  void shadowedPackageQualifierEntryRetains() throws IOException {
    Path root = root("cr3-shadowed-qualifier");
    write(root, "module-info.java",
        "module m {\n"
            + "  exports p;\n"
            + "  exports q;\n"
            + "}\n");
    write(root, "p/q.java",
        "package p;\n"
            + "public class q {\n"
            + "  public static class Child {}\n"
            + "}\n");
    write(root, "p/Base.java",
        "package p;\n"
            + "public sealed class Base permits q.Child {}\n");
    write(root, "q/Child.java",
        "package q;\n"
            + "public final class Child extends p.Base {}\n");
    Assertions.assertFalse(
        inheritedGatesAdmit("cr3-shadowed-qualifier", root, "q.Child",
            "p.Base"),
        "the entry q.Child names the SHADOWED p.q.Child (JLS 6.5.2,"
            + " probed) — the top-level q.Child is not listed and the"
            + " consult retains, never the text-match admit");
  }

  /**
   * Decision: the LEGAL shadowing shape ADMITS — assertTrue (probed
   * D2b: with p.q.Child extending Base, the entry `q.Child` legally
   * permits the NESTED p.q.Child — the shadowing redirect is
   * resolution, not rejection). Control: pins the identity consult
   * against over-retain.
   */
  @Test
  void shadowedNestedPermitsEntryAdmits() throws IOException {
    Path root = root("cr3-shadowed-nested");
    write(root, "module-info.java",
        "module m {\n"
            + "  exports p;\n"
            + "}\n");
    write(root, "p/q.java",
        "package p;\n"
            + "public class q {\n"
            + "  public static final class Child extends p.Base {}\n"
            + "}\n");
    write(root, "p/Base.java",
        "package p;\n"
            + "public sealed class Base permits q.Child {}\n");
    Assertions.assertTrue(
        inheritedGatesAdmit("cr3-shadowed-nested", root, "p.q.Child",
            "p.Base"),
        "the entry q.Child legally names the nested p.q.Child"
            + " (probed) — the identity consult resolves the shadowed"
            + " declaration and admits the permitted edge");
  }

  /**
   * Decision: DUPLICATE entries resolving to one declaration RETAIN
   * — assertFalse (probed D3: `permits Child, p.Child` draws
   * "invalid permits clause" — both spellings resolve to the same
   * declaration and javac rejects the list). The identity dedup
   * mirrors the occurrence lane's r11 discipline.
   */
  @Test
  void duplicatePermitsEntriesRetains() throws IOException {
    Path root = root("cr3-duplicate-entries");
    write(root, "p/Base.java",
        "package p;\n"
            + "public sealed class Base permits Child, p.Child {}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "public final class Child extends Base {}\n");
    Assertions.assertFalse(
        inheritedGatesAdmit("cr3-duplicate-entries", root, "p.Child",
            "p.Base"),
        "two spellings resolving to ONE declaration are javac-rejected"
            + " (probed) — the identity dedup retains, never the"
            + " first-match admit");
  }

  /**
   * Decision: a SINGLE-TYPE IMPORT shadowing the entry's first
   * qualifier RETAINS the supplier — assertFalse (probed F1: with
   * `import other.q;`, the entry `q.Child` names other.q.Child per
   * JLS 6.5.2 — the imported type outranks the package, and the
   * top-level q.Child draws "not listed in its permits clause").
   * The package reading is UNAVAILABLE behind an import — retain.
   */
  @Test
  void importShadowedQualifierEntryRetains() throws IOException {
    Path root = root("cr3-import-shadowed");
    write(root, "module-info.java",
        "module m {\n"
            + "  exports p;\n"
            + "  exports q;\n"
            + "}\n");
    write(root, "other/q.java",
        "package other;\n"
            + "public class q {\n"
            + "  public static class Child {}\n"
            + "}\n");
    write(root, "p/Base.java",
        "package p;\n"
            + "import other.q;\n"
            + "public sealed class Base permits q.Child {}\n");
    write(root, "q/Child.java",
        "package q;\n"
            + "public final class Child extends p.Base {}\n");
    Assertions.assertFalse(
        inheritedGatesAdmit("cr3-import-shadowed", root, "q.Child",
            "p.Base"),
        "the imported other.q outranks the package q (JLS 6.5.2,"
            + " probed) — the entry names other.q.Child and the"
            + " consult retains, never the package-reading admit");
  }

  /**
   * Decision: a cross-package PACKAGE-PRIVATE permitted subtype
   * RETAINS — assertFalse (probed F2: javac "Child is not public in
   * q; cannot be accessed from outside package" — the permits
   * clause requires the entry to be accessible from the SEALED
   * type's package; the supplier-lane edge gates check the reverse
   * direction only).
   */
  @Test
  void packagePrivateCrossPackagePermitsRetains() throws IOException {
    Path root = root("cr3-package-private");
    write(root, "module-info.java",
        "module m {\n"
            + "  exports p;\n"
            + "  exports q;\n"
            + "}\n");
    write(root, "p/Base.java",
        "package p;\n"
            + "public sealed class Base permits q.Child {}\n");
    write(root, "q/Child.java",
        "package q;\n"
            + "final class Child extends p.Base {}\n");
    Assertions.assertFalse(
        inheritedGatesAdmit("cr3-package-private", root, "q.Child",
            "p.Base"),
        "a package-private cross-package permitted subtype is"
            + " javac-inaccessible from the sealed type's package"
            + " (probed F2) — the accessibility component retains,"
            + " never the valid-by-context admit");
  }

  /**
   * Decision: a SAME-PACKAGE type named like the entry's first
   * qualifier RETAINS — assertFalse (probed G2: with p.q declared
   * and NO nested Child, `permits q.Child` draws "cannot find
   * symbol" — the qualifier resolves to the in-scope p.q and the
   * package reading is unavailable, whatever the member's
   * existence).
   */
  @Test
  void samePackageQualifierTypeWithoutMemberRetains()
      throws IOException {
    Path root = root("cr3-qualifier-without-member");
    write(root, "module-info.java",
        "module m {\n"
            + "  exports p;\n"
            + "  exports q;\n"
            + "}\n");
    write(root, "p/q.java",
        "package p;\n"
            + "public class q {}\n");
    write(root, "p/Base.java",
        "package p;\n"
            + "public sealed class Base permits q.Child {}\n");
    write(root, "q/Child.java",
        "package q;\n"
            + "public final class Child extends p.Base {}\n");
    Assertions.assertFalse(
        inheritedGatesAdmit("cr3-qualifier-without-member", root,
            "q.Child", "p.Base"),
        "the in-scope p.q redirects the qualifier (JLS 6.5.2, probed"
            + " G2) — the package reading is unavailable and the"
            + " consult retains, never the resolveDotted admit");
  }

  /**
   * Decision: an ON-DEMAND import whose package declares the
   * qualifier type RETAINS — assertFalse (probed G1: with
   * `import other.*;` and other.q declared, the entry `q.Child`
   * names other.q.Child — "invalid permits clause"; the on-demand
   * scope source shadows the package exactly like a single-type
   * import).
   */
  @Test
  void onDemandImportedQualifierRetains() throws IOException {
    Path root = root("cr3-ondemand-qualifier");
    write(root, "module-info.java",
        "module m {\n"
            + "  exports p;\n"
            + "  exports q;\n"
            + "}\n");
    write(root, "other/q.java",
        "package other;\n"
            + "public class q {\n"
            + "  public static class Child {}\n"
            + "}\n");
    write(root, "p/Base.java",
        "package p;\n"
            + "import other.*;\n"
            + "public sealed class Base permits q.Child {}\n");
    write(root, "q/Child.java",
        "package q;\n"
            + "public final class Child extends p.Base {}\n");
    Assertions.assertFalse(
        inheritedGatesAdmit("cr3-ondemand-qualifier", root, "q.Child",
            "p.Base"),
        "the on-demand-imported other.q is in scope for the qualifier"
            + " (JLS 6.5.2, probed G1) — the package reading is"
            + " unavailable and the consult retains");
  }

  /**
   * Decision: an ON-DEMAND import whose package declares NO type
   * named like the qualifier ADMITS — assertTrue (probed G1b: with
   * `import other.*;` and no other.q, the qualifier keeps the
   * package reading and the legal cross-package hierarchy stands).
   * Control: pins the guard against over-retain.
   */
  @Test
  void onDemandImportWithoutQualifierAdmits() throws IOException {
    Path root = root("cr3-ondemand-no-qualifier");
    write(root, "module-info.java",
        "module m {\n"
            + "  exports p;\n"
            + "  exports q;\n"
            + "  exports other;\n"
            + "}\n");
    write(root, "other/Other.java",
        "package other;\n"
            + "public class Other {}\n");
    write(root, "p/Base.java",
        "package p;\n"
            + "import other.*;\n"
            + "public sealed class Base permits q.Child {}\n");
    write(root, "q/Child.java",
        "package q;\n"
            + "public final class Child extends p.Base {}\n");
    Assertions.assertTrue(
        inheritedGatesAdmit("cr3-ondemand-no-qualifier", root,
            "q.Child", "p.Base"),
        "no in-scope type named q exists (probed G1b) — the package"
            + " reading applies and the legal named-module hierarchy"
            + " admits, never a blanket import retain");
  }

  /**
   * Decision: a member type of an UNRELATED same-package class does
   * NOT block the package reading — assertTrue (probed H1: with
   * `p.Unrelated { public static class q {} }` beside it, the legal
   * `p.Base permits q.Child` compiles — JLS 6.3 scopes the member to
   * Unrelated's body, never to Base's permits clause). The guard's
   * member arm counts only the sealed declaration's enclosing chain.
   */
  @Test
  void unrelatedNestedQualifierDoesNotBlockAdmits() throws IOException {
    Path root = root("cr3b-unrelated-nested");
    write(root, "module-info.java",
        "module m {\n"
            + "  exports p;\n"
            + "  exports q;\n"
            + "}\n");
    write(root, "p/Unrelated.java",
        "package p;\n"
            + "public class Unrelated {\n"
            + "  public static class q {}\n"
            + "}\n");
    write(root, "p/Base.java",
        "package p;\n"
            + "public sealed class Base permits q.Child {}\n");
    write(root, "q/Child.java",
        "package q;\n"
            + "public final class Child extends p.Base {}\n");
    Assertions.assertTrue(
        inheritedGatesAdmit("cr3b-unrelated-nested", root, "q.Child",
            "p.Base"),
        "a member of an unrelated class is never lexically in scope"
            + " at the permits clause (probed H1) — the package"
            + " reading applies and the legal hierarchy admits");
  }

  /**
   * Decision: a NESTED type of an on-demand-imported package does
   * NOT block the package reading — assertTrue (probed H6: with
   * `import other.*;` and `other.Unrelated { public static class q {} }`
   * — no top-level other.q — the legal cross-package permits
   * compiles; an on-demand import brings only TOP-LEVEL types into
   * scope).
   */
  @Test
  void onDemandNestedQualifierDoesNotBlockAdmits()
      throws IOException {
    Path root = root("cr3b-ondemand-nested");
    write(root, "module-info.java",
        "module m {\n"
            + "  exports p;\n"
            + "  exports q;\n"
            + "  exports other;\n"
            + "}\n");
    write(root, "other/Unrelated.java",
        "package other;\n"
            + "public class Unrelated {\n"
            + "  public static class q {}\n"
            + "}\n");
    write(root, "p/Base.java",
        "package p;\n"
            + "import other.*;\n"
            + "public sealed class Base permits q.Child {}\n");
    write(root, "q/Child.java",
        "package q;\n"
            + "public final class Child extends p.Base {}\n");
    Assertions.assertTrue(
        inheritedGatesAdmit("cr3b-ondemand-nested", root, "q.Child",
            "p.Base"),
        "an on-demand import brings only top-level types into scope"
            + " (probed H6) — the nested other.Unrelated.q never"
            + " shadows and the legal hierarchy admits");
  }

  /**
   * Decision: a SIBLING-branch member does NOT block the package
   * reading — assertTrue (probed H3b: with `Outer { Sib { q {} }
   * Base permits q.Child }`, the sibling Sib.q is scoped to Sib's
   * body, never to Base's permits clause — the legal hierarchy
   * compiles).
   */
  @Test
  void siblingNestedQualifierDoesNotBlockAdmits() throws IOException {
    Path root = root("cr3b-sibling-nested");
    write(root, "module-info.java",
        "module m {\n"
            + "  exports p;\n"
            + "  exports q;\n"
            + "}\n");
    write(root, "p/Outer.java",
        "package p;\n"
            + "public class Outer {\n"
            + "  public static class Sib {\n"
            + "    public static class q {}\n"
            + "  }\n"
            + "  public static sealed class Base permits q.Child {}\n"
            + "}\n");
    write(root, "q/Child.java",
        "package q;\n"
            + "public final class Child extends p.Outer.Base {}\n");
    Assertions.assertTrue(
        inheritedGatesAdmit("cr3b-sibling-nested", root, "q.Child",
            "p.Outer.Base"),
        "a sibling branch's member is scoped to the sibling's body"
            + " (probed H3b) — the package reading applies and the"
            + " legal hierarchy admits");
  }

  /**
   * Decision: the sealed type's OWN member does NOT block the
   * package reading — assertTrue (probed H4: `Base permits q.Child
   * { class q {} }` compiles — the member's scope is Base's BODY,
   * which starts after the header; the permits clause precedes it,
   * the JDK-4901280 boundary).
   */
  @Test
  void ownMemberQualifierDoesNotBlockAdmits() throws IOException {
    Path root = root("cr3b-own-member");
    write(root, "module-info.java",
        "module m {\n"
            + "  exports p;\n"
            + "  exports q;\n"
            + "}\n");
    write(root, "p/Base.java",
        "package p;\n"
            + "public sealed class Base permits q.Child {\n"
            + "  public class q {}\n"
            + "}\n");
    write(root, "q/Child.java",
        "package q;\n"
            + "public final class Child extends p.Base {}\n");
    Assertions.assertTrue(
        inheritedGatesAdmit("cr3b-own-member", root, "q.Child",
            "p.Base"),
        "the sealed type's own member is not yet in scope at its own"
            + " header (probed H4, the JDK-4901280 boundary) — the"
            + " package reading applies and the legal hierarchy"
            + " admits");
  }

  /**
   * Decision: an INHERITED member does NOT block the package
   * reading — assertTrue (probed H5: `Base extends Parent permits
   * q.Child` with `Parent { class q {} }` compiles — the inherited
   * member is in scope in the BODY, not at the header, the
   * JDK-4901280 boundary).
   */
  @Test
  void inheritedMemberQualifierDoesNotBlockAdmits()
      throws IOException {
    Path root = root("cr3b-inherited-member");
    write(root, "module-info.java",
        "module m {\n"
            + "  exports p;\n"
            + "  exports q;\n"
            + "}\n");
    write(root, "p/Parent.java",
        "package p;\n"
            + "public class Parent {\n"
            + "  public class q {}\n"
            + "}\n");
    write(root, "p/Base.java",
        "package p;\n"
            + "public sealed class Base extends Parent permits"
            + " q.Child {}\n");
    write(root, "q/Child.java",
        "package q;\n"
            + "public final class Child extends p.Base {}\n");
    Assertions.assertTrue(
        inheritedGatesAdmit("cr3b-inherited-member", root, "q.Child",
            "p.Base"),
        "the inherited member is in scope in the body, never at the"
            + " header (probed H5) — the package reading applies and"
            + " the legal hierarchy admits");
  }

  /**
   * Decision: an ENCLOSING-chain member DOES block the package
   * reading — assertFalse (probed H2b: `Outer { static class q {}
   * static sealed class Base permits q.Child }` draws "cannot find
   * symbol" — JLS 6.3 scopes Outer.q to Outer's whole body, which
   * contains Base's declaration INCLUDING its header). Control: the
   * narrowing must keep the enclosing-chain rejection.
   */
  @Test
  void enclosingMemberQualifierRetains() throws IOException {
    Path root = root("cr3b-enclosing-member");
    write(root, "module-info.java",
        "module m {\n"
            + "  exports p;\n"
            + "  exports q;\n"
            + "}\n");
    write(root, "p/Outer.java",
        "package p;\n"
            + "public class Outer {\n"
            + "  public static class q {}\n"
            + "  public static sealed class Base permits q.Child {}\n"
            + "}\n");
    write(root, "q/Child.java",
        "package q;\n"
            + "public final class Child extends p.Outer.Base {}\n");
    Assertions.assertFalse(
        inheritedGatesAdmit("cr3b-enclosing-member", root, "q.Child",
            "p.Outer.Base"),
        "the enclosing chain's member is in scope at Base's permits"
            + " clause (probed H2b) — the package reading is"
            + " unavailable and the consult retains");
  }

  /**
   * Decision: a same-CU TOP-LEVEL type DOES block the package
   * reading — assertFalse (probed H7b: a package-private top-level
   * `q` in Base's own compilation unit draws "cannot find symbol" —
   * JLS 6.4.1 scopes a top-level type to the entire CU). Control:
   * the narrowing must keep the top-level rejection.
   */
  @Test
  void sameCuTopLevelQualifierRetains() throws IOException {
    Path root = root("cr3b-samecu-toplevel");
    write(root, "module-info.java",
        "module m {\n"
            + "  exports p;\n"
            + "  exports q;\n"
            + "}\n");
    write(root, "p/Base.java",
        "package p;\n"
            + "class q {}\n"
            + "public sealed class Base permits q.Child {}\n");
    write(root, "q/Child.java",
        "package q;\n"
            + "public final class Child extends p.Base {}\n");
    Assertions.assertFalse(
        inheritedGatesAdmit("cr3b-samecu-toplevel", root, "q.Child",
            "p.Base"),
        "the same-CU top-level q is in scope at the permits clause"
            + " (probed H7b) — the package reading is unavailable and"
            + " the consult retains");
  }

  // ------------------------------------------------------------------
  // The CR4 batch: the OCR HIGHs + the family enumeration. Every
  // shape probe-pinned (P1-P5c, PG1-PG8, H19-P4/P5, H23, H24, H26,
  // IMPWLK under pinned Temurin 17.0.21.1+2, JDK 25 for compact).
  // ------------------------------------------------------------------

  /**
   * Decision: a qualifier-segment WILDCARD in a supertype entry
   * RETAINS — assertFalse on hierarchyEdgesValid (probed H24:
   * `implements p.Outer<?>.Inner` draws javac "interface expected
   * here"; the entry parses as a MemberSelectTree wrapping a
   * ParameterizedTypeTree, so the flag must scan the qualifier chain,
   * not only the top-level argument list). RED at head: the entry
   * stays extractable ("p.Outer.Inner") with both flags false and the
   * edge admits — a false DEFINITE over javac-rejected source.
   */
  @Test
  void qualifierSegmentWildcardRetains() throws IOException {
    Path root = root("cr4-qualifier-segment-wildcard");
    write(root, "p/Outer.java",
        "package p;\n"
            + "public class Outer<T> {\n"
            + "  public static class Inner {\n"
            + "    public static class Path {}\n"
            + "  }\n"
            + "}\n");
    write(root, "p/C.java",
        "package p;\n"
            + "public class C implements Outer<?>.Inner {\n"
            + "}\n");
    Assertions.assertFalse(
        hierarchyAdmits("cr4-qualifier-segment-wildcard", root, "p.C"),
        "the qualifier-segment wildcard is javac-rejected in every"
            + " supertype position (probed H24) — the flag must scan"
            + " the qualifier chain and the edge retains, never the"
            + " extractable-clean-name admit");
  }

  /**
   * Decision: an INHERITED member over an INVALID superclass edge
   * RETAINS the supplier — assertTrue on onDemandSupplierPresent
   * (probed: `Mid extends FinalBase` draws "cannot inherit from
   * final" — Mid is error-typed, so its member Path cannot supply;
   * the inherited arm must validate the RESOLVED superclass's own
   * edges before the member clear). The DISCRIMINATING fixture: the
   * member is NON-STATIC, so the member clear itself would return
   * FALSE (the staticEligible conjunct) — the assertion can only
   * pass through the retain-over-invalid path. A skipped validation
   * (the arm validating only the prefix->superclass edge) reaches
   * the member conjunction and returns FALSE — the cell fails. The
   * static-member twin stays as the pass-both control (both the
   * retain and the confirm return TRUE there; the discrimination is
   * the non-static arm's alone).
   */
  @Test
  void inheritedSuperclassInvalidEdgesRetains() throws IOException {
    Path root = root("cr4-inherited-invalid-edges");
    write(root, "p/FinalBase.java",
        "package p;\n"
            + "public final class FinalBase {}\n");
    write(root, "p/Mid.java",
        "package p;\n"
            + "public class Mid extends FinalBase {\n"
            + "  public class Path {}\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "public class Child extends Mid {}\n");
    SourceMetadataScanner scan =
        scanner("cr4-inherited-invalid-edges", root);
    SourceMetadataScannerState.SourceFile file =
        scan.sourceFile("p.Child").orElseThrow();
    Assertions.assertTrue(
        WildcardBindingSuppliers.onDemandSupplierPresent(scan, file,
            "p.Child", "Path", true, null),
        "Mid extends FinalBase is javac-rejected (probed) — the"
            + " inherited arm must validate Mid's OWN edges before the"
            + " member read, retaining the supplier over the"
            + " error-typed hierarchy; the NON-STATIC member makes"
            + " the member clear itself read FALSE, so a skipped"
            + " validation fails this assertion");

    Path staticRoot = root("cr4-inherited-invalid-edges-static");
    write(staticRoot, "p/FinalBase.java",
        "package p;\n"
            + "public final class FinalBase {}\n");
    write(staticRoot, "p/Mid.java",
        "package p;\n"
            + "public class Mid extends FinalBase {\n"
            + "  public static class Path {}\n"
            + "}\n");
    write(staticRoot, "p/Child.java",
        "package p;\n"
            + "public class Child extends Mid {}\n");
    SourceMetadataScanner staticScan =
        scanner("cr4-inherited-invalid-edges-static", staticRoot);
    SourceMetadataScannerState.SourceFile staticFile =
        staticScan.sourceFile("p.Child").orElseThrow();
    Assertions.assertTrue(
        WildcardBindingSuppliers.onDemandSupplierPresent(staticScan,
            staticFile, "p.Child", "Path", true, null),
        "the static-member twin keeps the pass-both TRUE — the"
            + " retain and the confirm both answer present; the"
            + " discrimination lives in the non-static arm above");
  }

  /**
   * Decision: DUPLICATE cleaned spellings before the binary-only
   * exemption RETAIN — assertFalse (probed P2: `extends List, List`
   * draws "repeated interface"; the A6 exemption returns true for
   * both unresolvable copies, no identity recorded, so the string
   * dedup must fire before the exemption). RED at head.
   */
  @Test
  void duplicateImplementsSpellingsRetains() throws IOException {
    Path root = root("cr4-duplicate-spellings");
    write(root, "p/D.java",
        "package p;\n"
            + "public interface D extends Gone, Gone {}\n");
    Assertions.assertFalse(
        hierarchyAdmits("cr4-duplicate-spellings", root, "p.D"),
        "a repeated spelling is javac-rejected even when the name"
            + " is binary-only unresolvable (probed P2) — the string"
            + " dedup fires before the A6 exemption, never the"
            + " first-copy admit");
  }

  /**
   * Decision: PROTECTED access via an enclosing SUBCLASS ADMITS —
   * assertTrue (probed P3: JLS 6.6.2.1 — q.Outer extends p.Parent
   * makes the protected p.Parent.Base accessible throughout Outer's
   * body including nested declarations; the import-scope fallback
   * wrongly retains). RED at head.
   */
  @Test
  void protectedViaEnclosingSubclassAdmits() throws IOException {
    Path root = root("cr4-protected-subclass");
    write(root, "p/Parent.java",
        "package p;\n"
            + "public class Parent {\n"
            + "  protected static class Base {}\n"
            + "}\n");
    write(root, "q/Outer.java",
        "package q;\n"
            + "import p.Parent;\n"
            + "public class Outer extends Parent {\n"
            + "  public static class Child extends Base {\n"
            + "    private static class Path {}\n"
            + "  }\n"
            + "}\n");
    Assertions.assertTrue(
        inheritedGatesAdmit("cr4-protected-subclass", root,
            "q.Outer.Child", "p.Parent.Base"),
        "the protected Base is accessible via the enclosing subclass"
            + " relation (JLS 6.6.2.1, probed P3) — the declaration-scope"
            + " arm admits, never the import-scope retain");
  }

  /**
   * Decision: the NO-subclass control RETAINS — assertFalse (probed
   * P3b: without the extends relation, "Base has protected access in
   * Parent"). Control: the protected arm must not over-admit.
   */
  @Test
  void protectedWithoutSubclassRetains() throws IOException {
    Path root = root("cr4-protected-no-subclass");
    write(root, "p/Parent.java",
        "package p;\n"
            + "public class Parent {\n"
            + "  protected static class Base {}\n"
            + "}\n");
    write(root, "q/Outer.java",
        "package q;\n"
            + "import p.Parent;\n"
            + "public class Outer {\n"
            + "  public static class Child extends Parent.Base {}\n"
            + "}\n");
    Assertions.assertFalse(
        inheritedGatesAdmit("cr4-protected-no-subclass", root,
            "q.Outer.Child", "p.Parent.Base"),
        "without the subclass relation the protected type is not"
            + " accessible cross-package (probed P3b) — the gate"
            + " retains");
  }

  /**
   * Decision: PROTECTED via the prefix's OWN extends chain ADMITS —
   * assertTrue (probed PG4: q.Child extends p.Parent inherits the
   * protected Base; the nested Inner extends Base is legal).
   * RED at head.
   */
  @Test
  void protectedViaOwnExtendsAdmits() throws IOException {
    Path root = root("cr4-protected-own-extends");
    write(root, "p/Parent.java",
        "package p;\n"
            + "public class Parent {\n"
            + "  protected static class Base {}\n"
            + "}\n");
    write(root, "q/Child.java",
        "package q;\n"
            + "public class Child extends p.Parent {\n"
            + "  public static class Inner extends Base {}\n"
            + "}\n");
    Assertions.assertTrue(
        inheritedGatesAdmit("cr4-protected-own-extends", root,
            "q.Child.Inner", "p.Parent.Base"),
        "the protected Base is accessible via the prefix's own"
            + " extends chain (probed PG4) — the declaration-scope"
            + " arm admits");
  }

  /**
   * Decision: PROTECTED same-package ADMITS — assertTrue (probed
   * PG3: protected includes package access; the same-package clear
   * must hold). Control/pass-both check: run first, cell only if the
   * current gate rejects.
   */
  @Test
  void protectedSamePackageAdmits() throws IOException {
    Path root = root("cr4-protected-same-package");
    write(root, "p/Parent.java",
        "package p;\n"
            + "public class Parent {\n"
            + "  protected static class Base {}\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "public class Child extends Parent.Base {}\n");
    Assertions.assertTrue(
        inheritedGatesAdmit("cr4-protected-same-package", root,
            "p.Child", "p.Parent.Base"),
        "protected includes package access (probed PG3) — the"
            + " same-package edge admits");
  }

  /**
   * Decision: an INHERITED member type at an ENCLOSING level blocks
   * the package reading — assertFalse (probed P1: Parent.q via
   * Outer extends Parent is in scope at nested Base's permits
   * clause — javac "cannot find symbol"). RED at head.
   */
  @Test
  void inheritedEnclosingMemberQualifierRetains() throws IOException {
    Path root = root("cr4-inherited-enclosing-member");
    write(root, "module-info.java",
        "module m {\n"
            + "  exports p;\n"
            + "  exports q;\n"
            + "}\n");
    write(root, "p/Parent.java",
        "package p;\n"
            + "public class Parent {\n"
            + "  public static class q {}\n"
            + "}\n");
    write(root, "p/Outer.java",
        "package p;\n"
            + "public class Outer extends Parent {\n"
            + "  public static sealed class Base permits q.Child {}\n"
            + "}\n");
    write(root, "q/Child.java",
        "package q;\n"
            + "public final class Child extends p.Outer.Base {}\n");
    Assertions.assertFalse(
        inheritedGatesAdmit("cr4-inherited-enclosing-member", root,
            "q.Child", "p.Outer.Base"),
        "the inherited Parent.q is in scope at Base's permits clause"
            + " (probed P1) — the package reading is unavailable and"
            + " the consult retains");
  }

  /**
   * Decision: the control WITHOUT Parent.q ADMITS — assertTrue
   * (probed P1b). Control: the inherited-member consult must not
   * over-retain.
   */
  @Test
  void noInheritedEnclosingMemberAdmits() throws IOException {
    Path root = root("cr4-no-inherited-member");
    write(root, "module-info.java",
        "module m {\n"
            + "  exports p;\n"
            + "  exports q;\n"
            + "}\n");
    write(root, "p/Parent.java",
        "package p;\n"
            + "public class Parent {}\n");
    write(root, "p/Outer.java",
        "package p;\n"
            + "public class Outer extends Parent {\n"
            + "  public static sealed class Base permits q.Child {}\n"
            + "}\n");
    write(root, "q/Child.java",
        "package q;\n"
            + "public final class Child extends p.Outer.Base {}\n");
    Assertions.assertTrue(
        inheritedGatesAdmit("cr4-no-inherited-member", root,
            "q.Child", "p.Outer.Base"),
        "without Parent.q the package reading applies and the legal"
            + " named-module hierarchy admits (probed P1b)");
  }

  /**
   * Decision: a STATIC-IMPORT-ON-DEMAND nested type blocks the
   * package reading — assertFalse (probed PG1:
   * `import static p.Outer.*;` brings Outer's member types into
   * scope; the permits entry q.Child names the imported Outer.q's
   * Child, not the package q's). RED at head: the guard consults
   * only single-type and type-on-demand imports.
   */
  @Test
  void staticOnDemandNestedQualifierRetains() throws IOException {
    Path root = root("cr4-static-ondemand-nested");
    write(root, "module-info.java",
        "module m {\n"
            + "  exports p;\n"
            + "  exports q;\n"
            + "}\n");
    write(root, "p/Outer.java",
        "package p;\n"
            + "public class Outer {\n"
            + "  public static class q {\n"
            + "    public static class Child {}\n"
            + "  }\n"
            + "}\n");
    write(root, "p/Base.java",
        "package p;\n"
            + "import static p.Outer.*;\n"
            + "public sealed class Base permits q.Child {}\n");
    write(root, "q/Child.java",
        "package q;\n"
            + "public final class Child extends p.Base {}\n");
    Assertions.assertFalse(
        inheritedGatesAdmit("cr4-static-ondemand-nested", root,
            "q.Child", "p.Base"),
        "the static-imported nested Outer.q is in scope (probed PG1)"
            + " — the package reading is unavailable and the consult"
            + " retains");
  }

  /**
   * Decision: a SINGLE STATIC IMPORT of a nested type blocks the
   * package reading — assertFalse (probed PG2:
   * `import static p.Outer.q;` — the same shadow, the single form).
   * RED at head.
   */
  @Test
  void singleStaticImportNestedQualifierRetains() throws IOException {
    Path root = root("cr4-single-static-nested");
    write(root, "module-info.java",
        "module m {\n"
            + "  exports p;\n"
            + "  exports q;\n"
            + "}\n");
    write(root, "p/Outer.java",
        "package p;\n"
            + "public class Outer {\n"
            + "  public static class q {\n"
            + "    public static class Child {}\n"
            + "  }\n"
            + "}\n");
    write(root, "p/Base.java",
        "package p;\n"
            + "import static p.Outer.q;\n"
            + "public sealed class Base permits q.Child {}\n");
    write(root, "q/Child.java",
        "package q;\n"
            + "public final class Child extends p.Base {}\n");
    Assertions.assertFalse(
        inheritedGatesAdmit("cr4-single-static-nested", root,
            "q.Child", "p.Base"),
        "the single-static-imported Outer.q is in scope (probed PG2)"
            + " — the package reading is unavailable and the consult"
            + " retains");
  }

  /**
   * Decision: a SINGLE-STATIC import of a FIELD does NOT block the
   * package reading — assertTrue (probed the field-import probe
   * under the pinned 17.0.21.1+2: `import static other.Holder.q;`
   * where Holder.q is a public static FIELD compiles CLEAN beside
   * the legal named-module hierarchy — a variable in scope never
   * affects the package-or-type-name classification, JLS 6.5.2).
   * The guard's single-static arm must read the imported member's
   * KIND, never the simple name alone. RED at head: the arm fires on
   * the name match and the legal hierarchy retains.
   */
  @Test
  void singleStaticFieldImportDoesNotBlockAdmits() throws IOException {
    Path root = root("cr5-field-import");
    write(root, "module-info.java",
        "module m {\n"
            + "  exports p;\n"
            + "  exports q;\n"
            + "  exports other;\n"
            + "}\n");
    write(root, "other/Holder.java",
        "package other;\n"
            + "public class Holder {\n"
            + "  public static final Object q = new Object();\n"
            + "}\n");
    write(root, "p/Base.java",
        "package p;\n"
            + "import static other.Holder.q;\n"
            + "public sealed class Base permits q.Child {}\n");
    write(root, "q/Child.java",
        "package q;\n"
            + "public final class Child extends p.Base {}\n");
    Assertions.assertTrue(
        inheritedGatesAdmit("cr5-field-import", root,
            "q.Child", "p.Base"),
        "a static FIELD import puts a variable in scope, never a"
            + " type name (probed; JLS 6.5.2) — the package reading"
            + " applies and the legal hierarchy admits");
  }

  /**
   * Decision: a static-on-demand import does NOT block the package
   * reading through an UNRELATED similarly-named declaration —
   * assertTrue (probed: `import static other.Holder.*;` beside
   * `x.OtherHolder.q` compiles CLEAN — static-on-demand imports
   * select members of the NAMED type, never types with similar
   * rendered names, JLS 7.5.4). The guard's on-demand arm must match
   * the prefix by DECLARATION IDENTITY. RED at head: the substring
   * heuristic (`render.contains("Holder")`) fires and the legal
   * hierarchy retains.
   */
  @Test
  void onDemandUnrelatedPrefixDoesNotBlockAdmits() throws IOException {
    Path root = root("cr5-unrelated-prefix");
    write(root, "module-info.java",
        "module m {\n"
            + "  exports p;\n"
            + "  exports q;\n"
            + "  exports other;\n"
            + "  exports x;\n"
            + "}\n");
    write(root, "other/Holder.java",
        "package other;\n"
            + "public class Holder {\n"
            + "  public static final Object unrelated = new Object();\n"
            + "}\n");
    write(root, "x/OtherHolder.java",
        "package x;\n"
            + "public class OtherHolder {\n"
            + "  public static class q {}\n"
            + "}\n");
    write(root, "p/Base.java",
        "package p;\n"
            + "import static other.Holder.*;\n"
            + "public sealed class Base permits q.Child {}\n");
    write(root, "q/Child.java",
        "package q;\n"
            + "public final class Child extends p.Base {}\n");
    Assertions.assertTrue(
        inheritedGatesAdmit("cr5-unrelated-prefix", root,
            "q.Child", "p.Base"),
        "an unrelated declaration whose render merely CONTAINS the"
            + " prefix's simple name never supplies the qualifier"
            + " (probed; JLS 7.5.4) — the identity-matched consult"
            + " does not fire and the legal hierarchy admits");
  }

  /**
   * Decision: a static-on-demand import does NOT block the package
   * reading through an INELIGIBLE member — assertTrue (probed:
   * `import static other.Holder.*;` where Holder declares a PRIVATE
   * static member class q, or a PUBLIC NON-STATIC member class q,
   * compiles CLEAN — static-on-demand imports include only
   * ACCESSIBLE STATIC members, JLS 7.5.4; the ineligible member is
   * silently not imported). RED at head: the heuristic fires on the
   * member's name and the legal hierarchy retains. Two arms: the
   * private-static shape (the accessibility conjunct) and the
   * public-non-static shape (the eligibility conjunct).
   */
  @Test
  void onDemandIneligibleMemberDoesNotBlockAdmits() throws IOException {
    Path root = root("cr5-ineligible-member");
    write(root, "module-info.java",
        "module m {\n"
            + "  exports p;\n"
            + "  exports q;\n"
            + "  exports other;\n"
            + "}\n");
    write(root, "other/Holder.java",
        "package other;\n"
            + "public class Holder {\n"
            + "  private static class q {}\n"
            + "}\n");
    write(root, "p/Base.java",
        "package p;\n"
            + "import static other.Holder.*;\n"
            + "public sealed class Base permits q.Child {}\n");
    write(root, "q/Child.java",
        "package q;\n"
            + "public final class Child extends p.Base {}\n");
    Assertions.assertTrue(
        inheritedGatesAdmit("cr5-ineligible-member", root,
            "q.Child", "p.Base"),
        "a private static member class is not imported by the"
            + " on-demand declaration (probed; JLS 7.5.4) — the"
            + " accessibility conjunct rejects and the legal"
            + " hierarchy admits");

    Path nonStaticRoot = root("cr5-nonstatic-member");
    write(nonStaticRoot, "module-info.java",
        "module m {\n"
            + "  exports p;\n"
            + "  exports q;\n"
            + "  exports other;\n"
            + "}\n");
    write(nonStaticRoot, "other/Holder.java",
        "package other;\n"
            + "public class Holder {\n"
            + "  public class q {}\n"
            + "}\n");
    write(nonStaticRoot, "p/Base.java",
        "package p;\n"
            + "import static other.Holder.*;\n"
            + "public sealed class Base permits q.Child {}\n");
    write(nonStaticRoot, "q/Child.java",
        "package q;\n"
            + "public final class Child extends p.Base {}\n");
    Assertions.assertTrue(
        inheritedGatesAdmit("cr5-nonstatic-member", nonStaticRoot,
            "q.Child", "p.Base"),
        "a public NON-STATIC member class is not imported by the"
            + " on-demand declaration (probed; JLS 7.5.4) — the"
            + " eligibility conjunct rejects and the legal hierarchy"
            + " admits");
  }

  /**
   * Decision: a TYPE-IMPORT-ON-DEMAND from a TYPE blocks the package
   * reading — assertFalse (probed: `import other.Holder.*;` with
   * Holder declaring a public static member q, beside a top-level
   * `q.Child`, is javac "cannot find symbol" — the qualifier binds
   * to the imported Holder.q FIRST, JLS 6.5.2/7.5.2, and the member
   * reading errors; the package interpretation never runs). RED at
   * head: the on-demand arm treats every import name as a package,
   * misses the type prefix, and the package fallback admits.
   */
  @Test
  void typeOnDemandFromTypeQualifierRetains() throws IOException {
    Path root = root("cr6-type-ondemand-from-type");
    write(root, "module-info.java",
        "module m {\n"
            + "  exports p;\n"
            + "  exports q;\n"
            + "  exports other;\n"
            + "}\n");
    write(root, "other/Holder.java",
        "package other;\n"
            + "public class Holder {\n"
            + "  public static class q {}\n"
            + "}\n");
    write(root, "p/Base.java",
        "package p;\n"
            + "import other.Holder.*;\n"
            + "public sealed class Base permits q.Child {}\n");
    write(root, "q/Child.java",
        "package q;\n"
            + "public final class Child extends p.Base {}\n");
    Assertions.assertFalse(
        inheritedGatesAdmit("cr6-type-ondemand-from-type", root,
            "q.Child", "p.Base"),
        "the type-import-on-demand from the TYPE Holder brings "
            + "Holder.q into scope (probed; JLS 7.5.2/6.5.2) — the "
            + " type-first classification blocks the package reading"
            + " and the consult retains");
  }

  /**
   * Decision: the IMPLICIT java.lang import binds the qualifier —
   * assertFalse (probed: `p.Base permits Thread.Child` with a
   * top-level `Thread.Child` and NO explicit imports is javac
   * "cannot find symbol" — every ordinary CU imports java.lang's
   * public types, JLS 7.5.1, and the type-first classification
   * binds Thread to java.lang.Thread before any package
   * interpretation, JLS 6.5.2). RED at head: an empty explicit-import
   * set reads as unbound and the package fallback admits. Shadowing
   * needs no cell here: a same-package top-level declaration of the
   * name is IN SCOPE (JLS 6.4.1) and fires the guard's earlier
   * arms — that retain is the registered member-qualified-entry
   * residual, unchanged by this arm.
   */
  @Test
  void implicitJavaLangQualifierRetains() throws IOException {
    Path root = root("cr6-implicit-javalang");
    write(root, "module-info.java",
        "module m {\n"
            + "  exports p;\n"
            + "  exports Thread;\n"
            + "}\n");
    write(root, "p/Base.java",
        "package p;\n"
            + "public sealed class Base permits Thread.Child {}\n");
    write(root, "Thread/Child.java",
        "package Thread;\n"
            + "public final class Child extends p.Base {}\n");
    Assertions.assertFalse(
        inheritedGatesAdmit("cr6-implicit-javalang", root,
            "Thread.Child", "p.Base"),
        "the implicitly imported java.lang.Thread binds the qualifier"
            + " (probed; JLS 7.5.1/6.5.2) — the type-first "
            + " classification blocks the package reading and the "
            + " consult retains");
    // The defense-in-depth unit probes (the production call path
    // always passes a simple identifier): a DOTTED and an EMPTY
    // qualifier return false without the JDK resolution call.
    Assertions.assertFalse(
        WildcardBindingUniverse.javaLangTypeBindsQualifier("a.b"),
        "a dotted qualifier never names a java.lang type");
    Assertions.assertFalse(
        WildcardBindingUniverse.javaLangTypeBindsQualifier(""),
        "an empty qualifier never names a java.lang type");
  }

  /**
   * Decision: a SINGLE-STATIC import from a BINARY-ONLY prefix
   * RETAINS — assertTrue at the guard (the member kind is unknown:
   * the prefix is absent from the walked sources, so the kind gate
   * cannot classify; the finding's own directive preserves
   * retention). BORN-GREEN at base: the single-static arm fires on
   * the bare name match; the mutation probe (the arm returning
   * false) is the discriminator.
   */
  @Test
  void singleStaticBinaryOnlyPrefixRetains() throws IOException {
    Path root = root("cr7-binary-single-static");
    write(root, "module-info.java",
        "module m {\n"
            + "  exports p;\n"
            + "  exports q;\n"
            + "}\n");
    write(root, "p/Base.java",
        "package p;\n"
            + "import static binary.Only.q;\n"
            + "public sealed class Base permits q.Child {}\n");
    write(root, "q/Child.java",
        "package q;\n"
            + "public final class Child extends p.Base {}\n");
    SourceMetadataScanner scan = scanner("cr7-binary-single-static", root);
    SourceMetadataScannerState.SourceFile baseFile =
        scan.sourceFile("p.Base").orElseThrow();
    int baseStart = declarationStartOf(baseFile, "Base");
    Assertions.assertTrue(
        WildcardBindingUniverse.qualifierShadowedByInScopeType(
            scan, baseFile, baseStart, "q"),
        "a binary-only prefix leaves the member kind unknown — the "
            + " arm retains (the finding's fail-closed directive)");
  }

  /**
   * Decision: a SINGLE-STATIC import naming NO member RETAINS —
   * assertTrue at the guard (the import line is error-typed: javac
   * "cannot find symbol"; probed, the s1b fixture). BORN-GREEN at
   * base: the bare name match fires; the mutation probe is the
   * discriminator.
   */
  @Test
  void singleStaticNoMemberImportRetains() throws IOException {
    Path root = root("cr7-no-member-single-static");
    write(root, "module-info.java",
        "module m {\n"
            + "  exports p;\n"
            + "  exports q;\n"
            + "  exports other;\n"
            + "}\n");
    write(root, "other/Holder.java",
        "package other;\n"
            + "public class Holder {\n"
            + "  public static final Object unrelated = new Object();\n"
            + "}\n");
    write(root, "p/Base.java",
        "package p;\n"
            + "import static other.Holder.q;\n"
            + "public sealed class Base permits q.Child {}\n");
    write(root, "q/Child.java",
        "package q;\n"
            + "public final class Child extends p.Base {}\n");
    SourceMetadataScanner scan = scanner("cr7-no-member-single-static", root);
    SourceMetadataScannerState.SourceFile baseFile =
        scan.sourceFile("p.Base").orElseThrow();
    int baseStart = declarationStartOf(baseFile, "Base");
    Assertions.assertTrue(
        WildcardBindingUniverse.qualifierShadowedByInScopeType(
            scan, baseFile, baseStart, "q"),
        "an import naming no member makes the CU error-typed — the "
            + " arm retains, never the package clear");
  }

  /**
   * Decision: a MALFORMED single-static import RETAINS — assertTrue
   * at the guard (the errorSentinel leaves the member names
   * unenumerable; the T-5/R18-5 name-independent fail-closed
   * mirror; the PRECONDITION assertion (the fact
   * carries errorSentinel) keeps a silently-clean fixture from
   * inverting the discipline.
   */
  @Test
  void singleStaticSentinelImportRetains() throws IOException {
    Path root = root("cr7-sentinel-single-static");
    write(root, "module-info.java",
        "module m {\n"
            + "  exports p;\n"
            + "  exports q;\n"
            + "}\n");
    write(root, "p/Base.java",
        "package p;\n"
            + "import stat\\u0069c.other.Holder.q;\n"
            + "public sealed class Base permits q.Child {}\n");
    write(root, "q/Child.java",
        "package q;\n"
            + "public final class Child extends p.Base {}\n");
    SourceMetadataScanner scan = scanner("cr7-sentinel-single-static", root);
    SourceMetadataScannerState.SourceFile baseFile =
        scan.sourceFile("p.Base").orElseThrow();
    List<PermitsAstIndex.ImportFact> facts =
        SourceMetadataScannerFileExtracts.importFacts(baseFile);
    Assertions.assertNotNull(facts, "the fixture's import facts must parse");
    Assertions.assertTrue(
        facts.stream().anyMatch(PermitsAstIndex.ImportFact::errorSentinel),
        "the fixture's import must carry the errorSentinel — the "
            + " error-folding keyword-dot spelling");
    int baseStart = declarationStartOf(baseFile, "Base");
    Assertions.assertTrue(
        WildcardBindingUniverse.qualifierShadowedByInScopeType(
            scan, baseFile, baseStart, "q"),
        "a malformed static import leaves the member names "
            + " unenumerable — the arm retains name-independently");
  }

  /**
   * Decision: a static-on-demand import supplying an INHERITED
   * member type blocks the package reading — assertFalse composed
   * (JLS 7.5.4 includes inherited members; probed, the r1a fixture:
   * Holder extends Super, Super declares a public static q, beside
   * a top-level q.Child — javac "cannot find symbol").
   */
  @Test
  void onDemandInheritedStaticMemberRetains() throws IOException {
    Path root = root("cr7-inherited-static-member");
    write(root, "module-info.java",
        "module m {\n"
            + "  exports p;\n"
            + "  exports q;\n"
            + "  exports other;\n"
            + "}\n");
    write(root, "other/Super.java",
        "package other;\n"
            + "public class Super {\n"
            + "  public static class q {}\n"
            + "}\n");
    write(root, "other/Holder.java",
        "package other;\n"
            + "public class Holder extends Super {\n"
            + "}\n");
    write(root, "p/Base.java",
        "package p;\n"
            + "import static other.Holder.*;\n"
            + "public sealed class Base permits q.Child {}\n");
    write(root, "q/Child.java",
        "package q;\n"
            + "public final class Child extends p.Base {}\n");
    Assertions.assertFalse(
        inheritedGatesAdmit("cr7-inherited-static-member", root,
            "q.Child", "p.Base"),
        "the static-on-demand import brings Holder's INHERITED q "
            + " into scope (JLS 7.5.4; probed) — the package reading"
            + " is unavailable and the consult retains");
  }

  /**
   * Decision: a static-on-demand prefix with a DEEPER hierarchy
   * RETAINS — assertFalse composed (probed, the r1b fixture: q is
   * declared only in Grand, two levels down; javac REJECTS because
   * 7.5.4's imported-member set is transitively inherited — the
   * one-level consult cannot enumerate it, so the miss path takes
   * the deeper-hierarchy retain, mirroring deeperHierarchyAbstains
   * and the supplier lane's B9 branch).
   */
  @Test
  void onDemandDeeperHierarchyRetains() throws IOException {
    Path root = root("cr7-deeper-hierarchy");
    write(root, "module-info.java",
        "module m {\n"
            + "  exports p;\n"
            + "  exports q;\n"
            + "  exports other;\n"
            + "}\n");
    write(root, "other/Grand.java",
        "package other;\n"
            + "public class Grand {\n"
            + "  public static class q {}\n"
            + "}\n");
    write(root, "other/Super.java",
        "package other;\n"
            + "public class Super extends Grand {\n"
            + "}\n");
    write(root, "other/Holder.java",
        "package other;\n"
            + "public class Holder extends Super {\n"
            + "}\n");
    write(root, "p/Base.java",
        "package p;\n"
            + "import static other.Holder.*;\n"
            + "public sealed class Base permits q.Child {}\n");
    write(root, "q/Child.java",
        "package q;\n"
            + "public final class Child extends p.Base {}\n");
    Assertions.assertFalse(
        inheritedGatesAdmit("cr7-deeper-hierarchy", root,
            "q.Child", "p.Base"),
        "the transitively inherited member is unenumerable at one "
            + " level and javac rejects the shape (probed) — the "
            + " miss path retains over the deeper hierarchy, never "
            + " the package clear");
  }

  /**
   * Decision: a static-on-demand import from a BINARY-ONLY prefix
   * RETAINS — assertFalse composed (the member set is
   * unenumerable; the fail-closed mirror of the supplier lane's
   * unresolvable-prefix retain — the over-retain cost is the safe
   * direction).
   */
  @Test
  void onDemandBinaryOnlyPrefixRetains() throws IOException {
    Path root = root("cr7-binary-ondemand");
    write(root, "module-info.java",
        "module m {\n"
            + "  exports p;\n"
            + "  exports q;\n"
            + "}\n");
    write(root, "p/Base.java",
        "package p;\n"
            + "import static java.util.Collections.*;\n"
            + "public sealed class Base permits q.Child {}\n");
    write(root, "q/Child.java",
        "package q;\n"
            + "public final class Child extends p.Base {}\n");
    Assertions.assertFalse(
        inheritedGatesAdmit("cr7-binary-ondemand", root,
            "q.Child", "p.Base"),
        "a binary-only prefix leaves the member set unenumerable — "
            + " the arm retains (the over-retain cost is the safe"
            + " direction)");
  }

  /**
   * Decision: a MALFORMED non-static on-demand import RETAINS —
   * assertTrue at the guard (the same T-5/R18-5 mirror as the
   * static twin; the errorSentinel leaves the imported names
   * unenumerable and the guard must not fall through to the
   * package reading); the PRECONDITION assertion keeps a
   * silently-clean fixture from inverting the discipline.
   */
  @Test
  void onDemandSentinelImportRetains() throws IOException {
    Path root = root("cr7-sentinel-ondemand");
    write(root, "module-info.java",
        "module m {\n"
            + "  exports p;\n"
            + "  exports q;\n"
            + "}\n");
    write(root, "p/Base.java",
        "package p;\n"
            + "import other.\\u0063lass.*;\n"
            + "public sealed class Base permits q.Child {}\n");
    write(root, "q/Child.java",
        "package q;\n"
            + "public final class Child extends p.Base {}\n");
    SourceMetadataScanner scan = scanner("cr7-sentinel-ondemand", root);
    SourceMetadataScannerState.SourceFile baseFile =
        scan.sourceFile("p.Base").orElseThrow();
    List<PermitsAstIndex.ImportFact> facts =
        SourceMetadataScannerFileExtracts.importFacts(baseFile);
    Assertions.assertNotNull(facts, "the fixture's import facts must parse");
    Assertions.assertTrue(
        facts.stream().anyMatch(PermitsAstIndex.ImportFact::errorSentinel),
        "the fixture's import must carry the errorSentinel — the "
            + " error-folding keyword spelling");
    int baseStart = declarationStartOf(baseFile, "Base");
    Assertions.assertTrue(
        WildcardBindingUniverse.qualifierShadowedByInScopeType(
            scan, baseFile, baseStart, "q"),
        "a malformed on-demand import leaves the imported names "
            + " unenumerable — the arm retains name-independently");
  }

  /**
   * Decision: the ENCLOSING consult abstains over a superclass with
   * an invalid own edge — the resolved Mid's own `extends
   * FinalBase` (javac "cannot inherit from final"; probed, the h26
   * fixture) must flip the member hit to the abstention, never a
   * resolution minted over rejected source — the consult validates
   * only the enclosingLevel→superclass edge and the own-edges gate
   * closes the gap. The
   * CLEAN twin keeps the hit (the gate never over-fires on legal
   * source).
   */
  @Test
  void enclosingInvalidSuperclassEdgeAbstains() throws IOException {
    Path root = root("cr7-enclosing-invalid-edge");
    write(root, "p/FinalBase.java",
        "package p;\n"
            + "public final class FinalBase {}\n");
    write(root, "p/Top.java",
        "package p;\n"
            + "public class Top {\n"
            + "  public static class Mid extends FinalBase {\n"
            + "    public static class Path {}\n"
            + "  }\n"
            + "  public static class L extends Mid {\n"
            + "  }\n"
            + "}\n");
    SourceMetadataScanner scan = scanner("cr7-enclosing-invalid-edge", root);
    SourceMetadataScannerState.SourceFile topFile =
        scan.sourceFile("p.Top").orElseThrow();
    WildcardBindingUniverse.TypeResolution invalid =
        WildcardBindingUniverse.enclosingInheritedScopeType(scan, topFile,
            "p.Top$L", "Path", new HashSet<>());
    Assertions.assertTrue(invalid.abstain(),
        "Mid extends FinalBase is javac-rejected — the enclosing "
            + " consult abstains over Mid's members, never the hit");

    Path cleanRoot = root("cr7-enclosing-clean-edge");
    write(cleanRoot, "p/Top.java",
        "package p;\n"
            + "public class Top {\n"
            + "  public static class Mid {\n"
            + "    public static class Path {}\n"
            + "  }\n"
            + "  public static class L extends Mid {\n"
            + "  }\n"
            + "}\n");
    SourceMetadataScanner cleanScan =
        scanner("cr7-enclosing-clean-edge", cleanRoot);
    SourceMetadataScannerState.SourceFile cleanTop =
        cleanScan.sourceFile("p.Top").orElseThrow();
    WildcardBindingUniverse.TypeResolution clean =
        WildcardBindingUniverse.enclosingInheritedScopeType(cleanScan,
            cleanTop, "p.Top$L", "Path", new HashSet<>());
    Assertions.assertFalse(clean.abstain(),
        "the CLEAN twin keeps the hit — the gate never over-fires "
            + " on legal source");
  }

  /**
   * Decision: the WALK lane abstains over a superclass with an
   * invalid own edge — `L extends Ord` where `Ord extends
   * FinalBase` and Ord declares the member: the walk currently
   * mints the SHADOWED definite (the inherited-member hit fires
   * with no own-edge validation; deeperHierarchyAbstains covers
   * only the empty-member path) and must abstain — the same class
   * the H23/18b cells established. The CLEAN twin
   * keeps the SHADOWED (definite beats abstention over LEGAL
   * source).
   */
  @Test
  void walkInvalidSuperclassEdgeAbstains() throws IOException {
    Path root = root("cr7-walk-invalid-edge");
    write(root, "demo/FinalBase.java",
        "package demo;\n"
            + "public final class FinalBase {}\n");
    write(root, "demo/Ord.java",
        "package demo;\n"
            + "public class Ord extends FinalBase {\n"
            + "  public static class Path {}\n"
            + "}\n");
    write(root, "demo/L.java",
        "package demo;\n"
            + "public class L extends Ord {}\n");
    SourceMetadataScanner scan = scanner("cr7-walk-invalid-edge", root);
    SourceMetadataScannerState.SourceFile lFile =
        scan.sourceFile("demo.L").orElseThrow();
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        WildcardBindingUniverse.levelInheritedVerdict(scan, lFile,
            "demo.L", "Path"),
        "Ord extends FinalBase is javac-rejected — the walk "
            + " abstains, never the SHADOWED definite over rejected "
            + " source");

    Path cleanRoot = root("cr7-walk-clean-edge");
    write(cleanRoot, "demo/Ord.java",
        "package demo;\n"
            + "public class Ord {\n"
            + "  public static class Path {}\n"
            + "}\n");
    write(cleanRoot, "demo/L.java",
        "package demo;\n"
            + "public class L extends Ord {}\n");
    SourceMetadataScanner cleanScan =
        scanner("cr7-walk-clean-edge", cleanRoot);
    SourceMetadataScannerState.SourceFile cleanL =
        cleanScan.sourceFile("demo.L").orElseThrow();
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        WildcardBindingUniverse.levelInheritedVerdict(cleanScan, cleanL,
            "demo.L", "Path"),
        "the CLEAN twin keeps the SHADOWED — definite beats the "
            + " abstention over LEGAL source; the gate never "
            + " over-fires");
  }

  /**
   * Decision: the CYCLIC hierarchy terminates — Child extends Mid,
   * Mid extends X, X extends Child (javac: cyclic inheritance): the
   * supplier consult must terminate with the bounded retain, never
   * hang (the seeded defensive set breaks the mutual-recursion
   * arc). BORN-GREEN at base (the cyclic edge gate already retains
   * on the direct pair; the cell pins the three-hop arc the new
   * consults must not unbound).
   */
  @Test
  void cyclicHierarchyTerminatesBounded() throws IOException {
    Path root = root("cr7-cyclic-termination");
    write(root, "p/Child.java",
        "package p;\n"
            + "public class Child extends Mid {}\n");
    write(root, "p/Mid.java",
        "package p;\n"
            + "public class Mid extends X {}\n");
    write(root, "p/X.java",
        "package p;\n"
            + "public class X extends Child {}\n");
    SourceMetadataScanner scan = scanner("cr7-cyclic-termination", root);
    SourceMetadataScannerState.SourceFile childFile =
        scan.sourceFile("p.Child").orElseThrow();
    Assertions.assertTrue(
        WildcardBindingSuppliers.onDemandSupplierPresent(scan, childFile,
            "p.Child", "Path", true, null),
        "the three-hop cyclic hierarchy terminates with the bounded "
            + " retain — the seeded set breaks the re-entrant arc");
    // The walk-lane gate and the enclosing gate run the same cyclic
    // fixture — every consult the batch touched must terminate.
    Assertions.assertNotNull(
        WildcardBindingUniverse.levelInheritedVerdict(scan, childFile,
            "p.Child", "Path"),
        "the walk lane terminates over the cyclic hierarchy");
    Assertions.assertNotNull(
        WildcardBindingUniverse.enclosingInheritedScopeType(scan,
            childFile, "p.Child", "Path", new HashSet<>()),
        "the enclosing consult terminates over the cyclic hierarchy");
  }

  /**
   * Decision: a SAME-PACKAGE top-level declaration SHADOWS the
   * implicit java.lang import — assertTrue at the guard (JLS 6.4.1:
   * same-package types beat on-demand imports; the guard's earlier
   * arm fires — the java.lang consult never needs its own
   * exclusion). BORN-GREEN at base; the mutation probe (breaking
   * the earlier arm) is the discriminator.
   */
  @Test
  void javalangShadowedBySamePackageDeclarationRetains()
      throws IOException {
    Path root = root("cr7-javalang-shadowed");
    write(root, "module-info.java",
        "module m {\n"
            + "  exports p;\n"
            + "}\n");
    write(root, "p/Thread.java",
        "package p;\n"
            + "public class Thread {\n"
            + "  public static final class Child {}\n"
            + "}\n");
    write(root, "p/Base.java",
        "package p;\n"
            + "public sealed class Base permits Thread.Child {}\n");
    SourceMetadataScanner scan = scanner("cr7-javalang-shadowed", root);
    SourceMetadataScannerState.SourceFile baseFile =
        scan.sourceFile("p.Base").orElseThrow();
    int baseStart = declarationStartOf(baseFile, "Base");
    Assertions.assertTrue(
        WildcardBindingUniverse.qualifierShadowedByInScopeType(
            scan, baseFile, baseStart, "Thread"),
        "the same-package top-level Thread binds the qualifier "
            + " (JLS 6.4.1) — the earlier arm fires and the "
            + " declaration's own member reading stays reachable");
  }

  /**
   * Decision: a PACKAGE-PRIVATE implements target cross-package
   * RETAINS — assertFalse (probed P4: "I is not public in p; cannot
   * be accessed from outside package" — the implements lane must
   * check target accessibility from the prefix's declaration scope
   * before SKIP or ADMIT; both are clears). RED at head.
   */
  @Test
  void packagePrivateImplementsTargetRetains() throws IOException {
    Path root = root("cr4-package-private-implements");
    write(root, "p/I.java",
        "package p;\n"
            + "interface I {}\n");
    write(root, "q/Child.java",
        "package q;\n"
            + "import p.I;\n"
            + "public class Child implements I {\n"
            + "  private static class Path {}\n"
            + "}\n");
    Assertions.assertFalse(
        hierarchyAdmits("cr4-package-private-implements", root,
            "q.Child"),
        "the package-private I is javac-inaccessible cross-package"
            + " (probed P4) — the implements-lane accessibility check"
            + " retains, never the clear over the invalid edge");
  }

  /**
   * Decision: the PUBLIC implements target control ADMITS —
   * assertTrue (probed P4b). Control.
   */
  @Test
  void publicImplementsTargetAdmits() throws IOException {
    Path root = root("cr4-public-implements");
    write(root, "p/I.java",
        "package p;\n"
            + "public interface I {}\n");
    write(root, "q/Child.java",
        "package q;\n"
            + "import p.I;\n"
            + "public class Child implements I {\n"
            + "}\n");
    Assertions.assertTrue(
        hierarchyAdmits("cr4-public-implements", root, "q.Child"),
        "the public I is accessible (probed P4b) — the legal"
            + " hierarchy admits");
  }

  /**
   * Decision: a PRIVATE implements target in the same top-level body
   * ADMITS — assertTrue (probed PG8: JLS 6.6.1's private access spans
   * the whole top-level body; the implements lane needs the
   * same-body arm). RED at head if the lane uses the import walk.
   */
  @Test
  void privateImplementsSameBodyAdmits() throws IOException {
    Path root = root("cr4-private-same-body");
    write(root, "p/Holder.java",
        "package p;\n"
            + "public class Holder {\n"
            + "  private interface I {}\n"
            + "  public static class Child implements I {}\n"
            + "}\n");
    Assertions.assertTrue(
        hierarchyAdmits("cr4-private-same-body", root, "p.Holder"
            + ".Child"),
        "the private I is accessible within the same top-level body"
            + " (probed PG8, JLS 6.6.1) — the implements lane's"
            + " same-body arm admits");
  }

  /**
   * Decision: MIXED locality in an unnamed module RETAINS —
   * assertFalse (probed P5: `permits Child, q.Other` — one
   * cross-package entry invalidates the whole unnamed-module list;
   * the locality rule must fire PER ENTRY, not only for the prefix).
   * RED at head.
   */
  @Test
  void mixedLocalityPermitsRetains() throws IOException {
    Path root = root("cr4-mixed-locality");
    write(root, "p/Base.java",
        "package p;\n"
            + "public sealed class Base permits Child, q.Other {}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "final class Child extends Base {}\n");
    write(root, "q/Other.java",
        "package q;\n"
            + "public final class Other extends p.Base {}\n");
    Assertions.assertFalse(
        hierarchyAdmits("cr4-mixed-locality", root, "p.Child"),
        "one cross-package entry invalidates the whole unnamed-module"
            + " permits list (probed P5) — the per-entry locality gate"
            + " retains, never the prefix-only admit");
  }

  /**
   * Decision: the NAMED-MODULE mixed control ADMITS — assertTrue
   * (probed P5b). Control.
   */
  @Test
  void namedModuleMixedLocalityAdmits() throws IOException {
    Path root = root("cr4-named-module-mixed");
    write(root, "module-info.java",
        "module m {\n"
            + "  exports p;\n"
            + "  exports q;\n"
            + "}\n");
    write(root, "p/Base.java",
        "package p;\n"
            + "public sealed class Base permits Child, q.Other {}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "final class Child extends Base {}\n");
    write(root, "q/Other.java",
        "package q;\n"
            + "public final class Other extends p.Base {}\n");
    Assertions.assertTrue(
        hierarchyAdmits("cr4-named-module-mixed", root, "p.Child"),
        "the named-module mixed list is legal (probed P5b) — the"
            + " per-entry gate admits");
  }

  /**
   * Decision: the SINGLE-ENTRY unnamed control ADMITS — assertTrue
   * (probed P5c: `permits Child` same-package unnamed is legal).
   * Control: the per-entry gate must not over-retain.
   */
  @Test
  void singleEntryUnnamedAdmits() throws IOException {
    Path root = root("cr4-single-unnamed");
    write(root, "p/Base.java",
        "package p;\n"
            + "public sealed class Base permits Child {}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "final class Child extends Base {}\n");
    Assertions.assertTrue(
        hierarchyAdmits("cr4-single-unnamed", root, "p.Child"),
        "the single same-package entry is legal unnamed (probed P5c)"
            + " — the per-entry gate admits");
  }

  /**
   * Decision: the IMPLEMENTS-slice wildcard gate in the walk lane
   * (CR4 row 18b, the IMPWLK probe under the pinned 17.0.21.1+2:
   * {@code class L extends Ord implements I<?>} is "unexpected type"
   * — javac-rejected source). The walk's inherited-member consult
   * must ABSTAIN over the rejected CU, never the SHADOWED definite
   * the Ord resolution mints BEFORE the implements abstention
   * (firstNameVerdict's 4-before-4b ordering fires the inherited hit
   * first). Control: the CLEAN {@code implements I} twin keeps the
   * walk's SHADOWED — definite beats the implements abstention over
   * LEGAL source, and the gate never over-fires.
   */
  @Test
  void implementsSliceWildcardRetains() throws IOException {
    Path root = root("cr4-implements-wildcard");
    write(root, "demo/Ord.java",
        "package demo;\n"
            + "public class Ord {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/I.java",
        "package demo;\n"
            + "public interface I<T> {\n"
            + "}\n");
    write(root, "demo/L.java",
        "package demo;\n"
            + "public class L extends Ord implements I<?> {\n"
            + "}\n");
    SourceMetadataScanner scan = scanner("cr4-implements-wildcard", root);
    SourceMetadataScannerState.SourceFile lFile =
        scan.sourceFile("demo.L").orElseThrow();
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        WildcardBindingUniverse.levelInheritedVerdict(scan, lFile,
            "demo.L", "Path"),
        "an `implements I<?>` wildcard-bearing CU is javac-rejected"
            + " source (probed IMPWLK) — the walk abstains, never the"
            + " SHADOWED definite the extends resolution mints before"
            + " the implements abstention");

    Path cleanRoot = root("cr4-implements-clean");
    write(cleanRoot, "demo/Ord.java",
        "package demo;\n"
            + "public class Ord {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(cleanRoot, "demo/I.java",
        "package demo;\n"
            + "public interface I<T> {\n"
            + "}\n");
    write(cleanRoot, "demo/L.java",
        "package demo;\n"
            + "public class L extends Ord implements I {\n"
            + "}\n");
    SourceMetadataScanner cleanScan =
        scanner("cr4-implements-clean", cleanRoot);
    SourceMetadataScannerState.SourceFile cleanFile =
        cleanScan.sourceFile("demo.L").orElseThrow();
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        WildcardBindingUniverse.levelInheritedVerdict(cleanScan,
            cleanFile, "demo.L", "Path"),
        "the clean `implements I` control keeps the walk's own"
            + " verdict — the SHADOWED definite over LEGAL source"
            + " stands (definite beats the implements abstention, the"
            + " 4-before-4b order) and the wildcard gate never"
            + " over-fires");
  }

  /**
   * Decision: the SEALED-SUBINTERFACE matrix arm (CR4 row 26 / OCR
   * n=22, javac-probed clean under the pinned 17.0.21.1+2): an
   * EXPLICIT sealed interface-kind subinterface of a sealed parent —
   * {@code public sealed interface Sub extends I permits Impl} — is
   * LEGAL Java. A gate that accepts only the non-sealed spelling on
   * the interface kind retains legal code — this cell pins the
   * ADMIT and closes the matrix arm the Q17ba cell left unprobed.
   */
  @Test
  void sealedInterfaceSubinterfaceAdmits() throws IOException {
    Path root = root("cr4-sealed-subinterface");
    write(root, "p/I.java",
        "package p;\n"
            + "public sealed interface I permits Sub {\n"
            + "}\n");
    write(root, "p/Sub.java",
        "package p;\n"
            + "public sealed interface Sub extends I permits Impl {\n"
            + "}\n");
    write(root, "p/Impl.java",
        "package p;\n"
            + "public final class Impl implements Sub {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Sub.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertTrue(
        hierarchyAdmits("cr4-sealed-subinterface", root, "p.Sub"),
        "an explicit sealed subinterface of a sealed parent is legal"
            + " Java (the round-26 javac probe: clean compile) — the"
            + " modifier matrix admits it, never the"
            + " non-sealed-only retain");
    // The per-name predicate's DECLARATION-IDENTITY dedup pinned
    // directly (the review's finding: the q17u fixture's ordinary
    // p.Iface ABSTAINS, so its composed rejection never reached the
    // identity set — removing the dedup left that assertion
    // passing). THIS fixture's interface-extends target p.I
    // RESOLVES (sealed, permits Sub): the already-recorded identity
    // rejects; the fresh-identity control admits.
    SourceMetadataScanner dedupScan =
        scanner("cr4-sealed-subinterface", root);
    WildcardBindingUniverse.ResolvedType dedupSub =
        WildcardBindingUniverse.resolveDotted(dedupScan, "p.Sub");
    Assertions.assertNotNull(dedupSub,
        "the fixture's prefix must resolve: p.Sub");
    WildcardBindingUniverse.TypeResolution dedupIResolution =
        WildcardBindingUniverse.fullUniverseTypeFile(dedupScan,
            dedupSub.file(), dedupSub.declaredName(), "I",
            new HashSet<>());
    Assertions.assertNotNull(dedupIResolution.resolved(),
        "the fixture's sealed extends target must resolve: p.I");
    Assertions.assertFalse(
        WildcardBindingSuppliers.directMemberEdgeNameValid(
            dedupScan, dedupSub, "I", dedupIResolution,
            new HashSet<>(),
            new HashSet<>(Set.of(
                dedupIResolution.resolved().file().path() + "::"
                    + dedupIResolution.resolved().declarationStart()))),
        "an already-recorded resolved identity rejects the edge — "
            + " the declaration-identity dedup (the key is "
            + " path::declarationStart)");
    Assertions.assertTrue(
        WildcardBindingSuppliers.directMemberEdgeNameValid(
            dedupScan, dedupSub, "I", dedupIResolution,
            new HashSet<>(), new HashSet<>()),
        "the fresh-identity control takes the sealed-admission path "
            + " — the edge admits with an empty identity set");
  }

  /**
   * Decision: a method-LOCAL class in the enclosing body does NOT
   * block the package reading — assertTrue (probed L1: a local
   * `class q {}` inside one of Outer's methods is scoped to the
   * BLOCK, never to Base's permits clause — the legal hierarchy
   * compiles).
   */
  @Test
  void localClassQualifierDoesNotBlockAdmits() throws IOException {
    Path root = root("cr3b-local-class");
    write(root, "module-info.java",
        "module m {\n"
            + "  exports p;\n"
            + "  exports q;\n"
            + "}\n");
    write(root, "p/Outer.java",
        "package p;\n"
            + "public class Outer {\n"
            + "  void m() {\n"
            + "    class q {}\n"
            + "  }\n"
            + "  public static sealed class Base permits q.Child {}\n"
            + "}\n");
    write(root, "q/Child.java",
        "package q;\n"
            + "public final class Child extends p.Outer.Base {}\n");
    Assertions.assertTrue(
        inheritedGatesAdmit("cr3b-local-class", root, "q.Child",
            "p.Outer.Base"),
        "a method-local class is scoped to its block (probed L1) —"
            + " never to a sibling declaration's permits clause; the"
            + " package reading applies and the legal hierarchy"
            + " admits");
  }

  /**
   * Decision: a member of an ANONYMOUS body does NOT block the
   * package reading — assertTrue (probed L1b: a member declared
   * inside `new Object() { class q {} }` in one of Outer's methods
   * is scoped to the anonymous body, never to Base's permits
   * clause).
   */
  @Test
  void anonymousBodyQualifierDoesNotBlockAdmits() throws IOException {
    Path root = root("cr3b-anonymous-body");
    write(root, "module-info.java",
        "module m {\n"
            + "  exports p;\n"
            + "  exports q;\n"
            + "}\n");
    write(root, "p/Outer.java",
        "package p;\n"
            + "public class Outer {\n"
            + "  void m() {\n"
            + "    new Object() {\n"
            + "      class q {}\n"
            + "    };\n"
            + "  }\n"
            + "  public static sealed class Base permits q.Child {}\n"
            + "}\n");
    write(root, "q/Child.java",
        "package q;\n"
            + "public final class Child extends p.Outer.Base {}\n");
    Assertions.assertTrue(
        inheritedGatesAdmit("cr3b-anonymous-body", root, "q.Child",
            "p.Outer.Base"),
        "an anonymous body's member is scoped to that body (probed"
            + " L1b) — the package reading applies and the legal"
            + " hierarchy admits");
  }


  /**
   * Decision: a FIELD named like the qualifier does NOT block the
   * package reading — assertTrue (probed Ff: `Base permits q.Child
   * { Object q; }` compiles — a field's scope is the body, and the
   * permits clause precedes it, the JDK-4901280 boundary). Control:
   * pins the non-type scope boundary.
   */
  @Test
  void fieldQualifierDoesNotBlockAdmits() throws IOException {
    Path root = root("cr3b-field-qualifier");
    write(root, "module-info.java",
        "module m {\n"
            + "  exports p;\n"
            + "  exports q;\n"
            + "}\n");
    write(root, "p/Base.java",
        "package p;\n"
            + "public sealed class Base permits q.Child {\n"
            + "  Object q;\n"
            + "}\n");
    write(root, "q/Child.java",
        "package q;\n"
            + "public final class Child extends p.Base {}\n");
    Assertions.assertTrue(
        inheritedGatesAdmit("cr3b-field-qualifier", root, "q.Child",
            "p.Base"),
        "a field named like the qualifier is not in scope at the"
            + " header (probed Ff, the JDK-4901280 boundary) — the"
            + " package reading applies and the legal hierarchy"
            + " admits");
  }

  /**
   * Decision: the sealed type's OWN type parameter named like the
   * qualifier DOES block the package reading — assertFalse (probed
   * Tp: `Base<q> permits q.Child` draws "cannot select from a type
   * variable" — JLS 6.3 scopes a class's type parameters over its
   * whole declaration INCLUDING the header, unlike its members).
   */
  @Test
  void ownTypeParameterQualifierRetains() throws IOException {
    Path root = root("cr3b-own-typeparameter");
    write(root, "module-info.java",
        "module m {\n"
            + "  exports p;\n"
            + "  exports q;\n"
            + "}\n");
    write(root, "p/Base.java",
        "package p;\n"
            + "public sealed class Base<q> permits q.Child {\n"
            + "}\n");
    write(root, "q/Child.java",
        "package q;\n"
            + "public final class Child extends p.Base {}\n");
    Assertions.assertFalse(
        inheritedGatesAdmit("cr3b-own-typeparameter", root, "q.Child",
            "p.Base"),
        "the sealed type's own type parameter is in scope at its"
            + " header (probed Tp — unlike its members) — the package"
            + " reading is unavailable and the consult retains");
  }

  /**
   * Decision: an ENCLOSING class's type parameter named like the
   * qualifier DOES block the package reading — assertFalse (probed
   * Tp2: `Outer<q> { static sealed class Base permits q.Child }`
   * draws "non-static type variable q cannot be referenced from a
   * static context" — the enclosing clause spans the nested
   * declaration's header).
   */
  @Test
  void enclosingTypeParameterQualifierRetains() throws IOException {
    Path root = root("cr3b-enclosing-typeparameter");
    write(root, "module-info.java",
        "module m {\n"
            + "  exports p;\n"
            + "  exports q;\n"
            + "}\n");
    write(root, "p/Outer.java",
        "package p;\n"
            + "public class Outer<q> {\n"
            + "  public static sealed class Base permits q.Child {}\n"
            + "}\n");
    write(root, "q/Child.java",
        "package q;\n"
            + "public final class Child extends p.Outer.Base {}\n");
    Assertions.assertFalse(
        inheritedGatesAdmit("cr3b-enclosing-typeparameter", root,
            "q.Child", "p.Outer.Base"),
        "the enclosing class's type parameter spans Base's header"
            + " (probed Tp2) — the package reading is unavailable and"
            + " the consult retains");
  }

  /**
   * Decision: a literal-$ CYCLIC pair RETAINS — assertFalse (the
   * cyclic back-edge check reads the occurrence's simple name from
   * the positional chain head; a last-$/. split reads "X" for C$X,
   * misses the verbatim C$X back-edge token, and admits the cyclic
   * hierarchy — the identity read closes it). The Base-side
   * direction (whose split is correct either way) stays a control.
   * The pair shares ONE file: the cyclic consult is same-file by
   * design (the R17 "DIRECT cyclic pair" scope).
   *
   * <p>REGISTERED RESIDUAL: a CROSS-FILE cyclic pair sits outside
   * the same-file guard by design — the occurrence-lane cyclic work
   * owns it.
   * FIXTURE RECEIPT (CR4 n=21, the Fixtures-Are-Java split): the
   * pre-CR4 fixture declared two PUBLIC top-level types in Cyc.java
   * where javac rejects the CU at the FILENAME rule first ("class
   * C$X is public, should be declared in a file named C$X.java") —
   * independently of the cyclic defect, so both assertFalse
   * directions retained over the unmodeled error. The split keeps
   * ONE file (the same-file cyclic guard IS the mechanism), names it
   * after its single public type, and DE-PUBLICIZES C$X — the cyclic
   * inheritance error becomes the CU's only defect (javac-probed:
   * exactly one error, "cyclic inheritance involving C$X").
   */
  @Test
  void literalDollarCyclicPairRetains() throws IOException {
    Path root = root("cr2-literal-dollar-cyclic");
    write(root, "p/Base.java",
        "package p;\n"
            + "class C$X extends Base {}\n"
            + "public class Base extends C$X {}\n");
    Assertions.assertFalse(
        hierarchyAdmits("cr2-literal-dollar-cyclic", root, "p.C$X"),
        "the C$X-side cyclic pair must retain — the occurrence's"
            + " identity-based simple name C$X matches the back-edge"
            + " token, the mis-split X never does");
    Assertions.assertFalse(
        hierarchyAdmits("cr2-literal-dollar-cyclic", root, "p.Base"),
        "the Base-side direction (whose split was always correct)"
            + " retains — the pass-both control");
  }

  /**
   * Decision: a PLAIN sibling of a literal-$ SEALED supertype rejects
   * the inference sweep — assertFalse on hierarchyEdgesValid (the
   * sibling-naming matcher's mangled spellings (X / p.C.X) never
   * matched the sibling's verbatim C$X extends token, so the plain
   * sibling was EXCLUDED from the reverse-coverage sweep and the
   * non-sealed prefix FALSE-ADMITTED at head — the sweep's
   * false-DEFINITE direction; probed javac: the plain sibling is
   * javac-rejected and flips the CU). RED at head in the ADMIT
   * direction.
   * FIXTURE RECEIPT (CR4 n=17, the Fixtures-Are-Java split): the
   * pre-CR4 fixture declared THREE public top-level types in CX.java
   * where javac rejects the CU at the FILENAME rule first — before
   * the sealed-sibling defect this cell pins. The split renames the
   * file after its single public type (C$X.java) and DE-PUBLICIZES
   * S1/S2 — the plain-sibling sealed defect becomes the CU's only
   * error (javac-probed: exactly one, "sealed or non-sealed
   * modifiers expected" on S2).
   */
  @Test
  void literalDollarSealedSupertypeSiblingSweepRejects()
      throws IOException {
    Path root = root("cr2-literal-dollar-sweep");
    write(root, "p/C$X.java",
        "package p;\n"
            + "public sealed interface C$X {}\n"
            + "non-sealed interface S1 extends C$X {}\n"
            + "interface S2 extends C$X {}\n");
    Assertions.assertFalse(
        hierarchyAdmits("cr2-literal-dollar-sweep", root, "p.S1"),
        "the plain sibling S2 must be SEEN by the sweep (its"
            + " verbatim C$X extends entry matches the identity-based"
            + " spellings) and reject the inference — never the"
            + " mangled-spelling exclusion that false-admitted");
  }

  /**
   * The two-root scanner variant (the CR2 cross-root cell): a second
   * INCLUDED declared root beside the standard one — the governing
   * -root lookup's cross-root direction needs two distinct roots in
   * the walk.
   */
  private SourceMetadataScanner twoRootScanner(String id, Path first,
      Path second) {
    return new SourceMetadataScanner(predicateBuilder(id)
        .sourceRoot("src/main/java", first,
            AnalysisContext.Scope.PRODUCTION, true)
        .sourceRoot("src/other/java", second,
            AnalysisContext.Scope.PRODUCTION, true).build());
  }
}
