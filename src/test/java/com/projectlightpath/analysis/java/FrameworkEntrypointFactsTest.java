package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

/**
 * Issue #84: framework-invoked entrypoint roots (message listeners,
 * scheduled tasks, main methods) for the #71 CVE-reachability answer.
 *
 * <p>Cells are the PLAN-84 equivalence matrix: certainty ladder (POSSIBLE
 * with observed source-annotation metadata, UNRESOLVED without, never
 * DEFINITE), canonical-annotation resolution including lookalikes and
 * wildcard imports, bean-declaration gating, nested-type declaring types,
 * main-shape boundaries, runner-usage containment, and family
 * interactions.
 */
final class FrameworkEntrypointFactsTest {
  @TempDir
  Path temp;

  private static final List<AnalysisContext.FrameworkMetadata> SPRING_LISTENER =
      List.of(metadata("spring-listener-annotations"));
  private static final List<AnalysisContext.FrameworkMetadata> SPRING_SCHEDULING =
      List.of(metadata("spring-scheduling-annotations"));
  private static final List<AnalysisContext.FrameworkMetadata> QUARKUS_OBSERVER =
      List.of(metadata("quarkus-cdi-observer-annotations"));
  private static final List<AnalysisContext.FrameworkMetadata> QUARKUS_SCHEDULER =
      List.of(metadata("quarkus-scheduler-annotations"));
  private static final List<AnalysisContext.FrameworkMetadata> QUARTZ_JOB =
      List.of(metadata("spring-quartz-job-registrations"));

  private static AnalysisContext.FrameworkMetadata metadata(String id) {
    return new AnalysisContext.FrameworkMetadata(
        id, "source_annotations", AnalysisContext.MetadataStatus.OBSERVED, "src/main/java");
  }

  // ------------------------------------------------------------------
  // Spring message listeners (L1-L10)
  // ------------------------------------------------------------------

  /** L1: canonical @KafkaListener on a bean, metadata observed ⇒ POSSIBLE. */
  @Test
  void kafkaListenerIsPossibleWithListenerMetadata() throws IOException {
    Path root = springRoot("spring-listener/src/main/java");
    write(root, "demo/OrderListener.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.kafka.annotation.KafkaListener;
        @Component
        public class OrderListener {
          @KafkaListener(topics = "orders", groupId = "g")
          public void onKafka(String message) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, SPRING_LISTENER);
    SemanticCallFacts.Fact fact = entrypoint(facts, "demo.OrderListener#onKafka");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, fact.certainty());
    assertEquals("external Kafka listener", fact.caller());
    assertEquals("spring-message-listener", fact.modelRule());
    assertEquals(1, fact.evidence().size());
    assertEquals("listener_annotation", fact.evidence().get(0).kind());
    assertEquals("KafkaListener", fact.evidence().get(0).attributes().get("mechanism"));
    assertTrue(fact.limitation() != null && !fact.limitation().isBlank());
  }

  /** L2: same shape without the metadata family ⇒ UNRESOLVED, not dropped. */
  @Test
  void listenerStaysUnresolvedWithoutMetadata() throws IOException {
    Path root = springRoot("spring-listener-no-metadata/src/main/java");
    write(root, "demo/OrderListener.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.kafka.annotation.KafkaListener;
        @Component
        public class OrderListener {
          @KafkaListener(topics = "orders")
          public void onKafka(String message) { }
        }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of());
    SemanticCallFacts.Fact fact = entrypoint(facts, "demo.OrderListener#onKafka");
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED, fact.certainty());
    assertEquals(SemanticCallFacts.Status.ABSTAINED, fact.status());
  }

  /** L3: user-defined same-simple-name lookalike ⇒ no fact (#66 rule). */
  @Test
  void lookalikeListenerAnnotationIsSuppressed() throws IOException {
    Path root = springRoot("spring-listener-lookalike/src/main/java");
    write(root, "demo/KafkaListener.java", """
        package demo;
        public @interface KafkaListener { String[] topics(); }
        """);
    write(root, "demo/LookalikeUser.java", """
        package demo;
        import org.springframework.stereotype.Component;
        @Component
        public class LookalikeUser {
          @KafkaListener(topics = "y")
          public void onKafka(String message) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, SPRING_LISTENER);
    assertTrue(entrypoints(facts, "demo.LookalikeUser#onKafka").isEmpty(),
        facts.frameworkFacts().toString());
  }

  /** L4: canonical annotation on a non-bean type ⇒ no fact. */
  @Test
  void listenerOnNonBeanTypeIsSuppressed() throws IOException {
    Path root = springRoot("spring-listener-non-bean/src/main/java");
    write(root, "demo/PlainListener.java", """
        package demo;
        import org.springframework.kafka.annotation.KafkaListener;
        public class PlainListener {
          @KafkaListener(topics = "orders")
          public void onKafka(String message) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, SPRING_LISTENER);
    assertTrue(entrypoints(facts, "demo.PlainListener#onKafka").isEmpty(),
        facts.frameworkFacts().toString());
  }

  /** L5: every Spring listener mechanism emits with its own caller. */
  @Test
  void rabbitJmsAndEventListenerMechanismsEmit() throws IOException {
    Path root = springRoot("spring-listener-mechanisms/src/main/java");
    write(root, "demo/Rabbit.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.amqp.rabbit.annotation.RabbitListener;
        @Component
        public class Rabbit {
          @RabbitListener(queues = "q")
          public void onRabbit(String message) { }
        }
        """);
    write(root, "demo/Jms.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.jms.annotation.JmsListener;
        @Component
        public class Jms {
          @JmsListener(destination = "d")
          public void onJms(String message) { }
        }
        """);
    write(root, "demo/Events.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.context.event.EventListener;
        @Component
        public class Events {
          @EventListener
          public void onEvent(Object event) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, SPRING_LISTENER);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(facts, "demo.Rabbit#onRabbit").certainty());
    assertEquals("external RabbitMQ listener", entrypoint(facts, "demo.Rabbit#onRabbit").caller());
    assertEquals("external JMS listener", entrypoint(facts, "demo.Jms#onJms").caller());
    assertEquals("Spring ApplicationContext event",
        entrypoint(facts, "demo.Events#onEvent").caller());
    assertEquals("EventListener",
        entrypoint(facts, "demo.Events#onEvent").evidence().get(0).attributes().get("mechanism"));
  }

  /** L6: a @Bean-registered type carries listener facts too. */
  @Test
  void eventListenerOnBeanRegisteredTypeEmits() throws IOException {
    Path root = springRoot("spring-listener-bean-registered/src/main/java");
    write(root, "demo/ListenerConfig.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.springframework.context.event.EventListener;
        public class ListenerConfig {
          @EventListener
          public void onEvent(Object event) { }
        }
        """);
    write(root, "demo/AppConfig.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        @Configuration
        public class AppConfig {
          @Bean
          public ListenerConfig listenerConfig() { return new ListenerConfig(); }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, SPRING_LISTENER);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(facts, "demo.ListenerConfig#onEvent").certainty());
  }

  /** L7: fully-qualified spelling resolves without an import. */
  @Test
  void fullyQualifiedListenerSpellingEmits() throws IOException {
    Path root = springRoot("spring-listener-qualified/src/main/java");
    write(root, "demo/Qualified.java", """
        package demo;
        import org.springframework.stereotype.Component;
        @Component
        public class Qualified {
          @org.springframework.kafka.annotation.KafkaListener(topics = "orders")
          public void onKafka(String message) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, SPRING_LISTENER);
    SemanticCallFacts.Fact fact = entrypoint(facts, "demo.Qualified#onKafka");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, fact.certainty());
    assertTrue(fact.evidence().get(0).symbols().stream()
            .anyMatch(symbol -> symbol.startsWith("@org.springframework.kafka.annotation.KafkaListener")),
        fact.evidence().toString());
  }

  /** L8: on-demand import never resolves a canonical occurrence. */
  @Test
  void wildcardImportListenerIsSuppressed() throws IOException {
    Path root = springRoot("spring-listener-wildcard/src/main/java");
    write(root, "demo/Wildcard.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.kafka.annotation.*;
        @Component
        public class Wildcard {
          @KafkaListener(topics = "orders")
          public void onKafka(String message) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, SPRING_LISTENER);
    assertTrue(entrypoints(facts, "demo.Wildcard#onKafka").isEmpty(),
        facts.frameworkFacts().toString());
  }

  /** L9 (characterization): private listener methods still emit POSSIBLE. */
  @Test
  void privateListenerMethodStillEmits() throws IOException {
    Path root = springRoot("spring-listener-private/src/main/java");
    write(root, "demo/PrivateListener.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.kafka.annotation.KafkaListener;
        @Component
        public class PrivateListener {
          @KafkaListener(topics = "orders")
          private void onKafka(String message) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, SPRING_LISTENER);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(facts, "demo.PrivateListener#onKafka").certainty());
  }

  /** L10: repeatable container spelling emits one fact for the method. */
  @Test
  void repeatableKafkaListenersContainerEmitsOneFact() throws IOException {
    Path root = springRoot("spring-listener-container/src/main/java");
    write(root, "demo/ContainerListener.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.kafka.annotation.KafkaListener;
        import org.springframework.kafka.annotation.KafkaListeners;
        @Component
        public class ContainerListener {
          @KafkaListeners({
              @KafkaListener(topics = "a"),
              @KafkaListener(topics = "b")})
          public void onKafka(String message) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, SPRING_LISTENER);
    List<SemanticCallFacts.Fact> matches = entrypoints(facts, "demo.ContainerListener#onKafka");
    assertEquals(1, matches.size(), facts.frameworkFacts().toString());
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, matches.get(0).certainty());
  }

  // ------------------------------------------------------------------
  // Quarkus message listeners (Q1-Q10)
  // ------------------------------------------------------------------

  /** Q1: canonical @Observes on a CDI bean, metadata observed ⇒ POSSIBLE. */
  @Test
  void observesIsPossibleWithObserverMetadata() throws IOException {
    Path root = quarkusRoot("quarkus-observer/src/main/java");
    write(root, "demo/CdiObservers.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public class CdiObservers {
          void onEvent(@Observes Object event) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    SemanticCallFacts.Fact fact = entrypoint(facts, "demo.CdiObservers#onEvent");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, fact.certainty());
    assertEquals("CDI event dispatcher", fact.caller());
    assertEquals("cdi-observer-method", fact.modelRule());
    assertEquals("observer_parameter_annotation", fact.evidence().get(0).kind());
    assertEquals("Observes", fact.evidence().get(0).attributes().get("mechanism"));
  }

  /** Q2: parameter annotation arguments survive extraction. */
  @Test
  void observesWithArgumentsEmits() throws IOException {
    Path root = quarkusRoot("quarkus-observer-arguments/src/main/java");
    write(root, "demo/ArgObservers.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        import jakarta.enterprise.event.TransactionPhase;
        @ApplicationScoped
        public class ArgObservers {
          void onEvent(@Observes(during = TransactionPhase.IN_PROGRESS) Object event) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(facts, "demo.ArgObservers#onEvent").certainty());
  }

  /** Q3: user-defined lookalike @Observes ⇒ no fact. */
  @Test
  void lookalikeObservesIsSuppressed() throws IOException {
    Path root = quarkusRoot("quarkus-observer-lookalike/src/main/java");
    write(root, "demo/Observes.java", """
        package demo;
        public @interface Observes { }
        """);
    write(root, "demo/LookalikeObserver.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class LookalikeObserver {
          void onEvent(@Observes Object event) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertTrue(entrypoints(facts, "demo.LookalikeObserver#onEvent").isEmpty(),
        facts.frameworkFacts().toString());
  }

  /** Q4: the javax spelling resolves canonically. */
  @Test
  void javaxObservesEmits() throws IOException {
    Path root = quarkusRoot("quarkus-observer-javax/src/main/java");
    write(root, "demo/JavaxObservers.java", """
        package demo;
        import javax.enterprise.context.ApplicationScoped;
        import javax.enterprise.event.Observes;
        @ApplicationScoped
        public class JavaxObservers {
          void onEvent(@Observes Object event) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(facts, "demo.JavaxObservers#onEvent").certainty());
  }

  /** Q5: canonical @Observes on a non-bean ⇒ no fact. */
  @Test
  void observesOnNonBeanIsSuppressed() throws IOException {
    Path root = quarkusRoot("quarkus-observer-non-bean/src/main/java");
    write(root, "demo/PlainObservers.java", """
        package demo;
        import jakarta.enterprise.event.Observes;
        public class PlainObservers {
          void onEvent(@Observes Object event) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertTrue(entrypoints(facts, "demo.PlainObservers#onEvent").isEmpty(),
        facts.frameworkFacts().toString());
  }

  /** Q9 (characterization): lookalike CDI scope + canonical @Observes emits. */
  @Test
  void lookalikeCdiScopeWithCanonicalObservesEmits() throws IOException {
    Path root = quarkusRoot("quarkus-observer-scope-lookalike/src/main/java");
    write(root, "demo/ApplicationScoped.java", """
        package demo;
        public @interface ApplicationScoped { }
        """);
    write(root, "demo/ScopeLookalikeObserver.java", """
        package demo;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public class ScopeLookalikeObserver {
          void onEvent(@Observes Object event) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(facts, "demo.ScopeLookalikeObserver#onEvent").certainty());
  }

  // ------------------------------------------------------------------
  // Scheduled tasks (S1-S4, Q6-Q8, Q10)
  // ------------------------------------------------------------------

  /** S1: canonical Spring @Scheduled + bean + metadata ⇒ POSSIBLE. */
  @Test
  void springScheduledIsPossibleWithSchedulingMetadata() throws IOException {
    Path root = springRoot("spring-scheduled/src/main/java");
    write(root, "demo/Tick.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.scheduling.annotation.Scheduled;
        @Component
        public class Tick {
          @Scheduled(fixedRate = 5000)
          public void tick() { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, SPRING_SCHEDULING);
    SemanticCallFacts.Fact fact = entrypoint(facts, "demo.Tick#tick");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, fact.certainty());
    assertEquals("Spring task scheduler", fact.caller());
    assertEquals("spring-scheduled-task", fact.modelRule());
    assertEquals("scheduling_annotation", fact.evidence().get(0).kind());
    assertEquals("Scheduled", fact.evidence().get(0).attributes().get("mechanism"));
  }

  /** S2: no metadata ⇒ UNRESOLVED. */
  @Test
  void springScheduledStaysUnresolvedWithoutMetadata() throws IOException {
    Path root = springRoot("spring-scheduled-no-metadata/src/main/java");
    write(root, "demo/Tick.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.scheduling.annotation.Scheduled;
        @Component
        public class Tick {
          @Scheduled(fixedRate = 5000)
          public void tick() { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of());
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED,
        entrypoint(facts, "demo.Tick#tick").certainty());
  }

  /** S3: Spring-side lookalike @Scheduled ⇒ no fact. */
  @Test
  void lookalikeSpringScheduledIsSuppressed() throws IOException {
    Path root = springRoot("spring-scheduled-lookalike/src/main/java");
    write(root, "demo/Scheduled.java", """
        package demo;
        public @interface Scheduled { long fixedRate(); }
        """);
    write(root, "demo/LookalikeTick.java", """
        package demo;
        import org.springframework.stereotype.Component;
        @Component
        public class LookalikeTick {
          @Scheduled(fixedRate = 5000)
          public void tick() { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, SPRING_SCHEDULING);
    assertTrue(entrypoints(facts, "demo.LookalikeTick#tick").isEmpty(),
        facts.frameworkFacts().toString());
  }

  /** S4: Spring @Scheduled on a non-bean ⇒ no fact. */
  @Test
  void springScheduledOnNonBeanIsSuppressed() throws IOException {
    Path root = springRoot("spring-scheduled-non-bean/src/main/java");
    write(root, "demo/PlainTick.java", """
        package demo;
        import org.springframework.scheduling.annotation.Scheduled;
        public class PlainTick {
          @Scheduled(fixedRate = 5000)
          public void tick() { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, SPRING_SCHEDULING);
    assertTrue(entrypoints(facts, "demo.PlainTick#tick").isEmpty(),
        facts.frameworkFacts().toString());
  }

  /** Q6: Quarkus @Scheduled + CDI bean + metadata ⇒ POSSIBLE. */
  @Test
  void quarkusScheduledIsPossibleWithSchedulerMetadata() throws IOException {
    Path root = quarkusRoot("quarkus-scheduled/src/main/java");
    write(root, "demo/Quark.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import io.quarkus.scheduler.Scheduled;
        @ApplicationScoped
        public class Quark {
          @Scheduled(every = "10s")
          void tick() { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_SCHEDULER);
    SemanticCallFacts.Fact fact = entrypoint(facts, "demo.Quark#tick");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, fact.certainty());
    assertEquals("Quarkus scheduler", fact.caller());
    assertEquals("quarkus-scheduled-task", fact.modelRule());
  }

  /** Q7: user-defined lookalike @Scheduled under Quarkus ⇒ no fact. */
  @Test
  void lookalikeQuarkusScheduledIsSuppressed() throws IOException {
    Path root = quarkusRoot("quarkus-scheduled-lookalike/src/main/java");
    write(root, "demo/Scheduled.java", """
        package demo;
        public @interface Scheduled { String every(); }
        """);
    write(root, "demo/LookalikeQuark.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class LookalikeQuark {
          @Scheduled(every = "10s")
          void tick() { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_SCHEDULER);
    assertTrue(entrypoints(facts, "demo.LookalikeQuark#tick").isEmpty(),
        facts.frameworkFacts().toString());
  }

  /** Q8: cross-framework canonical decline in both directions. */
  @Test
  void crossFrameworkScheduledCanonicalDeclines() throws IOException {
    Path quarkusRootPath = quarkusRoot("quarkus-scheduled-cross/src/main/java");
    write(quarkusRootPath, "demo/SpringSpelling.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import org.springframework.scheduling.annotation.Scheduled;
        @ApplicationScoped
        public class SpringSpelling {
          @Scheduled(fixedRate = 5000)
          void tick() { }
        }
        """);
    Path springRootPath = springRoot("spring-scheduled-cross/src/main/java");
    write(springRootPath, "demo/QuarkusSpelling.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import io.quarkus.scheduler.Scheduled;
        @Component
        public class QuarkusSpelling {
          @Scheduled(every = "10s")
          public void tick() { }
        }
        """);

    SemanticCallFacts quarkusFacts =
        analyze(AnalysisContext.Framework.QUARKUS, quarkusRootPath, QUARKUS_SCHEDULER);
    assertTrue(entrypoints(quarkusFacts, "demo.SpringSpelling#tick").isEmpty(),
        quarkusFacts.frameworkFacts().toString());
    SemanticCallFacts springFacts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, springRootPath, SPRING_SCHEDULING);
    assertTrue(entrypoints(springFacts, "demo.QuarkusSpelling#tick").isEmpty(),
        springFacts.frameworkFacts().toString());
  }

  /** Q10: Quarkus repeatable container emits one fact per method. */
  @Test
  void schedulesRepeatableContainerEmitsOneFact() throws IOException {
    Path root = quarkusRoot("quarkus-scheduled-container/src/main/java");
    write(root, "demo/ContainerQuark.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import io.quarkus.scheduler.Scheduled;
        import io.quarkus.scheduler.Schedules;
        @ApplicationScoped
        public class ContainerQuark {
          @Schedules({
              @Scheduled(every = "1s"),
              @Scheduled(every = "1m")})
          void tick() { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_SCHEDULER);
    List<SemanticCallFacts.Fact> matches = entrypoints(facts, "demo.ContainerQuark#tick");
    assertEquals(1, matches.size(), facts.frameworkFacts().toString());
  }

  // ------------------------------------------------------------------
  // Main methods (M1-M9, A2)
  // ------------------------------------------------------------------

  /** M1: plain public static void main(String[]) ⇒ POSSIBLE JVM entrypoint. */
  @Test
  void plainMainIsPossibleJvmEntrypoint() throws IOException {
    Path root = springRoot("main-plain/src/main/java");
    write(root, "demo/App.java", """
        package demo;
        public class App {
          public static void main(String[] args) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of());
    SemanticCallFacts.Fact fact = entrypoint(facts, "demo.App#main");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, fact.certainty());
    assertEquals("external JVM launcher", fact.caller());
    assertEquals("jvm-main-entrypoint", fact.modelRule());
    assertEquals("main_declaration", fact.evidence().get(0).kind());
  }

  /** M2: classic-protocol shape negatives ⇒ no fact. */
  @Test
  void mainShapeNegativesDecline() throws IOException {
    Path root = springRoot("main-negatives/src/main/java");
    write(root, "demo/Negatives.java", """
        package demo;
        public class Negatives {
          static void main(String[] args) { }
          public void main(String[] args) { }
          public static void main(String notAnArray) { }
          public static int main(String[] args) { return 0; }
          public static void main(int[] args) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of());
    assertTrue(facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("framework_entrypoint"))
        .noneMatch(item -> item.callee().startsWith("demo.Negatives#")),
        facts.frameworkFacts().toString());
  }

  /** M3: bounded shape variants all emit. */
  @Test
  void mainShapeVariantsEmit() throws IOException {
    Path root = springRoot("main-variants/src/main/java");
    write(root, "demo/Varargs.java", """
        package demo;
        public class Varargs {
          public static void main(String... args) { }
        }
        """);
    write(root, "demo/Qualified.java", """
        package demo;
        public class Qualified {
          public static void main(java.lang.String[] args) { }
        }
        """);
    write(root, "demo/FinalParam.java", """
        package demo;
        public class FinalParam {
          public static void main(final String[] args) { }
        }
        """);
    write(root, "demo/CStyle.java", """
        package demo;
        public class CStyle {
          public static void main(String args[]) { }
        }
        """);
    write(root, "demo/AnnotatedParam.java", """
        package demo;
        public class AnnotatedParam {
          public static void main(final @SuppressWarnings("x") String[] args) { }
        }
        """);
    write(root, "demo/CStyleAnnotated.java", """
        package demo;
        public class CStyleAnnotated {
          public static void main(final @SuppressWarnings("x") String args[]) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of());
    for (String callee : List.of(
        "demo.Varargs#main", "demo.Qualified#main", "demo.FinalParam#main",
        "demo.CStyle#main", "demo.AnnotatedParam#main", "demo.CStyleAnnotated#main")) {
      assertEquals(SemanticCallFacts.Certainty.POSSIBLE, entrypoint(facts, callee).certainty(),
          callee);
    }
  }

  /** M4: Quarkus runner usage in the main body ⇒ quarkus-main-runner. */
  @Test
  void quarkusRunnerMainEmitsRunnerFact() throws IOException {
    Path root = quarkusRoot("main-quarkus/src/main/java");
    write(root, "demo/QuarkusApp.java", """
        package demo;
        import io.quarkus.runtime.Quarkus;
        import io.quarkus.runtime.QuarkusApplication;
        public class QuarkusApp implements QuarkusApplication {
          public static void main(String[] args) {
            Quarkus.run(QuarkusApp.class, args);
          }
          @Override
          public int run(String... args) { return 0; }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, List.of());
    SemanticCallFacts.Fact fact = entrypoint(facts, "demo.QuarkusApp#main");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, fact.certainty());
    assertEquals("Quarkus application launcher", fact.caller());
    assertEquals("quarkus-main-runner", fact.modelRule());
    assertEquals("quarkus_runner_usage", fact.evidence().get(0).kind());
  }

  /** M5: Quarkus.run inside a string literal is not runner evidence. */
  @Test
  void quarkusRunInStringLiteralIsNotRunner() throws IOException {
    Path root = quarkusRoot("main-quarkus-literal/src/main/java");
    write(root, "demo/LiteralApp.java", """
        package demo;
        public class LiteralApp {
          public static void main(String[] args) {
            System.out.println("Quarkus.run(App.class, args)");
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, List.of());
    SemanticCallFacts.Fact fact = entrypoint(facts, "demo.LiteralApp#main");
    assertEquals("jvm-main-entrypoint", fact.modelRule());
  }

  /** M6: two mains in one scan are two distinct bounded candidates. */
  @Test
  void twoMainsEmitTwoDistinctCandidates() throws IOException {
    Path root = springRoot("main-two/src/main/java");
    write(root, "demo/One.java", """
        package demo;
        public class One {
          public static void main(String[] args) { }
        }
        """);
    write(root, "demo/Two.java", """
        package demo;
        public class Two {
          public static void main(String[] args) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of());
    List<SemanticCallFacts.Fact> mains = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("framework_entrypoint"))
        .filter(item -> item.modelRule().equals("jvm-main-entrypoint"))
        .toList();
    assertEquals(2, mains.size(), facts.frameworkFacts().toString());
    assertEquals(2, mains.stream().map(SemanticCallFacts.Fact::id).distinct().count());
  }

  /** M7: qualified Quarkus.run spelling also marks the runner. */
  @Test
  void qualifiedQuarkusRunEmitsRunnerFact() throws IOException {
    Path root = quarkusRoot("main-quarkus-qualified/src/main/java");
    write(root, "demo/QualifiedApp.java", """
        package demo;
        public class QualifiedApp {
          public static void main(String[] args) {
            io.quarkus.runtime.Quarkus.run(args);
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, List.of());
    assertEquals("quarkus-main-runner", entrypoint(facts, "demo.QualifiedApp#main").modelRule());
  }

  /** M8: lookalike Quarkus receiver does not mark the runner. */
  @Test
  void lookalikeQuarkusReceiverDeclines() throws IOException {
    Path root = quarkusRoot("main-quarkus-lookalike/src/main/java");
    write(root, "demo/com/example/Quarkus.java", """
        package com.example;
        public class Quarkus {
          public static void run(String[] args) { }
        }
        """);
    write(root, "demo/LookalikeApp.java", """
        package demo;
        public class LookalikeApp {
          public static void main(String[] args) {
            com.example.Quarkus.run(args);
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, List.of());
    assertEquals("jvm-main-entrypoint", entrypoint(facts, "demo.LookalikeApp#main").modelRule());
  }

  /** M8b: same-package simple-spelling Quarkus lookalike does not mark the runner. */
  @Test
  void samePackageSimpleQuarkusLookalikeDeclines() throws IOException {
    Path root = quarkusRoot("main-quarkus-simple-lookalike/src/main/java");
    write(root, "demo/Quarkus.java", """
        package demo;
        public class Quarkus {
          public static void run(String[] args) { }
        }
        """);
    write(root, "demo/SimpleLookalikeApp.java", """
        package demo;
        public class SimpleLookalikeApp {
          public static void main(String[] args) {
            Quarkus.run(args);
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, List.of());
    assertEquals("jvm-main-entrypoint", entrypoint(facts, "demo.SimpleLookalikeApp#main").modelRule());
  }

  /** M9: Quarkus.run in a sibling method does not tag the main. */
  @Test
  void quarkusRunInSiblingMethodDoesNotTagMain() throws IOException {
    Path root = quarkusRoot("main-quarkus-sibling/src/main/java");
    write(root, "demo/SiblingApp.java", """
        package demo;
        import io.quarkus.runtime.Quarkus;
        public class SiblingApp {
          public static void main(String[] args) { }
          void startSomewhereElse() {
            Quarkus.run(SiblingApp.class);
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, List.of());
    assertEquals("jvm-main-entrypoint", entrypoint(facts, "demo.SiblingApp#main").modelRule());
  }

  /** A2: the Spring fixture's SpringApplication.run shape stays a plain main. */
  @Test
  void springFixtureReplicaMainIsPlain() throws IOException {
    Path root = springRoot("main-spring-fixture/src/main/java");
    write(root, "com/redhat/lightwell/Application.java", """
        package com.redhat.lightwell;
        import org.springframework.boot.SpringApplication;
        import org.springframework.boot.autoconfigure.SpringBootApplication;
        @SpringBootApplication
        public class Application {
          public static void main(String[] args) {
            SpringApplication.run(Application.class, args);
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of());
    SemanticCallFacts.Fact fact =
        entrypoint(facts, "com.redhat.lightwell.Application#main");
    assertEquals("jvm-main-entrypoint", fact.modelRule());
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, fact.certainty());
  }

  // ------------------------------------------------------------------
  // Interactions and nested types (I1-I3, I1b, N1-N3)
  // ------------------------------------------------------------------

  /** I1: listener + scheduled on one method ⇒ two facts, kind separation. */
  @Test
  void kafkaPlusScheduledEmitTwoFacts() throws IOException {
    Path root = springRoot("interaction-kafka-scheduled/src/main/java");
    write(root, "demo/Both.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.kafka.annotation.KafkaListener;
        import org.springframework.scheduling.annotation.Scheduled;
        @Component
        public class Both {
          @KafkaListener(topics = "orders")
          @Scheduled(fixedRate = 5000)
          public void onKafka(String message) { }
        }
        """);

    SemanticCallFacts facts = analyze(
        AnalysisContext.Framework.SPRING_BOOT, root,
        List.of(metadata("spring-listener-annotations"), metadata("spring-scheduling-annotations")));
    List<SemanticCallFacts.Fact> matches = entrypoints(facts, "demo.Both#onKafka");
    assertEquals(2, matches.size(), facts.frameworkFacts().toString());
    assertTrue(matches.stream().anyMatch(item -> item.modelRule().equals("spring-message-listener")));
    assertTrue(matches.stream().anyMatch(item -> item.modelRule().equals("spring-scheduled-task")));
  }

  /** I1b: two same-kind mechanisms on one method ⇒ two facts, distinct ids. */
  @Test
  void kafkaPlusRabbitEmitTwoDistinctFacts() throws IOException {
    Path root = springRoot("interaction-kafka-rabbit/src/main/java");
    write(root, "demo/TwoBrokers.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.kafka.annotation.KafkaListener;
        import org.springframework.amqp.rabbit.annotation.RabbitListener;
        @Component
        public class TwoBrokers {
          @KafkaListener(topics = "orders")
          @RabbitListener(queues = "q")
          public void onMessage(String message) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, SPRING_LISTENER);
    List<SemanticCallFacts.Fact> matches = entrypoints(facts, "demo.TwoBrokers#onMessage");
    assertEquals(2, matches.size(), facts.frameworkFacts().toString());
    assertEquals(2, matches.stream().map(SemanticCallFacts.Fact::id).distinct().count());
    assertEquals(2, matches.stream()
        .map(item -> item.evidence().get(0).attributes().get("mechanism"))
        .distinct().count());
  }

  /** I2: a listener method that is also a route keeps both facts. */
  @Test
  void listenerThatIsAlsoRouteKeepsBothFacts() throws IOException {
    Path root = springRoot("interaction-route/src/main/java");
    write(root, "demo/RouteAndListener.java", """
        package demo;
        import org.springframework.web.bind.annotation.RestController;
        import org.springframework.web.bind.annotation.GetMapping;
        import org.springframework.kafka.annotation.KafkaListener;
        @RestController
        public class RouteAndListener {
          @GetMapping("/orders")
          @KafkaListener(topics = "orders")
          public String orders() { return "ok"; }
        }
        """);

    SemanticCallFacts facts = analyze(
        AnalysisContext.Framework.SPRING_BOOT, root,
        List.of(metadata("spring-web-annotations"), metadata("spring-listener-annotations")));
    List<SemanticCallFacts.Fact> matches = entrypoints(facts, "demo.RouteAndListener#orders");
    assertEquals(2, matches.size(), facts.frameworkFacts().toString());
    SemanticCallFacts.Fact route = matches.stream()
        .filter(item -> item.modelRule().equals("spring-unique-mvc-route"))
        .findFirst().orElseThrow();
    SemanticCallFacts.Fact listener = matches.stream()
        .filter(item -> item.modelRule().equals("spring-message-listener"))
        .findFirst().orElseThrow();
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, route.certainty());
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, listener.certainty());
  }

  /** I3: a main inside a @Component class stays a plain main fact. */
  @Test
  void mainInsideComponentIsIndependentOfBeanFamilies() throws IOException {
    Path root = springRoot("interaction-main-component/src/main/java");
    write(root, "demo/ComponentApp.java", """
        package demo;
        import org.springframework.stereotype.Component;
        @Component
        public class ComponentApp {
          public static void main(String[] args) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of());
    SemanticCallFacts.Fact fact = entrypoint(facts, "demo.ComponentApp#main");
    assertEquals("jvm-main-entrypoint", fact.modelRule());
    assertTrue(facts.frameworkFacts().stream()
        .filter(item -> item.callee().equals("demo.ComponentApp#main"))
        .allMatch(item -> item.relationshipType().equals("framework_entrypoint")),
        facts.frameworkFacts().toString());
  }

  /** N1: listener in a nested @Component type emits with the nested callee. */
  @Test
  void nestedComponentListenerEmits() throws IOException {
    Path root = springRoot("nested-component/src/main/java");
    write(root, "demo/Outer.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.kafka.annotation.KafkaListener;
        public class Outer {
          @Component
          public static class Nested {
            @KafkaListener(topics = "orders")
            public void onKafka(String message) { }
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, SPRING_LISTENER);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(facts, "demo.Outer$Nested#onKafka").certainty());
  }

  /** N2: listener in a nested non-bean type ⇒ no fact. */
  @Test
  void nestedNonBeanListenerIsSuppressed() throws IOException {
    Path root = springRoot("nested-non-bean/src/main/java");
    write(root, "demo/Outer.java", """
        package demo;
        import org.springframework.kafka.annotation.KafkaListener;
        public class Outer {
          public static class Nested {
            @KafkaListener(topics = "orders")
            public void onKafka(String message) { }
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, SPRING_LISTENER);
    assertTrue(entrypoints(facts, "demo.Outer$Nested#onKafka").isEmpty(),
        facts.frameworkFacts().toString());
  }

  /** N3: @Observes in a nested @ApplicationScoped type emits. */
  @Test
  void nestedApplicationScopedObserverEmits() throws IOException {
    Path root = quarkusRoot("nested-observer/src/main/java");
    write(root, "demo/Outer.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        public class Outer {
          @ApplicationScoped
          public static class Nested {
            void onEvent(@Observes Object event) { }
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(facts, "demo.Outer$Nested#onEvent").certainty());
  }

  /** N4: a method-local class cannot be a CDI bean, so its observer declines. */
  @Test
  void localClassObserverDeclines() throws IOException {
    Path root = quarkusRoot("local-observer/src/main/java");
    write(root, "demo/LocalObserver.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public class LocalObserver {
          void dispatch() {
            @ApplicationScoped
            class Local {
              void onEvent(@Observes Object event) { }
            }
            new Local().onEvent(new Object());
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertTrue(facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("framework_entrypoint"))
        .noneMatch(item -> item.callee().contains("Local#onEvent")),
        facts.frameworkFacts().toString());
  }

  // ------------------------------------------------------------------
  // JEP 512 launch protocol (issue #165, J-cells): instance and no-arg
  // mains recognized from the javac index under javaRelease >= 25.
  // ------------------------------------------------------------------

  /** J1: instance no-arg main, release 25 ⇒ jvm-launch-protocol-entrypoint. */
  @Test
  void j1InstanceMainNoArgEmitsLaunchProtocolFact() throws IOException {
    Path root = springRoot("jep512-instance-noarg/src/main/java");
    write(root, "demo/InstanceNoArg.java", """
        package demo;
        public class InstanceNoArg {
          void main() { }
        }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 25);
    SemanticCallFacts.Fact fact = entrypoint(facts, "demo.InstanceNoArg#main");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, fact.certainty());
    assertEquals("jvm-launch-protocol-entrypoint", fact.modelRule());
    assertEquals("external JVM launcher", fact.caller());
    assertEquals("main_declaration", fact.evidence().get(0).kind());
    assertEquals("jep512", fact.evidence().get(0).attributes().get("mechanism"));
    assertEquals(List.of("void main()"), fact.evidence().get(0).symbols());
  }

  /** J2: instance String[]-arg main, release 25 ⇒ fact with the args shape. */
  @Test
  void j2InstanceMainStringArgEmits() throws IOException {
    Path root = springRoot("jep512-instance-args/src/main/java");
    write(root, "demo/InstanceArgs.java", """
        package demo;
        public class InstanceArgs {
          void main(String[] args) { }
        }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 25);
    SemanticCallFacts.Fact fact = entrypoint(facts, "demo.InstanceArgs#main");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, fact.certainty());
    assertEquals("jvm-launch-protocol-entrypoint", fact.modelRule());
    assertEquals(List.of("void main(String[])"), fact.evidence().get(0).symbols());
  }

  /** J3: static no-arg main, release 25 ⇒ fact, static spelled in the symbol. */
  @Test
  void j3StaticNoArgMainEmits() throws IOException {
    Path root = springRoot("jep512-static-noarg/src/main/java");
    write(root, "demo/StaticNoArg.java", """
        package demo;
        public class StaticNoArg {
          static void main() { }
        }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 25);
    SemanticCallFacts.Fact fact = entrypoint(facts, "demo.StaticNoArg#main");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, fact.certainty());
    assertEquals("jvm-launch-protocol-entrypoint", fact.modelRule());
    assertEquals(List.of("static void main()"), fact.evidence().get(0).symbols());
  }

  /** J4: protected and package mains emit; a private main is not launchable. */
  @Test
  void j4AccessModifiersProtectedAndPackageEmitPrivateDeclines() throws IOException {
    Path root = springRoot("jep512-access/src/main/java");
    write(root, "demo/AccessShapes.java", """
        package demo;
        public class AccessShapes {
          protected void main() { }
        }
        """);
    write(root, "demo/PkgMain.java", """
        package demo;
        class PkgMain {
          void main() { }
        }
        """);
    write(root, "demo/PrivMain.java", """
        package demo;
        public class PrivMain {
          private void main() { }
        }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 25);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(facts, "demo.AccessShapes#main").certainty());
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(facts, "demo.PkgMain#main").certainty());
    assertTrue(entrypoints(facts, "demo.PrivMain#main").isEmpty(),
        "a private main is not launchable (probe-verified under the pinned 25);"
            + " facts: " + facts.frameworkFacts());
  }

  /** J5: same shapes under release 21 ⇒ no fact (classic protocol only). */
  @Test
  void j5Release21KeepsClassicProtocol() throws IOException {
    Path root = springRoot("jep512-release21/src/main/java");
    write(root, "demo/InstanceNoArg.java", """
        package demo;
        public class InstanceNoArg {
          void main() { }
        }
        """);
    write(root, "demo/StaticNoArg.java", """
        package demo;
        public class StaticNoArg {
          static void main() { }
        }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 21);
    assertTrue(facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("framework_entrypoint"))
        .noneMatch(item -> item.callee().contains("main")),
        "pre-25 estates keep the classic protocol; facts: " + facts.frameworkFacts());
  }

  /** J6: main-like lookalikes decline under release 25 (index shape truth). */
  @Test
  void j6LookalikesDeclineUnderRelease25() throws IOException {
    Path root = springRoot("jep512-lookalikes/src/main/java");
    write(root, "demo/Lookalikes.java", """
        package demo;
        public class Lookalikes {
          void main(String notAnArray) { }
          void main(int[] args) { }
          void main(String a, String b) { }
          int main(String[] args) { return 0; }
        }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 25);
    assertTrue(facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("framework_entrypoint"))
        .noneMatch(item -> item.callee().startsWith("demo.Lookalikes#")),
        "only void mains with no or one String[] parameter are launchable;"
            + " facts: " + facts.frameworkFacts());
  }

  /** J7: a classic main under release 25 keeps its single classic fact. */
  @Test
  void j7ClassicMainUnder25KeepsSingleClassicFact() throws IOException {
    Path root = springRoot("jep512-classic-under-25/src/main/java");
    write(root, "demo/App.java", """
        package demo;
        public class App {
          public static void main(String[] args) { }
        }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 25);
    List<SemanticCallFacts.Fact> matches = entrypoints(facts, "demo.App#main");
    assertEquals(1, matches.size(), facts.frameworkFacts().toString());
    assertEquals("jvm-main-entrypoint", matches.get(0).modelRule());
  }

  /** J7b: classic + instance main in one class ⇒ two facts, distinct rules. */
  @Test
  void j7bClassicAndInstanceMainSameClassEmitTwoDistinctFacts() throws IOException {
    Path root = springRoot("jep512-classic-plus-instance/src/main/java");
    write(root, "demo/Dual.java", """
        package demo;
        public class Dual {
          public static void main(String[] args) { }
          void main() { }
        }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 25);
    List<SemanticCallFacts.Fact> matches = entrypoints(facts, "demo.Dual#main");
    assertEquals(2, matches.size(), facts.frameworkFacts().toString());
    assertEquals(1, matches.stream()
        .filter(item -> item.modelRule().equals("jvm-main-entrypoint")).count());
    assertEquals(1, matches.stream()
        .filter(item -> item.modelRule().equals("jvm-launch-protocol-entrypoint")).count());
    assertEquals(2, matches.stream().map(SemanticCallFacts.Fact::id).distinct().count(),
        "the two candidates are distinct declarations with distinct fact ids");
  }

  /** J7c: a non-main method never takes the launch-protocol arm. */
  @Test
  void j7cWrongAttributionGuardFooNeverEmits() throws IOException {
    Path root = springRoot("jep512-name-gate/src/main/java");
    write(root, "demo/NameGate.java", """
        package demo;
        public class NameGate {
          void foo() { }
          void main() { }
        }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 25);
    assertEquals(1, entrypoints(facts, "demo.NameGate#main").size(),
        facts.frameworkFacts().toString());
    assertTrue(facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("framework_entrypoint"))
        .noneMatch(item -> item.callee().equals("demo.NameGate#foo")),
        "the arm correlates the method's own name only; facts: "
            + facts.frameworkFacts());
  }

  /** J7d: same-class instance-main overloads ⇒ two facts, distinct ids. */
  @Test
  void j7dSameClassInstanceMainOverloadsEmitTwoDistinctFacts() throws IOException {
    Path root = springRoot("jep512-overloads/src/main/java");
    write(root, "demo/Overloads.java", """
        package demo;
        public class Overloads {
          void main() { }
          void main(String[] args) { }
        }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 25);
    List<SemanticCallFacts.Fact> matches = entrypoints(facts, "demo.Overloads#main");
    assertEquals(2, matches.size(), facts.frameworkFacts().toString());
    assertEquals(2, matches.stream().map(SemanticCallFacts.Fact::id).distinct().count());
    assertTrue(matches.stream()
        .anyMatch(item -> item.evidence().get(0).symbols().equals(List.of("void main()"))));
    assertTrue(matches.stream()
        .anyMatch(item -> item.evidence().get(0).symbols()
            .equals(List.of("void main(String[])"))));
  }

  /** J9: bounded parameter spellings canonicalize through the index. */
  @Test
  void j9InstanceMainParameterSpellingsCanonicalize() throws IOException {
    Path root = springRoot("jep512-spellings/src/main/java");
    write(root, "demo/Varargs.java", """
        package demo;
        public class Varargs {
          void main(String... args) { }
        }
        """);
    write(root, "demo/FinalParam.java", """
        package demo;
        public class FinalParam {
          void main(final String[] args) { }
        }
        """);
    write(root, "demo/CStyle.java", """
        package demo;
        public class CStyle {
          void main(String args[]) { }
        }
        """);
    write(root, "demo/AnnotatedParam.java", """
        package demo;
        public class AnnotatedParam {
          void main(final @SuppressWarnings("x") String[] args) { }
        }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 25);
    for (String callee : List.of(
        "demo.Varargs#main", "demo.FinalParam#main",
        "demo.CStyle#main", "demo.AnnotatedParam#main")) {
      SemanticCallFacts.Fact fact = entrypoint(facts, callee);
      assertEquals(SemanticCallFacts.Certainty.POSSIBLE, fact.certainty(), callee);
      assertEquals(List.of("void main(String[])"), fact.evidence().get(0).symbols(),
          callee);
    }
  }

  /**
   * J10: a compact source file under the DEFAULT lane, release 25: the
   * scanner no longer crashes (the #164 gap), the clamped index declines,
   * and a classic sibling still emits — the scan is not silently degraded.
   */
  @Test
  void j10CompactFileDefaultLaneNoCrashNoFact() throws IOException {
    Path root = springRoot("jep512-compact-default-lane/src/main/java");
    write(root, "Compact.java", """
        void main() {
          System.out.println("compact");
        }
        """);
    write(root, "demo/App.java", """
        package demo;
        public class App {
          public static void main(String[] args) { }
        }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 25);
    // The index compiles with --release min(estate release, runtime
    // feature): on a 25+ runtime the implicit class is modeled and the
    // launch-protocol root EMITS; on an older runtime the release-clamped
    // index cannot model it and silently declines (the pre-existing
    // release_clamped design). Both sides are pinned — the JVM-independent
    // invariant is the NO-CRASH (the #164 gap) and the classic sibling.
    if (Runtime.version().feature() >= 25) {
      assertEquals(1, entrypoints(facts, "Compact#main").size(),
          "an unclamped index recognizes the implicit class; facts: "
              + facts.frameworkFacts());
    } else {
      assertTrue(entrypoints(facts, "Compact#main").isEmpty(),
          "the release-clamped index cannot model the implicit class;"
              + " facts: " + facts.frameworkFacts());
    }
    assertEquals(1, entrypoints(facts, "demo.App#main").size(),
        "the classic sibling keeps its fact; facts: " + facts.frameworkFacts());
  }

  /** J11a: type-less non-compact units keep the loud failure under release 25. */
  @Test
  void j11aTypeLessUnitsKeepLoudFailure() throws IOException {
    for (String name : List.of("ImportsOnly", "SemicolonOnly", "Garbage",
        "ReturnStmt", "AnonAlloc", "FieldOnly", "Empty")) {
      Path single = springRoot("jep512-loud-" + name + "/src/main/java");
      write(single, name + ".java", switch (name) {
        case "ImportsOnly" -> "import java.util.List;\n";
        case "SemicolonOnly" -> ";\n";
        case "Garbage" -> ")))\n";
        case "ReturnStmt" -> "return foo();\n";
        case "AnonAlloc" -> "new Foo() {\n  int x = 1;\n}\n";
        case "FieldOnly" -> "int x = 1;\n";
        default -> "";
      });
      assertThrows(IllegalStateException.class,
          () -> analyze(AnalysisContext.Framework.SPRING_BOOT, single, List.of(), 25),
          name + " is not a compact source file; the loud failure is preserved");
    }
  }

  /** J11b: non-identifier and empty base names keep the loud failure. */
  @Test
  void j11bNonIdentifierNamesKeepLoudFailure() throws IOException {
    Path dotJava = springRoot("jep512-dotjava/src/main/java");
    write(dotJava, ".java", "void main() { }\n");
    assertThrows(IllegalStateException.class,
        () -> analyze(AnalysisContext.Framework.SPRING_BOOT, dotJava, List.of(), 25),
        "an empty base component is not an implicit class name");

    Path hyphen = springRoot("jep512-hyphen/src/main/java");
    write(hyphen, "My-File.java", "void main() { }\n");
    assertThrows(IllegalStateException.class,
        () -> analyze(AnalysisContext.Framework.SPRING_BOOT, hyphen, List.of(), 25),
        "a non-identifier base name is not an implicit class name");
  }

  /** J11c: a package declaration with unenclosed members is not compact. */
  @Test
  void j11cPackagePlusUnenclosedMembersKeepLoudFailure() throws IOException {
    Path root = springRoot("jep512-packaged/src/main/java");
    write(root, "Packaged.java", """
        package demo;
        void main() { }
        """);
    assertThrows(IllegalStateException.class,
        () -> analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 25),
        "a compact source file cannot have a package declaration");
  }

  /**
   * J11d: compact files with nested member types (both orderings) route to
   * the implicit name under the default lane — no crash, no fact (the
   * clamped index declines), classic siblings unaffected.
   */
  @Test
  void j11dCompactNestedTypesDefaultLaneNoCrash() throws IOException {
    Path root = springRoot("jep512-nested-default-lane/src/main/java");
    write(root, "MainFirst.java", """
        void main() { }
        class Helper { }
        """);
    write(root, "TypeFirst.java", """
        class Helper2 { }
        void main() { }
        """);
    write(root, "LocalClass.java", """
        void main() {
          class L { }
        }
        """);
    write(root, "demo/App.java", """
        package demo;
        public class App {
          public static void main(String[] args) { }
        }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 25);
    assertTrue(facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("framework_entrypoint"))
        .noneMatch(item -> item.callee().startsWith("Helper")),
        "no fact is attributed to a nested member type of an implicit class;"
            + " facts: " + facts.frameworkFacts());
    assertEquals(1, entrypoints(facts, "demo.App#main").size(),
        "the classic sibling keeps its fact; facts: " + facts.frameworkFacts());
  }

  /**
   * J11e: pre-25 routing — a compact-shaped file under release 21 keeps the
   * classic first-TYPE-match behavior (the classic main inside the nested
   * Helper still emits; the unenclosed main is gated off by the release
   * check, JVM-independently). The release-25 arm of the same fixture is
   * runtime-JVM-dependent in the default lane (an unclamped 25+ index
   * would recognize the unenclosed main) and is pinned by the java25 lane
   * L4 under the pinned Temurin 25 instead.
   */
  @Test
  void j11ePre25RoutingKeepsClassicBehavior() throws IOException {
    Path root = springRoot("jep512-pre25/src/main/java");
    write(root, "Shape.java", """
        void main() { }
        class Helper {
          public static void main(String[] args) { }
        }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 21);
    assertEquals(1, entrypoints(facts, "Helper#main").size(),
        "the nested classic main keeps its fact; facts: " + facts.frameworkFacts());
    assertTrue(entrypoints(facts, "Shape#main").isEmpty(),
        "release 21 keeps the classic protocol for the unenclosed main;"
            + " facts: " + facts.frameworkFacts());
  }

  /**
   * J11f: file-name boundaries — contextual keywords are VALID implicit
   * class names (probe-verified under the pinned 25: {@code var.java}
   * compiles and launches); reserved words and the reserved underscore
   * keep the loud failure. Scanner-level (JVM-independent): the typeName
   * is the file base name, never a nested member type's name.
   */
  @Test
  void j11fFileNameBoundariesContextualKeywordsAndReservedWords() throws IOException {
    Path varRoot = springRoot("jep512-name-var/src/main/java");
    write(varRoot, "var.java", """
        void main() { }
        """);
    assertEquals("var", typeNameOf(varRoot, "var.java"));

    Path recordRoot = springRoot("jep512-name-record/src/main/java");
    write(recordRoot, "record.java", """
        void main() { }
        class Helper { }
        """);
    assertEquals("record", typeNameOf(recordRoot, "record.java"),
        "the member type's name must never become the file's type name");

    for (String name : List.of("true", "_")) {
      Path loud = springRoot("jep512-name-" + name + "/src/main/java");
      write(loud, name + ".java", "void main() { }\n");
      assertThrows(IllegalStateException.class,
          () -> analyze(AnalysisContext.Framework.SPRING_BOOT, loud, List.of(), 25),
          name + ".java is rejected by javac and keeps the loud failure");
    }
  }

  /** J11g: single-character and prefix-overlap file names stay distinct. */
  @Test
  void j11gIdentifierBoundariesStayDistinct() throws IOException {
    Path root = springRoot("jep512-name-overlap/src/main/java");
    write(root, "C.java", "void main() { }\n");
    write(root, "Compact.java", "void main() { }\n");
    write(root, "Compact2.java", "void main() { }\n");
    assertEquals("C", typeNameOf(root, "C.java"));
    assertEquals("Compact", typeNameOf(root, "Compact.java"));
    assertEquals("Compact2", typeNameOf(root, "Compact2.java"));
  }

  /** J11h: an annotated compact main (maskAnnotationArguments interaction). */
  @Test
  void j11hAnnotatedCompactMainRoutesToImplicitName() throws IOException {
    Path root = springRoot("jep512-annotated/src/main/java");
    write(root, "Annotated.java", """
        @SuppressWarnings({"a", "b"})
        void main() { }
        """);
    assertEquals("Annotated", typeNameOf(root, "Annotated.java"));
  }

  /** The scanner's derived type name for one file, at release 25. */
  private String typeNameOf(Path sourceRoot, String relative) {
    AnalysisContext context = AnalysisContext.builder()
        .id("jep512-name-boundary")
        .framework(AnalysisContext.Framework.SPRING_BOOT)
        .frameworkVersion("2.7.18")
        .fixtureId("fsi-spring-boot")
        .javaRelease(25)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve("classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
    return new SourceMetadataScanner(context).files().stream()
        .filter(file -> file.path().getFileName().toString().equals(relative))
        .findFirst()
        .orElseThrow(() -> new AssertionError("file not scanned: " + relative))
        .typeName();
  }

  /**
   * J12: the plan-promised certainty pin — a release-25 default-lane scan
   * (which carries a release_clamped index row on pre-25 runtimes) still
   * emits its non-entrypoint facts at FULL certainty: the Class.forName
   * reflection-target fact stays DEFINITE while the launch-protocol main
   * is POSSIBLE. The pinned channel is the index integrity fail-close:
   * release_clamped sits in the index diagnostics on a pre-25 runtime but
   * outside INTEGRITY_CODES; a regression that added it there would set
   * the reflection-target ladder to disabled (JavacReflectionTargets) and
   * downgrade the Class.forName fact to UNRESOLVED, failing here.
   */
  @Test
  void j12Release25ScanKeepsNonEntrypointFactsDefinite() throws IOException {
    Path root = springRoot("jep512-certainty-pin/src/main/java");
    write(root, "demo/Probe.java", """
        package demo;
        public class Probe {
          void main() { }
          void audit() throws ClassNotFoundException {
            Class.forName("demo.Present");
          }
        }
        class Present { }
        """);

    SemanticCallFacts facts =
        analyzeWithDynamicFeatures(root, 25);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(facts, "demo.Probe#main").certainty());
    assertTrue(facts.providerFacts().stream()
            .anyMatch(item -> item.caller().equals("demo.Probe#audit")
                && item.relationshipType().equals("reflection")
                && item.evidence().get(0).symbols().contains("Class.forName")
                && item.certainty() == SemanticCallFacts.Certainty.DEFINITE),
        "the release_clamped index row must not downgrade scan-global"
            + " certainty; facts: " + facts.providerFacts());
  }

  /** The analyze form that carries scanner dynamic features (reflection). */
  private SemanticCallFacts analyzeWithDynamicFeatures(Path sourceRoot, int release) {
    AnalysisContext context = AnalysisContext.builder()
        .id("jep512-certainty-pin")
        .framework(AnalysisContext.Framework.SPRING_BOOT)
        .frameworkVersion("2.7.18")
        .fixtureId("fsi-spring-boot")
        .javaRelease(release)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve("classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
    return new JavaAnalysisAdapter().analyze(context, new AnalysisGraph(
        List.of(),
        new SourceMetadataScanner(context).dynamicFeatures(),
        java.util.Set.of(),
        "SootUp",
        "3.0.1",
        0,
        0));
  }

  /**
   * J13: same-arity different-shape overloads — position correlation (the
   * textual declaration's line within the indexed member's line span)
   * resolves each declaration to its OWN member: the instance
   * {@code main(String[])} emits while the {@code main(int[])} overload
   * declines on shape. The arity-only lookup declined both as ambiguous
   * (CodeRabbit r1).
   */
  @Test
  void j13SameArityOverloadsResolveByPosition() throws IOException {
    Path root = springRoot("jep512-overload-position/src/main/java");
    write(root, "demo/OverloadShapes.java", """
        package demo;
        public class OverloadShapes {
          void main(String[] args) { }
          void main(int[] args) { }
        }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 25);
    List<SemanticCallFacts.Fact> matches = entrypoints(facts, "demo.OverloadShapes#main");
    assertEquals(1, matches.size(), facts.frameworkFacts().toString());
    assertEquals("jvm-launch-protocol-entrypoint", matches.get(0).modelRule());
    assertEquals(List.of("void main(String[])"), matches.get(0).evidence().get(0).symbols());
  }

  /**
   * J13b: comment-corrupted and annotated parameter/declaration spellings
   * still correlate — position, not parameter-text arity, selects the
   * member (CodeRabbit r1).
   */
  @Test
  void j13bCommentedAndAnnotatedSpellingsCorrelate() throws IOException {
    Path root = springRoot("jep512-commented-params/src/main/java");
    write(root, "demo/Commented.java", """
        package demo;
        public class Commented {
          void main(String /* index */ args[]) { }
        }
        """);
    write(root, "demo/Annotated.java", """
        package demo;
        public class Annotated {
          @SuppressWarnings("x")
          void main() { }
        }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 25);
    assertEquals(List.of("void main(String[])"),
        entrypoint(facts, "demo.Commented#main").evidence().get(0).symbols());
    assertEquals(List.of("void main()"),
        entrypoint(facts, "demo.Annotated#main").evidence().get(0).symbols());
  }

  /** J13c: a supplementary-plane file name is a valid implicit class name. */
  @Test
  void j13cSupplementaryPlaneFileNameIsImplicitName() throws IOException {
    Path root = springRoot("jep512-supplementary/src/main/java");
    write(root, "\uD835\uDD4F.java", "void main() { }\n");
    assertEquals("\uD835\uDD4F", typeNameOf(root, "\uD835\uDD4F.java"));
  }

  /**
   * J14: same-line overloads — both launchable shapes emit (distinct ids
   * and symbols). Resolution is by the OFFSET discriminator (appendix B);
   * the textual-arity path is defensive-only, so this cell now pins the
   * OUTCOME (both emit) rather than the arity mechanism.
   */
  @Test
  void j14SameLineOverloadsResolveByArity() throws IOException {
    Path root = springRoot("jep512-same-line/src/main/java");
    write(root, "demo/SameLine.java", """
        package demo;
        public class SameLine {
          void main() { } void main(String[] args) { }
        }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 25);
    List<SemanticCallFacts.Fact> matches = entrypoints(facts, "demo.SameLine#main");
    assertEquals(2, matches.size(), facts.frameworkFacts().toString());
    assertEquals(2, matches.stream().map(SemanticCallFacts.Fact::id).distinct().count());
  }

  /**
   * J15: source-file identity (CodeRabbit round 2) — a flat-named nested
   * {@code Helper} in a compact file must never validate its shape against
   * a same-named top-level type in ANOTHER file, even with matching line
   * numbers. The real top-level {@code Helper#main} still emits, with its
   * own file's evidence.
   */
  @Test
  void j15CrossFileSameNameOwnerDoesNotBorrow() throws IOException {
    Path root = springRoot("jep512-cross-file/src/main/java");
    write(root, "Helper.java", """
        class Helper {
          void main() { }
        }
        """);
    write(root, "Holder.java", """
        class Helper {
          void main() { }
        }
        void main() { }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 25);
    List<SemanticCallFacts.Fact> helperFacts = entrypoints(facts, "Helper#main");
    if (Runtime.version().feature() >= 25) {
      // The top-level Helper's own main is a real launch-protocol root,
      // with its own file's evidence — never Holder.java's declaration.
      assertEquals(1, helperFacts.size(), facts.frameworkFacts().toString());
      assertTrue(helperFacts.get(0).evidence().get(0).path().endsWith("Helper.java"),
          "the surviving fact is the top-level Helper's own declaration;"
              + " facts: " + facts.frameworkFacts());
    } else {
      // Under a pre-25 runtime the clamped index cannot parse the compact
      // Holder.java, and javac's error recovery synthesizes a duplicate
      // Helper (duplicate_binary_name diagnostic) — the whole seam family
      // declines duplicate binary names, so BOTH Helper declarations
      // decline: the safe direction, and the cross-file borrowing this
      // cell guards against is equally closed.
      assertTrue(helperFacts.isEmpty(),
          "duplicate binary names decline wholesale under the clamped index;"
              + " facts: " + facts.frameworkFacts());
    }
    // The compact file's unenclosed main emits under its implicit name on
    // a 25+ runtime (the J10 dual-sided contract); the nested Helper's
    // main (flat-named) never borrows cross-file on either runtime.
    if (Runtime.version().feature() >= 25) {
      assertEquals(1, entrypoints(facts, "Holder#main").size(),
          facts.frameworkFacts().toString());
    }
  }

  /**
   * J14b (issue #165 appendix B): the commented same-line overload — the
   * corrupted textual arity (-1) cannot disambiguate a same-line pair, but
   * the OFFSET discriminator can: each declaration resolves to its own
   * indexed member (the unique member with the smallest start offset at or
   * after the textual anchor), so BOTH launchable shapes emit. Uncountable
   * arity no longer forces abstention when the offset pins the declaration;
   * the index's canonical shape remains the truth.
   */
  @Test
  void j14bCommentedSameLineOverloadResolvesByOffset() throws IOException {
    Path root = springRoot("jep512-same-line-comment/src/main/java");
    write(root, "demo/SameLineComment.java", """
        package demo;
        public class SameLineComment {
          void main() { } void main(String /* c */ args[]) { }
        }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 25);
    List<SemanticCallFacts.Fact> matches = entrypoints(facts, "demo.SameLineComment#main");
    assertEquals(2, matches.size(),
        "both same-line declarations resolve by offset and emit; facts: "
            + facts.frameworkFacts());
    assertEquals(2, matches.stream().map(SemanticCallFacts.Fact::id).distinct().count());
    assertTrue(matches.stream().anyMatch(item ->
        item.evidence().get(0).symbols().equals(List.of("void main()"))));
    assertTrue(matches.stream().anyMatch(item ->
        item.evidence().get(0).symbols().equals(List.of("void main(String[])"))));
  }

  /**
   * J16: an unresolved-parameter same-line sibling (CodeRabbit round 4) —
   * error-type members must stay available during position and arity
   * correlation so the {@code main(Missing x)} declaration selects (and
   * then declines on) its OWN error member, instead of borrowing the
   * no-arg sibling's shape as evidence.
   */
  @Test
  void j16UnresolvedParameterSameLineSiblingDoesNotBorrow() throws IOException {
    Path root = springRoot("jep512-error-same-line/src/main/java");
    write(root, "demo/Err.java", """
        package demo;
        public class Err {
          void main() { } void main(Missing x) { }
        }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 25);
    List<SemanticCallFacts.Fact> matches = entrypoints(facts, "demo.Err#main");
    assertEquals(1, matches.size(),
        "only the no-arg declaration emits; the unresolved-parameter"
            + " declaration declines on its own error member; facts: "
            + facts.frameworkFacts());
    assertEquals(List.of("void main()"), matches.get(0).evidence().get(0).symbols());
  }

  /**
   * J17 (issue #165 appendix B): same-line SAME-ARITY different-erasure
   * overloads RESOLVE by the offset discriminator — each textual
   * declaration correlates to the unique indexed member with the smallest
   * start offset at or after its anchor, so the launchable
   * {@code main(String[])} emits and the {@code main(int[])} overload
   * declines on canonical shape. The appendix-A decline contract is
   * superseded.
   */
  @Test
  void j17SameAritySameLineOverloadsResolveByOffset() throws IOException {
    Path root = springRoot("jep512-same-arity/src/main/java");
    write(root, "demo/SameArity.java", """
        package demo;
        public class SameArity {
          void main(String[] a) { } void main(int[] b) { }
        }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 25);
    List<SemanticCallFacts.Fact> matches = entrypoints(facts, "demo.SameArity#main");
    assertEquals(1, matches.size(),
        "the launchable String[] main emits; the int[] overload declines on"
            + " shape; facts: " + facts.frameworkFacts());
    assertEquals(List.of("void main(String[])"), matches.get(0).evidence().get(0).symbols());
  }

  /**
   * J18 (appendix C, CodeRabbit round 6 finding 1): a comment containing
   * {@code @} before a declaration shifts the textual method line (the
   * annotation-position heuristic reads raw source), so the line-based
   * correlation matched the WRONG member. The offset window — the indexed
   * member whose start offset lies in [textual anchor, textual match end)
   * — is the declaration's identity regardless of the corrupted line.
   */
  @Test
  void j18CommentAtShiftedLineDoesNotBorrowSiblingShape() throws IOException {
    Path root = springRoot("jep512-comment-shift/src/main/java");
    write(root, "demo/CommentShift.java", """
        package demo;
        public class CommentShift {
          void main() {} // @note
          void main(int[] args) {}
        }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 25);
    List<SemanticCallFacts.Fact> matches = entrypoints(facts, "demo.CommentShift#main");
    assertEquals(1, matches.size(),
        "only the no-arg declaration emits; the int[] declaration (whose"
            + " textual line was shifted by the comment's @) must not borrow"
            + " the sibling's shape; facts: " + facts.frameworkFacts());
    assertEquals(List.of("void main()"), matches.get(0).evidence().get(0).symbols());
  }

  /**
   * J19 (appendix C, CodeRabbit round 6 finding 3): a compact source file
   * whose member interface extends a Spring Data repository contract must
   * not fabricate repository facts for the IMPLICIT class — the member
   * type's header is not the implicit class's header.
   */
  @Test
  void j19CompactMemberInterfaceDoesNotFabricateRepository() throws IOException {
    Path root = springRoot("jep512-compact-repository/src/main/java");
    write(root, "Rich.java", """
        import org.springframework.data.repository.CrudRepository;

        interface Helper extends CrudRepository {}

        void main() {}
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 25);
    assertTrue(facts.frameworkFacts().stream()
            .filter(item -> item.relationshipType().equals("generated_implementation")
                || item.relationshipType().equals("delegated_implementation"))
            .noneMatch(item -> item.callee().startsWith("Rich#")),
        "the implicit class Rich is not a Spring Data repository; facts: "
            + facts.frameworkFacts());
    if (Runtime.version().feature() >= 25) {
      assertEquals(1, entrypoints(facts, "Rich#main").size(),
          "the launch-protocol root still emits; facts: " + facts.frameworkFacts());
    }
  }

  /**
   * J20 (appendix C, CodeRabbit round 6 finding 4): the classic arm's
   * {@code String[]} parameter check is textual, so a lookalike
   * {@code String} — an explicit single-type import or a same-file
   * declared type named {@code String} — must not emit a classic
   * {@code jvm-main-entrypoint} fact: the launch descriptor requires
   * {@code java.lang.String[]}, and {@code demo.String[]} is not
   * launchable. Newly reachable in compact files (the #165 crash fix made
   * them scannable); the gate applies to normal files equally.
   */
  @Test
  void j20LookalikeStringClassicMainDeclines() throws IOException {
    Path root = springRoot("jep512-lookalike-string/src/main/java");
    write(root, "demo/String.java", """
        package demo;
        public class String { }
        """);
    write(root, "Compact.java", """
        import demo.String;

        public static void main(String[] args) { }
        void main() { }
        """);
    write(root, "demo/Shadow.java", """
        package demo;
        public class Shadow {
          class String { }
          public static void main(String[] args) { }
        }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 25);
    assertTrue(facts.frameworkFacts().stream()
            .filter(item -> item.relationshipType().equals("framework_entrypoint"))
            .noneMatch(item -> item.modelRule().equals("jvm-main-entrypoint")),
        "a demo.String[] parameter is not the classic protocol's"
            + " java.lang.String[]; facts: " + facts.frameworkFacts());
    if (Runtime.version().feature() >= 25) {
      assertEquals(1, entrypoints(facts, "Compact#main").size(),
          "the no-arg launch-protocol main still emits; facts: "
              + facts.frameworkFacts());
    }
  }

  /**
   * J21 (appendix C, CodeRabbit round 7 finding 5): a canonical
   * {@code import java.lang.String;} does not rescue a shadowed member
   * type — in a compact file, a member {@code class String {}} shadows
   * the import for the implicit class's members, so the unenclosed
   * classic main's parameter is {@code Compact.String[]}, not launchable.
   * The shadow check must run BEFORE the import acceptance.
   */
  @Test
  void j21CanonicalImportDoesNotRescueShadowedMemberString() throws IOException {
    Path root = springRoot("jep512-import-shadow/src/main/java");
    write(root, "Compact.java", """
        import java.lang.String;

        class String {}

        public static void main(String[] args) {}
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 25);
    assertTrue(facts.frameworkFacts().stream()
            .filter(item -> item.relationshipType().equals("framework_entrypoint"))
            .noneMatch(item -> item.modelRule().equals("jvm-main-entrypoint")),
        "the member String shadows the canonical import for the implicit"
            + " class's members; facts: " + facts.frameworkFacts());
  }

  /**
   * J21b (appendix C, CodeRabbit round 7 finding 6): the shadow check
   * must be scoped to the declaration site — a SIBLING top-level type's
   * nested {@code String} is not visible at {@code App.main}, whose
   * parameter is {@code java.lang.String[]} (compiler-verified by the
   * reviewer). The file-wide check false-declined it.
   */
  @Test
  void j21bSiblingNestedStringDoesNotShadow() throws IOException {
    Path root = springRoot("jep512-sibling-shadow/src/main/java");
    write(root, "demo/App.java", """
        package demo;
        class App {
          public static void main(String[] args) {}
        }
        class Other {
          class String {}
        }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 17);
    assertEquals(1, entrypoints(facts, "demo.App#main").size(),
        "App.main's String is java.lang.String — the classic fact must"
            + " survive a sibling type's nested String; facts: "
            + facts.frameworkFacts());
  }

  /**
   * J22 (appendix D, shadow-space cell 2): interface members are
   * implicitly public static (JLS 9.5) and unconditionally inherited —
   * {@code I.String} is in scope at {@code App.main} through the
   * implements clause, so the classic main's parameter is
   * {@code App$String[]}, not launchable.
   */
  @Test
  void j22InterfaceInheritedStringShadows() throws IOException {
    Path root = springRoot("jep512-interface-member/src/main/java");
    write(root, "demo/I.java", """
        package demo;
        public interface I {
          class String {}
        }
        """);
    write(root, "demo/App.java", """
        package demo;
        public class App implements I {
          public static void main(String[] args) {}
        }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 17);
    assertTrue(entrypoints(facts, "demo.App#main").isEmpty(),
        "I.String is inherited by App and shadows java.lang.String;"
            + " facts: " + facts.frameworkFacts());
  }

  /**
   * J23 (appendix D, shadow-space cell 3): a METHOD type parameter named
   * {@code String} shadows java.lang.String for the parameter types
   * (JLS 6.3) — the shape COMPILES and the launcher rejects it
   * ("Main method not found", javac-probed under the pinned 25): the
   * parameter erases to {@code Object[]}, a real fabrication cell.
   */
  @Test
  void j23MethodTypeParameterStringShadows() throws IOException {
    Path root = springRoot("jep512-type-param/src/main/java");
    write(root, "demo/App.java", """
        package demo;
        public class App {
          public static <String> void main(String[] args) {}
        }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 17);
    assertTrue(entrypoints(facts, "demo.App#main").isEmpty(),
        "the type parameter String is the parameter's type (erases to"
            + " Object[]); facts: " + facts.frameworkFacts());
  }

  /**
   * J24 (appendix D, shadow-space cell 4): a member type of a
   * single-level cross-file superclass is inherited and in scope —
   * {@code other.Base.String} shadows at {@code App.main}.
   */
  @Test
  void j24CrossFileSuperclassStringShadows() throws IOException {
    Path root = springRoot("jep512-cross-file-shadow/src/main/java");
    write(root, "other/Base.java", """
        package other;
        public class Base {
          public class String {}
        }
        """);
    write(root, "demo/App.java", """
        package demo;
        import other.Base;
        public class App extends Base {
          public static void main(String[] args) {}
        }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 17);
    assertTrue(entrypoints(facts, "demo.App#main").isEmpty(),
        "Base.String is inherited by App and shadows java.lang.String;"
            + " facts: " + facts.frameworkFacts());
  }

  /**
   * J25 (appendix D, shadow-space cell 5): a SINGLE-STATIC-IMPORT naming
   * {@code String} as the last segment imports a type that shadows
   * java.lang.String (javac-probed); the ON-DEMAND static spelling never
   * shadows (ambiguity error or classic) — the complement emits.
   */
  @Test
  void j25SingleStaticImportShadowsOnDemandDoesNot() throws IOException {
    Path root = springRoot("jep512-static-import/src/main/java");
    write(root, "other/Holder.java", """
        package other;
        public class Holder {
          public static class String {}
        }
        """);
    write(root, "demo/App.java", """
        package demo;
        import static other.Holder.String;
        public class App {
          public static void main(String[] args) {}
        }
        """);
    write(root, "demo/Math.java", """
        package demo;
        import static java.lang.Math.*;
        public class Math2 {
          public static void main(String[] args) {}
        }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 17);
    assertTrue(entrypoints(facts, "demo.App#main").isEmpty(),
        "the single-static-imported Holder.String shadows java.lang.String;"
            + " facts: " + facts.frameworkFacts());
    assertEquals(1, entrypoints(facts, "demo.Math2#main").size(),
        "the on-demand static spelling never shadows; facts: "
            + facts.frameworkFacts());
  }

  /**
   * J26 (appendix D, shadow-space cell 1 pin): a CU-top-level
   * {@code class String {}} is in scope throughout the unit (JLS 6.4.1)
   * and shadows at {@code App.main}.
   */
  @Test
  void j26CuTopLevelStringShadows() throws IOException {
    Path root = springRoot("jep512-cu-toplevel/src/main/java");
    write(root, "demo/App.java", """
        package demo;
        class String {}
        class App {
          public static void main(String[] args) {}
        }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 17);
    assertTrue(entrypoints(facts, "demo.App#main").isEmpty(),
        "the same-CU top-level String shadows java.lang.String; facts: "
            + facts.frameworkFacts());
  }

  /**
   * J27 (appendix D, shadow-space cell 6 pin — the mutant): a member of
   * a SIBLING NESTED type ({@code App.Inner.String}) is not in scope at
   * {@code App.main} — the classic fact must emit (kills the
   * descendant-prefix misimplementation of the scope predicate).
   */
  @Test
  void j27SiblingNestedStringWithinDeclaringTypeDoesNotShadow() throws IOException {
    Path root = springRoot("jep512-inner-sibling/src/main/java");
    write(root, "demo/App.java", """
        package demo;
        public class App {
          class Inner { class String {} }
          public static void main(String[] args) {}
        }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 17);
    assertEquals(1, entrypoints(facts, "demo.App#main").size(),
        "App.Inner.String is not in scope at App.main; facts: "
            + facts.frameworkFacts());
  }

  /**
   * J28 (issue #186, the residual): a same-package top-level type named
   * {@code String} in ANOTHER compilation unit, with no single-type
   * import, shadows {@code java.lang.String} at a classic main's
   * parameter site (JLS 6.4.1: same-package beats the implicit
   * java.lang on-demand import) — the main is NOT launchable
   * (javac-probed: "Main method not found"). The fixture also carries
   * {@code other/String.java} behind {@code import other.*;} — a LEGAL
   * shape (JLS 6.5: the same-package type beats on-demand imports;
   * javac-probed, it compiles) — so the cell pins that the same-package
   * arm, not the compiler, is what declines. The all-mechanism absence
   * needs no j20-style runtime guard: the classic decline is lexical,
   * and the launch arm cannot emit for a {@code demo.String[]}
   * parameter under any runtime (descriptor truth).
   */
  @Test
  void j28SamePackageStringShadows() throws IOException {
    Path root = springRoot("jep512-same-package-shadow/src/main/java");
    write(root, "demo/String.java", """
        package demo;
        public class String { }
        """);
    write(root, "other/String.java", """
        package other;
        public class String { }
        """);
    write(root, "demo/App.java", """
        package demo;
        import other.*;
        public class App {
          public static void main(String[] args) {}
        }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 25);
    assertTrue(entrypoints(facts, "demo.App#main").isEmpty(),
        "the same-package demo.String shadows java.lang.String and beats"
            + " the other.* on-demand import; facts: " + facts.frameworkFacts());
  }

  /**
   * J28b (issue #186, import-precedence interaction): an explicit
   * canonical {@code import java.lang.String;} beats the same-package
   * type (JLS 6.4.1 — javac-probed: the main launches, exit 0), so the
   * classic fact must EMIT. The mirror image of j21 (where the stronger
   * same-CU shadow beats the import): pins that the same-package arm
   * sits AFTER the import branch, never before it.
   */
  @Test
  void j28bCanonicalImportBeatsSamePackageString() throws IOException {
    Path root = springRoot("jep512-same-package-import/src/main/java");
    write(root, "demo/String.java", """
        package demo;
        public class String { }
        """);
    write(root, "demo/App.java", """
        package demo;
        import java.lang.String;
        public class App {
          public static void main(String[] args) {}
        }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 17);
    assertEquals(1, entrypoints(facts, "demo.App#main").size(),
        "the single-type import java.lang.String beats the same-package"
            + " demo.String; facts: " + facts.frameworkFacts());
  }

  /**
   * J28c (issue #186, nesting + name complements): a String NESTED in a
   * same-package type is not in scope at a sibling CU's main (JLS 6.5 —
   * only top-level types of the package's CUs are; javac-probed: the
   * main launches), and a same-package type named something else is
   * irrelevant — the classic fact must EMIT. Kills the file-wide "any
   * String in any same-package file" mutant.
   */
  @Test
  void j28cNestedSamePackageStringDoesNotShadow() throws IOException {
    Path root = springRoot("jep512-same-package-nested/src/main/java");
    write(root, "demo/Holder.java", """
        package demo;
        public class Holder {
          class String { }
        }
        """);
    write(root, "demo/Other.java", """
        package demo;
        public class Other { }
        """);
    write(root, "demo/App.java", """
        package demo;
        public class App {
          public static void main(String[] args) {}
        }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 17);
    assertEquals(1, entrypoints(facts, "demo.App#main").size(),
        "Holder.String is not in scope at App.main and Other is"
            + " irrelevant; facts: " + facts.frameworkFacts());
  }

  /**
   * J28e (issue #186, review r1 findings 1+4): a SECONDARY top-level
   * {@code enum String} in a same-package file whose first type is
   * Holder shadows exactly like a file-primary one (JLS 6.5 — every
   * top-level type of the package's CUs is in scope; javac-probed: the
   * main is not launchable). Kills the simpleTypeName-pattern-copy
   * mutant (the resolveContractType arm's first-type filter is
   * insufficient here) and pins the enum declaration kind.
   */
  @Test
  void j28eSecondaryTopLevelEnumStringShadows() throws IOException {
    Path root = springRoot("jep512-same-package-secondary/src/main/java");
    write(root, "demo/Holder.java", """
        package demo;
        public class Holder { }
        enum String { A }
        """);
    write(root, "demo/App.java", """
        package demo;
        public class App {
          public static void main(String[] args) {}
        }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 17);
    assertTrue(entrypoints(facts, "demo.App#main").isEmpty(),
        "the secondary top-level enum String is a same-package"
            + " demo.String; facts: " + facts.frameworkFacts());
  }

  /**
   * J28f (issue #186, review r1 finding 2): a compact receiver and a
   * no-package {@code String.java} both live in the UNNAMED package —
   * blank==blank packageName equality — and the same-package rule
   * applies there exactly as in the packaged case (javac-probed under
   * 25: the compact file's main is refused). Runs at release 25 like
   * its compact siblings (j20/j21): compact-file scanning is
   * release-25-gated in the scanner.
   */
  @Test
  void j28fUnnamedPackageStringShadowsCompactMain() throws IOException {
    Path root = springRoot("jep512-unnamed-package-shadow/src/main/java");
    write(root, "String.java", """
        class String { }
        """);
    write(root, "App.java", """
        public static void main(String[] args) {}
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 25);
    assertTrue(entrypoints(facts, "App#main").isEmpty(),
        "the unnamed-package String shadows java.lang.String for the"
            + " compact receiver; facts: " + facts.frameworkFacts());
  }

  /**
   * J28g (CodeRabbit PR #189 round 1): a compact source file's textual
   * types are MEMBERS of its implicitly declared class, not top-level
   * types of the package — a compact {@code Holder.java} with a member
   * {@code class String {}} must not shadow a sibling CU's classic
   * main (javac-probed: App launches, exit 0). The mirror shape is in
   * the same fixture: a compact {@code String.java} whose IMPLICIT
   * class is named String does not shadow either (javac-probed: App
   * still launches) — so compact units are skipped entirely by the
   * same-package arm, and the classic fact must EMIT.
   */
  @Test
  void j28gCompactUnitTypesDoNotShadowSiblingMain() throws IOException {
    Path root = springRoot("jep512-compact-unit-shadow/src/main/java");
    write(root, "Holder.java", """
        class String {}
        void main() {}
        """);
    write(root, "String.java", """
        void main() {}
        """);
    write(root, "App.java", """
        public class App {
          public static void main(String[] args) {}
        }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 25);
    assertEquals(1, facts.frameworkFacts().stream()
            .filter(item -> item.relationshipType().equals("framework_entrypoint"))
            .filter(item -> item.callee().equals("App#main"))
            .filter(item -> item.modelRule().equals("jvm-main-entrypoint"))
            .count(),
        "a compact unit's member String and implicit-class String are"
            + " not top-level package types — the CLASSIC fact must emit,"
            + " not a launch-protocol mis-attribution; facts: "
            + facts.frameworkFacts());
  }

  /**
   * J29 (issue #191, ic3 residual): a member type of an implicit class
   * owns its classic-arm facts under the implicit-class-qualified binary
   * name — {@code Nested$Helper}, never the flat {@code Helper} spelling
   * that names a type which does not exist at that spelling. The index
   * already pins the binary name (Java25ResolverAccuracyTest ic3); this
   * cell pins the CLASSIC-ARM extraction side.
   */
  @Test
  void j29CompactMemberTypeClassicMainUsesImplicitQualifiedOwner() throws IOException {
    Path root = springRoot("jep512-member-owner/src/main/java");
    write(root, "Nested.java", """
        class Helper {
          public static void main(String[] args) { }
        }
        void main() { }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 25);
    assertEquals(1, entrypoints(facts, "Nested$Helper#main").stream()
            .filter(item -> item.modelRule().equals("jvm-main-entrypoint"))
            .count(),
        "the compact file's member-type classic main emits under the"
            + " implicit-class-qualified binary name; facts: "
            + facts.frameworkFacts());
    assertTrue(entrypoints(facts, "Helper#main").isEmpty(),
        "the flat member spelling must not name a fact owner; facts: "
            + facts.frameworkFacts());
  }

  /**
   * J29b: nested-in-nested — a member type declared inside a member type
   * of an implicit class chains BOTH qualifiers
   * ({@code Nested$Helper$Inner}), the same fold a normal file applies
   * to {@code Outer$Helper$Inner}.
   */
  @Test
  void j29bNestedInNestedMemberChainsBothQualifiers() throws IOException {
    Path root = springRoot("jep512-member-owner-nested/src/main/java");
    write(root, "Nested.java", """
        class Helper {
          static class Inner {
            public static void main(String[] args) { }
          }
        }
        void main() { }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 25);
    assertEquals(1, entrypoints(facts, "Nested$Helper$Inner#main").size(),
        "nested-in-nested chains the implicit and member qualifiers; facts: "
            + facts.frameworkFacts());
  }

  /**
   * J29c: boundary — a member type named exactly like the implicit
   * class. The shape is javac-LEGAL (it compiles to {@code Nested.class}
   * + {@code Nested$Nested.class}, plan-review probe); the textual fold
   * must neither crash nor collapse the chain: the owner is
   * {@code Nested$Nested}, distinct from the implicit class
   * {@code Nested} itself.
   */
  @Test
  void j29cMemberNamedLikeImplicitClassDoesNotCollapse() throws IOException {
    Path root = springRoot("jep512-member-owner-self-named/src/main/java");
    write(root, "Nested.java", """
        class Nested {
          public static void main(String[] args) { }
        }
        void main() { }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 25);
    assertEquals(1, entrypoints(facts, "Nested$Nested#main").size(),
        "the self-named member keeps its own qualified owner; facts: "
            + facts.frameworkFacts());
    assertTrue(entrypoints(facts, "Nested#main").stream()
            .noneMatch(item -> item.modelRule().equals("jvm-main-entrypoint")),
        "the member's main must not be attributed to the implicit class"
            + " itself; facts: " + facts.frameworkFacts());
  }

  /**
   * J29d: the collision cell — a real top-level {@code Helper} in a
   * sibling file. Pre-fix, both classic mains rendered the flat
   * {@code Helper#main}, making the compact member's fact
   * indistinguishable from (and falsely matchable with) the real
   * top-level type's fact — the wrong-owner attribution the issue names.
   */
  @Test
  void j29dMemberOwnerDoesNotCollideWithRealTopLevelType() throws IOException {
    Path root = springRoot("jep512-member-owner-collision/src/main/java");
    write(root, "Nested.java", """
        class Helper {
          public static void main(String[] args) { }
        }
        void main() { }
        """);
    write(root, "Helper.java", """
        public class Helper {
          public static void main(String[] args) { }
        }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 25);
    assertEquals(1, entrypoints(facts, "Nested$Helper#main").size(),
        "the compact member's fact keeps its qualified owner; facts: "
            + facts.frameworkFacts());
    assertEquals(1, entrypoints(facts, "Helper#main").size(),
        "the real top-level Helper's fact is untouched; facts: "
            + facts.frameworkFacts());
  }

  /**
   * J29e: annotated members — the declarationStart/annotation-block
   * normalization must survive the implicit-class chain
   * ({@code Nested$Helper} for an annotated member main).
   */
  @Test
  void j29eAnnotatedMemberMainKeepsQualifiedOwner() throws IOException {
    Path root = springRoot("jep512-member-owner-annotated/src/main/java");
    write(root, "Nested.java", """
        class Helper {
          @Deprecated
          public static void main(String[] args) { }
        }
        void main() { }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 25);
    assertEquals(1, entrypoints(facts, "Nested$Helper#main").size(),
        "an annotated member main keeps its qualified owner; facts: "
            + facts.frameworkFacts());
  }

  /**
   * J29f: a LOCAL class directly inside a method of the implicit class
   * has no textual enclosing type — it renders with the javac local
   * binary discipline {@code Nested$1L} (the index's
   * {@code Elements.getBinaryName} spelling), not the flat {@code L}.
   */
  @Test
  void j29fLocalClassInImplicitMainUsesLocalBinaryDiscipline() throws IOException {
    Path root = springRoot("jep512-member-owner-local/src/main/java");
    write(root, "Nested.java", """
        void main() {
          class L {
            public static void main(String[] args) { }
          }
        }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 25);
    assertEquals(1, entrypoints(facts, "Nested$1L#main").size(),
        "a local class in an implicit-class method renders with the"
            + " $-ordinal binary discipline; facts: " + facts.frameworkFacts());
    assertTrue(entrypoints(facts, "L#main").isEmpty(),
        "the flat local spelling must not name a fact owner; facts: "
            + facts.frameworkFacts());
  }

  /**
   * J29f2: the per-name local counter — two same-named local classes
   * in two methods of the implicit class render {@code Nested$1L} and
   * {@code Nested$2L} (javac's binary discipline, probe-verified by
   * the plan review).
   */
  @Test
  void j29f2TwoSameNamedLocalsInImplicitMethodsCountPerName() throws IOException {
    Path root = springRoot("jep512-member-owner-local-two/src/main/java");
    write(root, "Nested.java", """
        void first() {
          class L {
            public static void main(String[] args) { }
          }
        }
        void second() {
          class L {
            public static void main(String[] args) { }
          }
        }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 25);
    assertEquals(1, entrypoints(facts, "Nested$1L#main").size(),
        "the first same-named local renders $1; facts: "
            + facts.frameworkFacts());
    assertEquals(1, entrypoints(facts, "Nested$2L#main").size(),
        "the second same-named local renders $2; facts: "
            + facts.frameworkFacts());
  }

  /**
   * J29f3: a local class inside a MEMBER type's method keeps the
   * enclosing-aware ordinal under the new implicit root:
   * {@code Nested$Helper$1L}.
   */
  @Test
  void j29f3LocalClassInsideMemberMethodChainsOrdinal() throws IOException {
    Path root = springRoot("jep512-member-owner-local-in-member/src/main/java");
    write(root, "Nested.java", """
        class Helper {
          void go() {
            class L {
              public static void main(String[] args) { }
            }
          }
        }
        void main() { }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 25);
    assertEquals(1, entrypoints(facts, "Nested$Helper$1L#main").size(),
        "a local class inside a member type's method chains the member"
            + " qualifier and its own ordinal; facts: "
            + facts.frameworkFacts());
  }

  /**
   * J29g: the choke point covers more than mains — a reflection
   * {@code Class.forName} site inside a member type of an implicit
   * class carries the qualified owner on the fact's caller identity.
   */
  @Test
  void j29gReflectionSiteInsideMemberUsesQualifiedOwner() throws IOException {
    Path root = springRoot("jep512-member-owner-reflection/src/main/java");
    write(root, "Nested.java", """
        class Helper {
          void go() throws ClassNotFoundException {
            Class.forName("Nested");
          }
        }
        void main() { }
        """);

    SemanticCallFacts facts = analyzeWithDynamicFeatures(root, 25);
    assertTrue(facts.providerFacts().stream()
            .anyMatch(item -> item.caller().equals("Nested$Helper#go")
                && item.relationshipType().equals("reflection")
                && item.evidence().get(0).symbols().contains("Class.forName")),
        "the reflection site inside the member type carries the"
            + " qualified owner; facts: " + facts.providerFacts());
    assertTrue(facts.providerFacts().stream()
            .noneMatch(item -> item.caller().startsWith("Helper#")),
        "the flat member spelling must not name a reflection caller; facts: "
            + facts.providerFacts());
  }

  /**
   * J29h: the shadow-scope chain joins the qualified spelling — a real
   * top-level {@code Helper} whose supertype declares a member
   * {@code String} must NOT shadow the COMPACT member Helper's classic
   * main (the flat chain resolved the sibling's inherited String and
   * false-declined the main, manifestation 3 of the weakness
   * disposition).
   */
  @Test
  void j29hSiblingSupertypeStringDoesNotShadowMemberMain() throws IOException {
    Path root = springRoot("jep512-member-owner-shadow/src/main/java");
    write(root, "Base.java", """
        class Base {
          class String { }
        }
        """);
    write(root, "Helper.java", """
        class Helper extends Base { }
        """);
    write(root, "Nested.java", """
        class Helper {
          public static void main(String[] args) { }
        }
        void main() { }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 25);
    assertEquals(1, entrypoints(facts, "Nested$Helper#main").size(),
        "the sibling Helper's inherited String is not in scope at the"
            + " compact member Helper's main — the chain must resolve"
            + " Nested$Helper, not the flat sibling; facts: "
            + facts.frameworkFacts());
  }

  /**
   * J29i (plan review r1 finding 1): a Spring {@code @Bean} producer
   * inside a member type of an implicit class names its TRUE owner
   * {@code Nested$Helper#produce(...)} in the bean-candidate identity —
   * the candidate id derives from {@code file.typeName()}
   * ({@code Nested}), a wrong-owner attribution of the issue's bug
   * class. Surfaced through a sibling component's injection binding
   * (the candidateId is the fact's reachability content; the compact
   * file itself declines the component gate — its class annotation
   * block is empty, the documented visibility gap).
   */
  @Test
  void j29iBeanProducerInsideMemberNamesTrueOwner() throws IOException {
    Path root = springRoot("jep512-member-owner-bean/src/main/java");
    write(root, "Widget.java", """
        public class Widget { }
        """);
    write(root, "Nested.java", """
        import org.springframework.context.annotation.Bean;

        class Helper {
          @Bean
          Widget produce() { return new Widget(); }
        }

        void main() { }
        """);
    write(root, "App.java", """
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;

        @Component
        public class App {
          @Autowired
          Widget widget;
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT,
        root, List.of(new AnalysisContext.FrameworkMetadata(
            "spring-bean-annotations",
            "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED,
            "src/main/java")), 25);
    List<String> producerIds = facts.frameworkFacts().stream()
        .flatMap(item -> item.evidence().stream())
        .map(evidence -> evidence.attributes().get("candidateId"))
        .filter(id -> id != null && id.contains("produce"))
        .toList();
    assertFalse(producerIds.isEmpty(),
        "the injection binding must surface the producer candidate"
            + " (non-vacuity guard); facts: " + facts.frameworkFacts());
    assertTrue(producerIds.stream()
            .allMatch(id -> id.startsWith("Nested$Helper#produce")),
        "the producer inside the member type names its true owner; ids: "
            + producerIds);
  }

  /**
   * J29j (plan review r1 finding 2 delta cell, NORMAL file): a classic
   * main inside a LOCAL class whose supertype declares a member
   * {@code String} — the local class's inherited members ARE in scope
   * (JLS 6.5/8.1), so the main must DECLINE. Pre-fix, the flat fold
   * {@code Outer$L} matched nothing in the declared-name set, the
   * inherited String was never consulted, and the main wrongly
   * EMITTED.
   */
  @Test
  void j29jLocalClassInheritedStringShadowsNormalFile() throws IOException {
    Path root = springRoot("jep512-local-chain-shadow/src/main/java");
    write(root, "Base.java", """
        class Base {
          class String { }
        }
        """);
    write(root, "Outer.java", """
        class Outer {
          void m() {
            class L extends Base {
              public static void main(String[] args) { }
            }
          }
        }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 17);
    assertTrue(facts.frameworkFacts().stream()
            .filter(item -> item.relationshipType().equals("framework_entrypoint"))
            .noneMatch(item -> item.modelRule().equals("jvm-main-entrypoint")),
        "the local class's inherited String shadows java.lang.String at"
            + " the main's parameter — the classic fact must decline;"
            + " facts: " + facts.frameworkFacts());
  }

  /**
   * J29k (manifestation 1, collision surface): the colliding simple
   * name cannot fabricate a WRONG proven target. With a sibling
   * top-level {@code Helper}, {@code Class.forName("Helper")} inside
   * the compact main is UNPROVEN on the clamped default-lane index
   * (the compact member reads as a top-level duplicate —
   * {@code duplicate_target}) and PROVEN on a real-25 index — to the
   * real top-level {@code Helper}, which is CORRECT: Class.forName
   * takes a binary name, and "Helper" is that type's binary name (the
   * compact member is {@code Nested$Helper}). The in-scope lexical
   * resolution fix itself is pinned by j29h (the chain resolves
   * {@code Nested$Helper}) and j29i (the producer identity); the
   * ladders' simple-name lookup being site-scope-unaware is a
   * documented residual (RESOLUTION-191).
   */
  @Test
  void j29kCollidingSimpleNameStaysUnproven() throws IOException {
    Path root = springRoot("jep512-member-owner-resolution/src/main/java");
    write(root, "Nested.java", """
        class Helper { }
        void main() throws ClassNotFoundException {
          Class.forName("Helper");
        }
        """);
    write(root, "Helper.java", """
        public class Helper { }
        """);

    SemanticCallFacts facts = analyzeWithDynamicFeatures(root, 25);
    List<SemanticCallFacts.Fact> reflections = facts.providerFacts().stream()
        .filter(item -> item.relationshipType().equals("reflection")
            && item.evidence().get(0).symbols().contains("Class.forName"))
        .toList();
    assertFalse(reflections.isEmpty(),
        "the reflection site must be visible; facts: " + facts.providerFacts());
    if (Runtime.version().feature() >= 25) {
      // CodeRabbit PR #198: on a real-25 index the colliding literal
      // RESOLVES — correctly. Class.forName takes a binary name, and
      // the binary name "Helper" is the real top-level Helper (the
      // compact member is Nested$Helper); the proven target is
      // DEFINITE with the correct spelling.
      assertTrue(reflections.stream()
              .anyMatch(item -> item.certainty() == SemanticCallFacts.Certainty.DEFINITE
                  && item.callee().equals("Helper")),
          "the binary-name literal resolves to the real top-level"
              + " Helper under a real-25 index; facts: " + reflections);
      return;
    }
    assertTrue(reflections.stream()
            .noneMatch(item -> item.certainty() == SemanticCallFacts.Certainty.DEFINITE),
        "a colliding simple name must not fabricate a proven target; facts: "
            + reflections);
  }

  /**
   * J29l (implementation review r1 finding 3a): the positive control
   * for NORMAL-file local-class classic mains — the ordinal join that
   * j29j exercises as a decline must not suppress the emission when
   * NO shadow exists: {@code Outer$1L#main} still emits.
   */
  @Test
  void j29lNormalFileLocalClassClassicMainStillEmits() throws IOException {
    Path root = springRoot("jep512-local-chain-positive/src/main/java");
    write(root, "Outer.java", """
        class Outer {
          void m() {
            class L {
              public static void main(String[] args) { }
            }
          }
        }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 17);
    assertEquals(1, entrypoints(facts, "Outer$1L#main").size(),
        "a normal-file local-class classic main emits under its ordinal"
            + " binary name; facts: " + facts.frameworkFacts());
  }

  /**
   * J29m (implementation review r1 finding 3c): the lambda × local
   * pairwise cell — a local class inside a LAMBDA body of an
   * implicit-class method renders with the same null-enclosing local
   * discipline ({@code Nested$1L}, probe-verified javac binary).
   */
  @Test
  void j29mLocalClassInsideLambdaBodyUsesLocalDiscipline() throws IOException {
    Path root = springRoot("jep512-member-owner-local-lambda/src/main/java");
    write(root, "Nested.java", """
        void main() {
          Runnable r = () -> {
            class L {
              public static void main(String[] args) { }
            }
          };
        }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 25);
    assertEquals(1, entrypoints(facts, "Nested$1L#main").size(),
        "a local class inside a lambda body renders with the local"
            + " binary discipline; facts: " + facts.frameworkFacts());
    assertTrue(entrypoints(facts, "L#main").isEmpty(),
        "the flat local spelling must not name a fact owner; facts: "
            + facts.frameworkFacts());
  }

  /**
   * J29n (implementation review r2 finding 1): a method inside a
   * member type of an implicit class in a GENERATED source root names
   * its TRUE owner on the Quarkus generated-source fact — the seam is
   * gated only on {@code file.generated()} (no component or class
   * block gate), so the flat {@code Gen#go} spelling was a LIVE
   * wrong-owner DEFINITE fact ({@code Gen} has no {@code go}).
   */
  @Test
  void j29nGeneratedCompactMemberMethodNamesTrueOwner() throws IOException {
    Path root = springRoot("jep512-member-owner-generated/src/main/java");
    write(root, "App.java", """
        public class App { }
        """);
    Path generatedRoot = root.getParent().resolve("generated-src/main/java");
    write(generatedRoot, "Gen.java", """
        class Helper {
          void go() { }
        }
        void main() { }
        """);

    AnalysisContext context = AnalysisContext.builder()
        .id("quarkus-production")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("java21-quarkus")
        .javaRelease(25)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve("classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", root, AnalysisContext.Scope.PRODUCTION, true)
        .generatedSourceRoot("generated-src/main/java", generatedRoot,
            AnalysisContext.Scope.PRODUCTION, true, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-generated-source-root", "generated_source_root",
            AnalysisContext.MetadataStatus.OBSERVED, "generated-src/main/java"))
        .build();
    SemanticCallFacts facts =
        new JavaAnalysisAdapter().analyze(context, AnalysisGraph.empty());
    assertTrue(facts.frameworkFacts().stream()
            .filter(item -> item.relationshipType().equals("generated_implementation"))
            .anyMatch(item -> item.callee().equals("Gen$Helper#go")),
        "the generated member method names its true owner; facts: "
            + facts.frameworkFacts());
    assertTrue(facts.frameworkFacts().stream()
            .filter(item -> item.relationshipType().equals("generated_implementation"))
            .noneMatch(item -> item.callee().equals("Gen#go")),
        "the implicit class must not own the member's generated method"
            + " (Gen has no go — a wrong-owner DEFINITE); facts: "
            + facts.frameworkFacts());
  }

  /**
   * J29o (CodeRabbit PR #198 round 2, PLAN-191 §8.1): the scaling
   * regression check for the per-file local-ordinal table — a
   * large-N CORRECTNESS cell with a hang guard, not a wall-clock
   * discriminator. Three wall-clock oracle designs were tried and
   * empirically rejected (receipts in PLAN-191 §8.1): absolute
   * (N=2000/@Timeout(180): 3.5 s post-fix standalone, 262 s under
   * the lane at machine load ~120), lane-conditioned, and an in-run
   * ratio (N=300 vs N=1200) — all defeated by 15× minute-scale load
   * variance on the dev workstation (the SAME N=2400 run measured
   * 58.5 s and then 4.1 s minutes apart). The complexity fix itself
   * is the per-file table; this cell pins that all 2000 ordinal
   * spellings come out correct at a size where the per-request
   * implementation took minutes, with the timeout as a hang guard
   * only (worst observed lane elapsed: 262 s, comfortably inside).
   */
  @Test
  @Timeout(600)
  void j29oManySameNamedLocalsScaleLinearly() throws IOException {
    Path root = springRoot("jep512-member-owner-scaling/src/main/java");
    StringBuilder source = new StringBuilder();
    for (int index = 1; index <= 2000; index++) {
      source.append("void m").append(index).append("() {\n")
          .append("  class L {\n")
          .append("    public static void main(String[] args) { }\n")
          .append("  }\n")
          .append("}\n");
    }
    write(root, "Nested.java", source.toString());

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, List.of(), 25);
    Set<String> callees = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("framework_entrypoint"))
        .filter(item -> item.modelRule().equals("jvm-main-entrypoint"))
        .map(SemanticCallFacts.Fact::callee)
        .collect(Collectors.toSet());
    Set<String> expected = IntStream.rangeClosed(1, 2000)
        .mapToObj(index -> "Nested$" + index + "L#main")
        .collect(Collectors.toSet());
    assertEquals(expected.size(), callees.size(),
        "every local's classic main emits under its ordinal binary name");
    assertTrue(callees.containsAll(expected),
        "all 2000 ordinal spellings Nested$1L..Nested$2000L are present"
            + " and distinct");
    assertFalse(callees.contains("L#main"),
        "the flat local spelling must not name a fact owner");
  }

  // ------------------------------------------------------------------
  // Helpers
  // ------------------------------------------------------------------


  // === CodeRabbit PR-151 review cells (round 7) ===

  private static final List<AnalysisContext.FrameworkMetadata> BOTH_QUARKUS_LISTENER_METADATA = List.of(
      metadata("quarkus-cdi-observer-annotations"),
      metadata("quarkus-consume-event-annotations"));

  /** E38: unscoped class, @ConsumeEvent + @Observes ⇒ auto-add-scope is bean evidence for BOTH roots. */
  @Test
  void e38ConsumeEventAutoAddScopePromotesObserverToo() throws IOException {
    Path root = quarkusRoot("quarkus-vertx/src/main/java");
    write(root, "demo/DualUnscoped.java", """
        package demo;
        import jakarta.enterprise.event.Observes;
        import io.quarkus.vertx.ConsumeEvent;
        public class DualUnscoped {
          @ConsumeEvent("orders")
          public void onConsume(String message) { }
          public void onObserve(@Observes String event) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, BOTH_QUARKUS_LISTENER_METADATA);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(facts, "demo.DualUnscoped#onConsume").certainty());
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(facts, "demo.DualUnscoped#onObserve").certainty(),
        "auto-add-scope promotes the whole class: the observer is a real root");
  }

  /** E38b: abstract class, same dual shape ⇒ zero facts (Arc rejects abstract; the auto-add evidence is shape-gated). */
  @Test
  void e38bAutoAddScopeEvidenceShapeGatedAbstractDeclines() throws IOException {
    Path root = quarkusRoot("quarkus-vertx/src/main/java");
    write(root, "demo/DualAbstract.java", """
        package demo;
        import jakarta.enterprise.event.Observes;
        import io.quarkus.vertx.ConsumeEvent;
        public abstract class DualAbstract {
          @ConsumeEvent("orders")
          public void onConsume(String message) { }
          public void onObserve(@Observes String event) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, BOTH_QUARKUS_LISTENER_METADATA);
    assertTrue(facts.frameworkFacts().stream()
        .filter(f -> f.relationshipType().equals("framework_entrypoint"))
        .filter(f -> f.callee().contains("DualAbstract"))
        .toList().isEmpty(),
        "the transformer adds the scope unconditionally but Arc rejects abstract classes; facts: "
            + facts.frameworkFacts());
  }

  /** E38c: enum / local / non-static-inner dual shapes ⇒ zero facts (shape gate holds on all Arc-rejected shapes). */
  @Test
  void e38cAutoAddScopeEvidenceShapeGatedOtherShapesDecline() throws IOException {
    Path root = quarkusRoot("quarkus-vertx/src/main/java");
    write(root, "demo/DualEnum.java", """
        package demo;
        import jakarta.enterprise.event.Observes;
        import io.quarkus.vertx.ConsumeEvent;
        public enum DualEnum {
          SINGLETON;
          @ConsumeEvent("orders")
          public void onConsume(String message) { }
          public void onObserve(@Observes String event) { }
        }
        """);
    write(root, "demo/DualInner.java", """
        package demo;
        import jakarta.enterprise.event.Observes;
        import io.quarkus.vertx.ConsumeEvent;
        public class DualInner {
          public class Inner {
            @ConsumeEvent("orders")
            public void onConsume(String message) { }
            public void onObserve(@Observes String event) { }
          }
        }
        """);
    write(root, "demo/DualLocal.java", """
        package demo;
        import jakarta.enterprise.event.Observes;
        import io.quarkus.vertx.ConsumeEvent;
        public class DualLocal {
          public void run() {
            class Local {
              @ConsumeEvent("orders")
              public void onConsume(String message) { }
              public void onObserve(@Observes String event) { }
            }
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, BOTH_QUARKUS_LISTENER_METADATA);
    assertTrue(facts.frameworkFacts().stream()
        .filter(f -> f.relationshipType().equals("framework_entrypoint"))
        .filter(f -> f.callee().contains("DualEnum") || f.callee().contains("Inner")
            || f.callee().contains("Local"))
        .toList().isEmpty(),
        "enum/inner/local shapes are Arc-rejected; facts: " + facts.frameworkFacts());
  }

  /** E38d: interface-nested class, dual shape ⇒ two facts (JLS 9.5 implicit static). */
  @Test
  void e38dAutoAddScopeEvidenceInterfaceNestedEmits() throws IOException {
    Path root = quarkusRoot("quarkus-vertx/src/main/java");
    write(root, "demo/DualHolder.java", """
        package demo;
        import jakarta.enterprise.event.Observes;
        import io.quarkus.vertx.ConsumeEvent;
        public interface DualHolder {
          class Inner {
            @ConsumeEvent("orders")
            public void onConsume(String message) { }
            public void onObserve(@Observes String event) { }
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, BOTH_QUARKUS_LISTENER_METADATA);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(facts, "demo.DualHolder$Inner#onConsume").certainty());
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(facts, "demo.DualHolder$Inner#onObserve").certainty());
  }

  /**
   * E38e: metadata-family interaction — bean-ness is a build fact, caller metadata is not:
   * with only observer metadata the Observes root is POSSIBLE and the ConsumeEvent fact
   * UNRESOLVED; the mirror holds with only consume-event metadata.
   */
  @Test
  void e38eAutoAddScopeEvidenceIsIndependentOfCallerMetadata() throws IOException {
    Path root = quarkusRoot("quarkus-vertx/src/main/java");
    write(root, "demo/DualUnscoped.java", """
        package demo;
        import jakarta.enterprise.event.Observes;
        import io.quarkus.vertx.ConsumeEvent;
        public class DualUnscoped {
          @ConsumeEvent("orders")
          public void onConsume(String message) { }
          public void onObserve(@Observes String event) { }
        }
        """);

    SemanticCallFacts observerOnly = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-observer-annotations")));
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(observerOnly, "demo.DualUnscoped#onObserve").certainty(),
        "bean-ness from auto-add-scope does not depend on the observer family being declared");
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED,
        entrypoint(observerOnly, "demo.DualUnscoped#onConsume").certainty(),
        "the consume-event family is not observed");

    SemanticCallFacts consumeOnly = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-consume-event-annotations")));
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(consumeOnly, "demo.DualUnscoped#onConsume").certainty());
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED,
        entrypoint(consumeOnly, "demo.DualUnscoped#onObserve").certainty());
  }

  /** E39: SqsListener via the 2.3/2.4-era FQN (io.awspring.cloud.messaging) ⇒ POSSIBLE. */
  @Test
  void e39SqsListenerMiddleEraFqnEmits() throws IOException {
    Path root = springRoot("spring-aws/src/main/java");
    write(root, "demo/SqsHandler.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import io.awspring.cloud.messaging.listener.annotation.SqsListener;
        @Component
        public class SqsHandler {
          @SqsListener("orders")
          public void onSqs(String message) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, SPRING_LISTENER);
    SemanticCallFacts.Fact fact = entrypoint(facts, "demo.SqsHandler#onSqs");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, fact.certainty());
    assertEquals("SqsListener", fact.evidence().get(0).attributes().get("mechanism"));
  }

  /** E40: Notification*Mapping family via the 2.3/2.4-era FQNs on a @Controller ⇒ POSSIBLE. */
  @Test
  void e40NotificationMappingMiddleEraFqnsEmits() throws IOException {
    Path root = springRoot("spring-aws/src/main/java");
    write(root, "demo/SnsController.java", """
        package demo;
        import org.springframework.stereotype.Controller;
        import io.awspring.cloud.messaging.endpoint.annotation.NotificationMessageMapping;
        import io.awspring.cloud.messaging.endpoint.annotation.NotificationSubscriptionMapping;
        import io.awspring.cloud.messaging.endpoint.annotation.NotificationUnsubscribeConfirmationMapping;
        @Controller
        public class SnsController {
          @NotificationMessageMapping
          public void onMessage(String message) { }
          @NotificationSubscriptionMapping
          public void onSubscribe() { }
          @NotificationUnsubscribeConfirmationMapping
          public void onUnsubscribe() { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, SPRING_LISTENER);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(facts, "demo.SnsController#onMessage").certainty());
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(facts, "demo.SnsController#onSubscribe").certainty());
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(facts, "demo.SnsController#onUnsubscribe").certainty());
  }

  // === CodeRabbit PR-151 review cells (round 6) ===

  /** E31: @ConsumeEvent on a class nested in an interface ⇒ POSSIBLE (JLS 9.5 implicit static). */
  @Test
  void e31ConsumeEventInInterfaceNestedClassEmits() throws IOException {
    Path root = quarkusRoot("quarkus-vertx/src/main/java");
    write(root, "demo/Holder.java", """
        package demo;
        import io.quarkus.vertx.ConsumeEvent;
        public interface Holder {
          class Consumer {
            @ConsumeEvent("orders")
            public void onEvent(String message) { }
          }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-consume-event-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertTrue(entrypoints(facts, "demo.Holder$Consumer#onEvent").size() == 1,
        "member classes of interfaces are implicitly static (JLS 9.5); facts: "
            + facts.frameworkFacts());
  }

  /** E32: @ConsumeEvent on an abstract class ⇒ no fact (Arc excludes abstract classes). */
  @Test
  void e32ConsumeEventOnAbstractClassDeclined() throws IOException {
    Path root = quarkusRoot("quarkus-vertx/src/main/java");
    write(root, "demo/AbstractConsumer.java", """
        package demo;
        import io.quarkus.vertx.ConsumeEvent;
        public abstract class AbstractConsumer {
          @ConsumeEvent("orders")
          public void onEvent(String message) { }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-consume-event-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertTrue(facts.frameworkFacts().stream()
        .filter(f -> f.relationshipType().equals("framework_entrypoint"))
        .filter(f -> f.callee().contains("AbstractConsumer"))
        .toList().isEmpty(),
        "Arc excludes abstract classes from bean discovery; facts: "
            + facts.frameworkFacts());
  }

  /** E33: instance @Scheduled in an interface-nested class ⇒ POSSIBLE (implicit static, auto-add-scope). */
  @Test
  void e33QuarkusScheduledInInterfaceNestedClassEmits() throws IOException {
    Path root = quarkusRoot("quarkus-scheduler/src/main/java");
    write(root, "demo/HolderScheduled.java", """
        package demo;
        import io.quarkus.scheduler.Scheduled;
        public interface HolderScheduled {
          class Inner {
            @Scheduled(every = "5s")
            public void tick() { }
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_SCHEDULER);
    assertTrue(entrypoints(facts, "demo.HolderScheduled$Inner#tick").size() == 1,
        "interface-nested classes are auto-add-scope eligible; facts: "
            + facts.frameworkFacts());
  }

  /** E34: static @Scheduled on an abstract class ⇒ POSSIBLE (raw-index arm, no type filter). */
  @Test
  void e34QuarkusScheduledStaticOnAbstractClassEmits() throws IOException {
    Path root = quarkusRoot("quarkus-scheduler/src/main/java");
    write(root, "demo/AbstractScheduled.java", """
        package demo;
        import io.quarkus.scheduler.Scheduled;
        public abstract class AbstractScheduled {
          @Scheduled(every = "5s")
          public static void tick() { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_SCHEDULER);
    assertTrue(entrypoints(facts, "demo.AbstractScheduled#tick").size() == 1,
        "static methods are raw-index collected regardless of declaring type; facts: "
            + facts.frameworkFacts());
  }

  /** E35: @ConsumeEvent on a top-level enum ⇒ no fact (Arc excludes enums from bean candidates). */
  @Test
  void e35ConsumeEventOnEnumDeclined() throws IOException {
    Path root = quarkusRoot("quarkus-vertx/src/main/java");
    write(root, "demo/EnumConsumer.java", """
        package demo;
        import io.quarkus.vertx.ConsumeEvent;
        public enum EnumConsumer {
          SINGLETON;
          @ConsumeEvent("orders")
          public void onEvent(String message) { }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-consume-event-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertTrue(facts.frameworkFacts().stream()
        .filter(f -> f.relationshipType().equals("framework_entrypoint"))
        .filter(f -> f.callee().contains("EnumConsumer"))
        .toList().isEmpty(),
        "Arc excludes enums from bean candidates; facts: " + facts.frameworkFacts());
  }

  /** E36: abstract METHOD in a concrete @ConsumeEvent class does not trip the abstract filter. */
  @Test
  void e36ConsumeEventOnConcreteClassWithAbstractMethodEmits() throws IOException {
    Path root = quarkusRoot("quarkus-vertx/src/main/java");
    write(root, "demo/ConcreteWithAbstractMethod.java", """
        package demo;
        import io.quarkus.vertx.ConsumeEvent;
        public class ConcreteWithAbstractMethod {
          @ConsumeEvent("orders")
          public void onEvent(String message) { }
          public abstract void otherHook();
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-consume-event-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertTrue(entrypoints(facts, "demo.ConcreteWithAbstractMethod#onEvent").size() == 1,
        "the abstract filter reads the type declaration prefix, not the body; facts: "
            + facts.frameworkFacts());
  }

  /**
   * E37: static @Scheduled in an inner member class and in a local class ⇒ POSSIBLE
   * (JEP 395 allows static members there; the raw-index arm has no nesting filter).
   */
  @Test
  void e37QuarkusScheduledStaticInInnerAndLocalClassesEmits() throws IOException {
    Path root = quarkusRoot("quarkus-scheduler/src/main/java");
    write(root, "demo/StaticInInner.java", """
        package demo;
        import io.quarkus.scheduler.Scheduled;
        public class StaticInInner {
          public class Inner {
            @Scheduled(every = "5s")
            public static void innerTick() { }
          }
          public void run() {
            class Local {
              @Scheduled(every = "10s")
              public static void localTick() { }
            }
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_SCHEDULER);
    assertTrue(entrypoints(facts, "demo.StaticInInner$Inner#innerTick").size() == 1,
        "static members are legal in inner classes since JEP 395; facts: "
            + facts.frameworkFacts());
    assertTrue(facts.frameworkFacts().stream()
        .filter(f -> f.relationshipType().equals("framework_entrypoint"))
        .filter(f -> f.callee().contains("localTick"))
        .toList().size() == 1,
        "static members are legal in local classes since JEP 395; facts: "
            + facts.frameworkFacts());
  }

  // === REVIEW_94 round 5 cells ===

  /**
   * E30: @EventListener on a @Bean-registered interface ⇒ emits (r5 finding 1).
   * Spring's listener post-processors select methods via MethodIntrospector,
   * which traverses interfaces — the annotated interface method on a
   * @Bean-registered bean is a real framework-invoked root.
   */
  @Test
  void e30EventListenerOnBeanRegisteredInterfaceEmits() throws IOException {
    Path root = springRoot("spring-events/src/main/java");
    write(root, "demo/Contract.java", """
        package demo;
        import org.springframework.context.event.EventListener;
        public interface Contract {
          @EventListener
          void onEvent(Object event);
        }
        """);
    write(root, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        @Configuration
        public class Config {
          @Bean
          Contract contract() { return new ContractImpl(); }
        }
        """);
    write(root, "demo/ContractImpl.java", """
        package demo;
        public class ContractImpl implements Contract {
          @Override
          public void onEvent(Object event) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, SPRING_LISTENER);
    assertTrue(entrypoints(facts, "demo.Contract#onEvent").size() == 1,
        "a @Bean-registered interface's annotated methods are real roots; facts: "
            + facts.frameworkFacts());
  }

  // === REVIEW_94 round 4 cells ===

  /** E25: @Observes on a bean-annotated interface ⇒ no fact (r4 finding 1, CDI arm). */
  @Test
  void e25ObservesOnBeanAnnotatedInterfaceDeclined() throws IOException {
    Path root = quarkusRoot("quarkus-cdi/src/main/java");
    write(root, "demo/ObserverContract.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public interface ObserverContract {
          void onEvent(@Observes String event);
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-cdi-observer-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertTrue(facts.frameworkFacts().stream()
        .filter(f -> f.relationshipType().equals("framework_entrypoint"))
        .filter(f -> f.callee().contains("ObserverContract"))
        .toList().isEmpty(),
        "CDI never makes an interface a managed bean; facts: "
            + facts.frameworkFacts());
  }

  /** E26: @EventListener on a @Component interface ⇒ no fact (r4 finding 1, Spring arm). */
  @Test
  void e26EventListenerOnComponentInterfaceDeclined() throws IOException {
    Path root = springRoot("spring-events/src/main/java");
    write(root, "demo/ListenerContract.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.context.event.EventListener;
        @Component
        public interface ListenerContract {
          @EventListener
          void onEvent(Object event);
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, SPRING_LISTENER);
    assertTrue(facts.frameworkFacts().stream()
        .filter(f -> f.relationshipType().equals("framework_entrypoint"))
        .filter(f -> f.callee().contains("ListenerContract"))
        .toList().isEmpty(),
        "Spring stereotypes on interfaces are never registered; facts: "
            + facts.frameworkFacts());
  }

  /** E27: Quarkus @Scheduled in a non-static member class ⇒ no fact (r4 finding 2). */
  @Test
  void e27QuarkusScheduledInInnerMemberClassDeclined() throws IOException {
    Path root = quarkusRoot("quarkus-scheduler/src/main/java");
    write(root, "demo/InnerScheduled.java", """
        package demo;
        import io.quarkus.scheduler.Scheduled;
        public class InnerScheduled {
          public class Inner {
            @Scheduled(every = "5s")
            public void tick() { }
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_SCHEDULER);
    assertTrue(facts.frameworkFacts().stream()
        .filter(f -> f.relationshipType().equals("framework_entrypoint"))
        .filter(f -> f.callee().contains("InnerScheduled"))
        .toList().isEmpty(),
        "Arc rejects non-static member classes; the auto-add arm cannot promote them; "
            + "facts: " + facts.frameworkFacts());
  }

  /** E28: @ConsumeEvent on a SECOND top-level class in one file ⇒ emits (r4 finding 3 pin). */
  @Test
  void e28ConsumeEventOnSecondaryTopLevelClassEmits() throws IOException {
    Path root = quarkusRoot("quarkus-vertx/src/main/java");
    write(root, "demo/Primary.java", """
        package demo;
        import io.quarkus.vertx.ConsumeEvent;
        public class Primary { }
        class Secondary {
          @ConsumeEvent("orders")
          public void onEvent(String message) { }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-consume-event-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertTrue(entrypoints(facts, "demo.Secondary#onEvent").size() == 1,
        "a second top-level class must not be misclassified as nested; facts: "
            + facts.frameworkFacts());
  }

  /**
   * E29 (converted, CodeRabbit r6 fix B): a nested record is implicitly static
   * (JLS 8.10) and Arc accepts it as a member bean class — a real consumer.
   * The original decline was a false decline.
   */
  @Test
  void e29ConsumeEventInNestedRecordEmits() throws IOException {
    Path root = quarkusRoot("quarkus-vertx/src/main/java");
    write(root, "demo/RecordNesting.java", """
        package demo;
        import io.quarkus.vertx.ConsumeEvent;
        public class RecordNesting {
          public record InnerRecord(String id) {
            @ConsumeEvent("orders")
            public void onEvent(String message) { }
          }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-consume-event-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertTrue(entrypoints(facts, "demo.RecordNesting$InnerRecord#onEvent").size() == 1,
        "nested records are implicitly static Arc bean classes; facts: "
            + facts.frameworkFacts());
  }

  // === RED_94: E-cells for issue #94 entrypoint mechanism extensions ===

  /** E1: Spring messaging positives — StreamListener, ServiceActivator. */
  @Test
  void e1StreamListenerAndServiceActivatorOnBeans() throws IOException {
    Path root = springRoot("spring-messaging/src/main/java");
    write(root, "demo/OrderHandler.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.cloud.stream.annotation.StreamListener;
        import org.springframework.integration.annotation.ServiceActivator;
        @Component
        public class OrderHandler {
          @StreamListener("orders")
          public void onStream(String message) { }
          @ServiceActivator(inputChannel = "input")
          public void onChannel(String payload) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, SPRING_LISTENER);
    SemanticCallFacts.Fact stream = entrypoint(facts, "demo.OrderHandler#onStream");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, stream.certainty());
    assertEquals("Spring Cloud Stream input binding", stream.caller());
    assertEquals("StreamListener", stream.evidence().get(0).attributes().get("mechanism"));

    SemanticCallFacts.Fact channel = entrypoint(facts, "demo.OrderHandler#onChannel");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, channel.certainty());
    assertEquals("Spring Integration message channel", channel.caller());
    assertEquals("ServiceActivator", channel.evidence().get(0).attributes().get("mechanism"));
  }

  /** E1b: RabbitHandler + KafkaHandler with canonical class-level listeners. */
  @Test
  void e1bRabbitAndKafkaHandlerWithClassLevelListeners() throws IOException {
    Path root = springRoot("spring-messaging/src/main/java");
    write(root, "demo/MultiMethodListener.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.amqp.rabbit.annotation.RabbitListener;
        import org.springframework.amqp.rabbit.annotation.RabbitHandler;
        import org.springframework.kafka.annotation.KafkaListener;
        import org.springframework.kafka.annotation.KafkaHandler;
        @Component
        @RabbitListener(queues = "orders")
        @KafkaListener(topics = "orders", groupId = "g")
        public class MultiMethodListener {
          @RabbitHandler
          public void onRabbit(String message) { }
          @KafkaHandler
          public void onKafka(String message) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, SPRING_LISTENER);
    SemanticCallFacts.Fact rabbit = entrypoint(facts, "demo.MultiMethodListener#onRabbit");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, rabbit.certainty());
    assertEquals("external RabbitMQ listener", rabbit.caller());
    assertEquals("RabbitHandler", rabbit.evidence().get(0).attributes().get("mechanism"));

    SemanticCallFacts.Fact kafka = entrypoint(facts, "demo.MultiMethodListener#onKafka");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, kafka.certainty());
    assertEquals("external Kafka listener", kafka.caller());
    assertEquals("KafkaHandler", kafka.evidence().get(0).attributes().get("mechanism"));
  }

  /** E1c: RabbitHandler WITHOUT class-level @RabbitListener → no fact. */
  @Test
  void e1cRabbitHandlerWithoutClassLevelListenerDeclined() throws IOException {
    Path root = springRoot("spring-messaging/src/main/java");
    write(root, "demo/NoClassListener.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.amqp.rabbit.annotation.RabbitHandler;
        @Component
        public class NoClassListener {
          @RabbitHandler
          public void onRabbit(String message) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, SPRING_LISTENER);
    assertTrue(entrypoints(facts, "demo.NoClassListener#onRabbit").isEmpty(),
        "RabbitHandler without class-level @RabbitListener must not emit");
  }

  /** E1d: KafkaHandler WITHOUT class-level @KafkaListener → no fact. */
  @Test
  void e1dKafkaHandlerWithoutClassLevelListenerDeclined() throws IOException {
    Path root = springRoot("spring-messaging/src/main/java");
    write(root, "demo/NoClassListener.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.kafka.annotation.KafkaHandler;
        @Component
        public class NoClassListener {
          @KafkaHandler
          public void onKafka(String message) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, SPRING_LISTENER);
    assertTrue(entrypoints(facts, "demo.NoClassListener#onKafka").isEmpty(),
        "KafkaHandler without class-level @KafkaListener must not emit");
  }

  /** E1e: lookalike class-level listener with canonical @RabbitHandler → no fact. */
  @Test
  void e1eLookalikeClassLevelListenerDeclined() throws IOException {
    Path root = springRoot("spring-messaging/src/main/java");
    write(root, "demo/RabbitListener.java", """
        package demo;
        public @interface RabbitListener { String[] queues(); }
        """);
    write(root, "demo/LookalikeClassListener.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.amqp.rabbit.annotation.RabbitHandler;
        @demo.RabbitListener(queues = "orders")
        @Component
        public class LookalikeClassListener {
          @RabbitHandler
          public void onRabbit(String message) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, SPRING_LISTENER);
    assertTrue(entrypoints(facts, "demo.LookalikeClassListener#onRabbit").isEmpty(),
        "lookalike class-level RabbitListener must not satisfy the co-annotation gate");
  }

  /** E2: TransactionalEventListener on a bean → POSSIBLE, exactly one fact. */
  @Test
  void e2TransactionalEventListenerOnBean() throws IOException {
    Path root = springRoot("spring-events/src/main/java");
    write(root, "demo/TransactionalHandler.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.transaction.event.TransactionalEventListener;
        @Component
        public class TransactionalHandler {
          @TransactionalEventListener
          public void onTransaction(Object event) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, SPRING_LISTENER);
    SemanticCallFacts.Fact fact = entrypoint(facts, "demo.TransactionalHandler#onTransaction");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, fact.certainty());
    assertEquals("Spring transaction event dispatcher", fact.caller());
    assertEquals("TransactionalEventListener", fact.evidence().get(0).attributes().get("mechanism"));
    // exactly ONE fact for this method — no EventListener fabrication
    long count = facts.frameworkFacts().stream()
        .filter(f -> f.relationshipType().equals("framework_entrypoint"))
        .filter(f -> f.callee().contains("onTransaction"))
        .count();
    assertEquals(1, count, "suffix overlap must not produce an EventListener fact");
  }

  /** E3: lookalike TransactionalEventListener → no fact. */
  @Test
  void e3LookalikeTransactionalEventListenerSuppressed() throws IOException {
    Path root = springRoot("spring-events/src/main/java");
    write(root, "demo/TransactionalEventListener.java", """
        package demo;
        public @interface TransactionalEventListener { }
        """);
    write(root, "demo/LookalikeHandler.java", """
        package demo;
        import org.springframework.stereotype.Component;
        @Component
        public class LookalikeHandler {
          @demo.TransactionalEventListener
          public void onTransaction(Object event) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, SPRING_LISTENER);
    assertTrue(entrypoints(facts, "demo.LookalikeHandler#onTransaction").isEmpty(),
        "lookalike TransactionalEventListener must not emit");
  }

  /** E4: both @EventListener and @TransactionalEventListener → two facts. */
  @Test
  void e4BothEventListenerAndTransactionalEventListenerEmit() throws IOException {
    Path root = springRoot("spring-events/src/main/java");
    write(root, "demo/DualHandler.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.context.event.EventListener;
        import org.springframework.transaction.event.TransactionalEventListener;
        @Component
        public class DualHandler {
          @EventListener
          @TransactionalEventListener
          public void onEvent(Object event) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, SPRING_LISTENER);
    long count = facts.frameworkFacts().stream()
        .filter(f -> f.relationshipType().equals("framework_entrypoint"))
        .filter(f -> f.callee().contains("onEvent"))
        .count();
    assertEquals(2, count, "both mechanisms must emit for the same method");
  }

  /** E5: MessageMapping on a @Controller bean → POSSIBLE. */
  @Test
  void e5MessageMappingOnController() throws IOException {
    Path root = springRoot("spring-websocket/src/main/java");
    write(root, "demo/WsController.java", """
        package demo;
        import org.springframework.stereotype.Controller;
        import org.springframework.messaging.handler.annotation.MessageMapping;
        @Controller
        public class WsController {
          @MessageMapping("/orders")
          public void onMessage(String payload) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, SPRING_LISTENER);
    SemanticCallFacts.Fact fact = entrypoint(facts, "demo.WsController#onMessage");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, fact.certainty());
    assertEquals("Spring message channel (WebSocket/RSocket)", fact.caller());
    assertEquals("MessageMapping", fact.evidence().get(0).attributes().get("mechanism"));
  }

  /** E5b: MessageMapping on a plain @Component → no fact (controller gate). */
  @Test
  void e5bMessageMappingOnPlainComponentDeclined() throws IOException {
    Path root = springRoot("spring-websocket/src/main/java");
    write(root, "demo/PlainHandler.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.messaging.handler.annotation.MessageMapping;
        @Component
        public class PlainHandler {
          @MessageMapping("/orders")
          public void onMessage(String payload) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, SPRING_LISTENER);
    assertTrue(entrypoints(facts, "demo.PlainHandler#onMessage").isEmpty(),
        "MessageMapping without @Controller must not emit");
  }

  /** E5c: lookalike MessageMapping → no fact. */
  @Test
  void e5cLookalikeMessageMappingSuppressed() throws IOException {
    Path root = springRoot("spring-websocket/src/main/java");
    write(root, "demo/MessageMapping.java", """
        package demo;
        public @interface MessageMapping { String value(); }
        """);
    write(root, "demo/LookalikeWs.java", """
        package demo;
        import org.springframework.stereotype.Controller;
        @Controller
        public class LookalikeWs {
          @demo.MessageMapping("/orders")
          public void onMessage(String payload) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, SPRING_LISTENER);
    assertTrue(entrypoints(facts, "demo.LookalikeWs#onMessage").isEmpty(),
        "lookalike MessageMapping must not emit");
  }

  /** E6: intentionally unused (falsified @SnsListener; see PLAN-94). */

  /** E7: SqsListener via 2.x FQN import → POSSIBLE. */
  @Test
  void e7SqsListener2xFqnEmits() throws IOException {
    Path root = springRoot("spring-aws/src/main/java");
    write(root, "demo/SqsHandler.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.cloud.aws.messaging.listener.annotation.SqsListener;
        @Component
        public class SqsHandler {
          @SqsListener("orders")
          public void onSqs(String message) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, SPRING_LISTENER);
    SemanticCallFacts.Fact fact = entrypoint(facts, "demo.SqsHandler#onSqs");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, fact.certainty());
    assertEquals("external SQS listener", fact.caller());
    assertEquals("SqsListener", fact.evidence().get(0).attributes().get("mechanism"));
  }

  /** E8: SqsListener via 3.x FQN import → POSSIBLE. */
  @Test
  void e8SqsListener3xFqnEmits() throws IOException {
    Path root = springRoot("spring-aws/src/main/java");
    write(root, "demo/SqsHandler.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import io.awspring.cloud.sqs.annotation.SqsListener;
        @Component
        public class SqsHandler {
          @SqsListener("orders")
          public void onSqs(String message) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, SPRING_LISTENER);
    SemanticCallFacts.Fact fact = entrypoint(facts, "demo.SqsHandler#onSqs");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, fact.certainty());
    assertEquals("external SQS listener", fact.caller());
    assertEquals("SqsListener", fact.evidence().get(0).attributes().get("mechanism"));
  }

  /** E9: lookalike SqsListener → no fact. */
  @Test
  void e9LookalikeSqsListenerSuppressed() throws IOException {
    Path root = springRoot("spring-aws/src/main/java");
    write(root, "demo/SqsListener.java", """
        package demo;
        public @interface SqsListener { String value(); }
        """);
    write(root, "demo/LookalikeSqs.java", """
        package demo;
        import org.springframework.stereotype.Component;
        @Component
        public class LookalikeSqs {
          @demo.SqsListener("orders")
          public void onSqs(String message) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, SPRING_LISTENER);
    assertTrue(entrypoints(facts, "demo.LookalikeSqs#onSqs").isEmpty(),
        "lookalike SqsListener must not emit");
  }

  /** E10: Notification*Mapping family on a @Controller (2.x FQNs). */
  @Test
  void e10NotificationMappingFamilyOnController() throws IOException {
    Path root = springRoot("spring-aws/src/main/java");
    write(root, "demo/SnsController.java", """
        package demo;
        import org.springframework.stereotype.Controller;
        import org.springframework.cloud.aws.messaging.endpoint.annotation.NotificationMessageMapping;
        import org.springframework.cloud.aws.messaging.endpoint.annotation.NotificationSubscriptionMapping;
        import org.springframework.cloud.aws.messaging.endpoint.annotation.NotificationUnsubscribeConfirmationMapping;
        @Controller
        public class SnsController {
          @NotificationMessageMapping
          public void onMessage(String message) { }
          @NotificationSubscriptionMapping
          public void onSubscribe() { }
          @NotificationUnsubscribeConfirmationMapping
          public void onUnsubscribe() { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, SPRING_LISTENER);
    SemanticCallFacts.Fact msg = entrypoint(facts, "demo.SnsController#onMessage");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, msg.certainty());
    assertEquals("SNS HTTP endpoint", msg.caller());
    SemanticCallFacts.Fact sub = entrypoint(facts, "demo.SnsController#onSubscribe");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, sub.certainty());
    assertEquals("SNS subscription endpoint", sub.caller());
    SemanticCallFacts.Fact unsub = entrypoint(facts, "demo.SnsController#onUnsubscribe");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, unsub.certainty());
    assertEquals("SNS unsubscribe endpoint", unsub.caller());
  }

  /** E10b: NotificationMessageMapping on a plain @Component → no fact. */
  @Test
  void e10bNotificationMappingOnPlainComponentDeclined() throws IOException {
    Path root = springRoot("spring-aws/src/main/java");
    write(root, "demo/PlainSns.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.cloud.aws.messaging.endpoint.annotation.NotificationMessageMapping;
        @Component
        public class PlainSns {
          @NotificationMessageMapping
          public void onMessage(String message) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, SPRING_LISTENER);
    assertTrue(entrypoints(facts, "demo.PlainSns#onMessage").isEmpty(),
        "NotificationMessageMapping without @Controller must not emit");
  }

  /** E11: NotificationMessageMapping via 3.x FQN on a @Controller. */
  @Test
  void e11NotificationMapping3xFqnEmits() throws IOException {
    Path root = springRoot("spring-aws/src/main/java");
    write(root, "demo/SnsController.java", """
        package demo;
        import org.springframework.stereotype.Controller;
        import io.awspring.cloud.sns.annotation.endpoint.NotificationMessageMapping;
        @Controller
        public class SnsController {
          @NotificationMessageMapping
          public void onMessage(String message) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, SPRING_LISTENER);
    SemanticCallFacts.Fact fact = entrypoint(facts, "demo.SnsController#onMessage");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, fact.certainty());
    assertEquals("SNS HTTP endpoint", fact.caller());
  }

  /** E12: JmsListeners container parity → one fact, mechanism JmsListener. */
  @Test
  void e12JmsListenersContainerParityEmitsOneFact() throws IOException {
    Path root = springRoot("spring-messaging/src/main/java");
    write(root, "demo/ContainerJmsListener.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.jms.annotation.JmsListeners;
        import org.springframework.jms.annotation.JmsListener;
        @Component
        public class ContainerJmsListener {
          @JmsListeners({
            @JmsListener(destination = "orders"),
            @JmsListener(destination = "payments")
          })
          public void onJms(String message) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, SPRING_LISTENER);
    SemanticCallFacts.Fact fact = entrypoint(facts, "demo.ContainerJmsListener#onJms");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, fact.certainty());
    assertEquals("JmsListener", fact.evidence().get(0).attributes().get("mechanism"),
        "container must resolve through inner repeated annotations");
  }

  /** E13: Spring @Schedules container parity → one fact, mechanism Scheduled. */
  @Test
  void e13SpringSchedulesContainerParityEmitsOneFact() throws IOException {
    Path root = springRoot("spring-scheduling/src/main/java");
    write(root, "demo/ContainerScheduled.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.scheduling.annotation.Schedules;
        import org.springframework.scheduling.annotation.Scheduled;
        @Component
        public class ContainerScheduled {
          @Schedules({
            @Scheduled(fixedRate = 5000),
            @Scheduled(cron = "0 0 * * * *")
          })
          public void tick() { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, SPRING_SCHEDULING);
    SemanticCallFacts.Fact fact = entrypoint(facts, "demo.ContainerScheduled#tick");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, fact.certainty());
    assertEquals("Scheduled", fact.evidence().get(0).attributes().get("mechanism"));
  }

  /** E14: ConsumeEvent on a CDI bean → POSSIBLE, quarkus-event-consumer. */
  @Test
  void e14ConsumeEventOnCdiBean() throws IOException {
    Path root = quarkusRoot("quarkus-vertx/src/main/java");
    write(root, "demo/EventConsumer.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import io.quarkus.vertx.ConsumeEvent;
        @ApplicationScoped
        public class EventConsumer {
          @ConsumeEvent("orders")
          public void onEvent(String message) { }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-consume-event-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    SemanticCallFacts.Fact fact = entrypoint(facts, "demo.EventConsumer#onEvent");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, fact.certainty());
    assertEquals("Quarkus Vert.x event bus", fact.caller());
    assertEquals("listener_annotation", fact.evidence().get(0).kind());
    assertEquals("ConsumeEvent", fact.evidence().get(0).attributes().get("mechanism"));
  }

  /** E15: ConsumeEvent with only observer metadata → UNRESOLVED (family separation). */
  @Test
  void e15ConsumeEventWithObserverMetadataOnlyUnresolved() throws IOException {
    Path root = quarkusRoot("quarkus-vertx/src/main/java");
    write(root, "demo/EventConsumer.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import io.quarkus.vertx.ConsumeEvent;
        @ApplicationScoped
        public class EventConsumer {
          @ConsumeEvent("orders")
          public void onEvent(String message) { }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-cdi-observer-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    SemanticCallFacts.Fact fact = entrypoint(facts, "demo.EventConsumer#onEvent");
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED, fact.certainty(),
        "observer metadata must not vouch for ConsumeEvent");
  }

  /** E15b: @Observes with only consume-event metadata → UNRESOLVED (mirror). */
  @Test
  void e15bObservesWithConsumeEventMetadataOnlyUnresolved() throws IOException {
    Path root = quarkusRoot("quarkus-cdi/src/main/java");
    write(root, "demo/ObserverBean.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public class ObserverBean {
          public void onEvent(@Observes String event) { }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-consume-event-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    SemanticCallFacts.Fact fact = entrypoint(facts, "demo.ObserverBean#onEvent");
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED, fact.certainty(),
        "consume-event metadata must not vouch for @Observes");
  }

  /** E16: lookalike ConsumeEvent → no fact. */
  @Test
  void e16LookalikeConsumeEventSuppressed() throws IOException {
    Path root = quarkusRoot("quarkus-vertx/src/main/java");
    write(root, "demo/ConsumeEvent.java", """
        package demo;
        public @interface ConsumeEvent { String value(); }
        """);
    write(root, "demo/LookalikeConsumer.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class LookalikeConsumer {
          @demo.ConsumeEvent("orders")
          public void onEvent(String message) { }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-consume-event-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertTrue(entrypoints(facts, "demo.LookalikeConsumer#onEvent").isEmpty(),
        "lookalike ConsumeEvent must not emit");
  }

  /** E17: ConsumeEvent on a class with NO bean-defining annotation → POSSIBLE (auto-add-scope). */
  @Test
  void e17ConsumeEventOnNonBeanClassEmits() throws IOException {
    Path root = quarkusRoot("quarkus-vertx/src/main/java");
    write(root, "demo/PlainConsumer.java", """
        package demo;
        import io.quarkus.vertx.ConsumeEvent;
        public class PlainConsumer {
          @ConsumeEvent("orders")
          public void onEvent(String message) { }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-consume-event-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    SemanticCallFacts.Fact fact = entrypoint(facts, "demo.PlainConsumer#onEvent");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, fact.certainty(),
        "auto-add-scope promotes ConsumeEvent classes to beans");
  }

  /** E17b: ConsumeEvent in a method-local class → no fact. */
  @Test
  void e17bConsumeEventInLocalClassDeclined() throws IOException {
    Path root = quarkusRoot("quarkus-vertx/src/main/java");
    write(root, "demo/OuterWithLocal.java", """
        package demo;
        import io.quarkus.vertx.ConsumeEvent;
        public class OuterWithLocal {
          public void run() {
            class LocalConsumer {
              @ConsumeEvent("orders")
              public void onEvent(String message) { }
            }
          }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-consume-event-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertTrue(facts.frameworkFacts().stream()
        .filter(f -> f.relationshipType().equals("framework_entrypoint"))
        .filter(f -> f.callee().contains("LocalConsumer"))
        .toList().isEmpty(),
        "local classes are never discoverable bean classes; facts: "
            + facts.frameworkFacts());
  }

  /** E17c: ConsumeEvent in a static nested class → POSSIBLE. */
  @Test
  void e17cConsumeEventInStaticNestedClassEmits() throws IOException {
    Path root = quarkusRoot("quarkus-vertx/src/main/java");
    write(root, "demo/NestedConsumer.java", """
        package demo;
        import io.quarkus.vertx.ConsumeEvent;
        public class NestedConsumer {
          public static class InnerConsumer {
            @ConsumeEvent("orders")
            public void onEvent(String message) { }
          }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-consume-event-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    SemanticCallFacts.Fact fact = entrypoint(facts, "demo.NestedConsumer$InnerConsumer#onEvent");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, fact.certainty(),
        "static nested classes are eligible for auto-add-scope");
  }

  /** E17d: ConsumeEvent in a NON-STATIC member (inner) class ⇒ no fact (review r3). */
  @Test
  void e17dConsumeEventInInnerMemberClassDeclined() throws IOException {
    Path root = quarkusRoot("quarkus-vertx/src/main/java");
    write(root, "demo/InnerMemberConsumer.java", """
        package demo;
        import io.quarkus.vertx.ConsumeEvent;
        public class InnerMemberConsumer {
          public class InnerConsumer {
            @ConsumeEvent("orders")
            public void onEvent(String message) { }
          }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-consume-event-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertTrue(facts.frameworkFacts().stream()
        .filter(f -> f.relationshipType().equals("framework_entrypoint"))
        .filter(f -> f.callee().contains("InnerConsumer"))
        .toList().isEmpty(),
        "non-static member classes are Arc-rejected as bean classes; facts: "
            + facts.frameworkFacts());
  }

  /**
   * E17e: the word "static" inside an annotation argument is not a modifier —
   * a static nested class with such an argument still emits, and a non-static
   * nested class with such an argument still declines (boundary probe,
   * review r3 finding 2).
   */
  @Test
  void e17eAnnotationArgumentStaticIsNotAModifier() throws IOException {
    Path root = quarkusRoot("quarkus-vertx/src/main/java");
    write(root, "demo/AnnotatedNesting.java", """
        package demo;
        import io.quarkus.vertx.ConsumeEvent;
        public class AnnotatedNesting {
          @SuppressWarnings("static access")
          public static class StaticInner {
            @ConsumeEvent("orders")
            public void onEvent(String message) { }
          }
          @SuppressWarnings("static-method")
          public class NonStaticInner {
            @ConsumeEvent("orders")
            public void onEvent(String message) { }
          }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-consume-event-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertTrue(entrypoints(facts, "demo.AnnotatedNesting$StaticInner#onEvent").size() == 1,
        "static nested class with a 'static'-containing annotation argument must emit");
    assertTrue(facts.frameworkFacts().stream()
        .filter(f -> f.relationshipType().equals("framework_entrypoint"))
        .filter(f -> f.callee().contains("NonStaticInner"))
        .toList().isEmpty(),
        "non-static nested class must still decline despite the argument");
  }

  /** E17f: multi-level static nesting emits (review r3 finding 2). */
  @Test
  void e17fMultiLevelStaticNestingEmits() throws IOException {
    Path root = quarkusRoot("quarkus-vertx/src/main/java");
    write(root, "demo/MultiLevelNesting.java", """
        package demo;
        import io.quarkus.vertx.ConsumeEvent;
        public class MultiLevelNesting {
          public static class Middle {
            public static class Inner {
              @ConsumeEvent("orders")
              public void onEvent(String message) { }
            }
          }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-consume-event-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertTrue(entrypoints(facts, "demo.MultiLevelNesting$Middle$Inner#onEvent").size() == 1,
        "multi-level static nesting is eligible for auto-add-scope");
  }

  /** E23: ConsumeEvent on an interface method ⇒ no fact (review r3 finding 1). */
  @Test
  void e23ConsumeEventOnInterfaceDeclined() throws IOException {
    Path root = quarkusRoot("quarkus-vertx/src/main/java");
    write(root, "demo/ConsumerContract.java", """
        package demo;
        import io.quarkus.vertx.ConsumeEvent;
        public interface ConsumerContract {
          @ConsumeEvent("orders")
          void onEvent(String message);
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-consume-event-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertTrue(facts.frameworkFacts().stream()
        .filter(f -> f.relationshipType().equals("framework_entrypoint"))
        .filter(f -> f.callee().contains("ConsumerContract"))
        .toList().isEmpty(),
        "interfaces are never Arc bean classes; facts: " + facts.frameworkFacts());
  }

  /** E24: Quarkus @Scheduled on an interface ⇒ no fact (review r3 finding 1). */
  @Test
  void e24QuarkusScheduledOnInterfaceDeclined() throws IOException {
    Path root = quarkusRoot("quarkus-scheduler/src/main/java");
    write(root, "demo/ScheduledContract.java", """
        package demo;
        import io.quarkus.scheduler.Scheduled;
        public interface ScheduledContract {
          @Scheduled(every = "5s")
          default void tick() { }
          @Scheduled(every = "10s")
          static void tock() { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_SCHEDULER);
    // Instance (default) methods on interfaces are a Quarkus build error — decline.
    assertTrue(facts.frameworkFacts().stream()
        .filter(f -> f.relationshipType().equals("framework_entrypoint"))
        .filter(f -> f.callee().contains("ScheduledContract#tick"))
        .toList().isEmpty(),
        "non-static @Scheduled on an interface is a build error, no fact; facts: "
            + facts.frameworkFacts());
    // Static methods are collected from the raw bean-archive index regardless
    // of the declaring type — a real scheduler root (CodeRabbit r6, fix A).
    assertTrue(entrypoints(facts, "demo.ScheduledContract#tock").size() == 1,
        "static @Scheduled on an interface is raw-index collected; facts: "
            + facts.frameworkFacts());
  }

  /** E18: one method with @Observes parameter and @ConsumeEvent annotation → two facts. */
  @Test
  void e18ObservesAndConsumeEventOnSameMethod() throws IOException {
    Path root = quarkusRoot("quarkus-vertx/src/main/java");
    write(root, "demo/DualMechanism.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        import io.quarkus.vertx.ConsumeEvent;
        @ApplicationScoped
        public class DualMechanism {
          @ConsumeEvent("orders")
          public void onEvent(@Observes String event) { }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-cdi-observer-annotations"),
        metadata("quarkus-consume-event-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    long count = facts.frameworkFacts().stream()
        .filter(f -> f.relationshipType().equals("framework_entrypoint"))
        .filter(f -> f.callee().contains("onEvent"))
        .count();
    assertEquals(2, count, "both mechanisms must emit for the same method");
  }

  /** E19: cross-framework decline. */
  @Test
  void e19CrossFrameworkDecline() throws IOException {
    Path root = quarkusRoot("quarkus-vertx/src/main/java");
    write(root, "demo/SqsInQuarkus.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import io.awspring.cloud.sqs.annotation.SqsListener;
        @ApplicationScoped
        public class SqsInQuarkus {
          @SqsListener("orders")
          public void onSqs(String message) { }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-consume-event-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertTrue(entrypoints(facts, "demo.SqsInQuarkus#onSqs").isEmpty(),
        "@SqsListener must not emit under a Quarkus scan");
  }

  /** E20: AWS annotations on a @Bean-registered type → POSSIBLE. */
  @Test
  void e20SqsListenerOnBeanRegisteredTypeEmits() throws IOException {
    Path root = springRoot("spring-aws/src/main/java");
    write(root, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        @Configuration
        public class Config {
          @Bean
          public SqsHandler sqsHandler() { return new SqsHandler(); }
        }
        """);
    write(root, "demo/SqsHandler.java", """
        package demo;
        import io.awspring.cloud.sqs.annotation.SqsListener;
        public class SqsHandler {
          @SqsListener("orders")
          public void onSqs(String message) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, SPRING_LISTENER);
    SemanticCallFacts.Fact fact = entrypoint(facts, "demo.SqsHandler#onSqs");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, fact.certainty());
  }

  /** E21: Quarkus @Scheduled on a non-bean class, non-static → POSSIBLE. */
  @Test
  void e21QuarkusScheduledOnNonBeanNonStaticEmits() throws IOException {
    Path root = quarkusRoot("quarkus-scheduler/src/main/java");
    write(root, "demo/PlainScheduled.java", """
        package demo;
        import io.quarkus.scheduler.Scheduled;
        public class PlainScheduled {
          @Scheduled(every = "5s")
          public void tick() { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_SCHEDULER);
    SemanticCallFacts.Fact fact = entrypoint(facts, "demo.PlainScheduled#tick");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, fact.certainty(),
        "SchedulerProcessor auto-add-scope promotes non-static @Scheduled classes");
  }

  /** E21b: Quarkus @Scheduled static method on a bean-declared type → POSSIBLE. */
  @Test
  void e21bQuarkusScheduledStaticOnBeanEmits() throws IOException {
    Path root = quarkusRoot("quarkus-scheduler/src/main/java");
    write(root, "demo/StaticScheduled.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import io.quarkus.scheduler.Scheduled;
        @ApplicationScoped
        public class StaticScheduled {
          @Scheduled(every = "5s")
          public static void tick() { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_SCHEDULER);
    SemanticCallFacts.Fact fact = entrypoint(facts, "demo.StaticScheduled#tick");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, fact.certainty(),
        "static @Scheduled on a bean-declared type keeps emitting");
  }

  /** E22: Quarkus @Scheduled static method on a non-bean class → POSSIBLE (round 2 inversion). */
  @Test
  void e22QuarkusScheduledStaticOnNonBeanEmits() throws IOException {
    Path root = quarkusRoot("quarkus-scheduler/src/main/java");
    write(root, "demo/PlainStaticScheduled.java", """
        package demo;
        import io.quarkus.scheduler.Scheduled;
        public class PlainStaticScheduled {
          @Scheduled(every = "5s")
          public static void tick() { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_SCHEDULER);
    SemanticCallFacts.Fact fact = entrypoint(facts, "demo.PlainStaticScheduled#tick");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, fact.certainty(),
        "static collection arm schedules static methods on non-bean classes");
  }

  /** E22b: Quarkus @Scheduled in a method-local class → no fact. */
  @Test
  void e22bQuarkusScheduledInLocalClassDeclined() throws IOException {
    Path root = quarkusRoot("quarkus-scheduler/src/main/java");
    write(root, "demo/OuterWithLocalScheduled.java", """
        package demo;
        import io.quarkus.scheduler.Scheduled;
        public class OuterWithLocalScheduled {
          public void run() {
            class LocalScheduled {
              @Scheduled(every = "5s")
              public void tick() { }
            }
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_SCHEDULER);
    assertTrue(facts.frameworkFacts().stream()
        .filter(f -> f.relationshipType().equals("framework_entrypoint"))
        .filter(f -> f.callee().contains("LocalScheduled"))
        .toList().isEmpty(),
        "local classes are never bean classes; facts: "
            + facts.frameworkFacts());
  }


  // ------------------------------------------------------------------
  // Quartz job registration model (Z1-Z33, PLAN-94-quartz): a fact is
  // emitted only when the Job/QuartzJobBean entry gate AND the
  // @Bean-JobDetail JobBuilder.newJob registrar seam both hold.
  // ------------------------------------------------------------------

  /** Z1: arm A (implements Job) + registrar ⇒ POSSIBLE, full shape. */
  @Test
  void quartzJobArmAIsPossibleWithRegistrar() throws IOException {
    Path root = springRoot("z1/src/main/java");
    write(root, "demo/MyJob.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyJob implements Job {
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(root, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            return JobBuilder.newJob(MyJob.class).build();
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, QUARTZ_JOB);
    SemanticCallFacts.Fact fact = entrypoint(facts, "demo.MyJob#execute");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, fact.certainty());
    assertEquals("Quartz scheduler (Spring SchedulerFactoryBean)", fact.caller());
    assertEquals("spring-quartz-job", fact.modelRule());
    assertEquals(2, fact.evidence().size());
    assertEquals("registrar_call_site", fact.evidence().get(0).kind());
    assertEquals("QuartzJob", fact.evidence().get(0).attributes().get("mechanism"));
    assertEquals("quartz_job", fact.evidence().get(0).attributes().get("kind"));
    assertEquals("spring-quartz-job-registrations",
        fact.evidence().get(0).attributes().get("registrationMetadata"));
    assertEquals("true",
        fact.evidence().get(0).attributes().get("registrationMetadataObserved"));
    assertEquals("job_entry_method", fact.evidence().get(1).kind());
    assertTrue(fact.limitation() != null && !fact.limitation().isBlank());
  }

  /** Z1b: arm A with qualified parent spelling ⇒ emits. */
  @Test
  void quartzJobArmAQualifiedParentEmits() throws IOException {
    Path root = springRoot("z1b/src/main/java");
    write(root, "demo/MyJob.java", """
        package demo;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyJob implements org.quartz.Job {
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(root, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            return JobBuilder.newJob(MyJob.class).build();
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, QUARTZ_JOB);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(facts, "demo.MyJob#execute").certainty());
  }

  /** Z2: arm A without registrar ⇒ no fact (unregistered dead code). */
  @Test
  void quartzJobWithoutRegistrarIsSuppressed() throws IOException {
    Path root = springRoot("z2/src/main/java");
    write(root, "demo/MyJob.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyJob implements Job {
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, QUARTZ_JOB);
    assertTrue(quartzEntrypoints(facts).isEmpty(), facts.frameworkFacts().toString());
  }

  /** Z3: arm B (extends QuartzJobBean) + registrar ⇒ executeInternal. */
  @Test
  void quartzJobBeanArmBIsPossibleWithRegistrar() throws IOException {
    Path root = springRoot("z3/src/main/java");
    write(root, "demo/MyBeanJob.java", """
        package demo;
        import org.springframework.scheduling.quartz.QuartzJobBean;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyBeanJob extends QuartzJobBean {
          protected void executeInternal(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(root, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            return JobBuilder.newJob(MyBeanJob.class).build();
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, QUARTZ_JOB);
    SemanticCallFacts.Fact fact = entrypoint(facts, "demo.MyBeanJob#executeInternal");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, fact.certainty());
    assertEquals("QuartzJobBean", fact.evidence().get(0).attributes().get("mechanism"));
  }

  /** Z3b: arm B with qualified superclass spelling ⇒ emits. */
  @Test
  void quartzJobBeanArmBQualifiedSuperclassEmits() throws IOException {
    Path root = springRoot("z3b/src/main/java");
    write(root, "demo/MyBeanJob.java", """
        package demo;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyBeanJob extends org.springframework.scheduling.quartz.QuartzJobBean {
          protected void executeInternal(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(root, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            return JobBuilder.newJob(MyBeanJob.class).build();
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, QUARTZ_JOB);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(facts, "demo.MyBeanJob#executeInternal").certainty());
  }

  /** Z4: arm B without registrar ⇒ no fact. */
  @Test
  void quartzJobBeanWithoutRegistrarIsSuppressed() throws IOException {
    Path root = springRoot("z4/src/main/java");
    write(root, "demo/MyBeanJob.java", """
        package demo;
        import org.springframework.scheduling.quartz.QuartzJobBean;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyBeanJob extends QuartzJobBean {
          protected void executeInternal(JobExecutionContext context) throws JobExecutionException { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, QUARTZ_JOB);
    assertTrue(quartzEntrypoints(facts).isEmpty(), facts.frameworkFacts().toString());
  }

  /** Z5: user lookalike Job interface (with the entry method) ⇒ no fact. */
  @Test
  void quartzLookalikeJobInterfaceIsSuppressed() throws IOException {
    Path root = springRoot("z5/src/main/java");
    write(root, "demo/Job.java", """
        package demo;
        public interface Job {
          void execute(org.quartz.JobExecutionContext context) throws org.quartz.JobExecutionException;
        }
        """);
    write(root, "demo/MyJob.java", """
        package demo;
        public class MyJob implements Job {
          public void execute(org.quartz.JobExecutionContext context) throws org.quartz.JobExecutionException { }
        }
        """);
    write(root, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            return JobBuilder.newJob(MyJob.class).build();
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, QUARTZ_JOB);
    assertTrue(quartzEntrypoints(facts).isEmpty(), facts.frameworkFacts().toString());
  }

  /** Z6: user lookalike QuartzJobBean abstract superclass ⇒ no fact. */
  @Test
  void quartzLookalikeJobBeanSuperclassIsSuppressed() throws IOException {
    Path root = springRoot("z6/src/main/java");
    write(root, "demo/QuartzJobBean.java", """
        package demo;
        public abstract class QuartzJobBean {
          protected abstract void executeInternal(org.quartz.JobExecutionContext context)
              throws org.quartz.JobExecutionException;
        }
        """);
    write(root, "demo/MyBeanJob.java", """
        package demo;
        public class MyBeanJob extends QuartzJobBean {
          protected void executeInternal(org.quartz.JobExecutionContext context)
              throws org.quartz.JobExecutionException { }
        }
        """);
    write(root, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            return JobBuilder.newJob(MyBeanJob.class).build();
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, QUARTZ_JOB);
    assertTrue(quartzEntrypoints(facts).isEmpty(), facts.frameworkFacts().toString());
  }

  /** Z7: registrar targets a non-job type with an own execute ⇒ no fact. */
  @Test
  void quartzRegistrarTargetingPlainTypeIsSuppressed() throws IOException {
    Path root = springRoot("z7/src/main/java");
    write(root, "demo/Plain.java", """
        package demo;
        public class Plain {
          public void execute(org.quartz.JobExecutionContext context) throws org.quartz.JobExecutionException { }
        }
        """);
    write(root, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            return JobBuilder.newJob(Plain.class).build();
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, QUARTZ_JOB);
    assertTrue(quartzEntrypoints(facts).isEmpty(), facts.frameworkFacts().toString());
  }

  /** Z8: abstract job class + registrar ⇒ no fact (instantiate failure). */
  @Test
  void quartzAbstractJobIsSuppressed() throws IOException {
    Path root = springRoot("z8/src/main/java");
    write(root, "demo/MyJob.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public abstract class MyJob implements Job {
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(root, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            return JobBuilder.newJob(MyJob.class).build();
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, QUARTZ_JOB);
    assertTrue(quartzEntrypoints(facts).isEmpty(), facts.frameworkFacts().toString());
  }

  /** Z9: record job + registrar ⇒ no fact (no no-arg constructor). */
  @Test
  void quartzRecordJobIsSuppressed() throws IOException {
    Path root = springRoot("z9/src/main/java");
    write(root, "demo/MyJob.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public record MyJob(String name) implements Job {
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(root, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            return JobBuilder.newJob(MyJob.class).build();
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, QUARTZ_JOB);
    assertTrue(quartzEntrypoints(facts).isEmpty(), facts.frameworkFacts().toString());
  }

  /** Z10: static-nested job + registrar ⇒ emits with $ callee naming. */
  @Test
  void quartzStaticNestedJobEmitsWithDollarCallee() throws IOException {
    Path root = springRoot("z10/src/main/java");
    write(root, "demo/Jobs.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class Jobs {
          public static class NestedJob implements Job {
            public void execute(JobExecutionContext context) throws JobExecutionException { }
          }
        }
        """);
    write(root, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            return JobBuilder.newJob(Jobs.NestedJob.class).build();
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, QUARTZ_JOB);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(facts, "demo.Jobs$NestedJob#execute").certainty());
  }

  /** Z11: local class job declared in the @Bean method itself ⇒ no fact. */
  @Test
  void quartzLocalClassJobIsSuppressed() throws IOException {
    Path root = springRoot("z11/src/main/java");
    write(root, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.Job;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            class LocalJob implements Job {
              public void execute(JobExecutionContext context) throws JobExecutionException { }
            }
            return JobBuilder.newJob(LocalJob.class).build();
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, QUARTZ_JOB);
    assertTrue(quartzEntrypoints(facts).isEmpty(), facts.frameworkFacts().toString());
  }

  /** Z12: multi-level (user interface extends Job) ⇒ no fact. */
  @Test
  void quartzMultiLevelInterfaceIsSuppressed() throws IOException {
    Path root = springRoot("z12/src/main/java");
    write(root, "demo/UserJobInterface.java", """
        package demo;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public interface UserJobInterface extends org.quartz.Job {
          void execute(JobExecutionContext context) throws JobExecutionException;
        }
        """);
    write(root, "demo/MyJob.java", """
        package demo;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyJob implements UserJobInterface {
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(root, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            return JobBuilder.newJob(MyJob.class).build();
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, QUARTZ_JOB);
    assertTrue(quartzEntrypoints(facts).isEmpty(), facts.frameworkFacts().toString());
  }

  /** Z13: both arms ⇒ exactly one fact, executeInternal (arm B wins). */
  @Test
  void quartzBothArmsEmitExactlyOneExecuteInternal() throws IOException {
    Path root = springRoot("z13/src/main/java");
    write(root, "demo/BothJob.java", """
        package demo;
        import org.springframework.scheduling.quartz.QuartzJobBean;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class BothJob extends QuartzJobBean implements Job {
          protected void executeInternal(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(root, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            return JobBuilder.newJob(BothJob.class).build();
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, QUARTZ_JOB);
    List<SemanticCallFacts.Fact> quartz = quartzEntrypoints(facts);
    assertEquals(1, quartz.size(), facts.frameworkFacts().toString());
    assertEquals("demo.BothJob#executeInternal", quartz.get(0).callee());
    assertEquals("QuartzJobBean", quartz.get(0).evidence().get(0).attributes().get("mechanism"));
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, quartz.get(0).certainty());
  }

  /** Z14: arm B subclass inheriting executeInternal ⇒ no fact (residual pin). */
  @Test
  void quartzInheritedExecuteInternalIsSuppressed() throws IOException {
    Path root = springRoot("z14/src/main/java");
    write(root, "demo/BaseJob.java", """
        package demo;
        import org.springframework.scheduling.quartz.QuartzJobBean;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class BaseJob extends QuartzJobBean {
          protected void executeInternal(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(root, "demo/SubJob.java", """
        package demo;
        public class SubJob extends BaseJob { }
        """);
    write(root, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            return JobBuilder.newJob(SubJob.class).build();
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, QUARTZ_JOB);
    assertTrue(quartzEntrypoints(facts).isEmpty(), facts.frameworkFacts().toString());
  }

  /** Z15: enum job + registrar ⇒ no fact. */
  @Test
  void quartzEnumJobIsSuppressed() throws IOException {
    Path root = springRoot("z15/src/main/java");
    write(root, "demo/MyJob.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public enum MyJob implements Job {
          INSTANCE;
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(root, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            return JobBuilder.newJob(MyJob.class).build();
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, QUARTZ_JOB);
    assertTrue(quartzEntrypoints(facts).isEmpty(), facts.frameworkFacts().toString());
  }

  /** Z16: on-demand job-side imports (parent-only, and parameter) ⇒ no fact. */
  @Test
  void quartzOnDemandJobSideImportsAreSuppressed() throws IOException {
    Path root = springRoot("z16a/src/main/java");
    write(root, "demo/MyJob.java", """
        package demo;
        import org.quartz.*;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyJob implements Job {
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(root, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            return JobBuilder.newJob(MyJob.class).build();
          }
        }
        """);

    SemanticCallFacts parentOnly =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, QUARTZ_JOB);
    assertTrue(quartzEntrypoints(parentOnly).isEmpty(),
        parentOnly.frameworkFacts().toString());

    Path mixedRoot = springRoot("z16b/src/main/java");
    write(mixedRoot, "demo/MyJob.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.*;
        import org.quartz.JobExecutionException;
        public class MyJob implements Job {
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(mixedRoot, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            return JobBuilder.newJob(MyJob.class).build();
          }
        }
        """);

    SemanticCallFacts mixed =
        analyze(AnalysisContext.Framework.SPRING_BOOT, mixedRoot, QUARTZ_JOB);
    assertTrue(quartzEntrypoints(mixed).isEmpty(), mixed.frameworkFacts().toString());
  }

  /** Z17: registrar in a @Bean method of a NON-component class ⇒ no fact. */
  @Test
  void quartzRegistrarInNonComponentIsSuppressed() throws IOException {
    Path root = springRoot("z17/src/main/java");
    write(root, "demo/MyJob.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyJob implements Job {
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(root, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            return JobBuilder.newJob(MyJob.class).build();
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, QUARTZ_JOB);
    assertTrue(quartzEntrypoints(facts).isEmpty(), facts.frameworkFacts().toString());
  }

  /** Z18: newJob in a plain (non-@Bean) method of a component ⇒ no fact. */
  @Test
  void quartzRegistrarInPlainMethodIsSuppressed() throws IOException {
    Path root = springRoot("z18/src/main/java");
    write(root, "demo/MyJob.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyJob implements Job {
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(root, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          public JobDetail myJobDetail() {
            return JobBuilder.newJob(MyJob.class).build();
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, QUARTZ_JOB);
    assertTrue(quartzEntrypoints(facts).isEmpty(), facts.frameworkFacts().toString());
  }

  /** Z19: @Bean method with non-JobDetail return type ⇒ no fact. */
  @Test
  void quartzRegistrarWithWrongReturnTypeIsSuppressed() throws IOException {
    Path root = springRoot("z19/src/main/java");
    write(root, "demo/MyJob.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyJob implements Job {
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(root, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        @Configuration
        public class Config {
          @Bean
          public String myJobDetail() {
            return JobBuilder.newJob(MyJob.class).build().toString();
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, QUARTZ_JOB);
    assertTrue(quartzEntrypoints(facts).isEmpty(), facts.frameworkFacts().toString());
  }

  /** Z19b: @Bean return type fully-qualified org.quartz.JobDetail ⇒ emits. */
  @Test
  void quartzQualifiedJobDetailReturnTypeEmits() throws IOException {
    Path root = springRoot("z19b/src/main/java");
    write(root, "demo/MyJob.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyJob implements Job {
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(root, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        @Configuration
        public class Config {
          @Bean
          public org.quartz.JobDetail myJobDetail() {
            return JobBuilder.newJob(MyJob.class).build();
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, QUARTZ_JOB);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(facts, "demo.MyJob#execute").certainty());
  }

  /** Z19c: @Bean return type lookalike demo.JobDetail ⇒ no fact. */
  @Test
  void quartzLookalikeJobDetailReturnTypeIsSuppressed() throws IOException {
    Path root = springRoot("z19c/src/main/java");
    write(root, "demo/JobDetail.java", """
        package demo;
        public interface JobDetail { }
        """);
    write(root, "demo/MyJob.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyJob implements Job {
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(root, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            return JobBuilder.newJob(MyJob.class).build();
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, QUARTZ_JOB);
    assertTrue(quartzEntrypoints(facts).isEmpty(), facts.frameworkFacts().toString());
  }

  /** Z19d: on-demand JobDetail return type (receiver canonical) ⇒ no fact. */
  @Test
  void quartzOnDemandJobDetailReturnTypeIsSuppressed() throws IOException {
    Path root = springRoot("z19d/src/main/java");
    write(root, "demo/MyJob.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyJob implements Job {
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(root, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.*;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            return org.quartz.JobBuilder.newJob(MyJob.class).build();
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, QUARTZ_JOB);
    assertTrue(quartzEntrypoints(facts).isEmpty(), facts.frameworkFacts().toString());
  }

  /** Z20: lookalike JobBuilder import (demo.JobBuilder) ⇒ no fact. */
  @Test
  void quartzLookalikeJobBuilderImportIsSuppressed() throws IOException {
    Path root = springRoot("z20/src/main/java");
    write(root, "demo/JobBuilder.java", """
        package demo;
        public class JobBuilder {
          public static Object newJob(Class<?> type) { return null; }
        }
        """);
    write(root, "demo/MyJob.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyJob implements Job {
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(root, "app/Config.java", """
        package app;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import demo.JobBuilder;
        import demo.MyJob;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            return (JobDetail) JobBuilder.newJob(MyJob.class);
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, QUARTZ_JOB);
    assertTrue(quartzEntrypoints(facts).isEmpty(), facts.frameworkFacts().toString());
  }

  /** Z21: on-demand JobBuilder receiver (return type qualified) ⇒ no fact. */
  @Test
  void quartzOnDemandJobBuilderReceiverIsSuppressed() throws IOException {
    Path root = springRoot("z21/src/main/java");
    write(root, "demo/MyJob.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyJob implements Job {
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(root, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.*;
        @Configuration
        public class Config {
          @Bean
          public org.quartz.JobDetail myJobDetail() {
            return JobBuilder.newJob(MyJob.class).build();
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, QUARTZ_JOB);
    assertTrue(quartzEntrypoints(facts).isEmpty(), facts.frameworkFacts().toString());
  }

  /** Z22: fully-qualified org.quartz.JobBuilder receiver ⇒ emits. */
  @Test
  void quartzQualifiedJobBuilderReceiverEmits() throws IOException {
    Path root = springRoot("z22/src/main/java");
    write(root, "demo/MyJob.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyJob implements Job {
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(root, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            return org.quartz.JobBuilder.newJob(demo.MyJob.class).build();
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, QUARTZ_JOB);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(facts, "demo.MyJob#execute").certainty());
  }

  /** Z23: call-site matcher boundary probes (prefix, case, whitespace, string). */
  @Test
  void quartzCallSiteMatcherBoundaries() throws IOException {
    Path prefixRoot = springRoot("z23a/src/main/java");
    writeQuartzPair(prefixRoot, "return JobBuilder.newJobX(MyJob.class);");
    assertTrue(quartzEntrypoints(analyze(
        AnalysisContext.Framework.SPRING_BOOT, prefixRoot, QUARTZ_JOB)).isEmpty());

    Path lowercaseRoot = springRoot("z23-lowercase/src/main/java");
    writeQuartzPair(lowercaseRoot, "return jobBuilder.newJob(MyJob.class);");
    assertTrue(quartzEntrypoints(analyze(
        AnalysisContext.Framework.SPRING_BOOT, lowercaseRoot, QUARTZ_JOB)).isEmpty());

    Path whitespaceRoot = springRoot("z23-whitespace/src/main/java");
    writeQuartzPair(whitespaceRoot, "return JobBuilder . newJob ( MyJob.class ) .build();");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(analyze(AnalysisContext.Framework.SPRING_BOOT, whitespaceRoot, QUARTZ_JOB),
            "demo.MyJob#execute").certainty());

    Path stringRoot = springRoot("z23d/src/main/java");
    writeQuartzPair(stringRoot, "return JobBuilder.newJob(\"x\").build();");
    assertTrue(quartzEntrypoints(analyze(
        AnalysisContext.Framework.SPRING_BOOT, stringRoot, QUARTZ_JOB)).isEmpty());

    Path continuedArgumentRoot = springRoot("z23e/src/main/java");
    writeQuartzPair(continuedArgumentRoot,
        "return JobBuilder.newJob(MyJob.class.getName()).build();");
    assertTrue(quartzEntrypoints(analyze(
        AnalysisContext.Framework.SPRING_BOOT, continuedArgumentRoot, QUARTZ_JOB)).isEmpty());
  }

  /** Z23b: decoy newJob in a sibling plain method is not registration. */
  @Test
  void quartzRegistrarBodyContainmentExcludesSiblingMethods() throws IOException {
    Path root = springRoot("z23b/src/main/java");
    write(root, "demo/MyJob.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyJob implements Job {
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(root, "demo/OtherJob.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class OtherJob implements Job {
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(root, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            return JobBuilder.newJob(MyJob.class).build();
          }
          public JobDetail decoy() {
            return JobBuilder.newJob(OtherJob.class).build();
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, QUARTZ_JOB);
    List<SemanticCallFacts.Fact> quartz = quartzEntrypoints(facts);
    assertEquals(1, quartz.size(), facts.frameworkFacts().toString());
    assertEquals("demo.MyJob#execute", quartz.get(0).callee());
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, quartz.get(0).certainty());
  }

  /** Z23c: receiver left-boundary probes ($, user-package, whitespace). */
  @Test
  void quartzReceiverLeftBoundaries() throws IOException {
    Path qualifiedUserRoot = springRoot("z23c1/src/main/java");
    writeQuartzPair(qualifiedUserRoot, "return demo.JobBuilder.newJob(MyJob.class);");
    assertTrue(quartzEntrypoints(analyze(
        AnalysisContext.Framework.SPRING_BOOT, qualifiedUserRoot, QUARTZ_JOB)).isEmpty());

    Path suffixRoot = springRoot("z23c2/src/main/java");
    writeQuartzPair(suffixRoot, "return MyJobBuilder.newJob(MyJob.class);");
    assertTrue(quartzEntrypoints(analyze(
        AnalysisContext.Framework.SPRING_BOOT, suffixRoot, QUARTZ_JOB)).isEmpty());

    Path dollarRoot = springRoot("z23c3/src/main/java");
    writeQuartzPair(dollarRoot, "return My$JobBuilder.newJob(MyJob.class);");
    assertTrue(quartzEntrypoints(analyze(
        AnalysisContext.Framework.SPRING_BOOT, dollarRoot, QUARTZ_JOB)).isEmpty());

    Path userPackageRoot = springRoot("z23c4/src/main/java");
    writeQuartzPair(userPackageRoot, "return xorg.quartz.JobBuilder.newJob(MyJob.class);");
    assertTrue(quartzEntrypoints(analyze(
        AnalysisContext.Framework.SPRING_BOOT, userPackageRoot, QUARTZ_JOB)).isEmpty());

    Path whitespaceRoot = springRoot("z23c5/src/main/java");
    writeQuartzPair(whitespaceRoot, "return JobBuilder . newJob ( MyJob.class ) .build();");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(analyze(AnalysisContext.Framework.SPRING_BOOT, whitespaceRoot, QUARTZ_JOB),
            "demo.MyJob#execute").certainty());

    Path stringRoot = springRoot("z23c6/src/main/java");
    writeQuartzPair(stringRoot, "return JobBuilder .newJob(\"x\").build();");
    assertTrue(quartzEntrypoints(analyze(
        AnalysisContext.Framework.SPRING_BOOT, stringRoot, QUARTZ_JOB)).isEmpty());

    Path whitespaceQualifiedRoot = springRoot("z23c7/src/main/java");
    writeQuartzPair(whitespaceQualifiedRoot,
        "return demo . JobBuilder.newJob(MyJob.class);");
    assertTrue(quartzEntrypoints(analyze(
        AnalysisContext.Framework.SPRING_BOOT, whitespaceQualifiedRoot, QUARTZ_JOB)).isEmpty());

    Path memberTypeShadowRoot = springRoot("z23c8/src/main/java");
    write(memberTypeShadowRoot, "demo/MyJob.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyJob implements Job {
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(memberTypeShadowRoot, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          static class JobBuilder {
            static Object newJob(Class<?> type) { return null; }
          }
          @Bean
          public JobDetail myJobDetail() {
            return (JobDetail) JobBuilder.newJob(MyJob.class);
          }
        }
        """);
    assertTrue(quartzEntrypoints(analyze(
        AnalysisContext.Framework.SPRING_BOOT, memberTypeShadowRoot, QUARTZ_JOB)).isEmpty());

    Path unicodeSuffixRoot = springRoot("z23c9/src/main/java");
    writeQuartzPair(unicodeSuffixRoot, "return \u03c0JobBuilder.newJob(MyJob.class);");
    assertTrue(quartzEntrypoints(analyze(
        AnalysisContext.Framework.SPRING_BOOT, unicodeSuffixRoot, QUARTZ_JOB)).isEmpty());

    Path memberScopeRoot = springRoot("z23c10/src/main/java");
    write(memberScopeRoot, "demo/MyJob.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyJob implements Job {
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(memberScopeRoot, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            return JobBuilder.newJob(MyJob.class).build();
          }
        }
        class Other {
          static class JobBuilder {
            static Object newJob(Class<?> type) { return null; }
          }
        }
        """);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(analyze(AnalysisContext.Framework.SPRING_BOOT, memberScopeRoot, QUARTZ_JOB),
            "demo.MyJob#execute").certainty());
  }

  /** Z24: cross-file registrar/job, simple and import-qualified spellings. */
  @Test
  void quartzCrossFileRegistrarEmits() throws IOException {
    Path samePackageRoot = springRoot("z24a/src/main/java");
    write(samePackageRoot, "demo/MyJob.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyJob implements Job {
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(samePackageRoot, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            return JobBuilder.newJob(MyJob.class).build();
          }
        }
        """);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(analyze(AnalysisContext.Framework.SPRING_BOOT, samePackageRoot, QUARTZ_JOB),
            "demo.MyJob#execute").certainty());

    Path importRoot = springRoot("z24b/src/main/java");
    write(importRoot, "demo/MyJob.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyJob implements Job {
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(importRoot, "app/Config.java", """
        package app;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        import demo.MyJob;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            return JobBuilder.newJob(MyJob.class).build();
          }
        }
        """);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(analyze(AnalysisContext.Framework.SPRING_BOOT, importRoot, QUARTZ_JOB),
            "demo.MyJob#execute").certainty());
  }

  /** Z25: nested registrar seam (static-nested @Configuration) ⇒ emits. */
  @Test
  void quartzNestedConfigurationRegistrarEmits() throws IOException {
    Path root = springRoot("z25/src/main/java");
    write(root, "demo/MyJob.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyJob implements Job {
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(root, "demo/AppConfigs.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        public class AppConfigs {
          @Configuration
          public static class QuartzConfig {
            @Bean
            public JobDetail myJobDetail() {
              return JobBuilder.newJob(MyJob.class).build();
            }
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, QUARTZ_JOB);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(facts, "demo.MyJob#execute").certainty());
  }

  /** Z26: the Z1 shape under a QUARKUS scan ⇒ no fact. */
  @Test
  void quartzShapeUnderQuarkusScanIsSuppressed() throws IOException {
    Path root = springRoot("z26/src/main/java");
    write(root, "demo/MyJob.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyJob implements Job {
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(root, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            return JobBuilder.newJob(MyJob.class).build();
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, List.of());
    assertTrue(quartzEntrypoints(facts).isEmpty(), facts.frameworkFacts().toString());
  }

  /** Z27: two registrars for one job ⇒ one fact, both spellings. */
  @Test
  void quartzTwoRegistrarsEmitOneFactWithBothSymbols() throws IOException {
    Path root = springRoot("z27/src/main/java");
    write(root, "demo/MyJob.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyJob implements Job {
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(root, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          @Bean
          public JobDetail firstDetail() {
            return JobBuilder.newJob(MyJob.class).build();
          }
          @Bean
          public JobDetail secondDetail() {
            return org.quartz.JobBuilder.newJob(MyJob.class).build();
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, QUARTZ_JOB);
    SemanticCallFacts.Fact fact = entrypoint(facts, "demo.MyJob#execute");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, fact.certainty());
    List<String> registrarSymbols = fact.evidence().stream()
        .filter(evidence -> evidence.kind().equals("registrar_call_site"))
        .flatMap(evidence -> evidence.symbols().stream())
        .toList();
    assertEquals(2, registrarSymbols.size(), fact.evidence().toString());
    assertTrue(registrarSymbols.contains("JobBuilder.newJob(MyJob.class)"),
        registrarSymbols.toString());
    assertTrue(registrarSymbols.contains("org.quartz.JobBuilder.newJob(MyJob.class)"),
        registrarSymbols.toString());
  }

  /** Z28: registrar present, unrelated family observed, quartz family absent ⇒ UNRESOLVED. */
  @Test
  void quartzJobStaysUnresolvedWithUnrelatedFamilyObserved() throws IOException {
    Path root = springRoot("z28/src/main/java");
    write(root, "demo/MyJob.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyJob implements Job {
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(root, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            return JobBuilder.newJob(MyJob.class).build();
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, SPRING_LISTENER);
    SemanticCallFacts.Fact fact = entrypoint(facts, "demo.MyJob#execute");
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED, fact.certainty());
    assertEquals(SemanticCallFacts.Status.ABSTAINED, fact.status());
    assertEquals("false",
        fact.evidence().get(0).attributes().get("registrationMetadataObserved"));
  }

  /** Z29: family observed, no quartz shapes in source ⇒ no fact (vacuity). */
  @Test
  void quartzFamilyWithoutShapesEmitsNothing() throws IOException {
    Path root = springRoot("z29/src/main/java");
    write(root, "demo/PlainComponent.java", """
        package demo;
        import org.springframework.stereotype.Component;
        @Component
        public class PlainComponent {
          public void run() { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, QUARTZ_JOB);
    assertTrue(quartzEntrypoints(facts).isEmpty(), facts.frameworkFacts().toString());
  }

  /** Z30: non-static member class job ⇒ no fact (fabrication guard). */
  @Test
  void quartzNonStaticNestedJobIsSuppressed() throws IOException {
    Path root = springRoot("z30/src/main/java");
    write(root, "demo/Outer.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class Outer {
          public class InnerJob implements Job {
            public void execute(JobExecutionContext context) throws JobExecutionException { }
          }
        }
        """);
    write(root, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            return JobBuilder.newJob(Outer.InnerJob.class).build();
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, QUARTZ_JOB);
    assertTrue(quartzEntrypoints(facts).isEmpty(), facts.frameworkFacts().toString());
  }

  /** Z30b: job nested directly in an interface (implicit static) ⇒ emits. */
  @Test
  void quartzInterfaceNestedJobEmits() throws IOException {
    Path root = springRoot("z30b/src/main/java");
    write(root, "demo/Host.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public interface Host {
          class NestedJob implements Job {
            public void execute(JobExecutionContext context) throws JobExecutionException { }
          }
        }
        """);
    write(root, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            return JobBuilder.newJob(Host.NestedJob.class).build();
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, QUARTZ_JOB);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(facts, "demo.Host$NestedJob#execute").certainty());
  }

  /** Z31: extra execute(String) overload ⇒ exactly one fact (parameter shape). */
  @Test
  void quartzExtraExecuteOverloadIsSuppressed() throws IOException {
    Path root = springRoot("z31/src/main/java");
    write(root, "demo/MyJob.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyJob implements Job {
          public void execute(String other) { }
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(root, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            return JobBuilder.newJob(MyJob.class).build();
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, QUARTZ_JOB);
    List<SemanticCallFacts.Fact> quartz = quartzEntrypoints(facts);
    assertEquals(1, quartz.size(), facts.frameworkFacts().toString());
    assertEquals("demo.MyJob#execute", quartz.get(0).callee());
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, quartz.get(0).certainty());
    // The entry-method evidence must anchor on the JobExecutionContext
    // overload (line 7), not the first-declared execute(String) (line 6)
    // — the parameter-shape gate selects the overload Quartz invokes.
    List<SemanticCallFacts.Evidence> entryEvidences = quartz.get(0).evidence()
        .stream().filter(evidence -> evidence.kind().equals("job_entry_method"))
        .toList();
    assertEquals(1, entryEvidences.size(), quartz.get(0).evidence().toString());
    assertEquals(7, entryEvidences.get(0).line());
  }

  /** Z32: cross-file nested jobs, dotted literal and multi-level depth. */
  @Test
  void quartzCrossFileNestedJobsEmit() throws IOException {
    Path dottedRoot = springRoot("z32a/src/main/java");
    write(dottedRoot, "demo/Outer.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class Outer {
          public static class Inner implements Job {
            public void execute(JobExecutionContext context) throws JobExecutionException { }
          }
        }
        """);
    write(dottedRoot, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            return JobBuilder.newJob(Outer.Inner.class).build();
          }
        }
        """);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(analyze(AnalysisContext.Framework.SPRING_BOOT, dottedRoot, QUARTZ_JOB),
            "demo.Outer$Inner#execute").certainty());

    Path importRoot = springRoot("z32b/src/main/java");
    write(importRoot, "demo/Outer.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class Outer {
          public static class Inner implements Job {
            public void execute(JobExecutionContext context) throws JobExecutionException { }
          }
        }
        """);
    write(importRoot, "app/Config.java", """
        package app;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        import demo.Outer.Inner;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            return JobBuilder.newJob(Inner.class).build();
          }
        }
        """);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(analyze(AnalysisContext.Framework.SPRING_BOOT, importRoot, QUARTZ_JOB),
            "demo.Outer$Inner#execute").certainty());

    Path multiLevelRoot = springRoot("z32c/src/main/java");
    write(multiLevelRoot, "demo/Outer.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class Outer {
          public static class Middle {
            public static class Inner implements Job {
              public void execute(JobExecutionContext context) throws JobExecutionException { }
            }
          }
        }
        """);
    write(multiLevelRoot, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            return JobBuilder.newJob(Outer.Middle.Inner.class).build();
          }
        }
        """);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(analyze(AnalysisContext.Framework.SPRING_BOOT, multiLevelRoot, QUARTZ_JOB),
            "demo.Outer$Middle$Inner#execute").certainty());
  }

  /** Z33: implements (not extends) a lookalike QuartzJobBean interface ⇒ no fact. */
  @Test
  void quartzImplementsLookalikeJobBeanInterfaceIsSuppressed() throws IOException {
    Path root = springRoot("z33/src/main/java");
    write(root, "demo/QuartzJobBean.java", """
        package demo;
        public interface QuartzJobBean {
          void executeInternal(org.quartz.JobExecutionContext context);
        }
        """);
    write(root, "demo/MyJob.java", """
        package demo;
        public class MyJob implements QuartzJobBean {
          public void executeInternal(org.quartz.JobExecutionContext context) { }
        }
        """);
    write(root, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            return JobBuilder.newJob(MyJob.class).build();
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, QUARTZ_JOB);
    assertTrue(quartzEntrypoints(facts).isEmpty(), facts.frameworkFacts().toString());
  }

  /** Z34: comment braces must not shift the method-body delimiter (round-1
   * implementation review, finding 1 — the fabrication and silent-skip
   * directions of the raw-source brace match). */
  @Test
  void quartzCommentBracesDoNotShiftBodyContainment() throws IOException {
    Path fabricationRoot = springRoot("z34a/src/main/java");
    write(fabricationRoot, "demo/MyJob.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyJob implements Job {
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(fabricationRoot, "demo/OtherJob.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class OtherJob implements Job {
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(fabricationRoot, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            // todo { fix the trigger wiring
            return JobBuilder.newJob(MyJob.class).build();
          }
          public JobDetail decoy() {
            return JobBuilder.newJob(OtherJob.class).build();
          }
        }
        """);
    SemanticCallFacts fabrication =
        analyze(AnalysisContext.Framework.SPRING_BOOT, fabricationRoot, QUARTZ_JOB);
    List<SemanticCallFacts.Fact> fabricated = quartzEntrypoints(fabrication);
    assertEquals(1, fabricated.size(), fabrication.frameworkFacts().toString());
    assertEquals("demo.MyJob#execute", fabricated.get(0).callee());

    Path truncationRoot = springRoot("z34b/src/main/java");
    write(truncationRoot, "demo/MyJob.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyJob implements Job {
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(truncationRoot, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            // } do not truncate the body
            return JobBuilder.newJob(MyJob.class).build();
          }
        }
        """);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(analyze(AnalysisContext.Framework.SPRING_BOOT, truncationRoot, QUARTZ_JOB),
            "demo.MyJob#execute").certainty());
  }

  /** Z35: a type-parameter bound's `extends` must not shadow the
   * superclass clause (round-1 implementation review, finding 2). */
  @Test
  void quartzGenericBoundDoesNotShadowSuperclassArm() throws IOException {
    Path root = springRoot("z35/src/main/java");
    write(root, "demo/MyBeanJob.java", """
        package demo;
        import org.springframework.scheduling.quartz.QuartzJobBean;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyBeanJob<T extends Comparable<T>> extends QuartzJobBean {
          protected void executeInternal(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(root, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            return JobBuilder.newJob(MyBeanJob.class).build();
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, QUARTZ_JOB);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(facts, "demo.MyBeanJob#executeInternal").certainty());
    Path nestedBoundRoot = springRoot("z35b/src/main/java");
    write(nestedBoundRoot, "demo/MyBeanJob.java", """
        package demo;
        import org.springframework.scheduling.quartz.QuartzJobBean;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyBeanJob<T extends Map<String, ? extends Number>> extends QuartzJobBean {
          protected void executeInternal(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(nestedBoundRoot, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            return JobBuilder.newJob(MyBeanJob.class).build();
          }
        }
        """);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(analyze(AnalysisContext.Framework.SPRING_BOOT, nestedBoundRoot, QUARTZ_JOB),
            "demo.MyBeanJob#executeInternal").certainty());

    Path wildcardRoot = springRoot("z35c/src/main/java");
    write(wildcardRoot, "demo/MyBeanJob.java", """
        package demo;
        import org.springframework.scheduling.quartz.QuartzJobBean;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyBeanJob<T extends Comparable<? extends MyBeanJob<T>>> extends QuartzJobBean {
          protected void executeInternal(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(wildcardRoot, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            return JobBuilder.newJob(MyBeanJob.class).build();
          }
        }
        """);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(analyze(AnalysisContext.Framework.SPRING_BOOT, wildcardRoot, QUARTZ_JOB),
            "demo.MyBeanJob#executeInternal").certainty());
  }

  /** Z36: a dollar-sign package must not be conflated with the dotted
   * namesake package through the dialect join (the blind replace
   * regression CodeRabbit caught: the fix was silently lost to a
   * checkout during receipt verification because no cell pinned it). */
  @Test
  void quartzDollarPackageIsNotConflatedWithDottedNamesake() throws IOException {
    Path root = springRoot("z36/src/main/java");
    write(root, "demo/jobs/MyJob.java", """
        package demo.jobs;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyJob implements Job {
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(root, "app/Config.java", """
        package app;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        import demo.jobs.MyJob;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            return JobBuilder.newJob(MyJob.class).build();
          }
        }
        """);
    write(root, "demo$jobs/MyJob.java", """
        package demo$jobs;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyJob implements Job {
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, QUARTZ_JOB);
    List<SemanticCallFacts.Fact> quartz = quartzEntrypoints(facts);
    assertEquals(1, quartz.size(), facts.frameworkFacts().toString());
    assertEquals("demo.jobs.MyJob#execute", quartz.get(0).callee());
  }

  /** Z37: a member type named QuartzJobBean shadows the import in the
   * extends clause — the subclass binds to the nested type, not the
   * Spring base (CodeRabbit round 5). */
  @Test
  void quartzMemberQuartzJobBeanShadowsTheImportInExtends() throws IOException {
    Path root = springRoot("z37/src/main/java");
    write(root, "demo/Wrapper.java", """
        package demo;
        import org.springframework.scheduling.quartz.QuartzJobBean;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class Wrapper {
          public static class QuartzJobBean { }
          public static class SubJob extends QuartzJobBean {
            protected void executeInternal(JobExecutionContext context) throws JobExecutionException { }
          }
        }
        """);
    write(root, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            return JobBuilder.newJob(Wrapper.SubJob.class).build();
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, QUARTZ_JOB);
    assertTrue(quartzEntrypoints(facts).isEmpty(), facts.frameworkFacts().toString());
  }

  /** Z38: Unicode and $-prefixed class-literal arguments are legal Java
   * identifiers and must reach the resolver (CodeRabbit round 5). */
  @Test
  void quartzUnicodeClassNameLiteralsEmit() throws IOException {
    Path root = springRoot("z38/src/main/java");
    write(root, "demo/\u03a0Job.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class \u03a0Job implements Job {
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(root, "demo/$Job.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class $Job implements Job {
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(root, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          @Bean
          public JobDetail piJobDetail() {
            return JobBuilder.newJob(\u03a0Job.class).build();
          }
          @Bean
          public JobDetail dollarJobDetail() {
            return JobBuilder.newJob($Job.class).build();
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, QUARTZ_JOB);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(facts, "demo.\u03a0Job#execute").certainty());
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(facts, "demo.$Job#execute").certainty());
  }

  /** Z39: whitespace or a comment between the dot and class is legal
   * Java and must reach the resolver (CodeRabbit round 6, fix A). */
  @Test
  void quartzWhitespaceBeforeClassKeywordEmits() throws IOException {
    Path whitespaceRoot = springRoot("z39a/src/main/java");
    writeQuartzPair(whitespaceRoot, "return JobBuilder.newJob(MyJob. class).build();");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(analyze(AnalysisContext.Framework.SPRING_BOOT, whitespaceRoot, QUARTZ_JOB),
            "demo.MyJob#execute").certainty());

    Path commentRoot = springRoot("z39b/src/main/java");
    writeQuartzPair(commentRoot, "return JobBuilder.newJob(MyJob./* x */class).build();");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(analyze(AnalysisContext.Framework.SPRING_BOOT, commentRoot, QUARTZ_JOB),
            "demo.MyJob#execute").certainty());
  }

  /** Z40: a parameter named JobBuilder shadows the imported receiver
   * type at the call (JLS 6.5) — no fact (CodeRabbit round 6, fix B). */
  @Test
  void quartzParameterNamedJobBuilderShadowsReceiver() throws IOException {
    Path root = springRoot("z40/src/main/java");
    write(root, "demo/MyJob.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyJob implements Job {
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(root, "demo/FakeBuilder.java", """
        package demo;
        public class FakeBuilder {
          public static Object newJob(Class<?> type) { return null; }
        }
        """);
    write(root, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail(FakeBuilder JobBuilder) {
            return (JobDetail) JobBuilder.newJob(MyJob.class);
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, QUARTZ_JOB);
    assertTrue(quartzEntrypoints(facts).isEmpty(), facts.frameworkFacts().toString());
  }

  /** Z40b: a local variable named JobBuilder shadows the receiver. */
  @Test
  void quartzLocalNamedJobBuilderShadowsReceiver() throws IOException {
    Path root = springRoot("z40b/src/main/java");
    write(root, "demo/MyJob.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyJob implements Job {
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(root, "demo/FakeBuilder.java", """
        package demo;
        public class FakeBuilder {
          public static Object newJob(Class<?> type) { return null; }
        }
        """);
    write(root, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            FakeBuilder JobBuilder = new FakeBuilder();
            return (JobDetail) JobBuilder.newJob(MyJob.class);
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, QUARTZ_JOB);
    assertTrue(quartzEntrypoints(facts).isEmpty(), facts.frameworkFacts().toString());
  }

  /**
   * Z40d (#159 P2.15 post-implementation review MAJOR): a LOCAL CLASS
   * named JobBuilder declared in the SAME @Bean method's body — the
   * receiver call site lives INSIDE the method, where a local class IS
   * in scope (JLS 6.3) and binds the simple spelling (javac-probed: the
   * call resolves to the local class and no quartz registration
   * exists). The P2.15 F2 local filter in the shared
   * memberTypeShadowsImport covers CLASS-LEVEL sites only; the
   * method-body site needs the positional guard
   * (localRegistrarTypeInMethodBody) — without it the post-F2 code
   * FABRICATED a spring-quartz-job fact for this shape (the
   * reviewer's first-hand causality run: reverting only the filter
   * made the shape decline again).
   */
  @Test
  void quartzLocalClassJobBuilderShadowsReceiver() throws IOException {
    Path root = springRoot("z40d/src/main/java");
    write(root, "demo/MyJob.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyJob implements Job {
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(root, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            class JobBuilder {
              static Object newJob(String ignored) { return null; }
            }
            return (JobDetail) JobBuilder.newJob(MyJob.class);
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, QUARTZ_JOB);
    assertTrue(quartzEntrypoints(facts).isEmpty(),
        "a same-method local class shadows the receiver at the call "
            + "site — no quartz registration; facts: "
            + facts.frameworkFacts());
  }

  /**
   * Z40e (#159 P2.15 post-implementation round 2, MAJOR — the
   * INHERITED-MEMBER axis at the receiver site): `Config extends Base`
   * with `Base` (a selected sibling file) declaring a member
   * `JobBuilder`; the canonical `import org.quartz.JobBuilder` is
   * shadowed at the call by the member INHERITED into the declaring
   * type (JLS 6.4.1/6.3 — javac-probed: the call cannot compile
   * against the inherited member's shape, so no quartz registration
   * exists). Pre-fold the adapter FABRICATED a spring-quartz-job fact.
   */
  @Test
  void quartzInheritedJobBuilderShadowsReceiver() throws IOException {
    Path root = springRoot("z40e/src/main/java");
    write(root, "demo/MyJob.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyJob implements Job {
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(root, "demo/Base.java", """
        package demo;
        public class Base {
          public static class JobBuilder {
            public static Object newJob(String ignored) { return null; }
          }
        }
        """);
    write(root, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config extends Base {
          @Bean
          public JobDetail myJobDetail2() {
            return (JobDetail) JobBuilder.newJob(MyJob.class);
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, QUARTZ_JOB);
    assertTrue(quartzEntrypoints(facts).isEmpty(),
        "the member inherited into the declaring type shadows the "
            + "canonical import at the method-body call site — no "
            + "quartz registration; facts: " + facts.frameworkFacts());
  }

  /**
   * Z40f (#159 P2.15 post-implementation round 2, MAJOR — the
   * inherited-member axis at ARM B): `Outer extends Super` with
   * `Super` declaring a member `QuartzJobBean`; the nested
   * `SubJob extends QuartzJobBean` binds the simple spelling to the
   * member INHERITED into Outer (javac-probed: the @Override fails —
   * the clause never reaches the Spring base), so arm B must decline.
   * Pre-fold the adapter FABRICATED a spring-quartz-job fact for
   * `demo.Outer$SubJob#executeInternal`.
   */
  @Test
  void quartzInheritedQuartzJobBeanShadowsArmB() throws IOException {
    Path root = springRoot("z40f/src/main/java");
    write(root, "demo/Super2.java", """
        package demo;
        public class Super2 {
          public static class QuartzJobBean { }
        }
        """);
    write(root, "demo/Outer.java", """
        package demo;
        import org.springframework.scheduling.quartz.QuartzJobBean;
        public class Outer extends Super2 {
          public static class SubJob extends QuartzJobBean {
            @Override
            protected void executeInternal(org.quartz.JobExecutionContext context) {
            }
          }
        }
        """);
    write(root, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            return (JobDetail) JobBuilder.newJob(Outer.SubJob.class).build();
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, QUARTZ_JOB);
    assertTrue(quartzEntrypoints(facts).isEmpty(),
        "the member inherited into the enclosing type shadows the "
            + "canonical import at the extends clause — arm B declines; "
            + "facts: " + facts.frameworkFacts());
  }

  /** Z40c: a field named JobBuilder on the component shadows the receiver. */
  @Test
  void quartzFieldNamedJobBuilderShadowsReceiver() throws IOException {
    Path root = springRoot("z40c/src/main/java");
    write(root, "demo/MyJob.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyJob implements Job {
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(root, "demo/FakeBuilder.java", """
        package demo;
        public class FakeBuilder {
          public static Object newJob(Class<?> type) { return null; }
        }
        """);
    write(root, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          private final FakeBuilder JobBuilder = new FakeBuilder();
          @Bean
          public JobDetail myJobDetail() {
            return (JobDetail) JobBuilder.newJob(MyJob.class);
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, QUARTZ_JOB);
    assertTrue(quartzEntrypoints(facts).isEmpty(), facts.frameworkFacts().toString());
  }

  /** Z40d: emit pins (differently-named binding, sibling-method local)
   * and the conservative anonymous/local-class declines. */
  @Test
  void quartzReceiverBindingScopesAndAnonymousBodies() throws IOException {
    Path differentlyNamedRoot = springRoot("z40d1/src/main/java");
    write(differentlyNamedRoot, "demo/MyJob.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyJob implements Job {
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(differentlyNamedRoot, "demo/FakeBuilder.java", """
        package demo;
        public class FakeBuilder {
          public static Object newJob(Class<?> type) { return null; }
        }
        """);
    write(differentlyNamedRoot, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            FakeBuilder builder = new FakeBuilder();
            return (JobDetail) JobBuilder.newJob(MyJob.class);
          }
        }
        """);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(analyze(
                AnalysisContext.Framework.SPRING_BOOT, differentlyNamedRoot, QUARTZ_JOB),
            "demo.MyJob#execute").certainty());

    Path siblingLocalRoot = springRoot("z40d2/src/main/java");
    write(siblingLocalRoot, "demo/MyJob.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyJob implements Job {
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(siblingLocalRoot, "demo/FakeBuilder.java", """
        package demo;
        public class FakeBuilder {
          public static Object newJob(Class<?> type) { return null; }
        }
        """);
    write(siblingLocalRoot, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          private void unrelated() {
            FakeBuilder JobBuilder = new FakeBuilder();
            JobBuilder.newJob(MyJob.class);
          }
          @Bean
          public JobDetail myJobDetail() {
            return JobBuilder.newJob(MyJob.class).build();
          }
        }
        """);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(analyze(
                AnalysisContext.Framework.SPRING_BOOT, siblingLocalRoot, QUARTZ_JOB),
            "demo.MyJob#execute").certainty());

    Path lambdaBodyRoot = springRoot("z40d5/src/main/java");
    write(lambdaBodyRoot, "demo/MyJob.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyJob implements Job {
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(lambdaBodyRoot, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        import java.util.function.Supplier;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            Supplier<JobDetail> registrar =
                () -> JobBuilder.newJob(MyJob.class).build();
            return registrar.get();
          }
        }
        """);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(analyze(
                AnalysisContext.Framework.SPRING_BOOT, lambdaBodyRoot, QUARTZ_JOB),
            "demo.MyJob#execute").certainty());

    Path anonymousRoot = springRoot("z40d3/src/main/java");
    write(anonymousRoot, "demo/MyJob.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyJob implements Job {
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(anonymousRoot, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            Runnable registrar = new Runnable() {
              public void run() {
                JobBuilder.newJob(MyJob.class).build();
              }
            };
            registrar.run();
            return null;
          }
        }
        """);
    assertTrue(quartzEntrypoints(analyze(
        AnalysisContext.Framework.SPRING_BOOT, anonymousRoot, QUARTZ_JOB)).isEmpty());

    Path localClassRoot = springRoot("z40d4/src/main/java");
    write(localClassRoot, "demo/MyJob.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyJob implements Job {
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(localClassRoot, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            class Registrar {
              void run() {
                JobBuilder.newJob(MyJob.class).build();
              }
            }
            new Registrar().run();
            return null;
          }
        }
        """);
    assertTrue(quartzEntrypoints(analyze(
        AnalysisContext.Framework.SPRING_BOOT, localClassRoot, QUARTZ_JOB)).isEmpty());
  }

  /** Z41: a bare instanceof type test is not a variable declaration —
   * `candidate instanceof JobBuilder` must not trip the binding check
   * (CodeRabbit round 7; the round-6 guard regressed this registrar). */
  @Test
  void quartzInstanceofTypeTestDoesNotShadowReceiver() throws IOException {
    Path root = springRoot("z41/src/main/java");
    write(root, "demo/MyJob.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyJob implements Job {
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(root, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail(Object candidate) {
            if (candidate instanceof JobBuilder) {
              return null;
            }
            return JobBuilder.newJob(MyJob.class).build();
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, QUARTZ_JOB);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(facts, "demo.MyJob#execute").certainty());
  }

  // === RED_159: K-cells for the Quarkus bean-arm kind gate (issue #159
  // residual item 1; PLAN-159) ===

  /**
   * K1: abstract class + @ApplicationScoped with BOTH an instance and a
   * static @Scheduled sibling, top-level and abstract static-nested ⇒
   * instance methods decline (Quarkus SchedulerProcessor build error),
   * static siblings still emit (raw-index arm). Same-class pairwise pin:
   * the fix must not let a per-class shortcut decline the static sibling.
   */
  @Test
  void k1AbstractBeanScheduledInstanceDeclinesStaticEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k1/src/main/java");
    write(root, "demo/AbstractScheduled.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import io.quarkus.scheduler.Scheduled;
        @ApplicationScoped
        public abstract class AbstractScheduled {
          @Scheduled(every = "5s")
          public void instanceTick() { }
          @Scheduled(every = "5s")
          public static void staticTick() { }
        }
        """);
    write(root, "demo/Nesting.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import io.quarkus.scheduler.Scheduled;
        public class Nesting {
          @ApplicationScoped
          public abstract static class Nested {
            @Scheduled(every = "5s")
            public void nestedInstanceTick() { }
            @Scheduled(every = "5s")
            public static void nestedStaticTick() { }
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_SCHEDULER);
    assertTrue(facts.frameworkFacts().stream()
        .filter(f -> f.relationshipType().equals("framework_entrypoint"))
        .filter(f -> f.callee().contains("instanceTick") || f.callee().contains("nestedInstanceTick"))
        .toList().isEmpty(),
        "non-static @Scheduled on abstract classes is a Quarkus build error; "
            + "facts: " + facts.frameworkFacts());
    assertEquals(1, entrypoints(facts, "demo.AbstractScheduled#staticTick").size(),
        "the static sibling emits through the raw-index arm; facts: "
            + facts.frameworkFacts());
    assertEquals(1, entrypoints(facts, "demo.Nesting$Nested#nestedStaticTick").size(),
        "the nested static sibling emits through the raw-index arm; facts: "
            + facts.frameworkFacts());
  }

  /** K2: enum + @ApplicationScoped + instance @Scheduled ⇒ no fact (Arc excludes enums). */
  @Test
  void k2EnumBeanScheduledDeclined() throws IOException {
    Path root = quarkusRoot("quarkus-k2/src/main/java");
    write(root, "demo/EnumScheduled.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import io.quarkus.scheduler.Scheduled;
        @ApplicationScoped
        public enum EnumScheduled {
          ;
          @Scheduled(every = "5s")
          public void enumTick() { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_SCHEDULER);
    assertTrue(facts.frameworkFacts().stream()
        .filter(f -> f.relationshipType().equals("framework_entrypoint"))
        .filter(f -> f.callee().contains("enumTick"))
        .toList().isEmpty(),
        "Arc excludes enums from bean candidates; the bean arm must not "
            + "promote them; facts: " + facts.frameworkFacts());
  }

  /** K3: abstract class + @ApplicationScoped + @Observes ⇒ no fact (Arc rejects abstract bean classes). */
  @Test
  void k3AbstractBeanObservesDeclined() throws IOException {
    Path root = quarkusRoot("quarkus-k3/src/main/java");
    write(root, "demo/AbstractObserver.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class AbstractObserver {
          void onEvent(@Observes String event) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertTrue(facts.frameworkFacts().stream()
        .filter(f -> f.relationshipType().equals("framework_entrypoint"))
        .filter(f -> f.callee().contains("AbstractObserver"))
        .toList().isEmpty(),
        "Arc never makes an abstract class a bean class; the observer never "
            + "registers; facts: " + facts.frameworkFacts());
  }

  /** K4: enum + @ApplicationScoped + @Observes ⇒ no fact (Arc excludes enums). */
  @Test
  void k4EnumBeanObservesDeclined() throws IOException {
    Path root = quarkusRoot("quarkus-k4/src/main/java");
    write(root, "demo/EnumObserver.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public enum EnumObserver {
          ;
          void onEvent(@Observes String event) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertTrue(facts.frameworkFacts().stream()
        .filter(f -> f.relationshipType().equals("framework_entrypoint"))
        .filter(f -> f.callee().contains("EnumObserver"))
        .toList().isEmpty(),
        "Arc excludes enums from bean candidates; facts: "
            + facts.frameworkFacts());
  }

  /** K5 (pin): concrete @ApplicationScoped + instance @Scheduled ⇒ emits (Q6 shape at the new call site). */
  @Test
  void k5ConcreteBeanScheduledEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k5/src/main/java");
    write(root, "demo/ConcreteScheduled.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import io.quarkus.scheduler.Scheduled;
        @ApplicationScoped
        public class ConcreteScheduled {
          @Scheduled(every = "5s")
          public void tick() { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_SCHEDULER);
    assertEquals(1, entrypoints(facts, "demo.ConcreteScheduled#tick").size(),
        "the bean arm keeps promoting concrete bean classes; facts: "
            + facts.frameworkFacts());
  }

  /** K6 (pin): abstract @ApplicationScoped + STATIC @Scheduled ⇒ emits (raw-index arm). */
  @Test
  void k6AbstractBeanStaticScheduledEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k6/src/main/java");
    write(root, "demo/AbstractStatic.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import io.quarkus.scheduler.Scheduled;
        @ApplicationScoped
        public abstract class AbstractStatic {
          @Scheduled(every = "5s")
          public static void tick() { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_SCHEDULER);
    assertEquals(1, entrypoints(facts, "demo.AbstractStatic#tick").size(),
        "static @Scheduled methods are collected from the raw index with no "
            + "declaring-type filter; facts: " + facts.frameworkFacts());
  }

  /**
   * K7 (pin, behavior only): Spring abstract @Component superclass with an
   * instance @Scheduled method and a concrete @Component subclass ⇒ emits.
   * The scanner never consults the subclass (same code path as K7b); the
   * template-shape derivation rests on the cited Spring sources.
   */
  @Test
  void k7SpringAbstractComponentWithSubclassEmits() throws IOException {
    Path root = springRoot("spring-k7/src/main/java");
    write(root, "demo/AbstractJob.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.scheduling.annotation.Scheduled;
        @Component
        public abstract class AbstractJob {
          @Scheduled(fixedRate = 5000)
          public void runJob() { }
        }
        """);
    write(root, "demo/ConcreteJob.java", """
        package demo;
        import org.springframework.stereotype.Component;
        @Component
        public class ConcreteJob extends AbstractJob { }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, SPRING_SCHEDULING);
    assertEquals(1, entrypoints(facts, "demo.AbstractJob#runJob").size(),
        "the Spring bean arm is unchanged by #159; facts: "
            + facts.frameworkFacts());
  }

  /**
   * K7b (pin): Spring abstract @Component superclass alone (no subclass in
   * the fixture) ⇒ still emits — the PRESERVED pre-existing Spring-side
   * over-approximation (component scan excludes abstract classes, so this
   * shape has no bean). Not a derived root; kept because the Spring arm is
   * out of scope for item 1.
   */
  @Test
  void k7bSpringAbstractComponentAloneStillEmits() throws IOException {
    Path root = springRoot("spring-k7b/src/main/java");
    write(root, "demo/AloneAbstractJob.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.scheduling.annotation.Scheduled;
        @Component
        public abstract class AloneAbstractJob {
          @Scheduled(fixedRate = 5000)
          public void runJob() { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, SPRING_SCHEDULING);
    assertEquals(1, entrypoints(facts, "demo.AloneAbstractJob#runJob").size(),
        "preserved pre-existing over-approximation, pinned as-is; facts: "
            + facts.frameworkFacts());
  }

  /** K8 (pin): concrete @ApplicationScoped + @Observes ⇒ emits (Q1 shape at the new call site). */
  @Test
  void k8ConcreteBeanObservesEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k8/src/main/java");
    write(root, "demo/ConcreteObserver.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public class ConcreteObserver {
          void onEvent(@Observes String event) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(1, entrypoints(facts, "demo.ConcreteObserver#onEvent").size(),
        "the bean arm keeps promoting concrete bean classes; facts: "
            + facts.frameworkFacts());
  }

  /**
   * K9 (pin): concrete @ApplicationScoped class whose body declares an
   * abstract method + instance @Scheduled ⇒ emits. The abstract filter
   * reads the type declaration prefix, not the body (E36 primitive, new
   * call site). The fixture is deliberately non-compilable Java — it feeds
   * the source scanner, not javac.
   */
  @Test
  void k9ConcreteClassWithAbstractMethodBodyEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k9/src/main/java");
    write(root, "demo/MixedShape.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import io.quarkus.scheduler.Scheduled;
        @ApplicationScoped
        public class MixedShape {
          @Scheduled(every = "5s")
          public void tick() { }
          public abstract void otherHook();
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_SCHEDULER);
    assertEquals(1, entrypoints(facts, "demo.MixedShape#tick").size(),
        "the abstract filter reads the type declaration prefix, not the "
            + "body; facts: " + facts.frameworkFacts());
  }

  /**
   * K10 (#159 item 1R, REWRITTEN — the sanctioned inversion): a
   * NON-STATIC member class with `@ApplicationScoped` + instance
   * `@Scheduled` ⇒ NO fact. Arc candidate filtering skips non-static
   * inner classes before bean-defining-annotation discovery
   * (RESOLUTION-159 F2 receipt, arc-processor 3.40.1 javap:
   * NestingType.INNER + !static), so the pre-fix emission through the
   * bean arm was a fabrication. K10 previously pinned the emission
   * ("STILL EMITS") to keep the residual visible pending this fix;
   * Part 2's candidate-predicate unification (PLAN-159 P2.2b) inverts
   * the pin.
   */
  @Test
  void k10InnerMemberBeanScheduledDeclined() throws IOException {
    Path root = quarkusRoot("quarkus-k10/src/main/java");
    write(root, "demo/InnerBeanScheduled.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import io.quarkus.scheduler.Scheduled;
        public class InnerBeanScheduled {
          @ApplicationScoped
          public class Inner {
            @Scheduled(every = "5s")
            public void innerTick() { }
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_SCHEDULER);
    assertEquals(0, entrypoints(facts, "demo.InnerBeanScheduled$Inner#innerTick").size(),
        "a non-static member class is never an Arc bean candidate (#159 "
            + "item 1R, fixed); facts: " + facts.frameworkFacts());
  }

  /** K11 (pin): record + @ApplicationScoped + @Observes ⇒ emits (record kind passes the bean arm). */
  @Test
  void k11RecordBeanObservesEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k11/src/main/java");
    write(root, "demo/RecordObserver.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public record RecordObserver(String name) {
          void onEvent(@Observes String event) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(1, entrypoints(facts, "demo.RecordObserver#onEvent").size(),
        "records are Arc bean-candidate kinds; facts: "
            + facts.frameworkFacts());
  }

  /** K12 (pin): enum + STATIC @Scheduled ⇒ emits (raw-index arm, per-kind pin). */
  @Test
  void k12EnumStaticScheduledEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k12/src/main/java");
    write(root, "demo/EnumStatic.java", """
        package demo;
        import io.quarkus.scheduler.Scheduled;
        public enum EnumStatic {
          ;
          @Scheduled(every = "5s")
          public static void tick() { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_SCHEDULER);
    assertEquals(1, entrypoints(facts, "demo.EnumStatic#tick").size(),
        "static @Scheduled methods emit for ANY declared type; facts: "
            + facts.frameworkFacts());
  }

  /**
   * K13 (behavior pin): LOCAL class + @ApplicationScoped + instance
   * @Scheduled ⇒ no fact. The decline is cdiBeanDeclared's isLocalType
   * filter (the cell cannot distinguish helper-pass from helper-decline;
   * E17b/E22b locals are unannotated and decline on the annotation check).
   */
  @Test
  void k13LocalBeanScheduledDeclined() throws IOException {
    Path root = quarkusRoot("quarkus-k13/src/main/java");
    write(root, "demo/LocalHolder.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import io.quarkus.scheduler.Scheduled;
        public class LocalHolder {
          public void holder() {
            @ApplicationScoped
            class Local {
              @Scheduled(every = "5s")
              public void localTick() { }
            }
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_SCHEDULER);
    assertTrue(facts.frameworkFacts().stream()
        .filter(f -> f.relationshipType().equals("framework_entrypoint"))
        .filter(f -> f.callee().contains("localTick"))
        .toList().isEmpty(),
        "local classes cannot be CDI bean classes; facts: "
            + facts.frameworkFacts());
  }

  /**
   * K14 (pin): the token "abstract" inside an annotation argument and a
   * javadoc comment on a concrete bean class must not trip the abstract
   * filter (hasModifier masks annotation arguments and strips comments).
   * The @Scheduled assertion alone could pass through the
   * isArcBeanClassShape disjunct of Gate.BEAN_OR_DECLARED_STATIC (CodeRabbit
   * round 1), so the fixture also declares an @Observes method asserted via
   * observer metadata — Gate.BEAN has no shape fallback and exercises the
   * new helper directly.
   */
  @Test
  void k14AbstractTokenInArgumentAndJavadocEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k14/src/main/java");
    write(root, "demo/TokenBoundary.java", """
        package demo;
        import jakarta.annotation.security.RolesAllowed;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        import io.quarkus.scheduler.Scheduled;
        /** Scheduling of the abstract kind. */
        @RolesAllowed("abstract")
        @ApplicationScoped
        public class TokenBoundary {
          @Scheduled(every = "5s")
          public void tick() { }
          void onEvent(@Observes String event) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_SCHEDULER);
    assertEquals(1, entrypoints(facts, "demo.TokenBoundary#tick").size(),
        "the abstract filter reads modifiers only, not annotation arguments "
            + "or comments; facts: " + facts.frameworkFacts());
    SemanticCallFacts observerFacts =
        analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(1, entrypoints(observerFacts, "demo.TokenBoundary#onEvent").size(),
        "the observer arm has no shape fallback, so this assertion exercises "
            + "the new helper directly; facts: " + observerFacts.frameworkFacts());
  }

  /**
   * K16 (restored, #172): abstract {@code @ApplicationScoped} base with an
   * {@code @Observes} method AND a concrete {@code @ApplicationScoped}
   * subclass ⇒ the base's method EMITS, base-attributed. ArC 3.40.1
   * registers the inherited observer for the subclass bean
   * (BeanDeployment.findBeans walks the superclass chain and adds the
   * method to the observer map before the declaring-class abstract
   * check — javap receipts in RESOLUTION-159/#172). Attribution decision
   * (PLAN-172 §2): the callee names the DECLARING base — the method
   * declaration exists only there, and a subclass-attributed callee would
   * name a member with no declaration site. The registering subclass
   * bean is gate provenance the bounded fact shape does not carry.
   */
  @Test
  void k16InheritedObserverOnAbstractScopedBaseEmitted() throws IOException {
    Path root = quarkusRoot("quarkus-k16/src/main/java");
    write(root, "demo/AbstractBase.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class AbstractBase {
          void onBaseEvent(@Observes String event) { }
        }
        """);
    write(root, "demo/ConcreteChild.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class ConcreteChild extends AbstractBase { }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    SemanticCallFacts.Fact fact = entrypoint(facts, "demo.AbstractBase#onBaseEvent");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, fact.certainty(),
        "the observer family is observed; facts: " + facts.frameworkFacts());
    assertEquals("cdi-observer-method", fact.modelRule(),
        "the shared observer emission path; facts: " + facts.frameworkFacts());
    assertEquals("CDI event dispatcher", fact.caller(),
        "the shared observer emission path; facts: " + facts.frameworkFacts());
    assertTrue(fact.evidence().stream()
        .anyMatch(evidence -> evidence.kind().equals("observer_parameter_annotation")),
        "the evidence stays anchored on the base's declaration; facts: "
            + facts.frameworkFacts());
    assertTrue(entrypoints(facts, "demo.ConcreteChild#onBaseEvent").isEmpty(),
        "base-declared attribution (#172 PLAN §2): no subclass-attributed "
            + "fact; facts: " + facts.frameworkFacts());
  }

  /**
   * K17 (mechanism-awareness, CRITICAL, #172): the inherited-observer
   * restoration must NOT leak into the @Scheduled scan. A non-static
   * {@code @Scheduled} on an abstract class is a guaranteed Quarkus build
   * failure (SchedulerProcessor.collectScheduledMethods throws, subclass
   * or not) — there is no real root to lose, so the scheduled scan keeps
   * declining the same shape the observer scan now restores.
   */
  @Test
  void k17InheritedObserverBaseScheduledStillDeclined() throws IOException {
    Path root = quarkusRoot("quarkus-k17/src/main/java");
    write(root, "demo/AbstractBase.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        import io.quarkus.scheduler.Scheduled;
        @ApplicationScoped
        public abstract class AbstractBase {
          void onBaseEvent(@Observes String event) { }
          @Scheduled(every = "5s")
          void tick() { }
        }
        """);
    write(root, "demo/ConcreteChild.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class ConcreteChild extends AbstractBase { }
        """);

    SemanticCallFacts observerFacts =
        analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(1,
        entrypoints(observerFacts, "demo.AbstractBase#onBaseEvent").size(),
        "the observer side of the same fixture restores; facts: "
            + observerFacts.frameworkFacts());
    SemanticCallFacts scheduledFacts =
        analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_SCHEDULER);
    assertTrue(scheduledFacts.frameworkFacts().stream()
        .filter(f -> f.relationshipType().equals("framework_entrypoint"))
        .filter(f -> f.callee().endsWith("#tick"))
        .toList().isEmpty(),
        "the inheritedObserverSignatures channel reaches only the "
            + "@Observes scan (the scheduled scan passes an empty "
            + "witness map and evidence set); "
            + "facts: " + scheduledFacts.frameworkFacts());
  }

  /**
   * K18 (#172 boundary, CodeRabbit round): un-annotated base + annotated
   * concrete subclass ⇒ declined — a BOUNDED FALSE DECLINE. ArC 3.40.1
   * non-strict discovery can promote the plain subclass to a bean via
   * the inherited observer itself (BeanDeployment adds the concrete
   * class without its own bean-defining annotation), so the observer
   * CAN be registered; the bounded model requires local annotation
   * evidence or auto-add-scope membership for the subclass (condition
   * 4b) and abstains. The un-annotated-base and plain-subclass shapes
   * both belong to the #84/#94 inheritance-following family.
   */
  @Test
  void k18InheritedObserverPlainSubclassDeclined() throws IOException {
    Path root = quarkusRoot("quarkus-k18/src/main/java");
    write(root, "demo/AbstractBase.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class AbstractBase {
          void onBaseEvent(@Observes String event) { }
        }
        """);
    write(root, "demo/PlainChild.java", """
        package demo;
        public class PlainChild extends AbstractBase { }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertTrue(entrypoints(facts, "demo.AbstractBase#onBaseEvent").isEmpty(),
        "the bounded model has no local bean evidence for the plain "
            + "subclass (a documented false decline: ArC non-strict "
            + "discovery can promote it via the inherited observer "
            + "itself — #84/#94 family); facts: " + facts.frameworkFacts());
  }

  /**
   * K19 (#172): ABSTRACT bean-annotated subclass (single level) ⇒
   * declined — the only single-level subclass is not an Arc bean
   * candidate (the unified isQuarkusBeanCandidateDeclared rejects
   * abstract since #159 Part 2; the former kind-only helper
   * isArcBeanKindDeclaredType was deleted).
   */
  @Test
  void k19InheritedObserverAbstractSubclassDeclined() throws IOException {
    Path root = quarkusRoot("quarkus-k19/src/main/java");
    write(root, "demo/AbstractBase.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class AbstractBase {
          void onBaseEvent(@Observes String event) { }
        }
        """);
    write(root, "demo/MiddleChild.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public abstract class MiddleChild extends AbstractBase { }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertTrue(entrypoints(facts, "demo.AbstractBase#onBaseEvent").isEmpty(),
        "an abstract subclass is not a bean; the multi-level chain is a "
            + "documented residual (PLAN-172 §6.1); facts: "
            + facts.frameworkFacts());
  }

  /**
   * K20 (#172, circularity + multi-level): leaf concrete annotated ←
   * middle abstract annotated ← top abstract annotated, @Observes on BOTH
   * the middle and the top. The MIDDLE emits (the leaf is its
   * single-level concrete subclass bean — the sanctioned shape,
   * ArC-faithful); the TOP declines (its only single-level subclass is
   * the abstract middle). The dual-method fixture also pins the
   * non-circular evaluation: the middle's channel membership must not
   * become bean evidence for the top.
   */
  @Test
  void k20InheritedObserverChainMiddleEmitsTopDeclined() throws IOException {
    Path root = quarkusRoot("quarkus-k20/src/main/java");
    write(root, "demo/TopBase.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class TopBase {
          void onTopEvent(@Observes String event) { }
        }
        """);
    write(root, "demo/MiddleBase.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class MiddleBase extends TopBase {
          void onMiddleEvent(@Observes String event) { }
        }
        """);
    write(root, "demo/LeafChild.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class LeafChild extends MiddleBase { }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(1, entrypoints(facts, "demo.MiddleBase#onMiddleEvent").size(),
        "the middle's subclass linkage is single-level and sanctioned; "
            + "facts: " + facts.frameworkFacts());
    assertTrue(entrypoints(facts, "demo.TopBase#onTopEvent").isEmpty(),
        "the top is two levels up — its only single-level subclass is the "
            + "abstract middle, and the bases set must not feed itself "
            + "(non-circular condition 4b); facts: " + facts.frameworkFacts());
  }

  /**
   * K21 (#172): cross-package single-type import with a generic extends
   * argument ⇒ emits; {@code typeNames} strips the generic argument at
   * this seam (pinned here).
   */
  @Test
  void k21InheritedObserverSingleTypeImportWithGenericEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k21/src/main/java");
    write(root, "base/AbstractBase.java", """
        package base;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class AbstractBase<T> {
          void onBaseEvent(@Observes String event) { }
        }
        """);
    write(root, "demo/ConcreteChild.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import base.AbstractBase;
        @ApplicationScoped
        public class ConcreteChild extends AbstractBase<String> { }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(1, entrypoints(facts, "base.AbstractBase#onBaseEvent").size(),
        "single-type import resolves the extends clause (JLS 6.4.1); "
            + "facts: " + facts.frameworkFacts());
  }

  /**
   * K22 (#172): cross-package on-demand import ⇒ emits (the weakest
   * import form still resolves when unambiguous).
   */
  @Test
  void k22InheritedObserverOnDemandImportEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k22/src/main/java");
    write(root, "base/AbstractBase.java", """
        package base;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class AbstractBase {
          void onBaseEvent(@Observes String event) { }
        }
        """);
    write(root, "demo/ConcreteChild.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import base.*;
        @ApplicationScoped
        public class ConcreteChild extends AbstractBase { }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(1, entrypoints(facts, "base.AbstractBase#onBaseEvent").size(),
        "on-demand import resolves the extends clause when unique; "
            + "facts: " + facts.frameworkFacts());
  }

  /**
   * K23 (#172): package-qualified extends clause, no import ⇒ emits.
   */
  @Test
  void k23InheritedObserverQualifiedExtendsEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k23/src/main/java");
    write(root, "base/AbstractBase.java", """
        package base;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class AbstractBase {
          void onBaseEvent(@Observes String event) { }
        }
        """);
    write(root, "demo/ConcreteChild.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class ConcreteChild extends base.AbstractBase { }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(1, entrypoints(facts, "base.AbstractBase#onBaseEvent").size(),
        "a qualified superclass spelling resolves without an import; "
            + "facts: " + facts.frameworkFacts());
  }

  /**
   * K24 (#172): single-type import BEATS a same-package namesake base
   * (JLS 6.4.1: single-type import &gt; same-package other-CU). The
   * imported base emits; the same-package namesake — which no subclass
   * extends — is not promoted.
   */
  @Test
  void k24InheritedObserverImportBeatsSamePackageNamesake() throws IOException {
    Path root = quarkusRoot("quarkus-k24/src/main/java");
    write(root, "demo/AbstractBase.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class AbstractBase {
          void onDemoEvent(@Observes String event) { }
        }
        """);
    write(root, "base/AbstractBase.java", """
        package base;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class AbstractBase {
          void onBaseEvent(@Observes String event) { }
        }
        """);
    write(root, "demo/ConcreteChild.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import base.AbstractBase;
        @ApplicationScoped
        public class ConcreteChild extends AbstractBase { }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(1, entrypoints(facts, "base.AbstractBase#onBaseEvent").size(),
        "the single-type import wins the extends-clause binding; facts: "
            + facts.frameworkFacts());
    assertTrue(entrypoints(facts, "demo.AbstractBase#onDemoEvent").isEmpty(),
        "the same-package namesake is not the resolved superclass and is "
            + "not promoted; facts: " + facts.frameworkFacts());
  }

  /**
   * K25 (#172): a nested subclass whose enclosing type declares a member
   * type with the base's simple name (shadows the import, JLS 6.4.1)
   * ⇒ declined. The shadowing member type is deliberately a plain
   * NON-qualifying class — the pin guards the binding rule, not a
   * real-root loss.
   */
  @Test
  void k25InheritedObserverMemberTypeShadowsImportDeclined() throws IOException {
    Path root = quarkusRoot("quarkus-k25/src/main/java");
    write(root, "base/AbstractBase.java", """
        package base;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class AbstractBase {
          void onBaseEvent(@Observes String event) { }
        }
        """);
    write(root, "demo/Outer.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import base.AbstractBase;
        public class Outer {
          /** A plain namesake, not a bean. */
          public static class AbstractBase { }
          @ApplicationScoped
          public static class NestedChild extends AbstractBase { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertTrue(entrypoints(facts, "base.AbstractBase#onBaseEvent").isEmpty(),
        "the simple spelling binds to the in-scope member type before "
            + "the import (memberTypeShadowsImport guard); facts: "
            + facts.frameworkFacts());
  }

  /**
   * K26 (#172): the SUBCLASS is unscoped and qualifies through the
   * VertxProcessor auto-add-scope promotion (a canonical @ConsumeEvent
   * method); the BASE carries @ApplicationScoped and uses the javax
   * @Observes spelling ⇒ emits.
   */
  @Test
  void k26InheritedObserverConsumeEventSubclassEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k26/src/main/java");
    write(root, "demo/AbstractBase.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import javax.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class AbstractBase {
          void onBaseEvent(@Observes String event) { }
        }
        """);
    write(root, "demo/ConsumeChild.java", """
        package demo;
        import io.quarkus.vertx.ConsumeEvent;
        public class ConsumeChild extends AbstractBase {
          @ConsumeEvent("channel")
          void onMessage(String message) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(1, entrypoints(facts, "demo.AbstractBase#onBaseEvent").size(),
        "the auto-add-scope promotion is bean evidence for the subclass "
            + "(un-widened set, condition 4b); facts: " + facts.frameworkFacts());
  }

  /**
   * K27 (#172 boundary): un-annotated base + annotated concrete subclass
   * ⇒ declined. The common real-world shape was never covered pre-#159
   * and belongs to the #84/#94 inheritance-following umbrella; #172
   * restores only the annotated-base shape #159 accidentally lost.
   */
  @Test
  void k27InheritedObserverUnannotatedBaseDeclined() throws IOException {
    Path root = quarkusRoot("quarkus-k27/src/main/java");
    write(root, "demo/PlainBase.java", """
        package demo;
        import jakarta.enterprise.event.Observes;
        public abstract class PlainBase {
          void onBaseEvent(@Observes String event) { }
        }
        """);
    write(root, "demo/ConcreteChild.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class ConcreteChild extends PlainBase { }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertTrue(entrypoints(facts, "demo.PlainBase#onBaseEvent").isEmpty(),
        "condition 2 requires the base itself to carry a bean-defining "
            + "annotation (#84/#94 family boundary); facts: "
            + facts.frameworkFacts());
  }

  /**
   * K28 (#172): extends clause referencing a type outside the selected
   * files ⇒ declined. CodeRabbit round on #172: the fixture now includes
   * a SELECTED qualifying base ({@code base.AbstractBase}) that the child
   * does NOT extend — the child's qualified {@code other.AbstractBase}
   * clause resolves to no selected file, so the selected base keeps no
   * subclass and the decline is attributable to the unresolvable clause,
   * not to the absence of any base (the pre-fix fixture was vacuous).
   */
  @Test
  void k28InheritedObserverSuperclassOutsideSelectionDeclined() throws IOException {
    Path root = quarkusRoot("quarkus-k28/src/main/java");
    write(root, "base/AbstractBase.java", """
        package base;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class AbstractBase {
          void onBaseEvent(@Observes String event) { }
        }
        """);
    write(root, "demo/ConcreteChild.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class ConcreteChild extends other.AbstractBase { }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertTrue(entrypoints(facts, "base.AbstractBase#onBaseEvent").isEmpty(),
        "the selected base is not the resolved superclass — the qualified "
            + "clause names an unselected type, so nothing registers the "
            + "observer; facts: " + facts.frameworkFacts());
  }

  /**
   * K29 (#172, residual pin): nested base reached by the
   * nested-type-qualified spelling {@code extends Outer.Base} ⇒ declined
   * — the two-arg resolveReferenceType has no member-type arm (a
   * documented false-decline residual, PLAN-172 §6.3).
   */
  @Test
  void k29InheritedObserverNestedQualifiedBaseDeclined() throws IOException {
    Path root = quarkusRoot("quarkus-k29/src/main/java");
    write(root, "demo/Outer.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        public class Outer {
          @ApplicationScoped
          public abstract static class Base {
            void onBaseEvent(@Observes String event) { }
          }
        }
        """);
    write(root, "demo/ConcreteChild.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class ConcreteChild extends Outer.Base { }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertTrue(entrypoints(facts, "demo.Outer$Base#onBaseEvent").isEmpty(),
        "nested-type-qualified superclass references are a documented "
            + "false-decline residual; facts: " + facts.frameworkFacts());
  }

  /**
   * K30a (#172): base and concrete annotated subclass in the SAME
   * compilation unit, base declared FIRST ⇒ EMITS. The same-CU arm of
   * the extends resolution binds the simple spelling to the
   * compilation unit's top-level type at any declaration position
   * (JLS 6.4.1: same-CU binds before the import arms; K30b pins the
   * subclass-first order through the same arm).
   */
  @Test
  void k30aInheritedObserverSameUnitBaseFirstEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k30a/src/main/java");
    write(root, "demo/AbstractBase.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class AbstractBase {
          void onBaseEvent(@Observes String event) { }
        }
        @ApplicationScoped
        class ConcreteChild extends AbstractBase { }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(1, entrypoints(facts, "demo.AbstractBase#onBaseEvent").size(),
        "the same-CU arm resolves top-level types at any position; facts: "
            + facts.frameworkFacts());
  }

  /**
   * K30b (#172, CodeRabbit round): same compilation unit, SUBCLASS declared
   * first ⇒ EMITS. Same-CU declarations shadow imports and resolve at ANY
   * declaration position (JLS 6.4.1; the samePackage arm alone sees only
   * the file's first top-level type — the pre-fix decline was a false
   * negative, now closed by the same-CU arm of the extends resolution).
   */
  @Test
  void k30bInheritedObserverSameUnitChildFirstEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k30b/src/main/java");
    write(root, "demo/ConcreteChild.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public class ConcreteChild extends AbstractBase { }
        @ApplicationScoped
        abstract class AbstractBase {
          void onBaseEvent(@Observes String event) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(1, entrypoints(facts, "demo.AbstractBase#onBaseEvent").size(),
        "the same-CU arm resolves a top-level type at any declaration "
            + "position; facts: " + facts.frameworkFacts());
  }

  /**
   * K36 (#172, CodeRabbit round): a member type with the base's simple
   * name INHERITED into the subclass's enclosing type from that type's
   * selected superclass shadows the single-type import (JLS 6.4.1) ⇒
   * declined — the extends clause binds to the inherited plain namesake,
   * so the imported base keeps no subclass and nothing registers its
   * observer. The in-file memberTypeShadowsImport guard alone cannot see
   * this (the namesake lives in the superclass's file).
   */
  @Test
  void k36InheritedObserverInheritedMemberTypeShadowsImportDeclined() throws IOException {
    Path root = quarkusRoot("quarkus-k36/src/main/java");
    write(root, "base/AbstractBase.java", """
        package base;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class AbstractBase {
          void onBaseEvent(@Observes String event) { }
        }
        """);
    write(root, "demo/Super.java", """
        package demo;
        public class Super {
          /** A plain namesake inherited into subclasses' scopes. */
          public static class AbstractBase { }
        }
        """);
    write(root, "demo/Outer.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import base.AbstractBase;
        public class Outer extends Super {
          @ApplicationScoped
          public static class NestedChild extends AbstractBase { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertTrue(entrypoints(facts, "base.AbstractBase#onBaseEvent").isEmpty(),
        "the inherited member type shadows the import (JLS 6.4.1): the "
            + "clause binds to Super.AbstractBase, not the imported base; "
            + "facts: " + facts.frameworkFacts());
  }

  /**
   * K37a (#172, CodeRabbit round): a scoped concrete subclass OVERRIDES
   * the inherited {@code @Observes} method WITHOUT re-declaring
   * {@code @Observes} ⇒ no root at all. CDI does not keep the inherited
   * observer for an overriding subclass, so the base's declaration is
   * not the invoked root for that bean — the overriding subclass is not
   * a promotion witness.
   */
  @Test
  void k37aInheritedObserverOverriddenWithoutObservesDeclined() throws IOException {
    Path root = quarkusRoot("quarkus-k37a/src/main/java");
    write(root, "demo/AbstractBase.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class AbstractBase {
          void onBaseEvent(@Observes String event) { }
        }
        """);
    write(root, "demo/ConcreteChild.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class ConcreteChild extends AbstractBase {
          @Override
          void onBaseEvent(String event) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertTrue(facts.frameworkFacts().stream()
        .filter(f -> f.relationshipType().equals("framework_entrypoint"))
        .filter(f -> f.callee().endsWith("#onBaseEvent"))
        .toList().isEmpty(),
        "an overriding subclass is not a witness: neither the base's "
            + "declaration (not the invoked root) nor the bare override "
            + "(no @Observes of its own) is a root; facts: "
            + facts.frameworkFacts());
  }

  /**
   * K37b (#172, CodeRabbit round): the override RE-DECLARES
   * {@code @Observes} ⇒ the OVERRIDE emits through the direct arm (the
   * subclass bean's own observer), and the BASE's declaration declines —
   * ArC registers the subclass's observer, not the inherited
   * declaration, for that bean.
   */
  @Test
  void k37bInheritedObserverOverriddenWithObservesEmitsOverrideOnly() throws IOException {
    Path root = quarkusRoot("quarkus-k37b/src/main/java");
    write(root, "demo/AbstractBase.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class AbstractBase {
          void onBaseEvent(@Observes String event) { }
        }
        """);
    write(root, "demo/ConcreteChild.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public class ConcreteChild extends AbstractBase {
          @Override
          void onBaseEvent(@Observes String event) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(1, entrypoints(facts, "demo.ConcreteChild#onBaseEvent").size(),
        "the re-declaring override is the subclass bean's own observer "
            + "(direct arm); facts: " + facts.frameworkFacts());
    assertTrue(entrypoints(facts, "demo.AbstractBase#onBaseEvent").isEmpty(),
        "the overriding subclass is not a witness for the base's "
            + "declaration; facts: " + facts.frameworkFacts());
  }

  /**
   * K38 (#172, CodeRabbit round): a top-level namesake declared at a
   * SECONDARY position in a same-package file BEATS the on-demand import
   * (JLS 6.4.1: on-demand is the weakest form; the delegated resolver's
   * samePackage arm sees only each file's first top-level type) ⇒ the
   * imported base declines — the clause binds the plain namesake, so the
   * imported observer base keeps no subclass.
   */
  @Test
  void k38InheritedObserverSecondarySamePackageBeatsWildcard() throws IOException {
    Path root = quarkusRoot("quarkus-k38/src/main/java");
    write(root, "other/AbstractBase.java", """
        package other;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class AbstractBase {
          void onBaseEvent(@Observes String event) { }
        }
        """);
    write(root, "demo/Holder.java", """
        package demo;
        public class Holder { }
        /** A plain namesake at a secondary position. */
        class AbstractBase { }
        """);
    write(root, "demo/ConcreteChild.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import other.*;
        @ApplicationScoped
        public class ConcreteChild extends AbstractBase { }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertTrue(entrypoints(facts, "other.AbstractBase#onBaseEvent").isEmpty(),
        "the same-package secondary declaration wins the binding over "
            + "the on-demand import; facts: " + facts.frameworkFacts());
  }

  /**
   * K39 (#172, CodeRabbit round): the enclosing type's superclass
   * declares the namesake member type PRIVATE — private members are not
   * inherited (JLS 8.2), so nothing shadows the import and the imported
   * base EMITS.
   */
  @Test
  void k39InheritedObserverPrivateMemberDoesNotShadowEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k39/src/main/java");
    write(root, "base/AbstractBase.java", """
        package base;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class AbstractBase {
          void onBaseEvent(@Observes String event) { }
        }
        """);
    write(root, "demo/Super.java", """
        package demo;
        public class Super {
          /** Private: not inherited into subclasses. */
          private static class AbstractBase { }
        }
        """);
    write(root, "demo/Outer.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import base.AbstractBase;
        public class Outer extends Super {
          @ApplicationScoped
          public static class NestedChild extends AbstractBase { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(1, entrypoints(facts, "base.AbstractBase#onBaseEvent").size(),
        "a private superclass member is not inherited, so the import "
            + "binds the extends clause; facts: " + facts.frameworkFacts());
  }

  /**
   * K40 (#172, CodeRabbit round): the namesake is nested INSIDE a member
   * type of the superclass ({@code Super.Holder.AbstractBase}) — only
   * DIRECT member types are inherited (JLS 8.5), so nothing shadows the
   * import and the imported base EMITS.
   */
  @Test
  void k40InheritedObserverDeepNestedMemberDoesNotShadowEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k40/src/main/java");
    write(root, "base/AbstractBase.java", """
        package base;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class AbstractBase {
          void onBaseEvent(@Observes String event) { }
        }
        """);
    write(root, "demo/Super.java", """
        package demo;
        public class Super {
          static class Holder {
            public static class AbstractBase { }
          }
        }
        """);
    write(root, "demo/Outer.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import base.AbstractBase;
        public class Outer extends Super {
          @ApplicationScoped
          public static class NestedChild extends AbstractBase { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(1, entrypoints(facts, "base.AbstractBase#onBaseEvent").size(),
        "a member type nested inside a member type is not inherited, so "
            + "the import binds the extends clause; facts: "
            + facts.frameworkFacts());
  }

  /**
   * K41 (#172, disposition-plan review round): the enclosing type's
   * superclass sits at a SECONDARY position in its file — the shadow
   * guard's lookup must find it there (a file-level typeName lookup
   * sees only each file's first top-level type) ⇒ the inherited member
   * shadows the import and the imported base DECLINES.
   */
  @Test
  void k41InheritedObserverSecondarySuperclassPositionDeclined() throws IOException {
    Path root = quarkusRoot("quarkus-k41/src/main/java");
    write(root, "base/AbstractBase.java", """
        package base;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class AbstractBase {
          void onBaseEvent(@Observes String event) { }
        }
        """);
    write(root, "demo/Holder.java", """
        package demo;
        public class Holder { }
        class Super {
          /** A plain namesake inherited into subclasses' scopes. */
          public static class AbstractBase { }
        }
        """);
    write(root, "demo/Outer.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import base.AbstractBase;
        public class Outer extends Super {
          @ApplicationScoped
          public static class NestedChild extends AbstractBase { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertTrue(entrypoints(facts, "base.AbstractBase#onBaseEvent").isEmpty(),
        "the superclass is found at its secondary position, so the "
            + "inherited member type shadows the import; facts: "
            + facts.frameworkFacts());
  }

  /**
   * K42 (#172, disposition-plan review round 2): the subclass declares a
   * PRIVATE method with the observer's exact signature. JLS override
   * semantics would keep the inherited observer (private methods never
   * override, JLS 8.4.8) — but ArC 3.40.1's inherited-method walk
   * dedupes by {@code MethodSignatureKey} (name + parameter types +
   * return type, visibility IGNORED — Jandex: "everything else is
   * ignored, including visibility") and SKIPS the base's observer when
   * the subclass declares a colliding key ⇒ the imported base DECLINES;
   * emitting here would fabricate a registration ArC never makes.
   */
  @Test
  void k42InheritedObserverPrivateNamesakeSignatureDeclined() throws IOException {
    Path root = quarkusRoot("quarkus-k42/src/main/java");
    write(root, "demo/AbstractBase.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class AbstractBase {
          void onBaseEvent(@Observes String event) { }
        }
        """);
    write(root, "demo/ConcreteChild.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class ConcreteChild extends AbstractBase {
          /** A private namesake: not a JLS override, but ArC's signature key collides. */
          private void onBaseEvent(String event) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertTrue(entrypoints(facts, "demo.AbstractBase#onBaseEvent").isEmpty(),
        "ArC's signature-key dedupe ignores visibility: the private "
            + "same-signature namesake suppresses the inherited "
            + "observer; facts: " + facts.frameworkFacts());
  }

  /**
   * K43 (#172, disposition-plan review round 2): the subclass declares
   * an OVERLOAD with the observer's name but a DIFFERENT signature —
   * ArC's signature key does not collide, so the inherited observer
   * stays registered and the base's root EMITS; the witness exclusion
   * is signature-precise, not name-only.
   */
  @Test
  void k43InheritedObserverOverloadKeepsWitnessEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k43/src/main/java");
    write(root, "demo/AbstractBase.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class AbstractBase {
          void onBaseEvent(@Observes String event) { }
        }
        """);
    write(root, "demo/ConcreteChild.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class ConcreteChild extends AbstractBase {
          /** An overload, not an override: the signature key differs. */
          void onBaseEvent(Integer event) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(1, entrypoints(facts, "demo.AbstractBase#onBaseEvent").size(),
        "a same-name overload does not collide with ArC's signature "
            + "key, so the base's observer stays registered; facts: "
            + facts.frameworkFacts());
  }

  // ------------------------------------------------------------------
  // K44–K76 (issue #159 Part 2: veto, non-static-member unification,
  // enum-constant-body seam, position abstention, item-4 pins).
  // Plan: docs/plans/PLAN-159.md Part 2.
  // ------------------------------------------------------------------

  /** Counts all framework_entrypoint facts (the strong decline form). */
  private static long entrypointFactCount(SemanticCallFacts facts) {
    return facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("framework_entrypoint"))
        .count();
  }

  /** Counts the facts of one id-prefix family (proxy/route receipts). */
  private static long factIdCount(SemanticCallFacts facts, String idPrefix) {
    return facts.frameworkFacts().stream()
        .filter(item -> item.id().startsWith(idPrefix))
        .count();
  }

  /**
   * K44 (#159 item 2, RED): unscoped top-level class + canonical
   * `@Vetoed` + canonical `@ConsumeEvent`. ArC honors the veto
   * (`BeanDeployment.findBeans`, arc-processor 3.40.1 javap: candidate
   * skip with SkippedReason.VETOED) so the auto-add-scope promotion is
   * moot and `VertxProcessor.collectEventConsumers` (classBeans only)
   * never registers the consumer — no fact may exist.
   */
  @Test
  void k44VetoedUnscopedConsumeEventDeclined() throws IOException {
    Path root = quarkusRoot("quarkus-k44/src/main/java");
    write(root, "demo/VetoedConsumer.java", """
        package demo;
        import jakarta.enterprise.inject.Vetoed;
        import io.quarkus.vertx.ConsumeEvent;
        @Vetoed
        public class VetoedConsumer {
          @ConsumeEvent("orders")
          public void onEvent(String message) { }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-consume-event-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertEquals(0, entrypointFactCount(facts),
        "a vetoed class is never an Arc bean candidate, so its "
            + "ConsumeEvent consumer never registers; facts: "
            + facts.frameworkFacts());
  }

  /** K45 (#159 item 2, RED): `@Vetoed @ApplicationScoped` + `@Observes` ⇒ no fact. */
  @Test
  void k45VetoedScopedObservesDeclined() throws IOException {
    Path root = quarkusRoot("quarkus-k45/src/main/java");
    write(root, "demo/VetoedObserver.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.inject.Vetoed;
        import jakarta.enterprise.event.Observes;
        @Vetoed
        @ApplicationScoped
        public class VetoedObserver {
          void onEvent(@Observes String event) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(0, entrypointFactCount(facts),
        "a vetoed class is never a bean — its observer never "
            + "registers; facts: " + facts.frameworkFacts());
  }

  /** K46 (#159 item 2, RED): `@Vetoed @ApplicationScoped` + instance `@Scheduled` ⇒ no fact. */
  @Test
  void k46VetoedScopedScheduledDeclined() throws IOException {
    Path root = quarkusRoot("quarkus-k46/src/main/java");
    write(root, "demo/VetoedScheduled.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.inject.Vetoed;
        import io.quarkus.scheduler.Scheduled;
        @Vetoed
        @ApplicationScoped
        public class VetoedScheduled {
          @Scheduled(every = "5s")
          public void tick() { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_SCHEDULER);
    assertEquals(0, entrypointFactCount(facts),
        "SchedulerProcessor collects non-static business methods from "
            + "classBeans() — a vetoed class is never there; facts: "
            + facts.frameworkFacts());
  }

  /**
   * K46b (#159 item 2, RED): unscoped `@Vetoed` + instance
   * `@Scheduled` — the auto-add-scope shape arm. The build step adds
   * `@Singleton` (SchedulerProcessor 3.40.1 raw source, no veto
   * check), but ArC consumes it inside bean deployment where the veto
   * skip applies — never a bean, never scheduled.
   */
  @Test
  void k46bVetoedUnscopedScheduledDeclined() throws IOException {
    Path root = quarkusRoot("quarkus-k46b/src/main/java");
    write(root, "demo/VetoedUnscopedScheduled.java", """
        package demo;
        import jakarta.enterprise.inject.Vetoed;
        import io.quarkus.scheduler.Scheduled;
        @Vetoed
        public class VetoedUnscopedScheduled {
          @Scheduled(every = "5s")
          public void tick() { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_SCHEDULER);
    assertEquals(0, entrypointFactCount(facts),
        "the auto-added @Singleton is moot under the veto; facts: "
            + facts.frameworkFacts());
  }

  /**
   * K47 (#159 item 2, RED): unscoped `@Vetoed` class carrying BOTH a
   * `@ConsumeEvent` method and an `@Observes` method, with BOTH
   * metadata families observed — no fact for either method: the
   * consumer gate declines on shape+veto and the observer's
   * auto-add-scope evidence channel is closed for vetoed classes.
   */
  @Test
  void k47VetoedConsumeEventAndObservesBothDeclined() throws IOException {
    Path root = quarkusRoot("quarkus-k47/src/main/java");
    write(root, "demo/VetoedBoth.java", """
        package demo;
        import jakarta.enterprise.inject.Vetoed;
        import io.quarkus.vertx.ConsumeEvent;
        import jakarta.enterprise.event.Observes;
        @Vetoed
        public class VetoedBoth {
          @ConsumeEvent("orders")
          public void onEvent(String message) { }
          void onObs(@Observes String e) { }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-consume-event-annotations"),
        metadata("quarkus-cdi-observer-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertEquals(0, entrypointFactCount(facts),
        "veto closes both the consumer gate and the auto-add-scope "
            + "evidence channel; facts: " + facts.frameworkFacts());
  }

  /**
   * K48 (#159 item 2, RED): `@Vetoed` STATIC member class +
   * `@ConsumeEvent` — the veto must be read from the NESTED type's own
   * annotation block (typeAnnotationBlock backscan), not the outer
   * class's.
   */
  @Test
  void k48VetoedStaticMemberConsumeEventDeclined() throws IOException {
    Path root = quarkusRoot("quarkus-k48/src/main/java");
    write(root, "demo/OuterConsumer.java", """
        package demo;
        import jakarta.enterprise.inject.Vetoed;
        import io.quarkus.vertx.ConsumeEvent;
        public class OuterConsumer {
          @Vetoed
          public static class Inner {
            @ConsumeEvent("orders")
            public void onEvent(String message) { }
          }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-consume-event-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertEquals(0, entrypointFactCount(facts),
        "the nested @Vetoed block vetoes the inner class; facts: "
            + facts.frameworkFacts());
  }

  /**
   * K49 (#159 item 2, RED): `@Vetoed` RECORD + unscoped
   * `@ConsumeEvent`. The record kind passes the shape gate (implicit
   * staticness, E29/E31/E33 precedent) — the VETO is the decline.
   */
  @Test
  void k49VetoedRecordConsumeEventDeclined() throws IOException {
    Path root = quarkusRoot("quarkus-k49/src/main/java");
    write(root, "demo/VetoedRecordConsumer.java", """
        package demo;
        import jakarta.enterprise.inject.Vetoed;
        import io.quarkus.vertx.ConsumeEvent;
        @Vetoed
        public record VetoedRecordConsumer(String name) {
          @ConsumeEvent("orders")
          public void onEvent(String message) { }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-consume-event-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertEquals(0, entrypointFactCount(facts),
        "veto declines a record that the kind filter would pass; "
            + "facts: " + facts.frameworkFacts());
  }

  /**
   * K50 (#159 item 2, RED): `@Vetoed @ApplicationScoped` concrete
   * subclass of an abstract `@ApplicationScoped` `@Observes` base. The
   * subclass is not a bean, so it is no promotion witness (the #172
   * evidence channel must be veto-checked at the WITNESS, never at the
   * base — see K55).
   */
  @Test
  void k50VetoedSubclassWitnessDeclined() throws IOException {
    Path root = quarkusRoot("quarkus-k50/src/main/java");
    write(root, "demo/AbstractObsBase.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class AbstractObsBase {
          void onBaseEvent(@Observes String event) { }
        }
        """);
    write(root, "demo/VetoedChild.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.inject.Vetoed;
        @Vetoed
        @ApplicationScoped
        public class VetoedChild extends AbstractObsBase {
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(0, entrypoints(facts, "demo.AbstractObsBase#onBaseEvent").size(),
        "a vetoed subclass is no promotion witness; facts: "
            + facts.frameworkFacts());
  }

  /**
   * K56 (#159 item 1R, RED): non-static member class +
   * `@ApplicationScoped` + `@Observes` ⇒ no fact. Arc candidate
   * filtering skips non-static inner classes before
   * bean-defining-annotation discovery (RESOLUTION-159 F2 receipt) —
   * the observer never registers.
   */
  @Test
  void k56InnerMemberBeanObservesDeclined() throws IOException {
    Path root = quarkusRoot("quarkus-k56/src/main/java");
    write(root, "demo/InnerObserver.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        public class InnerObserver {
          @ApplicationScoped
          public class Inner {
            void onEvent(@Observes String event) { }
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(0, entrypoints(facts, "demo.InnerObserver$Inner#onEvent").size(),
        "a non-static member class is never an Arc bean candidate; "
            + "facts: " + facts.frameworkFacts());
  }

  /**
   * K57 (#159 item 1R, RED): abstract `@Observes` bean base with a
   * NON-STATIC-MEMBER `@ApplicationScoped` subclass — the nesting
   * filter must also apply to the #172 promotion witness.
   */
  @Test
  void k57InnerMemberSubclassWitnessDeclined() throws IOException {
    Path root = quarkusRoot("quarkus-k57/src/main/java");
    write(root, "demo/Base2.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class Base2 {
          void onBaseEvent(@Observes String event) { }
        }
        """);
    write(root, "demo/Holder.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        public class Holder {
          @ApplicationScoped
          public class InnerSub extends Base2 {
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(0, entrypoints(facts, "demo.Base2#onBaseEvent").size(),
        "a non-static member subclass is no promotion witness; "
            + "facts: " + facts.frameworkFacts());
  }

  /**
   * K58 (#159 item 3; #238 item 3 sanctioned edit — the single
   * remaining fact the FV7 crash fix kept was the item-3
   * fabrication): enum + `@ApplicationScoped` + enum-own abstract
   * `name()` + a constant-body `@Override name()`. The
   * position-blind crash family was closed by #159's anonymous-range
   * gate; the remaining `quarkus-proxy` fact for the enum's own
   * declaration is now ALSO gone — an enum is never an Arc bean
   * candidate (the findBeans candidate loop), so #238's unified gate
   * at proxyTargets declines the whole file. The analysis still
   * completes with no duplicate-ID crash (the seam's half of the
   * cell).
   */
  @Test
  void k58EnumConstantBodyOverrideNoCrash() throws IOException {
    Path root = quarkusRoot("quarkus-k58/src/main/java");
    write(root, "demo/EnumBodyBare.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public enum EnumBodyBare {
          FOO {
            @Override public void name() { }
          };
          public abstract void name();
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_SCHEDULER);
    assertEquals(0, factIdCount(facts, "quarkus-proxy-"),
        "an enum is never an Arc bean candidate (#238 item 3 kind "
            + "gate) — no proxy fact for ANY member, enum-own or "
            + "constant-body; facts: " + facts.frameworkFacts());
    assertEquals(0, entrypointFactCount(facts),
        "no entrypoint facts exist in this fixture at all");
  }

  /**
   * K59 (#159 item 3, RED): unscoped enum + constant-body STATIC
   * `@Scheduled`. The members of a constant body belong to javac's
   * anonymous `E$1` (JLS 8.9.1) — the previous emission named
   * `demo.EnumStaticBody#constTick`, a member the enum does not have.
   * The bounded model abstains (E$1 is unnameable in the text seam).
   */
  @Test
  void k59EnumConstantBodyStaticScheduledDeclined() throws IOException {
    Path root = quarkusRoot("quarkus-k59/src/main/java");
    write(root, "demo/EnumStaticBody.java", """
        package demo;
        import io.quarkus.scheduler.Scheduled;
        public enum EnumStaticBody {
          FOO {
            @Scheduled(every = "3s")
            public static void constTick() { }
          };
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_SCHEDULER);
    assertEquals(0, entrypointFactCount(facts),
        "a constant-body static method's real owner is the anonymous "
            + "E$1, unnameable in the seam — abstention; facts: "
            + facts.frameworkFacts());
  }

  /**
   * K60 (#159 item 3; #238 item 3 sanctioned edit): the FV7 crash
   * compound — enum + `@ApplicationScoped` + enum-own abstract
   * `name()` + constant-body `@Override name()` + enum-own instance
   * `@Scheduled enumTick()` + constant-body instance `@Scheduled
   * constTick()`. #159's anonymous-range seam closed the duplicate-ID
   * crash and #238's item-3 kind gate removes the two remaining
   * enum-attributed proxy facts (enumTick and the abstract
   * supermethod) — an enum is never an Arc bean candidate, so NO
   * proxy fact survives. The scheduled side declines everywhere (v1
   * kind gate, K2).
   */
  @Test
  void k60EnumConstantBodyCompoundNoCrash() throws IOException {
    Path root = quarkusRoot("quarkus-k60/src/main/java");
    write(root, "demo/EnumCompound.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import io.quarkus.scheduler.Scheduled;
        @ApplicationScoped
        public enum EnumCompound {
          FOO {
            @Override public void name() { }
            @Scheduled(every = "3s")
            public void constTick() { }
          };
          public abstract void name();
          @Scheduled(every = "4s")
          public void enumTick() { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_SCHEDULER);
    assertEquals(0, facts.frameworkFacts().stream()
            .filter(item -> item.id().startsWith("quarkus-proxy-")
                && item.callee().equals("demo.EnumCompound#enumTick"))
            .count(),
        "no proxy fact for the enum-own scheduled method (an enum is "
            + "never an Arc bean candidate, #238 item 3)");
    assertEquals(0, facts.frameworkFacts().stream()
            .filter(item -> item.id().startsWith("quarkus-proxy-")
                && item.callee().equals("demo.EnumCompound#name"))
            .count(),
        "no proxy fact for the enum-own abstract supermethod");
    assertEquals(0, entrypointFactCount(facts),
        "no entrypoint facts: the kind gate declines the enum-own "
            + "instance @Scheduled and the seam abstains the "
            + "constant-body methods");
  }

  /**
   * K61 (#159 item 3; #238 item 3 sanctioned edit): enum +
   * `@ApplicationScoped` + enum-own abstract `name()` + TWO constant
   * bodies each `@Override name()` — the SEPARATOR-path collision
   * (the required `;` before the abstract member terminates the
   * constant list after both bodies). #159's seam closed the
   * duplicate-ID crash; #238 item 3 removes the remaining enum-own
   * proxy fact (never a bean candidate), so NO proxy fact survives.
   * The TRUE no-sentinel shape — nothing after the last constant
   * body — is pinned separately by K84 (CodeRabbit round on #226:
   * K61's original "no trailing `;`" wording was wrong; the fixture's
   * `;` is load-bearing for the member declaration, so the sentinel
   * path is what this cell exercises).
   */
  @Test
  void k61EnumTwoConstantBodiesNoSemicolonNoCrash() throws IOException {
    Path root = quarkusRoot("quarkus-k61/src/main/java");
    write(root, "demo/EnumTwo.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public enum EnumTwo {
          FOO {
            @Override public void name() { }
          },
          BAR {
            @Override public void name() { }
          };
          public abstract void name();
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_SCHEDULER);
    assertEquals(0, factIdCount(facts, "quarkus-proxy-"),
        "an enum is never an Arc bean candidate (#238 item 3) — no "
            + "proxy fact for any member; the analysis still "
            + "completes with no duplicate-ID crash; facts: "
            + facts.frameworkFacts());
    assertEquals(0, entrypointFactCount(facts),
        "no entrypoint facts exist in this fixture");
  }

  /**
   * K62b (#159 item 3, RED — the PRE-EXISTING anonymous manifestation,
   * FV11/P25): `@ApplicationScoped` class with an outer
   * `public void run()` and a `new Runnable(){ public void run(){} }`
   * pair — today a duplicate-ID crash in the position-blind proxy
   * family, independent of enums. After the position gate the outer
   * method keeps its single fact.
   */
  @Test
  void k62bAnonymousSameSignaturePairNoCrash() throws IOException {
    Path root = quarkusRoot("quarkus-k62b/src/main/java");
    write(root, "demo/AnonPair.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class AnonPair {
          public void run() { }
          public void driver() {
            Runnable r = new Runnable() { public void run() { } };
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_SCHEDULER);
    assertEquals(1, facts.frameworkFacts().stream()
            .filter(item -> item.id().startsWith("quarkus-proxy-")
                && item.callee().equals("demo.AnonPair#run"))
            .count(),
        "exactly ONE proxy fact for demo.AnonPair#run — the outer "
            + "method; the anonymous same-signature manifestation "
            + "abstains (the Quarkus proxy arm selects every "
            + "non-constructor method of the cdiBean file, so the "
            + "bare id-family count is callee-scoped — the driver "
            + "sibling keeps its own fact); facts: "
            + facts.frameworkFacts());
    assertEquals(1, facts.frameworkFacts().stream()
            .filter(item -> item.id().startsWith("quarkus-proxy-")
                && item.callee().equals("demo.AnonPair#driver"))
            .count(),
        "the unrelated driver sibling keeps its own proxy fact");
    assertEquals(0, entrypointFactCount(facts),
        "no entrypoint facts exist in this fixture");
  }

  /** K51 (PIN): `@Vetoed` + STATIC `@Scheduled` ⇒ STILL EMITS (FV5: the raw-index static arm is veto-blind). */
  @Test
  void k51VetoedStaticScheduledEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k51/src/main/java");
    write(root, "demo/VetoedStatic.java", """
        package demo;
        import jakarta.enterprise.inject.Vetoed;
        import io.quarkus.scheduler.Scheduled;
        @Vetoed
        public class VetoedStatic {
          @Scheduled(every = "5s")
          public static void tick() { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_SCHEDULER);
    assertEquals(1, entrypoints(facts, "demo.VetoedStatic#tick").size(),
        "static @Scheduled methods are collected from the raw index "
            + "with no veto filter; facts: " + facts.frameworkFacts());
  }

  /** K52 (PIN): same-package lookalike `@interface Vetoed` ⇒ STILL EMITS (canonical seam). */
  @Test
  void k52VetoedLookalikeEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k52/src/main/java");
    write(root, "demo/Vetoed.java", """
        package demo;
        public @interface Vetoed { }
        """);
    write(root, "demo/LookalikeConsumer.java", """
        package demo;
        import io.quarkus.vertx.ConsumeEvent;
        @Vetoed
        public class LookalikeConsumer {
          @ConsumeEvent("orders")
          public void onEvent(String message) { }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-consume-event-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertEquals(1, entrypoints(facts, "demo.LookalikeConsumer#onEvent").size(),
        "a user-defined lookalike annotation never vetoes; facts: "
            + facts.frameworkFacts());
  }

  /**
   * K53 (PIN): `@Vetoed` via the on-demand import `import
   * jakarta.enterprise.inject.*;` ⇒ STILL EMITS. The canonical seam
   * resolves single-type imports and qualified spellings only
   * (FV10) — the same family convention as a wildcard-imported
   * `@ConsumeEvent`/`@Scheduled`; a documented over-approximation.
   */
  @Test
  void k53VetoedWildcardImportEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k53/src/main/java");
    write(root, "demo/WildcardVetoedConsumer.java", """
        package demo;
        import jakarta.enterprise.inject.*;
        import io.quarkus.vertx.ConsumeEvent;
        @Vetoed
        public class WildcardVetoedConsumer {
          @ConsumeEvent("orders")
          public void onEvent(String message) { }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-consume-event-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertEquals(1, entrypoints(facts, "demo.WildcardVetoedConsumer#onEvent").size(),
        "the canonical seam is single-import-driven family-wide; "
            + "facts: " + facts.frameworkFacts());
  }

  /**
   * K54 (PIN): the token `Vetoed` ONLY inside an annotation argument
   * on the class's own type block (`@SuppressWarnings("Vetoed")`) ⇒
   * the consumer fact STILL EMITS — the veto check reads the
   * declaring-type block with annotation arguments masked; comments
   * are stripped before extraction, and a method-block token sits
   * outside the type block entirely.
   */
  @Test
  void k54VetoedTokenInAnnotationArgumentEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k54/src/main/java");
    write(root, "demo/TokenConsumer.java", """
        package demo;
        import io.quarkus.vertx.ConsumeEvent;
        @SuppressWarnings("Vetoed")
        public class TokenConsumer {
          @ConsumeEvent("orders")
          public void onEvent(String message) { }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-consume-event-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertEquals(1, entrypoints(facts, "demo.TokenConsumer#onEvent").size(),
        "a string-argument token is masked, not a veto; facts: "
            + facts.frameworkFacts());
  }

  /**
   * K55 (PIN): `@Vetoed @ApplicationScoped` ABSTRACT `@Observes` base
   * + concrete `@ApplicationScoped` subclass ⇒ the base method STILL
   * EMITS. ArC's inherited-observer walk reads the Jandex INDEX, not
   * bean candidates (findBeans superclass walk via
   * IndexClassLookupUtils.getClassByName, javap 1185–1212), so the
   * base's veto is a non-manifestation — the veto must never leak
   * into the #172 base promotion (RESOLUTION-172 residual 8).
   */
  @Test
  void k55VetoedBaseWithSubclassBeanEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k55/src/main/java");
    write(root, "demo/VetoedObsBase.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.inject.Vetoed;
        import jakarta.enterprise.event.Observes;
        @Vetoed
        @ApplicationScoped
        public abstract class VetoedObsBase {
          void onBaseEvent(@Observes String event) { }
        }
        """);
    write(root, "demo/PlainChild.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class PlainChild extends VetoedObsBase {
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(1, entrypoints(facts, "demo.VetoedObsBase#onBaseEvent").size(),
        "the base's veto does not affect the subclass bean's "
            + "inherited observer; facts: " + facts.frameworkFacts());
  }

  /** K62 (PIN): enum + `@ApplicationScoped` + constant-body `@Observes` ⇒ no fact (enum kind gate; seam non-interference). */
  @Test
  void k62EnumConstantBodyObservesDeclined() throws IOException {
    Path root = quarkusRoot("quarkus-k62/src/main/java");
    write(root, "demo/EnumObs.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public enum EnumObs {
          FOO {
            void onEvent(@Observes String event) { }
          };
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(0, entrypointFactCount(facts),
        "the enum kind gate declined this before the seam and must "
            + "keep declining after it; facts: " + facts.frameworkFacts());
  }

  /** K63 (PIN): unscoped enum + constant-body `@ConsumeEvent` ⇒ no fact (kind-gate decline preserved). */
  @Test
  void k63EnumConstantBodyConsumeEventDeclined() throws IOException {
    Path root = quarkusRoot("quarkus-k63/src/main/java");
    write(root, "demo/EnumConsumer.java", """
        package demo;
        import io.quarkus.vertx.ConsumeEvent;
        public enum EnumConsumer {
          FOO {
            @ConsumeEvent("orders")
            public void onEvent(String message) { }
          };
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-consume-event-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertEquals(0, entrypointFactCount(facts),
        "the kind-gated ConsumeEvent arm already declined enums; "
            + "facts: " + facts.frameworkFacts());
  }

  /** K64 (PIN): Spring `@Component` enum + constant-body `@EventListener` ⇒ no fact (Spring arm shape). */
  @Test
  void k64SpringEnumComponentEventListenerDeclined() throws IOException {
    Path root = springRoot("spring-k64/src/main/java");
    write(root, "demo/Named.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.context.event.EventListener;
        @Component
        public enum Named {
          FOO {
            @EventListener
            public void onEvent(String event) { }
          };
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, SPRING_LISTENER);
    assertEquals(0, entrypointFactCount(facts),
        "the Spring arm already declined this shape; facts: "
            + facts.frameworkFacts());
  }

  /**
   * K65 (PIN): constant body containing a nested anonymous class and
   * a local class, with an enum-own sibling STATIC `@Scheduled` — the
   * seam must not swallow the enum's own members.
   */
  @Test
  void k65EnumConstantBodyNestedTypesSiblingEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k65/src/main/java");
    write(root, "demo/EnumNested.java", """
        package demo;
        import io.quarkus.scheduler.Scheduled;
        public enum EnumNested {
          FOO {
            public void bodyMethod() {
              Runnable r = new Runnable() { public void run() { } };
              class Local { void lm() { } }
            }
          };
          @Scheduled(every = "5s")
          public static void enumOwnStatic() { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_SCHEDULER);
    assertEquals(1, entrypoints(facts, "demo.EnumNested#enumOwnStatic").size(),
        "the enum's own static sibling keeps its root; facts: "
            + facts.frameworkFacts());
  }

  /**
   * K66 (PIN): annotated constant (array-valued annotation argument
   * `@Anno({1, 2})`, braces inside parens) with a body carrying
   * `@Scheduled`, plus the enum-own STATIC `@Scheduled` after the `;`
   * — the arg braces cannot corrupt the jump-balanced constant-list
   * scan.
   */
  @Test
  void k66AnnotatedConstantBodyBoundaryEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k66/src/main/java");
    write(root, "demo/EnumAnnotated.java", """
        package demo;
        import java.lang.annotation.*;
        import io.quarkus.scheduler.Scheduled;
        public enum EnumAnnotated {
          @Anno({1, 2})
          FOO {
            @Scheduled(every = "3s")
            public void constTick() { }
          };
          public @interface Anno { int[] value() default {}; }
          @Scheduled(every = "4s")
          public static void ownTick() { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_SCHEDULER);
    assertEquals(1, entrypoints(facts, "demo.EnumAnnotated#ownTick").size(),
        "the enum's own static method emits; the constant body does "
            + "not; facts: " + facts.frameworkFacts());
    assertEquals(0, entrypoints(facts, "demo.EnumAnnotated#constTick").size(),
        "the constant-body method abstains");
  }

  /**
   * K67 (PIN): constant with constructor ARGUMENTS `FOO(1) { … }` —
   * the paren rule skips the args; the body abstains, the enum-own
   * static sibling emits.
   */
  @Test
  void k67ConstantWithArgumentsBoundaryEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k67/src/main/java");
    write(root, "demo/EnumArgs.java", """
        package demo;
        import io.quarkus.scheduler.Scheduled;
        public enum EnumArgs {
          FOO(1) {
            @Scheduled(every = "3s")
            public void constTick() { }
          };
          EnumArgs(int i) { }
          @Scheduled(every = "4s")
          public static void ownTick() { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_SCHEDULER);
    assertEquals(1, entrypoints(facts, "demo.EnumArgs#ownTick").size(),
        "the enum's own static method emits; facts: "
            + facts.frameworkFacts());
    assertEquals(0, entrypoints(facts, "demo.EnumArgs#constTick").size(),
        "the constant-with-args body abstains");
  }

  /**
   * K68 (PIN, #159 item 4): inherited class-level `@Controller` +
   * subclass `@MessageMapping` ⇒ NO fact — the co-annotation gate
   * reads only the declaring type's own block; Spring does not
   * inherit the non-`@Inherited` `@Controller` stereotype. Bounded
   * abstention (PLAN-159 P2.2c/FV9).
   */
  @Test
  void k68InheritedControllerGateDeclines() throws IOException {
    Path root = springRoot("spring-k68/src/main/java");
    write(root, "demo/BaseController.java", """
        package demo;
        import org.springframework.stereotype.Controller;
        @Controller
        public abstract class BaseController {
        }
        """);
    write(root, "demo/RealController.java", """
        package demo;
        import org.springframework.messaging.handler.annotation.MessageMapping;
        public class RealController extends BaseController {
          @MessageMapping("orders")
          public void handle(String message) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, SPRING_LISTENER);
    assertEquals(0, entrypointFactCount(facts),
        "inherited class-level listeners are not followed (safe "
            + "abstention, tracked with the #84/#94 family); facts: "
            + facts.frameworkFacts());
  }

  /**
   * K69 (PIN, #159 item 4): user meta-annotation `@MyController`
   * (meta-annotated with the canonical `@Controller`) +
   * `@MessageMapping` ⇒ NO fact — composed meta-annotations decline
   * through the canonical seam (safe abstention).
   */
  @Test
  void k69MetaAnnotationControllerGateDeclines() throws IOException {
    Path root = springRoot("spring-k69/src/main/java");
    write(root, "demo/MyController.java", """
        package demo;
        import java.lang.annotation.*;
        import org.springframework.stereotype.Controller;
        @Target(ElementType.TYPE)
        @Retention(RetentionPolicy.RUNTIME)
        @Controller
        public @interface MyController {
        }
        """);
    write(root, "demo/MetaController.java", """
        package demo;
        import org.springframework.messaging.handler.annotation.MessageMapping;
        @MyController
        public class MetaController {
          @MessageMapping("orders")
          public void handle(String message) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, SPRING_LISTENER);
    assertEquals(0, entrypointFactCount(facts),
        "composed user meta-annotations decline on the "
            + "controller/co-listener side (safe abstention); facts: "
            + facts.frameworkFacts());
  }

  /**
   * K70 (PIN, #159 item 4): inherited class-level `@RabbitListener` +
   * subclass `@RabbitHandler` ⇒ NO fact. `@RabbitListener` is
   * `@Inherited`-meta-annotated in Spring, so a REAL root may exist
   * for some shapes — restoring it needs per-annotation
   * primary-source receipts plus the #84/#94 machinery; the bounded
   * model abstains (loss-of-coverage side documented in
   * RESOLUTION-159).
   */
  @Test
  void k70InheritedRabbitListenerGateDeclines() throws IOException {
    Path root = springRoot("spring-k70/src/main/java");
    write(root, "demo/BaseRabbit.java", """
        package demo;
        import org.springframework.amqp.rabbit.annotation.RabbitListener;
        @RabbitListener(queues = "orders")
        public abstract class BaseRabbit {
        }
        """);
    write(root, "demo/RealRabbit.java", """
        package demo;
        import org.springframework.amqp.rabbit.annotation.RabbitHandler;
        public class RealRabbit extends BaseRabbit {
          @RabbitHandler
          public void handle(String message) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, SPRING_LISTENER);
    assertEquals(0, entrypointFactCount(facts),
        "inherited class-level listeners are not followed; facts: "
            + facts.frameworkFacts());
  }

  /**
   * K71 (PIN): enum-nested EXPLICITLY-static member class (after the
   * `;`) + `@ApplicationScoped` + `@Observes` ⇒ EMITS — guards the
   * `;` sentinel (the constant-list scan must not swallow the member
   * region) and nested-in-enum attribution. A BARE member class of an
   * enum is an inner class (`E$Inner(E)`, javac-probed) and keeps
   * declining via `hasStaticMemberEvidence` — hence the explicit
   * `static` spelling.
   */
  @Test
  void k71EnumNestedStaticMemberObservesEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k71/src/main/java");
    write(root, "demo/EnumMember.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        public enum EnumMember {
          FOO;
          @ApplicationScoped
          public static class Inner {
            void onEvent(@Observes String event) { }
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(1, entrypoints(facts, "demo.EnumMember$Inner#onEvent").size(),
        "the static member class after the ; sentinel keeps emitting "
            + "through the bean arm; facts: " + facts.frameworkFacts());
  }

  /**
   * K72 (PIN): the javax spelling `javax.enterprise.inject.Vetoed` +
   * canonical `@ConsumeEvent` ⇒ STILL EMITS. ArC 3.40.1's
   * `DotNames.VETOED` is the jakarta spelling only (javap), so a javax
   * `@Vetoed` is not a veto — ArC-faithful over-approximation.
   */
  @Test
  void k72JavaxVetoedSpellingEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k72/src/main/java");
    write(root, "demo/JavaxVetoedConsumer.java", """
        package demo;
        import javax.enterprise.inject.Vetoed;
        import io.quarkus.vertx.ConsumeEvent;
        @Vetoed
        public class JavaxVetoedConsumer {
          @ConsumeEvent("orders")
          public void onEvent(String message) { }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-consume-event-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertEquals(1, entrypoints(facts, "demo.JavaxVetoedConsumer#onEvent").size(),
        "ArC 3.40.1 vetoes the jakarta spelling only; facts: "
            + facts.frameworkFacts());
  }

  /**
   * K73 (PIN): TOP-LEVEL abstract `@ApplicationScoped` `@Observes`
   * base + concrete STATIC-NESTED `@ApplicationScoped` subclass — the
   * base observer EMITS via the inherited-observer witness channel
   * (`inheritedObserverSignatures` — the per-signature evidence
   * disjunct that deliberately BYPASSES the candidate
   * predicate (ArC registers through the subclass bean; the base's
   * own non-candidate shape is irrelevant). Guards a future over-fix
   * shape-gating the base arm. (A NESTED base is unresolvable as a
   * superclass by any extends spelling today — shadow-arm abstention,
   * a name-resolution residual, not a #159 one.)
   */
  @Test
  void k73TopLevelBaseStaticNestedSubclassEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k73/src/main/java");
    write(root, "demo/Base3.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class Base3 {
          void onBaseEvent(@Observes String event) { }
        }
        """);
    write(root, "demo/Outer3.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        public class Outer3 {
          @ApplicationScoped
          public static class Sub extends Base3 {
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(1, entrypoints(facts, "demo.Base3#onBaseEvent").size(),
        "the base promotion is independent of the base's own "
            + "candidate shape; facts: " + facts.frameworkFacts());
  }

  /**
   * K74 (#159 item 3, RED — the FV11 route-family crash, PR1/PR1b):
   * Spring `@RestController` with an outer `@GetMapping m()` and an
   * anonymous-class `@GetMapping m()` pair rendered at the SAME path —
   * today a duplicate-ID crash in the position-blind route family
   * (distinct paths render distinct ids and do not collide, verified
   * in the RED run; the crash needs identical rendered paths, the
   * PR1b receipt shape). After the position gate the analysis
   * completes and exactly one route fact remains (the outer method).
   */
  @Test
  void k74RouteAnonymousPairNoCrash() throws IOException {
    Path root = springRoot("spring-k74/src/main/java");
    write(root, "demo/Ctrl.java", """
        package demo;
        import org.springframework.web.bind.annotation.GetMapping;
        import org.springframework.web.bind.annotation.RestController;
        @RestController
        public class Ctrl {
          @GetMapping("x")
          public String m() { return "a"; }
          public void driver() {
            Runnable r = new Runnable() {
              @GetMapping("x")
              public String m() { return "b"; }
            };
          }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("spring-web-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, metadata);
    assertEquals(1, facts.frameworkFacts().stream()
            .filter(item -> item.id().startsWith("spring-boot-route-")).count(),
        "exactly one route fact remains — the outer method; the "
            + "anonymous manifestation abstains; facts: "
            + facts.frameworkFacts());
    assertEquals(1, facts.frameworkFacts().stream()
            .filter(item -> item.id().startsWith("spring-boot-route-")
                && item.callee().equals("demo.Ctrl#m"))
            .count(),
        "the surviving route fact belongs to the outer m()");
  }

  /**
   * K75 (#159 item 3, RED — the FV11 enum route crash, PR2): Quarkus
   * `@Path("e")` enum with TWO constant bodies each `@GET m()` —
   * today a duplicate-ID crash. After the gate the analysis
   * completes and ZERO route facts exist (both constant-body methods
   * abstain; the enum itself has no other route-bearing members).
   */
  @Test
  void k75EnumConstantBodyRoutePairNoCrash() throws IOException {
    Path root = quarkusRoot("quarkus-k75/src/main/java");
    write(root, "demo/ERes.java", """
        package demo;
        import jakarta.ws.rs.GET;
        import jakarta.ws.rs.Path;
        @Path("e")
        public enum ERes {
          FOO {
            @GET
            public String m() { return "f"; }
          },
          BAR {
            @GET
            public String m() { return "b"; }
          };
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-rest-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertEquals(0, factIdCount(facts, "quarkus-route-"),
        "both constant-body route methods abstain; facts: "
            + facts.frameworkFacts());
  }

  /**
   * K76 (#159 item 3, RED): lone anonymous `@GetMapping anonOnly()`
   * in a `@RestController` — today a FABRICATED route fact attributed
   * to the top-level class (PR5). ZERO route facts after the gate.
   */
  @Test
  void k76LoneAnonymousRouteDeclined() throws IOException {
    Path root = springRoot("spring-k76/src/main/java");
    write(root, "demo/C.java", """
        package demo;
        import org.springframework.web.bind.annotation.GetMapping;
        import org.springframework.web.bind.annotation.RestController;
        @RestController
        public class C {
          public void driver() {
            Runnable r = new Runnable() {
              @GetMapping("x")
              public String anonOnly() { return "x"; }
            };
          }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("spring-web-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root, metadata);
    assertEquals(0, factIdCount(facts, "spring-boot-route-"),
        "the fabricated top-level-owner route closes; facts: "
            + facts.frameworkFacts());
  }

  // ------------------------------------------------------------------
  // K78–K84 (CodeRabbit round on PR #226): the veto spelling-shadow
  // guard, the concrete-vetoed-base inherited-observer restoration,
  // and the true no-sentinel pin. Plan: PLAN-159 P2.13.
  // ------------------------------------------------------------------

  /**
   * K78 (CodeRabbit CR-2, RED): a member `@interface Vetoed` declared
   * in the ENCLOSING type shadows the canonical single-type import at
   * the nested class's annotation position (JLS 6.4.1; javac-probed:
   * the simple spelling resolves to the member and javac rejects a
   * non-annotation member with "incompatible types: Vetoed cannot be
   * converted to Annotation"). The lookalike is NOT the jakarta veto
   * — ArC's DotNames check never sees it — so the consumer registers
   * and the fact must EMIT. Today the canonical-import arm treats the
   * shadowed spelling as the real veto and wrongly declines.
   */
  @Test
  void k78VetoedMemberShadowOfImportEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k78/src/main/java");
    write(root, "demo/Y.java", """
        package demo;
        import jakarta.enterprise.inject.Vetoed;
        import io.quarkus.vertx.ConsumeEvent;
        public class Y {
          public @interface Vetoed { }
          @Vetoed
          public static class Consumer {
            @ConsumeEvent("orders")
            public void onEvent(String message) { }
          }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-consume-event-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertEquals(1, entrypoints(facts, "demo.Y$Consumer#onEvent").size(),
        "the member type shadows the canonical import — the lookalike "
            + "annotation is no veto; facts: " + facts.frameworkFacts());
  }

  /**
   * K79 (CodeRabbit CR-2, RED): the SELF-member shape — a member
   * `@interface Vetoed` declared inside the consuming class shadows at
   * the class's OWN annotation position (javac-probed: the same
   * resolution error fires for the self-member shape), so the consumer
   * registers and the fact must EMIT.
   */
  @Test
  void k79VetoedSelfMemberShadowEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k79/src/main/java");
    write(root, "demo/Y.java", """
        package demo;
        import jakarta.enterprise.inject.Vetoed;
        import io.quarkus.vertx.ConsumeEvent;
        public class Y {
          @Vetoed
          public static class Consumer {
            @ConsumeEvent("orders")
            public void onEvent(String message) { }
            public @interface Vetoed { }
          }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-consume-event-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertEquals(1, entrypoints(facts, "demo.Y$Consumer#onEvent").size(),
        "the self-member shadows at the class's own declaration "
            + "annotation; facts: " + facts.frameworkFacts());
  }

  /**
   * K80 (CodeRabbit CR-2, RED): the INHERITED-member shape — the
   * consuming class's ENCLOSING type extends a selected superclass
   * declaring a visible member `@interface Vetoed`; the inherited
   * member is in scope at the declaration (JLS 6.4.1, the same
   * single-level arm the extends-resolution guard uses), shadows the
   * import, and the consumer must EMIT.
   */
  @Test
  void k80VetoedInheritedMemberShadowEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k80/src/main/java");
    write(root, "demo/Super.java", """
        package demo;
        public class Super {
          public @interface Vetoed { }
        }
        """);
    write(root, "demo/Y.java", """
        package demo;
        import jakarta.enterprise.inject.Vetoed;
        import io.quarkus.vertx.ConsumeEvent;
        public class Y extends Super {
          @Vetoed
          public static class Consumer {
            @ConsumeEvent("orders")
            public void onEvent(String message) { }
          }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-consume-event-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertEquals(1, entrypoints(facts, "demo.Y$Consumer#onEvent").size(),
        "the single-level inherited member shadows the canonical "
            + "import; facts: " + facts.frameworkFacts());
  }

  /**
   * K81 (CodeRabbit CR-2, PIN): the QUALIFIED spelling is
   * shadow-proof — with a member `@interface Vetoed` in scope AND the
   * annotation written `@jakarta.enterprise.inject.Vetoed`, the veto
   * applies and the consumer declines (both spellings are legal Java;
   * the qualified spelling names the real annotation).
   */
  @Test
  void k81QualifiedVetoBeatsMemberShadowDeclines() throws IOException {
    Path root = quarkusRoot("quarkus-k81/src/main/java");
    write(root, "demo/Y.java", """
        package demo;
        import io.quarkus.vertx.ConsumeEvent;
        public class Y {
          public @interface Vetoed { }
          @jakarta.enterprise.inject.Vetoed
          public static class Consumer {
            @ConsumeEvent("orders")
            public void onEvent(String message) { }
          }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-consume-event-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertEquals(0, entrypointFactCount(facts),
        "the qualified canonical spelling applies regardless of the "
            + "member shadow; facts: " + facts.frameworkFacts());
  }

  /**
   * K82 (CodeRabbit CR-3, RED): a CONCRETE vetoed `@ApplicationScoped`
   * base with an `@Observes` method plus a concrete `@ApplicationScoped`
   * subclass bean. ArC registers the inherited observer through the
   * subclass bean — the findBeans superclass walk reads the Jandex
   * index for CONCRETE bases too, and the base's veto only removes the
   * base from candidacy, not the walk — so the observer CAN be a real
   * root. The Part-2 veto closed the direct arm for this shape
   * (K45-direction); the base promotion restores it through the #172
   * evidence channel exactly as the abstract-base shape is restored
   * (K55), keeping the standalone vetoed class declined.
   */
  @Test
  void k82ConcreteVetoedBaseInheritedObserverEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k82/src/main/java");
    write(root, "demo/Cvb.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.inject.Vetoed;
        import jakarta.enterprise.event.Observes;
        @Vetoed
        @ApplicationScoped
        public class Cvb {
          void onBaseEvent(@Observes String event) { }
        }
        """);
    write(root, "demo/CvbChild.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class CvbChild extends Cvb {
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(1, entrypoints(facts, "demo.Cvb#onBaseEvent").size(),
        "a concrete vetoed base registers its observer through the "
            + "subclass bean (ArC index walk); facts: "
            + facts.frameworkFacts());
  }

  /**
   * K84 (CodeRabbit CR-4, PIN): the TRUE no-sentinel shape — two
   * constant bodies and NOTHING after the last one (no `;`, no
   * enum-owned members; the constant list runs to the enum's closing
   * brace). The constant-list scan must terminate at the body end,
   * record both ranges, and the constant-body methods abstain: the
   * analysis completes with zero constant-body proxy facts. Today's
   * behavior is already correct (probe-verified post-GREEN); the pin
   * guards the terminal loop boundary. K61 keeps the separator-path
   * collision coverage.
   */
  @Test
  void k84TrueNoSentinelThroughClosingBraceNoCrash() throws IOException {
    Path root = quarkusRoot("quarkus-k84/src/main/java");
    write(root, "demo/EnumNoSemi.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public enum EnumNoSemi {
          FOO {
            public void hook() { }
          },
          BAR {
            public void hook() { }
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_SCHEDULER);
    assertEquals(0, factIdCount(facts, "quarkus-proxy-"),
        "the terminal-loop boundary records both constant bodies and "
            + "abstains every constant-body method; facts: "
            + facts.frameworkFacts());
    assertEquals(0, entrypointFactCount(facts),
        "no entrypoint facts exist in this fixture");
  }

  // ------------------------------------------------------------------
  // K85–K88 (P2.14, unresolved-comment triage): pins closing the
  // sub-clause boundaries the CodeRabbit threads name. No production
  // change — every cell is probe-verified GREEN at the round's HEAD
  // (reviewer-reproduced: T1/T2/T3 plus the evidence-channel mirror).
  // ------------------------------------------------------------------

  /**
   * K85 (P2.14, PIN — CR-2's observer sub-clause): the member-shadow
   * lookalike veto on the OBSERVER arm — a nested
   * `@ApplicationScoped` class whose `@Vetoed` spelling is shadowed
   * by an enclosing member `@interface Vetoed`. The shadow guard in
   * the shared {@code ArcVetoScanning.isArcVetoed} keeps the class a
   * bean candidate, so the observer emits exactly as it did
   * pre-#159-Part-2. PINs the ENCLOSING-member spelling only — the
   * self- and inherited-member variants are pinned on the consumer
   * arm (K79/K80) and the guard is shared and arm-independent.
   * Reddens under the mv10 shadow-guard drop (see the "Unresolved-
   * comment triage round (P2.14)" receipt in RESOLUTION-159).
   */
  @Test
  void k85ShadowLookalikeObserverEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k85/src/main/java");
    write(root, "demo/Y.java", """
        package demo;
        import jakarta.enterprise.inject.Vetoed;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        public class Y {
          public @interface Vetoed { }
          @Vetoed
          @ApplicationScoped
          public static class Observer {
            void onObs(@Observes String e) { }
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(1, entrypoints(facts, "demo.Y$Observer#onObs").size(),
        "the shadowed simple spelling is a lookalike, not a veto — "
            + "the observer arm keeps emitting; facts: "
            + facts.frameworkFacts());
  }

  /**
   * K86 (P2.14, PIN — CR-2's instance-scheduler sub-clause): the same
   * member-shadow lookalike on the instance-`@Scheduled` bean arm —
   * the shadowed `@Vetoed` on a nested `@ApplicationScoped` worker
   * does not veto, so the scheduled task emits. ENCLOSING-member
   * spelling pinned; the guard is shared (see K85's javadoc);
   * reddens under the extended mv10 receipt.
   */
  @Test
  void k86ShadowLookalikeScheduledEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k86/src/main/java");
    write(root, "demo/Y.java", """
        package demo;
        import jakarta.enterprise.inject.Vetoed;
        import jakarta.enterprise.context.ApplicationScoped;
        import io.quarkus.scheduler.Scheduled;
        public class Y {
          public @interface Vetoed { }
          @Vetoed
          @ApplicationScoped
          public static class Worker {
            @Scheduled(every = "5s")
            public void tick() { }
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_SCHEDULER);
    assertEquals(1, entrypoints(facts, "demo.Y$Worker#tick").size(),
        "the shadowed simple spelling is a lookalike, not a veto — "
            + "the instance-scheduler bean arm keeps emitting; facts: "
            + facts.frameworkFacts());
  }

  /**
   * K87 (P2.14, PIN — CR-3's override interaction, both directions):
   * a concrete vetoed `@ApplicationScoped` base with an `@Observes`
   * method, extended by an `@ApplicationScoped` child that DECLARES
   * a colliding override. The child's own override EMITS (the direct
   * arm — the child is a bean, and the parent's veto cannot poison
   * the un-vetoed child's own registration); the BASE's observer
   * DECLINES (the colliding override excludes the promotion witness
   * by the #172 signature-key rule — K37a/K37b territory — and the
   * base's own direct arm is veto-gated). #238 item 3 sanctioned
   * javadoc-only edit (plan-review round 1 finding 3): the
   * annotation-driven proxy family previously yielded TWO
   * proxy_dispatch side facts here (the recorded P2.6 proxy-gate
   * residual); the unified findBeans-shaped gate now declines the
   * VETOED base, so only the CHILD's proxy_dispatch side fact
   * remains — the assertions were already callee-scoped through the
   * entrypoints() filter and are unchanged.
   */
  @Test
  void k87VetoedBaseCollidingOverridePartition() throws IOException {
    Path root = quarkusRoot("quarkus-k87/src/main/java");
    write(root, "demo/Cvb.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.inject.Vetoed;
        import jakarta.enterprise.event.Observes;
        @Vetoed
        @ApplicationScoped
        public class Cvb {
          void onBaseEvent(@Observes String event) { }
        }
        """);
    write(root, "demo/CvbChild.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public class CvbChild extends Cvb {
          @Override
          void onBaseEvent(@Observes String event) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(1, entrypoints(facts, "demo.CvbChild#onBaseEvent").size(),
        "the un-vetoed child's own override registers through the "
            + "direct arm; facts: " + facts.frameworkFacts());
    assertEquals("cdi-observer-method",
        entrypoints(facts, "demo.CvbChild#onBaseEvent").get(0).modelRule(),
        "the child's fact rides the DIRECT observer arm (the "
            + "inherited-channel rule would mean the base promotion "
            + "fired)");
    assertEquals(0, entrypoints(facts, "demo.Cvb#onBaseEvent").size(),
        "the colliding override excludes the promotion witness "
            + "(the #172 signature-key rule) and the vetoed base's "
            + "direct arm is veto-gated; facts: " + facts.frameworkFacts());
  }

  /**
   * K88 (P2.14, PIN — the evidence-channel mirror of K47): the
   * member-shadow lookalike veto on an UNSCOPED class carrying BOTH
   * `@ConsumeEvent` and `@Observes` — the shadow guard keeps the
   * class in `consumeEventAutoAddScopeTypes` exactly as the REAL
   * veto (K47) keeps it out, so BOTH facts emit: the consumer
   * through the shape gate and the observer through the auto-add
   * scope evidence channel.
   */
  @Test
  void k88ShadowLookalikeEvidenceChannelEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k88/src/main/java");
    write(root, "demo/Y.java", """
        package demo;
        import jakarta.enterprise.inject.Vetoed;
        import io.quarkus.vertx.ConsumeEvent;
        import jakarta.enterprise.event.Observes;
        public class Y {
          public @interface Vetoed { }
          @Vetoed
          public static class Both {
            @ConsumeEvent("orders")
            public void onEvent(String message) { }
            void onObs(@Observes String e) { }
          }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-consume-event-annotations"),
        metadata("quarkus-cdi-observer-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertEquals(1, entrypoints(facts, "demo.Y$Both#onEvent").size(),
        "the shadowed lookalike does not veto — the consumer emits "
            + "through the shape gate; facts: " + facts.frameworkFacts());
    assertEquals(1, entrypoints(facts, "demo.Y$Both#onObs").size(),
        "the shadow guard keeps the class in the auto-add-scope "
            + "evidence set — the observer emits (K47's mirror); "
            + "facts: " + facts.frameworkFacts());
  }

  // ------------------------------------------------------------------
  // K89–K95 (P2.15, CodeRabbit verification-round triage): F1–F5.
  // Plan: PLAN-159 P2.15/P2.15.1; all defect probes reproduced
  // first-hand (V1/V3/V5/V6/V7) and by the adversarial plan reviewers.
  // ------------------------------------------------------------------

  /**
   * K89 (P2.15 F1, RED): `@Vetoed` as a nested annotation VALUE — the
   * consumer class carries `@Marker(@jakarta.enterprise.inject.Vetoed)`
   * and has NO direct veto. javac puts only `Marker` on the class
   * (the veto is a value INSIDE Marker's arguments), so ArC never
   * sees a veto and the consumer registers. The veto lookup must
   * match DIRECT annotations only — the declaring-type block is
   * argument-masked in {@code ArcVetoScanning.isArcVetoed}.
   */
  @Test
  void k89VetoAsNestedAnnotationValueEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k89/src/main/java");
    write(root, "demo/Marker.java", """
        package demo;
        import jakarta.enterprise.inject.Vetoed;
        public @interface Marker {
          Vetoed value() default @Vetoed;
        }
        """);
    write(root, "demo/Consumer.java", """
        package demo;
        import io.quarkus.vertx.ConsumeEvent;
        @Marker(@jakarta.enterprise.inject.Vetoed)
        public class Consumer {
          @ConsumeEvent("orders")
          public void onEvent(String message) { }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-consume-event-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertEquals(1, entrypoints(facts, "demo.Consumer#onEvent").size(),
        "a nested annotation value is not a direct class annotation — "
            + "no veto; facts: " + facts.frameworkFacts());
  }

  /**
   * K90 (P2.15 F2, RED): a METHOD-LOCAL `class Vetoed` namesake in
   * the enclosing class — JLS 6.3: a local class is in scope only
   * inside its method, so it CANNOT shadow the imported jakarta veto
   * at the sibling nested declaration. The REAL veto applies and the
   * consumer must DECLINE; today the shared
   * `memberTypeShadowsImport` treats the local declaration as a
   * member and the consumer wrongly EMITS (probe V3).
   */
  @Test
  void k90LocalNamesakeDoesNotShadowRealVeto() throws IOException {
    Path root = quarkusRoot("quarkus-k90/src/main/java");
    write(root, "demo/X.java", """
        package demo;
        import jakarta.enterprise.inject.Vetoed;
        import io.quarkus.vertx.ConsumeEvent;
        public class X {
          private void helper() {
            class Vetoed { }
          }
          @Vetoed
          public static class Consumer {
            @ConsumeEvent("orders")
            public void onEvent(String message) { }
          }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-consume-event-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertEquals(0, entrypoints(facts, "demo.X$Consumer#onEvent").size(),
        "a method-local namesake is never in scope at a sibling "
            + "declaration — the real veto applies; facts: "
            + facts.frameworkFacts());
  }

  /**
   * K91 (P2.15 F3, RED): the inherited namesake through an OUTER
   * lexical scope — Grand extends Super (public `@interface Vetoed`),
   * Grand ⊃ Outer ⊃ Consumer. The member inherited into Grand is in
   * scope at Consumer's declaration and shadows the import (javac
   * binds to `Super$Vetoed` — CodeRabbit's probe); the consumer must
   * EMIT. Today the inherited-shadow guard consults only the
   * IMMEDIATE enclosing type's superclass and the consumer declines
   * (probe V5).
   */
  @Test
  void k91OuterScopeInheritedShadowEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k91/src/main/java");
    write(root, "demo/Super.java", """
        package demo;
        public class Super {
          public @interface Vetoed { }
        }
        """);
    write(root, "demo/Grand.java", """
        package demo;
        import jakarta.enterprise.inject.Vetoed;
        import io.quarkus.vertx.ConsumeEvent;
        public class Grand extends Super {
          public static class Outer {
            @Vetoed
            public static class Consumer {
              @ConsumeEvent("orders")
              public void onEvent(String message) { }
            }
          }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-consume-event-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertEquals(1, entrypoints(facts, "demo.Grand$Outer$Consumer#onEvent").size(),
        "the inherited member via the OUTER lexical scope shadows the "
            + "import; facts: " + facts.frameworkFacts());
  }

  /**
   * K92 (P2.15 F4, RED): an UNSCOPED vetoed base with `@ConsumeEvent`
   * + `@Observes` and a scoped direct child that overrides neither.
   * ArC registers the inherited observer through the CHILD bean (the
   * index walk needs no base annotation under the veto), so `onObs`
   * EMITS; the CONSUMER `onEvent` stays DECLINED (a `@ConsumeEvent`
   * is registered only for bean classes and the vetoed base is never
   * a bean — consumers are not inherited).
   */
  @Test
  void k92UnscopedVetoedBaseObserverEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k92/src/main/java");
    write(root, "demo/B6.java", """
        package demo;
        import jakarta.enterprise.inject.Vetoed;
        import io.quarkus.vertx.ConsumeEvent;
        import jakarta.enterprise.event.Observes;
        @Vetoed
        public class B6 {
          @ConsumeEvent("orders")
          public void onEvent(String message) { }
          void onObs(@Observes String e) { }
        }
        """);
    write(root, "demo/C6.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class C6 extends B6 {
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-consume-event-annotations"),
        metadata("quarkus-cdi-observer-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertEquals(1, entrypoints(facts, "demo.B6#onObs").size(),
        "the unscoped vetoed base registers its observer through the "
            + "child bean — the base's own annotations are moot under "
            + "the veto; facts: " + facts.frameworkFacts());
    assertEquals(0, entrypoints(facts, "demo.B6#onEvent").size(),
        "a ConsumeEvent consumer is registered only for bean classes — "
            + "consumers are not inherited and the base is vetoed; "
            + "facts: " + facts.frameworkFacts());
  }

  /**
   * K93 (P2.15 F5, RED): a scheduler-promoted child as observer
   * witness — a concrete vetoed `@ApplicationScoped` base with an
   * `@Observes` method, whose only child is UNSCOPED with an instance
   * `@Scheduled` (SchedulerProcessor's auto-add-scope promotes the
   * child to a bean — the adapter even emits its schedule). BOTH the
   * child's schedule and the base's inherited observer EMIT.
   */
  @Test
  void k93SchedulerPromotedChildWitnessEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k93/src/main/java");
    write(root, "demo/B7.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.inject.Vetoed;
        import jakarta.enterprise.event.Observes;
        @Vetoed
        @ApplicationScoped
        public class B7 {
          void onBaseEvent(@Observes String event) { }
        }
        """);
    write(root, "demo/C7.java", """
        package demo;
        import io.quarkus.scheduler.Scheduled;
        public class C7 extends B7 {
          @Scheduled(every = "9s")
          public void job() { }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-scheduler-annotations"),
        metadata("quarkus-cdi-observer-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertEquals(1, entrypoints(facts, "demo.C7#job").size(),
        "the unscooped child's instance schedule emits (the "
            + "auto-add-scope arm); facts: " + facts.frameworkFacts());
    assertEquals(1, entrypoints(facts, "demo.B7#onBaseEvent").size(),
        "the scheduler-promoted child witnesses the base's inherited "
            + "observer; facts: " + facts.frameworkFacts());
  }

  /**
   * K93b (P2.15 F5, PIN): the same base with an UNSCOPED child whose
   * only `@Scheduled` is STATIC — the raw-index static branch
   * schedules the METHOD but promotes NO bean (FV5), so the child is
   * NOT witness evidence: the base observer DECLINES while the static
   * schedule EMITS. The instance-only filter of the F5 mirror is new
   * code — mv17 guards this cell.
   */
  @Test
  void k93bStaticScheduledChildIsNotWitness() throws IOException {
    Path root = quarkusRoot("quarkus-k93b/src/main/java");
    write(root, "demo/B7s.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.inject.Vetoed;
        import jakarta.enterprise.event.Observes;
        @Vetoed
        @ApplicationScoped
        public class B7s {
          void onBaseEvent(@Observes String event) { }
        }
        """);
    write(root, "demo/C7s.java", """
        package demo;
        import io.quarkus.scheduler.Scheduled;
        public class C7s extends B7s {
          @Scheduled(every = "9s")
          public static void staticJob() { }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-scheduler-annotations"),
        metadata("quarkus-cdi-observer-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertEquals(1, entrypoints(facts, "demo.C7s#staticJob").size(),
        "the static raw-index arm schedules the method; facts: "
            + facts.frameworkFacts());
    assertEquals(0, entrypoints(facts, "demo.B7s#onBaseEvent").size(),
        "a static-only child is not bean evidence — no witness; "
            + "facts: " + facts.frameworkFacts());
  }

  /**
   * K94 (P2.15.1, RED — the F5 × abstract-arm interaction): an
   * ABSTRACT `@ApplicationScoped` base with `@Observes` plus an
   * UNSCOPED child with an instance `@Scheduled`. F5's witness serves
   * BOTH base arms (the shared per-key witness builder,
   * `witnessedObserverSignatureKeys`), so the
   * abstract base's observer EMITS; a wiring defect admitting the
   * scheduler set into only the vetoed path reddens this cell.
   */
  @Test
  void k94AbstractBaseSchedulerChildWitnessEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k94/src/main/java");
    write(root, "demo/AbBase.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class AbBase {
          void onBaseEvent(@Observes String event) { }
        }
        """);
    write(root, "demo/AbChild.java", """
        package demo;
        import io.quarkus.scheduler.Scheduled;
        public class AbChild extends AbBase {
          @Scheduled(every = "8s")
          public void job() { }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-scheduler-annotations"),
        metadata("quarkus-cdi-observer-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertEquals(1, entrypoints(facts, "demo.AbBase#onBaseEvent").size(),
        "the scheduler-promoted child witnesses the ABSTRACT base's "
            + "observer too (both arms share the witness); facts: "
            + facts.frameworkFacts());
  }

  /**
   * K95 (P2.15.1, PIN — the F4 asymmetry boundary): an UNSCOPED
   * ABSTRACT base with `@Observes` plus a scoped direct child STAYS
   * declined. The asymmetry inside the base predicate is inherited
   * from #172's accident-restoration boundary: ArC's index walk
   * registers an annotationless abstract base's observer equally,
   * and restoring that corner belongs to the #84/#94
   * un-annotated-base family — the vetoed corner F4 opened is
   * different (K92).
   */
  @Test
  void k95UnscopedAbstractBaseStaysDeclined() throws IOException {
    Path root = quarkusRoot("quarkus-k95/src/main/java");
    write(root, "demo/BareBase.java", """
        package demo;
        import jakarta.enterprise.event.Observes;
        public abstract class BareBase {
          void onBaseEvent(@Observes String event) { }
        }
        """);
    write(root, "demo/BareChild.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class BareChild extends BareBase {
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(0, entrypoints(facts, "demo.BareBase#onBaseEvent").size(),
        "the un-annotated-base shape stays with the #84/#94 family "
            + "(the #172 boundary); facts: " + facts.frameworkFacts());
  }

  /**
   * K31 (#172): same-package base WINS over an on-demand-imported
   * namesake in another package (JLS: on-demand is the weakest form —
   * it does not shadow same-package declarations).
   */
  @Test
  void k31InheritedObserverSamePackageBeatsOnDemand() throws IOException {
    Path root = quarkusRoot("quarkus-k31/src/main/java");
    write(root, "demo/AbstractBase.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class AbstractBase {
          void onDemoEvent(@Observes String event) { }
        }
        """);
    write(root, "base/AbstractBase.java", """
        package base;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class AbstractBase {
          void onImportedEvent(@Observes String event) { }
        }
        """);
    write(root, "demo/ConcreteChild.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import base.*;
        @ApplicationScoped
        public class ConcreteChild extends AbstractBase { }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(1, entrypoints(facts, "demo.AbstractBase#onDemoEvent").size(),
        "the same-package base wins over the on-demand namesake; facts: "
            + facts.frameworkFacts());
    assertTrue(entrypoints(facts, "base.AbstractBase#onImportedEvent").isEmpty(),
        "the on-demand namesake is not the resolved superclass; facts: "
            + facts.frameworkFacts());
  }

  /**
   * K32 (#172): base simple name importable on demand from TWO selected
   * packages ⇒ ambiguous ⇒ declined (abstention on unresolved binding).
   */
  @Test
  void k32InheritedObserverAmbiguousOnDemandDeclined() throws IOException {
    Path root = quarkusRoot("quarkus-k32/src/main/java");
    write(root, "base1/AbstractBase.java", """
        package base1;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class AbstractBase {
          void onFirstEvent(@Observes String event) { }
        }
        """);
    write(root, "base2/AbstractBase.java", """
        package base2;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class AbstractBase {
          void onSecondEvent(@Observes String event) { }
        }
        """);
    write(root, "demo/ConcreteChild.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import base1.*;
        import base2.*;
        @ApplicationScoped
        public class ConcreteChild extends AbstractBase { }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertTrue(facts.frameworkFacts().stream()
        .filter(f -> f.relationshipType().equals("framework_entrypoint"))
        .filter(f -> f.callee().endsWith("#onFirstEvent")
            || f.callee().endsWith("#onSecondEvent"))
        .toList().isEmpty(),
        "an ambiguous on-demand binding declines rather than guessing; "
            + "facts: " + facts.frameworkFacts());
  }

  /**
   * K33 (#172, pairwise static × inherited; grounded in #213): a STATIC
   * @Observes method on the base with a qualifying subclass ⇒ emits.
   * First-hand receipt (RESOLUTION-213, arc-processor 3.40.1 javap):
   * BeanDeployment.findBeans collects @Observes methods with NO
   * staticness filter (offsets 1015–1048), the inherited superclass walk
   * (813–1221) shares that collection path, and ObserverGenerator
   * explicitly supports static observer invocation (Modifier.isStatic
   * branch) — so ArC registers and invokes the static inherited observer
   * for the subclass bean. Formerly pinned as an adapter-consistency
   * contract only ("not an ArC claim"); upgraded to the grounded claim
   * by #213.
   */
  @Test
  void k33InheritedObserverStaticMethodEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k33/src/main/java");
    write(root, "demo/AbstractBase.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class AbstractBase {
          static void onStaticEvent(@Observes String event) { }
        }
        """);
    write(root, "demo/ConcreteChild.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class ConcreteChild extends AbstractBase { }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(1, entrypoints(facts, "demo.AbstractBase#onStaticEvent").size(),
        "the inherited arm is consistent with the direct arm on static "
            + "@Observes methods; facts: " + facts.frameworkFacts());
  }

  /**
   * K96 (#213, the direct/candidate-channel half of the static ×
   * @Observes pairwise): a concrete @ApplicationScoped class declaring a
   * STATIC @Observes method ⇒ emits. First-hand receipt
   * (RESOLUTION-213): ArC 3.40.1 registers static observers on the
   * direct class sweep exactly as on the inherited walk
   * (BeanDeployment.findBeans has no staticness filter in either path,
   * and ObserverGenerator emits a static invocation), so declining the
   * direct arm would fabricate. Symmetric kill cell with K33: a future
   * staticness gate slipping into either the candidate conjunct of
   * isBeanDeclared (isQuarkusBeanCandidateDeclared) or Gate.BEAN
   * itself redds this pin or both.
   */
  @Test
  void k96DirectStaticObservesOnConcreteBeanEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k96/src/main/java");
    write(root, "demo/StaticObserver.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public class StaticObserver {
          static void onStaticEvent(@Observes String event) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(1, entrypoints(facts, "demo.StaticObserver#onStaticEvent").size(),
        "ArC 3.40.1 registers and invokes static observers on concrete "
            + "bean classes (RESOLUTION-213 receipts); facts: "
            + facts.frameworkFacts());
  }

  /**
   * K34 (#172, residual pin): type-annotated superclass spelling
   * ({@code extends @Marker Base}, legal per JLS 9.7.4) ⇒ declined —
   * typeNames strips generics but not type annotations, so the spelling
   * resolves to nothing. False decline (safe direction), identical to
   * the Quartz arm-B behavior on the same shape.
   */
  @Test
  void k34InheritedObserverAnnotatedSuperclassSpellingDeclined() throws IOException {
    Path root = quarkusRoot("quarkus-k34/src/main/java");
    write(root, "demo/Marker.java", """
        package demo;
        import java.lang.annotation.ElementType;
        import java.lang.annotation.Target;
        @Target(ElementType.TYPE_USE)
        @interface Marker { }
        """);
    write(root, "demo/AbstractBase.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class AbstractBase {
          void onBaseEvent(@Observes String event) { }
        }
        """);
    write(root, "demo/ConcreteChild.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class ConcreteChild extends @Marker AbstractBase { }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertTrue(entrypoints(facts, "demo.AbstractBase#onBaseEvent").isEmpty(),
        "a type-annotated superclass spelling does not resolve (safe "
            + "decline, documented residual); facts: "
            + facts.frameworkFacts());
  }

  /**
   * K15 (pin, review round 1): record + @ApplicationScoped + instance
   * @Scheduled ⇒ emits — the record kind through Gate.BEAN_OR_DECLARED_STATIC
   * (K11 pins records through the @Observes Gate.BEAN arm only; this is the
   * pairwise cell that reddens first if the scheduled-task gate ever
   * diverges from the listener gate).
   */
  @Test
  void k15RecordBeanScheduledEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k15/src/main/java");
    write(root, "demo/RecordScheduled.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import io.quarkus.scheduler.Scheduled;
        @ApplicationScoped
        public record RecordScheduled(String name) {
          @Scheduled(every = "5s")
          public void tick() { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_SCHEDULER);
    assertEquals(1, entrypoints(facts, "demo.RecordScheduled#tick").size(),
        "records are Arc bean-candidate kinds through the scheduled gate; "
            + "facts: " + facts.frameworkFacts());
  }


  // ------------------------------------------------------------------
  // C cells (issue #160: contract-level DEFINITE ceiling pins)
  // ------------------------------------------------------------------

  private static final List<AnalysisContext.FrameworkMetadata> ALL_SPRING_ENTRYPOINT_METADATA =
      List.of(
          metadata("spring-listener-annotations"),
          metadata("spring-scheduling-annotations"),
          metadata("spring-quartz-job-registrations"));

  /**
   * C1 (PIN, issue #160): the spring kitchen-sink context — listener,
   * scheduling, AND quartz families all observed together, a context no
   * earlier cell declares — still caps every framework_entrypoint fact
   * at POSSIBLE. The ceiling is intrinsic to the certainty semantics
   * (registration and activation are runtime container state, the E4
   * gap in PLAN-160 §1), not an artifact of partial metadata: no
   * source-annotation contract, however complete, promotes these
   * families to DEFINITE. Resolves the #160 re-evaluation per family.
   */
  @Test
  void c1AllSpringFamiliesObservedStillCapsAtPossible() throws IOException {
    Path root = springRoot("c1-kitchen-sink/src/main/java");
    write(root, "demo/OrderListener.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.kafka.annotation.KafkaListener;
        @Component
        public class OrderListener {
          @KafkaListener(topics = "orders", groupId = "g")
          public void onKafka(String message) { }
        }
        """);
    write(root, "demo/BatchScheduler.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.scheduling.annotation.Scheduled;
        @Component
        public class BatchScheduler {
          @Scheduled(fixedRate = 5000)
          public void tick() { }
        }
        """);
    writeQuartzPair(root, "return JobBuilder.newJob(MyJob.class).build();");

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.SPRING_BOOT, root, ALL_SPRING_ENTRYPOINT_METADATA);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(facts, "demo.OrderListener#onKafka").certainty());
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(facts, "demo.BatchScheduler#tick").certainty());
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(facts, "demo.MyJob#execute").certainty());
    assertTrue(facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("framework_entrypoint"))
        .noneMatch(item -> item.certainty() == SemanticCallFacts.Certainty.DEFINITE),
        "the entrypoint ladder never reaches DEFINITE (#160); facts: "
            + facts.frameworkFacts());
    assertEquals("false", entrypoint(facts, "demo.OrderListener#onKafka")
        .evidence().get(0).attributes().get("registrationMetadataObserved"));
    assertEquals("spring-listener-annotations", entrypoint(facts, "demo.OrderListener#onKafka")
        .evidence().get(0).attributes().get("annotationMetadata"));
    assertEquals("true", quartzEntrypoints(facts).get(0)
        .evidence().get(0).attributes().get("registrationMetadataObserved"));
    assertTrue(entrypoint(facts, "demo.MyJob#execute").limitation()
        .contains("runtime container state"),
        "the quartz limitation names the runtime gap; facts: " + facts.frameworkFacts());
  }

  private static final List<AnalysisContext.FrameworkMetadata> ALL_QUARKUS_ENTRYPOINT_METADATA =
      List.of(
          metadata("quarkus-cdi-observer-annotations"),
          metadata("quarkus-consume-event-annotations"),
          metadata("quarkus-scheduler-annotations"));

  /**
   * C2 (PIN, issue #160): the quarkus kitchen-sink context — observer,
   * consume-event, AND scheduler families all observed together
   * ({@code quarkus-scheduler-annotations} is never combined in any
   * earlier cell) — still caps every framework_entrypoint fact at
   * POSSIBLE. The Quarkus build-time augmentation nuance (registration
   * baked at build, activation still runtime) does not change the
   * ceiling; see PLAN-160 §2.
   */
  @Test
  void c2AllQuarkusFamiliesObservedStillCapsAtPossible() throws IOException {
    Path root = quarkusRoot("c2-kitchen-sink/src/main/java");
    write(root, "demo/DualScoped.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        import io.quarkus.vertx.ConsumeEvent;
        @ApplicationScoped
        public class DualScoped {
          @ConsumeEvent("orders")
          public void onConsume(String message) { }
          public void onObserve(@Observes String event) { }
        }
        """);
    write(root, "demo/RecordScheduled.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import io.quarkus.scheduler.Scheduled;
        @ApplicationScoped
        public record RecordScheduled(String name) {
          @Scheduled(every = "5s")
          public void tick() { }
        }
        """);

    SemanticCallFacts facts =
        analyze(AnalysisContext.Framework.QUARKUS, root, ALL_QUARKUS_ENTRYPOINT_METADATA);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(facts, "demo.DualScoped#onConsume").certainty());
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(facts, "demo.DualScoped#onObserve").certainty());
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        entrypoint(facts, "demo.RecordScheduled#tick").certainty());
    assertTrue(facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("framework_entrypoint"))
        .noneMatch(item -> item.certainty() == SemanticCallFacts.Certainty.DEFINITE),
        "the entrypoint ladder never reaches DEFINITE (#160); facts: "
            + facts.frameworkFacts());
    assertEquals("false", entrypoint(facts, "demo.DualScoped#onConsume")
        .evidence().get(0).attributes().get("registrationMetadataObserved"));
    assertEquals("quarkus-consume-event-annotations",
        entrypoint(facts, "demo.DualScoped#onConsume")
            .evidence().get(0).attributes().get("annotationMetadata"));
    assertTrue(entrypoint(facts, "demo.DualScoped#onConsume").limitation()
        .contains("runtime container state"),
        "the listener limitation names the runtime gap; facts: " + facts.frameworkFacts());
  }

  /** Writes the canonical arm-A job + registrar pair with a custom call. */
  private void writeQuartzPair(Path root, String registrarCall) throws IOException {
    write(root, "demo/MyJob.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyJob implements Job {
          public void execute(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    write(root, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        @Configuration
        public class Config {
          @Bean
          public JobDetail myJobDetail() {
            %s
          }
        }
        """.formatted(registrarCall));
  }


  // ------------------------------------------------------------------
  // #246 item A — the `unknown` sentinel design root (PLAN-246 §A).
  // Cells re-derived for MAIN's seams (main has no member-level
  // injection gate and no per-signature witness channel; the
  // fabrication paths below are the main-reachable ones, verified
  // by the round-1..3 plan reviews).
  // ------------------------------------------------------------------

  /**
   * K134 (#246 §A, RED on main): the `unknown` sentinel collision on
   * the INJECTION mint. Main gates fields only at FILE level, so an
   * anonymous `@Inject` member inside a CANDIDATE file mints with the
   * colliding owner "unknown" — a fabricated attribution to the REAL
   * default-package class named unknown (a false DEFINITE: caller
   * string indistinguishable from the real class's own member). The
   * real class's own injection keeps its fact.
   */
  @Test
  void k134AnonymousInjectionFabricationDeclines() throws IOException {
    Path root = quarkusRoot("quarkus-k134/src/main/java");
    write(root, "unknown.java", """
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public class unknown {
          @Inject Helper134 helper;
        }
        """);
    write(root, "Helper134.java", """
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper134 { }
        """);
    write(root, "Outer134.java", """
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public class Outer134 {
          Object anonymous = new Runnable() {
            @Inject Missing134 missing;
            @Override public void run() { }
          };
        }
        """);
    write(root, "Missing134.java", """
        public class Missing134 { }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("unknown#helper"))
            .count(),
        "the REAL class named unknown keeps its own \u0040Inject member "
            + "(the sentinel fix never touches real members); facts: "
            + injections);
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("unknown#missing"))
            .count(),
        "the ANONYMOUS member's owner must not attribute to the real "
            + "class named unknown — no fabricated unknown#missing "
            + "injection fact; facts: " + injections);
    String injectionsMarker = String.valueOf((char) 0xE000);
    assertTrue(injections.stream()
            .noneMatch(item -> item.caller().contains(injectionsMarker)
                || item.callee().contains(injectionsMarker)),
        "the raw U+E000 marker never leaks into any injection fact "
            + "(the decline rows own this pin — the mutation receipt "
            + "for the field-arm guard); facts: " + injections);
  }

  /**
   * K144 (#246 §A, RED on main): the observer mint-side borrow. A real
   * class named unknown earns observer evidence through a canonical
   * \u0040ConsumeEvent promotion; an anonymous \u0040Observes method in ANOTHER
   * file also reports owner "unknown" and BORROWS that evidence on
   * main (the Gate.BEAN membership test is name-based, entrypoint
   * scan at FrameworkEntrypointScanning:474) — minting unknown#onEvent
   * for a method the real class never declared. Post-fix the borrow
   * declines; the real class's own listener keeps its fact.
   */
  @Test
  void k144AnonymousObserverBorrowDeclines() throws IOException {
    Path root = quarkusRoot("quarkus-k144/src/main/java");
    write(root, "unknown.java", """
        import io.quarkus.vertx.ConsumeEvent;
        public class unknown {
          @ConsumeEvent
          void onConsume(String event) { }
        }
        """);
    write(root, "Outer144.java", """
        import jakarta.enterprise.event.Observes;
        public class Outer144 {
          Object anonymous = new Runnable() {
            void onEvent(\u0040Observes String event) { }
            @Override public void run() { }
          };
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-consume-event-annotations"),
        metadata("quarkus-cdi-observer-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertEquals(1, entrypoints(facts, "unknown#onConsume").size(),
        "the REAL class's own \u0040ConsumeEvent listener keeps its fact "
            + "(control); facts: " + facts.frameworkFacts());
    assertEquals(0, entrypoints(facts, "unknown#onEvent").size(),
        "the ANONYMOUS \u0040Observes method's owner collides with the real "
            + "class named unknown but must not BORROW its evidence — "
            + "no unknown#onEvent message_listener fact; facts: "
            + facts.frameworkFacts());
  }

  /**
   * K145 (#246 §A, RED on main, re-derived for main's channels): an
   * anonymous \u0040Scheduled method inside the REAL class named unknown.
   * Main's scheduled-task gate is BEAN_OR_DECLARED_STATIC and resolves
   * the declaring type by NAME, so the anonymous method mints the
   * scheduled_task fact unknown#phantom attributed to the real class
   * (a member it never declared), and the promotion builders record
   * unknown on evidence earned from the anonymous body (main's
   * scheduler channel is witness-only, R3, so the mint is the
   * main-observable surface). The declared control keeps its fact.
   */
  @Test
  void k145AnonymousScheduleDoesNotMintOrPromote() throws IOException {
    Path root = quarkusRoot("quarkus-k145/src/main/java");
    write(root, "unknown.java", """
        import io.quarkus.scheduler.Scheduled;
        public class unknown {
          Object anonymous = new Runnable() {
            \u0040Scheduled(every = "1s")
            void phantom() { }
            @Override public void run() { }
          };
        }
        """);
    write(root, "Real145.java", """
        import io.quarkus.scheduler.Scheduled;
        public class Real145 {
          \u0040Scheduled(every = "2s")
          void tick() { }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-scheduler-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertEquals(0, entrypoints(facts, "unknown#phantom").size(),
        "the ANONYMOUS method's schedule fact must not attribute to the "
            + "real class named unknown; facts: " + facts.frameworkFacts());
    assertEquals(1, entrypoints(facts, "Real145#tick").size(),
        "the DECLARED schedule keeps its fact (control); facts: "
            + facts.frameworkFacts());
  }

  /**
   * K148 (#246 §A, k148 hygiene cell): the previously UNGATED
   * generated-facts seam (the FV11 route precedent never reached
   * generatedMethods). Two generated-root arms — a COMPACT implicit
   * file and an EXPLICIT class file, each with an anonymous-body
   * method — MINT fabricated generated_implementation facts on main
   * (unknown#hop for the implicit arm via the position-sensitive
   * factOwner chain; GenNon#hopAnon for the explicit arm via the
   * position-blind flat typeName). Post-fix both decline (the FV11-
   * style positional gate); the declared member method of the
   * compact file keeps its true-owner fact (the j29n control), and
   * an anonymous-body REFLECTION site still emits its open-world
   * unknown#run dynamic fact through the displayOwner alias — with
   * NO fact string ever carrying the raw U+E000 marker.
   */
  @Test
  void k148GeneratedAnonymousMembersDeclineReflectionSurvives() throws IOException {
    Path root = springRoot("k148-generated/src/main/java");
    write(root, "App.java", """
        public class App { }
        """);
    Path generatedRoot = root.getParent().resolve("generated-src/main/java");
    write(generatedRoot, "GenCompact.java", """
        Object holder = new Runnable() {
          void hop() { }
          public void run() { }
        };
        void plain() { }
        """);
    write(generatedRoot, "GenNon.java", """
        class GenNon {
          Object holder = new Runnable() {
            void hopAnon() { }
            public void run() { }
          };
        }
        """);

    AnalysisContext context = AnalysisContext.builder()
        .id("quarkus-production")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("java21-quarkus")
        .javaRelease(25)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve("classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", root, AnalysisContext.Scope.PRODUCTION, true)
        .generatedSourceRoot("generated-src/main/java", generatedRoot,
            AnalysisContext.Scope.PRODUCTION, true, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-generated-source-root", "generated_source_root",
            AnalysisContext.MetadataStatus.OBSERVED, "generated-src/main/java"))
        .build();
    SemanticCallFacts facts =
        new JavaAnalysisAdapter().analyze(context, AnalysisGraph.empty());
    List<SemanticCallFacts.Fact> generated = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("generated_implementation"))
        .toList();
    assertEquals(0, generated.stream()
            .filter(item -> item.callee().equals("unknown#hop")
                || item.callee().equals("unknown#run"))
            .count(),
        "the implicit generated file's ANONYMOUS-body methods must not "
            + "mint with the colliding owner spelling; facts: " + generated);
    assertEquals(0, generated.stream()
            .filter(item -> item.callee().equals("GenNon#hopAnon")
                || item.callee().equals("GenNon#run"))
            .count(),
        "the explicit generated file's ANONYMOUS-body methods must not "
            + "mint as members of the real class GenNon (GenNon has no "
            + "hopAnon — a fabricated member on a real type, "
            + "DEFINITE-capable); facts: " + generated);
    assertTrue(generated.stream()
            .anyMatch(item -> item.callee().equals("GenCompact#plain")),
        "the compact file's DECLARED method keeps its true-owner "
            + "generated fact (the j29n control); facts: " + generated);

    // The open-world REFLECTION arm: an anonymous body's member doing
    // Class.forName still produces its dynamic fact, display-aliased —
    // and the raw marker never appears in any fact or evidence string.
    Path reflectRoot = springRoot("quarkus-k148-reflect/src/main/java");
    write(reflectRoot, "Reflect148.java", """
        public class Reflect148 {
          Object anonymous = new Runnable() {
            public void run() throws ReflectiveOperationException {
              Class.forName("demo.Missing148");
            }
          };
        }
        """);
    SemanticCallFacts reflected = analyzeWithDynamicFeatures(reflectRoot, 17);
    String marker = "\uE000";
    assertTrue(reflected.providerFacts().stream()
            .filter(item -> item.relationshipType().equals("reflection"))
            .filter(item -> item.caller().equals("unknown#run"))
            .anyMatch(item -> item.evidence().stream()
                .anyMatch(evidence -> evidence.symbols().contains("Class.forName"))),
        "the anonymous REFLECTION member's open-world dynamic fact still "
            + "emits with the display-aliased unknown#run caller (never "
            + "declined, never raw-marked); facts: " + reflected.providerFacts());
    assertTrue(reflected.providerFacts().stream()
                .filter(item -> item.relationshipType().equals("reflection"))
                .noneMatch(item -> item.caller().contains(marker)
                    || item.evidence().stream()
                        .anyMatch(evidence -> evidence.toString().contains(marker))),
        "the raw U+E000 marker never appears in any REFLECTION fact "
            + "(the displayOwner alias owns every render); facts: "
            + reflected.providerFacts());
    assertTrue(facts.frameworkFacts().stream()
            .noneMatch(item -> item.callee().contains(marker)
                || item.caller().contains(marker)),
        "the raw U+E000 marker never appears in any generated fact, "
            + "caller or callee; facts: " + facts.frameworkFacts());
  }

  /**
   * K149 (#246 §A, boundary + de-collision pins; EMPIRICAL CORRECTION,
   * received in the RED run): near-named real classes (unknow, unknown,
   * unknowns, Unknown) coexist with a producer method inside the REAL
   * class unknown. The round-3 review predicted the inherited-member
   * precedence verdict change (JLS 6.4.1: inside unknown extends
   * Parent, the simple name Widget binds to Parent.Widget, so the
   * consumer's \u0040Inject of the same-package SIBLING Widget must not
   * resolve to the producer) would fire as a WRONG resolution on main
   * — the RED run DISPROVED the red half: on main the sentinel filter
   * drops the owner chain but the fallback channels (declared/known
   * type resolution) already reach the correct no-resolution verdict,
   * so no false resolution fires pre-fix. The cell therefore pins as
   * a REGRESSION guard (green before AND after): (a) the consumer's
   * \u0040Inject of the sibling Widget never resolves to unknown#widget —
   * the INHERITED Parent.Widget binding must survive the sentinel fix; (b)
   * every near-named REAL class keeps its own injection facts (prefix/
   * suffix-OVERLAP and case probes against over-correction). If the
   * displayOwner/marker change ever re-introduces the drop or
   * over-corrects, this cell reds.
   */
  @Test
  void k149NearNamedUnknownClassesKeepFactsAndLexicalPrecedenceRestored()
      throws IOException {
    Path root = quarkusRoot("quarkus-k149/src/main/java");
    write(root, "Parent.java", """
        public class Parent {
          public static class Widget { }
        }
        """);
    write(root, "Widget.java", """
        public class Widget { }
        """);
    write(root, "unknown.java", """
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.inject.Produces;
        \u0040ApplicationScoped
        public class unknown extends Parent {
          \u0040Produces
          public Widget widget() { return null; }
        }
        """);
    write(root, "casedir/Unknown.java", """
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        \u0040ApplicationScoped
        public class Unknown {
          \u0040Inject Support wCase;
        }
        """);
    // #246 §CR1 P5 (CR-7): the case-variant probe lives in its OWN
    // DIRECTORY (the thread's own fix) — one file per case spelling
    // defeats the case-insensitive-filesystem collision that clobbered
    // the fixtures (Unknown.java overwrote unknown.java on macOS,
    // corrupting every local k149 run; CI's case-sensitive FS masked
    // it). An in-file merge was tried and REJECTED by run: two types in
    // unknown.java trip the multi_type_file javac abstention, the
    // producer keeps its textual sibling binding, and the de-collision
    // assertion false-reds — a directory keeps every declaration in
    // its own single-type file.
    write(root, "WidgetConsumer.java", """
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        \u0040ApplicationScoped
        public class WidgetConsumer {
          \u0040Inject Widget widget;
        }
        """);
    write(root, "Support.java", """
        public class Support { }
        """);
    write(root, "unknow.java", """
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        \u0040ApplicationScoped
        public class unknow {
          \u0040Inject Support wUnknow;
        }
        """);
    write(root, "unknowns.java", """
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        \u0040ApplicationScoped
        public class unknowns {
          \u0040Inject Support wUnknowns;
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("WidgetConsumer#widget"))
            .filter(item -> item.callee().startsWith("unknown#widget"))
            .count(),
        "the producer inside the REAL class unknown binds its return "
            + "type to the INHERITED Parent.Widget (JLS 6.4.1) — the "
            + "consumer's \u0040Inject of the same-package SIBLING Widget "
            + "must NEVER resolve to unknown#widget, before the fix "
            + "(fallback channels already decline, per the RED-run "
            + "receipt) and after (the inherited-member binding must "
            + "survive the marker change); facts: " + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("unknow#wUnknow")).count(),
        "the near-named real class unknow keeps its injection fact "
            + "(prefix-OVERLAP probe: no over-correction); facts: "
            + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("unknowns#wUnknowns")).count(),
        "the near-named real class unknowns keeps its injection fact "
            + "(suffix-OVERLAP probe); facts: " + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("Unknown#wCase")).count(),
        "the case-variant real class Unknown keeps its injection fact; "
            + "facts: " + injections);
  }


  // ------------------------------------------------------------------
  // #246 item B — the member-type-shadows-import family (PLAN-246 §B).
  // ------------------------------------------------------------------

  /**
   * K133 (#246 §B, RED on main): a member {@code @interface Scheduled}
   * shadows the single-type import (JLS 6.4.1) — the simple spelling is
   * NOT the canonical scheduler annotation. On main's
   * canonicalAnnotationOccurrences (no member-shadow guard) the simple
   * spelling admits: the schedule fact mints AND the class gains a
   * promotion it never earned, admitting its own un-promoted
   * \u0040Observes method. Post-guard: neither the schedule nor the
   * promotion exists, and the class's \u0040Observes declines for lack of
   * bean evidence.
   */
  @Test
  void k133MemberAnnotationShadowDoesNotPromote() throws IOException {
    Path root = quarkusRoot("quarkus-k133/src/main/java");
    write(root, "demo/Shadow133.java", """
        package demo;
        import io.quarkus.scheduler.Scheduled;
        import jakarta.enterprise.event.Observes;
        public class Shadow133 {
          public @interface Scheduled { String every(); }
          \u0040Scheduled(every = "1s")
          public void tick() { }
          void onEvent(\u0040Observes String event) { }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-scheduler-annotations"),
        metadata("quarkus-cdi-observer-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertEquals(0, entrypoints(facts, "demo.Shadow133#tick").size(),
        "the member \u0040interface Scheduled shadows the single-type "
            + "import (JLS 6.4.1) — the simple spelling is not the "
            + "canonical scheduler annotation, so neither the "
            + "schedule nor a promotion exists; facts: "
            + facts.frameworkFacts());
    assertEquals(0, entrypoints(facts, "demo.Shadow133#onEvent").size(),
        "no false promotion — the class's own \u0040Observes has no "
            + "bean evidence and declines; facts: "
            + facts.frameworkFacts());
  }

  /**
   * K142 (#246 §B, RED on main): a same-CU MEMBER {@code @interface
   * Produces} shadows the single-type import at its enclosing scope —
   * the member-annotated method is NOT a CDI producer. On main's
   * cdiProducerAnnotation (import check only) the lookalike forms a
   * producer candidate and the consumer's injection resolves to it
   * (the false-DEFINITE direction). Post-guard the lookalike declines;
   * nothing resolves to it.
   */
  @Test
  void k142ProducesMemberNamesakeDeclines() throws IOException {
    Path root = quarkusRoot("quarkus-k142/src/main/java");
    write(root, "demo/Farm142.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.inject.Produces;
        \u0040ApplicationScoped
        public class Farm142 {
          public @interface Produces { String value() default ""; }
          \u0040Produces
          Widget142 produce() { return null; }
        }
        """);
    write(root, "demo/Widget142.java", """
        package demo;
        public class Widget142 { }
        """);
    write(root, "demo/WidgetConsumer142.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        \u0040ApplicationScoped
        public class WidgetConsumer142 {
          \u0040Inject Widget142 widget;
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(0, injections.stream()
            .filter(item -> item.callee().startsWith("demo.Farm142#produce"))
            .count(),
        "the member @interface Produces shadows the canonical import "
            + "(JLS 6.4.1) — the member-annotated produce() is NOT a "
            + "CDI producer, no producer candidate forms, and the "
            + "consumer's injection does not resolve to it; facts: "
            + injections);
  }

  /**
   * K143 (#246 §B; EMPIRICAL CORRECTION, RED run): the wildcard-import
   * producer is REAL (the DDbGR inversion twin); the top-level
   * {@code @interface Produces} shadows the on-demand import CU-wide
   * (JLS 6.4.1). On the REFERENCE branch this cell was RED (the guard
   * existed and its first draft inverted); on MAIN, where no guard
   * exists, the RED run shows both halves already hold — the wildcard
   * producer resolves uniquely and NOTHING resolves to the lookalike
   * (the same-file top-level namesake blocks the {@code Produces}
   * candidate from forming on main's own multi-type/ambiguity
   * channels). The cell therefore pins as a REGRESSION guard: the §B
   * producers guard must keep the wildcard producer's resolution and
   * must not admit the namesake (or the cell reds either way).
   */
  @Test
  void k143WildcardImportProducerEmitsTopLevelNamesakeDeclines() throws IOException {
    Path root = quarkusRoot("quarkus-k143/src/main/java");
    write(root, "demo/WildProd143.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.inject.*;
        \u0040ApplicationScoped
        public class WildProd143 {
          \u0040Produces
          Widget143 produce() { return null; }
        }
        """);
    write(root, "demo/Widget143.java", """
        package demo;
        public class Widget143 { }
        """);
    write(root, "demo/WildConsumer143.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        \u0040ApplicationScoped
        public class WildConsumer143 {
          \u0040Inject Widget143 widget;
        }
        """);
    // #246 §CR1 P6 (CR-8): the namesake fixture moves to its own package —
    // a package-private top-level @interface Produces in the SAME package
    // also shadows the WILDCARD import in WildProd143 (same-package
    // binding beats on-demand, JLS 6.5.5/7.5.1), parasitizing the
    // wildcard-positive control; in its own package the control binds the
    // canonical import for the first time. The same-package shadow ARM
    // itself stays the documented #243 residual (boundary rule).
    write(root, "other/NamesakeProd143.java", """
        package other;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.inject.*;
        import demo.Widget143;
        @interface Produces { }
        \u0040ApplicationScoped
        public class NamesakeProd143 {
          \u0040Produces
          Widget143 lookalike() { return null; }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-cdi-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("WildConsumer143#widget"))
            .filter(item -> item.callee().startsWith("demo.WildProd143#produce"))
            .count(),
        "the wildcard-import producer is REAL: the consumer's "
            + "injection resolves to demo.WildProd143#produce (the "
            + "namesake guard requires an actual top-level Produces "
            + "DECLARATION, not an empty stream — the DDbGR "
            + "inversion); facts: " + injections);
    assertEquals(0, injections.stream()
            .filter(item -> item.callee().startsWith("other.NamesakeProd143#lookalike"))
            .count(),
        "the TOP-LEVEL @interface Produces shadows the on-demand "
            + "import CU-wide (JLS 6.4.1) — the lookalike is no "
            + "producer and NOTHING resolves to it; facts: "
            + injections);
  }

  /**
   * K147 (#246 §B; EMPIRICAL CORRECTION, RED run): a REAL TOP-LEVEL
   * type whose name CONTAINS {@code $} — {@code Farm$X} declared
   * beside {@code Farm}, with the member {@code @interface Produces}
   * inside {@code Farm}. On MAIN the RED run shows both halves already
   * hold: the Farm$X producer resolves and nothing resolves to the
   * genuinely-nested namesake (main's own channels decline the
   * same-file namesake here). The cell pins as a REGRESSION guard
   * through the §B containment-Test swap (memberTypeShadowsImport's
   * \$-prefix test → ownerNestedInEnclosing positional containment):
   * the \$-in-name top-level type must never read as nested inside
   * Farm (pre-swap the quartz-family guard would have; the swap must
   * keep this producer's resolution intact).
   */
  @Test
  void k147DollarNamedTopLevelTypeNotTreatedAsNested() throws IOException {
    Path root = quarkusRoot("quarkus-k147/src/main/java");
    write(root, "demo/Farm$X.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.inject.Produces;
        \u0040ApplicationScoped
        public class Farm$X {
          \u0040Produces
          Widget147 real() { return null; }
        }
        class Farm {
          public @interface Produces { String value() default ""; }
          \u0040Produces
          Widget147 lookalike() { return null; }
        }
        """);
    write(root, "demo/Widget147.java", """
        package demo;
        public class Widget147 { }
        """);
    write(root, "demo/WidgetConsumer147.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        \u0040ApplicationScoped
        public class WidgetConsumer147 {
          \u0040Inject Widget147 widget;
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, injections.stream()
            .filter(item -> item.callee().startsWith("demo.Farm$X#real"))
            .count(),
        "the top-level Farm$X's REAL producer resolves — positional "
            + "containment reads declaration offsets, a $-in-NAME is "
            + "not nesting; facts: " + injections);
    assertEquals(0, injections.stream()
            .filter(item -> item.callee().startsWith("demo.Farm#lookalike"))
            .count(),
        "the GENUINELY nested member-namesake method inside Farm "
            + "still declines (its member @interface Produces shadows "
            + "the import at its own scope); facts: " + injections);
  }


  // ------------------------------------------------------------------
  // #246 item F — the root mask chain transplant (PLAN-246 §F):
  // maskAnnotationArguments becomes
  // argMask(maskStringLiterals(stripComments(source))) internally; the
  // four literal-swallow shapes below all reach main's literal-blind
  // masks (verified anchors in PLAN-246 preflight).
  // ------------------------------------------------------------------

          /**
   * K132 (#246 §F, the chain-invariant probe — GREEN on main for the
   * byte-identity arms by construction, load-bearing post-transplant):
   * the internal chain's three steps are each 1:1 length-preserving,
   * idempotent on their own output, and the composite is byte-identical
   * for literal- and comment-free input. External chains at call sites
   * are redundant-but-harmless (the K126/K127 history) — this probe is
   * the contract that keeps them that way.
   */
  @Test
  void k132MaskChainInvariants() {
    String plain = "public class Plain { @Override public String run() { return ok; } }";
    assertEquals(plain,
        SourceMetadataScanner.maskAnnotationArguments(plain),
        "byte-identity for literal- and comment-free input (the "
            + "redundant-external-chain contract)");
    assertEquals(
        SourceMetadataScanner.maskAnnotationArguments(
            SourceMetadataScanner.maskAnnotationArguments(plain)),
        SourceMetadataScanner.maskAnnotationArguments(plain),
        "idempotence on own output");
    String literals = "class L { String a = \"@c(\"; @Override String run() { return \")\"; } }";
    assertEquals(literals.length(),
        SourceMetadataScanner.maskAnnotationArguments(literals).length(),
        "1:1 length preservation (position consumers unaffected)");
    assertEquals(
        SourceMetadataScanner.maskAnnotationArguments(
            SourceMetadataScanner.maskAnnotationArguments(literals)),
        SourceMetadataScanner.maskAnnotationArguments(literals),
        "idempotence on own output with literals present");
  }


  // ------------------------------------------------------------------
  // #246 item C — the static/final injected-member contract (CDI 4.1
  // §3.6; PLAN-246 §C). Implemented UNDER the §F hasModifier behavior
  // (sequencing A->B->F->C).
  // ------------------------------------------------------------------

  /**
   * K146 (#246 §C, RED on main): CDI 4.1 §3.6 — an injected field is a
   * NON-STATIC, NON-FINAL field of a bean class, and only a non-static
   * method can be an initializer. On main, static/final fields and
   * static initializer methods all mint injection facts (the
   * merge-base DFTIp behavior, top-level and nested alike). The
   * leading-modifier spells cover the round-2 probe-proven regex hole
   * (INJECT_FIELD anchors at \u0040, so modifiers BEFORE the annotation
   * sit outside any annotation-following group — both spell orders
   * decline).
   */
  @Test
  void k146StaticAndFinalInjectionMembersDecline() throws IOException {
    Path root = quarkusRoot("quarkus-k146/src/main/java");
    write(root, "demo/H146.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        \u0040ApplicationScoped
        public class H146 { }
        """);
    write(root, "demo/T146.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        \u0040ApplicationScoped
        public class T146 {
          \u0040Inject static H146 staticField;
          \u0040Inject final H146 finalField = null;
          \u0040Inject H146 instanceField;
          \u0040Inject static void staticInit(H146 helper) { }
          \u0040Inject void instanceInit(H146 helper) { }
          static \u0040Inject H146 staticFirst;
          final \u0040Inject H146 finalFirst = null;
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("T146#staticField")
                || item.caller().contains("T146#finalField")
                || item.caller().contains("T146#staticInit")
                || item.caller().contains("T146#staticFirst")
                || item.caller().contains("T146#finalFirst"))
            .count(),
        "static/final members are never injection points (CDI 4.1 §3.6, "
            + "BOTH spell orders) — no fabricated facts; facts: "
            + injections);
    assertEquals(2, injections.stream()
            .filter(item -> item.caller().contains("T146#instanceField")
                || item.caller().contains("T146#instanceInit"))
            .count(),
        "the INSTANCE field and initializer method in the same bean "
            + "still emit (controls); facts: " + injections);
  }


  /**
   * K149b (#246 §A, the plan-promised boundary + interaction probes,
   * landed per the post-impl review round-1 finding 5 — every
   * string-arithmetic claim is verified by RUN, never by inspection):
   * the marker survives trim/strip (U+E000 is above U+0020 — a normalizer
   * cannot strip the lead codepoint into the collidable "anonymous"), is
   * non-blank (the MethodSymbol validation contract), equals NO near-name
   * (unknow/unknown/unknowns/Unknown — exact-match-only risk, plus the
   * prefix/suffix OVERLAP shapes and the raw bare-marker spelling), and
   * the sentinel-era display alias renders it back to the historical
   * spelling while every other owner renders unchanged. The §B
   * interaction arm: the member-shadow guard is SAFE when the marker
   * arrives as an owner argument (the enclosing resolution iterates
   * declared TypeInfos only) — ownerNestedInEnclosing never matches a
   * real enclosing name against the marker, so a veto-looking member
   * namesake does NOT shadow anything for an anonymous position.
   */
  @Test
  void k149bMarkerStringAndGuardInteractionProbes() throws IOException {
    String marker = SourceMetadataScanner.ANONYMOUS_OWNER;
    assertTrue(marker.trim().equals(marker) && marker.strip().equals(marker),
        "the marker survives trim/strip — U+E000 is above U+0020, so no "
            + "normalizer can strip the lead codepoint into the collidable "
            + "\"anonymous\" spelling");
    assertFalse(marker.isBlank(), "the marker is non-blank (the MethodSymbol "
        + "owner validation contract)");
    assertEquals("unknown", SourceMetadataScanner.displayOwner(marker),
        "the display alias renders the marker back to the historical "
            + "spelling (the pinned output channel)");
    assertEquals("demo.Widget", SourceMetadataScanner.displayOwner("demo.Widget"),
        "every other owner renders unchanged through the alias");
    assertFalse(SourceMetadataScanner.isAnonymousOwner(null), "the sharing "
        + "test is null-safe");
    for (String near : List.of("unknown", "unknow", "unknowns", "Unknown",
        "\uE000", "\uE000anonymousX", "x\uE000anonymous", "anonymous")) {
      assertFalse(marker.equals(near), "the marker collides with no "
          + "near-name shape (exact-match risk was only ever real "
          + "default-package unknown; probed: " + near);
    }

    Path root = springRoot("k149b-shadow/src/main/java");
    write(root, "demo/Guard149b.java", """
        package demo;
        import jakarta.enterprise.inject.Vetoed;
        public class Guard149b {
          public @interface Vetoed { }
        }
        """);
    AnalysisContext context = AnalysisContext.builder()
        .id("k149b-shadow")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("java21-quarkus")
        .javaRelease(21)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve("classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", root, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
    SourceMetadataScannerState.SourceFile file =
        new SourceMetadataScanner(context).files().get(0);
    assertTrue(
        SourceMetadataScannerTextLayer12.memberTypeShadowsImportFor(
            file, "Vetoed", "demo.Guard149b"),
        "control: the member @interface Vetoed shadows the import INSIDE "
            + "its enclosing type's body");
    assertFalse(
        SourceMetadataScannerTextLayer12.memberTypeShadowsImportFor(
            file, "Vetoed", marker),
        "the marker as OWNER argument never nests in any real enclosing "
            + "type (positional containment declines; the guard is safe "
            + "at anonymous positions — the §B interaction probe)");
  }


  // ------------------------------------------------------------------
  // #246 §CR1 — CodeRabbit round-1 dispositions (PLAN-246 §CR1).
  // ------------------------------------------------------------------

  /**
   * K150 (#246 §CR1 P1, CR-1, RED on current tree): a member namesake does
   * NOT shadow a single-type import at the class's OWN annotation header
   * (JLS 6.3: a member's scope is the class BODY — JDK-4901280). Today the
   * co-annotation guard passes the class as owner, the member
   * \u0040interface RabbitListener shadows at the header via the K133
   * left-edge shape, the class-level \u0040RabbitListener co-annotation
   * declines, and the REAL \u0040RabbitHandler entrypoint is lost. Post-P1
   * (header-scoped variant: only ENCLOSING scopes shadow at headers) the
   * entrypoint emits. Also carries the nested-HEADER control arm from
   * k146b's staging (round-2 fold 4).
   */
  @Test
  void k150ClassHeaderShadowDoesNotSuppressCoAnnotation() throws IOException {
    Path root = springRoot("k150-header-shadow/src/main/java");
    write(root, "demo/Header150.java", """
        package demo;
        import org.springframework.amqp.rabbit.annotation.RabbitHandler;
        import org.springframework.amqp.rabbit.annotation.RabbitListener;
        import org.springframework.stereotype.Component;
        \u0040Component
        \u0040RabbitListener(queues = "orders")
        public class Header150 {
          public @interface RabbitListener { String queues() default ""; }
          \u0040RabbitHandler
          public void handle(String message) { }
          \u0040RabbitHandler
          public void methodLevelNamesake(String message) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT,
        root, List.of(metadata("spring-listener-annotations")));
    assertEquals(1, facts.frameworkFacts().stream()
            .filter(item -> item.relationshipType().equals("framework_entrypoint"))
            .filter(item -> item.callee().equals("demo.Header150#handle"))
            .count(),
        "the class-header @RabbitListener co-annotation binds the IMPORT "
            + "(a member namesake's scope starts inside the class body, "
            + "JLS 6.3) — the @RabbitHandler entrypoint EMITS; facts: "
            + facts.frameworkFacts());
  }

  /**
   * K150b (#246 §CR1 P1, CR-2, RED on current tree): the
   * \u0040EnableJpaRepositories class-header configuration with a same-CU
   * member namesake — today the header-scoped guard fires with
   * file.typeName() as owner, the annotation occurrence is dropped, and
   * the configured repositoryBaseClass is LOST (the downstream
   * SimpleJpaRepository-DEFINITE selection rides on it). Post-P1 the
   * configuration survives. Pinned at the scanner surface
   * (springRepositoryBaseClasses), the direct contract of the CR thread.
   */
  @Test
  void k150bEnableJpaRepositoriesHeaderSurvivesMemberNamesake()
      throws IOException {
    Path root = springRoot("k150b-jpa-header/src/main/java");
    write(root, "demo/Config150.java", """
        package demo;
        import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
        import org.springframework.data.repository.CrudRepository;
        @EnableJpaRepositories(repositoryBaseClass = demo.CustomBase.class)
        public class Config150 {
          public @interface EnableJpaRepositories { }
          interface OrderRepo extends CrudRepository<Object, Long> { }
        }
        """);
    write(root, "demo/CustomBase.java", """
        package demo;
        public class CustomBase { }
        """);

    AnalysisContext context = AnalysisContext.builder()
        .id("k150b-jpa-header")
        .framework(AnalysisContext.Framework.SPRING_BOOT)
        .frameworkVersion("2.7.18")
        .fixtureId("fsi-spring-boot")
        .javaRelease(17)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve("classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", root, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
    assertTrue(new SourceMetadataScanner(context).springRepositoryBaseClasses()
            .stream().anyMatch(item -> item.toString().contains("CustomBase")),
        "the class-header @EnableJpaRepositories binds the import at its "
            + "own header (the member namesake is out of scope there, "
            + "JLS 6.3) — the configured base class survives; bases: "
            + new SourceMetadataScanner(context).springRepositoryBaseClasses());
  }

  /**
   * K151 (#246 §CR1 P3, CR-5, RED on current tree): `\b` treats `$` as a
   * boundary, but `$` IS a Java identifier part — a return type
   * `T151$static` (nested class `$static`, a legal identifier) false-trips
   * hasModifier("static") and drops a REAL initializer method. Post-P3
   * (identifier boundaries) the initializer emits; genuinely-static
   * initializers keep declining.
   */
  @Test
  void k151DollarAdjacentTypeNameNotAModifier() throws IOException {
    Path root = quarkusRoot("quarkus-k151/src/main/java");
    write(root, "demo/H151.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        \u0040ApplicationScoped
        public class H151 { }
        """);
    write(root, "demo/T151.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        \u0040ApplicationScoped
        public class T151 {
          static class $static { }
          \u0040Inject H151 helper0;
          \u0040Inject T151$static crossRead(H151 helper) { return null; }
          \u0040Inject void instanceInit(H151 helper) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("T151#crossRead"))
            .count(),
        "the $-adjacent return type spelling is NOT a modifier — the "
            + "initializer keeps its injection fact (pre-fix \\bstatic\\b "
            + "matched inside T151$static and dropped it); facts: "
            + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("T151#helper0"))
            .count(),
        "the ordinary instance field control; facts: " + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("T151#instanceInit"))
            .count(),
        "the ordinary initializer control; facts: " + injections);
  }

  /**
   * K146b (#246 §CR1 P2, CR-4; shape a RED on current tree, shape b a
   * REGRESSION PIN per round-2 fold 2): a modifier run BETWEEN two
   * annotation clusters — `static @Deprecated public @Inject` — escapes
   * both modifier groups today (the match starts at `public`). The
   * all-orders shape `public @Deprecated static @Inject final` is a pin
   * (already declines). Post-P2 (mixed-prefix group) both decline.
   */
  @Test
  void k146bInterleavedModifierOrdersDecline() throws IOException {
    Path root = quarkusRoot("quarkus-k146b/src/main/java");
    write(root, "demo/H146.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        \u0040ApplicationScoped
        public class H146 { }
        """);
    write(root, "demo/T146b.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        \u0040ApplicationScoped
        public class T146b {
          static \u0040Deprecated public \u0040Inject H146 aInterleaved;
          public \u0040Deprecated static \u0040Inject final H146 bAllOrders;
          \u0040Inject H146 instanceControl;
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("T146b#aInterleaved")
                || item.caller().contains("T146b#bAllOrders"))
            .count(),
        "static/final injected fields decline in EVERY modifier order "
            + "(CDI 4.1 §3.6) — the interleaved cluster run no longer "
            + "escapes the modifier groups; facts: " + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("T146b#instanceControl"))
            .count(),
        "the ordinary instance field control; facts: " + injections);
  }

  /**
   * K152 (#246 §CR1 P8, CR-10, RED on current tree): Spring field-injects
   * FINAL instance fields (reflection setAccessible; the merge base
   * emitted those facts) while \u0040Autowired STATIC fields are skipped by
   * Spring's own contract. The §C decline applied the CDI rule
   * framework-wide and silently regressed Spring. Post-P8: final declines
   * only under QUARKUS; Spring final fields keep their facts; static
   * declines under BOTH frameworks.
   */
  @Test
  void k152SpringFinalFieldKeepsFactStaticDeclines() throws IOException {
    Path root = springRoot("k152-spring-final/src/main/java");
    write(root, "demo/S152.java", """
        package demo;
        public class S152 { }
        """);
    write(root, "demo/App152.java", """
        package demo;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        \u0040Component
        public class App152 {
          \u0040Autowired final S152 finalField;
          \u0040Autowired static S152 staticField;
          \u0040Autowired S152 instanceField;
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT,
        root, List.of(new AnalysisContext.FrameworkMetadata(
            "spring-bean-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("App152#finalField"))
            .count(),
        "Spring INJECTS final instance fields (reflective setter, "
            + "merge-base parity restored) — the dependency fact stays; "
            + "facts: " + injections);
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("App152#staticField"))
            .count(),
        "Spring skips @Autowired STATIC fields by its own contract — no "
            + "fabricated fact; facts: " + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("App152#instanceField"))
            .count(),
        "the ordinary instance field control; facts: " + injections);
  }

  /**
   * K153 (#246 §CR1 P9, CR-11, RED on current tree): interface fields are
   * implicitly public static final (JLS 9.3) — both modifier groups empty,
   * an \u0040Inject field inside an interface fabricates an injection point
   * today. Post-P9 the interface-owned member declines; the class's own
   * instance field emits. Annotation-type members render kind
   * "interface" (TYPE_DECLARATION's kind group) — covered by the same
   * check (probed).
   */
  @Test
  void k153InterfaceImplicitModifiersDecline() throws IOException {
    Path root = quarkusRoot("quarkus-k153/src/main/java");
    write(root, "demo/H153.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        \u0040ApplicationScoped
        public class H153 { }
        """);
    write(root, "demo/B153.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        \u0040ApplicationScoped
        public class B153 {
          interface Constants {
            \u0040Inject H153 value = null;
          }
          // #246 §CR1 impl-review fold F5: annotation-type members render
          // kind "interface" (the TYPE_DECLARATION kind group), so the
          // single kind check covers them — pinned by arm, not by the
          // scratch probe alone.
          @interface Marker153 {
            \u0040Inject H153 annotationMember = null;
          }
          \u0040Inject H153 real;
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("Constants#value")
                || item.caller().contains("B153$Constants#value")
                || item.caller().contains("Marker153#annotationMember")
                || item.caller().contains("B153$Marker153#annotationMember"))
            .count(),
        "interface fields are implicitly public static final (JLS 9.3) "
            + "— never injection points; facts: " + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("B153#real"))
            .count(),
        "the class's own instance field control; facts: " + injections);
  }

  /**
   * K143b (#246 §CR1 P4, CR-6, namesake arm RED on current tree): the
   * spaced wildcard spelling `import jakarta.enterprise.inject.* ;` —
   * importsCdiProducer parses it (whitespace-tolerant regex) but the
   * wildcardCdiImporter substring check misses it, silently DISARMING the
   * top-level-namesake guard: the lookalike emits today (false DEFINITE:
   * on-demand &lt; same-CU top-level, JLS 6.4.1/7.5.1). Post-P4 (one
   * import parser + literal-masked view): the namesake declines, the
   * spaced wildcard producer alone emits, and an in-literal import string
   * cannot arm the guard by itself.
   */
  @Test
  void k143bSpacedWildcardImportArmsTheNamesakeGuard() throws IOException {
    Path root = quarkusRoot("quarkus-k143b/src/main/java");
    // #246 §CR2 Q4 (CR 4898901362): the namesake fixture moves to its
    // own package, mirroring the P6 fix for k143 — a package-private
    // top-level @interface Produces in the SAME package also shadowed
    // the wildcard import in SpacedProd143b, parasitizing the
    // positive control. The F1/Q6 filter fixes ride the same batch.
    write(root, "other/Namesake143b.java", """
        package other;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.inject.* ;
        import demo.Widget143b;
        \u0040ApplicationScoped
        public class Namesake143b {
          \u0040Produces
          Widget143b lookalike() { return null;
          }
          String trap = "import jakarta.enterprise.inject.*;";
        }
        // The top-level namesake rides AFTER the class so the file's
        // primary-type extraction picks the CLASS (the first declared
        // type wins) — with the @interface FIRST the fixture poisons
        // its own primary-type machinery (typeName becomes the
        // interface, the class candidate never forms, the pipeline
        // declines LONG before the guard the cell exists to probe).
        @interface Produces { }
        """);
    write(root, "demo/Widget143b.java", """
        package demo;
        public class Widget143b { }
        """);
    write(root, "demo/SpacedProd143b.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.inject.* ;
        \u0040ApplicationScoped
        public class SpacedProd143b {
          \u0040Produces
          Widget143b real() { return null; }
        }
        """);
    write(root, "demo/Consumer143b.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        \u0040ApplicationScoped
        public class Consumer143b {
          \u0040Inject Widget143b widget;
        }
        """);

    // #246 §CR1 (round-1 F3 EMPIRICAL CORRECTION, second half): the
    // admission is pinned at the CANDIDATE surface, not the resolution
    // surface — the namesake file is a multi-type CU (the top-level
    // @interface Produces beside the class), so the javac multi_type_file
    // abstention already deactivates its candidate at RESOLUTION time
    // (verified by run: the resolution channel declines on the current
    // tree for that unrelated reason, masking CR-6's guard-level gap).
    // cdiProducerAnnotation's admission is the "admits a non-CDI
    // producer" the CR thread names: the candidate MUST NOT FORM.
    AnalysisContext candidateContext = AnalysisContext.builder()
        .id("quarkus-production")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("java21-quarkus")
        .javaRelease(21)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve("classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", root, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(metadata("quarkus-cdi-annotations"))
        .build();
    List<String> candidateIds =
        new SourceMetadataScanner(candidateContext)
            .beanCandidates(AnalysisContext.Framework.QUARKUS).stream()
            .map(candidate -> candidate.candidateId())
            .toList();
    assertEquals(0, candidateIds.stream()
            .filter(id -> id.startsWith("other.Namesake143b#lookalike"))
            .count(),
        "the spaced wildcard import STILL ARMS "
            + "guard — the lookalike candidate never forms (on-demand "
            + "< same-CU top-level, JLS 6.4.1; the substring check missed "
            + "the space before ; and silently disarmed the guard — "
            + "probe receipt: the trap-free CLASS-FIRST fixture forms "
            + "other.Namesake143b#lookalike() today; an earlier draft's "
            + "in-literal trap string accidentally ARMED the guard via "
            + "the no-space spelling inside the literal and masked the "
            + "RED, and an @interface-first order poisoned the primary-"
            + "type extraction long before the guard); candidates: "
            + candidateIds);
    List<String> controlIds = candidateIds.stream()
        .filter(id -> id.startsWith("demo.SpacedProd143b#real"))
        .toList();
    assertEquals(1, controlIds.size(),
        "the spaced wildcard import WITHOUT a namesake binds the "
            + "canonical annotation — the REAL producer candidate "
            + "forms; candidates: " + candidateIds);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("Consumer143b#widget"))
            .filter(item -> item.callee().startsWith("demo.SpacedProd143b#real"))
            .count(),
        "the spaced wildcard import WITHOUT a namesake binds the "
            + "canonical annotation — the REAL producer resolves; facts: "
            + injections);
  }

  /**
   * K154 (#246 §CR1 P11, CR-13, RED on current tree): a Java 25 compact
   * file's zerodepth member namesake has no enclosing declared TypeInfo —
   * the guard skips it and the import binds, fabricating a producer
   * candidate. Post-P11 the implicit class IS the enclosing scope
   * (file.typeName(), identity by construction) and the namesake
   * shadows at any owner inside the implicit class. The control arm
   * (no-namesake compact producer) keeps its candidate.
   */
  @Test
  void k154ImplicitClassMemberNamesakeShadowsImport() throws IOException {
    Path root = quarkusRoot("quarkus-k154/src/main/java");
    // Compact (implicit-class) files carry NO package declaration —
    // a package-having compact file is not a legal implicitly-declared
    // class shape (and the scanner rejects it as a no-top-level-type
    // file), so the whole k154 fixture rides the DEFAULT package.
    write(root, "Widget154.java", """
        public class Widget154 { }
        """);
    write(root, "Namespace154.java", """
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.inject.Produces;
        \u0040Produces
        Widget154 make() { return null; }
        void main() { }
        @interface Produces { }
        """);
    write(root, "Real154.java", """
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.inject.Produces;
        \u0040Produces
        Widget154 real() { return null; }
        void main() { }
        """);
    write(root, "Consumer154.java", """
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        \u0040ApplicationScoped
        public class Consumer154 {
          \u0040Inject Widget154 widget;
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")), 25);
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(0, injections.stream()
            .filter(item -> item.callee().startsWith("Namespace154#make"))
            .count(),
        "the compact file's member @interface Produces shadows the "
            + "import inside the implicit class (JLS 6.4.1; the implicit "
            + "class is the enclosing scope at zero depth) — the "
            + "lookalike is no CDI producer; facts: " + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("Consumer154#widget"))
            .filter(item -> item.callee().startsWith("Real154#real"))
            .count(),
        "the no-namesake compact producer control keeps resolving; "
            + "facts: " + injections);
  }

  /**
   * K155 (#246 §CR1 P12, CR-14, RED on current tree): the anonymous
   * marker aliases onto a REAL class through Quartz's package-prefix
   * strip — `"\uE000anonymous".substring("x".length()+1)` renders
   * `nonymous`, the dotted build yields `x.nonymous`, and the registrar
   * literal matches the nested anonymous-body Job declarations it never
   * named. Post-P12 (anonymous-owner decline after typeName) the aliasing
   * dies; the real x.nonymous job keeps its entrypoint; and no fact or
   * evidence string carries the raw marker (the k148 hygiene arm).
   */
  @Test
  void k155QuartzAnonymousOwnerDoesNotAliasOntoRealJob() throws IOException {
    Path root = springRoot("k155-quartz-alias/src/main/java");
    write(root, "x/nonymous.java", """
        package x;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class nonymous implements Job {
          public void execute(JobExecutionContext c) throws JobExecutionException { }
        }
        """);
    write(root, "x/Holder.java", """
        package x;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class Holder {
          Object value = new Object() {
            static class Hidden implements Job {
              public void execute(JobExecutionContext c) throws JobExecutionException { }
              static class Nested implements Job {
                public void execute(JobExecutionContext c) throws JobExecutionException { }
              }
            }
          };
        }
        """);
    write(root, "demo/Registrar155.java", """
        package demo;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        @Configuration
        public class Registrar155 {
          \u0040Bean
          public JobDetail myJobDetail() {
            return JobBuilder.newJob(x.nonymous.class).build();
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT,
        root, QUARTZ_JOB);
    List<SemanticCallFacts.Fact> quartz = quartzEntrypoints(facts);
    assertEquals(1, quartz.stream()
            .filter(item -> item.callee().equals("x.nonymous#execute"))
            .count(),
        "exactly ONE quartz entrypoint for the REAL x.nonymous job — "
            + "the marker-owned nested declarations do not alias onto "
            + "it; facts: " + quartz);
    String marker = String.valueOf((char) 0xE000);
    assertTrue(quartz.stream().noneMatch(item ->
                item.callee().contains(marker)
                    || item.evidence().stream()
                        .anyMatch(evidence -> evidence.toString().contains(marker)))
            && facts.frameworkFacts().stream()
                .noneMatch(item -> item.callee().contains(marker)
                    || item.caller().contains(marker)),
        "the raw U+E000 marker never appears in any quartz fact or "
            + "evidence string; facts: " + quartz);
  }


  /**
   * K156 (#246 §CR1 P10, CR-3): the generated-facts gate's decline is
   * VISIBLE — each anonymous-body generated method the bounded model
   * drops carries a declined-declaration record with its source path and
   * line (the AGENTS "incomplete scans must be visible" rule; exactly the
   * records the k148 cell kept out of the FACT set, riding the P10
   * channel that never touches scan.diagnostics() or certification).
   * The no-fact half is k148's; the control (declared methods keep their
   * true-owner facts) is k148's GenCompact#plain arm.
   */
  @Test
  void k156GeneratedAnonymousDeclineIsVisible() throws IOException {
    Path root = springRoot("k156-generated-visibility/src/main/java");
    write(root, "App.java", """
        public class App { }
        """);
    Path generatedRoot = root.getParent().resolve("generated-src/main/java");
    write(generatedRoot, "GenCompact.java", """
        Object holder = new Runnable() {
          void hop() { }
          public void run() { }
        };
        void plain() { }
        """);

    AnalysisContext context = AnalysisContext.builder()
        .id("quarkus-production")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("java21-quarkus")
        .javaRelease(25)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve("classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", root, AnalysisContext.Scope.PRODUCTION, true)
        .generatedSourceRoot("generated-src/main/java", generatedRoot,
            AnalysisContext.Scope.PRODUCTION, true, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-generated-source-root", "generated_source_root",
            AnalysisContext.MetadataStatus.OBSERVED, "generated-src/main/java"))
        .build();
    SemanticCallFacts facts =
        new JavaAnalysisAdapter().analyze(context, AnalysisGraph.empty());
    List<SemanticCallFacts.Diagnostic> visibility = facts.declinedDeclarations();
    assertEquals(2, visibility.stream()
            .filter(item -> item.path().contains("GenCompact.java"))
            .count(),
        "each declined generated method carries a record (hop + run — the "
            + "k148 pair; sort+distinct collapses the gate's duplicate "
            + "collection passes); records: " + visibility);
    assertTrue(visibility.stream().anyMatch(item ->
                item.code().equals("declared_declaration_declined")
                    && item.detail().contains("line 2")
                    && item.detail().contains("anonymous body")),
        "the record names the path, LINE, and reason; records: " + visibility);
    assertTrue(facts.diagnostics().isEmpty(),
        "the records never enter the scan-global diagnostics (the isUnique "
            + "blast radius stays empty); diagnostics: "
            + facts.diagnostics());
  }

  /**
   * K157 (#246 §CR1 P10, CR-12): the classic-main gate's decline is
   * VISIBLE — an anonymous-class main IS genuinely launchable
   * (App$1 exits 0), and the bounded model's drop of it carries a
   * declined-declaration record with path, line, and the coverage note,
   * while NO main fact mints under the marker. The real top-level main's
   * control fact stays.
   */
  @Test
  void k157AnonymousMainDeclineIsVisible() throws IOException {
    Path root = springRoot("k157-main-visibility/src/main/java");
    write(root, "Holder157.java", """
        public class Holder157 {
          Object anonymous = new Object() {
            public static void main(String[] args) { }
          };
        }
        """);
    write(root, "Real157.java", """
        public class Real157 {
          public static void main(String[] args) { }
        }
        """);

    AnalysisContext context = AnalysisContext.builder()
        .id("spring-production")
        .framework(AnalysisContext.Framework.SPRING_BOOT)
        .frameworkVersion("2.7.18")
        .fixtureId("fsi-spring-boot")
        .javaRelease(17)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve("classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", root, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
    SemanticCallFacts facts =
        new JavaAnalysisAdapter().analyze(context, AnalysisGraph.empty());
    assertEquals(1, facts.frameworkFacts().stream()
            .filter(item -> item.relationshipType().equals("framework_entrypoint"))
            .filter(item -> item.callee().equals("Real157#main"))
            .count(),
        "the real top-level main keeps its fact (control); facts: "
            + facts.frameworkFacts());
    String marker = String.valueOf((char) 0xE000);
    assertTrue(facts.frameworkFacts().stream().noneMatch(item ->
                item.callee().contains(marker) || item.caller().contains(marker)),
        "no anonymous main mints under the marker (k148's discipline); "
            + "facts: " + facts.frameworkFacts());
    List<SemanticCallFacts.Diagnostic> visibility = facts.declinedDeclarations();
    assertEquals(1, visibility.stream()
            .filter(item -> item.path().contains("Holder157.java"))
            .count(),
        "the declined anonymous main carries exactly one record "
            + "(the gate runs on the single scan's mainMethods pass); "
            + "records: " + visibility);
    assertTrue(visibility.stream().anyMatch(item ->
                item.detail().contains("line 3")
                    && item.detail().contains("launchable as Outer$1")),
        "the record names the path, LINE, and the coverage story; "
            + "records: " + visibility);
    assertTrue(facts.diagnostics().isEmpty(),
        "the record never enters the scan-global diagnostics; diagnostics: "
            + facts.diagnostics());
  }


  /**
   * K150c (#246 §CR1 P1, impl-review round-1 fold F2): the header
   * variant's FIRES half — a member namesake of a PROPER ANCESTOR class
   * does shadow the import at the nested class's header (JLS 6.3: the
   * ancestor's body covers the nested class's header). k150 pinned only
   * the SILENT half (self-member namesake); a conjunct inversion would
   * keep the whole suite green while re-admitting false canonical
   * occurrences — this cell closes the open matrix arm. The
   * nested-in-self shape stays silent (the second conjunct).
   */
  @Test
  void k150cAncestorHeaderShadowStillFires() throws IOException {
    Path root = springRoot("k150c-ancestor-header/src/main/java");
    write(root, "demo/Outer150.java", """
        package demo;
        import org.springframework.amqp.rabbit.annotation.RabbitHandler;
        import org.springframework.amqp.rabbit.annotation.RabbitListener;
        import org.springframework.stereotype.Component;
        public class Outer150 {
          public @interface RabbitListener { String queues() default ""; }
          @Component
          @RabbitListener(queues = "never")
          public static class Inner150 {
            \u0040RabbitHandler
            public void handle(String message) { }
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT,
        root, List.of(metadata("spring-listener-annotations")));
    assertEquals(0, facts.frameworkFacts().stream()
            .filter(item -> item.relationshipType().equals("framework_entrypoint"))
            .filter(item -> item.callee().equals("demo.Outer150$Inner150#handle"))
            .count(),
        "the ANCESTOR's member @interface RabbitListener is IN SCOPE at "
            + "the nested class's header (JLS 6.3: Outer150's body covers "
            + "it) — the co-annotation declines and the @RabbitHandler "
            + "entrypoint is correctly LOST (the FIRES half; a conjunct "
            + "inversion re-admitting it is the false-DEFINITE channel "
            + "this cell closes); facts: " + facts.frameworkFacts());
  }

  /**
   * K156b (#246 §CR1 P10, impl-review round-1 fold F3): the
   * CONSUMER half of the visibility channel — the JSON writer renders
   * the declinedDeclarations section when non-empty and OMITS the key
   * when empty (the #108 byte-identity class); the field order matches
   * the diagnostics mapper. Pinned at the writer, the feature's actual
   * scan-consumer surface.
   */
  @Test
  void k156bDeclinedDeclarationsWriterSurface() throws IOException {
    Path root = springRoot("k156b-writer-surface/src/main/java");
    write(root, "PlainApp.java", """
        public class PlainApp {
          public static void main(String[] args) { }
        }
        """);

    AnalysisContext controlContext = AnalysisContext.builder()
        .id("spring-production")
        .framework(AnalysisContext.Framework.SPRING_BOOT)
        .frameworkVersion("2.7.18")
        .fixtureId("fsi-spring-boot")
        .javaRelease(17)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve("classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", root, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
    java.nio.file.Path emptyOut =
        java.nio.file.Files.createTempFile("k156b-empty", ".json");
    SemanticCallFactsJsonWriter.write(
        new JavaAnalysisAdapter().analyze(controlContext, AnalysisGraph.empty()),
        null, emptyOut);
    String emptyJson = java.nio.file.Files.readString(emptyOut);
    assertFalse(emptyJson.contains("declinedDeclarations"),
        "the section key is ABSENT when the list is empty (the #108 "
            + "byte-identity class: no output may gain a key); json head: "
            + emptyJson.substring(0, Math.min(400, emptyJson.length())));

    Path anonRoot = springRoot("k156b-writer-anon/src/main/java");
    write(anonRoot, "Holder156b.java", """
        public class Holder156b {
          Object anonymous = new Object() {
            public static void main(String[] args) { }
          };
        }
        """);
    AnalysisContext anonContext = AnalysisContext.builder()
        .id("spring-production")
        .framework(AnalysisContext.Framework.SPRING_BOOT)
        .frameworkVersion("2.7.18")
        .fixtureId("fsi-spring-boot")
        .javaRelease(17)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve("classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", anonRoot, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
    java.nio.file.Path anonOut =
        java.nio.file.Files.createTempFile("k156b-anon", ".json");
    SemanticCallFactsJsonWriter.write(
        new JavaAnalysisAdapter().analyze(anonContext, AnalysisGraph.empty()),
        null, anonOut);
    String anonJson = java.nio.file.Files.readString(anonOut);
    assertTrue(anonJson.contains("declinedDeclarations")
            && anonJson.contains("declared_declaration_declined")
            && anonJson.contains("Holder156b.java"),
        "the section RENDERS (code, path, line detail) when "
            + "non-empty — the scan-consumer surface P10 exists for; "
            + "json head: " + anonJson.substring(0, Math.min(400, anonJson.length())));
  }


  // ------------------------------------------------------------------
  // #246 §CR2 — CodeRabbit round-2 dispositions (PLAN-246 §CR2,
  // round-1 adversarial fold 196723be; Q1 crash first).
  // ------------------------------------------------------------------

  /**
   * K159 (#246 §CR2 Q1, CR 4898901346, RED on current tree by NPE):
   * the in-header-literal shape — `@Note("@Inject H f;")` in the class
   * annotation block — matches INJECT_FIELD (the matcher reads
   * structuralSource, which strips comments but NOT literals), and the
   * match sits BEFORE any type body: innermostType returns null and the
   * P9 interface gate NPEs, killing injectionPoints() for the whole
   * file. Post-Q1: the null innermost type declines the garbage match
   * (a match before any class body is the documented §C in-literal
   * class — the correct verdict), and the class's REAL members emit.
   * Fold-F4 receipts: the real control member is REQUIRED (the quoted
   * CR fixture has none) and the vs-merge-base delta (the in-header-
   * literal injection was MINTED at merge base through the
   * containing-empty branch) is recorded in RESOLUTION-246 §CR2.
   */
  @Test
  void k159InHeaderLiteralMatchDoesNotCrash() throws IOException {
    Path root = quarkusRoot("quarkus-k159/src/main/java");
    write(root, "demo/Note159.java", """
        package demo;
        public @interface Note159 {
          String value();
        }
        """);
    write(root, "demo/H159.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        \u0040ApplicationScoped
        public class H159 { }
        """);
    write(root, "demo/Bean159.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        \u0040ApplicationScoped
        @Note159("@Inject H159 f;")
        public class Bean159 {
          \u0040Inject H159 real;
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("Bean159#real"))
            .count(),
        "the class's REAL member keeps its injection fact (the control "
            + "the CR fixture lacked); facts: " + injections);
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("Bean159#f"))
            .count(),
        "the IN-HEADER-LITERAL match is declined (a match before any "
            + "type body is garbage — never an injection point); facts: "
            + injections);
  }

  /**
   * K160 (#246 §CR2 Q2, CR 4898901361; EMPIRICAL RE-DERIVATION, receipted
   * by run): Java's default \w is ASCII-only, so the §CR1-P3 lookarounds
   * `[\w$]` miss Unicode identifier parts. A full-pipeline cell is
   * UNREACHABLE today (probe receipt: the upstream extraction charsets
   * — METHOD's return type, INJECT_FIELD's type/name, the
   * TYPE_DECLARATION name groups — are all ASCII-\w-bound, so a
   * Unicode return type like éstatic is never extracted at all; the
   * mangled first draft confirmed it — no fact, no gate fired); the
   * boundary fix is nevertheless real at the SHARED SEAM this cell pins
   * directly: hasModifier's inputs already carry return-type and header
   * text from MANY channels (k151's $static reached it through the
   * ASCII end), and the seam must not misread ANY identifier part.
   * The \p{javaJavaIdentifierPart} form is pinned on both
   * directions: é adjacent (and the receipted family ¥, U+0301,
   * U+00AD, U+200E — all javaIdentifierPart=true), $ adjacent, and
   * the genuinely-static control still matching.
   */
  @Test
  void k160UnicodeAdjacentTypeNameNotAModifier() {
    // The identifier-part-adjacent shapes: the modifier keyword is
    // INSIDE an identifier token — never a modifier.
    for (String identifier : List.of(
        "T" + "\u00E9" + "static", "T\u00A5static",
        "T\u0301static", "T\u00ADstatic", "T\u200Estatic",
        "T$static")) {
      String block = "\u0040Inject " + identifier + " init(H helper) { }";
      assertFalse(SourceMetadataScanner.hasModifier(block, "static"),
          identifier + ": an identifier-part interior hit is not a "
              + "modifier (the \u00E9 family, U+00A5/U+0301/U+00AD/"
              + "U+200E, and $ are all javaIdentifierPart \u2014 the "
              + "old ASCII [\\w$] lookarounds missed the Unicode arms "
              + "and false-tripped)");
      assertFalse(SourceMetadataScanner.hasModifier(block, "final"),
          "same boundary, other modifier; block: " + block);
    }
    // The true-modifier shapes still match on both boundaries
    // (regression arms of the P3 direction).
    assertTrue(SourceMetadataScanner.hasModifier(
        "static \u0040Inject H f;", "static"));
    assertTrue(SourceMetadataScanner.hasModifier(
        "\u0040Inject static H f;", "static"));
    assertTrue(SourceMetadataScanner.hasModifier(
        "public static void main", "static"));
    assertFalse(SourceMetadataScanner.hasModifier(
        "\u0040Inject H f;", "static"),
        "a clean block with no modifier text does not match");
  }


  // ------------------------------------------------------------------
  // #246 §CR3 — CodeRabbit round-3 dispositions (PLAN-246 §CR3, round-1
  // fold 2ca1c2c9/7b2f2f85).
  // ------------------------------------------------------------------

  /**
   * K163 (#246 §CR3 S3, CR 4901178634, RED on current tree): the
   * mixed-prefix annotation atom cannot span a BRACED array argument —
   * `static @SuppressWarnings({"unused"}) @Inject H163 s;` breaks the
   * atom at the braces, the match restarts at `@Inject`, and the leading
   * modifier is lost again (the mint). The Curly-idiom atom (one brace
   * level, tight semicolon-free interiors) restores the decline; the
   * instance-field control and the scalar-arg twin pin the boundary.
   */
  @Test
  void k163BracedArgumentKeepsLeadingModifier() throws IOException {
    Path root = quarkusRoot("quarkus-k163/src/main/java");
    write(root, "demo/H163.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        \u0040ApplicationScoped
        public class H163 { }
        """);
    write(root, "demo/T163.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        \u0040ApplicationScoped
        public class T163 {
          static \u0040SuppressWarnings({"unused"}) \u0040Inject H163 bracedStatic;
          static \u0040SuppressWarnings("scalar") \u0040Inject H163 scalarStatic;
          \u0040SuppressWarnings({"unused"}) \u0040Inject H163 bracedInstance;
          \u0040Inject H163 plainInstance;
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("T163#bracedStatic")
                || item.caller().contains("T163#scalarStatic"))
            .count(),
        "the leading modifier survives a BRACED array argument exactly as "
            + "the scalar twin does (the Curly-idiom atom spans one brace "
            + "level) — static fields never mint; facts: " + injections);
    assertEquals(2, injections.stream()
            .filter(item -> item.caller().contains("T163#bracedInstance")
                || item.caller().contains("T163#plainInstance"))
            .count(),
        "the instance-field controls keep their facts (braced and plain); "
            + "facts: " + injections);
  }

  /**
   * K162 (#246 §CR3 S2, CR 4901178628, RED on current tree): a namesake
   * declared INSIDE AN ANONYMOUS BODY of a compact file is scoped to the
   * anonymous body (JLS) — never to the implicit class — so it must not
   * arm the member-shadow guard at the file root. The CR repro: the
   * runner-arm guard borrowed the anon-contained `static class Quarkus{}`
   * and declined the canonical `Quarkus.run`. The twin arm: the same
   * defect in cdiProducerAnnotation's wildcard top-level arm (an
   * anon-contained `\u0040interface Produces` counted CU-wide). The
   * zero-depth member-namesake twins (k154) stay declining.
   */
  @Test
  void k162AnonymousContainedNamesakeOutOfScope() throws IOException {
    Path root = quarkusRoot("quarkus-k162/src/main/java");
    // The runner repro (compact App.java, release 25).
    write(root, "App.java", """
        import io.quarkus.runtime.Quarkus;
        Object holder = new Object() {
          static class Quarkus { }
        };
        public static void main(String[] args) {
          Quarkus.run(args);
        }
        """);
    // The cdiProducerAnnotation twins (compact files carry NO package
    // declaration — the k154 lesson; the whole supporting set rides the
    // DEFAULT package).
    write(root, "Widget162.java", """
        public class Widget162 { }
        """);
    write(root, "Namespace162.java", """
        import jakarta.enterprise.inject.Produces;
        @Produces
        Widget162 make() { return null; }
        void main() { }
        Object holder = new Object() {
          class Produces { }
        };
        """);
    write(root, "NamespaceDepth162.java", """
        import jakarta.enterprise.inject.Produces;
        @Produces
        Widget162 depthless() { return null; }
        void main() { }
        @interface Produces { }
        """);
    write(root, "Consumer162.java", """
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public class Consumer162 {
          \u0040Inject Widget162 widget;
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")), 25);
    assertEquals(1, facts.frameworkFacts().stream()
            .filter(item -> item.relationshipType().equals("framework_entrypoint"))
            .filter(item -> item.callee().equals("App#main"))
            .count(),
        "the anon-contained Quarkus namesake is OUT OF SCOPE at the file "
            + "root — the canonical Quarkus.run runner fact EMITS again "
            + "(RED on current: the P11 fallback borrowed the namesake); "
            + "facts: " + facts.frameworkFacts());
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("Consumer162#widget"))
            .filter(item -> item.callee().startsWith("Namespace162#make"))
            .count(),
        "the anon-contained member Produces namesake does not shadow the "
            + "import outside its anonymous body — the real producer "
            + "resolves (RED on current: the topLevelProduces arm counted "
            + "it CU-wide); facts: " + injections);
    assertEquals(0, injections.stream()
            .filter(item -> item.callee().startsWith("NamespaceDepth162#depthless"))
            .count(),
        "the ZERO-DEPTH member namesake twin still shadows (the k154 "
            + "discipline — the fallback change only excludes "
            + "anonymous-CONTAINED declarations); facts: " + injections);

    // F1 fold (impl-review round-1): the WILDCARD-IMPORT twin — the
    // topLevelProduces filter's own pin. A revert of the anon-range
    // exclusion in cdiProducerAnnotation's top-level arm leaves every
    // other cell green (the single-type-import fixtures make the arm
    // inert); this twin is the only cell that reds on that revert:
    // with the exclusion, the anon-contained @interface Produces does
    // NOT count CU-wide, the wildcard binds jakarta's Produces, and
    // the real producer resolves.
    Path wildcardRoot = quarkusRoot("quarkus-k162-wildcard/src/main/java");
    write(wildcardRoot, "Widget163.java", """
        public class Widget163 { }
        """);
    write(wildcardRoot, "NamespaceWildcard163.java", """
        import jakarta.enterprise.inject.*;
        @Produces
        Widget163 wildcardMake() { return null; }
        void main() { }
        Object holder = new Object() {
          @interface Produces { }
        };
        """);
    write(wildcardRoot, "WildcardConsumer163.java", """
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public class WildcardConsumer163 {
          \u0040Inject Widget163 widget;
        }
        """);
    SemanticCallFacts wildcardFacts = analyze(
        AnalysisContext.Framework.QUARKUS, wildcardRoot,
        List.of(metadata("quarkus-cdi-annotations")), 25);
    List<SemanticCallFacts.Fact> wildcardInjections =
        wildcardFacts.frameworkFacts().stream()
            .filter(item -> item.relationshipType().equals("dependency_injection"))
            .toList();
    assertEquals(1, wildcardInjections.stream()
            .filter(item -> item.caller().contains("WildcardConsumer163#widget"))
            .filter(item -> item.callee().startsWith("NamespaceWildcard163#wildcardMake"))
            .count(),
        "the anon-contained @interface Produces does NOT arm the "
            + "topLevelProduces wildcard shadow CU-wide (the S2/R1-F4 "
            + "filter) — the real wildcard-import producer resolves; "
            + "facts: " + wildcardInjections);
  }

  /**
   * K161 (#246 §CR3 S1, CR 4901178623, RED on current tree): the
   * launchability coverage note is gated on the FULL classic shape —
   * `isClassicMain` verbatim (public + static + the String[] parameter
   * shape + the String resolution). A non-launch-shaped anonymous main
   * (`private void main(int)`) declines WITHOUT a record: nothing real
   * was lost, so the "launchable as Outer$1" claim is never made
   * falsely. Two assertions pin the no-record half (no fact AND an
   * empty channel — R1-F8).
   */
  @Test
  void k161NoteGatedOnLaunchShape() throws IOException {
    Path root = springRoot("k161-note-gating/src/main/java");
    write(root, "Launch161.java", """
        public class Launch161 {
          Object anonymous = new Object() {
            public static void main(String[] args) { }
          };
        }
        """);
    write(root, "Unshapeable161.java", """
        public class Unshapeable161 {
          Object anonymous = new Object() {
            private void main(int unused) { }
          };
        }
        """);

    AnalysisContext context = AnalysisContext.builder()
        .id("spring-production")
        .framework(AnalysisContext.Framework.SPRING_BOOT)
        .frameworkVersion("2.7.18")
        .fixtureId("fsi-spring-boot")
        .javaRelease(17)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve("classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", root, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
    SemanticCallFacts facts =
        new JavaAnalysisAdapter().analyze(context, AnalysisGraph.empty());
    assertEquals(1, facts.declinedDeclarations().stream()
            .filter(item -> item.path().contains("Launch161.java"))
            .count(),
        "the FULL-CLASSIC-SHAPE anon main records its launchability "
            + "coverage note (k157's regression arm); records: "
            + facts.declinedDeclarations());
    assertEquals(0, facts.declinedDeclarations().stream()
            .filter(item -> item.path().contains("Unshapeable161.java"))
            .count(),
        "the non-launch-shaped anon main records NOTHING — the "
            + "launchability claim is gated on isClassicMain; no false "
            + "coverage story; records: " + facts.declinedDeclarations());
    String marker = String.valueOf((char) 0xE000);
    assertTrue(facts.frameworkFacts().stream().noneMatch(item ->
                item.callee().contains(marker) || item.caller().contains(marker))
            && facts.frameworkFacts().stream()
                .noneMatch(item -> item.callee().contains("Unshapeable161")
                    && item.callee().contains("main")),
        "no anonymous main mints a fact in EITHER shape (the decline "
            + "stays); facts: " + facts.frameworkFacts());
  }


  /**
   * K164 (#246 §CR4 U1, CR 4901957378, RED on current tree): the S1
   * launchability note's String-shadow gate must be anonymous-scope-
   * aware (JLS 6.3 — a member type of an anonymous class is in scope
   * only within that body). Arms: (1) the CR repro — a `class String`
   * in a SIBLING anonymous body must NOT shadow the classic main →
   * ONE note (RED today: the helper resolves the sibling String's
   * enclosing to the named type and the note is skipped); (2) the
   * nested-anon discriminator (R4-F1) — a String in INNER anon `C`
   * with the main in outer `A`'s body outside `C` does not shadow →
   * ONE note; (3) the own-anon-body twins BOTH orders (R4-F2 — the
   * over-filtering tripwire: position-independent member scope) →
   * mint declined AND ZERO notes; (4) the negative `private void
   * main(int)` twin → ZERO notes. No anonymous main mints a fact in
   * any shape (the decline stays).
   */
  @Test
  void k164SiblingAnonymousStringOutOfScope() throws IOException {
    Path root = springRoot("k164-anon-scope/src/main/java");
    write(root, "Sibling164.java", """
        public class Sibling164 {
          Object first = new Object() { class String { } };
          Object second = new Object() {
            public static void main(String[] args) { }
          };
        }
        """);
    write(root, "Nested164.java", """
        public class Nested164 {
          Object outer = new Object() {
            Object inner = new Object() { class String { } };
            public static void main(String[] args) { }
          };
        }
        """);
    write(root, "OwnBody164.java", """
        public class OwnBody164 {
          Object before = new Object() {
            class String { }
            public static void main(String[] args) { }
          };
          Object after = new Object() {
            public static void main(String[] args) { }
            class String { }
          };
        }
        """);
    write(root, "Unshapeable164.java", """
        public class Unshapeable164 {
          Object anonymous = new Object() {
            private void main(int unused) { }
          };
        }
        """);

    AnalysisContext context = AnalysisContext.builder()
        .id("spring-production")
        .framework(AnalysisContext.Framework.SPRING_BOOT)
        .frameworkVersion("2.7.18")
        .fixtureId("fsi-spring-boot")
        .javaRelease(17)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve("classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", root, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
    SemanticCallFacts facts =
        new JavaAnalysisAdapter().analyze(context, AnalysisGraph.empty());
    assertEquals(1, facts.declinedDeclarations().stream()
            .filter(item -> item.path().contains("Sibling164.java"))
            .count(),
        "the sibling-anon String is OUT OF SCOPE (JLS 6.3) — the classic "
            + "anon main keeps its launchability note (RED today: the "
            + "helper borrowed the sibling String); records: "
            + facts.declinedDeclarations());
    assertEquals(1, facts.declinedDeclarations().stream()
            .filter(item -> item.path().contains("Nested164.java"))
            .count(),
        "the INNER-anon String (C inside A, main in A's body outside C) "
            + "is out of scope — the innermost-range discriminator "
            + "(R4-F1); records: " + facts.declinedDeclarations());
    assertEquals(0, facts.declinedDeclarations().stream()
            .filter(item -> item.path().contains("OwnBody164.java"))
            .count(),
        "the OWN-anon-body String twin shadows in BOTH orders (member "
            + "scope is position-independent — the over-filtering "
            + "tripwire, R4-F2); records: " + facts.declinedDeclarations());
    assertEquals(0, facts.declinedDeclarations().stream()
            .filter(item -> item.path().contains("Unshapeable164.java"))
            .count(),
        "the non-launch-shaped anon main records nothing (k161's "
            + "negative, unchanged); records: " + facts.declinedDeclarations());
    String marker = String.valueOf((char) 0xE000);
    assertTrue(facts.frameworkFacts().stream().noneMatch(item ->
            item.callee().contains(marker) || item.caller().contains(marker)),
        "no anonymous main mints a fact in ANY shape (the decline "
            + "stays); facts: " + facts.frameworkFacts());
  }

  /**
   * K165 (#246 §CR4 U2, CR 4901957379, RED on current tree): the
   * annotation-argument atom must not span an EMPTY method body. With
   * `@SuppressWarnings({}) static void helper() {}` before `@Inject()
   * H field;`, the current interior `[^;{}]*` (which admits `)` and
   * newlines) backtracks the arg closure to the LATER `)` of
   * `@Inject()`, eating the method's empty body `{}` as one brace
   * group; group 1 then contains the helper's `static` and the VALID
   * instance field is declined. The paren-free interior (R4-F9) closes
   * args at the first `)` outside braces: the field MINTS. Arms: the
   * empty-array repro, the scalar-string twin, the plain-@Inject
   * control (unreachable today: no `)` to hijack), the static decline
   * control (unchanged).
   */
  @Test
  void k165AtomCannotSpanEmptyMethodBody() throws IOException {
    Path root = quarkusRoot("quarkus-k165/src/main/java");
    write(root, "demo/H165.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class H165 { }
        """);
    write(root, "demo/T165.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public class T165 {
          @SuppressWarnings({})
          static void braceHelper() { }
          @Inject() H165 braceField;
          @SuppressWarnings("")
          static void scalarHelper() { }
          @Inject() H165 scalarField;
          @Inject H165 plainField;
          static @Inject H165 staticField;
          @Foo(role = @Role("x")) @Inject H165 nestedField;
        }
        @interface Foo { Role role(); }
        @interface Role { String value(); }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("T165#braceField"))
            .count(),
        "the empty-array repro: the atom closes at the annotation's own "
            + "parens (paren-free exterior), the helper's static is NOT "
            + "attributed, the field MINTS (RED today: the atom spanned "
            + "the empty body and re-anchored at @Inject()); facts: "
            + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("T165#scalarField"))
            .count(),
        "the scalar-string twin spans identically today and must MINT "
            + "after the fix; facts: " + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("T165#plainField"))
            .count(),
        "the plain-@Inject control (no parens to hijack) mints today "
            + "and after; facts: " + injections);
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("T165#staticField"))
            .count(),
        "the explicit static control still declines (the leading-"
            + "modifier discipline, k146/k163); facts: " + injections);
    // Impl-review round-1 F3: the nested-annotation-args admission
    // pinned in-family (the escaped-quote mirror-parity cell is the
    // cross-family pin). The one-paren-level group keeps @Foo in
    // group 1 and the field MINTS instead of vanishing.
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("T165#nestedField"))
            .count(),
        "nested annotation args (@Foo(role = @Role(\"x\"))) stay in "
            + "group 1 — the field MINTS, not vanishes (the gate-caught "
            + "correction's family pin); facts: " + injections);
  }


  /**
   * K166 (#246 §CR5 V2 + R5-F3/R5-F4, CR 4902920333, RED on current
   * tree): the field scanner must be string-aware — INJECT_FIELD
   * matches the literal-MASKED structural source and slices every
   * captured group from the raw text (the offset-preserving masker).
   * Arms (orderings pinned per R5-F3 — the vanish shapes are
   * INJECT-FIRST): (1) a ')' inside a scalar string argument;
   * (2) a ';' inside a brace-interior string; (3) a ')' inside a
   * NESTED annotation's string — all three MINT (RED today: zero
   * facts, the round-4 vanish residuals CR rejected); (4) the ghost
   * arm (R5-F4): a field declaration spelled INSIDE a string literal
   * in a method body — today the raw matcher FABRICATES the field
   * (the in-literal mint, the false-DEFINITE class); post-fix masked:
   * NO ghost fact (RED today by the fabricated fact's EXISTENCE);
   * (5) controls: plain mint, static decline.
   */
  @Test
  void k166StringAwareFieldScanner() throws IOException {
    Path root = quarkusRoot("quarkus-k166/src/main/java");
    write(root, "demo/H166.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class H166 { }
        """);
    write(root, "demo/T166.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public class T166 {
          @Inject @Named("a)b") H166 parenField;
          @Inject @F166({"a;b"}) H166 semiStringField;
          @Inject @G166(a = @R166("x)y")) H166 nestedStringField;
          @Inject H166 plainField;
          static @Inject H166 staticField;
          @Inject @Named("a;b") H166 semiScalarField;
          @Inject H166 tailField = "x;@Inject H166 g;";
          void body() {
            String s = "@Inject H166 ghost;";
          }
        }
        @interface Named { String value() default ""; }
        @interface F166 { String[] value(); }
        @interface G166 { R166 a(); }
        @interface R166 { String value(); }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("T166#parenField"))
            .count(),
        "a close-paren INSIDE a scalar string argument no longer "
            + "unparses the annotation (CR 4902920333's Minor — the "
            + "round-4 vanish residual, superseded); facts: "
            + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("T166#semiStringField"))
            .count(),
        "a semicolon inside a brace-interior string is string-aware "
            + "(masked) — the field MINTS; facts: " + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("T166#nestedStringField"))
            .count(),
        "a close-paren inside a NESTED annotation's string keeps the "
            + "nested args parseable — the field MINTS; facts: "
            + injections);
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("ghost"))
            .count(),
        "the ghost arm (R5-F4): a field declaration spelled INSIDE a "
            + "string literal in a method body never mints — the "
            + "raw matcher's in-literal fabrication (the "
            + "false-DEFINITE class, the superseded §C residual) is "
            + "dead under the masked match; facts: " + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("T166#semiScalarField"))
            .count(),
        "impl-review round-1 F4: a semicolon inside a SCALAR string "
            + "argument is masked inert — the same recovery class as "
            + "the brace-interior arm; facts: " + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("T166#tailField"))
            .count(),
        "the initializer-tail control mints its own field; facts: "
            + injections);
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("T166#g"))
            .count(),
        "impl-review round-1 F4: the initializer-tail ghost (a whole "
            + "field declaration spelled inside an initializer string "
            + "literal — fabricated 'g' pre-fix by probe) never "
            + "mints; facts: " + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("T166#plainField"))
            .count(),
        "the plain control keeps minting; facts: " + injections);
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("T166#staticField"))
            .count(),
        "the static control still declines; facts: " + injections);
  }

  /**
   * K167 (#246 §CR5 V1 + R5-F2/R5-F5, CR 4902920333; pairs arm
   * stack-and-lane-sized per the GREEN re-shape): the repeated
   * argument-group arm must not overflow the matcher stack, and the
   * argument alternation must be bounded ({0,63} args / {1,127}
   * lead, R5-F1). Arms: (1) a string argument with 800 consecutive
   * "()" pairs — the analysis COMPLETES and the field MINTS through
   * the masked match. Sizing honesty (recorded, RESOLUTION-246
   * §CR5): the raw matcher's SOE boundary is ~800 pairs at CI's 1m
   * stacks (CR's Corretto probe: 400 clean / 800 SOE) and ~3200 at
   * this host's 2048k default — the 800-pair arm reds on CI stacks
   * only; the 4000-pair RED-by-run receipt on the 2048k lane lives
   * in the RED commit (305df7bd, 1042s Pattern Loop/GroupHead
   * overflow). The fixture does NOT use a larger pile because the
   * SIBLING METHOD pattern (extractMethods on the item-F
   * declaration-masked source) detonates super-cubically on masked
   * argument runs (curve receipt: 116ms@200 / 893ms@400 / 10.4s@900
   * / ~17min@4000, jstack trace in RESOLUTION-246 §CR5) — a #243-
   * filed sibling of this round's SOE class, pre-existing, out of
   * this issue's letter. (2) The above-cap arm (64 nested one-level
   * groups > the {0,63} bound) — the file yields ZERO facts (R5-F5:
   * no fabricated names at all; ~1.4s by run). (3) The >127 LEAD-cap
   * ORDERING arm (impl-review round-1 F3): a field carrying 128
   * annotations with @Inject LAST still MINTS — the full-lead match
   * fails at the {1,127} bound and a mid-pile restart re-anchors on
   * the LAST 127-annotation window ending at @Inject; the real field
   * is found (with a truncated qualifier lead). The fail-closed
   * wording applies to inject-FIRST orderings only.
   */
  @Test
  void k167BoundedArgumentAlternation() throws IOException {
    Path root = quarkusRoot("quarkus-k167/src/main/java");
    write(root, "demo/H167.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class H167 { }
        """);
    write(root, "demo/T167.java", ("""
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public class T167 {
          @Inject @N167("%s") H167 pairsField;
          @Inject H167 plainField;
        }
        @interface N167 { String value(); }
        """).formatted("()".repeat(800)));
    java.util.List<String> members = new java.util.ArrayList<>();
    java.util.List<String> declarations = new java.util.ArrayList<>();
    for (int i = 1; i <= 64; i++) {
      members.add("a" + i + " = @" + "R167(" + i + ")");
      declarations.add("int a" + i + "();");
    }
    write(root, "demo/B167.java", ("""
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public class B167 {
          @Inject @Big167(%s) H167 capField;
        }
        @interface Big167 { %s }
        @interface R167 { int value(); }
        """).formatted(String.join(", ", members),
        String.join(" ", declarations)));
    StringBuilder leadPrefix = new StringBuilder();
    StringBuilder leadDecls = new StringBuilder();
    for (int i = 1; i <= 128; i++) {
      leadPrefix.append("Ann").append(i).append("(1) ");
      leadDecls.append("@interface Ann").append(i).append(" { }\n");
    }
    write(root, "demo/L167.java", ("""
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public class L167 {
          %s @Inject H167 leadCapField;
        }
        %s
        """).formatted(leadPrefix.toString().trim(),
        leadDecls.toString().trim()));

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("T167#pairsField"))
            .count(),
        "the 800-pair string argument is masked to spaces before "
            + "matching — no StackOverflowError at any stack size, "
            + "the field MINTS (the raw matcher's boundary is ~800 "
            + "pairs at CI's 1m stacks, ~3200 at a 2048k default; "
            + "the 4000-pair RED receipt is in the RED commit); "
            + "facts: " + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("T167#plainField"))
            .count(),
        "the plain control keeps minting; facts: " + injections);
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("B167"))
            .count(),
        "the above-cap arm (64 nested groups > the {0,63} bound) "
            + "yields ZERO facts from the whole file — fail-closed, "
            + "no fabricated names (R5-F5's broadened assert); facts: "
            + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("L167#leadCapField"))
            .count(),
        "the >127 LEAD-CAP ORDERING arm (128 annotations, @Inject "
            + "LAST): the full-lead match fails at the {1,127} bound "
            + "and the mid-pile restart re-anchors on the tail "
            + "127-annotation window ending at @Inject — the real "
            + "field still MINTS (impl-review round-1 F3: the "
            + "fail-closed wording holds for inject-FIRST orderings "
            + "only); facts: " + injections);
  }

  private Path springRoot(String relative) {
    return temp.resolve(relative);
  }

  /** Returns the Quartz entrypoint facts (issue #94 §2), identified by rule. */
  private static List<SemanticCallFacts.Fact> quartzEntrypoints(SemanticCallFacts facts) {
    return facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("framework_entrypoint"))
        .filter(item -> "spring-quartz-job".equals(item.modelRule()))
        .toList();
  }

  private Path quarkusRoot(String relative) {
    return temp.resolve(relative);
  }

  private SemanticCallFacts analyze(
      AnalysisContext.Framework framework,
      Path sourceRoot,
      List<AnalysisContext.FrameworkMetadata> metadata) {
    return analyze(framework, sourceRoot, metadata,
        framework == AnalysisContext.Framework.QUARKUS ? 21 : 17);
  }

  /** Issue #165: the release-parameterized form for the JEP 512 cells. */
  private SemanticCallFacts analyze(
      AnalysisContext.Framework framework,
      Path sourceRoot,
      List<AnalysisContext.FrameworkMetadata> metadata,
      int release) {
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id(framework == AnalysisContext.Framework.QUARKUS ? "quarkus-production" : "spring-production")
        .framework(framework)
        .frameworkVersion(framework == AnalysisContext.Framework.QUARKUS ? "3.40.1" : "2.7.18")
        .fixtureId(framework == AnalysisContext.Framework.QUARKUS ? "java21-quarkus" : "fsi-spring-boot")
        .javaRelease(release)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve("classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting());
    for (AnalysisContext.FrameworkMetadata item : metadata) {
      builder.frameworkMetadata(item);
    }
    return new JavaAnalysisAdapter().analyze(builder.build(), AnalysisGraph.empty());
  }

  /**
   * #243 CR2 §2 (the RED-pin harness): the analyze variant with ONE
   * ACTIVE binding-candidate row — the ladder's exactCandidateSelection
   * arm fires only when the context carries a matching ACTIVE row
   * (the plain analyze harness carries no binding rows, so its
   * injection facts top out at POSSIBLE and the cap pins could never
   * contrast the ladder's DEFINITE against the witness arm's
   * ABSTENTION-capped POSSIBLE). The row's candidateId matches the
   * fixture's helper bean exactly.
   */
  private SemanticCallFacts analyzeVerified(
      Path sourceRoot, AnalysisContext.BindingCandidateMetadata row) {
    return new JavaAnalysisAdapter().analyze(AnalysisContext.builder()
        .id("quarkus-production")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("java21-quarkus")
        .javaRelease(21)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve("classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(metadata("quarkus-cdi-annotations"))
        .frameworkBindingMetadata(new AnalysisContext.FrameworkBindingMetadata(
            "0.1.0", List.of(row), List.of(), List.of()))
        .build(), AnalysisGraph.empty());
  }

  /** Returns the dependency_injection facts (the K191 multi-root helper). */
  private static List<SemanticCallFacts.Fact> injectionsFor(SemanticCallFacts facts) {
    return facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
  }

  /** Returns the entrypoint facts for one callee identity. */
  private static List<SemanticCallFacts.Fact> entrypoints(SemanticCallFacts facts, String callee) {
    return facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("framework_entrypoint"))
        .filter(item -> item.callee().equals(callee))
        .toList();
  }

  /** Returns the single entrypoint fact for one callee identity. */
  private static SemanticCallFacts.Fact entrypoint(SemanticCallFacts facts, String callee) {
    List<SemanticCallFacts.Fact> matches = entrypoints(facts, callee);
    assertEquals(1, matches.size(), "expected exactly one entrypoint fact for " + callee);
    return matches.get(0);
  }

  private static void write(Path root, String relative, String source) throws IOException {
    Path path = root.resolve(relative);
    Files.createDirectories(path.getParent());
    Files.writeString(path, source);
  }
    // ------------------------------------------------------------------
  // K105-K106b (#238 item 1, R2): the PER-SIGNATURE witness channel.
  // ------------------------------------------------------------------

  /**
   * K105 (#238 item 1, RED — the abstract arm): an abstract
   * bean-annotated base with TWO `@Observes` methods; the concrete
   * bean subclass overrides only ONE. Per-key: the base's
   * NON-overridden observer still registers through the child bean
   * (base-attributed); the overridden key does not appear as a base
   * fact (ArC attributes the re-declared override to the subclass,
   * which the direct arm emits on its own).
   */
  @Test
  void k105PartialOverrideKeepsNonOverriddenObserver() throws IOException {
    Path root = quarkusRoot("quarkus-k105/src/main/java");
    write(root, "demo/Pb96.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class Pb96 {
          void onKept(@Observes String event) { }
          abstract void onOverridden(@Observes Integer event);
        }
        """);
    write(root, "demo/Pc96.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public class Pc96 extends Pb96 {
          @Override
          void onOverridden(@Observes Integer event) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(1, entrypoints(facts, "demo.Pb96#onKept").size(),
        "the NON-overridden base observer still registers through "
            + "the child bean (per-signature witness); facts: "
            + facts.frameworkFacts());
    assertEquals(0, entrypoints(facts, "demo.Pb96#onOverridden").size(),
        "the colliding key does not appear as a base fact (ArC "
            + "attributes the override to the subclass); facts: "
            + facts.frameworkFacts());
    assertEquals(1, entrypoints(facts, "demo.Pc96#onOverridden").size(),
        "the child's own override rides the DIRECT observer arm; "
            + "facts: " + facts.frameworkFacts());
  }

  /**
   * K106 (#238 item 1, RED — the vetoed arm): the same partition on
   * the CR-3/F4 vetoed corner; both base arms share the per-key
   * witness, so a wiring defect splitting them reddens a cell.
   */
  @Test
  void k106VetoedBasePartialOverrideKeepsNonOverriddenObserver() throws IOException {
    Path root = quarkusRoot("quarkus-k106/src/main/java");
    write(root, "demo/Vb97.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.inject.Vetoed;
        import jakarta.enterprise.event.Observes;
        @Vetoed
        @ApplicationScoped
        public class Vb97 {
          void onKept(@Observes String event) { }
          void onOverridden(@Observes Integer event) { }
        }
        """);
    write(root, "demo/Vc97.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public class Vc97 extends Vb97 {
          @Override
          void onOverridden(@Observes Integer event) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(1, entrypoints(facts, "demo.Vb97#onKept").size(),
        "the vetoed base's NON-overridden observer still registers "
            + "through the child bean; facts: " + facts.frameworkFacts());
    assertEquals(0, entrypoints(facts, "demo.Vb97#onOverridden").size(),
        "the colliding key does not appear as a base fact; facts: "
            + facts.frameworkFacts());
    assertEquals(1, entrypoints(facts, "demo.Vc97#onOverridden").size(),
        "the child's own override rides the DIRECT observer arm; "
            + "facts: " + facts.frameworkFacts());
  }

  /**
   * K106b (#238 item 1, RED — per-key, multiple children): TWO
   * bean-annotated children, each overriding a DISJOINT one of the
   * two base `@Observes` methods (plan-review round 2 finding 2: a
   * fully clean child would not redden — today's type-level witness
   * survives it). Under per-key, EVERY key is clean in the OTHER
   * child, so both base observers emit; today every child collides
   * and the type-level witness is lost entirely.
   */
  @Test
  void k106bDisjointPartialOverridesKeepBothBaseObservers() throws IOException {
    Path root = quarkusRoot("quarkus-k106b/src/main/java");
    write(root, "demo/Wb.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class Wb {
          void onKeptBySecond(@Observes String event) { }
          void onKeptByFirst(@Observes Integer event) { }
        }
        """);
    write(root, "demo/Wc1.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public class Wc1 extends Wb {
          @Override
          void onKeptByFirst(@Observes Integer event) { }
        }
        """);
    write(root, "demo/Wc2.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public class Wc2 extends Wb {
          @Override
          void onKeptBySecond(@Observes String event) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(1, entrypoints(facts, "demo.Wb#onKeptByFirst").size(),
        "the key overridden by Wc1 is witnessed through Wc2 "
            + "(per-key, per-bean registration); facts: "
            + facts.frameworkFacts());
    assertEquals(1, entrypoints(facts, "demo.Wb#onKeptBySecond").size(),
        "the key overridden by Wc2 is witnessed through Wc1; facts: "
            + facts.frameworkFacts());
  }

  // ------------------------------------------------------------------
  // K107 (#238 item 2, R3 closed): the scheduler promotions join the
  // observer evidence.
  // ------------------------------------------------------------------

  /**
   * K107 (#238 item 2, R3 closed): an UNSCOPED concrete class with a
   * canonical INSTANCE `@Scheduled` method and its OWN `@Observes`
   * method. SchedulerProcessor's auto-add-scope build step promotes
   * the class to a bean (FV5), so the observer registers — the
   * scheduler set is admitted into the observer evidence channel
   * (previously ConsumeEvent-only, the bounded #172 channel R3
   * deliberately left). Today the observer declines (witness-only
   * boundary); mv3 guards the admission.
   */
  @Test
  void k107SchedulerPromotedClassOwnObserverEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k107/src/main/java");
    write(root, "demo/Sp98.java", """
        package demo;
        import jakarta.enterprise.event.Observes;
        import io.quarkus.scheduler.Scheduled;
        public class Sp98 {
          @Scheduled(every = "7s")
          public void tick() { }
          void onEvent(@Observes String event) { }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-scheduler-annotations"),
        metadata("quarkus-cdi-observer-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertEquals(1, entrypoints(facts, "demo.Sp98#tick").size(),
        "the unscooped class's instance schedule emits (the "
            + "auto-add-scope arm, unchanged); facts: "
            + facts.frameworkFacts());
    assertEquals(1, entrypoints(facts, "demo.Sp98#onEvent").size(),
        "the scheduler-promoted class's OWN observer registers — the "
            + "scheduler set joins the observer evidence channel; "
            + "facts: " + facts.frameworkFacts());
  }

  // ------------------------------------------------------------------
  // K108-K111 (incl. K109b/K109c) (#238 item 3): the findBeans-shaped
  // candidate kind gates at the proxy/candidate/injection scans.
  // ------------------------------------------------------------------

  /**
   * K108 (#238 item 3, RED): an `@ApplicationScoped` ENUM with an
   * enum-own plain method. ArC never creates the client proxy an
   * enum was annotated for (never a bean candidate — the findBeans
   * candidate loop); today the proxy family's annotation-driven gate
   * yields one `quarkus-proxy` fact for the method. K58's enum
   * fixture is the sanctioned-edit twin of this shape.
   */
  @Test
  void k108EnumProxyFactKindGatedOut() throws IOException {
    Path root = quarkusRoot("quarkus-k108/src/main/java");
    write(root, "demo/EnumProxy.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public enum EnumProxy {
          ;
          public void work() { }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-scheduler-annotations"),
        metadata("quarkus-cdi-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertEquals(0, factIdCount(facts, "quarkus-proxy-"),
        "an enum is never an Arc bean candidate — no client proxy "
            + "fact for its members; facts: " + facts.frameworkFacts());
  }

  /**
   * K109 (#238 item 3, RED): an `@ApplicationScoped` ABSTRACT class
   * with a plain method — the abstract arm of the same
   * candidate-loop rejection at the proxy gate (K60's
   * abstract-supermethod assertion is the sanctioned-edit twin).
   */
  @Test
  void k109AbstractProxyFactKindGatedOut() throws IOException {
    Path root = quarkusRoot("quarkus-k109/src/main/java");
    write(root, "demo/AbsProxy.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public abstract class AbsProxy {
          public void work() { }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-scheduler-annotations"),
        metadata("quarkus-cdi-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertEquals(0, factIdCount(facts, "quarkus-proxy-"),
        "an abstract class is never an Arc bean candidate — no "
            + "client proxy fact for its members; facts: "
            + facts.frameworkFacts());
  }

  /**
   * K109b (#238 item 3, RED — the abstract shape at the CANDIDATE
   * gate; plan-review round 1 finding 4): an `@ApplicationScoped`
   * abstract class with a concrete `@ApplicationScoped` consumer
   * whose field injects it. Today the candidate gate fabricates a
   * bounded-model match target for the abstract type; the unified
   * predicate declines it (an abstract class is never a bean
   * candidate — injection through a concrete subclass bean is the
   * recorded #84/#94 root-loss residual, PLAN-238 §2.3).
   */
  @Test
  void k109bAbstractBeanCandidateKindGatedOut() throws IOException {
    Path root = quarkusRoot("quarkus-k109b/src/main/java");
    write(root, "demo/AbsCand.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public abstract class AbsCand {
          public void work() { }
        }
        """);
    write(root, "demo/AbsConsumer.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public class AbsConsumer {
          @Inject AbsCand dep;
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    assertEquals(0, facts.frameworkFacts().stream()
            .filter(item -> item.relationshipType().equals("dependency_injection"))
            .filter(item -> item.callee().startsWith("demo.AbsCand#"))
            .count(),
        "no bean candidate exists for an abstract type — no bounded-"
            + "model match names it; facts: " + facts.frameworkFacts());
  }

  /**
   * K109c (#238 item 3, RED — the abstract shape at the INJECTION
   * gate; rounds 1 finding 4 + 2 MINOR 2: the field AND the injected
   * method corner): an `@ApplicationScoped` abstract class carrying
   * an `@Inject` field and an `@Inject` setter of a concrete bean
   * type. Today `componentOrPath` admits the abstract class's
   * injection block, so its members fabricate consumption facts; the
   * unified predicate declines them (the concrete-subclass-bean
   * injection is the #84/#94 root-loss residual, PLAN-238 §2.3).
   */
  @Test
  void k109cAbstractInjectionPointsKindGatedOut() throws IOException {
    Path root = quarkusRoot("quarkus-k109c/src/main/java");
    write(root, "demo/Helper.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper { }
        """);
    write(root, "demo/AbsInj.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class AbsInj {
          @Inject Helper helper;
          @Inject void setHelper(Helper helper) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    assertEquals(0, facts.frameworkFacts().stream()
            .filter(item -> item.relationshipType().equals("dependency_injection"))
            .filter(item -> item.caller().contains("demo.AbsInj#"))
            .count(),
        "an abstract class's members are never injected (no bean, no "
            + "instance) — no consumption facts name them; facts: "
            + facts.frameworkFacts());
  }

  /**
   * K110 (#238 item 3, RED): the ENUM shape at the candidate gate —
   * an `@ApplicationScoped` enum with a concrete `@ApplicationScoped`
   * consumer whose field injects it. The bounded model's fabricated
   * match target today names the enum; enums are never bean
   * candidates.
   */
  @Test
  void k110EnumBeanCandidateKindGatedOut() throws IOException {
    Path root = quarkusRoot("quarkus-k110/src/main/java");
    write(root, "demo/EnumCand.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public enum EnumCand {
          ;
          public void work() { }
        }
        """);
    write(root, "demo/EnumConsumer.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public class EnumConsumer {
          @Inject EnumCand dep;
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    assertEquals(0, facts.frameworkFacts().stream()
            .filter(item -> item.relationshipType().equals("dependency_injection"))
            .filter(item -> item.callee().startsWith("demo.EnumCand#"))
            .count(),
        "no bean candidate exists for an enum — no bounded-model "
            + "match names it; facts: " + facts.frameworkFacts());
  }

  /**
   * K111 (#238 item 3, RED — the ENUM shape at the injection gate,
   * the field AND the injected-method corner): an `@ApplicationScoped`
   * enum carrying an `@Inject` field and an `@Inject` setter of its
   * own type. Today `componentOrPath` admits the enum's injection
   * block AND the candidate gate fabricates the enum's own candidate
   * (the self-typed members make both observable through one
   * dependency_injection fact each); the unified predicate declines
   * both gates.
   */
  @Test
  void k111EnumInjectionPointsKindGatedOut() throws IOException {
    Path root = quarkusRoot("quarkus-k111/src/main/java");
    write(root, "demo/EnumInj.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public enum EnumInj {
          ;
          @Inject EnumInj self;
          @Inject void setSelf(EnumInj self) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    assertEquals(0, facts.frameworkFacts().stream()
            .filter(item -> item.relationshipType().equals("dependency_injection"))
            .filter(item -> item.caller().contains("demo.EnumInj#"))
            .count(),
        "an enum's members are never injected (never a bean, never "
            + "an instance) — no consumption facts name them; facts: "
            + facts.frameworkFacts());
  }

  // ------------------------------------------------------------------
  // K112/K112b (#238 item 4): the producer channel's position-blind
  // candidateId, gated by the anonymous range.
  // ------------------------------------------------------------------

  /**
   * K112 (#238 item 4, RED): a `@Produces` method inside an anonymous
   * class in a bean field initializer + an `@Inject` consumer of the
   * produced type. Today `factOwner` names the top-level class, so
   * the producer candidate (and the consumer's match fact) fabricates
   * the owner `demo.AnonProducer#produceWidget`; the anonymous owner
   * (`AnonProducer$1`) is unnameable in the text seam — the candidate
   * abstains.
   */
  @Test
  void k112AnonymousProducerCandidateAbstains() throws IOException {
    Path root = quarkusRoot("quarkus-k112/src/main/java");
    write(root, "demo/AnonProducer.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.inject.Produces;
        @ApplicationScoped
        public class AnonProducer {
          Object seed = new Object() {
            @Produces Widget produceWidget() { return null; }
          };
        }
        """);
    write(root, "demo/Widget.java", "package demo; public class Widget { }\n");
    write(root, "demo/WidgetConsumer.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public class WidgetConsumer {
          @Inject Widget widget;
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    assertEquals(0, facts.frameworkFacts().stream()
            .filter(item -> item.relationshipType().equals("dependency_injection"))
            .filter(item -> item.callee().startsWith("demo.AnonProducer#produceWidget"))
            .count(),
        "the anonymous-class producer's owner is unnameable (Outer$1) "
            + "— the candidate abstains, no fabricated top-level "
            + "owner; facts: " + facts.frameworkFacts());
  }

  /**
   * K112b (#238 item 4, RED; plan-review round 3 finding 2 — the
   * constant-body corner the anonymous-range list provably covers
   * but no cell tested): a `@Produces` method inside an enum
   * constant body + an `@Inject` consumer of the produced type.
   * Today the candidate fabricates `demo.EnumProducer#produceGadget`
   * (the constant body is javac's anonymous `E$1`, JLS 8.9.1 — a
   * member the enum does not have); the gate abstains it.
   */
  @Test
  void k112bEnumConstantBodyProducerCandidateAbstains() throws IOException {
    Path root = quarkusRoot("quarkus-k112b/src/main/java");
    write(root, "demo/EnumProducer.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.inject.Produces;
        @ApplicationScoped
        public enum EnumProducer {
          A {
            @Produces Gadget produceGadget() { return null; }
          };
        }
        """);
    write(root, "demo/Gadget.java", "package demo; public class Gadget { }\n");
    write(root, "demo/GadgetConsumer.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public class GadgetConsumer {
          @Inject Gadget gadget;
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    assertEquals(0, facts.frameworkFacts().stream()
            .filter(item -> item.relationshipType().equals("dependency_injection"))
            .filter(item -> item.callee().startsWith("demo.EnumProducer#produceGadget"))
            .count(),
        "the constant-body producer's real owner is the anonymous "
            + "E$1 (JLS 8.9.1) — the candidate abstains, no "
            + "fabricated enum owner; facts: " + facts.frameworkFacts());
  }

  // ------------------------------------------------------------------
  // K113 (#238 item 5): the package-info @Vetoed residual PINNED.
  // ------------------------------------------------------------------

  /**
   * K113 (#238 item 5, PIN — the package-level veto residual,
   * characterized): a `package-info.java` carrying
   * `@jakarta.enterprise.inject.Vetoed` + a scoped concrete class
   * with `@Observes` in that package. The text seam never models the
   * package-level veto (ArC 3.40.1 `isVetoed`'s second arm, javap
   * 3662–3688, FV1/FV2): `SourceMetadataScannerState.isDescriptorSource`
   * excludes `package-info.java` at selection, so the scanner never
   * sees the annotation and the observer keeps EMITTING (the
   * recorded over-approximation; DECLINING it needs
   * package-declaration modeling, PLAN-238 §2.5). PIN is green by
   * construction — green today, green under every unrelated change;
   * the cell makes the residual visible, not silent.
   */
  @Test
  void k113PackageInfoVetoOverApproximationPinned() throws IOException {
    Path root = quarkusRoot("quarkus-k113/src/main/java");
    write(root, "demo/package-info.java", """
        @jakarta.enterprise.inject.Vetoed
        package demo;
        """);
    write(root, "demo/PkgBean.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public class PkgBean {
          void onEvent(@Observes String event) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(1, entrypoints(facts, "demo.PkgBean#onEvent").size(),
        "the package-info veto is NOT modeled (the descriptor file "
            + "never enters the scan) — the observer still emits; "
            + "the over-approximation is pinned visible; facts: "
            + facts.frameworkFacts());
  }

  // ------------------------------------------------------------------
  // K116/K117/K125 (#238 item 1): the canonical-key partition — the
  // respelling collision (K116), the genuine-overload guard (K117),
  // the domain-tag obscured-overload proof (K125).
  // ------------------------------------------------------------------

  /**
   * K116 (#238 item 1, owner-sanctioned FLIP to the ArC-true
   * partition under the default flag-on run): the subclass overrides
   * the base observer with a DIFFERENT SPELLING of the same type.
   * ArC's MethodSignatureKey uses erased types, so the override
   * collides and only the child registers — and the javac index is
   * armed by default (#66), so the key helper canonicalizes both
   * members through it: `String` and `java.lang.String` render the
   * same canonical key, the subclass's declaration costs its key,
   * and the BASE DECLINES. The child's override rides the direct
   * arm. (The text-seam residual remains for the
   * opt-out/un-correlated set — K122 pins it.)
   */
  @Test
  void k116RespellingCollidesCanonicallyBaseDeclines() throws IOException {
    Path root = quarkusRoot("quarkus-k116/src/main/java");
    write(root, "demo/B116.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class B116 {
          void onEvt(@Observes String event) { }
        }
        """);
    write(root, "demo/C116.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public class C116 extends B116 {
          @Override
          void onEvt(@Observes java.lang.String event) { }
        }
        """);

    // (#238 record round 14, C-p1k): this cell pins the FLAG-ON partition and
    // must not run (let alone fail) when the JVM has explicitly
    // opted out of the index — the opt-out arm is K122's partition
    // and the unconditional canonical canary is K122b (which arms
    // the flag itself). No property toggling in the parallel class.
    Assumptions.assumeTrue(JavacSourceSymbolIndex.enabled());
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(1, entrypoints(facts, "demo.C116#onEvt").size(),
        "the child's own respelled override rides the direct arm; "
            + "facts: " + facts.frameworkFacts());
    assertEquals(0, entrypoints(facts, "demo.B116#onEvt").size(),
        "the same-erasure respelling COLLIDES through the index's "
            + "canonical key (the flag-on arm of the index-canonical key) — ArC "
            + "registers only the child, so the base declines; "
            + "facts: " + facts.frameworkFacts());
  }

  /**
   * K117 (the grafted record round 1, finding 1, PIN — the ArC-faithful
   * half): the subclass declares a same-name GENUINE OVERLOAD with a
   * different parameter type. ArC's key does NOT collide, so the
   * base's observer still registers through the child bean — the
   * witness MUST keep the overridden-key discipline only, and both
   * registrations are real.
   */
  @Test
  void k117OverloadKeepsBothRegistrationsPinned() throws IOException {
    Path root = quarkusRoot("quarkus-k117/src/main/java");
    write(root, "demo/B117.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class B117 {
          void onStr(@Observes String event) { }
        }
        """);
    write(root, "demo/C117.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public class C117 extends B117 {
          void onStr(@Observes Integer event) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(1, entrypoints(facts, "demo.B117#onStr").size(),
        "a genuine overload does NOT collide — the base's observer "
            + "still registers through the child bean (ArC-faithful; "
            + "this is WHY K116's shape cannot be tightened); facts: "
            + facts.frameworkFacts());
    assertEquals(1, entrypoints(facts, "demo.C117#onStr").size(),
        "the child's own overload registers through the direct arm; "
            + "facts: " + facts.frameworkFacts());
  }

  /**
   * K125 (#238 record round 10, CR-D, RED): the package-name
   * obscuring shape — a scoped abstract base whose override lives in
   * a child with nested `static class java { static class lang {
   * static class String {} } }` (compilation-legal, JLS 6.5.2). In
   * the child's file, `java.lang.String` resolves to the NESTED type
   * (not the JDK type), so the override is a GENUINE OVERLOAD — but
   * the child's multi-type file forces JavacMemberCorrelation to
   * abstain, so its key stays TEXT `java.lang.String` while the base
   * canonicalizes to CANONICAL `java.lang.String`. Before the domain
   * tag, `declaresSignature` treated these DIFFERENT types as equal
   * and killed the base's witness (a REAL root lost). The fix:
   * canonical keys carry a `\u0001` tag the text path cannot
   * produce, so a canonical-to-text comparison is never equal.
   */
  @Test
  void k125ObscuredKeyDomainSplitPreservesOverload() throws IOException {
    Path root = quarkusRoot("quarkus-k125/src/main/java");
    write(root, "demo/Base125.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class Base125 {
          void onEvt(@Observes String event) { }
        }
        """);
    write(root, "demo/Child125.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public class Child125 extends Base125 {
          void onEvt(@Observes java.lang.String event) { }
          static class java {
            static class lang {
              static class String { }
            }
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(1, entrypoints(facts, "demo.Child125#onEvt").size(),
        "the child's GENUINE overload (java.lang.String resolves to "
            + "the NESTED type, not the JDK String — a genuinely "
            + "different type) still emits through the direct arm; "
            + "facts: " + facts.frameworkFacts());
    assertEquals(1, entrypoints(facts, "demo.Base125#onEvt").size(),
        "the base's observer STILL REGISTERS through the child bean — "
            + "the obscured text key no longer collides with the "
            + "canonical key across domains (the \\u0001 tag makes "
            + "canonical-to-text never equal); facts: "
            + facts.frameworkFacts());
  }

  // ------------------------------------------------------------------
  // K115-K121 (the member gate family): nested-owner eligibility at
  // the FACT level — declines (K115), complete observation (K118/
  // K119), the mint-side mask (K120), the nested @Path resource (K121).
  // ------------------------------------------------------------------

  /**
   * K115 (the grafted record, finding 2, RED): the file-level bean
   * gate says nothing about a member's DECLARING type — a bean file
   * (`demo.Host`) can nest named non-candidate types (an abstract
   * member class, an enum) whose `@Inject` members the file-level
   * `componentOrPath` gate admitted today, fabricating consumption
   * facts for members never instantiated through a bean. The
   * member-level gate admits a named nested member only when ITS
   * declaring type is an Arc bean candidate (the unified predicate on
   * the nested type's own block); top-level members keep the
   * file-level decision; "unknown" (anonymous range) abstains.
   */
  @Test
  void k115NestedNonCandidateInjectionMembersDecline() throws IOException {
    Path root = quarkusRoot("quarkus-k115/src/main/java");
    write(root, "demo/Helper.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper { }
        """);
    write(root, "demo/Host.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public class Host {
          @Inject Helper topField;
          public static abstract class NestedBase {
            @Inject Helper nestedField;
            @Inject void setNested(Helper helper) { }
          }
          public enum NestedEnum {
            ;
            @Inject Helper enumField;
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, injections.size(),
        "only the top-level member's injection point survives — "
            + "nested non-candidate members never inject; facts: "
            + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.Host#topField"))
            .count(),
        "the top-level member keeps its injection fact (the file-level "
            + "decision is unchanged); facts: " + injections);
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("NestedBase")
                || item.caller().contains("NestedEnum"))
            .count(),
        "no consumption facts name the nested abstract member class or "
            + "the nested enum");
  }

  /**
   * K118 (the grafted record follow-up, RED): an abstract
   * `@ApplicationScoped` outer WITHOUT `@Path`, containing an
   * `@ApplicationScoped` static nested class whose `@Inject` field
   * and setter point at a concrete bean. The nested class IS an Arc
   * bean candidate — its members are really injected and MUST emit.
   * The outer's OWN top-level `@Inject` member never injects (abstract
   * classes are never beans) and must decline — enforced by the
   * member arm's file-level check, not by observation absence.
   * Baselines: at this cell's RED baseline (the post-S4 tree) the
   * unified candidate predicate sat at the FILE level, so the whole
   * file was skipped there (the nested members were missing facts —
   * the RED half — and the outer's decline was vacuous). At
   * MERGE-BASE the shape-blind raw cdiBean file gate observed this
   * file and emitted all three members; the cell's merge-base
   * discriminator is therefore the outer-decline half (merge-base
   * fabricates AbsOuter#outerField; the top-level member arm
   * removes it, mv11's partition). The nested-emit half pins the
   * relaxation (mv10's partition).
   */
  @Test
  void k118CandidateNestedInNonCandidateOuterEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k118/src/main/java");
    write(root, "demo/Helper118.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper118 { }
        """);
    write(root, "demo/AbsOuter.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class AbsOuter {
          @Inject Helper118 outerField;
          @jakarta.enterprise.context.ApplicationScoped
          public static class Nested {
            @Inject Helper118 nestedField;
            @Inject void setNested(Helper118 helper) { }
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(2, injections.size(),
        "the nested candidate's field and setter members both emit — "
            + "the file-level gate must not suppress a nested bean's "
            + "members; facts: " + injections);
    assertEquals(2, injections.stream()
            .filter(item -> item.caller().contains("demo.AbsOuter$Nested#"))
            .count(),
        "both nested-member facts name the nested candidate; facts: "
            + injections);
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("demo.AbsOuter#outerField"))
            .count(),
        "the abstract outer's own top-level member never injects — no "
            + "consumption fact names it (enforced at the member arm, "
            + "not by observation absence); facts: " + injections);
  }

  /**
   * K119 (the grafted record follow-up, PIN — the constructor arm's
   * documented over-approximation): an abstract `@ApplicationScoped`
   * top-level class with an `@Inject` CONSTRUCTOR over a concrete bean
   * AND an `@Inject` field. The constructor arm is `annotated`-only at
   * BOTH layers (it never consulted the file-level gate, and the fact
   * layer exempts the constructor kind) — the constructor fact still
   * EMITS through the annotated-class channel (the pre-existing
   * over-approximation LOAD-BEARING in the e2e
   * late-loading/cdi-injection: demo.App is unannotated and its
   * `#<init>(Greeter)` fact is required). The field form declines.
   * PIN is green today and must stay green under round 7 (a future
   * file-level constructor "restoration" would redden the e2e cell —
   * this pin makes the asymmetry deliberate and visible).
   */
  @Test
  void k119ConstructorArmOverApproximationPinned() throws IOException {
    Path root = quarkusRoot("quarkus-k119/src/main/java");
    write(root, "demo/Helper119.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper119 { }
        """);
    write(root, "demo/AbsCtor.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class AbsCtor {
          @Inject Helper119 outerField;
          @Inject public AbsCtor(Helper119 helper) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, injections.size(),
        "exactly one fact — the constructor through the annotated-only "
            + "arm; the field form declines; facts: " + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.AbsCtor#<init>"))
            .count(),
        "the abstract class's @Inject constructor fact still emits "
            + "(annotated-only arm, the documented over-approximation "
            + "load-bearing in the cdi-injection e2e); facts: "
            + injections);
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("demo.AbsCtor#outerField"))
            .count(),
        "the same class's @Inject field form declines (abstract is "
            + "never a bean); facts: " + injections);
  }

  /**
   * K120 (#238 record round 8, F-A, RED): an unscoped class with an
   * instance `@Scheduled` (K107 evidence) carrying a parameter whose
   * `@Observes` is a nested annotation VALUE (`@Carrier(@Observes)`,
   * `Carrier.value()` of annotation type `Observes` — javac puts no
   * direct `@Observes` on the parameter; the F1/K89 shape). Previously
   * the bean gate declined the whole class and hid the textual
   * over-match; the K107 admission exposes the phantom observer. The
   * parameter-position block is F1-masked before matching (paren
   * interiors only). The PIN half holds the direct argumented form
   * (`@Observes(during = TransactionPhase.IN_PROGRESS)`, the Q2
   * spelling — real member, no `priority` on the harness annotation)
   * and PINS THE FLATTENED SYMBOL explicitly: the evidence-contract
   * change (argumented parameter-position occurrences render with
   * masked arguments) is deliberate, visible, and distinct from Q2's
   * untouched certainty-level pin (the promotion-path × argumented-form
   * pair is this cell's new variable).
   */
  @Test
  void k120NestedAnnotationValueObserverDeclines() throws IOException {
    Path root = quarkusRoot("quarkus-k120/src/main/java");
    write(root, "demo/Carrier.java", """
        package demo;
        import jakarta.enterprise.event.Observes;
        public @interface Carrier {
          Observes value();
        }
        """);
    write(root, "demo/Phantom120.java", """
        package demo;
        import io.quarkus.scheduler.Scheduled;
        import jakarta.enterprise.event.Observes;
        import jakarta.enterprise.event.TransactionPhase;
        public class Phantom120 {
          @Scheduled(every = "2s")
          void tick() { }
          void phantom(@Carrier(@Observes) String event) { }
          void real(@Observes(during = TransactionPhase.IN_PROGRESS) String event) { }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-scheduler-annotations"),
        metadata("quarkus-cdi-observer-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertEquals(1, entrypoints(facts, "demo.Phantom120#tick").size(),
        "the scheduler-promoted class's schedule emits (the K107 "
            + "evidence, unchanged); facts: " + facts.frameworkFacts());
    assertEquals(0, entrypoints(facts, "demo.Phantom120#phantom").size(),
        "a nested annotation VALUE is not a direct @Observes (javac "
            + "puts only @Carrier on the parameter; the F1/K89 "
            + "discipline) — the phantom declines; facts: "
            + facts.frameworkFacts());
    List<SemanticCallFacts.Fact> real =
        entrypoints(facts, "demo.Phantom120#real");
    assertEquals(1, real.size(),
        "the DIRECT argumented form still matches (paren interiors "
            + "masked, name token preserved); facts: "
            + facts.frameworkFacts());
    assertTrue(real.get(0).evidence().get(0).symbols().stream()
            .anyMatch(symbol -> symbol.startsWith("@Observes"))
            && real.get(0).evidence().get(0).symbols().stream()
                .noneMatch(symbol -> symbol.contains("during")),
        "the evidence symbol is FLATTENED under the F1 mask — the "
            + "documented contract change for parameter-position "
            + "occurrences (argument interiors render blanked), "
            + "pinned deliberately here; symbols: "
            + real.get(0).evidence().get(0).symbols());
  }

  /**
   * K121 (#238 record round 8, F-B, RED): a `public static` nested
   * class annotated only with `@Path` (a Quarkus REST resource — a
   * real bean) carrying `@Inject` members of a concrete bean inside an
   * `@ApplicationScoped` outer. Pre-round-7 the file-level `@Path`
   * disjunct kept these REAL injection facts; the relaxation's nested-owner
   * arm (candidacy only) regressed them. The nested arm now admits
   * shape-passing `@Path` nested declarations (the exclusions stay:
   * abstract/local/vetoed/non-static; the F1-masked hasAnnotation
   * mirrors the file-level arm's masked chain since the #238 seed S3 mask
   * — K127h closed the round-10 top-level asymmetry; the inherited
   * F1-family residual, not extended). The K115 nested non-candidate
   * guards are unchanged (no scope, no `@Path` ⇒ still declines).
   */
  @Test
  void k121NestedPathResourceInjectionEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k121/src/main/java");
    write(root, "demo/Helper121.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper121 { }
        """);
    write(root, "demo/RestOuter.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        import jakarta.ws.rs.Path;
        @ApplicationScoped
        public class RestOuter {
          @Path("/nested")
          public static class NestedResource {
            @Inject Helper121 service;
            @Inject void setService(Helper121 helper) { }
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(2, injections.size(),
        "the nested @Path resource is a real Quarkus bean — its field "
            + "and setter injection facts emit; facts: " + injections);
    assertEquals(2, injections.stream()
            .filter(item -> item.caller().contains("demo.RestOuter$NestedResource#"))
            .count(),
        "both facts name the nested resource; facts: " + injections);
  }

  /**
   * K148 (#243 item 2, C7vvC, RED): a shape-eligible nested owner
   * declaring an instance {@code @Produces} method is a dependent
   * bean with real injection sites — ArC 3.40.1
   * {@code BeanDeployment.findBeans} registers a class whose method
   * carries {@code @Produces} and has NO bean-defining annotation
   * AS {@code @Dependent} ("Producer method found but %s has no
   * bean defining annotation - using @Dependent", receipt in
   * PLAN-243 §1 item 2), so the unscoped static Factory inside a
   * {@code @Path} outer has real {@code @Inject} members. Today the
   * member gate's nested arms admit it no way (no scope annotation
   * ⇒ not a candidate; no {@code @Path} ⇒ not a nested resource) —
   * the fact declines. The GREEN shape under RED: an extra nested
   * arm admitting owners in a PRODUCER-EVIDENCE set (keyed on the
   * position-resolved owner at the producer walk — the outer type
   * is never admitted through this channel, the r2 review's
   * outer-never-admitted pin; the K112 anonymous skip and the
   * instance-method requirement ride the walk).
   */
  @Test
  void k148ProducerDeclaringNestedOwnerInjectionEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k148/src/main/java");
    write(root, "demo/Helper148.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper148 { }
        """);
    write(root, "demo/Widget148.java", """
        package demo;
        public class Widget148 { }
        """);
    write(root, "demo/RestOuter148.java", """
        package demo;
        import jakarta.enterprise.inject.Produces;
        import jakarta.inject.Inject;
        import jakarta.ws.rs.Path;
        @Path("/outer148")
        public class RestOuter148 {
          public static class Factory {
            @Produces Widget148 make() { return null; }
            @Inject Helper148 widget;
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, injections.size(),
        "the producer-declaring unscoped nested Factory is an ArC "
            + "@Dependent bean — its injection fact emits (the "
            + "produced type Widget148 is a DIFFERENT type from the "
            + "injected Helper148, so the point resolves to ONE "
            + "candidate and the cell stays about the gate); facts: "
            + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.RestOuter148$Factory#widget"))
            .count(),
        "the fact names the nested Factory as the injecting owner; "
            + "facts: " + injections);
  }

  /**
   * K148b (#243 item 2 control): the producer-evidence arm admits
   * the DECLARING owner only — a nested sibling WITHOUT a producer
   * still declines even though its file declares a producer
   * elsewhere (the set is per-owner; the round-2 review's
   * outer-never-admitted discipline, applied to the sibling too),
   * and a STATIC producer never enters the set (the instance-method
   * requirement — the finding's own wording).
   */
  @Test
  void k148bNonProducerSiblingDeclines() throws IOException {
    Path root = quarkusRoot("quarkus-k148b/src/main/java");
    write(root, "demo/Helper148b.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper148b { }
        """);
    write(root, "demo/RestOuter148b.java", """
        package demo;
        import jakarta.enterprise.inject.Produces;
        import jakarta.inject.Inject;
        import jakarta.ws.rs.Path;
        @Path("/outer148b")
        public class RestOuter148b {
          public static class Maker {
            @Produces Helper148b make() { return null; }
          }
          public static class Nop {
            @Inject Helper148b widget;
          }
          public static class StaticMaker {
            @Produces static Helper148b makeStatic() { return null; }
            @Inject Helper148b staticWidget;
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("demo.RestOuter148b$Nop#"))
            .count(),
        "the non-producer sibling Nop declines — producer evidence "
            + "never crosses owners; facts: " + injections);
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("demo.RestOuter148b$StaticMaker#"))
            .count(),
        "a STATIC producer never enters the evidence set "
            + "(instance-method requirement) — StaticMaker's members "
            + "decline; facts: " + injections);
  }

  /**
   * K149 (#243 item 1, C7vu-, RED): an {@code @ApplicationScoped}
   * abstract Base's {@code @Inject} FIELD members are real through a
   * single-level concrete BEAN subclass — ArC 3.40.1
   * {@code Injection.forClassBean} recurses the superclass chain
   * ({@code getClassByName(beanArchiveIndex, superName)}) and
   * harvests the ancestor's {@code @Inject} fields per declaration
   * with NO visibility check (PRIVATE fields included — the
   * first-hand receipt in PLAN-243 §1 item 1), so both the private
   * and the package-private base fields inject through the child
   * bean. Today the member gate declines every base member (the
   * abstract base is not a candidate kind). The GREEN shape: an
   * inherited-INJECTION witness channel mirroring the observer
   * witness (base carries a bean-defining annotation; a single-level
   * bean-evidence child witnesses; facts keep the BASE as owner).
   */
  @Test
  void k149InheritedInjectionFieldsWitnessed() throws IOException {
    Path root = quarkusRoot("quarkus-k149/src/main/java");
    write(root, "demo/Helper149.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper149 { }
        """);
    write(root, "demo/Base149.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class Base149 {
          @Inject private Helper149 privateField;
          @Inject Helper149 packageField;
          Object doc = "snippet: @Inject Helper149 fake;";
          Object docTbl = \"\"\"
              snippet: @Inject Helper149 fake2;
              \"\"\";
          void work(Helper149 helper) {
            @Inject Helper149 local149;
          }
        }
        """);
    write(root, "demo/Child149.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child149 extends Base149 { }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(2, injections.size(),
        "both inherited base fields are real injections through the "
            + "child bean (ArC forClassBean walks superName and "
            + "harvests fields with NO visibility check — the private "
            + "receipt); facts: " + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.Base149#privateField"))
            .count(),
        "the private base field's fact keeps the BASE as owner; "
            + "facts: " + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.Base149#packageField"))
            .count(),
        "the package-private base field's fact keeps the BASE as "
            + "owner; facts: " + injections);
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("demo.Base149#fake"))
            .count(),
        "a POINT minted INSIDE a string literal or a TEXT BLOCK — "
            + "the INJECT_FIELD regex runs over comments-only-masked "
            + "structuralSource, so a literal-spelled "
            + "'@Inject Helper149 fake;' PHANTOM matches — never "
            + "witnesses through the third arm (review round-2 "
            + "finding 1: the real-member anchors survive the F1 "
            + "mask, a literal or text-block interior does not; the "
            + "text-block arm rides LiteralMasker.consumeTextBlock, "
            + "a DIFFERENT method from the string path — pinned "
            + "since round-3 finding 2); facts: " + injections);
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("demo.Base149#local149"))
            .count(),
        "a POINT minted from a LOCAL VARIABLE declaration inside a "
            + "method body — legal Java that matches INJECT_FIELD, "
            + "passes the anchor probe (real code), and has no "
            + "static modifier — never witnesses through the third "
            + "arm (review round-3 finding 1: the witness admits "
            + "TYPE MEMBERS only, isTypeMemberScope); facts: "
            + injections);
  }

  /**
   * K154 (#243 review round-4 finding 1): the METHOD-KIND phantom
   * via the containing-empty owner fallback — an UNCLOSED sibling
   * type in the base's file is dropped by
   * {@code extractTypeDeclarations} (no matching close), but
   * {@code methods()} still mints its {@code @Inject} method, and
   * the containing-empty fallback renders the owner as
   * {@code file.typeName()} — the ELIGIBLE BASE's name. The scope
   * gate must cover METHOD points too (the round-3 exemption was
   * under-broad: methods() cannot mint a LOCAL, but it can mint an
   * unextracted-sibling or anonymous-body method). The fixture is
   * DELIBERATELY malformed (the unclosed type swallows the rest of
   * the file — the branch is last) — the bounded model must hold
   * for non-compiling inputs (the compiling-archive contract:
   * POSSIBLE facts, decline-safe).
   */
  @Test
  void k154UnclosedSiblingMethodPhantomDeclines() throws IOException {
    Path root = quarkusRoot("quarkus-k154/src/main/java");
    write(root, "demo/Helper154.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper154 { }
        """);
    write(root, "demo/Base154.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class Base154 {
          @Inject Helper154 widget;
        }
        class Second154 {
          @Inject public void init(Helper154 other) { }
        """);
    write(root, "demo/Child154.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child154 extends Base154 { }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, injections.size(),
        "the real base field still witnesses through the bean child "
            + "(the bounded model holds for the malformed file); "
            + "facts: " + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.Base154#widget"))
            .count(),
        "the real field's fact names the base; facts: " + injections);
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("demo.Base154#init"))
            .count(),
        "the METHOD minted from the UNCLOSED sibling type — its "
            + "owner rendered as the file-primary base name by the "
            + "containing-empty fallback — never witnesses through "
            + "the third arm (the scope gate covers method points "
            + "too); facts: " + injections);
  }

  /**
   * K155 (#243 CodeRabbit round 1, CR-7 — a REGRESSION): the STRICT
   * retry passes EVERY method of the file into the bijection's
   * textual-declaration list — the bijection filters by name and
   * arity but NOT owner, so a one-file base+child where the child
   * carries the observer override AND an extra textual overload
   * compares 3 textual siblings against 2 indexed members,
   * abstains, keeps the TEXT key, and RETAINS the extra inherited
   * observer where pre-change text-to-text keys suppressed it. The
   * strict path's textual declarations must be filtered to the
   * owner before the bijection.
   */
  @Test
  void k155StrictRetryBijectionOwnerFilterSuppresses() throws IOException {
    Path root = quarkusRoot("quarkus-k155/src/main/java");
    // CodeRabbit round-4 4905615071 (fixture validity): the fixture
    // names the file Base155.java — a valid compilation unit for the
    // public abstract Base155 (the former Both155.java filename
    // mismatch polluted the cell with a javac filename error); both
    // owners still share the file, so the multi-type path holds for
    // the child AND the base arm alike by construction.
    write(root, "demo/Base155.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class Base155 {
          void onEvt(@Observes String event) { }
        }
        @ApplicationScoped
        class Child155 extends Base155 {
          void onEvt(@Observes String event) { }
          void onEvt(@Observes Integer event) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(2, entrypoints(facts, "demo.Child155#onEvt").size(),
        "the child's override and its overload both emit through "
            + "the direct arm; facts: " + facts.frameworkFacts());
    assertEquals(0, entrypoints(facts, "demo.Base155#onEvt").size(),
        "the STRICT retry's bijection sees the OWNER-scoped textual "
            + "siblings only — the child's override suppresses the "
            + "inherited observer (the multi-type file takes BOTH "
            + "owners through the strict path AND the retry must "
            + "not re-open the cross-owner sibling count); facts: "
            + facts.frameworkFacts());
  }

  /**
   * K156 (#243 CodeRabbit round 1, CR-1): the producer-evidence
   * walk's anonymous gate misses GENERIC-QUALIFIED allocations —
   * {@code new G<String>.I<Integer>() { @Produces ... }}: the parser
   * skips the type arguments, sees a following DOT (not '('), and
   * records no anonymous range. The anonymous producer then records
   * the enclosing {@code Factory} as its owner and the evidence arm
   * admits Factory's OWN injection members. NOTE: the reviewer's
   * literal spelling ({@code new G<String>.I<Integer>()}) is NOT
   * legal Java — inner-class qualification requires
   * {@code expr.new Inner(...)}. The LEGAL spelling
   * ({@code new G<String>().new I<Integer>()}) tests GREEN on this
   * tree (no phantom; verified by run). This cell therefore probes
   * the reviewer's LITERAL MALFORMED spelling through the K154
   * doctrine: the bounded model must decline the phantom producer
   * for non-compiling inputs too.
   */
  @Test
  void k156GenericQualifiedAnonymousProducerNoEvidence() throws IOException {
    Path root = quarkusRoot("quarkus-k156/src/main/java");
    write(root, "demo/Helper156.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper156 { }
        """);
    write(root, "demo/Outer156.java", """
        package demo;
        import jakarta.enterprise.inject.Produces;
        import jakarta.inject.Inject;
        public class Outer156 {
          static class Helper {}
          public static class Factory {
            @Inject Helper156 widget;
            Object seed = new G<String>.I<Integer>() {
              @Produces Helper156 make() { return null; }
            };
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("Outer156$Factory"))
            .count(),
        "a GENERIC-QUALIFIED anonymous allocation's producer never "
            + "records the enclosing Factory as evidence owner (the "
            + "type-member scope check at the producer walk); "
            + "facts: " + injections);
  }

  /**
   * K157 (#243 CodeRabbit round 1, CR-2): a nested annotation VALUE
   * must not count as a producer declaration —
   * {@code @Wrap(@Produces) Widget make()}: isProducer's occurrence
   * scan does not mask annotation arguments, so the nested VALUE
   * matches and the owner enters the evidence set. The F1 mask
   * runs before the evidence check (the candidate-arm overmatch
   * half is the #246 pre-existing seam; the EVIDENCE-arm admission
   * is this PR's).
   */
  @Test
  void k157NestedProducesValueNoEvidence() throws IOException {
    Path root = quarkusRoot("quarkus-k157/src/main/java");
    write(root, "demo/Helper157.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper157 { }
        """);
    write(root, "demo/Outer157.java", """
        package demo;
        import jakarta.enterprise.inject.Produces;
        import jakarta.inject.Inject;
        import jakarta.ws.rs.Path;
        @Path("/outer157")
        public class Outer157 {
          @interface Wrap { Produces value(); }
          public static class Factory {
            @Inject Helper157 widget;
            @Wrap(@Produces) void setup() { }
          }
        }
        """);
    write(root, "demo/Outer157b.java", """
        package demo;
        import jakarta.enterprise.inject.Produces;
        import jakarta.inject.Inject;
        import jakarta.ws.rs.Path;
        @Path("/outer157b")
        public class Outer157b {
          public static class Factory {
            @Inject Helper157 widget;
            @Produces Widget157 make() { return null; }
          }
        }
        """);
    write(root, "demo/Widget157.java", """
        package demo;
        public class Widget157 { }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("Outer157$Factory"))
            .count(),
        "an @Wrap(@Produces) VALUE (the VALID annotation-value "
            + "spelling, arguments masked for the evidence check) "
            + "never admits the Factory's members; facts: "
            + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("Outer157b$Factory#widget"))
            .count(),
        "the CONTROL: a DIRECT @Produces on the same member shape "
            + "admits the Factory's members (the scanner recognizes "
            + "the producer when it is direct); facts: "
            + injections);
  }

  /**
   * K158 (#243 CodeRabbit round 1, CR-3): the producer-evidence arm
   * must not admit a {@code static} {@code @Inject} member of the
   * evidence owner — the field scanner records statics (the #246
   * seam) and the new branch bypassed the witness's defenses. The
   * SAME point defenses (static/final window, literal anchor,
   * member scope) apply to the producer branch; the instance
   * member keeps admitting (both halves pinned).
   */
  @Test
  void k158ProducerArmDefendsStaticMembers() throws IOException {
    Path root = quarkusRoot("quarkus-k158/src/main/java");
    write(root, "demo/Helper158.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper158 { }
        """);
    write(root, "demo/Outer158.java", """
        package demo;
        import jakarta.enterprise.inject.Produces;
        import jakarta.inject.Inject;
        import jakarta.ws.rs.Path;
        @Path("/outer158")
        public class Outer158 {
          public static class Factory {
            @Produces Widget158 make() { return null; }
            @Inject Helper158 instanceWidget;
            @Inject static Helper158 staticWidget;
          }
        }
        """);
    write(root, "demo/Widget158.java", """
        package demo;
        public class Widget158 { }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("Outer158$Factory#instanceWidget"))
            .count(),
        "the producer-evidence arm still admits the owner's INSTANCE "
            + "member; facts: " + injections);
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("Outer158$Factory#staticWidget"))
            .count(),
        "a STATIC @Inject member never admits through the "
            + "producer-evidence branch (the branch carries the "
            + "same static/final defense as the witness); facts: "
            + injections);
  }

  /**
   * K159 (#243 CodeRabbit round 1, CR-6): the witness LOOKUP must
   * not admit a literal-twin by member NAME — a base with a real
   * {@code @Inject Helper helper;} AND a string literal spelling
   * the SAME member name: the builder correctly declines the
   * literal point (the anchor probe) but the lookup matches by
   * (owner, name), so the twin mints with the literal's source
   * offset. The defenses re-run at the lookup (K149 used different
   * names, so its pin missed the collision — the reviewer's
   * same-name shape).
   */
  @Test
  void k159LiteralTwinNameCollisionDeclines() throws IOException {
    Path root = quarkusRoot("quarkus-k159/src/main/java");
    write(root, "demo/Helper159.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper159 { }
        """);
    write(root, "demo/Base159.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class Base159 {
          @Inject Helper159 helper;
          String doc = "snippet: @Inject Helper159 helper;";
        }
        """);
    write(root, "demo/Child159.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child159 extends Base159 { }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, injections.size(),
        "exactly the REAL field's fact emits — the literal-twin with "
            + "the same member name declines at the witness lookup "
            + "(the defenses re-run there); facts: " + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.Base159#helper"))
            .count(),
        "the real field's fact is present once (not twice — the "
            + "twin carries a different source offset); facts: "
            + injections);
    // CodeRabbit re-review round 2 (4904313862): the twin and the
    // real field share caller AND type — the surviving fact must be
    // pinned to the REAL declaration's evidence line (the real
    // field's line, not the literal's).
    assertEquals(6, injections.get(0).evidence().stream()
            .filter(item -> item.kind().equals("injection_point"))
            .mapToInt(item -> item.line())
            .sum(),
        "the surviving fact's injection_point evidence carries the "
            + "REAL field's source line (Base159.java line 6), not "
            + "the literal twin's (line 7); facts: " + injections);
  }

  /**
   * K160 (#243 CodeRabbit round 1, CR-4): a PRIVATE base
   * initializer is never suppressed — ArC's MethodOverrideKey
   * includes visibility and private methods are never overridden
   * (the getAllInjectionPoints receipt: bottom-up seenMethods, but
   * isOverriden returns false for private). The plain name+params
   * key suppressed a private base initializer against the child's
   * private namesake; the key domain now carries the VISIBILITY
   * token and a private base initializer stays witnessed.
   */
  @Test
  void k160PrivateInitializerNeverSuppressed() throws IOException {
    Path root = quarkusRoot("quarkus-k160/src/main/java");
    write(root, "demo/Helper160.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper160 { }
        """);
    write(root, "demo/Base160.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class Base160 {
          @Inject private void init(Helper160 helper) { }
        }
        """);
    write(root, "demo/Child160.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child160 extends Base160 {
          private void init(Helper160 helper) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.Base160#init"))
            .count(),
        "the PRIVATE base initializer is retained (a private child "
            + "namesake never overrides it — ArC isOverriden returns "
            + "false for private); facts: " + injections);
  }

  /**
   * K161 (#243 CodeRabbit round 1, CR-5): the initializer key
   * domain compares parameter IDENTITIES, not source spellings —
   * (a) a RESPELLING override (`java.lang.String` vs `String`)
   * suppresses the base initializer exactly as ArC's erased
   * MethodOverrideKey does; (b) a same-SIMPLE-name DIFFERENT-type
   * overload (`demo.Helper161` vs `other.Helper161`) does NOT
   * suppress (the text keys collided and wrongly kept both before
   * the identity domain; the canonical correlation resolves both
   * cases).
   */
  @Test
  void k161InitializerParameterIdentity() throws IOException {
    Path root = quarkusRoot("quarkus-k161/src/main/java");
    write(root, "demo/Helper161.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper161 { }
        """);
    write(root, "other/Helper161.java", """
        package other;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper161 { }
        """);
    write(root, "demo/Base161.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class Base161 {
          @Inject void respelled(java.lang.String value) { }
          @Inject void init(demo.Helper161 helper) { }
        }
        """);
    write(root, "demo/Child161.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child161 extends Base161 {
          void respelled(String value) { }
          void init(other.Helper161 helper) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("demo.Base161#respelled"))
            .count(),
        "the RESPELLING override suppresses the base initializer "
            + "(java.lang.String and String are ONE type — identity, "
            + "not spelling); facts: " + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.Base161#init"))
            .count(),
        "the same-SIMPLE-name DIFFERENT-type overload does NOT "
            + "suppress the base initializer (demo.Helper161 != "
            + "other.Helper161 — the identity domain keeps the "
            + "genuine overload); facts: " + injections);
  }

  /**
   * K162 (#243 CodeRabbit round-1 follow-up on K161): SAME-NAME,
   * SAME-ARITY overloads in ONE owner — the point-side locator
   * ({@code ownerMethodOrNull}) must find the injection point's OWN
   * textual declaration by OFFSET, not the first same-name+arity
   * method. With two same-name one-argument initializers in a base,
   * a name+arity-first locator canonicalizes BOTH points against
   * the FIRST overload's identity (the Beta point borrowed Alpha's
   * canonical domain), and the overridden initializer's lookup then
   * matches the surviving key and FABRICATES a suppressed fact.
   */
  @Test
  void k162SameArityOverloadsLocateByOffset() throws IOException {
    Path root = quarkusRoot("quarkus-k162/src/main/java");
    write(root, "demo/Alpha162.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Alpha162 { }
        """);
    write(root, "demo/Beta162.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Beta162 { }
        """);
    write(root, "demo/Base162.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class Base162 {
          @Inject void work(Alpha162 a) { }
          @Inject void work(Beta162 b) { }
        }
        """);
    write(root, "demo/Child162.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child162 extends Base162 {
          void work(Beta162 b) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.Base162#work(Alpha162"))
            .count(),
        "the UNOVERRIDDEN same-name overload keeps its witness (its "
            + "OWN canonical identity — the offset-located "
            + "correlation, not the sibling overload's); facts: "
            + injections);
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("demo.Base162#work(Beta162"))
            .count(),
        "the OVERRIDDEN overload's point declines at the lookup (no "
            + "cross-overload identity borrowing — the point's OWN "
            + "textual declaration is located by OFFSET); facts: "
            + injections);
  }

  /**
   * K163 (#243 CodeRabbit round-1 follow-up on K161; renamed for the
   * final shape — the same-package DIFFERENT-IMPORT text fallback):
   * when BOTH sides' correlations abstain (multi_type_file on both
   * files) and the parameter spellings collide (the base's bare
   * {@code Helper163} binds {@code demo.Helper163} while the child's
   * single-type import {@code other2.Helper163} obscures the name,
   * JLS 6.4.1), the text domain cannot prove identity: the claim
   * DECLINES — the base initializer stays witnessed at POSSIBLE (an
   * extra fact, never a lost fact).
   */
  @Test
  void k163EqualSpellingDifferentImportTextAbstentionKeeps() throws IOException {
    Path root = quarkusRoot("quarkus-k163/src/main/java");
    write(root, "other2/Helper163.java", """
        package other2;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper163 { }
        """);
    write(root, "demo/Helper163.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper163 { }
        """);
    write(root, "demo/Base163.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class Base163 {
          @Inject public void init(Helper163 h) { }
        }
        class Note163 { }
        """);
    write(root, "demo/Child163.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        import other2.Helper163;
        @ApplicationScoped
        public class Child163 extends Base163 {
          @Inject public void init(Helper163 h) { }
        }
        class Side163 { }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.Base163#init"))
            .count(),
        "the equal-SPELLING different-IMPORT text fallback never "
            + "proves identity — the base initializer is RETAINED "
            + "(an extra fact at POSSIBLE; the base's bare "
            + "Helper163 binds to the same-package demo.Helper163 "
            + "while the child's single-type import other2.Helper163 "
            + "obscures the name — JLS 6.4.1 — so one spelling "
            + "covers two types and the un-proved text identity "
            + "declines the claim: the decline-safe direction); "
            + "facts: " + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.Child163#init"))
            .count(),
        "the child's own initializer emits through the direct arm; "
            + "facts: " + injections);
  }

  /**
   * K164 (#243 adversarial CR-delta review, finding 2 — the ArC
   * package-scoping regression): a PACKAGE-PRIVATE base initializer
   * claims only by SAME-PACKAGE children (the MethodOverrideKey
   * receipt: "package-private package-scoped", PLAN-243 §1 item
   * 1). The canonical-only rework deleted the same-package conjunct
   * from the package branch — a cross-package public override with
   * a canonical-identical signature then suppressed the base
   * initializer (a REAL lost fact). The faithful rule:
   * identity-proved both AND (baseToken ≠ package OR
   * same-package).
   */
  @Test
  void k164PackagePrivateClaimStaysPackageScoped() throws IOException {
    Path root = quarkusRoot("quarkus-k164/src/main/java");
    write(root, "help/Helper164.java", """
        package help;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper164 { }
        """);
    write(root, "packa/Base164.java", """
        package packa;
        import help.Helper164;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class Base164 {
          @Inject void init(Helper164 h) { }
        }
        """);
    write(root, "packb/Child164.java", """
        package packb;
        import help.Helper164;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        import packa.Base164;
        @ApplicationScoped
        public class Child164 extends Base164 {
          @Inject public void init(Helper164 h) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("packa.Base164#init"))
            .count(),
        "the CROSS-PACKAGE public override does NOT claim the "
            + "package-private base initializer — ArC's "
            + "MethodOverrideKey scopes package-private claims to "
            + "same-package children (identity proved alone is not "
            + "sufficient); the base stays witnessed at POSSIBLE; "
            + "facts: " + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("packb.Child164#init"))
            .count(),
        "the child's own initializer emits through the direct arm; "
            + "facts: " + injections);
  }

  /**
   * K169 (#243 internal round-2 pin, §3): the EMPTY-TOKEN pair
   * claims ACROSS packages — a cross-package bean child's PROVEN
   * canonical-identical public override suppresses a PUBLIC base
   * initializer (public/protected share the empty visibility token
   * and are overridable from any package, the MethodOverrideKey
   * receipt). The base emits NOTHING; the child's own initializer
   * emits (the K164-pattern control — the child's-own-fact half).
   */
  @Test
  void k169CrossPackagePublicOverrideClaims() throws IOException {
    Path root = quarkusRoot("quarkus-k169/src/main/java");
    write(root, "help/Helper169.java", """
        package help;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper169 { }
        """);
    write(root, "packa/Base169.java", """
        package packa;
        import help.Helper169;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class Base169 {
          @Inject public void init(Helper169 helper) { }
        }
        """);
    write(root, "packb/Child169.java", """
        package packb;
        import help.Helper169;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        import packa.Base169;
        @ApplicationScoped
        public class Child169 extends Base169 {
          @Inject public void init(Helper169 helper) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("packa.Base169#init"))
            .count(),
        "the cross-package PROVEN canonical public override claims "
            + "the PUBLIC base initializer across packages (the "
            + "empty-token pair — public/protected methods are "
            + "overridable from any package); the base is "
            + "suppressed, no fact; facts: " + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("packb.Child169#init"))
            .count(),
        "the child's own initializer emits through the direct arm "
            + "(the K164-pattern control); facts: " + injections);
  }

  /**
   * K170 (#243 internal round-2 pin, §3): the same-package public
   * child claims the PACKAGE-PRIVATE base — WITH a proven canonical
   * identity the empty-token child satisfies the package branch
   * (K164's own complement: cross-package claims decline,
   * same-package claims fire). The base emits NOTHING; the child's
   * own initializer emits.
   */
  @Test
  void k170SamePackagePublicChildClaimsPackageBase() throws IOException {
    Path root = quarkusRoot("quarkus-k170/src/main/java");
    write(root, "demo/Helper170.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper170 { }
        """);
    write(root, "demo/Base170.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class Base170 {
          @Inject void init(Helper170 helper) { }
        }
        """);
    write(root, "demo/Child170.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public class Child170 extends Base170 {
          @Inject public void init(Helper170 helper) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("demo.Base170#init"))
            .count(),
        "the SAME-PACKAGE public child's PROVEN override claims the "
            + "package-private base initializer (the package branch "
            + "WITH proof — K164's complement); the base is "
            + "suppressed, no fact; facts: " + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.Child170#init"))
            .count(),
        "the child's own initializer emits through the direct arm; "
            + "facts: " + injections);
  }

  /**
   * K175 (#243 CodeRabbit round-3 §5.3, redesigned per the §6 merge
   * baseline: the anonymous owner marker is now NON-collidable —
   * the #246 item A closure — so the cell pins the witness arm's
   * DECLINE directly): a REAL default-package eligible base named
   * {@code unknown} stays admitted through the witness channel
   * (exactly ONE fact for its inherited field), while an
   * anonymous-body member sharing the SAME field name never mints a
   * second fact through the witness arm — the defenses (the
   * anonymous-position probe at the gate, the scope gate and the
   * anchor probe at the defended arms) hold the line. The
   * pre-merge 'unknown' collision channel is dead (the
   * non-collidable marker); this cell proves the DECLINE does not
   * depend on the collision's absence.
   */
  @Test
  void k175WitnessArmAnonymousParityHolds() throws IOException {
    Path root = quarkusRoot("quarkus-k175/src/main/java");
    write(root, "demo/Helper175.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper175 { }
        """);
    // NOTE (a fixture-hygiene receipt): the pair lives in package
    // demo — the DEFAULT-PACKAGE bare-name extends (Kid175 extends
    // unknown with no import possible) sits in the pre-existing
    // extends-resolution gap (the #246 seam: bare-no-import and
    // package-qualified extends never resolve; single-type import
    // and same-PACKAGE names do). Same-package demo keeps the
    // witness channel live for BOTH pairs.
    write(root, "demo/unknown.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class unknown {
          @Inject Helper175 ghost;
        }
        """);
    write(root, "demo/Turbo.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class Turbo {
          @Inject Helper175 turboGhost;
        }
        """);
    write(root, "demo/Kid175.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Kid175 extends unknown { }
        """);
    write(root, "demo/TurboKid.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class TurboKid extends Turbo { }
        """);
    write(root, "demo/Outer175.java", """
        package demo;
        import jakarta.inject.Inject;
        public class Outer175 {
          Object holder = new Runnable() {
            @Inject Helper175 ghost;
            @Override public void run() { }
          };
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("Turbo#turboGhost"))
            .count(),
        "the normally-named control base (abstract, bean-annotated, "
            + "package demo) witnesses through its bean child — "
            + "the CONTROL pair isolating the witness channel; facts: "
            + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("unknown#ghost"))
            .count(),
        "the REAL eligible base named unknown keeps its inherited "
            + "field admitted through the witness channel (the bean "
            + "child Kid175 witnesses it); facts: " + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("#ghost"))
            .count(),
        "the anonymous-body member sharing the field NAME never "
            + "mints a second #ghost fact — the witness arm's "
            + "defenses (anonymous-position probe, scope gate, "
            + "anchor probe) decline it even though a REAL "
            + "witnessed member of the same name exists (bot "
            + "4904627078: the pre-merge 'unknown' collision is "
            + "dead under the non-collidable marker; the decline "
            + "must not depend on the collision's absence); facts: "
            + injections);
  }

  /**
   * K176 (#243 CodeRabbit round-3 §5.2): the post-outer TOP-LEVEL
   * producer-nesting probe — a top-level Factory declared AFTER
   * another top-level type in the same multi-type file (no import
   * reliance: fully-qualified annotations). The position-resolved
   * owner (ownerTypeFor) is NOT the file's typeName, so the
   * member gate's top-level arm does not self-serve the Factory;
   * the PRODUCER-EVIDENCE arm admits it (ArC registers the
   * unscoped producer declarer as @Dependent — a TOP-LEVEL
   * shape-eligible producer owner is a real bean whose @Inject
   * members are real injections).
   */
  @Test
  void k176PostOuterTopLevelProducerNestingAdmits() throws IOException {
    Path root = quarkusRoot("quarkus-k176/src/main/java");
    write(root, "demo/Helper176.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper176 { }
        """);
    write(root, "demo/Widget176.java", """
        package demo;
        public class Widget176 { }
        """);
    write(root, "demo/Pair176.java", """
        package demo;
        class Outer176 { }
        class Factory176 {
          @jakarta.enterprise.inject.Produces
          Widget176 make() { return null; }
          @jakarta.inject.Inject Helper176 helper;
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.Factory176#helper"))
            .count(),
        "the post-outer TOP-LEVEL Factory (owner != the file's "
            + "typeName, no import reliance) admits through the "
            + "producer-evidence arm — an ArC @Dependent "
            + "producer-declaring bean whose @Inject member is a "
            + "real injection (bot 4904627079's probe, pinned "
            + "green); facts: " + injections);
  }

  /**
   * K178 (CR2 fix 1's #250-closure CONTROLS, born-green under the
   * mint): a nested {@code @Wrap178(@Inject)} VALUE no longer MINTS
   * a point at all (hasInjectionAnnotation masks annotation args,
   * the #250 E-add-1 receipt) — the wrapped member never reaches
   * the NEW arms on either path, and the defense's args-masked
   * window check would decline it even if the mint ever regressed.
   * The direct controls admit on both paths.
   */
  @Test
  void k178WrappedInjectValueControlsNeverMint() throws IOException {
    Path root = quarkusRoot("quarkus-k178/src/main/java");
    write(root, "demo/Helper178.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper178 { }
        """);
    write(root, "demo/Widget178.java", """
        package demo;
        public class Widget178 { }
        """);
    write(root, "demo/Wrap178.java", """
        package demo;
        import jakarta.inject.Inject;
        public @interface Wrap178 {
          Inject value();
        }
        """);
    write(root, "demo/Bean178.java", """
        package demo;
        import jakarta.enterprise.inject.Produces;
        import jakarta.inject.Inject;
        public class Bean178 {
          public static class Factory {
            @Produces Widget178 make() { return null; }
            @Wrap178(@Inject) Helper178 wrapped;
            @Inject Helper178 direct;
          }
        }
        """);
    write(root, "demo/Base178.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class Base178 {
          @Wrap178(@Inject) Helper178 wrappedField;
          @Inject Helper178 directField;
        }
        """);
    write(root, "demo/Child178.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child178 extends Base178 { }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("demo.Bean178$Factory#wrapped"))
            .count(),
        "the @Wrap178(@Inject) nested value never mints — the #250 "
            + "mint-level closure (born-green control; plan §1.1's "
            + "K165-as-renamed Wrap arms, rescoped by the §6(A) "
            + "amendment); facts: " + injections);
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("demo.Base178#wrappedField"))
            .count(),
        "the witness-path wrapped control never mints; facts: "
            + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.Bean178$Factory#direct"))
            .count(),
        "the direct producer-path control admits; facts: " + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.Base178#directField"))
            .count(),
        "the direct witness-path control admits; facts: " + injections);
  }

  /**
   * K181 (CR2's Fix1xFix2 PAIRWISE composed CONTROL, born-green):
   * the wrapped marker over a lambda-initializer field — neither
   * the mint (#250 closure) nor, on any regression, the '='-capped
   * args-masked window would admit it; the DIRECT lambda-
   * initializer field witnesses through the '=' cap (the witness
   * arm carries the pairwise pin; the producer arm composes the
   * same two defenses through the same helper — K180's producer
   * arms and K178's producer controls hold the individual legs).
   */
  @Test
  void k181ComposedWrappedLambdaControlsHold() throws IOException {
    Path root = quarkusRoot("quarkus-k181/src/main/java");
    write(root, "demo/Defaults181.java", """
        package demo;
        public class Defaults181 { }
        """);
    write(root, "demo/Helper181.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper181 { }
        """);
    write(root, "demo/Widget181.java", """
        package demo;
        public class Widget181 { }
        """);
    write(root, "demo/Wrap181.java", """
        package demo;
        import jakarta.inject.Inject;
        public @interface Wrap181 {
          Inject value();
        }
        """);
    write(root, "demo/Base181.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class Base181 {
          static Object build(java.util.function.Function<String, Object> fn) {
            return fn;
          }
          @Wrap181(@Inject) Helper181 wrapped = (Helper181) build((final String value) -> value);
          @Inject Helper181 direct = (Helper181) build((final String value) -> value);
        }
        """);
    write(root, "demo/Child181.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child181 extends Base181 { }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("demo.Base181#wrapped"))
            .count(),
        "the composed wrapped+lambda shape never admits (the mint "
            + "closure owns it; a mint regression would still meet "
            + "the args-masked window and the '=' cap); facts: "
            + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.Base181#direct"))
            .count(),
        "the direct lambda-initializer control witnesses through "
            + "the '=' cap (the composed fix1xfix2 pairwise cell, "
            + "§1 spec corrections); facts: " + injections);
  }

  /**
   * K182 (CR2 fix 3's pin, BORN-GREEN — delivered by GREEN_243_R4_
   * CRITICAL 848de039 via the #247 owner-scoped
   * cdiProducerAnnotation's memberTypeShadowsImportFor discipline;
   * this cell pins the producer-EVIDENCE walk's half, the distinct
   * seam from #247's candidate-walk cells k142/k143): a member
   * {@code @interface Produces} in the declaring type's enclosing
   * chain shadows the single-type import (JLS 6.4.1) — the nested
   * Factory's simple-@Produces method never enters
   * producerEvidenceOwners; the fully-qualified Qualified sibling
   * admits.
   */
  @Test
  void k182ProducerMemberShadowLeavesEvidenceSet() throws IOException {
    Path root = quarkusRoot("quarkus-k182/src/main/java");
    write(root, "demo/Helper182.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper182 { }
        """);
    write(root, "demo/Widget182.java", """
        package demo;
        public class Widget182 { }
        """);
    write(root, "demo/Outer182.java", """
        package demo;
        import jakarta.enterprise.inject.Produces;
        import jakarta.inject.Inject;
        public class Outer182 {
          public @interface Produces { }
          public static class Factory {
            @Produces Widget182 make() { return null; }
            @Inject Helper182 helper;
          }
          public static class Qualified {
            @jakarta.enterprise.inject.Produces Widget182 make() { return null; }
            @Inject Helper182 helper;
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("demo.Outer182$Factory#helper"))
            .count(),
        "the member-scope @interface Produces shadows the import "
            + "(JLS 6.4.1) — the simple-@Produces method never "
            + "enters producerEvidenceOwners and the nested "
            + "Factory's @Inject member declines (bot 4904313839, "
            + "delivered by the owner-scoped overload; K133/K90 "
            + "class); facts: " + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.Outer182$Qualified#helper"))
            .count(),
        "the FULLY-QUALIFIED producer control admits — the shadow "
            + "never touches a canonical qualified spelling; facts: "
            + injections);
  }

  /**
   * K179 (#243 CodeRabbit round-3 §5.4 + PLAN-243-CR2 §1.1 as
   * amended — fix 1's RED vehicle): the canonical-identity gate on
   * the direct {@code @Inject} token. The WRAPP-brand-blind mint
   * regex ({@code @(?:[A-Za-z_][\w.]*\.)?Inject\b}) reads the
   * QUALIFIED spelling, so a point minted from a same-simple-named
   * FOREIGN annotation ({@code @other.Inject}) exists — but it is
   * not a jakarta {@code @Inject} declaration, and the NEW
   * admission arms (witness + producer evidence) must never admit
   * it: the args-masked declaration window carries no
   * canonical-identity-verified occurrence. Both arms decline the
   * foreign marker; the canonical controls admit on both.
   */
  @Test
  void k179ForeignInjectMarkerNeverAdmits() throws IOException {
    Path root = quarkusRoot("quarkus-k179/src/main/java");
    write(root, "other/Inject.java", """
        package other;
        public @interface Inject { }
        """);
    write(root, "demo/Helper179.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper179 { }
        """);
    write(root, "demo/Widget179.java", """
        package demo;
        public class Widget179 { }
        """);
    write(root, "demo/Bean179.java", """
        package demo;
        import jakarta.enterprise.inject.Produces;
        import jakarta.inject.Inject;
        public class Bean179 {
          public static class Factory {
            @Produces Widget179 make() { return null; }
            @other.Inject Helper179 foreign;
            @Inject Helper179 canonical;
          }
        }
        """);
    write(root, "demo/Base179.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class Base179 {
          @other.Inject Helper179 foreignField;
          @Inject Helper179 canonicalField;
        }
        """);
    write(root, "demo/Child179.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child179 extends Base179 { }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("demo.Bean179$Factory#foreign"))
            .count(),
        "PRODUCER ARM: the same-simple-named FOREIGN @other.Inject "
            + "never admits — the canonical-identity gate rejects the "
            + "non-jakarta spelling in the args-masked declaration "
            + "window (bot 4904627074, the §5.4 extension folded into "
            + "fix 1); facts: " + injections);
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("demo.Base179#foreignField"))
            .count(),
        "WITNESS ARM: the foreign marker never witnesses through the "
            + "bean child; facts: " + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.Bean179$Factory#canonical"))
            .count(),
        "the canonical control on the producer arm admits; facts: "
            + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.Base179#canonicalField"))
            .count(),
        "the canonical control on the witness arm admits; facts: "
            + injections);
  }

  /**
   * K180 (#243 CodeRabbit round-2 4904313851 + round-4 4905615058,
   * fix 2's RED vehicle as amended): the field declaration window
   * caps at the first unmasked '='. The LIVE red vector is the
   * LAMBDA-FINAL initializer ({@code final} is the only modifier
   * keyword legal in an expression initializer — 'final' inside a
   * lambda parameter list trips the modifier probe today and the
   * real injection DROPS for both paths, the lost-fact direction).
   * The {@code Defaults.$static} shape (the original 4904313851
   * finding, real on the pre-#247 tree) is a BORN-GREEN control
   * under the #247 javaIdentifierPart boundary (the 'T$static'
   * receipt) and stays pinned so the boundary can never regress.
   */
  @Test
  void k180FieldInitializerWindowCapsAtEquals() throws IOException {
    Path root = quarkusRoot("quarkus-k180/src/main/java");
    write(root, "demo/Defaults180.java", """
        package demo;
        public class Defaults180 {
          public static final Object $static = new Object();
        }
        """);
    write(root, "demo/Helper180.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper180 { }
        """);
    write(root, "demo/Widget180.java", """
        package demo;
        public class Widget180 { }
        """);
    write(root, "demo/Base180.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class Base180 {
          static Object build(java.util.function.Function<String, Object> fn) {
            return fn;
          }
          @Inject Helper180 lambda = (Helper180) build((final String value) -> value);
          @Inject Helper180 dollar = (Helper180) Defaults180.$static;
          @Inject static Helper180 staticField;
        }
        """);
    write(root, "demo/Child180.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child180 extends Base180 { }
        """);
    write(root, "demo/Bean180.java", """
        package demo;
        import jakarta.enterprise.inject.Produces;
        import jakarta.inject.Inject;
        public class Bean180 {
          public static class Factory180 {
            @Produces Widget180 make() { return null; }
            static Object build(java.util.function.Function<String, Object> fn) {
              return fn;
            }
            @Inject Helper180 lambda = (Helper180) build((final String value) -> value);
            @Inject Helper180 dollar = (Helper180) Defaults180.$static;
            @Inject static Helper180 staticField;
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.Base180#lambda"))
            .count(),
        "WITNESS PATH: a lambda's 'final' in the INITIALIZER no longer "
            + "feeds the modifier probe — the window caps at the first "
            + "unmasked '=' and the real field witnesses through the "
            + "bean child (bot 4905615058; today the probe reads through "
            + "the initializer and DROPS the fact — the live RED); "
            + "facts: " + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.Bean180$Factory180#lambda"))
            .count(),
        "PRODUCER PATH: the same '=' cap admits the producer-arm "
            + "sibling (the defense runs on this arm with the same "
            + "window); facts: " + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.Base180#dollar"))
            .count(),
        "the $static control stays green under the #247 "
            + "javaIdentifierPart boundary (4904313851's shape, "
            + "born-green on this tree — pinned so the boundary never "
            + "regresses); facts: " + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.Bean180$Factory180#dollar"))
            .count(),
        "the producer-path $static control; facts: " + injections);
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("demo.Base180#staticField"))
            .count(),
        "the REAL static modifier still declines on the witness path; "
            + "facts: " + injections);
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("demo.Bean180$Factory180#staticField"))
            .count(),
        "the REAL static modifier still declines on the producer path; "
            + "facts: " + injections);
  }

  /**
   * K168 (#243 CodeRabbit round-2 4904313855, fix 4): the
   * producer-evidence owner set joins the witness channel's
   * CHILD-EVIDENCE kinds — an unscoped producer-declaring child is
   * an ArC {@code @Dependent} bean (the findBeans receipt) whose
   * forClassBean walk harvests the base's {@code @Inject} members.
   * The NESTED shape pins the keying parity: the witness loop's
   * {@code typeName} and the evidence set's {@code ownerTypeFor}
   * must agree or the arm silently no-ops (decline-direction).
   */
  @Test
  void k168ProducerChildWitnessesBaseInjections() throws IOException {
    Path root = quarkusRoot("quarkus-k168/src/main/java");
    write(root, "demo/Helper168.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper168 { }
        """);
    write(root, "demo/Widget168.java", """
        package demo;
        public class Widget168 { }
        """);
    write(root, "demo/Base168.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class Base168 {
          @Inject Helper168 helper;
        }
        """);
    write(root, "demo/Base168b.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class Base168b {
          @Inject Helper168 controlArm;
        }
        """);
    // 4906532079 (round-6): the control child gets its OWN base —
    // sharing Base168#helper merged the witness contributions, so
    // the "exactly one fact" control could not fail on a
    // Control-admitting regression (union-merge + certain-dominance);
    // per-base independence is now load-bearing.
    write(root, "demo/Host168.java", """
        package demo;
        import jakarta.enterprise.inject.Produces;
        public class Host168 {
          public static class Kid extends Base168 {
            @Produces Widget168 make() { return null; }
          }
          public static class Control extends Base168b { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.Base168#helper"))
            .count(),
        "the producer-backed NESTED child (an unscoped @Produces "
            + "declarer — ArC registers it @Dependent) witnesses the "
            + "base's @Inject field and the INHERITED fact emits with "
            + "the BASE as owner (bot 4904313855); the nested shape "
            + "pins the typeName/ownerTypeFor keying parity; facts: "
            + injections);
    assertEquals(1, injections.size(),
        "exactly ONE fact: the CONTROL base Base168b gets NOTHING (its "
            + "child is non-promoted, non-candidate-declared, "
            + "non-producer — a Control-admitting regression reds "
            + "the separate-base pin, 4906532079) and the producer "
            + "method contributes no injection fact; facts: "
            + injections);
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("demo.Base168b#controlArm"))
            .count(),
        "the control base's arm never witnesses; facts: " + injections);
  }

  /**
   * K171 (#243 internal round-2 pin, §3): the proof × package-branch
   * composition — a K163-shaped cell (equal SPELLING, different
   * IMPORT, JLS 6.4.1) with PACKAGE-PRIVATE initializers. The
   * same-package parity NEVER fires without a PROVEN identity (a
   * shared package proves nothing for TEXT identities — one
   * spelling covers two types), so the base initializer is
   * RETAINED — and per the §2 per-key classification the
   * un-proven-abstention retention rides ABSTENTION-CAPPED at
   * POSSIBLE, never the ladder's DEFINITE. K170 (green batch) is
   * the WITH-proof complement that claims same-package.
   */
  @Test
  void k171UnprovedIdentityIgnoresPackageParity() throws IOException {
    Path root = quarkusRoot("quarkus-k171/src/main/java");
    write(root, "other2/Helper171.java", """
        package other2;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper171 { }
        """);
    write(root, "demo/Helper171.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper171 { }
        """);
    write(root, "demo/Base171.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class Base171 {
          @Inject void init(Helper171 helper) { }
        }
        class Note171 { }
        """);
    write(root, "demo/Child171.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        import other2.Helper171;
        @ApplicationScoped
        public class Child171 extends Base171 {
          @Inject public void init(Helper171 helper) { }
        }
        class Side171 { }
        """);

    SemanticCallFacts facts = analyzeVerified(root, new AnalysisContext.BindingCandidateMetadata(
        "demo.Helper171", "demo.Helper171", List.of("demo.Helper171"), List.of(),
        "class", Boolean.TRUE, false, false));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    List<SemanticCallFacts.Fact> baseInit = injections.stream()
        .filter(item -> item.caller().contains("demo.Base171#init"))
        .toList();
    assertEquals(1, baseInit.size(),
        "the un-proved TEXT identity declines the claim even "
            + "SAME-PACKAGE (JLS 6.4.1: the child's single-type import "
            + "obscures the same-package name — one spelling covers "
            + "two types), so the base initializer is RETAINED; the "
            + "package branch never fires on an unproved identity; "
            + "facts: " + injections);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, baseInit.get(0).certainty(),
        "the retention rides at ABSTENTION-capped POSSIBLE, never "
            + "the ladder's DEFINITE (bot 4904313834 — the per-key "
            + "classification; PROOF drives the package branch, "
            + "K170's complement claims WITH proof); facts: "
            + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.Child171#init"))
            .count(),
        "the child's own initializer emits through the direct arm; "
            + "facts: " + injections);
  }

  /**
   * K172 (#243 round-2 §2 pin): the SHORTCUT CATCHER — a CANONICAL
   * base key retained against a child's TEXT same-arity same-name
   * sibling (the multi_type_file child abstains; the claim cannot
   * prove identity). The tempting shortcut — reading 'proved' off
   * the POINT's own key — would ride this retention un-capped to
   * DEFINITE: the exact false-DEFINITE the round-2 reviewer proved.
   * The per-key classification reads the CLAIM STATE (the un-proven
   * sibling caps at ABSTENTION), so the fact emits at POSSIBLE.
   */
  @Test
  void k172CanonicalBaseTextChildSiblingCapsAtPossible() throws IOException {
    Path root = quarkusRoot("quarkus-k172/src/main/java");
    write(root, "demo/Helper172.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper172 { }
        """);
    write(root, "demo/Base172.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class Base172 {
          @Inject void init(Helper172 helper) { }
        }
        """);
    write(root, "demo/Child172.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public class Child172 extends Base172 {
          @Inject public void init(String value) { }
        }
        class Side172 { }
        """);

    SemanticCallFacts facts = analyzeVerified(root, new AnalysisContext.BindingCandidateMetadata(
        "demo.Helper172", "demo.Helper172", List.of("demo.Helper172"), List.of(),
        "class", Boolean.TRUE, false, false));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    List<SemanticCallFacts.Fact> baseInit = injections.stream()
        .filter(item -> item.caller().contains("demo.Base172#init"))
        .toList();
    assertEquals(1, baseInit.size(),
        "the base's CANONICAL key never equals the child's TEXT "
            + "sibling key — the claim declines and the base "
            + "initializer is RETAINED; facts: " + injections);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, baseInit.get(0).certainty(),
        "the single-sibling CANONICAL-BASE/TEXT-CHILD retention "
            + "reads ABSTENTION — the same-arity text sibling can "
            + "never be provably unequal, so the retention caps at "
            + "POSSIBLE (reading 'proved' off the point's own key "
            + "would ship the exact false DEFINITE here — the "
            + "round-2 reviewer's shortcut-catcher); facts: "
            + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.Child172#init"))
            .count(),
        "the child's own initializer emits through the direct arm; "
            + "facts: " + injections);
  }

  /**
   * K173 (#243 round-2 §2 pin): the MIXED-SIBLING cell — the
   * single-sibling catcher alone does not pin the aggregation rule.
   * A canonical PACKAGE-PRIVATE base (K164-scoped to same-package
   * claimants) + a cross-package bean child declaring (a) a PROVEN
   * canonical public override — the rules-decline leg, retention
   * CERTAIN alone — and (b) an uncorrelated comment-corrupted
   * TEXT same-arity sibling. Within one child, ABSTENTION
   * DOMINATES rules-declines: the retention caps at POSSIBLE.
   */
  @Test
  void k173MixedSiblingsAbstentionDominatesRulesDeclines() throws IOException {
    Path root = quarkusRoot("quarkus-k173/src/main/java");
    write(root, "help/Helper173.java", """
        package help;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper173 { }
        """);
    write(root, "packa/Base173.java", """
        package packa;
        import help.Helper173;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class Base173 {
          @Inject void init(Helper173 helper) { }
        }
        """);
    write(root, "packb/Child173.java", """
        package packb;
        import help.Helper173;
        import jakarta.enterprise.context.ApplicationScoped;
        import packa.Base173;
        @ApplicationScoped
        public class Child173 extends Base173 {
          public void init(Helper173 helper) { }
          public void init(String /* note */ value) { }
        }
        """);

    SemanticCallFacts facts = analyzeVerified(root, new AnalysisContext.BindingCandidateMetadata(
        "help.Helper173", "help.Helper173", List.of("help.Helper173"), List.of(),
        "class", Boolean.TRUE, false, false));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    List<SemanticCallFacts.Fact> baseInit = injections.stream()
        .filter(item -> item.caller().contains("packa.Base173#init"))
        .toList();
    assertEquals(1, baseInit.size(),
        "the cross-package PROVEN sibling rules-declines the claim "
            + "(the package-private base is K164-scoped to "
            + "same-package claimants) — and the retention STAYS: "
            + "facts: " + injections);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, baseInit.get(0).certainty(),
        "the comment-corrupted TEXT sibling (its correlation "
            + "abstains BEFORE the strict retry) makes the retention "
            + "UN-PROVEN — abstention DOMINATES rules-declines within "
            + "one child, capping at POSSIBLE; the rules-declined "
            + "sibling alone would read CERTAIN (§2's "
            + "sibling-aggregation rule); facts: " + injections);
  }

  /**
   * K174 (#243 round-2 §2 pin, the arity pre-commit; repaired in
   * round-7 §5.12(a) — 4907176361 CONFIRMED by run under the lane's
   * digest-pinned Temurin 17.0.21.1 at --release 17: the round-6
   * raw-base/parameterized-override pair ({@code init(Box174)} vs
   * {@code init(Box174<String, String>)}) is a javac NAME CLASH
   * ("same erasure, yet neither overrides the other" — a raw-typed
   * method can never be overridden by its parameterization, probed:
   * also illegal through a generic base method), so the fixture
   * NEVER compiled and the cell rode a build-failed index): the
   * COMPILABLE GENERIC OVERLOAD — the base keeps the RAW canonical
   * {@code init(Box174)} (the bean candidate contrast, a clean
   * candidate match for the row) while the multi-type-file child
   * declares the same-name GENERIC OVERLOAD
   * {@code init(java.util.Map<String, String>)} — a text section
   * that renders ONE parameter with TWO commas, a genuinely
   * different erasure ArC does not suppress. The child's
   * correlation abstains (multi-type file), so the adapter cannot
   * prove the overload is genuine: the un-provable identity keeps
   * the FACT decline-safe and the same-name same-metadata-arity
   * sibling caps the retention at POSSIBLE — the truthful
   * abstention. Arity comes from METADATA ONLY on both sides (both
   * ONE parameter — NEVER key-text comma counting: a
   * comma-counting implementation reads the child's generic text as
   * arity-two, declares the sibling arity-differing, skips the cap,
   * and ships the uncapped DEFINITE about an identity it cannot
   * prove).
   */
  @Test
  void k174GenericBaseRawOverrideMetadataArity() throws IOException {
    Path root = quarkusRoot("quarkus-k174/src/main/java");
    write(root, "demo/Box174.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Box174<T, U> { }
        """);
    write(root, "demo/Base174.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class Base174 {
          @Inject void init(Box174 box) { }
        }
        """);
    write(root, "demo/Child174.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child174 extends Base174 {
          public void init(java.util.Map<String, String> box) { }
        }
        class Side174 { }
        """);

    SemanticCallFacts facts = analyzeVerified(root, new AnalysisContext.BindingCandidateMetadata(
        "demo.Box174", "demo.Box174", List.of("demo.Box174"), List.of(),
        "class", Boolean.TRUE, false, false));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    List<SemanticCallFacts.Fact> baseInit = injections.stream()
        .filter(item -> item.caller().contains("demo.Base174#init"))
        .toList();
    assertEquals(1, baseInit.size(),
        "the base's CANONICAL raw init(Box174) key never equals the "
            + "multi-type child's generic-overload TEXT sibling key — the "
            + "claim declines and the base initializer is RETAINED (the "
            + "child's correlation abstains in the multi-type file, so "
            + "the un-provable identity keeps the FACT decline-safe); "
            + "facts: " + injections);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, baseInit.get(0).certainty(),
        "arity is METADATA-derived on both sides (one parameter "
            + "each) — the same-arity raw TEXT sibling (arized "
            + "identically by metadata, never by comma counting) caps "
            + "the retention at POSSIBLE; a comma-counting "
            + "implementation reads the generic text as two, declares "
            + "the sibling arity-differing, and ships the uncapped "
            + "DEFINITE; facts: " + injections);
  }

  /**
   * K183 (#243 CodeRabbit round-4 4905615063): same-FILE text-twin
   * suppression. Scoped abstract Base and its scoped Child in ONE
   * multi-type file; the base's observe escapes the strict retry
   * to CANONICAL while the comment-corrupted child override stays
   * TEXT — the pre-#243 text-text suppression breaks and the base
   * gains an EXTRA inherited observer. The guard: when the base
   * key is canonical and the SAME-COMPILATION-UNIT child declares
   * the base method's TEXT twin, the base key is suppressed
   * (identical parameter text in one CU binds identically, JLS
   * 6.4.1). NEVER cross-file (a same-spelled parameter can
   * resolve to a different type in another CU — the K163 hazard;
   * K153c keeps its extra fact).
   */
  @Test
  void k183SameFileTextTwinPreservesSuppression() throws IOException {
    Path root = quarkusRoot("quarkus-k183/src/main/java");
    write(root, "demo/Base183.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class Base183 {
          void onEvt(@Observes String event) { }
        }

        @ApplicationScoped
        class Child183 extends Base183 {
          void onEvt(@Observes /* note */ String event) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        QUARKUS_OBSERVER);
    assertEquals(1, entrypoints(facts, "demo.Child183#onEvt").size(),
        "the child's override emits through the direct arm; facts: "
            + facts.frameworkFacts());
    assertEquals(0, entrypoints(facts, "demo.Base183#onEvt").size(),
        "the SAME-FILE text twin preserves the suppression: the base "
            + "key canonicalizes through the strict retry, the "
            + "comment-corrupted child stays TEXT, and the child's "
            + "declared TEXT twin costs the base's key (bot "
            + "4905615063) — the pre-#243 text-text behavior "
            + "restored, in-CU only, never widened cross-file; "
            + "facts: " + facts.frameworkFacts());
  }

  /**
   * K184 (#243 implementation-review round-1, findings 1+2 — §2's
   * same-NAME sibling scope + the CERTAIN-side ride pin): a base
   * declaring canonical init(Helper184) AND other(String) against a
   * multi-type child whose ONLY same-name declaration is an
   * uncorrelated TEXT other(String). The plan's sibling-aggregation
   * rule scopes the abstention cap to ONE name: init's retention is
   * a base-canonical ABSENCE (leg 4, ArC's most certain case) and
   * rides the ladder to DEFINITE on the binding-row harness; other's
   * retention is capped by its own same-name text sibling at
   * POSSIBLE. The pre-fix tree leaked the cross-name sibling into
   * init's classification (the reviewer's verdict-flip — this cell
   * was RED on it: init read POSSIBLE).
   */
  @Test
  void k184SameNameSiblingScopeAndCertainRide() throws IOException {
    Path root = quarkusRoot("quarkus-k184/src/main/java");
    write(root, "demo/Helper184.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper184 { }
        """);
    write(root, "demo/Base184.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class Base184 {
          @Inject void init(Helper184 helper) { }
          @Inject void other(String value) { }
        }
        """);
    write(root, "demo/Child184.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child184 extends Base184 {
          public void other(String value) { }
        }
        class Side184 { }
        """);

    SemanticCallFacts facts = analyzeVerified(root, new AnalysisContext.BindingCandidateMetadata(
        "demo.Helper184", "demo.Helper184", List.of("demo.Helper184"), List.of(),
        "class", Boolean.TRUE, false, false));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    List<SemanticCallFacts.Fact> initFacts = injections.stream()
        .filter(item -> item.caller().contains("demo.Base184#init"))
        .toList();
    List<SemanticCallFacts.Fact> otherFacts = injections.stream()
        .filter(item -> item.caller().contains("demo.Base184#other"))
        .toList();
    assertEquals(1, initFacts.size(),
        "the cross-NAME text sibling never enters init's "
            + "classification — init is a base-canonical ABSENCE "
            + "(leg 4); facts: " + injections);
    assertEquals(SemanticCallFacts.Certainty.DEFINITE, initFacts.get(0).certainty(),
        "the ABSENCE retention rides the ladder CERTAIN to DEFINITE "
            + "(the §2 partition's leg-4 side — the over-cap "
            + "direction this cell pins; a cross-name abstention "
            + "leak reads it POSSIBLE, which is what the pre-fix "
            + "tree shipped); facts: " + injections);
    assertEquals(1, otherFacts.size(),
        "other's retention stays — its own same-name text sibling "
            + "declines the claim un-proven; facts: " + injections);
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED, otherFacts.get(0).certainty(),
        "the same-NAME cap direction itself is K172/K173's pin "
            + "(candidates that match); here String has no bounded "
            + "candidate so the no-match arm carries other at "
            + "UNRESOLVED — the cell's load-bearing assertions are "
            + "init's cross-name NON-cap and its leg-4 DEFINITE "
            + "ride; facts: " + injections);
  }

  /**
   * K185 (#243 implementation-review round-1, finding 2 — the leg-3
   * CERTAIN ride pin): a canonical PACKAGE-PRIVATE base initializer
   * retained by a cross-package child whose PROVEN canonical public
   * override RULES-DECLINES the claim (K164's package scoping) with
   * NO text sibling present — the retention is proven CERTAIN (the
   * proven non-claim leg) and rides the ladder to DEFINITE. Pins
   * the partition's leg-3 side: an over-classifying regression
   * (classify-everything-ABSTENTION) goes RED here while every
   * other green cell stays green.
   */
  @Test
  void k185RulesDeclineRetentionRidesCertain() throws IOException {
    Path root = quarkusRoot("quarkus-k185/src/main/java");
    write(root, "help/Helper185.java", """
        package help;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper185 { }
        """);
    write(root, "packa/Base185.java", """
        package packa;
        import help.Helper185;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class Base185 {
          @Inject void init(Helper185 helper) { }
        }
        """);
    write(root, "packb/Child185.java", """
        package packb;
        import help.Helper185;
        import jakarta.enterprise.context.ApplicationScoped;
        import packa.Base185;
        @ApplicationScoped
        public class Child185 extends Base185 {
          public void init(Helper185 helper) { }
        }
        """);

    SemanticCallFacts facts = analyzeVerified(root, new AnalysisContext.BindingCandidateMetadata(
        "help.Helper185", "help.Helper185", List.of("help.Helper185"), List.of(),
        "class", Boolean.TRUE, false, false));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    List<SemanticCallFacts.Fact> baseInit = injections.stream()
        .filter(item -> item.caller().contains("packa.Base185#init"))
        .toList();
    assertEquals(1, baseInit.size(),
        "the cross-package PROVEN override rules-declines (the "
            + "package-private base is K164-scoped) — the retention "
            + "STAYS; facts: " + injections);
    assertEquals(SemanticCallFacts.Certainty.DEFINITE, baseInit.get(0).certainty(),
        "the PROVEN rules-decline retention rides the ladder CERTAIN "
            + "to DEFINITE (§2's leg-3 side — no text sibling "
            + "present, no abstention anywhere in the "
            + "classification; the over-cap direction's second "
            + "pin); facts: " + injections);
  }

  /**
   * K186 (#243 CodeRabbit round-5 on thread 4904313834 — the
   * ladder-ordering interaction): the witness-arm POSSIBLE cap and
   * the #211 producer-signature UNRESOLVED cap can BOTH apply to one
   * witnessed base point (a producer-backed injection whose retention
   * is witnessed-by-abstention). The pre-fix certainty() returned
   * POSSIBLE at the witness cap BEFORE the producer-signature check —
   * silently skipping the stronger UNRESOLVED. The interaction cell:
   * one base point whose candidate is a PRODUCER whose
   * signature-row match rests on a textual descriptor the
   * correlation DECLINED (the D14-2 mechanism — a member-type-
   * shadowed String parameter in a multi-type file), witnessed
   * through a bean child with a same-name same-arity TEXT sibling
   * (the K172 classification). Expected: UNRESOLVED preserves
   * (the UNRESOLVED-grade cap dominates the POSSIBLE-grade cap).
   */
  @Test
  void k186WitnessCapAndProducerSignatureInteraction() throws IOException {
    Path project = quarkusRoot("quarkus-k186");
    Path sourceRoot = project.resolve("src/main/java");
    Path classes = Files.createDirectories(project.resolve("classes"));
    Path external = Files.createDirectories(project.resolve("external-src"));
    write(external, "demo/StringBase.java",
        "package demo; public class StringBase { public class String { } }\n");
    org.junit.jupiter.api.Assertions.assertEquals(0,
        javax.tools.ToolProvider.getSystemJavaCompiler().run(
            null, null, null, "--release", "17", "-d", classes.toString(),
            external.resolve("demo/StringBase.java").toString()),
        "classpath dependency compile failed");
    write(sourceRoot, "demo/Shared.java", """
        package demo;
        public class Shared { }
        """);
    write(sourceRoot, "demo/Base186.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class Base186 {
          @Inject void init(Shared shared) { }
        }
        """);
    write(sourceRoot, "demo/Child186.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child186 extends Base186 {
          public void init(String value) { }
        }
        class Side186 { }
        """);
    write(sourceRoot, "demo/Config186.java", """
        package demo;
        import jakarta.enterprise.inject.Produces;
        public class Config186 extends StringBase {
          @Produces public Shared make(String s) { return null; }
          public Shared make(java.lang.String s) { return null; }
          class Helper { }
        }
        """);

    AnalysisContext context = AnalysisContext.builder()
        .id("quarkus-production")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("java21-quarkus")
        .javaRelease(21)
        .repositoryRoot(project.getParent())
        .applicationClasses(classes)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspath(List.of(classes))
        .dependencyClasspathRequired(false)
        .frameworkBindingMetadata(new AnalysisContext.FrameworkBindingMetadata(
            "0.1.0",
            // The row's producerSignature describes the TEXTUAL
            // rendering of the member-shadowed make(String s) — the
            // correlation DECLINES (multi_type_file: class Helper),
            // so the row match rests on a javac-disprovable
            // descriptor (the D14-2 mechanism).
            List.of(new AnalysisContext.BindingCandidateMetadata(
                "makeRow", "demo.Shared", List.of(), List.of(), "producer",
                "demo.Config186", "make",
                "(Ljava/lang/String;)Ldemo/Shared;",
                List.of(), List.of(), Boolean.TRUE, false, false, null, null)),
            List.of(new AnalysisContext.ResolvedBindingMetadata(
                "binding186", "demo.Base186", "init", "Shared", 0,
                List.of(), "makeRow", Boolean.TRUE, true,
                "selected producer row", null, null)),
            List.of()))
        .frameworkMetadata(metadata("quarkus-cdi-annotations"))
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();

    SemanticCallFacts facts = new JavaAnalysisAdapter().analyze(context, AnalysisGraph.empty());
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    List<SemanticCallFacts.Fact> baseInit = injections.stream()
        .filter(item -> item.caller().contains("demo.Base186#init"))
        .toList();
    assertEquals(1, baseInit.size(),
        "the base initializer is witnessed through the bean child "
            + "(the child's same-name same-arity TEXT sibling gives the "
            + "retention its BY-ABSTENTION classification); facts: "
            + injections);
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED, baseInit.get(0).certainty(),
        "the INTERACTION: the witness-arm cap (POSSIBLE) and the #211 "
            + "producer-signature cap (UNRESOLVED) BOTH apply — the "
            + "stronger UNRESOLVED must win (an exact selection whose "
            + "row match rests on a javac-disprovable textual "
            + "descriptor is never provable, whatever the witness "
            + "classification; the pre-fix tree returned POSSIBLE at "
            + "the witness cap first and skipped the UNRESOLVED); "
            + "facts: " + injections);
  }

  /**
   * K187 (#243 CodeRabbit round-6, 4906532053 MAJOR — the witness
   * channel's bean-shape hole): a VETOED producer-declaring child
   * never witnesses — ArC-vetoed classes register neither beans nor
   * producers. The evidence walk (producerEvidenceOwners) filters
   * anonymous/static/position only, and fix 4's witness-evidence
   * conjunct checked bare set membership, so a vetoed child with a
   * real instance @Produces FABRICATED an inherited injection fact
   * through its base (pre-fix: 1 fact where 0 is required — the
   * RED). The un-vetoed producer child control keeps the K168
   * parity (witnesses). GREEN: the conjunct gains the member gate's
   * own shape check (isArcBeanClassShape — the veto decline inside).
   */
  @Test
  void k187VetoedProducerChildWitnessesNothing() throws IOException {
    Path root = quarkusRoot("quarkus-k187/src/main/java");
    write(root, "demo/Helper187.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper187 { }
        """);
    write(root, "demo/Widget187.java", """
        package demo;
        public class Widget187 { }
        """);
    write(root, "demo/Base187v.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class Base187v {
          @Inject Helper187 vetoedArm;
        }
        """);
    write(root, "demo/Base187c.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class Base187c {
          @Inject Helper187 cleanArm;
        }
        """);
    write(root, "demo/Host187.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.inject.Produces;
        import jakarta.enterprise.inject.Vetoed;
        import jakarta.inject.Inject;
        public class Host187 {
          @Vetoed
          public static class KidVetoed extends Base187v {
            @Produces Widget187 make() { return null; }
          }
          public static class KidClean extends Base187c {
            @Produces Widget187 make() { return null; }
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("demo.Base187v#vetoedArm"))
            .count(),
        "a VETOED producer-declaring child never witnesses its "
            + "base's @Inject members (ArC registers neither the "
            + "bean nor the producer under a veto; pre-fix the "
            + "witness-evidence conjunct admitted it — the false "
            + "inherited injection fact 4906532053 names); facts: "
            + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.Base187c#cleanArm"))
            .count(),
        "the UN-VETOED producer child control keeps witnessing "
            + "(K168's parity pin); facts: " + injections);
  }

  /**
   * K190 (#243 round-6, 4906532044 manifestation (a) — the
   * inherited-member shadow on the producer-EVIDENCE walk): an
   * INHERITED member {@code @interface Produces} from a cross-file
   * superclass binds the simple spelling (JLS 6.4.1 — inherited
   * member types shadow both import forms), so the nested Factory's
   * simple-@Produces method is NOT a CDI producer and must never
   * enter the evidence set (pre-fix: the same-file-only shadow
   * guard misses it — 1 fabricated fact where 0 is required, the
   * RED). GREEN: the walk's simple-spelling admit gains
   * inheritedMemberTypeShadowsImportIncludingSelf (the
   * QuartzJobRegistration precedent). The fully-qualified control
   * admits. CR3 §5.4 (round-7 4907176327 + implrev-11): the
   * QUALIFIED control now EXTENDS ShadowBase190, so the shadow
   * base's boundary is actually PINNED — the walk's shadow
   * conjunct is SPELLING-SCOPED (it fires only when the block's
   * admitting occurrence is the simple spelling; the round-7 RED
   * arm — pre-§5.4 the unscoped conjunct also lost the genuine
   * qualified producer under the shadow base).
   */
  @Test
  void k190InheritedProducesNamesakeLeavesEvidenceSet() throws IOException {
    Path root = quarkusRoot("quarkus-k190/src/main/java");
    write(root, "demo/Helper190.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper190 { }
        """);
    write(root, "demo/Widget190.java", """
        package demo;
        public class Widget190 { }
        """);
    write(root, "demo/ShadowBase190.java", """
        package demo;
        public class ShadowBase190 {
          public @interface Produces { }
        }
        """);
    write(root, "demo/Host190.java", """
        package demo;
        import jakarta.enterprise.inject.Produces;
        import jakarta.inject.Inject;
        public class Host190 {
          public static class Factory extends ShadowBase190 {
            @Produces Widget190 make() { return null; }
            @Inject Helper190 helper;
          }
          public static class Qualified extends ShadowBase190 {
            @jakarta.enterprise.inject.Produces Widget190 make() { return null; }
            @Inject Helper190 helper;
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("demo.Host190$Factory#helper"))
            .count(),
        "the INHERITED member @interface Produces shadows the "
            + "import (JLS 6.4.1) — the simple-spelling method is "
            + "not a CDI producer and never enters "
            + "producerEvidenceOwners (4906532044; pre-fix the "
            + "same-file-only guard missed the inherited namesake); "
            + "facts: " + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.Host190$Qualified#helper"))
            .count(),
        "the fully-qualified producer control admits — the shadow "
            + "never touches the canonical spelling (the §5.4(b) pin: the "
            + "control now EXTENDS the shadow base, so the spelling scope "
            + "is load-bearing — an unscoped conjunct would lose this "
            + "genuine producer); facts: "
            + injections);
  }

  /**
   * K190b (#243 round-6, 4906532044 manifestation (c) — the
   * inherited-member shadow on the OBSERVER base-key gates): an
   * inherited member {@code @interface Observes} from a cross-file
   * superclass binds the simple spelling, so the base's
   * simple-@Observes method is not a jakarta observer and must not
   * enter the base-key/twin sets (pre-fix: 1 phantom observer fact
   * where 0 is required, the RED). GREEN: both observer call sites
   * gain the inheritedMemberTypeShadowsImportIncludingSelf
   * conjunct. The qualified control emits.
   */
  @Test
  void k190bInheritedObservesNamesakeDeclines() throws IOException {
    Path root = quarkusRoot("quarkus-k190b/src/main/java");
    write(root, "demo/ShadowO190.java", """
        package demo;
        public class ShadowO190 {
          public @interface Observes { }
        }
        """);
    write(root, "demo/Base190b.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class Base190b extends ShadowO190 {
          void onEvt(@Observes String event) { }
          void onQualified(@jakarta.enterprise.event.Observes String event) { }
        }
        """);
    // the witnessing child: an abstract base's observes emit through
    // the witness channel (the K105 family rule — the same
    // base-eligibility discipline the injection side carries)
    write(root, "demo/Child190b.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child190b extends Base190b { }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        QUARKUS_OBSERVER);
    assertEquals(0, entrypoints(facts, "demo.Base190b#onEvt").size(),
        "the INHERITED member @interface Observes shadows the "
            + "import — the base's simple-spelling method is not a "
            + "jakarta observer and never enters the base-key sets "
            + "(the 4906532044 class sweep's observer half; pre-fix "
            + "the phantom observer fact emitted); facts: "
            + facts.frameworkFacts());
    assertEquals(1, entrypoints(facts, "demo.Base190b#onQualified").size(),
        "the QUALIFIED spelling control emits — the inherited "
            + "namesake never touches it; facts: "
            + facts.frameworkFacts());
  }

  /**
   * K191 (#243 round-6, 4906532047 — the canonical direct-@Inject
   * gate's WILDCARD leg, resolving the R5-routed residual): a plain
   * @Inject under {@code import jakarta.inject.*;} is the
   * ArC-truthful binding (JLS 6.4.1 clean file) and must ADMIT
   * through the new arms (pre-fix: the fact is LOST — the RED
   * assertion reads 1 where the pre-fix tree emits 0). The five
   * decline controls pin the arbitration (each clause's shadow
   * beats the wildcard/arms): the MEMBER-namesake control (the
   * (e)-member pin — the plan-promised arm the tree never had,
   * round-7 §5.6: the wildcard-only file makes the single-type
   * arm's canonicalImport false, so the leg's
   * memberTypeShadowsImportFor conjunct is the ONLY guard), the
   * INHERITED namesake on the SINGLE-TYPE import arm (the §1.4(b)
   * shared form — RED pre-fix), the same-package other-CU namesake
   * ((d) — RED pre-fix), the same-CU TOP-LEVEL namesake ((e)'s
   * regained conjunct — RED pre-fix), and the FOREIGN
   * single-type-import control (the (c) pin, round-7 §5.7: the
   * single-type arm itself declines the foreign binding, so the
   * leg's clause (c) is the only remaining guard).
   */
  @Test
  void k191WildcardInjectAdmitsAndNamesakesDecline() throws IOException {
    // The arms live in SEPARATE fixture roots: the same-package foreign
    // Inject (the (d) control) genuinely shadows the wildcard for EVERY
    // file of its package per JLS 6.4.1/6.5.5, so a shared root would
    // make the admit arm's decline CORRECT (the k149 cell's
    // one-case-per-root precedent — the fixture-pollution class the
    // plan review's REV-2 fold anticipated at the CLAUSE level).
    Path admitRoot = quarkusRoot("quarkus-k191a/src/main/java");
    write(admitRoot, "demo/Helper191.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper191 { }
        """);
    write(admitRoot, "demo/Base191.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.*;
        @ApplicationScoped
        public abstract class Base191 {
          @Inject Helper191 admit;
        }
        """);
    write(admitRoot, "demo/Child191.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child191 extends Base191 { }
        """);
    Path inheritedRoot = quarkusRoot("quarkus-k191i/src/main/java");
    write(inheritedRoot, "demo/Helper191.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper191 { }
        """);
    write(inheritedRoot, "demo/ShadowI191.java", """
        package demo;
        public class ShadowI191 {
          public @interface Inject { }
        }
        """);
    write(inheritedRoot, "demo/Base191i.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class Base191i extends ShadowI191 {
          @Inject Helper191 inheritedArm;
        }
        """);
    write(inheritedRoot, "demo/Child191i.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child191i extends Base191i { }
        """);
    Path packageRoot = quarkusRoot("quarkus-k191d/src/main/java");
    write(packageRoot, "demo/Helper191.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper191 { }
        """);
    write(packageRoot, "demo/Inject.java", """
        package demo;
        public @interface Inject { }
        """);
    write(packageRoot, "demo/Base191d.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.*;
        @ApplicationScoped
        public abstract class Base191d {
          @Inject Helper191 packageArm;
        }
        """);
    write(packageRoot, "demo/Child191d.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child191d extends Base191d { }
        """);
    Path cuTopRoot = quarkusRoot("quarkus-k191t/src/main/java");
    write(cuTopRoot, "demo/Helper191.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper191 { }
        """);
    write(cuTopRoot, "demo/Base191t.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.*;
        @ApplicationScoped
        public abstract class Base191t {
          @Inject Helper191 cuTopArm;
        }
        @interface Inject { }
        """);
    write(cuTopRoot, "demo/Child191t.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child191t extends Base191t { }
        """);
    // §5.6 (4907176363 + implrev-2, pins-nothing class): the
    // plan-promised MEMBER-namesake decline arm — a same-file member
    // @interface Inject inside the owner's own body shadows the
    // on-demand import (JLS 6.4.1), so the plain @Inject declines.
    Path memberRoot = quarkusRoot("quarkus-k191m/src/main/java");
    write(memberRoot, "demo/Helper191.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper191 { }
        """);
    write(memberRoot, "demo/Base191m.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.*;
        @ApplicationScoped
        public abstract class Base191m {
          @Inject Helper191 memberArm;
          public @interface Inject { }
        }
        """);
    write(memberRoot, "demo/Child191m.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child191m extends Base191m { }
        """);
    // §5.7 (implrev-10, pins-nothing class): the wildcard + FOREIGN
    // single-type-import decline arm — a plain @Inject under
    // 'import jakarta.inject.*;' PLUS 'import other.Inject;' binds to
    // the single-type import (JLS 6.4.1: single-type beats on-demand)
    // and declines; the foreign single-type form is chosen so the
    // single-type arm itself declines and the leg's clause (c) is the
    // only remaining guard.
    Path foreignRoot = quarkusRoot("quarkus-k191c/src/main/java");
    write(foreignRoot, "other/Inject.java", """
        package other;
        public @interface Inject { }
        """);
    write(foreignRoot, "demo/Helper191.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper191 { }
        """);
    write(foreignRoot, "demo/Base191c.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.*;
        import other.Inject;
        @ApplicationScoped
        public abstract class Base191c {
          @Inject Helper191 foreignSingleArm;
        }
        """);
    write(foreignRoot, "demo/Child191c.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child191c extends Base191c { }
        """);

    List<SemanticCallFacts.Fact> admit = injectionsFor(
        analyze(AnalysisContext.Framework.QUARKUS, admitRoot,
            List.of(metadata("quarkus-cdi-annotations"))));
    assertEquals(1, admit.stream()
            .filter(item -> item.caller().contains("demo.Base191#admit"))
            .count(),
        "the WILDCARD leg: a plain @Inject under 'import "
            + "jakarta.inject.*;' is the ArC-truthful binding — the "
            + "witnessed inherited fact ADMITS (pre-fix the "
            + "single-type-only gate lost it); facts: " + admit);
    List<SemanticCallFacts.Fact> inherited = injectionsFor(
        analyze(AnalysisContext.Framework.QUARKUS, inheritedRoot,
            List.of(metadata("quarkus-cdi-annotations"))));
    assertEquals(0, inherited.stream()
            .filter(item -> item.caller().contains("Base191i#inheritedArm"))
            .count(),
        "the INHERITED member namesake shadows BOTH import arms "
            + "(JLS 6.4.1 — the K36 receipt; the single-type-import "
            + "shape is the more common vector routing through the "
            + "gate's DEFAULT arm); facts: " + inherited);
    List<SemanticCallFacts.Fact> pkg = injectionsFor(
        analyze(AnalysisContext.Framework.QUARKUS, packageRoot,
            List.of(metadata("quarkus-cdi-annotations"))));
    assertEquals(0, pkg.stream()
            .filter(item -> item.caller().contains("Base191d#packageArm"))
            .count(),
        "the SAME-PACKAGE other-CU top-level namesake beats the "
            + "on-demand import (JLS 6.5.5) — declines ((d)); "
            + "facts: " + pkg);
    List<SemanticCallFacts.Fact> cuTop = injectionsFor(
        analyze(AnalysisContext.Framework.QUARKUS, cuTopRoot,
            List.of(metadata("quarkus-cdi-annotations"))));
    assertEquals(0, cuTop.stream()
            .filter(item -> item.caller().contains("Base191t#cuTopArm"))
            .count(),
        "the SAME-CU TOP-LEVEL namesake beats the on-demand import "
            + "CU-WIDE (JLS 6.4.1) — declines ((e)'s top-level "
            + "conjunct; memberTypeShadowsImportFor skips top-level "
            + "namesakes, so the dedicated conjunct is "
            + "load-bearing); facts: " + cuTop);
    List<SemanticCallFacts.Fact> member = injectionsFor(
        analyze(AnalysisContext.Framework.QUARKUS, memberRoot,
            List.of(metadata("quarkus-cdi-annotations"))));
    assertEquals(0, member.stream()
            .filter(item -> item.caller().contains("Base191m#memberArm"))
            .count(),
        "the MEMBER namesake inside the owner's own body shadows the "
            + "on-demand import (JLS 6.4.1) — declines (the "
            + "clause-(e)-member pin, §5.6: the wildcard-only file "
            + "makes the single-type arm's canonicalImport false, so "
            + "the leg's memberTypeShadowsImportFor conjunct is the "
            + "ONLY guard — killing it reds this arm); facts: "
            + member);
    List<SemanticCallFacts.Fact> foreignSingle = injectionsFor(
        analyze(AnalysisContext.Framework.QUARKUS, foreignRoot,
            List.of(metadata("quarkus-cdi-annotations"))));
    assertEquals(0, foreignSingle.stream()
            .filter(item -> item.caller().contains("Base191c#foreignSingleArm"))
            .count(),
        "a FOREIGN single-type import beats the wildcard (JLS 6.4.1) "
            + "— the simple spelling binds to other.Inject and declines "
            + "(the clause-(c) pin, §5.7: the single-type arm itself "
            + "declines the foreign binding, so the leg's clause (c) is "
            + "the only remaining guard — killing it reds this arm); "
            + "facts: " + foreignSingle);
  }

  /**
   * K192 (#243 round-6, 4906532066 — the twin guard's CHILD-side
   * mirror): when ONLY THE CHILD canonicalizes (the base's own
   * correlation abstains — comment-corrupted parameters in the same multi-type file) the claim still cannot fire (both-sides
   * canonical), and the pre-fix same-file text-twin guard mapped
   * only the base-canonical direction — the base's observer
   * emitted an EXTRA fact where the pre-retry text-text comparison
   * suppressed (the RED: 1 base fact where 0 is required). GREEN:
   * the guard's mirror — a declared canonical key whose TEXT twin
   * equals the base's (text) key suppresses, same file only.
   * K153c (cross-file) stays green — the boundary pin.
   */
  @Test
  void k192ChildSideCanonicalTwinPreservesSuppression() throws IOException {
    Path root = quarkusRoot("quarkus-k192/src/main/java");
    write(root, "demo/Base192.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class Base192 {
          void onEvt(@Observes /* corrupt */ String event) { }
        }

        @ApplicationScoped
        class Child192 extends Base192 {
          void onEvt(@Observes String event) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        QUARKUS_OBSERVER);
    assertEquals(1, entrypoints(facts, "demo.Child192#onEvt").size(),
        "the child's own (canonical) observe emits through the "
            + "direct arm; facts: " + facts.frameworkFacts());
    assertEquals(0, entrypoints(facts, "demo.Base192#onEvt").size(),
        "the CHILD-side mirror: the child's canonical key's text "
            + "twin equals the base's text key in ONE compilation "
            + "unit — the suppression the pre-retry text-text "
            + "comparison made holds (pre-fix the asymmetric guard "
            + "lost it and the base gained an extra observer); "
            + "facts: " + facts.frameworkFacts());
  }

   /**
   * K193 (#243 round-6 4906532069 — the §1.7 PIN cell, REDESIGNED in
   * round-7 §5.14 (4907176368) with the kill-discriminating shape
   * the by-run mechanics demand): the K155 owner-filter shape + the
   * twin machinery in one MULTI-TYPE file — a same-file base
   * observe, a same-name overload in a SIBLING top-level type, and
   * a bean child carrying BOTH the RESPELLED override (the child
   * spells {@code java.lang.String} where the base spells
   * {@code String}, the K116 shape) AND its own same-name (Integer)
   * OVERLOAD. The (Integer) overload lives INSIDE the child because
   * the index-side memberGroup is OWNER-scoped: a one-member group
   * correlates through the unique-member path without ever
   * consulting the textual sibling list, so a CROSS-owner overload
   * alone can never make the bijection run (probed by run — the
   * plan's "2-vs-1 also abstains" premise is disproved; the
   * same-owner overload is what reaches the bijection, the K155
   * CR-7 shape). OWNER-SCOPED, both sides canonicalize — the
   * child's two-member group bijects onto its own two declarations
   * — and the erasure collides with the base's canonical key: the
   * child's declaration costs the base's key (GREEN: 0 base facts).
   * UNSCOPED, the child's bijection compares the file's FOUR
   * cross-owner same-name declarations against its TWO indexed
   * members, abstains, the override falls to a TEXT key no twin can
   * equal ({@code java.lang.String} ≠ the base's {@code String}
   * spelling — the K183 twin guard cannot mask the abstention, the
   * round-6 cell's kill-proofness), and the base gains 1 EXTRA fact
   * (the kill's RED, verified by run). §5.13 (4907176364): the
   * fixture file carries its public type's name (Base193.java,
   * JLS 7.6 — Pair193.java never compiled, so the pre-rename green
   * rode a build-failed index and the strict retry could never
   * fire; post-rename the canonicalization + suppression mechanism
   * is live, receipted by the §5.14 kill).
   */
  @Test
  void k193OwnerFilterConsistencyUnderTwinMachinery() throws IOException {
    Path root = quarkusRoot("quarkus-k193/src/main/java");
    write(root, "demo/Base193.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class Base193 {
          void onEvt(@Observes String event) { }
        }

        class Sibling193 {
          void onEvt(@Observes Integer event) { }
        }

        @ApplicationScoped
        class Child193 extends Base193 {
          void onEvt(@Observes java.lang.String event) { }
          void onEvt(@Observes Integer event) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        QUARKUS_OBSERVER);
    assertEquals(2, entrypoints(facts, "demo.Child193#onEvt").size(),
        "the child's respelled override and its own overload both emit "
            + "through the direct arm (the K155 parity); facts: "
            + facts.frameworkFacts());
    assertEquals(0, entrypoints(facts, "demo.Base193#onEvt").size(),
        "the strict retry stays OWNER-SCOPED across every pass — the "
            + "child's two-member owner-scoped group bijects onto its own "
            + "two declarations, both sides canonicalize, and the erasure "
            + "collides with the base's canonical key: the child's "
            + "declaration costs the base's key (the §5.14 discriminating "
            + "shape, corrected by run: kill the owner filter and the "
            + "child's bijection compares the file's FOUR cross-owner "
            + "same-name declarations against its TWO indexed members, "
            + "abstains, falls to a TEXT key no twin can equal "
            + "(java.lang.String ≠ the base's String spelling), and this "
            + "cell reds with 1 extra base fact; the §5.13 rename receipt: "
            + "pre-rename Pair193.java never compiled, so this mechanism "
            + "never ran); facts: " + facts.frameworkFacts());
  }

  /**
   * K188 (#243 round-6, 4906532061 MAJOR — the receiver-parameter
   * divergence, REV-3 form): the textual parameter list COUNTS a
   * receiver (`init(Child188 this, Helper188 h)`) that javac/jandex
   * exclude — the child's TRUE override equals the base's and ArC
   * suppresses the base initializer, while the pre-fix text key
   * renders (Child188,Helper188) → claim declines → arity 2≠1
   * skips the cap → retention CERTAIN → the FALSE DEFINITE on the
   * binding-row harness (the RED). Post-fix: the four-site drop
   * renders the child key receiver-free → cross-domain → the
   * same-name same-arity sibling cap → the ABSTENTION-capped
   * POSSIBLE retention (an extra fact, the documented
   * over-approximation). The CONTROL: a SINGLE-TYPE correlating
   * receiver child (non-private base) suppresses BOTH sides (the
   * correlated domain is already receiver-free; site (iii) keeps
   * the locator aligned).
   */
  @Test
  void k188ReceiverParameterExcludedFromTextKey() throws IOException {
    Path root = quarkusRoot("quarkus-k188/src/main/java");
    write(root, "demo/Helper188.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper188 { }
        """);
    write(root, "demo/Base188.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class Base188 {
          @Inject public void init(Helper188 helper) { }
        }
        """);
    // the RED arm: the MULTI-TYPE child (correlation abstains) with
    // the receiver parameter — javac suppresses, the pre-fix text
    // key retains at DEFINITE
    write(root, "demo/Child188.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child188 extends Base188 {
          public void init(Child188 this, Helper188 helper) { }
        }
        class Side188 { }
        """);
    // the CONTROL: a SEPARATE base + the SINGLE-TYPE correlating
    // receiver child — suppresses both sides
    write(root, "demo/Base188s.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class Base188s {
          @Inject public void init(Helper188 helper) { }
        }
        """);
    write(root, "demo/Child188s.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child188s extends Base188s {
          public void init(Child188s this, Helper188 helper) { }
        }
        """);

    SemanticCallFacts facts = analyzeVerified(root, new AnalysisContext.BindingCandidateMetadata(
        "demo.Helper188", "demo.Helper188", List.of("demo.Helper188"), List.of(),
        "class", Boolean.TRUE, false, false));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    List<SemanticCallFacts.Fact> redArm = injections.stream()
        .filter(item -> item.caller().contains("demo.Base188#init"))
        .toList();
    assertEquals(1, redArm.size(),
        "the base initializer is retained (ArC's receiver-free "
            + "descriptor makes the child an override, but the "
            + "abstaining child's text key cannot claim); facts: "
            + injections);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, redArm.get(0).certainty(),
        "the receiver is DROPPED from the textual key — the child "
            + "key renders receiver-free, the claim still declines "
            + "(cross-domain), and the same-name same-post-drop-"
            + "arity sibling cap classifies the retention "
            + "BY-ABSTENTION (pre-fix the arity 2-vs-1 collision "
            + "skipped the cap and shipped the FALSE DEFINITE ArC "
            + "disproves — 4906532061); facts: " + injections);
    List<SemanticCallFacts.Fact> controlArm = injections.stream()
        .filter(item -> item.caller().contains("demo.Base188s#init"))
        .toList();
    assertEquals(1, controlArm.size(),
        "the CONTROL: the single-type receiver child's base fact is "
            + "RETAINED — the windowed declaration-identity check "
            + "abstains the correlation on the receiver-bearing "
            + "textual declaration (an OBSERVATION, then: the "
            + "sibling cap carries the retention, exactly the "
            + "multi-type child's path); facts: " + injections);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, controlArm.get(0).certainty(),
        "the CONTROL pins the drop working on the child side for "
            + "EVERY file shape: the receiver-free effective text "
            + "key (same name, arity 1==1) enters the sibling cap "
            + "and classifies BY-ABSTENTION — the pre-fix tree read "
            + "the raw arity 2-vs-1 collision, SKIPPED the cap, and "
            + "rode the arm to DEFINITE (the second mirror site the "
            + "fix closes); facts: " + injections);
  }

  /**
   * K188b (#243 round-7 §5.10, implrev-8 — the site-(iv) BORN-GREEN
   * pin, its rationale CORRECTED by run): a receiver parameter on
   * the BASE's own initializer. The §5.10 premise — the post-drop
   * base arity lets the SIBLING CAP fire — is DISPROVED by run: the
   * base's own correlation ABSTAINS on the receiver-bearing
   * declaration (the windowed declaration-identity check, the
   * K188-control observation's base-side mirror), so the base's key
   * is TEXT and the retention is leg-2 BY-ABSTENTION — POSSIBLE
   * regardless of the site-(iv) drop (the site-(iv)-only kill reds
   * nothing, receipted; the plan's "the plan review verified the
   * discrimination" was inspection-derived). The pin holds the
   * OBSERVED outcome: the receiver-bearing base initializer's
   * retention stays at POSSIBLE (never the uncapped DEFINITE), and
   * the receiver parameter's OWN minted point (init(Base188b)) is
   * the METADATA-seam residual — the mint counts the receiver as a
   * parameter and emits a bounded extra fact at POSSIBLE, the
   * decline-direction residual of the shared
   * SourceMetadataScanner.parameters seam the §1.2 fix
   * deliberately never touches (the #246 family receipt, scoped out
   * of the assertions).
   */
  @Test
  void k188bReceiverBearingBaseArityCapPins() throws IOException {
    Path root = quarkusRoot("quarkus-k188b/src/main/java");
    write(root, "demo/Helper188b.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper188b { }
        """);
    write(root, "demo/Base188b.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class Base188b {
          @Inject public void init(Base188b this, Helper188b helper) { }
        }
        """);
    write(root, "demo/Child188b.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child188b extends Base188b {
          public void init(Helper188b helper) { }
        }
        class Side188b { }
        """);

    SemanticCallFacts facts = analyzeVerified(root, new AnalysisContext.BindingCandidateMetadata(
        "demo.Helper188b", "demo.Helper188b", List.of("demo.Helper188b"), List.of(),
        "class", Boolean.TRUE, false, false));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    List<SemanticCallFacts.Fact> baseInit = injections.stream()
        .filter(item -> item.caller().contains("demo.Base188b#init(Helper188b)"))
        .toList();
    assertEquals(1, baseInit.size(),
        "the receiver-bearing base initializer's HELPER parameter is "
            + "retained (the multi-type child's correlation abstains, so "
            + "the claim never fires); the receiver parameter's OWN "
            + "minted point (init(Base188b)) is the METADATA-seam "
            + "residual — the mint counts the receiver as a parameter "
            + "and emits a bounded extra fact at POSSIBLE, the "
            + "decline-direction residual of the shared "
            + "SourceMetadataScanner.parameters seam the §1.2 fix "
            + "deliberately never touches (the #246 family receipt, "
            + "out of this pin's scope); facts: " + injections);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, baseInit.get(0).certainty(),
        "the SITE-(iv) pin, corrected by run: the base's own receiver makes "
            + "its correlation ABSTAIN at the windowed declaration-identity "
            + "check, so the key is TEXT and the retention is leg-2 "
            + "BY-ABSTENTION at POSSIBLE — never the uncapped DEFINITE (the "
            + "site-(iv)-only kill reds nothing: the sibling cap's arity is "
            + "never consulted for a receiver-bearing base, the defensive "
            + "-site receipt mirroring site (iii)'s); facts: "
            + injections);
  }

  /**
   * K189 (#243 round-6, 4906532040 — the #211 UNRESOLVED cap above
   * the #200 POSSIBLE cap, the K186-family sibling): a witnessed
   * producer-backed point where the qualifier request FILTERS OUT
   * a same-type competitor whose qualifier set DECLINED (the
   * escape-spelled class annotation — the hiddenDeclinedCompetitor
   * mechanic) grades activeTypeMatchDeclined=true, AND the
   * surviving producer row's signature match rests on the
   * javac-disprovable textual descriptor (K186's D14-2 machinery).
   * Pre-fix: the #200 POSSIBLE cap sat BEFORE the #211 UNRESOLVED
   * cap → POSSIBLE (the RED). GREEN: the wholesale reorder —
   * every UNRESOLVED-grade cap precedes every POSSIBLE-grade cap.
   */
  @Test
  void k189CapOrderingUnderHiddenDeclinedCompetitor() throws IOException {
    // Round-10 §14.3 (4917185144): this cell pins the INDEX-dependent
    // javacCompetitorQualifierDeclined record and must not run (let
    // alone fail) when the JVM has opted out of the advisory index —
    // the K189b pattern. No JVM property is touched; the assumption
    // precedes the fixture.
    Assumptions.assumeTrue(JavacSourceSymbolIndex.enabled());
    Path project = quarkusRoot("quarkus-k189");
    Path sourceRoot = project.resolve("src/main/java");
    Path classes = Files.createDirectories(project.resolve("classes"));
    Path external = Files.createDirectories(project.resolve("external-src"));
    write(external, "demo/StringBase189.java",
        "package demo; public class StringBase189 { public class String { } }\n");
    org.junit.jupiter.api.Assertions.assertEquals(0,
        javax.tools.ToolProvider.getSystemJavaCompiler().run(
            null, null, null, "--release", "17", "-d", classes.toString(),
            external.resolve("demo/StringBase189.java").toString()),
        "classpath dependency compile failed");
    write(sourceRoot, "demo/Shared189.java", """
        package demo;
        public interface Shared189 { }
        """);
    write(sourceRoot, "demo/Foo189.java", """
        package demo;
        public @interface Foo189 { String value() default ""; }
        """);
    // §5.12(b) (4907176361's plan-review probe): the escape spelling
    // @Fo\u006f preprocessing-resolves to @Foo — WITHOUT a declared Foo
    // the fixture does not compile (javac exit 1, "cannot find symbol:
    // class Foo"), the K189 root's index build is poisoned, and the
    // dump assertions below would ride a silenced/build-failed index.
    // The established mechanic (JavacQualifierDeclineAuthorityTest):
    // declare @interface Foo in demo/Foo.java — the public type
    // matches its compilation unit (JLS 7.6, this round's own
    // filename lesson).
    write(sourceRoot, "demo/Foo.java", """
        package demo;
        public @interface Foo { String value() default ""; }
        """);
    write(sourceRoot, "demo/Base189.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        import jakarta.inject.Named;
        @ApplicationScoped
        public abstract class Base189 {
          @Inject public void init(@Named("w") Shared189 shared) { }
        }
        """);
    write(sourceRoot, "demo/Child189.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child189 extends Base189 {
          public void init(String value) { }
        }
        class Side189 { }
        """);
    // the hidden declined competitor: an escape-spelled qualifier —
    // its true qualifier set is UNKNOWN, so the requested-qualifier
    // filter drops it (the CR-1 PR-#200 mechanic)
    write(sourceRoot, "demo/Compet189.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped @Fo\\u006f("x") public class Compet189 implements Shared189 { }
        """);
    write(sourceRoot, "demo/Config189.java", """
        package demo;
        import jakarta.enterprise.inject.Produces;
        public class Config189 extends StringBase189 {
          @Produces public Shared189 make(String s) { return null; }
          public Shared189 make(java.lang.String s) { return null; }
          class Helper { }
        }
        """);

    AnalysisContext context = AnalysisContext.builder()
        .id("quarkus-production")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("java21-quarkus")
        .javaRelease(21)
        .repositoryRoot(temp)
        .applicationClasses(classes)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspath(List.of(classes))
        .dependencyClasspathRequired(false)
        .frameworkBindingMetadata(new AnalysisContext.FrameworkBindingMetadata(
            "0.1.0",
            List.of(new AnalysisContext.BindingCandidateMetadata(
                "makeRow", "demo.Shared189", List.of(), List.of("Named:w"),
                "producer", "demo.Config189", "make",
                "(Ljava/lang/String;)Ldemo/Shared189;",
                List.of(), List.of(), Boolean.TRUE, false, false, null, null)),
            List.of(new AnalysisContext.ResolvedBindingMetadata(
                "binding189", "demo.Base189", "init", "Shared189", 0,
                List.of("Named:w"), "makeRow", Boolean.TRUE, true,
                "selected producer row", null, null)),
            List.of()))
        .frameworkMetadata(metadata("quarkus-cdi-annotations"))
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();

    SemanticCallFacts facts = new JavaAnalysisAdapter().analyze(context, AnalysisGraph.empty());
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    List<SemanticCallFacts.Fact> baseInit = injections.stream()
        .filter(item -> item.caller().contains("demo.Base189#init"))
        .toList();
    assertEquals(1, baseInit.size(),
        "the producer row survives the requested-qualifier filter "
            + "(the row carries Named:w) and the point emits; facts: "
            + injections);
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED, baseInit.get(0).certainty(),
        "the INTERACTION: the hidden declined competitor "
            + "(activeTypeMatchDeclined, the #200 POSSIBLE cap) AND "
            + "the producer-signature row on the javac-disprovable "
            + "textual descriptor (the #211 UNRESOLVED cap) BOTH "
            + "apply — the stronger UNRESOLVED must win (pre-fix "
            + "the #200 POSSIBLE cap sat first and skipped it); "
            + "facts: " + injections);
    // §5.15 (4907176369): a lone UNRESOLVED fact proves no selection
    // — the surviving fact must BE the producer row: the
    // producer-evidence descriptor and the row's identity ride the
    // bean_candidate evidence, and the qualifier row (the Named:w
    // request) rides the injection_point evidence.
    List<SemanticCallFacts.Evidence> evidences = baseInit.get(0).evidence();
    assertTrue(
        evidences.stream().anyMatch(item -> "bean_candidate".equals(item.kind())
            && "makeRow".equals(item.attributes().get("candidateMetadataId"))
            && "true".equals(item.attributes().get("producer"))
            && "(Ljava/lang/String;)Ldemo/Shared189;"
                .equals(item.attributes().get("targetDescriptor"))),
        "the surviving fact IS the producer row (candidateMetadataId="
            + "makeRow — the row's identity; the bean_candidate evidence's "
            + "own candidateId names the scanned producer — producer=true, "
            + "and the javac-disprovable textual descriptor "
            + "targetDescriptor=(Ljava/lang/String;)Ldemo/Shared189; — "
            + "never merely any UNRESOLVED fact); evidence: " + evidences);
    assertTrue(
        evidences.stream().anyMatch(item -> "injection_point".equals(item.kind())
            && "Named:w".equals(item.attributes().get("qualifiers"))),
        "the qualifier row is present in the fact dump (the injection_point "
            + "evidence carries the Named:w request); evidence: "
            + evidences);
    // §5.16 (4907176370): the DECLINED competitor is recorded as the
    // BOOLEAN site attribute (the competitor's IDENTITY appears
    // nowhere in the fact — extending injectionSiteAttributes with
    // the competitor id is a production change receipted as the
    // follow-up candidate).
    assertEquals("true",
        evidences.stream()
            .map(item -> item.attributes().get("javacCompetitorQualifierDeclined"))
            .filter(java.util.Objects::nonNull)
            .findFirst().orElse(null),
        "the hidden declined competitor is visible on the surviving fact "
            + "(javacCompetitorQualifierDeclined=true); evidence: "
            + evidences);
  }

  /**
   * K194 (#243 round-7 §5.1, 4907176332 + implrev-1 — the wildcard
   * leg's window-inspection hole, the false-DEFINITE class): the
   * leg's five clauses are all FILE-level; a FOREIGN-QUALIFIED
   * {@code @other.Inject} point in a file carrying
   * {@code import jakarta.inject.*;} passed every clause and
   * ADMITTED (the single-type arm declined it precisely because
   * the occurrence is foreign-qualified — the leg's rationalizing
   * comment was FALSE). The RED vehicle transplants K179's shape to
   * the wildcard import: pre-fix the foreign marker's false
   * inherited fact emits (1 where 0 is required). GREEN: the leg
   * gains the simple-spelling occurrence conjunct — the window must
   * carry an {@code @Inject} occurrence whose source carries no
   * '.' (the per-occurrence simple-spelling discrimination); the plain jakarta control
   * under the same wildcard import keeps admitting. The conjunct
   * also closes the args-masked arm (a {@code @Wrap(@Inject)}
   * window carries no direct token).
   */
  @Test
  void k194WildcardLegRequiresSimpleOccurrenceInWindow() throws IOException {
    Path root = quarkusRoot("quarkus-k194/src/main/java");
    write(root, "other/Inject.java", """
        package other;
        public @interface Inject { }
        """);
    write(root, "demo/Helper194.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper194 { }
        """);
    write(root, "demo/Base194.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.*;
        @ApplicationScoped
        public abstract class Base194 {
          @other.Inject Helper194 foreign;
          @Inject Helper194 canonical;
        }
        """);
    write(root, "demo/Child194.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child194 extends Base194 { }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("demo.Base194#foreign"))
            .count(),
        "the WITNESS ARM under the wildcard import: the foreign-qualified "
            + "@other.Inject point must never admit — every file-level "
            + "clause passes for this file, so only the simple-spelling "
            + "occurrence conjunct declines it (pre-fix the false "
            + "inherited fact emitted — the round-7 false-DEFINITE); "
            + "facts: " + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.Base194#canonical"))
            .count(),
        "the plain jakarta @Inject under the same wildcard import still "
            + "admits (K191's admit arm re-green); facts: " + injections);
  }

  /**
   * K195 (#243 round-7 §5.2, 4907176330 — the Inject namesake
   * declines must be SPELLING-SCOPED): a QUALIFIED CANONICAL
   * {@code @jakarta.inject.Inject} occurrence is immune to every
   * simple-name shadow (JLS 6.4.1 binds SIMPLE names only), yet the
   * gate returned true on inheritedInjectNamesake BEFORE the
   * single-type arm — the qualified canonical fact was LOST
   * (pre-fix 0 where 1 is required, the RED). GREEN: a NEW
   * pre-namesake test admits ONLY occurrences whose source carries
   * a '.' AND whose annotationType is in
   * CANONICAL_INJECT_ANNOTATIONS; the single-type arm stays BELOW
   * the namesake gate UNCHANGED (its simple admit is same-file
   * guarded only — hoisting it would re-admit K191i's inherited
   * namesake and fabricate the inherited fact). CONTROLS: the
   * simple-spelling arm under the same namesake stays declined
   * (K191i re-green); the combined foreign-qualified-under-namesake
   * arm declines both sides (the pre-gate admits qualified CANONICAL
   * spellings only — K179 has no namesake, so only this arm pins
   * the discrimination).
   */
  @Test
  void k195QualifiedCanonicalInjectImmuneToNamesake() throws IOException {
    Path root = quarkusRoot("quarkus-k195/src/main/java");
    write(root, "other/Inject.java", """
        package other;
        public @interface Inject { }
        """);
    write(root, "demo/Helper195.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper195 { }
        """);
    write(root, "demo/ShadowI195.java", """
        package demo;
        public class ShadowI195 {
          public @interface Inject { }
        }
        """);
    write(root, "demo/Base195.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class Base195 extends ShadowI195 {
          @jakarta.inject.Inject Helper195 qualified;
        }
        """);
    write(root, "demo/Child195.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child195 extends Base195 { }
        """);
    write(root, "demo/Base195f.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.*;
        @ApplicationScoped
        public abstract class Base195f extends ShadowI195 {
          @other.Inject Helper195 foreign;
        }
        """);
    write(root, "demo/Child195f.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child195f extends Base195f { }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.Base195#qualified"))
            .count(),
        "the QUALIFIED CANONICAL spelling is immune to the inherited "
            + "member namesake (JLS 6.4.1 binds simple names only) — the "
            + "witnessed inherited fact ADMITS through the pre-namesake "
            + "qualified-canonical test (pre-fix the namesake gate lost "
            + "it); facts: " + injections);
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("demo.Base195f#foreign"))
            .count(),
        "the COMBINED control: a FOREIGN-qualified occurrence under the "
            + "same namesake declines BOTH sides (the pre-gate admits "
            + "qualified CANONICAL spellings only); facts: "
            + injections);
  }

  /**
   * K196 (#243 round-7 §5.3, 4907176356 — the OBSERVES shadow gate
   * must be per-OCCURRENCE): a base method carrying BOTH spellings
   * under an inherited member {@code @interface Observes} — the
   * qualified canonical observer parameter plus a simple
   * {@code @Observes} noise parameter — was declined WHOLESALE by
   * the method-level gate (namesake + any simple occurrence): the
   * qualified fact was LOST (pre-fix 0 where 1 is required, the
   * RED). GREEN: the shared walk filters the OCCURRENCE set — a
   * simple occurrence under a namesake is dropped, a qualified
   * canonical occurrence admits. The simple-only arm stays out (the
   * K190b pin, in-cell control).
   */
  @Test
  void k196ObservesShadowGateIsPerOccurrence() throws IOException {
    Path root = quarkusRoot("quarkus-k196/src/main/java");
    write(root, "demo/ShadowO196.java", """
        package demo;
        public class ShadowO196 {
          public @interface Observes { }
        }
        """);
    write(root, "demo/Base196.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class Base196 extends ShadowO196 {
          void onBoth(@jakarta.enterprise.event.Observes String event,
              @Observes Integer noise) { }
          void onSimple(@Observes String event) { }
        }
        """);
    write(root, "demo/Child196.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child196 extends Base196 { }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        QUARKUS_OBSERVER);
    assertEquals(1, entrypoints(facts, "demo.Base196#onBoth").size(),
        "the per-OCCURRENCE gate: the method's QUALIFIED canonical "
            + "@jakarta.enterprise.event.Observes parameter admits even "
            + "though the same parameter list carries a simple "
            + "@Observes bound to the inherited namesake (pre-fix the "
            + "method-level gate declined the whole method and the "
            + "qualified fact was lost); facts: " + facts.frameworkFacts());
    assertEquals(0, entrypoints(facts, "demo.Base196#onSimple").size(),
        "the SIMPLE-only arm stays out — the inherited member namesake "
            + "binds it (the K190b pin); facts: " + facts.frameworkFacts());
    // §8.5 (round-8, 4907557141): the fact must identify WHICH
    // annotation carries the observer — the entrypoint attributes
    // carry only the metadata FAMILY id, so the identity lives in
    // the evidence SYMBOLS, which preserve source spellings.
    // POSITIVE containment only: under K196's CROSS-file namesake
    // the shared symbols walk is same-file-only-guarded (§5.19,
    // the #246 same-file-only guard class), so BOTH spellings land
    // in the symbols at HEAD — receipted as the seam's
    // manifestation, never asserted as "NO bare Observes" (the
    // negative clause is provably red at HEAD).
    assertTrue(
        entrypoints(facts, "demo.Base196#onBoth").get(0).evidence().stream()
            .anyMatch(evidence -> evidence.symbols()
                .contains("@jakarta.enterprise.event.Observes")),
        "the OBSERVER ANNOTATION IDENTITY: the mixed-spelling fact's "
            + "evidence symbols CONTAIN the qualified canonical "
            + "@jakarta.enterprise.event.Observes (the source spelling, "
            + "@-prefixed as the symbols channel preserves it — by run; "
            + "the plan's bare-spelling form corrected to the by-run "
            + "rendering) — the identity channel the attributes lack; a "
            + "wholesale-decline or wrong-annotation regression reds "
            + "this; evidence: "
            + entrypoints(facts, "demo.Base196#onBoth").get(0).evidence());
  }

  /**
   * K197 (#243 round-7 §5.5, 4907176335 — whitespace-tolerant import
   * matching, the (a) site): {@code import jakarta . inject . * ;}
   * is equivalent Java (JLS 7.5.2) and the wildcard leg's compact
   * regex missed it — the arbitrated plain @Inject point was LOST
   * (pre-fix 0 where 1 is required, the RED). GREEN: the leg's
   * clause-(a) matcher tolerates whitespace around the dots
   * (jakarta\s*\.\s*inject\s*\.\s\*), and the clause-(c)
   * single-type matcher (§5.5(b)) takes the same tolerance. The
   * shared importsCdiProducer / wildcardCdiImporter /
   * extractImportedNames seams stay untouched (§5.5(c)/(d)/(e) —
   * the #246 receipts: the walk-local fixes cover this PR's
   * reachable arms only).
   */
  @Test
  void k197WhitespaceWildcardImportAdmits() throws IOException {
    Path root = quarkusRoot("quarkus-k197/src/main/java");
    write(root, "demo/Helper197.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper197 { }
        """);
    write(root, "demo/Base197.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta . inject . * ;
        @ApplicationScoped
        public abstract class Base197 {
          @Inject Helper197 admit;
        }
        """);
    write(root, "demo/Child197.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child197 extends Base197 { }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.Base197#admit"))
            .count(),
        "the WHITESPACE wildcard import is equivalent Java (JLS 7.5.2) "
            + "— the arbitrated plain @Inject admits through the "
            + "whitespace-tolerant clause (a) (pre-fix the compact regex "
            + "missed the spaced spelling and the fact was LOST); facts: "
            + injections);
  }

  /**
   * K198 (#243 round-7 §5.8, implrev-3 — the K191 clause-(d)
   * same-package arbitration transposed to Produces): a SAME-PACKAGE
   * TOP-LEVEL {@code @interface Produces} in another compilation
   * unit binds the simple spelling per JLS 6.5.5 (same-package beats
   * on-demand), so a wildcard-imported producer child with the
   * namesake is NOT a CDI producer and must never enter
   * producerEvidenceOwners — its @Inject member's fact would be a
   * FALSE inherited injection through the witness arm (pre-fix 1
   * where 0 is required, the RED). GREEN: the evidence walk's own
   * admit gains the boolean same-package decline (the
   * samePackageTopLevelInject precedent's form), SPELLING-SCOPED
   * (fires only when the block's admitting occurrence is the SIMPLE
   * spelling — a qualified canonical occurrence is immune to every
   * simple-name shadow, closed by receipt) and scoped to the
   * WILDCARD-admitting import path (a single-type jakarta import
   * beats same-package per JLS 6.4.1 and keeps admitting — the
   * javadoc states the precedence). The no-namesake control stays
   * admitted; the namesake arm lives in its OWN fixture root (the
   * same-package namesake shadows every file of the package — the
   * one-case-per-root lesson).
   */
  @Test
  void k198SamePackageProducesNamesakeLeavesEvidenceSet() throws IOException {
    Path namesakeRoot = quarkusRoot("quarkus-k198n/src/main/java");
    write(namesakeRoot, "demo/Helper198.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper198 { }
        """);
    write(namesakeRoot, "demo/Widget198.java", """
        package demo;
        public class Widget198 { }
        """);
    write(namesakeRoot, "demo/Produces.java", """
        package demo;
        public @interface Produces { }
        """);
    write(namesakeRoot, "demo/Host198.java", """
        package demo;
        import jakarta.enterprise.inject.*;
        import jakarta.inject.Inject;
        public class Host198 {
          public static class Factory {
            @Produces Widget198 make() { return null; }
            @Inject Helper198 helper;
          }
        }
        """);
    SemanticCallFacts namesaked = analyze(AnalysisContext.Framework.QUARKUS,
        namesakeRoot, List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> namesakeFacts = namesaked.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(0, namesakeFacts.stream()
            .filter(item -> item.caller().contains("demo.Host198$Factory#helper"))
            .count(),
        "the SAME-PACKAGE top-level @interface Produces in another CU "
            + "beats the wildcard import (JLS 6.5.5) — the simple-spelling "
            + "producer is NOT a CDI producer and never enters "
            + "producerEvidenceOwners (pre-fix the false inherited "
            + "injection fact emitted through the witness arm); facts: "
            + namesakeFacts);
    Path controlRoot = quarkusRoot("quarkus-k198c/src/main/java");
    write(controlRoot, "demo/Helper198.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper198 { }
        """);
    write(controlRoot, "demo/Widget198.java", """
        package demo;
        public class Widget198 { }
        """);
    write(controlRoot, "demo/Host198.java", """
        package demo;
        import jakarta.enterprise.inject.*;
        import jakarta.inject.Inject;
        public class Host198 {
          public static class Factory {
            @Produces Widget198 make() { return null; }
            @Inject Helper198 helper;
          }
        }
        """);
    SemanticCallFacts controlled = analyze(AnalysisContext.Framework.QUARKUS,
        controlRoot, List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> controlFacts = controlled.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, controlFacts.stream()
            .filter(item -> item.caller().contains("demo.Host198$Factory#helper"))
            .count(),
        "the SAME-SHAPE control with NO foreign namesake stays admitted "
            + "(the wildcard-imported producer enters the evidence set — "
            + "the conjunct is namesake-scoped, never a blanket wildcard "
            + "decline); facts: " + controlFacts);
  }

  /**
   * K199 (#243 round-7 §5.9, 4907176338 + implrev-7 — the $-aware
   * simple name in the receiver drop): a static-nested owner
   * {@code demo.Host199$Kid} rendered its "simple name" as
   * {@code Host199$Kid} (splitting on '.' only), so the legal
   * receiver {@code Kid this} was NOT dropped — the pre-fix arity
   * collision (2-vs-1) skipped the sibling cap and shipped the
   * FALSE DEFINITE ArC's receiver-free descriptor disproves. GREEN:
   * the simple name is the last segment after '.' OR '$' (a
   * this-named leading parameter is ALWAYS a genuine receiver — the
   * name is reserved, JLS 8.4.1 — so the split can never false-drop
   * a formal parameter; the key-identity half is decline-safe by
   * construction, probe-verified). Post-fix the drop caps the
   * retention at POSSIBLE. Residuals (both manifestations receipted
   * in the helper's javadoc): a top-level class literally named
   * Foo$Bar and a nested class whose simple name itself contains
   * '$' miss the drop — follow-up scope, never in-PR.
   */
  @Test
  void k199ReceiverDropIsDollarAware() throws IOException {
    Path root = quarkusRoot("quarkus-k199/src/main/java");
    write(root, "demo/Helper199.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper199 { }
        """);
    write(root, "demo/Base199.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class Base199 {
          @Inject public void init(Helper199 helper) { }
        }
        """);
    write(root, "demo/Host199.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        public class Host199 {
          @ApplicationScoped
          public static class Kid extends Base199 {
            public void init(Kid this, Helper199 helper) { }
          }
        }
        class Side199 { }
        """);

    SemanticCallFacts facts = analyzeVerified(root, new AnalysisContext.BindingCandidateMetadata(
        "demo.Helper199", "demo.Helper199", List.of("demo.Helper199"), List.of(),
        "class", Boolean.TRUE, false, false));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    List<SemanticCallFacts.Fact> baseInit = injections.stream()
        .filter(item -> item.caller().contains("demo.Base199#init"))
        .toList();
    assertEquals(1, baseInit.size(),
        "the base initializer is retained (the nested child's correlation "
            + "abstains in the multi-type file); facts: " + injections);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, baseInit.get(0).certainty(),
        "the $-AWARE simple name (Host199$Kid renders Kid) drops the "
            + "nested child's receiver — post-drop arity 1==1 enters the "
            + "sibling cap and classifies BY-ABSTENTION at POSSIBLE "
            + "(pre-fix the '.'-only split read Host199$Kid, missed the "
            + "drop, read the raw arity 2-vs-1, SKIPPED the cap, and "
            + "shipped the FALSE DEFINITE); facts: " + injections);
  }

  /**
   * K200 (#243 round-8 §8.1, 4907557151 PRIORITY + 4906532061's
   * follow-up 4907570775 — the QUALIFIED receiver, the SAME root
   * cause on both threads, ONE RED/GREEN pair receipting both):
   * receiverDropped dropped only the BARE simple-name spelling, so
   * a legal QUALIFIED receiver — the fully-qualified
   * {@code init(com.demo.Child200f this, Helper200 h)} and the
   * type-qualified {@code init(demo.Child200t this, Helper200 h)}
   * alike — was NOT dropped: the 2-vs-1 arity collision skipped the
   * sibling cap and the FALSE DEFINITE shipped (the R6-receipted
   * contrived arity-half residual, now closed in-PR per the round-2
   * NEC precedent). GREEN: the drop's type conjunct compares the
   * receiver type's LAST SEGMENT after '.' or '$' (whitespace
   * stripped, the §5.9 split composed on BOTH sides) against the
   * declaring type's simple name — a
   * {@code this}-named first parameter is ALWAYS a genuine receiver
   * (the name is reserved, JLS 8.4.1), so the last-segment match
   * can never false-drop a formal parameter. The same form CLOSES
   * both §5.9 $-miss residuals (4907176338's follow-up 4908091543,
   * the AGENTS empirical boundary-probe rule, probed by run): the
   * $-LITERAL top-level owner (Foo$Bar — legal receiver
   * `Foo$Bar this`, both sides render Bar) and the $-BEARING nested
   * simple name (Host200c.Kid$Extra — legal receiver `Kid$Extra
   * this`, both sides render Extra) now drop; the former javadoc
   * receipts are rewritten in the same change. CONTROLS: K188 (the
   * bare spelling) and K199 (the $-nested owner's simple-name
   * receiver) re-green under the same fix. ONE cell carries every
   * arm so M22 is an EXACTLY-ONE kill (§8.6's accounting
   * precedent): reverting the last-segment match reds only this
   * cell — K188's and K199's receivers stay bare-equal and their
   * arms never leave the bare class. ROUND 9 (§11.4, 4914576261):
   * the cell GAINS the GENERIC-receiver arm (Base200g/Child200g —
   * {@code demo.Child200g<T> this}, legal in the generic child per
   * the bot's own javac probe): pre-fix the type-arguments-attached
   * compare missed the drop and the FALSE DEFINITE shipped; GREEN
   * strips the type arguments before the simple-name compare (M32
   * reverts the strip and reds ONLY this arm — the other arms'
   * receivers carry no type arguments). ROUND 9 (§11.6, 4914576244):
   * the K200f receiver's {@code com.demo} spelling was INVALID Java
   * (the fixture's package is demo — javac rejects
   * "package com.demo does not exist", the bot's probe) and is
   * corrected to the legal SPACED {@code demo . Child200f this},
   * keeping the arm distinct from the compact K200t control.
   */
  @Test
  void k200QualifiedReceiverIsDropped() throws IOException {
    Path root = quarkusRoot("quarkus-k200/src/main/java");
    write(root, "demo/Helper200.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper200 { }
        """);
    write(root, "demo/Base200f.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class Base200f {
          @Inject public void init(Helper200 helper) { }
        }
        """);
    write(root, "demo/Child200f.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child200f extends Base200f {
          public void init(demo . Child200f this, Helper200 helper) { }
        }
        class Side200f { }
        """);
    write(root, "demo/Base200t.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class Base200t {
          @Inject public void init(Helper200 helper) { }
        }
        """);
    write(root, "demo/Child200t.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child200t extends Base200t {
          public void init(demo.Child200t this, Helper200 helper) { }
        }
        class Side200t { }
        """);
    write(root, "demo/Base200b.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class Base200b {
          @Inject public void init(Helper200 helper) { }
        }
        """);
    write(root, "demo/Foo$Bar.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        class Foo$Bar extends Base200b {
          public void init(Foo$Bar this, Helper200 helper) { }
        }
        class Side200b { }
        """);
    write(root, "demo/Base200c.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class Base200c {
          @Inject public void init(Helper200 helper) { }
        }
        """);
    write(root, "demo/Host200c.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        public class Host200c {
          @ApplicationScoped
          public static class Kid$Extra extends Base200c {
            public void init(Kid$Extra this, Helper200 helper) { }
          }
        }
        class Side200c { }
        """);
    write(root, "demo/Base200g.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class Base200g {
          @Inject public void init(Helper200 helper) { }
        }
        """);
    write(root, "demo/Child200g.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child200g<T> extends Base200g {
          public void init(demo.Child200g<T> this, Helper200 helper) { }
        }
        class Side200g { }
        """);

    SemanticCallFacts facts = analyzeVerified(root, new AnalysisContext.BindingCandidateMetadata(
        "demo.Helper200", "demo.Helper200", List.of("demo.Helper200"), List.of(),
        "class", Boolean.TRUE, false, false));
    List<SemanticCallFacts.Fact> injections = injectionsFor(facts);
    List<SemanticCallFacts.Fact> fullyQualified = injections.stream()
        .filter(item -> item.caller().contains("demo.Base200f#init"))
        .toList();
    assertEquals(1, fullyQualified.size(),
        "the base initializer is retained (the multi-type child's "
            + "correlation abstains, so the claim never fires); facts: "
            + injections);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, fullyQualified.get(0).certainty(),
        "the SPACED TYPE-QUALIFIED receiver (demo . Child200f this) is "
            + "DROPPED — the last-segment "
            + "match (demo . Child200f renders Child200f) renders the "
            + "child key receiver-free, the claim still declines "
            + "(cross-domain), and the same-name same-post-drop-arity "
            + "sibling cap classifies the retention BY-ABSTENTION "
            + "(pre-fix the qualified spelling was not dropped, the raw "
            + "arity 2-vs-1 collision SKIPPED the cap, and the FALSE "
            + "DEFINITE shipped — 4907557151 + 4907570775; the round-9 "
            + "4914576244 fix corrected the fixture's INVALID "
            + "com.demo spelling — package com.demo does not exist, the "
            + "bot's javac probe — to the legal spaced demo spelling); "
            + "facts: " + injections);
    List<SemanticCallFacts.Fact> typeQualified = injections.stream()
        .filter(item -> item.caller().contains("demo.Base200t#init"))
        .toList();
    assertEquals(1, typeQualified.size(),
        "the type-qualified arm's base initializer is retained; facts: "
            + injections);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, typeQualified.get(0).certainty(),
        "the TYPE-QUALIFIED receiver (demo.Child200t this) is DROPPED "
            + "by the same last-segment match — the bot's second "
            + "spelling on 4907570775, same root cause, same fix; "
            + "facts: " + injections);
    List<SemanticCallFacts.Fact> dollarTop = injections.stream()
        .filter(item -> item.caller().contains("demo.Base200b#init"))
        .toList();
    assertEquals(1, dollarTop.size(),
        "the $-literal arm's base initializer is retained; facts: "
            + injections);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, dollarTop.get(0).certainty(),
        "the $-LITERAL top-level owner (Foo$Bar) drops its own legal "
            + "receiver — both sides render the last segment after '$' "
            + "(Bar == Bar), the post-drop arity 1==1 enters the "
            + "sibling cap, and the retention is BY-ABSTENTION at "
            + "POSSIBLE (the §5.9 residual (i), CLOSED by run under the "
            + "§8.1 last-segment form — 4907176338's follow-up); facts: "
            + injections);
    List<SemanticCallFacts.Fact> dollarNested = injections.stream()
        .filter(item -> item.caller().contains("demo.Base200c#init"))
        .toList();
    assertEquals(1, dollarNested.size(),
        "the $-bearing nested arm's base initializer is retained; "
            + "facts: " + injections);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, dollarNested.get(0).certainty(),
        "the $-BEARING nested simple name (Kid$Extra) drops its own "
            + "legal receiver — both sides render the last segment after "
            + "'$' (Extra == Extra), and the retention is BY-ABSTENTION "
            + "at POSSIBLE (the §5.9 residual (ii), CLOSED by run under "
            + "the §8.1 last-segment form — 4907176338's follow-up); "
            + "facts: " + injections);
    List<SemanticCallFacts.Fact> genericReceiver = injections.stream()
        .filter(item -> item.caller().contains("demo.Base200g#init"))
        .toList();
    assertEquals(1, genericReceiver.size(),
        "the generic-receiver arm's base initializer is retained; facts: "
            + injections);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, genericReceiver.get(0).certainty(),
        "the GENERIC receiver (demo.Child200g<T> this — legal in the "
            + "generic child, the bot's 4914576261 javac probe) is DROPPED "
            + "— the type arguments are STRIPPED before the simple-name "
            + "compare (a fixpoint <[^<>]*> erase over the "
            + "whitespace-stripped spelling), the post-drop arity 1==1 "
            + "enters the sibling cap, and the retention is BY-ABSTENTION "
            + "at POSSIBLE (pre-fix the type-arguments-attached compare "
            + "missed the drop, the raw arity 2-vs-1 collision SKIPPED "
            + "the cap, and the FALSE DEFINITE shipped — 4914576261); "
            + "facts: " + injections);
  }

  /**
   * K195b (#243 round-8 §8.6, 4907176330's follow-up — the
   * born-green GRADE pin, a sanctioned K195-family extension, zero
   * edits to K195's own assertions): K195 pins the
   * qualified-canonical admit's COUNT only, so nothing reds if the
   * guard's qualified arm is silently ALTERED into a weaker grade
   * with the count kept. The pin asserts the fact's GRADE at its
   * named, by-run-documented value (POSSIBLE on the plain-metadata
   * harness — the binding-row-free analyze arm) on the
   * qualified-spelling-under-namesake shape. M26 is the EXEMPTION
   * kill (accounted like M14): killing the guard's qualified arm
   * REMOVAL-direction reds BOTH this pin's grade assertion AND
   * K195's count assertion — both reds are the proof; the pin's
   * MARGINAL value is the ALTERATION direction a count cannot
   * catch.
   */
  @Test
  void k195bQualifiedUnderNamesakeGradePin() throws IOException {
    Path root = quarkusRoot("quarkus-k195b/src/main/java");
    write(root, "demo/Helper195b.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper195b { }
        """);
    write(root, "demo/ShadowI195b.java", """
        package demo;
        public class ShadowI195b {
          public @interface Inject { }
        }
        """);
    write(root, "demo/Base195b.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class Base195b extends ShadowI195b {
          @jakarta.inject.Inject Helper195b qualified;
        }
        """);
    write(root, "demo/Child195b.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child195b extends Base195b { }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = injectionsFor(facts);
    List<SemanticCallFacts.Fact> qualified = injections.stream()
        .filter(item -> item.caller().contains("demo.Base195b#qualified"))
        .toList();
    assertEquals(1, qualified.size(),
        "the qualified canonical admit under the inherited namesake "
            + "(K195's own arm, own root); facts: " + injections);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, qualified.get(0).certainty(),
        "the GRADE pin (born-green at HEAD, red only under the M26 "
            + "kill): the qualified-under-namesake admit's documented "
            + "grade is POSSIBLE on the plain-metadata harness — a "
            + "silent ALTERATION of the guard's qualified arm (count "
            + "kept, grade downgraded) reds this assertion where "
            + "K195's count assertion stays green; facts: " + injections);
  }

  /**
   * K201 (#243 round-8 §8.2, 4907557123 — whitespace tolerance at
   * the PRODUCER ADMIT): the §5.8 walk-local spaced matcher armed
   * only the shadow DECLINE; the walk's final ADMIT still read the
   * compact spelling through the shared cdiProducerAnnotation /
   * importsCdiProducer seams, so a spaced
   * {@code import jakarta . enterprise . inject . * ;} file LOST
   * its genuine producer evidence (decline-direction, but the
   * admit and the decline must read the SAME language). GREEN: the
   * walk gains a LOCAL spaced admit arm enumerating EVERY conjunct
   * the compact admit's arbitration carries — the simple
   * occurrence, the no-single-type-Produces-import conjunct
   * (spaced-tolerant, wildcardIsAdmittingProducerImport), the
   * member shadow, the same-CU TOP-LEVEL shadow, the inherited
   * shadow, the same-package shadow, and the §8.3 static-import
   * conjunct — so a spaced-wildcard file with a same-CU
   * member/top-level Produces namesake admits NOTHING. CONTROLS:
   * the compact arm re-greens; the member, same-package,
   * same-CU-top-level, and spaced-foreign-single-type arms all
   * decline (each names its conjunct's kill-check). Mutation M23:
   * kill the tolerance → the admit arm reds. DIVERGENCE RECEIPT
   * (the plan-review adjudication, §5.5(c)/(d)/(e)): the bot's fix
   * prompt asks to widen the SHARED importsCdiProducer — the
   * closed plan keeps the shared seam untouched (#246 scope) and
   * fixes the walk-local reachable arm only.
   */
  @Test
  void k201SpacedWildcardProducerAdmit() throws IOException {
    // the ADMIT arm: the spaced wildcard + a genuine producer child.
    Path admitRoot = quarkusRoot("quarkus-k201a/src/main/java");
    write(admitRoot, "demo/Helper201.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper201 { }
        """);
    write(admitRoot, "demo/Widget201.java", """
        package demo;
        public class Widget201 { }
        """);
    write(admitRoot, "demo/Host201.java", """
        package demo;
        import jakarta . enterprise . inject . * ;
        import jakarta.inject.Inject;
        public class Host201 {
          public static class Factory {
            @Produces Widget201 make() { return null; }
            @Inject Helper201 helper;
          }
        }
        """);
    SemanticCallFacts admitted = analyze(AnalysisContext.Framework.QUARKUS,
        admitRoot, List.of(metadata("quarkus-cdi-annotations")));
    assertEquals(1, injectionsFor(admitted).stream()
            .filter(item -> item.caller().contains("demo.Host201$Factory#helper"))
            .count(),
        "the SPACED wildcard is equivalent Java (JLS 7.5.2) — the "
            + "walk-local spaced admit arm admits the genuine producer "
            + "evidence (pre-fix the compact-only final admit LOST it); "
            + "facts: " + injectionsFor(admitted));
    // the COMPACT control: same shape, compact spelling.
    Path compactRoot = quarkusRoot("quarkus-k201c/src/main/java");
    write(compactRoot, "demo/Helper201.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper201 { }
        """);
    write(compactRoot, "demo/Widget201.java", """
        package demo;
        public class Widget201 { }
        """);
    write(compactRoot, "demo/Host201.java", """
        package demo;
        import jakarta.enterprise.inject.*;
        import jakarta.inject.Inject;
        public class Host201 {
          public static class Factory {
            @Produces Widget201 make() { return null; }
            @Inject Helper201 helper;
          }
        }
        """);
    SemanticCallFacts compact = analyze(AnalysisContext.Framework.QUARKUS,
        compactRoot, List.of(metadata("quarkus-cdi-annotations")));
    assertEquals(1, injectionsFor(compact).stream()
            .filter(item -> item.caller().contains("demo.Host201$Factory#helper"))
            .count(),
        "the COMPACT control re-greens (the compact admit path is "
            + "unchanged); facts: " + injectionsFor(compact));
    // the MEMBER-shadow control: the spaced admit must NOT bypass
    // the same-CU member namesake (the K190/K143 false-evidence class).
    Path memberRoot = quarkusRoot("quarkus-k201m/src/main/java");
    write(memberRoot, "demo/Helper201.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper201 { }
        """);
    write(memberRoot, "demo/Widget201.java", """
        package demo;
        public class Widget201 { }
        """);
    write(memberRoot, "demo/Host201.java", """
        package demo;
        import jakarta . enterprise . inject . * ;
        import jakarta.inject.Inject;
        public class Host201 {
          public static class Factory {
            @Produces Widget201 make() { return null; }
            @Inject Helper201 helper;
            public @interface Produces { }
          }
        }
        """);
    SemanticCallFacts member = analyze(AnalysisContext.Framework.QUARKUS,
        memberRoot, List.of(metadata("quarkus-cdi-annotations")));
    assertEquals(0, injectionsFor(member).stream()
            .filter(item -> item.caller().contains("demo.Host201$Factory#helper"))
            .count(),
        "the MEMBER-namesake conjunct: a same-CU member @interface "
            + "Produces shadows the on-demand import (JLS 6.4.1) — the "
            + "spaced admit declines (killing this conjunct reds this "
            + "arm); facts: " + injectionsFor(member));
    // the SAME-PACKAGE top-level control (its own root — the
    // one-case-per-root lesson: the namesake shadows every file of
    // the package).
    Path packageRoot = quarkusRoot("quarkus-k201p/src/main/java");
    write(packageRoot, "demo/Helper201.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper201 { }
        """);
    write(packageRoot, "demo/Widget201.java", """
        package demo;
        public class Widget201 { }
        """);
    write(packageRoot, "demo/Produces.java", """
        package demo;
        public @interface Produces { }
        """);
    write(packageRoot, "demo/Host201.java", """
        package demo;
        import jakarta . enterprise . inject . * ;
        import jakarta.inject.Inject;
        public class Host201 {
          public static class Factory {
            @Produces Widget201 make() { return null; }
            @Inject Helper201 helper;
          }
        }
        """);
    SemanticCallFacts packaged = analyze(AnalysisContext.Framework.QUARKUS,
        packageRoot, List.of(metadata("quarkus-cdi-annotations")));
    assertEquals(0, injectionsFor(packaged).stream()
            .filter(item -> item.caller().contains("demo.Host201$Factory#helper"))
            .count(),
        "the SAME-PACKAGE top-level namesake binds the simple spelling "
            + "per JLS 6.5.5 — the spaced admit declines (killing this "
            + "conjunct reds this arm); facts: " + injectionsFor(packaged));
    // the SAME-CU TOP-LEVEL control: the walk-local disjunct's own
    // CU-top conjunct (K143's compact cell rides the SHARED helper's
    // arm and cannot pin it).
    Path cuTopRoot = quarkusRoot("quarkus-k201t/src/main/java");
    write(cuTopRoot, "demo/Helper201.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper201 { }
        """);
    write(cuTopRoot, "demo/Widget201.java", """
        package demo;
        public class Widget201 { }
        """);
    write(cuTopRoot, "demo/Host201.java", """
        package demo;
        import jakarta . enterprise . inject . * ;
        import jakarta.inject.Inject;
        public class Host201 {
          public static class Factory {
            @Produces Widget201 make() { return null; }
            @Inject Helper201 helper;
          }
        }
        @interface Produces { }
        """);
    SemanticCallFacts cuTop = analyze(AnalysisContext.Framework.QUARKUS,
        cuTopRoot, List.of(metadata("quarkus-cdi-annotations")));
    assertEquals(0, injectionsFor(cuTop).stream()
            .filter(item -> item.caller().contains("demo.Host201$Factory#helper"))
            .count(),
        "the SAME-CU TOP-LEVEL namesake shadows the on-demand import "
            + "CU-WIDE (JLS 6.4.1, the weakest declaration form) — the "
            + "spaced admit's walk-local CU-top conjunct declines "
            + "(killing it reds this arm — the §8.2 REV 3 control); "
            + "facts: " + injectionsFor(cuTop));
    // the SPACED FOREIGN SINGLE-TYPE control: the no-single-type
    // conjunct on the spaced path (a compact foreign single-type is
    // caught by the compact path; only this arm discriminates the
    // spaced arm's own conjunct). The @Inject import stays COMPACT:
    // the first draft spelled it spaced, which the Inject machinery
    // correctly declines (the §5.5(e) compact extractImportedNames
    // seam), making the helper fact unreachable and the control
    // KILL-PROOF for the wrong reason — caught by run at the 201d
    // kill (receipted; the R7 K193 kill-proofness-correction class).
    Path spacedSingleRoot = quarkusRoot("quarkus-k201s/src/main/java");
    write(spacedSingleRoot, "other/Produces.java", """
        package other;
        public @interface Produces { }
        """);
    write(spacedSingleRoot, "demo/Helper201.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper201 { }
        """);
    write(spacedSingleRoot, "demo/Widget201.java", """
        package demo;
        public class Widget201 { }
        """);
    write(spacedSingleRoot, "demo/Host201.java", """
        package demo;
        import jakarta . enterprise . inject . * ;
        import jakarta.inject.Inject;
        import other . Produces ;
        public class Host201 {
          public static class Factory {
            @Produces Widget201 make() { return null; }
            @Inject Helper201 helper;
          }
        }
        """);
    SemanticCallFacts spacedSingle = analyze(AnalysisContext.Framework.QUARKUS,
        spacedSingleRoot, List.of(metadata("quarkus-cdi-annotations")));
    assertEquals(0, injectionsFor(spacedSingle).stream()
            .filter(item -> item.caller().contains("demo.Host201$Factory#helper"))
            .count(),
        "the SPACED foreign single-type Produces import beats the "
            + "on-demand import (JLS 6.4.1) — the spaced admit's "
            + "no-single-type conjunct (spaced-tolerant) declines it; "
            + "facts: " + injectionsFor(spacedSingle));
    // the MIXED-SPACING control (round-8 implrev finding 1, the
    // false-DEFINITE vector): a COMPACT wildcard plus a SPACED
    // foreign single-type Produces import — the shared
    // importsCdiProducer's explicitOther arm is COMPACT-only (#246
    // receipt §5.5(c)) so the compact path admitted through its
    // cdiWildcard arm while wildcardIsAdmittingProducerImport's
    // spaced-tolerant regex saw the spaced import, returned false,
    // and DISARMED every walk-local shadow gate — the fabricated
    // producer evidence through the witness arm (probe-verified
    // legal Java). Pre-fix 1 where 0 is required, the RED.
    Path mixedRoot = quarkusRoot("quarkus-k201x/src/main/java");
    write(mixedRoot, "other/Produces.java", """
        package other;
        public @interface Produces { }
        """);
    write(mixedRoot, "demo/Helper201.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper201 { }
        """);
    write(mixedRoot, "demo/Widget201.java", """
        package demo;
        public class Widget201 { }
        """);
    write(mixedRoot, "demo/Host201.java", """
        package demo;
        import jakarta.enterprise.inject.*;
        import jakarta.inject.Inject;
        import other . Produces ;
        public class Host201 {
          public static class Factory {
            @Produces Widget201 make() { return null; }
            @Inject Helper201 helper;
          }
        }
        """);
    SemanticCallFacts mixed = analyze(AnalysisContext.Framework.QUARKUS,
        mixedRoot, List.of(metadata("quarkus-cdi-annotations")));
    assertEquals(0, injectionsFor(mixed).stream()
            .filter(item -> item.caller().contains("demo.Host201$Factory#helper"))
            .count(),
        "the MIXED-SPACING shape: the COMPACT wildcard plus the SPACED "
            + "foreign single-type Produces import — the simple spelling "
            + "binds to the foreign annotation per JLS 6.4.1 and the walk "
            + "must decline (pre-fix the compact-only explicitOther arm "
            + "never saw the spaced import, the compact wildcard kept "
            + "admitting, and the FALSE evidence fact shipped through "
            + "the witness arm); facts: " + injectionsFor(mixed));
    // the UNICODE-IDENTIFIER control (review pass 2, finding 1 — the
    // false-DEFINITE class): a foreign single-type import spelled with
    // a Unicode identifier (`import café.Produces;`, legal Java, JLS
    // 3.8) is invisible to every ASCII-\\w import regex — the shared
    // seams AND the walk-local conjuncts missed it and the compact
    // wildcard admitted a non-CDI producer through the witness arm.
    Path unicodeRoot = quarkusRoot("quarkus-k201y/src/main/java");
    write(unicodeRoot, "café/Produces.java", """
        package café;
        public @interface Produces { }
        """);
    write(unicodeRoot, "demo/Helper201.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper201 { }
        """);
    write(unicodeRoot, "demo/Widget201.java", """
        package demo;
        public class Widget201 { }
        """);
    write(unicodeRoot, "demo/Host201.java", """
        package demo;
        import jakarta.enterprise.inject.*;
        import jakarta.inject.Inject;
        import café.Produces;
        public class Host201 {
          public static class Factory {
            @Produces Widget201 make() { return null; }
            @Inject Helper201 helper;
          }
        }
        """);
    SemanticCallFacts unicode = analyze(AnalysisContext.Framework.QUARKUS,
        unicodeRoot, List.of(metadata("quarkus-cdi-annotations")));
    assertEquals(0, injectionsFor(unicode).stream()
            .filter(item -> item.caller().contains("demo.Host201$Factory#helper"))
            .count(),
        "the UNICODE-IDENTIFIER shape: `import café.Produces;` binds the "
            + "simple spelling per JLS 6.4.1 — the walk-local "
            + "foreign-single-type conjunct must read "
            + "java-identifier-part classes, not ASCII \\\\w (pre-fix the "
            + "ASCII regex missed the import and the compact wildcard "
            + "admitted the non-CDI producer through the witness arm); "
            + "facts: " + injectionsFor(unicode));
  }

  /**
   * K202 (#243 round-8 §8.3, 4907557134 — a single-static-import of
   * a FOREIGN Produces blocks the wildcard admit): JLS 6.4.1/7.5.3
   * — a single-static-import ({@code import static
   * other.Holder202.Produces;}) BEATS the on-demand import for the
   * simple spelling, so a file carrying BOTH the CDI wildcard AND
   * that static import must NOT admit the jakarta producer on the
   * simple spelling. Both import checks ignored the static import,
   * so the FALSE evidence fact shipped (pre-fix 1 where 0 is
   * required, the RED). GREEN: the static-import conjunct folds
   * into the SAME spelling-scoped simple-admit disjunction
   * (wildcard-path-gated: a single-TYPE jakarta Produces import
   * beside a single-static import of the same simple name is a
   * COMPILE CONFLICT, javac-verified — never JLS 6.4.1 shadowing;
   * for every LEGAL input the single-type import binds the simple
   * spelling and keeps admitting, and a foreign single-type
   * declines outright — both suppress the conjunct through
   * wildcardIsAdmittingProducerImport; the round-9 §11.2 citation
   * correction). The
   * regex ANCHORS the final identifier so on-demand static imports
   * ({@code ...Produces.*;}) and member imports
   * ({@code ...Produces.MEMBER;}) never match (JLS 6.4.1: an
   * on-demand static import never shadows); the fixture spells the
   * import against a HOLDER class (a single-static-import imports
   * a MEMBER of a type, JLS 7.5.3 — a top-level @interface is
   * illegal), compile-verified under --release 21 by run. The
   * QUALIFIED control admits (a qualified canonical occurrence is
   * immune to every simple-name shadow). Mutation M24: kill the
   * conjunct → the static arm reds.
   */
  @Test
  void k202StaticForeignProducesImportDeclines() throws IOException {
    // the STATIC-IMPORT arm: the false evidence fact must be 0.
    Path staticRoot = quarkusRoot("quarkus-k202s/src/main/java");
    write(staticRoot, "other/Holder202.java", """
        package other;
        public class Holder202 {
          public @interface Produces { }
        }
        """);
    write(staticRoot, "demo/Helper202.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper202 { }
        """);
    write(staticRoot, "demo/Widget202.java", """
        package demo;
        public class Widget202 { }
        """);
    write(staticRoot, "demo/Host202s.java", """
        package demo;
        import jakarta.enterprise.inject.*;
        import jakarta.inject.Inject;
        import static other.Holder202.Produces;
        public class Host202s {
          public static class Factory {
            @Produces Widget202 make() { return null; }
            @Inject Helper202 helper;
          }
        }
        """);
    SemanticCallFacts staticFacts = analyze(AnalysisContext.Framework.QUARKUS,
        staticRoot, List.of(metadata("quarkus-cdi-annotations")));
    assertEquals(0, injectionsFor(staticFacts).stream()
            .filter(item -> item.caller().contains("demo.Host202s$Factory#helper"))
            .count(),
        "the SINGLE-STATIC-IMPORT of the foreign Produces binds the "
            + "simple spelling (JLS 6.4.1 — it beats the on-demand "
            + "import), so the producer evidence declines and the "
            + "witness arm never fabricates the inherited injection "
            + "(pre-fix both import checks ignored the static import "
            + "and the FALSE evidence fact shipped); facts: "
            + injectionsFor(staticFacts));
    // the QUALIFIED control: the canonical qualified spelling admits.
    Path qualifiedRoot = quarkusRoot("quarkus-k202q/src/main/java");
    write(qualifiedRoot, "other/Holder202.java", """
        package other;
        public class Holder202 {
          public @interface Produces { }
        }
        """);
    write(qualifiedRoot, "demo/Helper202.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper202 { }
        """);
    write(qualifiedRoot, "demo/Widget202.java", """
        package demo;
        public class Widget202 { }
        """);
    write(qualifiedRoot, "demo/Host202q.java", """
        package demo;
        import jakarta.enterprise.inject.*;
        import jakarta.inject.Inject;
        import static other.Holder202.Produces;
        public class Host202q {
          public static class Factory {
            @jakarta.enterprise.inject.Produces Widget202 make() { return null; }
            @Inject Helper202 helper;
          }
        }
        """);
    SemanticCallFacts qualifiedFacts = analyze(AnalysisContext.Framework.QUARKUS,
        qualifiedRoot, List.of(metadata("quarkus-cdi-annotations")));
    assertEquals(1, injectionsFor(qualifiedFacts).stream()
            .filter(item -> item.caller().contains("demo.Host202q$Factory#helper"))
            .count(),
        "the QUALIFIED canonical Produces is immune to every simple-name "
            + "shadow (JLS 6.4.1 binds simple names only) — the producer "
            + "evidence admits and the witness arm keeps the genuine "
            + "injection; facts: " + injectionsFor(qualifiedFacts));
    // the UNICODE-IDENTIFIER control (review pass 2, finding 1): a
    // single-static import through a Unicode-named package/member
    // (`import static café.Holder.Produces;`, legal Java) is invisible
    // to the ASCII-\\w capture class — the conjunct missed it and the
    // wildcard admitted the non-CDI producer.
    Path unicodeStaticRoot = quarkusRoot("quarkus-k202u/src/main/java");
    write(unicodeStaticRoot, "café/Holder.java", """
        package café;
        public class Holder {
          public @interface Produces { }
        }
        """);
    write(unicodeStaticRoot, "demo/Helper202.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper202 { }
        """);
    write(unicodeStaticRoot, "demo/Widget202.java", """
        package demo;
        public class Widget202 { }
        """);
    write(unicodeStaticRoot, "demo/Host202u.java", """
        package demo;
        import jakarta.enterprise.inject.*;
        import jakarta.inject.Inject;
        import static café.Holder.Produces;
        public class Host202u {
          public static class Factory {
            @Produces Widget202 make() { return null; }
            @Inject Helper202 helper;
          }
        }
        """);
    SemanticCallFacts unicodeStatic = analyze(AnalysisContext.Framework.QUARKUS,
        unicodeStaticRoot, List.of(metadata("quarkus-cdi-annotations")));
    assertEquals(0, injectionsFor(unicodeStatic).stream()
            .filter(item -> item.caller().contains("demo.Host202u$Factory#helper"))
            .count(),
        "the UNICODE static-import shape: `import static "
            + "café.Holder.Produces;` binds the simple spelling (JLS "
            + "6.4.1) — the conjunct's capture class must read "
            + "java-identifier-part characters, not ASCII \\\\w (pre-fix "
            + "the regex missed it and the FALSE evidence fact shipped); "
            + "facts: " + injectionsFor(unicodeStatic));
    // the $-MEMBER positive control (round-9 §11.5, 4914576275): a
    // static import of a member literally named `$Produces' does NOT
    // bind the simple spelling — the wildcard admit must survive it.
    Path dollarRoot = quarkusRoot("quarkus-k202d/src/main/java");
    write(dollarRoot, "other/Holder202d.java", """
        package other;
        public class Holder202d {
          public @interface $Produces { }
        }
        """);
    write(dollarRoot, "demo/Helper202.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper202 { }
        """);
    write(dollarRoot, "demo/Widget202.java", """
        package demo;
        public class Widget202 { }
        """);
    write(dollarRoot, "demo/Host202d.java", """
        package demo;
        import jakarta.enterprise.inject.*;
        import jakarta.inject.Inject;
        import static other.Holder202d.$Produces;
        public class Host202d {
          public static class Factory {
            @Produces Widget202 make() { return null; }
            @Inject Helper202 helper;
          }
        }
        """);
    SemanticCallFacts dollar = analyze(AnalysisContext.Framework.QUARKUS,
        dollarRoot, List.of(metadata("quarkus-cdi-annotations")));
    assertEquals(1, injectionsFor(dollar).stream()
            .filter(item -> item.caller().contains("demo.Host202d$Factory#helper"))
            .count(),
        "the $-MEMBER import (`import static other.Holder202d.$Produces;`) "
            + "imports a member NAMED `$Produces' WITHOUT binding the "
            + "simple spelling (JLS 6.4.1) — the matcher must require a "
            + "dot before the COMPLETE final identifier, so the wildcard "
            + "admit survives and the genuine producer evidence stays "
            + "(pre-fix the `$'-accepting capture class vetoed the import "
            + "and the fact was LOST — 4914576275); facts: "
            + injectionsFor(dollar));
  }

  /**
   * K203 (#243 round-8 §8.4, 4907557144 — the INJECT gate's
   * static-import leg): a single-static-import of a foreign Inject
   * ({@code import static other.Holder203.Inject;} plus the
   * wildcard) binds the simple spelling, yet the wildcard leg's
   * clause set did not cover it — singleTypeInjectImportPresent
   * matches only the {@code import <segments>.Inject;} form and
   * the static keyword escaped every clause, so the plain
   * {@code @Inject} on a witnessed base emitted the FALSE
   * inherited fact (pre-fix 1 where 0 is required, the RED).
   * GREEN: the wildcard leg gains the static-import conjunct (the
   * §8.3 anchored, holder-legality-aware regex form over
   * 'Inject'), declining ONLY when the static import actually
   * BINDS the simple name — an on-demand static import
   * ({@code import static other.Inject.*;}) never shadows per JLS
   * 6.4.1 and a jakarta-qualified occurrence is immune (the §5.2
   * pre-gate control). DIVERGENCE RECEIPT (round-9 §11.9,
   * 4914638912 — the bot's own correction folded): the bot's
   * suggested optional-`static` broadening of clause (c) was
   * formerly receipted here as declining the on-demand static
   * import — FALSE: that regex requires only whitespace and `;`
   * after `Inject`, so it does NOT match
   * {@code import static other.Inject.*;} either. The closed
   * plan's conjunct form remains the chosen shape for its
   * JLS-6.4.1-precise walk-local placement and its
   * member-import anchoring, not for excluding the on-demand
   * form. Mutation M25: kill the
   * conjunct → the static arm reds.
   */
  @Test
  void k203StaticForeignInjectImportDeclines() throws IOException {
    // the STATIC-IMPORT arm: the false inherited fact must be 0.
    Path staticRoot = quarkusRoot("quarkus-k203s/src/main/java");
    write(staticRoot, "other/Holder203.java", """
        package other;
        public class Holder203 {
          public @interface Inject { }
        }
        """);
    write(staticRoot, "demo/Helper203.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper203 { }
        """);
    write(staticRoot, "demo/Base203s.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta . inject . * ;
        import static other.Holder203.Inject;
        @ApplicationScoped
        public abstract class Base203s {
          @Inject Helper203 foreign;
        }
        """);
    write(staticRoot, "demo/Child203s.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child203s extends Base203s { }
        """);
    SemanticCallFacts staticFacts = analyze(AnalysisContext.Framework.QUARKUS,
        staticRoot, List.of(metadata("quarkus-cdi-annotations")));
    assertEquals(0, injectionsFor(staticFacts).stream()
            .filter(item -> item.caller().contains("demo.Base203s#foreign"))
            .count(),
        "the SINGLE-STATIC-IMPORT of the foreign Inject binds the "
            + "simple spelling (JLS 6.4.1) — the wildcard leg declines "
            + "and the FALSE inherited fact never emits (pre-fix every "
            + "clause passed: the clause-(a) matcher is already "
            + "whitespace-tolerant and the static keyword escaped "
            + "clause (c)); facts: " + injectionsFor(staticFacts));
    // the QUALIFIED control: the canonical qualified spelling admits
    // through the §5.2 pre-gate.
    Path qualifiedRoot = quarkusRoot("quarkus-k203q/src/main/java");
    write(qualifiedRoot, "other/Holder203.java", """
        package other;
        public class Holder203 {
          public @interface Inject { }
        }
        """);
    write(qualifiedRoot, "demo/Helper203.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper203 { }
        """);
    write(qualifiedRoot, "demo/Base203q.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta . inject . * ;
        import static other.Holder203.Inject;
        @ApplicationScoped
        public abstract class Base203q {
          @jakarta.inject.Inject Helper203 qualified;
        }
        """);
    write(qualifiedRoot, "demo/Child203q.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child203q extends Base203q { }
        """);
    SemanticCallFacts qualifiedFacts = analyze(AnalysisContext.Framework.QUARKUS,
        qualifiedRoot, List.of(metadata("quarkus-cdi-annotations")));
    assertEquals(1, injectionsFor(qualifiedFacts).stream()
            .filter(item -> item.caller().contains("demo.Base203q#qualified"))
            .count(),
        "the QUALIFIED canonical Inject is immune to every simple-name "
            + "shadow — the pre-namesake qualified-canonical test admits "
            + "it (the K195 control's arm on the static-import shape); "
            + "facts: " + injectionsFor(qualifiedFacts));
    // the UNICODE-IDENTIFIER controls (review pass 2, finding 1 — the
    // Inject legs of the same class): a single-static import through a
    // Unicode-named holder and a Unicode single-type foreign Inject
    // import are both invisible to the ASCII-\\w regexes — clause (c)
    // and the static conjunct missed them and the wildcard leg
    // admitted the false inherited fact.
    Path unicodeStaticRoot = quarkusRoot("quarkus-k203u/src/main/java");
    write(unicodeStaticRoot, "café/Holder.java", """
        package café;
        public class Holder {
          public @interface Inject { }
        }
        """);
    write(unicodeStaticRoot, "demo/Helper203.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper203 { }
        """);
    write(unicodeStaticRoot, "demo/Base203u.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.*;
        import static café.Holder.Inject;
        @ApplicationScoped
        public abstract class Base203u {
          @Inject Helper203 foreign;
        }
        """);
    write(unicodeStaticRoot, "demo/Child203u.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child203u extends Base203u { }
        """);
    SemanticCallFacts unicodeStatic = analyze(AnalysisContext.Framework.QUARKUS,
        unicodeStaticRoot, List.of(metadata("quarkus-cdi-annotations")));
    assertEquals(0, injectionsFor(unicodeStatic).stream()
            .filter(item -> item.caller().contains("demo.Base203u#foreign"))
            .count(),
        "the UNICODE static-import shape: `import static "
            + "café.Holder.Inject;` binds the simple spelling (JLS 6.4.1) "
            + "— the static conjunct's capture class must read "
            + "java-identifier-part characters (pre-fix the ASCII regex "
            + "missed it and the FALSE inherited fact emitted); facts: "
            + injectionsFor(unicodeStatic));
    Path unicodeSingleRoot = quarkusRoot("quarkus-k203v/src/main/java");
    write(unicodeSingleRoot, "café/Inject.java", """
        package café;
        public @interface Inject { }
        """);
    write(unicodeSingleRoot, "demo/Helper203.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper203 { }
        """);
    write(unicodeSingleRoot, "demo/Base203v.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.*;
        import café.Inject;
        @ApplicationScoped
        public abstract class Base203v {
          @Inject Helper203 foreign;
        }
        """);
    write(unicodeSingleRoot, "demo/Child203v.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child203v extends Base203v { }
        """);
    SemanticCallFacts unicodeSingle = analyze(AnalysisContext.Framework.QUARKUS,
        unicodeSingleRoot, List.of(metadata("quarkus-cdi-annotations")));
    assertEquals(0, injectionsFor(unicodeSingle).stream()
            .filter(item -> item.caller().contains("demo.Base203v#foreign"))
            .count(),
        "the UNICODE single-type shape: `import café.Inject;` binds the "
            + "simple spelling and beats the wildcard (JLS 6.4.1) — "
            + "clause (c)'s matcher must read java-identifier-part "
            + "characters (pre-fix the ASCII regex missed it, every "
            + "other clause passed, and the FALSE inherited fact "
            + "emitted); facts: " + injectionsFor(unicodeSingle));
    // the $-MEMBER positive control (round-9 §11.5, 4914576275): a
    // static import of a member literally named `$Inject' does NOT
    // bind the simple spelling — the wildcard admit must survive it.
    Path dollarRoot = quarkusRoot("quarkus-k203d/src/main/java");
    write(dollarRoot, "other/Holder203d.java", """
        package other;
        public class Holder203d {
          public @interface $Inject { }
        }
        """);
    write(dollarRoot, "demo/Helper203.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper203 { }
        """);
    write(dollarRoot, "demo/Base203d.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta . inject . * ;
        import static other.Holder203d.$Inject;
        @ApplicationScoped
        public abstract class Base203d {
          @Inject Helper203 foreign;
        }
        """);
    write(dollarRoot, "demo/Child203d.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child203d extends Base203d { }
        """);
    SemanticCallFacts dollar = analyze(AnalysisContext.Framework.QUARKUS,
        dollarRoot, List.of(metadata("quarkus-cdi-annotations")));
    assertEquals(1, injectionsFor(dollar).stream()
            .filter(item -> item.caller().contains("demo.Base203d#foreign"))
            .count(),
        "the $-MEMBER import (`import static other.Holder203d.$Inject;`) "
            + "imports a member NAMED `$Inject' WITHOUT binding the "
            + "simple spelling (JLS 6.4.1) — the matcher must require a "
            + "dot before the COMPLETE final identifier, so the wildcard "
            + "leg admits the genuine inherited fact (pre-fix the "
            + "`$'-accepting capture class vetoed the import and the "
            + "fact was LOST — 4914576275); facts: " + injectionsFor(dollar));
  }

  /**
   * K204 (#243 round-9 §11.1, 4914576221 MAJOR — the
   * truncated-occurrence class): TextLayer09's occurrence regex
   * ended at {@code \b}, which FIRES at the `$' junction, so
   * {@code @Produces$Other} matched as {@code @Produces} (and
   * {@code @Inject$Other} as {@code @Inject}; the R8c Unicode-tail
   * class rides the same seam). An otherwise unscoped static
   * Factory entered {@code producerEvidenceOwners} on the phantom
   * producer and its genuine {@code @jakarta.inject.Inject} field
   * gained a FALSE injection fact (the false-DEFINITE class); on
   * the Inject side the plain {@code @Inject$Other} field minted
   * through the brand-blind mint and admitted through the wildcard
   * leg's simple-occurrence conjunct on a witnessed base. GREEN:
   * the regex tail becomes a COMPLETE-Java-identifier boundary
   * ({@code (?![\p{javaJavaIdentifierPart}])}) — the SEAM fix every
   * named consumer flows through (the compact producer check, the
   * canonical Inject checks, the walk-local spaced admit, the
   * mint). Mutation M29: revert the tail to {@code \b} → this cell
   * reds (both arms).
   */
  @Test
  void k204TruncatedAnnotationIdentifiersRejected() throws IOException {
    // the PRODUCER arm: the phantom `@Produces$Other' producer must
    // not enter the evidence set — 0 facts (pre-fix 1, the RED).
    Path root = quarkusRoot("quarkus-k204/src/main/java");
    write(root, "demo/Helper204.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper204 { }
        """);
    write(root, "demo/Widget204.java", """
        package demo;
        public class Widget204 { }
        """);
    write(root, "demo/Host204.java", """
        package demo;
        import jakarta . enterprise . inject . * ;
        import jakarta.inject.Inject;
        public class Host204 {
          public @interface Produces$Other { }
          public static class Factory {
            @Produces$Other Widget204 make() { return null; }
            @Inject Helper204 helper;
          }
        }
        """);
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS,
        root, List.of(metadata("quarkus-cdi-annotations")));
    assertEquals(0, injectionsFor(facts).stream()
            .filter(item -> item.caller().contains("demo.Host204$Factory#helper"))
            .count(),
        "the $-TAILED annotation `@Produces$Other' is a DIFFERENT "
            + "annotation — the truncated occurrence must not read it "
            + "as `@Produces', so the Factory never enters "
            + "producerEvidenceOwners and the FALSE evidence fact "
            + "never emits (pre-fix the \\b-terminated match fired at "
            + "the `$' junction and the false fact shipped — "
            + "4914576221); facts: " + injectionsFor(facts));
    // the INJECT arm: the plain `@Inject$Other' field on a witnessed
    // base must mint/admit NOTHING — 0 facts (pre-fix 1, the RED).
    Path injectRoot = quarkusRoot("quarkus-k204i/src/main/java");
    write(injectRoot, "demo/Helper204.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper204 { }
        """);
    write(injectRoot, "demo/Base204.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.*;
        @ApplicationScoped
        public abstract class Base204 {
          public @interface Inject$Other { }
          @Inject$Other Helper204 other;
          @Inject Helper204 canonical;
        }
        """);
    write(injectRoot, "demo/Child204.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child204 extends Base204 { }
        """);
    SemanticCallFacts injectFacts = analyze(AnalysisContext.Framework.QUARKUS,
        injectRoot, List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injectInjections = injectFacts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(0, injectInjections.stream()
            .filter(item -> item.caller().contains("demo.Base204#other"))
            .count(),
        "the $-TAILED annotation `@Inject$Other' is a DIFFERENT "
            + "annotation — the truncated occurrence must not mint or "
            + "admit the field (pre-fix the brand-blind mint matched "
            + "the truncated `@Inject' and the wildcard leg's "
            + "simple-occurrence conjunct admitted it on the "
            + "witnessed base — the FALSE inherited fact, 4914576221); "
            + "facts: " + injectInjections);
    assertEquals(1, injectInjections.stream()
            .filter(item -> item.caller().contains("demo.Base204#canonical"))
            .count(),
        "the GENUINE plain @Inject under the same wildcard import "
            + "still admits (the K191/K197 admit arm re-green — the "
            + "complete-identifier boundary keeps every genuine "
            + "spelling); facts: " + injectInjections);
  }

  /**
   * K205 (#243 round-9 §11.2, 4914576207 — a CANONICAL single-type
   * import must not negate the spaced admit): a file carrying the
   * SPACED wildcard AND the SPACED canonical single-type
   * {@code import jakarta . enterprise . inject . Produces ;}
   * declined BOTH arms (wildcardIsAdmittingProducerImport returned
   * false on the canonical single-type import, and the compact
   * seams missed both spellings) — the genuine producer was LOST
   * (pre-fix 0 where 1 is required, the RED). GREEN: the walk-local
   * spaced admit admits on EITHER import path — the wildcard-only
   * path keeps its five-shadow conjunct set; the canonical
   * single-type path carries the shadows that beat a single-type
   * import (member, same-CU top-level, inherited) and skips the
   * same-package and single-static shadows (the import binds the
   * simple spelling to the same canonical annotation). The INJECT
   * transpose (the AGENTS class-closure rule) is pinned by K205b
   * (with wildcard) and K205c (wildcard-free): the wildcard Inject
   * leg's clause (c) declined on the canonical single-type import
   * while the compact single-type arm missed the spaced spelling —
   * the plain @Inject was lost either way. Mutation M30: kill the
   * single-type spaced paths (both files) → K205/K205b/K205c red.
   */
  @Test
  void k205CanonicalSingleTypeImportPreservesAdmission() throws IOException {
    // the PRODUCER arm: both canonical imports SPACED — the genuine
    // producer evidence must survive (pre-fix 0, the RED).
    Path root = quarkusRoot("quarkus-k205a/src/main/java");
    write(root, "demo/Helper205.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper205 { }
        """);
    write(root, "demo/Widget205.java", """
        package demo;
        public class Widget205 { }
        """);
    write(root, "demo/Host205.java", """
        package demo;
        import jakarta . enterprise . inject . * ;
        import jakarta . enterprise . inject . Produces ;
        import jakarta.inject.Inject;
        public class Host205 {
          public static class Factory {
            @Produces Widget205 make() { return null; }
            @Inject Helper205 helper;
          }
        }
        """);
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS,
        root, List.of(metadata("quarkus-cdi-annotations")));
    assertEquals(1, injectionsFor(facts).stream()
            .filter(item -> item.caller().contains("demo.Host205$Factory#helper"))
            .count(),
        "the CANONICAL single-type import ADMITS (JLS 6.4.1 — it "
            + "binds the simple spelling to the same canonical "
            + "annotation): a file carrying the spaced wildcard AND "
            + "the spaced canonical single-type Produces import must "
            + "keep its genuine producer evidence (pre-fix BOTH arms "
            + "declined and the fact was LOST — 4914576207, the "
            + "receipted round-8 implrev-7 residual); facts: "
            + injectionsFor(facts));
    // the MEMBER-namesake control: the single-type path must NOT
    // bypass the same-CU member shadow (0 both sides; killing the
    // member conjunct on the single-type path reds it).
    Path memberRoot = quarkusRoot("quarkus-k205m/src/main/java");
    write(memberRoot, "demo/Helper205.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper205 { }
        """);
    write(memberRoot, "demo/Widget205.java", """
        package demo;
        public class Widget205 { }
        """);
    write(memberRoot, "demo/Host205.java", """
        package demo;
        import jakarta . enterprise . inject . * ;
        import jakarta . enterprise . inject . Produces ;
        import jakarta.inject.Inject;
        public class Host205 {
          public static class Factory {
            @Produces Widget205 make() { return null; }
            @Inject Helper205 helper;
            public @interface Produces { }
          }
        }
        """);
    SemanticCallFacts member = analyze(AnalysisContext.Framework.QUARKUS,
        memberRoot, List.of(metadata("quarkus-cdi-annotations")));
    assertEquals(0, injectionsFor(member).stream()
            .filter(item -> item.caller().contains("demo.Host205$Factory#helper"))
            .count(),
        "the MEMBER-namesake conjunct on the single-type path: a "
            + "same-CU member @interface Produces shadows the "
            + "single-type import (JLS 6.4.1) — the admit declines "
            + "(killing this conjunct reds this arm); facts: "
            + injectionsFor(member));
    // the WILDCARD-FREE producer control: the spaced canonical
    // single-type import ALONE admits.
    Path singleRoot = quarkusRoot("quarkus-k205s/src/main/java");
    write(singleRoot, "demo/Helper205.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper205 { }
        """);
    write(singleRoot, "demo/Widget205.java", """
        package demo;
        public class Widget205 { }
        """);
    write(singleRoot, "demo/Host205.java", """
        package demo;
        import jakarta . enterprise . inject . Produces ;
        import jakarta.inject.Inject;
        public class Host205 {
          public static class Factory {
            @Produces Widget205 make() { return null; }
            @Inject Helper205 helper;
          }
        }
        """);
    SemanticCallFacts single = analyze(AnalysisContext.Framework.QUARKUS,
        singleRoot, List.of(metadata("quarkus-cdi-annotations")));
    assertEquals(1, injectionsFor(single).stream()
            .filter(item -> item.caller().contains("demo.Host205$Factory#helper"))
            .count(),
        "the SPACED canonical single-type import ALONE admits — the "
            + "import binds the simple spelling (JLS 6.4.1); the "
            + "§5.5(e) decline residual on the walk's own arm closes "
            + "(pre-fix the compact-only seams missed the spelling "
            + "and the fact was LOST); facts: " + injectionsFor(single));
  }

  /**
   * K205b/K205c (#243 round-9 §11.2 — the INJECT transpose of
   * 4914576207, the AGENTS class-closure rule): the wildcard
   * Inject leg's clause (c) declines on ANY single-type Inject
   * import, and the compact single-type arm misses the SPACED
   * spelling — so a witnessed base with the spaced wildcard plus
   * the spaced canonical single-type
   * {@code import jakarta . inject . Inject ;} (K205b), or the
   * spaced canonical single-type ALONE (K205c), LOST the plain
   * @Inject fact. GREEN: a walk-local leg in
   * directCanonicalInjectAbsent, BELOW the inherited-namesake gate,
   * admits the simple spelling when a canonical single-type Inject
   * import of ANY spelling is present (no foreign single-type) and
   * the member shadow is absent — the compact single-type arm's
   * own conjunct set. The leg does not require the wildcard (the
   * single-type import alone binds). Mutation M30 rides K205.
   */
  @Test
  void k205bSpacedCanonicalSingleTypeInjectAdmits() throws IOException {
    // WITH wildcard (K205b): pre-fix 0, the RED.
    Path root = quarkusRoot("quarkus-k205b/src/main/java");
    write(root, "demo/Helper205b.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper205b { }
        """);
    write(root, "demo/Base205b.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta . inject . * ;
        import jakarta . inject . Inject ;
        @ApplicationScoped
        public abstract class Base205b {
          @Inject Helper205b admit;
        }
        """);
    write(root, "demo/Child205b.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child205b extends Base205b { }
        """);
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.Base205b#admit"))
            .count(),
        "the SPACED wildcard + the SPACED canonical single-type Inject "
            + "import: the import binds the simple spelling to the "
            + "canonical annotation (JLS 6.4.1) — the plain @Inject "
            + "admits (pre-fix clause (c) declined the wildcard leg "
            + "and the compact single-type arm missed the spelling — "
            + "the fact was LOST either way); facts: " + injections);
    // WILDCARD-FREE (K205c): pre-fix 0, the RED.
    Path singleRoot = quarkusRoot("quarkus-k205c/src/main/java");
    write(singleRoot, "demo/Helper205b.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper205b { }
        """);
    write(singleRoot, "demo/Base205b.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta . inject . Inject ;
        @ApplicationScoped
        public abstract class Base205b {
          @Inject Helper205b admit;
        }
        """);
    write(singleRoot, "demo/Child205b.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child205b extends Base205b { }
        """);
    SemanticCallFacts single = analyze(AnalysisContext.Framework.QUARKUS, singleRoot,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> singleInjections = single.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, singleInjections.stream()
            .filter(item -> item.caller().contains("demo.Base205b#admit"))
            .count(),
        "the SPACED canonical single-type Inject import ALONE admits — "
            + "the import binds the simple spelling (JLS 6.4.1); the "
            + "§5.5(e) decline residual on the THIS-PR arm closes "
            + "(pre-fix the compact-only seams missed the spelling); "
            + "facts: " + singleInjections);
  }

  /**
   * K206 (#243 round-9 §11.3, 4914576232 — an imported FIELD named
   * Inject/Produces is not an annotation-type shadow): JLS 6.4.2 —
   * fields and types are DIFFERENT namespaces; a single-static
   * import of a FIELD ({@code import static
   * other.Constants206.Inject;}) never shadows the annotation
   * type, yet the conjunct vetoed it and the genuine fact was
   * LOST (pre-fix 0 where 1 is required, the RED). GREEN: the
   * shared helper resolves the imported member's NAMESPACE before
   * rejecting — the veto is lifted ONLY when the holder is
   * provably type-clean (resolves via the selected files, its
   * header carries NO extends AND NO implements clause — the
   * plan-review BLOCKER fold: an INHERITED member type must never
   * false-lift — and it declares no own member TYPE named the
   * simple name). The BLOCKER-pin control (Derived206 extends a
   * base declaring {@code @interface Inject}) is green BOTH sides
   * by construction. Mutation M31: kill the resolution (always
   * veto) → the two main arms red.
   */
  @Test
  void k206StaticFieldImportDoesNotShadow() throws IOException {
    // the INJECT arm: pre-fix 0, the RED.
    Path root = quarkusRoot("quarkus-k206a/src/main/java");
    write(root, "other/Constants206.java", """
        package other;
        public class Constants206 {
          public static final int Inject = 1;
        }
        """);
    write(root, "demo/Helper206.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper206 { }
        """);
    write(root, "demo/Base206.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.*;
        import static other.Constants206.Inject;
        @ApplicationScoped
        public abstract class Base206 {
          @Inject Helper206 foreign;
        }
        """);
    write(root, "demo/Child206.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child206 extends Base206 { }
        """);
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.Base206#foreign"))
            .count(),
        "the STATIC-IMPORTED FIELD named Inject lives in the FIELD "
            + "namespace (JLS 6.4.2) — it never shadows the annotation "
            + "type, and the plain @Inject under the wildcard still "
            + "binds jakarta (the bot's javac probe) — the genuine "
            + "inherited fact admits (pre-fix the namespace-blind veto "
            + "declined it — 4914576232); facts: " + injections);
    // the PRODUCES arm: pre-fix 0, the RED.
    Path producerRoot = quarkusRoot("quarkus-k206p/src/main/java");
    write(producerRoot, "other/Constants206.java", """
        package other;
        public class Constants206 {
          public static final int Produces = 2;
        }
        """);
    write(producerRoot, "demo/Helper206.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper206 { }
        """);
    write(producerRoot, "demo/Widget206.java", """
        package demo;
        public class Widget206 { }
        """);
    write(producerRoot, "demo/Host206.java", """
        package demo;
        import jakarta . enterprise . inject . * ;
        import jakarta.inject.Inject;
        import static other.Constants206.Produces;
        public class Host206 {
          public static class Factory {
            @Produces Widget206 make() { return null; }
            @Inject Helper206 helper;
          }
        }
        """);
    SemanticCallFacts producer = analyze(AnalysisContext.Framework.QUARKUS,
        producerRoot, List.of(metadata("quarkus-cdi-annotations")));
    assertEquals(1, injectionsFor(producer).stream()
            .filter(item -> item.caller().contains("demo.Host206$Factory#helper"))
            .count(),
        "the STATIC-IMPORTED FIELD named Produces never shadows the "
            + "annotation type — the wildcard admit survives and the "
            + "genuine producer evidence keeps the fact (pre-fix the "
            + "veto removed it — 4914576232); facts: "
            + injectionsFor(producer));
    // the BLOCKER-pin control (the plan-review fold): the INHERITED
    // member type — green BOTH sides by construction (pre-fix the
    // regex veto fires; post-fix the holder's extends clause trips
    // condition (2) and the veto stands; M31 always-vetoes too).
    Path inheritedRoot = quarkusRoot("quarkus-k206i/src/main/java");
    write(inheritedRoot, "other/Base206i.java", """
        package other;
        public class Base206i {
          public @interface Inject { }
        }
        """);
    write(inheritedRoot, "other/Derived206.java", """
        package other;
        public class Derived206 extends Base206i { }
        """);
    write(inheritedRoot, "demo/Helper206.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper206 { }
        """);
    write(inheritedRoot, "demo/Base206.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.*;
        import static other.Derived206.Inject;
        @ApplicationScoped
        public abstract class Base206 {
          @Inject Helper206 foreign;
        }
        """);
    write(inheritedRoot, "demo/Child206.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child206 extends Base206 { }
        """);
    SemanticCallFacts inherited = analyze(AnalysisContext.Framework.QUARKUS,
        inheritedRoot, List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> inheritedInjections = inherited.frameworkFacts()
        .stream().filter(item -> item.relationshipType()
            .equals("dependency_injection")).toList();
    assertEquals(0, inheritedInjections.stream()
            .filter(item -> item.caller().contains("demo.Base206#foreign"))
            .count(),
        "the INHERITED member type (`import static other.Derived206.Inject;' "
            + "— Derived206 extends a base declaring @interface Inject, "
            + "probe-verified compilable) DOES bind the simple type name "
            + "(JLS 6.4.1) — the veto STANDS and the FALSE jakarta "
            + "inherited fact never emits, on BOTH sides of the fix (the "
            + "plan-review BLOCKER pin: the lift requires the holder's "
            + "header to carry NO extends clause); facts: "
            + inheritedInjections);
  }

  /**
   * K207 (#243 round-10 §14.1, 4917185116 — member-type ACCESSIBILITY
   * in the static-import namespace resolution, the accessibility half
   * of the §11.3 class; K206 was the namespace half): if the holder
   * declares a PUBLIC FIELD and a PRIVATE member type both named
   * Inject (legal — different namespaces, JLS 6.4.2), a cross-package
   * {@code import static p.Holder.Inject;} imports the FIELD only —
   * the private type is not accessible (JLS 6.6), and the bot's
   * standalone Java 17 probe confirms {@code @Inject} still resolves
   * to jakarta under the wildcard. The round-9 check treated the
   * private type as importable and vetoed the genuine fact (pre-fix 0
   * where 1 is required, the RED). GREEN: the member-type bind check
   * composes the isInheritedIntoPackage accessibility form (the
   * K39/K40 precedent) — SAME-FILE veto FIRST (the plan-review
   * composition fold: a same-CU shape never reaches the private
   * branch), then private-from-another-file lifts, public/protected
   * veto, package-private vetoes iff the importing file's package
   * equals the holder's. Mutation M35: kill the accessibility
   * conjunct → the main arms red (the run-observed red is the Inject
   * arm; the Produces arm and the controls behind it are
   * kill-attributed, the round-9 receipt-why discipline).
   */
  @Test
  void k207InaccessibleMemberTypeDoesNotShadow() throws IOException {
    // the INJECT arm: pre-fix 0, the run-observed RED.
    Path root = quarkusRoot("quarkus-k207a/src/main/java");
    write(root, "other/Holder207.java", """
        package other;
        public class Holder207 {
          public static int Inject = 1;
          private @interface Inject { }
        }
        """);
    write(root, "demo/Helper207.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper207 { }
        """);
    write(root, "demo/Base207.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.*;
        import static other.Holder207.Inject;
        @ApplicationScoped
        public abstract class Base207 {
          @Inject Helper207 foreign;
        }
        """);
    write(root, "demo/Child207.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child207 extends Base207 { }
        """);
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.Base207#foreign"))
            .count(),
        "the PRIVATE member type is not importable cross-package (JLS 6.6) "
            + "— the static import binds the public FIELD, the plain "
            + "@Inject under the wildcard still binds jakarta (the bot's "
            + "javac probe), and the genuine inherited fact admits "
            + "(pre-fix the accessibility-blind member-type check vetoed "
            + "it — 4917185116); facts: " + injections);
    // the PRODUCES arm (kill-attributed red): the holder shape with a
    // field named Produces — the producer-owner evidence must survive.
    Path producerRoot = quarkusRoot("quarkus-k207p/src/main/java");
    write(producerRoot, "other/Holder207p.java", """
        package other;
        public class Holder207p {
          public static int Produces = 2;
          private @interface Produces { }
        }
        """);
    write(producerRoot, "demo/Helper207.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper207 { }
        """);
    write(producerRoot, "demo/Widget207.java", """
        package demo;
        public class Widget207 { }
        """);
    write(producerRoot, "demo/Host207.java", """
        package demo;
        import jakarta . enterprise . inject . * ;
        import jakarta.inject.Inject;
        import static other.Holder207p.Produces;
        public class Host207 {
          public static class Factory {
            @Produces Widget207 make() { return null; }
            @Inject Helper207 helper;
          }
        }
        """);
    SemanticCallFacts producer = analyze(AnalysisContext.Framework.QUARKUS,
        producerRoot, List.of(metadata("quarkus-cdi-annotations")));
    assertEquals(1, injectionsFor(producer).stream()
            .filter(item -> item.caller().contains("demo.Host207$Factory#helper"))
            .count(),
        "the PRIVATE member type named Produces is not importable — the "
            + "static import binds the FIELD, the wildcard admit survives, "
            + "and the genuine producer evidence keeps the fact (pre-fix "
            + "the veto removed it — 4917185116); facts: "
            + injectionsFor(producer));
    // the CROSS-PACKAGE package-private control (the plan-review REV 2
    // fold — the open four-outcome cell): a package-private member
    // type beside the field LIFTS cross-package (the import binds the
    // field; the type is inaccessible outside the holder's package).
    Path crossRoot = quarkusRoot("quarkus-k207x/src/main/java");
    write(crossRoot, "other/Holder207x.java", """
        package other;
        public class Holder207x {
          public static int Inject = 3;
          @interface Inject { }
        }
        """);
    write(crossRoot, "demo/Helper207.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper207 { }
        """);
    write(crossRoot, "demo/Base207.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.*;
        import static other.Holder207x.Inject;
        @ApplicationScoped
        public abstract class Base207 {
          @Inject Helper207 foreign;
        }
        """);
    write(crossRoot, "demo/Child207.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child207 extends Base207 { }
        """);
    SemanticCallFacts cross = analyze(AnalysisContext.Framework.QUARKUS, crossRoot,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> crossInjections = cross.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, crossInjections.stream()
            .filter(item -> item.caller().contains("demo.Base207#foreign"))
            .count(),
        "the PACKAGE-PRIVATE member type is inaccessible from demo "
            + "(JLS 6.6) — the import binds the field and the genuine "
            + "jakarta fact admits (the package-equality code path's own "
            + "pin; pre-fix the veto fired — the plan-review REV 2 "
            + "control); facts: " + crossInjections);
    // the SAME-PACKAGE package-private control: the veto STANDS (0 both
    // sides).
    Path sameRoot = quarkusRoot("quarkus-k207s/src/main/java");
    write(sameRoot, "demo/Holder207s.java", """
        package demo;
        public class Holder207s {
          public static int Inject = 4;
          @interface Inject { }
        }
        """);
    write(sameRoot, "demo/Helper207.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper207 { }
        """);
    write(sameRoot, "demo/Base207.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.*;
        import static demo.Holder207s.Inject;
        @ApplicationScoped
        public abstract class Base207 {
          @Inject Helper207 foreign;
        }
        """);
    write(sameRoot, "demo/Child207.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child207 extends Base207 { }
        """);
    SemanticCallFacts same = analyze(AnalysisContext.Framework.QUARKUS, sameRoot,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> sameInjections = same.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(0, sameInjections.stream()
            .filter(item -> item.caller().contains("demo.Base207#foreign"))
            .count(),
        "the SAME-PACKAGE package-private member type IS accessible — "
            + "the import binds the TYPE and the veto STANDS (the "
            + "package conjunct's pin, 0 both sides); facts: "
            + sameInjections);
    // the SAME-FILE composition control (the plan-review REV 2 fold —
    // finding 1): the base NESTED inside the holder's own top-level
    // class; the private member type is in scope at the use site, the
    // member-shadow conjunct declines it, and the same-file veto is
    // the fail-closed backstop — 0 both sides.
    Path selfRoot = quarkusRoot("quarkus-k207f/src/main/java");
    write(selfRoot, "demo/Helper207.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper207 { }
        """);
    write(selfRoot, "demo/Holder207f.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.*;
        import static demo.Holder207f.Inject;
        @ApplicationScoped
        public class Holder207f {
          public static int Inject = 1;
          private @interface Inject { }
          @ApplicationScoped
          public abstract static class Base {
            @Inject Helper207 foreign;
          }
        }
        """);
    write(selfRoot, "demo/Child207.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child207 extends Holder207f.Base { }
        """);
    SemanticCallFacts self = analyze(AnalysisContext.Framework.QUARKUS, selfRoot,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> selfInjections = self.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(0, selfInjections.stream()
            .filter(item -> item.caller().contains("Holder207f$Base#foreign"))
            .count(),
        "the SAME-FILE shape: the private member type is IN SCOPE at the "
            + "nested base's use site (the member-shadow conjunct "
            + "declines it), the import binds the public field, and the "
            + "same-file veto is the fail-closed backstop — the private "
            + "branch must never see a same-file shape (the plan-review "
            + "composition pin, 0 both sides); facts: " + selfInjections);
  }

  /**
   * K209 (#273 item 2, 4918885353 — DATA INTEGRITY, the implicit-public
   * interface member-type FALSE-ADMIT): a member type declared in an
   * interface is implicitly PUBLIC (JLS 17 §9.5 — protected prohibited,
   * private an illegal combination; probe-verified twice, javac rejects
   * `private @interface P { }` inside an interface at --release 17 AND
   * 21 with "illegal combination of modifiers: public and private"), but
   * typeAnnotationBlock returns source text only, so the round-10 branch
   * read the unmodified member as INACCESSIBLE, lifted the veto, and
   * admitted the foreign annotation through the wildcard gate (probe A:
   * javac binds Lother/Holder$Inject; for this exact shape — the false
   * injection fact). GREEN: the holder's interface-ness makes the member
   * accessible (isInterfaceType; kind "interface" also covers @interface
   * holders via the JLS 9.6 identity — the K209u unit pin). Arms: the
   * Inject admit walk (K209a, red by run pre-fix), the
   * producer-evidence walk through BOTH wildcard spellings (K209p
   * spaced pins :424+:545; K209p2 compact pins :424 with the post-fix
   * :545 fall-through), the explicit-public control (K209x attributes
   * the M37 kill), each with a same-root genuinely-admitting control
   * (non-vacuity). Mutation M37: remove the interface conjunct →
   * K209a/p/p2 red (the false admits reappear).
   */
  @Test
  void k209ImplicitInterfaceMemberTypeIsPublic() throws IOException {
    // the INJECT arm (the false-admit edge, the run-observed RED).
    Path root = quarkusRoot("quarkus-k209a/src/main/java");
    write(root, "other/Holder209.java", """
        package other;
        public interface Holder209 {
          @interface Inject { }
        }
        """);
    write(root, "demo/Helper209.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper209 { }
        """);
    write(root, "demo/Base209.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.*;
        import static other.Holder209.Inject;
        @ApplicationScoped
        public abstract class Base209 {
          @Inject Helper209 foreign;
        }
        """);
    write(root, "demo/Child209.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child209 extends Base209 { }
        """);
    write(root, "demo/RealBase209.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class RealBase209 {
          @Inject Helper209 real;
        }
        """);
    write(root, "demo/RealChild209.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class RealChild209 extends RealBase209 { }
        """);
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = injectionsFor(facts);
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("demo.Base209#foreign"))
            .count(),
        "the IMPLICITLY PUBLIC interface member type IS importable (JLS "
            + "9.5) — the veto must stand and the foreign @Inject must "
            + "NOT admit through the wildcard (pre-fix the member read "
            + "as inaccessible, the veto lifted, and the FALSE admit "
            + "shipped — 4918885353); facts: " + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.RealBase209#real"))
            .count(),
        "the non-vacuity control: the explicit single-type "
            + "jakarta.inject.Inject import admits the genuine inherited "
            + "fact (a bare-0 could otherwise pass for an unrelated "
            + "decline); facts: " + injections);
    // the PRODUCES arm, SPACED wildcard (pins :424 AND :545 — the
    // spaced admit only reaches the evidence walk through :545,
    // compactAdmit misses the spaced spelling).
    Path spacedRoot = quarkusRoot("quarkus-k209p/src/main/java");
    write(spacedRoot, "other/Holder209p.java", """
        package other;
        public interface Holder209p {
          @interface Produces { }
        }
        """);
    write(spacedRoot, "demo/Helper209p.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper209p { }
        """);
    write(spacedRoot, "demo/Widget209p.java", """
        package demo;
        public class Widget209p { }
        """);
    write(spacedRoot, "demo/Host209p.java", """
        package demo;
        import jakarta . enterprise . inject . * ;
        import jakarta.inject.Inject;
        import static other.Holder209p.Produces;
        public class Host209p {
          public static class Factory209p {
            @Produces Widget209p make() { return null; }
            @Inject Helper209p helper;
          }
        }
        """);
    write(spacedRoot, "demo/RealBase209p.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class RealBase209p {
          @Inject Helper209p real;
        }
        """);
    write(spacedRoot, "demo/RealChild209p.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class RealChild209p extends RealBase209p { }
        """);
    SemanticCallFacts spaced = analyze(AnalysisContext.Framework.QUARKUS,
        spacedRoot, List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> spacedInjections = injectionsFor(spaced);
    assertEquals(0, spacedInjections.stream()
            .filter(item -> item.caller().contains("Host209p$Factory209p#helper"))
            .count(),
        "the implicitly public member type named Produces is importable — "
            + "the veto must stand, the wildcard cannot admit the foreign "
            + "@Produces, the Factory drops out of producerEvidenceOwners, "
            + "and its @Inject member is not admitted as real injection "
            + "(pre-fix the false producer-owner evidence shipped the "
            + "helper fact — 4918885353); facts: " + spacedInjections);
    assertEquals(1, spacedInjections.stream()
            .filter(item -> item.caller().contains("demo.RealBase209p#real"))
            .count(),
        "the non-vacuity control (spaced root); facts: " + spacedInjections);
    // the PRODUCES arm, COMPACT wildcard (pins :424; post-fix the
    // decline falls through to :545 as well).
    Path compactRoot = quarkusRoot("quarkus-k209p2/src/main/java");
    write(compactRoot, "other/Holder209p2.java", """
        package other;
        public interface Holder209p2 {
          @interface Produces { }
        }
        """);
    write(compactRoot, "demo/Helper209p2.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper209p2 { }
        """);
    write(compactRoot, "demo/Widget209p2.java", """
        package demo;
        public class Widget209p2 { }
        """);
    write(compactRoot, "demo/Host209p2.java", """
        package demo;
        import jakarta.enterprise.inject.*;
        import jakarta.inject.Inject;
        import static other.Holder209p2.Produces;
        public class Host209p2 {
          public static class Factory209p2 {
            @Produces Widget209p2 make() { return null; }
            @Inject Helper209p2 helper;
          }
        }
        """);
    write(compactRoot, "demo/RealBase209p2.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class RealBase209p2 {
          @Inject Helper209p2 real;
        }
        """);
    write(compactRoot, "demo/RealChild209p2.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class RealChild209p2 extends RealBase209p2 { }
        """);
    SemanticCallFacts compact = analyze(AnalysisContext.Framework.QUARKUS,
        compactRoot, List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> compactInjections = injectionsFor(compact);
    assertEquals(0, compactInjections.stream()
            .filter(item -> item.caller().contains("Host209p2$Factory209p2#helper"))
            .count(),
        "the COMPACT-wildcard mirror of the Produces arm (the :424 gate "
            + "is whitespace-tolerant, both spellings reach it); facts: "
            + compactInjections);
    assertEquals(1, compactInjections.stream()
            .filter(item -> item.caller().contains("demo.RealBase209p2#real"))
            .count(),
        "the non-vacuity control (compact root); facts: " + compactInjections);
    // the EXPLICIT-PUBLIC control (born-green: the round-10 branch
    // already vetoes the explicit modifier; the arm attributes the M37
    // kill — the fix is the implicit-public conjunct, not a blanket
    // interface veto).
    Path explicitRoot = quarkusRoot("quarkus-k209x/src/main/java");
    write(explicitRoot, "other/Holder209x.java", """
        package other;
        public interface Holder209x {
          public @interface Inject { }
        }
        """);
    write(explicitRoot, "demo/Helper209x.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper209x { }
        """);
    write(explicitRoot, "demo/Base209x.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.*;
        import static other.Holder209x.Inject;
        @ApplicationScoped
        public abstract class Base209x {
          @Inject Helper209x foreign;
        }
        """);
    write(explicitRoot, "demo/Child209x.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child209x extends Base209x { }
        """);
    SemanticCallFacts explicit = analyze(AnalysisContext.Framework.QUARKUS,
        explicitRoot, List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> explicitInjections = injectionsFor(explicit);
    assertEquals(0, explicitInjections.stream()
            .filter(item -> item.caller().contains("demo.Base209x#foreign"))
            .count(),
        "the EXPLICITLY public interface member type vetoes at the "
            + "round-10 branch already — both forms must veto (the "
            + "kill-attribution control for M37); facts: "
            + explicitInjections);
  }

  /**
   * K209 unit pins (#273 item 2): direct staticImportShadowsSimpleName
   * calls pin the interface-holder veto without the e2e pipeline — the
   * K209a-shape interface holder and the K209u @interface holder both
   * return TRUE (pre-fix both FALSE — red by run), pinning the
   * isInterfaceType conjunct including the @interface → kind
   * "interface" parsing arm (JLS 9.6: an annotation type IS an
   * interface; the declaration regex matches @interface through its
   * interface alternative). canonicalNames is empty so the canonical
   * skip never short-circuits the probe.
   */
  @Test
  void k209UnitPinsImplicitPublicInterfaceMembers() throws IOException {
    Path ifaceRoot = quarkusRoot("quarkus-k209a-unit");
    write(ifaceRoot, "src/main/java/other/Holder209.java", """
        package other;
        public interface Holder209 {
          @interface Inject { }
        }
        """);
    write(ifaceRoot, "src/main/java/demo/Use209.java", """
        package demo;
        import static other.Holder209.Inject;
        public class Use209 { }
        """);
    assertTrue(staticImportShadows(ifaceRoot, "demo/Use209.java", "Inject"),
        "the implicitly public interface member type binds the simple "
            + "name — the shadow veto must fire (pre-fix the branch read "
            + "the member as inaccessible and returned false — red by "
            + "run)");
    Path annotationTypeRoot = quarkusRoot("quarkus-k209u");
    write(annotationTypeRoot, "src/main/java/other/Holder209u.java", """
        package other;
        public @interface Holder209u {
          @interface Inject { }
        }
        """);
    write(annotationTypeRoot, "src/main/java/demo/Use209u.java", """
        package demo;
        import static other.Holder209u.Inject;
        public class Use209u { }
        """);
    assertTrue(staticImportShadows(annotationTypeRoot, "demo/Use209u.java", "Inject"),
        "the @interface holder's member types are implicitly public too "
            + "(JLS 9.6 → 9.5; kind \"interface\" covers @interface) — "
            + "the veto must fire (pre-fix false — red by run)");
  }

  /** K209/K210 unit-cell harness: a direct scanner over one fixture root. */
  private static boolean staticImportShadows(
      Path project, String relative, String simpleName) {
    Path sourceRoot = project.resolve("src/main/java");
    AnalysisContext context = AnalysisContext.builder()
        .id("quarkus-production")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("java21-quarkus")
        .javaRelease(17)
        .repositoryRoot(project)
        .applicationClasses(project.resolve("classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot,
            AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
    SourceMetadataScanner scanner = new SourceMetadataScanner(context);
    SourceMetadataScannerState.SourceFile file = scanner.files().stream()
        .filter(candidate -> candidate.path().endsWith(relative))
        .findFirst()
        .orElseThrow();
    return InheritedInjectionKeys.staticImportShadowsSimpleName(
        scanner, file, simpleName, Set.of());
  }

  /**
   * K208 (#243 round-10 §14.2, 4917185133 — the tab-separated
   * receiver, the false-DEFINITE edge): TextLayer19.parameters split
   * the type from the name at the last ASCII SPACE only, so
   * {@code demo.Child200h< T >\tthis} parsed the name as
   * {@code >\tthis} — receiverDropped kept the receiver, the child
   * key had arity 2, the same-arity sibling cap was skipped, and
   * the FALSE DEFINITE shipped (the bot's step-by-step). GREEN: the
   * separator is computed on a whitespace-NORMALIZED length-
   * preserving copy, so every Java whitespace character separates
   * type from name (the same fix restores the arity of every
   * tab-separated parameter at the shared seam). Mutation M34:
   * revert the normalization (both parser sites) → this cell reds.
   */
  @Test
  void k208TabSeparatedReceiverDropped() throws IOException {
    Path root = quarkusRoot("quarkus-k208/src/main/java");
    write(root, "demo/Helper200.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper200 { }
        """);
    write(root, "demo/Base200h.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class Base200h {
          @Inject public void init(Helper200 helper) { }
        }
        """);
    write(root, "demo/Child200h.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child200h<T> extends Base200h {
          public void init(demo.Child200h< T >\tthis, Helper200 helper) { }
        }
        class Side200h { }
        """);

    SemanticCallFacts facts = analyzeVerified(root, new AnalysisContext.BindingCandidateMetadata(
        "demo.Helper200", "demo.Helper200", List.of("demo.Helper200"), List.of(),
        "class", Boolean.TRUE, false, false));
    List<SemanticCallFacts.Fact> injections = injectionsFor(facts);
    List<SemanticCallFacts.Fact> tabReceiver = injections.stream()
        .filter(item -> item.caller().contains("demo.Base200h#init"))
        .toList();
    assertEquals(1, tabReceiver.size(),
        "the tab-receiver arm's base initializer is retained; facts: "
            + injections);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, tabReceiver.get(0).certainty(),
        "the TAB-SEPARATED generic receiver "
            + "(demo.Child200h< T >\\tthis — legal Java, compile-probed "
            + "under --release 17) is DROPPED — the whitespace-normalized "
            + "separator parses the name as `this', the post-drop arity "
            + "1==1 enters the sibling cap, and the retention is "
            + "BY-ABSTENTION at POSSIBLE (pre-fix the ASCII-space-only "
            + "split parsed the name as `>\\tthis', the receiver was kept, "
            + "the raw arity 2-vs-1 collision SKIPPED the cap, and the "
            + "FALSE DEFINITE shipped — 4917185133); facts: " + injections);
  }

  /**
   * K189b (#243 round-8 §8.8, 4906532040's follow-up 4907575014 —
   * the cap-ordering interaction pinned at an INHERITED-FIELD
   * site): K189 pins the #200×#211 both-apply interaction only at
   * Base189#init (an inherited INITIALIZER); the bot confirmed the
   * precedence but could not verify the interaction at a field
   * site. The full trigger set transplanted: the qualifier request
   * on the FIELD filters out the escape-spelled declined
   * competitor (activeTypeMatchDeclined) while the surviving
   * producer row rests on the javac-disprovable textual descriptor
   * (producerSignatureMatchUnproven) — the interaction must keep
   * the STRONGER UNRESOLVED. The M10 kill (the reorder) reds K186
   * + K189 + this arm (the list, not the count, is authoritative).
   */
  @Test
  void k189bCapOrderingInheritedFieldSite() throws IOException {
    // Round-9 §11.7 (4914576290): this cell pins the INDEX-dependent
    // producer cap's interaction and must not run (let alone fail)
    // when the JVM has explicitly opted out of the advisory index —
    // the flag-on pattern at the K116 cell (line ~13653). No JVM
    // property is touched. The assumption precedes the fixture.
    Assumptions.assumeTrue(JavacSourceSymbolIndex.enabled());
    Path project = quarkusRoot("quarkus-k189b");
    Path sourceRoot = project.resolve("src/main/java");
    Path classes = Files.createDirectories(project.resolve("classes"));
    Path external = Files.createDirectories(project.resolve("external-src"));
    write(external, "demo/StringBase189b.java",
        "package demo; public class StringBase189b { public class String { } }\n");
    org.junit.jupiter.api.Assertions.assertEquals(0,
        javax.tools.ToolProvider.getSystemJavaCompiler().run(
            null, null, null, "--release", "17", "-d", classes.toString(),
            external.resolve("demo/StringBase189b.java").toString()),
        "classpath dependency compile failed");
    write(sourceRoot, "demo/Shared189b.java", """
        package demo;
        public interface Shared189b { }
        """);
    write(sourceRoot, "demo/Foo.java", """
        package demo;
        public @interface Foo { String value() default ""; }
        """);
    write(sourceRoot, "demo/Base189b.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        import jakarta.inject.Named;
        @ApplicationScoped
        public abstract class Base189b {
          @Inject @Named("w") public Shared189b shared;
        }
        """);
    write(sourceRoot, "demo/Child189b.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child189b extends Base189b { }
        class Side189b { }
        """);
    write(sourceRoot, "demo/Compet189b.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped @Fo\\u006f("x") public class Compet189b implements Shared189b { }
        """);
    write(sourceRoot, "demo/Config189b.java", """
        package demo;
        import jakarta.enterprise.inject.Produces;
        public class Config189b extends StringBase189b {
          @Produces public Shared189b make(String s) { return null; }
          public Shared189b make(java.lang.String s) { return null; }
          class Helper { }
        }
        """);

    AnalysisContext context = AnalysisContext.builder()
        .id("quarkus-production")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("java21-quarkus")
        .javaRelease(21)
        .repositoryRoot(temp)
        .applicationClasses(classes)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspath(List.of(classes))
        .dependencyClasspathRequired(false)
        .frameworkBindingMetadata(new AnalysisContext.FrameworkBindingMetadata(
            "0.1.0",
            List.of(new AnalysisContext.BindingCandidateMetadata(
                "makeRow", "demo.Shared189b", List.of(), List.of("Named:w"),
                "producer", "demo.Config189b", "make",
                "(Ljava/lang/String;)Ldemo/Shared189b;",
                List.of(), List.of(), Boolean.TRUE, false, false, null, null)),
            List.of(new AnalysisContext.ResolvedBindingMetadata(
                "binding189b", "demo.Base189b", "shared", "Shared189b", null,
                List.of("Named:w"), "makeRow", Boolean.TRUE, true,
                "selected producer row", null, null)),
            List.of()))
        .frameworkMetadata(metadata("quarkus-cdi-annotations"))
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();

    SemanticCallFacts facts = new JavaAnalysisAdapter().analyze(context, AnalysisGraph.empty());
    List<SemanticCallFacts.Fact> injections = injectionsFor(facts);
    List<SemanticCallFacts.Fact> field = injections.stream()
        .filter(item -> item.caller().contains("demo.Base189b#shared"))
        .toList();
    assertEquals(1, field.size(),
        "the INHERITED-FIELD site emits (the producer row survives the "
            + "requested-qualifier filter); facts: " + injections);
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED, field.get(0).certainty(),
        "the INTERACTION at the INHERITED-FIELD site: the hidden "
            + "declined competitor (activeTypeMatchDeclined, the #200 "
            + "POSSIBLE cap) AND the producer-signature row on the "
            + "javac-disprovable textual descriptor (the #211 UNRESOLVED "
            + "cap) BOTH apply — the STRONGER UNRESOLVED must win at a "
            + "field site exactly as at the initializer site (the M10 "
            + "kill reds this arm); facts: " + injections);
    List<SemanticCallFacts.Evidence> evidences = field.get(0).evidence();
    assertTrue(
        evidences.stream().anyMatch(item -> "bean_candidate".equals(item.kind())
            && "makeRow".equals(item.attributes().get("candidateMetadataId"))
            && "true".equals(item.attributes().get("producer"))
            && "(Ljava/lang/String;)Ldemo/Shared189b;"
                .equals(item.attributes().get("targetDescriptor"))),
        "the surviving fact IS the producer row at the field site; "
            + "evidence: " + evidences);
    assertTrue(
        evidences.stream().anyMatch(item -> "injection_point".equals(item.kind())
            && "Named:w".equals(item.attributes().get("qualifiers"))),
        "the qualifier row rides the injection_point evidence; evidence: "
            + evidences);
    assertEquals("true",
        evidences.stream()
            .map(item -> item.attributes().get("javacCompetitorQualifierDeclined"))
            .filter(java.util.Objects::nonNull)
            .findFirst().orElse(null),
        "the declined competitor is visible on the surviving fact "
            + "(javacCompetitorQualifierDeclined=true); evidence: "
            + evidences);
  }

  // ------------------------------------------------------------------
  // ROUND-8 BY-RUN DISPOSITIONS (receipted in the GREEN commit message
  // and RESOLUTION-243-CR2's round-8 section — never silent drops):
  //
  // §8.8 SITE (b) — the PRODUCER-ONLY NESTED FACTORY site is
  // UNREACHABLE by run: the transplanted trigger set emitted the
  // field's fact at UNRESOLVED with javacCompetitorQualifierDeclined
  // recorded, but the producer row NEVER joined the point's matches
  // (the #211 producer-signature cap has no row to test at a
  // non-bean site) — the plan's anticipated "a producer-only
  // factory may not ride the qualifier-request path", verified by
  // run, so NO cell pins the both-apply interaction there and the
  // M10 cell list is K186 + K189 + K189b (the inherited-field arm).
  //
  // §8.11 — the mixed-brand window (`@jakarta.inject.Inject
  // @other.Inject Helper x;`, namesake-free, wildcard import)
  // emits exactly ONE fact by run: the field's GENUINE jakarta
  // identity at POSSIBLE. No distinct foreign-annotation fact is
  // observable (the fact identity is field-level; a foreign point
  // admitted through the window-level pre-gate would emit a fact
  // indistinguishable from the genuine one and dedup-collapse).
  // The suspected namesake-free false-DEFINITE vector is NOT LIVE
  // — neither step-2 branch fires (no fix candidate, no
  // namesake-conditioned pin), and the plan's mandated kill
  // (the pre-gate's window-to-occurrence tightening) cannot red a
  // count that never changes — so the characterization is
  // receipted and the probe dropped, per the §8.11 discipline.
  // ------------------------------------------------------------------

  /**
   * K150 (#243 item 1, C7vu-, RED): inherited INITIALIZER methods
   * with ArC's bottom-up seenMethods dedup — the base's
   * {@code @Inject} initializer that the bean child does NOT
   * declare stays a real injection (the child's forClassBean walk
   * harvests it top-down); a base initializer whose
   * name+parameter key the child DECLARES is suppressed EVEN WHEN
   * the child's override is UN-ANNOTATED (ArC records every child
   * method into seenMethods before walking up — the first-hand
   * receipt: "injections are discovered bottom-up to easily skip
   * overriden methods"; nothing replaces it, the pair emits
   * nothing). Cells: retained initializer = 1 fact (base owner);
   * overridden pair = 0 facts.
   */
  @Test
  void k150InheritedInitializerDedup() throws IOException {
    Path root = quarkusRoot("quarkus-k150/src/main/java");
    write(root, "demo/Helper150.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper150 { }
        """);
    write(root, "demo/Base150.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class Base150 {
          @Inject void retained(Helper150 helper) { }
          @Inject void overridden(Helper150 helper) { }
        }
        """);
    write(root, "demo/Child150.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child150 extends Base150 {
          void overridden(Helper150 helper) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, injections.size(),
        "exactly the RETAINED initializer emits (the overridden pair "
            + "is suppressed by ArC's bottom-up seenMethods even "
            + "with the child's override UN-ANNOTATED); facts: "
            + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.Base150#retained"))
            .count(),
        "the retained initializer's fact keeps the BASE as owner; "
            + "facts: " + injections);
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("overridden"))
            .count(),
        "the overridden pair emits NOTHING (no base fact, no child "
            + "fact — the child's override is un-annotated); facts: "
            + injections);
  }

  /**
   * K151 (#243 item 1 controls): the witness discipline — the SAME
   * base shape as K149 declines when the child evidence is absent or
   * non-candidate: (a) NO subclass at all; (b) an ABSTRACT subclass
   * (never a bean — K57); (c) a VETOED subclass (K50). The
   * base's members stay declined in all three (fail-closed, the
   * observer channel's discipline mirrored).
   */
  @Test
  void k151InheritedInjectionWitnessDiscipline() throws IOException {
    Path root = quarkusRoot("quarkus-k151/src/main/java");
    write(root, "demo/Helper151.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper151 { }
        """);
    write(root, "demo/Lonely151.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class Lonely151 {
          @Inject Helper151 widget;
        }
        """);
    write(root, "demo/AbstractChild151.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class AbstractChild151 extends Lonely151 { }
        """);
    write(root, "demo/VetoedChild151.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        import jakarta.enterprise.inject.Vetoed;
        @Vetoed
        @ApplicationScoped
        public class VetoedChild151 extends Lonely151 { }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("Lonely151"))
            .count(),
        "no bean-evidence child exists (the abstract and vetoed "
            + "children witness nothing) — the base's members stay "
            + "declined; facts: " + injections);
  }

  /**
   * K152 (#243 item 1 controls, the defense pin): static and final
   * base FIELDS never witness (ArC getAllInjectionPoints warns and
   * ignores them; the witness-local DECLARATION-WINDOW hasModifier
   * probe over the F1-masked header — NOT the #246 item C INJECT
   * FIELD fix, that seam is reply-with-issue-link scope) while the
   * SAME base's INSTANCE members witness through the same child. A
   * FINAL base INITIALIZER still witnesses (ArC ignores static
   * methods but keeps final ones).
   */
  @Test
  void k152InheritedInjectionStaticFinalDefense() throws IOException {
    Path root = quarkusRoot("quarkus-k152/src/main/java");
    write(root, "demo/Helper152.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper152 { }
        """);
    write(root, "demo/Base152.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class Base152 {
          @Inject static Helper152 staticField;
          @Inject final Helper152 finalField = null;
          @Inject Helper152 instanceField;
          static @Inject Helper152 staticBeforeAnnotations;
          @Inject static void staticInitAfterSemi(Helper152 helper) { }
          @Inject final void finalInit(Helper152 helper) { }
          @Inject static void staticInit(Helper152 helper) { }
        }
        """);
    write(root, "demo/Child152.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child152 extends Base152 { }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("demo.Base152#staticField"))
            .count(),
        "a STATIC base field never witnesses through the child "
            + "(ArC warns and ignores; the witness-local probe pins "
            + "the defense independently of the #246 seam); facts: "
            + injections);
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("demo.Base152#staticBeforeAnnotations"))
            .count(),
        "a STATIC base field with the modifier BEFORE the annotation "
            + "(JLS 8.3: `static @Inject`) never witnesses — the "
            + "field match anchors AT the '@', so the defense must "
            + "read BACK to the declaration boundary, not forward "
            + "from the offset (review round-1 finding 1); facts: "
            + injections);
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("demo.Base152#staticInit"))
            .count(),
        "a STATIC base initializer declines — the METHOD anchor and "
            + "the word-boundary modifier check pin the defense; "
            + "facts: " + injections);
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("demo.Base152#staticInitAfterSemi"))
            .count(),
        "a STATIC base initializer anchored at the PREVIOUS FIELD'S "
            + "';' declines — the round-1 finding-2 shape: the "
            + "window starts at the anchor and reads forward, "
            + "fail-closed on the empty window, so the ';' anchor "
            + "can never admit it (the round-2 evidence-honesty pin: "
            + "the original staticInit sits after finalInit's '}' "
            + "brace anchor, a different shape); facts: "
            + injections);
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("demo.Base152#finalField"))
            .count(),
        "a FINAL base field never witnesses (ArC warns and ignores); "
            + "facts: " + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.Base152#instanceField"))
            .count(),
        "the SAME base's instance field witnesses through the same "
            + "child; facts: " + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.Base152#finalInit"))
            .count(),
        "a FINAL base INITIALIZER still witnesses (ArC's ignore set "
            + "is static methods only); facts: " + injections);
  }

  /**
   * K153 (#243 item 3, C7vvL, RED): the one-side-correlated GENUINE
   * override. The base's key canonicalizes (single-type file, it
   * correlates); the child's override abstains with
   * {@code multi_type_file} (an unrelated top-level Helper class in
   * the child's file — {@code singleTypeFile} counts every indexed
   * type, nested included) so its key stays TEXT while the base's
   * is CANONICAL — a GENUINE override then fails to suppress the
   * inherited observer (the base keeps an EXTRA fact at POSSIBLE,
   * the K125-recorded mixed-domain residual's other arm). The fix
   * under RED: a STRICT correlation variant at the observer-key
   * seam ONLY — tolerates the multi_type_file abstention, keeps
   * every other abstention guard and the windowed offset identity
   * — validated by spike on the PR-242 reference tree (PLAN-243
   * §0.3: the scoped retry fixed this shape AND K125 stayed green
   * under it, because K125's obscured overload CORRELATES to the
   * NESTED {@code demo.Child125.java.lang.String} and the keys stay
   * genuinely different).
   */
  @Test
  void k153OneSideCorrelatedOverrideSuppresses() throws IOException {
    Path root = quarkusRoot("quarkus-k153/src/main/java");
    write(root, "demo/Base153.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class Base153 {
          void onEvt(@Observes String event) { }
        }
        """);
    write(root, "demo/Child153.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public class Child153 extends Base153 {
          void onEvt(@Observes String event) { }
        }
        class Helper153 { }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(1, entrypoints(facts, "demo.Child153#onEvt").size(),
        "the child's override emits through the direct arm; facts: "
            + facts.frameworkFacts());
    assertEquals(0, entrypoints(facts, "demo.Base153#onEvt").size(),
        "the GENUINE override suppresses the inherited observer even "
            + "though the child's file is a multi-type file (the "
            + "STRICT retry correlates the abstaining side); facts: "
            + facts.frameworkFacts());
  }

  /**
   * K153b (#243 item 3 control, hazard (a)): a same-NAME
   * same-ARITY member in the OTHER top-level type of the child's
   * file never disturbs the retry — the correlation group is
   * same-file OWNER-scoped ({@code sameFileOwnerMembers} filters
   * index.type(owner) to the candidate's own file), so the strict
   * retry correlates the override undisturbed and the shape behaves
   * exactly like K153 (the observable is pinned regardless of
   * mechanism).
   */
  @Test
  void k153bSameNameSiblingInOtherTopLevelTypeUndisturbed() throws IOException {
    Path root = quarkusRoot("quarkus-k153b/src/main/java");
    write(root, "demo/Base153b.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class Base153b {
          void onEvt(@Observes String event) { }
        }
        """);
    write(root, "demo/Child153b.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public class Child153b extends Base153b {
          void onEvt(@Observes String event) { }
        }
        class Helper153b {
          void onEvt(String event) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(1, entrypoints(facts, "demo.Child153b#onEvt").size(),
        "the override emits through the direct arm, undisturbed by "
            + "the same-name sibling in the other top-level type; "
            + "facts: " + facts.frameworkFacts());
    assertEquals(0, entrypoints(facts, "demo.Base153b#onEvt").size(),
        "the owner-scoped strict retry still suppresses the "
            + "inherited observer; facts: " + facts.frameworkFacts());
  }

  /**
   * K153c (#243 item 3 control, hazard (b)): the
   * {@code comment_corrupted_parameters} guard fires BEFORE the
   * strict retry can — a comment inside the child override's
   * parameter list keeps the member on the TEXT key and the
   * base keeps the EXTRA fact (the one-side-correlated residual,
   * POSSIBLE-graded, the narrowed post-#243 set the
   * observerSignatureKey javadoc records). Pinned so the retry's
   * tolerance can never leak past the comment guard.
   */
  @Test
  void k153cCommentCorruptedParametersStayAbstained() throws IOException {
    Path root = quarkusRoot("quarkus-k153c/src/main/java");
    write(root, "demo/Base153c.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class Base153c {
          void onEvt(@Observes String event) { }
        }
        """);
    write(root, "demo/Child153c.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public class Child153c extends Base153c {
          void onEvt(@Observes /* note */ String event) { }
        }
        class Helper153c { }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(1, entrypoints(facts, "demo.Child153c#onEvt").size(),
        "the child's override still emits through the direct arm; "
            + "facts: " + facts.frameworkFacts());
    assertEquals(1, entrypoints(facts, "demo.Base153c#onEvt").size(),
        "the comment-corrupted parameters keep the child on the "
            + "TEXT key — the comment guard fires before the strict "
            + "retry and the base KEEPS the extra fact (the "
            + "narrowed one-side-correlated residual, POSSIBLE, "
            + "never a false DEFINITE); facts: "
            + facts.frameworkFacts());
  }

  // ------------------------------------------------------------------
  // K123/K124/K124b (the two-layer guard and the @Path value mask).
  // ------------------------------------------------------------------

  /**
   * K123 (the grafted record, post-impl round 8, finding 1 — the witness-side
   * phantom under the TWO-LAYER guard): an abstract bean-annotated
   * base whose only "@Observes" is a nested annotation VALUE
   * (`@Carrier(@Observes)`), plus a concrete bean subclass. The
   * witness-side mask cannot mint a key for the phantom (the
   * occurrence scan is F1-masked), and the MINT-side mask already
   * blocks any phantom emission at the gate-passed method — no
   * inherited-observer fact fires. The cell PINS the green state
   * under BOTH guards. #238 seed record round 15 (DAgVR) reworks the claim:
   * Wb123 now IMPORTS jakarta.enterprise.event.Observes — the
   * nested occurrence is canonical in its own file — so the cell
   * finally pins its depth claim BY RUN: green with BOTH masks in
   * place, RED when both are removed, and green when only the
   * witness-side mask is removed (the mint-side guard stays
   * effective — the corrected, verified form of the earlier
   * defense-in-depth note).
   */
  @Test
  void k123WitnessSidePhantomUnderTwoLayerGuardPinned() throws IOException {
    Path root = quarkusRoot("quarkus-k123/src/main/java");
    write(root, "demo/WCarrier.java", """
        package demo;
        import jakarta.enterprise.event.Observes;
        public @interface WCarrier {
          Observes value();
        }
        """);
    write(root, "demo/Wb123.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class Wb123 {
          void phantom(@WCarrier(@Observes) String event) { }
        }
        """);
    write(root, "demo/Wc123.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Wc123 extends Wb123 {
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(0, facts.frameworkFacts().stream()
            .filter(item -> item.relationshipType().equals("framework_entrypoint"))
            .count(),
        "no entrypoint facts at all — the base's only '@Observes' is "
            + "a nested annotation VALUE, the witness-side mask "
            + "cannot mint a key, and the mint-side mask blocks "
            + "emission; the two-layer guard holds; facts: "
            + facts.frameworkFacts());
  }

  /**
   * K124 (#238 record round 10, CR-C, RED): an unannotated outer
   * with a nested class whose only "resource" annotation is a nested
   * annotation VALUE — `@Wrapper(@Path("/unused"))`. The K121
   * admission checked `hasAnnotation(block, "Path")` on the RAW
   * block, which matched the `@Path` inside `@Wrapper`'s parentheses
   * and produced a false `dependency_injection` fact. The fix masks
   * annotation arguments before the `@Path` check (the F1/K89/K120
   * discipline — paren interiors blanked, name tokens preserved, so
   * a direct `@Path("/nested")` matches while a nested VALUE does
   * not). The K121 direct-@Path guard stays green by run.
   */
  @Test
  void k124NestedWrapperPathValueDeclines() throws IOException {
    Path root = quarkusRoot("quarkus-k124/src/main/java");
    write(root, "demo/P124.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        import jakarta.ws.rs.Path;
        public class P124 {
          public @interface Wrapper {
            Path value();
          }
          @Wrapper(@Path("/unused"))
          public static class PhantomInner {
            @Inject H124 service;
          }
        }
        """);
    write(root, "demo/H124.java", """
        package demo;
        public class H124 { }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(0, injections.size(),
        "the @Wrapper(@Path(...)) VALUE is not a direct @Path — the "
            + "F1 mask blanks its paren interior, the nested "
            + "non-bean phantom declines; facts: " + injections);
  }

  /**
   * K124b (#238 record round 11, the comment-shape corner of
   * thread C3F8L): a nested `@Path` resource whose annotation prefix
   * contains a COMMENTED parent — `// @Example(` — before the real
   * `@Path("/nested")`. Pre-fix, the masker paired the commented
   * opening paren with the commented closing paren (matching
   *Delimiter does not ignore comment content) and blanked the real
   * `@Path` token. With `stripComments` applied before the mask, the
   * real `@Path` survives and the nested resource's `@Inject` members
   * emit.
   */
  @Test
  void k124bCommentedParenBeforePathStillEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k124b/src/main/java");
    write(root, "demo/H124b.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class H124b { }
        """);
    write(root, "demo/Rest124b.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        import jakarta.ws.rs.Path;
        @ApplicationScoped
        public class Rest124b {
          @Path("/nested") // ) Example(
          public static class Inner {
            @Inject H124b service;
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, injections.size(),
        "the real @Path('/nested') survives the mask — comments are "
            + "stripped BEFORE matchingDelimiter runs "
            + "(#238 seed S5); the nested resource's injection fact "
            + "emits; facts: " + injections);
  }

  // ------------------------------------------------------------------
  // K126-K129 (the parameter-position/witness-side mask family, the
  // literal-survivor twins, and the type-use anonymous-allocation fix).
  // ------------------------------------------------------------------

  /**
   * K126 (#238 record round 12, F-6, RED): the parameter-position comment
   * shape. With the mask-before-strip order (the round-11 bug), a
   * commented opening paren before the real `@Observes` pairs with
   * the commented close, blanking the real annotation. No `@Path`,
   * no nested beans (fixture orthogonality). The fix:
   * `maskAnnotationArguments(stripComments(...))`.
   */
  @Test
  void k126ParameterPositionCommentsPreserved() throws IOException {
    Path root = quarkusRoot("quarkus-k126/src/main/java");
    write(root, "demo/Mark126.java", """
        package demo;
        import jakarta.enterprise.inject.Vetoed;
        public @interface Mark126 {
          Mark126 value() default @Mark126;
        }
        """);
    write(root, "demo/Obs126.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public class Obs126 {
          void real(/* @Mark126( */
              @Observes String event /* ) */) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(1, entrypoints(facts, "demo.Obs126#real").size(),
        "the real @Observes under commented parens still matches — "
            + "comments stripped BEFORE masking (the seed fixes the "
            + "round-11 order bug); facts: " + facts.frameworkFacts());
  }

  /**
   * K126b (#238 record round 12, the C6BFi witness-side
   * follow-up, RED): the inherited-observer WITNESS occurrence scan
   * at `InheritedObserverScanning.observesMethodSignatureKeys` also
   * masks `method.parameters()` — the same stripComments order fix,
   * now with a regression cell (K126 tested the mint-side direct
   * bean; this tests the witness-side inherited path). An abstract
   * bean base with commented parens around its `@Observes` parameter:
   * without the fix, the mask pairs the commented parens, blanks the
   * `@Observes`, and suppresses the witness (the base's observer
   * declines through the child bean); with the fix, comments are
   * stripped first, the `@Observes` survives, and the witness fires.
   */
  @Test
  void k126bWitnessSideCommentedParensInheritedObserverEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k126b/src/main/java");
    write(root, "demo/B126b.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class B126b {
          void onBaseEvent(/* @Example( */
              @Observes String event /* ) */) { }
        }
        """);
    write(root, "demo/C126b.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class C126b extends B126b {
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(1, entrypoints(facts, "demo.B126b#onBaseEvent").size(),
        "the commented-paren @Observes on the BASE still mints the "
            + "witness (comments stripped before the mask at the "
            + "INHERIVED-OBSERVER occurrence scan, the witness-side "
            + "companion to K126's mint-side fix); the base's "
            + "observer emits through the child bean; facts: "
            + facts.frameworkFacts());
  }

  /**
   * K127 (#238 record round 12, F-7, RED): the block-comment @Path crossing
   * shape on a nested resource — the order-distinguisher K124b could
   * not be. `/* @Example( *\/ @Path("/nested") /* ) *\/` — with the
   * wrong order (mask first), the masker pairs the commented paren
   * with @Path's real close, swallowing the real annotation. The fix:
   * `maskAnnotationArguments(stripComments(...))`. Parameters in the
   * fixture are comment-free (fixture orthogonality).
   */
  @Test
  void k127NestedBlockCommentPathCrossingEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k127/src/main/java");
    write(root, "demo/H127.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class H127 { }
        """);
    write(root, "demo/Rest127.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        import jakarta.ws.rs.Path;
        @ApplicationScoped
        public class Rest127 {
          /* @Example( */
          @Path("/nested")
          /* ) */
          public static class Inner {
            @Inject H127 service;
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, injections.size(),
        "the block-comment crossing shape: the real @Path survives "
            + "the mask (comments stripped FIRST — the #238 seed S5 "
            + "fix at the @Path site); the nested resource's "
            + "injection fact emits; facts: " + injections);
  }

  /**
   * K127b, ConsumeEvent arm (#238 seed S1, C7vuz's SECOND builder,
   * reworked after the plan review — the fixture needs the canonical
   * `ConsumeEvent` import in the SAME file for the promotion builder
   * to ever match, pre-fix): the same nested-value promotion shape
   * through the OTHER auto-add-scope builder —
   * `@Wrap127d(@ConsumeEvent("orders"))` on an unscoped class.
   * The fix masks annotation arguments at the ConsumeEvent promotion
   * builder too (`maskAnnotationArguments(stripComments(...))`, the
   * same F1 discipline), so the nested VALUE does not promote the
   * class and its own @Observes member declines (the observer's
   * Gate.BEAN has no evidence). The nested method's consume-event
   * LISTENER fact is NOT asserted here: the method-position occurrence
   * arm reads the raw annotation block, the same documented F1-family
   * residual as the file-level @Path disjunct (K121's note) — this
   * cell isolates the promotion channel C7vuz fixed.
   */
  @Test
  void k127bConsumeEventNestedValueDoesNotPromoteClass() throws IOException {
    Path root = quarkusRoot("quarkus-k127d/src/main/java");
    write(root, "demo/Wrap127d.java", """
        package demo;
        import io.quarkus.vertx.ConsumeEvent;
        public @interface Wrap127d {
          ConsumeEvent value();
        }
        """);
    write(root, "demo/Sp127d.java", """
        package demo;
        import io.quarkus.vertx.ConsumeEvent;
        import jakarta.enterprise.event.Observes;
        public class Sp127d {
          @Wrap127d(@ConsumeEvent("orders"))
          public void nested(String message) { }
          void onEvent(@Observes String event) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        BOTH_QUARKUS_LISTENER_METADATA);
    assertEquals(0, entrypoints(facts, "demo.Sp127d#onEvent").size(),
        "the nested @ConsumeEvent VALUE inside @Wrap127d does not "
            + "promote the unscoped class (the ConsumeEvent promotion "
            + "builder masks annotation arguments — the second builder "
            + "of the C7vuz fix, the same F1 discipline) — the class's "
            + "own observer declines; facts: " + facts.frameworkFacts());
  }

  /**
   * K127b (#238 record round 13, C7vuz, RED — reworked after the plan
   * review: the fixture needs the canonical `Scheduled` import in
   * the SAME file, and tick's fact never rode the promotion): a
   * nested annotation VALUE — `@Wrap127b(@Scheduled(every = "9s"))`
   * — on an unscoped class. Before the fix, the promotion builders
   * read the RAW annotation block, so the nested canonical Scheduled
   * occurrence promoted the class as a bean and its own @Observes
   * registered (the K107 direction — a fabricated bean fact; the
   * RED assertion of this cell). The fix applies the F1 mask at both
   * promotion builders — `maskAnnotationArguments(stripComments(...))`
   * — so the nested value is masked, no promotion, the observer
   * declines. The tick SCHEDULE still mints 1 fact: the method-
   * position occurrence arm reads the raw annotation block and the
   * shape gate passes the concrete class — the raw method-position
   * arm itself is the documented F1-family residual (since K127h
   * closed the file-level @Path arm's raw half), the same residual
   * the ConsumeEvent companion documents (leaves
   * unasserted); pinned here deliberately so the cell makes no
   * false zero claim.
   */
  @Test
  void k127bNestedScheduledValueDoesNotPromoteClass() throws IOException {
    Path root = quarkusRoot("quarkus-k127b/src/main/java");
    write(root, "demo/Wrap127b.java", """
        package demo;
        import io.quarkus.scheduler.Scheduled;
        public @interface Wrap127b {
          Scheduled value();
        }
        """);
    write(root, "demo/Sp127b.java", """
        package demo;
        import io.quarkus.scheduler.Scheduled;
        import jakarta.enterprise.event.Observes;
        public class Sp127b {
          @Wrap127b(@Scheduled(every = "9s"))
          public void tick() { }
          void onEvent(@Observes String event) { }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-scheduler-annotations"),
        metadata("quarkus-cdi-observer-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertEquals(0, entrypoints(facts, "demo.Sp127b#onEvent").size(),
        "the nested @Scheduled VALUE inside @Wrap127b does not promote "
            + "the unscoped class (the promotion builders now mask "
            + "annotation arguments, the same F1 discipline as the "
            + "observer scan) — the class's own observer declines; "
            + "facts: " + facts.frameworkFacts());
    assertEquals(1, entrypoints(facts, "demo.Sp127b#tick").size(),
        "the tick schedule still mints through the RAW method-position "
            + "occurrence arm and the concrete-class shape gate — the "
            + "F1-family residual, pinned here deliberately (the "
            + "promotion channel this cell tests is the OBSERVER's "
            + "bean evidence, not the schedule); facts: "
            + facts.frameworkFacts());
  }

  /**
   * K127c (#238 record round 13, C7vu5, RED — reworked after the plan
   * review: ONE unbalanced literal is insufficient, because the
   * pseudo-match's delimiter scan ends with NO closing paren and
   * masks nothing; it takes a SECOND literal to un-flip the quote
   * state): the parameter group carries two literal annotations —
   * `@Note127c("@c(")` before the REAL `@Observes`, and
   * `@End127c(")")` after it. The argument masker's regex matches
   * the PSEUDO `@c(` anchored mid-literal; its delimiter scan flips
   * to quoted state at the first literal's closing quote, and the
   * second literal's OPENING quote un-flips it, so the `)` INSIDE
   * `")"` terminates the pseudo-match — the mask region spans the
   * parameter group THROUGH the real `@Observes`, blanking it
   * (verified by scratch probe against the real masker classes).
   * The fix interposes `maskStringLiterals` between stripComments
   * and maskAnnotationArguments at the parameter-position block:
   * both literals are blanked before the argument masker runs, the
   * parens balance, and the entrypoint emits.
   */
  @Test
  void k127cStringLiteralFakeAnnotationDoesNotBlankObserves() throws IOException {
    Path root = quarkusRoot("quarkus-k127c/src/main/java");
    write(root, "demo/Note127c.java", """
        package demo;
        public @interface Note127c {
          String value();
        }
        """);
    write(root, "demo/End127c.java", """
        package demo;
        public @interface End127c {
          String value();
        }
        """);
    write(root, "demo/Obs127c.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public class Obs127c {
          void onEvent(@Note127c("@c(") @Observes String event,
              @End127c(")") String tail) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, QUARKUS_OBSERVER);
    assertEquals(1, entrypoints(facts, "demo.Obs127c#onEvent").size(),
        "a '(' inside a string literal can no longer unbalance the "
            + "argument masker's delimiter scan into blanking the real "
            + "@Observes (maskStringLiterals runs "
            + "between stripComments and maskAnnotationArguments at "
            + "the parameter-position block) — the real @Observes "
            + "after the literal survives; facts: " + facts.frameworkFacts());
  }

  /**
   * K127d (#238 record round 14, C-p1C, RED): the two-literal quote-state
   * swallow at the ConsumeEvent PROMOTION builder. `@Note127d("@c(")`
   * before a REAL direct `@ConsumeEvent("orders")`, `@End127d(")")`
   * after it, on an unscoped class with an `@Observes` sibling.
   * Pre-fix, the ed8103b5 promotion chain blanks the direct
   * @ConsumeEvent through the desync — the promotion is lost and
   * the sibling observer loses its ONLY bean evidence. The fix
   * interposes maskStringLiterals (the C7vu5 discipline). The
   * listener fact on the annotated method itself rides the raw
   * method-position arm and is asserted green in BOTH states (a
   * control, not the variable).
   */
  @Test
  void k127dConsumeEventPromotionSurvivesStringLiterals() throws IOException {
    Path root = quarkusRoot("quarkus-c-p1c/src/main/java");
    write(root, "demo/Note127d.java", """
        package demo;
        public @interface Note127d {
          String value();
        }
        """);
    write(root, "demo/End127d.java", """
        package demo;
        public @interface End127d {
          String value();
        }
        """);
    write(root, "demo/LitConsume127.java", """
        package demo;
        import io.quarkus.vertx.ConsumeEvent;
        import jakarta.enterprise.event.Observes;
        public class LitConsume127 {
          @Note127d("@c(")
          @ConsumeEvent("orders")
          @End127d(")")
          public void nested(String message) { }
          void onEvent(@Observes String event) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        BOTH_QUARKUS_LISTENER_METADATA);
    assertEquals(1, entrypoints(facts, "demo.LitConsume127#nested").size(),
        "the real direct @ConsumeEvent listener fact rides the raw "
            + "method-position arm in both states (control); facts: "
            + facts.frameworkFacts());
    assertEquals(1, entrypoints(facts, "demo.LitConsume127#onEvent").size(),
        "the direct @ConsumeEvent survives the promotion builder's "
            + "mask (maskStringLiterals interposed — the literal "
            + "interiors are blanked BEFORE the argument masker, so "
            + "the parens balance and the direct token keeps its "
            + "name) and promotes the class — the sibling observer's "
            + "only bean evidence is restored; facts: "
            + facts.frameworkFacts());
  }

  /**
   * K127e (#238 record round 14, C-p1E, RED): the same swallow at the
   * Scheduled promotion builder — `@Note127e("@c(")` /
   * `@Scheduled(every = "1s")` / `@End127e(")")` on the only
   * scheduled method of an unscoped class with an `@Observes`
   * sibling. The schedule fact itself rides the raw position arm
   * (green in both states); the promotion carries the observer
   * evidence (K107), which the pre-fix chain lost.
   */
  @Test
  void k127eScheduledPromotionSurvivesStringLiterals() throws IOException {
    Path root = quarkusRoot("quarkus-c-p1e/src/main/java");
    write(root, "demo/Note127e.java", """
        package demo;
        public @interface Note127e {
          String value();
        }
        """);
    write(root, "demo/End127e.java", """
        package demo;
        public @interface End127e {
          String value();
        }
        """);
    write(root, "demo/LitSched127.java", """
        package demo;
        import io.quarkus.scheduler.Scheduled;
        import jakarta.enterprise.event.Observes;
        public class LitSched127 {
          @Note127e("@c(")
          @Scheduled(every = "1s")
          @End127e(")")
          public void tick() { }
          void onEvent(@Observes String event) { }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-scheduler-annotations"),
        metadata("quarkus-cdi-observer-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertEquals(1, entrypoints(facts, "demo.LitSched127#tick").size(),
        "the real direct @Scheduled fact rides the raw position arm "
            + "in both states (control); facts: " + facts.frameworkFacts());
    assertEquals(1, entrypoints(facts, "demo.LitSched127#onEvent").size(),
        "the direct @Scheduled survives the promotion builder's mask "
            + "(maskStringLiterals interposed) and the promotion "
            + "carries the observer evidence (K107) — the sibling "
            + "observer emits; facts: " + facts.frameworkFacts());
  }

  /**
   * K127f (#238 record round 14, C-p1G, RED): the same swallow at the
   * NESTED-@Path arm of memberGatewayAllows — a nested static
   * resource annotated `@Note127f("@c(") @Path(P127f) @End127f(")")`
   * inside an `@ApplicationScoped` outer. Pre-fix, the copy of the
   * nested-@Path mask blanks the real @Path through the desync and
   * the resource's `@Inject` member is filtered out. The fix
   * interposes maskStringLiterals at this arm too.
   */
  @Test
  void k127fNestedPathSurvivesStringLiterals() throws IOException {
    Path root = quarkusRoot("quarkus-c-p1g/src/main/java");
    write(root, "demo/Note127f.java", """
        package demo;
        public @interface Note127f {
          String value();
        }
        """);
    write(root, "demo/End127f.java", """
        package demo;
        public @interface End127f {
          String value();
        }
        """);
    write(root, "demo/H127f.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class H127f { }
        """);
    write(root, "demo/LitOuter127.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        import jakarta.ws.rs.Path;
        @ApplicationScoped
        public class LitOuter127 {
          static final String P127f = "/nested";
          @Note127f("@c(")
          @Path(P127f)
          @End127f(")")
          public static class Inner {
            @Inject H127f service;
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, injections.size(),
        "the real @Path(P127f) survives the nested-@Path arm's mask "
            + "(maskStringLiterals interposed — the parenless-after-"
            + "name arg is blanked but the name token stays) — the "
            + "nested resource's injection fact emits; facts: "
            + injections);
  }

  /**
   * K127g (#238 record round 14, the WITNESS-side sibling of C-p1C/E/G — the
   * changeset's fourth literal-blind mask, weakness-disposition
   * audit, RED): the K126b mint at
   * `InheritedObserverScanning.observesMethodSignatureKeys` also
   * masks the BASE's parameter text without maskStringLiterals. A
   * bean base whose `@Observes` parameter sits between the two
   * literals loses the witness through the desync and its observer
   * declines through the child bean; with the interposition the
   * witness mints. Distinct from K127c, which pins the GATE-side
   * parameter-position block, not the mint.
   */
  @Test
  void k127gWitnessMintSurvivesStringLiterals() throws IOException {
    Path root = quarkusRoot("quarkus-c-p1x/src/main/java");
    write(root, "demo/Note127g.java", """
        package demo;
        public @interface Note127g {
          String value();
        }
        """);
    write(root, "demo/End127g.java", """
        package demo;
        public @interface End127g {
          String value();
        }
        """);
    write(root, "demo/B127g.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class B127g {
          void onBase(@Note127g("@c(") @Observes String event,
              @End127g(")") String tail) { }
        }
        """);
    write(root, "demo/C127g.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class C127g extends B127g {
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        QUARKUS_OBSERVER);
    assertEquals(1, entrypoints(facts, "demo.B127g#onBase").size(),
        "the base's real @Observes between the two literals still "
            + "mints the witness (maskStringLiterals interposed at "
            + "the witness-side occurrence scan) — the base's "
            + "observer emits through the child bean; facts: "
            + facts.frameworkFacts());
  }

  /**
   * K127h (#238 record round 14, the plan-review gap the adversary found —
   * the FILE-LEVEL @Path disjunct, RED): componentOrPath's
   * `hasAnnotation(file.classAnnotationBlock(), "Path")` is a raw
   * maskless lookup. (1) A top-level class whose ONLY "resource"
   * annotation is a nested annotation VALUE —
   * `@Wrap127h(@Path("/unused"))` — is admitted today by the raw
   * match and gets a FALSE injection fact (the file-level twin of
   * K124's nested phantom; the round-10 asymmetry the docs recorded
   * as "stays raw" — the seed CLOSES it). (2) The CONTROL: a real
   * top-level `@Path("/top")` under the two-literal shape keeps its
   * injection fact through the new masked chain (the C7vu5
   * discipline at the file-level arm).
   */
  @Test
  void k127hFilePathValueDeclinesAndRealPathSurvivesLiterals() throws IOException {
    Path root = quarkusRoot("quarkus-k127h/src/main/java");
    write(root, "demo/Wrap127h.java", """
        package demo;
        import jakarta.ws.rs.Path;
        public @interface Wrap127h {
          Path value();
        }
        """);
    write(root, "demo/Note127h.java", """
        package demo;
        public @interface Note127h {
          String value();
        }
        """);
    write(root, "demo/End127h.java", """
        package demo;
        public @interface End127h {
          String value();
        }
        """);
    write(root, "demo/H127h.java", """
        package demo;
        public class H127h { }
        """);
    write(root, "demo/PhantomTop127.java", """
        package demo;
        import jakarta.inject.Inject;
        @Wrap127h(@Path("/unused"))
        public class PhantomTop127 {
          @Inject H127h service;
        }
        """);
    write(root, "demo/RealTop127.java", """
        package demo;
        import jakarta.inject.Inject;
        import jakarta.ws.rs.Path;
        @Note127h("@c(")
        @Path("/top")
        @End127h(")")
        public class RealTop127 {
          @Inject H127h service;
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("PhantomTop127#service"))
            .count(),
        "the @Wrap127h(@Path(\"/unused\")) VALUE is not a direct @Path "
            + "— the file-level arm now masks annotation arguments, "
            + "closing the file-level/nested asymmetry (the nested twin of "
            + "K124); facts: " + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("RealTop127#service"))
            .count(),
        "the real top-level @Path(\"/top\") under the two-literal "
            + "shape keeps admitting through the masked chain "
            + "(maskStringLiterals interposed — control); facts: "
            + injections);
  }

  // ------------------------------------------------------------------
  // K259 (#259 E-add-3): canonical jakarta/javax @Path identity for
  // BOTH bean-gate twins (the file-level componentOrPath disjunct and
  // the memberGatewayAllows nested arm). One shared policy; the K81
  // lookalike family (PLAN-248-review T5) lifts directly.
  // ------------------------------------------------------------------

  /**
   * K259a (#259, RED): a SAME-PACKAGE user `@Path("/x")` lookalike on a
   * top-level class — javac binds demo.Path, not jakarta.ws.rs.Path, so
   * the class is not a REST resource and its {@code @Inject} member is
   * not an injection. The simple-name file-level disjunct admits it
   * today; the canonical policy declines.
   */
  @Test
  void k259aFilePathLookalikeSamePackageDeclines() throws IOException {
    Path root = quarkusRoot("quarkus-k259a/src/main/java");
    write(root, "demo/Path.java", """
        package demo;
        public @interface Path { String value() default ""; }
        """);
    write(root, "demo/H259a.java", """
        package demo;
        public class H259a { }
        """);
    write(root, "demo/Look259a.java", """
        package demo;
        import jakarta.inject.Inject;
        @Path("/x")
        public class Look259a {
          @Inject H259a h;
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("demo.Look259a#"))
            .count(),
        "the same-package @Path lookalike is not jakarta.ws.rs.Path — "
            + "not a REST resource, no injection fact; facts: " + injections);
    assertEquals(0, injections.size(),
        "no other fact mints from the lookalike fixture; facts: " + injections);
  }

  /**
   * K259b (#259, RED): the NESTED twin — the K121 shape with the
   * jakarta import swapped for a same-package lookalike. javac binds
   * demo.Path at the nested header; the nested resource is not real and
   * neither its field nor its setter injection emits.
   */
  @Test
  void k259bNestedPathLookalikeSamePackageDeclines() throws IOException {
    Path root = quarkusRoot("quarkus-k259b/src/main/java");
    write(root, "demo/Path.java", """
        package demo;
        public @interface Path { String value() default ""; }
        """);
    write(root, "demo/Helper259b.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper259b { }
        """);
    write(root, "demo/RestOuter.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public class RestOuter {
          @Path("/nested")
          public static class NestedResource {
            @Inject Helper259b service;
            @Inject void setService(Helper259b helper) { }
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("demo.RestOuter$NestedResource#"))
            .count(),
        "the same-package lookalike on the nested header does not make "
            + "the nested type a REST resource; both field and setter "
            + "decline; facts: " + injections);
  }

  /**
   * K259c (#259, RED — the #246-B hard case): the file IMPORTS
   * jakarta.ws.rs.Path AND declares a member `@interface Path`. The
   * member shadows the single-type import inside RestOuter's body
   * (JLS 6.4.1), which covers the nested header — javac binds the
   * MEMBER, not the REST annotation. The simple-name check admits
   * today; the header-scoped guard (memberTypeShadowsImportForHeader)
   * declines.
   */
  @Test
  void k259cMemberPathNamesakeShadowsImportDeclines() throws IOException {
    Path root = quarkusRoot("quarkus-k259c/src/main/java");
    write(root, "demo/Helper259c.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper259c { }
        """);
    write(root, "demo/RestOuter.java", """
        package demo;
        import jakarta.inject.Inject;
        import jakarta.ws.rs.Path;
        public class RestOuter {
          public @interface Path { String value(); }
          @Path("/nested")
          public static class NestedResource {
            @Inject Helper259c service;
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("demo.RestOuter$NestedResource#"))
            .count(),
        "the member @interface Path shadows the import at the nested "
            + "header (JLS 6.4.1) — the simple spelling binds the "
            + "member, the nested type is not a REST resource; facts: "
            + injections);
  }

  /**
   * K259d (#259, PIN): a member `@interface Path` inside the class it
   * would shadow — at the type's OWN header the class body's scope does
   * not yet reach (JDK-4901280; javac-probed in the #246 §CR1 P1
   * guard), so the simple spelling binds the IMPORT and the class IS a
   * REST resource. Pins headerScoped=true at the file-level twin: the
   * body-scoped guard variant would decline it.
   */
  @Test
  void k259dSelfHeaderPathNamesakeKeepsImportAdmit() throws IOException {
    Path root = quarkusRoot("quarkus-k259d/src/main/java");
    write(root, "demo/H259d.java", """
        package demo;
        public class H259d { }
        """);
    write(root, "demo/Look259d.java", """
        package demo;
        import jakarta.inject.Inject;
        import jakarta.ws.rs.Path;
        @Path("/x")
        public class Look259d {
          public @interface Path { String value(); }
          @Inject H259d h;
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.Look259d#"))
            .count(),
        "the self-member namesake is out of scope at its own header "
            + "(JDK-4901280) — the import binds, the real @Path "
            + "resource's injection emits; facts: " + injections);
  }

  /**
   * K259e (#259, PIN): the javax spelling (javax.ws.rs.Path) is
   * canonical for BOTH twins — the file-level disjunct and the nested
   * arm admit a javax-annotated resource exactly like the jakarta one.
   */
  @Test
  void k259eJavaxPathSpellingAdmitsBothTwins() throws IOException {
    Path root = quarkusRoot("quarkus-k259e/src/main/java");
    write(root, "demo/H259e.java", """
        package demo;
        public class H259e { }
        """);
    write(root, "demo/Top259e.java", """
        package demo;
        import jakarta.inject.Inject;
        import javax.ws.rs.Path;
        @Path("/top")
        public class Top259e {
          @Inject H259e h;
        }
        """);
    write(root, "demo/Outer259e.java", """
        package demo;
        import jakarta.inject.Inject;
        import javax.ws.rs.Path;
        public class Outer259e {
          @Path("/nested")
          public static class Nested {
            @Inject H259e h;
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.Top259e#"))
            .count(),
        "the javax spelling is canonical — the file-level twin admits; "
            + "facts: " + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.Outer259e$Nested#"))
            .count(),
        "the javax spelling is canonical — the nested twin admits; "
            + "facts: " + injections);
  }

  /**
   * K259f (#259, PIN): the QUALIFIED spelling is shadow-proof — with a
   * same-package lookalike present, `@jakarta.ws.rs.Path("/x")` names
   * the real annotation and the resource admits (the K81
   * qualified-beats-shadow precedent, at the file-level twin).
   */
  @Test
  void k259fQualifiedJakartaPathBeatsSamePackageLookalike() throws IOException {
    Path root = quarkusRoot("quarkus-k259f/src/main/java");
    write(root, "demo/Path.java", """
        package demo;
        public @interface Path { String value() default ""; }
        """);
    write(root, "demo/H259f.java", """
        package demo;
        public class H259f { }
        """);
    write(root, "demo/Qual259f.java", """
        package demo;
        import jakarta.inject.Inject;
        @jakarta.ws.rs.Path("/x")
        public class Qual259f {
          @Inject H259f h;
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.Qual259f#"))
            .count(),
        "the qualified spelling names the real jakarta.ws.rs.Path "
            + "regardless of the same-package lookalike; facts: "
            + injections);
  }

  /**
   * K259g (#259, PIN, plan round 1 finding 1): JLS 6.4.1 row — a
   * same-package lookalike in ANOTHER compilation unit LOSES to an
   * explicit canonical import. javac binds jakarta.ws.rs.Path for the
   * simple spelling; the importer's class is a real REST resource and
   * its injection emits.
   */
  @Test
  void k259gImportBeatsSamePackagePathLookalike() throws IOException {
    Path root = quarkusRoot("quarkus-k259g/src/main/java");
    write(root, "demo/Path.java", """
        package demo;
        public @interface Path { String value() default ""; }
        """);
    write(root, "demo/H259g.java", """
        package demo;
        public class H259g { }
        """);
    write(root, "demo/Imp259g.java", """
        package demo;
        import jakarta.inject.Inject;
        import jakarta.ws.rs.Path;
        @Path("/x")
        public class Imp259g {
          @Inject H259g h;
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.Imp259g#"))
            .count(),
        "the explicit canonical import beats the same-package "
            + "lookalike (JLS 6.4.1 — import wins); facts: " + injections);
  }

  /**
   * K259h (#259, PIN, plan round 1 finding 2): a sibling top-level
   * type's member `@interface Path` is OUT OF SCOPE at another type's
   * own header (z23c10) — the import binds, the resource admits. Pins
   * the header guard's proper-ancestor boundary against a future
   * file-wide widening.
   */
  @Test
  void k259hSiblingTopLevelPathNamesakeOutOfScopeAdmits() throws IOException {
    Path root = quarkusRoot("quarkus-k259h/src/main/java");
    write(root, "demo/H259h.java", """
        package demo;
        public class H259h { }
        """);
    write(root, "demo/Sib259h.java", """
        package demo;
        import jakarta.inject.Inject;
        import jakarta.ws.rs.Path;
        @Path("/x")
        public class Sib259h {
          @Inject H259h h;
        }

        class Sibling259h {
          public @interface Path { String value(); }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.Sib259h#"))
            .count(),
        "the sibling's member namesake is out of scope at Sib259h's own "
            + "header — the import binds, the real resource admits; "
            + "facts: " + injections);
  }

  // ------------------------------------------------------------------
  // K128 (#238 seed S5): the promoted-type admission at the member gate.
  // ------------------------------------------------------------------

  /**
   * K128 (#238 record round 12, F-8, RED): a nested auto-scope-promoted bean
   * inside a `@Path` outer — an unscoped static nested class with an
   * instance `@Scheduled` method (the SchedulerProcessor auto-add-scope
   * promotion makes it a real Arc bean). Its `@Inject` members are
   * real injections the pre-round-7 file gate kept; the promotion-set
   * admission in `memberGatewayAllows` restores them at both positions
   * (top-level and nested — the same evidence, one arm before the
   * split).
   */
  @Test
  void k128AutoScopeNestedBeanInjectionEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k128/src/main/java");
    write(root, "demo/H128.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class H128 { }
        """);
    write(root, "demo/Rest128.java", """
        package demo;
        import io.quarkus.scheduler.Scheduled;
        import jakarta.inject.Inject;
        import jakarta.ws.rs.Path;
        @Path("/outer")
        public class Rest128 {
          @Path("/nested")
          public static class Inner {
            @Inject H128 service;
          }
          public static class Promoted {
            @Scheduled(every = "9s")
            void job() { }
            @Inject H128 helper;
          }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-scheduler-annotations"),
        metadata("quarkus-cdi-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.Rest128$Inner#"))
            .count(),
        "the @Path nested resource's member emits (K121 unchanged); "
            + "facts: " + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.Rest128$Promoted#helper"))
            .count(),
        "the auto-scope-promoted nested bean's @Inject member emits — "
            + "the promotion makes it a real Arc bean (the same "
            + "evidence as the observer channel's K107/K93 witnesses, "
            + "now admitted at the member arm before the split); "
            + "facts: " + injections);
  }

  /**
   * K129 (#238 record round 12, F-5, RED): a type-use-annotated anonymous
   * allocation — `new java.lang.@Mark Object() { @Produces ... }`.
   * Java 17 permits the `@` after the dot; `qualifiedIdentifierEnd`
   * previously rejected it (no anonymous range recorded, the
   * producer's anonymous gate never fired, and the top-level owner
   * was fabricated as the producer's identity). The fix delegates to
   * the INLINE type-use skipper — `qualifiedIdentifierEnd` ->
   * `segmentAfterDot` (the PMD-extracted helper) -> TextLayer08's
   * OWN `skipInlineTypeUseAnnotations` (C-p08 correction: NOT
   * TextLayer11's separate `skipTypeUseAnnotations`, which only
   * TextLayer13 uses) — when the post-dot segment starts with `@`,
   * preserving the anonymous range.
   */
  @Test
  void k129TypeUseAnnotatedAnonymousDeclines() throws IOException {
    Path root = quarkusRoot("quarkus-k129/src/main/java");
    write(root, "demo/Mark129.java", """
        package demo;
        import java.lang.annotation.ElementType;
        import java.lang.annotation.Target;
        @Target(ElementType.TYPE_USE)
        public @interface Mark129 { }
        """);
    write(root, "demo/AnonProd129.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.inject.Produces;
        @ApplicationScoped
        public class AnonProd129 {
          Object holder = new java.lang.@Mark129 Object() {
            @Produces Widget129 produce() { return null; }
          };
        }
        """);
    write(root, "demo/Widget129.java", """
        package demo;
        public class Widget129 { }
        """);
    write(root, "demo/WidgetConsumer129.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public class WidgetConsumer129 {
          @Inject Widget129 widget;
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(0, injections.stream()
            .filter(item -> item.callee().startsWith("demo.AnonProd129#produce"))
            .count(),
        "the type-use-annotated anonymous allocation's producer "
            + "ABSTAINS — the anonymous range is recorded (the fix "
            + "delegates the post-dot @ to TextLayer08's inline "
            + "skipInlineTypeUseAnnotations), "
            + "no fabricated top-level owner; facts: " + injections);
  }

  /**
   * K147 (#243 item 4, C7vvU, RED): JLS 3.5 permits WHITESPACE AROUND
   * THE DOT in a qualified annotation name — `@ demo . Mk147`. The
   * inline type-use skipper's name scan consumes identifier
   * characters and dots only, so it stops at the space, the scan
   * exits at the dot, and the anonymous allocation's range is never
   * recorded — the producer's anonymous gate never fires and the
   * top-level owner is fabricated (the K129 degrade, whitespace
   * flavor). The fix makes the name scan whitespace-aware in the
   * segment-parser style: whitespace around the dot is a SEGMENT
   * SEPARATOR, never part of a segment (`segmentAfterDot` itself is
   * already whitespace-correct — the fix touches only the name scan
   * in `skipInlineTypeUseAnnotations`). Boundary probes (bare dot
   * `@ . M` declines, `@A.B` parses identically to `@ A . B`, empty
   * segment, tabs/newlines, trailing dot, arguments arm) are
   * receipted in PLAN-243 §0.3 (8/9 RED -> 9/9 GREEN on the
   * reference tree, K129/K126 regressions green); this cell is the
   * end-to-end gate shape. The ordinary-text control is K129
   * itself.
   */
  @Test
  void k147WhitespaceQualifiedAnnotationNameTypeUseDeclines() throws IOException {
    Path root = quarkusRoot("quarkus-k147/src/main/java");
    write(root, "demo/Mk147.java", """
        package demo;
        import java.lang.annotation.ElementType;
        import java.lang.annotation.Target;
        @Target(ElementType.TYPE_USE)
        public @interface Mk147 { }
        """);
    write(root, "demo/AnonProd147.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.inject.Produces;
        @ApplicationScoped
        public class AnonProd147 {
          Object holder = new java.lang.@ demo . Mk147 Object() {
            @Produces Widget147 produce() { return null; }
          };
        }
        """);
    write(root, "demo/Widget147.java", """
        package demo;
        public class Widget147 { }
        """);
    write(root, "demo/WidgetConsumer147.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public class WidgetConsumer147 {
          @Inject Widget147 widget;
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(0, injections.stream()
            .filter(item -> item.callee().startsWith("demo.AnonProd147#produce"))
            .count(),
        "the whitespace-qualified type-use annotation's anonymous "
            + "allocation records its range (JLS 3.5: whitespace "
            + "around the dot in @ demo . Mk147 is a segment "
            + "separator), so the producer abstains and no "
            + "top-level owner is fabricated; facts: " + injections);
  }

  // ------------------------------------------------------------------
  // K130/K131/K135/K136 (#238 seed S0/S6): the internal mask chain —
  // the veto fabrication (K130), the lost-fact shapes (K131/K136),
  // the modifier survivor (K135).
  // ------------------------------------------------------------------

  /**
   * K130 (#238 record round 18 sweep, RED): the veto-token erasure — the veto
   * seam's argument mask was literal-blind, so a two-literal shape
   * swallowing the real `@jakarta.enterprise.inject.Vetoed` token
   * LOST the veto (a false-DEFINITE bean fact — the worst class:
   * the veto is the only thing standing between the class and a
   * bean registration). With the internal root fix (maskStringLiterals
   * inside maskAnnotationArguments) the veto holds.
   */
  @Test
  void k130VetoTokenSwallowedByLiteralsStillVetoes() throws IOException {
    Path root = quarkusRoot("quarkus-k130/src/main/java");
    write(root, "demo/A130.java", """
        package demo;
        public @interface A130 {
          String value();
        }
        """);
    write(root, "demo/B130.java", """
        package demo;
        public @interface B130 {
          String value();
        }
        """);
    write(root, "demo/Vetoed130.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        import jakarta.enterprise.inject.Vetoed;
        @A130("@c(")
        @Vetoed
        @B130(")")
        @ApplicationScoped
        public class Vetoed130 {
          void onEvent(@Observes String event) { }
        }
        """);
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-observer-annotations")));
    assertEquals(0, entrypoints(facts, "demo.Vetoed130#onEvent").size(),
        "the real @Vetoed between the two literals still vetoes — "
            + "a swallowed veto would let the @ApplicationScoped "
            + "class's own observer register (the K44/K45/K46 "
            + "family, the false-DEFINITE direction); facts: " + facts.frameworkFacts());
  }

  /**
   * K131 (#238 record round 18 sweep, RED): whole-file method erasure —
   * declarationMaskedSource (FileExtracts) ran the literal mask
   * AFTER the argument mask, so a field initializer literal could
   * desync the arg mask through the REST of the file and swallow a
   * REAL method declaration. With the root fix the file's beans
   * and their members survive.
   */
  @Test
  void k131WholeFileMethodSwallowedByLiteralsStillEmits() throws IOException {
    Path root = quarkusRoot("quarkus-k131/src/main/java");
    write(root, "demo/Trap131.java", """
        package demo;
        import io.quarkus.scheduler.Scheduled;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Trap131 {
          String first = "x @c(";
          @Scheduled(every = "5s")
          void tick() { }
          String last = ")";
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-scheduler-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertEquals(1, entrypoints(facts, "demo.Trap131#tick").size(),
        "the real @Scheduled method between the two field "
            + "initializer literals still emits — the whole-file "
            + "mask no longer desyncs across the method; facts: "
            + facts.frameworkFacts());
  }

  // ------------------------------------------------------------------
  // K134/K144/K145 (the anonymous-'unknown' design-ins): the member
  // gate's hoisted decline, the entrypoint blanket guard, the
  // promotion-builder skips.
  // ------------------------------------------------------------------

  /**
   * K134 (#238 record round 15, DAgU0, RED): the `unknown` sentinel
   * collision. A default-package class NAMED unknown with an
   * instance @Scheduled is a REAL promoted bean; anonymous
   * injection positions also report owner "unknown" — pre-fix
   * the promoted branch admitted the ANONYMOUS member and
   * fabricated `quarkus:injection:unknown#f(...)`. The fix is the
   * declaration-start-normalized anonymous probe hoisted to the
   * top of the Quarkus member gate: the anonymous member declines,
   * the real class's OWN member stays admitted.
   */
  @Test
  void k134AnonymousUnknownMemberDeclinesRealUnknownStays() throws IOException {
    Path root = quarkusRoot("quarkus-k134/src/main/java");
    write(root, "unknown.java", """
        import io.quarkus.scheduler.Scheduled;
        public class unknown {
          @Scheduled(every = "1s")
          public void tick() { }
          @jakarta.inject.Inject Helper134 helper;
        }
        """);
    write(root, "Helper134.java", """
        public class Helper134 { }
        """);
    write(root, "Outer134.java", """
        import jakarta.inject.Inject;
        public class Outer134 {
          Object anonymous = new Runnable() {
            @Inject Missing134 missing;
            @Override public void run() { }
          };
        }
        """);
    write(root, "Missing134.java", """
        public class Missing134 { }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-scheduler-annotations"),
        metadata("quarkus-cdi-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("unknown#helper"))
            .count(),
        "the REAL promoted class named unknown keeps its own "
            + "\u0040Inject member admitted (the anonymous probe is "
            + "declaration-start-normalized and never touches "
            + "it); facts: " + injections);
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("unknown#missing"))
            .count(),
        "the ANONYMOUS member's owner collides with the real class "
            + "name but the anonymous-position probe declines it "
            + "— no fabricated quarkus:injection:unknown#missing "
            + "fact; facts: " + injections);
  }

  /**
   * K135 (#238 record round 15, DAgU8, RED): hasModifier masked annotation
   * arguments WITHOUT maskStringLiterals — `@Note("@c(") public
   * static @End(")")` around a nested bean declaration made the
   * two-literal quote-state swallow erase the intervening `static`,
   * the nested shape checks saw a non-static member class and
   * declined a REAL nested bean's injection fact. The fix runs the
   * full C7vu5 chain in hasModifier; the finding's exact shape
   * keeps its fact, the ordinary-text control stays green.
   */
  @Test
  void k135NestedStaticModifierSurvivesStringLiterals() throws IOException {
    Path root = quarkusRoot("quarkus-k135/src/main/java");
    write(root, "demo/Note135.java", """
        package demo;
        public @interface Note135 {
          String value();
        }
        """);
    write(root, "demo/End135.java", """
        package demo;
        public @interface End135 {
          String value();
        }
        """);
    write(root, "demo/H135.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class H135 { }
        """);
    write(root, "demo/LitOuter135.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public class LitOuter135 {
          @Note135("@c(")
          public static @End135(")")
          @ApplicationScoped
          class Inner {
            @Inject H135 service;
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("LitOuter135$Inner#service"))
            .count(),
        "the modifiers between the two literals survive hasModifier "
            + "(“static” preserved — the static nested "
            + "@ApplicationScoped bean's shape check passes and its "
            + "injection fact emits; facts: " + injections);
  }

  /**
   * K136 (#238 record round 18 sweep, RED): constructor-site erasure —
   * constructorInfos masks the whole structural source, so a
   * field literal before a constructor could desync the mask and
   * swallow the constructor declaration (its @Inject parameters
   * lost). With the root fix the constructor's injection points
   * still materialize.
   */
  @Test
  void k136ConstructorSwallowedByLiteralsStillInjects() throws IOException {
    Path root = quarkusRoot("quarkus-k136/src/main/java");
    write(root, "demo/Ctor136.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public class Ctor136 {
          String trap = "x @c(";
          @Inject
          Ctor136(H136 helper) { }
          String close = ")";
        }
        """);
    write(root, "demo/H136.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class H136 { }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("Ctor136#<init>"))
            .count(),
        "the constructor between the two field literals keeps its "
            + "@Inject parameter's injection fact; facts: "
            + injections);
  }

  /**
   * K144 (#238 record round 16, DDbGM, RED): the mint-side sentinel sibling.
   * A default-package class named `unknown` with an instance
   * @Scheduled is promoted into the observer evidence set; an
   * ANONYMOUS method in another file also reports owner `unknown`
   * — pre-guard the anonymous @Observes BORROWED the real class's
   * promotion and minted `unknown#onEvent` for a method the real
   * class does not have. The declaration-start-normalized anonymous
   * guard at the observer scan declines the borrow; the real
   * class's OWN observer keeps its fact.
   */
  @Test
  void k144AnonymousObserverDoesNotBorrowUnknownPromotion() throws IOException {
    Path root = quarkusRoot("quarkus-k144/src/main/java");
    write(root, "unknown.java", """
        import io.quarkus.scheduler.Scheduled;
        import jakarta.enterprise.event.Observes;
        public class unknown {
          @Scheduled(every = "1s")
          public void tick() { }
          void onEvent(@Observes String event) { }
        }
        """);
    write(root, "Outer144.java", """
        import jakarta.enterprise.event.Observes;
        public class Outer144 {
          Object anonymous = new Runnable() {
            void onEvent(@Observes String event) { }
            @Override public void run() { }
          };
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-scheduler-annotations"),
        metadata("quarkus-cdi-observer-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    long real = entrypoints(facts, "unknown#onEvent").stream()
        .filter(item -> item.evidence().stream()
            .anyMatch(ev -> ev.path().contains("unknown.java")))
        .count();
    long borrowed = entrypoints(facts, "unknown#onEvent").stream()
        .filter(item -> item.evidence().stream()
            .anyMatch(ev -> ev.path().contains("Outer144")))
        .count();
    assertEquals(1, real,
        "the REAL promoted class's own @Observes still emits "
            + "(declaration positions are never anonymous); facts: "
            + facts.frameworkFacts());
    assertEquals(0, borrowed,
        "the ANONYMOUS method's owner string collides with the real "
            + "class but its DECLARATION POSITION is anonymous \u2014 the "
            + "guard declines the borrow, no unknown#onEvent from "
            + "Outer144's anonymous body; facts: " + facts.frameworkFacts());
  }

  /**
   * K145 (#238 record round 17, DFTIf + the plan-review F1 fold, RED): the
   * `unknown` sentinel at its LAST two admissions. A default-package
   * class named unknown with an ANONYMOUS @Scheduled initializer
   * gets a phantom promotion (the anonymous position reports owner
   * `unknown`, the shape check finds the REAL class) and its own
   * observer emits on evidence the class never earned; the
   * anonymous method's own schedule fact rides the shape arm with
   * no promotion involved. Post-fix both decline: the promotion
   * builders skip anonymous schedule declarations, and the
   * entrypoint scan skips anonymous positions outright (an
   * anonymous class is never a bean or a member in any framework's
   * bounded model). The DECLARED control (a real @Scheduled with
   * its promotion-backed observer) keeps both facts.
   */
  @Test
  void k145AnonymousSchedulePhantomPromotionDeclines() throws IOException {
    Path root = quarkusRoot("quarkus-k145/src/main/java");
    write(root, "unknown.java", """
        import io.quarkus.scheduler.Scheduled;
        import jakarta.enterprise.event.Observes;
        public class unknown {
          Object anonymous = new Runnable() {
            @Scheduled(every = "1s")
            void phantom() { }
            @Override public void run() { }
          };
          void onEvent(@Observes String event) { }
        }
        """);
    write(root, "Real145.java", """
        import io.quarkus.scheduler.Scheduled;
        import jakarta.enterprise.event.Observes;
        public class Real145 {
          @Scheduled(every = "2s")
          void tick() { }
          void onEvent(@Observes String event) { }
        }
        """);

    List<AnalysisContext.FrameworkMetadata> metadata = List.of(
        metadata("quarkus-scheduler-annotations"),
        metadata("quarkus-cdi-observer-annotations"));
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root, metadata);
    assertEquals(0, entrypoints(facts, "unknown#onEvent").size(),
        "the real class's observer gains NOTHING from the phantom "
            + "anonymous schedule — the promotion is not recorded "
            + "and no evidence exists; facts: " + facts.frameworkFacts());
    assertEquals(0, entrypoints(facts, "unknown#phantom").size(),
        "the ANONYMOUS method's own schedule fact declines too "
            + "(the shape arm resolves `unknown` to the real class; "
            + "the entrypoint scan's anonymous position guard "
            + "declines it); facts: " + facts.frameworkFacts());
    assertEquals(1, entrypoints(facts, "Real145#tick").size(),
        "the DECLARED schedule keeps its fact (control); facts: "
            + facts.frameworkFacts());
    assertEquals(1, entrypoints(facts, "Real145#onEvent").size(),
        "the real declared promotion keeps backing its observer "
            + "(control); facts: " + facts.frameworkFacts());
  }

  // ------------------------------------------------------------------
  // K250 family (issue #250): the annotation-VALUE blindness of the
  // raw injection-marker and cdiBean predicates — PLAN-250 §2/§3.
  // ------------------------------------------------------------------

  /**
   * K250a (E-add-1, field half, RED): a nested annotation VALUE —
   * `@Carrier250(@Inject)` — is not a direct injection marker. Today
   * the raw `hasInjectionAnnotation` (TextLayer13:153-157) matches the
   * `@Inject` token inside the carrier's arguments (annotation-
   * OCCURRENCE scan strips comments and masks string literals but
   * never masks annotation-argument interiors), so the field observation
   * fires and the fact mints for a plain gate-passing bean (the
   * merge-base population). Post-GREEN: the marker check runs over the
   * argument-masked block; a DIRECT `@Inject` name token survives the
   * mask (the control K250e), an argument-interior one does not.
   */
  @Test
  void k250aCarrierInjectValueOnFieldDeclines() throws IOException {
    Path root = quarkusRoot("quarkus-k250a/src/main/java");
    write(root, "demo/Carrier250a.java", """
        package demo;
        import jakarta.inject.Inject;
        public @interface Carrier250a {
          Inject value();
        }
        """);
    write(root, "demo/Bean250a.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public class Bean250a {
          @Carrier250a(@Inject) String bogus;
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("demo.Bean250a#bogus")).count(),
        "the @Carrier250a(@Inject) annotation VALUE is not a direct "
            + "injection marker — no field injection fact; facts: "
            + injections);
  }

  /**
   * K250b (E-add-1, method half, RED): the setter-shaped twin of
   * K250a. The method's annotation block carries only the carrier
   * VALUE; today the raw marker check fires, post-GREEN it declines.
   */
  @Test
  void k250bCarrierInjectValueOnMethodDeclines() throws IOException {
    Path root = quarkusRoot("quarkus-k250b/src/main/java");
    write(root, "demo/Carrier250b.java", """
        package demo;
        import jakarta.inject.Inject;
        public @interface Carrier250b {
          Inject value();
        }
        """);
    write(root, "demo/Bean250b.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public class Bean250b {
          @Carrier250b(@Inject)
          void setBogus(String value) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("demo.Bean250b#setBogus")).count(),
        "the @Carrier250b(@Inject) annotation VALUE is not a direct "
            + "injection marker — no method injection fact; facts: "
            + injections);
  }

  /**
   * K250c (E-add-1, constructor half, RED): the constructor arm of the
   * same weakness class (FIS:53/:56 — plan §2's audited sibling).
   * Quarkus selects an ANNOTATED constructor; today `@Carrier250c
   * (@Inject)` counts as annotated and the sole constructor (which
   * takes a parameter — FIS mints only when parameters are non-empty)
   * fabricates a constructor-injection fact. Post-GREEN the carrier
   * VALUE no longer annotates and nothing is selected.
   */
  @Test
  void k250cCarrierInjectValueOnQuarkusConstructorDeclines() throws IOException {
    Path root = quarkusRoot("quarkus-k250c/src/main/java");
    write(root, "demo/Carrier250c.java", """
        package demo;
        import jakarta.inject.Inject;
        public @interface Carrier250c {
          Inject value();
        }
        """);
    write(root, "demo/Bean250c.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public class Bean250c {
          @Carrier250c(@Inject)
          Bean250c(String bogus) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("demo.Bean250c#")).count(),
        "the Quarkus constructor arm does not select on a carrier "
            + "VALUE — no constructor injection fact; facts: "
            + injections);
  }

  /**
   * K250d (E-add-1, Spring constructor twin, RED — the CORRECTED
   * discriminating shape; the plan's original sole-constructor form
   * was green-on-arrival: the carrier-annotated constructor is
   * admitted via the `annotated` disjunct BOTH before and after
   * GREEN, so no observable flips — folded from the RED-probe run):
   * a Spring component with TWO constructors (both with parameters),
   * ONE carrying only `@Carrier250d(@Autowired)`. Today the raw
   * marker fires: the carrier-annotated constructor is `annotated`
   * and its injection fact mints. Post-GREEN `annotated=false` and
   * `explicit=false` — the implicit arm needs size==1, so NEITHER
   * constructor selects and the fabricated fact disappears.
   */
  @Test
  void k250dSpringCarrierValueConstructorDeclines() throws IOException {
    Path root = springRoot("spring-k250d/src/main/java");
    write(root, "demo/Carrier250d.java", """
        package demo;
        import org.springframework.beans.factory.annotation.Autowired;
        public @interface Carrier250d {
          Autowired value();
        }
        """);
    write(root, "demo/Bean250d.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.beans.factory.annotation.Autowired;
        @Component
        public class Bean250d {
          @Carrier250d(@Autowired)
          Bean250d(String bogus) { }
          Bean250d(Integer other) { }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, root,
        SPRING_LISTENER);
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("demo.Bean250d#")).count(),
        "the Spring constructor arm does not select on a carrier "
            + "VALUE — today the raw marker makes the carrier-annotated "
            + "constructor 'annotated' and it mints; with the masked "
            + "check neither it (annotated=false) nor the implicit "
            + "arm (size==2) selects; facts: " + injections);
  }

  /**
   * K250e (E-add-1 relaxation window, the PLAN-248 T3 probe shape
   * `Outer3$Nested#bogus`, RED): a CANDIDATE nested type inside a
   * NON-candidate abstract outer, whose field's only injection
   * evidence is the carrier VALUE. The nested candidacy is REAL
   * (`@ApplicationScoped` direct), so the #248 member gateway admits
   * the owner; the fabrication is the raw marker check on the value.
   * Post-GREEN the observation declines — net-new-on-the-relaxation-
   * window fact gone.
   */
  @Test
  void k250eRelaxationWindowCarrierValueFieldDeclines() throws IOException {
    Path root = quarkusRoot("quarkus-k250e/src/main/java");
    write(root, "demo/Carrier250e.java", """
        package demo;
        import jakarta.inject.Inject;
        public @interface Carrier250e {
          Inject value();
        }
        """);
    write(root, "demo/Outer250e.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        public abstract class Outer250e {
          @ApplicationScoped
          public static class Nested250e {
            @Carrier250e(@Inject) String bogus;
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(0, injections.stream()
            .filter(item -> item.caller()
                .contains("demo.Outer250e$Nested250e#bogus")).count(),
        "the nested candidate's carrier-VALUE field is not an "
            + "injection — the raw marker fabricated it on the #248 "
            + "relaxation window; facts: " + injections);
  }

  /**
   * K250f (E-add-1 no-regression control): the direct `@Inject` keeps
   * firing after the marker check masks annotation arguments — the
   * annotation NAME token survives the mask, and the RAW block still
   * reaches the qualifier consumers (the @Named argument value is
   * read from the raw annotation block, not the masked marker view —
   * the issue's original-block-preservation constraint, pinned
   * end-to-end through the qualifier value).
   */
  @Test
  void k250fDirectInjectWithNamedValueStillEmitsQualifier() throws IOException {
    Path root = quarkusRoot("quarkus-k250f/src/main/java");
    write(root, "demo/Bean250f.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        import jakarta.inject.Named;
        @ApplicationScoped
        public class Bean250f {
          @Inject @Named("custom") String service;
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.Bean250f#service")).count(),
        "the DIRECT @Inject still fires under the masked marker check "
            + "(control); facts: " + injections);
    assertTrue(injections.stream()
            .anyMatch(item -> item.caller().contains("demo.Bean250f#service")
                && item.evidence().stream()
                    .anyMatch(evidence -> "Named:custom"
                        .equals(evidence.attributes().get("qualifiers")))),
        "the @Named(\"custom\") qualifier VALUE is still read from the RAW "
            + "block (original-block preservation, control); facts: "
            + injections);
  }

  /**
   * K250g (E-add-2, file-level half, RED — the PLAN-248 T4 merge-base
   * population): a top-level class whose ONLY bean-defining evidence
   * is the `@Carrier250g(@ApplicationScoped)` VALUE. Today the raw
   * `cdiBean` (TextLayer13:146-150) counts the value occurrence, the
   * file gate admits, and the member's REAL `@Inject` fact mints.
   * Post-GREEN the type is not a bean candidate — both the file gate
   * and the fact-level member gateway decline, and no injection fact
   * exists for a non-bean's member.
   */
  @Test
  void k250gCarrierScopeValueTopLevelNotABean() throws IOException {
    Path root = quarkusRoot("quarkus-k250g/src/main/java");
    write(root, "demo/Carrier250g.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        public @interface Carrier250g {
          ApplicationScoped value();
        }
        """);
    write(root, "demo/Bean250g.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @Carrier250g(@ApplicationScoped)
        public class Bean250g {
          @Inject String real;
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("demo.Bean250g#real")).count(),
        "the @Carrier250g(@ApplicationScoped) VALUE is not bean-defining "
            + "evidence — no top-level candidate, no member injection "
            + "fact; facts: " + injections);
  }

  /**
   * K250h (E-add-2, relaxation window — the PLAN-248 T4 probe shape
   * `Outer4$Nested#real`, RED): a NESTED type inside a non-candidate
   * abstract outer whose ONLY bean-defining evidence is the carrier
   * VALUE, with a REAL `@Inject` member. Today the nested arm admits
   * through the raw `cdiBeanDeclared` (FIS:223 → FES:572-578 →
   * cdiBeanDeclared:594-597) and the resolved-callee injection fact
   * mints. Post-GREEN the nested type is not a candidate, the
   * fallback @Path arm declines, and the fact-level filter drops it.
   */
  @Test
  void k250hCarrierScopeValueNestedCandidateDeclines() throws IOException {
    Path root = quarkusRoot("quarkus-k250h/src/main/java");
    write(root, "demo/Carrier250h.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        public @interface Carrier250h {
          ApplicationScoped value();
        }
        """);
    write(root, "demo/Outer250h.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        public abstract class Outer250h {
          @Carrier250h(@ApplicationScoped)
          public static class Nested250h {
            @Inject String real;
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(0, injections.stream()
            .filter(item -> item.caller()
                .contains("demo.Outer250h$Nested250h#real")).count(),
        "the nested carrier-VALUE type is not a bean candidate — the "
            + "member gateway declines (T4's relaxation-window fact "
            + "gone); facts: " + injections);
  }

  /**
   * K250i (E-add-2, inherited-observer arm, RED — every IOS:154-168
   * conjunct spelled: class kind, NOT vetoed (IOS:162-163 returns
   * true before cdiBeanDeclared), abstract modifier, a canonical
   * @Observes method, and the base's ONLY bean-defining evidence =
   * the carrier VALUE — on the CLASS-level block cdiBeanDeclared reads
   * (file.classAnnotationBlock, FES:592; the first draft put it on the
   * method and pinned nothing — folded from the RED-probe run)): today `cdiBeanDeclared` (IOS:167 → FES:592)
   * counts the VALUE, the base witnesses, and the CONCRETE @ApplicationScoped
   * subclass gains the inherited-observer entrypoint fact. Post-GREEN
   * the base is not bean-evidenced and the witness declines. The #172
   * base arm stays shape/veto-BLIND — one shared policy inside
   * cdiBean, never forked between call sites (issue constraint).
   */
  @Test
  void k250iCarrierScopeValueBaseWitnessesNothing() throws IOException {
    Path root = quarkusRoot("quarkus-k250i/src/main/java");
    write(root, "demo/Carrier250i.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        public @interface Carrier250i {
          ApplicationScoped value();
        }
        """);
    write(root, "demo/Base250i.java", """
        package demo;
        import jakarta.enterprise.event.Observes;
        import jakarta.enterprise.context.ApplicationScoped;
        @Carrier250i(@ApplicationScoped)
        public abstract class Base250i {
          void onEvent(@Observes String event) { }
        }
        """);
    write(root, "demo/Child250i.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child250i extends Base250i {
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        QUARKUS_OBSERVER);
    List<SemanticCallFacts.Fact> inherited = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("framework_entrypoint"))
        .filter(item -> item.callee().contains("onEvent"))
        .toList();
    assertEquals(0, inherited.size(),
        "the carrier-VALUE base is not bean-annotated — the abstract "
            + "arm's cdiBeanDeclared declines and the concrete "
            + "subclass inherits no observer entrypoint; facts: "
            + inherited);
  }

  /**
   * K250j (E-add-2 no-regression controls, GREEN expected at RED
   * time too): DIRECT bean-defining annotations still admit under
   * the masked cdiBean — the annotation NAME token survives
   * (`@Named("custom")` keeps the type a bean), and an @ApplicationScoped
   * spelled inside a STRING literal still declines (maskStringLiterals
   * is already in the internal chain — the boundary pin). The
   * UNCLOSED `@Carrier(@ApplicationScoped` leak is documented here but
   * pinned by AnnotationMarkerPolicyTest's DIRECT cells — an e2e
   * fixture cannot carry an unclosed paren through javac (impl-review
   * round 1, finding 1).
   */
  @Test
  void k250jDirectScopeControlsUnderMaskedCdiBean() throws IOException {
    Path root = quarkusRoot("quarkus-k250j/src/main/java");
    write(root, "demo/NamedBean250j.java", """
        package demo;
        import jakarta.inject.Inject;
        import jakarta.inject.Named;
        @Named("custom")
        public class NamedBean250j {
          @Inject String service;
        }
        """);
    write(root, "demo/StringScope250j.java", """
        package demo;
        public class StringScope250j {
          String note = "@ApplicationScoped";
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("demo.NamedBean250j#service"))
            .count(),
        "@Named(\"custom\") stays bean-defining — the name token survives "
            + "the argument mask (control); facts: " + injections);
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("demo.StringScope250j#"))
            .count(),
        "an @ApplicationScoped inside a STRING literal was never "
            + "bean evidence and stays declined (boundary control); "
            + "facts: " + injections);
  }
  // ------------------------------------------------------------------
  // K250k (issue #250 A-add, RED): the qualified anonymous allocation
  // with type arguments on BOTH segments is K129's shape family —
  // `new Outer250k<String>.Inner250k<Integer>(){ ... }` is legal Java
  // (verified by javac probe; the `new Outer<String>().Inner` spelling
  // is NOT) but anonymousConstructorOpening records no range for it:
  // qualifiedIdentifierEnd returns AT the `<`, one group is consumed,
  // and the final `(`-check fails at the `.` (PLAN-248-review section 1
  // T6). The anonymous body's @Produces member is then attributed to
  // the TOP-LEVEL owner — the position-blind fabrication K129 closed
  // for the type-use-annotation shape. Post-GREEN the range records
  // and the producer abstains like every other anonymous body. The
  // cells assert the world AS IT IS for the range list this analysis
  // consumes; sibling #246-A owns its own arm-guard rebase.
  // ------------------------------------------------------------------

  /**
   * K250k: the qualified-generics anonymous allocation's producer
   * ABSTAINS once its anonymous range is recorded.
   */
  @Test
  void k250kQualifiedGenericAnonymousProducerDeclines() throws IOException {
    Path root = quarkusRoot("quarkus-k250k/src/main/java");
    write(root, "demo/Outer250k.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.inject.Produces;
        @ApplicationScoped
        public class Outer250k<T> {
          class Inner250k<U> { }
          Object holder = new Outer250k<String>.Inner250k<Integer>() {
            @Produces Widget250k produce() { return null; }
          };
        }
        """);
    write(root, "demo/Widget250k.java", """
        package demo;
        public class Widget250k { }
        """);
    write(root, "demo/WidgetConsumer250k.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public class WidgetConsumer250k {
          @Inject Widget250k widget;
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(0, injections.stream()
            .filter(item -> item.callee().startsWith("demo.Outer250k#produce"))
            .count(),
        "the qualified-generics anonymous allocation's producer ABSTAINS "
            + "— its anonymous range records (the A-add fix) and the "
            + "@Produces member is never the top-level owner's; facts: "
            + injections);
  }
  /**
   * K250l (E-add-1, the Resource disjunct discriminator — impl-review
   * round 1, finding 2: a regression masking only Inject/Autowired
   * over the direct block would pass K250a-e and keep the third
   * marker's VALUE blindness; the carrier's value type is a
   * USER-DEFINED demo.Resource so the simple name is exactly what the
   * marker matches and the fixture compiles without jakarta.annotation):
   * a `@Carrier250l(@Resource)` VALUE is not a direct injection
   * marker. Green under the shipped one-mask policy (all three
   * disjuncts share one masked block); RED if only the first two
   * disjuncts ever get masked.
   */
  @Test
  void k250lCarrierResourceValueOnFieldDeclines() throws IOException {
    Path root = quarkusRoot("quarkus-k250l/src/main/java");
    write(root, "demo/Resource.java", """
        package demo;
        public @interface Resource { }
        """);
    write(root, "demo/Carrier250l.java", """
        package demo;
        public @interface Carrier250l {
          Resource value();
        }
        """);
    write(root, "demo/Bean250l.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Bean250l {
          @Carrier250l(@Resource) String bogus;
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("demo.Bean250l#bogus")).count(),
        "the @Carrier250l(@Resource) annotation VALUE is not a direct "
            + "injection marker — the Resource disjunct carries the "
            + "same masked-marker policy as Inject/Autowired; facts: "
            + injections);
  }

  /**
   * K250m (CodeRabbit round 1 on PR #252, discussion_r4901749612 —
   * E-add-2 completeness): the shared masker's annotation-NAME pattern
   * is ASCII-only and admits no `$` (TextLayer07:152-153 post-GREEN), so K250g's exact
   * shape under a Unicode-named carrier still fabricates bean evidence
   * TODAY: the mask fails to recognize `@ΩCarrier250m`, leaves the
   * argument interior visible, cdiBean counts the nested
   * `@ApplicationScoped` VALUE, the file gate admits, and the member's
   * REAL @Inject fact mints. The fixture carries the LITERAL U+03A9
   * character (UTF-8 bytes) — PLAN-250 section 9.2's load-bearing
   * encoding note: a raw six-character \\u03a9 escape TEXT would spell a
   * backslash name neither pattern matches and pin nothing. The route
   * is encoding-safe (Files.writeString UTF-8, adapter Files.readString
   * UTF-8, advisory javac pins -encoding UTF-8). GREEN: the masker's
   * name pattern widens to \p{javaJavaIdentifierStart}/
   * \p{javaJavaIdentifierPart} (the JLS 3.8 classes; strict superset,
   * $ and Unicode gain masking) and this cell flips with it.
   */
  @Test
  void k250mUnicodeCarrierScopeValueTopLevelNotABean() throws IOException {
    Path root = quarkusRoot("quarkus-k250m/src/main/java");
    write(root, "demo/ΩCarrier250m.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        public @interface ΩCarrier250m {
          ApplicationScoped value();
        }
        """);
    write(root, "demo/Bean250m.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ΩCarrier250m(@ApplicationScoped)
        public class Bean250m {
          @Inject String real;
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("demo.Bean250m#real")).count(),
        "the @\u03a9Carrier250m(@ApplicationScoped) VALUE is not bean-defining "
            + "evidence — the widened name class (JLS 3.8) lets the mask "
            + "blank a Unicode-named carrier's arguments; facts: "
            + injections);
  }

  /**
   * K250n (CodeRabbit round 2 on PR #252 — E-add-2 completeness for
   * whitespace-qualified carrier names): `@ demo . Carrier250n
   * (@ApplicationScoped)` COMPILES (JLS 3.5 token separation + JLS 6.5
   * qualified-name joins; own javac probe under the pinned Temurin
   * 17.0.21.1) but the masker's pattern matches only up to the first
   * whitespace, so the argument interior survives the mask and cdiBean
   * counts the nested VALUE TODAY — the file-level gate admits and
   * Bean250n#real's REAL @Inject fact mints. Post-GREEN the ws-tolerant
   * bounded pattern blanks the interior and this cell flips.
   */
  @Test
  void k250nWsQualifiedCarrierScopeValueTopLevelNotABean() throws IOException {
    Path root = quarkusRoot("quarkus-k250n/src/main/java");
    write(root, "demo/Carrier250n.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        public @interface Carrier250n {
          ApplicationScoped value();
        }
        """);
    write(root, "demo/Bean250n.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ demo . Carrier250n(@ApplicationScoped)
        public class Bean250n {
          @Inject String real;
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, root,
        List.of(metadata("quarkus-cdi-annotations")));
    List<SemanticCallFacts.Fact> injections = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("demo.Bean250n#real")).count(),
        "the ws-qualified @demo . Carrier250n(@ApplicationScoped) VALUE is not "
            + "bean-defining evidence — the widened, bounded mask blanks "
            + "the whitespace-qualified carrier's arguments; facts: "
            + injections);
  }
}
