package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.Isolated;

/**
 * javac index shapes for the proxy-target type matching behind the
 * {@code flpath.java.symbolindex} flag, for issue #89.
 *
 * <p>Each repair cell asserts the flag-on index-shape answer and its
 * flag-off textual golden; each abstention/parity cell pins that a
 * decline leaves the textual answer byte-identical. The ladder is
 * repair-only: a textual TRUE is never overridden; the shape arm only
 * fills textual FALSE vacuums (PLAN-89 §3). The class runs
 * same-thread and {@link Isolated isolated} because it writes the
 * flag.
 */
@Isolated
@Execution(ExecutionMode.SAME_THREAD)
class JavacProxyTargetMigrationTest {
  /** Opt-out flag: defaults ON since #66; "false" pins the textual path. */
  private static final String FLAG = "flpath.java.symbolindex";

  @TempDir Path temp;

  /** The flag value to restore after each test. */
  private String initialFlag;

  @BeforeEach
  void saveFlag() {
    initialFlag = System.getProperty(FLAG);
  }

  @AfterEach
  void clearFlag() {
    if (initialFlag == null) {
      System.clearProperty(FLAG);
    } else {
      System.setProperty(FLAG, initialFlag);
    }
  }

  // ------------------------------------------------------------------
  // A. Nested-declaring-type repairs (the V1/V2/V3 vacuums)
  // ------------------------------------------------------------------

  // A1: the acceptance cell — a binary nested spelling
  // (`demo.Outer$Inner`) is a textual vacuum (the textual arms key on
  // the file's TOP-LEVEL type, probe P1); the declaring type's index
  // shape repairs the row match flag-on. Flag-off keeps the textual
  // abstention (no proxy fact). A14 rides here: the seam carries no
  // evidence channel (diagnostics stay empty).
  @Tag("sootup")
  @Test
  void nestedBinarySpellingRepairsFlagOn() throws IOException {
    Path sourceRoot = root("a1");
    nestedTarget(sourceRoot);
    AnalysisContext context = springContext(sourceRoot,
        List.of(row("a1", "demo.Outer$Inner", "tick")));
    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(context);
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    goldenOff(off, "demo.Outer#tick",
        "flag-off golden: the nested binary spelling is a textual "
            + "vacuum — the row does not match and the potential "
            + "fact stays non-DEFINITE");
    assertEquals(1, proxies(on, "demo.Outer#tick").size(), on.toString());
    assertEquals(SemanticCallFacts.Certainty.DEFINITE,
        proxy(on, "demo.Outer#tick").certainty(),
        "flag-on: the declaring type's shape repairs the row match");
    assertTrue(on.diagnostics().isEmpty(),
        "A14: the seam carries no evidence channel: " + on.diagnostics());
  }

  // A2: the dotted canonical nested spelling (`demo.Outer.Inner`).
  @Tag("sootup")
  @Test
  void nestedCanonicalSpellingRepairsFlagOn() throws IOException {
    Path sourceRoot = root("a2");
    nestedTarget(sourceRoot);
    AnalysisContext context = springContext(sourceRoot,
        List.of(row("a2", "demo.Outer.Inner", "tick")));
    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(context);
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    goldenOff(off, "demo.Outer#tick",
        "flag-off golden: the dotted nested spelling is a textual vacuum");
    assertEquals(SemanticCallFacts.Certainty.DEFINITE,
        proxy(on, "demo.Outer#tick").certainty(),
        "flag-on: the canonical spelling of the SAME indexed "
            + "declaration repairs the row match");
  }

  // A3: the nested SIMPLE name (`Inner`) — unique in the index.
  @Tag("sootup")
  @Test
  void nestedSimpleNameRepairsFlagOn() throws IOException {
    Path sourceRoot = root("a3");
    nestedTarget(sourceRoot);
    AnalysisContext context = springContext(sourceRoot,
        List.of(row("a3", "Inner", "tick")));
    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(context);
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    goldenOff(off, "demo.Outer#tick",
        "flag-off golden: arm 3 compares the TOP-LEVEL simple name "
            + "(Outer), so the nested simple name is a vacuum");
    assertEquals(SemanticCallFacts.Certainty.DEFINITE,
        proxy(on, "demo.Outer#tick").certainty(),
        "flag-on: the unique usable index Inner is the declaring type");
  }

  // A4: the nested simple name is AMBIGUOUS in the index (a second
  // usable Inner elsewhere) — abstention is preserved.
  @Tag("sootup")
  @Test
  void ambiguousNestedSimpleNameStaysUnmatched() throws IOException {
    Path sourceRoot = root("a4");
    nestedTarget(sourceRoot);
    write(sourceRoot, "other/Holder.java", """
        package other;
        public class Holder { public static class Inner { } }
        """);
    AnalysisContext context = springContext(sourceRoot,
        List.of(row("a4", "Inner", "tick")));
    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(context);
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    goldenOff(off, "demo.Outer#tick",
        "flag-off golden");
    assertTrue(proxies(on, "demo.Outer#tick").stream()
            .allMatch(fact -> fact.certainty()
                != SemanticCallFacts.Certainty.DEFINITE),
        "flag-on: two usable index Inner types — the shape arm "
            + "abstains exactly like the textual uniqueness arm");
  }

  // A5: two TOP-LEVEL files share the simple name — the textual arm-3
  // abstention (2 files) is preserved by the index count (2 usable).
  @Tag("sootup")
  @Test
  void ambiguousTopLevelSimpleNameStaysUnmatched() throws IOException {
    Path sourceRoot = root("a5");
    write(sourceRoot, "demo/Thing.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.transaction.annotation.Transactional;
        @Component public class Thing { @Transactional public void tick() { } }
        """);
    write(sourceRoot, "other/Thing.java",
        "package other; public class Thing { }\n");
    AnalysisContext context = springContext(sourceRoot,
        List.of(row("a5", "Thing", "tick")));
    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(context);
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    goldenOff(off, "demo.Thing#tick",
        "flag-off golden: arm 3 counts 2 files and abstains — the "
            + "potential fact stays non-DEFINITE");
    assertTrue(proxies(on, "demo.Thing#tick").stream()
            .allMatch(fact -> fact.certainty()
                != SemanticCallFacts.Certainty.DEFINITE),
        "flag-on: the index count sees 2 usable Thing types and "
            + "abstains — no fabricated DEFINITE");
  }

  // A6: qualified divergent spellings never repair (a different type
  // is a different type; case-divergence included).
  @Tag("sootup")
  @Test
  void divergentQualifiedSpellingsNeverRepair() throws IOException {
    Path sourceRoot = root("a6");
    nestedTarget(sourceRoot);
    for (String spelling : List.of("demo.Other", "demo.outer",
        "demo.outer$inner", "demo.Outer$inner")) {
      AnalysisContext context = springContext(sourceRoot,
          List.of(row("a6", spelling, "tick")));
      System.setProperty(FLAG, "false");
      SemanticCallFacts off = analyze(context);
      System.setProperty(FLAG, "true");
      SemanticCallFacts on = analyze(context);
      goldenOff(off, "demo.Outer#tick",
          "flag-off golden (" + spelling + ")");
      assertTrue(proxies(on, "demo.Outer#tick").stream()
              .allMatch(fact -> fact.certainty()
                  != SemanticCallFacts.Certainty.DEFINITE),
          "flag-on (" + spelling + "): the qualified shape arm is "
              + "exact and case-sensitive — no fabrication");
    }
  }

  // A7: the control — a top-level target with the exact qualified
  // spelling matches in BOTH flag states (the textual arm 1 answer).
  @Tag("sootup")
  @Test
  void topLevelExactSpellingMatchesInBothFlagStates() throws IOException {
    Path sourceRoot = root("a7");
    write(sourceRoot, "demo/Greeter.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.transaction.annotation.Transactional;
        @Component public class Greeter { @Transactional public void tick() { } }
        """);
    AnalysisContext context = springContext(sourceRoot,
        List.of(row("a7", "demo.Greeter", "tick")));
    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(context);
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    assertEquals(SemanticCallFacts.Certainty.DEFINITE,
        proxy(off, "demo.Greeter#tick").certainty(),
        "flag-off golden: arm 1 answers textually");
    assertEquals(SemanticCallFacts.Certainty.DEFINITE,
        proxy(on, "demo.Greeter#tick").certainty(),
        "flag-on: a textual TRUE is never overridden");
  }

  // A8: characterization — a row naming the TOP-LEVEL type of a
  // nested-method target still matches (the pre-existing arm-1
  // over-approximation, kept by repair-only).
  @Tag("sootup")
  @Test
  void topLevelSpellingForNestedMethodKeepsTextualAnswer() throws IOException {
    Path sourceRoot = root("a8");
    nestedTarget(sourceRoot);
    AnalysisContext context = springContext(sourceRoot,
        List.of(row("a8", "demo.Outer", "tick")));
    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(context);
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    assertEquals(SemanticCallFacts.Certainty.DEFINITE,
        proxy(off, "demo.Outer#tick").certainty(),
        "flag-off golden: arm 1 matches the top-level spelling");
    assertEquals(SemanticCallFacts.Certainty.DEFINITE,
        proxy(on, "demo.Outer#tick").certainty(),
        "flag-on characterization: the arm-1 answer is kept");
  }

  // A9: an anonymous-class owner (`demo.Own$1` binary spelling) — the
  // anchor resolves `unknown`, which names no index type: decline in
  // both flag states. INVERTED (issue #159 Part 2, PLAN-159 P2.2e,
  // sanctioned edit): the anonymous-class method is no longer a
  // SCANNED proxy target at all — its binary owner is unnameable in
  // the text seam, so attributing it to the top-level class was a
  // fabricated owner (and, paired with an outer same-signature
  // method, a duplicate-ID crash — FV11). The previous cell pinned
  // the fabrication positively (`target(...)` non-vacuity +
  // `goldenOff` existence); the inversion pins the abstention with
  // positive emptiness assertions in BOTH flag states.
  @Tag("sootup")
  @Test
  void anonymousOwnerDeclines() throws IOException {
    Path sourceRoot = root("a9");
    write(sourceRoot, "demo/Own.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.transaction.annotation.Transactional;
        @Component public class Own {
          Object holder = new Object() {
            @Transactional public void run() { }
          };
        }
        """);
    AnalysisContext context = springContext(sourceRoot,
        List.of(row("a9", "demo.Own$1", "run")));
    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(context);
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    assertEquals(0, scanner(sourceRoot)
            .proxyTargets(AnalysisContext.Framework.SPRING_BOOT).stream()
            .filter(item -> item.method().name().equals("run")).count(),
        "P2.2e abstention (#159 item 3, FV6/FV11): the "
            + "anonymous-class method is NOT a scanned proxy target");
    assertTrue(proxies(off, "demo.Own#run").isEmpty(),
        "flag-off: no fabricated demo.Own#run proxy fact exists");
    assertTrue(proxies(on, "demo.Own#run").isEmpty(),
        "flag-on: no fabricated demo.Own#run proxy fact exists "
            + "either — the abstention is flag-independent");
  }

  // A10: a local-class owner — a STRUCTURAL decline (shapeIsUsable
  // excludes the LOCAL nesting kind), not a probe-dependent one.
  @Tag("sootup")
  @Test
  void localClassOwnerDeclines() throws IOException {
    Path sourceRoot = root("a10");
    write(sourceRoot, "demo/Own2.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.transaction.annotation.Transactional;
        @Component public class Own2 {
          public void harness() {
            class Local {
              @Transactional public void work() { }
            }
            new Local().work();
          }
        }
        """);
    AnalysisContext context = springContext(sourceRoot,
        List.of(row("a10", "demo.Own2$1Local", "work")));
    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(context);
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    assertEquals(1, scanner(sourceRoot)
            .proxyTargets(AnalysisContext.Framework.SPRING_BOOT).stream()
            .filter(item -> item.method().name().equals("work")).count(),
        "non-vacuity: the local-class method is a scanned proxy target");
    goldenOff(off, "demo.Own2#work",
        "flag-off golden");
    assertTrue(proxies(on, "demo.Own2#work").stream()
            .allMatch(fact -> fact.certainty()
                != SemanticCallFacts.Certainty.DEFINITE),
        "flag-on: LOCAL nesting kinds are never usable — decline");
  }

  // A11/A11b: D1 — the shape arm performs NO generic erasure; both
  // the qualified and the unqualified generic spellings stay FALSE
  // (the textual arms already refused them).
  @Tag("sootup")
  @Test
  void genericSpellingsNeverRepair() throws IOException {
    Path sourceRoot = root("a11");
    nestedTarget(sourceRoot);
    for (String spelling : List.of("demo.Outer$Inner<java.lang.String>",
        "Inner<String>")) {
      AnalysisContext context = springContext(sourceRoot,
          List.of(row("a11", spelling, "tick")));
      System.setProperty(FLAG, "false");
      SemanticCallFacts off = analyze(context);
      System.setProperty(FLAG, "true");
      SemanticCallFacts on = analyze(context);
      goldenOff(off, "demo.Outer#tick",
          "flag-off golden (" + spelling + ")");
      assertTrue(proxies(on, "demo.Outer#tick").stream()
              .allMatch(fact -> fact.certainty()
                  != SemanticCallFacts.Certainty.DEFINITE),
          "flag-on (" + spelling + "): a `<` spelling declines — "
              + "the shape arm never erases generics");
    }
  }

  // A12: the seam-level identity cell — the declaring type of the
  // nested proxy method is the index's demo.Outer$Inner (binary) /
  // demo.Outer.Inner (canonical); flag-off the seam is empty.
  @Test
  void declaringTypeIsTheNestedIndexShape() throws IOException {
    Path sourceRoot = root("a12");
    nestedTarget(sourceRoot);
    System.setProperty(FLAG, "true");
    SourceMetadataScanner scanner = scanner(sourceRoot);
    SourceMetadataScannerState.ProxyTarget target = target(scanner, "tick");
    assertEquals("demo.Outer$Inner", scanner.ownerTypeFor(
        target.file(), target.method()),
        "the normalized anchor names the nested declaring type");
    Optional<JavacSourceSymbolIndex.TypeInfo> shape =
        JavacProxyTargetTypeShapes.of(scanner).declaringType(target);
    assertEquals(Optional.of("demo.Outer$Inner"),
        shape.map(JavacSourceSymbolIndex.TypeInfo::binaryName),
        "the seam resolves the unique usable index type");
    assertEquals(Optional.of("demo.Outer.Inner"),
        shape.map(JavacSourceSymbolIndex.TypeInfo::canonicalName),
        "the canonical spelling is dotted");
    System.setProperty(FLAG, "false");
    SourceMetadataScanner textual = scanner(sourceRoot);
    assertEquals(Optional.empty(),
        JavacProxyTargetTypeShapes.of(textual).declaringType(
            target(textual, "tick")),
        "flag-off: the seam is empty");
  }

  // A13: an error-shaped declaring type (CYCLIC inheritance — probe
  // P3: `extends missing.B` does NOT set type-level errorType) —
  // decline in both flag states.
  @Tag("sootup")
  @Test
  void cyclicDeclaringTypeDeclines() throws IOException {
    Path sourceRoot = root("a13");
    write(sourceRoot, "demo/Cyc.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.transaction.annotation.Transactional;
        @Component public class Cyc {
          public static class Inner extends Inner {
            @Transactional public void tick() { }
          }
        }
        """);
    AnalysisContext context = springContext(sourceRoot,
        List.of(row("a13", "demo.Cyc$Inner", "tick")));
    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(context);
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    goldenOff(off, "demo.Cyc#tick",
        "flag-off golden");
    assertTrue(proxies(on, "demo.Cyc#tick").stream()
            .allMatch(fact -> fact.certainty()
                != SemanticCallFacts.Certainty.DEFINITE),
        "flag-on: a cyclic (error-typed) declaring type is not "
            + "usable — decline");
  }

  // A15: the #90 anchor-divergence pin — First is nested INSIDE
  // Inner and tick directly follows First's `}`: the RAW anchor would
  // resolve demo.Outer$Inner$First (a usable index type), the
  // normalized anchor resolves demo.Outer$Inner. Red under exactly
  // the raw-anchor mutation.
  @Tag("sootup")
  @Test
  void anchorDivergencePinRepairsTheTrueOwner() throws IOException {
    Path sourceRoot = root("a15");
    write(sourceRoot, "demo/Outer.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.transaction.annotation.Transactional;
        @Component public class Outer {
          public static class Inner {
            public static class First { }
            @Transactional public void tick() { }
          }
        }
        """);
    AnalysisContext context = springContext(sourceRoot,
        List.of(row("a15", "demo.Outer$Inner", "tick")));
    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(context);
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    SourceMetadataScanner scanner = scanner(sourceRoot);
    SourceMetadataScannerState.ProxyTarget target = target(scanner, "tick");
    assertEquals("demo.Outer$Inner", scanner.ownerTypeFor(
        target.file(), target.method()),
        "non-vacuity: the normalized anchor names the true owner "
            + "(the raw anchor would name demo.Outer$Inner$First)");
    goldenOff(off, "demo.Outer#tick",
        "flag-off golden");
    assertEquals(SemanticCallFacts.Certainty.DEFINITE,
        proxy(on, "demo.Outer#tick").certainty(),
        "flag-on: the normalized anchor's type repairs the row match");
  }

  // A16: the accepted granularity divergence — a TOP-LEVEL demo.Inner
  // target with a simple `Inner` row: arm 3 counts 2 files (the
  // cyclic duplicate in a SECOND package — same-package would trip
  // flagDuplicates and mark both unusable) and abstains; the index
  // sees exactly 1 USABLE Inner and repairs.
  @Tag("sootup")
  @Test
  void errorTypedDuplicateSimpleNameRepairsThroughTheIndex() throws IOException {
    Path sourceRoot = root("a16");
    write(sourceRoot, "demo/Inner.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.transaction.annotation.Transactional;
        @Component public class Inner { @Transactional public void tick() { } }
        """);
    write(sourceRoot, "other/Inner.java",
        "package other; public class Inner extends Inner { }\n");
    AnalysisContext context = springContext(sourceRoot,
        List.of(row("a16", "Inner", "tick")));
    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(context);
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    goldenOff(off, "demo.Inner#tick",
        "flag-off golden: arm 3 counts 2 files and abstains — the "
            + "potential fact stays non-DEFINITE");
    assertEquals(SemanticCallFacts.Certainty.DEFINITE,
        proxy(on, "demo.Inner#tick").certainty(),
        "flag-on: the cyclic duplicate is not a usable referent — "
            + "the unique usable Inner is the true target (the "
            + "accepted divergence, PLAN-89 §3.2)");
  }

  // A17: interaction — a row whose targetType is shape-repaired but
  // whose candidateId names the nested simple name is STILL dropped
  // by the candidateId filter (it compares TOP-LEVEL simple names;
  // the full binary spelling is also dropped). Characterization: the
  // candidateId filter is out of scope.
  @Tag("sootup")
  @Test
  void candidateIdFilterStillComparesTopLevelSimpleNames() throws IOException {
    Path sourceRoot = root("a17");
    nestedTarget(sourceRoot);
    AnalysisContext context = springContext(sourceRoot, List.of(
        row("a17-simple", "Inner", "demo.Outer$Inner", "tick", null),
        row("a17-binary", "demo.Outer$Inner", "demo.Outer$Inner",
            "tick", null)));
    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(context);
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    goldenOff(off, "demo.Outer#tick",
        "flag-off golden");
    assertTrue(proxies(on, "demo.Outer#tick").stream()
            .allMatch(fact -> fact.certainty()
                  != SemanticCallFacts.Certainty.DEFINITE),
        "flag-on: the repaired targetType does not bypass the "
            + "candidateId filter (a documented residual)");
  }

  // A18: interaction — same-name overloads in the nested owner: a
  // DESCRIPTOR-BEARING row repairs its exact overload; a DESCRIPTORLESS
  // row keeps the descriptorless-ambiguity downgrade (the repair must
  // not bypass the overload guard).
  @Tag("sootup")
  @Test
  void overloadedNestedOwnerKeepsDescriptorSemantics() throws IOException {
    Path sourceRoot = root("a18");
    write(sourceRoot, "demo/Outer.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.transaction.annotation.Transactional;
        @Component public class Outer {
          public static class Inner {
            @Transactional public void tick(String value) { }
            @Transactional public void tick(Integer count) { }
          }
        }
        """);
    AnalysisContext context = springContext(sourceRoot, List.of(
        row("a18", null, "demo.Outer$Inner", "tick",
            "(Ljava/lang/String;)V")));
    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(context);
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    assertTrue(proxiesWithDescriptor(off, "(Ljava/lang/String;)V").stream()
            .allMatch(fact -> fact.certainty()
                != SemanticCallFacts.Certainty.DEFINITE),
        "flag-off golden: no row matches textually");
    assertEquals(SemanticCallFacts.Certainty.DEFINITE,
        proxyWithDescriptor(on, "(Ljava/lang/String;)V").certainty(),
        "flag-on: the descriptor-bearing row repairs its exact "
            + "overload");
    assertTrue(proxiesWithDescriptor(on, "(Ljava/lang/Integer;)V").stream()
            .allMatch(fact -> fact.certainty()
                != SemanticCallFacts.Certainty.DEFINITE),
        "flag-on: the sibling overload keeps the no-row answer");
    // The descriptorless composition: both overloads match the row,
    // the ambiguity guard downgrades. (CR-2: the flag-off twin — the
    // descriptorless row is a textual vacuum, so the potential facts
    // keep the no-row answer.)
    AnalysisContext descriptorless = springContext(sourceRoot, List.of(
        row("a18b", null, "demo.Outer$Inner", "tick", null)));
    System.setProperty(FLAG, "false");
    SemanticCallFacts descriptorlessOff = analyze(descriptorless);
    assertTrue(proxies(descriptorlessOff, "demo.Outer#tick").size() >= 2,
        "flag-off twin: both overload facts exist: "
            + descriptorlessOff.frameworkFacts());
    assertTrue(proxies(descriptorlessOff, "demo.Outer#tick").stream()
            .allMatch(fact -> fact.certainty()
                == SemanticCallFacts.Certainty.POSSIBLE),
        "flag-off twin: the descriptorless row is a textual vacuum — "
            + "the potential facts keep the no-row answer: "
            + descriptorlessOff.frameworkFacts());
    System.setProperty(FLAG, "true");
    SemanticCallFacts ambiguous = analyze(descriptorless);
    assertTrue(proxies(ambiguous, "demo.Outer#tick").size() >= 2,
        "flag-on: both overload facts exist: "
            + ambiguous.frameworkFacts());
    assertTrue(proxies(ambiguous, "demo.Outer#tick").stream()
            .allMatch(fact -> fact.certainty()
                == SemanticCallFacts.Certainty.POSSIBLE),
        "flag-on: a descriptorless row on an overloaded method stays "
            + "POSSIBLE — the repair does not bypass the ambiguity "
            + "guard: " + ambiguous.frameworkFacts());
  }

  // A19 (REVIEW_89_1): a row naming the usable SIBLING type
  // (`demo.Outer$Inner$First` — the type the RAW anchor would
  // misattribute under the #90 divergence) does not match under the
  // normalized anchor: the qualified arm compares exact identities,
  // and the member-membership confirmation would decline the sibling
  // even if the names agreed (receipt M8).
  @Tag("sootup")
  @Test
  void rowNamingTheUsableSiblingNeverRepairs() throws IOException {
    Path sourceRoot = root("a19");
    write(sourceRoot, "demo/Outer.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.transaction.annotation.Transactional;
        @Component public class Outer {
          public static class Inner {
            public static class First { }
            @Transactional public void tick() { }
          }
        }
        """);
    AnalysisContext context = springContext(sourceRoot,
        List.of(row("a19", "demo.Outer$Inner$First", "tick")));
    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(context);
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    goldenOff(off, "demo.Outer#tick",
        "flag-off golden: the sibling spelling is a textual vacuum");
    assertTrue(proxies(on, "demo.Outer#tick").stream()
            .allMatch(fact -> fact.certainty()
                != SemanticCallFacts.Certainty.DEFINITE),
        "flag-on: the declaring type is demo.Outer$Inner — a row "
            + "naming the sibling never repairs");
  }

  // A20 (REVIEW_89_2): the constructor-coincidence pin — a sibling
  // class NAMED like the method (`tick`) whose implicit constructor
  // is indexed under that name; a row naming that sibling never
  // repairs (the member-membership filter requires a METHOD-kind
  // member — receipt M9: under the raw-anchor mutation with the kind
  // check removed, the constructor would satisfy the filter and
  // fabricate the repair).
  @Tag("sootup")
  @Test
  void siblingNamedLikeTheMethodNeverRepairs() throws IOException {
    Path sourceRoot = root("a20");
    write(sourceRoot, "demo/Outer.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.transaction.annotation.Transactional;
        @Component public class Outer {
          public static class Inner {
            public static class tick { }
            @Transactional public void tick() { }
          }
        }
        """);
    AnalysisContext context = springContext(sourceRoot,
        List.of(row("a20", "demo.Outer$Inner$tick", "tick")));
    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(context);
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    goldenOff(off, "demo.Outer#tick",
        "flag-off golden: the sibling spelling is a textual vacuum");
    assertTrue(proxies(on, "demo.Outer#tick").stream()
            .allMatch(fact -> fact.certainty()
                != SemanticCallFacts.Certainty.DEFINITE),
        "flag-on: the declaring type is demo.Outer$Inner — a row "
            + "naming the tick-named sibling never repairs");
  }

  // A21 (CodeRabbit CR-1): the case-fold relation of the uniqueness
  // count must MATCH the equalsIgnoreCase relation used everywhere
  // else — `Inner` vs a dotless-ı sibling (`ınner`, U+0131) is
  // EQUAL under equalsIgnoreCase (toUpperCase('ı') == 'I') but
  // DISTINCT under toLowerCase(Locale.ROOT) keys; a lowercased-key
  // count map under-declares the ambiguity and would repair a row
  // the arm-3 semantics refuse. Red under the lowercased-key
  // mutation (receipt M10).
  @Tag("sootup")
  @Test
  void caseFoldVariantSiblingStaysAmbiguous() throws IOException {
    Path sourceRoot = root("a21");
    nestedTarget(sourceRoot);
    write(sourceRoot, "other/Holder.java", """
        package other;
        public class Holder { public static class ınner { } }
        """);
    AnalysisContext context = springContext(sourceRoot,
        List.of(row("a21", "Inner", "tick")));
    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(context);
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    goldenOff(off, "demo.Outer#tick",
        "flag-off golden: the nested simple name is a textual vacuum");
    assertTrue(proxies(on, "demo.Outer#tick").stream()
            .allMatch(fact -> fact.certainty()
                != SemanticCallFacts.Certainty.DEFINITE),
        "flag-on: Inner and ınner are equal under the case-fold "
            + "relation — the count sees two referents and abstains");
  }

  // ------------------------------------------------------------------
  // Q. Quarkus twins
  // ------------------------------------------------------------------

  // Q1: a normal-scoped Quarkus nested owner repairs through the same
  // seam (binary spelling).
  @Tag("sootup")
  @Test
  void quarkusNestedOwnerRepairs() throws IOException {
    Path sourceRoot = root("q1");
    write(sourceRoot, "demo/Outer.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped public class Outer {
          public static class Inner { public void tick() { } }
        }
        """);
    AnalysisContext context = quarkusContext(sourceRoot,
        List.of(row("q1", "demo.Outer$Inner", "tick")));
    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(context);
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    goldenOff(off, "demo.Outer#tick",
        "flag-off golden");
    assertEquals(SemanticCallFacts.Certainty.DEFINITE,
        proxy(on, "demo.Outer#tick").certainty(),
        "flag-on: the Quarkus target repairs through the same seam");
  }

  // Q2: a NON-normal-scoped Quarkus target — flag-off the unmatched
  // row leaves skipNonNormalQuarkusTarget true (no fact); flag-on the
  // repaired active+selected non-overloaded row flips
  // exactMetadataTarget and the fact EMITS (the sanctioned
  // vacuum-fill promotion: external metadata naming the true target).
  @Tag("sootup")
  @Test
  void quarkusNonNormalScopedTargetEmitsThroughTheRepairedRow()
      throws IOException {
    Path sourceRoot = root("q2");
    write(sourceRoot, "demo/Dep.java", """
        package demo;
        import jakarta.enterprise.context.Dependent;
        @Dependent public class Dep {
          public static class Inner { public void tick() { } }
        }
        """);
    AnalysisContext context = quarkusContext(sourceRoot,
        List.of(row("q2", "demo.Dep$Inner", "tick")));
    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(context);
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    assertTrue(proxies(off, "demo.Dep#tick").isEmpty(),
        "flag-off golden: the non-normal-scoped target is skipped "
            + "with no matched row");
    assertEquals(1, proxies(on, "demo.Dep#tick").size(),
        "flag-on: the repaired exact row rescues the non-normal-"
            + "scoped target (the same evidence class that rescues "
            + "it with textual matches): " + on.frameworkFacts());
  }

  // ------------------------------------------------------------------
  // Helpers
  // ------------------------------------------------------------------

  private SemanticCallFacts analyze(AnalysisContext context) {
    return new JavaAnalysisAdapter().analyze(context);
  }

  private static List<SemanticCallFacts.Fact> proxies(
      SemanticCallFacts facts, String calleePrefix) {
    return facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("proxy_dispatch"))
        .filter(item -> item.caller().startsWith("spring:aop-proxy:")
            || item.caller().startsWith("quarkus:arc-client-proxy:"))
        .filter(item -> item.callee().startsWith(calleePrefix))
        .toList();
  }

  /** The proxy facts of one JVM method descriptor (overload identity). */
  private static List<SemanticCallFacts.Fact> proxiesWithDescriptor(
      SemanticCallFacts facts, String descriptor) {
    return proxies(facts, "demo.Outer#tick").stream()
        .filter(item -> item.evidence().stream()
            .anyMatch(evidence -> descriptor.equals(
                evidence.attributes().get("targetDescriptor"))))
        .toList();
  }

  private static SemanticCallFacts.Fact proxyWithDescriptor(
      SemanticCallFacts facts, String descriptor) {
    List<SemanticCallFacts.Fact> matches =
        proxiesWithDescriptor(facts, descriptor);
    assertFalse(matches.isEmpty(),
        "no proxy fact for descriptor " + descriptor + ": "
            + facts.frameworkFacts());
    return matches.get(0);
  }

  /**
   * Flag-off golden: the potential proxy fact EXISTS (an unmatched row
   * never suppresses it) but carries no DEFINITE — the textual vacuum
   * abstains. RED-discovered behavior fact: only the Quarkus
   * non-normal-scoped skip emits no fact at all (Q2).
   */
  private static void goldenOff(
      SemanticCallFacts facts, String callee, String message) {
    List<SemanticCallFacts.Fact> matches = proxies(facts, callee);
    assertFalse(matches.isEmpty(),
        "the potential fact exists: " + message);
    assertTrue(matches.stream().allMatch(fact -> fact.certainty()
        != SemanticCallFacts.Certainty.DEFINITE), message);
  }

  private static SemanticCallFacts.Fact proxy(
      SemanticCallFacts facts, String callee) {
    List<SemanticCallFacts.Fact> matches = proxies(facts, callee);
    assertFalse(matches.isEmpty(),
        "no proxy fact for " + callee + ": " + facts.frameworkFacts());
    return matches.get(0);
  }

  private SourceMetadataScanner scanner(Path sourceRoot) throws IOException {
    return new SourceMetadataScanner(springContext(sourceRoot, List.of()));
  }

  private static SourceMetadataScannerState.ProxyTarget target(
      SourceMetadataScanner scanner, String method) {
    return scanner.proxyTargets(AnalysisContext.Framework.SPRING_BOOT)
        .stream()
        .filter(item -> item.method().name().equals(method))
        .findFirst()
        .orElseThrow();
  }

  private void nestedTarget(Path sourceRoot) throws IOException {
    write(sourceRoot, "demo/Outer.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.transaction.annotation.Transactional;
        @Component public class Outer {
          public static class Inner {
            @Transactional public void tick() { }
          }
        }
        """);
  }

  private Path root(String id) throws IOException {
    return Files.createDirectories(
        temp.resolve(id).resolve("src/main/java"));
  }

  private AnalysisContext springContext(
      Path sourceRoot, List<AnalysisContext.ProxyTargetMetadata> rows)
      throws IOException {
    return context(AnalysisContext.Framework.SPRING_BOOT, sourceRoot,
        "2.7.18", 17, "spring-bean-annotations", rows);
  }

  private AnalysisContext quarkusContext(
      Path sourceRoot, List<AnalysisContext.ProxyTargetMetadata> rows)
      throws IOException {
    return context(AnalysisContext.Framework.QUARKUS, sourceRoot,
        "3.40.1", 21, "quarkus-cdi-annotations", rows);
  }

  private AnalysisContext context(
      AnalysisContext.Framework framework, Path sourceRoot,
      String frameworkVersion, int release, String metadataId,
      List<AnalysisContext.ProxyTargetMetadata> rows) throws IOException {
    Path project = sourceRoot.getParent().getParent().getParent();
    Path classes = Files.createDirectories(project.resolve("classes"));
    return AnalysisContext.builder()
        .id(project.getFileName().toString())
        .framework(framework)
        .frameworkVersion(frameworkVersion)
        .fixtureId("javac-proxy-target-test")
        .javaRelease(release)
        .repositoryRoot(project)
        .applicationClasses(classes)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot,
            AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .frameworkBindingMetadata(new AnalysisContext.FrameworkBindingMetadata(
            "0.1.0", List.of(), List.of(), rows))
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            metadataId, "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED,
            "src/main/java"))
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
  }

  private static AnalysisContext.ProxyTargetMetadata row(
      String id, String targetType, String method) {
    return row(id, null, targetType, method, null);
  }

  private static AnalysisContext.ProxyTargetMetadata row(
      String id, String candidateId, String targetType, String method,
      String descriptor) {
    return new AnalysisContext.ProxyTargetMetadata(
        id, candidateId, targetType, method, descriptor,
        "spring-aop-advisor", Boolean.TRUE, Boolean.TRUE,
        "exact framework proxy target", null, null);
  }

  private static void write(Path root, String relative, String source)
      throws IOException {
    Path path = root.resolve(relative);
    Files.createDirectories(path.getParent());
    Files.writeString(path, source);
  }
}
