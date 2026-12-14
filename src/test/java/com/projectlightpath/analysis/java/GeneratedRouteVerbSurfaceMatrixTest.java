package com.projectlightpath.analysis.java;

import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.Kind;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.RowSpec;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.assertRouteCount;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.assertRouteCountForHttpMethod;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.lookalikeSource;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.quarkusRoutes;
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
 * #262 generated matrix — the seven {@code ROUTE_VERB} rows. The
 * class gate is held canonical (qualified {@code @jakarta.ws.rs.Path}
 * — arm isolation); only the probed verb varies. RED stage: the
 * decline axes (1 lookalike, 5 namesake-shadow, 7 nested-value-gate)
 * FAIL on the unchanged tree; the admit axes (2 canonical, 3 javax,
 * 4 qualified) pass.
 */
final class GeneratedRouteVerbSurfaceMatrixTest {

  @TempDir
  Path temp;

  private static final String CALLEE = "demo.Usage#h";

  private List<RowSpec> verbRows() {
    return rows().stream()
        .filter(row -> row.kind() == Kind.ROUTE_VERB)
        .toList();
  }

  @TestFactory
  Collection<DynamicTest> matrix() {
    List<DynamicTest> tests = new ArrayList<>();
    for (RowSpec row : verbRows()) {
      String verb = row.simpleName();
      String prefix = verb.toLowerCase();
      tests.add(cell(row, "lookalike-decline", () -> {
        Path root = root(prefix, "lookalike");
        write(root, "demo/" + verb + ".java", lookalikeSource(row));
        write(root, "demo/Usage.java",
            "package demo;\n"
            + "@jakarta.ws.rs.Path(\"/v\") public class Usage {\n"
            + "  @" + verb + " public String h(String r) { return r; }\n"
            + "}\n");
        assertRouteCount(quarkusRoutes(temp, root), CALLEE, 0);
      }));
      tests.add(cell(row, "canonical-admit", () -> {
        Path root = root(prefix, "canonical");
        write(root, "demo/Usage.java",
            "package demo;\n"
            + "import jakarta.ws.rs." + verb + ";\n"
            + "@jakarta.ws.rs.Path(\"/v\") public class Usage {\n"
            + "  @" + verb + " public String h(String r) { return r; }\n"
            + "}\n");
        assertRouteCountForHttpMethod(quarkusRoutes(temp, root), CALLEE, verb, 1);
      }));
      tests.add(cell(row, "javax-admit", () -> {
        Path root = root(prefix, "javax");
        write(root, "demo/Usage.java",
            "package demo;\n"
            + "import javax.ws.rs." + verb + ";\n"
            + "@jakarta.ws.rs.Path(\"/v\") public class Usage {\n"
            + "  @" + verb + " public String h(String r) { return r; }\n"
            + "}\n");
        assertRouteCountForHttpMethod(quarkusRoutes(temp, root), CALLEE, verb, 1);
      }));
      tests.add(cell(row, "qualified-admit", () -> {
        Path root = root(prefix, "qualified");
        write(root, "demo/Usage.java",
            "package demo;\n"
            + "@jakarta.ws.rs.Path(\"/v\") public class Usage {\n"
            + "  @jakarta.ws.rs." + verb + " public String h(String r) { return r; }\n"
            + "}\n");
        assertRouteCountForHttpMethod(quarkusRoutes(temp, root), CALLEE, verb, 1);
      }));
      tests.add(cell(row, "namesake-shadow-decline", () -> {
        Path root = root(prefix, "namesake");
        write(root, "demo/Usage.java",
            "package demo;\n"
            + "import jakarta.ws.rs." + verb + ";\n"
            + "@jakarta.ws.rs.Path(\"/v\") public class Usage {\n"
            + "  public @interface " + verb + " { }\n"
            + "  @" + verb + " public String h(String r) { return r; }\n"
            + "}\n");
        // JLS 6.4.1/6.3: the member namesake shadows the import inside
        // the class body, which covers the method-annotation block —
        // the body-scoped guard declines (matrix row 3).
        assertRouteCount(quarkusRoutes(temp, root), CALLEE, 0);
      }));
      tests.add(cell(row, "nested-value-gate-decline", () -> {
        Path root = root(prefix, "nested-value");
        write(root, "demo/Wrap" + verb + ".java",
            "package demo;\n"
            + "import jakarta.ws.rs." + verb + ";\n"
            + "public @interface Wrap" + verb + " {\n"
            + "  " + verb + " value();\n"
            + "}\n");
        write(root, "demo/Usage.java",
            "package demo;\n"
            + "import jakarta.ws.rs." + verb + ";\n"
            + "@jakarta.ws.rs.Path(\"/v\") public class Usage {\n"
            + "  @Wrap" + verb + "(@" + verb + ")\n"
            + "  public String h(String r) { return r; }\n"
            + "}\n");
        // Matrix row 9: the @Wrap(@Verb) VALUE is not a direct verb —
        // the masked verb gate declines it.
        assertRouteCount(quarkusRoutes(temp, root), CALLEE, 0);
      }));
    }
    return tests;
  }

  private DynamicTest cell(RowSpec row, String axis, TestBody body) {
    return DynamicTest.dynamicTest(
        row.simpleName() + "/" + row.kind() + "/" + axis, body::run);
  }

  private Path root(String prefix, String label) {
    return temp.resolve(prefix + "/" + label + "/src/main/java");
  }

  @FunctionalInterface
  private interface TestBody {
    void run() throws IOException;
  }
}
