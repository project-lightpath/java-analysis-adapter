package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The generated-source channel's anonymous-range gate (#238 item 4,
 * the grafted record round 3, finding 3): this cell analyzes a
 * context via
 * {@code AnalysisGraph.empty()} — it enriches an empty graph and
 * builds NO SootUp scene, so it lives in this UNtagged class in the
 * default lane (the scene-lane convention: mixed classes tag their
 * scene cells only; the cheap cell has no reason to pay the sootup
 * lane's fixed 6 GB heap / parallelism-2 budget). The default lane
 * carries the JaCoCo agent too, so the gate's lines stay measured.
 */
class QuarkusGeneratedGateTest {

  @TempDir
  Path temp;

  /**
   * K114 (the grafted record post-impl round 1, finding 4): a method declared
   * inside an anonymous class body in a GENERATED source file. The
   * generated fact channel builds each fact's owner from the
   * file-level factOwner (BoundedFrameworkModelGeneratedFacts), which
   * fabricated the top-level mapper as the anonymous member's owner
   * (`GeneratedMapper$1` is unnameable in the text seam). The
   * anonymous-range gate the proxy/route/producer sites carry
   * (#159 item 3 / #238 item 4) abstains the member: the mapper's
   * top-level method keeps its fact, the anonymous member yields
   * NONE (mv8 guards the gate).
   */
  @Test
  void k114GeneratedAnonymousMemberAbstains() throws IOException {
    Path sourceRoot = temp.resolve("gen-anon/src/main/java");
    Path generatedRoot = sourceRoot.resolve("generated-src/main/java");
    write(generatedRoot, "demo/generated/GeneratedMapper.java", """
        package demo.generated;
        public class GeneratedMapper {
          public String map(String value) { return value; }
          Object holder = new Object() {
            public String anonMap(String value) { return value; }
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
        .generatedSourceRoot(
            "generated-src/main/java",
            generatedRoot,
            AnalysisContext.Scope.PRODUCTION,
            true,
            true,
            "generated-root-fingerprint")
        .dependencyClasspathRequired(false)
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-generated-source-root",
            "generated_source_root",
            AnalysisContext.MetadataStatus.OBSERVED,
            "generated-src/main/java"))
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();

    SemanticCallFacts facts = new JavaAnalysisAdapter().analyze(context, AnalysisGraph.empty());
    List<SemanticCallFacts.Fact> generatedFacts = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("generated_implementation"))
        .toList();
    assertEquals(1, generatedFacts.size(),
        "only the mapper's top-level method emits a generated fact; "
            + "the anonymous-body member abstains; facts: " + generatedFacts);
    assertTrue(generatedFacts.stream().noneMatch(
            item -> item.callee().contains("#anonMap")),
        "the anonymous member's owner (GeneratedMapper$1) is unnameable "
            + "— no fact fabricates the top-level owner");
  }

  private static void write(Path root, String relative, String source) throws IOException {
    Path path = root.resolve(relative);
    Files.createDirectories(path.getParent());
    Files.writeString(path, source);
  }
}
