package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.Isolated;

/**
 * Issue #211 (slice 5 of the #197 umbrella, the endgame): javac's
 * correlated member shape is PRIMARY for the classic-main gate, the
 * {@code member_absent} decline is owner-conditioned and name-level
 * conditioned (protective — measured vacuous on constructible input),
 * and the advisory lane's NAME answers come from the advisory javac
 * index when it is healthy (the walk stays the site truth). The
 * divergence shape is a superclass OUTSIDE the selected file set
 * declaring a member {@code String} (the #186 ladder's one surviving
 * escape axis): the textual walk cannot see the classpath supertype,
 * resolves {@code java.lang.String}, and emits a classic main the
 * launcher cannot run; post-flip the correlated member's canonical
 * parameter vector declines it.
 *
 * <p>The flag-off arm keeps the textual answer (the #66 opt-out
 * golden, the slice-1 "Fo" precedent), and every decline/abstention
 * path keeps the #186 String-shadow ladder — javac decides the gate
 * only where the index positively correlates.
 *
 * <p>Same-thread and {@link Isolated isolated}: the class writes the
 * {@code flpath.java.symbolindex} flag, which production scan code
 * reads.
 */
@Isolated
@Execution(ExecutionMode.SAME_THREAD)
class JavacMainMethodAuthorityTest {
  /** Opt-out flag: defaults ON since #66; "false" pins the textual path. */
  private static final String FLAG = "flpath.java.symbolindex";

  @TempDir Path temp;

  /** The saved incoming flag value (K231, 4935586493). */
  private String savedIncomingFlag;

  @BeforeEach
  void saveIncomingFlag() {
    savedIncomingFlag = System.getProperty(FLAG);
  }

  @AfterEach
  void clearFlag() {
    if (savedIncomingFlag == null) {
      System.clearProperty(FLAG);
    } else {
      System.setProperty(FLAG, savedIncomingFlag);
    }
  }

  // ------------------------------------------------------------------
  // Cell 1: the control. Plain and varargs classic mains keep
  // byte-identical facts across the authority flip (the gate is
  // invisible on agreeing shapes; the varargs spelling agrees because
  // the textual layer folds "..." to "[]" and javac erases the varargs
  // parameter to java.lang.String[]).
  // ------------------------------------------------------------------

  @Test
  void correlatedClassicMainShapeFollowsTheIndex() throws IOException {
    Path sourceRoot = root("cell1");
    write(sourceRoot, "demo/App.java", """
        package demo;
        public class App {
          public static void main(String[] args) { }
        }
        """);
    write(sourceRoot, "demo/Variadic.java", """
        package demo;
        public class Variadic {
          public static void main(String... args) { }
        }
        """);
    for (String flag : List.of("true", "false")) {
      System.setProperty(FLAG, flag);
      SemanticCallFacts facts = analyze(sourceRoot, 17);
      for (String owner : List.of("demo.App", "demo.Variadic")) {
        SemanticCallFacts.Fact fact = classicMain(facts, owner);
        assertEquals(SemanticCallFacts.Certainty.POSSIBLE, fact.certainty(),
            owner + " flag=" + flag + ": " + fact);
        assertEquals("external JVM launcher", fact.caller());
        assertEquals(List.of("public static void main(String[])"),
            fact.evidence().get(0).symbols(), owner + " flag=" + flag);
        assertEquals("plain",
            fact.evidence().get(0).attributes().get("mechanism"));
      }
    }
  }

  // ------------------------------------------------------------------
  // Cell 2: the wrong-emission retire. A superclass OUTSIDE the
  // selected file set (a dependency-classpath type) declares a member
  // String, shadowing java.lang.String for the main's declaring class
  // (JLS 6.4.1: an inherited member type beats the implicit java.lang
  // on-demand import). The textual walk cannot see the supertype and
  // emits a classic main the launcher cannot run; under javac
  // authority the correlated member's canonical parameter vector
  // (demo.Base$String[]) declines the candidate. The flag-off arm
  // keeps the textual emission (the documented opt-out golden).
  // ------------------------------------------------------------------

  @Test
  void classpathSuperclassStringShadowDeclinesUnderJavacAuthority()
      throws IOException {
    Path project = temp.resolve("cell2");
    Path sourceRoot = project.resolve("src/main/java");
    Path classes = Files.createDirectories(project.resolve("classes"));
    Path external = Files.createDirectories(project.resolve("external-src"));
    write(external, "demo/Base.java", """
        package demo;
        public class Base { public class String { } }
        """);
    write(sourceRoot, "demo/C.java", """
        package demo;
        public class C extends Base {
          public static void main(String[] args) { }
        }
        """);
    assertEquals(0, javax.tools.ToolProvider.getSystemJavaCompiler().run(
        null, null, null, "--release", "17", "-d", classes.toString(),
        external.resolve("demo/Base.java").toString()));

    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(sourceRoot, classes, 17);
    assertTrue(on.frameworkFacts().stream()
            .noneMatch(item -> item.callee().equals("demo.C#main")),
        "the classpath-shadowed String parameter is not the classic "
            + "protocol's java.lang.String[] — javac declines the "
            + "candidate: " + on.frameworkFacts());

    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(sourceRoot, classes, 17);
    assertEquals(1, off.frameworkFacts().stream()
            .filter(item -> item.callee().equals("demo.C#main"))
            .filter(item -> item.modelRule().equals("jvm-main-entrypoint"))
            .count(),
        "the flag-off golden keeps the textual (wrong) emission: "
            + off.frameworkFacts());
  }

  // ------------------------------------------------------------------
  // Cell 3: the owner-miss protection. An escape-spelled package
  // directive (pack\u0061ge demo;) defeats the textual packageName
  // read, so the correlation's owner key misses the index — the
  // owner-conditioned decline must NOT fire (it would silently drop a
  // legitimate main); the textual ladder decides and the classic fact
  // survives both flag states.
  // ------------------------------------------------------------------

  @Test
  void ownerMissKeepsTheTextualLadder() throws IOException {
    Path sourceRoot = root("cell3");
    String backslash = String.valueOf((char) 92);
    write(sourceRoot, "demo/OwnerMiss.java",
        "pack" + backslash + "u0061ge demo;\n"
            + "public class OwnerMiss {\n"
            + "  public static void main(String[] args) { }\n"
            + "}\n");
    for (String flag : List.of("true", "false")) {
      System.setProperty(FLAG, flag);
      SemanticCallFacts facts = analyze(sourceRoot, 17);
      assertEquals(1, facts.frameworkFacts().stream()
              .filter(item -> item.callee().equals("OwnerMiss#main"))
              .filter(item -> item.modelRule().equals("jvm-main-entrypoint"))
              .count(),
          "the owner-key miss keeps the textual ladder in both flag "
              + "states (flag=" + flag + "): " + facts.frameworkFacts());
    }
  }

  // ------------------------------------------------------------------
  // Cell 4: the owner-resolved member_absent decline, pinned at the
  // decision seam with real index state (the branch is measured
  // VACUOUS on constructible business input — PLAN-211 §7 cell 4):
  // a member_absent abstention whose owner resolves uniquely in the
  // candidate's own file AND whose name-level member list is empty
  // declines; every weaker state keeps the ladder.
  // ------------------------------------------------------------------

  @Test
  void memberAbsentWithResolvedOwnerDeclinesTheCandidate()
      throws IOException {
    Path sourceRoot = root("cell4");
    write(sourceRoot, "demo/NoMain.java", """
        package demo;
        public class NoMain {
          void other() { }
        }
        """);
    System.setProperty(FLAG, "true");
    SourceMetadataScanner scanner =
        new SourceMetadataScanner(context(sourceRoot, null, 17));
    SourceMetadataScannerState.SourceFile file = scanner.files().stream()
        .filter(item -> item.path().endsWith("NoMain.java"))
        .findFirst().orElseThrow();
    JavacCorrelation memberAbsent = JavacCorrelation.abstained(
        new JavacAbstentionEvidence(
            "member_absent", "demo.NoMain#main(1)", List.of()));
    assertEquals(
        JavacMainMethodAuthority.Decision.DECLINE,
        JavacMainMethodAuthority.decide(scanner, file, "demo.NoMain",
            memberAbsent, firstMethod(scanner, file)),
        "owner resolved in the candidate's own file + no index member "
            + "named main: the textual candidate is a false attribution "
            + "and declines");
  }

  // ------------------------------------------------------------------
  // Cell 4b: the name-level keeps-ladder companion (round 7, finding
  // 1). A member named main existing outside the correlation group
  // (an arity/kind mismatch) means the false-attribution derivation
  // does not hold — the ladder decides, never the decline.
  // ------------------------------------------------------------------

  @Test
  void memberNamedMainWithMismatchedGroupKeepsTheTextualLadder()
      throws IOException {
    Path sourceRoot = root("cell4b");
    write(sourceRoot, "demo/X.java", """
        package demo;
        public class X {
          public static void main(String[] args) { }
        }
        """);
    System.setProperty(FLAG, "true");
    SourceMetadataScanner scanner =
        new SourceMetadataScanner(context(sourceRoot, null, 17));
    SourceMetadataScannerState.SourceFile file = scanner.files().stream()
        .filter(item -> item.path().endsWith("X.java"))
        .findFirst().orElseThrow();
    JavacCorrelation mismatchedGroup = JavacCorrelation.abstained(
        new JavacAbstentionEvidence(
            "member_absent", "demo.X#main(2)", List.of()));
    assertEquals(
        JavacMainMethodAuthority.Decision.LADDER,
        JavacMainMethodAuthority.decide(scanner, file, "demo.X",
            mismatchedGroup, firstMethod(scanner, file)),
        "a same-named member outside the correlation group keeps the "
            + "textual ladder (the name-level condition)");
  }

  // ------------------------------------------------------------------
  // Cell 5: the R3a boundary pin. A local-class main keeps today's
  // attribution (the ordinal spelling) in both flag states — the
  // index records local ClassTrees, the correlation abstains
  // multi_type_file, and neither arm of this slice touches it.
  // ------------------------------------------------------------------

  @Test
  void localClassMainKeepsTodaySAttribution() throws IOException {
    Path sourceRoot = root("cell5");
    write(sourceRoot, "demo/App.java", """
        package demo;
        public class App {
          public static void main(String[] args) { }
          void runner() {
            class Local { public static void main(String[] args) { } }
          }
        }
        """);
    List<String> flagOn = classicMainCallees(sourceRoot, "true");
    List<String> flagOff = classicMainCallees(sourceRoot, "false");
    assertEquals(flagOff, flagOn,
        "the local-class main keeps today's attribution under the flip");
    assertTrue(flagOn.stream().anyMatch(callee -> callee.contains("Local")),
        "the local-class main still emits (R3a): " + flagOn);
    assertTrue(flagOn.stream().anyMatch(callee -> callee.contains("demo.App#main")),
        "the top-level main still emits: " + flagOn);
  }

  // ------------------------------------------------------------------
  // Cell 6: the advisory recovery. An escape-spelled package directive
  // defeats the textual SourceFile.typeName() key, so today's
  // resolve(demo.OwnerMiss) is EMPTY; with a healthy advisory index
  // the query answers from the index (javac-true typeName) with
  // walk-supplied sites. Flag-off keeps today's empty (the golden).
  // ------------------------------------------------------------------

  @Test
  void advisoryLookupAnswersFromTheIndexOnTextualKeyMiss()
      throws IOException {
    Path sourceRoot = root("cell6");
    String backslash = String.valueOf((char) 92);
    write(sourceRoot, "demo/OwnerMiss.java",
        "pack" + backslash + "u0061ge demo;\n"
            + "public class OwnerMiss {\n"
            + "  public static void main(String[] args) { }\n"
            + "}\n");

    System.setProperty(FLAG, "true");
    Optional<AdvisoryTypeLookup.AdvisoryTypeAnswer> answer =
        AdvisoryTypeLookup.of(context(sourceRoot, null, 17))
            .resolve("demo.OwnerMiss");
    assertTrue(answer.isPresent(),
        "the index recovers the query the textual key missed");
    assertEquals("demo.OwnerMiss", answer.get().typeName());
    assertEquals(1, answer.get().sites().size());
    AdvisoryTypeLookup.AdvisoryTypeAnswer.DeclarationSite site =
        answer.get().sites().get(0);
    assertTrue(site.displayPath().endsWith("OwnerMiss.java"),
        site.displayPath());
    assertEquals("production/included", site.scopeLabel());
    assertTrue(site.admittedToDefaultFacts());

    System.setProperty(FLAG, "false");
    Optional<AdvisoryTypeLookup.AdvisoryTypeAnswer> golden =
        AdvisoryTypeLookup.of(context(sourceRoot, null, 17))
            .resolve("demo.OwnerMiss");
    assertTrue(golden.isEmpty(),
        "flag-off keeps today's textual miss (the golden)");
  }

  // ------------------------------------------------------------------
  // Cell 7: the advisory nested-chain verdict follows the index in
  // BOTH directions when it is healthy: a confirmed chain clears the
  // unverified flag, a refuted chain sets it. Flag-off keeps today's
  // empty answers (the textual top-level key misses on the
  // escape-spelled fixture).
  // ------------------------------------------------------------------

  @Test
  void advisoryNestedChainVerificationFollowsTheIndex() throws IOException {
    Path sourceRoot = root("cell7");
    String backslash = String.valueOf((char) 92);
    write(sourceRoot, "demo/Outer.java",
        "pack" + backslash + "u0061ge demo;\n"
            + "public class Outer {\n"
            + "  public static class Inner { }\n"
            + "}\n");

    System.setProperty(FLAG, "true");
    AdvisoryTypeLookup lookup =
        AdvisoryTypeLookup.of(context(sourceRoot, null, 17));
    Optional<AdvisoryTypeLookup.AdvisoryTypeAnswer> confirmed =
        lookup.resolve("demo.Outer$Inner");
    assertTrue(confirmed.isPresent(), "the index resolves the top level");
    assertEquals("demo.Outer", confirmed.get().typeName());
    assertEquals("Inner", confirmed.get().nestedTypeName());
    assertFalse(confirmed.get().nestedTypeUnverified(),
        "the index confirms the nested chain: " + confirmed.get());
    Optional<AdvisoryTypeLookup.AdvisoryTypeAnswer> refuted =
        lookup.resolve("demo.Outer$Missing");
    assertTrue(refuted.isPresent(), "the top level still resolves");
    assertTrue(refuted.get().nestedTypeUnverified(),
        "the index refutes the missing nested chain: " + refuted.get());

    System.setProperty(FLAG, "false");
    AdvisoryTypeLookup textual =
        AdvisoryTypeLookup.of(context(sourceRoot, null, 17));
    assertTrue(textual.resolve("demo.Outer$Inner").isEmpty(),
        "flag-off keeps today's textual miss (the golden)");
    assertTrue(textual.resolve("demo.Outer$Missing").isEmpty(),
        "flag-off keeps today's textual miss (the golden)");
  }

  // ------------------------------------------------------------------
  // Cell 8: byte-stable fact IDs. Facts emitted in BOTH flag runs
  // keep byte-identical IDs (surviving-facts identity — the flag-off
  // golden emits what flag-on declines, so the invariant is identity
  // of the survivors, never set equality); the declined cell-2 fact
  // is ABSENT flag-on, never re-spelled.
  // ------------------------------------------------------------------

  @Test
  void factIdsAreStableAcrossTheAuthorityFlip() throws IOException {
    Path sourceRoot = root("cell8");
    write(sourceRoot, "demo/App.java", """
        package demo;
        public class App {
          public static void main(String[] args) { }
        }
        """);
    String backslash = String.valueOf((char) 92);
    write(sourceRoot, "demo/OwnerMiss.java",
        "pack" + backslash + "u0061ge demo;\n"
            + "public class OwnerMiss {\n"
            + "  public static void main(String[] args) { }\n"
            + "}\n");
    for (String owner : List.of("demo.App#main", "OwnerMiss#main")) {
      System.setProperty(FLAG, "true");
      String on = classicMain(analyze(sourceRoot, 17), ownerOf(owner)).id();
      System.setProperty(FLAG, "false");
      String off = classicMain(analyze(sourceRoot, 17), ownerOf(owner)).id();
      assertEquals(off, on,
          "surviving facts keep byte-identical IDs across the flip: "
              + owner);
    }
  }

  // ------------------------------------------------------------------
  // Cell 10 (RED_211_02): a release-clamped index keeps the textual
  // ladder. Under a runtime below the estate's javaRelease the index
  // compiles at the runtime feature (release_clamped), and the
  // estate's newer-syntax units (compact source files) poison sibling
  // name resolution — the correlated member's shape is not provable
  // at the estate's language level, so the classic gate declines to
  // the ladder (a degraded index degrades to today's behavior, never
  // to fact loss). The clamp only arises on a runtime below the
  // estate release, so the cell is runtime-conditional (the j19
  // precedent); it is the coverage-lane lesson (JDK 17 lane,
  // release-25 estate, j28g's fixture shape).
  // ------------------------------------------------------------------

  @Test
  void releaseClampedIndexKeepsTheTextualLadder() throws IOException {
    org.junit.jupiter.api.Assumptions.assumeTrue(
        Runtime.version().feature() < 25,
        "the clamp only arises when the runtime is below the estate "
            + "release (fixture estate is 25)");
    Path sourceRoot = root("cell10");
    write(sourceRoot, "Holder.java", """
        class String {}
        void main() {}
        """);
    write(sourceRoot, "String.java", """
        void main() {}
        """);
    write(sourceRoot, "App.java", """
        public class App {
          public static void main(String[] args) {}
        }
        """);
    System.setProperty(FLAG, "true");
    SemanticCallFacts facts = analyze(sourceRoot, 25);
    assertEquals(1, facts.frameworkFacts().stream()
            .filter(item -> item.relationshipType().equals("framework_entrypoint"))
            .filter(item -> item.callee().equals("App#main"))
            .filter(item -> item.modelRule().equals("jvm-main-entrypoint"))
            .count(),
        "a compact unit's member String and implicit-class String are"
            + " not top-level package types — the CLASSIC fact must emit"
            + " even when the index is release-clamped: "
            + facts.frameworkFacts());
  }

  // ------------------------------------------------------------------
  // Cells 11-15 (RED_211_03, the CodeRabbit round): the §3.3 answer
  // derives from the index hit's structure, and the classic gate
  // requires declaration identity.
  // ------------------------------------------------------------------

  /** Cell 11 (CR-M6): a unicode-escape comment cannot borrow a shape. */
  @Test
  void commentedOutMainCannotBorrowTheRealShape() throws IOException {
    Path sourceRoot = root("cell11");
    String backslash = String.valueOf((char) 92);
    write(sourceRoot, "demo/App.java",
        "package demo;\n"
            + "public class App {\n"
            + "  public static int main(String[] args) { return 0; }\n"
            + "  " + backslash + "u002f" + backslash + "u002a\n"
            + "  void main(int n) {}\n"
            + "  " + backslash + "u002a" + backslash + "u002f\n"
            + "}\n");
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(sourceRoot, 17);
    assertTrue(on.frameworkFacts().stream()
            .noneMatch(item -> item.callee().equals("demo.App#main")),
        "the textual scanner does not decode unicode escapes, but javac "
            + "sees a comment — the fake declaration must not borrow the "
            + "real main(String[]) shape: " + on.frameworkFacts());
    System.setProperty(FLAG, "false");
    assertTrue(analyze(sourceRoot, 17).frameworkFacts().stream()
            .noneMatch(item -> item.callee().equals("demo.App#main")),
        "the flag-off golden: the ladder declines the fake too");
  }

  /** Cell 12 (CR-1): a dotted nested query decomposes like its binary twin. */
  @Test
  void dottedNestedQueryDerivesTheAnswerFromTheIndexHit()
      throws IOException {
    Path sourceRoot = root("cell12");
    write(sourceRoot, "demo/First.java",
        "package demo; class Primary {} "
            + "class Secondary { static class Inner {} }\n");
    System.setProperty(FLAG, "true");
    AdvisoryTypeLookup lookup =
        AdvisoryTypeLookup.of(context(sourceRoot, null, 17));
    Optional<AdvisoryTypeLookup.AdvisoryTypeAnswer> answer =
        lookup.resolve("demo.Secondary.Inner");
    assertTrue(answer.isPresent(), "the index recovers the query");
    assertEquals("demo.Secondary", answer.get().typeName(),
        "the dotted spelling decomposes exactly like the binary one: "
            + answer.get());
    assertEquals("Inner", answer.get().nestedTypeName(), answer.get().toString());
    assertFalse(answer.get().nestedTypeUnverified(), answer.get().toString());
    assertEquals("demo.Secondary", lookup.resolve("demo.Secondary$Inner")
        .orElseThrow().typeName(), "both spellings agree");
  }

  /** Cell 13 (CR-M2): a mixed spelling verifies through the index. */
  @Test
  void mixedNestedSpellingVerifiesThroughTheIndex() throws IOException {
    Path sourceRoot = root("cell13");
    write(sourceRoot, "demo/A.java", """
        package demo; public class A {
          public static class B { public static class C { } }
        }
        """);
    System.setProperty(FLAG, "true");
    AdvisoryTypeLookup.AdvisoryTypeAnswer answer =
        AdvisoryTypeLookup.of(context(sourceRoot, null, 17))
            .resolve("demo.A$B.C").orElseThrow();
    assertEquals("demo.A", answer.typeName(), answer.toString());
    assertEquals("B$C", answer.nestedTypeName(), answer.toString());
    assertFalse(answer.nestedTypeUnverified(),
        "the normalized whole spelling demo.A$B$C verifies the chain the "
            + "textual check verified before the flip: " + answer);
  }

  /**
   * Cell 14 (CR-M-ownership, FLIPPED per PLAN-211 §19 F3 + R19-5/R21
   * — the one sanctioned pin edit): a top-level type literally named
   * {@code Outer$Inner} IS the exact answer for the raw query — the
   * exact TOP_LEVEL resolve answers first (the coherence principle:
   * one precedence rule across both authorities; the index side
   * EXCEEDS the walk-keyed rule on secondary literal top-levels —
   * the A10 recovery direction, cell 16). The ownership discipline
   * is unchanged: a same-spelling top-level never confirms a CHAIN
   * (the {@code a0l} intent stays pinned by cell 18's both-spelling
   * assertions and {@code memberChainHits} canonical equality).
   */
  @Test
  void literalDollarTopLevelIsTheExactAnswer() throws IOException {
    Path sourceRoot = root("cell14");
    write(sourceRoot, "demo/Outer.java",
        "package demo; public class Outer { }\n");
    write(sourceRoot, "demo/First.java",
        "package demo; public class First { } class Outer$Inner { }\n");
    System.setProperty(FLAG, "true");
    AdvisoryTypeLookup.AdvisoryTypeAnswer answer =
        AdvisoryTypeLookup.of(context(sourceRoot, null, 17))
            .resolve("demo.Outer$Inner").orElseThrow();
    assertEquals("demo.Outer$Inner", answer.typeName(),
        "the exact TOP_LEVEL declaration answers the raw query: "
            + answer);
    assertNull(answer.nestedTypeName(), answer.toString());
    assertFalse(answer.nestedTypeUnverified(),
        "the exact declaration verifies itself — no chain borrowed: "
            + answer);
    // The exact declaration's SITES come from the exact join alone —
    // the walk split demo.Outer$Inner (its sites are Outer.java's,
    // the SPLIT OWNER's files, which must not be listed as the exact
    // type's declaration sites; implementation review finding 1).
    assertEquals(1, answer.sites().size(), answer.toString());
    assertTrue(answer.sites().get(0).displayPath().endsWith("First.java"),
        "only First.java declares demo.Outer$Inner: " + answer.sites());
  }

  /**
   * Cell 15 (CR-M3): a nested-query recovery retains every enclosing
   * declaration site (duplicates never collapse).
   */
  @Test
  void nestedQueryRecoveryRetainsEveryEnclosingSite() throws IOException {
    Path project = temp.resolve("cell15");
    Path sourceRoot = project.resolve("src/main/java");
    Path testRoot = project.resolve("src/test/java");
    write(sourceRoot, "demo/First.java",
        "package demo; public class First { } "
            + "class Second { class Inner {} }\n");
    write(testRoot, "demo/Other.java",
        "package demo; public class Other { } class Second { }\n");
    System.setProperty(FLAG, "true");
    AdvisoryTypeLookup.AdvisoryTypeAnswer answer =
        AdvisoryTypeLookup.of(AnalysisContext.builder()
                .id("cell15")
                .framework(AnalysisContext.Framework.SPRING_BOOT)
                .frameworkVersion("2.7.18")
                .fixtureId("javac-main-method-authority-test")
                .javaRelease(17)
                .repositoryRoot(project)
                .applicationClasses(project.resolve("classes"))
                .selectedProfile("production")
                .analysisScope(AnalysisContext.Scope.PRODUCTION)
                .sourceRoot("src/main/java", sourceRoot,
                    AnalysisContext.Scope.PRODUCTION, true)
                .sourceRoot("src/test/java", testRoot,
                    AnalysisContext.Scope.TEST, true)
                .dependencyClasspathRequired(false)
                .provenance(AnalysisContext.Provenance.forTesting())
                .build())
            .resolve("demo.Second$Inner").orElseThrow();
    assertEquals(2, answer.sites().size(),
        "every enclosing declaration site survives the recovery (the "
            + "production Second declaring Inner and the test-root "
            + "duplicate): " + answer.sites());
    assertFalse(answer.nestedTypeUnverified(), answer.toString());
  }

  // ------------------------------------------------------------------
  // Cells 16-22 (RED_211_04, the CodeRabbit round 2): the §3.3
  // recovery derives from the hit's declaration hierarchy, the
  // current walk, and the index's declared coverage.
  // ------------------------------------------------------------------

  /** Cell 16 (7O5T): a secondary top-level Tool$Config resolves by its exact hit. */
  @Test
  void secondaryDollarNameResolvesByExactIndexHit() throws IOException {
    Path sourceRoot = root("cell16");
    write(sourceRoot, "demo/First.java",
        "package demo; public class First { } class Tool$Config { }\n");
    System.setProperty(FLAG, "true");
    AdvisoryTypeLookup.AdvisoryTypeAnswer answer =
        AdvisoryTypeLookup.of(context(sourceRoot, null, 17))
            .resolve("demo.Tool$Config")
            .orElseThrow(() -> new org.opentest4j.AssertionFailedError(
                "the exact TOP_LEVEL index hit must resolve the query"));
    assertEquals("demo.Tool$Config", answer.typeName(),
        "the exact TOP_LEVEL index hit wins before the $-split applies "
            + "answer: " + answer);
    assertNull(answer.nestedTypeName(), answer.toString());
    assertTrue(answer.sites().get(0).displayPath().endsWith("First.java"),
        answer.sites().toString());
  }

  /** Cell 17 (7O6D): a deleted file is never a recovery site. */
  @Test
  void deletedFileIsNotARecoverySite() throws IOException {
    Path sourceRoot = root("cell17");
    String backslash = String.valueOf((char) 92);
    Path only = sourceRoot.resolve("demo/Only.java");
    write(sourceRoot, "demo/Only.java",
        "pack" + backslash + "u0061ge demo;\npublic class Only { }\n");
    AnalysisContext context = context(sourceRoot, null, 17);
    System.setProperty(FLAG, "true");
    AdvisoryTypeLookup first = AdvisoryTypeLookup.of(context);
    assertTrue(first.resolve("demo.Only").isPresent(),
        "the escape-spelled package needs the index recovery");
    Files.delete(only);
    Optional<AdvisoryTypeLookup.AdvisoryTypeAnswer> stale =
        AdvisoryTypeLookup.of(context).resolve("demo.Only");
    assertTrue(stale.isEmpty(),
        "the same-context cached index still has the type, but the file "
            + "is gone from THIS lookup's walk — never a stale site: "
            + stale);
  }

  /**
   * Cell 18 (7O56): a single member named {@code B$C} is not the
   * chain B→C — the pre-flip textual verdict (refute) stands for the
   * dotted spelling and the binary one.
   */
  @Test
  void dottedChainIsNotConfirmedByALiteralDollarMember() throws IOException {
    Path sourceRoot = root("cell18");
    write(sourceRoot, "demo/Outer.java", """
        package demo; public class Outer {
          public static class B$C { }
        }
        """);
    System.setProperty(FLAG, "true");
    AdvisoryTypeLookup lookup =
        AdvisoryTypeLookup.of(context(sourceRoot, null, 17));
    AdvisoryTypeLookup.AdvisoryTypeAnswer dotted =
        lookup.resolve("demo.Outer.B.C").orElseThrow();
    assertTrue(dotted.nestedTypeUnverified(),
        "Outer declares no member B — the one member B$C is not the "
            + "chain [B, C]: " + dotted);
    AdvisoryTypeLookup.AdvisoryTypeAnswer binary =
        lookup.resolve("demo.Outer$B$C").orElseThrow();
    assertTrue(binary.nestedTypeUnverified(),
        "the ambiguous binary spelling keeps the pre-flip textual "
            + "verdict (segments [B, C]): " + binary);
  }

  /** Cell 19 (7O5i): index-visible duplicate enclosing sites merge with the walk's. */
  @Test
  void indexedDuplicateEnclosingSitesMergeWithTheWalk() throws IOException {
    Path project = temp.resolve("cell19");
    Path sourceRoot = project.resolve("src/main/java");
    Path testRoot = project.resolve("src/test/java");
    write(sourceRoot, "demo/Outer.java",
        "package demo; public class Outer { }\n");
    write(testRoot, "demo/Other.java",
        "package demo; public class Other { } "
            + "class Outer { class Inner { } }\n");
    System.setProperty(FLAG, "true");
    AdvisoryTypeLookup.AdvisoryTypeAnswer answer =
        AdvisoryTypeLookup.of(AnalysisContext.builder()
                .id("cell19")
                .framework(AnalysisContext.Framework.SPRING_BOOT)
                .frameworkVersion("2.7.18")
                .fixtureId("javac-main-method-authority-test")
                .javaRelease(17)
                .repositoryRoot(project)
                .applicationClasses(project.resolve("classes"))
                .selectedProfile("production")
                .analysisScope(AnalysisContext.Scope.PRODUCTION)
                .sourceRoot("src/main/java", sourceRoot,
                    AnalysisContext.Scope.PRODUCTION, true)
                .sourceRoot("src/test/java", testRoot,
                    AnalysisContext.Scope.TEST, true)
                .dependencyClasspathRequired(false)
                .provenance(AnalysisContext.Provenance.forTesting())
                .build())
            .resolve("demo.Outer$Inner").orElseThrow();
    assertEquals(2, answer.sites().size(),
        "the index's enclosing duplicate (the test-root Outer that "
            + "declares Inner) merges with the walked production site: "
            + answer.sites());
    assertFalse(answer.nestedTypeUnverified(), answer.toString());
  }

  /** Cell 20 (7O5z): a member of the top-level A$B keeps its $-named owner. */
  @Test
  void dollarNamedTopLevelOwnerRecovers() throws IOException {
    Path sourceRoot = root("cell20");
    write(sourceRoot, "demo/First.java",
        "package demo; public class First { } "
        + "class A$B { static class C { } }\n");
    System.setProperty(FLAG, "true");
    AdvisoryTypeLookup.AdvisoryTypeAnswer answer =
        AdvisoryTypeLookup.of(context(sourceRoot, null, 17))
            .resolve("demo.A$B$C")
            .orElseThrow(() -> new org.opentest4j.AssertionFailedError(
                "the $-named top-level owner must recover its member"));
    assertEquals("demo.A$B", answer.typeName(),
        "the owner comes from the hit's declaration hierarchy (the "
            + "TOP_LEVEL A$B), not the first $: " + answer);
    assertEquals("C", answer.nestedTypeName(), answer.toString());
  }

  /**
   * Cell 32 (PLAN-211 §19 F4, R19-6/R19-7): a MULTI-SEGMENT package's
   * mixed spelling recovers through the every-split-point
   * normalization — {@code com.demo.Secondary.Middle$Leaf} keeps the
   * two-segment prefix and $-joins the class chain
   * ({@code com.demo.Secondary$Middle$Leaf}, the member's real binary
   * key). The full CHAIN {@code Middle { Leaf }} recovers verified.
   */
  @Test
  void multiSegmentPackageMixedSpellingRecovers() throws IOException {
    Path sourceRoot = root("cell32");
    write(sourceRoot, "com/demo/First.java", """
        package com.demo;
        public class First { }
        class Secondary {
          class Middle { class Leaf { } }
        }
        """);
    System.setProperty(FLAG, "true");
    AdvisoryTypeLookup.AdvisoryTypeAnswer answer =
        AdvisoryTypeLookup.of(context(sourceRoot, null, 17))
            .resolve("com.demo.Secondary.Middle$Leaf")
            .orElseThrow(() -> new org.opentest4j.AssertionFailedError(
                "the multi-segment normalization recovers the member's "
                    + "binary key com.demo.Secondary$Middle$Leaf"));
    assertEquals("com.demo.Secondary", answer.typeName(),
        answer.toString());
    assertEquals("Middle$Leaf", answer.nestedTypeName(),
        answer.toString());
    assertFalse(answer.nestedTypeUnverified(),
        "the full chain Middle { Leaf } verifies: " + answer);
  }

  /**
   * Cell 34 (PLAN-211 §19 R20-3, the annotation seam-B sibling —
   * landed per the pre-authorized green-at-HEAD fallback): the
   * mirrored duplicate @interface geometry. javac's duplicate
   * handling kills the later-entered unit's decl, and a CROSS-FILE
   * usage in the killed file binds (by javac's own resolution) to
   * the SURVIVING @interface — so the member the lookup returns IS
   * the one the usage denotes: no false attribution; the former
   * "member shape" corridor is closed by binding semantics (member
   * questions answer about the TYPE, whose file-identity is the
   * @interface's own, not the usage's). The pin: the usage in the
   * killed file resolves against the surviving member with NO
   * fabricated member shape for the killed copy's own member —
   * both-copy ambiguity would decline (the existing ambiguity
   * guard), single-survivor is correct attribution.
   */
  @Test
  void duplicateInterfaceUsageBindsTheSurvivingMember() throws IOException {
    Path sourceRoot = root("cell34");
    write(sourceRoot, "demo/Aa.java", """
        package demo;
        public @interface Foo { String value() default "a"; }
        """);
    write(sourceRoot, "demo/Zz.java", """
        package demo;
        @interface Foo { int count(); }
        @Foo(value = "x")
        public class ZzUsage { }
        """);
    System.setProperty(FLAG, "true");
    SourceMetadataScanner scanner =
        new SourceMetadataScanner(context(sourceRoot, null, 17));
    Optional<JavacSourceSymbolIndex.MemberInfo> member =
        JavacAnnotationAccess.of(scanner).member("demo.Foo", "value", 0);
    assertTrue(member.isPresent(),
        "the SURVIVING @interface's member answers the cross-file "
            + "usage's question — javac binds the killed file's usage "
            + "to the surviving type: " + member);
    assertTrue(member.orElseThrow().errorType() == false,
        "the surviving member is not error-typed: " + member);
    Optional<JavacSourceSymbolIndex.MemberInfo> killedCopy =
        JavacAnnotationAccess.of(scanner).member("demo.Foo", "count", 0);
    assertTrue(killedCopy.isEmpty(),
        "the killed copy's OWN member is never recorded — no member "
            + "shape can be fabricated from it: " + killedCopy);
  }

  /**
   * Cell 21 (7O5t): a mixed multi-level spelling recovers like its dotted twin. */
  @Test
  void mixedMultiLevelSpellingRecovers() throws IOException {
    Path sourceRoot = root("cell21");
    write(sourceRoot, "demo/First.java",
        "package demo; public class First { } class Secondary { "
            + "static class Middle { static class Leaf { } } }\n");
    System.setProperty(FLAG, "true");
    AdvisoryTypeLookup lookup =
        AdvisoryTypeLookup.of(context(sourceRoot, null, 17));
    Optional<AdvisoryTypeLookup.AdvisoryTypeAnswer> mixed =
        lookup.resolve("demo.Secondary.Middle$Leaf");
    assertTrue(mixed.isPresent(),
        "the binary-normalized candidate spelling (demo.Secondary$Middle$"
            + "Leaf) recovers the query");
    assertEquals("demo.Secondary", mixed.get().typeName(),
        mixed.get().toString());
    assertEquals("Middle$Leaf", mixed.get().nestedTypeName(),
        mixed.get().toString());
    assertFalse(mixed.get().nestedTypeUnverified(), mixed.get().toString());
  }

  /**
   * Cell 22 (7O5c): a group-capped duplicate-poisoned index does not
   * REFUTE a chain the textual walk can verify (incomplete coverage
   * keeps the textual verdict; positive hits still confirm).
   */
  @Test
  void groupCappedIndexMissDoesNotRefuteTheTextualChain() throws IOException {
    Path sourceRoot = root("cell22");
    for (int index = 0; index < 10; index++) {
      write(sourceRoot, "demo/Outer" + index + ".java",
          "package demo; public class Outer { }\n");
    }
    write(sourceRoot, "demo/Outer10.java", """
        package demo; public class Outer {
          public static class Inner { }
        }
        """);
    System.setProperty(FLAG, "true");
    AdvisoryTypeLookup.AdvisoryTypeAnswer answer =
        AdvisoryTypeLookup.of(context(sourceRoot, null, 17))
            .resolve("demo.Outer$Inner").orElseThrow();
    assertFalse(answer.nestedTypeUnverified(),
        "the walk verifies Inner in Outer10.java; an index whose "
            + "duplicate groups were capped or poisoned must not refute "
            + "what it could not see: " + answer);
  }

  /**
   * Cell 23 (D14-1, the owner round): the shared correlation seam
   * enforces declaration identity. The unicode-escape fixture from
   * cell 11, driven through {@code correlatedMethod} DIRECTLY: today
   * the group-scoped rule correlates the fake candidate
   * {@code void main(int n)} to the REAL {@code main(String[])} member
   * (unique in the name+kind+arity group) — every consumer shares the
   * exposure; after the seam fix the outcome abstains
   * {@code declaration_window_mismatch} and every consumer's own
   * decline path takes over.
   */
  @Test
  void correlatedMethodRequiresDeclarationIdentity() throws IOException {
    Path sourceRoot = root("cell23");
    String backslash = String.valueOf((char) 92);
    write(sourceRoot, "demo/App.java",
        "package demo;\n"
            + "public class App {\n"
            + "  public static int main(String[] args) { return 0; }\n"
            + "  " + backslash + "u002f" + backslash + "u002a\n"
            + "  void main(int n) {}\n"
            + "  " + backslash + "u002a" + backslash + "u002f\n"
            + "}\n");
    System.setProperty(FLAG, "true");
    SourceMetadataScanner scanner =
        new SourceMetadataScanner(context(sourceRoot, null, 17));
    SourceMetadataScannerState.SourceFile file = scanner.files().stream()
        .filter(item -> item.path().endsWith("App.java"))
        .findFirst().orElseThrow();
    SourceMetadataScannerState.MethodInfo fake = SourceMetadataScanner
        .methods(file).stream()
        .filter(method -> method.parameters().contains("int n"))
        .findFirst().orElseThrow();
    JavacCorrelation correlation = JavacMemberCorrelation.of(scanner)
        .correlatedMethod(file, "demo.App", fake);
    assertTrue(correlation.memberOptional().isEmpty(),
        "name+arity is not declaration identity — the fake candidate "
            + "must not correlate to the real main(String[]) member: "
            + correlation);
    assertTrue(correlation.abstentionOptional()
            .map(evidence -> "declaration_window_mismatch".equals(evidence.code()))
            .orElse(false),
        "the identity miss abstains with the declaration_window_mismatch "
            + "code: " + correlation);
  }

  /**
   * Cell 33 (PLAN-211 §19 R21-1, the canonical fixture — the
   * BLOCKER's open corridor): with the duplicate-named class in the
   * file sorting FIRST (javac's enter keeps ITS members — the killed
   * later unit records none), the correlation group's survivors are
   * the FOREIGN file's members. The candidate file's textual mains
   * (the int-return real, the escaped-comment fake) are both
   * NON-classic, the foreign duplicate declares the CLASSIC
   * main(String[]) — at HEAD both borrow the foreign member's classic
   * shape through the per-CU offset overlap (flag-on = 2 fabricated
   * classic facts, flag-off = 0). The file-identity fix at the
   * shared seam restores the by-construction answer: the killed
   * unit's group is empty — member_absent at the seam, the ladder's
   * decline path — flag-on = 0 / flag-off = 0.
   */
  @Test
  void crossFileDupCannotFabricateClassicFacts() throws IOException {
    Path sourceRoot = root("cell33");
    String backslash = String.valueOf((char) 92);
    // The duplicate-named class sorting FIRST (Aa.java): javac keeps
    // ITS members; the later-entered Zz.java unit is killed (zero
    // members recorded). Padded so its classic main's startOffset can
    // fall inside Zz.java's early textual windows.
    write(sourceRoot, "demo/Aa.java", """
        package demo;
        public class App {
          // padding padding padding padding padding padding
          // padding padding padding padding padding padding
          // padding padding padding padding padding padding
          // padding padding padding padding padding padding
          // padding padding padding padding padding padding
          public static void main(String[] args) { }
        }
        """);
    // The candidate file sorting LATER: two NON-classic textual mains —
    // the real int-return one first, the escaped-comment fake after
    // it, with filler inside the comment block so the fake's
    // declaration offset can numerically overlap Aa.java's main.
    write(sourceRoot, "demo/Zz.java",
        "package demo;\n"
            + "public class App {\n"
            + "  public static int main(String[] args) { return 0; }\n"
            + "  " + backslash + "u002f" + backslash + "u002a\n"
            + "  filler filler filler filler filler filler filler\n"
            + "  filler filler filler filler filler filler filler\n"
            + "  filler filler filler filler filler filler filler\n"
            + "  filler filler filler filler filler filler\n"
            + "  void main(int n) {}\n"
            + "  " + backslash + "u002a" + backslash + "u002f\n"
            + "}\n");
    AnalysisContext context = context(sourceRoot, null, 17);

    // Business arms: flag-on = 0 classic facts / flag-off = 0 —
    // at HEAD flag-on emits TWO fabricated classic facts (the probe).
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = new JavaAnalysisAdapter()
        .analyze(context, AnalysisGraph.empty());
    // (Implementation review finding 2: "jvm-main-entrypoint" is the
    // MODEL RULE; relationshipType is "framework_entrypoint" — the
    // dead disjunct removed, the classic-fact filter now matches the
    // helper's two-field form.)
    long classicOn = classicFactCount(on);
    assertEquals(0, classicOn,
        "the killed unit's own group is empty — no textual candidate "
            + "borrow the foreign file's classic shape: " + on.frameworkFacts());
    System.setProperty(FLAG, "false");
    SemanticCallFacts off = new JavaAnalysisAdapter()
        .analyze(context, AnalysisGraph.empty());
    assertEquals(0, classicFactCount(off),
        "the flag-off control: neither textual main is classically "
            + "shaped — " + off.frameworkFacts());

    // Seam arm: the fake candidate correlates at HEAD; post-fix it
    // abstains member_absent (the killed unit's group is empty).
    System.setProperty(FLAG, "true");
    SourceMetadataScanner scanner = new SourceMetadataScanner(context);
    SourceMetadataScannerState.SourceFile file = scanner.files().stream()
        .filter(item -> item.path().endsWith("Zz.java"))
        .findFirst().orElseThrow();
    SourceMetadataScannerState.MethodInfo fake = SourceMetadataScanner
        .methods(file).stream()
        .filter(method -> method.parameters().contains("int n"))
        .findFirst().orElseThrow();
    JavacCorrelation correlation = JavacMemberCorrelation.of(scanner)
        .correlatedMethod(file, "demo.App", fake);
    assertTrue(correlation.memberOptional().isEmpty(),
        "the candidate file's textual declaration cannot own a member "
            + "of the foreign duplicate's file: " + correlation);
    assertTrue(correlation.abstentionOptional()
            .map(evidence -> "member_absent".equals(evidence.code()))
            .orElse(false),
        "the killed unit's group is empty — the seam abstains "
            + "member_absent: " + correlation);
  }

  /**
   * Cell 31 (B5a1Z cross-file probe, PLAN-211 §18 closure review
   * finding 2): the declaration-identity window compares only the
   * per-compilation-unit startOffset — a member of the SAME-NAMED
   * type in a DIFFERENT file whose offset numerically falls inside
   * the textual declaration's window would correlate. CodeRabbit's
   * open sub-finding; probed here to decide whether the corridor is
   * live through javac (duplicate top-level declarations are
   * compile errors — the corridor may be closed by the index's
   * error handling before the window) or needs a file-identity
   * check.
   */
  @Test
  void crossFileOffsetDupCannotCorrelate() throws IOException {
    Path sourceRoot = root("cell31");
    String backslash = String.valueOf((char) 92);
    // File A: the real main(String[]) early; the fake main(int n)
    // textual candidate sits at a LATE window (inside an escaped
    // comment).
    write(sourceRoot, "demo/App.java",
        "package demo;\n"
            + "public class App {\n"
            + "  public static int main(String[] args) { return 0; }\n"
            + "  " + backslash + "u002f" + backslash + "u002a\n"
            + "  void main(int n) {}\n"
            + "  " + backslash + "u002a" + backslash + "u002f\n"
            + "}\n");
    // File B: a duplicate-named App declaring main(int n), PADDED so
    // its member's startOffset could numerically fall inside file
    // A's fake window — the cross-file corridor.
    {
      Path other = sourceRoot.resolve("demo/Other.java");
      Files.createDirectories(other.getParent());
      Files.writeString(other, "package demo;\n"
          + "public class App {\n"
          + "  // padding\n".repeat(12)
          + "  public static void main(int n) { }\n"
          + "}\n");
    }
    System.setProperty(FLAG, "true");
    SourceMetadataScanner scanner =
        new SourceMetadataScanner(context(sourceRoot, null, 17));
    SourceMetadataScannerState.SourceFile file = scanner.files().stream()
        .filter(item -> item.path().endsWith("App.java"))
        .findFirst().orElseThrow();
    SourceMetadataScannerState.MethodInfo fake = SourceMetadataScanner
        .methods(file).stream()
        .filter(method -> method.parameters().contains("int n"))
        .findFirst().orElseThrow();
    JavacCorrelation correlation = JavacMemberCorrelation.of(scanner)
        .correlatedMethod(file, "demo.App", fake);
    assertTrue(correlation.memberOptional().isEmpty(),
        "the fake candidate must not correlate — through the window "
            + "mismatch OR any cross-file guard: " + correlation);
  }

  // ------------------------------------------------------------------
  // Helpers
  // ------------------------------------------------------------------

  private static String ownerOf(String callee) {
    return callee.substring(0, callee.lastIndexOf('#'));
  }

  /** The fixture file's first textual method (the seam's window input). */
  private static SourceMetadataScannerState.MethodInfo firstMethod(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file) {
    return SourceMetadataScanner.methods(file).get(0);
  }

  private SemanticCallFacts.Fact classicMain(
      SemanticCallFacts facts, String owner) {
    List<SemanticCallFacts.Fact> matches = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("framework_entrypoint"))
        .filter(item -> item.modelRule().equals("jvm-main-entrypoint"))
        .filter(item -> item.callee().equals(owner + "#main"))
        .toList();
    assertEquals(1, matches.size(),
        "expected exactly one classic main for " + owner + ": "
            + facts.frameworkFacts());
    return matches.get(0);
  }

  /** The classic-fact count, matching {@code classicMain}'s two-field form. */
  private static long classicFactCount(SemanticCallFacts facts) {
    return facts.frameworkFacts().stream()
        .filter(item -> "framework_entrypoint".equals(item.relationshipType()))
        .filter(item -> "jvm-main-entrypoint".equals(item.modelRule()))
        .filter(item -> item.certainty() == SemanticCallFacts.Certainty.DEFINITE)
        .count();
  }

  private List<String> classicMainCallees(Path sourceRoot, String flag) {
    System.setProperty(FLAG, flag);
    return analyze(sourceRoot, 17).frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("framework_entrypoint"))
        .filter(item -> item.modelRule().equals("jvm-main-entrypoint"))
        .map(SemanticCallFacts.Fact::callee)
        .sorted()
        .toList();
  }

  private Path root(String id) throws IOException {
    Path sourceRoot = temp.resolve(id).resolve("src/main/java");
    Files.createDirectories(sourceRoot);
    return sourceRoot;
  }

  private SemanticCallFacts analyze(Path sourceRoot, int release) {
    return analyze(sourceRoot, null, release);
  }

  private SemanticCallFacts analyze(
      Path sourceRoot, Path classes, int release) {
    return new JavaAnalysisAdapter().analyze(
        context(sourceRoot, classes, release), AnalysisGraph.empty());
  }

  private AnalysisContext context(
      Path sourceRoot, Path classes, int release) {
    Path project = sourceRoot.getParent().getParent();
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id(project.getFileName().toString())
        .framework(AnalysisContext.Framework.SPRING_BOOT)
        .frameworkVersion("2.7.18")
        .fixtureId("javac-main-method-authority-test")
        .javaRelease(release)
        .repositoryRoot(project)
        .applicationClasses(
            classes == null ? project.resolve("classes") : classes)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot,
            AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting());
    if (classes != null) {
      builder.dependencyClasspath(List.of(classes));
    }
    return builder.build();
  }

  private void write(Path root, String relative, String source)
      throws IOException {
    Path path = root.resolve(relative);
    Files.createDirectories(path.getParent());
    Files.writeString(path, source);
  }
}
