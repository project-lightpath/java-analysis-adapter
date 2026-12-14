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
        // CodeRabbit round 2 (PR #263): the wildcard-bound method @Path
        // is NOT error-typed when the framework is on the classpath —
        // the runtime route is /api/items. The canonical policy declines
        // the simple spelling, so the mirror-disarmed fallback mints the
        // route at the WRONG path (the class root) — and the
        // route_values_wildcard_ambiguous marker makes it LOUD.
        assertRoutePaths(facts, CALLEE, List.of("/api"));
        assertEquals("route_values_wildcard_ambiguous",
            routeAbstentionCode(facts, CALLEE));
        // Control: the explicit-import shape extracts the real method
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
