package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.Isolated;

/**
 * The 3b flag-off twins — the degradation pins of the constructor-shape
 * and producer-seam surfaces a deployment that opts out of the javac
 * mirror keeps byte-identically (the opt-out contract: no key gained,
 * no fact lost). The lane-file boundary keeps these twins OUT of the
 * 2b flag-off file — their own slice, their own lane.
 *
 * <p>The suite's test methods run CONCURRENTLY (junit-platform.properties),
 * so a {@code flpath.java.symbolindex} flip is safe only inside an
 * {@code @Isolated} + {@code SAME_THREAD} class — the
 * Jep512LaunchProtocolFlagOffTest precedent; the flag-ON counterparts
 * live in FrameworkEntrypointFactsTest (c1, the m2 family).
 *
 * <p>Flag hygiene (the 2b lane's discipline, file-local): a FRESH root
 * and context per cell, the property saved and restored around the run
 * ({@code JSSI.of} reads the property per call; the arbiter memos are
 * keyed per scanner instance). The save/restore mechanics are static
 * helpers whose capture RETURNS to the caller: {@code optOut()} returns
 * the incoming value, {@code restore} restores it verbatim (null clears,
 * a set value is restored — never a blind clear). The lifecycle owns its
 * capture; a test body never writes it. A single {@code @AfterEach}
 * restores-then-checks: the flag reads its pre-test value after every
 * cell.
 */
@Isolated
@Execution(ExecutionMode.SAME_THREAD)
final class ConstructorShapeDegradationFlagOffTest {
  private static final String FLAG = "flpath.java.symbolindex";

  @TempDir
  Path temp;

  private String incomingFlag;
  private String preTestFlag;

  /** Returns the incoming value; the lifecycle owns its own capture. */
  private static String optOut() {
    String incoming = System.getProperty(FLAG);
    System.setProperty(FLAG, "false");
    return incoming;
  }

  /** Restores verbatim: null clears, a set value is restored. */
  private static void restore(String incoming) {
    if (incoming == null) {
      System.clearProperty(FLAG);
    } else {
      System.setProperty(FLAG, incoming);
    }
  }

  @BeforeEach
  void optOutBeforeEach() {
    preTestFlag = System.getProperty(FLAG);
    incomingFlag = optOut();
  }

  /**
   * Restore-then-check: the flag reads its pre-test value after every
   * cell. The check basis is the pre-test record, captured before the
   * opt-out — a clobbered capture restores the wrong value and the
   * check fires.
   */
  @AfterEach
  void restoreAndCheck() {
    restore(incomingFlag);
    assertEquals(preTestFlag, System.getProperty(FLAG),
        "the flag must read its pre-test value after every cell");
  }

  private static void write(Path root, String relative, String source)
      throws IOException {
    Path path = root.resolve(relative);
    Files.createDirectories(path.getParent());
    Files.writeString(path, source);
  }

  /** Fixture-local jakarta stubs: the clean-premise cells compile against them. */
  private static void writeJakartaStubs(Path root) throws IOException {
    write(root, "jakarta/inject/Inject.java", """
        package jakarta.inject;
        public \u0040interface Inject { }
        """);
    write(root, "jakarta/enterprise/context/ApplicationScoped.java", """
        package jakarta.enterprise.context;
        public \u0040interface ApplicationScoped { }
        """);
  }

  private SemanticCallFacts analyzeQuarkus(Path sourceRoot) {
    AnalysisContext context = AnalysisContext.builder()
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
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-cdi-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"))
        .build();
    return new JavaAnalysisAdapter().analyze(context, AnalysisGraph.empty());
  }

  private static List<SemanticCallFacts.Fact> injectionFacts(SemanticCallFacts facts) {
    return facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
  }

  /**
   * C3 (the k424 no-mint preserved flag-off): with the mirror opted
   * out, the TEXTUAL member extraction keeps dropping every
   * {@code $}-containing method name — a legal method named
   * {@code A$B} with a wildcard-bound {@code @Inject} mints NOTHING
   * (the false-NEGATIVE safe direction; the extraction blindness is
   * framework-independent — the flag-on blindness pin is c1's cell,
   * Spring/@Autowired, and the shape here is its Quarkus twin).
   * The mirror-primary member table flips the flag-on pin; flag-off
   * deployments keep the textual behavior byte-identically — this pin
   * guards that degradation branch. Keep-behavior PIN: expected PASS
   * pre- and post-fix. Control: the plain-named genuine method in the
   * same class keeps its textual wildcard admit.
   */
  @Test
  void c3DollarNameMethodStaysTextuallyInvisibleFlagOff()
      throws IOException {
    Path root = temp.resolve("quarkus-c3/src/main/java");
    writeJakartaStubs(root);
    write(root, "demo/WidgetC3.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        \u0040ApplicationScoped
        public class WidgetC3 { }
        """);
    write(root, "demo/HostC3.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.*;
        \u0040ApplicationScoped
        public class HostC3 {
          \u0040Inject
          void A$B(WidgetC3 widget) { }
          \u0040Inject
          void genuine(WidgetC3 widget) { }
        }
        """);
    SemanticCallFacts facts = analyzeQuarkus(root);
    List<SemanticCallFacts.Fact> injections = injectionFacts(facts);
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("HostC3#A$B")).count(),
        "flag-off: the TEXTUAL extraction drops the $-name method —"
            + " the no-mint is preserved byte-identically (the"
            + " degradation layer; the false-NEGATIVE safe direction,"
            + " receipted in the c1 cell flag-on); facts: " + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("HostC3#genuine"))
            .count(),
        "control: the plain-named genuine method keeps its textual"
            + " wildcard admit; facts: " + injections);
  }

  /**
   * M2-off (the flag-off twin of the m2 producer-seam family,
   * keep-behavior PIN): with the mirror opted out, the wildcard
   * {@code @Produces} on a COMPILED_ERRORS-shaped file ADMITS through
   * the TEXTUAL degradation path — the flag-on compiled-state consult
   * never fires without a mirror, and flag-off deployments keep the
   * textual behavior byte-identically. Expected PASS pre- and
   * post-fix.
   */
  @Test
  void m2OffWildcardProducesErrorFileKeepsTheDegradationAdmit()
      throws IOException {
    Path root = temp.resolve("quarkus-m2off-producer-degradation/src/main/java");
    writeJakartaStubs(root);
    write(root, "jakarta/enterprise/inject/Produces.java", """
        package jakarta.enterprise.inject;
        public \u0040interface Produces { }
        """);
    write(root, "demo/WidgetM2.java", """
        package demo;
        public class WidgetM2 { }
        """);
    write(root, "demo/ProducerM2.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.inject.*;
        \u0040ApplicationScoped
        public class ProducerM2 {
          \u0040Produces
          WidgetM2 make() { return null; }
          int broken() { return undefinedSymbol(); }
        }
        """);
    SourceMetadataScanner scanner = new SourceMetadataScanner(
        AnalysisContext.builder()
            .framework(AnalysisContext.Framework.QUARKUS)
            .frameworkVersion("3.40.1")
            .id("quarkus-production")
            .fixtureId("quarkus-m2off-producer-degradation")
            .javaRelease(17)
            .repositoryRoot(temp)
            .applicationClasses(temp.resolve("classes"))
            .selectedProfile("production")
            .analysisScope(AnalysisContext.Scope.PRODUCTION)
            .sourceRoot("src/main/java", root,
                AnalysisContext.Scope.PRODUCTION, true)
            .dependencyClasspathRequired(false)
            .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
                "quarkus-cdi-annotations", "source_annotations",
                AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"))
            .provenance(AnalysisContext.Provenance.forTesting())
            .build());
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.ProducerM2").orElseThrow();
    String block = SourceMetadataScanner.methods(file).stream()
        .filter(method -> method.name().equals("make"))
        .findFirst().orElseThrow().annotationBlock();
    assertTrue(SourceMetadataScannerTextLayer12.cdiProducerAnnotation(
            scanner, file, "demo.ProducerM2", "make", block),
        "flag-off: the mirror is absent — the wildcard producer "
            + "admit stands through the TEXTUAL degradation path "
            + "(byte-identical flag-off behavior; the fixture's"
            + " compiled-errors premise is the flag-on twin's pin —"
            + " the divergence pair)");
  }
}
