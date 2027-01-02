package com.projectlightpath.analysis.java;

import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.Kind;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.RowSpec;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.Scope;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.assertRouteCount;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.assertRoutePaths;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.jakartaFqn;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.javaxFqn;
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
 * #262 generated matrix — the {@code Path} CLASS_HEADER rows
 * (ROUTE_CLASS_GATE + ROUTE_CLASS_VALUE). The JLS matrix is identical
 * per row; only the canonical set and the harness vary. RED stage: the
 * decline axes (1 lookalike, 7 nested-value-gate, 8 mixed) FAIL on the
 * unchanged tree; the admit/pin axes (2 canonical, 3 javax, 4
 * qualified, 6 header-scope, 9 leak-pin) pass. Fixture rules: fresh
 * root per cell; lookalike cells carry NO canonical import of the
 * row's simple name; every non-probed annotation is qualified-spelled.
 */
final class GeneratedRouteClassSurfaceMatrixTest {

  @TempDir
  Path temp;

  private static final String CALLEE = "demo.Usage#h";

  private List<RowSpec> classRows() {
    return rows().stream()
        .filter(row -> row.kind() == Kind.ROUTE_CLASS_GATE
            || row.kind() == Kind.ROUTE_CLASS_VALUE)
        .toList();
  }

  @TestFactory
  Collection<DynamicTest> matrix() {
    List<DynamicTest> tests = new ArrayList<>();
    for (RowSpec row : classRows()) {
      tests.add(cell(row, "lookalike-decline", () -> {
        Path root = root(row, "lookalike");
        write(root, "demo/Path.java", lookalikeSource(row));
        write(root, "demo/Usage.java", """
            package demo;
            @Path("/x") public class Usage {
              @jakarta.ws.rs.GET public String h(String r) { return r; }
            }
            """);
        assertRouteCount(quarkusRoutes(temp, root), CALLEE, 0);
      }));
      tests.add(cell(row, "canonical-admit", () -> {
        Path root = root(row, "canonical");
        write(root, "demo/Usage.java", """
            package demo;
            import jakarta.ws.rs.Path;
            @Path("/x") public class Usage {
              @jakarta.ws.rs.GET public String h(String r) { return r; }
            }
            """);
        assertRoutePaths(quarkusRoutes(temp, root), CALLEE, List.of("/x"));
      }));
      tests.add(cell(row, "javax-admit", () -> {
        Path root = root(row, "javax");
        write(root, "demo/Usage.java", """
            package demo;
            import javax.ws.rs.Path;
            @Path("/x") public class Usage {
              @jakarta.ws.rs.GET public String h(String r) { return r; }
            }
            """);
        assertRoutePaths(quarkusRoutes(temp, root), CALLEE, List.of("/x"));
      }));
      tests.add(cell(row, "qualified-admit", () -> {
        Path root = root(row, "qualified");
        write(root, "demo/Usage.java", """
            package demo;
            @jakarta.ws.rs.Path("/x") public class Usage {
              @jakarta.ws.rs.GET public String h(String r) { return r; }
            }
            """);
        assertRoutePaths(quarkusRoutes(temp, root), CALLEE, List.of("/x"));
      }));
      tests.add(cell(row, "header-scope-pin-and-sibling-namesake", () -> {        Path self = root(row, "header-scope-self");
        write(self, "demo/Usage.java", """
            package demo;
            import jakarta.ws.rs.Path;
            @Path("/x") public class Usage {
              public @interface Path { String value(); }
              @jakarta.ws.rs.GET public String h(String r) { return r; }
            }
            """);
        // JDK-4901280: a self-member namesake does not shadow the import
        // at its own class header — the gate admits, the value extracts.
        assertRoutePaths(quarkusRoutes(temp, self), CALLEE, List.of("/x"));
        Path sibling = root(row, "header-scope-sibling");
        write(sibling, "demo/Usage.java", """
            package demo;
            import jakarta.ws.rs.Path;
            @Path("/x") public class Usage {
              @jakarta.ws.rs.GET public String h(String r) { return r; }
            }
            class SiblingUsage {
              public @interface Path { String value(); }
            }
            """);
        // z23c10: a sibling top-level type's namesake is out of scope at
        // another type's own header — admits.
        assertRoutePaths(quarkusRoutes(temp, sibling), CALLEE, List.of("/x"));
      }));
      tests.add(cell(row, "wildcard-ambiguity-visibility", () -> {
        Path root = root(row, "wildcard");
        write(root, "demo/Usage.java",
            "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@Path(\"/x\") public class Usage {\n"
            + "  @jakarta.ws.rs.GET public String h(String r) { return r; }\n"
            + "}\n");
        // The wildcard-bound class @Path is declined by the canonical
        // policy — the GATE declines with it, so the class is unrouted
        // (the false-silence side of the residual; no route fact exists
        // to carry the marker).
        assertRouteCount(quarkusRoutes(temp, root), CALLEE, 0);
      }));
      // CR-m6 NOTE (the deviation receipt, fold implementation review
      // round 1): a wildcard-arm anon-namesake CELL cannot isolate the
      // helper's exclusion through the route observable — the class
      // GATE declines every wildcard-bound class @Path (the axis-9
      // cell above), so the value-trust path is unreachable in that
      // shape. The exclusion is pinned at the HELPER level instead:
      // k162 (the Quarkus.run arm, anon-contained namesake → the
      // runner rule survives) and the quartz axis-6 cell (a GENUINE
      // top-level conflict stays declining); the wildcard arm
      // rides the same values seam the route lanes trust
      // (AnnotationSurfaceWildcard.ladderTrustedArguments,
      // compile-time verified). The
      // PLAN §10.1 CR-m6 text asked for a probe cell here — the
      // deviation is recorded in the GREEN commit message.
      if (row.kind() == Kind.ROUTE_CLASS_GATE) {
        tests.add(cell(row, "nested-value-gate-decline", () -> {
          Path root = root(row, "nested-value");
          write(root, "demo/WrapPath.java", """
              package demo;
              import jakarta.ws.rs.Path;
              public @interface WrapPath {
                Path value();
              }
              """);
          write(root, "demo/Usage.java", """
              package demo;
              import jakarta.ws.rs.Path;
              @WrapPath(@Path("/x")) public class Usage {
                @jakarta.ws.rs.GET public String h(String r) { return r; }
              }
              """);
          // Row 9: the @WrapPath(@Path) VALUE is not a direct @Path — the
          // masked presence gate declines it (the ROUTE_CLASS_VALUE row
          // takes no axis-7 cell; its nested interaction rides the
          // leak-pin axis per the plan's scope note).
          assertRouteCount(quarkusRoutes(temp, root), CALLEE, 0);
        }));
      }
      if (row.kind() == Kind.ROUTE_CLASS_VALUE) {
        tests.add(cell(row, "mixed-occurrence-values", () -> {
          Path root = root(row, "mixed");
          write(root, "demo/Path.java", lookalikeSource(row));
          write(root, "demo/Usage.java", """
              package demo;
              @jakarta.ws.rs.Path("/a") @Path("/b") public class Usage {
                @jakarta.ws.rs.GET public String h(String r) { return r; }
              }
              """);
          // Per-occurrence filtering: only the canonical occurrence's
          // value extracts ("/a"; the lookalike "/b" never does).
          assertRoutePaths(quarkusRoutes(temp, root), CALLEE, List.of("/a"));
        }));
        tests.add(cell(row, "leak-pin", () -> {
          Path root = root(row, "leak");
          write(root, "demo/WrapPath.java", """
              package demo;
              import jakarta.ws.rs.Path;
              public @interface WrapPath {
                Path value();
              }
              """);
          write(root, "demo/Usage.java", """
              package demo;
              import jakarta.ws.rs.Path;
              @Path("/a") @WrapPath(@Path("/leak")) public class Usage {
                @jakarta.ws.rs.GET public String h(String r) { return r; }
              }
              """);
          // Matrix row 10 (RESIDUAL_PINNED, ledger entry 10): the
          // VALUE-nested occurrence still extracts after GREEN — this
          // pins the leak PRESENT; it fails if extraction ever learns
          // to skip nested values, forcing the ledger update.
          assertRoutePaths(quarkusRoutes(temp, root), CALLEE, List.of("/a", "/leak"));
        }));
      }
    }
    return tests;
  }

  private DynamicTest cell(RowSpec row, String axis, TestBody body) {
    return DynamicTest.dynamicTest(
        row.simpleName() + "/" + row.kind() + "/" + axis, body::run);
  }

  private Path root(RowSpec row, String label) {
    // CodeRabbit round 3: the root includes the row kind — the two class
    // rows must not share a fixture directory (a shared path is a
    // truncation race under concurrent execution).
    return temp.resolve(row.kind().name().toLowerCase() + "/" + label
        + "/src/main/java");
  }

  @FunctionalInterface
  private interface TestBody {
    void run() throws IOException;
  }
}
