package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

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
 *
 * <p>RE-PROBE TRIGGER (#159 item 5): the auto-add-scope and
 * bean-candidate arms model the Quarkus 3.40.1 build steps —
 * {@code VertxProcessor.autoAddScope},
 * {@code SchedulerProcessor.autoAddScope}/{@code collectScheduledMethods},
 * and ArC's {@code BeanDeployment.findBeans} candidate loop — with
 * receipts pinned to 3.40.1 (raw sources + javap, RESOLUTION-159).
 * A Quarkus MAJOR that changes those build steps requires re-probing
 * the receipts before the model can be trusted at the new version.
 */
final class FrameworkEntrypointScanning {
  private FrameworkEntrypointScanning() {}

  /**
   * One annotation mechanism: canonical FQNs, a class-level gate, and
   * the round-4 GROUP A repeatable-CONTAINER simple names (a value
   * occurrence nested inside a container's arguments is applied
   * THROUGH the container — {@code @KafkaListeners({@KafkaListener})}).
   */
  record AnnotationMechanism(
      List<String> canonicalNames,
      List<ClassCoAnnotation> classCoAnnotations,
      List<String> containerNames,
      List<String> containerCanonicalNames) {
    AnnotationMechanism {
      canonicalNames = List.copyOf(canonicalNames);
      // Map.entry rejects null values: mechanisms without a co-annotation
      // gate carry an empty list, never null (PLAN-94 round 2, finding 7).
      classCoAnnotations = List.copyOf(
          classCoAnnotations == null ? List.of() : classCoAnnotations);
      containerNames = List.copyOf(
          containerNames == null ? List.of() : containerNames);
      containerCanonicalNames = List.copyOf(
          containerCanonicalNames == null ? List.of() : containerCanonicalNames);
    }

    static AnnotationMechanism of(String... canonicalNames) {
      return new AnnotationMechanism(List.of(canonicalNames), List.of(), List.of(), List.of());
    }

    static AnnotationMechanism ofContainers(
        List<String> canonicalNames,
        List<String> containerNames,
        List<String> containerCanonicalNames) {
      return new AnnotationMechanism(
          canonicalNames, List.of(), containerNames, containerCanonicalNames);
    }
  }

  /** A class-level annotation required on the declaring type (any-of). */
  record ClassCoAnnotation(
      String simpleName,
      List<String> canonicalNames,
      List<String> containerNames,
      List<String> containerCanonicalNames) {

    static ClassCoAnnotation of(String simpleName, List<String> canonicalNames) {
      return new ClassCoAnnotation(simpleName, canonicalNames, List.of(), List.of());
    }
  }

  /** How the declaring type qualifies for one scan (PLAN-94 §2.1). */
  private enum Gate {
    /** A bean-defining annotation or Spring @Bean registration is required. */
    BEAN,
    /** Bean-declared OR top-level/static-nested declared (Quarkus @Scheduled). */
    BEAN_OR_DECLARED_STATIC,
    /** Top-level or static-nested declared type, no bean requirement. */
    DECLARED_STATIC
  }

  /** Controller spellings that qualify a handler class (any-of). */
  private static final List<ClassCoAnnotation> CONTROLLER_GATE = List.of(
      ClassCoAnnotation.of("Controller",
          List.of("org.springframework.stereotype.Controller")),
      ClassCoAnnotation.of("RestController",
          List.of("org.springframework.web.bind.annotation.RestController")));

  /** Spring message-listener annotations with their canonical names. */
  private static final Map<String, AnnotationMechanism> SPRING_LISTENER_ANNOTATIONS =
      Map.ofEntries(
          Map.entry("KafkaListener", AnnotationMechanism.ofContainers(
              List.of("org.springframework.kafka.annotation.KafkaListener"),
              List.of("KafkaListeners"),
              List.of("org.springframework.kafka.annotation.KafkaListeners"))),
          Map.entry("RabbitListener", AnnotationMechanism.ofContainers(
              List.of("org.springframework.amqp.rabbit.annotation.RabbitListener"),
              List.of("RabbitListeners"),
              List.of("org.springframework.amqp.rabbit.annotation.RabbitListeners"))),
          Map.entry("JmsListener", AnnotationMechanism.ofContainers(
              List.of("org.springframework.jms.annotation.JmsListener"),
              List.of("JmsListeners"),
              List.of("org.springframework.jms.annotation.JmsListeners"))),
          Map.entry("EventListener", AnnotationMechanism.of(
              "org.springframework.context.event.EventListener")),
          Map.entry("StreamListener", AnnotationMechanism.of(
              "org.springframework.cloud.stream.annotation.StreamListener")),
          Map.entry("ServiceActivator", AnnotationMechanism.of(
              "org.springframework.integration.annotation.ServiceActivator")),
          Map.entry("RabbitHandler", new AnnotationMechanism(
              List.of("org.springframework.amqp.rabbit.annotation.RabbitHandler"),
              List.of(new ClassCoAnnotation("RabbitListener",
                  List.of("org.springframework.amqp.rabbit.annotation.RabbitListener"),
                  List.of("RabbitListeners"),
                  List.of("org.springframework.amqp.rabbit.annotation.RabbitListeners"))),
              List.of(), List.of())),
          Map.entry("KafkaHandler", new AnnotationMechanism(
              List.of("org.springframework.kafka.annotation.KafkaHandler"),
              List.of(new ClassCoAnnotation("KafkaListener",
                  List.of("org.springframework.kafka.annotation.KafkaListener"),
                  List.of("KafkaListeners"),
                  List.of("org.springframework.kafka.annotation.KafkaListeners"))),
              List.of(), List.of())),
          Map.entry("TransactionalEventListener", AnnotationMechanism.of(
              "org.springframework.transaction.event.TransactionalEventListener")),
          Map.entry("MessageMapping", new AnnotationMechanism(
              List.of("org.springframework.messaging.handler.annotation.MessageMapping"),
              CONTROLLER_GATE, List.of(), List.of())),
          Map.entry("SqsListener", AnnotationMechanism.of(
              "org.springframework.cloud.aws.messaging.listener.annotation.SqsListener",
              "io.awspring.cloud.messaging.listener.annotation.SqsListener",
              "io.awspring.cloud.sqs.annotation.SqsListener")),
          Map.entry("NotificationMessageMapping", new AnnotationMechanism(
              List.of(
                  "org.springframework.cloud.aws.messaging.endpoint.annotation.NotificationMessageMapping",
                  "io.awspring.cloud.messaging.endpoint.annotation.NotificationMessageMapping",
                  "io.awspring.cloud.sns.annotation.endpoint.NotificationMessageMapping"),
              CONTROLLER_GATE, List.of(), List.of())),
          Map.entry("NotificationSubscriptionMapping", new AnnotationMechanism(
              List.of(
                  "org.springframework.cloud.aws.messaging.endpoint.annotation.NotificationSubscriptionMapping",
                  "io.awspring.cloud.messaging.endpoint.annotation.NotificationSubscriptionMapping",
                  "io.awspring.cloud.sns.annotation.endpoint.NotificationSubscriptionMapping"),
              CONTROLLER_GATE, List.of(), List.of())),
          Map.entry("NotificationUnsubscribeConfirmationMapping", new AnnotationMechanism(
              List.of(
                  "org.springframework.cloud.aws.messaging.endpoint.annotation.NotificationUnsubscribeConfirmationMapping",
                  "io.awspring.cloud.messaging.endpoint.annotation.NotificationUnsubscribeConfirmationMapping",
                  "io.awspring.cloud.sns.annotation.endpoint.NotificationUnsubscribeConfirmationMapping"),
              CONTROLLER_GATE, List.of(), List.of())));

  /** Spring scheduled-task annotation with its canonical names. */
  private static final Map<String, AnnotationMechanism> SPRING_SCHEDULED_ANNOTATIONS =
      Map.of("Scheduled", AnnotationMechanism.ofContainers(
          List.of("org.springframework.scheduling.annotation.Scheduled"),
          List.of("Schedules"),
          List.of("org.springframework.scheduling.annotation.Schedules")));

  /**
   * Quarkus scheduled-task annotation with its canonical names.
   * Package-private for {@link AutoAddScopeTypesScanning} (P2.15 F5;
   * widened, behavior-identical).
   */
  static final Map<String, AnnotationMechanism> QUARKUS_SCHEDULED_ANNOTATIONS =
      Map.of("Scheduled", AnnotationMechanism.of(
          "io.quarkus.scheduler.Scheduled"));

  /** CDI observer parameter annotation with its canonical names. */
  static final Map<String, AnnotationMechanism> CDI_OBSERVES_ANNOTATIONS =
      Map.of("Observes", AnnotationMechanism.of(
          "jakarta.enterprise.event.Observes", "javax.enterprise.event.Observes"));

  /** Quarkus event-bus consumer annotation with its canonical name. */
  private static final Map<String, AnnotationMechanism> QUARKUS_CONSUME_EVENT_ANNOTATIONS =
      Map.of("ConsumeEvent", AnnotationMechanism.of(
          "io.quarkus.vertx.ConsumeEvent"));

  /** Extracts Spring and Quarkus message-listener entrypoint methods. */
  static List<SourceMetadataScannerState.FrameworkEntrypointMethod> messageListenerMethods(
      SourceMetadataScanner scanner, AnalysisContext.Framework framework) {
    if (framework == AnalysisContext.Framework.SPRING_BOOT) {
      return entrypointMethods(scanner, framework, SPRING_LISTENER_ANNOTATIONS,
          false, "message_listener", Gate.BEAN, Set.of(), Map.of());
    }
    // Quarkus is the union of two scans with different gates and
    // annotation positions: @Observes (parameter, bean-gated) and
    // @ConsumeEvent (method position, auto-add-scope build step modeled
    // by the declaration-shape gate).
    List<SourceMetadataScannerState.FrameworkEntrypointMethod> result = new ArrayList<>();
    // VertxProcessor auto-add-scope promotes a class with a canonical
    // @ConsumeEvent method to a @Singleton bean (CodeRabbit round 7): that
    // is bean evidence for the OTHER mechanisms on the same class too
    // (@Observes). Shape-gated: the transformer adds the scope
    // unconditionally, but Arc still rejects abstract/enum/local/inner
    // classes as bean candidates.
    Set<String> autoAddScopeTypes =
        AutoAddScopeTypesScanning.consumeEventAutoAddScopeTypes(scanner);
    // Issue #172: abstract bean-annotated bases whose @Observes methods
    // ArC registers through a concrete subclass bean ride the SAME
    // channel — but only into this @Observes scan. The @Scheduled scan
    // below keeps declining that shape (a non-static @Scheduled on an
    // abstract class fails the Quarkus build), so the union is formed
    // HERE, never inside the shared gate predicates.
    Set<String> schedulerAutoAddScopeTypes =
        AutoAddScopeTypesScanning.schedulerAutoAddScopeTypes(scanner);
    // #238 item 2 (R3 closed): the SchedulerProcessor auto-add-scope
    // promotions are BOTH the #172 witness kind AND type-level
    // observer evidence in this @Observes scan — a promoted class is
    // a bean, so its OWN @Observes method registers (K107). The
    // mirror's instance-only filter stays load-bearing (FV5, K93b).
    // The @Scheduled scan below still passes Set.of(): the base's own
    // @Scheduled discipline is unchanged (K17 green by run).
    Set<String> observerBeanEvidence = new HashSet<>(autoAddScopeTypes);
    observerBeanEvidence.addAll(schedulerAutoAddScopeTypes);
    // Issue #172 / #238 item 1: the inherited bases ride a
    // PER-SIGNATURE channel from here on — a base key registers only
    // while some bean-evidence subclass does not itself declare the
    // colliding key (ArC's MethodSignatureKey dedupe). The bases are
    // REMOVED from the type-level evidence: admitting a base at type
    // granularity would fabricate its overridden methods as base facts.
    Map<String, Set<String>> inheritedObserverWitnesses =
        InheritedObserverScanning.inheritedObserverSignatures(
            scanner, autoAddScopeTypes, schedulerAutoAddScopeTypes);
    result.addAll(entrypointMethods(scanner, framework, CDI_OBSERVES_ANNOTATIONS,
        true, "message_listener", Gate.BEAN, observerBeanEvidence,
        inheritedObserverWitnesses));
    result.addAll(entrypointMethods(scanner, framework, QUARKUS_CONSUME_EVENT_ANNOTATIONS,
        false, "message_listener", Gate.DECLARED_STATIC, Set.of(), Map.of()));
    return List.copyOf(result);
  }

  /** Extracts Spring and Quarkus scheduled-task entrypoint methods. */
  static List<SourceMetadataScannerState.FrameworkEntrypointMethod> scheduledTaskMethods(
      SourceMetadataScanner scanner, AnalysisContext.Framework framework) {
    Map<String, AnnotationMechanism> annotations = framework == AnalysisContext.Framework.SPRING_BOOT
        ? SPRING_SCHEDULED_ANNOTATIONS : QUARKUS_SCHEDULED_ANNOTATIONS;
    // Quarkus SchedulerProcessor schedules @Scheduled methods on beans
    // (auto-add-scope arm; closed for vetoed and non-static-member
    // classes by #159 Part 2 — Arc's candidate loop rejects both) and
    // on top-level/static-nested declared types (the raw-index static
    // arm, which stays veto- and shape-blind per the 3.40.1 raw
    // source).
    Gate gate = framework == AnalysisContext.Framework.SPRING_BOOT
        ? Gate.BEAN : Gate.BEAN_OR_DECLARED_STATIC;
    return entrypointMethods(scanner, framework, annotations, false,
        "scheduled_task", gate, Set.of(), Map.of());
  }

  /** Shared gated scan over annotated methods for one kind. */
  private static List<SourceMetadataScannerState.FrameworkEntrypointMethod> entrypointMethods(
      SourceMetadataScanner scanner,
      AnalysisContext.Framework framework,
      Map<String, AnnotationMechanism> annotations,
      boolean parameterPosition,
      String kind,
      Gate gate,
      Set<String> quarkusBeanEvidenceTypes,
      Map<String, Set<String>> inheritedObserverWitnesses) {
    List<SourceMetadataScannerState.FrameworkEntrypointMethod> result = new ArrayList<>();
    Set<String> registeredBeanTypes = registeredBeanTypes(scanner, framework);
    // #238 item 1: the two scan-constant gate inputs are shared — only
    // the witness varies per method, so the empty-witness record is
    // allocated once per scan (the per-method record allocates only
    // when a witness fires).
    QuarkusGateEvidence noWitnessEvidence =
        new QuarkusGateEvidence(registeredBeanTypes, quarkusBeanEvidenceTypes, false);
    for (SourceMetadataScannerState.SourceFile file : scanner.files()) {
      for (SourceMetadataScannerState.MethodInfo method
          : SourceMetadataScanner.methods(file)) {
        String declaringType = scanner.typeContaining(
            file, SourceMetadataScanner.declarationStart(file, method.start()));
        // #238 seed S1 (K144): an ANONYMOUS declaration position's
        // owner string is the `unknown` sentinel, colliding with a
        // REAL same-file class named `unknown` — and an anonymous
        // class is never a bean or a member in ANY framework's
        // bounded model, so NOTHING mints at an anonymous position
        // (every framework, every gate; a shape arm letting an
        // anonymous @Scheduled/@Observes resolve `unknown` to the
        // real class is the same name-keyed borrow). The probe is
        // DECLARATION-START-NORMALIZED like the owner it protects;
        // declared positions are never anonymous, so real members
        // are untouched (K144/K145).
        if (SourceMetadataScanner.anonymousTypeContaining(
                file,
                SourceMetadataScanner.declarationStart(file, method.start())) != null) {
          continue;
        }
        boolean staticMethod = SourceMetadataScanner.hasModifier(
            method.annotationBlock(), "static");
        // #238 item 1: the per-signature inherited-observer witness —
        // computed from the SAME signature-key helper that built the
        // map (InheritedObserverScanning.witnessedFor). The witness is
        // false for every caller that passes an empty map; the other
        // two evidence elements do not vary per method. The trio rides
        // the QuarkusGateEvidence record (PMD ExcessiveParameterList:
        // grouping is behavior-identical).
        boolean inheritedObserverWitness = !inheritedObserverWitnesses.isEmpty()
            && InheritedObserverScanning.witnessedFor(
                scanner, file, declaringType, method, inheritedObserverWitnesses);
        QuarkusGateEvidence evidence = inheritedObserverWitness
            ? new QuarkusGateEvidence(
                registeredBeanTypes, quarkusBeanEvidenceTypes, true)
            : noWitnessEvidence;
        if (!gateAllows(scanner, framework, gate, file, declaringType,
            staticMethod, evidence)) {
          continue;
        }
        // #238 seed S1: the parameter-position block is F1-masked to
        // exclude nested annotation VALUES — maskAnnotationArguments
        // (maskStringLiterals (stripComments (...))), comments first
        // (the delimiter matcher must never see comment content),
        // then literals, then the argument mask. Direct argumented
        // forms still match (name token preserved); the newly
        // admitted scheduler-promoted classes cannot mint phantom
        // nested-value observers (K120); evidence symbols render
        // with masked arguments (the documented contract change).
        String block = parameterPosition
            ? SourceMetadataScanner.maskAnnotationArguments(
                SourceMetadataScanner.maskStringLiterals(
                    SourceMetadataScanner.stripComments(
                        method.parameters())))
            : method.annotationBlock();
        addMatchingMechanisms(scanner, file, method,
            new MechanismScan(declaringType, block, kind, parameterPosition),
            annotations, result);
      }
    }
    return List.copyOf(result);
  }

  /** Adds one entrypoint method per canonically resolved mechanism. */
  /** One mechanism-scan site (the Site parameter-list precedent). */
  private record MechanismScan(
      String declaringType, String block, String kind, boolean parameterPosition) {}

  private static void addMatchingMechanisms(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.MethodInfo method,
      MechanismScan scan,
      Map<String, AnnotationMechanism> annotations,
      List<SourceMetadataScannerState.FrameworkEntrypointMethod> result) {
    for (Map.Entry<String, AnnotationMechanism> entry : annotations.entrySet()) {
      // Evidence symbols preserve the exact source spellings (a fully
      // qualified occurrence stays qualified), the lifecycle precedent.
      // #264: the wildcard-bound simple spelling is ADMITTED when the
      // full type universe PROVES the binding (the ladder's widened
      // scan — the family-wide arm, scoped to this lane).
      List<String> symbols = WildcardBindingResolution
          .canonicalOccurrencesResolved(scanner, file,
              new WildcardBindingResolution.OccurrenceQuery(
                  scan.declaringType(), scan.block(), entry.getKey(),
                  Set.copyOf(entry.getValue().canonicalNames()), false, method,
                  Set.copyOf(entry.getValue().containerNames()),
                  Set.copyOf(entry.getValue().containerCanonicalNames()),
                  scan.parameterPosition()))
          .stream()
          .map(SourceMetadataScannerState.AnnotationOccurrence::source)
          .distinct()
          .toList();
      if (!symbols.isEmpty() && coAnnotationsSatisfied(
          scanner, file, scan.declaringType(), entry.getValue().classCoAnnotations())) {
        result.add(new SourceMetadataScannerState.FrameworkEntrypointMethod(
            file, method, scan.declaringType(), scan.kind(), entry.getKey(), symbols));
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
      // #264: the co-annotation presence rides the SAME family-wide
      // resolution as its mechanism (a wildcard co-annotation resolves
      // coherently with it).
      if (!WildcardBindingResolution
          .canonicalOccurrencesResolved(scanner, file,
              new WildcardBindingResolution.OccurrenceQuery(
                  declaringType, classBlock, coAnnotation.simpleName(),
                  Set.copyOf(coAnnotation.canonicalNames()), true, null,
                  Set.copyOf(coAnnotation.containerNames()),
                  Set.copyOf(coAnnotation.containerCanonicalNames()),
                  false)).isEmpty()) {
        return true;
      }
    }
    return false;
  }

  /**
   * Annotation-bearing declaration prefix of the declaring type.
   * Package-private for {@link ArcVetoScanning} (#159 Part 2; widened,
   * behavior-identical).
   */
  static String declaringTypeAnnotationBlock(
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

  /** Extracts classic-protocol main methods (FrameworkMainMethodScanning). */
  static List<SourceMetadataScannerState.FrameworkEntrypointMethod> mainMethods(
      SourceMetadataScanner scanner) {
    return FrameworkMainMethodScanning.mainMethods(scanner);
  }

  /**
   * The per-method gate inputs that vary by SCAN configuration plus
   * the one that varies by METHOD (#238 item 1): the Spring
   * @Bean-registered types, the Quarkus type-level bean-evidence set,
   * and the per-signature inherited-observer witness. Grouped so the
   * shared gate predicate stays under PMD's ExcessiveParameterList
   * limit (behavior-identical).
   */
  private record QuarkusGateEvidence(
      Set<String> registeredBeanTypes,
      Set<String> beanEvidenceTypes,
      boolean inheritedObserverWitness) {}

  /** Applies one scan's declaring-type gate. */
  private static boolean gateAllows(
      SourceMetadataScanner scanner,
      AnalysisContext.Framework framework,
      Gate gate,
      SourceMetadataScannerState.SourceFile file,
      String declaringType,
      boolean staticMethod,
      QuarkusGateEvidence evidence) {
    if (gate == Gate.BEAN) {
      return isBeanDeclared(scanner, framework, file, declaringType,
          evidence.registeredBeanTypes(), evidence.beanEvidenceTypes())
          // #238 item 1: the per-signature inherited-observer witness
          // rides ONLY this gate arm (the bases are abstract/vetoed,
          // so isBeanDeclared declines them by design — K16/K55); the
          // disjunct is false for every caller that passes an empty
          // witness map.
          || evidence.inheritedObserverWitness();
    }
    if (gate == Gate.BEAN_OR_DECLARED_STATIC) {
      // Quarkus SchedulerProcessor collects STATIC @Scheduled methods from
      // the raw bean-archive annotation index with no declaring-type filter
      // at all (CodeRabbit round 6, fix A): a static method is a root for
      // ANY declared type — interface, abstract, enum, inner, local.
      if (staticMethod
          && scanner.typeDeclaration(file, declaringType).isPresent()) {
        return true;
      }
      return isBeanDeclared(scanner, framework, file, declaringType,
              evidence.registeredBeanTypes(), evidence.beanEvidenceTypes())
          || isArcBeanClassShape(scanner, file, declaringType);
    }
    return isArcBeanClassShape(scanner, file, declaringType);
  }

  /**
   * Declared concrete type (see {@link #isConcreteType}). The local-type
   * filter is deliberately deferred: the one downstream arm that consults
   * this (the Spring stereotype arm, {@code springComponent}) re-filters
   * local types itself, and the registeredBeanTypes arm cannot collide
   * with a local class's rendered name. (The Quarkus arm no longer
   * consults a concrete-kind helper at all: since #159 Part 2 it uses
   * the unified {@link #isQuarkusBeanCandidateDeclared} — Arc
   * bean-class shape plus CDI bean annotation — which subsumes this
   * helper's interface filter in the full findBeans candidate-loop
   * model; see {@link #isArcBeanClassShape}.)
   */
  private static boolean isConcreteDeclaredType(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String declaringType) {
    return scanner.typeDeclaration(file, declaringType)
        .filter(FrameworkEntrypointScanning::isConcreteType)
        .isPresent();
  }

  /**
   * Declared type in Arc bean-candidate shape (CodeRabbit round 6,
   * fixes B/C, completed by #159 Part 2 with the veto arm): a class or
   * record (interfaces and enums are excluded by Arc bean discovery),
   * not abstract, not local, either top-level or carrying
   * static-member evidence (an explicit static token, an immediately
   * enclosing interface, or record kind — JLS 9.5/8.10 implicit
   * staticness), and NOT {@code @Vetoed}. The filters model
   * {@code BeanDeployment.findBeans}' candidate loop COMPLETELY
   * (arc-processor 3.40.1, javap): kind/abstract/local/nesting skips
   * at bytecode 189–278 and the veto skip at 471–500
   * ({@code SkippedReason.VETOED}) — a vetoed class never becomes a
   * bean candidate, so the auto-add-scope promotions add a scope to a
   * class ArC then skips (VertxProcessor/SchedulerProcessor
   * autoAddScope have no veto check of their own; raw-source 3.40.1;
   * the consumers are classBeans()-only). Veto recognition is
   * canonical and shadow-guarded — see {@link ArcVetoScanning}. Package-private
   * for {@link AutoAddScopeTypesScanning} (P2.15 F5; widened, behavior-identical).
   */
  static boolean isArcBeanClassShape(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String declaringType) {
    return scanner.typeDeclaration(file, declaringType)
        .filter(type -> "class".equals(type.kind()) || "record".equals(type.kind()))
        .filter(type -> !scanner.isLocalType(file, type))
        .filter(type -> !SourceMetadataScanner.hasModifier(
            scanner.typeAnnotationBlock(file, type.start()), "abstract"))
        .filter(type -> !ArcVetoScanning.isArcVetoed(scanner, file, declaringType))
        .filter(type -> hasStaticMemberEvidence(scanner, file, type))
        .isPresent();
  }

  /** True when a nested declaration is effectively static. */
  private static boolean hasStaticMemberEvidence(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo type) {
    return "record".equals(type.kind())
        || !isNestedDeclaration(file, type)
        || SourceMetadataScanner.hasModifier(
            scanner.typeAnnotationBlock(file, type.start()), "static")
        || isImmediatelyEnclosedByInterface(file, type);
  }

  /**
   * True when the innermost enclosing declaration is an interface (JLS 9.5:
   * member types of interfaces are implicitly static). A member class of a
   * source-level @interface would over-match here, but that shape is not
   * legal Java.
   */
  private static boolean isImmediatelyEnclosedByInterface(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo type) {
    return SourceMetadataScanner.typeDeclarations(file).stream()
        .filter(outer -> outer.start() < type.start() && type.start() < outer.end())
        .max(Comparator.comparingInt(SourceMetadataScannerState.TypeInfo::start))
        .map(outer -> "interface".equals(outer.kind()))
        .orElse(false);
  }

  /**
   * Concrete (non-interface) type kind. Arc never registers interfaces as
   * bean classes, Spring stereotypes on interfaces are never registered,
   * and VertxProcessor/SchedulerProcessor auto-add-scope targets classes —
   * an interface-declared annotation method must not fabricate a root. A
   * source-level {@code @interface} parses with kind "interface" here and
   * declines the same way.
   */
  private static boolean isConcreteType(SourceMetadataScannerState.TypeInfo type) {
    return !"interface".equals(type.kind());
  }

  /** True when the declaration sits inside another type's body. */
  private static boolean isNestedDeclaration(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo type) {
    return SourceMetadataScanner.typeDeclarations(file).stream()
        .anyMatch(outer -> outer.start() < type.start() && type.start() < outer.end());
  }

  /**
   * Bean registration evidence for the declaring type, per framework. */
  private static boolean isBeanDeclared(
      SourceMetadataScanner scanner,
      AnalysisContext.Framework framework,
      SourceMetadataScannerState.SourceFile file,
      String declaringType,
      Set<String> registeredBeanTypes,
      Set<String> quarkusBeanEvidenceTypes) {
    // Bean evidence never applies to interfaces through stereotypes or CDI
    // scopes (round 4, finding 1). The @Bean-registration arm is EXEMPT
    // (round 5, finding 1): a @Bean method's resolved return type is
    // registration evidence even for an interface, and Spring's listener
    // post-processors select methods through interfaces — declining there
    // would lose a real reachability root.
    if (framework == AnalysisContext.Framework.SPRING_BOOT) {
      return registeredBeanTypes.contains(declaringType)
          || (isConcreteDeclaredType(scanner, file, declaringType)
              && scanner.springComponent(file, declaringType));
    }
    // #159 Part 2: the CDI arm requires the FULL Arc bean-candidate
    // predicate — shape (kind/abstract/local/nesting/veto) plus a CDI
    // bean-defining annotation. This closes the veto residual (item 2:
    // a vetoed class is never a bean candidate, findBeans javap
    // 471–500) and the non-static-member residual (item 1R: Arc skips
    // NestingType.INNER non-static classes before bean-annotation
    // discovery). The Spring stereotype arm is deliberately NOT
    // kind/nesting-gated beyond interfaces (abstract @Component
    // superclass methods can be real roots via concrete subclass
    // beans; recorded in RESOLUTION-159).
    return quarkusBeanEvidenceTypes.contains(declaringType)
        || isQuarkusBeanCandidateDeclared(scanner, file, declaringType);
  }

  /**
   * The unified Quarkus bean-candidate predicate (#159 Part 2,
   * P2.2b): Arc bean-class SHAPE (see {@link #isArcBeanClassShape})
   * plus a CDI bean-defining annotation
   * ({@code cdiBeanDeclared}). Used by the direct bean arms
   * (`@Observes`, `@Scheduled`) and by the #172 promotion WITNESS
   * (a subclass that is not a bean candidate — non-static member,
   * vetoed — witnesses nothing). The #172 BASE promotion deliberately
   * does NOT use this: {@code cdiBeanDeclared} stays veto- and
   * shape-blind for the base, because ArC registers an inherited
   * observer through the subclass bean by walking the Jandex INDEX,
   * not bean candidates (`IndexClassLookupUtils.getClassByName`,
   * javap 1185–1212) — a vetoed or abstract base still registers.
   * Package-private for {@link InheritedObserverScanning}.
   */
  static boolean isQuarkusBeanCandidateDeclared(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String declaringType) {
    return isArcBeanClassShape(scanner, file, declaringType)
        && cdiBeanDeclared(scanner, file, declaringType);
  }

  /**
   * CDI bean gate for the declaring type. Local classes cannot be CDI
   * bean classes, so they decline (the springComponent local-type filter,
   * mirrored); anonymous types resolve to no declaration and decline.
   * Package-private for {@link InheritedObserverScanning} (#172 base and
   * subclass bean evidence; widened, behavior-identical).
   */
  static boolean cdiBeanDeclared(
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
}
