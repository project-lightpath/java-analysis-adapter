package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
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
 * The flag-off lane: the relocated k421/k429/k430 degradation arms
 * PLUS the b-family flag-off twins (b2/b4/b5Off/b6Off) and the
 * save/restore sentinel — the pins of the textual-path verdicts a
 * deployment that opts out of the javac mirror keeps byte-identically
 * (byte-identity = no key gained, no fact lost). The c3/m2 flag-off
 * twins ride 3b and d2 rides 4 — never here.
 *
 * <p>The suite's test methods run CONCURRENTLY (junit-platform.properties),
 * so a {@code flpath.java.symbolindex} flip is safe only inside an
 * {@code @Isolated} + {@code SAME_THREAD} class — the
 * Jep512LaunchProtocolFlagOffTest precedent; the flag-ON cells live in
 * FrameworkEntrypointFactsTest (b1/b5/b6/b7/b8/b8b/b8c/b9/b10/b11/
 * b12/b13/b14/b15/b16/b17/b18/b19/b20 + the m2 family).
 *
 * <p>Flag hygiene: a FRESH root and context per cell, the property
 * saved and restored around the run ({@code JSSI.of} reads the
 * property per call; the arbiter memos are keyed per scanner
 * instance, so each cell's scanner is fresh too). The save/restore
 * mechanics are static helpers whose capture RETURNS to the caller:
 * {@code optOut()} returns the incoming value, {@code restore}
 * restores it verbatim (null clears, a set value is restored — never
 * a blind clear). The lifecycle owns its capture; a test body never
 * writes it. A single {@code @AfterEach} restores-then-checks: the
 * flag reads its pre-test value after every cell.
 *
 * <p>The snapshot fence composes trivially with this lane: flag-off
 * there is no mirror, hence no compiled snapshot and no digest
 * comparison — the textual capture IS the scan's view; the fence's
 * disk-read parity governs the flag-ON lane only.
 */
@Isolated
@Execution(ExecutionMode.SAME_THREAD)
final class MirrorCompileErrorDegradationFlagOffTest {
  private static final String FLAG = "flpath.java.symbolindex";

  @TempDir
  Path temp;

  private String incomingFlag;
  private String preTestFlag;

  /** Returns the incoming value; the lifecycle owns its own capture. */
  private static String optOut() {
    String incoming = System.getProperty(FLAG);
    System.setProperty(FLAG, "false");
    return incoming;
  }

  /** Restores verbatim: null clears, a set value is restored. */
  private static void restore(String incoming) {
    if (incoming == null) {
      System.clearProperty(FLAG);
    } else {
      System.setProperty(FLAG, incoming);
    }
  }

  @BeforeEach
  void optOutBeforeEach() {
    preTestFlag = System.getProperty(FLAG);
    incomingFlag = optOut();
  }

  /**
   * Restore-then-check: the flag reads its pre-test value after every
   * cell. The check basis is the pre-test record, captured before the
   * opt-out — a clobbered capture restores the wrong value and the
   * check fires.
   */
  @AfterEach
  void restoreAndCheck() {
    restore(incomingFlag);
    assertEquals(preTestFlag, System.getProperty(FLAG),
        "the flag must read its pre-test value after every cell");
  }

  private static void write(Path root, String relative, String source)
      throws IOException {
    Path path = root.resolve(relative);
    Files.createDirectories(path.getParent());
    Files.writeString(path, source);
  }

  /** Fixture-local jakarta stubs: the clean-premise cells compile against them. */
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

  private static List<SemanticCallFacts.Fact> injectionFacts(SemanticCallFacts facts) {
    return facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
  }

  /**
   * Flag-off: a COMPILED_ERRORS-shaped host (an undefined symbol beside
   * the wildcard {@code @Inject}) MINTS through the TEXTUAL path — the
   * flag-off twin of the flag-on wholesale decline. Byte-identical
   * flag-off behavior: a deployment that opts out keeps today's
   * admits.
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
    List<SemanticCallFacts.Fact> injections = injectionFacts(facts);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("HostB2#widget")).count(),
        "flag-off: the mirror is absent — the textual degradation path "
            + "ADMITs exactly as today (byte-identical flag-off "
            + "behavior); facts: " + injections);
  }

  /**
   * Flag-off: a javac-clean benign-escape host (legal JLS 3.3 escape
   * spellings decoding to {@code aux} and {@code @Inject}) DECLINES —
   * today's flag-off behavior, preserved exactly. The decline is
   * over-determined across the textual arms, and the raw-escaped
   * annotation never mints through the textual occurrence layer: the
   * cell trips a text layer that starts DECODING escapes (the mint
   * would fire and the count would flip to ADMIT).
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
    write(root, "demo/HostB4Control.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.*;
        \u0040ApplicationScoped
        public class HostB4Control {
          \u0040Inject WidgetB4 control;
        }
        """);
    SemanticCallFacts facts = analyzeQuarkus(root);
    List<SemanticCallFacts.Fact> injections = injectionFacts(facts);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("HostB4Control#control")).count(),
        "control: the plain-spelling host MINTS — the scan is alive; the "
            + "decline is the escape host's alone; facts: " + injections);
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("HostB4#widget")).count(),
        "flag-off: the benign-escape shape declines — today's "
            + "flag-off behavior preserved byte-identically; a text "
            + "layer that decodes the escapes would mint and flip "
            + "this pin; facts: " + injections);
  }

  /**
   * Flag-off: the escape battery's three hosts (escaped static-import
   * spellings beside a RESOLVABLE holder that supplies only a FIELD
   * named Inject) all decline — today's flag-off behavior, carried
   * by the textual escape arms alone: decoded, each import resolves
   * to a field import (a field never binds the type context), so no
   * flag-independent arm vetoes. The cell trips a text layer that
   * starts DECODING escapes — the imports resolve as written and the
   * mints fire; the counts flip to ADMIT.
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
    write(root, "x/Outer.java", """
        package x;
        public class Outer {
          public static final Object Inject = null;
        }
        """);
    write(root, "demo/HostB6Control.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.*;
        \u0040ApplicationScoped
        public class HostB6Control {
          \u0040Inject WidgetB6 control;
        }
        """);
    SemanticCallFacts facts = analyzeQuarkus(root);
    List<SemanticCallFacts.Fact> injections = injectionFacts(facts);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("HostB6Control#control")).count(),
        "control: the plain-spelling host MINTS — the scan is alive; the "
            + "declines are the escape hosts' alone; facts: " + injections);
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("Host368c#")
                || item.caller().contains("Host369c#")
                || item.caller().contains("Host370c#")).count(),
        "flag-off: the escape battery declines — today's flag-off "
            + "behavior; a text layer that decodes the escapes would "
            + "mint and flip this pin; facts: " + injections);
  }

  /**
   * Flag-off: the rendered facts JSON carries the minted injection
   * fact AND keeps the {@code javacCompileErrorDegradedFiles} key
   * ABSENT — byte-identity's two halves: no key gained, no fact
   * lost. No mirror exists, so no degradation rows can render.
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
    SemanticCallFacts facts = analyzeQuarkus(root);
    assertTrue(facts.diagnostics().stream()
            .noneMatch(diagnostic -> diagnostic.code().equals("javac_compile_error_degraded")),
        "flag-off: no mirror, no degradation rows — the scan-global diagnostics "
            + "channel carries no degradation code either; diagnostics: "
            + facts.diagnostics());
    Path out = temp.resolve("b5off-out/b5off.json");
    Files.createDirectories(out.getParent());
    SemanticCallFactsJsonWriter.write(facts, null, out);
    String json = Files.readString(out);
    assertTrue(json.contains("HostB5#widget"),
        "flag-off: the minted injection fact stays in the rendered JSON "
            + "— the no-fact-lost half; json head: "
            + json.substring(0, Math.min(400, json.length())));
    assertFalse(json.contains("javacCompileErrorDegradedFiles"),
        "flag-off: no mirror, no degradation rows — the section key "
            + "stays ABSENT; json head: "
            + json.substring(0, Math.min(400, json.length())));
  }

  /**
   * The opt-out save/restore round-trips the incoming value: an
   * originally-absent flag stays absent (never the literal "null",
   * never a stray "false"), and a planted non-null value survives
   * opt-out and restore verbatim. The planted-value arm runs LAST so
   * the test body ENDS with the flag carrying the sentinel — a
   * capture-clobbering deviation restores the wrong value and the
   * restore-then-check fires. Drives the same static
   * helpers the lifecycle methods use; the lifecycle's own capture
   * is never touched, so the post-cell check proves no leak.
   */
  @Test
  void flagOptOutSaveRestoreRoundTripsTheIncomingValue() {
    System.clearProperty(FLAG);
    String nullCapture = optOut();
    assertNull(nullCapture, "an absent flag captures null");
    assertEquals("false", System.getProperty(FLAG), "the opt-out is live");
    restore(nullCapture);
    assertNull(System.getProperty(FLAG), "restore clears — never a literal, never a stray");
    System.setProperty(FLAG, "sentinel-421");
    String planted = optOut();
    assertEquals("sentinel-421", planted, "opt-out returns the planted incoming");
    assertEquals("false", System.getProperty(FLAG), "the opt-out is live");
    restore(planted);
    assertEquals("sentinel-421", System.getProperty(FLAG),
        "restore returns the planted value verbatim");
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
    List<SemanticCallFacts.Fact> injections = injectionFacts(facts);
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
    List<SemanticCallFacts.Fact> injections = injectionFacts(facts);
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
    List<SemanticCallFacts.Fact> injections = injectionFacts(facts);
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
