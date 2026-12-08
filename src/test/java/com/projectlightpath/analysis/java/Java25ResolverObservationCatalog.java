package com.projectlightpath.analysis.java;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The frozen cell matrix for the JDK 25 resolver baseline (issue #187).
 *
 * <p>Derived from the issue's three scope clauses plus the AGENTS
 * pairwise/boundary discipline (plan review rounds 1-2): implicit-class
 * resolution with file-base boundary cells, member position
 * spans/offsets including the annotation x same-line interaction, and
 * error-recovery behavior on type-less/compact units split by shape
 * (type-less VALID units pin clean acceptance; broken units pin the
 * error rows). Every cell is one tiny source root; the catalog is the
 * single source of truth for both the frozen record
 * ({@code spike/results/javac-symbol-resolver-observation-25.json}) and
 * the fresh runs {@code Java25ResolverAccuracyTest} compares against it.
 */
final class Java25ResolverObservationCatalog {

  private Java25ResolverObservationCatalog() {}

  /** One observation cell: id, family, and the cell's source files. */
  record Cell(String id, Family family, Map<String, String> sources) {
    Cell {
      sources = Map.copyOf(sources);
    }
  }

  /** The three scope clauses of issue #187. */
  enum Family { IMPLICIT, POSITION, ERROR_RECOVERY }

  static List<Cell> cells() {
    return List.of(
        // === IMPLICIT: implicit-class resolution (JEP 512) ===
        new Cell("ic1", Family.IMPLICIT, Map.of("Compact.java", """
            void main() {
              System.out.println("ic1");
            }
            """)),
        new Cell("ic2", Family.IMPLICIT, Map.of("Rich.java", """
            int factor = 2;

            void main() {
              System.out.println("ic2");
            }

            int scale(int value) {
              return value * factor;
            }
            """)),
        new Cell("ic3", Family.IMPLICIT, Map.of("Nested.java", """
            void main() {
              Helper helper = new Helper();
              System.out.println(helper.mark());
            }

            class Helper {
              String mark() {
                return "ic3";
              }
            }
            """)),
        // Contrast cells: classic modeling under 25.
        new Cell("ic4", Family.IMPLICIT, Map.of("demo/App.java", """
            package demo;

            public class App {
              public static void main(String[] args) {
                System.out.println("ic4");
              }
            }
            """)),
        new Cell("ic5", Family.IMPLICIT, Map.of("demo/InstanceMain.java", """
            package demo;

            public class InstanceMain {
              void main() {
                System.out.println("ic5");
              }
            }
            """)),
        // File-base boundary cells (review r1 F3): a contextual keyword
        // and a single character are VALID implicit class names.
        new Cell("ic6", Family.IMPLICIT, Map.of("record.java", """
            void main() {
              System.out.println("ic6");
            }
            """)),
        new Cell("ic7", Family.IMPLICIT, Map.of("A.java", """
            void main() {
              System.out.println("ic7");
            }
            """)),

        // === POSITION: member position spans/offsets ===
        new Cell("ps1", Family.POSITION, Map.of("demo/Spans.java", """
            package demo;

            public class Spans {
              @Deprecated
              @SuppressWarnings("x")
              public String first() {
                return "ps1";
              }
            }
            """)),
        new Cell("ps2", Family.POSITION, Map.of("demo/Fields.java", """
            package demo;

            public class Fields {
              @Deprecated int count;

              void use(@Deprecated String value) {}
            }
            """)),
        new Cell("ps3", Family.POSITION, Map.of("demo/SameLine.java", """
            package demo;

            public class SameLine {
              void alpha() {} void beta() {}
            }
            """)),
        new Cell("ps4", Family.POSITION, Map.of("demo/Plain.java", """
            package demo;

            public class Plain {
              public int value() {
                return 1;
              }
            }
            """)),
        new Cell("ps5", Family.POSITION, Map.of("Annotated.java", """
            @Deprecated
            void main() {
              System.out.println("ps5");
            }
            """)),
        // Pairwise interaction (review r1 F2/F7): two ANNOTATED methods
        // on ONE line, the first annotation directly after the class
        // brace so an off-by-one cannot hide behind leading slack.
        new Cell("ps6", Family.POSITION, Map.of("demo/Pair.java", """
            package demo;

            public class Pair { @Deprecated void one() {} @Deprecated void two() {} }
            """)),

        // === ERROR_RECOVERY: type-less/compact units under 25 ===
        // er1/er2a are type-less VALID units (JLS 7.6/7.7): clean
        // acceptance is the pinned shape (review r2 R2-1).
        new Cell("er1", Family.ERROR_RECOVERY, Map.of("demo/ImportsOnly.java", """
            package demo;

            import java.util.List;
            """)),
        new Cell("er2a", Family.ERROR_RECOVERY, Map.of("demo/Semicolons.java", """
            package demo;

            ;
            ;
            """)),
        new Cell("er2b", Family.ERROR_RECOVERY, Map.of("demo/Garbage.java", """
            package demo;

            @@@
            """)),
        // Field-only compact file: javac rejects an implicit class with
        // no main; the error rows (not a crash) are the pinned shape.
        new Cell("er3", Family.ERROR_RECOVERY, Map.of("FieldOnly.java", """
            int count = 1;
            """)),
        // POSITION x ERROR_RECOVERY pairwise (review r2 R2-2): the
        // error member stays available and its span still begins at
        // the annotation.
        new Cell("er4", Family.ERROR_RECOVERY, Map.of("demo/Broken.java", """
            package demo;

            public class Broken {
              @Deprecated
              public void m(Missing x) {}
            }
            """)));
  }

  /**
   * The single source text of one cell (every catalog cell has exactly
   * one file); the accuracy test's offset oracles read the text from
   * here, never from the index's own arithmetic.
   */
  static String sourceOf(Cell cell) {
    Map<String, String> sources = new LinkedHashMap<>(cell.sources());
    if (sources.size() != 1) {
      throw new IllegalArgumentException(
          "offset-oracle cells must carry exactly one source file: " + cell.id());
    }
    return sources.values().iterator().next();
  }
}
