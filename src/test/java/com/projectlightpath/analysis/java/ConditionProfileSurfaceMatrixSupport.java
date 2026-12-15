package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The #268 condition/profile lane's generated-matrix support (RED
 * stage): the test-declared row specs the GREEN registry will carry,
 * and the shared fixture/assertion builders — the PLAN-262
 * AnnotationSurfaceMatrixSupport pattern, the #268 lane edition.
 *
 * <p>RED-to-GREEN history (PLAN-268 §2): the RED stage carried the
 * sixteen row specs HERE, test-declared, because the production
 * registry still held the seventeen #262 pilot rows; at GREEN
 * (2675d744) the specs collapsed into
 * {@code AnnotationSurfaceRegistry.rows()} — ONE source of truth. Do
 * NOT re-introduce test-declared specs against the production
 * declaration; the assertSpecInventory guards the production inventory
 * now.
 *
 * <p>Assertion contract (PLAN-268 §2): the profile/condition identity
 * rides the {@code profiles}/{@code conditions} attributes of the
 * {@code bean_candidate} evidence of {@code dependency_injection}
 * facts, which materialize only when an injection fact SELECTS the
 * candidate — every cell therefore asserts the fact exists first
 * (the anti-vacuity guard). Matrix fixtures run with an EMPTY
 * classpath, so the textual channel governs (occurrence-source
 * spellings); the axis-10 stub cells are the stated exception.
 */
final class ConditionProfileSurfaceMatrixSupport {

  /** One condition/profile row spec: the identity data the adapters consume. */
  record RowSpec(String simpleName, String canonicalFqn, String kind, boolean methodBlock) {

    /** The row's canonical package (the wildcard axis's on-demand import). */
    String pkg() {
      return canonicalFqn.substring(0, canonicalFqn.lastIndexOf('.'));
    }
  }

  private static final List<String> CONDITION_NAMES = List.of(
      "Conditional", "ConditionalOnBean", "ConditionalOnMissingBean", "ConditionalOnClass",
      "ConditionalOnMissingClass", "ConditionalOnProperty", "ConditionalOnExpression");

  private static final String PROFILE_FQN =
      "org.springframework.context.annotation.Profile";

  /**
   * The INDEPENDENT per-name condition FQN map (#268-CR F5, CodeRabbit
   * F1): Conditional lives in the CONTEXT package (the Spring map's
   * spelling), the six ConditionalOn* names in the Boot package.
   * Deliberately NOT derived from the production rows — this is the
   * oracle the rows are checked against.
   */
  private static final java.util.Map<String, String> CONDITION_FQNS = java.util.Map.of(
      "Conditional", "org.springframework.context.annotation.Conditional",
      "ConditionalOnBean", "org.springframework.boot.autoconfigure.condition.ConditionalOnBean",
      "ConditionalOnMissingBean",
      "org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean",
      "ConditionalOnClass", "org.springframework.boot.autoconfigure.condition.ConditionalOnClass",
      "ConditionalOnMissingClass",
      "org.springframework.boot.autoconfigure.condition.ConditionalOnMissingClass",
      "ConditionalOnProperty",
      "org.springframework.boot.autoconfigure.condition.ConditionalOnProperty",
      "ConditionalOnExpression",
      "org.springframework.boot.autoconfigure.condition.ConditionalOnExpression");

  private static String conditionFqn(String name) {
    return CONDITION_FQNS.get(name);
  }

  /** The fixture-root stub path for one FQN (FQN-derived, the #268-CR blast-radius rule). */
  static String stubPath(String fqn) {
    return fqn.replace('.', '/') + ".java";
  }

  /**
   * The PROFILE rows — GREEN form: delegated to the production registry
   * (one source of truth; the RED stage's test-declared specs collapsed
   * into the production declaration).
   */
  static List<RowSpec> profileRows() {
    return AnnotationSurfaceRegistry.rows().stream()
        .filter(row -> row.kind() == AnnotationSurfaceRegistry.Kind.PROFILE_CLASS
            || row.kind() == AnnotationSurfaceRegistry.Kind.PROFILE_METHOD)
        .map(row -> new RowSpec(row.simpleName(), row.canonicalFqns().get(0),
            row.kind().name(),
            row.scope() == AnnotationSurfaceRegistry.Scope.METHOD_BLOCK))
        .toList();
  }

  /**
   * The CONDITION rows — GREEN form: delegated to the production registry
   * (one source of truth), in CONDITION_ANNOTATION_NAMES order.
   */
  static List<RowSpec> conditionRows() {
    return AnnotationSurfaceRegistry.CONDITION_NAMES.stream()
        .flatMap(name -> java.util.stream.Stream.of(
            AnnotationSurfaceRegistry.row(
                AnnotationSurfaceRegistry.Kind.CONDITION_CLASS, name),
            AnnotationSurfaceRegistry.row(
                AnnotationSurfaceRegistry.Kind.CONDITION_METHOD, name)))
        .map(row -> new RowSpec(row.simpleName(), row.canonicalFqns().get(0),
            row.kind().name(),
            row.scope() == AnnotationSurfaceRegistry.Scope.METHOD_BLOCK))
        .toList();
  }

  /** The RED-stage vacuity guard: the spec lists must be non-empty and exact. */
  static void assertSpecInventory(List<RowSpec> specs, int expectedSize) {
    assertEquals(expectedSize, specs.size(),
        "the test-declared row-spec inventory must be exact (the K127b vacuous-pass guard)");
    Set<String> identities = new LinkedHashSet<>();
    for (RowSpec spec : specs) {
      assertTrue(identities.add(spec.kind() + "/" + spec.simpleName()),
          () -> "duplicate row spec: " + spec);
      assertEquals(
          ("Profile".equals(spec.simpleName())
              ? PROFILE_FQN : conditionFqn(spec.simpleName())).equals(spec.canonicalFqn()),
          true,
          () -> "the canonical FQN must match the independent map: " + spec);
    }
  }

  // ------------------------------------------------------------------
  // Fixture builders (private-machinery rule: the generators carry
  // their own; the E2eFixtureSupport pattern).
  // ------------------------------------------------------------------

  /** Writes one fixture source file under {@code root}. */
  static void write(Path root, String relative, String source) throws IOException {
    Path path = root.resolve(relative);
    Files.createDirectories(path.getParent());
    Files.writeString(path, source);
  }

  /** The same-package lookalike declaration file (value-form, the §2 shape rule). */
  static String lookalikeSource(RowSpec row) {
    return "package demo;\n"
        + "public @interface " + row.simpleName() + " {\n"
        + "  String value() default \"\";\n"
        + "}\n";
  }

  /**
   * The VALUE-nested leak carrier (the K127h shape). The carrier is
   * deliberately named {@code Override} — a NON_QUALIFIER_ANNOTATIONS
   * member — so the qualifier seam stays silent: an unknown carrier
   * name would mint QUALIFIER evidence on the candidate and unmatch
   * the injection point (the qualifierless consumer), voiding the
   * anti-vacuity guard. {@code demo.Override} legally shadows the
   * java.lang on-demand spelling (JLS 6.4.1: same package wins).
   */
  static String wrapSource(RowSpec row) {
    return "package demo;\n"
        + "import " + row.canonicalFqn() + ";\n"
        + "public @interface Override {\n"
        + "  " + row.simpleName() + " value();\n"
        + "}\n";
  }

  /** The axis-10 stub annotation file (value-form; a name()-only stub cannot compile the cell). */
  static String stubSource(String fqn) {
    String pkg = fqn.substring(0, fqn.lastIndexOf('.'));
    String name = fqn.substring(fqn.lastIndexOf('.') + 1);
    return "package " + pkg + ";\n"
        + "public @interface " + name + " {\n"
        + "  String value() default \"\";\n"
        + "}\n";
  }

  /** The explicit noncanonical import control's annotation file (package other). */
  static String otherSource(RowSpec row) {
    return "package other;\n"
        + "public @interface " + row.simpleName() + " {\n"
        + "  String value() default \"\";\n"
        + "}\n";
  }

  /**
   * The admitted-candidate source: the bean gate stays canonical
   * (arm-isolation rule) and the probed annotation sits on the probed
   * block — the class header for CLASS rows, the @Produces method for
   * METHOD rows.
   */
  static String candidateSource(RowSpec row, String probedSpelling, String imports,
      String extraBody) {
    if (row.methodBlock()) {
      return "package demo;\n"
          + imports
          + "import jakarta.enterprise.context.ApplicationScoped;\n"
          + "import jakarta.enterprise.inject.Produces;\n"
          + "@ApplicationScoped public class Config {\n"
          + "  " + probedSpelling + "\n"
          + "  @Produces public Helper make() { return null; }\n"
          + extraBody
          + "}\n";
    }
    return "package demo;\n"
        + imports
        + "import jakarta.enterprise.context.ApplicationScoped;\n"
        + "@ApplicationScoped\n"
        + probedSpelling + "\n"
        + "public class Helper {\n"
        + extraBody
        + "}\n";
  }

  /** The injection consumer: an admitted bean whose field point selects the candidate. */
  static String consumerSource() {
    return "package demo;\n"
        + "import jakarta.enterprise.context.ApplicationScoped;\n"
        + "import jakarta.inject.Inject;\n"
        + "@ApplicationScoped public class Bean {\n"
        + "  @Inject Helper helper;\n"
        + "}\n";
  }

  /** The plain produced type for the METHOD-row fixtures. */
  static String helperSource() {
    return "package demo;\npublic class Helper { }\n";
  }

  // ------------------------------------------------------------------
  // The analysis + assertion helpers.
  // ------------------------------------------------------------------

  /** Quarkus-lane facts for one fixture root (empty classpath, cdi metadata observed). */
  static SemanticCallFacts analyze(Path temp, Path sourceRoot) {
    AnalysisContext context = AnalysisContext.builder()
        .id("k268-matrix-quarkus")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("k268-generated-matrix")
        .javaRelease(21)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve("classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-cdi-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"))
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
    return new JavaAnalysisAdapter().analyze(context, AnalysisGraph.empty());
  }

  /**
   * The dependency_injection facts selecting the probed candidate (the
   * anti-vacuity base): the class-row candidate renders
   * {@code demo.Helper#<init>}, the method-row producer candidate
   * renders {@code demo.Config#make}.
   */
  static List<SemanticCallFacts.Fact> helperFacts(SemanticCallFacts facts) {
    return facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .filter(item -> item.callee().startsWith("demo.Helper")
            || item.callee().equals("demo.Config#make"))
        .toList();
  }

  /** Asserts the injection fact exists (the anti-vacuity guard) and returns it. */
  static SemanticCallFacts.Fact assertFactExists(SemanticCallFacts facts) {
    List<SemanticCallFacts.Fact> found = helperFacts(facts);
    assertEquals(1, found.size(),
        "the fixture must select the candidate exactly once (anti-vacuity): " + found);
    return found.get(0);
  }

  /** One fact's bean_candidate evidence attribute ("" when absent). */
  static String attribute(SemanticCallFacts.Fact fact, String key) {
    return fact.evidence().stream()
        .filter(evidence -> evidence.attributes().containsKey(key))
        .map(evidence -> evidence.attributes().get(key))
        .findFirst()
        .orElse("");
  }

  /** The profiles attribute as a sorted set (comma-joined in the evidence). */
  static Set<String> profileSet(SemanticCallFacts.Fact fact) {
    return splitSet(attribute(fact, "profiles"));
  }

  /** The conditions attribute as a set (the evidence strings, comma-joined). */
  static Set<String> conditionSet(SemanticCallFacts.Fact fact) {
    return splitSet(attribute(fact, "conditions"));
  }

  private static Set<String> splitSet(String value) {
    if (value == null || value.isBlank()) {
      return Set.of();
    }
    Set<String> result = new LinkedHashSet<>();
    for (String part : value.split(",(?=@)|,")) {
      if (!part.isBlank()) {
        result.add(part);
      }
    }
    return Set.copyOf(result);
  }

  /** Asserts the exact profile set. */
  static void assertProfiles(SemanticCallFacts.Fact fact, Set<String> expected) {
    assertEquals(expected, profileSet(fact), () -> fact.evidence().toString());
  }

  /** Asserts the wildcard marker attribute's presence and code (or its absence). */
  static void assertWildcardMarker(SemanticCallFacts.Fact fact, String key, String code) {
    assertEquals(code, attribute(fact, key), () -> fact.evidence().toString());
  }

  private ConditionProfileSurfaceMatrixSupport() {}
}
