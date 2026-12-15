package com.projectlightpath.analysis.java;

import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.quarkusRoutes;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.write;

import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** TEMPORARY debug probe (deleted before commit). */
final class TmpDebug264bTest {

  @TempDir
  Path temp;

  @Test
  void probeMediaVerdict() throws Exception {
    Path root = temp.resolve("media/src/main/java");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/r\")\n"
        + "public class Usage {\n"
        + "  @jakarta.ws.rs.GET public String h(String r) { return r; }\n"
        + "}\n");
    write(root, "demo/Usage2.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/r\")\n"
        + "@Consumes(\"text/csv\")\n"
        + "public class Usage2 {\n"
        + "  @jakarta.ws.rs.GET public String h(String r) { return r; }\n"
        + "}\n");
    write(root, "demo/Usage3.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/r\")\n"
        + "public class Usage3 {\n"
        + "  @Consumes(\"text/csv\")\n"
        + "  @jakarta.ws.rs.GET public String h(String r) { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    System.out.println("DBG facts=" + facts.frameworkFacts());
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id("dbg")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("dbg")
        .javaRelease(21)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve("media/classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", root, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-rest-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"));
    SourceMetadataScanner scanner = new SourceMetadataScanner(builder.build());
    scanner.files();
    var method = WildcardBindingResolution.class.getDeclaredMethod("adjudicate",
        SourceMetadataScanner.class, SourceMetadataScannerState.SourceFile.class,
        String.class, String.class, String.class, Set.class, boolean.class, java.util.List.class);
    method.setAccessible(true);
    for (var f : scanner.files()) {
      for (var m : SourceMetadataScanner.methods(f)) {
        if (!m.name().equals("h")) {
          continue;
        }
        String owner = scanner.ownerTypeFor(f, m);
        var mtp = WildcardBindingResolution.methodTypeParameters(f, m);
        System.out.println("DBG file=" + f.simpleTypeName() + " mtp=" + mtp);
        Object v = method.invoke(null, scanner, f, owner,
            "  @Consumes(\"text/csv\")", "Consumes",
            Set.of("jakarta.ws.rs.Consumes", "javax.ws.rs.Consumes"), true, java.util.List.of());
        System.out.println("DBG verdict-header(" + f.simpleTypeName() + ")=" + v);
        Object v2 = method.invoke(null, scanner, f, owner,
            "  @Consumes(\"text/csv\")", "Consumes",
            Set.of("jakarta.ws.rs.Consumes", "javax.ws.rs.Consumes"), false, mtp);
        System.out.println("DBG verdict(" + f.simpleTypeName() + ")=" + v);
      }
    }
  }
}
