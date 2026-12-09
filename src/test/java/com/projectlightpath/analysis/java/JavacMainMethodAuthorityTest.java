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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.Isolated;

/**
 * Issue #211 (slice 5 of the #197 javac-authority umbrella): the
 * classic-main shape gate is javac-authoritative. When a textual main
 * candidate correlates to a {@link JavacSourceSymbolIndex} member, the
 * member's CANONICAL shape (public, static, {@code java.lang.String[]}
 * parameter) decides classic eligibility — the #186 String-shadow
 * ladder remains the authority only for correlation declines and the
 * flag-off path.
 *
 * <p>Measured boundary (PLAN-211 §1/§9-S4): on the in-file-set corpus
 * the ladder and the index agree everywhere both speak — the flip is
 * javac-primary and PROTECTIVE; its fact-level deltas are the
 * classpath-superclass escape (cell 2), the escape-spelled-parameter
 * recovery (cell 4), and the advisory lane's javac-first answers
 * (cells 6-7). The descriptor-ladder textual completions are
 * deliberately NOT flipped (PLAN-211 §5-R1, the S1 12-pin
 * measurement).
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

  @AfterEach
  void clearFlag() {
    System.clearProperty(FLAG);
  }

  // ------------------------------------------------------------------
  // Classic-main shape authority (§3.1)
  // ------------------------------------------------------------------

  /** Cell 1 (control): agreeing shapes are byte-identical in both flags. */
  @Test
  void correlatedClassicMainShapeFollowsTheIndex() throws IOException {
    Path root = springRoot("plain-main/src/main/java");
    write(root, "demo/App.java", """
        package demo;
        public class App {
          public static void main(String[] args) { }
        }
        """);

    System.setProperty(FLAG, "true");
    SemanticCallFacts.Fact on = entrypoint(analyze(root), "demo.App#main");
    assertEquals("jvm-main-entrypoint", on.modelRule());
    assertEquals(List.of("public static void main(String[])"),
        on.evidence().get(0).symbols());

    System.setProperty(FLAG, "false");
    SemanticCallFacts.Fact off = entrypoint(analyze(root), "demo.App#main");
    assertEquals("jvm-main-entrypoint", off.modelRule());
    assertEquals(List.of("public static void main(String[])"),
        off.evidence().get(0).symbols());
  }

  /**
   * Cell 2 (the retire cell): a superclass OUTSIDE the selected file
   * set (the application-classes classpath) declaring a member
   * {@code String} shadows {@code java.lang.String} in the main's
   * declaring class — the purely-textual transitive walk cannot see
   * the supertype (files() only), so today the ladder emits a classic
   * main whose parameter is NOT {@code java.lang.String[]}; the
   * correlated member's canonical parameter vector
   * ({@code demo.Base$String[]}) declines it. Flag-off golden keeps
   * the (wrong-but-golden) textual emission — the opt-out answer.
   */
  @Test
  void classpathSuperclassStringShadowDeclinesUnderJavacAuthority()
      throws IOException {
    Path sourceRoot = springRoot("classpath-shadow/src/main/java");
    Path project = sourceRoot.getParent().getParent().getParent();
    Path classes = Files.createDirectories(project.resolve("classes"));
    Path external = Files.createDirectories(project.resolve("external-src"));
    write(external, "demo/Base.java",
        "package demo; public class Base { public class String { } }\n");
    write(sourceRoot, "demo/App.java", """
        package demo;
        public class App extends Base {
          public static void main(String[] args) { }
        }
        """);
    assertEquals(0, javax.tools.ToolProvider.getSystemJavaCompiler().run(
        null, null, null, "--release", "17", "-d", classes.toString(),
        external.resolve("demo/Base.java").toString()));

    System.setProperty(FLAG, "true");
    SemanticCallFacts facts = analyze(sourceRoot, classes);
    assertTrue(facts.frameworkFacts().stream()
            .filter(item -> item.relationshipType().equals("framework_entrypoint"))
            .noneMatch(item -> item.callee().equals("demo.App#main")),
        "the classpath-shadowed String main must not emit a classic "
            + "entrypoint flag-on: " + facts.frameworkFacts());

    System.setProperty(FLAG, "false");
    SemanticCallFacts golden = analyze(sourceRoot, classes);
    assertEquals(1, golden.frameworkFacts().stream()
            .filter(item -> item.relationshipType().equals("framework_entrypoint"))
            .filter(item -> item.callee().equals("demo.App#main"))
            .count(),
        "flag-off golden: the textual ladder is classpath-blind and "
            + "keeps the emission");
  }

  /**
   * Cell 3 (protection pin, §3.2's owner conditioning): an
   * escape-spelled package directive defeats the textual
   * {@code packageName} read, so the owner key would MISS the index —
   * an unconditioned member_absent decline would silently drop a
   * legitimate main. Flag-on MUST keep the fact (javac has no provable
   * opinion about THIS declaration); the flag-off golden is identical.
   */
  @Test
  void ownerMissKeepsTheTextualLadder() throws IOException {
    Path root = springRoot("escape-package/src/main/java");
    // The escape spelling is DOUBLED (\\u0061) so the fixture file
    // receives the raw backslash-u sequence: javac decodes it (the
    // package IS demo), the textual PACKAGE regex does not.
    write(root, "demo/App.java", """
        pack\\u0061ge demo;
        public class App {
          public static void main(String[] args) { }
        }
        """);

    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(root);
    assertEquals(1, classicMainFacts(on, "App#main"),
        "an owner-key miss must keep the textual ladder (no silent "
            + "fact loss): " + on.frameworkFacts());

    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(root);
    assertEquals(1, classicMainFacts(off, "App#main"));
  }

  /**
   * Cell 4 (recovery, the JLS 3.3 trigger class): an escape-spelled
   * PARAMETER TYPE ({@code Stri\\u006eg[]} — javac decodes the
   * sequence and the parameter IS {@code java.lang.String[]}) defeats
   * the textual shape regexes, so today the candidate declines in BOTH
   * flag states. Under javac authority the correlated member's
   * canonical vector recovers the classic fact flag-on; the flag-off
   * golden keeps the textual miss (the blind answer).
   *
   * <p>Measured addition at RED (PLAN-211 §7 cell 4's degradation
   * path): no owner-resolved member_absent false attribution is
   * constructible at business level (the local-class shape abstains
   * multi_type_file before the group lookup), so the §3.2 decline is
   * pinned protective-only and this recovery cell carries the
   * correlated-shape channel's fact-level delta.
   */
  @Test
  void escapeSpelledParameterShapeFollowsTheIndex() throws IOException {
    Path root = springRoot("escape-parameter/src/main/java");
    write(root, "demo/Escape.java", """
        package demo;
        public class Escape {
          public static void main(Stri\\u006eg[] args) { }
        }
        """);

    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(root);
    assertEquals(1, classicMainFacts(on, "demo.Escape#main"),
        "the correlated member's canonical parameter vector is "
            + "java.lang.String[] — javac recovers the classic main "
            + "the textual shape regexes are blind to: "
            + on.frameworkFacts());

    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(root);
    assertEquals(0, classicMainFacts(off, "demo.Escape#main"),
        "flag-off golden: the textual ladder stays blind (the "
            + "wrong-but-golden miss)");
  }

  /**
   * Cell 5 (boundary pin, PLAN-211 §5-R3a): a local-class main keeps
   * today's ordinal-spelling attribution in both flag states — the
   * file has ≥2 indexed types, so the correlation abstains
   * multi_type_file and neither §3.1 nor §3.2 touches the candidate.
   */
  @Test
  void localClassMainKeepsTodaySAttribution() throws IOException {
    Path root = springRoot("local-class-main/src/main/java");
    write(root, "demo/App.java", """
        package demo;
        public class App {
          void outer() {
            class Local {
              public static void main(String[] args) { }
            }
          }
        }
        """);

    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(root);
    assertEquals(1, on.frameworkFacts().stream()
            .filter(item -> item.relationshipType().equals("framework_entrypoint"))
            .filter(item -> item.callee().endsWith("Local#main"))
            .count(),
        "the local-class main keeps its ordinal-spelling classic fact: "
            + on.frameworkFacts());

    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(root);
    assertEquals(1, off.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("framework_entrypoint"))
        .filter(item -> item.callee().endsWith("Local#main"))
        .count());
  }

  /**
   * Cell 8: facts emitted in BOTH flag runs keep byte-identical IDs
   * (the surviving-facts invariant; the classic gate decides
   * eligibility, never an identity spelling). The plain fixture emits
   * the same single fact both ways.
   */
  @Test
  void factIdsAreStableAcrossTheAuthorityFlip() throws IOException {
    Path root = springRoot("id-stability/src/main/java");
    write(root, "demo/App.java", """
        package demo;
        public class App {
          public static void main(String[] args) { }
          public static void helper() { }
        }
        """);

    System.setProperty(FLAG, "true");
    List<String> onIds = entrypointFactIds(analyze(root));
    System.setProperty(FLAG, "false");
    List<String> offIds = entrypointFactIds(analyze(root));
    assertEquals(offIds, onIds, "surviving facts keep byte-identical IDs");
  }

  // ------------------------------------------------------------------
  // Advisory lane: javac-first type answers (§3.3)
  // ------------------------------------------------------------------

  /**
   * Cell 6 (recovery): the escape-spelled package directive defeats
   * the textual {@code SourceFile.typeName()} walk key (the file
   * parses with a BLANK package and walks under {@code App}), so today
   * {@code resolve("demo.App")} is a silent miss; the advisory javac
   * index answers it — javac-true typeName, walk-supplied sites. The
   * index-off control keeps the miss.
   */
  @Test
  void advisoryLookupAnswersFromTheIndexOnTextualKeyMiss()
      throws IOException {
    AnalysisContext context = advisoryContext("advisory-escape-package",
        """
        pack\\u0061ge demo;
        public class App { }
        """);

    System.setProperty(FLAG, "true");
    Optional<AdvisoryTypeLookup.AdvisoryTypeAnswer> on =
        AdvisoryTypeLookup.of(context).resolve("demo.App");
    assertTrue(on.isPresent(),
        "the javac index answers what the textual walk key misses");
    assertEquals("demo.App", on.orElseThrow().typeName());
    assertEquals(1, on.orElseThrow().sites().size());
    assertTrue(on.orElseThrow().sites().get(0).displayPath()
        .endsWith("App.java"));

    System.setProperty(FLAG, "false");
    Optional<AdvisoryTypeLookup.AdvisoryTypeAnswer> off =
        AdvisoryTypeLookup.of(context).resolve("demo.App");
    assertTrue(off.isEmpty(),
        "index-off control: the textual keyed lookup keeps the miss");
  }

  /**
   * Cell 7 (nested-chain recovery): an escape-spelled nested
   * declaration ({@code clas\\u0073 Inner}) defeats the textual chain
   * check, so today the nested spelling reads UNVERIFIED; the advisory
   * index positively resolves {@code demo.Outer} and confirms the
   * member, clearing the flag. Per-answer fallback: an index
   * top-level MISS keeps the textual verdict (pinned by the
   * index-off control keeping today's unverified answer).
   */
  @Test
  void advisoryNestedChainVerificationFollowsTheIndex() throws IOException {
    AnalysisContext context = advisoryContext("advisory-escape-nested", """
        package demo;
        public class Outer {
          clas\\u0073 Inner { }
        }
        """);

    System.setProperty(FLAG, "true");
    Optional<AdvisoryTypeLookup.AdvisoryTypeAnswer> on =
        AdvisoryTypeLookup.of(context).resolve("demo.Outer$Inner");
    assertTrue(on.isPresent());
    assertFalse(on.orElseThrow().nestedTypeUnverified(),
        "the index confirms the nested member the textual chain check "
            + "is blind to: " + on.orElseThrow());

    System.setProperty(FLAG, "false");
    Optional<AdvisoryTypeLookup.AdvisoryTypeAnswer> off =
        AdvisoryTypeLookup.of(context).resolve("demo.Outer$Inner");
    assertTrue(off.isPresent());
    assertTrue(off.orElseThrow().nestedTypeUnverified(),
        "index-off control: the textual chain check stays blind and "
            + "the answer keeps today's unverified flag");
  }

  /**
   * Cell 9 (implementation-review round 1, finding 1 — the GREEN_211_02
   * principle applied to the advisory lane): a RELEASE-CLAMPED advisory
   * index has no provable opinion — the clamped javac resolved the
   * estate under an older Java's semantics — so the textual keyed
   * lookup keeps the authority (and its miss). Executable only when
   * the runtime feature is below the estate's release (the pinned-JDK
   * coverage lane); skipped under a runtime that compiles the estate
   * natively, where no clamp occurs.
   */
  @Test
  void releaseClampedAdvisoryIndexKeepsTheTextualLookup() throws IOException {
    org.junit.jupiter.api.Assumptions.assumeTrue(
        Runtime.version().feature() < 25,
        "the clamp needs a runtime below the estate's release 25");
    AnalysisContext context = advisoryContext("advisory-clamped", 25, """
        pack\\u0061ge demo;
        public class App { }
        """);
    System.setProperty(FLAG, "true");
    Optional<AdvisoryTypeLookup.AdvisoryTypeAnswer> on =
        AdvisoryTypeLookup.of(context).resolve("demo.App");
    assertTrue(on.isEmpty(),
        "a release-clamped advisory index must not answer — the "
            + "textual keyed lookup (and its miss) keeps the authority: "
            + on);
  }

  // ------------------------------------------------------------------
  // Scaffolding
  // ------------------------------------------------------------------

  private Path springRoot(String relative) {
    return temp.resolve(relative);
  }

  private SemanticCallFacts analyze(Path sourceRoot) {
    return analyze(sourceRoot, null);
  }

  private SemanticCallFacts analyze(Path sourceRoot, Path classes) {
    Path project = sourceRoot.getParent().getParent().getParent();
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id("main-authority-" + project.getFileName())
        .framework(AnalysisContext.Framework.SPRING_BOOT)
        .frameworkVersion("2.7.18")
        .fixtureId("javac-main-method-authority-test")
        .javaRelease(17)
        .repositoryRoot(project)
        .applicationClasses(
            classes == null ? project.resolve("classes") : classes)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot,
            AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting());
    return new JavaAnalysisAdapter().analyze(builder.build(),
        AnalysisGraph.empty());
  }

  private AnalysisContext advisoryContext(String id, String appSource)
      throws IOException {
    return advisoryContext(id, 17, appSource);
  }

  private AnalysisContext advisoryContext(
      String id, int release, String appSource) throws IOException {
    Path root = temp.resolve(id);
    Path sourceRoot = root.resolve("src/main/java");
    write(sourceRoot, "demo/App.java", appSource);
    return AnalysisContext.builder()
        .id("main-authority-" + id)
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("javac-main-method-authority-test")
        .javaRelease(release)
        .repositoryRoot(root)
        .applicationClasses(root.resolve("classes"))
        .selectedProfile("test")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot,
            AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
  }

  private static SemanticCallFacts.Fact entrypoint(
      SemanticCallFacts facts, String callee) {
    List<SemanticCallFacts.Fact> matches = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("framework_entrypoint"))
        .filter(item -> item.callee().equals(callee))
        .toList();
    assertEquals(1, matches.size(),
        "expected exactly one entrypoint fact for " + callee + ": "
            + facts.frameworkFacts());
    return matches.get(0);
  }

  private static long classicMainFacts(SemanticCallFacts facts, String callee) {
    return facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("framework_entrypoint"))
        .filter(item -> item.callee().endsWith(callee))
        .count();
  }

  private static List<String> entrypointFactIds(SemanticCallFacts facts) {
    return facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("framework_entrypoint"))
        .map(SemanticCallFacts.Fact::id)
        .sorted()
        .toList();
  }

  private static void write(Path root, String relative, String source)
      throws IOException {
    Path path = root.resolve(relative);
    Files.createDirectories(path.getParent());
    Files.writeString(path, source);
  }
}
