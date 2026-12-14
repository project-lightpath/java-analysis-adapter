package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * The #267 registry-c generated-matrix support (RED stage): the
 * test-declared row specs the GREEN registry will carry, and the
 * shared fixture/assertion builders for the three mechanism harnesses
 * (quartz textual, ServiceLoader javac-bound, Router DSL javac-bound).
 * Per PLAN-267 §5: the trust matrix is derived PER BINDING MECHANISM,
 * not from the annotation-identity template.
 *
 * <p>RED discipline: this class plus the three harness test classes
 * are TESTS-ONLY (zero production edits); the row specs here are the
 * same data the production {@code RegistrationCallSiteRegistry} will
 * carry at GREEN, where {@link #rows()} re-points at the production
 * declaration (one source of truth — the AnnotationSurfaceMatrixSupport
 * precedent).
 */
final class RegistrationCallSiteMatrixSupport {

  /** The binding mechanism that discovers a row's sites (PLAN-267 §2). */
  enum Mechanism { TEXTUAL_RECEIVER, JAVAC_BOUND }

  /** The argument shape a row's site binds (PLAN-267 §2). */
  enum ArgumentShape { FIRST_ARG_CLASS_LITERAL, HANDLER_METHOD_REFERENCE }

  /** The enclosing-site admission gate (PLAN-267 §2). */
  enum SiteGate { QUARTZ_REGISTRAR_BEAN, NONE, ROUTER_BEAN_RETURN }

  /** The fact channel a row's sites feed (PLAN-267 §2). */
  enum Channel { FRAMEWORK_ENTRYPOINT, PROVIDER_LANE }

  /** One declarative registration call-site row: the identity data the adapters consume. */
  record RowSpec(
      String receiverFqn,
      String method,
      Mechanism mechanism,
      ArgumentShape argument,
      SiteGate siteGate,
      String handlerInterfaceFqn,
      String gateReturnFqn,
      Channel channel,
      SemanticCallFacts.Certainty ceiling,
      String rationale) {

    RowSpec {
      if (handlerInterfaceFqn == null && argument == ArgumentShape.HANDLER_METHOD_REFERENCE) {
        throw new IllegalArgumentException("handlerInterfaceFqn required: " + receiverFqn);
      }
      if (gateReturnFqn == null && siteGate == SiteGate.ROUTER_BEAN_RETURN) {
        throw new IllegalArgumentException("gateReturnFqn required: " + receiverFqn);
      }
    }
  }

  /**
   * The four registry-c rows — RED form: test-declared (GREEN re-points
   * at the production {@code RegistrationCallSiteRegistry}).
   */
  static List<RowSpec> rows() {
    return List.of(
        new RowSpec("org.quartz.JobBuilder", "newJob",
            Mechanism.TEXTUAL_RECEIVER, ArgumentShape.FIRST_ARG_CLASS_LITERAL,
            SiteGate.QUARTZ_REGISTRAR_BEAN, null, null,
            Channel.FRAMEWORK_ENTRYPOINT, SemanticCallFacts.Certainty.POSSIBLE,
            "#267: the Quartz registrar seam retires into the textual row"
                + " (behavior identical; the Z-cell + e2e quartz-registrar arbiter)."),
        new RowSpec("java.util.ServiceLoader", "load",
            Mechanism.JAVAC_BOUND, ArgumentShape.FIRST_ARG_CLASS_LITERAL,
            SiteGate.NONE, null, null,
            Channel.PROVIDER_LANE, SemanticCallFacts.Certainty.DEFINITE,
            "#267: the javac-bound ServiceLoader discovery retires into the row;"
                + " the provider-lane DEFINITE ladder (isUnique:136-151) is preserved,"
                + " never downgraded — attestation chains require DEFINITE roots."),
        new RowSpec(
            "org.springframework.web.servlet.function.RouterFunctions", "route",
            Mechanism.JAVAC_BOUND, ArgumentShape.HANDLER_METHOD_REFERENCE,
            SiteGate.ROUTER_BEAN_RETURN,
            "org.springframework.web.servlet.function.HandlerFunction",
            "org.springframework.web.servlet.function.RouterFunction",
            Channel.FRAMEWORK_ENTRYPOINT, SemanticCallFacts.Certainty.POSSIBLE,
            "#267: the Router DSL-referenced handlers (the #266 hybrid-fit call:"
                + " bean IMPLEMENTATIONS stay registry-b's SPI super-type rows)."),
        new RowSpec(
            "org.springframework.web.reactive.function.server.RouterFunctions", "route",
            Mechanism.JAVAC_BOUND, ArgumentShape.HANDLER_METHOD_REFERENCE,
            SiteGate.ROUTER_BEAN_RETURN,
            "org.springframework.web.reactive.function.server.HandlerFunction",
            "org.springframework.web.reactive.function.server.RouterFunction",
            Channel.FRAMEWORK_ENTRYPOINT, SemanticCallFacts.Certainty.POSSIBLE,
            "#267: the reactive Router DSL row (the spike receipt, both variants)."));
  }

  /** The receiver simple name ("JobBuilder") of one row. */
  static String simpleName(RowSpec row) {
    String fqn = row.receiverFqn();
    return fqn.substring(fqn.lastIndexOf('.') + 1);
  }

  /** The package prefix of one FQN ("org.quartz"). */
  static String pkgOf(String fqn) {
    return fqn.substring(0, fqn.lastIndexOf('.'));
  }

  // ------------------------------------------------------------------
  // Shared fixture / analysis builders (the zero-edit ruling: carry
  // own builders, the E2eFixtureSupport / AnnotationSurfaceMatrixSupport
  // precedent).
  // ------------------------------------------------------------------

  /** Writes one fixture source file under {@code root}. */
  static void write(Path root, String relative, String source) throws IOException {
    Path path = root.resolve(relative);
    Files.createDirectories(path.getParent());
    Files.writeString(path, source);
  }

  /** The Quartz + Spring annotation stubs every quartz fixture carries (the e2e two-gate-arm-a shape). */
  static void quartzStubs(Path root) throws IOException {
    write(root, "org/quartz/Job.java", """
        package org.quartz;
        public interface Job { void execute(JobExecutionContext context) throws JobExecutionException; }
        """);
    write(root, "org/quartz/JobDetail.java", """
        package org.quartz;
        public interface JobDetail {}
        """);
    write(root, "org/quartz/JobExecutionContext.java", """
        package org.quartz;
        public class JobExecutionContext {}
        """);
    write(root, "org/quartz/JobExecutionException.java", """
        package org.quartz;
        public class JobExecutionException extends Exception {}
        """);
    write(root, "org/quartz/JobBuilder.java", """
        package org.quartz;
        public class JobBuilder {
          public static JobBuilder newJob(Class<? extends Job> type) { return new JobBuilder(); }
          public JobDetail build() { return null; }
        }
        """);
    springContextStubs(root);
  }

  /** The Spring @Bean/@Configuration annotation stubs. */
  static void springContextStubs(Path root) throws IOException {
    write(root, "org/springframework/context/annotation/Bean.java", """
        package org.springframework.context.annotation;
        public @interface Bean {}
        """);
    write(root, "org/springframework/context/annotation/Configuration.java", """
        package org.springframework.context.annotation;
        public @interface Configuration {}
        """);
    write(root, "org/springframework/stereotype/Component.java", """
        package org.springframework.stereotype;
        public @interface Component {}
        """);
  }

  /** The demo Quartz job every quartz fixture registers (arm A: implements org.quartz.Job). */
  static void quartzJob(Path root) throws IOException {
    write(root, "demo/MyJob.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class MyJob implements Job {
          public void execute(JobExecutionContext context) throws JobExecutionException {}
        }
        """);
  }

  /** The functional-router stubs for one variant ("servlet" or "reactive"). */
  static void routerStubs(Path root, String variant) throws IOException {
    String pkg = switch (variant) {
      case "servlet" -> "org.springframework.web.servlet.function";
      case "reactive" -> "org.springframework.web.reactive.function.server";
      default -> throw new IllegalArgumentException(variant);
    };
    String dir = pkg.replace('.', '/');
    write(root, dir + "/ServerRequest.java", """
        package %s;
        public interface ServerRequest { }
        """.formatted(pkg));
    write(root, dir + "/RequestPredicates.java", """
        package %s;
        public final class RequestPredicates {
          public static RequestPredicate GET(String pattern) { return null; }
          public interface RequestPredicate { }
        }
        """.formatted(pkg));
    write(root, dir + "/HandlerFunction.java", """
        package %s;
        @FunctionalInterface
        public interface HandlerFunction<T> { T handle(ServerRequest request); }
        """.formatted(pkg));
    write(root, dir + "/RouterFunction.java", """
        package %s;
        import java.util.Optional;
        @FunctionalInterface
        public interface RouterFunction<T> {
          Optional<HandlerFunction<T>> route(ServerRequest request);
        }
        """.formatted(pkg));
    write(root, dir + "/RouterFunctions.java", """
        package %s;
        public final class RouterFunctions {
          public static <T> RouterFunction<T> route(
              RequestPredicates.RequestPredicate predicate, HandlerFunction<T> handler) {
            return null;
          }
          public static <T> Builder<T> route() { return new Builder<>(); }
          public static final class Builder<T> {
            public Builder<T> GET(String pattern, HandlerFunction<T> handler) { return this; }
            public RouterFunction<T> build() { return null; }
          }
        }
        """.formatted(pkg));
  }

  /** Quartz facts for one fixture root (SPRING_BOOT, spring-quartz-job-registrations observed). */
  static SemanticCallFacts quartzFacts(Path temp, Path sourceRoot) {
    return analyze(temp, sourceRoot, List.of("spring-quartz-job-registrations"));
  }

  /** Router facts for one fixture root (SPRING_BOOT; the router family observed or not). */
  static SemanticCallFacts routerFacts(Path temp, Path sourceRoot, boolean metadataObserved) {
    return analyze(temp, sourceRoot,
        metadataObserved ? List.of("spring-router-function-registrations") : List.of());
  }

  private static SemanticCallFacts analyze(Path temp, Path sourceRoot, List<String> metadataIds) {
    List<AnalysisContext.FrameworkMetadata> metadata = metadataIds.stream()
        .map(id -> new AnalysisContext.FrameworkMetadata(
            id, "source_annotations", AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"))
        .toList();
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id("k267-matrix")
        .framework(AnalysisContext.Framework.SPRING_BOOT)
        .frameworkVersion("2.7.18")
        .fixtureId("k267-generated-matrix")
        .javaRelease(17)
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
  // Shared assertion helpers (the framework_entrypoint channel).
  // ------------------------------------------------------------------

  /** The framework_entrypoint facts whose callee matches. */
  static List<SemanticCallFacts.Fact> entrypoints(SemanticCallFacts facts, String callee) {
    return facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("framework_entrypoint"))
        .filter(item -> item.callee().equals(callee))
        .toList();
  }

  /** Asserts the exact entrypoint count for one callee. */
  static void assertEntrypointCount(SemanticCallFacts facts, String callee, int expected) {
    List<SemanticCallFacts.Fact> found = entrypoints(facts, callee);
    assertEquals(expected, found.size(),
        "entrypoint count for " + callee + "; facts: " + found);
  }

  /** Asserts one entrypoint exists at the expected certainty with the expected evidence kinds. */
  static void assertEntrypoint(SemanticCallFacts facts, String callee,
      SemanticCallFacts.Certainty certainty, List<String> evidenceKinds) {
    List<SemanticCallFacts.Fact> found = entrypoints(facts, callee);
    assertEquals(1, found.size(), "exactly one entrypoint for " + callee + "; facts: " + found);
    assertEquals(certainty, found.get(0).certainty(), "certainty for " + callee);
    List<String> kinds = found.get(0).evidence().stream()
        .map(SemanticCallFacts.Evidence::kind)
        .distinct()
        .sorted()
        .toList();
    assertEquals(evidenceKinds.stream().sorted().toList(), kinds,
        "evidence kinds for " + callee);
  }

  /** Asserts NO entrypoint exists for the callee (the decline-direction assert). */
  static void assertNoEntrypoint(SemanticCallFacts facts, String callee) {
    assertTrue(entrypoints(facts, callee).isEmpty(),
        "no entrypoint expected for " + callee + "; facts: " + entrypoints(facts, callee));
  }

  /** True when one callee's entrypoint evidence carries an attribute key. */
  static boolean entrypointEvidenceHasAttribute(
      SemanticCallFacts facts, String callee, String attributeKey) {
    return entrypoints(facts, callee).stream()
        .flatMap(item -> item.evidence().stream())
        .anyMatch(item -> item.attributes().containsKey(attributeKey));
  }

  /** Compiles one or more standalone sources into {@code classesDir} (the classpath-origin helper). */
  static void compile(List<Path> sources, Path classesDir) throws IOException {
    javax.tools.JavaCompiler compiler = javax.tools.ToolProvider.getSystemJavaCompiler();
    Files.createDirectories(classesDir);
    List<String> arguments = new java.util.ArrayList<>();
    arguments.add("-d");
    arguments.add(classesDir.toString());
    for (Path source : sources) {
      arguments.add(source.toString());
    }
    assertTrue(compiler.run(null, null, null, arguments.toArray(new String[0])) == 0,
        "fixture pre-compile failed: " + sources);
  }

  private RegistrationCallSiteMatrixSupport() {}
}
