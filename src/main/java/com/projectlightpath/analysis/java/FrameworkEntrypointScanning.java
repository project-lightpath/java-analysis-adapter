package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Issue #84: framework-invoked entrypoint extraction for message
 * listeners, scheduled tasks, and main methods.
 *
 * <p>Follows the route/lifecycle pattern: canonical annotation resolution
 * (a user-defined same-simple-name lookalike never fabricates a fact),
 * bean-declaration gating on the declaring type, and a declaration-shape
 * check for main methods. Flag-independent by construction.
 *
 * <p>Issue #94 extends the listener tables (Spring messaging/integration/
 * AWS mechanisms, Quarkus {@code @ConsumeEvent}) and models the Quarkus
 * auto-add-scope build steps: a canonical {@code @ConsumeEvent} or
 * {@code @Scheduled} on a declared non-local type is itself
 * bean-registration evidence, so those mechanisms gate on declaration
 * shape instead of a bean-defining annotation.
 */
final class FrameworkEntrypointScanning {
  private FrameworkEntrypointScanning() {}

  /** One annotation mechanism: canonical FQNs plus a class-level gate. */
  record AnnotationMechanism(
      List<String> canonicalNames,
      List<ClassCoAnnotation> classCoAnnotations) {
    AnnotationMechanism {
      canonicalNames = List.copyOf(canonicalNames);
      // Map.entry rejects null values: mechanisms without a co-annotation
      // gate carry an empty list, never null (PLAN-94 round 2, finding 7).
      classCoAnnotations = List.copyOf(
          classCoAnnotations == null ? List.of() : classCoAnnotations);
    }

    static AnnotationMechanism of(String... canonicalNames) {
      return new AnnotationMechanism(List.of(canonicalNames), List.of());
    }
  }

  /** A class-level annotation required on the declaring type (any-of). */
  record ClassCoAnnotation(String simpleName, List<String> canonicalNames) {}

  /** How the declaring type qualifies for one scan (PLAN-94 §2.1). */
  private enum Gate {
    /** A bean-defining annotation or Spring @Bean registration is required. */
    BEAN,
    /** Bean-declared OR any declared non-local type (Quarkus @Scheduled). */
    BEAN_OR_DECLARED,
    /** Top-level or static-nested declared type, no bean requirement. */
    DECLARED_STATIC
  }

  /** Controller spellings that qualify a handler class (any-of). */
  private static final List<ClassCoAnnotation> CONTROLLER_GATE = List.of(
      new ClassCoAnnotation("Controller",
          List.of("org.springframework.stereotype.Controller")),
      new ClassCoAnnotation("RestController",
          List.of("org.springframework.web.bind.annotation.RestController")));

  /** Spring message-listener annotations with their canonical names. */
  private static final Map<String, AnnotationMechanism> SPRING_LISTENER_ANNOTATIONS =
      Map.ofEntries(
          Map.entry("KafkaListener", AnnotationMechanism.of(
              "org.springframework.kafka.annotation.KafkaListener")),
          Map.entry("RabbitListener", AnnotationMechanism.of(
              "org.springframework.amqp.rabbit.annotation.RabbitListener")),
          Map.entry("JmsListener", AnnotationMechanism.of(
              "org.springframework.jms.annotation.JmsListener")),
          Map.entry("EventListener", AnnotationMechanism.of(
              "org.springframework.context.event.EventListener")),
          Map.entry("StreamListener", AnnotationMechanism.of(
              "org.springframework.cloud.stream.annotation.StreamListener")),
          Map.entry("ServiceActivator", AnnotationMechanism.of(
              "org.springframework.integration.annotation.ServiceActivator")),
          Map.entry("RabbitHandler", new AnnotationMechanism(
              List.of("org.springframework.amqp.rabbit.annotation.RabbitHandler"),
              List.of(new ClassCoAnnotation("RabbitListener",
                  List.of("org.springframework.amqp.rabbit.annotation.RabbitListener"))))),
          Map.entry("KafkaHandler", new AnnotationMechanism(
              List.of("org.springframework.kafka.annotation.KafkaHandler"),
              List.of(new ClassCoAnnotation("KafkaListener",
                  List.of("org.springframework.kafka.annotation.KafkaListener"))))),
          Map.entry("TransactionalEventListener", AnnotationMechanism.of(
              "org.springframework.transaction.event.TransactionalEventListener")),
          Map.entry("MessageMapping", new AnnotationMechanism(
              List.of("org.springframework.messaging.handler.annotation.MessageMapping"),
              CONTROLLER_GATE)),
          Map.entry("SqsListener", AnnotationMechanism.of(
              "org.springframework.cloud.aws.messaging.listener.annotation.SqsListener",
              "io.awspring.cloud.sqs.annotation.SqsListener")),
          Map.entry("NotificationMessageMapping", new AnnotationMechanism(
              List.of(
                  "org.springframework.cloud.aws.messaging.endpoint.annotation.NotificationMessageMapping",
                  "io.awspring.cloud.sns.annotation.endpoint.NotificationMessageMapping"),
              CONTROLLER_GATE)),
          Map.entry("NotificationSubscriptionMapping", new AnnotationMechanism(
              List.of(
                  "org.springframework.cloud.aws.messaging.endpoint.annotation.NotificationSubscriptionMapping",
                  "io.awspring.cloud.sns.annotation.endpoint.NotificationSubscriptionMapping"),
              CONTROLLER_GATE)),
          Map.entry("NotificationUnsubscribeConfirmationMapping", new AnnotationMechanism(
              List.of(
                  "org.springframework.cloud.aws.messaging.endpoint.annotation.NotificationUnsubscribeConfirmationMapping",
                  "io.awspring.cloud.sns.annotation.endpoint.NotificationUnsubscribeConfirmationMapping"),
              CONTROLLER_GATE)));

  /** Spring scheduled-task annotation with its canonical names. */
  private static final Map<String, AnnotationMechanism> SPRING_SCHEDULED_ANNOTATIONS =
      Map.of("Scheduled", AnnotationMechanism.of(
          "org.springframework.scheduling.annotation.Scheduled"));

  /** Quarkus scheduled-task annotation with its canonical names. */
  private static final Map<String, AnnotationMechanism> QUARKUS_SCHEDULED_ANNOTATIONS =
      Map.of("Scheduled", AnnotationMechanism.of(
          "io.quarkus.scheduler.Scheduled"));

  /** CDI observer parameter annotation with its canonical names. */
  private static final Map<String, AnnotationMechanism> CDI_OBSERVES_ANNOTATIONS =
      Map.of("Observes", AnnotationMechanism.of(
          "jakarta.enterprise.event.Observes", "javax.enterprise.event.Observes"));

  /** Quarkus event-bus consumer annotation with its canonical name. */
  private static final Map<String, AnnotationMechanism> QUARKUS_CONSUME_EVENT_ANNOTATIONS =
      Map.of("ConsumeEvent", AnnotationMechanism.of(
          "io.quarkus.vertx.ConsumeEvent"));

  /** Simple-receiver Quarkus runner usage inside a main body. */
  private static final Pattern QUARKUS_RUN_SIMPLE =
      Pattern.compile("(?<![\\w$.])Quarkus\\s*\\.\\s*run\\s*\\(");

  /** Qualified Quarkus runner usage inside a main body. */
  private static final Pattern QUARKUS_RUN_QUALIFIED =
      Pattern.compile("(?<![\\w$])io\\.quarkus\\.runtime\\.Quarkus\\s*\\.\\s*run\\s*\\(");

  /** C-style single String-array parameter: the [] sits on the name. */
  private static final Pattern C_STYLE_STRING_ARRAY = Pattern.compile(
      "^(?:(?:final|@[\\w.]+)\\s+)*(?:java\\.lang\\.)?String\\s+\\w+\\s*\\[\\]\\s*$");

  /** Extracts Spring and Quarkus message-listener entrypoint methods. */
  static List<SourceMetadataScannerState.FrameworkEntrypointMethod> messageListenerMethods(
      SourceMetadataScanner scanner, AnalysisContext.Framework framework) {
    if (framework == AnalysisContext.Framework.SPRING_BOOT) {
      return entrypointMethods(scanner, framework, SPRING_LISTENER_ANNOTATIONS,
          false, "message_listener", Gate.BEAN);
    }
    // Quarkus is the union of two scans with different gates and
    // annotation positions: @Observes (parameter, bean-gated) and
    // @ConsumeEvent (method position, auto-add-scope build step modeled
    // by the declaration-shape gate).
    List<SourceMetadataScannerState.FrameworkEntrypointMethod> result = new ArrayList<>();
    result.addAll(entrypointMethods(scanner, framework, CDI_OBSERVES_ANNOTATIONS,
        true, "message_listener", Gate.BEAN));
    result.addAll(entrypointMethods(scanner, framework, QUARKUS_CONSUME_EVENT_ANNOTATIONS,
        false, "message_listener", Gate.DECLARED_STATIC));
    return List.copyOf(result);
  }

  /** Extracts Spring and Quarkus scheduled-task entrypoint methods. */
  static List<SourceMetadataScannerState.FrameworkEntrypointMethod> scheduledTaskMethods(
      SourceMetadataScanner scanner, AnalysisContext.Framework framework) {
    Map<String, AnnotationMechanism> annotations = framework == AnalysisContext.Framework.SPRING_BOOT
        ? SPRING_SCHEDULED_ANNOTATIONS : QUARKUS_SCHEDULED_ANNOTATIONS;
    // Quarkus SchedulerProcessor schedules @Scheduled methods both on
    // beans (auto-add-scope arm) and on any declared non-local type
    // (the raw-index static arm) — so the Quarkus gate is the union.
    Gate gate = framework == AnalysisContext.Framework.SPRING_BOOT
        ? Gate.BEAN : Gate.BEAN_OR_DECLARED;
    return entrypointMethods(scanner, framework, annotations, false,
        "scheduled_task", gate);
  }

  /** Shared gated scan over annotated methods for one kind. */
  private static List<SourceMetadataScannerState.FrameworkEntrypointMethod> entrypointMethods(
      SourceMetadataScanner scanner,
      AnalysisContext.Framework framework,
      Map<String, AnnotationMechanism> annotations,
      boolean parameterPosition,
      String kind,
      Gate gate) {
    List<SourceMetadataScannerState.FrameworkEntrypointMethod> result = new ArrayList<>();
    Set<String> registeredBeanTypes = registeredBeanTypes(scanner, framework);
    for (SourceMetadataScannerState.SourceFile file : scanner.files()) {
      for (SourceMetadataScannerState.MethodInfo method
          : SourceMetadataScanner.methods(file)) {
        String declaringType = scanner.typeContaining(
            file, SourceMetadataScanner.declarationStart(file, method.start()));
        if (!gateAllows(scanner, framework, gate, file, declaringType,
            registeredBeanTypes)) {
          continue;
        }
        String block = parameterPosition ? method.parameters() : method.annotationBlock();
        addMatchingMechanisms(scanner, file, method, declaringType, annotations,
            block, kind, result);
      }
    }
    return List.copyOf(result);
  }

  /** Adds one entrypoint method per canonically resolved mechanism. */
  private static void addMatchingMechanisms(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.MethodInfo method,
      String declaringType,
      Map<String, AnnotationMechanism> annotations,
      String block,
      String kind,
      List<SourceMetadataScannerState.FrameworkEntrypointMethod> result) {
    for (Map.Entry<String, AnnotationMechanism> entry : annotations.entrySet()) {
      // Evidence symbols preserve the exact source spellings (a fully
      // qualified occurrence stays qualified), the lifecycle precedent.
      List<String> symbols = SourceMetadataScanner
          .canonicalAnnotationOccurrences(file, block, entry.getKey(),
              Set.copyOf(entry.getValue().canonicalNames()))
          .stream()
          .map(SourceMetadataScannerState.AnnotationOccurrence::source)
          .distinct()
          .toList();
      if (!symbols.isEmpty() && coAnnotationsSatisfied(
          scanner, file, declaringType, entry.getValue().classCoAnnotations())) {
        result.add(new SourceMetadataScannerState.FrameworkEntrypointMethod(
            file, method, declaringType, kind, entry.getKey(), symbols));
      }
    }
  }

  /** True when any required class-level co-annotation occurs canonically. */
  private static boolean coAnnotationsSatisfied(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String declaringType,
      List<ClassCoAnnotation> required) {
    if (required.isEmpty()) {
      return true;
    }
    String classBlock = declaringTypeAnnotationBlock(scanner, file, declaringType);
    for (ClassCoAnnotation coAnnotation : required) {
      if (!SourceMetadataScanner.canonicalAnnotationOccurrences(
          file, classBlock, coAnnotation.simpleName(),
          Set.copyOf(coAnnotation.canonicalNames())).isEmpty()) {
        return true;
      }
    }
    return false;
  }

  /** Annotation-bearing declaration prefix of the declaring type. */
  private static String declaringTypeAnnotationBlock(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String declaringType) {
    if (file.typeName().equals(declaringType)) {
      return file.classAnnotationBlock();
    }
    return scanner.typeDeclaration(file, declaringType)
        .map(type -> scanner.typeAnnotationBlock(file, type.start()))
        .orElse("");
  }

  /** Extracts classic-protocol main methods, marking Quarkus runner usage. */
  static List<SourceMetadataScannerState.FrameworkEntrypointMethod> mainMethods(
      SourceMetadataScanner scanner) {
    List<SourceMetadataScannerState.FrameworkEntrypointMethod> result = new ArrayList<>();
    for (SourceMetadataScannerState.SourceFile file : scanner.files()) {
      for (SourceMetadataScannerState.MethodInfo method
          : SourceMetadataScanner.methods(file)) {
        if (!isClassicMain(scanner, file, method)) {
          continue;
        }
        String declaringType = scanner.typeContaining(
            file, SourceMetadataScanner.declarationStart(file, method.start()));
        boolean quarkusRunner = usesQuarkusRunner(scanner, file, method);
        result.add(new SourceMetadataScannerState.FrameworkEntrypointMethod(
            file,
            method,
            declaringType,
            "main",
            quarkusRunner ? "quarkus" : "plain",
            quarkusRunner
                ? List.of("public static void main(String[])", "Quarkus.run(")
                : List.of("public static void main(String[])")));
      }
    }
    return List.copyOf(result);
  }

  /** Applies one scan's declaring-type gate. */
  private static boolean gateAllows(
      SourceMetadataScanner scanner,
      AnalysisContext.Framework framework,
      Gate gate,
      SourceMetadataScannerState.SourceFile file,
      String declaringType,
      Set<String> registeredBeanTypes) {
    if (gate == Gate.BEAN) {
      return isBeanDeclared(scanner, framework, file, declaringType, registeredBeanTypes);
    }
    if (gate == Gate.BEAN_OR_DECLARED) {
      return isBeanDeclared(scanner, framework, file, declaringType, registeredBeanTypes)
          || isDeclaredNonLocal(scanner, file, declaringType);
    }
    return isDeclaredStaticNestedOrTopLevel(scanner, file, declaringType);
  }

  /** Declared non-local type (top-level or any nested non-local type). */
  private static boolean isDeclaredNonLocal(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String declaringType) {
    if (file.typeName().equals(declaringType)) {
      return true;
    }
    return scanner.typeDeclaration(file, declaringType)
        .filter(type -> !scanner.isLocalType(file, type))
        .isPresent();
  }

  /** Top-level or static-nested declared type (Arc bean-class shape). */
  private static boolean isDeclaredStaticNestedOrTopLevel(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String declaringType) {
    if (file.typeName().equals(declaringType)) {
      return true;
    }
    return scanner.typeDeclaration(file, declaringType)
        .filter(type -> !scanner.isLocalType(file, type))
        .filter(type -> SourceMetadataScanner.hasModifier(
            scanner.typeAnnotationBlock(file, type.start()), "static"))
        .isPresent();
  }

  /** Bean registration evidence for the declaring type, per framework. */
  private static boolean isBeanDeclared(
      SourceMetadataScanner scanner,
      AnalysisContext.Framework framework,
      SourceMetadataScannerState.SourceFile file,
      String declaringType,
      Set<String> registeredBeanTypes) {
    if (framework == AnalysisContext.Framework.SPRING_BOOT) {
      return scanner.springComponent(file, declaringType)
          || registeredBeanTypes.contains(declaringType);
    }
    return cdiBeanDeclared(scanner, file, declaringType);
  }

  /**
   * CDI bean gate for the declaring type. Local classes cannot be CDI
   * bean classes, so they decline (the springComponent local-type filter,
   * mirrored); anonymous types resolve to no declaration and decline.
   */
  private static boolean cdiBeanDeclared(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String declaringType) {
    if (file.typeName().equals(declaringType)) {
      return scanner.cdiBean(file.classAnnotationBlock());
    }
    return scanner.typeDeclaration(file, declaringType)
        .filter(type -> !scanner.isLocalType(file, type))
        .map(type -> scanner.cdiBean(scanner.typeAnnotationBlock(file, type.start())))
        .orElse(false);
  }

  /** Spring @Bean-registered types; Quarkus has no bounded equivalent here. */
  private static Set<String> registeredBeanTypes(
      SourceMetadataScanner scanner, AnalysisContext.Framework framework) {
    return framework == AnalysisContext.Framework.SPRING_BOOT
        ? scanner.registeredSpringBeanTypes()
        : Set.of();
  }

  /** Classic JVM launch protocol: public static void main(String[]-shaped). */
  private static boolean isClassicMain(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.MethodInfo method) {
    if (!method.name().equals("main") || !method.returnType().equals("void")) {
      return false;
    }
    if (!SourceMetadataScanner.hasModifier(method.annotationBlock(), "public")
        || !SourceMetadataScanner.hasModifier(method.annotationBlock(), "static")) {
      return false;
    }
    // The shared commandLineRunnerParameters normalization does not fold a
    // C-style trailing [] on the parameter name into the type; the exact
    // shape below covers that variant here ONLY (the CommandLineRunner
    // lifecycle path keeps its behavior), because a silently skipped
    // launchable main would lose a reachability root without a diagnostic.
    // Annotation arguments are masked first so an annotated parameter
    // (@SuppressWarnings("x") String args[]) matches like the type-position
    // variant does.
    return scanner.commandLineRunnerParameters(method.parameters())
        || C_STYLE_STRING_ARRAY.matcher(SourceMetadataScanner
            .maskAnnotationArguments(method.parameters()).trim()).matches();
  }

  /** Runner evidence bounded to the main method's own body, literal-masked. */
  private static boolean usesQuarkusRunner(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.MethodInfo method) {
    String structural = file.structuralSource();
    if (method.end() <= 0 || method.end() > structural.length()
        || structural.charAt(method.end() - 1) != '{') {
      return false;
    }
    int closing = SourceMetadataScanner.matchingDelimiter(
        structural, method.end() - 1, '{', '}');
    if (closing < 0) {
      return false;
    }
    String body = JavaSourceText.maskStringLiterals(
        structural.substring(method.end(), closing));
    // The qualified spelling is self-identifying. The simple spelling can
    // resolve to a user-defined same-simple-name class (JLS 6.5), so it
    // requires an explicit canonical import in the declaring file — the
    // same lookalike discipline the annotation mechanisms enforce.
    if (QUARKUS_RUN_QUALIFIED.matcher(body).find()) {
      return true;
    }
    if (!scanner.importedTypes("Quarkus", file).contains("io.quarkus.runtime.Quarkus")) {
      return false;
    }
    return QUARKUS_RUN_SIMPLE.matcher(body).find();
  }
}
