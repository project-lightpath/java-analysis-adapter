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

  /**
   * #243 CodeRabbit round-5 on thread 4904627078 (K175's
   * qualification): a FOCUSED cell isolating the WITNESS LOOKUP's
   * own defense against an anonymous-position point. In the real
   * pipeline such a point is unreachable TWICE over — the mint
   * declines the anonymous owner (#246 item A) and the member gate's
   * anonymousPosition probe rejects it before the lookup — so the
   * e2e K175 can only check the overall result. This hand-built
   * cell pins the LOOKUP LAYER directly: a point anchored inside an
   * anonymous body, sharing the member NAME with a genuinely
   * witnessed field, checked against a witness map that DELIBERATELY
   * CONTAINS an entry for the anonymous marker owner (stronger than
   * reality — the real map never holds the marker key, since
   * memberKeysByOwner is built from minted points only) — the
   * scope-gate defense at witnessedAdmission must decline it anyway.
   */
  @Test
  void anonymousPositionPointDeclinesAtTheWitnessLookup() throws IOException {
    Path sourceRoot = temp.resolve("quarkus-k187/src/main/java");
    write(sourceRoot, "demo/Helper187.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Helper187 { }
        """);
    write(sourceRoot, "demo/Base187.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped
        public abstract class Base187 {
          @Inject Helper187 ghost;
        }
        """);
    write(sourceRoot, "demo/Child187.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child187 extends Base187 { }
        """);
    write(sourceRoot, "demo/Outer187.java", """
        package demo;
        import jakarta.inject.Inject;
        public class Outer187 {
          Object holder = new Runnable() {
            @Inject Helper187 ghost;
            @Override public void run() { }
          };
        }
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
        .filter(point -> point.member().equals("ghost"))
        .filter(point -> "demo.Base187".equals(point.ownerType()))
        .findFirst()
        .orElseThrow(() -> new AssertionError(points.stream()
            .map(p -> p.ownerType() + "#" + p.member()).toList().toString()));
    assertEquals(
        InheritedInjectionScanning.WitnessedAdmission.WITNESSED_CERTAIN,
        InheritedInjectionScanning.witnessedAdmission(scanner, real, witnesses),
        "the REAL base field's point admits at the lookup with the "
            + "witnessed-CERTAIN classification; witnesses: " + witnesses);

    // The hand-built anonymous-position twin: anchored at the '@' of
    // the @Inject INSIDE the anonymous body, owner = the #246-A
    // non-collidable anonymous marker, member NAME shared with the
    // real witnessed field.
    var outerFile = scanner.files().stream()
        .filter(f -> f.path().endsWith("Outer187.java"))
        .findFirst().orElseThrow();
    int anonOffset = outerFile.source()
        .indexOf("@Inject", outerFile.source().indexOf("new Runnable()"));
    SourceMetadataScannerState.InjectionPoint anon =
        new SourceMetadataScannerState.InjectionPoint(
            outerFile, List.of(), 4, anonOffset,
            SourceMetadataScanner.ANONYMOUS_OWNER, "ghost", "field", List.of(),
            JavacAbstentionEvidence.NONE);
    // A witness map DELIBERATELY holding an entry for the marker
    // owner (stronger than any real map — the real map never holds
    // the marker key). The lookup must STILL decline the point.
    java.util.Map<String, java.util.Set<InheritedInjectionKeys.WitnessedMember>>
        augmented = new java.util.HashMap<>(witnesses);
    augmented.put(SourceMetadataScanner.ANONYMOUS_OWNER, Set.of(
        new InheritedInjectionKeys.WitnessedMember("ghost", true)));
    assertEquals(
        InheritedInjectionScanning.WitnessedAdmission.NOT_WITNESSED,
        InheritedInjectionScanning.witnessedAdmission(scanner, anon, augmented),
        "the anonymous-position point declines at the witness LOOKUP "
            + "itself — the type-member scope gate fails it even when "
            + "a (never-real) map entry matches the marker owner and "
            + "member name. In the real pipeline the point is "
            + "unreachable twice over (the #246-A mint decline and "
            + "the gate's anonymousPosition probe); this cell pins "
            + "the defense-in-depth layer BELOW those, isolated per "
            + "the round-5 qualification (4904627078).");
  }

  private static void write(Path root, String relative, String source) throws IOException {
    Path file = root.resolve(relative);
    Files.createDirectories(file.getParent());
    Files.writeString(file, source);
  }
}
