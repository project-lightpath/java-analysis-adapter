package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.Isolated;

/**
 * The k421/k429/k430 RELOCATION arms — the degradation-layer pins whose
 * flag-on originals Phase B retires: with a USABLE mirror the three
 * cells' ADMIT arms fail flag-on (their pinned shapes ARE
 * non-compiling fixtures); on clamped lanes they kept passing through
 * the textual fall-through — that lane dependence is exactly why the
 * FEFT originals are deleted and the pins live on HERE, under the
 * flag-off lane where the textual verdicts are the contract. The
 * remaining flag-off twins
 * (b2/b4/b5Off/b6Off) are LATER slices' cells and never join this file;
 * the c3/m2 flag-off twins ride 3b; d2-FlagOff rides 4 — never here.
 *
 * <p>The suite's test methods run CONCURRENTLY (junit-platform.properties),
 * so a {@code flpath.java.symbolindex} flip is safe only inside an
 * {@code @Isolated} + {@code SAME_THREAD} class — the
 * Jep512LaunchProtocolFlagOffTest precedent; the flag-ON cells live in
 * FrameworkEntrypointFactsTest (b1/b3/b5/b6/b7/b8/b8b/b9/b10/b11/b12/
 * b13/b14/b15/b16/b17 + the m2 family). The fixtures re-derive the
 * reference tree's relocated arms against main.
 *
 * <p>Flag hygiene: a FRESH root and context per cell, the property
 * saved and restored around the run ({@code JSSI.of} reads the
 * property per call; the arbiter memos are keyed per scanner
 * instance, so each cell's scanner is fresh too). The save/restore
 * is REAL — the incoming property value is captured in
 * {@code optOut()} and restored in {@code restoreFlag()}, never
 * cleared blindly (a {@code clearProperty} would destroy an
 * externally-set value the suite borrowed the flag from).
 *
 * <p>All three cells are keep-behavior PINS (the k353c/WsQ precedent):
 * they pin TODAY's textual-path verdicts, which Phase B must
 * preserve byte-identically for flag-off deployments (the DD-001
 * accepted consequence). Expected PASS pre- and post-fix.
 */
@Isolated
@Execution(ExecutionMode.SAME_THREAD)
final class MirrorCompileErrorDegradationFlagOffTest {
  private static final String FLAG = "flpath.java.symbolindex";

  @TempDir
  Path temp;

  private String incomingFlag;

  @BeforeEach
  void optOut() {
    incomingFlag = System.getProperty(FLAG);
    System.setProperty(FLAG, "false");
  }

  @AfterEach
  void restoreFlag() {
    if (incomingFlag == null) {
      System.clearProperty(FLAG);
    } else {
      System.setProperty(FLAG, incomingFlag);
    }
  }

  private static void write(Path root, String relative, String source)
      throws IOException {
    Path path = root.resolve(relative);
    Files.createDirectories(path.getParent());
    Files.writeString(path, source);
  }

  /**
   * The P0a fixture-local jakarta stubs (the
   * FrameworkEntrypointFactsTest.writeJakartaStubs discipline, copied
   * DELIBERATELY: a pin helper that drifts with the flag-on class's
   * knobs changes what the pins measure silently — the duplication is
   * the guard, the scannerFor precedent).
   */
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

  private SemanticCallFacts analyzeQuarkus(Path sourceRoot) {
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
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-cdi-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"))
        .build();
    return new JavaAnalysisAdapter().analyze(context, AnalysisGraph.empty());
  }

  private static List<SemanticCallFacts.Fact> injections(SemanticCallFacts facts) {
    return facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
  }

  /**
   * K421-degradation: a BARE marker import
   * ({@code import Inject} — no qualifier, no terminator) is a
   * dropped relevant line the suffix check missed: the body has no
   * dot, {@code endsWith(".Inject")} is false, and the exact-equals
   * arm catches it — DECLINE; the XInject-shaped bare body stays
   * IRRELEVANT — the unshadowed admit stands (the guard's
   * no-over-veto precision); the legal cross-line terminator
   * ({@code import p.Other} newline {@code ;}) returns null — no
   * veto, the admit stands. FLAG-OFF: these are the ARMED textual
   * guard's boundaries; flag-on the mirror declines every
   * non-compiling file wholesale (b12), which is why the cell lives
   * here.
   */
  @Test
  void k421DegradationBareMarkerImportBoundaries() throws IOException {
    Path root = temp.resolve("quarkus-k421/src/main/java");
    writeJakartaStubs(root);
    write(root, "p/Widget421.java", """
        package p;
        import jakarta.enterprise.context.ApplicationScoped;
        \u0040ApplicationScoped
        public class Widget421 { }
        """);
    write(root, "p/Host421.java", """
        package p;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.*;
        import Inject
        \u0040ApplicationScoped
        public class Host421 {
          \u0040Inject Widget421 widget;
        }
        """);
    write(root, "p/Host421b.java", """
        package p;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.*;
        import XInject
        \u0040ApplicationScoped
        public class Host421b {
          \u0040Inject Widget421 control;
        }
        """);
    write(root, "p/Host421c.java", """
        package p;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.*;
        import p.Other
        ;
        \u0040ApplicationScoped
        public class Host421c {
          \u0040Inject Widget421 legal;
        }
        """);
    write(root, "p/Other.java", """
        package p;
        public class Other { }
        """);
    SemanticCallFacts facts = analyzeQuarkus(root);
    List<SemanticCallFacts.Fact> injections = injections(facts);
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("Host421#widget"))
            .count(),
        "the bare unterminated marker import is a dropped relevant "
            + "line — the exact-equals arm vetoes — DECLINE; facts: "
            + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("Host421b#control"))
            .count(),
        "control: an XInject-shaped bare body stays irrelevant — the "
            + "unshadowed wildcard admit stands; facts: " + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("Host421c#legal"))
            .count(),
        "control: the legal cross-line terminator returns null — no "
            + "veto, the unshadowed admit stands; facts: " + injections);
  }

  /**
   * K429-degradation (the P3 arm at a {@code $}-bearing level): the
   * P3 early-return is LIVE at {@code $}-bearing levels. The shape: a
   * nested holder's in-scope qualifier ({@code Host.Outer}) declares
   * NO full spelling ({@code Host.Outer.Markers} does not exist — a
   * compile error) while a MEMBER-BEARING top-level
   * {@code Outer.Markers} namesake sits beside it. The walk must
   * return EMPTY at the {@code $}-bearing level (qualifier declared,
   * expected unresolvable — the k422 P3 receipt) and the top-level
   * fallback must NOT run: the owner-side consult skips and the
   * wildcard ADMIT stands. FLAG-OFF: the P3 owner-side-skip policy
   * is degradation-layer machinery; flag-on the mirror declines the
   * un-compilable file wholesale (b13).
   */
  @Test
  void k429DegradationP3AtDollarLevelNoTopLevelFallThrough() throws IOException {
    Path root = temp.resolve("quarkus-k429/src/main/java");
    writeJakartaStubs(root);
    write(root, "demo/Widget429.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        \u0040ApplicationScoped
        public class Widget429 { }
        """);
    write(root, "demo/All.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.*;
        class Outer {
          interface Markers {
            \u0040interface Inject { }
          }
        }
        class Container {
          static class Host {
            static class Outer { }
            \u0040ApplicationScoped
            static class H implements Outer.Markers {
              \u0040Inject Widget429 widget;
            }
          }
        }
        """);
    SemanticCallFacts facts = analyzeQuarkus(root);
    List<SemanticCallFacts.Fact> injections = injections(facts);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("H#widget"))
            .count(),
        "the $-bearing level's declared qualifier with no full "
            + "spelling returns EMPTY (the k422 P3 receipt, now live "
            + "at $-bearing levels) — NO top-level fall-through to "
            + "the member-bearing namesake; the owner-side consult "
            + "skips and the wildcard admit stands; facts: "
            + injections);
  }

  /**
   * K430-degradation (the \$-free P3 sibling): the same owner-side-skip
   * ADMIT as k429, but the declared qualifier lives at a \$-FREE level
   * ({@code demo.Container} — the original k422 residual shape). The
   * holder's own level (dotted {@code demo.Container.Host}) declares
   * no member {@code Outer}; the enclosing {@code Container} does
   * (with no {@code Markers} member — a compile error), while a
   * MEMBER-BEARING top-level {@code Outer.Markers} namesake sits
   * beside it. The walk returns EMPTY at the Container level — no
   * top-level fall-through — and the admit stands. FLAG-OFF: the P3
   * policy is degradation-layer machinery; flag-on the mirror
   * declines the un-compilable file wholesale (b14).
   */
  @Test
  void k430DegradationP3AtDollarFreeLevelNoTopLevelFallThrough() throws IOException {
    Path root = temp.resolve("quarkus-k430/src/main/java");
    writeJakartaStubs(root);
    write(root, "demo/Widget430.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        \u0040ApplicationScoped
        public class Widget430 { }
        """);
    write(root, "demo/All.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.*;
        class Outer {
          interface Markers {
            \u0040interface Inject { }
          }
        }
        class Container {
          static class Outer { }
          \u0040ApplicationScoped
          static class Host implements Outer.Markers {
            \u0040Inject Widget430 widget;
          }
        }
        """);
    SemanticCallFacts facts = analyzeQuarkus(root);
    List<SemanticCallFacts.Fact> injections = injections(facts);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("Host#widget"))
            .count(),
        "the $-free level's declared qualifier with no full spelling "
            + "returns EMPTY (the original k422 P3 shape) — NO "
            + "top-level fall-through to the member-bearing namesake; "
            + "the owner-side consult skips and the admit stands; "
            + "facts: " + injections);
  }
}
