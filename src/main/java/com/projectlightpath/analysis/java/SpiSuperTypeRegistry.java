package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.List;

/**
 * The #266 registry-b: the declarative SPI super-type rows. A row binds
 * a framework base type (interface or abstract base) to its entrypoint
 * members — the annotation-less entry surfaces the adapter never
 * declared (the former ledger entry 1, FALSE_SILENCE).
 *
 * <p>Identity is FIXED-FQN (PLAN-266 §1.1): a clause spelling resolves
 * against the row's canonical set through the HEADER-mode guard
 * composition of {@code SpiClauseResolution} (JLS 6.4.1/6.5 precedence
 * at the clause site; the wildcard arm is EXCLUDED at entry gates, the
 * #264 family policy transplanted to type references). The member
 * selector runs in {@code SpiSuperTypeScanning} with the offset-aware
 * parameter resolution, the modifier gate, and the family binding
 * (PLAN-266 §1.2).
 *
 * <p>The two quartz rows are LEGACY-consult registry data: they carry
 * the identity the existing Quartz gate resolves today and are EXCLUDED
 * from the generic fact minting (their facts flow through
 * {@code quartzFacts} only — PLAN-266 §1.6, the #267 boundary).
 */
final class SpiSuperTypeRegistry {

  /** The clause form a row matches on. */
  enum ClauseForm { EXTENDS, IMPLEMENTS }

  /** One entrypoint member of the base: name + per-parameter canonical FQN sets. */
  record EntrypointMember(String name, List<List<String>> parameterFqns) {
    EntrypointMember {
      parameterFqns = List.copyOf(parameterFqns);
    }
  }

  /** One declarative SPI super-type row: all fields are load-bearing data. */
  record SpiSuperTypeRow(
      String family,
      List<String> canonicalFqns,
      ClauseForm clause,
      List<String> frameworks,
      List<EntrypointMember> members,
      String metadataId,
      SemanticCallFacts.Certainty ceiling,
      String rationale) {

    SpiSuperTypeRow {
      if (family == null || family.isBlank()
          || canonicalFqns == null || canonicalFqns.isEmpty()
          || clause == null || frameworks == null || frameworks.isEmpty()
          || members == null || members.isEmpty()
          || metadataId == null || metadataId.isBlank()
          || ceiling == null || rationale == null || rationale.isBlank()) {
        throw new IllegalArgumentException("malformed SPI super-type row: " + family);
      }
      canonicalFqns = List.copyOf(canonicalFqns);
      frameworks = List.copyOf(frameworks);
      members = List.copyOf(members);
    }
  }

  /**
   * The metadata-gated POSSIBLE ceiling every row declares (the #160
   * ENTRYPOINT-ladder precedent: no SPI family ever reaches DEFINITE —
   * the declaration is intent, runtime container state can invalidate
   * it; machine-checked by {@code SpiSuperTypeConsistencyTest}).
   */
  private static final SemanticCallFacts.Certainty CEILING =
      SemanticCallFacts.Certainty.POSSIBLE;

  private static List<List<String>> servletParams() {
    List<String> request = List.of(
        "jakarta.servlet.http.HttpServletRequest",
        "javax.servlet.http.HttpServletRequest");
    List<String> response = List.of(
        "jakarta.servlet.http.HttpServletResponse",
        "javax.servlet.http.HttpServletResponse");
    return List.of(request, response);
  }

  private static EntrypointMember servletMember(String name) {
    return new EntrypointMember(name, servletParams());
  }

  private static List<List<String>> jmsMessage() {
    return List.of(List.of("jakarta.jms.Message", "javax.jms.Message"));
  }

  /** The six rows (PLAN-266 §1.5 — six rows, six families). */
  static List<SpiSuperTypeRow> rows() {
    List<SpiSuperTypeRow> result = new ArrayList<>();
    result.add(new SpiSuperTypeRow("servlet",
        List.of("jakarta.servlet.http.HttpServlet",
            "javax.servlet.http.HttpServlet"),
        ClauseForm.EXTENDS,
        List.of("spring-boot", "quarkus"),
        List.of(servletMember("doGet"), servletMember("doPost"),
            servletMember("doPut"), servletMember("doDelete"),
            servletMember("doHead"), servletMember("doOptions"),
            servletMember("doTrace")),
        "servlet-entrypoints",
        CEILING,
        "#266: extends HttpServlet — doGet/doPost/doPut/doDelete/doHead/"
            + "doOptions/doTrace with the (HttpServletRequest,"
            + " HttpServletResponse) shape; service() is the container's"
            + " own dispatch, bounded out (PLAN-266 §3)."));
    result.add(new SpiSuperTypeRow("websocket-endpoint",
        List.of("jakarta.websocket.Endpoint", "javax.websocket.Endpoint"),
        ClauseForm.EXTENDS,
        List.of("spring-boot", "quarkus"),
        List.of(
            new EntrypointMember("onOpen", List.of(
                List.of("jakarta.websocket.Session", "javax.websocket.Session"),
                List.of("jakarta.websocket.EndpointConfig",
                    "javax.websocket.EndpointConfig"))),
            new EntrypointMember("onClose", List.of(
                List.of("jakarta.websocket.Session", "javax.websocket.Session"),
                List.of("jakarta.websocket.CloseReason",
                    "javax.websocket.CloseReason"))),
            new EntrypointMember("onError", List.of(
                List.of("jakarta.websocket.Session", "javax.websocket.Session"),
                List.of("java.lang.Throwable")))),
        "websocket-endpoint-entrypoints",
        CEILING,
        "#266: extends jakarta/javax.websocket.Endpoint — onOpen/onClose/"
            + "onError; java.lang.Throwable is the family-binding"
            + " pass-through parameter (PLAN-266 §1.2 step 4)."));
    result.add(new SpiSuperTypeRow("websocket-handler",
        List.of("org.springframework.web.socket.WebSocketHandler"),
        ClauseForm.IMPLEMENTS,
        List.of("spring-boot"),
        List.of(
            new EntrypointMember("afterConnectionEstablished",
                List.of(List.of("org.springframework.web.socket.WebSocketSession"))),
            new EntrypointMember("handleMessage", List.of(
                List.of("org.springframework.web.socket.WebSocketSession"),
                List.of("org.springframework.web.socket.WebSocketMessage"))),
            new EntrypointMember("afterConnectionClosed", List.of(
                List.of("org.springframework.web.socket.WebSocketSession"),
                List.of("org.springframework.web.socket.CloseStatus"))),
            new EntrypointMember("handleTransportError", List.of(
                List.of("org.springframework.web.socket.WebSocketSession"),
                List.of("java.lang.Throwable")))),
        "websocket-handler-entrypoints",
        CEILING,
        "#266: implements Spring WebSocketHandler — single-spelling row"
            + " (no family pairing); the generic WebSocketMessage<?> "
            + " parameter strips through the offset-aware resolver."));
    result.add(new SpiSuperTypeRow("jms-listener",
        List.of("jakarta.jms.MessageListener", "javax.jms.MessageListener"),
        ClauseForm.IMPLEMENTS,
        List.of("spring-boot", "quarkus"),
        List.of(new EntrypointMember("onMessage", jmsMessage())),
        "jms-message-listener-entrypoints",
        CEILING,
        "#266: implements jakarta/javax.jms.MessageListener — onMessage;"
            + " accepts class/enum/record implementors (PLAN-266 §1.2"
            + " step 1). Spring-Kafka/AWSSQS MessageListener are NOT"
            + " covered (distinct packages, follow-up rows)."));
    result.add(new SpiSuperTypeRow("quartz-job",
        List.of("org.quartz.Job"),
        ClauseForm.IMPLEMENTS,
        List.of("spring-boot"),
        List.of(new EntrypointMember("execute",
            List.of(List.of("org.quartz.JobExecutionContext")))),
        "spring-quartz-job-registrations",
        CEILING,
        "#266: LEGACY-consult registry data (QuartzJobRegistrationScanning"
            + " arm-A, PLAN-266 §1.6); excluded from generic fact minting"
            + " — the quartz facts keep their registrar evidence shape."));
    result.add(new SpiSuperTypeRow("quartz-job-bean",
        List.of("org.springframework.scheduling.quartz.QuartzJobBean"),
        ClauseForm.EXTENDS,
        List.of("spring-boot"),
        List.of(new EntrypointMember("executeInternal",
            List.of(List.of("org.quartz.JobExecutionContext")))),
        "spring-quartz-job-registrations",
        CEILING,
        "#266: LEGACY-consult registry data (QuartzJobRegistrationScanning"
            + " arm-B, PLAN-266 §1.6); excluded from generic fact minting."));
    return List.copyOf(result);
  }

  /** The four fact-minting rows (the quartz rows are LEGACY-consult only). */
  static List<SpiSuperTypeRow> mintingRows() {
    return rows().stream()
        .filter(row -> !row.metadataId().equals("spring-quartz-job-registrations"))
        .toList();
  }

  /** One row by family id (the site-consult key). */
  static SpiSuperTypeRow row(String family) {
    return rows().stream()
        .filter(row -> row.family().equals(family))
        .findFirst()
        .orElseThrow(() -> new IllegalArgumentException(
            "no SPI super-type row for " + family));
  }

  private SpiSuperTypeRegistry() {}
}
