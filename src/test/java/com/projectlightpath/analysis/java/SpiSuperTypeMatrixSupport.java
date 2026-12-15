package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * The #266 registry-b generated-matrix support (RED stage): the
 * test-declared SPI row specs the GREEN registry will carry, and the
 * shared fixture/assertion builders. Per PLAN-266 §2.1: the JLS matrix
 * is IDENTICAL per row — only the canonical set and the harness vary —
 * and cells are GENERATED so no family can skip a matrix cell.
 *
 * <p>RED discipline (the #262 pilot's): this class plus the generated
 * matrix are TESTS-ONLY (zero production edits); the row specs here are
 * the same data the production {@code SpiSuperTypeRegistry} will carry
 * at GREEN, where {@link #rows()} re-points at the production
 * declaration (one source of truth). The quartz rows are declared here
 * for inventory completeness but are EXCLUDED from the generated
 * fact-axis loop (PLAN-266 §2.1 axis 11: they are LEGACY-consult
 * registry data whose facts flow through quartzFacts only).
 *
 * <p>Lane placement: default (non-sootup) surefire lane — no cell
 * builds a SootUp scene; fixtures are in-JVM javac compilations.
 */
final class SpiSuperTypeMatrixSupport {

  /** The clause form a row matches on (PLAN-266 §1.1). */
  enum ClauseForm { EXTENDS, IMPLEMENTS }

  /** One entrypoint member of the base: name + per-parameter canonical FQN sets. */
  record MemberSpec(String name, List<List<String>> parameterFqns) {}

  /** One declarative SPI super-type row: the identity data the engine will consume. */
  record SpiRowSpec(
      String family,
      List<String> canonicalFqns,
      ClauseForm clause,
      List<String> frameworks,
      List<MemberSpec> members,
      String metadataId,
      String rationale) {

    SpiRowSpec {
      canonicalFqns = List.copyOf(canonicalFqns);
      frameworks = List.copyOf(frameworks);
      members = List.copyOf(members);
    }
  }

  // ------------------------------------------------------------------
  // The six row specs (PLAN-266 §1.5 — six rows, six families).
  // ------------------------------------------------------------------

  private static List<List<String>> servletParams() {
    List<String> request = List.of(
        "jakarta.servlet.http.HttpServletRequest",
        "javax.servlet.http.HttpServletRequest");
    List<String> response = List.of(
        "jakarta.servlet.http.HttpServletResponse",
        "javax.servlet.http.HttpServletResponse");
    return List.of(request, response);
  }

  private static MemberSpec servletMember(String name) {
    return new MemberSpec(name, servletParams());
  }

  private static List<List<String>> jmsMessage() {
    return List.of(List.of("jakarta.jms.Message", "javax.jms.Message"));
  }

  /** The six test-declared rows (the GREEN registry's data, one source of truth at GREEN). */
  static List<SpiRowSpec> rows() {
    List<SpiRowSpec> result = new ArrayList<>();
    result.add(new SpiRowSpec("servlet",
        List.of("jakarta.servlet.http.HttpServlet",
            "javax.servlet.http.HttpServlet"),
        ClauseForm.EXTENDS,
        List.of("spring-boot", "quarkus"),
        List.of(servletMember("doGet"), servletMember("doPost"),
            servletMember("doPut"), servletMember("doDelete"),
            servletMember("doHead"), servletMember("doOptions"),
            servletMember("doTrace")),
        "servlet-entrypoints",
        "#266: extends HttpServlet — doGet/doPost/doPut/doDelete/doHead/"
            + "doOptions/doTrace; service() is the container's own dispatch,"
            + " bounded out."));
    result.add(new SpiRowSpec("websocket-endpoint",
        List.of("jakarta.websocket.Endpoint", "javax.websocket.Endpoint"),
        ClauseForm.EXTENDS,
        List.of("spring-boot", "quarkus"),
        List.of(
            new MemberSpec("onOpen", List.of(
                List.of("jakarta.websocket.Session", "javax.websocket.Session"),
                List.of("jakarta.websocket.EndpointConfig",
                    "javax.websocket.EndpointConfig"))),
            new MemberSpec("onClose", List.of(
                List.of("jakarta.websocket.Session", "javax.websocket.Session"),
                List.of("jakarta.websocket.CloseReason",
                    "javax.websocket.CloseReason"))),
            new MemberSpec("onError", List.of(
                List.of("jakarta.websocket.Session", "javax.websocket.Session"),
                List.of("java.lang.Throwable")))),
        "websocket-endpoint-entrypoints",
        "#266: extends jakarta/javax.websocket.Endpoint — onOpen/onClose/"
            + "onError; java.lang.Throwable is the pass-through parameter."));
    result.add(new SpiRowSpec("websocket-handler",
        List.of("org.springframework.web.socket.WebSocketHandler"),
        ClauseForm.IMPLEMENTS,
        List.of("spring-boot"),
        List.of(
            new MemberSpec("afterConnectionEstablished",
                List.of(List.of("org.springframework.web.socket.WebSocketSession"))),
            new MemberSpec("handleMessage", List.of(
                List.of("org.springframework.web.socket.WebSocketSession"),
                List.of("org.springframework.web.socket.WebSocketMessage"))),
            new MemberSpec("afterConnectionClosed", List.of(
                List.of("org.springframework.web.socket.WebSocketSession"),
                List.of("org.springframework.web.socket.CloseStatus"))),
            new MemberSpec("handleTransportError", List.of(
                List.of("org.springframework.web.socket.WebSocketSession"),
                List.of("java.lang.Throwable")))),
        "websocket-handler-entrypoints",
        "#266: implements Spring WebSocketHandler; single-spelling row "
            + "(no family pairing)."));
    result.add(new SpiRowSpec("jms-listener",
        List.of("jakarta.jms.MessageListener", "javax.jms.MessageListener"),
        ClauseForm.IMPLEMENTS,
        List.of("spring-boot", "quarkus"),
        List.of(new MemberSpec("onMessage", jmsMessage())),
        "jms-message-listener-entrypoints",
        "#266: implements jakarta/javax.jms.MessageListener — onMessage."));
    result.add(new SpiRowSpec("quartz-job",
        List.of("org.quartz.Job"),
        ClauseForm.IMPLEMENTS,
        List.of("spring-boot"),
        List.of(new MemberSpec("execute",
            List.of(List.of("org.quartz.JobExecutionContext")))),
        "spring-quartz-job-registrations",
        "#266: LEGACY-consult registry data (QuartzJobRegistrationScanning "
            + "arm-A, PLAN-266 §1.6); excluded from generic fact minting."));
    result.add(new SpiRowSpec("quartz-job-bean",
        List.of("org.springframework.scheduling.quartz.QuartzJobBean"),
        ClauseForm.EXTENDS,
        List.of("spring-boot"),
        List.of(new MemberSpec("executeInternal",
            List.of(List.of("org.quartz.JobExecutionContext")))),
        "spring-quartz-job-registrations",
        "#266: LEGACY-consult registry data (QuartzJobRegistrationScanning "
            + "arm-B, PLAN-266 §1.6); excluded from generic fact minting."));
    return List.copyOf(result);
  }

  /** The four fact-minting families (the generated loop's row set). */
  static List<SpiRowSpec> mintingRows() {
    return rows().stream()
        .filter(row -> !row.metadataId().equals("spring-quartz-job-registrations"))
        .toList();
  }

  /** The row's first (jakarta-flavored) canonical FQN. */
  static String jakartaFqn(SpiRowSpec row) {
    return row.canonicalFqns().get(0);
  }

  /** The row's javax FQN, or null when the set carries none. */
  static String javaxFqn(SpiRowSpec row) {
    return row.canonicalFqns().stream()
        .filter(name -> name.startsWith("javax."))
        .findFirst()
        .orElse(null);
  }

  /** The simple name of one FQN. */
  static String simpleNameOf(String fqn) {
    return fqn.substring(fqn.lastIndexOf('.') + 1);
  }

  /** The package prefix of one FQN. */
  static String pkgOf(String fqn) {
    return fqn.substring(0, fqn.lastIndexOf('.'));
  }

  // ------------------------------------------------------------------
  // Shared fixture / analysis builders (the zero-edit ruling: the
  // existing machinery is private to its test classes).
  // ------------------------------------------------------------------

  /** Writes one fixture source file under {@code root}. */
  static void write(Path root, String relative, String source) throws IOException {
    Path path = root.resolve(relative);
    Files.createDirectories(path.getParent());
    Files.writeString(path, source);
  }

  /**
   * Runs the adapter over one fixture root. {@code metadataObserved}
   * false passes NO framework metadata (the #160 ladder's UNRESOLVED
   * half, PLAN-266 §2.1 axis 10).
   */
  static SemanticCallFacts analyze(Path temp, AnalysisContext.Framework framework,
      Path sourceRoot, String metadataId, boolean metadataObserved) {
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id("k266-spi-matrix-" + framework)
        .framework(framework)
        .frameworkVersion(framework == AnalysisContext.Framework.QUARKUS ? "3.40.1" : "2.7.18")
        .fixtureId("k266-spi-generated-matrix")
        .javaRelease(framework == AnalysisContext.Framework.QUARKUS ? 21 : 17)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve("classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting());
    if (metadataObserved) {
      builder.frameworkMetadata(new AnalysisContext.FrameworkMetadata(
          metadataId, "source_annotations", AnalysisContext.MetadataStatus.OBSERVED,
          "src/main/java"));
    }
    return new JavaAnalysisAdapter().analyze(builder.build(), AnalysisGraph.empty());
  }

  // ------------------------------------------------------------------
  // Shared assertion helpers (the framework_entrypoint channel).
  // ------------------------------------------------------------------

  /** The SPI entrypoint facts whose callee matches. */
  static List<SemanticCallFacts.Fact> spiFacts(SemanticCallFacts facts, String callee) {
    return facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("framework_entrypoint"))
        .filter(item -> item.callee().equals(callee))
        .toList();
  }

  /** Asserts the exact SPI fact count for one callee. */
  static void assertSpiCount(SemanticCallFacts facts, String callee, int expected) {
    List<SemanticCallFacts.Fact> found = spiFacts(facts, callee);
    assertEquals(expected, found.size(),
        "SPI fact count for " + callee + "; facts: " + found);
  }

  /** Asserts the single fact's certainty and evidence kind (the #160 ladder + the channel shape). */
  static void assertSpiPossibility(SemanticCallFacts facts, String callee,
      SemanticCallFacts.Certainty expectedCertainty) {
    List<SemanticCallFacts.Fact> found = spiFacts(facts, callee);
    assertEquals(1, found.size(), "expected exactly one fact for " + callee);
    assertEquals(expectedCertainty, found.get(0).certainty(),
        "the metadata-gated ladder for " + callee);
    assertTrue(
        found.get(0).evidence().stream()
            .anyMatch(evidence -> evidence.kind().equals("spi_super_type")),
        "the SPI evidence kind for " + callee + "; facts: " + found);
  }

  private SpiSuperTypeMatrixSupport() {}
}
