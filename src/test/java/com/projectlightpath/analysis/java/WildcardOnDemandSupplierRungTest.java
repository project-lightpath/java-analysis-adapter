package com.projectlightpath.analysis.java;

import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.write;

import java.io.IOException;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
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

  /** Decision: a protected superclass reached through the prefix chain's subclass scope ADMITS — assertTrue (JLS 6.6.2). */
  @Test
  void protectedSuperclassThroughSubclassAdmits() throws IOException {
    Path root = root("q15-protected-subclass-scope");
    write(root, "a/Parent.java",
        "package a;\n"
            + "public class Parent {\n"
            + "  protected static class Base {}\n"
            + "}\n");
    write(root, "b/Outer.java",
        "package b;\n"
            + "import a.Parent;\n"
            + "public class Outer extends Parent {\n"
            + "  public static class Child extends Parent.Base {}\n"
            + "}\n");
    Assertions.assertTrue(
        inheritedGatesAdmit("q15-protected-subclass-scope", root,
            "b.Outer.Child", "a.Parent.Base"),
        "JLS 6.6.2: the protected member type is accessible inside"
            + " the subclass body — the edge admits");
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

  /** Decision: a QUALIFIED same-file back edge is the same direct cycle — assertFalse on supplierEdgeValid. */
  @Test
  void qualifiedBackEdgeSameFileCycleRetains() throws IOException {
    Path root = root("q17-qualified-back-edge");
    write(root, "p/Cycle.java",
        "package p;\n"
            + "class A extends B {}\n"
            + "class B extends p.A {}\n");
    Assertions.assertFalse(
        supplierEdgeAdmits("q17-qualified-back-edge", root, "p.A",
            "B"),
        "the package-qualified back edge names the same-file"
            + " occurrence — the pair is cyclic and retains");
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
    // fallback-scoped).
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
            + "final class Top$Usage extends Top {\n"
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

  // The first-review fix family: declaration-scope accessibility,
  // literal-$ spellings, cross-package fail-closure, facts-first
  // implements reads.

  /** The F1 fixture: a private superclass inside Outer's top-level
   *  body, a same-file sibling top-level reaching for it, and a
   *  private Path member on the prefix. */
  private Path privateSuperclassFixture(String id) throws IOException {
    Path sourceRoot = root(id);
    write(sourceRoot, "p/Outer.java",
        "package p;\n"
            + "public class Outer {\n"
            + "  private static class Base {}\n"
            + "  public static class Child extends Base {\n"
            + "    private @interface Path {}\n"
            + "  }\n"
            + "}\n"
            + "class OtherTop {\n"
            + "  public static class ChildX extends Outer.Base {}\n"
            + "}\n");
    return sourceRoot;
  }

  /** Decision: a private superclass inside the prefix's top-level body admits (JLS 6.6.1) — assertTrue on inheritedEdgeGatesValid. */
  @Test
  void privateSuperclassSameTopLevelBodyAdmits() throws IOException {
    Path sourceRoot =
        privateSuperclassFixture("f1-private-superclass");
    Assertions.assertTrue(
        inheritedGatesAdmit("f1-private-superclass", sourceRoot,
            "p.Outer.Child", "p.Outer.Base"),
        "a private supertype in the same top-level body is legal"
            + " Java — the declaration scope admits");
  }

  /** Decision: a private superclass outside the prefix's top-level body retains even in the same FILE — assertFalse (the body is the unit). */
  @Test
  void privateSuperclassSameFileSiblingTopLevelBodyRetains()
      throws IOException {
    Path sourceRoot =
        privateSuperclassFixture("f1-sibling-top-level");
    Assertions.assertFalse(
        inheritedGatesAdmit("f1-sibling-top-level", sourceRoot,
            "p.OtherTop.ChildX", "p.Outer.Base"),
        "a sibling top-level in the same file cannot reach the"
            + " private supertype");
  }

  /** Decision: the admitted private-superclass edge flows to the member gate — assertFalse on onDemandSupplierPresent (false = excluded). */
  @Test
  void privateSuperclassEdgeAdmitsPathMemberExcluded()
      throws IOException {
    Path sourceRoot =
        privateSuperclassFixture("f1-path-member");
    SourceMetadataScanner scan =
        scanner("f1-path-member", sourceRoot);
    SourceMetadataScannerState.SourceFile importer =
        scan.sourceFile("p.Outer").orElseThrow();
    Assertions.assertFalse(
        WildcardBindingSuppliers.onDemandSupplierPresent(scan,
            importer, "p.Outer.Child", "Path", false, null),
        "the private Path member is excluded once the hierarchy"
            + " admits, never retained at the edge");
  }

  /** Decision: a qualified permits entry naming a literal-$ identifier admits — assertTrue (the identifier's own $ survives the dotted form). */
  @Test
  void literalDollarPermitsEntryAdmits() throws IOException {
    Path sourceRoot = root("f2-literal-dollar-entry");
    write(sourceRoot, "p/Base.java",
        "package p;\n"
            + "public sealed class Base permits p.C$X {}\n");
    write(sourceRoot, "p/C$X.java",
        "package p;\n"
            + "public final class C$X extends Base {}\n");
    Assertions.assertTrue(
        hierarchyAdmits("f2-literal-dollar-entry", sourceRoot,
            "p.C$X"),
        "the permitted edge admits — the qualified entry matches the"
            + " prefix's own $-bearing spelling");
  }

  /** Decision: a permits entry naming a NESTED type never admits a literal-$ prefix — assertFalse over the duplicate-class error-typed source. */
  @Test
  void nestedDottedEntryNeverAdmitsLiteralDollarPrefix()
      throws IOException {
    Path sourceRoot = root("f2-nested-dotted-conflation");
    write(sourceRoot, "p/Base.java",
        "package p;\n"
            + "public sealed class Base permits p.C.X {}\n");
    write(sourceRoot, "p/C.java",
        "package p;\n"
            + "public class C {\n"
            + "  public static final class X extends Base {}\n"
            + "}\n");
    write(sourceRoot, "p/C$X.java",
        "package p;\n"
            + "final class C$X extends Base {}\n");
    Assertions.assertFalse(
        hierarchyAdmits("f2-nested-dotted-conflation", sourceRoot,
            "p.C$X"),
        "the entry names the nested X — the literal-$ prefix must"
            + " retain over the javac-rejected source");
  }

  /** Decision: a PLAIN sibling over a literal-$ sealed superclass retains — assertFalse (the sweep matches the sibling's own spelling and rejects). */
  @Test
  void plainSiblingOverLiteralDollarSealedSuperclassRetains()
      throws IOException {
    Path sourceRoot = root("f2-plain-sibling-sweep");
    write(sourceRoot, "Holder.java",
        "sealed class S$up {}\n"
            + "public final class Holder extends S$up {}\n"
            + "class Sib extends S$up {}\n");
    Assertions.assertFalse(
        hierarchyAdmits("f2-plain-sibling-sweep", sourceRoot,
            "Holder"),
        "the unmodified sibling makes the CU error-typed — the sweep"
            + " retains, never a clear over it");
  }

  /** Decision: a literal-$ sealed superclass admits its permitted same-file subtype — assertTrue (the identity lane reads the declaration's spellings). */
  @Test
  void literalDollarSealedSuperclassExplicitPermitsAdmits()
      throws IOException {
    Path sourceRoot = root("f2-literal-dollar-superclass");
    write(sourceRoot, "p/B$ase.java",
        "package p;\n"
            + "public sealed class B$ase permits Holder {}\n"
            + "final class Holder extends B$ase {}\n");
    Assertions.assertTrue(
        hierarchyAdmits("f2-literal-dollar-superclass", sourceRoot,
            "p.Holder"),
        "the unqualified extends token matches the superclass's own"
            + " spelling — the permitted edge admits");
  }

  /** Decision: a cross-package permits entry retains in an unnamed module — assertFalse (fail-closed until module status is modeled). */
  @Test
  void crossPackagePermitsEntryRetainsUnnamedModule()
      throws IOException {
    Path sourceRoot = root("f3-cross-package");
    write(sourceRoot, "p/Base.java",
        "package p;\n"
            + "public sealed class Base permits q.Child {}\n");
    write(sourceRoot, "q/Child.java",
        "package q;\n"
            + "import p.Base;\n"
            + "public final class Child extends Base {}\n");
    Assertions.assertFalse(
        hierarchyAdmits("f3-cross-package", sourceRoot, "q.Child"),
        "a cross-package permits entry is javac-rejected in an"
            + " unnamed module — the entry retains, fail-closed");
  }

  /** Decision: a permits entry colliding with a DIFFERENT nested type never admits the top-level namesake — assertFalse over the invalid-permits source. */
  @Test
  void doubledPackageCollisionEntryRetains() throws IOException {
    Path sourceRoot = root("f3-doubled-package-collision");
    write(sourceRoot, "p/Base.java",
        "package p;\n"
            + "public sealed class Base permits p.p.Child {}\n");
    write(sourceRoot, "p/p.java",
        "package p;\n"
            + "public class p {\n"
            + "  public static final class Child extends Base {}\n"
            + "}\n");
    write(sourceRoot, "p/Child.java",
        "package p;\n"
            + "public final class Child extends Base {}\n");
    Assertions.assertFalse(
        hierarchyAdmits("f3-doubled-package-collision", sourceRoot,
            "p.Child"),
        "the entry names the NESTED Child — the top-level namesake"
            + " must retain over the javac-rejected source");
  }

  /** The F4 fixture: a TYPE_USE-annotated implements entry (the
   *  @Target makes the source legal; the defect is the adapter's
   *  textual read). */
  private Path annotatedImplementsFixture(String id,
      boolean withPathMember) throws IOException {
    Path sourceRoot = root(id);
    write(sourceRoot, "p/Base.java",
        "package p;\n"
            + "public sealed class Base permits Child {}\n"
            + "@java.lang.annotation.Target("
            + "java.lang.annotation.ElementType.TYPE_USE)\n"
            + "@interface TypeUseMarker {}\n"
            + "interface I {}\n");
    write(sourceRoot, "p/Child.java",
        "package p;\n"
            + "public final class Child extends Base"
            + " implements @TypeUseMarker I {"
            + (withPathMember ? " private @interface Path {} " : "")
            + "}\n");
    return sourceRoot;
  }

  /** Decision: a TYPE_USE annotation on an implements entry does not change its name — assertTrue (the facts lane reads the entry as I). */
  @Test
  void annotatedImplementsFactsAdmits() throws IOException {
    Path sourceRoot =
        annotatedImplementsFixture("f4-annotated-implements", false);
    Assertions.assertTrue(
        hierarchyAdmits("f4-annotated-implements", sourceRoot,
            "p.Child"),
        "the annotated entry resolves to I on the facts lane — the"
            + " legal hierarchy admits");
  }

  /** Decision: the admitted annotated-implements hierarchy flows to the member gate — assertFalse on onDemandSupplierPresent (false = excluded). */
  @Test
  void annotatedImplementsPrivateMemberStillExcluded()
      throws IOException {
    Path sourceRoot =
        annotatedImplementsFixture("f4-annotated-member", true);
    SourceMetadataScanner scan =
        scanner("f4-annotated-member", sourceRoot);
    SourceMetadataScannerState.SourceFile importer =
        scan.sourceFile("p.Base").orElseThrow();
    Assertions.assertFalse(
        WildcardBindingSuppliers.onDemandSupplierPresent(scan,
            importer, "p.Child", "Path", false, null),
        "the private Path member is excluded once the hierarchy"
            + " admits, never retained at the edge");
  }

  /** Decision: an unresolvable entry beside a match retains — assertFalse (the whole clause is invalid). */
  @Test
  void unresolvableEntryBesideMatchRetains() throws IOException {
    Path sourceRoot = root("f5-unresolvable-entry");
    write(sourceRoot, "p/Base.java",
        "package p;\n"
            + "public sealed class Base permits Holder, q.Missing {}\n");
    write(sourceRoot, "p/Holder.java",
        "package p;\n"
            + "public final class Holder extends Base {}\n");
    Assertions.assertFalse(
        hierarchyAdmits("f5-unresolvable-entry", sourceRoot, "p.Holder"),
        "the unresolvable entry invalidates the whole clause");
  }

  /** Decision: a cross-package entry invalidates the whole list — assertFalse (locality per entry). */
  @Test
  void crossPackageEntryInvalidatesWholeListRetains() throws IOException {
    Path sourceRoot = root("f6-cross-package-list");
    write(sourceRoot, "p/Base.java",
        "package p;\n"
            + "public sealed class Base permits Child, q.Other {}\n");
    write(sourceRoot, "p/Child.java",
        "package p;\n"
            + "final class Child extends Base {}\n");
    write(sourceRoot, "q/Other.java",
        "package q;\n"
            + "public final class Other extends p.Base {}\n");
    Assertions.assertFalse(
        hierarchyAdmits("f6-cross-package-list", sourceRoot, "p.Child"),
        "a cross-package entry is javac-rejected — the list retains");
  }

  /** Decision: two spellings resolving to ONE declaration retain — assertFalse (javac rejects duplicates). */
  @Test
  void duplicateIdentityEntriesRetains() throws IOException {
    Path sourceRoot = root("f5-duplicate-identity");
    write(sourceRoot, "p/Base.java",
        "package p;\n"
            + "public sealed class Base permits Holder, p.Holder {}\n");
    write(sourceRoot, "p/Holder.java",
        "package p;\n"
            + "public final class Holder extends Base {}\n");
    Assertions.assertFalse(
        hierarchyAdmits("f5-duplicate-identity", sourceRoot, "p.Holder"),
        "the duplicate spellings resolve to one declaration");
  }

  /** Decision: a permits entry matching only by simple name is NOT the prefix — assertFalse (the resolved identity decides). */
  @Test
  void nestedSameSimpleNameNotPermittedRetains() throws IOException {
    Path sourceRoot = root("f5-nested-same-simple-name");
    write(sourceRoot, "p/Base.java",
        "package p;\n"
            + "public sealed interface Base permits Child {}\n");
    write(sourceRoot, "p/Child.java",
        "package p;\n"
            + "public final class Child implements Base {}\n");
    write(sourceRoot, "p/Holder.java",
        "package p;\n"
            + "public class Holder {\n"
            + "  public non-sealed class Child implements Base {}\n"
            + "}\n");
    Assertions.assertFalse(
        hierarchyAdmits("f5-nested-same-simple-name", sourceRoot,
            "p.Holder.Child"),
        "the permits entry resolves to the top-level Child — the"
            + " same-simple-name nested sibling is not permitted");
  }

  /** Decision: a non-TYPE_USE-annotated implements entry retains — assertFalse (javac rejects the type context). */
  @Test
  void nonTypeUseAnnotatedImplementsEntryRetains() throws IOException {
    Path sourceRoot = root("f7-non-type-use-implements");
    write(sourceRoot, "p/Base.java",
        "package p;\n"
            + "public sealed class Base permits Child {}\n"
            + "@interface NonTypeUse {}\n"
            + "interface I {}\n");
    write(sourceRoot, "p/Child.java",
        "package p;\n"
            + "public final class Child extends Base"
            + " implements @NonTypeUse I {}\n");
    Assertions.assertFalse(
        hierarchyAdmits("f7-non-type-use-implements", sourceRoot,
            "p.Child"),
        "the non-TYPE_USE annotation is javac-rejected in the type context");
  }

  /** Decision: a non-TYPE_USE-annotated extends entry retains — assertFalse (the extends twin). */
  @Test
  void nonTypeUseAnnotatedExtendsEntryRetains() throws IOException {
    Path sourceRoot = root("f7-non-type-use-extends");
    write(sourceRoot, "p/Base.java",
        "package p;\n"
            + "public sealed class Base permits Child {}\n"
            + "@interface NonTypeUse {}\n");
    write(sourceRoot, "p/Child.java",
        "package p;\n"
            + "public final class Child extends @NonTypeUse Base {}\n");
    Assertions.assertFalse(
        hierarchyAdmits("f7-non-type-use-extends", sourceRoot, "p.Child"),
        "the non-TYPE_USE annotation is javac-rejected in the type context");
  }

  /** Decision: an annotation inside a type ARGUMENT is collected — assertFalse (the entry is never-admitted). */
  @Test
  void typeArgumentAnnotatedImplementsEntryRetains() throws IOException {
    Path sourceRoot = root("f7-type-argument-implements");
    write(sourceRoot, "p/Base.java",
        "package p;\n"
            + "public sealed class Base permits Child {}\n"
            + "@interface NonTypeUse {}\n"
            + "public interface Holder<T> {}\n");
    write(sourceRoot, "p/Child.java",
        "package p;\n"
            + "public final class Child extends Base implements"
            + " Holder<@NonTypeUse String> {}\n");
    Assertions.assertFalse(
        hierarchyAdmits("f7-type-argument-implements", sourceRoot,
            "p.Child"),
        "the type-argument annotation is javac-rejected in its"
            + " context — the entry retains");
  }

  /** Decision: an annotation inside an EXTENDS type argument is collected — assertFalse (the extends twin). */
  @Test
  void typeArgumentAnnotatedExtendsEntryRetains() throws IOException {
    Path sourceRoot = root("f7-type-argument-extends");
    write(sourceRoot, "p/Base.java",
        "package p;\n"
            + "public sealed interface Base permits Child {}\n"
            + "@interface NonTypeUse {}\n"
            + "public abstract class Mid<T> {}\n");
    write(sourceRoot, "p/Child.java",
        "package p;\n"
            + "public final class Child extends"
            + " Mid<@NonTypeUse String> implements Base {}\n");
    Assertions.assertFalse(
        hierarchyAdmits("f7-type-argument-extends", sourceRoot,
            "p.Child"),
        "the type-argument annotation is javac-rejected in its"
            + " context — the extends entry retains");
  }

  /** Decision: an annotation inside an ARRAY COMPONENT is collected — assertFalse. */
  @Test
  void arrayComponentAnnotatedEntryRetains() throws IOException {
    Path sourceRoot = root("f7-array-component-annotated");
    write(sourceRoot, "p/Base.java",
        "package p;\n"
            + "public sealed class Base permits Child {}\n"
            + "@interface NonTypeUse {}\n"
            + "public interface Holder<T> {}\n");
    write(sourceRoot, "p/Child.java",
        "package p;\n"
            + "public final class Child extends Base implements"
            + " Holder<@NonTypeUse String[]> {}\n");
    Assertions.assertFalse(
        hierarchyAdmits("f7-array-component-annotated", sourceRoot,
            "p.Child"),
        "the array-component annotation is javac-rejected in its"
            + " context — the entry retains");
  }

  /** Decision: an annotation inside a nested WILDCARD BOUND is collected — assertFalse. */
  @Test
  void wildcardBoundAnnotatedEntryRetains() throws IOException {
    Path sourceRoot = root("f7-wildcard-bound-annotated");
    write(sourceRoot, "p/Base.java",
        "package p;\n"
            + "public sealed class Base permits Child {}\n"
            + "@interface NonTypeUse {}\n"
            + "public interface Nest<T> {}\n"
            + "public interface Holder<T> {}\n");
    write(sourceRoot, "p/Child.java",
        "package p;\n"
            + "public final class Child extends Base implements"
            + " Holder<Nest<? extends @NonTypeUse String>> {}\n");
    Assertions.assertFalse(
        hierarchyAdmits("f7-wildcard-bound-annotated", sourceRoot,
            "p.Child"),
        "the wildcard-bound annotation is javac-rejected in its"
            + " context — the entry retains");
  }

  /** Decision: a permits entry with TYPE ARGUMENTS retains — assertFalse (javac: a parse error at the `<`). */
  @Test
  void permitsTypeArgumentsEntryRetains() throws IOException {
    Path sourceRoot = root("f5-permits-type-arguments");
    write(sourceRoot, "p/Base.java",
        "package p;\n"
            + "public sealed class Base permits p.Child<String> {}\n");
    write(sourceRoot, "p/Child.java",
        "package p;\n"
            + "public final class Child extends Base {}\n");
    Assertions.assertFalse(
        hierarchyAdmits("f5-permits-type-arguments", sourceRoot,
            "p.Child"),
        "a permits entry admits no type arguments — the clause is"
            + " parse-rejected and the entry retains");
  }

  /** Decision: an annotated extends token on a TEXTUAL-lane prefix retains the supplier — assertTrue (the registered residual's direction guard: the binary exemption must never clear over a non-name token). */
  @Test
  void textualAnnotatedExtendsRetainsSupplier() throws IOException {
    Path sourceRoot = root("f7-textual-annotated-extends");
    write(sourceRoot, "p/Base.java",
        "package p;\n"
            + "public class Base {}\n"
            + "@interface NonTypeUse {}\n");
    write(sourceRoot, "p/Child.java",
        "package p;\n"
            + "public class Child extends @NonTypeUse Base {\n"
            + "  this is not java so the index declines the file\n"
            + "  private @interface Path { String value()"
            + " default \"\"; }\n"
            + "}\n");
    SourceMetadataScanner scan =
        scanner("f7-textual-annotated-extends", sourceRoot);
    SourceMetadataScannerState.SourceFile importer =
        scan.sourceFile("p.Base").orElseThrow();
    Assertions.assertTrue(
        WildcardBindingSuppliers.onDemandSupplierPresent(scan,
            importer, "p.Child", "Path", true, null),
        "the annotated extends token on a textual-lane prefix"
            + " retains the supplier — the binary exemption never"
            + " clears over a non-name token");
  }

  /** Decision: a constant-aliased @Target(TYPE_USE) reads UNPROVEN — assertFalse (javac rejects the shape: an enum annotation value must be an enum constant). */
  @Test
  void constantAliasTargetUnprovenRetains() throws IOException {
    Path sourceRoot = root("f7-constant-alias-target");
    write(sourceRoot, "p/Base.java",
        "package p;\n"
            + "public sealed class Base permits Child {}\n"
            + "interface I {}\n"
            + "class Const {\n"
            + "  static final java.lang.annotation.ElementType"
            + " TYPE_USE = java.lang.annotation.ElementType.TYPE_USE;\n"
            + "}\n"
            + "@java.lang.annotation.Target(Const.TYPE_USE)\n"
            + "@interface Mark {}\n");
    write(sourceRoot, "p/Child.java",
        "package p;\n"
            + "public final class Child extends Base implements"
            + " @Mark I {}\n");
    Assertions.assertFalse(
        hierarchyAdmits("f7-constant-alias-target", sourceRoot,
            "p.Child"),
        "the constant-aliased @Target is javac-rejected — the"
            + " tightened read retains, never a proof over rejected"
            + " source");
  }

  /** Decision: a user @interface Target shadows the meta-annotation — assertFalse. */
  @Test
  void userTargetShadowsMetaAnnotationRetains() throws IOException {
    Path sourceRoot = root("f7-user-target-shadows");
    write(sourceRoot, "p/Base.java",
        "package p;\n"
            + "public sealed class Base permits Child {}\n"
            + "interface I {}\n"
            + "@interface Target {"
            + " java.lang.annotation.ElementType[] value(); }\n"
            + "@Target(java.lang.annotation.ElementType.TYPE_USE)"
            + " @interface Mark {}\n");
    write(sourceRoot, "p/Child.java",
        "package p;\n"
            + "public final class Child extends Base implements"
            + " @Mark I {}\n");
    Assertions.assertFalse(
        hierarchyAdmits("f7-user-target-shadows", sourceRoot,
            "p.Child"),
        "the unit's own @interface Target shadows the"
            + " meta-annotation — Mark's TYPE_USE proof is"
            + " unestablished and the entry retains");
  }

  /** Decision: a relative spelling proven in ANOTHER package never admits — assertFalse. */
  @Test
  void crossPackageRelativeAnnotationCollisionRetains()
      throws IOException {
    Path sourceRoot = root("f7-cross-package-relative");
    write(sourceRoot, "good/Outer.java",
        "package good;\n"
            + "class Outer {\n"
            + "  @java.lang.annotation.Target(java.lang.annotation.ElementType.TYPE_USE)\n"
            + "  @interface Mark {}\n"
            + "}\n");
    write(sourceRoot, "bad/Base.java",
        "package bad;\n"
            + "public sealed class Base permits Child {}\n"
            + "interface I {}\n"
            + "class Outer {\n"
            + "  @interface Mark {}\n"
            + "}\n");
    write(sourceRoot, "bad/Child.java",
        "package bad;\n"
            + "public final class Child extends Base implements"
            + " @Outer.Mark I {}\n");
    Assertions.assertFalse(
        hierarchyAdmits("f7-cross-package-relative", sourceRoot,
            "bad.Child"),
        "the entry's own package declares Outer.Mark unproven —"
            + " the good package's namesake never proves it");
  }

  /** Decision: a PROVEN annotation inside a type argument still admits — assertTrue (the over-tightening guard). */
  @Test
  void typeArgumentAnnotatedTypeUseEntryAdmits() throws IOException {
    Path sourceRoot = root("f7-type-argument-type-use");
    write(sourceRoot, "p/Base.java",
        "package p;\n"
            + "public sealed class Base permits Child {}\n"
            + "public interface Holder<T> {}\n"
            + "@java.lang.annotation.Target(java.lang.annotation.ElementType.TYPE_USE)\n"
            + "@interface UseMarker {}\n");
    write(sourceRoot, "p/Child.java",
        "package p;\n"
            + "public final class Child extends Base implements"
            + " Holder<@UseMarker String> {}\n");
    Assertions.assertTrue(
        hierarchyAdmits("f7-type-argument-type-use", sourceRoot,
            "p.Child"),
        "a PROVEN type-argument annotation is legal — the entry"
            + " admits");
  }

  /** Decision: a NESTED TYPE_USE annotation admits through its correct dotted name — assertTrue (the P21 pin). */
  @Test
  void nestedTypeUseAnnotationAdmits() throws IOException {
    Path sourceRoot = root("f7-nested-type-use");
    write(sourceRoot, "p/Base.java",
        "package p;\n"
            + "class Outer {\n"
            + "  @java.lang.annotation.Target(java.lang.annotation.ElementType.TYPE_USE)\n"
            + "  @interface NestMark {}\n"
            + "}\n"
            + "public sealed class Base permits Child {}\n"
            + "interface I {}\n");
    write(sourceRoot, "p/Child.java",
        "package p;\n"
            + "public final class Child extends Base implements"
            + " @Outer.NestMark I {}\n");
    Assertions.assertTrue(
        hierarchyAdmits("f7-nested-type-use", sourceRoot, "p.Child"),
        "the nested TYPE_USE annotation's dotted name is built"
            + " without doubling the package — the entry admits");
  }

  /** Decision: a single-type-imported ElementType qualifier reads PROVEN — assertTrue (the canonical spelling). */
  @Test
  void singleImportElementTypeTargetAdmits() throws IOException {
    Path sourceRoot = root("f7-single-import-element-type");
    write(sourceRoot, "p/Base.java",
        "package p;\n"
            + "import java.lang.annotation.ElementType;\n"
            + "public sealed class Base permits Child {}\n"
            + "public interface I {}\n"
            + "@java.lang.annotation.Target(ElementType.TYPE_USE)\n"
            + "@interface Mark {}\n");
    write(sourceRoot, "p/Child.java",
        "package p;\n"
            + "public final class Child extends Base implements"
            + " @Mark I {}\n");
    Assertions.assertTrue(
        hierarchyAdmits("f7-single-import-element-type", sourceRoot,
            "p.Child"),
        "the single-type-imported ElementType qualifier is the"
            + " canonical spelling — the entry admits");
  }

  /** Decision: a user-qualified ElementType chain reads UNPROVEN — assertFalse (the constant-alias class, javac-rejected). */
  @Test
  void userQualifiedElementTypeRetains() throws IOException {
    Path sourceRoot = root("f7-user-qualified-element-type");
    write(sourceRoot, "p/Base.java",
        "package p;\n"
            + "public sealed class Base permits Child {}\n"
            + "public interface I {}\n"
            + "class ElementType {\n"
            + "  static final java.lang.annotation.ElementType TYPE_USE\n"
            + "      = java.lang.annotation.ElementType.TYPE_USE;\n"
            + "}\n"
            + "@java.lang.annotation.Target(p.ElementType.TYPE_USE)\n"
            + "@interface Mark {}\n");
    write(sourceRoot, "p/Child.java",
        "package p;\n"
            + "public final class Child extends Base implements"
            + " @Mark I {}\n");
    Assertions.assertFalse(
        hierarchyAdmits("f7-user-qualified-element-type", sourceRoot,
            "p.Child"),
        "the user-qualified ElementType chain is not the enum — the"
            + " entry retains");
  }

  /** Decision: an ESCAPED permits clause selects NO same-file inference — assertFalse (r2a probe: identical to the unescaped control). */
  @Test
  void escapedPermitsSameFileInferenceRetains() throws IOException {
    Path sourceRoot = root("f9-escaped-permits-same-file");
    write(sourceRoot, "p/I.java",
        "package p;\n"
            + "public sealed interface I \\u0070ermits Good {}\n"
            + "final class Good implements I {}\n"
            + "final class Bad implements I {}\n");
    Assertions.assertFalse(
        hierarchyAdmits("f9-escaped-permits-same-file", sourceRoot,
            "p.Bad"),
        "the escaped permits clause lists Good only — the facts-first"
            + " presence read never selects inference and Bad"
            + " retains");
  }

  /** Decision: a type-variable superclass from an ENCLOSING clause retains — assertFalse on both consult arms (r2b probe: "unexpected type"). */
  @Test
  void enclosingTypeParameterAbstentionRetains() throws IOException {
    Path sourceRoot = root("f9-enclosing-type-parameter");
    write(sourceRoot, "p/Outer.java",
        "package p;\n"
            + "public class Outer<T> {\n"
            + "  public class Holder extends T {}\n"
            + "  public interface IHolder extends T {}\n"
            + "}\n");
    Assertions.assertFalse(
        hierarchyAdmits("f9-enclosing-type-parameter", sourceRoot,
            "p.Outer.Holder"),
        "the enclosing type-parameter abstention is never the A6"
            + " binary-only miss — the extends edge retains");
    Assertions.assertFalse(
        hierarchyAdmits("f9-enclosing-type-parameter", sourceRoot,
            "p.Outer.IHolder"),
        "the implements-lane twin consult retains over the"
            + " type-variable supertype");
  }

  /** Decision: an inaccessible cross-package superinterface rejects the hierarchy; a private one inside the shared top-level body still admits (r2c probes). */
  @Test
  void packagePrivateSuperinterfaceCrossPackageRetains()
      throws IOException {
    Path sourceRoot = root("f9-cross-package-inaccessible");
    write(sourceRoot, "a/Hidden.java",
        "package a;\ninterface Hidden {}\n");
    write(sourceRoot, "b/Holder.java",
        "package b;\n"
            + "import a.Hidden;\n"
            + "public class Holder implements Hidden {}\n");
    Assertions.assertFalse(
        hierarchyAdmits("f9-cross-package-inaccessible", sourceRoot,
            "b.Holder"),
        "a package-private interface from another package is"
            + " javac-rejected — the hierarchy retains");
    Path controlRoot = root("f9-private-same-top-level-body");
    write(controlRoot, "p/Top.java",
        "package p;\n"
            + "public class Top {\n"
            + "  private interface Hidden {}\n"
            + "  public static class Inner implements Hidden {}\n"
            + "}\n");
    Assertions.assertTrue(
        hierarchyAdmits("f9-private-same-top-level-body", controlRoot,
            "p.Top.Inner"),
        "a private interface stays accessible inside the shared"
            + " top-level body — the legal hierarchy admits");
  }

  /** Decision: a BARE annotation spelling resolves through the entry file's imports — an unprovable single-type import retains — assertFalse (r2d probes). */
  @Test
  void binaryImportBareCollisionRetains() throws IOException {
    Path sourceRoot = root("f9-binary-import-bare-collision");
    write(sourceRoot, "p/Mark.java",
        "package p;\n"
            + "import java.lang.annotation.ElementType;\n"
            + "import java.lang.annotation.Target;\n"
            + "@Target(ElementType.TYPE_USE)\n"
            + "public @interface Mark {}\n");
    write(sourceRoot, "q/Holder.java",
        "package q;\n"
            + "import zzz.Mark;\n"
            + "interface I {}\n"
            + "public class Holder implements @Mark I {}\n");
    Assertions.assertFalse(
        hierarchyAdmits("f9-binary-import-bare-collision", sourceRoot,
            "q.Holder"),
        "the bare @Mark binds the entry file's single-type import"
            + " (the binary stand-in), never the far package's"
            + " namesake — the entry retains");
  }

  /** Decision: a same-package @interface Target in ANOTHER unit shadows the simple Target meta-annotation — assertFalse; a Target-free package keeps admitting (c7 probes). */
  @Test
  void samePackageTargetShadowsMetaAnnotationRetains()
      throws IOException {
    Path sourceRoot = root("f9-same-package-target-shadow");
    write(sourceRoot, "p/Target.java",
        "package p;\npublic @interface Target {}\n");
    write(sourceRoot, "p/Base.java",
        "package p;\n"
            + "public sealed class Base permits Child {}\n"
            + "@Target(java.lang.annotation.ElementType.TYPE_USE)\n"
            + "@interface Mark {}\n"
            + "interface I {}\n");
    write(sourceRoot, "p/Child.java",
        "package p;\n"
            + "public final class Child extends Base implements"
            + " @Mark I {}\n");
    Assertions.assertFalse(
        hierarchyAdmits("f9-same-package-target-shadow", sourceRoot,
            "p.Child"),
        "the cross-file same-package Target shadows the simple"
            + " Target binding — Mark's TYPE_USE proof is"
            + " unestablished and the entry retains");
    write(sourceRoot, "q/Base.java",
        "package q;\n"
            + "public sealed class Base permits Child {}\n"
            + "@Target(java.lang.annotation.ElementType.TYPE_USE)\n"
            + "@interface Mark {}\n"
            + "interface I {}\n");
    write(sourceRoot, "q/Child.java",
        "package q;\n"
            + "public final class Child extends Base implements"
            + " @Mark I {}\n");
    Assertions.assertTrue(
        hierarchyAdmits("f9-same-package-target-shadow", sourceRoot,
            "q.Child"),
        "a package declaring no Target keeps the simple-spelling"
            + " meta-annotation — the entry admits");
  }
}
