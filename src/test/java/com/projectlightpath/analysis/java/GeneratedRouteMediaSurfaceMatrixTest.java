package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.Kind;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.RowSpec;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.assertRouteConsumes;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.assertRouteProduces;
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
 * #262 generated matrix — the four media rows (Consumes/Produces ×
 * class block/method block). The class gate, verb, and the sibling
 * media annotation are held canonical (qualified spellings — arm
 * isolation); only the probed media annotation varies. RED stage:
 * axes 1 lookalike, 5 namesake-shadow (method rows), 8 mixed FAIL on
 * the unchanged tree; axes 2 canonical (the MediaType constant-map
 * pin), 3 javax, 4 qualified, 6 header-scope (class rows), 9 leak-pin
 * pass.
 */
final class GeneratedRouteMediaSurfaceMatrixTest {

  @TempDir
  Path temp;

  private static final String CALLEE = "demo.Usage#h";

  private List<RowSpec> mediaRows() {
    return rows().stream()
        .filter(row -> row.kind() == Kind.ROUTE_MEDIA_CLASS
            || row.kind() == Kind.ROUTE_MEDIA_METHOD)
        .toList();
  }

  @TestFactory
  Collection<DynamicTest> matrix() {
    List<DynamicTest> tests = new ArrayList<>();
    for (RowSpec row : mediaRows()) {
      String name = row.simpleName();
      boolean classBlock = row.kind() == Kind.ROUTE_MEDIA_CLASS;
      String prefix = (classBlock ? "class-" : "method-") + name.toLowerCase();
      ValueAssertion assertValues =
          "Consumes".equals(name)
              ? AnnotationSurfaceMatrixSupport::assertRouteConsumes
              : AnnotationSurfaceMatrixSupport::assertRouteProduces;

      tests.add(cell(row, "lookalike-decline", () -> {
        Path root = root(prefix, "lookalike");
        write(root, "demo/" + name + ".java", lookalikeSource(row));
        write(root, "demo/Usage.java",
            mediaUsage(classBlock, "@" + name + "(\"text/csv\")", ""));
        // The lookalike media value never extracts: the route carries
        // no fabricated media value. The media annotation sits on the
        // probed block (class header for class rows, method for method
        // rows) — CodeRabbit finding: the former shared fixture placed
        // method-row media on the class, probing the wrong arm.
        assertValues.accept(quarkusRoutes(temp, root), CALLEE, List.of());
      }));
      tests.add(cell(row, "canonical-admit", () -> {
        Path root = root(prefix, "canonical");
        write(root, "demo/Usage.java",
            mediaUsage(classBlock, "@" + name + "(MediaType.APPLICATION_JSON)",
                "import jakarta.ws.rs." + name + ";\nimport jakarta.ws.rs.core.MediaType;\n"));
        // The MediaType constant-map pin (finding-3 semantics): the
        // non-literal value answers exactly as today.
        assertValues.accept(quarkusRoutes(temp, root), CALLEE, List.of("application/json"));
      }));
      tests.add(cell(row, "javax-admit", () -> {
        Path root = root(prefix, "javax");
        write(root, "demo/Usage.java",
            mediaUsage(classBlock, "@" + name + "(MediaType.APPLICATION_JSON)",
                "import javax.ws.rs." + name + ";\nimport javax.ws.rs.core.MediaType;\n"));
        assertValues.accept(quarkusRoutes(temp, root), CALLEE, List.of("application/json"));
      }));
      tests.add(cell(row, "qualified-admit", () -> {
        Path root = root(prefix, "qualified");
        write(root, "demo/Usage.java",
            mediaUsage(classBlock, "@jakarta.ws.rs." + name + "(\"application/json\")", ""));
        assertValues.accept(quarkusRoutes(temp, root), CALLEE, List.of("application/json"));
      }));
      if (classBlock) {
        tests.add(cell(row, "header-scope-pin-and-sibling-namesake", () -> {
          Path self = root(prefix, "header-scope-self");
          write(self, "demo/Usage.java",
              "package demo;\n"
                  + "import jakarta.ws.rs." + name + ";\n"
                  + "@jakarta.ws.rs.Path(\"/r\")\n"
                  + "@" + name + "(\"text/csv\")\n"
                  + "public class Usage {\n"
                  + "  public @interface " + name + " { String[] value(); }\n"
                  + "  @jakarta.ws.rs.GET public String h(String r) { return r; }\n"
                  + "}\n");
          // JDK-4901280: a self-member namesake does not shadow the
          // import at its own class header (headerScoped=true) — the
          // simple spelling still binds the import and extracts.
          assertValues.accept(quarkusRoutes(temp, self), CALLEE, List.of("text/csv"));
          Path sibling = root(prefix, "header-scope-sibling");
          write(sibling, "demo/Usage.java",
              "package demo;\n"
                  + "import jakarta.ws.rs." + name + ";\n"
                  + "@jakarta.ws.rs.Path(\"/r\")\n"
                  + "@" + name + "(\"text/csv\")\n"
                  + "public class Usage {\n"
                  + "  @jakarta.ws.rs.GET public String h(String r) { return r; }\n"
                  + "}\n"
                  + "class SiblingUsage {\n"
                  + "  public @interface " + name + " { String[] value(); }\n"
                  + "}\n");
          // z23c10: the sibling's namesake is out of scope at Usage's
          // own header — the import binds and extracts.
          assertValues.accept(quarkusRoutes(temp, sibling), CALLEE, List.of("text/csv"));
        }));
      } else {
        tests.add(cell(row, "namesake-shadow-decline", () -> {
          Path root = root(prefix, "namesake");
          write(root, "demo/Usage.java",
              "package demo;\n"
                  + "import jakarta.ws.rs." + name + ";\n"
                  + "@jakarta.ws.rs.Path(\"/r\") public class Usage {\n"
                  + "  public @interface " + name + " { String[] value(); }\n"
                  + "  @" + name + "(\"text/csv\") @jakarta.ws.rs.GET"
                  + " public String h(String r) { return r; }\n"
                  + "}\n");
          // JLS 6.4.1/6.3: the member namesake shadows the import at
          // the method-annotation block — the media value declines.
          assertValues.accept(quarkusRoutes(temp, root), CALLEE, List.of());
        }));
      }
      tests.add(cell(row, "mixed-occurrence-values", () -> {
        Path root = root(prefix, "mixed");
        write(root, "demo/" + name + ".java", lookalikeSource(row));
        String block = classBlock
            ? "@jakarta.ws.rs.Path(\"/r\")\n@jakarta.ws.rs." + name
                + "(\"application/json\")\n@" + name + "(\"text/csv\")"
            : "@jakarta.ws.rs.Path(\"/r\")";
        String method = classBlock
            ? "  @jakarta.ws.rs.GET public String h(String r) { return r; }"
            : "  @jakarta.ws.rs." + name + "(\"application/json\")\n"
                + "  @" + name + "(\"text/csv\")\n"
                + "  @jakarta.ws.rs.GET public String h(String r) { return r; }";
        write(root, "demo/Usage.java", usage(classBlock, block, method));
        // Per-occurrence filtering: only the canonical occurrence's
        // value extracts.
        assertValues.accept(quarkusRoutes(temp, root), CALLEE, List.of("application/json"));
      }));
      tests.add(cell(row, "leak-pin", () -> {
        Path root = root(prefix, "leak");
        write(root, "demo/Wrap" + name + ".java",
            "package demo;\n"
                + "import jakarta.ws.rs." + name + ";\n"
                + "public @interface Wrap" + name + " {\n"
                + "  " + name + " value();\n"
                + "}\n");
        String block = classBlock
            ? "@jakarta.ws.rs.Path(\"/r\")\n@" + name + "(\"application/json\")\n"
                + "@Wrap" + name + "(@" + name + "(\"text/csv\"))"
            : "@jakarta.ws.rs.Path(\"/r\")";
        String method = classBlock
            ? "  @jakarta.ws.rs.GET public String h(String r) { return r; }"
            : "  @" + name + "(\"application/json\")\n"
                + "  @Wrap" + name + "(@" + name + "(\"text/csv\"))\n"
                + "  @jakarta.ws.rs.GET public String h(String r) { return r; }";
        write(root, "demo/Usage.java",
            usage(classBlock, block, method).replace("package demo;\n",
                "package demo;\nimport jakarta.ws.rs." + name + ";\n"));
        // Matrix row 10 (RESIDUAL_PINNED, ledger entry 10): the
        // VALUE-nested media value still extracts after GREEN (the
        // canonical import makes BOTH the direct and the nested
        // occurrence bind canonically — the leak premise).
        assertValues.accept(quarkusRoutes(temp, root), CALLEE,
            List.of("application/json", "text/csv"));
      }));
      tests.add(cell(row, "wildcard-ambiguity-visibility", () -> {
        Path root = root(prefix, "wildcard");
        write(root, "demo/Usage.java",
            "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/r\")\n"
            + (classBlock ? "@" + name + "(\"text/csv\")\n" : "")
            + "public class Usage {\n"
            + (classBlock
                ? "  @jakarta.ws.rs.GET public String h(String r) { return r; }\n"
                : "  @" + name + "(\"text/csv\")\n"
                    + "  @jakarta.ws.rs.GET public String h(String r) { return r; }\n")
            + "}\n");
        SemanticCallFacts facts = quarkusRoutes(temp, root);
        // The T-1 interim of the #264 rebuild (#316, PLAN-316 §5): the
        // wildcard-bound media value routes through the adjudication
        // seam, whose remaining rungs stub ABSTAIN until T-6's PROVEN
        // baseline — the value is NEVER trusted at this tier, the route
        // carries no media value, and the
        // route_values_wildcard_ambiguous marker stays.
        assertValues.accept(facts, CALLEE, List.of());
        assertEquals("route_values_wildcard_ambiguous",
            AnnotationSurfaceMatrixSupport.routeAbstentionCode(facts, CALLEE));
        // Control (CodeRabbit round 3, the explicit-import refinement):
        // a NONCANONICAL single-type import of the simple name provably
        // wins the binding over the wildcard (JLS 6.4.1) — the value is
        // genuinely non-canonical, not ambiguous: no marker, and the
        // route carries no media value.
        Path explicit = root(prefix, "wildcard-explicit-noncanonical");
        write(explicit, "other/" + name + ".java",
            "package other;\npublic @interface " + name
            + " { String[] value() default {}; }\n");
        write(explicit, "demo/Usage.java",
            "package demo;\n"
            + "import other." + name + ";\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/r\")\n"
            + (classBlock ? "@" + name + "(\"text/csv\")\n" : "")
            + "public class Usage {\n"
            + (classBlock
                ? "  @jakarta.ws.rs.GET public String h(String r) { return r; }\n"
                : "  @" + name + "(\"text/csv\")\n"
                    + "  @jakarta.ws.rs.GET public String h(String r) { return r; }\n")
            + "}\n");
        SemanticCallFacts explicitFacts = quarkusRoutes(temp, explicit);
        assertValues.accept(explicitFacts, CALLEE, List.of());
        assertEquals("", AnnotationSurfaceMatrixSupport.routeAbstentionCode(explicitFacts, CALLEE));
        // Control (CodeRabbit round 5, the trust-path shadow Major): the
        // in-file namesake shadows provably win over the wildcard. The
        // namesake forms, per the round-6 coverage ask: a MEMBER
        // @interface namesake for the method rows (the occurrence
        // owner's body) and a same-CU TOP-LEVEL @interface namesake —
        // annotation-typed, at class and method sites. The trusted
        // extraction must NOT fabricate their values: no media value,
        // NO marker.
        Path namesakeRoot = root(prefix, "wildcard-namesake-shadow");
        if (classBlock) {
          write(namesakeRoot, "demo/Usage.java",
              "package demo;\n"
              + "import jakarta.ws.rs.*;\n"
              + "@jakarta.ws.rs.Path(\"/r\")\n"
              + "@" + name + "(\"text/csv\")\n"
              + "public class Usage {\n"
              + "  @jakarta.ws.rs.GET public String h(String r) { return r; }\n"
              + "}\n"
              + "@interface " + name + " { String[] value(); }\n");
        } else {
          write(namesakeRoot, "demo/Usage.java",
              "package demo;\n"
              + "import jakarta.ws.rs.*;\n"
              + "@jakarta.ws.rs.Path(\"/r\") public class Usage {\n"
              + "  public @interface " + name + " { String[] value(); }\n"
              + "  @" + name + "(\"text/csv\")\n"
              + "  @jakarta.ws.rs.GET public String h(String r) { return r; }\n"
              + "}\n");
        }
        SemanticCallFacts namesakeFacts = quarkusRoutes(temp, namesakeRoot);
        assertValues.accept(namesakeFacts, CALLEE, List.of());
        assertEquals("", AnnotationSurfaceMatrixSupport.routeAbstentionCode(namesakeFacts, CALLEE));
        // The top-level @interface namesake for the METHOD rows (round 6:
        // both namesake kinds at both sites).
        if (!classBlock) {
          Path topLevelRoot = root(prefix, "wildcard-top-level-namesake");
          write(topLevelRoot, "demo/Usage.java",
              "package demo;\n"
              + "import jakarta.ws.rs.*;\n"
              + "@jakarta.ws.rs.Path(\"/r\") public class Usage {\n"
              + "  @" + name + "(\"text/csv\")\n"
              + "  @jakarta.ws.rs.GET public String h(String r) { return r; }\n"
              + "}\n"
              + "@interface " + name + " { String[] value(); }\n");
          SemanticCallFacts topLevelFacts = quarkusRoutes(temp, topLevelRoot);
          assertValues.accept(topLevelFacts, CALLEE, List.of());
          assertEquals("",
              AnnotationSurfaceMatrixSupport.routeAbstentionCode(topLevelFacts, CALLEE));
        }
        // Control 2: the explicit-import shape extracts the real value and
        // carries NO marker.
        Path control = root(prefix, "wildcard-control");
        write(control, "demo/Usage.java",
            "package demo;\n"
            + "import jakarta.ws.rs." + name + ";\n"
            + "@jakarta.ws.rs.Path(\"/r\")\n"
            + (classBlock ? "@" + name + "(\"text/csv\")\n" : "")
            + "public class Usage {\n"
            + (classBlock
                ? "  @jakarta.ws.rs.GET public String h(String r) { return r; }\n"
                : "  @" + name + "(\"text/csv\")\n"
                    + "  @jakarta.ws.rs.GET public String h(String r) { return r; }\n")
            + "}\n");
        SemanticCallFacts controlFacts = quarkusRoutes(temp, control);
        assertValues.accept(controlFacts, CALLEE, List.of("text/csv"));
        assertEquals("", AnnotationSurfaceMatrixSupport.routeAbstentionCode(controlFacts, CALLEE));
      }));
    }
    return tests;
  }

  /**
   * One media fixture: the class gate stays canonical (qualified
   * {@code @jakarta.ws.rs.Path} on the class — arm isolation) and the
   * probed media annotation sits on the probed block (the class header
   * for class rows, the method for method rows — the CodeRabbit
   * finding's placement rule).
   */
  private static String mediaUsage(boolean classBlock, String mediaSpelling, String imports) {
    String classLines = classBlock
        ? "@jakarta.ws.rs.Path(\"/r\")\n" + mediaSpelling
        : "@jakarta.ws.rs.Path(\"/r\")";
    String methodLines = classBlock
        ? "  @jakarta.ws.rs.GET public String h(String r) { return r; }"
        : "  " + mediaSpelling + "\n"
            + "  @jakarta.ws.rs.GET public String h(String r) { return r; }";
    return "package demo;\n"
        + imports
        + classLines + "\n"
        + "public class Usage {\n"
        + methodLines + "\n"
        + "}\n";
  }

  /** One usage fixture: class block lines + body lines. */
  private static String usage(boolean classBlock, String classBlockLines, String bodyLines) {
    return "package demo;\n"
        + classBlockLines + "\n"
        + "public class Usage {\n"
        + bodyLines + "\n"
        + "}\n";
  }

  /** The media-attribute assertion shape (consumes or produces). */
  @FunctionalInterface
  private interface ValueAssertion {
    void accept(SemanticCallFacts facts, String callee, List<String> expected);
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
