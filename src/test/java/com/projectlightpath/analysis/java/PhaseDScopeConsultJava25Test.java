package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * D1 (PLAN-354 §5.3 Phase D, cell d1; provenance: the PLAN-370-CR14 T4
 * receipt — planned as k434 in CR14:841 but never landed in any tree
 * (round-2 finding 8), built FRESH in the FIX batch; k433 is the
 * landed SIMPLE twin): the COMPACT-UNIT DOTTED shape —
 * {@code implements Outer.Markers} where {@code Outer} is an
 * implicit-class member (javaRelease=25). Legal Java (javac-probed
 * D1: the implicit class owns its members; the binding's binary
 * rendering is {@code Compact$Outer$Markers}) but the textual walk
 * falls through every arm (P16 empty-joins: the implicit name is not
 * source-referenceable, so the root {@code $} never converts — the
 * k433-javadoc residual), and the owner-side consult SKIPS on the
 * unresolved spelling — a false ADMIT (the T4/k429 receipt class).
 * The mirror-backed scope consult resolves it natively → the
 * rendering feeds the member check and the member
 * {@code @interface Inject} vetoes the wildcard — DECLINE.
 * Controls: a spelling the holder does not implement answers empty;
 * the rendering feeds {@code inheritedMemberDeclarationBinds} (the
 * member annotation binds — the veto chain, the k433 precedent).
 *
 * <p>FIX batch M7 (lane wiring): the fixture's compact-source-file
 * syntax needs a release-25 javac, so the cell lives in its OWN
 * {@code java25}-tagged class (the Java25ResolverAccuracyTest
 * precedent — the java25 lanes' {@code -Dtest} lists enumerate
 * CLASSES, so a method tag inside FrameworkEntrypointFactsTest would
 * never run in the lane): it runs in {@code make adapter-coverage}'s
 * JDK-25 phase and {@code make java25-e2e}, and is EXCLUDED from the
 * JDK-17-pinned default execution, where the mirror would clamp and
 * the consult answer empty. RED_05 receipt: pre-GREEN_04 the consult
 * stub answered empty (the walk's world).
 */
@Tag("java25")
final class PhaseDScopeConsultJava25Test {
  @TempDir
  Path temp;

  private static void write(Path root, String relative, String source)
      throws IOException {
    Path path = root.resolve(relative);
    Files.createDirectories(path.getParent());
    Files.writeString(path, source);
  }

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

  /**
   * The Phase-D consult cells' holder-position helper (the RED_05
   * {@code holderStart} test helper, verbatim): the declaration whose
   * {@code typeContaining} RENDERING equals the holder rendering.
   */
  private static long holderStart(SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file, String rendering) {
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(file)) {
      if (rendering.equals(scanner.typeContaining(file, type.start()))) {
        return type.start();
      }
    }
    throw new IllegalStateException("no declaration renders " + rendering);
  }

  @Test
  void d1CompactUnitDottedNestedNameResolvesViaTheMirrorScopeConsult()
      throws IOException {
    Path root = temp.resolve("quarkus-k434compact-dotted/src/main/java");
    writeJakartaStubs(root);
    write(root, "Widget434.java", """
        import jakarta.enterprise.context.ApplicationScoped;
        \u0040ApplicationScoped
        public class Widget434 { }
        """);
    write(root, "Compact.java", """
        import jakarta.inject.*;

        void main() { }

        class Outer {
          interface Markers {
            @interface Inject { }
          }
        }
        class Host implements Outer.Markers {
          \u0040Inject
          Widget434 injected;
        }
        """);
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .id("quarkus-production")
        .fixtureId("quarkus-k434compact-dotted")
        .javaRelease(25)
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
        .provenance(AnalysisContext.Provenance.forTesting());
    SourceMetadataScanner scanner = new SourceMetadataScanner(builder.build());
    SourceMetadataScannerState.SourceFile compact =
        scanner.sourceFile("Compact").orElseThrow();
    long hostStart = holderStart(scanner, compact, "Compact$Host");
    assertEquals(java.util.Optional.of("Compact$Outer$Markers"),
        JavacScopeConsult.mirrorNestedNameBindingAt(
            scanner, compact, hostStart, "Outer.Markers"),
        "the compact unit's dotted spelling resolves natively to the "
            + "implicit class's member rendering — the P16 residual "
            + "closes via the mirror-backed scope consult");
    assertEquals(java.util.Optional.empty(),
        JavacScopeConsult.mirrorNestedNameBindingAt(
            scanner, compact, hostStart, "Nope.Absent"),
        "control: a spelling the holder does not implement binds "
            + "nothing at the position");
    assertTrue(MintArbitrationHolders.inheritedMemberDeclarationBinds(
            scanner, compact, compact, "Compact$Outer$Markers", "Inject"),
        "the rendered identity feeds the member check — the member "
            + "annotation type binds and vetoes the wildcard (the "
            + "veto chain, the k433 precedent)");
  }
}
