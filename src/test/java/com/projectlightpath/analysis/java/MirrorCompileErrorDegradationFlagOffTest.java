package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
 * S2b Phase B (PLAN-354 §5.1) — the FLAG-OFF arms of the b-cell
 * matrix: b2, b4, b6-off, b5-off. The suite's test methods run
 * CONCURRENTLY (junit-platform.properties), so a
 * {@code flpath.java.symbolindex} flip is safe only inside an
 * {@code @Isolated} + {@code SAME_THREAD} class — the
 * Jep512LaunchProtocolFlagOffTest precedent; the flag-ON cells and
 * their receipts live in FrameworkEntrypointFactsTest (b1/b3/b5/b6/
 * b7/b8/b9/b10/b11/b12/b13/b14 — FIX batch M8: the rev-8
 * coverage-preserving decline pins b12/b13/b14 complete the
 * enumeration).
 *
 * <p>Every cell follows the plan's R7 flag hygiene: a FRESH root and
 * context per cell, the property saved and restored around the run
 * ({@code JSSI.of} reads the property per call; the arbiter memos are
 * keyed per scanner instance, so each cell's scanner is fresh too).
 * FIX batch M8 (the C7vvk discipline): the save/restore is REAL —
 * the incoming property value is captured in {@code optOut()} and
 * restored in {@code restoreFlag()}, never cleared blindly (a
 * {@code clearProperty} would destroy an externally-set value the
 * suite borrowed the flag from).
 *
 * <p>All four cells are keep-behavior PINS (the k353c/WsQ precedent):
 * they pin TODAY's textual-path verdicts, which the Phase-B GREEN must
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

  /** The P0a fixture-local jakarta stubs (see FrameworkEntrypointFactsTest). */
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
   * B2 (PLAN-354 §5.1 b2, keep-behavior PIN — the flag-off twin of
   * b1): with the mirror opted out, the COMPILED_ERRORS-shaped file
   * (an undefined symbol beside the wildcard {@code @Inject}) MINTS
   * through the TEXTUAL degradation path — flag-off deployments keep
   * TODAY's behavior byte-identically (the DD-001 accepted
   * consequence). Expected PASS pre- and post-fix; guards the GREEN
   * consult's degradation branch.
   */
  @Test
  void b2FlagOffErrorFileMintsThroughTheDegradationPath() throws IOException {
    Path root = temp.resolve("quarkus-b2flag-off-degradation/src/main/java");
    writeJakartaStubs(root);
    write(root, "demo/WidgetB2.java", """
        package demo;
        public class WidgetB2 { }
        """);
    write(root, "demo/HostB2.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.*;
        \u0040ApplicationScoped
        public class HostB2 {
          \u0040Inject WidgetB2 widget;
          int broken() { return undefinedSymbol(); }
        }
        """);
    SemanticCallFacts facts = analyzeQuarkus(root);
    List<SemanticCallFacts.Fact> injections = injections(facts);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("HostB2#widget")).count(),
        "flag-off: the mirror is absent — the textual degradation path "
            + "ADMITs exactly as today (byte-identical flag-off "
            + "behavior); facts: " + injections);
  }

  /**
   * B4 (PLAN-354 §5.1 b4, keep-behavior PIN — the flag-off twin of
   * b3): with the mirror opted out, the benign-escape shape (a
   * javac-clean file whose raw source carries an eligible JLS 3.3
   * escape) DECLINES through the ARMED textual guard — the
   * degradation layer keeps the fail-closed veto the mirror would
   * retire on COMPILED_CLEAN (probe P4b: escapePresent=true,
   * wildcardSimpleNameAdmitted=false). Expected PASS pre- and
   * post-fix.
   */
  @Test
  void b4FlagOffEscapeGuardStaysArmed() throws IOException {
    Path root = temp.resolve("quarkus-b4flag-off-escape-armed/src/main/java");
    writeJakartaStubs(root);
    write(root, "demo/WidgetB4.java", """
        package demo;
        public class WidgetB4 { }
        """);
    write(root, "demo/HostB4.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.*;
        \u0040ApplicationScoped
        public class HostB4 {
          int \\u0061ux = 1;
          \\u0040Inject WidgetB4 widget;
        }
        """);
    SemanticCallFacts facts = analyzeQuarkus(root);
    List<SemanticCallFacts.Fact> injections = injections(facts);
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("HostB4#widget")).count(),
        "flag-off: the escape fail-closed guard stays ARMED in "
            + "degradation — the benign-escape decline is today's "
            + "flag-off behavior, preserved byte-identically; facts: "
            + injections);
  }

  /**
   * B6-off (PLAN-354 §5.1 b6, flag-off arm): the escape battery
   * (k368/k369/k370 shapes) DECLINES with the mirror opted out —
   * the armed textual guards own the verdicts in degradation.
   * Expected PASS pre- and post-fix.
   */
  @Test
  void b6OffEscapeBatteryDeclinesUnderTheTextualGuards() throws IOException {
    Path root = temp.resolve("quarkus-b6off-escape-battery/src/main/java");
    writeJakartaStubs(root);
    write(root, "demo/WidgetB6.java", """
        package demo;
        public class WidgetB6 { }
        """);
    write(root, "demo/Host368c.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.*;
        import static x.Outer.\\u0049nject;
        \u0040ApplicationScoped
        public class Host368c {
          \u0040Inject WidgetB6 widget;
        }
        """);
    write(root, "demo/Host369c.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.*;
        \\u0069mport static x.Outer.Inject;
        \u0040ApplicationScoped
        public class Host369c {
          \u0040Inject WidgetB6 widget;
        }
        """);
    write(root, "demo/Host370c.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.*;
        import static x.Outer.\\u002f\\u002ac\\u002a\\u002fInject;
        \u0040ApplicationScoped
        public class Host370c {
          \u0040Inject WidgetB6 widget;
        }
        """);
    SemanticCallFacts facts = analyzeQuarkus(root);
    List<SemanticCallFacts.Fact> injections = injections(facts);
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("Host368c#")
                || item.caller().contains("Host369c#")
                || item.caller().contains("Host370c#")).count(),
        "flag-off: the armed textual guards own the escape-battery "
            + "declines in degradation; facts: " + injections);
  }

  /**
   * B5-off (PLAN-354 §5.1 b5, flag-off arm): with the mirror opted
   * out, the {@code javacCompileErrorDegradedFiles} section is
   * ABSENT — no mirror, no degradation rows (the section fires only
   * when the mirror reported errors; the #108 byte-identity class:
   * no output may gain a key). Expected PASS pre- and post-fix.
   *
   * <p>FIX_05 (OCR rounds 2-3, the R10/S4 disposition — house-style
   * receipt): the {@code Files.createTempFile} temp JSON is
   * deliberate, matching the k156b precedent
   * (FrameworkEntrypointFactsTest:12356/12389 uses
   * Files.createTempFile identically); @TempDir-scoped cells own
   * their trees, createTempFile rows ride the JUnit temp-root
   * cleanup. Re-derivations of the leak shape are receipts, not
   * findings.
   */
  @Test
  void b5OffNoDegradationRowsWithoutTheMirror() throws IOException {
    Path root = temp.resolve("quarkus-b5off-no-rows/src/main/java");
    writeJakartaStubs(root);
    write(root, "demo/WidgetB5.java", """
        package demo;
        public class WidgetB5 { }
        """);
    write(root, "demo/HostB5.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.*;
        \u0040ApplicationScoped
        public class HostB5 {
          \u0040Inject WidgetB5 widget;
          int broken() { return undefinedSymbol(); }
        }
        """);
    Path out = Files.createTempFile("b5off", ".json");
    SemanticCallFactsJsonWriter.write(analyzeQuarkus(root), null, out);
    String json = Files.readString(out);
    assertFalse(json.contains("javacCompileErrorDegradedFiles"),
        "flag-off: no mirror, no degradation rows — the section key "
            + "stays ABSENT; json head: "
            + json.substring(0, Math.min(400, json.length())));
  }

  // ------------------------------------------------------------------
  // PLAN-354 §5.1.2 rev 8 (commit 9f22d128): the k421/k429/k430
  // RELOCATIONS — the degradation-layer arms that pinned flag-on
  // admits/declines on deliberately non-compiling fixtures. Under
  // Phase B's mirror-first consult those fixtures decline flag-on
  // (DD-001: never keep a wildcard-dependent fact on an
  // un-compilable file), so the guard/P3 precision these cells pin
  // runs ONLY in this flag-off lane; the flag-on decline side is
  // pinned by b12/b13/b14 in FrameworkEntrypointFactsTest (the
  // coverage-preserving strengthening). Fixtures and assertions are
  // byte-identical to the originals EXCEPT the relocation additions
  // every cell in this class carries (the fixture-local jakarta
  // stubs the GREEN_02 pre-sanction added, and the \u0040 escape
  // spellings the shared text blocks required) — receipted in the
  // rev-8 record; the ASSERTIONS are unchanged.
  // ------------------------------------------------------------------

  /**
   * K421-degradation (CodeRabbit thread 5026561209, relocated per
   * PLAN-354 §5.1.2 rev 8 — option (b)): a BARE marker import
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
   * K429-degradation (fresh-eyes re-review finding 2 — the P3 arm at
   * a {@code $}-bearing level, relocated per PLAN-354 §5.1.2 rev 8 —
   * option (b)): the k428 fix made the k422 P3 early-return newly
   * LIVE at {@code $}-bearing levels. The shape: a nested holder's
   * in-scope qualifier ({@code Host.Outer}) declares NO full spelling
   * ({@code Host.Outer.Markers} does not exist — a compile error)
   * while a MEMBER-BEARING top-level {@code Outer.Markers} namesake
   * sits beside it. The walk must return EMPTY at the
   * {@code $}-bearing level (qualifier declared, expected
   * unresolvable — the k422 P3 receipt) and the top-level fallback
   * must NOT run: the owner-side consult skips and the wildcard
   * ADMIT stands. FLAG-OFF: the P3 owner-side-skip policy is
   * degradation-layer machinery; flag-on the mirror declines the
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
   * K430-degradation (delta-review finding 2 — the \$-free P3
   * sibling, relocated per PLAN-354 §5.1.2 rev 8 — option (b)): the
   * same owner-side-skip ADMIT as k429, but the declared qualifier
   * lives at a \$-FREE level ({@code demo.Container} — the original
   * k422 residual shape). The holder's own level (dotted
   * {@code demo.Container.Host}) declares no member {@code Outer};
   * the enclosing {@code Container} does (with no {@code Markers}
   * member — a compile error), while a MEMBER-BEARING top-level
   * {@code Outer.Markers} namesake sits beside it. The walk returns
   * EMPTY at the Container level — no top-level fall-through — and
   * the admit stands. FLAG-OFF: the P3 policy is degradation-layer
   * machinery; flag-on the mirror declines the un-compilable file
   * wholesale (b14).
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

  /**
   * C3 (PLAN-354 §5.2 Phase C — the k424 no-mint preserved flag-off,
   * the degradation twin of FrameworkEntrypointFactsTest.c1): with
   * the mirror opted out, the TEXTUAL member extraction keeps
   * dropping every {@code $}-containing method name (the CR14 F1
   * refutation receipt) — a legal method named {@code A$B} with a
   * wildcard-bound {@code @Inject} mints NOTHING. The Phase-C GREEN
   * makes {@code methods(file)} mirror-primary (the {@code $}-name
   * member surfaces, probe W2-b); flag-off deployments keep TODAY's
   * textual behavior byte-identically (the DD-001 accepted
   * consequence) — this pin guards that degradation branch.
   * Keep-behavior PIN: expected PASS pre- and post-fix. Control: the
   * plain-named genuine method in the same class keeps its textual
   * wildcard admit.
   */
  @Test
  void c3DollarNameMethodStaysTextuallyInvisibleFlagOff()
      throws IOException {
    Path root = temp.resolve("quarkus-c3/src/main/java");
    writeJakartaStubs(root);
    write(root, "demo/WidgetC3.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        \u0040ApplicationScoped
        public class WidgetC3 { }
        """);
    write(root, "demo/HostC3.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.*;
        \u0040ApplicationScoped
        public class HostC3 {
          \u0040Inject
          void A$B(WidgetC3 widget) { }
          \u0040Inject
          void genuine(WidgetC3 widget) { }
        }
        """);
    SemanticCallFacts facts = analyzeQuarkus(root);
    List<SemanticCallFacts.Fact> injections = injections(facts);
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("HostC3#A$B")).count(),
        "flag-off: the TEXTUAL extraction drops the $-name method —"
            + " k424's no-mint is preserved byte-identically (the"
            + " degradation layer; the false-NEGATIVE safe direction,"
            + " receipted in the c1 cell flag-on); facts: " + injections);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("HostC3#genuine"))
            .count(),
        "control: the plain-named genuine method keeps its textual"
            + " wildcard admit; facts: " + injections);
  }

  /**
   * D2 (PLAN-354 §5.3 Phase D, cell d2 — the degradation contract):
   * the COMPACT-UNIT DOTTED shape under FLAG-OFF — the walk is today's
   * only path and stays the DEGRADATION layer after the Phase-D GREEN,
   * so its answer must hold byte-identically. P16 (k433's residual,
   * probed D1: the binding is legal Java — the implicit class owns its
   * members, binary rendering {@code Compact$Outer$Markers}): the
   * implicit name is not source-referenceable, so the unit records
   * EMPTY joins, the root {@code $} never converts, and the holder
   * level has no declaration entry — the walk returns EMPTY; the
   * mirror-primary consult's answer is pinned flag-on (cell d1).
   * Controls: the walk still resolves the ORDINARY dotted shape
   * ({@code demo.Outer$Markers}, the k412 answer — degradation
   * preserved) and the compact SIMPLE shape resolves by rendering
   * ({@code Compact$Markers434}, the k433 mechanism). Keep-behavior
   * PIN: expected PASS pre- and post-fix (the d1 fixture is built
   * fresh per the plan's provenance receipt).
   */
  @Test
  void d2CompactUnitDottedShapeWalkStaysEmptyFlagOff() throws IOException {
    // The compact dotted fixture (the d1 twin, flag-off).
    Path compactRoot = temp.resolve("quarkus-d2compact/src/main/java");
    writeJakartaStubs(compactRoot);
    write(compactRoot, "Widget434.java", """
        import jakarta.enterprise.context.ApplicationScoped;
        \u0040ApplicationScoped
        public class Widget434 { }
        """);
    write(compactRoot, "Compact.java", """
        import jakarta.inject.*;

        void main() { }

        interface Markers434 { }

        class Outer {
          interface Markers {
            @interface Inject { }
          }
        }
        class Host implements Outer.Markers {
          \u0040Inject
          Widget434 injected;
        }
        """);
    SourceMetadataScanner compactScanner = new SourceMetadataScanner(
        AnalysisContext.builder()
            .framework(AnalysisContext.Framework.QUARKUS)
            .frameworkVersion("3.40.1")
            .id("quarkus-production")
            .fixtureId("quarkus-d2compact")
            .javaRelease(25)
            .repositoryRoot(temp)
            .applicationClasses(temp.resolve("classes"))
            .selectedProfile("production")
            .analysisScope(AnalysisContext.Scope.PRODUCTION)
            .sourceRoot("src/main/java", compactRoot,
                AnalysisContext.Scope.PRODUCTION, true)
            .dependencyClasspathRequired(false)
            .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
                "quarkus-cdi-annotations", "source_annotations",
                AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"))
            .provenance(AnalysisContext.Provenance.forTesting())
            .build());
    SourceMetadataScannerState.SourceFile compact =
        compactScanner.sourceFile("Compact").orElseThrow();
    assertEquals(java.util.Optional.empty(),
        MintArbitrationSameUnit.sameCompilationUnitNestedName(
            compactScanner, compact, "Compact$Host", "Outer.Markers"),
        "P16: the compact unit's implicit name is not "
            + "source-referenceable — EMPTY joins, no declaration "
            + "entry at the holder level — the walk returns EMPTY "
            + "(the degradation-layer contract; the mirror-primary "
            + "answer is pinned flag-on in d1)");
    assertEquals(java.util.Optional.of("Compact$Markers434"),
        MintArbitrationSameUnit.sameCompilationUnitTopLevelName(
            compactScanner, compact, "Markers434"),
        "control: the compact SIMPLE shape resolves by rendering (the "
            + "k433 mechanism) — the residual is DOTTED-only");
    // The ordinary dotted control (the k412 answer, degradation
    // preserved).
    Path root = temp.resolve("quarkus-d2ordinary/src/main/java");
    writeJakartaStubs(root);
    write(root, "demo/Widget434e.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        \u0040ApplicationScoped
        public class Widget434e { }
        """);
    write(root, "demo/All.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.*;
        class Outer {
          interface Markers {
            @interface Inject { }
          }
        }
        \u0040ApplicationScoped
        class Host412 implements Outer.Markers {
          \u0040Inject Widget434e widget;
        }
        """);
    SourceMetadataScanner scanner = new SourceMetadataScanner(
        AnalysisContext.builder()
            .framework(AnalysisContext.Framework.QUARKUS)
            .frameworkVersion("3.40.1")
            .id("quarkus-production")
            .fixtureId("quarkus-d2ordinary")
            .javaRelease(21)
            .repositoryRoot(temp)
            .applicationClasses(temp.resolve("classes"))
            .selectedProfile("production")
            .analysisScope(AnalysisContext.Scope.PRODUCTION)
            .sourceRoot("src/main/java", root,
                AnalysisContext.Scope.PRODUCTION, true)
            .dependencyClasspathRequired(false)
            .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
                "quarkus-cdi-annotations", "source_annotations",
                AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"))
            .provenance(AnalysisContext.Provenance.forTesting())
            .build());
    SourceMetadataScannerState.SourceFile all =
        scanner.sourceFile("demo.Outer").orElseThrow();
    assertEquals(java.util.Optional.of("demo.Outer$Markers"),
        MintArbitrationSameUnit.sameCompilationUnitNestedName(
            scanner, all, "demo.Host412", "Outer.Markers"),
        "control: the ORDINARY dotted shape still resolves via the "
            + "walk flag-off (the k412 answer — degradation "
            + "preserved)");
  }

  /**
   * M2-off (FIX batch M2 — the flag-off twin of FrameworkEntrypointFactsTest
   * m2a, keep-behavior PIN): with the mirror opted out, the wildcard
   * {@code @Produces} on a COMPILED_ERRORS-shaped file ADMITS through
   * the TEXTUAL degradation path — flag-off deployments keep TODAY's
   * behavior byte-identically (the DD-001 accepted consequence; the
   * b2 precedent). Expected PASS pre- and post-fix.
   */
  @Test
  void m2OffWildcardProducesErrorFileKeepsTheDegradationAdmit()
      throws IOException {
    Path root = temp.resolve("quarkus-m2off-producer-degradation/src/main/java");
    writeJakartaStubs(root);
    write(root, "jakarta/enterprise/inject/Produces.java", """
        package jakarta.enterprise.inject;
        public \u0040interface Produces { }
        """);
    write(root, "demo/WidgetM2.java", """
        package demo;
        public class WidgetM2 { }
        """);
    write(root, "demo/ProducerM2.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.inject.*;
        \u0040ApplicationScoped
        public class ProducerM2 {
          \u0040Produces
          WidgetM2 make() { return null; }
          int broken() { return undefinedSymbol(); }
        }
        """);
    SourceMetadataScanner scanner = new SourceMetadataScanner(
        AnalysisContext.builder()
            .framework(AnalysisContext.Framework.QUARKUS)
            .frameworkVersion("3.40.1")
            .id("quarkus-production")
            .fixtureId("quarkus-m2off-producer-degradation")
            .javaRelease(17)
            .repositoryRoot(temp)
            .applicationClasses(temp.resolve("classes"))
            .selectedProfile("production")
            .analysisScope(AnalysisContext.Scope.PRODUCTION)
            .sourceRoot("src/main/java", root,
                AnalysisContext.Scope.PRODUCTION, true)
            .dependencyClasspathRequired(false)
            .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
                "quarkus-cdi-annotations", "source_annotations",
                AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"))
            .provenance(AnalysisContext.Provenance.forTesting())
            .build());
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.ProducerM2").orElseThrow();
    String block = MirrorMemberExtraction.methods(scanner, file).stream()
        .filter(method -> method.name().equals("make"))
        .findFirst().orElseThrow().annotationBlock();
    assertTrue(SourceMetadataScannerTextLayer12.cdiProducerAnnotation(
            scanner, file, "demo.ProducerM2", block),
        "flag-off: the mirror is absent — the wildcard producer "
            + "admit stands through the TEXTUAL degradation path "
            + "(byte-identical flag-off behavior)");
  }
}
