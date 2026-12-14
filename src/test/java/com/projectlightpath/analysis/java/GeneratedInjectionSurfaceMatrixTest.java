package com.projectlightpath.analysis.java;

import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.Kind;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.RowSpec;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.assertInjectionCount;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.lookalikeSource;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.quarkusInjections;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.rows;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.springInjections;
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
 * #262 generated matrix — the three INJECTION_MARKER rows (Inject,
 * Autowired, Resource), run at EACH of the three site forms (field,
 * method, constructor) for the lookalike-decline and namesake-shadow
 * axes. Inject runs under QUARKUS (@ApplicationScoped bean); Autowired
 * and Resource run under SPRING_BOOT (@RestController component — the
 * constructor lookalike cells must NOT rely on Spring's single-
 * constructor implicit arm). RED stage: axes 1/5 FAIL on the unchanged
 * tree; the admit axes (2 canonical, 3 javax, 4 qualified) pass. Plus
 * the bespoke Spring default-constructor interplay PIN (round-2
 * finding 5): a multi-constructor component's lookalike-annotated
 * constructor declines post-GREEN — RED-exempt (a documented-behavior
 * cell, noted in the commit message).
 */
final class GeneratedInjectionSurfaceMatrixTest {

  @TempDir
  Path temp;

  private List<RowSpec> markerRows() {
    return rows().stream()
        .filter(row -> row.kind() == Kind.INJECTION_MARKER)
        .toList();
  }

  @TestFactory
  Collection<DynamicTest> matrix() {
    List<DynamicTest> tests = new ArrayList<>();
    for (RowSpec row : markerRows()) {
      String marker = row.simpleName();
      String jakartaFqn = row.canonicalFqns().get(0);
      String javaxFqn = row.canonicalFqns().stream()
          .filter(name -> name.startsWith("javax."))
          .findFirst()
          .orElse(null);
      boolean spring = "Autowired".equals(marker) || "Resource".equals(marker);
      String prefix = marker.toLowerCase();

      // Axis 1 lookalike-decline, at each of the three site forms.
      for (String site : List.of("field", "method", "constructor")) {
        tests.add(cell(row, "lookalike-decline/" + site, () -> {
          Path root = root(prefix, "lookalike-" + site);
          write(root, "demo/" + marker + ".java", lookalikeSource(row));
          write(root, "demo/Bean.java", bean(spring, site, "@" + marker));
          write(root, "demo/Helper.java", "package demo;\npublic class Helper { }\n");
          assertInjectionCount(analyze(spring, root), "Bean", 0);
        }));
      }
      // Axis 2 canonical-admit (field site).
      tests.add(cell(row, "canonical-admit", () -> {
        Path root = root(prefix, "canonical");
        write(root, "demo/Bean.java",
            bean(spring, "field", "@" + marker)
                .replace("package demo;\n",
                    "package demo;\nimport " + jakartaFqn + ";\n"));
        write(root, "demo/Helper.java", "package demo;\npublic class Helper { }\n");
        assertInjectionCount(analyze(spring, root), "Bean", 1);
      }));
      // Axis 3 javax-admit (field site; rows without a javax spelling skip).
      if (javaxFqn != null) {
        tests.add(cell(row, "javax-admit", () -> {
          Path root = root(prefix, "javax");
          write(root, "demo/Bean.java",
              bean(spring, "field", "@" + marker)
                  .replace("package demo;\n",
                      "package demo;\nimport " + javaxFqn + ";\n"));
          write(root, "demo/Helper.java", "package demo;\npublic class Helper { }\n");
          assertInjectionCount(analyze(spring, root), "Bean", 1);
        }));
      }
      // Axis 4 qualified-admit (field site).
      tests.add(cell(row, "qualified-admit", () -> {
        Path root = root(prefix, "qualified");
        write(root, "demo/Bean.java",
            bean(spring, "field", "@" + jakartaFqn));
        write(root, "demo/Helper.java", "package demo;\npublic class Helper { }\n");
        assertInjectionCount(analyze(spring, root), "Bean", 1);
      }));
      // Axis 5 namesake-shadow-decline, at each of the three site forms.
      for (String site : List.of("field", "method", "constructor")) {
        tests.add(cell(row, "namesake-shadow-decline/" + site, () -> {
          Path root = root(prefix, "namesake-" + site);
          write(root, "demo/Bean.java",
              bean(spring, site, "@" + marker)
                  .replace("package demo;\n",
                      "package demo;\nimport " + jakartaFqn + ";\n")
                  .replace("public class Bean {",
                      "public class Bean {\n"
                          + "  public @interface " + marker + " { }\n"));
          write(root, "demo/Helper.java", "package demo;\npublic class Helper { }\n");
          // JLS 6.4.1/6.3: the member namesake shadows the import inside
          // the class body, which covers the member blocks — declines.
          assertInjectionCount(analyze(spring, root), "Bean", 0);
        }));
      }
    }
    // The bespoke Spring default-constructor interplay PIN (round-2
    // finding 5): post-GREEN a lookalike-annotated constructor makes
    // explicit=false, so a MULTI-constructor Spring component declines
    // (the single-constructor implicit arm is Spring-correct and still
    // mints — that shape is deliberately not asserted here).
    tests.add(DynamicTest.dynamicTest(
        "Autowired/default-constructor-interplay-pin", () -> {
          Path root = temp.resolve("default-constructor-pin/src/main/java");
          write(root, "demo/Autowired.java",
              "package demo;\npublic @interface Autowired { }\n");
          write(root, "demo/Bean.java", """
              package demo;
              import org.springframework.web.bind.annotation.RestController;
              @RestController public class Bean {
                public Bean() { }
                @Autowired public Bean(Helper helper) { this.helper = helper; }
                private Helper helper;
              }
              """);
          write(root, "demo/Helper.java", """
              package demo;
              import org.springframework.stereotype.Service;
              @Service public class Helper { }
              """);
          // RED-exempt documented-behavior cell: today the lookalike
          // constructor mints (explicit=true, annotated=true) an EMITTED
          // resolved-binding fact; post-GREEN the canonical gate makes
          // explicit=false and the multi-constructor shape declines —
          // nothing is selected, so nothing emits (Helper is an admitted
          // bean, so a mint would resolve EMITTED — the cell discriminates).
          assertInjectionCount(springInjections(temp, root), "Bean", 0);
        }));
    return tests;
  }

  /**
   * One admitted-bean fixture with the marker at one site form. The
   * bean gate is held canonical (the arm-isolation rule):
   * {@code @ApplicationScoped} (jakarta.enterprise import) under
   * QUARKUS, {@code @RestController} (org.springframework import) under
   * SPRING_BOOT. Every member carries parameters (FIS:83 — a
   * parameterless member mints nothing).
   */
  private static String bean(boolean spring, String site, String markerSpelling) {
    String gate = spring
        ? "import org.springframework.web.bind.annotation.RestController;\n"
            + "@RestController"
        : "import jakarta.enterprise.context.ApplicationScoped;\n"
            + "@ApplicationScoped";
    String member = switch (site) {
      case "field" -> "  " + markerSpelling + " Helper helper;";
      case "method" -> "  " + markerSpelling
          + " void setHelper(Helper helper) { }";
      case "constructor" -> "  " + markerSpelling
          + " public Bean(Helper helper) { }";
      default -> throw new IllegalArgumentException(site);
    };
    return "package demo;\n"
        + gate + "\n"
        + "public class Bean {\n"
        + "  public Bean() { }\n"
        + member + "\n"
        + "}\n";
  }

  private SemanticCallFacts analyze(boolean spring, Path root) {
    return spring
        ? springInjections(temp, root)
        : quarkusInjections(temp, root);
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
