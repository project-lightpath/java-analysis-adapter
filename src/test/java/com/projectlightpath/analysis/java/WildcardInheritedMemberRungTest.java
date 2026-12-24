package com.projectlightpath.analysis.java;

import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.assertRoutePaths;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.routeAbstentionCode;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.routes;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.write;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Issue #319 — the T-4 acceptance cells of rung 4 (PLAN-319 §3): the
 * ENCLOSING-CHAIN inherited-member walk over the extends clause —
 * one level per owner level, the JDK-4901280 occurrence-site keying
 * (the owner's OWN inherited members are out of scope at its own
 * class header; every enclosing level is in scope at both site
 * forms), the deeper-hierarchy abstention (a superclass with its own
 * extends/implements clause keeps level-two-plus UNENUMERABLE — the
 * AGENTS multi-level residual, pinned here), the positional permits
 * boundary family, the lexical enclosing-chain rung (P4/P6/P8/P11b),
 * and the R10-9 interim abstention (an extends SIMPLE name with any
 * single-static import of that name abstains until T-5).
 *
 * <p>The SHADOWED-flip cells assert the SEAM VERDICT where the
 * #336 loop-drop already declines the route value on main; every
 * cell is deterministic and fires under any user.
 */
final class WildcardInheritedMemberRungTest {

  @TempDir
  Path temp;

  private static final String CALLEE = "demo.Usage#h";

  /**
   * The standard wildcard-route fixture: /api class, /items method.
   * The argument is the declaration HEADER (`Usage extends Base`) —
   * the helper appends the single class body.
   */
  private String usage(String classDeclaration) {
    return "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class"
        + " " + classDeclaration + " {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET"
        + " public String h(String r) { return r; }\n"
        + "}\n";
  }

  /**
   * The standard fixture with the canonical single-type import
   * added. The argument is the declaration HEADER — the helper
   * appends the single class body.
   */
  private String usageWithImport(String classDeclaration) {
    return "package demo;\n"
        + "import jakarta.ws.rs.Path;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class"
        + " " + classDeclaration + " {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET"
        + " public String h(String r) { return r; }\n"
        + "}\n";
  }

  /**
   * The standard fixture's declaration HEADER (the CodeRabbit round 2
   * on #343: the body-carrying constant made both helpers emit a
   * second class block — invalid Java; the helpers add the single
   * body around a header).
   */
  private static final String STANDARD_USAGE_BODY = "Usage extends Base";

  private Path root(String name) {
    return temp.resolve(name + "/src/main/java");
  }

  private SemanticCallFacts scan(String id, Path sourceRoot) {
    return WildcardTestHarness.scan(id, sourceRoot, temp);
  }

  /**
   * The seam-level adjudication for one site (the direct
   * {@code adjudicate} call — the SHADOWED-flip cells' discriminating
   * observable; the #336 loop-drop already declines the route value
   * on main, so the seam verdict PROVEN_CANONICAL → SHADOWED is the
   * red arm).
   */
  private WildcardBindingResolution.Adjudication seam(String id,
      Path sourceRoot, String owner, boolean inheritedHeaderScoped,
      String simpleName) {
    SourceMetadataScanner scanner = WildcardTestHarness.scanner(id,
        sourceRoot, temp);
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile(owner).orElseThrow();
    return WildcardBindingResolution.adjudicate(
        new WildcardBindingResolution.Site(
            scanner, file, owner, file.source(), false,
            inheritedHeaderScoped, null),
        simpleName, registryCanonicals(simpleName));
  }

  /**
   * The seam with planted application classes (the round-7 R7-4
   * fold, the Q10d seamBinary pattern): the qualified-superclass
   * arm's classfile is PRESENT, so the binary probe runs and
   * abstains present-but-unenumerable — the description the cell
   * always carried.
   */
  private WildcardBindingResolution.Adjudication seamBinary(String id,
      Path sourceRoot, Path applicationClasses, String owner,
      boolean inheritedHeaderScoped, String simpleName) {
    return seamBinaryConsult(id, sourceRoot, applicationClasses, owner,
        inheritedHeaderScoped, simpleName).adjudication();
  }

  /**
   * The seamBinary consult with its scanner and file exposed (the
   * round-18 R18-4 fold, thread 5021041802): the resolver-seam
   * assertion needs the same scanner the adjudication used — the
   * present-but-unenumerable ABSTAIN is distinguishable from the
   * absent-classfile noneOf only at the fullUniverseTypeFile
   * seam, not through the verdict (both map to UNPROVABLE).
   */
  private record SeamBinaryConsult(
      WildcardBindingResolution.Adjudication adjudication,
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file) {}

  private SeamBinaryConsult seamBinaryConsult(String id,
      Path sourceRoot, Path applicationClasses, String owner,
      boolean inheritedHeaderScoped, String simpleName) {
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id(id + "-seam")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("wildcard-319-seam")
        .javaRelease(21)
        .repositoryRoot(temp)
        .applicationClasses(applicationClasses)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot,
            AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-rest-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"));
    SourceMetadataScanner scanner =
        new SourceMetadataScanner(builder.build());
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile(owner).orElseThrow();
    return new SeamBinaryConsult(
        WildcardBindingResolution.adjudicate(
            new WildcardBindingResolution.Site(
                scanner, file, owner, file.source(), false,
                inheritedHeaderScoped, null),
            simpleName, registryCanonicals(simpleName)),
        scanner, file);
  }

  /** The registry canonical set for one simple name's method-value row. */
  private static Set<String> registryCanonicals(String simpleName) {
    return AnnotationSurfaceRegistry.canonicalSet(
        AnnotationSurfaceRegistry.row(
            AnnotationSurfaceRegistry.Kind.ROUTE_METHOD_VALUE, simpleName));
  }

  private static String routeDiagnostics(SemanticCallFacts facts,
      String callee) {
    return routes(facts, callee).stream()
        .flatMap(item -> item.evidence().stream())
        .filter(evidence ->
            evidence.attributes().containsKey("javacRouteAbstentionDiagnostics"))
        .map(evidence ->
            evidence.attributes().get("javacRouteAbstentionDiagnostics"))
        .findFirst().orElse("");
  }

  // ------------------------------------------------------------------
  // Cells 12-14: the FLPATH-5124 fix and the JDK-4901280 keying.
  // ------------------------------------------------------------------

  /**
   * Cell 12 — THE FLPATH-5124 fix (the T-1 receipt's verdict-level
   * over-broadness): a superclass-declared member namesake shadows —
   * SEAM PROVEN_CANONICAL on main, SHADOWED under T-4; the route
   * value is declined under both (main via the #336 loop-drop).
   */
  @Test
  void inheritedMemberNamesakeShadowsAtTheSeam() throws IOException {
    Path root = root("inherited-shadow");
    write(root, "demo/Base.java",
        "package demo;\n"
            + "public class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java", usageWithImport(STANDARD_USAGE_BODY));
    WildcardBindingResolution.Adjudication adjudication =
        seam("inherited-shadow", root, "demo.Usage", false, "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        adjudication.verdict(),
        "the inherited member namesake shadows the single-type import"
            + " at a body occurrence (P-4901280: javac binds"
            + " other.Base$Path) — the seam's PROVEN was the"
            + " FLPATH-5124 verdict-level exposure");
    SemanticCallFacts facts = scan("inherited-shadow", root);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    Assertions.assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the definite shadow declines the value, NO marker (the #336"
            + " loop-drop agrees with the seam under T-4)");
    Assertions.assertEquals("", routeDiagnostics(facts, CALLEE),
        "a definite shadow mints no evidence");
  }

  /**
   * Cell 13 — JDK-4901280: the CLASS-HEADER occurrence skips the
   * owner's OWN inherited members (javac binds the import at the
   * header). The header half is the GREEN GUARD; the body control
   * (13b) is the RED arm.
   */
  @Test
  void headerOccurrenceSkipsOwnInheritedMembers() throws IOException {
    Path root = root("header-scope");
    write(root, "demo/Base.java",
        "package demo;\n"
            + "public class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@Path(\"/api\") public class Usage extends Base {\n"
            + "}\n");
    // The HEADER half (GREEN GUARD): the class value is trusted —
    // the seam PROVENs (level 0 skipped; javac binds the import).
    WildcardBindingResolution.Adjudication header =
        seam("header-scope", root, "demo.Usage", true, "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        header.verdict(),
        "the owner's own inherited members are NOT in scope at its"
            + " own class header (JDK-4901280, the P-4901280 javap"
            + " receipt): the arm's PROVEN stands");

    // The BODY control (13b — RED at the seam): the same fixture
    // with a body occurrence.
    Path bodyRoot = root("header-scope-body");
    write(bodyRoot, "demo/Base.java",
        "package demo;\n"
            + "public class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(bodyRoot, "demo/Usage.java", usageWithImport(STANDARD_USAGE_BODY));
    WildcardBindingResolution.Adjudication body =
        seam("header-scope-body", bodyRoot, "demo.Usage", false, "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        body.verdict(),
        "the body occurrence sees the owner's own inherited members"
            + " (the …IncludingSelf shape): the member shadows");
  }

  /**
   * Cell 14 (CR-…108): the nested owner sees the ENCLOSING level's
   * inherited members — a member on Outer's superclass is in scope
   * inside Inner's body.
   */
  @Test
  void nestedOwnerSeesEnclosingLevelInheritedMembers() throws IOException {
    Path root = root("nested-owner");
    write(root, "demo/Base.java",
        "package demo;\n"
            + "public class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Outer.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "public class Outer extends Base {\n"
            + "  public class Inner {\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n");
    WildcardBindingResolution.Adjudication adjudication =
        seam("nested-owner", root, "demo.Outer$Inner", false, "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        adjudication.verdict(),
        "the enclosing level Outer's inherited member is in scope at"
            + " the nested Inner body (CR-…108): Base.Path shadows");
  }

  // ------------------------------------------------------------------
  // Cells 15-18: the unenumerable family.
  // ------------------------------------------------------------------

  /**
   * Cell 15 — THE multi-level residual cell: a superclass with its
   * OWN extends clause keeps level-two-plus UNENUMERABLE ⇒ the
   * abstention (marker) — RED on main (the arm's PROVEN trusts).
   */
  @Test
  void unenumerableSuperclassAbstains() throws IOException {
    Path root = root("unenumerable");
    write(root, "demo/Grand.java", "package demo;\npublic class Grand {\n}\n");
    write(root, "demo/Base.java",
        "package demo;\npublic class Base extends Grand {\n}\n");
    write(root, "demo/Usage.java", usageWithImport(STANDARD_USAGE_BODY));
    // The SEAM is the discriminating channel: the route-level value
    // is dominated by the javac mirror lane on compilable fixtures
    // (javac itself enumerates the hierarchy and binds the import —
    // the registered parent-#264 residual, PLAN-319 §6).
    WildcardBindingResolution.Adjudication abstention =
        seam("unenumerable", root, "demo.Usage", false, "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        abstention.verdict(),
        "the superclass's own extends clause keeps level-two-plus"
            + " unenumerable: the walk abstains, the arm's PROVEN"
            + " degrades");

    // The CONTROL half: Base with NO further clauses ⇒ clear ⇒
    // trusted (RED on the differential: a missing clear would mark).
    Path clearRoot = root("unenumerable-clear");
    write(clearRoot, "demo/Base.java",
        "package demo;\npublic class Base {\n}\n");
    write(clearRoot, "demo/Usage.java",
        usageWithImport(STANDARD_USAGE_BODY));
    WildcardBindingResolution.Adjudication clear =
        seam("unenumerable-clear", clearRoot, "demo.Usage", false, "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        clear.verdict(),
        "an enumerable level-one set is clear: the arm's PROVEN"
            + " stands (implicit Object declares no nested types)");
  }

  /**
   * Cell 16: an implements clause on the LEVEL keeps the inherited
   * set unenumerable (the AGENTS superinterface residual) ⇒ the
   * marker; the control without the implements ⇒ trusted.
   */
  @Test
  void implementsClauseOnTheLevelIsUnenumerable() throws IOException {
    Path root = root("implements-clause");
    write(root, "demo/Base.java",
        "package demo;\npublic class Base {\n}\n");
    write(root, "demo/Flag.java",
        "package demo;\npublic interface Flag {\n}\n");
    write(root, "demo/Usage.java",
        usageWithImport("Usage extends Base implements Flag"));
    WildcardBindingResolution.Adjudication abstention =
        seam("implements-clause", root, "demo.Usage", false, "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        abstention.verdict(),
        "the implements clause keeps the level's inherited set"
            + " unenumerable: the walk abstains");

    Path clearRoot = root("implements-clear");
    write(clearRoot, "demo/Base.java",
        "package demo;\npublic class Base {\n}\n");
    write(clearRoot, "demo/Usage.java",
        usageWithImport(STANDARD_USAGE_BODY));
    WildcardBindingResolution.Adjudication clear =
        seam("implements-clear", clearRoot, "demo.Usage", false, "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        clear.verdict(),
        "without the implements clause the level is clear: the"
            + " arm's PROVEN stands");
  }

  /**
   * Cell 17 (R7-12/P12 — the javap receipt): a DECLARED direct
   * member of the name on the superclass RESOLVES the name (JLS 8.5
   * hiding cuts the inheritance chain) even when PRIVATE ⇒ NO hit,
   * NO abstention — the arm's PROVEN STANDS (javac binds the
   * canonical through the import). The DIFFERENTIAL against cell 15
   * is the pin: a missing-hiding implementation abstains and fails;
   * a wrong-SHADOWED implementation declines and fails.
   */
  @Test
  void declaredDirectMemberResolvesTheNamePastTheDeeperHierarchy()
      throws IOException {
    Path root = root("hiding");
    write(root, "demo/Grand.java", "package demo;\npublic class Grand {\n}\n");
    write(root, "demo/Base.java",
        "package demo;\n"
            + "public class Base extends Grand {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java", usageWithImport(STANDARD_USAGE_BODY));
    SemanticCallFacts facts = scan("hiding", root);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    // The SEAM assertion (the CodeRabbit round on #343): the route
    // observable cannot discriminate a wrong UNPROVABLE here (the
    // mirror lane supplies the value on the compilable fixture — the
    // §6 mirror-dominance registration).
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("hiding", root, "demo.Usage", false, "Path").verdict(),
        "the declared direct member (private) resolves the name at the seam:"
            + " PROVEN_CANONICAL, not UNPROVABLE");
    Assertions.assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the declared direct member (private) resolves the name:"
            + " no hit, no deeper-hierarchy abstention — the arm's"
            + " PROVEN trusts the canonical (the P12 javap receipt)");
  }

  /**
   * Cell 18 (the round-4 fixture): a SIMPLE unresolvable superclass
   * (binary-only — the tier's most common real shape) ⇒ noneOf ⇒
   * UNPROVABLE, marker (RED on main: the arm's PROVEN trusts; a
   * wrong noneOf⇒CLEAR implementation mints the false DEFINITE).
   * SECOND half, labeled: the QUALIFIED shape abstains through
   * the binary-only superclass (the classfile is
   * present-but-unenumerable since T-6, #321 — the head
   * resolves the declared miss, the binary probe abstains;
   * independently pinned by cell 19's permits.Base arm).
   */
  @Test
  void simpleUnresolvableSuperclassAbstains() throws IOException {
    Path root = root("binary-superclass");
    write(root, "demo/Usage.java",
        usageWithImport("Usage extends RuntimeException"));
    WildcardBindingResolution.Adjudication abstention =
        seam("binary-superclass", root, "demo.Usage", false, "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        abstention.verdict(),
        "a binary-only superclass's members are unenumerable: the"
            + " noneOf arm abstains, never a fabricated clear");

    Path qualifiedRoot = root("qualified-superclass");
    // The round-7 R7-4 fold (thread 5001444541): the classfile is
    // PLANTED — the superclass is present-but-unenumerable (the
    // description this cell always carried), the binary probe
    // runs and abstains; the absent-classfile shape was a
    // different (also-UNPROVABLE) arm the description never
    // claimed.
    Path qualifiedClasses =
        temp.resolve("qualified-superclass/classes");
    Files.createDirectories(qualifiedClasses.resolve("some/binary"));
    Files.writeString(
        qualifiedClasses.resolve("some/binary/Only.class"), "stub");
    write(qualifiedRoot, "demo/Usage.java",
        usageWithImport("Usage extends some.binary.Only"));
    // The round-18 R18-4 fold (thread 5021041802): the resolver-seam
    // assertion distinguishes the PRESENT-but-unenumerable abstain
    // from the absent-classfile noneOf — both map to UNPROVABLE
    // through the verdict, so the verdict alone cannot detect
    // binary-probe removal.
    SeamBinaryConsult consult = seamBinaryConsult("qualified-superclass",
        qualifiedRoot, qualifiedClasses, "demo.Usage", false, "Path");
    WildcardBindingUniverse.TypeResolution presentResolution =
        WildcardBindingUniverse.fullUniverseTypeFile(
            consult.scanner(), consult.file(), "demo.Usage",
            "some.binary.Only");
    Assertions.assertTrue(presentResolution.abstain(),
        "a PRESENT binary classfile abstains"
            + " present-but-unenumerable at the resolver seam");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        consult.adjudication().verdict(),
        "the QUALIFIED extends spelling resolves through the T-6 head"
            + " qualification (#321) and abstains on the BINARY-ONLY"
            + " superclass — present-but-unenumerable");

    // The no-classfile control: noneOf on the healthy universe.
    Path absentRoot = root("qualified-superclass-absent");
    write(absentRoot, "demo/Usage.java",
        usageWithImport("Usage extends some.binary.Only"));
    SeamBinaryConsult absentConsult = seamBinaryConsult(
        "qualified-superclass-absent", absentRoot,
        temp.resolve("qualified-superclass-absent/absent-classes"),
        "demo.Usage", false, "Path");
    WildcardBindingUniverse.TypeResolution absentResolution =
        WildcardBindingUniverse.fullUniverseTypeFile(
            absentConsult.scanner(), absentConsult.file(), "demo.Usage",
            "some.binary.Only");
    Assertions.assertFalse(absentResolution.abstain(),
        "an absent classfile on a healthy universe answers noneOf —"
            + " the control distinguishing the abstain arm");
    Assertions.assertNull(absentResolution.resolved(),
        "the absent-classfile noneOf carries no resolved type");
    // The round-11 R11-4 fold: the route-existence guard — this is
    // a seam cell; the route observable asserts only when scanned.
    Assertions.assertFalse(
        routes(scan("qualified-superclass", qualifiedRoot), "demo.Usage#h")
            .isEmpty(),
        "the route exists when the harness scans the site — the"
            + " verdict-level assertions above are the load-bearing"
            + " pins either way");
  }

  /**
   * Cell r20-c (PROBE, the synthesis item F4 — the carve-out's
   * healthy-universe gate): a GENUINE same-file qualified cycle
   * (occurrence p.Outer$A; B extends p.Outer.A) whose scoped
   * consult ABSTAINS through a duplicate head (a second Outer in
   * the same package) while the project's own compiled output
   * (p/Outer$A.class, planted) sits readable on the application
   * classes — the binary-FOUND carve-out treats the abstention as
   * a genuine miss and can carve out a REAL cycle. Expected:
   * UNPROVABLE (the cyclic reject); the probe observes whether the
   * carve-out escapes it.
   */
  @Test
  void duplicateHeadBinaryCarveOutKeepsGenuineCycle() throws IOException {
    Path root = root("cyclic-duplicate-binary-carveout");
    write(root, "p/Cycle.java",
        "package p;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "class Outer {\n"
            + "  static class A extends B {\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n"
            + "class B extends p.Outer.A {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "p/Other.java",
        "package p;\n"
            + "class Outer {\n"
            + "}\n");
    Path classes = temp.resolve("cyclic-duplicate-binary-carveout/classes");
    Files.createDirectories(classes.resolve("p"));
    Files.writeString(classes.resolve("p/Outer$A.class"), "stub");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seamBinary("cyclic-duplicate-binary-carveout", root, classes,
            "p.Outer$A", false, "Path").verdict(),
        "a duplicate-head abstain beside the project's own readable"
            + " compiled output must not carve out a GENUINE"
            + " same-file cycle — the primary bug class");
  }

  /**
   * Cell r20-a (RED, thread 5025386917 - the binary-FOUND back edge):
   * a same-file `B extends some.lib.Real` with the classfile
   * PLANTED in the application classes — the scoped consult's
   * source miss followed by the binary probe's FOUND abstains, and
   * the abstention is treated as a CYCLE: the inherited member
   * degrades UNPROVABLE. A present binary that follows a source
   * miss in a healthy universe is provably NOT the occurrence (a
   * walked source) — not a cycle; the verdict keeps its SHADOWED.
   * The sibling control (classpathQualifiedBackEdgeStaysNotCyclic)
   * covers only the ABSENT-classfile noneOf arm.
   */
  @Test
  void plantedBinaryBackEdgeIsNotCyclic() throws IOException {
    Path root = root("cyclic-binary-found-back-edge");
    write(root, "p/Cycle.java",
        "package p;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "public class A extends p.B {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "class B extends some.lib.Real {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Path classes = temp.resolve("cyclic-binary-found-back-edge/classes");
    Files.createDirectories(classes.resolve("some/lib"));
    Files.writeString(classes.resolve("some/lib/Real.class"), "stub");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seamBinary("cyclic-binary-found-back-edge", root, classes,
            "p.A", false, "Path").verdict(),
        "a FOUND binary back edge after a source miss is not the"
            + " occurrence — not a cycle; the inherited member keeps"
            + " its SHADOWED (only UNREADABLE/unestablishable states"
            + " retain)");
  }

  /**
   * Cell r23-t4 (RED, thread 5025386917 reply 5028685617 — the
   * UNRELATED scoped abstention): the r20-a shape plus a type
   * parameter named the qualified head — `class B<some> extends
   * some.lib.Real` (javac receipts r23t4-1/2: "cannot select from a
   * type variable" on the qualified form, "unexpected type" on the
   * simple form — the site is ERROR-TYPED, the same CR-2 discipline
   * the tp guard at the scoped consult receipts). The planted
   * some/lib/Real.class satisfies the binary-FOUND probe, but the
   * scoped abstention here is NOT a source miss — it traces to the
   * tp guard — so the carve-out must NOT flip it: the abstention
   * stands, the hierarchy is unestablishable, and the inherited
   * member degrades UNPROVABLE.
   */
  @Test
  void typeParameterHeadBinaryCarveOutKeepsAbstention() throws IOException {
    Path root = root("cyclic-binary-found-tp-head");
    write(root, "p/Cycle.java",
        "package p;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "public class A extends p.B {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "class B<some> extends some.lib.Real {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Path classes = temp.resolve("cyclic-binary-found-tp-head/classes");
    Files.createDirectories(classes.resolve("some/lib"));
    Files.writeString(classes.resolve("some/lib/Real.class"), "stub");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seamBinary("cyclic-binary-found-tp-head", root, classes,
            "p.A", false, "Path").verdict(),
        "a binary-FOUND probe after a TYPE-PARAMETER scoped abstention"
            + " must not carve the abstention out — the site is"
            + " javac-error-typed (cannot select from a type variable)"
            + " and the hierarchy stays unestablishable");
  }

  // ------------------------------------------------------------------
  // Cell 19: the positional permits boundary family.
  // ------------------------------------------------------------------

  /**
   * Cell 19 — the permits-boundary family, every boundary shape
   * asserted by run: the package form, the single identifier, the
   * annotation-argument keyword, the angle-poisoning attempt, the
   * double-occurrence header, the EMPTY slice (level rung and the
   * lexical consult), and the exact-boundary positions.
   */
  @Test
  void permitsAndKeywordBoundaryFamily() throws IOException {
    // (a) `extends permits.Base` — the package form: the slice
    // yields the QUALIFIED spelling ⇒ the (i) abstain ⇒ marker,
    // never a fabricated clear on a false-empty slice.
    Path packageRoot = root("permits-package");
    write(packageRoot, "demo/Usage.java",
        usageWithImport("Usage extends permits.Base"));
    WildcardBindingResolution.Adjudication packageForm =
        seam("permits-package", packageRoot, "demo.Usage", false, "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        packageForm.verdict(),
        "permits.Base is a PACKAGE reference (P17: package permits"
            + " compiles): the slice yields the qualified spelling —"
            + " abstain, never a fabricated 'no hierarchy' clear");

    // (b) the REAL permits clause ends the slice (R13): the
    // superclass resolves normally — the boundary is positional,
    // never lexical. The sealed hierarchy is LEGAL Java (the
    // CodeRabbit round 2: `permits` requires a sealed declarator and
    // a permitted subtype; `sealed` precedes `class`, so this arm
    // inlines the full source).
    Path keywordEndRoot = root("permits-keyword-end");
    write(keywordEndRoot, "demo/Base.java",
        "package demo;\npublic class Base {\n}\n");
    write(keywordEndRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public sealed class Usage extends Base"
            + " permits Usage.Child {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "  static final class Child extends Usage { }\n"
            + "}\n");
    WildcardBindingResolution.Adjudication keywordEnd =
        seam("permits-keyword-end", keywordEndRoot, "demo.Usage",
            false, "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        keywordEnd.verdict(),
        "the real permits clause ends the slice and the superclass"
            + " resolves normally (the boundary is positional, never"
            + " lexical)");

    // (c) the double-occurrence header (R11-5): the FIRST permits
    // is the package form, the SECOND the real clause.
    Path doubleRoot = root("permits-double");
    write(doubleRoot, "demo/Base.java",
        "package demo;\npublic class Base {\n}\n");
    write(doubleRoot, "demo/Usage.java",
        usageWithImport(
            "Usage extends permits.Base permits Usage.Child"));
    WildcardBindingResolution.Adjudication doubled =
        seam("permits-double", doubleRoot, "demo.Usage", false, "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        doubled.verdict(),
        "every top-level permits occurrence is tested positionally:"
            + " the second (the real clause) ends the slice — the"
            + " qualified permits.Base spelling abstains");

    // (c2) the DISCRIMINATING arm (the CodeRabbit round on #343): a
    // reader that cuts at the FIRST permits occurrence (the package
    // form) yields the resolvable slice `Base` ⇒ PROVEN and fails;
    // the correct reader skips the package form (followed by `.`)
    // and cuts at the real clause ⇒ the multi-name slice
    // `Base permits.Base` ⇒ UNPROVABLE.
    Path doubleDiscriminatingRoot = root("permits-double-discriminating");
    write(doubleDiscriminatingRoot, "demo/Base.java",
        "package demo;\npublic class Base {\n}\n");
    write(doubleDiscriminatingRoot, "demo/Usage.java",
        usageWithImport(
            "Usage extends Base permits.Base permits Usage.Child"));
    WildcardBindingResolution.Adjudication doubleDiscriminating =
        seam("permits-double-discriminating", doubleDiscriminatingRoot,
            "demo.Usage", false, "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        doubleDiscriminating.verdict(),
        "the package-form permits (followed by `.`) is skipped and the"
            + " real clause ends the slice: the multi-name slice"
            + " abstains — a first-cut reader would resolve Base and"
            + " PROVEN (failing this cell)");

    // (d) the annotation-argument keyword (the round-9 shape) never
    // ends the slice; `@Mark(permits = 1 < 2)` IN THE CLASS HEADER
    // never poisons the angle depth (R13 — the paren-shielded
    // extends/permits lookups; the fresh-eyes round's re-site: the
    // annotation on the METHOD never reached the header readers).
    Path annotatedRoot = root("permits-annotated");
    write(annotatedRoot, "demo/Base.java",
        "package demo;\npublic class Base {\n}\n");
    write(annotatedRoot, "demo/Mark.java",
        "package demo;\n"
            + "@interface Mark { boolean permits() default true;"
            + " boolean value() default true; }\n");
    write(annotatedRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@Mark(permits = 1 < 2) @jakarta.ws.rs.Path(\"/api\")"
            + " public class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
            + " { return r; }\n"
            + "}\n");
    WildcardBindingResolution.Adjudication annotated =
        seam("permits-annotated", annotatedRoot, "demo.Usage",
            false, "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        annotated.verdict(),
        "an annotation-argument `permits` (paren-shielded) never ends"
            + " the slice; `1 < 2` never poisons the angle depth —"
            + " the member-free Base clears");

    // (e) the EMPTY-SLICE shape at the level rung (R10-8): the
    // slice between the keywords yields NO name ⇒ UNPARSEABLE ⇒
    // marker, never a fabricated clear.
    Path emptyRoot = root("permits-empty");
    write(emptyRoot, "demo/Flag.java",
        "package demo;\npublic interface Flag {\n}\n");
    write(emptyRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public class Usage extends implements Flag {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    WildcardBindingResolution.Adjudication empty =
        seam("permits-empty", emptyRoot, "demo.Usage", false, "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        empty.verdict(),
        "an extends clause that slices to no name is UNPARSEABLE"
            + " (R10-8): never a fabricated 'no hierarchy' clear");
  }

  /**
   * Cell 19f-19i — the fresh-eyes round's boundary arms: the
   * type-parameter bound annotation with a relational expression
   * (the paren-shielded extends lookup), the malformed
   * implements-before-extends order (never a negative-width
   * substring), the sealed/non-sealed modifier through the reader,
   * and the bare trailing `permits` (an identifier, never the
   * clause).
   */
  @Test
  void boundAnnotationAndMalformedOrderBoundaries() throws IOException {
    // (f) `class Usage<@Mark(value = 1 < 2) T> extends Base` — the
    // legal bound annotation's `<` must not poison the extends
    // lookup: the walk still finds Base and its member SHADOWS (an
    // unshielded implementation misses the extends ⇒ a fabricated
    // clear ⇒ the arm PROVENs — the false-DEFINITE direction).
    Path boundRoot = root("bound-annotation");
    write(boundRoot, "demo/Base.java",
        "package demo;\n"
            + "public class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(boundRoot, "demo/Mark.java",
        "package demo;\n"
            + "@java.lang.annotation.Target("
            + "java.lang.annotation.ElementType.TYPE_PARAMETER)"
            + " @interface Mark { boolean value() default true; }\n");
    write(boundRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public class Usage<@Mark(value = 1 < 2) T> extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    WildcardBindingResolution.Adjudication bound =
        seam("bound-annotation", boundRoot, "demo.Usage", false, "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        bound.verdict(),
        "the bound annotation's `1 < 2` never poisons the extends"
            + " lookup (the paren-shielded tracker): Base's member"
            + " shadows");

    // (g) `implements` BEFORE `extends` — the malformed order
    // abstains, never a negative-width substring crash.
    Path orderRoot = root("malformed-order");
    write(orderRoot, "demo/Base.java",
        "package demo;\npublic class Base {\n}\n");
    write(orderRoot, "demo/Flag.java",
        "package demo;\npublic interface Flag {\n}\n");
    write(orderRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public class Usage implements Flag extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    WildcardBindingResolution.Adjudication ordered =
        seam("malformed-order", orderRoot, "demo.Usage", false, "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        ordered.verdict(),
        "the implements-before-extends order is UNPARSEABLE: the"
            + " walk abstains (never a crash, never a fabricated"
            + " clear)");

    // (h) a `non-sealed` modifier never derails the extends reader
    // (the CodeRabbit round on #343's fix: the fixture is now LEGAL
    // Java — `non-sealed` requires a sealed supertype — and the
    // member-bearing Base makes the cell discriminate a
    // modifier-blinded reader that drops the extends clause).
    Path sealedRoot = root("non-sealed-header");
    write(sealedRoot, "demo/Base.java",
        "package demo;\n"
            + "public sealed class Base permits Usage {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(sealedRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public non-sealed class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    WildcardBindingResolution.Adjudication sealedHeader =
        seam("non-sealed-header", sealedRoot, "demo.Usage", false, "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        sealedHeader.verdict(),
        "the non-sealed modifier never derails the extends reader:"
            + " the inherited Path shadows");

    // (i) the bare trailing `permits` — a legal IDENTIFIER used as
    // the superclass spelling, never the clause keyword: the slice
    // yields the unresolvable simple name ⇒ noneOf ⇒ abstain.
    Path trailingRoot = root("trailing-permits");
    write(trailingRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public class Usage extends permits {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    WildcardBindingResolution.Adjudication trailing =
        seam("trailing-permits", trailingRoot, "demo.Usage",
            false, "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        trailing.verdict(),
        "the trailing bare `permits` is one identifier (R13): the"
            + " slice yields the unresolvable spelling ⇒ the"
            + " binary-only superclass abstains");
  }

  // ------------------------------------------------------------------
  // Cells 20-21: the lexical enclosing-chain rung (P4/P6/P8/P11b).
  // ------------------------------------------------------------------

  /**
   * Cell 20 (P4/P11b): the lexical ENCLOSING member resolves the
   * superclass over the same-package decoy — the resolved
   * declaration identity flows through, never a re-resolution of
   * the raw spelling. The P6 control: the level's own body members
   * never resolve its own extends.
   */
  @Test
  void lexicalEnclosingMemberResolvesTheSuperclassOverTheDecoy()
      throws IOException {
    Path root = root("lexical-decoy");
    // The empty same-package TOP-LEVEL decoy — javac never
    // consults it (P4's javap receipt).
    write(root, "demo/Base.java", "package demo;\npublic class Base {\n}\n");
    write(root, "demo/Outer.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "public class Outer {\n"
            + "  public static class Base {\n"
            + "    public @interface Path { String value() default \"\"; }\n"
            + "  }\n"
            + "  public static class Usage extends Base {\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n");
    WildcardBindingResolution.Adjudication adjudication =
        seam("lexical-decoy", root, "demo.Outer$Usage", false, "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        adjudication.verdict(),
        "the lexical member Outer.Base resolves the extends over the"
            + " same-package decoy (P4): its member shadows — a"
            + " decoy-binding implementation walks the empty decoy"
            + " and clears");

    // The duplicate-member arm (the deliberate fail-closed
    // divergence from the reference — pinned): two member types
    // named Base in Outer (illegal Java; the harness scans
    // textually past it) ⇒ the lexical rung ABSTAINS.
    Path duplicateRoot = root("lexical-duplicate");
    write(duplicateRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "public class Outer {\n"
            + "  public static class Base {\n"
            + "    public @interface Path { String value() default \"\"; }\n"
            + "  }\n"
            + "  public static class Base {\n"
            + "    public @interface Path { String value() default \"\"; }\n"
            + "  }\n"
            + "  public static class Usage extends Base {\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n");
    WildcardBindingResolution.Adjudication duplicate =
        seam("lexical-duplicate", duplicateRoot, "demo.Outer$Usage",
            false, "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        duplicate.verdict(),
        "duplicate member declarations make the lexical scope"
            + " unestablishable: the rung abstains (the deliberate"
            + " fail-closed divergence from the reference)");

    // The P6 control: the level's OWN body members never resolve
    // its own extends clause (javac errors on the cyclic shape —
    // the P6 receipt); the shape abstains, never a decoy fallback.
    Path ownRoot = root("lexical-own-body");
    write(ownRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "public class Usage extends Base {\n"
            + "  public static class Base {\n"
            + "    public @interface Path { String value() default \"\"; }\n"
            + "  }\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    WildcardBindingResolution.Adjudication own =
        seam("lexical-own-body", ownRoot, "demo.Usage", false, "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        own.verdict(),
        "the level's own body members are NOT in scope at its own"
            + " extends clause (P6): the cyclic shape abstains");
  }

  /**
   * Cell 21 (P8/P11b): the enclosing level's INHERITED member
   * resolves the nested extends clause — `Outer extends Parent`
   * with the member on `Parent.Base`, `Usage extends Base` nested
   * in Outer, the same-package decoy present: the lexical inherited
   * hit shadows.
   */
  @Test
  void enclosingInheritedMemberResolvesAtNestedExtends() throws IOException {
    Path root = root("lexical-inherited");
    write(root, "demo/Base.java", "package demo;\npublic class Base {\n}\n");
    write(root, "demo/Parent.java",
        "package demo;\n"
            + "public class Parent {\n"
            + "  public static class Base {\n"
            + "    public @interface Path { String value() default \"\"; }\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Outer.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "public class Outer extends Parent {\n"
            + "  public static class Usage extends Base {\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n");
    WildcardBindingResolution.Adjudication adjudication =
        seam("lexical-inherited", root, "demo.Outer$Usage", false, "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        adjudication.verdict(),
        "the enclosing level's inherited member Parent.Base resolves"
            + " the nested extends over the decoy (P8/P11b): the"
            + " member shadows");
  }

  // ------------------------------------------------------------------
  // Cells 22-24: the interim abstention, the poison wrapper, the
  // count discipline.
  // ------------------------------------------------------------------

  /**
   * Cell 22 (R10-9 — RETIRED at T-5, #320; the P-k5 acceptance
   * cell): the single-static TYPE import of the extends name
   * resolves the member over the same-package decoy — the walk
   * reaches the rung-4 member hit. RED on main (the interim
   * abstains).
   */
  @Test
  void staticTypeImportResolvesTheExtendsNameOverTheDecoy()
      throws IOException {
    Path root = root("static-import-decoy");
    write(root, "other/Holder.java",
        "package other;\n"
            + "public class Holder {\n"
            + "  public static class Base {\n"
            + "    public @interface Path { String value() default \"\"; }\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Base.java", "package demo;\npublic class Base {\n}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import static other.Holder.Base;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    WildcardBindingResolution.Adjudication hit =
        seam("static-import-decoy", root, "demo.Usage", false, "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        hit.verdict(),
        "the single-static TYPE import of the extends name ranks"
            + " with a single-type import (JLS 6.4.1, P-k5: the"
            + " extends binds other.Holder$Base over the same-package"
            + " decoy): rung 4 reaches the member hit — the R10-9"
            + " interim retired");

    // The CONTROL half: without the static import the same-package
    // Base resolves normally ⇒ clear ⇒ trusted.
    Path controlRoot = root("static-import-control");
    write(controlRoot, "demo/Base.java",
        "package demo;\npublic class Base {\n}\n");
    write(controlRoot, "demo/Usage.java",
        usageWithImport(STANDARD_USAGE_BODY));
    WildcardBindingResolution.Adjudication control =
        seam("static-import-control", controlRoot, "demo.Usage",
            false, "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        control.verdict(),
        "without the static import the resolution proceeds: the"
            + " member-free Base clears");
  }

  /**
   * Cell 23 (GUARD — the CodeRabbit round 2 rework): the entry-gate
   * poison wrapper degrades a rung-4 definite SHADOWED. A
   * WELL-FORMED single-static import of the ANNOTATION name
   * (`import static other.Holder.Path;` — the T-5 kind gate resolves
   * the import TYPE; the site's canonical single-type import makes
   * the pair the P-k2a compile error) poisons only the `Path`
   * query; the extends `Base` lookup stays open, rung 4 reaches
   * the member hit, and the wrapper degrades the definite. The
   * round-1 malformed shape
   * (`import static Path;`) fired the name-INDEPENDENT malformed
   * reason for `Base` too — the cell passed on the abstention and
   * never reached the wrapper (the bot's finding). The companion
   * control without the import asserts the un-degraded SHADOWED.
   */
  @Test
  void poisonWrapperFlipsARungFourShadowed() throws IOException {
    Path root = root("poison-wrapper");
    write(root, "demo/Base.java",
        "package demo;\n"
            + "public class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "other/Holder.java",
        "package other;\n"
            + "public class Holder {\n"
            + "  public static class Path { }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import static other.Holder.Path;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    WildcardBindingResolution.Adjudication adjudication =
        seam("poison-wrapper", root, "demo.Usage", false, "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "the static-type × single-type conflict (P-k2a) poisons every"
            + " definite exit: the rung-4 SHADOWED degrades to"
            + " UNPROVABLE through the wrapper");
    Assertions.assertTrue(adjudication.reasons().contains(
            "duplicate_single_type_import:Path"),
        "the conflict reason rides the marker (the T-5 kind"
            + " resolution retired the kind-unresolved vocabulary for"
            + " this shape); got " + adjudication.reasons());

    // The companion control: without the static import the rung-4
    // definite SHADOWED flows through the (empty) wrapper untouched.
    Path controlRoot = root("poison-wrapper-control");
    write(controlRoot, "demo/Base.java",
        "package demo;\n"
            + "public class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(controlRoot, "demo/Usage.java",
        usageWithImport(STANDARD_USAGE_BODY));
    WildcardBindingResolution.Adjudication control =
        seam("poison-wrapper-control", controlRoot, "demo.Usage",
            false, "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        control.verdict(),
        "without the static import the rung-4 member hit is a"
            + " definite SHADOWED — the wrapper has nothing to"
            + " degrade");
  }

  /**
   * Cell 24 (R11-2 — RED): duplicate same-package namesake
   * declarations for the SUPERCLASS spelling ⇒ the resolution
   * abstains (count-first), never a first-match walk (main has no
   * extends-resolution: the arm PROVENs and the route trusts).
   */
  @Test
  void duplicateSamePackageNamesakesAbstainBeforeTheWalk()
      throws IOException {
    Path root = root("duplicate-superclass");
    write(root, "demo/Base.java", "package demo;\npublic class Base {\n}\n");
    write(root, "demo/Other.java",
        "package demo;\nclass Other {}\n"
            + "public class Base {\n}\n");
    write(root, "demo/Usage.java", usageWithImport(STANDARD_USAGE_BODY));
    WildcardBindingResolution.Adjudication adjudication =
        seam("duplicate-superclass", root, "demo.Usage", false, "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "duplicate same-package superclass declarations are"
            + " walk-order ambiguous: the count abstains BEFORE the"
            + " resolution, never a first-match walk");
  }

  // ------------------------------------------------------------------
  // Cells 25-27: the accessibility branches, the owner kinds, the
  // composed divergence.
  // ------------------------------------------------------------------

  /**
   * Cell 25 (the accessibility branch coverage): a PROTECTED
   * cross-package member HITS through the walk (a same-package-only
   * accessibility consult misses the hit and PROVENs — the
   * false-DEFINITE direction); the INTERFACE-enclosed member
   * without a modifier is implicitly public (JLS 9.5) and hits
   * cross-package likewise.
   */
  @Test
  void protectedCrossPackageMemberHitsThroughTheWalk() throws IOException {
    // The protected-hit arm: the superclass resolves through a
    // single-type import (a SIMPLE extends spelling), cross-package.
    Path protectedRoot = root("protected-member");
    write(protectedRoot, "other/Holder.java",
        "package other;\n"
            + "public class Holder {\n"
            + "  protected @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(protectedRoot, "demo/Usage.java",
        "package demo;\n"
            + "import other.Holder;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public class Usage extends Holder {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    WildcardBindingResolution.Adjudication protectedHit =
        seam("protected-member", protectedRoot, "demo.Usage",
            false, "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        protectedHit.verdict(),
        "a protected cross-package member is inherited into the"
            + " subclass (JLS 8.2): the walk HITS — a"
            + " same-package-only accessibility consult misses the"
            + " hit and PROVENs (the false-DEFINITE direction)");

    // The interface-enclosed implicit-public arm: a member type
    // immediately enclosed by an INTERFACE is implicitly public
    // (JLS 9.5) — inherited across packages without a modifier.
    Path interfaceRoot = root("interface-enclosed");
    write(interfaceRoot, "other/Face.java",
        "package other;\n"
            + "public interface Face {\n"
            + "  @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(interfaceRoot, "demo/Usage.java",
        "package demo;\n"
            + "import other.Face;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public interface Usage extends Face {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public default String h(String r) { return r; }\n"
            + "}\n");
    WildcardBindingResolution.Adjudication interfaceEnclosed =
        seam("interface-enclosed", interfaceRoot, "demo.Usage",
            false, "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        interfaceEnclosed.verdict(),
        "the interface-enclosed member is implicitly public (JLS"
            + " 9.5): the superinterface's member shadows the body"
            + " occurrence cross-package");
  }

  /**
   * Cell 26 (GREEN guards): the implicit-superclass owners — an
   * ENUM and a RECORD with no extends/implements are CLEAR (implicit
   * Enum/Record declare no nested types); an INTERFACE owner with a
   * member-free superinterface extends is clear likewise.
   */
  @Test
  void enumAndRecordOwnersAreClear() throws IOException {
    Path enumRoot = root("enum-owner");
    write(enumRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public enum Usage {\n"
            + "  CONSTANT;\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    WildcardBindingResolution.Adjudication enumOwner =
        seam("enum-owner", enumRoot, "demo.Usage", false, "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        enumOwner.verdict(),
        "an enum owner's implicit Enum superclass declares no nested"
            + " types: the level is clear, the arm's PROVEN stands");

    Path recordRoot = root("record-owner");
    write(recordRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public record Usage(String r) {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h() { return r; }\n"
            + "}\n");
    WildcardBindingResolution.Adjudication recordOwner =
        seam("record-owner", recordRoot, "demo.Usage", false, "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        recordOwner.verdict(),
        "a record owner's implicit Record superclass declares no"
            + " nested types: the level is clear");

    Path interfaceRoot = root("interface-owner");
    write(interfaceRoot, "other/Face.java",
        "package other;\npublic interface Face {\n}\n");
    write(interfaceRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public interface Usage extends other.Face {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public default String h(String r) { return r; }\n"
            + "}\n");
    WildcardBindingResolution.Adjudication interfaceOwner =
        seam("interface-owner", interfaceRoot, "demo.Usage", false, "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        interfaceOwner.verdict(),
        "a QUALIFIED superinterface spelling resolves through the"
            + " T-6 head qualification (#321): the package reading"
            + " binds the member-free other.Face and the level is"
            + " clear — the arm's PROVEN stands (the interim-pin"
            + " flip receipted in PLAN-321 §3's sanctioned"
            + " inventory; the simple-spelling twin below pins the"
            + " same clear)");
    Path faceRoot = root("interface-owner-clear");
    write(faceRoot, "demo/Face.java",
        "package demo;\npublic interface Face {\n}\n");
    write(faceRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public interface Usage extends Face {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public default String h(String r) { return r; }\n"
            + "}\n");
    WildcardBindingResolution.Adjudication interfaceClear =
        seam("interface-owner-clear", faceRoot, "demo.Usage",
            false, "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        interfaceClear.verdict(),
        "an interface owner with a member-free superinterface is"
            + " clear: the arm's PROVEN stands");

    // The CROSS-PACKAGE clear control (the plan's cell-26 arm, the
    // implementation-review round's finding 8): the superinterface
    // resolved through a single-type import — a SIMPLE extends
    // spelling — clears likewise.
    Path crossRoot = root("interface-owner-cross");
    write(crossRoot, "other/Face.java",
        "package other;\npublic interface Face {\n}\n");
    write(crossRoot, "demo/Usage.java",
        "package demo;\n"
            + "import other.Face;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public interface Usage extends Face {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public default String h(String r) { return r; }\n"
            + "}\n");
    WildcardBindingResolution.Adjudication interfaceCross =
        seam("interface-owner-cross", crossRoot, "demo.Usage",
            false, "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        interfaceCross.verdict(),
        "a member-free superinterface resolved through a"
            + " single-type import clears: the arm's PROVEN stands");
  }

  /**
   * Cell 27 (GREEN-GUARD divergence pin): the rung-4 collected
   * abstention does NOT block the later definite rungs — the
   * wildcard-only fixture (no single-type import: the arm never
   * answers, rung 5 runs) with an unenumerable superclass PLUS a
   * same-package BINARY shadow ⇒ unmarked SHADOWED on BOTH main
   * (rung 5, T-2) and T-4 (the definite rung-5 hit stands over the
   * collected flag); the reference's early-return form would flip
   * it to UNPROVABLE+marker.
   */
  @Test
  void rungFourAbstentionDoesNotBlockLaterDefinites() throws IOException {
    Path root = root("composed-flag");
    write(root, "demo/Grand.java", "package demo;\npublic class Grand {\n}\n");
    write(root, "demo/Base.java",
        "package demo;\npublic class Base extends Grand {\n}\n");
    write(root, "demo/Usage.java", usage(STANDARD_USAGE_BODY));
    Path classes = temp.resolve("composed-flag/classes/demo");
    Files.createDirectories(classes);
    Files.writeString(classes.resolve("Path.class"), "stub classfile");
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id("composed-flag")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("wildcard-319")
        .javaRelease(21)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve("composed-flag/classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", root,
            AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-rest-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"));
    // The SEAM-only form (the CodeRabbit round 2's R2-6
    // disposition): the fixture became compilable under the
    // header-only helpers, so the javac mirror would bind the
    // jakarta canonical and supply /api/items at the route — the
    // text-lane pin is the seam verdict (the §6 mirror-dominance
    // registration).
    SourceMetadataScanner seamScanner =
        new SourceMetadataScanner(builder.build());
    SourceMetadataScannerState.SourceFile seamFile =
        seamScanner.sourceFile("demo.Usage").orElseThrow();
    WildcardBindingResolution.Adjudication seamAdjudication =
        WildcardBindingResolution.adjudicate(
            new WildcardBindingResolution.Site(
                seamScanner, seamFile, "demo.Usage", seamFile.source(),
                false, false, null),
            "Path", registryCanonicals("Path"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seamAdjudication.verdict(),
        "the definite rung-5 binary shadow stands over the collected"
            + " rung-4 abstention: unmarked SHADOWED (the reference's"
            + " early-return form would mark)");
  }

  /**
   * Cell 27b (the CodeRabbit round on #343): a method-local class
   * renders the SAME dotted form as a real member of that name, but
   * has no canonical name (JLS 6.7) — no dotted import can ever name
   * it. Counting it would double-match a legal
   * {@code import other.Outer.Base;} into a spurious abstention,
   * never checking the real Base for the shadow. The fixture also
   * carries a member nested INSIDE the local class (the
   * chain-through-local branch) — it is skipped likewise.
   */
  @Test
  void localClassDottedFormDoesNotPoisonTheImportResolution()
      throws IOException {
    Path root = root("local-dotted-poison");
    write(root, "other/Outer.java",
        "package other;\n"
            + "public class Outer {\n"
            + "  public static class Base {\n"
            + "    public @interface Path { String value() default \"\"; }\n"
            + "  }\n"
            + "  public void m() {\n"
            + "    class Base { }\n"
            + "    class Holder { class Base { } }\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import other.Outer.Base;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    WildcardBindingResolution.Adjudication adjudication =
        seam("local-dotted-poison", root, "demo.Usage", false, "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        adjudication.verdict(),
        "the local-class twins (a method-local Base and a Base nested"
            + " inside a local class) are skipped by the dotted"
            + " resolution: the legal import finds exactly the REAL"
            + " member, whose Path shadows — never a spurious"
            + " duplicate abstention");
  }

  // ------------------------------------------------------------------
  // Cells 28-30: the local-class branch, the walkedSources
  // resolution, the owner-chain header arm.
  // ------------------------------------------------------------------

  /**
   * Cell 28 (the isLocalType branch — the reference's round-4
   * chain-flip cell): (a) a LOCAL-class level with an OUTER-level
   * inherited hit ⇒ the outer definite wins over the collected
   * abstention (unmarked SHADOWED — RED at the seam); (b) the
   * LOCAL-ONLY shape ⇒ the collected flag degrades the arm's
   * PROVEN ⇒ the marker (RED: main trusts).
   */
  @Test
  void localClassLevelInheritedHitAndLocalOnlyShapes() throws IOException {
    // (a) the outer definite wins.
    Path hitRoot = root("local-hit");
    write(hitRoot, "demo/Base.java",
        "package demo;\n"
            + "public class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(hitRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage"
            + " extends Base {\n"
            + "  public void outer() {\n"
            + "    class Local {\n"
            + "      @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    // The local class renders the $1 ORDINAL in its owner string
    // (demo.Usage$1Local — the javac local-class binary-naming
    // discipline, TextLayer16); the chain matches the declaration.
    WildcardBindingResolution.Adjudication hit =
        seam("local-hit", hitRoot, "demo.Usage$1Local", false, "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        hit.verdict(),
        "the local-class level collects its abstention and the walk"
            + " CONTINUES: the outer Usage level's inherited member"
            + " is definite — the definite-beats-abstention rule");

    // (b) the local-only shape.
    Path onlyRoot = root("local-only");
    write(onlyRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  public void outer() {\n"
            + "    class Local {\n"
            + "      @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    WildcardBindingResolution.Adjudication only =
        seam("local-only", onlyRoot, "demo.Usage$1Local", false, "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        only.verdict(),
        "the local-class level's chain cannot be proven: the"
            + " collected abstention degrades the arm's PROVEN");
  }

  /**
   * Cell 29 (the T-3 cell-8 analog): the superclass lives in a
   * DECLARED TEST-scope root — NOT in the selected files — the
   * walkedSources-based resolution finds it ⇒ SHADOWED at the seam
   * (a files()-based implementation abstains and fails the cell).
   */
  @Test
  void superclassInDeclaredButUnselectedRootShadows() throws IOException {
    Path root = root("unselected-superclass");
    write(root, "demo/Usage.java", usageWithImport(STANDARD_USAGE_BODY));
    Path extraRoot = temp.resolve("unselected-superclass/src/test/java");
    write(extraRoot, "demo/Base.java",
        "package demo;\n"
            + "public class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    WildcardBindingResolution.Adjudication adjudication = unselectedSeam(
        "unselected-superclass", root, extraRoot);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        adjudication.verdict(),
        "the walkedSources resolution finds the TEST-scope"
            + " superclass: a files()-based implementation abstains"
            + " and fails");
  }

  /**
   * Cell 30 (2b's owner-chain arm at CLASS-HEADER sites — the
   * P-2b-scope receipt): the owner chain's class clause IS in scope
   * at the class header (unlike rung 4's JDK-4901280 skip) ⇒ the
   * header occurrence of a {@code <Path>}-bearing owner answers
   * NAMESAKE ⇒ the marker (a wrong level-0-skip implementation
   * PROVENs and fails). RED.
   */
  @Test
  void ownerChainClauseIsInScopeAtTheClassHeader() throws IOException {
    Path root = root("header-clause");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@Path(\"/api\") public class Usage<Path> {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    WildcardBindingResolution.Adjudication header =
        seam("header-clause", root, "demo.Usage", true, "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        header.verdict(),
        "the owner chain's class clause is in scope at its own class"
            + " header (P-2b-scope: @Mark class Usage<Mark> errors —"
            + " deliberately unlike rung 4's JDK-4901280 skip)");
    WildcardBindingResolution.Adjudication body =
        seam("header-clause", root, "demo.Usage", false, "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        body.verdict(),
        "the body occurrence abstains likewise");
  }

  /**
   * Cell 31 (the CodeRabbit round on PR #348, CR-1 — PLAN-347 §8): an
   * extends spelling that names an IN-SCOPE TYPE PARAMETER (the
   * enclosing level's clause — probed CR3: javac "unexpected type",
   * the tp outranking the import; the level's OWN clause — probed
   * CR2) makes the site javac-error-typed: the superclass resolution
   * ABSTAINS — never resolving the spelling to an imported/
   * same-package class and minting a fabricated member SHADOWED (the
   * pre-fix window the interleaving exposed; main's 2b-first order
   * had masked it behind the tp NAMESAKE marker). The control: a REAL
   * superclass beside an enclosing tp of a different name keeps the
   * SHADOWED — a blanket tp block fails the cell.
   */
  @Test
  void extendsSpellingNamingInScopeTypeParameterAbstains()
      throws IOException {
    // The window: the ENCLOSING tp as the extends spelling; the
    // same-package class Tp declares the member.
    Path windowRoot = root("extends-tp-window");
    write(windowRoot, "demo/Tp.java",
        "package demo;\n"
            + "public class Tp {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(windowRoot, "demo/Outer.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "public class Outer<Tp> {\n"
            + "  class Usage extends Tp {\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n");
    WildcardBindingResolution.Adjudication window =
        seam("extends-tp-window", windowRoot, "demo.Outer$Usage",
            false, "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        window.verdict(),
        "the extends spelling names the enclosing tp (CR3: the site"
            + " is error-typed — a type variable is not a"
            + " superclass): the resolution abstains and the tp"
            + " NAMESAKE answers the marker — never the fabricated"
            + " member SHADOWED");

    // The own-tp arm (CR2): the level's OWN clause is in scope at
    // its own extends clause.
    Path ownRoot = root("extends-own-tp");
    write(ownRoot, "demo/Tp.java",
        "package demo;\n"
            + "public class Tp {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(ownRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "public class Usage<Tp> extends Tp {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    WildcardBindingResolution.Adjudication own =
        seam("extends-own-tp", ownRoot, "demo.Usage", false, "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        own.verdict(),
        "the level's own tp is in scope at its own extends clause"
            + " (CR2): the resolution abstains — never the"
            + " fabricated member SHADOWED");

    // The control (the bot's requirement): a REAL superclass beside
    // an enclosing tp of a DIFFERENT name keeps the member SHADOWED.
    Path controlRoot = root("extends-real-super");
    write(controlRoot, "demo/Base.java",
        "package demo;\n"
            + "public class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(controlRoot, "demo/Outer.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "public class OuterC<Tp> {\n"
            + "  class Usage extends Base {\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n");
    WildcardBindingResolution.Adjudication control =
        seam("extends-real-super", controlRoot, "demo.OuterC$Usage",
            false, "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        control.verdict(),
        "a real superclass beside an enclosing tp of a different"
            + " name: the inherited member still shadows (a blanket"
            + " tp block fails the cell)");
  }

  // ------------------------------------------------------------------
  // Harness helpers.
  // ------------------------------------------------------------------

  /**
   * The seam adjudication for the declared-but-unselected root cell
   * (the scanner with BOTH roots declared).
   */
  private WildcardBindingResolution.Adjudication unselectedSeam(String id,
      Path sourceRoot, Path extraRoot) {
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id(id + "-seam")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("wildcard-319-seam")
        .javaRelease(21)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve(id + "/absent-classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot,
            AnalysisContext.Scope.PRODUCTION, true)
        .sourceRoot("src/test/java", extraRoot,
            AnalysisContext.Scope.TEST, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-rest-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"));
    SourceMetadataScanner scanner =
        new SourceMetadataScanner(builder.build());
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.Usage").orElseThrow();
    return WildcardBindingResolution.adjudicate(
        new WildcardBindingResolution.Site(
            scanner, file, "demo.Usage", file.source(), false,
            false, null),
        "Path", registryCanonicals("Path"));
  }
}
