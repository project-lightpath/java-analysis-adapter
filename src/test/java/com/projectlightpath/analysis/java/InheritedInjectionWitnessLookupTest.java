package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * #243 CodeRabbit round-4 4905615075 (K159's focused lookup cell):
 * the e2e K159 asserts the end-to-end state, but under the #247
 * string-aware field scanner the string-twin point is never MINTED
 * — so the e2e assertions alone can no longer prove the WITNESS
 * LOOKUP's own defense (CodeRabbit round-1 CR-6: a literal-twin
 * observation sharing a real member's NAME must not mint through
 * {@code witnessed}). This unit cell hands the lookup a
 * literal-offset point directly — the exact observation the mint
 * would have produced pre-#247 — and asserts the anchor probe
 * declines it while the REAL point of the same owner and member
 * name admits with its classification.
 */
final class InheritedInjectionWitnessLookupTest {
  @TempDir
  Path temp;

  @Test
  void literalTwinPointDeclinesAtTheWitnessLookup() throws IOException {
    Path sourceRoot = temp.resolve("quarkus-k159b/src/main/java");
    write(sourceRoot, "demo/Helper159b.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper159b { }
        """);
    write(sourceRoot, "demo/Base159b.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class Base159b {
          @Inject Helper159b widget;
          Object doc = "snippet: @Inject Helper159b widget;";
        }
        """);
    write(sourceRoot, "demo/Child159b.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child159b extends Base159b { }
        """);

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
    SourceMetadataScanner scanner = new SourceMetadataScanner(context);
    List<SourceMetadataScannerState.InjectionPoint> points =
        scanner.injectionPoints(AnalysisContext.Framework.QUARKUS);

    java.util.Map<String, java.util.Set<InheritedInjectionKeys.WitnessedMember>> witnesses =
        InheritedInjectionScanning.inheritedInjectionWitnesses(
            scanner, Set.of(), Set.of(), points);

    SourceMetadataScannerState.InjectionPoint real = points.stream()
        .filter(point -> point.member().equals("widget"))
        .findFirst()
        .orElseThrow(() -> new AssertionError(points.toString()));
    assertEquals(
        InheritedInjectionScanning.WitnessedAdmission.WITNESSED_CERTAIN,
        InheritedInjectionScanning.witnessedAdmission(scanner, real, witnesses),
        "the REAL field's point admits at the lookup with the "
            + "witnessed-CERTAIN classification (fields never flow "
            + "the claim machinery); witnesses: " + witnesses);

    // The hand-built literal-offset twin — the observation the
    // pre-#247 mint produced from the doc literal: the SAME owner
    // and member NAME as the real witnessed field, anchored at the
    // '@' INSIDE the string literal.
    String source = real.file().source();
    int interior = source.indexOf("snippet: @Inject");
    int twinOffset = source.indexOf("@Inject", interior);
    SourceMetadataScannerState.InjectionPoint twin =
        new SourceMetadataScannerState.InjectionPoint(
            real.file(), List.of(), real.line(), twinOffset,
            real.ownerType(), "widget", "field", List.of(),
            JavacAbstentionEvidence.NONE);
    assertEquals(
        InheritedInjectionScanning.WitnessedAdmission.NOT_WITNESSED,
        InheritedInjectionScanning.witnessedAdmission(scanner, twin, witnesses),
        "the literal-twin point (same owner, same member NAME, "
            + "anchor inside the string literal) DECLINES at the "
            + "witness lookup — the masked-vs-raw anchor probe sees "
            + "a blanked anchor char (a real declaration's anchor "
            + "is structural code, identical across the mask). "
            + "Removing the lookup defense goes red HERE even "
            + "though the #247 mint closure keeps the e2e twin "
            + "from ever being minted; witnesses: " + witnesses);
  }

  private static void write(Path root, String relative, String source) throws IOException {
    Path file = root.resolve(relative);
    Files.createDirectories(file.getParent());
    Files.writeString(file, source);
  }
}
