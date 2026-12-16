package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.stream.Stream;
import javax.tools.JavaCompiler;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

/**
 * Shared machinery for e2e fixture scenarios: copies a fixture directory out
 * of the SOURCE tree (fixtures live under {@code src/test/resources/e2e};
 * issue #231: never the maven-copied classpath tree, which
 * process-test-resources overwrites without deleting removed files — stale
 * copies there must be unread), compiles its sources in-JVM, and builds the
 * scenario's {@link AnalysisContext}. Originally extracted verbatim from
 * the former {@code ServiceLoaderEndToEndTest} (REFACTOR, issue #153 step
 * 3); the scenario runner is now the sole consumer.
 */
final class E2eFixtureSupport {

  private E2eFixtureSupport() {}

  /**
   * The e2e fixture SOURCE root (issue #231): {@code
   * src/test/resources/e2e}, resolved against the test JVM's working
   * directory (the module base directory under surefire, {@code make}
   * recipes, and plain {@code mvn} invocations). Discovery, fixture
   * copy, and the orphan check all read this tree — the git-truth —
   * never the maven-copied {@code target/test-classes} tree. Fail-loud
   * on a non-directory (a launcher with a foreign working directory
   * must be visible, never silent).
   */
  static Path e2eSourceRoot() throws IOException {
    Path root = Path.of("src/test/resources/e2e").toAbsolutePath().normalize();
    if (!Files.isDirectory(root)) {
      throw new IOException("e2e fixture source root not found at "
          + root + " (the suite reads src/test/resources/e2e; run tests"
          + " from the module base directory)");
    }
    return root;
  }

  /**
   * Copies the source-tree fixture {@code e2e/<group>/<fixture>} to
   * {@code destination}. Fail-loud when the scenario directory is
   * missing (#231: the source tree, never the stale classpath copy).
   */
  static Path copyFixture(String group, String fixture, Path destination) throws IOException {
    Path root = e2eSourceRoot().resolve(group).resolve(fixture);
    if (!Files.isDirectory(root)) {
      throw new IOException("missing e2e fixture (source tree): "
          + group + "/" + fixture + " — " + root);
    }
    try (Stream<Path> paths = Files.walk(root)) {
      for (Path source : paths.sorted().toList()) {
        Path target = destination.resolve(root.relativize(source).toString());
        if (Files.isDirectory(source, LinkOption.NOFOLLOW_LINKS)) {
          Files.createDirectories(target);
        } else {
          Files.createDirectories(target.getParent());
          Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING,
              LinkOption.NOFOLLOW_LINKS);
        }
      }
    }
    return destination;
  }

  /** The fixture release every e2e context declares (javaRelease 17). */
  static final String FIXTURE_RELEASE = "17";

  /**
   * The compiler options every fixture compile uses, minus the per-invocation
   * output directory. The compile cache keys on exactly these options, so
   * they must come from one place (PLAN-153: key = source-set contents +
   * compiler options).
   */
  static List<String> fixtureCompilerOptions() {
    return List.of("--release", FIXTURE_RELEASE);
  }

  /** Compiles every {@code .java} under every {@code sourceRoots} into {@code classes}. */
  static void compileFixture(List<Path> sourceRoots, Path classes) throws IOException {
    Files.createDirectories(classes);
    JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
    if (compiler == null) {
      throw new IllegalStateException("a JDK compiler is required for the e2e fixture");
    }
    try (StandardJavaFileManager manager = compiler.getStandardFileManager(null, null, null)) {
      List<Path> sources;
      try (Stream<Path> paths = sourceRoots.stream().flatMap(root -> {
        try {
          return Files.walk(root);
        } catch (IOException error) {
          throw new IllegalStateException("cannot walk fixture source root: " + root, error);
        }
      })) {
        sources = paths.filter(path -> path.toString().endsWith(".java")).sorted().toList();
      }
      List<String> options = new ArrayList<>(fixtureCompilerOptions());
      options.add("-d");
      options.add(classes.toString());
      javax.tools.DiagnosticCollector<javax.tools.JavaFileObject> diagnostics =
          new javax.tools.DiagnosticCollector<>();
      boolean compiled = compiler.getTask(
          null,
          manager,
          diagnostics,
          options,
          null,
          manager.getJavaFileObjectsFromPaths(sources)).call();
      assertTrue(compiled, "e2e fixture compilation failed: " + sourceRoots
          + " — javac diagnostics: " + diagnostics.getDiagnostics());
    }
  }

  /**
   * Builds the minimal plain e2e {@link AnalysisContext}: production scope,
   * no framework metadata. Scenario kinds that need metadata (service-loader)
   * use {@link #serviceLoaderContext}.
   */
  static AnalysisContext plainContext(String scenarioId, Path fixtureRoot, Path classes) {
    Path sourceRoot = fixtureRoot.resolve("src/main/java");
    return AnalysisContext.builder()
        .id("e2e-" + scenarioId)
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("e2e-scenario")
        .javaRelease(17)
        .repositoryRoot(fixtureRoot)
        .applicationClasses(classes)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
  }

  /**
   * Builds the generated-source e2e {@link AnalysisContext} (PLAN-153 step 7
   * paired legs): plain context plus, when {@code includeGeneratedRoot} is
   * set, the {@code src/generated/java} generated source root declared and
   * the {@code quarkus-generated-source-root} metadata observed — the state
   * a real build hands off when generated sources are part of the analyzed
   * set. The excluded leg omits both, so the generated root is neither
   * compiled (different source set, different cache key by construction)
   * nor scanned.
   */
  static AnalysisContext generatedContext(String scenarioId, Path fixtureRoot, Path classes,
      boolean includeGeneratedRoot) {
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id("e2e-" + scenarioId)
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("e2e-scenario")
        .javaRelease(17)
        .repositoryRoot(fixtureRoot)
        .applicationClasses(classes)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", fixtureRoot.resolve("src/main/java"),
            AnalysisContext.Scope.PRODUCTION, true);
    if (includeGeneratedRoot) {
      builder
          .generatedSourceRoot("src/generated/java", fixtureRoot.resolve("src/generated/java"),
              AnalysisContext.Scope.PRODUCTION, true, true)
          .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
              "quarkus-generated-source-root",
              "generated_source_root",
              AnalysisContext.MetadataStatus.OBSERVED,
              "src/generated/java"));
    }
    return builder
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
  }

  /**
   * Builds the build-profile e2e {@link AnalysisContext} (PLAN-153 step 8
   * paired legs): both a PRODUCTION-scoped root ({@code src/main/java}) and
   * a TEST-scoped root ({@code src/test/java}) are declared, and the leg's
   * {@code analysisScope} selects which one strict-equality root filtering
   * includes. {@code selectedProfile} rides along as metadata only
   * (SemanticCallFacts records it; no model code filters on it).
   */
  static AnalysisContext scopedContext(String scenarioId, Path fixtureRoot, Path classes,
      AnalysisContext.Scope scope) {
    return AnalysisContext.builder()
        .id("e2e-" + scenarioId)
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("e2e-scenario")
        .javaRelease(17)
        .repositoryRoot(fixtureRoot)
        .applicationClasses(classes)
        .selectedProfile(scope == AnalysisContext.Scope.TEST ? "test" : "production")
        .analysisScope(scope)
        .sourceRoot("src/main/java", fixtureRoot.resolve("src/main/java"),
            AnalysisContext.Scope.PRODUCTION, true)
        .sourceRoot("src/test/java", fixtureRoot.resolve("src/test/java"),
            AnalysisContext.Scope.TEST, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
  }

  /**
   * Builds the issue #154 scope-mismatch e2e {@link AnalysisContext}:
   * the service-loader context shape, but {@code analysisScope=TEST}
   * with ONLY the PRODUCTION {@code src/main/java} root declared —
   * strict-equality root filtering includes zero roots, the condition
   * the {@code source_tree_zero_included_source_roots} diagnostic makes
   * visible.
   */
  static AnalysisContext scopeMismatchContext(String scenarioId, Path fixtureRoot,
      Path classes) {
    Path sourceRoot = fixtureRoot.resolve("src/main/java");
    return AnalysisContext.builder()
        .id("scope-mismatch-e2e-" + scenarioId)
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("scope-mismatch-e2e")
        .javaRelease(17)
        .repositoryRoot(fixtureRoot)
        .applicationClasses(classes)
        .selectedProfile("test")
        .analysisScope(AnalysisContext.Scope.TEST)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "service-loader-resources",
            "service_loader_descriptor",
            AnalysisContext.MetadataStatus.OBSERVED,
            "src/main/resources/META-INF/services"))
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
  }

  /**
   * Builds the CDI injection e2e {@link AnalysisContext}: plain context plus
   * the observed Quarkus Arc bean registry declaration and a versioned
   * binding payload selecting the unique bean for the fixture's constructor
   * injection point (the framework metadata a real Arc deployment supplies).
   */
  static AnalysisContext cdiContext(String scenarioId, Path fixtureRoot, Path classes) {
    Path sourceRoot = fixtureRoot.resolve("src/main/java");
    return AnalysisContext.builder()
        .id("e2e-" + scenarioId)
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("e2e-scenario")
        .javaRelease(17)
        .repositoryRoot(fixtureRoot)
        .applicationClasses(classes)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-cdi-annotations",
            "quarkus_cdi_annotations",
            AnalysisContext.MetadataStatus.OBSERVED,
            "src/main/java"))
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-arc-bean-index",
            "quarkus_arc_bean_index",
            AnalysisContext.MetadataStatus.OBSERVED,
            "src/main/resources/META-INF/arc-beans"))
        .frameworkBindingMetadata(new AnalysisContext.FrameworkBindingMetadata(
            "0.1.0",
            List.of(new AnalysisContext.BindingCandidateMetadata(
                "demo.DefaultGreeter",
                "demo.DefaultGreeter",
                List.of("demo.Greeter"),
                List.of(),
                "class",
                Boolean.TRUE,
                false,
                false)),
            List.of(new AnalysisContext.ResolvedBindingMetadata(
                "binding-demo-greeter",
                "demo.App",
                "Greeter",
                0,
                "demo.DefaultGreeter")),
            List.of()))
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
  }

  /**
   * Builds the Quarkus REST e2e {@link AnalysisContext}: plain context plus
   * the observed REST source-annotation family. The registration metadata
   * ({@code quarkus-rest-registration}) is deliberately NOT captured — a
   * real deployment's route registry is runtime state — so route facts stay
   * POSSIBLE with {@code registrationMetadataObserved=false}.
   */
  static AnalysisContext quarkusRestContext(String scenarioId, Path fixtureRoot,
      Path classes) {
    Path sourceRoot = fixtureRoot.resolve("src/main/java");
    return AnalysisContext.builder()
        .id("e2e-" + scenarioId)
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("e2e-scenario")
        .javaRelease(17)
        .repositoryRoot(fixtureRoot)
        .applicationClasses(classes)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-rest-annotations",
            "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED,
            "src/main/java"))
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-rest-registration",
            "runtime_or_build_metadata",
            AnalysisContext.MetadataStatus.NOT_CAPTURED,
            null))
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
  }

  /**
   * Builds the Quarkus consume-event e2e {@link AnalysisContext}: plain
   * context plus the observed consume-event source-annotation family —
   * the state a real Quarkus deployment hands off when
   * {@code io.quarkus.vertx.ConsumeEvent} sources are part of the
   * analyzed set. Mirrors {@link #quarkusRestContext}'s
   * source-annotations declaration (the NOT_CAPTURED registration-family
   * pattern is deliberately not carried over: an undeclared family id
   * reads as not observed). The family-separation scenarios pair this
   * with {@link #quarkusObserverContext}.
   */
  static AnalysisContext quarkusConsumeEventContext(String scenarioId, Path fixtureRoot,
      Path classes) {
    Path sourceRoot = fixtureRoot.resolve("src/main/java");
    return AnalysisContext.builder()
        .id("e2e-" + scenarioId)
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("e2e-scenario")
        .javaRelease(17)
        .repositoryRoot(fixtureRoot)
        .applicationClasses(classes)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-consume-event-annotations",
            "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED,
            "src/main/java"))
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
  }

  /**
   * Builds the Quarkus CDI-observer e2e {@link AnalysisContext}: plain
   * context plus the observed observer source-annotation family (the
   * {@code @Observes} spelling set). Mirrors {@link #quarkusRestContext}.
   */
  static AnalysisContext quarkusObserverContext(String scenarioId, Path fixtureRoot,
      Path classes) {
    Path sourceRoot = fixtureRoot.resolve("src/main/java");
    return AnalysisContext.builder()
        .id("e2e-" + scenarioId)
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("e2e-scenario")
        .javaRelease(17)
        .repositoryRoot(fixtureRoot)
        .applicationClasses(classes)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-cdi-observer-annotations",
            "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED,
            "src/main/java"))
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
  }

  /**
   * Builds the Quarkus scheduler e2e {@link AnalysisContext}: plain
   * context plus the observed scheduler source-annotation family (the
   * {@code io.quarkus.scheduler.Scheduled} spelling set). Mirrors
   * {@link #quarkusRestContext}.
   */
  static AnalysisContext quarkusSchedulerContext(String scenarioId, Path fixtureRoot,
      Path classes) {
    Path sourceRoot = fixtureRoot.resolve("src/main/java");
    return AnalysisContext.builder()
        .id("e2e-" + scenarioId)
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("e2e-scenario")
        .javaRelease(17)
        .repositoryRoot(fixtureRoot)
        .applicationClasses(classes)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-scheduler-annotations",
            "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED,
            "src/main/java"))
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
  }

  /**
   * Builds the Quarkus event-bus e2e {@link AnalysisContext}: plain
   * context plus BOTH listener source-annotation families (consume-event
   * and CDI observer) — the state a real deployment hands off when both
   * mechanism families are in the analyzed set. The union/dual-class and
   * both-families decline scenarios use this; the family-separation
   * scenarios pin the single-family legs.
   */
  static AnalysisContext quarkusEventBusContext(String scenarioId, Path fixtureRoot,
      Path classes) {
    Path sourceRoot = fixtureRoot.resolve("src/main/java");
    return AnalysisContext.builder()
        .id("e2e-" + scenarioId)
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("e2e-scenario")
        .javaRelease(17)
        .repositoryRoot(fixtureRoot)
        .applicationClasses(classes)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-consume-event-annotations",
            "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED,
            "src/main/java"))
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-cdi-observer-annotations",
            "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED,
            "src/main/java"))
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
  }

  /**
   * Builds the Spring listener e2e {@link AnalysisContext}: Spring Boot
   * 2.7.18 with ONLY the {@code spring-listener-annotations} family
   * observed — the family that gates the listener certainty ladder — so
   * listener mechanisms emit at POSSIBLE while the quartz family stays
   * unobserved. Mirrors {@link #quarkusSchedulerContext}.
   */
  static AnalysisContext springListenerContext(String scenarioId, Path fixtureRoot,
      Path classes) {
    Path sourceRoot = fixtureRoot.resolve("src/main/java");
    return AnalysisContext.builder()
        .id("e2e-" + scenarioId)
        .framework(AnalysisContext.Framework.SPRING_BOOT)
        .frameworkVersion("2.7.18")
        .fixtureId("e2e-scenario")
        .javaRelease(17)
        .repositoryRoot(fixtureRoot)
        .applicationClasses(classes)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "spring-listener-annotations",
            "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED,
            "src/main/java"))
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
  }

  /**
   * Builds the Spring Quartz e2e {@link AnalysisContext}: Spring Boot
   * 2.7.18 with the {@code spring-quartz-job-registrations} family
   * observed — the family that gates the two-gate quartz registrar
   * ladder (the scan itself is Spring-only regardless of this family).
   * Mirrors {@link #quarkusSchedulerContext}.
   */
  static AnalysisContext springQuartzContext(String scenarioId, Path fixtureRoot,
      Path classes) {
    Path sourceRoot = fixtureRoot.resolve("src/main/java");
    return AnalysisContext.builder()
        .id("e2e-" + scenarioId)
        .framework(AnalysisContext.Framework.SPRING_BOOT)
        .frameworkVersion("2.7.18")
        .fixtureId("e2e-scenario")
        .javaRelease(17)
        .repositoryRoot(fixtureRoot)
        .applicationClasses(classes)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "spring-quartz-job-registrations",
            "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED,
            "src/main/java"))
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
  }

  /**
   * Builds the Spring functional-router e2e {@link AnalysisContext}:
   * Spring Boot 2.7.18 with the
   * {@code spring-router-function-registrations} family observed —
   * the family that gates the #267 Router DSL entrypoint ladder at
   * POSSIBLE (the quartz ladder precedent; the #160 entrypoint
   * ceiling). Mirrors {@link #springQuartzContext}.
   */
  static AnalysisContext springWebFnContext(String scenarioId, Path fixtureRoot,
      Path classes) {
    Path sourceRoot = fixtureRoot.resolve("src/main/java");
    return AnalysisContext.builder()
        .id("e2e-" + scenarioId)
        .framework(AnalysisContext.Framework.SPRING_BOOT)
        .frameworkVersion("2.7.18")
        .fixtureId("e2e-scenario")
        .javaRelease(17)
        .repositoryRoot(fixtureRoot)
        .applicationClasses(classes)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "spring-router-function-registrations",
            "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED,
            "src/main/java"))
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
  }

  /**
   * Builds the Spring e2e {@link AnalysisContext}: Spring Boot 2.7.18 (the
   * matrix framework baseline) with the source-level annotation families
   * observed — bean, web, and the Spring Data repository contract — while
   * the MVC handler-mapping registration metadata is deliberately NOT
   * captured (runtime container state), so route facts stay POSSIBLE with
   * {@code registrationMetadataObserved=false}. Mirrors {@link #cdiContext}
   * for the annotation-metadata half; binding metadata is added per
   * scenario only if promotion requires it.
   */
  static AnalysisContext springContext(String scenarioId, Path fixtureRoot, Path classes) {
    return springContextBuilder(scenarioId, fixtureRoot, classes).build();
  }

  /** The {@link #springContext} builder body, shared with the binding-metadata kind. */
  private static AnalysisContext.Builder springContextBuilder(
      String scenarioId, Path fixtureRoot, Path classes) {
    Path sourceRoot = fixtureRoot.resolve("src/main/java");
    return AnalysisContext.builder()
        .id("e2e-" + scenarioId)
        .framework(AnalysisContext.Framework.SPRING_BOOT)
        .frameworkVersion("2.7.18")
        .fixtureId("e2e-scenario")
        .javaRelease(17)
        .repositoryRoot(fixtureRoot)
        .applicationClasses(classes)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "spring-bean-annotations",
            "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED,
            "src/main/java"))
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "spring-web-annotations",
            "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED,
            "src/main/java"))
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "spring-data-repository-contract",
            "source_interface_metadata",
            AnalysisContext.MetadataStatus.OBSERVED,
            "src/main/java"))
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "spring-mvc-handler-mappings",
            "runtime_or_build_metadata",
            AnalysisContext.MetadataStatus.NOT_CAPTURED,
            null))
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting());
  }

  /**
   * Builds the Spring e2e {@link AnalysisContext} carrying the scenario's
   * sidecar-declared binding metadata (PLAN-258): the {@link #springContext}
   * annotation families (the {@code spring-bean-annotations} OBSERVED marker
   * among them) plus the {@code frameworkBindingMetadata} envelope mapped to
   * {@link AnalysisContext} records. The envelope is sidecar-validated
   * (primary key spellings) and the builder supplies the accepted
   * {@code schemaVersion "0.1.0"} — both it and the record default it when
   * absent, and any other value fails the load.
   */
  static AnalysisContext springBindingMetadataContext(
      String scenarioId, Path fixtureRoot, Path classes, JsonNode envelope) {
    AnalysisContext.Builder builder = springContextBuilder(scenarioId, fixtureRoot, classes);
    if (envelope != null) {
      List<AnalysisContext.BindingCandidateMetadata> candidates = new ArrayList<>();
      for (Iterator<JsonNode> it = envelope.path("candidates").elements(); it.hasNext();) {
        JsonNode row = it.next();
        candidates.add(new AnalysisContext.BindingCandidateMetadata(
            row.path("id").asText(),
            row.path("candidateType").asText(),
            stringList(row.path("contracts")),
            stringList(row.path("qualifiers")),
            row.path("kind").asText(),
            textOrNull(row.path("declaringType")),
            textOrNull(row.path("producerMethod")),
            textOrNull(row.path("producerSignature")),
            stringList(row.path("profiles")),
            stringList(row.path("conditions")),
            booleanOrNull(row.path("active")),
            row.path("alternative").asBoolean(false),
            row.path("primary").asBoolean(false),
            null,
            null));
      }
      List<AnalysisContext.ResolvedBindingMetadata> bindings = new ArrayList<>();
      for (Iterator<JsonNode> it = envelope.path("resolvedBindings").elements(); it.hasNext();) {
        JsonNode row = it.next();
        bindings.add(new AnalysisContext.ResolvedBindingMetadata(
            row.path("id").asText(),
            row.path("injectionOwner").asText(),
            textOrNull(row.path("injectionMember")),
            row.path("injectionType").asText(),
            row.path("parameterIndex").isMissingNode() || row.path("parameterIndex").isNull()
                ? null : Integer.valueOf(row.path("parameterIndex").asInt()),
            stringList(row.path("qualifiers")),
            row.path("candidateId").asText(),
            booleanOrNull(row.path("selected")),
            booleanOrNull(row.path("active")),
            textOrNull(row.path("selectionReason")),
            null,
            null));
      }
      builder.frameworkBindingMetadata(new AnalysisContext.FrameworkBindingMetadata(
          envelope.path("schemaVersion").asText("0.1.0"),
          candidates,
          bindings,
          List.of()));
    }
    return builder.build();
  }

  private static List<String> stringList(JsonNode node) {
    List<String> values = new ArrayList<>();
    for (Iterator<JsonNode> it = node.elements(); it.hasNext();) {
      values.add(it.next().asText());
    }
    return values;
  }

  private static String textOrNull(JsonNode node) {
    return node.isMissingNode() || node.isNull() ? null : node.asText();
  }

  private static Boolean booleanOrNull(JsonNode node) {
    return node.isMissingNode() || node.isNull() ? null : Boolean.valueOf(node.asBoolean());
  }

  /**
   * Builds the ServiceLoader e2e {@link AnalysisContext} for a prepared
   * fixture root (copied, compiled), matching the context the lane has
   * always used.
   */
  static AnalysisContext serviceLoaderContext(String scenarioId, Path fixtureRoot,
      Path classes) {
    Path sourceRoot = fixtureRoot.resolve("src/main/java");
    return AnalysisContext.builder()
        .id("service-loader-e2e-" + scenarioId)
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("service-loader-e2e")
        .javaRelease(17)
        .repositoryRoot(fixtureRoot)
        .applicationClasses(classes)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "service-loader-resources",
            "service_loader_descriptor",
            AnalysisContext.MetadataStatus.OBSERVED,
            "src/main/resources/META-INF/services"))
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
  }
}
