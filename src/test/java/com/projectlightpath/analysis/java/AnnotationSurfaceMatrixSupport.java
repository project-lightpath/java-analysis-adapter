package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * The #262 registry pilot's generated-matrix support (RED stage): the
 * test-declared row specs the GREEN registry will carry, and the
 * shared fixture/assertion builders. Per PLAN-262 §2.1: the JLS matrix
 * is IDENTICAL per row — only the canonical set and the harness
 * vary — and cells are GENERATED so no family can skip a matrix cell.
 *
 * <p>RED discipline: this class plus the five harness test classes are
 * TESTS-ONLY (zero production edits); the row specs here are the same
 * data the production {@code AnnotationSurfaceRegistry} will carry at
 * GREEN, where {@link #rows()} re-points at the production
 * declaration (one source of truth).
 */
final class AnnotationSurfaceMatrixSupport {

  /** The occurrence scope forms the pilot's rows use (schema-live; PARAMETER machinery deferred). */
  enum Scope { CLASS_HEADER, METHOD_BLOCK }

  /** The engine-adapter + cell-harness selector (the plan's seven pilot kinds). */
  enum Kind { ROUTE_CLASS_GATE, ROUTE_CLASS_VALUE, ROUTE_METHOD_VALUE, ROUTE_VERB,
    ROUTE_MEDIA_CLASS, ROUTE_MEDIA_METHOD, INJECTION_MARKER }

  /** One declarative annotation-surface row: the identity data the adapters consume. */
  record RowSpec(String simpleName, List<String> canonicalFqns, Scope scope, Kind kind,
      String rationale) {}

  private static final List<String> WS_RS_PATH = List.of("jakarta.ws.rs.Path", "javax.ws.rs.Path");
  private static final List<String> WS_RS_CONSUMES =
      List.of("jakarta.ws.rs.Consumes", "javax.ws.rs.Consumes");
  private static final List<String> WS_RS_PRODUCES =
      List.of("jakarta.ws.rs.Produces", "javax.ws.rs.Produces");

  private static List<String> verbSet(String verb) {
    return List.of("jakarta.ws.rs." + verb, "javax.ws.rs." + verb);
  }

  /**
   * The seventeen pilot rows (one row per consumed site form), with
   * per-row rationale (the javadoc-preservation rule).
   */
  static List<RowSpec> rows() {
    return List.of(
        new RowSpec("Path", WS_RS_PATH, Scope.CLASS_HEADER, Kind.ROUTE_CLASS_GATE,
            "#262: the Quarkus class route gate — jakarta/javax-only identity (the K81"
                + " lookalike family, route edition; the #259 seam-wide precedent)."),
        new RowSpec("Path", WS_RS_PATH, Scope.CLASS_HEADER, Kind.ROUTE_CLASS_VALUE,
            "#262: the Quarkus class @Path value fallback (FRV:75) — canonical identity."),
        new RowSpec("Path", WS_RS_PATH, Scope.METHOD_BLOCK, Kind.ROUTE_METHOD_VALUE,
            "#262: the Quarkus method @Path values (FRS:276-278) + the :344 presence"
                + " (methodPathsAllowed) — canonical identity, body-scoped guard."),
        new RowSpec("GET", verbSet("GET"), Scope.METHOD_BLOCK, Kind.ROUTE_VERB,
            "#262: the REST verb gate — jakarta/javax-only identity."),
        new RowSpec("POST", verbSet("POST"), Scope.METHOD_BLOCK, Kind.ROUTE_VERB,
            "#262: the REST verb gate — jakarta/javax-only identity."),
        new RowSpec("PUT", verbSet("PUT"), Scope.METHOD_BLOCK, Kind.ROUTE_VERB,
            "#262: the REST verb gate — jakarta/javax-only identity."),
        new RowSpec("PATCH", verbSet("PATCH"), Scope.METHOD_BLOCK, Kind.ROUTE_VERB,
            "#262: the REST verb gate — jakarta/javax-only identity."),
        new RowSpec("DELETE", verbSet("DELETE"), Scope.METHOD_BLOCK, Kind.ROUTE_VERB,
            "#262: the REST verb gate — jakarta/javax-only identity."),
        new RowSpec("HEAD", verbSet("HEAD"), Scope.METHOD_BLOCK, Kind.ROUTE_VERB,
            "#262: the REST verb gate — jakarta/javax-only identity."),
        new RowSpec("OPTIONS", verbSet("OPTIONS"), Scope.METHOD_BLOCK, Kind.ROUTE_VERB,
            "#262: the REST verb gate — jakarta/javax-only identity."),
        new RowSpec("Consumes", WS_RS_CONSUMES, Scope.CLASS_HEADER, Kind.ROUTE_MEDIA_CLASS,
            "#262: the media value arms (FRV:170-178) — canonical identity; the"
                + " 'ALL REST annotation-identity sites' charter reading."),
        new RowSpec("Consumes", WS_RS_CONSUMES, Scope.METHOD_BLOCK, Kind.ROUTE_MEDIA_METHOD,
            "#262: the media value arms (FRV:170-178) — canonical identity."),
        new RowSpec("Produces", WS_RS_PRODUCES, Scope.CLASS_HEADER, Kind.ROUTE_MEDIA_CLASS,
            "#262: the media value arms (FRV:170-178) — canonical identity."),
        new RowSpec("Produces", WS_RS_PRODUCES, Scope.METHOD_BLOCK, Kind.ROUTE_MEDIA_METHOD,
            "#262: the media value arms (FRV:170-178) — canonical identity."),
        new RowSpec("Inject",
            List.of("jakarta.inject.Inject", "javax.inject.Inject"),
            Scope.METHOD_BLOCK, Kind.INJECTION_MARKER,
            "#262 (issuecomment-7682242120): the injection markers gain canonical"
                + " identity beside the E-add-1 mask primitive."),
        new RowSpec("Autowired",
            List.of("org.springframework.beans.factory.annotation.Autowired"),
            Scope.METHOD_BLOCK, Kind.INJECTION_MARKER,
            "#262 (issuecomment-7682242120): the injection markers gain canonical"
                + " identity; Autowired has no javax spelling."),
        new RowSpec("Resource",
            List.of("jakarta.annotation.Resource", "javax.annotation.Resource"),
            Scope.METHOD_BLOCK, Kind.INJECTION_MARKER,
            "#262 (issuecomment-7682242120): the injection markers gain canonical"
                + " identity."));
  }

  /** The row's first (jakarta-flavored) canonical FQN — the qualified-spelling fixtures use it. */
  static String jakartaFqn(RowSpec row) {
    return row.canonicalFqns().get(0);
  }

  /** The row's javax FQN, or null when the set carries none (the javax axis skips the row). */
  static String javaxFqn(RowSpec row) {
    return row.canonicalFqns().stream()
        .filter(name -> name.startsWith("javax."))
        .findFirst()
        .orElse(null);
  }

  /** The package prefix of one FQN ("jakarta.ws.rs"). */
  static String pkgOf(String fqn) {
    return fqn.substring(0, fqn.lastIndexOf('.'));
  }

  // ------------------------------------------------------------------
  // Shared fixture / analysis builders (the zero-edit ruling: the
  // existing machinery is private to its test classes, so the
  // generator carries its own — the E2eFixtureSupport pattern).
  // ------------------------------------------------------------------

  /** Writes one fixture source file under {@code root}. */
  static void write(Path root, String relative, String source) throws IOException {
    Path path = root.resolve(relative);
    Files.createDirectories(path.getParent());
    Files.writeString(path, source);
  }

  /** The same-package lookalike declaration file for one row ("demo/Path.java"). */
  static String lookalikeSource(RowSpec row) {
    String valueMember = switch (row.kind()) {
      case ROUTE_VERB -> "";
      default -> "  String value() default \"\";\n";
    };
    return "package demo;\n"
        + "public @interface " + row.simpleName() + " {\n"
        + valueMember
        + "}\n";
  }

  /** The nested-VALUE @Wrap carrier for one row (the K127h shape). */
  static String wrapSource(RowSpec row) {
    return "package demo;\n"
        + "import " + jakartaFqn(row) + ";\n"
        + "public @interface Wrap" + row.simpleName() + " {\n"
        + "  " + row.simpleName() + " value();\n"
        + "}\n";
  }

  /** Quarkus-route facts for one fixture root (rest metadata observed). */
  static SemanticCallFacts quarkusRoutes(Path temp, Path sourceRoot) {
    return analyze(temp, AnalysisContext.Framework.QUARKUS, sourceRoot,
        List.of("quarkus-rest-annotations"));
  }

  /** Spring-route facts for one fixture root (web metadata observed). */
  static SemanticCallFacts springRoutes(Path temp, Path sourceRoot) {
    return analyze(temp, AnalysisContext.Framework.SPRING_BOOT, sourceRoot,
        List.of("spring-web-annotations"));
  }

  /** Quarkus injection facts for one fixture root (cdi metadata observed). */
  static SemanticCallFacts quarkusInjections(Path temp, Path sourceRoot) {
    return analyze(temp, AnalysisContext.Framework.QUARKUS, sourceRoot,
        List.of("quarkus-cdi-annotations"));
  }

  /** Spring injection facts for one fixture root (bean metadata observed). */
  static SemanticCallFacts springInjections(Path temp, Path sourceRoot) {
    return analyze(temp, AnalysisContext.Framework.SPRING_BOOT, sourceRoot,
        List.of("spring-bean-annotations"));
  }

  private static SemanticCallFacts analyze(Path temp, AnalysisContext.Framework framework,
      Path sourceRoot, List<String> metadataIds) {
    List<AnalysisContext.FrameworkMetadata> metadata = metadataIds.stream()
        .map(id -> new AnalysisContext.FrameworkMetadata(
            id, "source_annotations", AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"))
        .toList();
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id("k262-matrix-" + framework)
        .framework(framework)
        .frameworkVersion(framework == AnalysisContext.Framework.QUARKUS ? "3.40.1" : "2.7.18")
        .fixtureId("k262-generated-matrix")
        .javaRelease(framework == AnalysisContext.Framework.QUARKUS ? 21 : 17)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve("classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting());
    metadata.forEach(builder::frameworkMetadata);
    return new JavaAnalysisAdapter().analyze(builder.build(), AnalysisGraph.empty());
  }

  // ------------------------------------------------------------------
  // Shared assertion helpers.
  // ------------------------------------------------------------------

  /** The route facts (framework_entrypoint) whose callee matches. */
  static List<SemanticCallFacts.Fact> routes(SemanticCallFacts facts, String callee) {
    return facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("framework_entrypoint"))
        .filter(item -> item.callee().equals(callee))
        .toList();
  }

  /** Asserts the exact route count for one callee. */
  static void assertRouteCount(SemanticCallFacts facts, String callee, int expected) {
    List<SemanticCallFacts.Fact> found = routes(facts, callee);
    assertEquals(expected, found.size(),
        "route count for " + callee + "; facts: " + found);
  }

  /** Asserts the exact distinct path set for one callee's routes. */
  static void assertRoutePaths(SemanticCallFacts facts, String callee, List<String> expected) {
    List<String> paths = routes(facts, callee).stream()
        .map(item -> item.selectionCriteria().pathTemplate())
        .distinct()
        .sorted()
        .toList();
    assertEquals(expected, paths, "route paths for " + callee);
  }

  /** Asserts the exact distinct consumes set for one callee's routes. */
  static void assertRouteConsumes(SemanticCallFacts facts, String callee, List<String> expected) {
    List<String> values = routes(facts, callee).stream()
        .flatMap(item -> item.selectionCriteria().consumes().stream())
        .distinct()
        .sorted()
        .toList();
    assertEquals(expected, values, "route consumes for " + callee);
  }

  /** Asserts the exact distinct produces set for one callee's routes. */
  static void assertRouteProduces(SemanticCallFacts facts, String callee, List<String> expected) {
    List<String> values = routes(facts, callee).stream()
        .flatMap(item -> item.selectionCriteria().produces().stream())
        .distinct()
        .sorted()
        .toList();
    assertEquals(expected, values, "route produces for " + callee);
  }

  /** Asserts the exact route count for one callee with one http method. */
  static void assertRouteCountForHttpMethod(SemanticCallFacts facts, String callee,
      String httpMethod, int expected) {
    List<SemanticCallFacts.Fact> found = routes(facts, callee).stream()
        .filter(item -> item.selectionCriteria().httpMethod().equals(httpMethod))
        .toList();
    assertEquals(expected, found.size(),
        httpMethod + " route count for " + callee + "; facts: " + found);
  }

  /** The dependency-injection facts whose callee/caller mentions the member. */
  static List<SemanticCallFacts.Fact> injectionsMentioning(SemanticCallFacts facts,
      String memberFragment) {
    return facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .filter(item -> item.callee().contains(memberFragment)
            || item.caller().contains(memberFragment))
        .toList();
  }

  /** Asserts the exact injection-fact count mentioning a member fragment. */
  static void assertInjectionCount(SemanticCallFacts facts, String memberFragment, int expected) {
    List<SemanticCallFacts.Fact> found = injectionsMentioning(facts, memberFragment);
    assertEquals(expected, found.size(),
        "injection facts mentioning " + memberFragment + "; facts: " + found);
  }


  private AnnotationSurfaceMatrixSupport() {}
}
