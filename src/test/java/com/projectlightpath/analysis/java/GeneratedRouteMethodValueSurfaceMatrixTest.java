package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.Kind;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.RowSpec;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.assertRoutePaths;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.lookalikeSource;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.quarkusRoutes;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.routeAbstentionCode;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.rows;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.write;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.io.TempDir;

/**
 * #262 generated matrix — the {@code Path} ROUTE_METHOD_VALUE row
 * (the method-level value arms + the {@code :344} presence). The
 * class gate and the verb are held canonical (qualified spellings —
 * arm isolation); only the probed method-level {@code @Path} varies.
 * RED stage: axes 1 lookalike, 5 namesake-shadow, 8 mixed FAIL on the
 * unchanged tree; axes 2 canonical, 3 javax, 4 qualified, 9 leak-pin
 * pass. Axis 9 pins the leak PRESENT (ledger entry 10) — the
 * {@code :344} nested interaction rides the documented leak behavior.
 */
final class GeneratedRouteMethodValueSurfaceMatrixTest {

  @TempDir
  Path temp;

  private static final String CALLEE = "demo.Usage#h";

  private List<RowSpec> methodValueRows() {
    return rows().stream()
        .filter(row -> row.kind() == Kind.ROUTE_METHOD_VALUE)
        .toList();
  }

  @TestFactory
  Collection<DynamicTest> matrix() {
    List<DynamicTest> tests = new ArrayList<>();
    for (RowSpec row : methodValueRows()) {
      tests.add(cell(row, "lookalike-decline", () -> {
        Path root = root("lookalike");
        write(root, "demo/Path.java", lookalikeSource(row));
        write(root, "demo/Usage.java",
            "package demo;\n"
            + "@jakarta.ws.rs.Path(\"/r\") public class Usage {\n"
            + "  @Path(\"/m\") @jakarta.ws.rs.GET public String h(String r) { return r; }\n"
            + "}\n");
        // The lookalike method @Path value never extracts: the route
        // keeps the bare class path.
        assertRoutePaths(quarkusRoutes(temp, root), CALLEE, List.of("/r"));
      }));
      tests.add(cell(row, "canonical-admit", () -> {
        Path root = root("canonical");
        write(root, "demo/Usage.java",
            "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "@jakarta.ws.rs.Path(\"/r\") public class Usage {\n"
            + "  @Path(\"/m\") @jakarta.ws.rs.GET public String h(String r) { return r; }\n"
            + "}\n");
        assertRoutePaths(quarkusRoutes(temp, root), CALLEE, List.of("/r/m"));
      }));
      tests.add(cell(row, "javax-admit", () -> {
        Path root = root("javax");
        write(root, "demo/Usage.java",
            "package demo;\n"
            + "import javax.ws.rs.Path;\n"
            + "@jakarta.ws.rs.Path(\"/r\") public class Usage {\n"
            + "  @Path(\"/m\") @jakarta.ws.rs.GET public String h(String r) { return r; }\n"
            + "}\n");
        assertRoutePaths(quarkusRoutes(temp, root), CALLEE, List.of("/r/m"));
      }));
      tests.add(cell(row, "qualified-admit", () -> {
        Path root = root("qualified");
        write(root, "demo/Usage.java",
            "package demo;\n"
            + "@jakarta.ws.rs.Path(\"/r\") public class Usage {\n"
            + "  @jakarta.ws.rs.Path(\"/m\") @jakarta.ws.rs.GET public String h(String r)"
            + " { return r; }\n"
            + "}\n");
        assertRoutePaths(quarkusRoutes(temp, root), CALLEE, List.of("/r/m"));
      }));
      tests.add(cell(row, "namesake-shadow-decline", () -> {
        Path root = root("namesake");
        write(root, "demo/Usage.java",
            "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "@jakarta.ws.rs.Path(\"/r\") public class Usage {\n"
            + "  public @interface Path { String value(); }\n"
            + "  @Path(\"/m\") @jakarta.ws.rs.GET public String h(String r) { return r; }\n"
            + "}\n");
        // JLS 6.4.1/6.3: the member namesake shadows the import at the
        // method-annotation block — the method value declines; the
        // route keeps the bare class path.
        assertRoutePaths(quarkusRoutes(temp, root), CALLEE, List.of("/r"));
      }));
      tests.add(cell(row, "mixed-occurrence-values", () -> {
        Path root = root("mixed");
        write(root, "demo/Path.java", lookalikeSource(row));
        write(root, "demo/Usage.java",
            "package demo;\n"
            + "@jakarta.ws.rs.Path(\"/r\") public class Usage {\n"
            + "  @jakarta.ws.rs.Path(\"/a\") @Path(\"/b\")\n"
            + "  @jakarta.ws.rs.GET public String h(String r) { return r; }\n"
            + "}\n");
        // Per-occurrence filtering: only the canonical "/a" extracts.
        assertRoutePaths(quarkusRoutes(temp, root), CALLEE, List.of("/r/a"));
      }));
      tests.add(cell(row, "leak-pin", () -> {
        Path root = root("leak");
        write(root, "demo/WrapPath.java",
            "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "public @interface WrapPath {\n"
            + "  Path value();\n"
            + "}\n");
        write(root, "demo/Usage.java",
            "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "@jakarta.ws.rs.Path(\"/r\") public class Usage {\n"
            + "  @Path(\"/a\") @WrapPath(@Path(\"/leak\"))\n"
            + "  @jakarta.ws.rs.GET public String h(String r) { return r; }\n"
            + "}\n");
        // Matrix row 10 (RESIDUAL_PINNED, ledger entry 10): the
        // VALUE-nested method @Path still extracts after GREEN.
        assertRoutePaths(quarkusRoutes(temp, root), CALLEE, List.of("/r/a", "/r/leak"));
      }));
      tests.add(cell(row, "wildcard-ambiguity-visibility", () -> {
        Path root = root("wildcard");
        write(root, "demo/Usage.java",
            "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
            + " { return r; }\n"
            + "}\n");
        SemanticCallFacts facts = quarkusRoutes(temp, root);
        // The T-1 interim of the #264 rebuild (#316, PLAN-316 §5): the
        // wildcard-bound method @Path routes through the adjudication
        // seam, whose remaining rungs stub ABSTAIN until T-6's PROVEN
        // baseline — the value is NEVER trusted at this tier, the route
        // keeps the class-only path, and the
        // route_values_wildcard_ambiguous marker stays.
        assertRoutePaths(facts, CALLEE, List.of("/api"));
        assertEquals("route_values_wildcard_ambiguous",
            routeAbstentionCode(facts, CALLEE));
        // Control 1 (CodeRabbit round 3, the mirror-answer refinement):
        // with the jakarta.ws.rs.Path stub in the fixture root, the
        // mirror answers the wildcard binding authoritatively — the
        // route carries the CORRECT path and NO marker.
        Path mirrored = root("wildcard-mirrored");
        write(mirrored, "jakarta/ws/rs/Path.java",
            "package jakarta.ws.rs;\npublic @interface Path { String value() default \"\"; }\n");
        write(mirrored, "demo/Usage.java",
            "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
            + " { return r; }\n"
            + "}\n");
        SemanticCallFacts mirroredFacts = quarkusRoutes(temp, mirrored);
        assertRoutePaths(mirroredFacts, CALLEE, List.of("/api/items"));
        assertEquals("", routeAbstentionCode(mirroredFacts, CALLEE));
        // Control 2 (CodeRabbit round 3, the explicit-import refinement):
        // a NONCANONICAL single-type import of the simple name provably
        // wins the binding over the wildcard (JLS 6.4.1) — the value is
        // genuinely non-canonical, not ambiguous: no marker.
        Path explicit = root("wildcard-explicit-noncanonical");
        write(explicit, "other/Path.java",
            "package other;\npublic @interface Path { String value() default \"\"; }\n");
        write(explicit, "demo/Usage.java",
            "package demo;\n"
            + "import other.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
            + " { return r; }\n"
            + "}\n");
        SemanticCallFacts explicitFacts = quarkusRoutes(temp, explicit);
        assertRoutePaths(explicitFacts, CALLEE, List.of("/api"));
        assertEquals("", routeAbstentionCode(explicitFacts, CALLEE));
        // Control (CodeRabbit round 5, the trust-path shadow Major): a
        // MEMBER namesake in the occurrence owner's body provably wins
        // the binding over the wildcard (JLS 6.4.1) — the trusted
        // extraction must NOT fabricate its value: the route keeps the
        // class path, with NO marker (the binding is provably
        // non-canonical, not ambiguous).
        Path memberNamesake = root("wildcard-member-namesake");
        write(memberNamesake, "demo/Usage.java",
            "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  public @interface Path { String value(); }\n"
            + "  @Path(\"/not-a-route\") @jakarta.ws.rs.GET public String h(String r)"
            + " { return r; }\n"
            + "}\n");
        SemanticCallFacts memberNamesakeFacts = quarkusRoutes(temp, memberNamesake);
        assertRoutePaths(memberNamesakeFacts, CALLEE, List.of("/api"));
        assertEquals("", routeAbstentionCode(memberNamesakeFacts, CALLEE));
        // Control (the same-CU TOP-LEVEL namesake): in scope for the
        // whole compilation unit, above the on-demand form — same
        // decline, on a separate callee so the fixture is self-contained.
        Path topLevelNamesake = root("wildcard-top-level-namesake");
        write(topLevelNamesake, "demo/Named.java",
            "package demo;\nimport jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Named {\n"
            + "  @Path(\"/not-a-route\") @jakarta.ws.rs.GET public String h(String r)"
            + " { return r; }\n"
            + "}\n"
            + "@interface Path { String value(); }\n");
        SemanticCallFacts topLevelFacts = quarkusRoutes(temp, topLevelNamesake);
        assertEquals(List.of("/api"),
            topLevelFacts.frameworkFacts().stream()
                .filter(item -> item.relationshipType().equals("framework_entrypoint"))
                .filter(item -> item.callee().equals("demo.Named#h"))
                .map(item -> item.selectionCriteria().pathTemplate())
                .distinct().toList());
        // CodeRabbit round 2 on PR #329: the namesake's decline is
        // DEFINITE (SHADOWED) — a wrong ladder returning UNPROVABLE
        // would keep the path but fire the marker unnoticed. Pin the
        // marker absent, like the sibling member-namesake control.
        assertEquals("", routeAbstentionCode(topLevelFacts, "demo.Named#h"));
        // Control 3: the explicit-import shape extracts the real method
        // path and carries NO marker.
        Path control = root("wildcard-control");
        write(control, "demo/Usage.java",
            "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
            + " { return r; }\n"
            + "}\n");
        SemanticCallFacts controlFacts = quarkusRoutes(temp, control);
        assertRoutePaths(controlFacts, CALLEE, List.of("/api/items"));
        assertEquals("", routeAbstentionCode(controlFacts, CALLEE));
      }));
    }
    return tests;
  }

  private DynamicTest cell(RowSpec row, String axis, TestBody body) {
    return DynamicTest.dynamicTest(
        row.simpleName() + "/" + row.kind() + "/" + axis, body::run);
  }

  private Path root(String label) {
    return temp.resolve(label + "/src/main/java");
  }

  @FunctionalInterface
  private interface TestBody {
    void run() throws IOException;
  }
}
