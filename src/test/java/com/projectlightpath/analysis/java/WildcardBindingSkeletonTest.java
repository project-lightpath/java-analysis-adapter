package com.projectlightpath.analysis.java;

import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.assertRouteConsumes;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.assertRoutePaths;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.assertRouteProduces;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.quarkusRoutes;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.routeAbstentionCode;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.springRoutes;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.write;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.io.TempDir;

/**
 * Issue #316 — the T-1 acceptance cells of the wildcard adjudication
 * skeleton (PLAN-316 §5): the abstention guard pinned through the
 * DURABLY-UNKNOWN malformed-import fixture (R18-5 — the cell survives
 * the later tiers because no rung can ever resolve a malformed
 * import); the single-type-import pair (canonical ⇒ trusted /
 * non-canonical ⇒ shadowed, no marker); the entry-gate UNKNOWN poison
 * wiring (an entry-gate abstention degrades every definite exit and
 * its reason rides the fact-level {@code
 * javacRouteAbstentionDiagnostics} slot); the leak-under-wildcard
 * flips across all four route arms; the marker riding the AFFECTED
 * fact's evidence (callee-scoped, never a global findFirst).
 *
 * <p>The fixtures follow the #288 R18-5 specification shape: the
 * qualified canonical class {@code @jakarta.ws.rs.Path("/api")} keeps
 * the route alive while only the wildcard-bound method value varies.
 * Three non-compilable SHAPES appear across seven fixtures (the
 * malformed static import, the distinct duplicate pair, the
 * top-level-namesake×import conflict) — the harness must scan
 * textually past each compile error (the main-tree axis-9 class-cell
 * precedent).
 */
final class WildcardBindingSkeletonTest {

  @TempDir
  Path temp;

  private static final String CALLEE = "demo.Usage#h";

  /** The standard wildcard-route fixture: /api class, /items method. */
  private String usage(String imports) {
    return "package demo;\n"
        + imports
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n";
  }

  /** A member annotation namesake declared inside Usage. */
  private String usageWithMemberNamesake(String imports) {
    return "package demo;\n"
        + imports
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  public @interface Path { String value() default \"\"; }\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n";
  }

  /** A top-level annotation namesake in the same compilation unit. */
  private String usageWithTopLevelNamesake(String imports) {
    return "package demo;\n"
        + imports
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n"
        + "@interface Path { String value() default \"\"; }\n";
  }

  private Path root(String name) {
    return temp.resolve(name + "/src/main/java");
  }

  /**
   * The seam-level verdict for one fixture root (CodeRabbit round on
   * PR #329): the direct {@code adjudicate} call beside the route
   * observables — pins the trichotomy itself, not only its route
   * behavior. The raw block is the whole file source (the entry
   * gate's occurrence scan is textual); the site is method-shaped
   * (headerScoped=false, the occurrence owner).
   */
  private WildcardBindingResolution.Verdict seamVerdict(Path fixtureRoot)
      throws IOException {
    return seamAdjudication(fixtureRoot).verdict();
  }

  /**
   * The seam-level ADJUDICATION (verdict plus reason snapshot) — the
   * visibility pin for the decline channel: the guard collects its
   * name-independent reason into the entry-gate abstention list, so
   * the decline is observable even when no route fact survives to
   * carry the fact-level marker.
   */
  private WildcardBindingResolution.Adjudication seamAdjudication(
      Path fixtureRoot) throws IOException {
    SourceMetadataScanner scanner = new SourceMetadataScanner(seamContext(fixtureRoot));
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.Usage").orElseThrow();
    AnnotationSurfaceRegistry.AnnotationSurfaceRow row = AnnotationSurfaceRegistry.row(
        AnnotationSurfaceRegistry.Kind.ROUTE_METHOD_VALUE, "Path");
    return WildcardBindingResolution.adjudicate(
        new WildcardBindingResolution.Site(
            scanner, file, "demo.Usage", file.source(), false, false, null),
        "Path", AnnotationSurfaceRegistry.canonicalSet(row));
  }

  /**
   * The javac mirror over one fixture root — the compile-health pin
   * channel for the cells whose premise is a CLEAN or ERRORED
   * compilation unit.
   */
  private JavacSourceSymbolIndex seamMirror(Path fixtureRoot) {
    Assumptions.assumeTrue(JavacSourceSymbolIndex.enabled());
    return JavacSourceSymbolIndex.of(seamContext(fixtureRoot)).orElseThrow();
  }

  private AnalysisContext seamContext(Path fixtureRoot) {
    Path repository = fixtureRoot.getParent().getParent();
    return AnalysisContext.builder()
        .id("k316-seam")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("wildcard-316-seam")
        .javaRelease(21)
        .repositoryRoot(repository)
        .applicationClasses(repository.resolve("classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", fixtureRoot, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-rest-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"))
        .build();
  }

  /**
   * The javacRouteAbstentionDiagnostics payload on one callee's route
   * facts ("" when absent) — the T-1 reason channel.
   */
  private static String routeDiagnostics(SemanticCallFacts facts, String callee) {
    return AnnotationSurfaceMatrixSupport.routes(facts, callee).stream()
        .flatMap(item -> item.evidence().stream())
        .filter(evidence -> evidence.attributes().containsKey("javacRouteAbstentionDiagnostics"))
        .map(evidence -> evidence.attributes().get("javacRouteAbstentionDiagnostics"))
        .findFirst().orElse("");
  }

  /**
   * The javacRouteAbstentionMember identity on one callee's route facts
   * ("" when absent) — the class-first identity pin (CodeRabbit round
   * 4 on PR #329: a method-first flip would keep the code and the
   * reasons but move the member).
   */
  private static String routeAbstentionMember(SemanticCallFacts facts, String callee) {
    return AnnotationSurfaceMatrixSupport.routes(facts, callee).stream()
        .flatMap(item -> item.evidence().stream())
        .filter(evidence -> evidence.attributes().containsKey("javacRouteAbstentionMember"))
        .map(evidence -> evidence.attributes().get("javacRouteAbstentionMember"))
        .findFirst().orElse("");
  }

  // ------------------------------------------------------------------
  // Cell 1 — the abstention guard, pinned through the DURABLY-UNKNOWN
  // fixture (the R18-5 malformed single-static import): the site is
  // error-typed forever (no rung resolves a malformed import), so the
  // wildcard-bound value NEVER mints a trusted route and the exact
  // reason rides the fact-level diagnostics slot. Never a throw.
  // ------------------------------------------------------------------

  @Test
  void malformedStaticImportAbstainsWithReason() throws IOException {
    Path root = root("malformed-static-import");
    write(root, "demo/Usage.java",
        usage("import static Path;\nimport jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "the abstention guard never trusts the wildcard-bound value");
    assertTrue(routeDiagnostics(facts, CALLEE).contains("malformed_static_import:Path"),
        "the exact reason reaches the fact-level slot; facts: "
            + AnnotationSurfaceMatrixSupport.routes(facts, CALLEE));
  }

  // ------------------------------------------------------------------
  // Cell 2 — the single-type-import entry-gate arm (JLS 6.4.1's
  // strongest import rung), each fixture carrying the wildcard import
  // BESIDE the single-type import so the arm is discriminating. These
  // are GREEN regression pins on main (PLAN-316 §5): they pin the arm
  // against a wrong ladder, not against main.
  // ------------------------------------------------------------------

  @Test
  void canonicalSingleTypeImportProvesTrusted() throws IOException {
    Path root = root("canonical-single-type");
    write(root, "demo/Usage.java",
        usage("import jakarta.ws.rs.Path;\nimport jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the canonical import binds the site — PROVEN, no marker");
    assertEquals("", routeDiagnostics(facts, CALLEE));
    // The seam-level pin (CodeRabbit round on PR #329): the trichotomy
    // itself, beside the route observable.
    assertEquals(WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seamVerdict(root),
        "the seam returns PROVEN_CANONICAL for the canonical single-type import");
  }

  /**
   * The facts-gate scoping: an escape-spelled MEMBER namesake beside
   * the visible canonical import — javac binds the member type (JLS
   * 6.4.1: a same-CU member type shadows the single-type import),
   * but the namesake consult reads the raw view and misses it. The
   * escape gate declines the PROVEN (unicode_escape_present): PROBED,
   * this fixture runs the degradation lane (the facts index yields
   * null for it), where the blanket decline holds; the facts-gated
   * predicate preserves that lane by construction while opening only
   * the javac-grounded import-position escapes.
   */
  @Test
  void escapeSpelledMemberNamesakeBesideProvenImportDeclines()
      throws IOException {
    Path root = root("escape-member-namesake-beside-import");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  public @interface P\\u0061th { String value() default \"\"; }\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
            + " { return r; }\n"
            + "}\n");
    assertEquals(WildcardBindingResolution.Verdict.UNPROVABLE, seamVerdict(root),
        "the escape-spelled member namesake blinds the raw consult - "
            + "the gate declines, never a PROVEN over the blind file");
  }

  /**
   * An ISO-CONTROL ignorable at a segment boundary of the canonical
   * import is the SAME import to javac (probed: exit 0 — javac drops
   * the whole ignorable class mid-token UNIFORMLY, the boundary-probe
   * correction: `import ja\u200Cva.util.List` resolves; the original
   * battery's kept-mid-token claim was a confounded probe), so the
   * normalized capture must identify the canonical explicit import —
   * PROVEN, never a fabricated SHADOWED verdict from the unnormalized
   * FQN comparison.
   */
  @Test
  void identifierIgnorableImportNormalizesToProvenCanonical()
      throws IOException {
    Path root = root("ignorable-import");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "import jakarta.ws.rs\u0000.Path;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
            + " { return r; }\n"
            + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the ignorable-bearing canonical import binds the site — "
            + "PROVEN, no marker; facts: "
            + AnnotationSurfaceMatrixSupport.routes(facts, CALLEE));
    assertEquals(WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seamVerdict(root),
        "the normalized capture identifies the canonical import");
  }

  /**
   * A FORMAT-class ignorable MID-TOKEN in the single-type import
   * resolves to the un-ignorable spelling — javac DROPS the whole
   * ignorable class mid-token (the boundary-probe correction, probed
   * against a guaranteed-present package: `import
   * ja\u200Cva.util.List` compiles and resolves, exit 0, like every
   * other isIdentifierIgnorable char). The normalization's superset
   * strip is javac-faithful UNIFORMLY — the capture identifies the
   * canonical import and the seam answers PROVEN_CANONICAL, the
   * javac-faithful verdict. (The earlier mid-token-FORMAT guard was
   * an over-decline against a confounded probe — reverted; the
   * boundary-probe table lives in the revert commit.)
   */
  @Test
  void midTokenFormatIgnorableImportResolvesToProvenCanonical()
      throws IOException {
    Path root = root("midtoken-format-import");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "import jakart\u200Ca.ws.rs.Path;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
            + " { return r; }\n"
            + "}\n");
    assertEquals(WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seamVerdict(root),
        "the ignorable-bearing canonical import identifies the "
            + "canonical import — javac drops the ignorable mid-token");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
  }

  /**
   * The qualified-canonical value arm through the annotation-surface
   * collectors: a member type named {@code jakarta} in scope at the
   * method body binds the qualified {@code @jakarta.ws.rs.Path}
   * spelling's root through itself (JLS 6.5.2/6.5.5.1) — javac binds
   * the lookalike member annotation, so no real method mapping
   * exists and no route is the javac-faithful outcome. Instrumented
   * probe: the ladder's wildcard-binding adjudication answers
   * NOT_WILDCARD_BOUND for every Path site in the root (a member
   * type named jakarta shadows the on-demand import's package
   * qualifier in the supply consult); the identical chain named
   * {@code net} (the third fixture arm below) keeps the /api/items
   * route, so the jakarta-root machinery is the discriminator. NO route mints for either
   * method — decline-direction, never a fabricated value.
   * The SIMPLE site (plain's {@code @Path("/plain")}) is
   * javac-BINDABLE — the nested namesake's simple name is not in
   * scope at the method body — so its empty assertion is the supply
   * consult's over-decline (the same NOT_WILDCARD_BOUND
   * reach), NOT the qualified-site shadow this cell pins.
   * The shadowed root mints NO fact at all (probed), so no
   * fact-level abstention marker exists to assert beside the
   * emptiness; the control root one over (/api/items) is the
   * liveness proof against a scan abort or a silent drop.
   */
  @Test
  void qualifiedCanonicalRootShadowDropsTheTrustedValueArm()
      throws IOException {
    Path root = root("qualified-root-shadow");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  public static class jakarta {\n"
            + "    public static class ws {\n"
            + "      public static class rs {\n"
            + "        public @interface Path { String value() default \"\"; }\n"
            + "        public @interface GET { }\n"
            + "      }\n"
            + "    }\n"
            + "  }\n"
            + "  @jakarta.ws.rs.Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "  @Path(\"/plain\") @GET"
            + " public String plain(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of());
    assertRoutePaths(facts, "demo.Usage#plain", List.of());
    Path controlRoot = root("qualified-root-shadow-control");
    write(controlRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @jakarta.ws.rs.Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts control = quarkusRoutes(temp, controlRoot);
    assertRoutePaths(control, CALLEE, List.of("/api/items"));
    // The NET-chain discriminator: the identical nested chain named
    // net does NOT shadow the on-demand import's package qualifier,
    // so the qualified spellings bind the real annotations and the
    // route stands — the jakarta-root machinery is what drops it.
    Path netRoot = root("qualified-root-shadow-net");
    write(netRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  public static class net {\n"
            + "    public static class ws {\n"
            + "      public static class rs {\n"
            + "        public @interface Path { String value() default \"\"; }\n"
            + "        public @interface GET { }\n"
            + "      }\n"
            + "    }\n"
            + "  }\n"
            + "  @jakarta.ws.rs.Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts net = quarkusRoutes(temp, netRoot);
    assertRoutePaths(net, CALLEE, List.of("/api/items"));
  }

  /**
   * An escape-bearing file's QUALIFIED method path must never degrade
   * into an absent path: the class-level simple path plus the
   * escape-declined qualified method value would otherwise emit the
   * WRONG route (/api instead of /api/items) — the route is
   * suppressed instead (a missed route, never a wrong one). No
   * fact-level abstention marker exists to assert beside the
   * emptiness: the suppression mints nothing at all (unlike the
   * ladder's unicode_escape_present marker, which rides a surviving
   * fact) — the empty set plus the escape-free control twin is the
   * discriminating shape; the fact-level marker's absence belongs
   * to the escape-decline family's open residuals.
   */
  @Test
  void escapeDeclinedQualifiedMethodPathSuppressesTheRoute() throws IOException {
    Path root = root("escape-qualified-method-path");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.GET;\n"
            + "@Path(\"/api\") public class Usage {\n"
            + "  int \\u0061ux = 1;\n"
            + "  @jakarta.ws.rs.Path(\"/items\") @GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of());
    // The escape-free control twin: the identical fixture without the
    // escape keeps the /api/items route — the zero above is the
    // suppression's, never a scan abort or a silent drop.
    Path controlRoot = root("escape-qualified-method-path-control");
    write(controlRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.GET;\n"
            + "@Path(\"/api\") public class Usage {\n"
            + "  @jakarta.ws.rs.Path(\"/items\") @GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts control = quarkusRoutes(temp, controlRoot);
    assertRoutePaths(control, CALLEE, List.of("/api/items"));
  }

  /**
   * An escape-bearing file's QUALIFIED class path must never degrade
   * into a missing prefix: the escape-declined class-level value
   * would otherwise emit the WRONG route (/items instead of
   * /api/items) — the class's routes are suppressed instead (a
   * missed route, never a wrong one). The suppression mints nothing;
   * the empty set plus the escape-free control twin discriminates.
   */
  @Test
  void escapeDeclinedQualifiedClassPathSuppressesTheRoutes() throws IOException {
    Path root = root("escape-qualified-class-path");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.GET;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  int \\u0061ux = 1;\n"
            + "  @Path(\"/items\") @GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of());
    // The escape-free control twin keeps the /api/items route.
    Path controlRoot = root("escape-qualified-class-path-control");
    write(controlRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.GET;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts control = quarkusRoutes(temp, controlRoot);
    assertRoutePaths(control, CALLEE, List.of("/api/items"));
  }

  /**
   * An escape-bearing file's QUALIFIED class media never degrades into
   * media-free silence: with no method override the route would emit
   * with NO media at all (the class constraint lost) — the class's
   * routes SUPPRESS on both frameworks (the Spring arm's own rule),
   * never a silently-unconstrained route. The suppression is silent
   * (the scan-channel receipt).
   */
  @Test
  void escapeDeclinedQualifiedClassMediaSuppressesTheRoute() throws IOException {
    Path root = root("escape-qualified-class-media");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.GET;\n"
            + "@Path(\"/api\") @jakarta.ws.rs.Consumes(\"text/plain\") public class Usage {\n"
            + "  int \\u0061ux = 1;\n"
            + "  @Path(\"/items\") @GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of());
    assertTrue(facts.diagnostics().isEmpty(),
        "the suppression is silent (the scan-channel receipt): "
            + facts.diagnostics());
    // The escape-free control twin inherits the class media
    // textually — no marker.
    Path controlRoot = root("escape-qualified-class-media-control");
    write(controlRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.GET;\n"
            + "@Path(\"/api\") @jakarta.ws.rs.Consumes(\"text/plain\") public class Usage {\n"
            + "  @Path(\"/items\") @GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts control = quarkusRoutes(temp, controlRoot);
    assertRoutePaths(control, CALLEE, List.of("/api/items"));
    assertRouteConsumes(control, CALLEE, List.of("text/plain"));
    assertEquals("", routeAbstentionCode(control, CALLEE),
        "the escape-free twin carries the class media textually — "
            + "no marker: " + control.frameworkFacts());
  }

  /**
   * An escape-bearing Spring file's QUALIFIED class-level mapping must
   * never degrade into a missing prefix: the escape-declined
   * class-level RequestMapping value would otherwise emit the WRONG
   * route (/items instead of /api/items) — the class's routes are
   * suppressed instead, mirroring the Quarkus class lane.
   */
  @Test
  void escapeDeclinedQualifiedSpringClassMappingSuppressesTheRoutes()
      throws IOException {
    Path root = root("escape-qualified-spring-class-mapping");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import org.springframework.web.bind.annotation.RestController;\n"
            + "import org.springframework.web.bind.annotation.GetMapping;\n"
            + "@RestController\n"
            + "@org.springframework.web.bind.annotation.RequestMapping(\"/api\")\n"
            + "public class Usage {\n"
            + "  int \\u0061ux = 1;\n"
            + "  @GetMapping(\"/items\")"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts facts = springRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of());
    // CR-R11 (5064110499): the class lane's suppression is silent —
    // pinned (facts.diagnostics() is the scan channel; the
    // routeDiagnostics helper reads a per-fact attribute and returns
    // "" vacuously with no facts). Owner-gated residual: the
    // scan-level diagnostic blocks DEFINITE promotion scan-wide.
    assertTrue(facts.diagnostics().isEmpty(),
        "pinned current behavior — the class-lane suppression emits "
            + "no scan diagnostic: " + facts.diagnostics());
    // The escape-free control twin keeps the /api/items route.
    Path controlRoot = root("escape-qualified-spring-class-mapping-control");
    write(controlRoot, "demo/Usage.java",
        "package demo;\n"
            + "import org.springframework.web.bind.annotation.RestController;\n"
            + "import org.springframework.web.bind.annotation.GetMapping;\n"
            + "@RestController\n"
            + "@org.springframework.web.bind.annotation.RequestMapping(\"/api\")\n"
            + "public class Usage {\n"
            + "  @GetMapping(\"/items\")"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts control = springRoutes(temp, controlRoot);
    assertRoutePaths(control, CALLEE, List.of("/api/items"));
  }

  /**
   * An escape-bearing file's QUALIFIED method media must never degrade
   * into the inherited class media: the canonical consult dropped the
   * occurrence, so the method's true media are unattributable — the
   * route suppresses (a missed route, never a wrong-media attribute
   * riding the selection criteria). Single-sourced from the marker
   * computation; an authoritative mirror answer attributes and no
   * suppression fires. The class arm stays mark-only (miss-direction).
   */
  @Test
  void escapeDeclinedQualifiedMethodMediaSuppressesTheRoute()
      throws IOException {
    Path root = root("escape-qualified-method-media");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.Consumes;\n"
            + "import jakarta.ws.rs.GET;\n"
            + "@Path(\"/api\") @Consumes(\"text/plain\") public class Usage {\n"
            + "  int \\u0061ux = 1;\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.Consumes(\"application/json\") @GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of());
    // The suppression is silent (the F1 family's method-lane pin): no
    // scan diagnostic — facts.diagnostics() is the scan channel (the
    // routeDiagnostics helper reads a per-fact attribute and returns
    // "" vacuously with zero facts).
    assertTrue(facts.diagnostics().isEmpty(),
        "pinned current behavior — the media-lane suppression emits no "
            + "scan diagnostic: " + facts.diagnostics());
    // The escape-free control twin carries the qualified media
    // textually — the suppression above is the escape decline's alone.
    Path controlRoot = root("escape-qualified-method-media-control");
    write(controlRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.Consumes;\n"
            + "import jakarta.ws.rs.GET;\n"
            + "@Path(\"/api\") @Consumes(\"text/plain\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.Consumes(\"application/json\") @GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts control = quarkusRoutes(temp, controlRoot);
    assertRoutePaths(control, CALLEE, List.of("/api/items"));
    assertRouteConsumes(control, CALLEE, List.of("application/json"));
    assertEquals("", routeAbstentionCode(control, CALLEE),
        "the escape-free twin carries the qualified media textually — "
            + "no marker: " + control.frameworkFacts());
  }

  /**
   * The Produces twin (CR 5064164911's coverage ask): the qualified
   * method Produces occurrence drops on the escape file — the route
   * suppresses identically; the escape-free control keeps its
   * produces value.
   */
  @Test
  void escapeDeclinedQualifiedMethodProducesSuppressesTheRoute()
      throws IOException {
    Path root = root("escape-qualified-method-produces");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.Produces;\n"
            + "import jakarta.ws.rs.GET;\n"
            + "@Path(\"/api\") @Produces(\"text/plain\") public class Usage {\n"
            + "  int \\u0061ux = 1;\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.Produces(\"application/json\") @GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of());
    assertTrue(facts.diagnostics().isEmpty(),
        "the suppression is silent (the F1 family's lane pin): "
            + facts.diagnostics());
    Path controlRoot = root("escape-qualified-method-produces-control");
    write(controlRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.Produces;\n"
            + "import jakarta.ws.rs.GET;\n"
            + "@Path(\"/api\") @Produces(\"text/plain\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.Produces(\"application/json\") @GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts control = quarkusRoutes(temp, controlRoot);
    assertRoutePaths(control, CALLEE, List.of("/api/items"));
    assertRouteProduces(control, CALLEE, List.of("application/json"));
    assertEquals("", routeAbstentionCode(control, CALLEE),
        "the escape-free twin carries the qualified produces textually"
            + " — no marker: " + control.frameworkFacts());
  }

  /**
   * The Produces CLASS-scope pin (CR 5064164911's coverage ask): the
   * qualified class Produces occurrence drops on the escape file — the
   * class's routes SUPPRESS on both frameworks (never a
   * silently-unconstrained route); the escape-free control keeps its
   * produces value.
   */
  @Test
  void escapeDeclinedQualifiedClassProducesSuppressesTheRoute()
      throws IOException {
    Path root = root("escape-qualified-class-produces");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.Produces;\n"
            + "import jakarta.ws.rs.GET;\n"
            + "@Path(\"/api\") @jakarta.ws.rs.Produces(\"text/plain\") public class Usage {\n"
            + "  int \\u0061ux = 1;\n"
            + "  @Path(\"/items\") @GET public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of());
    assertTrue(facts.diagnostics().isEmpty(),
        "the suppression is silent (the scan-channel receipt): "
            + facts.diagnostics());
    Path controlRoot = root("escape-qualified-class-produces-control");
    write(controlRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.Produces;\n"
            + "import jakarta.ws.rs.GET;\n"
            + "@Path(\"/api\") @jakarta.ws.rs.Produces(\"text/plain\") public class Usage {\n"
            + "  @Path(\"/items\") @GET public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts control = quarkusRoutes(temp, controlRoot);
    assertRoutePaths(control, CALLEE, List.of("/api/items"));
    assertRouteProduces(control, CALLEE, List.of("text/plain"));
    assertEquals("", routeAbstentionCode(control, CALLEE),
        "the escape-free twin carries the qualified produces textually"
            + " — no marker: " + control.frameworkFacts());
  }

  /**
   * An UNRESOLVED single-static root (the dependency-gap class:
   * {@code import static lib.Constants.jakarta;} with the holder out of
   * scan) cannot be proven NOT to supply a type member named like the
   * qualified method path's root: the scanner-backed supply drops the
   * qualified {@code @jakarta.ws.rs.Path} occurrence (the consult's
   * open-world veto), so the method's true path is unprovable — the
   * class-prefix-only route would mint a WRONG path; the route
   * suppresses instead (a missed route, never a wrong one — the escape
   * lane's mirror policy, extended to the unresolved class). The
   * import-free control keeps {@code /api/items}; the PROVEN control
   * keeps the javac-truth {@code /api} route (the mapping binds through
   * the in-scan member type, so the method is addressable at the class
   * prefix alone).
   */
  @Test
  void unresolvedStaticRootMethodPathSuppressesTheRoute() throws IOException {
    Path root = root("unresolved-static-method-path");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.GET;\n"
            + "import static lib.Constants.jakarta;\n"
            + "@Path(\"/api\") public class Usage {\n"
            + "  @jakarta.ws.rs.Path(\"/items\") @GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of());
    // The scan-channel silence pin (the family's convention): the
    // suppression mints no scan diagnostic - a crash or abort shape
    // would surface here.
    assertTrue(facts.diagnostics().isEmpty(),
        "the unresolved-root suppression is silent (the scan-channel "
            + "receipt): " + facts.diagnostics());
    Path controlRoot = root("unresolved-static-method-path-control");
    write(controlRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.GET;\n"
            + "@Path(\"/api\") public class Usage {\n"
            + "  @jakarta.ws.rs.Path(\"/items\") @GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts control = quarkusRoutes(temp, controlRoot);
    assertRoutePaths(control, CALLEE, List.of("/api/items"));
    Path provenRoot = root("unresolved-static-method-path-proven");
    write(provenRoot, "lib/Constants.java",
        "package lib; public class Constants {"
            + " public static class jakarta { } }\n");
    write(provenRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.GET;\n"
            + "import static lib.Constants.jakarta;\n"
            // The FOREIGN-ROOT blindness pin: the javax holder is
            // unresolved while the only occurrence is jakarta-qualified
            // (whose root is PROVEN) — the per-root tie must keep the
            // route; an any-root fold would drop it.
            + "import static lib.Missing.javax;\n"
            + "@Path(\"/api\") public class Usage {\n"
            + "  @jakarta.ws.rs.Path(\"/items\") @GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts proven = quarkusRoutes(temp, provenRoot);
    assertRoutePaths(proven, CALLEE, List.of("/api"));
  }

  /**
   * The method-MEDIA twin of the unresolved-root suppression: the
   * qualified {@code @jakarta.ws.rs.Consumes} occurrence drops on the
   * unresolved class, so the method's true media are unattributable —
   * the route must never emit carrying the INHERITED class media (a
   * wrong-media attribute riding the selection criteria); the route
   * suppresses instead. The PROVEN control keeps the javac-truth
   * inherited-media route (the qualified Consumes binds through the
   * member type, not the annotation).
   */
  @Test
  void unresolvedStaticRootMethodMediaSuppressesTheRoute() throws IOException {
    Path root = root("unresolved-static-method-media");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.Consumes;\n"
            + "import jakarta.ws.rs.GET;\n"
            + "import static lib.Constants.jakarta;\n"
            + "@Path(\"/api\") @Consumes(\"text/plain\") public class Usage {\n"
            + "  @Path(\"/items\")"
            + " @jakarta.ws.rs.Consumes(\"application/json\") @GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of());
    assertTrue(facts.diagnostics().isEmpty(),
        "the unresolved-root media suppression is silent (the "
            + "scan-channel receipt): " + facts.diagnostics());
    Path provenRoot = root("unresolved-static-method-media-proven");
    write(provenRoot, "lib/Constants.java",
        "package lib; public class Constants {"
            + " public static class jakarta { } }\n");
    write(provenRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.Consumes;\n"
            + "import jakarta.ws.rs.GET;\n"
            + "import static lib.Constants.jakarta;\n"
            // The FOREIGN-ROOT blindness pin (the path control's twin):
            // the javax root is unresolved, the occurrence jakarta-only.
            + "import static lib.Missing.javax;\n"
            + "@Path(\"/api\") @Consumes(\"text/plain\") public class Usage {\n"
            + "  @Path(\"/items\")"
            + " @jakarta.ws.rs.Consumes(\"application/json\") @GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts proven = quarkusRoutes(temp, provenRoot);
    assertRoutePaths(proven, CALLEE, List.of("/api/items"));
    assertRouteConsumes(proven, CALLEE, List.of("text/plain"));
  }

  /**
   * The CLASS-media twin: the qualified class-level
   * {@code @jakarta.ws.rs.Consumes} occurrence drops on the unresolved
   * class while the method supplies nothing — the class's true media
   * are unattributable, so the route must never emit as a
   * silently-unconstrained fact; the route suppresses instead (the
   * class-media arm's suppression, not the marker channel — the
   * method-supply-empty shape). The PROVEN control keeps the
   * javac-truth no-media route (the qualified Consumes binds through
   * the member type; the class carries no media).
   */
  @Test
  void unresolvedStaticRootClassMediaSuppressesTheRoute() throws IOException {
    Path root = root("unresolved-static-class-media");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.GET;\n"
            + "import static lib.Constants.jakarta;\n"
            + "@Path(\"/api\") @jakarta.ws.rs.Consumes(\"text/plain\")"
            + " public class Usage {\n"
            + "  @Path(\"/items\") @GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of());
    assertTrue(facts.diagnostics().isEmpty(),
        "the unresolved-root class-media suppression is silent (the "
            + "scan-channel receipt): " + facts.diagnostics());
    Path provenRoot = root("unresolved-static-class-media-proven");
    write(provenRoot, "lib/Constants.java",
        "package lib; public class Constants {"
            + " public static class jakarta { } }\n");
    write(provenRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.GET;\n"
            + "import static lib.Constants.jakarta;\n"
            // The FOREIGN-ROOT blindness pin (the path control's twin).
            + "import static lib.Missing.javax;\n"
            + "@Path(\"/api\") @jakarta.ws.rs.Consumes(\"text/plain\")"
            + " public class Usage {\n"
            + "  @Path(\"/items\") @GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts proven = quarkusRoutes(temp, provenRoot);
    assertRoutePaths(proven, CALLEE, List.of("/api/items"));
    assertRouteConsumes(proven, CALLEE, List.of());
  }

  /**
   * The SPRING route lanes' self-suppression pin (the in-tree liveness
   * receipt for the no-term Spring class lane and the inert Spring
   * branches of the route-path and media gates): all three qualified
   * Spring route shapes on the unresolved single-static root mint
   * NOTHING — the scanner-backed route-annotation ENUMERATION drops
   * the qualified mapping upstream of the value chains (a DIFFERENT
   * consult from the null-scanner condition-VALUES chain, which
   * admits — the FCPV trigger fires before that supply for exactly
   * that reason). The
   * fully-simple control proves the scan is alive: the import's mere
   * presence never suppresses — only the qualified spellings' drop
   * does. When the enumeration's drop behavior ever changes, this
   * cell flips and the no-term gates are reassessed.
   */
  @Test
  void springUnresolvedRootRouteShapesSelfSuppress() throws IOException {
    Path bothRoot = root("spring-unresolved-both-qualified");
    write(bothRoot, "demo/Usage.java",
        "package demo;\n"
            + "import org.springframework.web.bind.annotation.RestController;\n"
            + "import org.springframework.web.bind.annotation.RequestMapping;\n"
            + "import org.springframework.web.bind.annotation.GetMapping;\n"
            + "import static lib.Constants.org;\n"
            + "@RestController\n"
            + "@org.springframework.web.bind.annotation.RequestMapping(\"/api\")\n"
            + "public class Usage {\n"
            + "  @org.springframework.web.bind.annotation.GetMapping(\"/items\")"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts both = springRoutes(temp, bothRoot);
    assertRoutePaths(both, CALLEE, List.of());
    assertTrue(both.diagnostics().isEmpty(),
        "the both-qualified self-suppression is silent (the "
            + "scan-channel receipt): " + both.diagnostics());

    Path qualifiedClassRoot = root("spring-unresolved-qualified-class");
    write(qualifiedClassRoot, "demo/Usage.java",
        "package demo;\n"
            + "import org.springframework.web.bind.annotation.RestController;\n"
            + "import org.springframework.web.bind.annotation.RequestMapping;\n"
            + "import org.springframework.web.bind.annotation.GetMapping;\n"
            + "import static lib.Constants.org;\n"
            + "@RestController\n"
            + "@org.springframework.web.bind.annotation.RequestMapping(\"/api\")\n"
            + "public class Usage {\n"
            + "  @GetMapping(\"/items\")"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts qualifiedClass = springRoutes(temp, qualifiedClassRoot);
    assertRoutePaths(qualifiedClass, CALLEE, List.of());
    assertTrue(qualifiedClass.diagnostics().isEmpty(),
        "the qualified-class self-suppression is silent (the "
            + "scan-channel receipt): " + qualifiedClass.diagnostics());

    Path simpleRoot = root("spring-unresolved-simple-control");
    write(simpleRoot, "demo/Usage.java",
        "package demo;\n"
            + "import org.springframework.web.bind.annotation.RestController;\n"
            + "import org.springframework.web.bind.annotation.RequestMapping;\n"
            + "import org.springframework.web.bind.annotation.GetMapping;\n"
            + "import static lib.Constants.org;\n"
            + "@RestController\n"
            + "@RequestMapping(\"/api\")\n"
            + "public class Usage {\n"
            + "  @GetMapping(\"/items\")"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts simple = springRoutes(temp, simpleRoot);
    assertRoutePaths(simple, CALLEE, List.of("/api/items"));

    // The METHOD-qualified-only shape - the receipt the media and path
    // gates' Spring-branch inertness citations name: with only the
    // method mapping qualified, the enumeration drops it upstream and
    // the method lane's gates never see a live Spring shape.
    Path qualifiedMethodRoot = root("spring-unresolved-qualified-method");
    write(qualifiedMethodRoot, "demo/Usage.java",
        "package demo;\n"
            + "import org.springframework.web.bind.annotation.RestController;\n"
            + "import org.springframework.web.bind.annotation.RequestMapping;\n"
            + "import org.springframework.web.bind.annotation.GetMapping;\n"
            + "import static lib.Constants.org;\n"
            + "@RestController\n"
            + "@RequestMapping(\"/api\")\n"
            + "public class Usage {\n"
            + "  @org.springframework.web.bind.annotation.GetMapping(\"/items\")"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts qualifiedMethod = springRoutes(temp, qualifiedMethodRoot);
    assertRoutePaths(qualifiedMethod, CALLEE, List.of());
    assertTrue(qualifiedMethod.diagnostics().isEmpty(),
        "the method-qualified-only self-suppression is silent (the "
            + "scan-channel receipt): " + qualifiedMethod.diagnostics());
  }

  /**
   * An escape-bearing Spring file's QUALIFIED method mapping must
   * never degrade into a class-prefix-only route: the dropped
   * occurrence also carried the method's media/attribute values, so
   * the path lane declines the whole block — the media never
   * silently degrades.
   */
  @Test
  void escapeDeclinedQualifiedSpringMethodMappingSuppressesTheRoute()
      throws IOException {
    Path root = root("escape-qualified-spring-method-mapping");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import org.springframework.web.bind.annotation.RestController;\n"
            + "import org.springframework.web.bind.annotation.RequestMapping;\n"
            + "import org.springframework.web.bind.annotation.GetMapping;\n"
            + "@RestController\n"
            + "@RequestMapping(\"/api\")\n"
            + "public class Usage {\n"
            + "  int \\u0061ux = 1;\n"
            + "  @org.springframework.web.bind.annotation.GetMapping(value = \"/items\","
            + " produces = \"application/json\")"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts facts = springRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of());
    // CR-R11 (5064110499): the suppression is silent on BOTH arms —
    // the method lane's no-diagnostic property pinned (facts.
    // diagnostics() is the scan channel; routeDiagnostics reads a
    // per-fact attribute and returns "" vacuously when no fact
    // exists). The owner-gated residual: the scan-level diagnostic
    // blocks DEFINITE promotion scan-wide.
    assertTrue(facts.diagnostics().isEmpty(),
        "pinned current behavior — the method-lane suppression emits "
            + "no scan diagnostic: " + facts.diagnostics());
    // The escape-free control twin keeps the /api/items route with
    // its produces value — SAME qualified spelling as the escape
    // fixture (CR 5064147780: only the escape differs between the
    // twins, so the control isolates escape-dependent suppression
    // from broken qualified admission).
    Path controlRoot = root("escape-qualified-spring-method-mapping-control");
    write(controlRoot, "demo/Usage.java",
        "package demo;\n"
            + "import org.springframework.web.bind.annotation.RestController;\n"
            + "import org.springframework.web.bind.annotation.RequestMapping;\n"
            + "import org.springframework.web.bind.annotation.GetMapping;\n"
            + "@RestController\n"
            + "@RequestMapping(\"/api\")\n"
            + "public class Usage {\n"
            + "  @org.springframework.web.bind.annotation.GetMapping(value = \"/items\","
            + " produces = \"application/json\")"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts control = springRoutes(temp, controlRoot);
    assertRoutePaths(control, CALLEE, List.of("/api/items"));
    assertRouteProduces(control, CALLEE, List.of("application/json"));
    assertEquals("", routeAbstentionCode(control, CALLEE),
        "the escape-free twin carries the qualified mapping textually — "
            + "no marker: " + control.frameworkFacts());
  }

  /**
   * CR 5068448647: an import-POSITION escape is javac-grounded (the
   * facts lane resolves the folded spelling), so the method-media
   * decline's import-territory view KEEPS the qualified mapping's
   * route with its produces value — only escapes OUTSIDE import
   * territory suppress (the outside-escape twin pins that side).
   */
  @Test
  void importPositionEscapeKeepsTheQualifiedSpringMethodMappingRoute()
      throws IOException {
    Path root = root("escape-import-position-spring-method-mapping");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import java.util.\\u004cist;\n"
            + "import org.springframework.web.bind.annotation.RestController;\n"
            + "import org.springframework.web.bind.annotation.RequestMapping;\n"
            + "import org.springframework.web.bind.annotation.GetMapping;\n"
            + "@RestController\n"
            + "@RequestMapping(\"/api\")\n"
            + "public class Usage {\n"
            + "  @org.springframework.web.bind.annotation.GetMapping(value = \"/items\","
            + " produces = \"application/json\")"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts facts = springRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertRouteProduces(facts, CALLEE, List.of("application/json"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the import-position escape admits like the escape-free twin "
            + "— no marker: " + facts.frameworkFacts());
  }

  /**
   * The owner-authorized Spring class-media suppression (the CR-R12
   * mixed-block hole): a class block carrying BOTH a simple and a
   * qualified canonical RequestMapping supplies the path from the
   * simple occurrence while the qualified occurrence's media drop
   * empties the class media — the route would publish with
   * silently-unconstrained media. The fixture is INVALID JAVA
   * (duplicate non-repeatable annotation — the k357u deliberate-
   * syntax-error precedent); the textual seam scans it by design.
   */
  @Test
  void escapeDeclinedQualifiedSpringClassMappingMediaSuppressesTheRoute()
      throws IOException {
    Path root = root("escape-qualified-spring-class-media");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import org.springframework.web.bind.annotation.RestController;\n"
            + "import org.springframework.web.bind.annotation.RequestMapping;\n"
            + "import org.springframework.web.bind.annotation.GetMapping;\n"
            + "@RestController\n"
            + "@RequestMapping(\"/api\")\n"
            + "@org.springframework.web.bind.annotation.RequestMapping(consumes = \"application/json\")\n"
            + "public class Usage {\n"
            + "  int \\u0061ux = 1;\n"
            + "  @GetMapping(\"/x\")"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts facts = springRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of());
    // The escape-free control twin: the textual consult attributes
    // BOTH occurrences — the route keeps its consumed media.
    Path controlRoot = root("escape-qualified-spring-class-media-control");
    write(controlRoot, "demo/Usage.java",
        "package demo;\n"
            + "import org.springframework.web.bind.annotation.RestController;\n"
            + "import org.springframework.web.bind.annotation.RequestMapping;\n"
            + "import org.springframework.web.bind.annotation.GetMapping;\n"
            + "@RestController\n"
            + "@RequestMapping(\"/api\")\n"
            + "@org.springframework.web.bind.annotation.RequestMapping(consumes = \"application/json\")\n"
            + "public class Usage {\n"
            + "  @GetMapping(\"/x\")"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts control = springRoutes(temp, controlRoot);
    assertRoutePaths(control, CALLEE, List.of("/api/x"));
    assertRouteConsumes(control, CALLEE, List.of("application/json"));
  }

  /**
   * The method-override boundary: the mixed class-mapping fixture
   * EXTENDED with nonempty method-level consumes and produces — both
   * effective media lists then come from the method (the slot merge
   * discards the class abstention), so the class-media escape
   * decline must not suppress the route; suppression stays for the
   * method-supply-empty twin above.
   */
  @Test
  void escapeDeclinedClassMediaDoesNotSuppressTheMethodOverriddenRoute()
      throws IOException {
    Path root = root("escape-qualified-spring-class-media-method-override");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import org.springframework.web.bind.annotation.RestController;\n"
            + "import org.springframework.web.bind.annotation.RequestMapping;\n"
            + "import org.springframework.web.bind.annotation.GetMapping;\n"
            + "@RestController\n"
            + "@RequestMapping(\"/api\")\n"
            + "@org.springframework.web.bind.annotation.RequestMapping(consumes = \"application/json\")\n"
            + "public class Usage {\n"
            + "  int \\u0061ux = 1;\n"
            + "  @GetMapping(value = \"/x\", consumes = \"text/plain\", produces = \"application/json\")"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts facts = springRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api/x"));
    assertRouteConsumes(facts, CALLEE, List.of("text/plain"));
    assertRouteProduces(facts, CALLEE, List.of("application/json"));
  }

  /**
   * The Quarkus method-override keep pin: the class qualified Consumes
   * occurrence drops on the escape file, but the method supplies its
   * own media — the effective media comes from the method (the slot
   * merge discards the class abstention), so the class-media decline
   * must NOT suppress the route on the Quarkus lane either.
   */
  @Test
  void escapeDeclinedQuarkusClassMediaMethodOverrideKeepsTheRoute()
      throws IOException {
    Path root = root("escape-quarkus-class-media-method-override");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.Consumes;\n"
            + "import jakarta.ws.rs.GET;\n"
            + "@Path(\"/api\") @jakarta.ws.rs.Consumes(\"text/plain\") public class Usage {\n"
            + "  int \\u0061ux = 1;\n"
            + "  @Path(\"/items\") @Consumes(\"application/json\") @GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertRouteConsumes(facts, CALLEE, List.of("application/json"));
  }

  /**
   * The owner-authorized Spring METHOD-media suppression (the exit
   * ensemble's run3 HIGH, probe-confirmed): a mixed METHOD block
   * (simple @GetMapping("/x") + qualified canonical
   * @GetMapping(consumes=...)) on an escape file supplies the path
   * from the simple occurrence while the qualified occurrence's media
   * drop empties the method supply — the route would publish with the
   * INHERITED class media. The fixture is INVALID Java (duplicate
   * non-repeatable annotation, the k357u deliberate-syntax-error
   * precedent); the textual seam scans it by design.
   */
  @Test
  void escapeDeclinedQualifiedSpringMethodMappingMediaSuppressesTheRoute()
      throws IOException {
    Path root = root("escape-qualified-spring-method-media");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import org.springframework.web.bind.annotation.RestController;\n"
            + "import org.springframework.web.bind.annotation.RequestMapping;\n"
            + "import org.springframework.web.bind.annotation.GetMapping;\n"
            + "@RestController\n"
            + "@RequestMapping(value = \"/api\", consumes = \"text/plain\")\n"
            + "public class Usage {\n"
            + "  int \\u0061ux = 1;\n"
            + "  @GetMapping(\"/x\")\n"
            + "  @org.springframework.web.bind.annotation.GetMapping(consumes = \"application/json\")\n"
            + "  public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts facts = springRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of());
    // The escape-free control twin: both occurrences attribute — the
    // route keeps the method's consumed media.
    Path controlRoot = root("escape-qualified-spring-method-media-control");
    write(controlRoot, "demo/Usage.java",
        "package demo;\n"
            + "import org.springframework.web.bind.annotation.RestController;\n"
            + "import org.springframework.web.bind.annotation.RequestMapping;\n"
            + "import org.springframework.web.bind.annotation.GetMapping;\n"
            + "@RestController\n"
            + "@RequestMapping(value = \"/api\", consumes = \"text/plain\")\n"
            + "public class Usage {\n"
            + "  @GetMapping(\"/x\")\n"
            + "  @org.springframework.web.bind.annotation.GetMapping(consumes = \"application/json\")\n"
            + "  public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts control = springRoutes(temp, controlRoot);
    assertRoutePaths(control, CALLEE, List.of("/api/x"));
    assertRouteConsumes(control, CALLEE, List.of("application/json"));
  }

  /**
   * The mixed-supply conjunct (the out9 HIGH, defect 2): a SIMPLE
   * Consumes supplying real media beside the qualified dropped one
   * does not suppress - the method's own partial real media publish
   * (miss-direction, the standing mixed-supply residual). The pre-fix Quarkus arm
   * lacked the supply conjunct and suppressed this shape (RED:
   * expected [/api/items], was []).
   */
  @Test
  void mixedSupplyMethodMediaKeepsTheRoute()
      throws IOException {
    Path root = root("mixed-supply-method-media");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.Consumes;\n"
            + "import jakarta.ws.rs.GET;\n"
            + "@Path(\"/api\") public class Usage {\n"
            + "  int \\u0061ux = 1;\n"
            + "  @Path(\"/items\") @Consumes(\"text/plain\")"
            + " @jakarta.ws.rs.Consumes(\"application/json\") @GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertRouteConsumes(facts, CALLEE, List.of("text/plain"));
    Path controlRoot = root("mixed-supply-method-media-control");
    write(controlRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.Consumes;\n"
            + "import jakarta.ws.rs.GET;\n"
            + "@Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @Consumes(\"text/plain\")"
            + " @jakarta.ws.rs.Consumes(\"application/json\") @GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts control = quarkusRoutes(temp, controlRoot);
    assertRoutePaths(control, CALLEE, List.of("/api/items"));
    // Both spellings attribute escape-free - the union's ORDER is
    // consult-dependent, so the pin is set-shaped, not order-shaped.
    assertTrue(control.frameworkFacts().stream()
        .filter(item -> item.callee().equals(CALLEE))
        .findFirst().orElseThrow()
        .selectionCriteria().consumes().stream()
        .anyMatch(c -> c.contains("text/plain"))
        && control.frameworkFacts().stream()
        .filter(item -> item.callee().equals(CALLEE))
        .findFirst().orElseThrow()
        .selectionCriteria().consumes().stream()
        .anyMatch(c -> c.contains("application/json")),
        "the escape-free twin unions both spellings' media");
  }

  /**
   * The sentinel single-type abstention:
   * {@code import other.int.Path;} is a sentinel (int is a keyword)
   * whose name is unrecoverable — the compile-error unit must NOT
   * resolve the canonical as proven (boolean abstention, no reason).
   */
  @Test
  void sentinelSingleTypeImportAbstainsTheCanonicalProof() throws IOException {
    Path root = root("sentinel-single-type");
    write(root, "demo/Usage.java",
        usage("import jakarta.ws.rs.*;\nimport jakarta.ws.rs.Path;\n"
            + "import other.int.Path;\n"));
    assertEquals(WildcardBindingResolution.Verdict.UNPROVABLE,
        seamVerdict(root),
        "the sentinel import must not let the canonical resolve as"
            + " proven");
  }

  /**
   * The folded static conflict: a folded
   * single-static {@code import static other.Holder.P\u0061th;} is
   * invisible to the textual prefix matcher yet conflicts with the
   * folded canonical — the union view keeps it, so the unit abstains.
   */
  @Test
  void foldedConflictingStaticImportAbstainsTheCanonicalProof()
      throws IOException {
    Path root = root("folded-static-conflict");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  public @interface Path { String value() default \"\"; }\n}\n");
    write(root, "demo/Usage.java",
        usage("import jakarta.ws.rs.*;\nimport jakarta.ws.rs.P\\u0061th;\n"
            + "import static other.Holder.P\\u0061th;\n"));
    assertEquals(WildcardBindingResolution.Verdict.UNPROVABLE,
        seamVerdict(root),
        "the conflicting folded static import must not vanish behind"
            + " the textual matcher's blindness");
  }

  /**
   * The sentinel retain: the single-static-shaped
   * sentinel {@code import static other.int.Path;} is matched by the
   * textual arm of the prefix view and must STAY there — the kind
   * consult's UNKNOWN → UNPROVABLE chain; without the retain the
   * sentinel vanishes and the canonical wrongly proves.
   */
  @Test
  void sentinelSingleStaticPrefixStaysInTheKindConsult() throws IOException {
    Path root = root("sentinel-static-prefix");
    write(root, "demo/Usage.java",
        usage("import jakarta.ws.rs.*;\nimport jakarta.ws.rs.Path;\n"
            + "import static other.int.Path;\n"));
    assertEquals(WildcardBindingResolution.Verdict.UNPROVABLE,
        seamVerdict(root),
        "the sentinel prefix keeps the kind-consult abstention chain");
  }

  /**
   * The canonical-alone control: the SAME canonical
   * pair with NO competing static import proves — the retain never
   * abstains a clean unit.
   */
  @Test
  void canonicalPairWithoutStaticCompetitionStillProves() throws IOException {
    Path root = root("canonical-pair-alone");
    write(root, "demo/Usage.java",
        usage("import jakarta.ws.rs.*;\nimport jakarta.ws.rs.Path;\n"));
    assertEquals(WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seamVerdict(root),
        "the canonical pair proves without a competing static");
  }

  /**
   * The folded-DOT static sentinel at the kind
   * consult: {@code import static other\u002eint\u002ePath;} folds to
   * keyword-separated segments — no literal dot, no textual match —
   * the marker's foldedSentinel disjunct carries it and the canonical
   * cannot prove.
   */
  @Test
  void foldedDotStaticSentinelFiresTheKindConsultMarker() throws IOException {
    Path root = root("folded-dot-kind-consult");
    write(root, "demo/Usage.java",
        usage("import jakarta.ws.rs.*;\nimport jakarta.ws.rs.Path;\n"
            + "import static other\\u002eint\\u002ePath;\n"));
    assertEquals(WildcardBindingResolution.Verdict.UNPROVABLE,
        seamVerdict(root),
        "the folded-DOT sentinel reaches the kind consult via the"
            + " marker — never vanishes");
  }

  /**
   * The escaped-star (inside): {@code import
   * static p.int.\u002a;} — the raw slice has no literal star, so the
   * marker fires — over-abstain, the decline direction. UNPROVABLE,
   * never PROVEN.
   */
  @Test
  void escapedStarSentinelAbstainsViaTheMarker() throws IOException {
    Path root = root("escaped-star-marker");
    write(root, "demo/Usage.java",
        usage("import jakarta.ws.rs.*;\nimport jakarta.ws.rs.Path;\n"
            + "import static p.int.\\u002a;\n"));
    assertEquals(WildcardBindingResolution.Verdict.UNPROVABLE,
        seamVerdict(root),
        "the escaped star over-abstains — decline-safe, receipted");
  }

  /**
   * The escape-OUTSIDE-star (the both-true shape):
   * {@code import static \u0073tatic.other.*;} — starRobust is TRUE (the
   * raw slice ends {@code .*;}), so the marker is SUPPRESSED and the
   * star never shadows (JLS 6.4.1): the canonical PROVES; the
   * suppliers' folded disjunct still supplies there.
   */
  @Test
  void escapeOutsideStarStillNeverShadows() throws IOException {
    Path root = root("escape-outside-star");
    write(root, "demo/Usage.java",
        usage("import jakarta.ws.rs.*;\nimport jakarta.ws.rs.Path;\n"
            + "import static \\u0073tatic.other.*;\n"));
    assertEquals(WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seamVerdict(root),
        "the star-shaped both-true sentinel never shadows — the"
            + " canonical proves (k202c's class)");
  }

  /**
   * The folded-recognition control: the FOLDED canonical alone
   * ({@code jakarta.ws.rs.P\u0061th;}) proves — the union view's
   * folded recognition never abstains a clean unit. (Distinct from
   * the plain-pair control: this cell fails if the folded spelling
   * alone stops being recognized.)
   */
  @Test
  void foldedCanonicalAloneStillProves() throws IOException {
    Path root = root("folded-canonical-alone");
    write(root, "demo/Usage.java",
        usage("import jakarta.ws.rs.*;\nimport jakarta.ws.rs.P\\u0061th;\n"));
    assertEquals(WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seamVerdict(root),
        "the folded canonical import proves — no competing static");
  }

  @Test
  void nonCanonicalSingleTypeImportShadowsUnmarked() throws IOException {
    Path root = root("noncanonical-single-type");
    write(root, "other/Path.java",
        "package other;\npublic @interface Path { String value() default \"\"; }\n");
    write(root, "demo/Usage.java",
        usage("import other.Path;\nimport jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the non-canonical import binds the site — SHADOWED, no marker");
    assertEquals("", routeDiagnostics(facts, CALLEE));
    assertEquals(WildcardBindingResolution.Verdict.SHADOWED,
        seamVerdict(root),
        "the seam returns SHADOWED for the non-canonical single-type import");
  }

  // ------------------------------------------------------------------
  // Cell 3 — the poison wiring: an entry-gate UNKNOWN reaches the
  // fact-level slot with the exact reason, degrading the definite
  // SHADOWED exit (the cell-2b control carries no marker).
  // ------------------------------------------------------------------

  @Test
  void entryGateUnknownPoisonsTheShadowedExit() throws IOException {
    Path root = root("poison-shadowed");
    write(root, "other/Path.java",
        "package other;\npublic @interface Path { String value() default \"\"; }\n");
    write(root, "demo/Usage.java",
        usage("import other.Path;\nimport static Path;\nimport jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "the definite SHADOWED is degraded over the error-typed site");
    assertTrue(routeDiagnostics(facts, CALLEE).contains("malformed_static_import:Path"),
        "the poison reason rides the fact-level slot");
  }

  // ------------------------------------------------------------------
  // Cell 3b — the PROVEN-poisoned exit (the P-k2a conflict: a
  // name-matching single-static-TYPE import beside a single-type
  // import is a compile error — the abstention is DURABLE; the T-5
  // kind gate RESOLVES the import TYPE and the merged view's conflict
  // machinery carries the abstention). The VALUE keeps the canonical
  // policy's canonicalSimple admission (upstream of the fold — the
  // visibility-only contract: the marked fact keeps its textual
  // value); the poison discriminates on the MARKER + reason (a
  // ladder without the poison wrapper mints no marker).
  // ------------------------------------------------------------------

  @Test
  void entryGateUnknownPoisonsTheProvenExit() throws IOException {
    Path root = root("poison-proven");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  public @interface Path { String value() default \"\"; }\n}\n");
    write(root, "demo/Usage.java",
        usage("import jakarta.ws.rs.Path;\n"
            + "import static other.Holder.Path;\nimport jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "the definite PROVEN is degraded over the error-typed site — the"
            + " UNKNOWN is loud, the value keeps its textual admission");
    assertTrue(routeDiagnostics(facts, CALLEE)
            .contains("duplicate_single_type_import:Path"),
        "the static-type × single-type conflict reason rides the"
            + " fact-level slot (the T-5 kind resolution retired the"
            + " kind-unresolved vocabulary for this shape)");
  }

  // ------------------------------------------------------------------
  // Cell 3c — the mirror-first precedence over the wildcard marker:
  // an authoritative mirror answer (the canonical stub) resolves the
  // binding — no marker, no wildcard reason (a GREEN regression pin:
  // the wiring's mirror-first discipline is unchanged). The
  // mirror-UNATTRIBUTABLE combination (a unique covering mirror that
  // cannot answer, beside an entry-gate UNKNOWN) keeps the mirror
  // evidence winning firstPresent, so the wildcard reason is dropped
  // — a residual REGISTERED on parent #264 (single evidence slot per
  // fact-arm, mirror-first; the vocabularies stay disjoint per the
  // JavacAbstentionEvidence javadoc pins), not pinned here: the
  // unrenderable-mirror trigger is the JVM-sensitive quoted-value
  // machinery outside this tier's harness.
  // ------------------------------------------------------------------

  @Test
  void mirrorAnswerBypassesTheFoldUnderEntryGateUnknown() throws IOException {
    Path root = root("mirror-answered");
    write(root, "jakarta/ws/rs/Path.java",
        "package jakarta.ws.rs;\npublic @interface Path { String value() default \"\"; }\n");
    // The T-5 re-base (round-1 review, finding 4): the FIELD fixture
    // resolves NON_TYPE under the kind gate and the entry-gate
    // UNKNOWN disappears — the private member type keeps the
    // kind-unresolved pin DURABLE (P-k6a's class).
    write(root, "other/Consts.java",
        "package other;\npublic class Consts {\n"
            + "  private @interface Path { String value() default \"\"; }\n}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Consts.Path;\nimport jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the mirror answers the binding authoritatively — no marker");
    assertEquals("", routeDiagnostics(facts, CALLEE));
  }

  // ------------------------------------------------------------------
  // Cell 3d — reason co-existence: the static-scan reason and the
  // duplicate-import reason ride ONE list in collection order (the
  // static scan precedes the single-type arm).
  // ------------------------------------------------------------------

  @Test
  void duplicateAndPoisonReasonsCoexistInOrder() throws IOException {
    Path root = root("reason-coexistence");
    write(root, "demo/Usage.java",
        usage("import jakarta.ws.rs.Path;\nimport javax.ws.rs.Path;\n"
            + "import static Path;\nimport jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE));
    String reasons = routeDiagnostics(facts, CALLEE);
    assertTrue(reasons.contains("malformed_static_import:Path")
            && reasons.contains("duplicate_single_type_import:Path"),
        "both reasons ride one list: " + reasons);
    assertTrue(reasons.indexOf("malformed_static_import:Path")
            < reasons.indexOf("duplicate_single_type_import:Path"),
        "collection order preserved: " + reasons);
  }

  // ------------------------------------------------------------------
  // Cell 4 — the marker (and its reason) ride ONLY the AFFECTED
  // callee's fact — callee-scoped evidence, never a global findFirst.
  // ------------------------------------------------------------------

  @Test
  void markerAndReasonRideOnlyTheAffectedFact() throws IOException {
    Path root = root("callee-scoped");
    write(root, "demo/Usage.java",
        usage("import static Path;\nimport jakarta.ws.rs.*;\n"));
    write(root, "demo/Clean.java",
        "package demo;\n"
        + "@jakarta.ws.rs.Path(\"/clean\") public class Clean {\n"
        + "  @jakarta.ws.rs.Path(\"/other\") @jakarta.ws.rs.GET public String g(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE));
    assertTrue(routeDiagnostics(facts, CALLEE).contains("malformed_static_import:Path"));
    assertRoutePaths(facts, "demo.Clean#g", List.of("/clean/other"));
    assertEquals("", routeAbstentionCode(facts, "demo.Clean#g"),
        "the clean callee carries neither marker nor reason");
    assertEquals("", routeDiagnostics(facts, "demo.Clean#g"));
  }

  // ------------------------------------------------------------------
  // Cell 5 — the boundary family for the single-static-import scan
  // (AGENTS: probed by run, never by inspection).
  // ------------------------------------------------------------------

  @Test
  void exactBoundaryTwoSegmentImportCollectsPrefixReason() throws IOException {
    Path root = root("boundary-two-segment");
    write(root, "other/Path.java", "package other;\npublic class Path {}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Path;\nimport jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE));
    assertTrue(routeDiagnostics(facts, CALLEE).contains("static_import_kind_unresolved:other"),
        "the minimum well-formed prefix is the exact boundary: "
            + routeDiagnostics(facts, CALLEE));
  }

  @Test
  void whitespaceTolerantImportCollectsStrippedPrefixReason() throws IOException {
    Path root = root("boundary-whitespace");
    write(root, "other/Holder.java", "package other;\npublic class Holder {\n"
        + "  public class Path {}\n}\n");
    write(root, "demo/Usage.java",
        usage("import static other . Holder . Path ;\nimport jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE));
    assertTrue(routeDiagnostics(facts, CALLEE)
            .contains("static_import_kind_unresolved:other.Holder"),
        "whitespace is legal around every dot; the captured prefix is stripped: "
            + routeDiagnostics(facts, CALLEE));
  }

  /**
   * The single-type-import view is facts-first — the
   * FOLDED spelling (JLS 3.3) is invisible to the regex but exact on
   * the facts lane; the compact spelling keeps its parity on both
   * arms.
   */
  @Test
  void singleTypeImportFqnsFoldTheEscapedSpelling() throws IOException {
    for (String spelling : List.of(
        "import other.P\\u0061th;", "import other.Path;")) {
      Path root = root("folded-single-type-import");
      write(root, "other/Path.java", "package other;\npublic class Path {}\n");
      write(root, "demo/Usage.java", """
          package demo;
          %s
          @jakarta.ws.rs.Path("/api") public class Usage { }
          """.formatted(spelling));
      SourceMetadataScanner scanner =
          WildcardTestHarness.scanner("folded-single-type-import", root, temp);
      SourceMetadataScannerState.SourceFile file =
          scanner.sourceFile("demo.Usage").orElseThrow();
      assertEquals(List.of("other.Path"),
          WildcardBindingResolution.singleTypeImportFqns(file, "Path"),
          "the " + spelling + " spelling resolves through the view");
    }
  }

  /**
   * CR 5068837812, the lane view: on the facts-null lane (a
   * top-level statement drops every import fact) the FOLDED keyword
   * entry STAYS in the single-type list — the guard reads the raw
   * capture, never the ignorable-stripped value — while the plain
   * spaced-static and keyword-dot spellings still never enter it.
   */
  @Test
  void foldedStaticStaysInTheLaneWhileThePlainFormsDiscard()
      throws IOException {
    Path root = root("folded-static-lane");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "int probe = 1;\n"
            + "import stat\u200Cic.other.Path;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage { }\n");
    SourceMetadataScanner scanner =
        WildcardTestHarness.scanner("folded-static-lane", root, temp);
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.Usage").orElseThrow();
    assertEquals(List.of("static.other.Path", "jakarta.ws.rs.Path"),
        WildcardBindingResolution.singleTypeImportFqns(file, "Path"),
        "the folded keyword entry competes beside the canonical import");
    Path plainRoot = root("folded-static-plain-control");
    write(plainRoot, "demo/Usage.java",
        "package demo;\n"
            + "int probe = 1;\n"
            + "import static other.Path;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage { }\n");
    SourceMetadataScanner plainScanner =
        WildcardTestHarness.scanner("folded-static-plain-control", plainRoot, temp);
    assertEquals(List.of("jakarta.ws.rs.Path"),
        WildcardBindingResolution.singleTypeImportFqns(
            plainScanner.sourceFile("demo.Usage").orElseThrow(), "Path"),
        "the plain spaced-static form never enters the list");
    Path keywordRoot = root("folded-static-keyword-control");
    write(keywordRoot, "demo/Usage.java",
        "package demo;\n"
            + "int probe = 1;\n"
            + "import static.other.Path;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage { }\n");
    SourceMetadataScanner keywordScanner =
        WildcardTestHarness.scanner("folded-static-keyword-control", keywordRoot, temp);
    assertEquals(List.of("jakarta.ws.rs.Path"),
        WildcardBindingResolution.singleTypeImportFqns(
            keywordScanner.sourceFile("demo.Usage").orElseThrow(), "Path"),
        "the keyword-dot form still discards");
  }

  @Test
  void commentMaskedImportCollectsNoReason() throws IOException {
    Path root = root("boundary-comment");
    write(root, "demo/Usage.java",
        usage("// import static other.Holder.Path;\nimport jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "the plain-wildcard abstention still fires the marker");
    assertEquals("", routeDiagnostics(facts, CALLEE),
        "import-like text inside comments is masked — no entry-gate reason");
  }

  @Test
  void nonMatchingStaticImportNameCollectsNoReason() throws IOException {
    Path root = root("boundary-nonmatching");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder { public static final Object Get = new Object(); }\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Get;\nimport jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE));
    assertEquals("", routeDiagnostics(facts, CALLEE),
        "an import of a different name never enters the site's adjudication");
  }

  @Test
  void multipleMatchingStaticImportsCollectOneReasonEach() throws IOException {
    Path root = root("boundary-multiple");
    // The T-5 re-base: member-free holders resolve NON_TYPE (no kind
    // reason); a private member type keeps the kinds UNKNOWN so the
    // one-reason-per-import pin stays live (P-k6a's class).
    write(root, "other/Holder.java", "package other;\npublic class Holder {\n"
        + "  private @interface Path { String value() default \"\"; }\n}\n");
    write(root, "third/Pkg.java", "package third;\npublic class Pkg {\n"
        + "  private @interface Path { String value() default \"\"; }\n}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Path;\nimport static third.Pkg.Path;\n"
            + "import jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE));
    String reasons = routeDiagnostics(facts, CALLEE);
    assertTrue(reasons.contains("static_import_kind_unresolved:other.Holder")
            && reasons.contains("static_import_kind_unresolved:third.Pkg"),
        "one reason per matching import, both in the list: " + reasons);
  }

  @Test
  void keywordDotStaticImportShapeCollectsMalformedReason() throws IOException {
    Path root = root("boundary-keyword-dot");
    write(root, "demo/Usage.java",
        usage("import static.Path;\nimport jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    // `import static.Path;` — `static` is a keyword, never a package:
    // the legacy extractor captures the pseudo-FQN `static.Path`, the
    // ladder's filtered view refuses it, and the widened scan collects
    // the malformed reason — never a definite verdict over the
    // error-typed site.
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE));
    assertTrue(routeDiagnostics(facts, CALLEE).contains("malformed_static_import:Path"),
        "the keyword-dot shape reaches the reason channel: "
            + routeDiagnostics(facts, CALLEE));
  }

  /**
   * CR 5068837812: on the facts-null lane (a top-level statement
   * drops every import fact) the FOLDED keyword spelling
   * (stat+U+200C+ic) stays a competing single-type entry — the
   * keyword guard reads the raw capture, never the
   * ignorable-stripped value — so the canonical jakarta Path import
   * beside it fires the duplicate-import abstention, never a
   * PROVEN_CANONICAL definite.
   */
  @Test
  void foldedStaticImportCompetesAndAbstainsTheCanonicalProof()
      throws IOException {
    Path root = root("folded-static-competing");
    write(root, "demo/Usage.java",
        usage("int probe = 1;\n"
            + "import stat\u200Cic.other.Path;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "the folded static entry competes - the duplicate abstention "
            + "fires, never a proven canonical: " + facts.frameworkFacts());
    assertTrue(routeDiagnostics(facts, CALLEE)
            .contains("duplicate_single_type_import:Path"),
        "the duplicate reason rides the fact-level slot: "
            + routeDiagnostics(facts, CALLEE));
  }

  @Test
  void malformedStaticImportOfAnotherNameStillPoisons() throws IOException {
    Path root = root("boundary-malformed-other-name");
    write(root, "demo/Usage.java",
        usage("import jakarta.ws.rs.Path;\nimport static Get;\nimport jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    // The one-segment grammar error types the WHOLE compilation unit,
    // whatever the imported name (the round-2 javac probe): the
    // definite PROVEN over the canonical import is degraded and the
    // reason's detail carries the imported name. The VALUE keeps the
    // canonical policy's canonicalSimple admission.
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "never a definite verdict over an error-typed compilation unit");
    assertTrue(routeDiagnostics(facts, CALLEE).contains("malformed_static_import:Get"),
        "the reason detail carries the imported name: "
            + routeDiagnostics(facts, CALLEE));
  }

  @Test
  void spacedDuplicateSingleTypeImportsAbstainWithReason() throws IOException {
    Path root = root("boundary-spaced-duplicate");
    write(root, "other/Path.java",
        "package other;\npublic @interface Path { String value() default \"\"; }\n");
    write(root, "demo/Usage.java",
        usage("import jakarta.ws.rs.Path;\nimport other . Path;\nimport jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    // CodeRabbit round 2 on PR #329: the whitespace-qualified
    // non-canonical duplicate is invisible to the shared legacy
    // extractor — the ladder's own whitespace-tolerant type-import
    // scan must still see the distinct pair and abstain. The VALUE
    // keeps the canonical policy's canonicalSimple admission.
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE));
    assertTrue(routeDiagnostics(facts, CALLEE).contains("duplicate_single_type_import:Path"),
        "the spaced duplicate reaches the reason channel: "
            + routeDiagnostics(facts, CALLEE));
  }

  @Test
  void keywordDotStaticImportOfAnotherNameStillPoisons() throws IOException {
    Path root = root("boundary-keyword-dot-other-name");
    write(root, "other/Holder.java", "package other;\npublic class Holder {}\n");
    write(root, "demo/Usage.java",
        usage("import jakarta.ws.rs.Path;\nimport static.other.Holder.Get;\n"
            + "import jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    // CodeRabbit round 2 on PR #329: the keyword-dot shape is
    // malformed REGARDLESS of its final name (`static` is a keyword,
    // never a package — the whole statement is a compile error): the
    // malformed branch fires BEFORE the name check. The VALUE keeps
    // the canonical policy's canonicalSimple admission.
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE));
    assertTrue(routeDiagnostics(facts, CALLEE)
            .contains("malformed_static_import:other.Holder.Get"),
        "the keyword-dot shape poisons whatever name it carries: "
            + routeDiagnostics(facts, CALLEE));
  }

  @Test
  void malformedSingleTypeImportPoisonsTheProvenExit() throws IOException {
    Path root = root("boundary-malformed-type-import");
    write(root, "demo/Usage.java",
        usage("import jakarta.ws.rs.Path;\nimport Path;\nimport jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    // CodeRabbit round 4 on PR #329: a one-segment TYPE import
    // (`import Path;` — the grammar requires a qualified name) makes
    // the whole compilation unit error-typed, whatever the name: the
    // arm's PROVEN over the canonical import is degraded and the
    // malformed reason rides the slot. The VALUE keeps the canonical
    // policy's canonicalSimple admission.
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE));
    assertTrue(routeDiagnostics(facts, CALLEE).contains("malformed_single_type_import:Path"),
        "the malformed type import reaches the reason channel: "
            + routeDiagnostics(facts, CALLEE));
  }

  @Test
  void classFirstSelectionPreservesTheMethodWildcardsReasons() throws IOException {
    Path root = root("class-first-reason-merge");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  public @interface Path { String value() default \"\"; }\n}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.Path;\n"
        + "import jakarta.ws.rs.*;\n"
        + "import static other.Holder.Path;\n"
        + "@jakarta.ws.rs.Path(\"/api\") @Produces(\"text/csv\")\n"
        + "public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    // CodeRabbit round 4 on PR #329: the class @Produces arm's marker
    // (empty reasons — its own adjudication names Produces, not Path)
    // wins the class-first selection, but the METHOD arm's conflict
    // reason must not be dropped: same-code wildcard markers merge
    // their reason snapshots, class-first identity kept. (The T-5
    // fold: the kind RESOLVES TYPE — the static-type × single-type
    // conflict carries the abstention.)
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE));
    assertTrue(routeDiagnostics(facts, CALLEE)
            .contains("duplicate_single_type_import:Path"),
        "the method arm's reason survives the class-first selection: "
            + routeDiagnostics(facts, CALLEE));
    assertEquals("demo.Usage", routeAbstentionMember(facts, CALLEE),
        "the class-first identity is pinned — a method-first flip would"
            + " render the method member here: "
            + routeAbstentionMember(facts, CALLEE));
  }

  @Test
  void staticxNonStatementExitsShadowedViaTheArm() throws IOException {
    Path root = root("boundary-staticx");
    write(root, "staticx/y/Path.java",
        "package staticx.y;\npublic @interface Path { String value() default \"\"; }\n");
    write(root, "demo/Usage.java",
        usage("import staticx.y.Path;\nimport jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    // `import staticx.y.Path;` is a single-TYPE import of the name (the
    // keyword boundary keeps it out of the static scan): the arm exits
    // SHADOWED — declined, NO marker (a GREEN regression pin: the
    // keyword boundary and the importedTypes fallback agree with main).
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("", routeAbstentionCode(facts, CALLEE));
    assertEquals("", routeDiagnostics(facts, CALLEE));
  }

  // ------------------------------------------------------------------
  // Cells 6a-6d — the leak-under-wildcard flip family: a value-nested
  // wildcard-bound simple occurrence under a wrapper annotation. Main
  // extracts each leak today (the trust-and-mark fold); T-1 declines
  // it with the marker (PLAN-316 §5 — the full sweep across all four
  // route arms).
  // ------------------------------------------------------------------

  @Test
  void wildcardLeakInClassBlockDeclines() throws IOException {
    Path root = root("leak-class");
    write(root, "demo/WrapPath.java",
        "package demo;\n"
        + "import jakarta.ws.rs.Path;\n"
        + "public @interface WrapPath {\n"
        + "  Path value();\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") @WrapPath(@Path(\"/leak\")) public class Usage {\n"
        + "  @jakarta.ws.rs.GET public String h(String r) { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "the class-arm leak declines under the T-1 abstention guard");
  }

  @Test
  void wildcardLeakInMethodBlockDeclines() throws IOException {
    Path root = root("leak-method");
    write(root, "demo/WrapPath.java",
        "package demo;\n"
        + "import jakarta.ws.rs.Path;\n"
        + "public @interface WrapPath {\n"
        + "  Path value();\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @WrapPath(@Path(\"/leak\")) @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "the method-arm leak declines under the T-1 abstention guard");
  }

  @Test
  void wildcardMediaLeakInClassBlockDeclines() throws IOException {
    Path root = root("leak-media-class");
    write(root, "demo/WrapProduces.java",
        "package demo;\n"
        + "import jakarta.ws.rs.Produces;\n"
        + "public @interface WrapProduces {\n"
        + "  Produces value();\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") @WrapProduces(@Produces(\"text/csv\"))\n"
        + "public class Usage {\n"
        + "  @jakarta.ws.rs.GET public String h(String r) { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRouteProduces(facts, CALLEE, List.of());
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE));
  }

  @Test
  void wildcardMediaLeakInMethodBlockDeclines() throws IOException {
    Path root = root("leak-media-method");
    write(root, "demo/WrapConsumes.java",
        "package demo;\n"
        + "import jakarta.ws.rs.Consumes;\n"
        + "public @interface WrapConsumes {\n"
        + "  Consumes value();\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @WrapConsumes(@Consumes(\"text/csv\")) @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRouteConsumes(facts, CALLEE, List.of());
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE));
  }

  // ------------------------------------------------------------------
  // Cell 7 — the duplicate-import abstention: an illegal JLS 7.5.1
  // distinct duplicate (the all-canonical jakarta+javax parity pair)
  // never mints a definite verdict. The VALUE keeps the canonical
  // policy's canonicalSimple admission (canonicalImport is anyMatch —
  // upstream of the fold); the abstention discriminates on the MARKER
  // + reason.
  // ------------------------------------------------------------------

  @Test
  void duplicateSingleTypeImportsAbstainWithReason() throws IOException {
    Path root = root("duplicate-single-type");
    write(root, "demo/Usage.java",
        usage("import jakarta.ws.rs.Path;\nimport javax.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE));
    assertTrue(routeDiagnostics(facts, CALLEE).contains("duplicate_single_type_import:Path"),
        "the duplicate reason rides the fact-level slot");
  }

  // ------------------------------------------------------------------
  // Cell 8 — the import × namesake pairwise cell (AGENTS interaction
  // law). The MEMBER half is a GREEN regression pin (main already
  // declines it): the member shadows the single-type import (JLS
  // 6.4.1) and the arm must never mint PROVEN over a namesake site.
  // The TOP-LEVEL half is RED: the same-CU top-level namesake beside a
  // single-type import of the name is a compile error (JLS 7.5.1) —
  // the conflict reason rides the slot.
  // ------------------------------------------------------------------

  @Test
  void memberNamesakeShadowsTheSingleTypeImport() throws IOException {
    Path root = root("namesake-member");
    write(root, "demo/Usage.java",
        usageWithMemberNamesake("import jakarta.ws.rs.Path;\nimport jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the member namesake shadows the import — SHADOWED, no marker, no fabrication");
    assertEquals("", routeDiagnostics(facts, CALLEE));
  }

  @Test
  void memberNamesakeWithMalformedStaticImportAbstains() throws IOException {
    Path root = root("namesake-member-poison");
    write(root, "demo/Usage.java",
        usageWithMemberNamesake("import static Path;\nimport jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    // The poison wrapper reaches the namesake rung's SHADOWED exit:
    // never a definite verdict over an error-typed site.
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "the namesake SHADOWED is degraded over the error-typed site");
    assertTrue(routeDiagnostics(facts, CALLEE).contains("malformed_static_import:Path"),
        "the malformed-static reason rides the fact-level slot");
  }

  @Test
  void topLevelNamesakeWithMalformedStaticImportAbstains() throws IOException {
    Path root = root("namesake-top-level-poison");
    write(root, "demo/Usage.java",
        usageWithTopLevelNamesake("import static Path;\nimport jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "the namesake SHADOWED is degraded over the error-typed site");
    assertTrue(routeDiagnostics(facts, CALLEE).contains("malformed_static_import:Path"));
  }

  @Test
  void memberNamesakeWithDuplicateImportsAbstainsWithReason() throws IOException {
    Path root = root("namesake-member-duplicate");
    write(root, "demo/Usage.java",
        usageWithMemberNamesake("import jakarta.ws.rs.Path;\nimport javax.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    // The member namesake vetoes the simple occurrence at the CANONICAL
    // policy too (the axis-5 mechanism) — the value declines; the
    // duplicate reason is collected BEFORE the namesake rung, so the
    // namesake site never hides it.
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "the duplicate reason is collected BEFORE the namesake rung — a"
            + " namesake site never hides the duplicate");
    assertTrue(routeDiagnostics(facts, CALLEE)
            .contains("duplicate_single_type_import:Path"),
        "the duplicate reason rides the fact-level slot");
  }

  @Test
  void topLevelNamesakeBesideSingleTypeImportAbstainsWithReason() throws IOException {
    Path root = root("namesake-top-level");
    write(root, "demo/Usage.java",
        usageWithTopLevelNamesake("import jakarta.ws.rs.Path;\nimport jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    // The VALUE keeps the canonical policy's canonicalSimple admission
    // (upstream of the fold); the compile-error conflict discriminates
    // on the MARKER + reason.
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE));
    assertTrue(routeDiagnostics(facts, CALLEE)
            .contains("single_type_import_namesake_conflict:Path"),
        "the import-line conflict reason rides the fact-level slot");
  }

  @Test
  void ignoredSelfImportBesideTopLevelNamesakeShadowsUnmarked() throws IOException {
    Path root = root("namesake-self-import");
    write(root, "demo/Usage.java",
        usageWithTopLevelNamesake("import demo.Path;\nimport jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    // JLS 7.5.1 (CodeRabbit round 3 on PR #329): the single-type
    // import naming the compilation unit's OWN top-level type is
    // IGNORED (redundant, not erroneous) — the namesake governs:
    // SHADOWED, no marker (main's observable, pinned).
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("", routeAbstentionCode(facts, CALLEE));
    assertEquals("", routeDiagnostics(facts, CALLEE));
    assertEquals(WildcardBindingResolution.Verdict.SHADOWED,
        seamVerdict(root),
        "the seam returns SHADOWED: the ignored import leaves the view");
  }

  @Test
  void selfImportBesideOtherImportKeepsOnlyTheConflictReason() throws IOException {
    Path root = root("namesake-self-import-plus-other");
    write(root, "other/Path.java",
        "package other;\npublic @interface Path { String value() default \"\"; }\n");
    write(root, "demo/Usage.java",
        usageWithTopLevelNamesake(
            "import demo.Path;\nimport other.Path;\nimport jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    // The fresh-eyes probe receipt: the self-import filter runs
    // upstream of the duplicate collection, so the ignored import never
    // enters the duplicate count — the genuinely-different import
    // keeps the conflict reason and the marker, and the duplicate
    // reason stays absent (both outcomes are UNPROVABLE; this pins
    // WHICH reasons ride the slot).
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE));
    String reasons = routeDiagnostics(facts, CALLEE);
    assertTrue(reasons.contains("single_type_import_namesake_conflict:Path"),
        "the different-type import keeps the conflict: " + reasons);
    assertTrue(!reasons.contains("duplicate_single_type_import:Path"),
        "the ignored self-import never enters the duplicate count: " + reasons);
  }

  /**
   * The escaped static import beside the single-type import: the CU
   * is COMPILED_ERRORS (javac rejects the escaped static import
   * itself — a static import takes only accessible static members),
   * so the seam must never mint a binding verdict over a file with no
   * javac binding. The decline rides the kind-consult abstention
   * channel: the escape sits inside import territory, so the
   * facts-gated escape reason does not fire — the ImportTree facts
   * carry the statement javac-grounded and the sentinel prefix stays
   * in the kind consult (the dedupe against the folded-static cells:
   * this pins the channel, never a sibling re-derivation). The route
   * VALUE lane admits: the qualified class mapping and the
   * single-type-import-bound method mapping are javac-grounded and
   * the import-position escape does not arm the facts-gated
   * route-lane guards — the BINDING/VALUE split is the pin, and the
   * seam's ambiguity surfaces at BOTH visibility channels (the
   * adjudication reasons above and the route fact's
   * wildcard-ambiguous marker below).
   */
  @Test
  void escapedStaticImportBesideSingleTypeDeclinesAtTheSeam()
      throws IOException {
    Path root = root("escaped-static-import");
    write(root, "com/other/Path.java",
        "package com.other;\n"
            + "public @interface Path { String value() default \"\"; }\n");
    write(root, "demo/Usage.java",
        usage("import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "import static com.other.\\u0050ath;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    WildcardBindingResolution.Adjudication adjudication =
        seamAdjudication(root);
    assertTrue(seamMirror(root).errorCodesFor(
            root.resolve("demo/Usage.java").toAbsolutePath().normalize())
            .contains("compiler.err.static.imp.only.classes.and.interfaces"),
        "compile-health premise: the CU is COMPILED_ERRORS — javac "
            + "rejects the escaped static import itself");
    assertEquals(WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "the seam declines over a CU javac rejects — never a minted "
            + "binding verdict; adjudication: " + adjudication);
    assertTrue(adjudication.reasons().stream()
            .anyMatch(reason -> reason.startsWith("static_import_kind_unresolved")),
        "the decline is VISIBLE at the kind-consult abstention channel "
            + "(the facts-gated escape reason does not fire for an "
            + "import-position escape); reasons: " + adjudication.reasons());
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("route_values_wildcard_ambiguous",
        routeAbstentionCode(facts, CALLEE),
        "the value lane admits the javac-grounded values and the seam's "
            + "ambiguity surfaces at the fact channel too — BOTH "
            + "visibility channels carry the decline, never a fabricated "
            + "PROVEN value");
  }

  /**
   * The RESOLUTION twin of {@code escapedStaticImportBesideSingleTypeDeclinesAtTheSeam} : the escaped static
   * import becomes LEGAL — the holder declares a nested annotation
   * type {@code Path} (the parent's {@code com.other.Path} holder is
   * rejected by javac itself), and the single-type import beside it
   * is DROPPED (a resolved single-static import beside a single-type
   * import of the same simple name is a JLS 7.5.1/7.5.3 compile
   * error — the shape cannot be both "BesideSingleType" and CLEAN).
   * The CU compiles CLEAN (the jakarta types are in-scan stubs), so
   * the seam resolves the static import's PROVEN shadow over the
   * on-demand supply (JLS 6.4.1) — a BINDING verdict, never the
   * kind-consult abstention.
   */
  @Test
  void escapedStaticImportResolvesAtTheSeam() throws IOException {
    Path root = root("escaped-static-resolves");
    write(root, "jakarta/ws/rs/Path.java",
        "package jakarta.ws.rs;\n"
            + "public @interface Path { String value() default \"\"; }\n");
    write(root, "jakarta/ws/rs/GET.java",
        "package jakarta.ws.rs;\npublic @interface GET { }\n");
    write(root, "com/other/Holder.java",
        "package com.other;\n"
            + "public class Holder {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java", usage(
        "import jakarta.ws.rs.*;\n"
            + "import static com.other.Holder.\\u0050ath;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    WildcardBindingResolution.Adjudication adjudication =
        seamAdjudication(root);
    assertTrue(seamMirror(root).errorCodesFor(
            root.resolve("demo/Usage.java").toAbsolutePath().normalize())
            .isEmpty(),
        "compile-health premise: the escaped static import DECODES to the "
            + "legal import static com.other.Holder.Path (JLS 3.3) — the "
            + "CU compiles CLEAN");
    assertEquals(WildcardBindingResolution.Verdict.SHADOWED,
        adjudication.verdict(),
        "the seam resolves the static import's PROVEN shadow over the "
            + "on-demand supply (JLS 6.4.1) — a binding verdict, never the "
            + "kind-consult abstention; adjudication: " + adjudication);
    assertTrue(adjudication.reasons().stream()
            .noneMatch(reason ->
                reason.startsWith("static_import_kind_unresolved")),
        "the kind consult RESOLVES the decoded import — no kind-consult "
            + "abstention rides the slot; reasons: " + adjudication.reasons());
    // The resolved shadow OWNS the method's @Path binding (Holder.Path,
    // not jakarta's) — the method route legitimately drops; the class
    // route stays via its QUALIFIED @jakarta.ws.rs.Path mapping. The
    // parent cell's [/api/items] observable is the ABSTENTION lane's
    // (values admitted under ambiguity); this is the RESOLVED lane's.
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    // The compile premise the resolved lane rests on: the mirror
    // COMPILED the unit and it is CLEAN (the escaped static import
    // decodes; the jakarta stubs resolve through the wildcard).
    assertTrue(seamMirror(root).compiledUnit(
            root.resolve("demo/Usage.java"))
            && seamMirror(root).errorCodesFor(
                root.resolve("demo/Usage.java").toAbsolutePath().normalize())
                .isEmpty(),
        "compile-health premise: the resolved lane's unit is CLEAN");
  }

  /**
   * an escape-formed block comment
   * (backslash-u002f backslash-u002a opening, backslash-u002a
   * backslash-u002f closing — the fixture text block carries the
   * literal escape sequences) hides the ghost occurrence from javac
   * but not from the raw masker — the text is a COMMENT to javac
   * (probed: the CU compiles CLEAN with only
   * {@code @jakarta.ws.rs.GET} live) yet stays a raw simple
   * occurrence. The head guard must not hand comment text the
   * PROVEN_CANONICAL exit: the lift requires a parse-backed check
   * that each raw occurrence corresponds to a javac-parsed
   * annotation; the ghost has none.
   */
  @Test
  void escapeFormedCommentGhostDoesNotReceiveProvenCanonical()
      throws IOException {
    Assumptions.assumeTrue(JavacSourceSymbolIndex.enabled());
    Path root = root("escape-formed-comment-ghost");
    write(root, "jakarta/ws/rs/Path.java",
        "package jakarta.ws.rs;\n"
            + "public @interface Path { String value() default \"\"; }\n");
    write(root, "jakarta/ws/rs/GET.java",
        "package jakarta.ws.rs;\npublic @interface GET { }\n");
    write(root, "demo/Usage.java", """
        package demo;
        import jakarta.ws.rs.Path;
        import jakarta.ws.rs.*;
        public class Usage {
          int \\u0061ux = 1;
          \\u002f\\u002a @Path("/ghost") \\u002a\\u002f
          @jakarta.ws.rs.GET public String h(String r) { return r; }
        }
        """);
    assertTrue(seamMirror(root).errorCodesFor(
            root.resolve("demo/Usage.java").toAbsolutePath().normalize())
            .isEmpty(),
        "compile-health premise: the ghost @Path is javac comment "
            + "text — only @jakarta.ws.rs.GET is live and the CU is "
            + "CLEAN");
    WildcardBindingResolution.Adjudication adjudication =
        seamAdjudication(root);
    assertEquals(WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "comment text never receives PROVEN_CANONICAL — the raw "
            + "occurrence has no javac-parsed backing; adjudication: "
            + adjudication);
    assertTrue(adjudication.reasons().contains("unicode_escape_present"),
        "the decline is VISIBLE at the escape channel; reasons: "
            + adjudication.reasons());
    // The benign-escape control: a LIVE @Path occurrence on the same
    // escaped shape is parse-backed and KEEPS the PROVEN exit — the
    // correspondence check never over-declines benign escapes. Driven
    // on the PRODUCTION member-anchored shape (the method row's Site
    // carries the method): a null-member site is the class-header
    // lane's shape, whose backing is TYPE-LEVEL only — the live METHOD
    // occurrence is out of that lane's anchor by design.
    Path controlRoot = root("escape-formed-comment-ghost-control");
    write(controlRoot, "jakarta/ws/rs/Path.java",
        "package jakarta.ws.rs;\n"
            + "public @interface Path { String value() default \"\"; }\n");
    write(controlRoot, "jakarta/ws/rs/GET.java",
        "package jakarta.ws.rs;\npublic @interface GET { }\n");
    write(controlRoot, "demo/Usage.java", """
        package demo;
        import jakarta.ws.rs.Path;
        import jakarta.ws.rs.*;
        public class Usage {
          int \\u0061ux = 1;
          @Path("/real") @jakarta.ws.rs.GET public String h(String r) { return r; }
        }
        """);
    SourceMetadataScanner controlScanner =
        new SourceMetadataScanner(seamContext(controlRoot));
    SourceMetadataScannerState.SourceFile controlFile =
        controlScanner.sourceFile("demo.Usage").orElseThrow();
    SourceMetadataScannerState.MethodInfo controlMethod =
        SourceMetadataScanner.methods(controlFile).stream()
            .filter(m -> m.name().equals("h")).findFirst().orElseThrow();
    assertEquals(WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        WildcardBindingResolution.adjudicate(
            new WildcardBindingResolution.Site(
                controlScanner, controlFile, "demo.Usage",
                controlMethod.annotationBlock(), false, false, controlMethod),
            "Path", AnnotationSurfaceRegistry.canonicalSet(
                AnnotationSurfaceRegistry.row(
                    AnnotationSurfaceRegistry.Kind.ROUTE_METHOD_VALUE, "Path")))
            .verdict(),
        "the benign-escape control keeps the PROVEN exit — the live "
            + "occurrence is parse-backed on the member-anchored shape");
  }

  /**
   * The member-anchored ghost pin (the seam's discriminating cell):
   * a LIVE parsed annotation on a SIBLING method never backs a ghost
   * in another method's region — the pre-fix owner-anchored any-match
   * would have borrowed the sibling's backing (the false-DEFINITE
   * direction); the member anchor reads the SITE's own member. The
   * ghost site declines; the live sibling's own site keeps the
   * PROVEN exit.
   */
  @Test
  void memberAnchoredGhostNeverBorrowsASiblingsParsedAnnotation()
      throws IOException {
    Assumptions.assumeTrue(JavacSourceSymbolIndex.enabled());
    Path root = root("ghost-member-anchored");
    write(root, "jakarta/ws/rs/Path.java",
        "package jakarta.ws.rs;\n"
            + "public @interface Path { String value() default \"\"; }\n");
    write(root, "jakarta/ws/rs/GET.java",
        "package jakarta.ws.rs;\npublic @interface GET { }\n");
    write(root, "demo/Usage.java", """
        package demo;
        import jakarta.ws.rs.Path;
        import jakarta.ws.rs.*;
        public class Usage {
          int \\u0061ux = 1;
          @Path("/real") @jakarta.ws.rs.GET public String h(String r) { return r; }
          \\u002f\\u002a @Path("/ghost") \\u002a\\u002f
          @jakarta.ws.rs.GET public String g(String r) { return r; }
        }
        """);
    assertTrue(seamMirror(root).errorCodesFor(
            root.resolve("demo/Usage.java").toAbsolutePath().normalize())
            .isEmpty(),
        "compile-health premise: the ghost @Path is javac comment "
            + "text — the CU is CLEAN");
    SourceMetadataScanner scanner =
        new SourceMetadataScanner(seamContext(root));
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.Usage").orElseThrow();
    SourceMetadataScannerState.MethodInfo ghostMethod =
        SourceMetadataScanner.methods(file).stream()
            .filter(m -> m.name().equals("g")).findFirst().orElseThrow();
    // The ghost site: the raw block carries ONLY the ghost occurrence
    // (raw count 1 — a file-scope block would pool the live sibling's
    // occurrence into raw count 2 and the test could pass with the
    // pooling regression present); the site's member is the ghost's
    // own — the sibling's parsed @Path must NOT back it.
    WildcardBindingResolution.Adjudication ghost =
        WildcardBindingResolution.adjudicate(
            new WildcardBindingResolution.Site(
                scanner, file, "demo.Usage",
                "\\u002f\\u002a @Path(\"/ghost\") \\u002a\\u002f",
                false, false, ghostMethod),
            "Path", AnnotationSurfaceRegistry.canonicalSet(
                AnnotationSurfaceRegistry.row(
                    AnnotationSurfaceRegistry.Kind.ROUTE_METHOD_VALUE, "Path")));
    assertEquals(WildcardBindingResolution.Verdict.UNPROVABLE,
        ghost.verdict(),
        "the member-anchored guard declines the ghost — the sibling's "
            + "parsed backing is out of scope; adjudication: " + ghost);
    assertTrue(ghost.reasons().contains("unicode_escape_present"),
        "the decline rides the escape channel; reasons: " + ghost.reasons());
    // The live sibling's own site (member-scoped block): its
    // occurrence is parse-backed and the PROVEN exit stands.
    SourceMetadataScannerState.MethodInfo liveMethod =
        SourceMetadataScanner.methods(file).stream()
            .filter(m -> m.name().equals("h")).findFirst().orElseThrow();
    WildcardBindingResolution.Adjudication live =
        WildcardBindingResolution.adjudicate(
            new WildcardBindingResolution.Site(
                scanner, file, "demo.Usage", liveMethod.annotationBlock(),
                false, false, liveMethod),
            "Path", AnnotationSurfaceRegistry.canonicalSet(
                AnnotationSurfaceRegistry.row(
                    AnnotationSurfaceRegistry.Kind.ROUTE_METHOD_VALUE, "Path")));
    assertEquals(WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        live.verdict(),
        "the live member's own site keeps the PROVEN exit — its "
            + "occurrence is parse-backed; adjudication: " + live);
  }

  /**
   * Round 23, r5093616169 (the qualified ghost's count
   * correspondence): a LIVE simple {@code @Path} never BACKS a
   * qualified comment ghost. The qualified occurrence's raw count
   * must include every simple-name spelling that binds to that
   * import (the simple branch's own admission conditions), so the
   * type-parameter ghost beside the live simple reads raw=2 vs
   * parsed=1 and the qualified arm declines — only "/live"
   * extracts. Compile-truth premise: the ghost is escape-formed
   * comment text inside the type-parameter list and the unit is
   * CLEAN.
   */
  @Test
  void liveSimpleNeverBacksAQualifiedTypeParamGhost() throws IOException {
    Assumptions.assumeTrue(JavacSourceSymbolIndex.enabled());
    Path root = root("ghost-qualified-beside-live-simple");
    write(root, "jakarta/ws/rs/Path.java",
        "package jakarta.ws.rs;\n"
            + "public @interface Path { String value() default \"\"; }\n");
    write(root, "demo/Usage.java", """
        package demo;
        import jakarta.ws.rs.Path;
        public class Usage {
          int \\u0061ux = 1;
          @Path("/live")
          public <T extends \\u002f\\u002a @jakarta.ws.rs.Path("/ghost") \\u002a\\u002f Object> T h() { return null; }
        }
        """);
    assertTrue(seamMirror(root).errorCodesFor(
            root.resolve("demo/Usage.java").toAbsolutePath().normalize())
            .isEmpty(),
        "compile-health premise: the qualified ghost is javac comment "
            + "text — the CU is CLEAN; the decline the cell pins is the "
            + "qualified ghost guard's, not the degradation lane's");
    SourceMetadataScanner scanner =
        new SourceMetadataScanner(seamContext(root));
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.Usage").orElseThrow();
    SourceMetadataScannerState.MethodInfo h =
        SourceMetadataScanner.methods(file).stream()
            .filter(m -> m.name().equals("h")).findFirst().orElseThrow();
    AnnotationSurfaceRegistry.AnnotationSurfaceRow row =
        AnnotationSurfaceRegistry.row(
            AnnotationSurfaceRegistry.Kind.ROUTE_METHOD_VALUE, "Path");
    List<String> values = AnnotationSurfaceRegistry.pathValuesFromArguments(
        AnnotationSurfaceRegistry.surfaceOccurrenceArguments(
            scanner, row, file, scanner.ownerTypeFor(file, h),
            h.annotationBlock(), h.name(), "method"));
    assertEquals(List.of("/live"), values,
        "the live simple @Path extracts; the qualified ghost beside it "
            + "has no parsed counterpart once the simple spelling "
            + "counts toward the occurrence total — never \"/ghost\" "
            + "over comment text; values: " + values);
  }

  /**
   * Round 23, r5093616169 (the shadow-guard necessity): a simple
   * {@code @Path} bound to a MEMBER NAMESAKE (JLS 6.4.1 — the member
   * type shadows the single-type import) does NOT count toward the
   * qualified occurrence's total — javac parses it as the namesake,
   * never the canonical annotation. The live qualified spelling keeps
   * extracting on its own parsed backing (raw=1 vs parsed=1); only
   * "/q" extracts. An unconditional simple-spelling count would read
   * raw=2 vs parsed=1 and false-decline the live qualified value.
   */
  @Test
  void shadowedSimpleNeverCountsTowardTheQualifiedTotal() throws IOException {
    Assumptions.assumeTrue(JavacSourceSymbolIndex.enabled());
    Path root = root("shadowed-simple-beside-live-qualified");
    write(root, "jakarta/ws/rs/Path.java",
        "package jakarta.ws.rs;\n"
            + "public @interface Path { String value() default \"\"; }\n");
    write(root, "demo/Usage.java", """
        package demo;
        import jakarta.ws.rs.Path;
        public class Usage {
          int \\u0061ux = 1;
          public @interface Path { String value() default ""; }
          @jakarta.ws.rs.Path("/q") @Path("/s") public String h(String r) { return r; }
        }
        """);
    SourceMetadataScanner scanner =
        new SourceMetadataScanner(seamContext(root));
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.Usage").orElseThrow();
    SourceMetadataScannerState.MethodInfo h =
        SourceMetadataScanner.methods(file).stream()
            .filter(m -> m.name().equals("h")).findFirst().orElseThrow();
    AnnotationSurfaceRegistry.AnnotationSurfaceRow row =
        AnnotationSurfaceRegistry.row(
            AnnotationSurfaceRegistry.Kind.ROUTE_METHOD_VALUE, "Path");
    List<String> values = AnnotationSurfaceRegistry.pathValuesFromArguments(
        AnnotationSurfaceRegistry.surfaceOccurrenceArguments(
            scanner, row, file, scanner.ownerTypeFor(file, h),
            h.annotationBlock(), h.name(), "method"));
    assertEquals(List.of("/q"), values,
        "the shadowed simple spelling never counts toward the "
            + "qualified total — the live qualified value keeps "
            + "extracting, the namesake-bound simple one declines; "
            + "values: " + values);
  }

  /**
   * The CLASS-HEADER lane's ghost pin: an escape-formed comment ghost
   * {@code @Path} in the class header must NEVER borrow a LIVE
   * METHOD's parsed annotation as backing. The null-member
   * (owner-anchored) lane backs header occurrences from the
   * owner-chain types' OWN type-level annotations ONLY,
   * count-compared — a method's annotation is never in scope at a
   * class header (the 2b sentinel rule: a method's members are never
   * in scope there).
   */
  @Test
  void classHeaderGhostNeverBorrowsALiveMethodAnnotation()
      throws IOException {
    Assumptions.assumeTrue(JavacSourceSymbolIndex.enabled());
    Path root = root("class-header-ghost-method-backing");
    write(root, "jakarta/ws/rs/Path.java",
        "package jakarta.ws.rs;\n"
            + "public @interface Path { String value() default \"\"; }\n");
    write(root, "jakarta/ws/rs/GET.java",
        "package jakarta.ws.rs;\npublic @interface GET { }\n");
    write(root, "demo/Usage.java", """
        package demo;
        import jakarta.ws.rs.Path;
        import jakarta.ws.rs.*;
        \\u002f\\u002a @Path("/ghost") \\u002a\\u002f
        public class Usage {
          int \\u0061ux = 1;
          @Path("/real") @jakarta.ws.rs.GET public String h(String r) { return r; }
        }
        """);
    assertTrue(seamMirror(root).errorCodesFor(
            root.resolve("demo/Usage.java").toAbsolutePath().normalize())
            .isEmpty(),
        "compile-health premise: the header ghost @Path is javac "
            + "comment text — the CU is CLEAN");
    WildcardBindingResolution.Adjudication adjudication =
        classHeaderAdjudication(root);
    assertEquals(WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "the header ghost never borrows the live method's parsed "
            + "@Path — type-level backing only, count-compared; "
            + "adjudication: " + adjudication);
    assertTrue(adjudication.reasons().contains("unicode_escape_present"),
        "the decline is VISIBLE at the escape channel; reasons: "
            + adjudication.reasons());
  }

  /**
   * The live CLASS-LEVEL control: a REAL type-level {@code @Path} on
   * the escaped shape keeps the PROVEN exit — the type-level backing
   * discipline never over-declines the real header shape.
   */
  @Test
  void classHeaderLiveAnnotationKeepsProvenCanonical()
      throws IOException {
    Assumptions.assumeTrue(JavacSourceSymbolIndex.enabled());
    Path root = root("class-header-live-annotation");
    write(root, "jakarta/ws/rs/Path.java",
        "package jakarta.ws.rs;\n"
            + "public @interface Path { String value() default \"\"; }\n");
    write(root, "jakarta/ws/rs/GET.java",
        "package jakarta.ws.rs;\npublic @interface GET { }\n");
    write(root, "demo/Usage.java", """
        package demo;
        import jakarta.ws.rs.Path;
        import jakarta.ws.rs.*;
        @Path("/api")
        public class Usage {
          int \\u0061ux = 1;
          @jakarta.ws.rs.GET public String h(String r) { return r; }
        }
        """);
    assertEquals(WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        classHeaderAdjudication(root).verdict(),
        "the real class-level @Path is type-level backed — the PROVEN "
            + "exit stands on the escaped shape");
  }

  /**
   * The ghost-beside-real-name pin (the count discipline's
   * discriminating cell): an escape-formed ghost {@code @Path} beside
   * a REAL type-level {@code @Path} in the same header — raw count 2,
   * type-level parsed count 1 — the single parsed annotation cannot
   * back both; the ghost drags the header to UNPROVABLE (anyMatch
   * would back it).
   */
  @Test
  void classHeaderGhostBesideRealAnnotationDeclines()
      throws IOException {
    Assumptions.assumeTrue(JavacSourceSymbolIndex.enabled());
    Path root = root("class-header-ghost-beside-real");
    write(root, "jakarta/ws/rs/Path.java",
        "package jakarta.ws.rs;\n"
            + "public @interface Path { String value() default \"\"; }\n");
    write(root, "jakarta/ws/rs/GET.java",
        "package jakarta.ws.rs;\npublic @interface GET { }\n");
    write(root, "demo/Usage.java", """
        package demo;
        import jakarta.ws.rs.Path;
        import jakarta.ws.rs.*;
        \\u002f\\u002a @Path("/ghost") \\u002a\\u002f
        @Path("/api")
        public class Usage {
          int \\u0061ux = 1;
          @jakarta.ws.rs.GET public String h(String r) { return r; }
        }
        """);
    assertTrue(seamMirror(root).compiledUnit(
            root.resolve("demo/Usage.java"))
            && seamMirror(root).errorCodesFor(
                root.resolve("demo/Usage.java").toAbsolutePath().normalize())
                .isEmpty(),
        "compile-health premise: the real @Path(\"/api\") is live and "
            + "parsed — the count discipline's decline is the ghost's, "
            + "not a broken fixture's");
    WildcardBindingResolution.Adjudication adjudication =
        classHeaderAdjudication(root);
    assertEquals(WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "one parsed type-level @Path cannot back a ghost beside it — "
            + "the count discipline declines the whole header; "
            + "adjudication: " + adjudication);
  }

  /**
   * The kind-gate inherited-level pin (the SEAM false-DEFINITE): the
   * holder file is escape-free and empty; its SINGLE-LEVEL superclass
   * declares the member type with an escape. The kind gate's
   * inherited walk reads the superclass's member types RAW — the
   * escaped declaration is invisible — and classifies the
   * single-static import NON_TYPE (field-form), so the wildcard
   * supplies and the seam mints a PROVEN binding javac gives to the
   * escaped inherited member. The escape-blind member view must
   * ABSTAIN (UNKNOWN — the poison wrapper carries it to every
   * definite exit), never a field-form classification.
   */
  @Test
  void escapedSuperclassHolderKindAbstainsAtTheSeam()
      throws IOException {
    Assumptions.assumeTrue(JavacSourceSymbolIndex.enabled());
    Path root = root("super-holder-kind-seam");
    write(root, "jakarta/inject/Inject.java",
        "package jakarta.inject; public @interface Inject {}\n");
    write(root, "other/SuperHolder.java", """
        package other;
        public class SuperHolder {
          public @interface Inj\\u0065ct { }
        }
        """);
    write(root, "other/Holder.java", """
        package other;
        public class Holder extends SuperHolder {
        }
        """);
    write(root, "demo/Usage.java", """
        package demo;
        import jakarta.inject.*;
        import static other.Holder.Inject;
        public class Usage {
          int \\u0061ux = 1;
          @Inject String f;
        }
        """);
    SourceMetadataScanner scanner =
        new SourceMetadataScanner(seamContext(root));
    SourceMetadataScannerState.SourceFile usage =
        scanner.sourceFile("demo.Usage").orElseThrow();
    assertTrue(seamMirror(root).errorCodesFor(
            root.resolve("demo/Usage.java").toAbsolutePath().normalize())
            .isEmpty(),
        "compile-health premise: the escaped superclass member DECODES "
            + "and the single static import resolves — the UNKNOWN the "
            + "cell pins is the fail-close's, not the degradation "
            + "lane's");
    assertEquals(WildcardBindingSuppliers.StaticImportKind.UNKNOWN,
        WildcardBindingSuppliers.singleStaticImportKindDecisionResolving(
            scanner, usage, "other.Holder", "Inject",
            new java.util.HashSet<>()).kind(),
        "the escape-blind superclass member view ABSTAINS — never the "
            + "field-form classification over an unprovable view "
            + "(probed NON_TYPE at HEAD)");
  }

  /**
   * The implements-clause pin (the interface-file tail's kind-lane
   * sibling): an interface-implementing holder whose DIRECT interface
   * file is escape-bearing keeps the implements-clause UNKNOWN
   * abstention — the pin against a regression of the clause rule that
   * the superclass belt rides.
   */
  @Test
  void escapedInterfaceHolderKindKeepsTheImplementsAbstention()
      throws IOException {
    Assumptions.assumeTrue(JavacSourceSymbolIndex.enabled());
    Path root = root("iface-holder-kind-seam");
    write(root, "jakarta/inject/Inject.java",
        "package jakarta.inject; public @interface Inject {}\n");
    write(root, "other/EscapedIface.java", """
        package other;
        public interface EscapedIface {
          public @interface Inj\\u0065ct { }
        }
        """);
    write(root, "other/ImplHolder.java", """
        package other;
        public class ImplHolder implements EscapedIface {
        }
        """);
    write(root, "demo/Usage.java", """
        package demo;
        import jakarta.inject.*;
        import static other.ImplHolder.Inject;
        public class Usage {
          int \\u0061ux = 1;
          @Inject String f;
        }
        """);
    SourceMetadataScanner scanner =
        new SourceMetadataScanner(seamContext(root));
    SourceMetadataScannerState.SourceFile usage =
        scanner.sourceFile("demo.Usage").orElseThrow();
    assertTrue(seamMirror(root).errorCodesFor(
            root.resolve("demo/Usage.java").toAbsolutePath().normalize())
            .isEmpty(),
        "compile-health premise: the single static import resolves "
            + "through the inherited interface member");
    assertEquals(WildcardBindingSuppliers.StaticImportKind.UNKNOWN,
        WildcardBindingSuppliers.singleStaticImportKindDecisionResolving(
            scanner, usage, "other.ImplHolder", "Inject",
            new java.util.HashSet<>()).kind(),
        "the implements clause keeps its UNKNOWN abstention");
  }

  /**
   * The single-static tri-state's inherited-level pin: the same
   * escaped-superclass holder shape at the VERDICT level — the
   * verdict must map to the AMBIGUOUS decline (FALSE at the
   * tri-state; the consumers' fail-closed lanes veto/abstain), never
   * the FIELD-form null over an unprovable member view.
   */
  @Test
  void escapedSuperclassHolderVerdictMapsToAmbiguous()
      throws IOException {
    Assumptions.assumeTrue(JavacSourceSymbolIndex.enabled());
    Path root = root("super-holder-verdict-seam");
    write(root, "jakarta/inject/Inject.java",
        "package jakarta.inject; public @interface Inject {}\n");
    write(root, "other/SuperHolder.java", """
        package other;
        public class SuperHolder {
          public @interface Inj\\u0065ct { }
        }
        """);
    write(root, "other/Holder.java", """
        package other;
        public class Holder extends SuperHolder {
        }
        """);
    write(root, "demo/Usage.java", """
        package demo;
        import jakarta.inject.*;
        import static other.Holder.Inject;
        public class Usage {
          int \\u0061ux = 1;
          @Inject String f;
        }
        """);
    SourceMetadataScanner scanner =
        new SourceMetadataScanner(seamContext(root));
    SourceMetadataScannerState.SourceFile usage =
        scanner.sourceFile("demo.Usage").orElseThrow();
    assertTrue(seamMirror(root).errorCodesFor(
            root.resolve("demo/Usage.java").toAbsolutePath().normalize())
            .isEmpty(),
        "compile-health premise: the single static import of the "
            + "inherited member type resolves — the FALSE the cell "
            + "pins is the fail-close's, not the degradation lane's");
    assertEquals(java.lang.Boolean.FALSE,
        MintArbitrationHolders.singleStaticImportVerdict(
            scanner, usage, "other.Holder.Inject", "Inject"),
        "the escape-blind superclass member view maps to the AMBIGUOUS "
            + "decline — never the field-form null (probed null at "
            + "HEAD)");
  }

  /**
   * The benign-super control: an escape-bearing superclass file with
   * NO member of the name — the holder is genuinely FIELD-form and
   * javac binds the wildcard. The belt fires UNKNOWN anyway (the raw
   * member view is unprovable in general — an escape anywhere in the
   * super file can corrupt any declaration), the named
   * over-abstention; the pin keeps it HONEST and decline-direction,
   * never a silent field-form classification.
   */
  @Test
  void benignEscapeSuperHolderStillAbstainsAtTheKindGate()
      throws IOException {
    Assumptions.assumeTrue(JavacSourceSymbolIndex.enabled());
    Path root = root("benign-super-kind-seam");
    write(root, "jakarta/inject/Inject.java",
        "package jakarta.inject; public @interface Inject {}\n");
    write(root, "other/SuperHolder.java", """
        package other;
        public class SuperHolder {
          int \\u0061ux = 1;
        }
        """);
    write(root, "other/Holder.java", """
        package other;
        public class Holder extends SuperHolder {
          public static int Inject = 1;
        }
        """);
    write(root, "demo/Usage.java", """
        package demo;
        import jakarta.inject.*;
        import static other.Holder.Inject;
        public class Usage {
          int \\u0061ux = 1;
          @Inject String f;
        }
        """);
    SourceMetadataScanner scanner =
        new SourceMetadataScanner(seamContext(root));
    SourceMetadataScannerState.SourceFile usage =
        scanner.sourceFile("demo.Usage").orElseThrow();
    assertTrue(seamMirror(root).errorCodesFor(
            root.resolve("demo/Usage.java").toAbsolutePath().normalize())
            .isEmpty(),
        "compile-health premise: the FIELD-form import resolves "
            + "against the holder's static field");
    assertEquals(WildcardBindingSuppliers.StaticImportKind.UNKNOWN,
        WildcardBindingSuppliers.singleStaticImportKindDecisionResolving(
            scanner, usage, "other.Holder", "Inject",
            new java.util.HashSet<>()).kind(),
        "the benign-escape super file still abstains — the raw member "
            + "view is unprovable in general; the receipted "
            + "over-abstention, decline-direction");
  }

  /**
   * The class-header lane's adjudication drive: the PRODUCTION shape
   * (the method is null, the raw block is the class annotation block,
   * both header flags true — the 2b sentinel rule).
   */
  private WildcardBindingResolution.Adjudication classHeaderAdjudication(
      Path fixtureRoot) {
    SourceMetadataScanner scanner =
        new SourceMetadataScanner(seamContext(fixtureRoot));
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.Usage").orElseThrow();
    return WildcardBindingResolution.adjudicate(
        new WildcardBindingResolution.Site(
            scanner, file, "demo.Usage", file.classAnnotationBlock(),
            true, true, null),
        "Path", AnnotationSurfaceRegistry.canonicalSet(
            AnnotationSurfaceRegistry.row(
                AnnotationSurfaceRegistry.Kind.ROUTE_CLASS_VALUE, "Path")));
  }
}
