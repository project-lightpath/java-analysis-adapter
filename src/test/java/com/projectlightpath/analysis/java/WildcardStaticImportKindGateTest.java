package com.projectlightpath.analysis.java;

import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.assertRoutePaths;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.routeAbstentionCode;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.routes;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.write;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Issue #320 — the T-5 acceptance cells of the single-static-import
 * KIND GATE (PLAN-320 §3): the TYPE / NON_TYPE / UNKNOWN tri-state
 * for {@code import static P.N;}, the entry-gate effective-import
 * merge with the string-independent conflict rules, the extends-arm
 * kind-aware resolution (R10-9 retired — P-k5/P-k12), and rung 6's
 * static-on-demand supplier consult (T-5's charter arm). Every cell
 * is deterministic and fires under any user; the labels (RED vs
 * GREEN-guard) carry each cell's discriminator against main's
 * unconditional kind reason.
 */
final class WildcardStaticImportKindGateTest {

  @TempDir
  Path temp;

  private static final String CALLEE = "demo.Usage#h";

  /** The standard wildcard-route fixture body with custom imports. */
  private String usage(String imports) {
    return "package demo;\n"
        + imports
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET"
        + " public String h(String r) { return r; }\n"
        + "}\n";
  }

  /** The canonical single-type import + wildcard pair. */
  private static final String IMPORT_PAIR =
      "import jakarta.ws.rs.Path;\nimport jakarta.ws.rs.*;\n";

  private Path root(String name) {
    return temp.resolve(name + "/src/main/java");
  }

  private SemanticCallFacts scan(String id, Path sourceRoot) {
    return WildcardTestHarness.scan(id, sourceRoot, temp);
  }

  /** The seam-level adjudication for the standard body site. */
  private WildcardBindingResolution.Adjudication seam(String id,
      Path sourceRoot) {
    return seam(id, sourceRoot, "demo.Usage", "Path");
  }

  private WildcardBindingResolution.Adjudication seam(String id,
      Path sourceRoot, String owner, String simpleName) {
    SourceMetadataScanner scanner = WildcardTestHarness.scanner(id,
        sourceRoot, temp);
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile(owner).orElseThrow();
    return WildcardBindingResolution.adjudicate(
        new WildcardBindingResolution.Site(
            scanner, file, owner, file.source(), false,
            false, null),
        simpleName, registryCanonicals(simpleName));
  }

  /** The registry canonical set for one simple name's method-value row. */
  private static Set<String> registryCanonicals(String simpleName) {
    return AnnotationSurfaceRegistry.canonicalSet(
        AnnotationSurfaceRegistry.row(
            AnnotationSurfaceRegistry.Kind.ROUTE_METHOD_VALUE, simpleName));
  }

  private String routeDiagnostics(SemanticCallFacts facts, String callee) {
    return routes(facts, callee).stream()
        .flatMap(item -> item.evidence().stream())
        .filter(evidence ->
            evidence.attributes().containsKey("javacRouteAbstentionDiagnostics"))
        .map(evidence ->
            evidence.attributes().get("javacRouteAbstentionDiagnostics"))
        .findFirst().orElse("");
  }

  // ------------------------------------------------------------------
  // The NON_TYPE unblocking — the PLAN-316 receipt-3 interim cost
  // removed (a field/method/empty import never displaces a type).
  // ------------------------------------------------------------------

  /**
   * S1a (#403, PLAN-434-S1 §1.1): rung 6's on-demand supplier consult
   * is facts-first — the FOLDED holder spelling
   * ({@code import static other.Hold\u0065r.*;}) is invisible to the
   * possessive regex yet names a supplier prefix the facts lane sees
   * (an unresolvable prefix is the supplier-UNKNOWN, fail-closed); the
   * compact spelling keeps its parity on both arms.
   */
  @Test
  void staticOnDemandSupplierReasonFoldsTheEscapedSpelling()
      throws IOException {
    for (String spelling : List.of(
        "import static other.Hold\\u0065r.*;\nimport jakarta.ws.rs.*;\n",
        "import static other.Holder.*;\nimport jakarta.ws.rs.*;\n")) {
      Path root = root("folded-on-demand-supplier");
      write(root, "demo/Usage.java", usage(spelling));
      WildcardBindingResolution.Adjudication adjudication =
          seam("folded-on-demand-supplier", root);
      Assertions.assertTrue(adjudication.reasons()
              .contains("static_on_demand_supplier:other.Holder"),
          "the " + spelling.replace('\n', '|')
              + " spelling collects the supplier reason: "
              + adjudication.reasons());
    }
  }

  /**
   * Cell 1 (RED): a static FIELD import beside the canonical
   * single-type import keeps the arm's PROVEN — the binding is the
   * import's (P-k1b/P-k2b: both compile clean and bind the import).
   */
  @Test
  void fieldImportBesideSingleTypeImportKeepsTheArmProven()
      throws IOException {
    Path root = root("field-import-proven");
    write(root, "other/Consts.java",
        "package other;\npublic class Consts {\n"
            + "  public static final Object Path = new Object();\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Consts.Path;\n" + IMPORT_PAIR));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("field-import-proven", root).verdict(),
        "a field import never displaces a type: the arm's PROVEN"
            + " stands unpoisoned");
    SemanticCallFacts facts = scan("field-import-proven", root);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    Assertions.assertEquals("", routeAbstentionCode(facts, CALLEE));
    Assertions.assertEquals("", routeDiagnostics(facts, CALLEE),
        "no kind reason rides: the kind resolved NON_TYPE");
  }

  /** Cell 2 (RED): the METHOD shape (P-k1c). */
  @Test
  void methodImportBesideSingleTypeImportKeepsTheArmProven()
      throws IOException {
    Path root = root("method-import-proven");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  public static void Path() {}\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("method-import-proven", root).verdict(),
        "a method import never displaces a type");
    SemanticCallFacts facts = scan("method-import-proven", root);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    Assertions.assertEquals("", routeDiagnostics(facts, CALLEE));
  }

  /**
   * Cell 3 (RED): the wildcard-only shape with a field import — the
   * guard still abstains (T-6's baseline pending) but EMPTY
   * diagnostics: the kind reason is gone.
   */
  @Test
  void fieldOnlyStaticImportUnpoisonsTheGuardShape() throws IOException {
    Path root = root("field-only-guard");
    write(root, "other/Consts.java",
        "package other;\npublic class Consts {\n"
            + "  public static final Object Path = new Object();\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Consts.Path;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("field-only-guard", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "the guard abstains until T-6's PROVEN baseline");
    Assertions.assertEquals(List.of(), adjudication.reasons(),
        "no kind reason rides — the kind resolved NON_TYPE");
  }

  /** Cell 4 (RED): the names-nothing import (P-k8) continues the ladder. */
  @Test
  void noMemberImportContinuesTheLadder() throws IOException {
    Path root = root("no-member");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("no-member", root).verdict(),
        "javac errors at the import LINE only (P-k8): the site's"
            + " binding stays verifiable — the ladder continues");
    SemanticCallFacts facts = scan("no-member", root);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    Assertions.assertEquals("", routeDiagnostics(facts, CALLEE));
  }

  // ------------------------------------------------------------------
  // The TYPE merge — the effective single-type imports.
  // ------------------------------------------------------------------

  /**
   * Cell 5 (RED): a member TYPE import alone binds the site — the
   * effective entry answers the arm SHADOWED (P-k1a: javac binds
   * the member).
   */
  @Test
  void memberTypeImportAloneAnswersTheArmShadowed() throws IOException {
    Path root = root("member-type-alone");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Path;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("member-type-alone", root).verdict(),
        "the single-static TYPE import ranks with a single-type"
            + " import (JLS 6.4.1): the binding is provably NOT"
            + " canonical");
    SemanticCallFacts facts = scan("member-type-alone", root);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    Assertions.assertEquals("", routeAbstentionCode(facts, CALLEE),
        "a definite shadow carries no marker");
    Assertions.assertEquals("", routeDiagnostics(facts, CALLEE));
  }

  /**
   * Cell 5b (RED — the pairwise pin): a member TYPE import and a
   * FIELD import of one name from different prefixes — the pair
   * compiles clean and binds the member type (P-k19).
   */
  @Test
  void memberTypeAndFieldImportsPairwiseInteract() throws IOException {
    Path root = root("type-field-pair");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "third/Consts.java",
        "package third;\npublic class Consts {\n"
            + "  public static final Object Path = new Object();\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Path;\n"
            + "import static third.Consts.Path;\n"
            + "import jakarta.ws.rs.*;\n"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("type-field-pair", root).verdict(),
        "the field import never displaces the member-type binding:"
            + " ONE effective entry, the arm answers SHADOWED");
  }

  /**
   * Cell 6 (RED): the static-type × single-type conflict (P-k2a:
   * the compile error) — UNPROVABLE with the duplicate reason.
   */
  @Test
  void staticTypeImportConflictsWithSingleTypeImport()
      throws IOException {
    Path root = root("type-single-conflict");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import jakarta.ws.rs.Path;\n"
            + "import static other.Holder.Path;\n"
            + "import jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("type-single-conflict", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "the import lines conflict (P-k2a): the site is error-typed");
    Assertions.assertTrue(
        adjudication.reasons().contains("duplicate_single_type_import:Path"),
        "the conflict reason is the duplicate vocabulary: "
            + adjudication.reasons());
    Assertions.assertFalse(adjudication.reasons().stream()
            .anyMatch(reason ->
                reason.startsWith("static_import_kind_unresolved:")),
        "the kind RESOLVED: no kind-unresolved reason rides");
  }

  /**
   * Cell 6b (RED): the SAME member type through both flavors
   * (P-k18: legal, javac exit 0) — the pair collapses into one
   * effective entry, the arm answers SHADOWED, no conflict reason.
   */
  @Test
  void sameTypeSingleAndStaticImportsLegallyCollapse()
      throws IOException {
    Path root = root("same-type-collapse");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import other.Holder.Path;\n"
            + "import static other.Holder.Path;\n"
            + "import jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("same-type-collapse", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        adjudication.verdict(),
        "the same type twice is a legal duplicate (P-k18): the"
            + " collapsed effective entry answers SHADOWED — never"
            + " a PROVEN over an effective import");
    Assertions.assertFalse(adjudication.reasons().stream()
            .anyMatch(reason ->
                reason.startsWith("duplicate_single_type_import")),
        "no conflict over the legal same-type pair: "
            + adjudication.reasons());
  }

  /**
   * Cell 6c (RED): two static-TYPE imports of the name from
   * distinct prefixes (P-k15: the ambiguity) — the duplicate
   * reason rides.
   */
  @Test
  void twoStaticTypeImportsConflict() throws IOException {
    Path root = root("two-static-types");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "third/Other.java",
        "package third;\npublic class Other {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Path;\n"
            + "import static third.Other.Path;\n"
            + "import jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("two-static-types", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "two distinct static-type bindings of the name are the"
            + " P-k15 ambiguity — the site abstains");
    Assertions.assertTrue(
        adjudication.reasons().contains("duplicate_single_type_import:Path"),
        "the effective×effective conflict rides the duplicate"
            + " vocabulary: " + adjudication.reasons());
  }

  /**
   * Cell 6d (RED): the same-STRING different-types shape (P-k16) —
   * a default-package class {@code x} with the member type beside
   * package {@code x} declaring a top-level Path: the resolution
   * ambiguity fires the conflict, never the legal collapse.
   */
  @Test
  void sameStringDifferentTypesConflict() throws IOException {
    Path root = root("same-string-conflict");
    write(root, "x.java",
        "public class x {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "x/Path.java",
        "package x;\npublic @interface Path { String value() default \"\"; }\n");
    write(root, "demo/Usage.java",
        usage("import x.Path;\nimport static x.Path;\n"
            + "import jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("same-string-conflict", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "the equal strings name DIFFERENT types (the default-package"
            + " class x vs package x): the resolution is ambiguous —"
            + " the conflict fires, never the same-type collapse");
    Assertions.assertTrue(
        adjudication.reasons().contains("duplicate_single_type_import:Path"),
        "the ambiguous pair carries the conflict reason: "
            + adjudication.reasons());
  }

  /**
   * Cell 7 (RED): the static-type × same-CU top-level namesake
   * (P-k3: "already defined in this compilation unit") — the
   * namesake-conflict vocabulary fires.
   */
  @Test
  void staticTypeImportConflictsWithTopLevelNamesake()
      throws IOException {
    Path root = root("type-namesake-conflict");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import static other.Holder.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "class Path {}\n");
    WildcardBindingResolution.Adjudication adjudication =
        seam("type-namesake-conflict", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "the import against the same-CU top-level namesake is the"
            + " P-k3 compile error — the site is error-typed");
    Assertions.assertTrue(adjudication.reasons().contains(
            "single_type_import_namesake_conflict:Path"),
        "the namesake-conflict vocabulary covers the static-type"
            + " flavor: " + adjudication.reasons());
  }

  /**
   * Cell 8 (RED): the INHERITED member type through the prefix's
   * single-level superclass (P-k7) merges as the effective import.
   */
  @Test
  void inheritedMemberTypeImportMergesAsEffectiveImport()
      throws IOException {
    Path root = root("inherited-member-type");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder extends Parent {}\n");
    write(root, "other/Parent.java",
        "package other;\npublic class Parent {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Path;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("inherited-member-type", root).verdict(),
        "the inherited member type binds through the static import"
            + " (P-k7: javac binds other.Parent$Path)");
  }

  // ------------------------------------------------------------------
  // The UNKNOWN family — classification pins (GREEN-guards: main
  // collects the kind reason unconditionally; each cell guards a
  // wrongly-resolving consult).
  // ------------------------------------------------------------------

  /** Cell 9 (GREEN-guard): the PRIVATE member type (P-k6a). */
  @Test
  void privateMemberTypeImportAbstains() throws IOException {
    Path root = root("private-member-type");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    WildcardBindingResolution.Adjudication adjudication =
        seam("private-member-type", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "the private member type errors the import line (P-k6a):"
            + " the kind gate abstains, never a TYPE decline");
    Assertions.assertTrue(adjudication.reasons().contains(
            "static_import_kind_unresolved:other.Holder"),
        "the kind-unresolved vocabulary rides: "
            + adjudication.reasons());
  }

  /**
   * Cell 10 (GREEN-guard): the NON-STATIC member class (P-k6b —
   * static-ineligible).
   */
  @Test
  void nonStaticMemberClassImportAbstains() throws IOException {
    Path root = root("nonstatic-member-class");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  public class Path {}\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    WildcardBindingResolution.Adjudication adjudication =
        seam("nonstatic-member-class", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "a non-static member class is import-line-error territory"
            + " (P-k6b): the declared-static-ineligible member"
            + " abstains");
    Assertions.assertTrue(adjudication.reasons().contains(
            "static_import_kind_unresolved:other.Holder"),
        "the kind-unresolved vocabulary rides: "
            + adjudication.reasons());
  }

  /**
   * Cell 11 (GREEN-guard): the binary-only prefix stays
   * kind-unresolved (the members of a non-declared type are
   * unenumerable).
   */
  @Test
  void binaryOnlyPrefixStaysKindUnresolved() throws IOException {
    Path root = root("binary-only-prefix");
    write(root, "demo/Usage.java",
        usage("import static java.util.Objects.Path;\n" + IMPORT_PAIR));
    WildcardBindingResolution.Adjudication adjudication =
        seam("binary-only-prefix", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "a binary-only prefix's members are unenumerable: the kind"
            + " gate abstains");
    Assertions.assertTrue(adjudication.reasons().contains(
            "static_import_kind_unresolved:java.util.Objects"),
        "the kind-unresolved vocabulary rides: "
            + adjudication.reasons());
  }

  /**
   * Cell 12 (RED): the dotted-nested prefix resolves through the
   * declared universe (the charter-divergence pin; the reference's
   * converged semantics).
   */
  @Test
  void dottedNestedPrefixResolvesThroughTheUniverse()
      throws IOException {
    Path root = root("nested-prefix");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  public static class Child {\n"
            + "    public static final String Path = \"field\";\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Child.Path;\n" + IMPORT_PAIR));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("nested-prefix", root).verdict(),
        "the nested prefix resolves to Child's hierarchy: the"
            + " accessible static field imports cleanly (NON_TYPE)"
            + " — the arm's PROVEN stands");
    SemanticCallFacts facts = scan("nested-prefix", root);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    Assertions.assertEquals("", routeDiagnostics(facts, CALLEE));
  }

  /**
   * Cell 13 (RED): a top-level type LITERALLY named
   * {@code Holder$Inner} — the prefix resolves to IT (the P18
   * receipt: the $-form never names the nested type), the member
   * depth through the resolved literal TypeInfo.
   */
  @Test
  void literalDollarHolderIsItsOwnTypeInfo() throws IOException {
    Path root = root("dollar-holder-literal");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  public static class Inner {}\n"
            + "}\n");
    write(root, "other/Holder$Inner.java",
        "package other;\npublic class Holder$Inner {\n"
            + "  public static final String Path = \"field\";\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder$Inner.Path;\n" + IMPORT_PAIR));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("dollar-holder-literal", root).verdict(),
        "the prefix other.Holder$Inner resolves to the LITERAL"
            + " top-level type (never Holder's nested Inner): its"
            + " accessible static field is NON_TYPE — PROVEN");
    SemanticCallFacts facts = scan("dollar-holder-literal", root);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    Assertions.assertEquals("", routeDiagnostics(facts, CALLEE));
  }

  /**
   * Cell 14 (GREEN-guard): the R18-7 Grand shape at the SEAM — the
   * deeper-hierarchy kind stays UNKNOWN (T-3 cell 7's seam twin).
   */
  @Test
  void deeperHierarchyKindStaysUnknownSeam() throws IOException {
    Path root = root("grand-shape-seam");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder extends Parent {}\n");
    write(root, "other/Parent.java",
        "package other;\npublic class Parent extends Grand {}\n");
    write(root, "other/Grand.java",
        "package other;\npublic class Grand {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    WildcardBindingResolution.Adjudication adjudication =
        seam("grand-shape-seam", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "the member type beyond level one keeps the inherited set"
            + " UNENUMERABLE (R18-7): the kind gate abstains — never"
            + " a NON_TYPE fall-through");
    Assertions.assertTrue(adjudication.reasons().contains(
            "static_import_kind_unresolved:other.Holder"),
        "the kind-unresolved vocabulary rides: "
            + adjudication.reasons());
  }

  // ------------------------------------------------------------------
  // The field-grammar family (R10-5/R21-3/4) — the reference's own
  // fixture pattern: a `private @interface Path` beside the
  // boundary shape, so the UNKNOWN expectations hold through the
  // member-type branch while the boundary shape stays the
  // regression arm.
  // ------------------------------------------------------------------

  /** Cell 15 (RED): the array-typed field. */
  @Test
  void arrayTypedFieldIsNonType() throws IOException {
    Path root = root("array-field");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "  public static final String[] Path = {};\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("array-field", root).verdict(),
        "the trailing dimensions are declarator dimensions: the"
            + " array-typed field imports cleanly (NON_TYPE)");
    Assertions.assertEquals("", routeDiagnostics(scan("array-field", root),
        CALLEE));
  }

  /** Cell 16 (RED): the multi-declarator field. */
  @Test
  void multiDeclaratorFieldIsNonType() throws IOException {
    Path root = root("multi-declarator");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "  public static int a, Path;\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("multi-declarator", root).verdict(),
        "the later declarator of the multi-declarator statement is"
            + " a field of the name (NON_TYPE)");
    Assertions.assertEquals("", routeDiagnostics(scan("multi-declarator",
        root), CALLEE));
  }

  /** Cell 17 (RED): the annotated declarator. */
  @Test
  void annotatedDeclaratorIsNonType() throws IOException {
    Path root = root("annotated-declarator");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "  public static @Deprecated String Path;\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("annotated-declarator", root).verdict(),
        "the balanced annotation group in the declarator prefix is"
            + " stripped before the clean check (NON_TYPE)");
    Assertions.assertEquals("", routeDiagnostics(scan("annotated-declarator",
        root), CALLEE));
  }

  /**
   * Cell 18 (GREEN-guard): `R$static` is one identifier — the
   * instance field never reads as a static field; the private
   * member type is the import's only candidate ⇒ UNKNOWN.
   */
  @Test
  void dollarInsideIdentifierIsNotStatic() throws IOException {
    Path root = root("dollar-not-static");
    write(root, "other/R$static.java",
        "package other;\npublic class R$static {}\n");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "  public R$static Path;\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    WildcardBindingResolution.Adjudication adjudication =
        seam("dollar-not-static", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "the instance field `R$static Path` is not static: the kind"
            + " gate abstains (UNKNOWN) — the marker, never a"
            + " fabricated NON_TYPE");
    Assertions.assertTrue(adjudication.reasons().contains(
            "static_import_kind_unresolved:other.Holder"),
        "the kind-unresolved vocabulary rides: "
            + adjudication.reasons());
  }

  /**
   * Cell 19 (RED cell — the same-package control is the
   * main-failing arm; the cross-package arm is the born-green
   * discriminator within): `publicType` is not the `public`
   * modifier — the package-private field is not importable
   * cross-package.
   */
  @Test
  void modifierTokenBoundariesHoldCrossPackage() throws IOException {
    Path crossRoot = root("type-not-public");
    write(crossRoot, "other/publicType.java",
        "package other;\npublic class publicType {}\n");
    write(crossRoot, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "  static publicType Path;\n"
            + "}\n");
    write(crossRoot, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    WildcardBindingResolution.Adjudication cross =
        seam("type-not-public", crossRoot);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        cross.verdict(),
        "the package-private field (its type spelled publicType) is"
            + " not accessible cross-package: the kind gate abstains");
    Assertions.assertTrue(cross.reasons().contains(
            "static_import_kind_unresolved:other.Holder"),
        "the kind-unresolved vocabulary rides: " + cross.reasons());
    // The same-package control (the P7 shape): the field imports
    // cleanly beside the failing member type — NON_TYPE.
    Path sameRoot = root("type-not-public-same");
    write(sameRoot, "demo/publicType.java",
        "package demo;\npublic class publicType {}\n");
    write(sameRoot, "demo/Holder.java",
        "package demo;\npublic class Holder {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "  static publicType Path;\n"
            + "}\n");
    write(sameRoot, "demo/Usage.java",
        usage("import static demo.Holder.Path;\n" + IMPORT_PAIR));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("type-not-public-same", sameRoot, "demo.Usage", "Path")
            .verdict(),
        "the same-package package-private field imports cleanly"
            + " beside the failing member type (the P7 shape):"
            + " NON_TYPE — the arm's PROVEN stands");
  }

  /**
   * Cell 20 (GREEN-guard): a method-body local and a
   * static-initializer local are not fields (R7-13) — the private
   * member type is the import's only candidate ⇒ UNKNOWN. Cell 21
   * folds into this fixture (the reference's own two-arm shape).
   */
  @Test
  void methodLocalNeverQualifiesAsTheField() throws IOException {
    Path root = root("local-not-field");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "  public static void init() {\n"
            + "    int Path = 0;\n"
            + "  }\n"
            + "  static {\n"
            + "    int Path = 0;\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    WildcardBindingResolution.Adjudication adjudication =
        seam("local-not-field", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "locals (method-body and static-initializer) are not fields:"
            + " the private member type is the import's only"
            + " candidate — the ABSTENTION");
    Assertions.assertTrue(adjudication.reasons().contains(
            "static_import_kind_unresolved:other.Holder"),
        "the kind-unresolved vocabulary rides: "
            + adjudication.reasons());
  }

  /**
   * Cell 22 (GREEN-guard): an assignment inside another
   * declarator's initializer is not a field declaration (R10-5).
   */
  @Test
  void assignmentInInitializerIsNotADeclarator() throws IOException {
    Path root = root("assignment-not-field");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "  public static int dummy;\n"
            + "  public static int other = (dummy = 0) + (Path = 1);\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    WildcardBindingResolution.Adjudication adjudication =
        seam("assignment-not-field", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "the assignment expression is not a field declaration: the"
            + " private member type is the import's only candidate");
    Assertions.assertTrue(adjudication.reasons().contains(
            "static_import_kind_unresolved:other.Holder"),
        "the kind-unresolved vocabulary rides: "
            + adjudication.reasons());
  }

  /**
   * Cell 23-pre (RED — the fresh-eyes per-occurrence pin): the
   * name in a TYPE position ahead of the real declarator
   * (`static Path Path;` — the FIRST occurrence fails
   * isDeclaratorName; the SECOND is the field).
   */
  @Test
  void typePositionAheadOfTheDeclaratorStillQualifies()
      throws IOException {
    Path root = root("type-position-declarator");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "  public static Path Path;\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("type-position-declarator", root).verdict(),
        "every occurrence is a declarator candidate: the type"
            + " position fails, the SECOND occurrence is the field"
            + " — NON_TYPE, PROVEN");
    Assertions.assertEquals("", routeDiagnostics(
        scan("type-position-declarator", root), CALLEE));
  }

  /**
   * Cell 23 (RED): the modifier order and the uninitialized
   * declarator — each PUBLIC cross-package, bullet 1's accessible
   * shape, unambiguous NON_TYPE.
   */
  @Test
  void uninitializedAndReorderedStaticFieldQualifies()
      throws IOException {
    Path reorderRoot = root("static-public-order");
    write(reorderRoot, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "  static public String Path = \"field\";\n"
            + "}\n");
    write(reorderRoot, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("static-public-order", reorderRoot).verdict(),
        "the modifier list is read around the declarator regardless"
            + " of order: the field imports — PROVEN");
    Path uninitRoot = root("uninitialized-field");
    write(uninitRoot, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "  public static String Path;\n"
            + "}\n");
    write(uninitRoot, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("uninitialized-field", uninitRoot).verdict(),
        "the UNINITIALIZED field ends exactly at the statement's"
            + " `;` — still a declarator");
  }

  /**
   * Cell 24 (RED cell — the same-package control is the
   * main-failing arm; the cross-package arm is the born-green
   * discriminator within): the P7 accessibility discipline on the
   * field escape beside the failing member type.
   */
  @Test
  void crossPackagePackagePrivateFieldIsNotAccessible()
      throws IOException {
    Path crossRoot = root("pkg-private-cross");
    write(crossRoot, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "  static String Path;\n"
            + "}\n");
    write(crossRoot, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    WildcardBindingResolution.Adjudication cross =
        seam("pkg-private-cross", crossRoot);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        cross.verdict(),
        "the package-private field is inaccessible cross-package: no"
            + " escape from the failing member type — UNKNOWN");
    Assertions.assertTrue(cross.reasons().contains(
            "static_import_kind_unresolved:other.Holder"),
        "the kind-unresolved vocabulary rides: " + cross.reasons());
    Path sameRoot = root("pkg-private-same");
    write(sameRoot, "demo/Holder.java",
        "package demo;\npublic class Holder {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "  static String Path;\n"
            + "}\n");
    write(sameRoot, "demo/Usage.java",
        usage("import static demo.Holder.Path;\n" + IMPORT_PAIR));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("pkg-private-same", sameRoot, "demo.Usage", "Path").verdict(),
        "the same-package package-private field imports cleanly (the"
            + " reference's P7 shape): NON_TYPE — PROVEN");
  }

  /**
   * Cell 24b (RED): the `$`-identifier PREFIX resolves through its
   * dotted form (P5).
   */
  @Test
  void dollarIdentifierPrefixResolves() throws IOException {
    Path root = root("dollar-prefix");
    write(root, "other/$Holder.java",
        "package other;\npublic class $Holder {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "  public static final String Path = \"field\";\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.$Holder.Path;\n" + IMPORT_PAIR));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("dollar-prefix", root).verdict(),
        "the $-identifier prefix resolves (P5): the accessible"
            + " static field is NON_TYPE");
    Assertions.assertEquals("", routeDiagnostics(scan("dollar-prefix",
        root), CALLEE));
  }

  /**
   * Cell 24c (GREEN-guard): the private member type HIDES the
   * inherited public one (JLS 8.5, P-k11) — the kind gate abstains.
   */
  @Test
  void privateMemberHidesInheritedAtTheKindGate() throws IOException {
    Path root = root("private-hides-inherited");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder extends Parent {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "other/Parent.java",
        "package other;\npublic class Parent {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    WildcardBindingResolution.Adjudication adjudication =
        seam("private-hides-inherited", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "the private member type cuts the inherited supply (JLS 8.5"
            + " hiding, P-k11): the kind gate abstains — an"
            + " implementation that consults inherited members past"
            + " a declared private one answers TYPE and fails");
    Assertions.assertTrue(adjudication.reasons().contains(
            "static_import_kind_unresolved:other.Holder"),
        "the kind-unresolved vocabulary rides: "
            + adjudication.reasons());
  }

  /**
   * Cell 18b (RED — the adversarial round's brace-window pin): a
   * semicolon-free STATIC MEMBER with a brace body ahead of an
   * INSTANCE field — the naive statement window skips past the
   * body and would misread the instance field as the static
   * escape; the brace-free window check keeps UNKNOWN.
   */
  @Test
  void staticMemberWithBraceBodyBlocksTheInstanceFieldEscape()
      throws IOException {
    Path root = root("brace-window");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "  static class Foo {}\n"
            + "  public String Path;\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    WildcardBindingResolution.Adjudication adjudication =
        seam("brace-window", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "the static class body carries no semicolon: the window"
            + " check must not skip past it onto the INSTANCE field"
            + " — the private member type stays the import's only"
            + " candidate (UNKNOWN)");
    Assertions.assertTrue(adjudication.reasons().contains(
            "static_import_kind_unresolved:other.Holder"),
        "the kind-unresolved vocabulary rides: "
            + adjudication.reasons());
  }

  /**
   * Cell 17b (RED — the round-2 annotated-array pin): a legal
   * annotated declarator with a BRACE inside the annotation's
   * array argument (`@SuppressWarnings({"unused"}) String Path;`)
   * — the brace window runs through the annotation-group strip
   * first; the field qualifies ⇒ NON_TYPE ⇒ PROVEN.
   */
  @Test
  void annotatedArrayArgumentDeclaratorStillQualifies()
      throws IOException {
    Path root = root("annotated-array-declarator");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "  public static @SuppressWarnings({\"unused\"})"
            + " String Path;\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("annotated-array-declarator", root).verdict(),
        "the annotation's array argument carries braces: the strip"
            + " runs before the brace window — the field qualifies"
            + " (NON_TYPE), never an UNKNOWN over a verifiable site");
    Assertions.assertEquals("", routeDiagnostics(
        scan("annotated-array-declarator", root), CALLEE));
  }

  /**
   * Cell 17c2 (the analysis-chain pin on the R-k26 thread,
   * 4987756561): the annotation BEFORE `static` — the bot's exact
   * shape (`public @SuppressWarnings({"unused"}) static int
   * Path = 1;`, probe P-k26 under the pinned 17.0.21.1+2 — javac
   * imports the field cleanly). The modifier window must start at
   * the DECLARATION boundary (the previous member's `;`), never
   * after the annotation's `}`, or `public` is lost and the field
   * degrades to UNKNOWN. Cell 17b pins the annotation-after-
   * `static` arm; this cell pins the before-`static` arm. (The
   * 17c2/17d2/17e2 labels follow the 16f2/16g2 convention — the
   * round-3 P-k31 cells later in this file own the 17c/17d/17e
   * labels.)
   */
  @Test
  void annotationBeforeStaticKeepsPublicInTheModifierWindow()
      throws IOException {
    Path root = root("annotation-before-static");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "  public @SuppressWarnings({\"unused\"})"
            + " static int Path = 1;\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("annotation-before-static", root).verdict(),
        "the annotation before `static` carries braces inside its"
            + " array argument: the modifier window starts at the"
            + " declaration boundary and reads the ANNOTATION MASK, so"
            + " `public` survives — the"
            + " field qualifies (NON_TYPE), never an UNKNOWN over a"
            + " verifiable site");
    Assertions.assertEquals("", routeDiagnostics(
        scan("annotation-before-static", root), CALLEE));
  }

  /**
   * Cell 17d2 (the boundary-class sweep on the cell 17c2 fold): the
   * BEFORE-`static` annotation in its harder forms — a
   * NO-ARGUMENT marker on the previous member (the boundary scan
   * runs over its masked name), a NESTED annotation group
   * (`@Outer(value = @Flag(...))`), and a STRING-LITERAL `@`
   * inside the argument (the literal mask erases it before the
   * group walk, so the group ends at the real `)`). The field
   * qualifies ⇒ NON_TYPE ⇒ PROVEN.
   */
  @Test
  void nestedAnnotationBeforeStaticStillQualifies() throws IOException {
    Path root = root("nested-annotation-before-static");
    write(root, "other/Flag.java",
        "package other;\n"
            + "public @interface Flag { String value() default \"\"; }\n");
    write(root, "other/Outer.java",
        "package other;\n"
            + "public @interface Outer { Flag value() default @Flag(\"x\"); }\n");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "  public @Deprecated static int warmup = 0;\n"
            + "  public @Outer(value = @Flag(value = \"@\"))"
            + " static int Path;\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("nested-annotation-before-static", root).verdict(),
        "the nested before-`static` annotation group and the"
            + " string-literal `@` inside it mask to spaces without"
            + " moving any boundary: `public` survives in the"
            + " modifier window — the field qualifies (NON_TYPE)");
    Assertions.assertEquals("", routeDiagnostics(
        scan("nested-annotation-before-static", root), CALLEE));
  }

  /**
   * Cell 17e2 (the negative control on the cell 17c2 fold): the
   * candidate INSIDE a BEFORE-`static` annotation's argument list
   * (`public @Flag(value = Path) static int x;`) — with the
   * boundary now found before the annotation, the containment
   * loop still sees the group and rejects the name as a
   * declarator (an imported-constant REFERENCE, never a field).
   */
  @Test
  void annotationArgumentBeforeStaticIsNotAField() throws IOException {
    Path root = root("annotation-arg-before-static");
    write(root, "other/Flag.java",
        "package other;\n"
            + "public @interface Flag { Path value() default @Path; }\n");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "  public @Flag(value = Path) static int x;\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    WildcardBindingResolution.Adjudication adjudication =
        seam("annotation-arg-before-static", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "the name inside the before-`static` annotation argument is"
            + " not a field — the mask moves the boundary back, and"
            + " the containment check still rejects the candidate"
            + " before any window is read");
  }

  /**
   * Cell 16h (RED — the R-k27 fold, 4991132760): an initializer
   * COMPARISON's `&lt;` is not a type-argument open —
   * `public static boolean earlier = 1 &lt; 2, other &lt; 3, Path;`
   * (the bot's shape plus an identifier-operand arm). The
   * comparison's `&lt;` must not shield the following comma, or
   * Path's segment prefix keeps `=` and the valid static field
   * degrades to UNKNOWN (javac imports it cleanly — probe P-k36).
   */
  @Test
  void initializerComparisonCommaStartsTheSegment() throws IOException {
    Path root = root("initializer-comparison");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "  public static boolean earlier = 1 < 2,"
            + " other = 3 < 4, Path;\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("initializer-comparison", root).verdict(),
        "the initializer comparison's `\\u003c` is expression"
            + " context, not a type-argument open: the following comma"
            + " starts Path's segment — the field qualifies"
            + " (NON_TYPE), never an UNKNOWN over a verifiable site");
    Assertions.assertEquals("", routeDiagnostics(
        scan("initializer-comparison", root), CALLEE));
  }

  /**
   * Cell 16i (the no-regression pin on the R-k27 fold): the
   * initializer's GENUINE type-argument scope — the QUALIFIED
   * `new java.util.HashMap&lt;String, Integer&gt;()` after `=` — keeps
   * its comma shielded (the `&lt;` follows the `new`-keyword'd,
   * possibly dotted type name — the 11b backward walk), so Path's
   * segment still starts at its own comma and the field qualifies
   * ⇒ NON_TYPE ⇒ PROVEN. GREEN at the fold head and after.
   */
  @Test
  void initializerGenericsKeepTheirCommaShielded() throws IOException {
    Path root = root("initializer-generics");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "  public static java.util.Map<String, Integer> warm ="
            + " new java.util.HashMap<String, Integer>(), Path;\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("initializer-generics", root).verdict(),
        "the `new`-preceded type-argument open in an initializer"
            + " still shields its comma — only comparison `\\u003c`"
            + " stops opening; the field qualifies (NON_TYPE)");
    Assertions.assertEquals("", routeDiagnostics(
        scan("initializer-generics", root), CALLEE));
  }

  /**
   * Cell 16j (the nested-open pin on the R-k27 fold, re-shaped by
   * the adversarial round: a COMMA-LESS nested generic followed by
   * the candidate mid-list —
   * {@code new Triple<Foo<Object>, Path, String>(), unused}). The
   * {@code angleDepth > 0} clause keeps {@code Foo<} open, so the
   * sibling-argument comma stays shielded and Path's segment
   * prefix keeps the {@code <} — the angle guard rejects it (a
   * TYPE-ARGUMENT occurrence, javac errors the import). Without
   * the clause the inner {@code >} closes Triple's scope early,
   * the comma mis-splits, the prefix comes up clean AND the
   * follower is a legal {@code ,} — the type argument reads as a
   * declarator: a FALSE DEFINITE (the primary bug class).
   * Expected: UNPROVABLE + the kind reason.
   */
  @Test
  void nestedGenericSiblingArgumentIsNotAField() throws IOException {
    Path root = root("nested-generic-sibling");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "  public static class Foo<A> { }\n"
            + "  public static class Triple<A, B, C> { }\n"
            + "  public static Object warm =\n"
            + "      new Triple<Foo<Object>, Path, String>(), unused;\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    WildcardBindingResolution.Adjudication adjudication =
        seam("nested-generic-sibling", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "the nested generic's sibling argument is a TYPE position:"
            + " the angleDepth>0 clause keeps its comma shielded and"
            + " the segment prefix keeps the `\\u003c` — never a"
            + " false DEFINITE over a type-argument occurrence");
    Assertions.assertTrue(adjudication.reasons().contains(
        "static_import_kind_unresolved:other.Holder"),
        "the kind-unresolved vocabulary rides: "
            + adjudication.reasons());
  }

  /**
   * Cell 16k (RED — the fresh-eyes P24 shape on the R-k27 fold): a
   * QUALIFIED generic constructor in the initializer —
   * {@code new other.Triple<String, Path, String>(), unused} — its
   * genuine type-argument {@code <} must stay a scope open (the
   * helper walks the qualified name back to {@code new}), or the
   * mid-list comma mis-splits, Path's segment prefix comes up
   * clean, the follower is a legal {@code ,}, and the TYPE
   * ARGUMENT reads as a declarator — a FALSE DEFINITE (observed
   * PROVEN_CANONICAL at the fold head; javac errors the import:
   * the private member type is the only Path). Expected:
   * UNPROVABLE.
   */
  @Test
  void qualifiedConstructorTypeArgumentIsNotAField() throws IOException {
    Path root = root("qualified-ctor-type-arg");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "  public static class Triple<A, B, C> { }\n"
            + "  public static Object warm =\n"
            + "      new other.Triple<String, Path, String>(), unused;\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    WildcardBindingResolution.Adjudication adjudication =
        seam("qualified-ctor-type-arg", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "the qualified constructor's type argument is a TYPE position:"
            + " the helper walks the qualified name back to new — never"
            + " a false DEFINITE over a type-argument occurrence");
  }

  /**
   * Cell 18e (RED — the analysis chain 4991316015): the modifier
   * window must read only the DECLARATION's modifiers — an
   * anonymous-class method's `public` inside an earlier
   * declarator's initializer body must not make the
   * PACKAGE-PRIVATE field list pass the public check (arm 1:
   * cross-package ⇒ UNKNOWN), and its `private` must not reject
   * a genuinely PUBLIC field (arm 2 ⇒ PROVEN). Both arms RED at
   * the fold head (the window spanned the initializer body).
   */
  @Test
  void anonymousClassMethodModifiersNeverReadAsFieldModifiers()
      throws IOException {
    Path crossRoot = root("anon-modifier-cross");
    write(crossRoot, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "  static Object warm = new Object() {\n"
            + "    public void m() {}\n"
            + "  }, Path;\n"
            + "}\n");
    write(crossRoot, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    WildcardBindingResolution.Adjudication cross =
        seam("anon-modifier-cross", crossRoot);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        cross.verdict(),
        "the anonymous-class method's `public` is not the FIELD's:"
            + " the package-private list is inaccessible"
            + " cross-package — UNKNOWN, never a false DEFINITE");
    Assertions.assertTrue(cross.reasons().contains(
        "static_import_kind_unresolved:other.Holder"),
        "the kind-unresolved vocabulary rides: " + cross.reasons());
    Path publicRoot = root("anon-modifier-public");
    write(publicRoot, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "  public static Object warm = new Object() {\n"
            + "    private void m() {}\n"
            + "  }, Path;\n"
            + "}\n");
    write(publicRoot, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("anon-modifier-public", publicRoot).verdict(),
        "the anonymous-class method's `private` is not the FIELD's:"
            + " the genuinely public static field imports cleanly"
            + " (NON_TYPE) — the inverse case the review demanded");
  }

  /**
   * Cell 16l (RED — the analysis chain 4991316023): the
   * PARAMETERIZED CONSTRUCTOR REFERENCE —
   * {@code Triple<String, Path, String>::new} — its type-argument
   * commas must stay shielded, or the mid-list argument's clean
   * prefix plus a legal {@code ,} follower passes it off as a
   * declarator (a FALSE DEFINITE at the fold head; javac errors
   * the import — the private member type is the only Path).
   * Expected: UNPROVABLE + the kind reason.
   */
  @Test
  void constructorReferenceTypeArgumentIsNotAField()
      throws IOException {
    Path root = root("ctor-reference-type-arg");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "  public static class Triple<A, B, C> { }\n"
            + "  public static java.util.function.Supplier<?> warm =\n"
            + "      Triple<String, Path, String>::new, unused;\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    WildcardBindingResolution.Adjudication adjudication =
        seam("ctor-reference-type-arg", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "the constructor reference's type argument is a TYPE"
            + " position: its commas never split — never a false"
            + " DEFINITE over a type-argument occurrence");
    Assertions.assertTrue(adjudication.reasons().contains(
        "static_import_kind_unresolved:other.Holder"),
        "the kind-unresolved vocabulary rides: "
            + adjudication.reasons());
  }

  /**
   * Cell 16m (RED — the analysis chain 4991316023, second form):
   * the EXPLICIT CONSTRUCTOR TYPE ARGUMENTS —
   * {@code new <String, Path, String> Box()} — the {@code <}
   * directly follows the {@code new} keyword; its commas must
   * stay shielded (a FALSE DEFINITE at the fold head; javac
   * errors the import). Expected: UNPROVABLE + the kind reason.
   */
  @Test
  void explicitConstructorTypeArgumentIsNotAField()
      throws IOException {
    Path root = root("explicit-ctor-type-arg");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "  public static class Box {\n"
            + "    <A, B, C> Box() {}\n"
            + "  }\n"
            + "  public static Object warm =\n"
            + "      new <String, Path, String> Box(), unused;\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    WildcardBindingResolution.Adjudication adjudication =
        seam("explicit-ctor-type-arg", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "the explicit constructor type argument is a TYPE"
            + " position: its commas never split — never a false"
            + " DEFINITE over a type-argument occurrence");
    Assertions.assertTrue(adjudication.reasons().contains(
        "static_import_kind_unresolved:other.Holder"),
        "the kind-unresolved vocabulary rides: "
            + adjudication.reasons());
  }

  /**
   * Cell 23-pre3 (RED — the round-3 segment-window pin): an
   * earlier sibling declarator's ARRAY INITIALIZER carries braces
   * (`static int[] x = {1}, Path;`) — the checks read the
   * candidate's own depth-tracked segment, never the whole
   * statement window.
   */
  @Test
  void earlierSiblingsArrayInitializerDoesNotBlockTheDeclarator()
      throws IOException {
    Path root = root("sibling-array-initializer");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "  public static int[] x = {1}, Path;\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("sibling-array-initializer", root).verdict(),
        "the braces live inside the EARLIER sibling's array"
            + " initializer — the depth-tracked comma split keeps"
            + " the candidate's own segment brace-free: NON_TYPE");
    Assertions.assertEquals("", routeDiagnostics(
        scan("sibling-array-initializer", root), CALLEE));
  }

  /**
   * Cell 23-pre2 (RED — the round-2 pairwise pin): the combined
   * shape — a TYPE-position first occurrence, an initialized
   * earlier declarator, and the real trailing declarator
   * (`static Path x = 1, Path;`).
   */
  @Test
  void typePositionInitializerAndTrailingDeclaratorCompose()
      throws IOException {
    Path root = root("composed-declarator");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "  public static int x = 1, Path;\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("composed-declarator", root).verdict(),
        "the type position fails, the initialized first declarator"
            + " splits the segment, the trailing declarator"
            + " qualifies — NON_TYPE");
    Assertions.assertEquals("", routeDiagnostics(
        scan("composed-declarator", root), CALLEE));
  }

  /**
   * Cell 9b (RED — the CodeRabbit round on #350, P-k22): a
   * PACKAGE-PRIVATE holder cross-package — javac errors the import
   * line ("Holder is not public in p"); the kind gate abstains,
   * never classifies the inaccessible prefix's members.
   */
  @Test
  void packagePrivatePrefixAbstains() throws IOException {
    Path root = root("pkg-private-prefix");
    write(root, "other/Holder.java",
        "package other;\nclass Holder {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    WildcardBindingResolution.Adjudication adjudication =
        seam("pkg-private-prefix", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "the prefix itself is inaccessible (JLS 7.5.3): the kind"
            + " gate abstains — never a TYPE classification over the"
            + " unnameable holder");
    Assertions.assertTrue(adjudication.reasons().contains(
            "static_import_kind_unresolved:other.Holder"),
        "the kind-unresolved vocabulary rides: "
            + adjudication.reasons());
  }

  /**
   * Cell 8b (RED — the CodeRabbit round on #350, P-k23): a field
   * does NOT hide an inherited member TYPE — the hierarchy consult
   * runs first and the inherited member type binds (javap:
   * Lp/Parent$Path).
   */
  @Test
  void inheritedMemberTypeOutranksTheOwnField() throws IOException {
    Path root = root("inherited-type-over-field");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder extends Parent {\n"
            + "  public static int Path = 1;\n"
            + "}\n");
    write(root, "other/Parent.java",
        "package other;\npublic class Parent {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Path;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("inherited-type-over-field", root).verdict(),
        "the import names BOTH the field and the inherited member"
            + " type (separate namespaces, P-k23): the TYPE binds in"
            + " type contexts — the early field return minted"
            + " NON_TYPE over a live inherited type");
  }

  /**
   * Cell 18c (RED — the CodeRabbit round on #350, P-k24): a static
   * member with a braceless body ahead of an INSTANCE field's
   * comma declarator — the same-declaration check keeps the
   * abstention (the candidate's own post-comma segment is clean,
   * so the full-window brace classification is the discriminator).
   */
  @Test
  void staticMemberBodyBlocksTheInstanceCommaDeclarator()
      throws IOException {
    Path root = root("body-comma-declarator");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "  static class Foo {}\n"
            + "  public int unused, Path;\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    WildcardBindingResolution.Adjudication adjudication =
        seam("body-comma-declarator", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "the static token belongs to Foo's declaration, not the"
            + " instance field's comma declarator: the abstention"
            + " stands — never a NON_TYPE escape onto the instance"
            + " field");
    Assertions.assertTrue(adjudication.reasons().contains(
            "static_import_kind_unresolved:other.Holder"),
        "the kind-unresolved vocabulary rides: "
            + adjudication.reasons());
  }

  /**
   * Cell 16b (RED — the CodeRabbit round on #350, P-k25): the
   * comma-terminated and spaced-dimension declarators are fields.
   */
  @Test
  void commaTerminatedAndSpacedDimensionDeclaratorsQualify()
      throws IOException {
    Path commaRoot = root("comma-declarator");
    write(commaRoot, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "  public static int Path, other;\n"
            + "}\n");
    write(commaRoot, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("comma-declarator", commaRoot).verdict(),
        "`static int Path, other;` — the comma TERMINATES the Path"
            + " declarator: the field imports (P-k25)");
    Path spacedRoot = root("spaced-dims");
    write(spacedRoot, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "  public static int Path [ ];\n"
            + "}\n");
    write(spacedRoot, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("spaced-dims", spacedRoot).verdict(),
        "`static int Path [ ];` — whitespace inside the dimension"
            + " pair is legal: the field imports");
  }

  /**
   * Cell 16c (RED — the verifier round on the #350 folds): a
   * TYPE-ARGUMENT occurrence of the name (`static Map<Path,
   * String> m;`) must never pass as a field declarator — javac
   * errors the import (cannot find symbol: static Path), the
   * pinned P-k6a discipline requires UNKNOWN.
   */
  @Test
  void typeArgumentOccurrenceIsNotAFieldDeclarator()
      throws IOException {
    Path root = root("type-argument-occurrence");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "  public static java.util.Map<Path, String> m;\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    WildcardBindingResolution.Adjudication adjudication =
        seam("type-argument-occurrence", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "the name inside the type argument is not a field: no"
            + " field of the name exists — never a fabricated"
            + " NON_TYPE over the uncompilable import");
    Assertions.assertTrue(adjudication.reasons().contains(
            "static_import_kind_unresolved:other.Holder"),
        "the kind-unresolved vocabulary rides: "
            + adjudication.reasons());
  }

  /**
   * Cell 16d (GREEN-guard — the verifier round's fail-closed
   * receipt): a GENERICS-TYPED field of the name (`static
   * Map<String, int[]> Path;`) — the angle brackets reject the
   * candidate's segment fail-closed (lost precision, the
   * PLAN-320 §9b receipt); the private member type keeps UNKNOWN.
   */
  @Test
  void genericsTypedFieldRejectsFailClosed() throws IOException {
    Path root = root("generics-typed-field");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "  public static java.util.Map<String, int[]> Path;\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    WildcardBindingResolution.Adjudication adjudication =
        seam("generics-typed-field", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "the untracked angle scope rejects the segment fail-closed:"
            + " the legal generics-typed field loses precision — the"
            + " receipted safe direction");
    Assertions.assertTrue(adjudication.reasons().contains(
            "static_import_kind_unresolved:other.Holder"),
        "the kind-unresolved vocabulary rides: "
            + adjudication.reasons());
  }

  /**
   * Cell 16e (RED — the verifier round): the anonymous-class
   * initializer ahead of the real declarator
   * (`= new Object(){}, Path;`) — the `){`-preceded brace is an
   * initializer's; the trailing declarator qualifies.
   */
  @Test
  void anonymousClassInitializerDoesNotBlockTheDeclarator()
      throws IOException {
    Path root = root("anonymous-initializer");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "  public static Object x = new Object(){}, Path;\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("anonymous-initializer", root).verdict(),
        "the anonymous-class body's `{` follows `)` — an"
            + " initializer's brace, never a declaration body's:"
            + " the trailing declarator qualifies (NON_TYPE)");
    Assertions.assertEquals("", routeDiagnostics(
        scan("anonymous-initializer", root), CALLEE));
  }


  /**
   * Cell 6e (RED — the CodeRabbit round-2 fold, P-k27): a MIXED
   * pair naming the SAME inherited declaration through different
   * qualifiers — legal Java (javac exit 0, binds Lp/Parent$Path);
   * the identity collapse yields ONE effective entry ⇒ the arm
   * answers SHADOWED, never a duplicate conflict.
   */
  @Test
  void mixedPairSameDeclarationCollapses() throws IOException {
    Path root = root("mixed-pair-collapse");
    write(root, "other/Parent.java",
        "package other;\npublic class Parent {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "other/Child.java",
        "package other;\npublic class Child extends Parent {}\n");
    write(root, "demo/Usage.java",
        usage("import other.Parent.Path;\n"
            + "import static other.Child.Path;\n"
            + "import jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("mixed-pair-collapse", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        adjudication.verdict(),
        "the pair identifies the ONE declaration (P-k27): the"
            + " identity collapse leaves one effective entry — the"
            + " arm's SHADOWED, no conflict reason");
    Assertions.assertFalse(adjudication.reasons().stream()
        .anyMatch(reason ->
            reason.startsWith("duplicate_single_type_import")),
        "no conflict over the legal pair: " + adjudication.reasons());
    SemanticCallFacts facts = scan("mixed-pair-collapse", root);
    Assertions.assertEquals("", routeAbstentionCode(facts, CALLEE));
    Assertions.assertEquals("", routeDiagnostics(facts, CALLEE));
  }

  /**
   * Cell 6f (RED — P-k28): TWO static imports naming the same
   * declaration through Parent and Child — one identity, one
   * effective entry ⇒ SHADOWED.
   */
  @Test
  void twoStaticsSameDeclarationCollapse() throws IOException {
    Path root = root("two-statics-collapse");
    write(root, "other/Parent.java",
        "package other;\npublic class Parent {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "other/Child.java",
        "package other;\npublic class Child extends Parent {}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Parent.Path;\n"
            + "import static other.Child.Path;\n"
            + "import jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("two-statics-collapse", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        adjudication.verdict(),
        "two spellings, ONE declaration identity (P-k28): the"
            + " identity-deduped effective list holds one entry");
    Assertions.assertFalse(adjudication.reasons().stream()
        .anyMatch(reason ->
            reason.startsWith("duplicate_single_type_import")),
        "no conflict: " + adjudication.reasons());
    SemanticCallFacts pairFacts = scan("two-statics-collapse", root);
    assertRoutePaths(pairFacts, CALLEE, List.of("/api"));
    Assertions.assertEquals("", routeDiagnostics(pairFacts, CALLEE));
  }

  /**
   * Cell 6g (RED — finding 2 of the plan review): the COLLAPSED
   * mixed pair beside a same-CU top-level namesake — the
   * namesake-conflict exit still fires (the collapse never bypasses
   * it; JLS 7.5.3/7.5.4 error the CU).
   */
  @Test
  void collapsedPairNamesakeConflictStillFires() throws IOException {
    Path root = root("collapsed-pair-namesake");
    write(root, "other/Parent.java",
        "package other;\npublic class Parent {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "other/Child.java",
        "package other;\npublic class Child extends Parent {}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import other.Parent.Path;\n"
            + "import static other.Child.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "class Path {}\n");
    WildcardBindingResolution.Adjudication adjudication =
        seam("collapsed-pair-namesake", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "the same-declaration pair against the same-CU top-level"
            + " namesake still errors the CU — the collapse never"
            + " bypasses the conflict exit");
    Assertions.assertTrue(adjudication.reasons().contains(
            "single_type_import_namesake_conflict:Path"),
        "the namesake-conflict vocabulary rides: "
            + adjudication.reasons());
  }

  /**
   * Cell 28b (RED — P-k29): the extends-name MIXED pair naming the
   * same inherited member — the identity-based same-type exception
   * proceeds to the member hit ⇒ rung 4 ⇒ SHADOWED.
   */
  @Test
  void extendsMixedPairSameDeclaration() throws IOException {
    Path root = root("extends-mixed-pair");
    write(root, "other/Parent.java",
        "package other;\npublic class Parent {\n"
            + "  public static class Base {\n"
            + "    public @interface Path { String value() default \"\"; }\n"
            + "  }\n"
            + "}\n");
    write(root, "other/Child.java",
        "package other;\npublic class Child extends Parent {}\n");
    write(root, "demo/Base.java",
        "package demo;\npublic class Base {}\n");
    write(root, "demo/Usage.java",
        usageExtends("import other.Parent.Base;\n"
            + "import static other.Child.Base;\n"
            + "import jakarta.ws.rs.*;\n"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("extends-mixed-pair", root).verdict(),
        "the extends pair identifies the ONE member (P-k29: the"
            + " super binds p/Parent$Base over the decoy): the"
            + " identity exception proceeds to the rung-4 hit");
    SemanticCallFacts extendsPairFacts = scan("extends-mixed-pair", root);
    assertRoutePaths(extendsPairFacts, CALLEE, List.of("/api"));
    Assertions.assertEquals("", routeDiagnostics(extendsPairFacts, CALLEE));
  }

  /**
   * Cell 28c (RED — the plan-review fold, P-k28-extends): TWO
   * statics at the extends name naming the same declaration — the
   * two-TYPE identity collapse proceeds to the hit.
   */
  @Test
  void extendsTwoStaticsSameDeclaration() throws IOException {
    Path root = root("extends-two-statics");
    write(root, "other/Parent.java",
        "package other;\npublic class Parent {\n"
            + "  public static class Base {\n"
            + "    public @interface Path { String value() default \"\"; }\n"
            + "  }\n"
            + "}\n");
    write(root, "other/Child.java",
        "package other;\npublic class Child extends Parent {}\n");
    write(root, "demo/Base.java",
        "package demo;\npublic class Base {}\n");
    write(root, "demo/Usage.java",
        usageExtends("import static other.Parent.Base;\n"
            + "import static other.Child.Base;\n"
            + "import jakarta.ws.rs.*;\n"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("extends-two-statics", root).verdict(),
        "two TYPE decisions of ONE identity collapse (P-k28-extends)"
            + " — the member hit stands, never an unconditional"
            + " two-TYPE abstain");
    SemanticCallFacts extendsTwoFacts = scan("extends-two-statics", root);
    assertRoutePaths(extendsTwoFacts, CALLEE, List.of("/api"));
    Assertions.assertEquals("", routeDiagnostics(extendsTwoFacts, CALLEE));
  }

  /**
   * Cell 6h (RED — the round-2 verification fold): the MIXED-COUNT
   * identity collapse — ONE scanned import beside TWO same-identity
   * effective imports (legal Java, javac exit 0, binds
   * Lother/Parent$Path): the identity-SET rule collapses; the
   * former count-equality guard conflicted it.
   */
  @Test
  void mixedCountSameIdentityCollapses() throws IOException {
    Path root = root("mixed-count-collapse");
    write(root, "other/Parent.java",
        "package other;\npublic class Parent {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "other/Child.java",
        "package other;\npublic class Child extends Parent {}\n");
    write(root, "demo/Usage.java",
        usage("import other.Parent.Path;\n"
            + "import static other.Parent.Path;\n"
            + "import static other.Child.Path;\n"
            + "import jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("mixed-count-collapse", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        adjudication.verdict(),
        "three spellings, ONE declaration identity: the set rule"
            + " collapses — never a count-based conflict; got "
            + adjudication.reasons());
    Assertions.assertFalse(adjudication.reasons().stream()
        .anyMatch(reason ->
            reason.startsWith("duplicate_single_type_import")),
        "no conflict over the legal trio: " + adjudication.reasons());
    SemanticCallFacts trioFacts = scan("mixed-count-collapse", root);
    assertRoutePaths(trioFacts, CALLEE, List.of("/api"));
    Assertions.assertEquals("", routeDiagnostics(trioFacts, CALLEE));
  }

  /**
   * Cell 17c (RED — the CodeRabbit round-3 fold, P-k31): the
   * candidate INSIDE an annotation group's argument list — an
   * imported-constant reference, never a declarator; javac errors
   * the import (cannot find symbol: static Path) and the P-k6a
   * discipline requires UNKNOWN.
   */
  @Test
  void annotationArgumentCandidateIsNotAField() throws IOException {
    Path root = root("annotation-argument-candidate");
    write(root, "other/Flag.java",
        "package other;\n"
            + "public @interface Flag { int value() default 0;"
            + " int other() default 0; }\n");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "  public static @Flag(value = Path, other = 2) int x;\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    WildcardBindingResolution.Adjudication adjudication =
        seam("annotation-argument-candidate", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "the name inside the annotation's argument is not a field —"
            + " the containment check rejects it before the strip"
            + " can erase the rejecting parenthesis");
    Assertions.assertTrue(adjudication.reasons().contains(
            "static_import_kind_unresolved:other.Holder"),
        "the kind-unresolved vocabulary rides: "
            + adjudication.reasons());
  }

  /**
   * Cell 17d (GREEN-guard — the round-3 masked-string boundary): a
   * STRING literal carrying `((@` inside an annotation argument —
   * the literal is space-masked before the walk, so the group
   * extent cannot miscount; the completed field stays NON_TYPE.
   */
  @Test
  void maskedStringInAnnotationArgumentStaysEligible()
      throws IOException {
    Path root = root("masked-string-annotation");
    write(root, "other/Flag.java",
        "package other;\npublic @interface Flag { String value(); }\n");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "  public static @Flag(value = \"((@\") String Path;\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("masked-string-annotation", root).verdict(),
        "the string literal is masked to spaces — the group closes"
            + " at its own paren and the field declarator qualifies"
            + " (a raw-source walk would miscount and flip this to"
            + " UNKNOWN)");
    Assertions.assertEquals("", routeDiagnostics(
        scan("masked-string-annotation", root), CALLEE));
  }

  /**
   * Cell 17e (GREEN-guard — the round-3 nested-paren boundary): a
   * NESTED annotation in the argument list closes its depth-2
   * group before the field name; the candidate-in-nested-parens
   * dual is rejected by the same balanced walk.
   */
  @Test
  void nestedAnnotationGroupsWalkTheirDepth() throws IOException {
    Path root = root("nested-annotation-groups");
    write(root, "other/Outer.java",
        "package other;\npublic @interface Outer {"
            + " Flag value(); }\n");
    write(root, "other/Flag.java",
        "package other;\npublic @interface Flag {"
            + " String value() default \"x\"; }\n");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "  public static @Outer(value = @Flag(value = \"x\"))"
            + " String Path;\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("nested-annotation-groups", root).verdict(),
        "the depth-2 group closes before the name — the field"
            + " qualifies; the dual shape (the name INSIDE the"
            + " nested group) is rejected by the same balanced walk");
    Assertions.assertEquals("", routeDiagnostics(
        scan("nested-annotation-groups", root), CALLEE));
  }

  /**
   * Cell 18d (RED — the analysis-chain follow-up, P-k32 + the
   * positional fold P-k35): a static METHOD with a braceless empty
   * body ahead of an INSTANCE field's comma declarator — the
   * method's `static` token must not ride onto the instance field,
   * whether the field is bare (`unused, Path;`) or INITIALIZED
   * (`unused = 0, Path;` — the field's own `=` comes AFTER the
   * method body and must not rescue its brace). javac errors both
   * imports (cannot find symbol: static Path): the P-k6a
   * discipline requires UNKNOWN.
   */
  @Test
  void staticMethodBodyBlocksTheInstanceCommaDeclarator()
      throws IOException {
    Path bareRoot = root("method-body-comma-declarator");
    write(bareRoot, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "  public static void init() {}\n"
            + "  public int unused, Path;\n"
            + "}\n");
    write(bareRoot, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    WildcardBindingResolution.Adjudication bare =
        seam("method-body-comma-declarator", bareRoot);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        bare.verdict(),
        "the static token belongs to init(), not the instance"
            + " field's comma declarator: the method body's brace"
            + " rejects (no initializer `=` in the window) — the"
            + " abstention stands");
    Assertions.assertTrue(bare.reasons().contains(
            "static_import_kind_unresolved:other.Holder"),
        "the kind-unresolved vocabulary rides: " + bare.reasons());
    // The POSITIONAL control (P-k35): the instance field's own
    // initializer `=` appears AFTER the method body — it must not
    // rescue the method brace.
    Path initializedRoot = root("method-body-initialized-declarator");
    write(initializedRoot, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "  public static void init() {}\n"
            + "  public int unused = 0, Path;\n"
            + "}\n");
    write(initializedRoot, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    WildcardBindingResolution.Adjudication initialized =
        seam("method-body-initialized-declarator", initializedRoot);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        initialized.verdict(),
        "the field's LATER `=` never rescues the method body's"
            + " brace: the positional walk checks AT the brace");
    Assertions.assertTrue(initialized.reasons().contains(
            "static_import_kind_unresolved:other.Holder"),
        "the kind-unresolved vocabulary rides: "
            + initialized.reasons());
  }

  /**
   * Cell 16f2 (RED — the analysis-chain follow-up, P-k33): the
   * ANNOTATED dimension (`static int Path @Dim [];` with a
   * TYPE_USE `@Dim`) — a legal field declarator (JLS 8.3); the
   * dimension loop skips the annotation group ⇒ NON_TYPE ⇒ PROVEN.
   */
  @Test
  void annotatedDimensionDeclaratorQualifies() throws IOException {
    Path root = root("annotated-dimension");
    write(root, "other/Dim.java",
        "package other;\n"
            + "import java.lang.annotation.ElementType;\n"
            + "import java.lang.annotation.Target;\n"
            + "@Target(ElementType.TYPE_USE)\n"
            + "public @interface Dim { }\n");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "  public static int Path @Dim [];\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("annotated-dimension", root).verdict(),
        "the TYPE_USE annotation between the name and its"
            + " dimension is legal (P-k33: compiles clean, the field"
            + " imports) — the loop skips the group (NON_TYPE)");
    Assertions.assertEquals("", routeDiagnostics(
        scan("annotated-dimension", root), CALLEE));
  }

  /**
   * Cell 16g2 (RED — the analysis-chain follow-up, P-k34): the
   * MIDDLE type-argument occurrence
   * (`static Triple<String, Path, String> m;`) — the angle-depth
   * segment walk keeps the type-argument comma from splitting, so
   * the `<` lands in the candidate's prefix and the angle guard
   * rejects; javac errors the import ⇒ UNKNOWN.
   */
  @Test
  void middleTypeArgumentIsNotAFieldDeclarator()
      throws IOException {
    Path root = root("middle-type-argument");
    write(root, "other/Triple.java",
        "package other;\npublic class Triple<A, B, C> { }\n");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "  public static Triple<String, Path, String> m;\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    WildcardBindingResolution.Adjudication adjudication =
        seam("middle-type-argument", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "the name inside the three-argument generic is a type"
            + " argument, never a declarator: the angle-depth walk"
            + " keeps the `<` in the candidate's own segment —"
            + " fail-closed UNKNOWN, never a false NON_TYPE");
    Assertions.assertTrue(adjudication.reasons().contains(
            "static_import_kind_unresolved:other.Holder"),
        "the kind-unresolved vocabulary rides: "
            + adjudication.reasons());
  }

  /**
   * Cell 24d (RED): the branch-4 rejected-candidate path's pin — a
   * member-TYPE-free flat holder whose only name-bearing member is
   * an INSTANCE field: the candidate is ABSENT (P-k20) ⇒ NON_TYPE.
   */
  @Test
  void rejectedCandidateOnlyHolderContinues() throws IOException {
    Path root = root("instance-field-only");
    write(root, "other/R$static.java",
        "package other;\npublic class R$static {}\n");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  public R$static Path;\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Path;\n" + IMPORT_PAIR));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("instance-field-only", root).verdict(),
        "the instance field is a REJECTED candidate — ABSENT for the"
            + " classification (P-k20: javac errors at the import"
            + " line only): the flat member-free hierarchy is"
            + " NON_TYPE — PROVEN");
    Assertions.assertEquals("", routeDiagnostics(scan("instance-field-only",
        root), CALLEE));
  }

  // ------------------------------------------------------------------
  // The extends arm — the R10-9 retirement (P-k5/P-k12).
  // ------------------------------------------------------------------

  /** The extends-fixture helper: Usage extends Base + import pair. */
  private String usageExtends(String imports) {
    return "package demo;\n"
        + imports
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends Base {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET"
        + " public String h(String r) { return r; }\n"
        + "}\n";
  }

  /**
   * Cell 25 (RED): a static FIELD import of the EXTENDS name never
   * blocks the resolution (P-k12: super_class demo/Base) — the
   * decoy resolves, member-free ⇒ clear ⇒ the arm's PROVEN.
   */
  @Test
  void fieldImportDoesNotBlockTheExtendsResolution() throws IOException {
    Path root = root("extends-field-import");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  public static final Object Base = new Object();\n"
            + "}\n");
    write(root, "demo/Base.java",
        "package demo;\npublic class Base {}\n");
    write(root, "demo/Usage.java",
        usageExtends("import static other.Holder.Base;\n" + IMPORT_PAIR));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("extends-field-import", root).verdict(),
        "the field import never displaces a type (P-k12): the"
            + " same-package decoy Base resolves — member-free ⇒"
            + " clear ⇒ PROVEN");
  }

  /**
   * Cell 26 (RED — the ROUTE-OBSERVABLE complement to the
   * re-labeled WIMR cell 22's seam pin): the static-TYPE import
   * resolves the extends name over the same-package decoy (P-k5)
   * ⇒ rung 4 finds the member ⇒ the widened admission declines.
   */
  @Test
  void staticTypeImportResolvesTheExtendsNameOverTheDecoy()
      throws IOException {
    Path root = root("extends-type-import");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  public static class Base {\n"
            + "    public @interface Path { String value() default \"\"; }\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Base.java",
        "package demo;\npublic class Base {}\n");
    write(root, "demo/Usage.java",
        usageExtends("import static other.Holder.Base;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("extends-type-import", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        adjudication.verdict(),
        "the static-type import beats the same-package decoy (P-k5:"
            + " super_class p/Holder$Base): rung 4 finds the member —"
            + " the R10-9 interim retired");
    // The ROUTE observable (wildcard-only: no canonicalSimple
    // admission upstream): the definite shadow declines the widened
    // admission with NO marker — main abstains at the interim WITH
    // the marker (the discriminator).
    SemanticCallFacts facts = scan("extends-type-import", root);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    Assertions.assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the definite shadow carries no marker");
    Assertions.assertEquals("", routeDiagnostics(facts, CALLEE));
  }

  /**
   * Cell 26b (RED): the extends-name same-type pair (probe G:
   * `import p.Holder.Base; import static p.Holder.Base;` compiles
   * clean) — the exception fires, the member hit stands.
   */
  @Test
  void sameTypeSingleAndStaticExtendsImportsResolve()
      throws IOException {
    Path root = root("extends-same-type");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  public static class Base {\n"
            + "    public @interface Path { String value() default \"\"; }\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Base.java",
        "package demo;\npublic class Base {}\n");
    write(root, "demo/Usage.java",
        usageExtends("import other.Holder.Base;\n"
            + "import static other.Holder.Base;\n" + IMPORT_PAIR));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("extends-same-type", root).verdict(),
        "the SAME member type through both flavors is a LEGAL"
            + " duplicate (probe G): the member hit stands over the"
            + " decoy — an unconditional co-presence abstain fails"
            + " this cell");
  }

  /**
   * Cell 27 (RED): the INHERITED member's ACTUAL declaring type
   * (R11-6 — never a fabricated Holder$Base when Base lives on
   * Parent).
   */
  @Test
  void inheritedStaticTypeImportResolvesTheDeclaringType()
      throws IOException {
    Path root = root("extends-inherited-declaring");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder extends Parent {}\n");
    write(root, "other/Parent.java",
        "package other;\npublic class Parent {\n"
            + "  public static class Base {\n"
            + "    public @interface Path { String value() default \"\"; }\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Base.java",
        "package demo;\npublic class Base {}\n");
    write(root, "demo/Usage.java",
        usageExtends("import static other.Holder.Base;\n" + IMPORT_PAIR));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("extends-inherited-declaring", root).verdict(),
        "the inherited member resolves through the prefix's"
            + " superclass to Parent's OWN declaration (R11-6): the"
            + " rung-4 walk finds the member on the resolved type");
  }

  /**
   * Cell 28 (GREEN-guard — born green under the T-4 interim): the
   * extends-name static-type import × a single-type import of the
   * extends name ⇒ the co-presence conflict abstains (the P-k2a
   * class — DIFFERENT types).
   */
  @Test
  void extendsNameStaticTypeImportConflictAbstains()
      throws IOException {
    Path root = root("extends-conflict");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  public static class Base {\n"
            + "    public @interface Path { String value() default \"\"; }\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Base.java",
        "package demo;\npublic class Base {}\n");
    write(root, "demo2/Base.java",
        "package demo2;\npublic class Base {}\n");
    write(root, "demo/Usage.java",
        usageExtends("import demo2.Base;\n"
            + "import static other.Holder.Base;\n" + IMPORT_PAIR));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("extends-conflict", root).verdict(),
        "the two extends-name imports name DIFFERENT types: the"
            + " compile error abstains the resolution (P-k2a)");
  }

  /**
   * Cell 29 (GREEN-guard — born green under the T-4 interim): the
   * extends-name static-type import × a same-CU top-level namesake
   * ⇒ abstains (the P-k3 class).
   */
  @Test
  void extendsNameStaticTypeImportNamesakeAbstains()
      throws IOException {
    Path root = root("extends-namesake");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  public static class Base {\n"
            + "    public @interface Path { String value() default \"\"; }\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import static other.Holder.Base;\n"
            + IMPORT_PAIR
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "class Base {}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("extends-namesake", root).verdict(),
        "the extends-name static-type import against the same-CU"
            + " top-level namesake is the P-k3 compile error: the"
            + " resolution abstains");
  }

  /**
   * Cell 30 (GREEN-guard): the malformed static import still
   * poisons the extends arm (the T-4 interim's name-independent
   * discipline preserved).
   */
  @Test
  void malformedStaticImportStillPoisonsTheExtendsArm()
      throws IOException {
    Path root = root("extends-malformed");
    write(root, "demo/Base.java",
        "package demo;\npublic class Base {}\n");
    write(root, "demo/Usage.java",
        usageExtends("import static Base;\n" + IMPORT_PAIR));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("extends-malformed", root).verdict(),
        "the one-segment malformed static import leaves the CU"
            + " error-typed (R18-5, name-independent): the extends"
            + " resolution abstains");
  }

  // ------------------------------------------------------------------
  // The static-on-demand supplier consult (rung 6's T-5 arm).
  // ------------------------------------------------------------------

  /**
   * Cell 31 (RED): `import static P.*;` with the base declaring the
   * member type — the competing supplier's reason rides the guard
   * abstention (P-k9: javac is ambiguous).
   */
  @Test
  void staticOnDemandSupplierCollectsTheReason() throws IOException {
    Path root = root("on-demand-supplier");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.*;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("on-demand-supplier", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "the guard abstains (T-6's baseline pending) — with the"
            + " supplier reason riding the marker");
    Assertions.assertTrue(adjudication.reasons().contains(
            "static_on_demand_supplier:other.Holder"),
        "the competing supplier is VISIBLE: "
            + adjudication.reasons());
  }

  /**
   * Cells 31b-31d (RED — the on-demand scan's boundary family,
   * main's diagnostics are empty): the single-char segment, the
   * `$`-segment, and the whitespace tail.
   */
  @Test
  void onDemandBoundaryFamilyCapturesStrippedPrefixes()
      throws IOException {
    // 31b: the single-char package segment.
    Path singleRoot = root("on-demand-single-char");
    write(singleRoot, "p/Q.java",
        "package p;\npublic class Q {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(singleRoot, "demo/Usage.java",
        usage("import static p.Q.*;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication single =
        seam("on-demand-single-char", singleRoot);
    Assertions.assertTrue(single.reasons().contains(
            "static_on_demand_supplier:p.Q"),
        "the single-char segment prefix is captured stripped: "
            + single.reasons());
    // 31c: the `$`-segment.
    Path dollarRoot = root("on-demand-dollar");
    write(dollarRoot, "other/$Holder.java",
        "package other;\npublic class $Holder {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(dollarRoot, "demo/Usage.java",
        usage("import static other.$Holder.*;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication dollar =
        seam("on-demand-dollar", dollarRoot);
    Assertions.assertTrue(dollar.reasons().contains(
            "static_on_demand_supplier:other.$Holder"),
        "the $-segment prefix is captured: " + dollar.reasons());
    // 31d: whitespace around the dots and the `*` tail.
    Path spacedRoot = root("on-demand-spaced");
    write(spacedRoot, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(spacedRoot, "demo/Usage.java",
        usage("import static other . Holder . * ;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication spaced =
        seam("on-demand-spaced", spacedRoot);
    Assertions.assertTrue(spaced.reasons().contains(
            "static_on_demand_supplier:other.Holder"),
        "whitespace is legal around every dot and the star: "
            + spaced.reasons());
  }

  /**
   * Cell 31e (RED as a combined cell — the keyword-boundary half
   * is born-green; the DISJOINTNESS half fails on main, whose
   * unconditional kind reason rides the member-free-holder
   * fixture; the RED-run receipt corrected the plan's round-5
   * label): the keyword-boundary rejection (`import staticx.y.*;`
   * never enters the on-demand scan) and the single-member/
   * on-demand scan disjointness (a single-member import alone
   * asserts EMPTY supplier reasons AND no kind reason).
   */
  @Test
  void onDemandKeywordBoundaryAndDisjointnessHold()
      throws IOException {
    // 31e: the keyword-boundary rejection.
    Path staticxRoot = root("on-demand-staticx");
    write(staticxRoot, "staticx/y/Holder.java",
        "package staticx.y;\npublic class Holder {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(staticxRoot, "demo/Usage.java",
        usage("import staticx.y.*;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication staticx =
        seam("on-demand-staticx", staticxRoot);
    Assertions.assertFalse(staticx.reasons().stream()
            .anyMatch(reason ->
                reason.startsWith("static_on_demand_supplier:")),
        "import staticx.y.*; is a TYPE-on-demand of package staticx.y"
            + " — the keyword boundary keeps the non-statement out of"
            + " the static on-demand scan: " + staticx.reasons());
    // The disjointness control: a single-member import of a
    // member-free holder (NON_TYPE, no kind reason) asserts EMPTY
    // supplier reasons — the on-demand regex never matches the
    // single-member form.
    Path memberRoot = root("on-demand-disjoint");
    write(memberRoot, "other/Holder.java",
        "package other;\npublic class Holder {}\n");
    write(memberRoot, "demo/Usage.java",
        usage("import static other.Holder.Path;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication disjoint =
        seam("on-demand-disjoint", memberRoot);
    Assertions.assertFalse(disjoint.reasons().stream()
            .anyMatch(reason ->
                reason.startsWith("static_on_demand_supplier:")),
        "the single-member form never matches the on-demand scan: "
            + disjoint.reasons());
    Assertions.assertFalse(disjoint.reasons().stream()
            .anyMatch(reason ->
                reason.startsWith("static_import_kind_unresolved:")),
        "the member-free holder is NON_TYPE: no kind reason either: "
            + disjoint.reasons());
  }

  /**
   * Cell 32 (RED): the supplier's INHERITED member (the single-level
   * inherited consult, both directions).
   */
  @Test
  void staticOnDemandInheritedMemberSupplies() throws IOException {
    Path root = root("on-demand-inherited");
    write(root, "other/Parent.java",
        "package other;\npublic class Parent {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "other/Child.java",
        "package other;\npublic class Child extends Parent {}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Child.*;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("on-demand-inherited", root);
    Assertions.assertTrue(adjudication.reasons().contains(
            "static_on_demand_supplier:other.Child"),
        "the inherited member supplies through the on-demand base:"
            + " " + adjudication.reasons());
  }

  /**
   * Cell 33 (GREEN-guard — born green; the reason-absence assertion
   * guards a spurious-supplier regression): a FIELD-only base never
   * supplies type names.
   */
  @Test
  void staticOnDemandFieldOnlyNeverSupplies() throws IOException {
    Path root = root("on-demand-field-only");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  public static final Object Path = new Object();\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.*;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("on-demand-field-only", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict());
    Assertions.assertFalse(adjudication.reasons().stream()
            .anyMatch(reason ->
                reason.startsWith("static_on_demand_supplier:")),
        "a field never supplies a type name: " + adjudication.reasons());
  }

  /**
   * Cell 34 (GREEN-guard — born green: the consult does not exist
   * on main): a supplier present × the canonical single-type import
   * ⇒ the arm's PROVEN stands — an on-demand supplier never
   * degrades a definite exit (P-k13).
   */
  @Test
  void staticOnDemandNeverDegradesADefiniteExit() throws IOException {
    Path root = root("on-demand-definite");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.*;\n" + IMPORT_PAIR));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("on-demand-definite", root).verdict(),
        "the single-type import shadows the on-demand supplier"
            + " (JLS 6.4.1, P-k13): the definite exit never sees the"
            + " supplier consult");
    Assertions.assertEquals("",
        routeDiagnostics(scan("on-demand-definite", root), CALLEE));
  }

  /**
   * Cell 35 (RED): a binary-only on-demand prefix is fail-closed —
   * the unenumerable base is a supplier-UNKNOWN.
   */
  @Test
  void staticOnDemandBinaryOnlyPrefixIsFailClosed() throws IOException {
    Path root = root("on-demand-binary");
    write(root, "demo/Usage.java",
        usage("import static java.util.Objects.*;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("on-demand-binary", root);
    Assertions.assertTrue(adjudication.reasons().contains(
            "static_on_demand_supplier:java.util.Objects"),
        "the binary-only base is unenumerable — fail-closed: "
            + adjudication.reasons());
  }

  /**
   * Cell 36 (GREEN-guard — green on main AND on a correct T-5, red
   * only against the withdrawn uncertainty model): a PRIVATE member
   * type on the base supplies NOTHING — JLS 8.5 hiding is
   * access-independent and determinate; the on-demand form errors
   * nowhere.
   */
  @Test
  void staticOnDemandPrivateMemberSuppliesNothing() throws IOException {
    Path root = root("on-demand-private");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder extends Parent {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "other/Parent.java",
        "package other;\npublic class Parent {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.*;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("on-demand-private", root);
    Assertions.assertFalse(adjudication.reasons().stream()
            .anyMatch(reason ->
                reason.startsWith("static_on_demand_supplier:")),
        "the declared private member cuts the inherited supply"
            + " (JLS 8.5) and supplies nothing itself: the supply"
            + " question is DETERMINATE — no reason: "
            + adjudication.reasons());
  }
}
