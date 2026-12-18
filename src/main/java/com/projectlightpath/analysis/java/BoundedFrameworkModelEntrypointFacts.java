package com.projectlightpath.analysis.java;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Issue #84: emits framework_entrypoint facts for message listeners,
 * scheduled tasks, and main methods — the framework-invoked roots the
 * #71 CVE-reachability reverse walk starts from.
 *
 * <p>Certainty ladder (documented in PLAN-84 §2.2, RESOLUTION-84, and
 * re-evaluated per family by #160 / RESOLUTION-160): annotation families
 * are POSSIBLE when their source-annotation metadata family is observed
 * and UNRESOLVED otherwise; no family ever reaches DEFINITE because no
 * registration metadata exists for these mechanisms in the bounded
 * contract. Main methods are always POSSIBLE bounded candidates: the
 * declaration is Java-language evidence, and the missing input
 * (deployed launcher selection) is stated in the limitation.
 *
 * <p><b>The #160 per-family ceiling table</b> (the contract declaration
 * surface for {@code AnalysisContext.FrameworkMetadata} rows against
 * these families — what an author declaring one of these ids is
 * attesting, and why the ceiling is intrinsic under source-only
 * contracts):
 *
 * <table border="1">
 *   <caption>Entrypoint metadata families and their DEFINITE ceiling
 *   (issue #160)</caption>
 *   <tr><th>Family id</th><th>Max evidence</th><th>E4 gap (runtime
 *       container state)</th><th>Ceiling</th></tr>
 *   <tr><td>spring-listener-annotations</td><td>declaration +
 *       bean gate</td><td>bean condition/profile evaluation; listener
 *       container creation</td><td>POSSIBLE</td></tr>
 *   <tr><td>spring-scheduling-annotations</td><td>declaration + bean
 *       gate</td><td>task registration and scheduler startup at
 *       container refresh ({@code @EnableScheduling} is
 *       source-observable but not scanned)</td><td>POSSIBLE</td></tr>
 *   <tr><td>quarkus-cdi-observer-annotations</td><td>declaration + bean
 *       gate</td><td>Arc container activation; event type
 *       resolution</td><td>POSSIBLE</td></tr>
 *   <tr><td>quarkus-consume-event-annotations</td><td>declaration +
 *       Arc bean-class shape gate ({@code Gate.DECLARED_STATIC} — a
 *       declaration-shape gate, not a bean-defining annotation)</td>
 *       <td>event-bus registration is baked at build-time
 *       augmentation, but activation (config flags, bus startup) is
 *       runtime</td><td>POSSIBLE</td></tr>
 *   <tr><td>quarkus-scheduler-annotations</td><td>declaration +
 *       bean-or-declared-static gate</td><td>scheduler activation is
 *       runtime</td><td>POSSIBLE</td></tr>
 *   <tr><td>spring-quartz-job-registrations</td><td>declaration + bean
 *       gate + observed registrar call site (the only family with
 *       registration-code evidence)</td><td>registrar bean conditions;
 *       scheduler startup; trigger wiring is unobserved (the model
 *       does not model Triggers) — bounded evidence can neither prove
 *       the job fires nor that it does not; an unobserved Trigger is
 *       absence of evidence, not evidence of absence</td>
 *       <td>POSSIBLE</td></tr>
 *   <tr><td>spring-router-function-registrations</td><td>observed
 *       RouterFunctions.route call site + the @Bean router-config
 *       gate + the bound handler member (the #267 registry-c row —
 *       javac-bound member correlation)</td><td>bean conditions; the
 *       route composition tree; Builder-DSL forms are out of model
 *       (#275)</td><td>POSSIBLE</td></tr>
 *   <tr><td>servlet-entrypoints</td><td>extends-clause declaration +
 *       member shape (registry-b, #266)</td><td>servlet mapping and
 *       registration are deployment/runtime state</td>
 *       <td>POSSIBLE</td></tr>
 *   <tr><td>websocket-endpoint-entrypoints</td><td>extends-clause
 *       declaration + member shape (registry-b, #266)</td><td>endpoint
 *       registration is runtime container state</td>
 *       <td>POSSIBLE</td></tr>
 *   <tr><td>websocket-handler-entrypoints</td><td>implements-clause
 *       declaration + member shape (registry-b, #266)</td><td>handler
 *       registration is runtime container state</td>
 *       <td>POSSIBLE</td></tr>
 *   <tr><td>jms-message-listener-entrypoints</td><td>implements-clause
 *       declaration + member shape (registry-b, #266)</td><td>listener
 *       container registration is runtime container state</td>
 *       <td>POSSIBLE</td></tr>
 * </table>
 *
 * <p>The ceiling is scoped to the entrypoint (and route) families: the
 * adapter's existing DEFINITE-from-metadata precedents
 * (quarkus-generated-source-root, unique service-loader descriptors,
 * exact bean-selection rows) capture artifacts that ARE the invocation
 * binding; the evidence here is a declaration of intent that runtime
 * container state can invalidate. Promoting on it would fabricate
 * reachability roots for conditionally excluded or never-activated
 * methods — the primary bug class. Pinned by the C1/C2 kitchen-sink
 * cells in {@code FrameworkEntrypointFactsTest} (all of one framework's
 * families observed together still caps at POSSIBLE).
 */
abstract class BoundedFrameworkModelEntrypointFacts extends BoundedFrameworkModelSpringFacts
    implements FrameworkModel {

  BoundedFrameworkModelEntrypointFacts(AnalysisContext.Framework framework) {
    super(framework);
  }

  /** Metadata family that gates each entrypoint kind, per framework. */
  private static final Map<String, List<String>> SCHEDULED_METADATA =
      Map.of(
          "spring-boot", List.of("spring-scheduling-annotations"),
          "quarkus", List.of("quarkus-scheduler-annotations"));

  /** Metadata family that gates each listener mechanism, per framework. */
  private static final String SPRING_LISTENER_METADATA = "spring-listener-annotations";
  private static final String CDI_OBSERVER_METADATA = "quarkus-cdi-observer-annotations";
  private static final String CONSUME_EVENT_METADATA = "quarkus-consume-event-annotations";
  private static final String QUARTZ_JOB_METADATA = "spring-quartz-job-registrations";
  /** The #267 Router DSL registration family (the #160 ceiling table row: POSSIBLE). */
  private static final String ROUTER_FUNCTION_METADATA =
      "spring-router-function-registrations";
  private static final String ROUTER_CALLER =
      "Spring WebFlux/WebMvc.fn RouterFunctions registration";

  /** Emits listener, scheduled, main, Quartz job, Router DSL handler, and SPI super-type entrypoint facts. */
  List<SemanticCallFacts.Fact> entrypointFacts(
      AnalysisContext context, SourceMetadataScanner scanner) {
    List<SemanticCallFacts.Fact> facts = new ArrayList<>();
    facts.addAll(listenerFacts(context, scanner));
    facts.addAll(scheduledFacts(context, scanner));
    facts.addAll(mainFacts(context, scanner));
    facts.addAll(quartzFacts(context, scanner));
    facts.addAll(routerFacts(context, scanner));
    facts.addAll(spiSuperTypeFacts(context, scanner));
    return List.copyOf(facts);
  }

  /** Framework caller identity per Spring listener mechanism. */
  private static final Map<String, String> LISTENER_CALLERS = Map.ofEntries(
      Map.entry("KafkaListener", "external Kafka listener"),
      Map.entry("RabbitListener", "external RabbitMQ listener"),
      Map.entry("JmsListener", "external JMS listener"),
      Map.entry("EventListener", "Spring ApplicationContext event"),
      Map.entry("StreamListener", "Spring Cloud Stream input binding"),
      Map.entry("ServiceActivator", "Spring Integration message channel"),
      Map.entry("RabbitHandler", "external RabbitMQ listener"),
      Map.entry("KafkaHandler", "external Kafka listener"),
      Map.entry("TransactionalEventListener", "Spring transaction event dispatcher"),
      Map.entry("MessageMapping", "Spring message channel (WebSocket/RSocket)"),
      Map.entry("SqsListener", "external SQS listener"),
      Map.entry("NotificationMessageMapping", "SNS HTTP endpoint"),
      Map.entry("NotificationSubscriptionMapping", "SNS subscription endpoint"),
      Map.entry("NotificationUnsubscribeConfirmationMapping", "SNS unsubscribe endpoint"));

  /** Emits message-listener entrypoint facts with the metadata-gated ladder. */
  private List<SemanticCallFacts.Fact> listenerFacts(
      AnalysisContext context, SourceMetadataScanner scanner) {
    List<SemanticCallFacts.Fact> facts = new ArrayList<>();
    // #301 (PLAN-301 D6): the inactive-candidate-type set — an inactive
    // child contributes NO inherited-observer witness (DROP, never
    // POSSIBLE-retention). Computed ONCE per build, Quarkus arm only
    // (the observer channel is Quarkus-only).
    Set<String> inactiveWitnessTypes =
        InactiveWitnessTypes.inactiveWitnessTypes(context, scanner, framework);
    for (SourceMetadataScannerState.FrameworkEntrypointMethod listener
        : scanner.messageListenerMethods(framework, inactiveWitnessTypes)) {
      boolean quarkus = framework == AnalysisContext.Framework.QUARKUS;
      boolean observer = quarkus && listener.mechanism().equals("Observes");
      String metadataId = quarkus
          ? (observer ? CDI_OBSERVER_METADATA : CONSUME_EVENT_METADATA)
          : SPRING_LISTENER_METADATA;
      facts.add(entrypointFact(context, new EntrypointEmission(
          listener,
          context.metadataObserved(metadataId),
          quarkus
              ? (observer ? "cdi-observer-method" : "quarkus-event-consumer")
              : "spring-message-listener",
          observer
              ? "CDI event dispatcher"
              : (quarkus
                  ? "Quarkus Vert.x event bus"
                  : listenerCaller(listener.mechanism())),
          observer ? "observer_parameter_annotation" : "listener_annotation",
          metadataId,
          "Message listener registration is runtime container state;"
              + " no build-time registry is captured for this mechanism.")));
    }
    return facts;
  }

  /** Maps one Spring listener mechanism to its framework caller identity. */
  private static String listenerCaller(String mechanism) {
    return LISTENER_CALLERS.getOrDefault(mechanism,
        "Spring message listener container");
  }

  /** Emits scheduled-task entrypoint facts with the metadata-gated ladder. */
  private List<SemanticCallFacts.Fact> scheduledFacts(
      AnalysisContext context, SourceMetadataScanner scanner) {
    List<SemanticCallFacts.Fact> facts = new ArrayList<>();
    String metadataId = SCHEDULED_METADATA.get(framework.id()).get(0);
    boolean metadataAvailable = context.metadataObserved(metadataId);
    for (SourceMetadataScannerState.FrameworkEntrypointMethod scheduled
        : scanner.scheduledTaskMethods(framework)) {
      facts.add(entrypointFact(context, new EntrypointEmission(
          scheduled,
          metadataAvailable,
          framework == AnalysisContext.Framework.QUARKUS
              ? "quarkus-scheduled-task" : "spring-scheduled-task",
          framework == AnalysisContext.Framework.QUARKUS
              ? "Quarkus scheduler" : "Spring task scheduler",
          "scheduling_annotation",
          metadataId,
          "Task scheduling registration and activation conditions are"
              + " runtime container state; no build-time registry is captured.")));
    }
    return facts;
  }

  /** Emits main-method entrypoint facts (always POSSIBLE bounded candidates). */
  private List<SemanticCallFacts.Fact> mainFacts(
      AnalysisContext context, SourceMetadataScanner scanner) {
    List<SemanticCallFacts.Fact> facts = new ArrayList<>();
    for (SourceMetadataScannerState.FrameworkEntrypointMethod main
        : scanner.mainMethods()) {
      // Issue #165: mechanism values are "plain"/"quarkus" (the classic
      // protocol) and "jep512"/"jep512-quarkus" (the JEP 512 launch
      // protocol). The runner spelling is orthogonal to the protocol.
      boolean quarkusRunner = main.mechanism().equals("quarkus")
          || main.mechanism().equals("jep512-quarkus");
      boolean launchProtocol = main.mechanism().startsWith("jep512");
      facts.add(entrypointFact(context, new EntrypointEmission(
          main,
          true,
          quarkusRunner ? "quarkus-main-runner"
              : launchProtocol ? "jvm-launch-protocol-entrypoint" : "jvm-main-entrypoint",
          quarkusRunner ? "Quarkus application launcher" : "external JVM launcher",
          quarkusRunner ? "quarkus_runner_usage" : "main_declaration",
          null,
          // Launch-protocol candidates keep the launch-protocol limitation
          // (including the Quarkus runner spelling); classic mains —
          // plain and Quarkus — keep the classic limitation (CodeRabbit r1).
          launchProtocol ? LAUNCH_PROTOCOL_LIMITATION : MAIN_LIMITATION)));
    }
    return facts;
  }

  /** The classic-protocol main limitation (runner and plain arms share it). */
  private static final String MAIN_LIMITATION =
      "A declared main method does not prove the deployed launcher;"
          + " the runtime entry class selection is not captured.";

  /** The JEP 512 launch-protocol main limitation (#165). */
  private static final String LAUNCH_PROTOCOL_LIMITATION =
      "A declared launch-protocol main does not prove the deployed"
          + " launcher; the entry class selection and the instance-main"
          + " constructor requirement are not captured.";

  /**
   * Emits Quartz job entrypoint facts (issue #94 §2 registration model).
   * The fact is built through {@link SemanticCallFacts.Fact#framework}
   * directly because the quartz evidence shape is richer than the shared
   * one-evidence builder: N {@code registrar_call_site} evidences (one per
   * registrar file, the first carrying the fact attributes) plus one
   * {@code job_entry_method} evidence anchored on the job's own file.
   * The quartz attribute map is built new — the annotation-semantics map
   * in {@code entrypointFact} is not reusable (registrationMetadata with
   * ladder-tracked registrationMetadataObserved, the route-fact
   * precedent, instead of annotationMetadata).
   */
  private List<SemanticCallFacts.Fact> quartzFacts(
      AnalysisContext context, SourceMetadataScanner scanner) {
    List<SemanticCallFacts.Fact> facts = new ArrayList<>();
    boolean metadataAvailable = context.metadataObserved(QUARTZ_JOB_METADATA);
    for (SourceMetadataScannerState.QuartzJobEntrypoint quartz
        : scanner.quartzJobEntrypoints(framework)) {
      SourceMetadataScannerState.FrameworkEntrypointMethod entry = quartz.entry();
      String callee = entry.declaringType() + "#" + entry.method().name();
      SemanticCallFacts.Certainty certainty = metadataAvailable
          ? SemanticCallFacts.Certainty.POSSIBLE
          : SemanticCallFacts.Certainty.UNRESOLVED;
      List<SemanticCallFacts.Evidence> evidences = new ArrayList<>();
      Map<SourceMetadataScannerState.SourceFile,
          List<SourceMetadataScannerState.RegistrarSite>> byFile = new LinkedHashMap<>();
      for (SourceMetadataScannerState.RegistrarSite site : quartz.registrarSites()) {
        byFile.computeIfAbsent(site.file(), file -> new ArrayList<>()).add(site);
      }
      boolean first = true;
      for (List<SourceMetadataScannerState.RegistrarSite> sites : byFile.values()) {
        Map<String, String> attributes = new LinkedHashMap<>();
        if (first) {
          attributes.put("mechanism", entry.mechanism());
          attributes.put("kind", entry.kind());
          attributes.put("registrationMetadata", QUARTZ_JOB_METADATA);
          attributes.put("registrationMetadataObserved",
              Boolean.toString(metadataAvailable));
          first = false;
        }
        evidences.add(new SemanticCallFacts.Evidence(
            "registrar_call_site",
            sites.get(0).file().displayPath(),
            sites.stream().map(
                SourceMetadataScannerState.RegistrarSite::spelling).toList(),
            sites.get(0).line(),
            attributes));
      }
      evidences.add(new SemanticCallFacts.Evidence(
          "job_entry_method",
          entry.file().displayPath(),
          entry.symbols(),
          entry.method().line(),
          Map.of()));
      facts.add(SemanticCallFacts.Fact.framework(
          entrypointFactId(entry),
          context,
          new SemanticCallFacts.Fact.FrameworkInput(
              "Quartz scheduler (Spring SchedulerFactoryBean)",
              callee,
              "framework_entrypoint",
              certainty,
              "spring-quartz-job",
              evidences,
              certainty == SemanticCallFacts.Certainty.UNRESOLVED
                  ? "Entrypoint declarations were found, but the selected"
                      + " source/framework metadata is incomplete."
                  : "Quartz job registration is bounded to the"
                      + " JobBuilder.newJob @Bean seam; bean conditions and"
                      + " scheduler startup remain runtime container state.")));
    }
    return facts;
  }

  /**
   * Emits Router DSL handler entrypoint facts (#267 registry-c). ONE
   * FACT PER HANDLER MEMBER per scan — N route sites binding the same
   * handler contribute N {@code router_registration_call_site}
   * evidences grouped per config file (the first carrying the fact
   * attributes), plus one {@code handler_method} evidence anchored on
   * the handler's own file (the provenance rule guarantees it is a
   * selected source unit). Certainty is the quartzFacts ladder
   * (:238-240 verbatim): metadata-gated POSSIBLE, never DEFINITE —
   * the #160 entrypoint-ladder ceiling (registration is a declaration
   * of intent runtime container state can invalidate).
   */
  private List<SemanticCallFacts.Fact> routerFacts(
      AnalysisContext context, SourceMetadataScanner scanner) {
    if (framework != AnalysisContext.Framework.SPRING_BOOT) {
      return List.of();
    }
    Optional<Map<Path, List<RouterRouteCallSite>>> sites =
        JavacRegistrationCallSiteResolver.routerSites(scanner);
    if (sites.isEmpty() || sites.get().isEmpty()) {
      return List.of();
    }
    boolean metadataAvailable = context.metadataObserved(ROUTER_FUNCTION_METADATA);
    // CR-M3: the grouping key carries the BOUND SIGNATURE so two
    // overloaded handler methods mint TWO facts; routes binding the
    // SAME overload share one. The DISPLAY callee keeps
    // binaryName#name (the consumer contract).
    Map<String, List<RouterRouteCallSite>> byHandler = new LinkedHashMap<>();
    for (List<RouterRouteCallSite> fileSites : sites.get().values()) {
      for (RouterRouteCallSite site : fileSites) {
        byHandler.computeIfAbsent(
            site.handlerMember() + "|" + site.handlerSignature(),
            ignored -> new ArrayList<>())
            .add(site);
      }
    }
    List<SemanticCallFacts.Fact> facts = new ArrayList<>();
    for (Map.Entry<String, List<RouterRouteCallSite>> entry : byHandler.entrySet()) {
      String handlerMember = entry.getValue().get(0).handlerMember();
      Map<Path, List<RouterRouteCallSite>> byFile = new LinkedHashMap<>();
      for (RouterRouteCallSite site : entry.getValue()) {
        byFile.computeIfAbsent(site.file(), ignored -> new ArrayList<>()).add(site);
      }
      RouterRouteCallSite anchor = entry.getValue().get(0);
      String handlerDisplayPath = displayPath(scanner, anchor.handlerSourceFile());
      SemanticCallFacts.Certainty certainty = metadataAvailable
          ? SemanticCallFacts.Certainty.POSSIBLE
          : SemanticCallFacts.Certainty.UNRESOLVED;
      List<SemanticCallFacts.Evidence> evidences = new ArrayList<>();
      boolean first = true;
      for (List<RouterRouteCallSite> fileSites : byFile.values()) {
        Map<String, String> attributes = new LinkedHashMap<>();
        if (first) {
          attributes.put("mechanism", "router_dsl");
          attributes.put("kind", "router_handler");
          attributes.put("registrationMetadata", ROUTER_FUNCTION_METADATA);
          attributes.put("registrationMetadataObserved",
              Boolean.toString(metadataAvailable));
          first = false;
        }
        evidences.add(new SemanticCallFacts.Evidence(
            "router_registration_call_site",
            displayPath(scanner, fileSites.get(0).file()),
            fileSites.stream().map(RouterRouteCallSite::spelling).toList(),
            fileSites.get(0).line(),
            attributes));
      }
      evidences.add(new SemanticCallFacts.Evidence(
          "handler_method",
          handlerDisplayPath,
          List.of(handlerMember),
          anchor.handlerLine(),
          Map.of()));
      facts.add(SemanticCallFacts.Fact.framework(
          routerFactId(handlerMember, anchor, handlerDisplayPath),
          context,
          new SemanticCallFacts.Fact.FrameworkInput(
              ROUTER_CALLER,
              handlerMember,
              "framework_entrypoint",
              certainty,
              "spring-router-function",
              evidences,
              certainty == SemanticCallFacts.Certainty.UNRESOLVED
                  ? "Router handler declarations were found, but the selected"
                      + " source/framework metadata is incomplete."
                  : "Router function registration is bounded to the direct"
                      + " RouterFunctions.route @Bean seam; bean conditions, route"
                      + " composition, and the Builder DSL remain runtime"
                      + " container state out of model.")));
    }
    return facts;
  }

  /**
   * Emits SPI super-type entrypoint facts (issue #266, registry-b): the
   * annotation-less entry surfaces (servlets, websocket endpoints and
   * handlers, JMS listeners) minted from the registry rows through the
   * shared metadata-gated ladder. The quartz rows are EXCLUDED (their
   * facts keep the richer registrar evidence shape in
   * {@code quartzFacts} — the #267 boundary, PLAN-266 §1.6). The four
   * new metadata family ids join the #160 ceiling table above; until
   * the handoff producer learns them, real-world scans observe none
   * and every SPI fact stays UNRESOLVED (the ladder's safe direction;
   * the producer dependency is a stated boundary in PLAN-266 §1.3).
   */
  private static final Map<String, String> SPI_CALLERS = Map.of(
      "servlet", "servlet container (HTTP service method dispatch)",
      "websocket-endpoint", "websocket container (endpoint lifecycle)",
      "websocket-handler", "Spring WebSocket handler registry",
      "jms-listener", "external JMS listener container");

  private static final Map<String, String> SPI_LIMITATIONS = Map.of(
      "servlet",
          "Servlet mapping and registration are deployment/runtime state;"
              + " no build-time registry is captured for this mechanism.",
      "websocket-endpoint",
          "Endpoint registration is runtime container state; no build-time"
              + " registry is captured for this mechanism.",
      "websocket-handler",
          "Handler registration is runtime container state; no build-time"
              + " registry is captured for this mechanism.",
      "jms-listener",
          "Listener container registration is runtime container state;"
              + " no build-time registry is captured for this mechanism.");

  private List<SemanticCallFacts.Fact> spiSuperTypeFacts(
      AnalysisContext context, SourceMetadataScanner scanner) {
    List<SemanticCallFacts.Fact> facts = new ArrayList<>();
    for (SourceMetadataScannerState.FrameworkEntrypointMethod entry
        : scanner.spiSuperTypeEntrypoints(framework)) {
      SpiSuperTypeRegistry.SpiSuperTypeRow row =
          SpiSuperTypeRegistry.row(entry.kind());
      facts.add(entrypointFact(context, new EntrypointEmission(
          entry,
          context.metadataObserved(row.metadataId()),
          row.family(),
          SPI_CALLERS.get(row.family()),
          "spi_super_type",
          row.metadataId(),
          SPI_LIMITATIONS.get(row.family()))));
    }
    return facts;
  }

  /** The display path of one scanned source file (the sidecar-facing rendering). */
  private static String displayPath(
      SourceMetadataScanner scanner, java.nio.file.Path path) {
    java.nio.file.Path normalized = path.toAbsolutePath().normalize();
    for (SourceMetadataScannerState.SourceFile file : scanner.files()) {
      if (file.path().toAbsolutePath().normalize().equals(normalized)) {
        return file.displayPath();
      }
    }
    return normalized.toString();
  }

  /**
   * Stable identity for one Router DSL handler root: framework,
   * mechanism, member, anchor — the display path (repo-relative, the
   * entrypointFactId precedent), never the absolute checkout path, so
   * regeneration is stable across checkouts (implementation review
   * round 1).
   */
  private String routerFactId(
      String handlerMember, RouterRouteCallSite anchor, String handlerDisplayPath) {
    String identity = String.join("\u0000",
        framework.id(),
        "router_handler",
        "router_dsl",
        handlerMember,
        anchor.handlerSignature(),
        anchor.receiverFqn(),
        handlerDisplayPath,
        Integer.toString(anchor.handlerLine()));
    String readable = slug(handlerMember + "-router-dsl");
    return framework.id() + "-entrypoint-" + readable + "-"
        + digest(identity).substring(0, 16);
  }

  /** Named inputs for one entrypoint fact, so callers cannot swap fields. */
  private record EntrypointEmission(
      SourceMetadataScannerState.FrameworkEntrypointMethod entrypoint,
      boolean metadataAvailable,
      String rule,
      String caller,
      String evidenceKind,
      String metadataId,
      String limitation) {}

  /** Builds one framework_entrypoint fact from an extracted root method. */
  private SemanticCallFacts.Fact entrypointFact(
      AnalysisContext context, EntrypointEmission emission) {
    SemanticCallFacts.Certainty certainty = emission.metadataAvailable()
        ? SemanticCallFacts.Certainty.POSSIBLE
        : SemanticCallFacts.Certainty.UNRESOLVED;
    SourceMetadataScannerState.FrameworkEntrypointMethod entrypoint = emission.entrypoint();
    String callee = entrypoint.declaringType() + "#" + entrypoint.method().name();
    Map<String, String> attributes = new LinkedHashMap<>();
    attributes.put("mechanism", entrypoint.mechanism());
    attributes.put("kind", entrypoint.kind());
    if (emission.metadataId() != null) {
      attributes.put("annotationMetadata", emission.metadataId());
      attributes.put("registrationMetadataObserved", "false");
    }
    return SemanticCallFacts.Fact.framework(
        entrypointFactId(entrypoint),
        context,
        new SemanticCallFacts.Fact.FrameworkInput(
            emission.caller(),
            callee,
            "framework_entrypoint",
            certainty,
            emission.rule(),
            List.of(new SemanticCallFacts.Evidence(
                emission.evidenceKind(),
                entrypoint.file().displayPath(),
                entrypoint.symbols(),
                entrypoint.method().line(),
                attributes)),
            certainty == SemanticCallFacts.Certainty.UNRESOLVED
                ? "Entrypoint declarations were found, but the selected"
                    + " source/framework metadata is incomplete."
                : emission.limitation()));
  }

  /** Stable identity for one entrypoint root: framework, kind, mechanism, member. */
  private String entrypointFactId(
      SourceMetadataScannerState.FrameworkEntrypointMethod entrypoint) {
    String identity = String.join("\u0000",
        framework.id(),
        entrypoint.kind(),
        entrypoint.mechanism(),
        entrypoint.declaringType(),
        entrypoint.file().displayPath(),
        entrypoint.method().name(),
        entrypoint.method().parameters().replaceAll("\\s+", " ").trim(),
        entrypoint.method().returnType(),
        Integer.toString(entrypoint.method().start()));
    String readable = slug(entrypoint.declaringType() + "-" + entrypoint.method().name()
        + "-" + entrypoint.kind());
    return framework.id() + "-entrypoint-" + readable + "-" + digest(identity).substring(0, 16);
  }
}
